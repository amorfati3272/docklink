package com.example.core.link.transports

import android.content.Context
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

data class WearPushResult(
    val targetNodes: Int,
    val deliveredNodes: Int,
    val failedNodes: Int,
    val error: String? = null
) {
    val isComplete: Boolean get() = targetNodes > 0 && deliveredNodes == targetNodes && failedNodes == 0
    val isPartial: Boolean get() = deliveredNodes > 0 && failedNodes > 0
    val isFailure: Boolean get() = targetNodes == 0 || deliveredNodes == 0
}

/**
 * Wear OS Data Layer transport using Play Services Wearable [NodeClient] and [MessageClient].
 * Enables automatic paired watch <-> phone communication with zero IP entry and relays RPC
 * commands directly to [LocalDeviceLinkAgent].
 */
class WearDataLayerTransport(
    context: Context,
    private val agent: LocalDeviceLinkAgent
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _peers = MutableStateFlow<List<DiscoveredLinkPeer>>(emptyList())
    val peers: StateFlow<List<DiscoveredLinkPeer>> = _peers.asStateFlow()

    private val _connectedNodeId = MutableStateFlow<String?>(null)
    val connectedNodeId: StateFlow<String?> = _connectedNodeId.asStateFlow()

    private val _connectedNodeName = MutableStateFlow<String?>(null)
    val connectedNodeName: StateFlow<String?> = _connectedNodeName.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _incomingStatePush = MutableStateFlow<JSONObject?>(null)
    val incomingStatePush: StateFlow<JSONObject?> = _incomingStatePush.asStateFlow()

    private val _lastPushResult = MutableStateFlow<WearPushResult?>(null)
    val lastPushResult: StateFlow<WearPushResult?> = _lastPushResult.asStateFlow()

    private val pendingResponses = ConcurrentHashMap<String, CompletableDeferred<LinkRpcResponse>>()
    private val handledRequestTimestamps = ConcurrentHashMap<String, Long>()
    private val nodeNames = ConcurrentHashMap<String, String>()
    private val lastAutoPingMs = ConcurrentHashMap<String, Long>()

    private val messageListener = MessageClient.OnMessageReceivedListener { event ->
        onIncomingMessage(event.sourceNodeId, event.path, event.data)
    }

    fun isPlayServicesAvailable(): Boolean = runCatching {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appContext) == ConnectionResult.SUCCESS
    }.getOrDefault(false)

    private fun messageClientOrNull(): MessageClient? {
        if (!isPlayServicesAvailable()) return null
        return runCatching { Wearable.getMessageClient(appContext) }.getOrNull()
    }

    fun startListening() {
        val client = messageClientOrNull() ?: return
        if (!_isListening.value) {
            runCatching { client.addListener(messageListener) }
                .onSuccess { _isListening.value = true }
                .onFailure { _isListening.value = false }
        }
        scope.launch { refreshConnectedNodes() }
    }

    fun stopListening() {
        if (_isListening.value) {
            runCatching { messageClientOrNull()?.removeListener(messageListener) }
        }
        _isListening.value = false
    }

    suspend fun refreshConnectedNodes(): List<DiscoveredLinkPeer> {
        if (!isPlayServicesAvailable()) {
            _peers.value = emptyList()
            return emptyList()
        }
        val client = runCatching { Wearable.getNodeClient(appContext) }.getOrNull() ?: run {
            _peers.value = emptyList()
            return emptyList()
        }
        val nodes = suspendCancellableCoroutine<List<com.google.android.gms.wearable.Node>> { cont ->
            client.connectedNodes
                .addOnSuccessListener { list ->
                    if (cont.isActive) cont.resume(list ?: emptyList())
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(emptyList())
                }
        }
        val capableNodeIds = runCatching {
            val capClient = Wearable.getCapabilityClient(appContext)
            suspendCancellableCoroutine<Set<String>> { cont ->
                capClient.getCapability(CAPABILITY_WEAR_LINK, CapabilityClient.FILTER_REACHABLE)
                    .addOnSuccessListener { info ->
                        val ids = info?.nodes?.map { it.id }?.toSet().orEmpty()
                        if (cont.isActive) cont.resume(ids)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(emptySet())
                    }
            }
        }.getOrDefault(emptySet())

        val discovered = nodes.map { node ->
            val label = node.displayName.ifBlank { "Wear Node" }
            nodeNames[node.id] = label
            val hasMatchingApp = node.id in capableNodeIds
            val detailText = when {
                hasMatchingApp && node.isNearby -> "Wear Data Layer • DockLink Ready"
                hasMatchingApp -> "Wear Data Layer • DockLink Cloud"
                else -> "Wear Data Layer • Install matching DockLink (${appContext.packageName})"
            }
            DiscoveredLinkPeer(
                id = "wear:${node.id}",
                name = label,
                transport = LinkTransportType.WEAR_DATA_LAYER,
                address = node.id,
                detail = detailText,
                isPlayServicesFree = false
            )
        }
        _peers.value = discovered
        val curId = _connectedNodeId.value
        if (curId != null && discovered.none { it.address == curId }) {
            _connectedNodeId.value = null
            _connectedNodeName.value = null
            failAllPending("Wear node disconnected")
        }
        // Keep paired watch automatically connected in background so watch link stays always-on
        if (_connectedNodeId.value == null && discovered.isNotEmpty()) {
            val preferred = nodes
                .sortedWith(
                    compareByDescending<com.google.android.gms.wearable.Node> { it.id in capableNodeIds }
                        .thenByDescending { it.isNearby }
                )
                .firstOrNull { it.id in capableNodeIds || it.isNearby }
            if (preferred != null) {
                val now = System.currentTimeMillis()
                val lastTry = lastAutoPingMs[preferred.id] ?: 0L
                if (now - lastTry >= 15_000L) {
                    lastAutoPingMs[preferred.id] = now
                    scope.launch {
                        val ping = sendRequestToNode(preferred.id, "ping", JSONObject(), timeoutMs = 4_000L)
                        if (ping.isSuccess) {
                            _connectedNodeId.value = preferred.id
                            _connectedNodeName.value = preferred.displayName.ifBlank { "Wear Watch" }
                        }
                    }
                }
            }
        }
        return discovered
    }

    suspend fun connect(nodeId: String): Result<Unit> {
        if (!isPlayServicesAvailable()) {
            return Result.failure(IllegalStateException("Google Play Services unavailable"))
        }
        startListening()
        val refreshed = refreshConnectedNodes()
        val targetPeer = refreshed.firstOrNull { it.address == nodeId }
            ?: return Result.failure(IllegalStateException("Paired Wear node is offline"))

        // Verify remote DockLink WearableListenerService / agent is reachable
        val pingRes = sendRequestToNode(nodeId, "ping", JSONObject(), timeoutMs = 5_000L)
        return pingRes.map {
            _connectedNodeId.value = nodeId
            _connectedNodeName.value = targetPeer.name
        }.onFailure {
            if (_connectedNodeId.value == nodeId) {
                _connectedNodeId.value = null
                _connectedNodeName.value = null
            }
        }
    }

    fun disconnect() {
        _connectedNodeId.value = null
        _connectedNodeName.value = null
        failAllPending("Wear Data Layer disconnected")
    }

    suspend fun sendRequest(
        op: String,
        args: JSONObject = JSONObject(),
        timeoutMs: Long = 8_000L
    ): Result<LinkRpcResponse> {
        val nodeId = _connectedNodeId.value
            ?: return Result.failure(IllegalStateException("No Wear Data Layer node connected"))
        return sendRequestToNode(nodeId, op, args, timeoutMs)
    }

    private suspend fun sendRequestToNode(
        nodeId: String,
        op: String,
        args: JSONObject,
        timeoutMs: Long
    ): Result<LinkRpcResponse> {
        val client = messageClientOrNull()
            ?: return Result.failure(IllegalStateException("Wearable MessageClient unavailable"))

        val reqId = UUID.randomUUID().toString()
        val req = LinkRpcRequest(id = reqId, op = op, args = args)
        val deferred = CompletableDeferred<LinkRpcResponse>()
        pendingResponses[reqId] = deferred

        val sendRes = suspendCancellableCoroutine<Result<Unit>> { cont ->
            val bytes = req.toJsonString().toByteArray(Charsets.UTF_8)
            client.sendMessage(nodeId, PATH_RPC_REQ, bytes)
                .addOnSuccessListener { if (cont.isActive) cont.resume(Result.success(Unit)) }
                .addOnFailureListener { err -> if (cont.isActive) cont.resume(Result.failure(err)) }
        }
        if (sendRes.isFailure) {
            pendingResponses.remove(reqId)
            return Result.failure(sendRes.exceptionOrNull() ?: IllegalStateException("Wear sendMessage failed"))
        }

        return try {
            val resp = withTimeout(timeoutMs) { deferred.await() }
            if (resp.ok) Result.success(resp)
            else Result.failure(IllegalStateException(resp.error.ifBlank { "Wear RPC failed" }))
        } catch (_: TimeoutCancellationException) {
            pendingResponses.remove(reqId)
            val msg = if (op == "ping") {
                "Watch did not respond. Ensure DockLink is installed on the watch with the same package ID (${appContext.packageName}) and signing key."
            } else {
                "Wear Link request timed out ($op)"
            }
            Result.failure(IllegalStateException(msg))
        } catch (t: Throwable) {
            pendingResponses.remove(reqId)
            Result.failure(t)
        }
    }

    /**
     * Broadcasts a live state snapshot (battery, ringer, DND, media metadata, brightness)
     * directly over the Wear OS MessageClient push path so the peer stays synced without polling.
     */
    fun pushStateSnapshot(payload: JSONObject) {
        scope.launch {
            pushStateSnapshotAndReport(payload)
        }
    }

    suspend fun pushStateSnapshotAndReport(payload: JSONObject): WearPushResult {
        val client = messageClientOrNull() ?: run {
            val res = WearPushResult(0, 0, 0, "Wearable MessageClient unavailable")
            _lastPushResult.value = res
            return res
        }
        val targetIds = buildSet {
            _connectedNodeId.value?.let { add(it) }
            _peers.value.forEach { add(it.address) }
        }
        if (targetIds.isEmpty()) {
            val res = WearPushResult(0, 0, 0, "No connected Wear OS targets")
            _lastPushResult.value = res
            return res
        }
        val bytes = payload.toString().toByteArray(Charsets.UTF_8)
        var delivered = 0
        var failed = 0
        var lastError: String? = null
        targetIds.forEach { nodeId ->
            val sendRes = suspendCancellableCoroutine<Result<Unit>> { cont ->
                client.sendMessage(nodeId, PATH_STATE_PUSH, bytes)
                    .addOnSuccessListener { if (cont.isActive) cont.resume(Result.success(Unit)) }
                    .addOnFailureListener { err -> if (cont.isActive) cont.resume(Result.failure(err)) }
            }
            if (sendRes.isSuccess) {
                delivered++
            } else {
                failed++
                lastError = sendRes.exceptionOrNull()?.message ?: "Wear message delivery failed"
            }
        }
        val summary = WearPushResult(
            targetNodes = targetIds.size,
            deliveredNodes = delivered,
            failedNodes = failed,
            error = lastError
        )
        _lastPushResult.value = summary
        return summary
    }

    /** Quick bidirectional action: ring the paired phone/watch. */
    suspend fun requestFindPhone(ring: Boolean = true): Result<LinkRpcResponse> =
        sendRequest("toggleFindDevice", JSONObject().put("ring", ring))

    /** Quick bidirectional action: launch an app package on the paired phone/watch. */
    suspend fun requestLaunchApp(packageName: String): Result<LinkRpcResponse> =
        sendRequest("launchApp", JSONObject().put("package", packageName))

    fun onIncomingStatePush(payload: JSONObject) {
        _incomingStatePush.value = payload
    }

    fun onIncomingMessage(sourceNodeId: String, path: String, data: ByteArray) {
        if (sourceNodeId.isNotBlank() && _connectedNodeId.value == null) {
            _connectedNodeId.value = sourceNodeId
            _connectedNodeName.value = nodeNames[sourceNodeId] ?: _connectedNodeName.value ?: "Wear Watch"
        }
        val raw = runCatching { String(data, Charsets.UTF_8) }.getOrNull() ?: return
        when (path) {
            PATH_STATE_PUSH -> {
                runCatching { JSONObject(raw) }.onSuccess { json ->
                    _incomingStatePush.value = json
                }
            }
            PATH_RPC_RESP -> {
                val resp = LinkRpcResponse.fromJsonString(raw) ?: return
                pendingResponses.remove(resp.id)?.complete(resp)
            }
            PATH_RPC_REQ -> {
                val req = LinkRpcRequest.fromJsonString(raw) ?: return
                val now = System.currentTimeMillis()
                // Deduplicate in case both live MessageClient listener and WearableListenerService receive it
                val prev = handledRequestTimestamps.putIfAbsent(req.id, now)
                if (prev != null) return
                pruneHandledIds(now)

                scope.launch {
                    val outResp = agent.handleRequest(req)
                    val respBytes = outResp.toJsonString().toByteArray(Charsets.UTF_8)
                    runCatching {
                        Wearable.getMessageClient(appContext).sendMessage(sourceNodeId, PATH_RPC_RESP, respBytes)
                    }
                }
            }
        }
    }

    private fun pruneHandledIds(now: Long) {
        if (handledRequestTimestamps.size > 64) {
            handledRequestTimestamps.entries.removeIf { now - it.value > 30_000L }
        }
    }

    private fun failAllPending(reason: String) {
        pendingResponses.keys.toList().forEach { id ->
            pendingResponses.remove(id)?.complete(LinkRpcResponse(id = id, ok = false, error = reason))
        }
    }

    companion object {
        const val CAPABILITY_WEAR_LINK = "docklink_wear_link"
        const val PATH_RPC_REQ = "/docklink/link_rpc/req"
        const val PATH_RPC_RESP = "/docklink/link_rpc/resp"
        const val PATH_STATE_PUSH = "/docklink/state_push"
    }
}

/**
 * Implemented by both `:app` ([DockLinkApplication]) and `:wear` ([DockLinkWearApplication])
 * so [DockLinkWearableListenerService] can forward Wear Data Layer messages without depending on `:app`.
 */
interface LinkTransportHost {
    val linkTransportRouter: LinkTransportRouter
}

/**
 * Background WearableListenerService allowing a paired Wear OS watch or Android phone
 * to process incoming DockLink DeviceLink RPC requests even when the target app UI is backgrounded.
 */
class DockLinkWearableListenerService : WearableListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var fallbackAgent: LocalDeviceLinkAgent? = null

    override fun onMessageReceived(messageEvent: MessageEvent) {
        val host = applicationContext as? LinkTransportHost
        val transport = host?.linkTransportRouter?.wearDataLayer
        if (transport != null) {
            transport.onIncomingMessage(messageEvent.sourceNodeId, messageEvent.path, messageEvent.data)
            return
        }
        // Fallback if router wasn't initialized yet — reuse single service-scoped agent
        if (messageEvent.path == WearDataLayerTransport.PATH_RPC_REQ) {
            val raw = runCatching { String(messageEvent.data, Charsets.UTF_8) }.getOrNull() ?: return
            val req = LinkRpcRequest.fromJsonString(raw) ?: return
            val agent = fallbackAgent ?: LocalDeviceLinkAgent(applicationContext).also { fallbackAgent = it }
            serviceScope.launch {
                val outResp = agent.handleRequest(req)
                val bytes = outResp.toJsonString().toByteArray(Charsets.UTF_8)
                runCatching {
                    Wearable.getMessageClient(applicationContext)
                        .sendMessage(messageEvent.sourceNodeId, WearDataLayerTransport.PATH_RPC_RESP, bytes)
                }
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        fallbackAgent?.release()
        fallbackAgent = null
        super.onDestroy()
    }
}
