package com.example.core.link.transports

import android.content.Context
import android.os.Build
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

data class PendingNearbyConnection(
    val endpointId: String,
    val endpointName: String,
    val authDigits: String
)

/**
 * Google Nearby Connections transport (Wi-Fi Direct / Bluetooth / BLE automatic zero-IP P2P).
 * Guards all Play Services access with [GoogleApiAvailability] so GMS-less devices never crash.
 *
 * Security: only auto-accepts outbound user-initiated connections or previously trusted peers;
 * unsolicited incoming connections require explicit approval via [acceptIncomingConnection].
 */
class NearbyConnectionsTransport(
    context: Context,
    private val agent: LocalDeviceLinkAgent,
    private val securityPolicy: LinkSecurityPolicy = agent.securityPolicy
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _peers = MutableStateFlow<List<DiscoveredLinkPeer>>(emptyList())
    val peers: StateFlow<List<DiscoveredLinkPeer>> = _peers.asStateFlow()

    private val _connectedEndpointId = MutableStateFlow<String?>(null)
    val connectedEndpointId: StateFlow<String?> = _connectedEndpointId.asStateFlow()

    private val _connectedPeerName = MutableStateFlow<String?>(null)
    val connectedPeerName: StateFlow<String?> = _connectedPeerName.asStateFlow()

    private val _pendingIncomingConnection = MutableStateFlow<PendingNearbyConnection?>(null)
    val pendingIncomingConnection: StateFlow<PendingNearbyConnection?> = _pendingIncomingConnection.asStateFlow()

    private val _isAdvertising = MutableStateFlow(false)
    val isAdvertising: StateFlow<Boolean> = _isAdvertising.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    private val endpointNames = ConcurrentHashMap<String, String>()
    private val pendingResponses = ConcurrentHashMap<String, CompletableDeferred<LinkRpcResponse>>()
    private var pendingConnectDeferred: CompletableDeferred<Result<Unit>>? = null

    @Volatile
    private var outboundTargetEndpointId: String? = null

    fun isPlayServicesAvailable(): Boolean = runCatching {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appContext) == ConnectionResult.SUCCESS
    }.getOrDefault(false)

    private fun clientOrNull(): ConnectionsClient? {
        if (!isPlayServicesAvailable()) return null
        return runCatching { Nearby.getConnectionsClient(appContext) }.getOrNull()
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            if (payload.type != Payload.Type.BYTES) return
            val bytes = payload.asBytes() ?: return
            val raw = String(bytes, Charsets.UTF_8)

            // Check if this is an RPC response to one of our outgoing requests
            val resp = LinkRpcResponse.fromJsonString(raw)
            if (resp != null && !JSONObject(raw).has("op")) {
                pendingResponses.remove(resp.id)?.complete(resp)
                return
            }

            // Otherwise treat as incoming RPC request for LocalDeviceLinkAgent
            val req = LinkRpcRequest.fromJsonString(raw) ?: return
            scope.launch {
                val outResp = agent.handleRequest(req)
                val outPayload = Payload.fromBytes(outResp.toJsonString().toByteArray(Charsets.UTF_8))
                runCatching { clientOrNull()?.sendPayload(endpointId, outPayload) }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) = Unit
    }

    private val lifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, connectionInfo: ConnectionInfo) {
            endpointNames[endpointId] = connectionInfo.endpointName
            val trustKey = "nearby:${connectionInfo.endpointName}"
            val isOutboundInitiated = outboundTargetEndpointId == endpointId
            val isAlreadyTrusted = securityPolicy.isTrustedPeer(trustKey)

            if (isOutboundInitiated || isAlreadyTrusted) {
                runCatching {
                    clientOrNull()?.acceptConnection(endpointId, payloadCallback)
                }.onFailure { err ->
                    pendingConnectDeferred?.complete(Result.failure(err))
                    pendingConnectDeferred = null
                }
            } else {
                // Hold unsolicited incoming peer for explicit user approval with verification digits
                _pendingIncomingConnection.value = PendingNearbyConnection(
                    endpointId = endpointId,
                    endpointName = connectionInfo.endpointName.removePrefix("DockLink-").ifBlank { connectionInfo.endpointName },
                    authDigits = connectionInfo.authenticationDigits
                )
            }
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            if (outboundTargetEndpointId == endpointId) {
                outboundTargetEndpointId = null
            }
            if (_pendingIncomingConnection.value?.endpointId == endpointId) {
                _pendingIncomingConnection.value = null
            }
            if (result.status.statusCode == ConnectionsStatusCodes.STATUS_OK) {
                val rawName = endpointNames[endpointId] ?: "Nearby Peer"
                securityPolicy.markPeerTrusted("nearby:$rawName")
                _connectedEndpointId.value = endpointId
                _connectedPeerName.value = rawName
                pendingConnectDeferred?.complete(Result.success(Unit))
                pendingConnectDeferred = null
            } else {
                val msg = "Nearby connection failed (${result.status.statusMessage ?: result.status.statusCode})"
                pendingConnectDeferred?.complete(Result.failure(IllegalStateException(msg)))
                pendingConnectDeferred = null
            }
        }

        override fun onDisconnected(endpointId: String) {
            if (_connectedEndpointId.value == endpointId) {
                _connectedEndpointId.value = null
                _connectedPeerName.value = null
            }
            if (_pendingIncomingConnection.value?.endpointId == endpointId) {
                _pendingIncomingConnection.value = null
            }
            failAllPending("Nearby peer disconnected")
        }
    }

    fun acceptIncomingConnection(rememberPeer: Boolean = true) {
        val pending = _pendingIncomingConnection.value ?: return
        _pendingIncomingConnection.value = null
        if (rememberPeer) {
            val rawName = endpointNames[pending.endpointId] ?: pending.endpointName
            securityPolicy.markPeerTrusted("nearby:$rawName")
        }
        runCatching { clientOrNull()?.acceptConnection(pending.endpointId, payloadCallback) }
    }

    fun rejectIncomingConnection() {
        val pending = _pendingIncomingConnection.value ?: return
        _pendingIncomingConnection.value = null
        runCatching { clientOrNull()?.rejectConnection(pending.endpointId) }
    }

    private val discoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            endpointNames[endpointId] = info.endpointName
            val cleanName = info.endpointName.removePrefix("DockLink-").ifBlank { info.endpointName }
            val peer = DiscoveredLinkPeer(
                id = "nearby:$endpointId",
                name = cleanName,
                transport = LinkTransportType.NEARBY,
                address = endpointId,
                detail = "Nearby P2P • $endpointId",
                isPlayServicesFree = false
            )
            _peers.update { list -> list.filterNot { it.id == peer.id } + peer }
        }

        override fun onEndpointLost(endpointId: String) {
            _peers.update { list -> list.filterNot { it.address == endpointId } }
        }
    }

    fun startAdvertising(localName: String = "DockLink-${Build.MODEL}") {
        val client = clientOrNull() ?: return
        if (_isAdvertising.value) return
        val options = AdvertisingOptions.Builder()
            .setStrategy(Strategy.P2P_STAR)
            .build()
        client.startAdvertising(localName, NEARBY_SERVICE_ID, lifecycleCallback, options)
            .addOnSuccessListener { _isAdvertising.value = true }
            .addOnFailureListener { _isAdvertising.value = false }
    }

    fun stopAdvertising() {
        runCatching { clientOrNull()?.stopAdvertising() }
        _isAdvertising.value = false
    }

    fun startDiscovery(): Result<Unit> {
        val client = clientOrNull()
            ?: return Result.failure(IllegalStateException("Google Play Services unavailable"))
        if (_isDiscovering.value) return Result.success(Unit)
        _peers.value = emptyList()
        val options = DiscoveryOptions.Builder()
            .setStrategy(Strategy.P2P_STAR)
            .build()
        client.startDiscovery(NEARBY_SERVICE_ID, discoveryCallback, options)
            .addOnSuccessListener { _isDiscovering.value = true }
            .addOnFailureListener { _isDiscovering.value = false }
        return Result.success(Unit)
    }

    fun stopDiscovery() {
        runCatching { clientOrNull()?.stopDiscovery() }
        _isDiscovering.value = false
    }

    suspend fun connect(endpointId: String, localName: String = "DockLink-${Build.MODEL}"): Result<Unit> {
        val client = clientOrNull()
            ?: return Result.failure(IllegalStateException("Google Play Services unavailable"))
        val existing = _connectedEndpointId.value
        if (existing == endpointId) return Result.success(Unit)
        if (existing != null) disconnect()

        val deferred = CompletableDeferred<Result<Unit>>()
        pendingConnectDeferred = deferred
        outboundTargetEndpointId = endpointId

        val taskRes = suspendCancellableCoroutine<Result<Unit>> { cont ->
            client.requestConnection(localName, endpointId, lifecycleCallback)
                .addOnSuccessListener {
                    if (cont.isActive) cont.resume(Result.success(Unit))
                }
                .addOnFailureListener { err ->
                    if (cont.isActive) cont.resume(Result.failure(err))
                }
        }
        if (taskRes.isFailure) {
            outboundTargetEndpointId = null
            pendingConnectDeferred = null
            return taskRes
        }

        return runCatching {
            withTimeout(15_000L) { deferred.await() }
        }.getOrElse { err ->
            outboundTargetEndpointId = null
            pendingConnectDeferred = null
            Result.failure(err)
        }
    }

    fun disconnect() {
        val ep = _connectedEndpointId.value
        if (ep != null) {
            runCatching { clientOrNull()?.disconnectFromEndpoint(ep) }
        }
        outboundTargetEndpointId = null
        _pendingIncomingConnection.value = null
        _connectedEndpointId.value = null
        _connectedPeerName.value = null
        failAllPending("Nearby disconnected")
    }

    suspend fun sendRequest(op: String, args: JSONObject = JSONObject(), timeoutMs: Long = 8_000L): Result<LinkRpcResponse> {
        val client = clientOrNull() ?: return Result.failure(IllegalStateException("Play Services unavailable"))
        val endpoint = _connectedEndpointId.value ?: return Result.failure(IllegalStateException("No Nearby peer connected"))

        val id = UUID.randomUUID().toString()
        val req = LinkRpcRequest(id = id, op = op, args = args)
        val deferred = CompletableDeferred<LinkRpcResponse>()
        pendingResponses[id] = deferred

        val sendResult = suspendCancellableCoroutine<Result<Unit>> { cont ->
            val payload = Payload.fromBytes(req.toJsonString().toByteArray(Charsets.UTF_8))
            client.sendPayload(endpoint, payload)
                .addOnSuccessListener { if (cont.isActive) cont.resume(Result.success(Unit)) }
                .addOnFailureListener { err -> if (cont.isActive) cont.resume(Result.failure(err)) }
        }
        if (sendResult.isFailure) {
            pendingResponses.remove(id)
            return Result.failure(sendResult.exceptionOrNull() ?: IllegalStateException("Send failed"))
        }

        return try {
            val resp = withTimeout(timeoutMs) { deferred.await() }
            if (resp.ok) Result.success(resp) else Result.failure(IllegalStateException(resp.error.ifBlank { "Nearby RPC failed" }))
        } catch (t: Throwable) {
            pendingResponses.remove(id)
            Result.failure(t)
        }
    }

    fun stopAll() {
        stopDiscovery()
        stopAdvertising()
        runCatching { clientOrNull()?.stopAllEndpoints() }
        outboundTargetEndpointId = null
        _pendingIncomingConnection.value = null
        _connectedEndpointId.value = null
        _connectedPeerName.value = null
        failAllPending("Stopped")
    }

    fun release() {
        stopAll()
        scope.cancel()
    }

    private fun failAllPending(reason: String) {
        pendingResponses.keys.toList().forEach { k ->
            pendingResponses.remove(k)?.complete(LinkRpcResponse(id = k, ok = false, error = reason))
        }
    }
}
