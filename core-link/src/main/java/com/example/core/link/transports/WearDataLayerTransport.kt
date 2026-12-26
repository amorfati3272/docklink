package com.example.core.link.transports

import android.content.Context
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.CapabilityInfo
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.google.android.gms.wearable.WearableStatusCodes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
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

data class WearNodeCandidate(
    val id: String,
    val displayName: String,
    val isNearby: Boolean,
    val hasCapability: Boolean
)

/**
 * Wear OS Data Layer transport using Play Services Wearable [NodeClient], [CapabilityClient],
 * and [MessageClient]. Enables automatic paired watch <-> phone communication with zero IP entry
 * and relays RPC commands directly to [LocalDeviceLinkAgent], with stale-node eviction and automatic
 * recovery for Wearable status `4000` ([WearableStatusCodes.TARGET_NODE_NOT_CONNECTED]).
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
    private val nodeCandidatesById = ConcurrentHashMap<String, WearNodeCandidate>()
    private val lastAutoPingMs = ConcurrentHashMap<String, Long>()
    private val isManualConnectInFlight = AtomicBoolean(false)

    private val messageListener = MessageClient.OnMessageReceivedListener { event ->
        onIncomingMessage(event.sourceNodeId, event.path, event.data)
    }

    private val capabilityListener = CapabilityClient.OnCapabilityChangedListener {
        onCapabilityUpdated()
    }

    fun isPlayServicesAvailable(): Boolean = runCatching {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appContext) == ConnectionResult.SUCCESS
    }.getOrDefault(false)

    private fun messageClientOrNull(): MessageClient? {
        if (!isPlayServicesAvailable()) return null
        return runCatching { Wearable.getMessageClient(appContext) }.getOrNull()
    }

    private fun capabilityClientOrNull(): CapabilityClient? {
        if (!isPlayServicesAvailable()) return null
        return runCatching { Wearable.getCapabilityClient(appContext) }.getOrNull()
    }

    fun startListening() {
        val client = messageClientOrNull() ?: return
        if (!_isListening.value) {
            runCatching { client.addListener(messageListener) }
                .onSuccess {
                    _isListening.value = true
                    runCatching {
                        capabilityClientOrNull()?.addListener(capabilityListener, CAPABILITY_WEAR_LINK)
                    }
                }
                .onFailure { _isListening.value = false }
        }
        scope.launch { refreshConnectedNodes() }
    }

    fun stopListening() {
        if (_isListening.value) {
            runCatching { messageClientOrNull()?.removeListener(messageListener) }
            runCatching { capabilityClientOrNull()?.removeListener(capabilityListener) }
        }
        _isListening.value = false
    }

    fun onCapabilityUpdated() {
        lastAutoPingMs.clear()
        scope.launch { refreshConnectedNodes() }
    }

    suspend fun refreshConnectedNodes(): List<DiscoveredLinkPeer> {
        if (!isPlayServicesAvailable()) {
            _peers.value = emptyList()
            nodeCandidatesById.clear()
            return emptyList()
        }
        val client = runCatching { Wearable.getNodeClient(appContext) }.getOrNull() ?: run {
            _peers.value = emptyList()
            nodeCandidatesById.clear()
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

        val sortedCandidates = sortNodeCandidates(
            nodes.map { node ->
                WearNodeCandidate(
                    id = node.id,
                    displayName = node.displayName.ifBlank { "Wear Node" },
                    isNearby = node.isNearby,
                    hasCapability = node.id in capableNodeIds
                )
            }
        )

        nodeCandidatesById.clear()
        sortedCandidates.forEach { candidate ->
            nodeCandidatesById[candidate.id] = candidate
            nodeNames[candidate.id] = candidate.displayName
        }

        val discovered = sortedCandidates.map { candidate ->
            val detailText = when {
                candidate.hasCapability && candidate.isNearby -> "Wear Data Layer • DockLink Ready"
                candidate.hasCapability -> "Wear Data Layer • DockLink Cloud"
                candidate.isNearby -> "Wear Data Layer • Nearby Node (${appContext.packageName})"
                else -> "Wear Data Layer • Install matching DockLink (${appContext.packageName})"
            }
            DiscoveredLinkPeer(
                id = "wear:${candidate.id}",
                name = candidate.displayName,
                transport = LinkTransportType.WEAR_DATA_LAYER,
                address = candidate.id,
                detail = detailText,
                isPlayServicesFree = false
            )
        }
        _peers.value = discovered

        val curId = _connectedNodeId.value
        if (curId != null && discovered.none { it.address == curId }) {
            invalidateNodeIfMatched(curId, "Wear node disconnected")
        }

        // Keep paired watch/phone automatically connected in background so link stays always-on
        if (_connectedNodeId.value == null && !isManualConnectInFlight.get() && sortedCandidates.isNotEmpty()) {
            val preferred = sortedCandidates.firstOrNull { it.hasCapability || it.isNearby }
            if (preferred != null) {
                val now = System.currentTimeMillis()
                val lastTry = lastAutoPingMs[preferred.id] ?: 0L
                if (now - lastTry >= 15_000L) {
                    lastAutoPingMs[preferred.id] = now
                    scope.launch {
                        val ping = sendRequestToNode(preferred.id, "ping", JSONObject(), timeoutMs = 4_000L)
                        if (ping.isSuccess) {
                            _connectedNodeId.value = preferred.id
                            _connectedNodeName.value = preferred.displayName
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
        isManualConnectInFlight.set(true)
        try {
            startListening()
            var refreshed = refreshConnectedNodes()
            val candidateOrder = buildList {
                refreshed.firstOrNull { it.address == nodeId }?.let { add(it) }
                refreshed.filter { it.address != nodeId }.forEach { add(it) }
            }
            if (candidateOrder.isEmpty()) {
                return Result.failure(
                    IllegalStateException("No paired Wear OS device is connected right now (check Bluetooth or Wear OS companion).")
                )
            }

            var lastError: Throwable? = null
            val triedIds = mutableSetOf<String>()

            for (peer in candidateOrder) {
                if (!triedIds.add(peer.address)) continue
                val pingRes = sendRequestToNode(peer.address, "ping", JSONObject(), timeoutMs = 5_000L)
                if (pingRes.isSuccess) {
                    _connectedNodeId.value = peer.address
                    _connectedNodeName.value = peer.name
                    return Result.success(Unit)
                }
                val err = pingRes.exceptionOrNull()
                lastError = err
                if (isTargetNodeNotConnectedError(err)) {
                    invalidateNodeIfMatched(peer.address, formatWearLinkError(err))
                } else {
                    // Non-4000 error (e.g. app not installed or timeout) still check next node if another exists
                    invalidateNodeIfMatched(peer.address, err?.message ?: "Wear RPC failed")
                }
            }

            // If we encountered 4000, refresh connected nodes once in case Play Services rotated node IDs
            if (isTargetNodeNotConnectedError(lastError)) {
                delay(250L)
                refreshed = refreshConnectedNodes()
                for (peer in refreshed) {
                    if (!triedIds.add(peer.address)) continue
                    val pingRes = sendRequestToNode(peer.address, "ping", JSONObject(), timeoutMs = 5_000L)
                    if (pingRes.isSuccess) {
                        _connectedNodeId.value = peer.address
                        _connectedNodeName.value = peer.name
                        return Result.success(Unit)
                    }
                    lastError = pingRes.exceptionOrNull()
                }
            }

            return Result.failure(
                IllegalStateException(formatWearLinkError(lastError))
            )
        } finally {
            isManualConnectInFlight.set(false)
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
        val currentId = _connectedNodeId.value
        if (currentId != null) {
            val primaryRes = sendRequestToNode(currentId, op, args, timeoutMs)
            if (primaryRes.isSuccess) return primaryRes

            val err = primaryRes.exceptionOrNull()
            if (!isTargetNodeNotConnectedError(err)) {
                return primaryRes
            }
            // Stale node ID hit 4000 TARGET_NODE_NOT_CONNECTED — evict and recover via live node scan
            invalidateNodeIfMatched(currentId, formatWearLinkError(err))
        }

        val refreshed = refreshConnectedNodes()
        val retryIds = chooseRetryNodeIds(refreshed, currentId)
        if (retryIds.isEmpty()) {
            return Result.failure(
                IllegalStateException(
                    "Wear target node not connected (4000). Keep Bluetooth & Wear OS companion connected, then tap Sync."
                )
            )
        }

        var lastError: Throwable? = null
        for (altId in retryIds) {
            val retryRes = sendRequestToNode(altId, op, args, timeoutMs)
            if (retryRes.isSuccess) {
                _connectedNodeId.value = altId
                _connectedNodeName.value = nodeNames[altId]
                    ?: refreshed.firstOrNull { it.address == altId }?.name
                    ?: "Wear Watch"
                return retryRes
            }
            val retryErr = retryRes.exceptionOrNull()
            lastError = retryErr
            if (isTargetNodeNotConnectedError(retryErr)) {
                invalidateNodeIfMatched(altId, formatWearLinkError(retryErr))
            }
        }
        return Result.failure(IllegalStateException(formatWearLinkError(lastError)))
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

        val bytes = req.toJsonString().toByteArray(Charsets.UTF_8)
        val sendRes = sendMessageBytes(client, nodeId, PATH_RPC_REQ, bytes)
        if (sendRes.isFailure) {
            pendingResponses.remove(reqId)
            val err = sendRes.exceptionOrNull()
            if (isTargetNodeNotConnectedError(err)) {
                invalidateNodeIfMatched(nodeId, formatWearLinkError(err))
            }
            return Result.failure(err ?: IllegalStateException("Wear sendMessage failed"))
        }

        return try {
            val resp = withTimeout(timeoutMs) { deferred.await() }
            if (resp.ok) Result.success(resp)
            else Result.failure(IllegalStateException(resp.error.ifBlank { "Wear RPC failed" }))
        } catch (_: TimeoutCancellationException) {
            pendingResponses.remove(reqId)
            val msg = if (op == "ping") {
                "Remote DockLink did not respond. Ensure DockLink is installed on both phone & watch with the same package ID (${appContext.packageName}) and signing key."
            } else {
                "Wear Link request timed out ($op)"
            }
            Result.failure(IllegalStateException(msg))
        } catch (t: Throwable) {
            pendingResponses.remove(reqId)
            Result.failure(t)
        }
    }

    private suspend fun sendMessageBytes(
        client: MessageClient,
        nodeId: String,
        path: String,
        bytes: ByteArray
    ): Result<Unit> = suspendCancellableCoroutine { cont ->
        client.sendMessage(nodeId, path, bytes)
            .addOnSuccessListener { if (cont.isActive) cont.resume(Result.success(Unit)) }
            .addOnFailureListener { err -> if (cont.isActive) cont.resume(Result.failure(err)) }
    }

    private fun invalidateNodeIfMatched(nodeId: String, reason: String) {
        if (_connectedNodeId.value == nodeId) {
            _connectedNodeId.value = null
            _connectedNodeName.value = null
            failAllPending(reason)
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
        var targetIds = buildSet {
            _connectedNodeId.value?.let { add(it) }
            _peers.value.forEach { add(it.address) }
        }
        if (targetIds.isEmpty()) {
            val refreshed = refreshConnectedNodes()
            targetIds = refreshed.map { it.address }.toSet()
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
        var saw4000 = false
        targetIds.forEach { nodeId ->
            val sendRes = sendMessageBytes(client, nodeId, PATH_STATE_PUSH, bytes)
            if (sendRes.isSuccess) {
                delivered++
            } else {
                failed++
                val err = sendRes.exceptionOrNull()
                if (isTargetNodeNotConnectedError(err)) {
                    saw4000 = true
                    invalidateNodeIfMatched(nodeId, formatWearLinkError(err))
                }
                lastError = formatWearLinkError(err)
            }
        }
        if (saw4000 && delivered == 0) {
            refreshConnectedNodes()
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

        fun sortNodeCandidates(candidates: List<WearNodeCandidate>): List<WearNodeCandidate> =
            candidates.sortedWith(
                compareByDescending<WearNodeCandidate> { it.hasCapability && it.isNearby }
                    .thenByDescending { it.isNearby }
                    .thenByDescending { it.hasCapability }
            )

        fun chooseRetryNodeIds(
            refreshed: List<DiscoveredLinkPeer>,
            failedNodeId: String?
        ): List<String> {
            val distinct = refreshed.map { it.address }.filter { it.isNotBlank() }.distinct()
            if (failedNodeId.isNullOrBlank()) return distinct
            val alternatives = distinct.filter { it != failedNodeId }
            return if (alternatives.isNotEmpty()) alternatives else distinct
        }

        fun isTargetNodeNotConnectedError(error: Throwable?): Boolean {
            if (error == null) return false
            return generateSequence(error) { it.cause }
                .take(8)
                .any { t ->
                    (t is ApiException && t.statusCode == WearableStatusCodes.TARGET_NODE_NOT_CONNECTED) ||
                        t.message?.contains("TARGET_NODE_NOT_CONNECTED", ignoreCase = true) == true ||
                        t.message?.contains("4000:") == true ||
                        t.message?.trim() == "4000"
                }
        }

        fun formatWearLinkError(error: Throwable?): String {
            return if (isTargetNodeNotConnectedError(error)) {
                "Wear target node not connected (4000). Keep Bluetooth & Wear OS companion connected, then tap Sync."
            } else {
                error?.message?.takeIf { it.isNotBlank() } ?: "Wear Data Layer connection failed"
            }
        }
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

    override fun onCapabilityChanged(capabilityInfo: CapabilityInfo) {
        super.onCapabilityChanged(capabilityInfo)
        val host = applicationContext as? LinkTransportHost
        host?.linkTransportRouter?.wearDataLayer?.onCapabilityUpdated()
    }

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
