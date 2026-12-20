package com.example.core.link.transports

import android.content.Context
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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

/**
 * Process-wide Wear Data Layer message bus shared between [WearDataLayerTransport]
 * and [DockLinkWearableListenerService] so paired watches & phones exchange Link RPCs even from background.
 */
object WearDataLayerBus {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val pendingResponses = ConcurrentHashMap<String, CompletableDeferred<LinkRpcResponse>>()

    @Volatile
    private var localAgent: LocalDeviceLinkAgent? = null

    fun registerAgent(agent: LocalDeviceLinkAgent) {
        localAgent = agent
    }

    fun handleIncomingMessage(context: Context, event: MessageEvent) {
        val raw = String(event.data, Charsets.UTF_8)
        when (event.path) {
            WEAR_LINK_RESP_PATH -> {
                val resp = LinkRpcResponse.fromJsonString(raw) ?: return
                pendingResponses.remove(resp.id)?.complete(resp)
            }
            WEAR_LINK_REQ_PATH -> {
                val req = LinkRpcRequest.fromJsonString(raw) ?: return
                val agent = localAgent ?: LocalDeviceLinkAgent(context.applicationContext).also { localAgent = it }
                scope.launch {
                    val resp = agent.handleRequest(req)
                    runCatching {
                        Wearable.getMessageClient(context.applicationContext)
                            .sendMessage(event.sourceNodeId, WEAR_LINK_RESP_PATH, resp.toJsonString().toByteArray(Charsets.UTF_8))
                    }
                }
            }
        }
    }
}

class DockLinkWearableListenerService : WearableListenerService() {
    override fun onMessageReceived(messageEvent: MessageEvent) {
        WearDataLayerBus.handleIncomingMessage(this, messageEvent)
    }
}

/**
 * Wear OS Data Layer transport (`NodeClient` + `MessageClient`) for paired Wear OS watch <-> phone control.
 * Protected by [GoogleApiAvailability] so GMS-less devices skip cleanly without crashing.
 */
class WearDataLayerTransport(
    context: Context,
    agent: LocalDeviceLinkAgent
) : MessageClient.OnMessageReceivedListener {

    private val appContext = context.applicationContext

    private val _peers = MutableStateFlow<List<DiscoveredLinkPeer>>(emptyList())
    val peers: StateFlow<List<DiscoveredLinkPeer>> = _peers.asStateFlow()

    private val _connectedNodeId = MutableStateFlow<String?>(null)
    val connectedNodeId: StateFlow<String?> = _connectedNodeId.asStateFlow()

    private val _connectedNodeName = MutableStateFlow<String?>(null)
    val connectedNodeName: StateFlow<String?> = _connectedNodeName.asStateFlow()

    private var listenerRegistered = false

    init {
        WearDataLayerBus.registerAgent(agent)
    }

    fun isAvailable(): Boolean = runCatching {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appContext) == ConnectionResult.SUCCESS
    }.getOrDefault(false)

    fun startListening() {
        if (!isAvailable() || listenerRegistered) return
        runCatching {
            Wearable.getMessageClient(appContext).addListener(this)
            listenerRegistered = true
        }
    }

    fun stopListening() {
        if (!listenerRegistered) return
        runCatching { Wearable.getMessageClient(appContext).removeListener(this) }
        listenerRegistered = false
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        WearDataLayerBus.handleIncomingMessage(appContext, messageEvent)
    }

    suspend fun refreshConnectedNodes(): List<DiscoveredLinkPeer> {
        if (!isAvailable()) {
            _peers.value = emptyList()
            return emptyList()
        }
        startListening()
        val nodes: List<Node> = suspendCancellableCoroutine { cont ->
            runCatching {
                Wearable.getNodeClient(appContext).connectedNodes
                    .addOnSuccessListener { list ->
                        if (cont.isActive) cont.resume(list ?: emptyList())
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(emptyList())
                    }
            }.onFailure {
                if (cont.isActive) cont.resume(emptyList())
            }
        }
        val mapped = nodes.map { node ->
            DiscoveredLinkPeer(
                id = "wear:${node.id}",
                name = node.displayName.ifBlank { "Wear OS Device" },
                transport = LinkTransportType.WEAR_DATA_LAYER,
                address = node.id,
                detail = if (node.isNearby) "Wear Data Layer • Nearby" else "Wear Data Layer • Cloud/Relay",
                isPlayServicesFree = false
            )
        }
        _peers.value = mapped
        return mapped
    }

    suspend fun connect(nodeId: String, displayName: String): Result<Unit> {
        if (!isAvailable()) return Result.failure(IllegalStateException("Wear Data Layer unavailable without Play Services"))
        startListening()
        _connectedNodeId.value = nodeId
        _connectedNodeName.value = displayName
        return sendRequest("ping", timeoutMs = 4_500L).map { }.onFailure {
            _connectedNodeId.value = null
            _connectedNodeName.value = null
        }
    }

    fun disconnect() {
        _connectedNodeId.value = null
        _connectedNodeName.value = null
    }

    suspend fun sendRequest(op: String, args: JSONObject = JSONObject(), timeoutMs: Long = 8_000L): Result<LinkRpcResponse> {
        if (!isAvailable()) return Result.failure(IllegalStateException("Wear Data Layer unavailable"))
        val nodeId = _connectedNodeId.value ?: return Result.failure(IllegalStateException("No Wear OS node selected"))

        val id = UUID.randomUUID().toString()
        val req = LinkRpcRequest(id = id, op = op, args = args)
        val deferred = CompletableDeferred<LinkRpcResponse>()
        WearDataLayerBus.pendingResponses[id] = deferred

        val sendOk = suspendCancellableCoroutine<Result<Unit>> { cont ->
            runCatching {
                Wearable.getMessageClient(appContext)
                    .sendMessage(nodeId, WEAR_LINK_REQ_PATH, req.toJsonString().toByteArray(Charsets.UTF_8))
                    .addOnSuccessListener { if (cont.isActive) cont.resume(Result.success(Unit)) }
                    .addOnFailureListener { err -> if (cont.isActive) cont.resume(Result.failure(err)) }
            }.onFailure { err ->
                if (cont.isActive) cont.resume(Result.failure(err))
            }
        }
        if (sendOk.isFailure) {
            WearDataLayerBus.pendingResponses.remove(id)
            return Result.failure(sendOk.exceptionOrNull() ?: IllegalStateException("Wear message failed"))
        }

        return try {
            val resp = withTimeout(timeoutMs) { deferred.await() }
            if (resp.ok) Result.success(resp) else Result.failure(IllegalStateException(resp.error.ifBlank { "Wear RPC failed" }))
        } catch (t: Throwable) {
            WearDataLayerBus.pendingResponses.remove(id)
            Result.failure(t)
        }
    }
}
