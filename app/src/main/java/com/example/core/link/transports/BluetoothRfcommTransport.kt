package com.example.core.link.transports

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Completely offline Bluetooth Classic RFCOMM peer-to-peer transport.
 * Uses paired devices + custom DockLink SDP UUID ([DOCKLINK_RFCOMM_UUID]) so Link works
 * even with Wi-Fi, internet, Tailscale, and Play Services completely unavailable.
 */
class BluetoothRfcommTransport(
    context: Context,
    private val agent: LocalDeviceLinkAgent
) {
    private val appContext = context.applicationContext
    private val bluetoothManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _peers = MutableStateFlow<List<DiscoveredLinkPeer>>(emptyList())
    val peers: StateFlow<List<DiscoveredLinkPeer>> = _peers.asStateFlow()

    private val _connectedAddress = MutableStateFlow<String?>(null)
    val connectedAddress: StateFlow<String?> = _connectedAddress.asStateFlow()

    private val _connectedName = MutableStateFlow<String?>(null)
    val connectedName: StateFlow<String?> = _connectedName.asStateFlow()

    private var serverJob: Job? = null
    private var serverSocket: BluetoothServerSocket? = null

    @Volatile
    private var clientSocket: BluetoothSocket? = null
    @Volatile
    private var clientOut: DataOutputStream? = null
    private var clientReadJob: Job? = null
    private val clientWriteLock = Any()
    private val pendingResponses = ConcurrentHashMap<String, CompletableDeferred<LinkRpcResponse>>()

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    fun refreshPairedPeers(): List<DiscoveredLinkPeer> {
        val bt = adapter ?: return emptyList()
        if (!bt.isEnabled || !hasConnectPermission()) {
            _peers.value = emptyList()
            return emptyList()
        }
        val list = runCatching {
            bt.bondedDevices.orEmpty().map { dev ->
                val major = dev.bluetoothClass?.majorDeviceClass
                val kind = when (major) {
                    BluetoothClass.Device.Major.PHONE -> "Phone"
                    BluetoothClass.Device.Major.COMPUTER -> "PC/Tablet"
                    BluetoothClass.Device.Major.WEARABLE -> "Wearable"
                    else -> "Paired BT"
                }
                DiscoveredLinkPeer(
                    id = "rfcomm:${dev.address}",
                    name = dev.name?.ifBlank { dev.address } ?: dev.address,
                    transport = LinkTransportType.BT_RFCOMM,
                    address = dev.address,
                    detail = "$kind • ${dev.address} (Offline)",
                    isPlayServicesFree = true
                )
            }.sortedBy { it.name.lowercase() }
        }.getOrDefault(emptyList())
        _peers.value = list
        return list
    }

    @SuppressLint("MissingPermission")
    fun startServer() {
        val bt = adapter ?: return
        if (!bt.isEnabled || !hasConnectPermission()) return
        if (serverJob?.isActive == true) return

        serverJob = scope.launch {
            val ss = runCatching {
                bt.listenUsingRfcommWithServiceRecord("DockLinkLink", DOCKLINK_RFCOMM_UUID)
            }.getOrNull() ?: return@launch
            serverSocket = ss
            while (isActive) {
                val sock = runCatching { ss.accept() }.getOrNull() ?: break
                launch { handleIncomingRfcommSocket(sock) }
            }
        }
    }

    fun stopServer() {
        serverJob?.cancel()
        serverJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(address: String): Result<Unit> = withContext(Dispatchers.IO) {
        val bt = adapter ?: return@withContext Result.failure(IllegalStateException("Bluetooth hardware unavailable"))
        if (!bt.isEnabled) return@withContext Result.failure(IllegalStateException("Turn on Bluetooth first"))
        if (!hasConnectPermission()) return@withContext Result.failure(IllegalStateException("Grant Nearby Devices / Bluetooth permission"))

        runCatching {
            disconnect()
            val device = bt.getRemoteDevice(address.trim())
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
            ) {
                runCatching { bt.cancelDiscovery() }
            }
            val sock = device.createRfcommSocketToServiceRecord(DOCKLINK_RFCOMM_UUID)
            sock.connect()
            val out = DataOutputStream(BufferedOutputStream(sock.outputStream))
            val input = DataInputStream(BufferedInputStream(sock.inputStream))
            clientSocket = sock
            clientOut = out
            _connectedAddress.value = device.address
            _connectedName.value = device.name ?: device.address

            clientReadJob = scope.launch {
                try {
                    while (isActive && sock.isConnected) {
                        val json = LinkTcpChannel.readFramedUtf8(input) ?: break
                        val resp = LinkRpcResponse.fromJsonString(json) ?: continue
                        pendingResponses.remove(resp.id)?.complete(resp)
                    }
                } catch (_: Throwable) {
                } finally {
                    _connectedAddress.value = null
                    _connectedName.value = null
                    failAllPending("BT RFCOMM disconnected")
                }
            }
        }
    }

    fun disconnect() {
        clientReadJob?.cancel()
        clientReadJob = null
        runCatching { clientSocket?.close() }
        clientSocket = null
        clientOut = null
        _connectedAddress.value = null
        _connectedName.value = null
        failAllPending("Disconnected")
    }

    suspend fun sendRequest(op: String, args: JSONObject = JSONObject(), timeoutMs: Long = 9_000L): Result<LinkRpcResponse> {
        val out = clientOut ?: return Result.failure(IllegalStateException("RFCOMM not connected"))
        if (clientSocket?.isConnected != true) return Result.failure(IllegalStateException("RFCOMM socket closed"))

        val id = UUID.randomUUID().toString()
        val req = LinkRpcRequest(id = id, op = op, args = args)
        val deferred = CompletableDeferred<LinkRpcResponse>()
        pendingResponses[id] = deferred

        return try {
            withContext(Dispatchers.IO) {
                synchronized(clientWriteLock) {
                    LinkTcpChannel.writeFramedUtf8(out, req.toJsonString())
                }
            }
            val resp = withTimeout(timeoutMs) { deferred.await() }
            if (resp.ok) Result.success(resp) else Result.failure(IllegalStateException(resp.error.ifBlank { "RFCOMM RPC error" }))
        } catch (t: Throwable) {
            pendingResponses.remove(id)
            Result.failure(t)
        }
    }

    private suspend fun handleIncomingRfcommSocket(sock: BluetoothSocket) {
        sock.use { s ->
            val input = DataInputStream(BufferedInputStream(s.inputStream))
            val out = DataOutputStream(BufferedOutputStream(s.outputStream))
            val lock = Any()
            while (scope.isActive && s.isConnected) {
                val json = runCatching { LinkTcpChannel.readFramedUtf8(input) }.getOrNull() ?: break
                val req = LinkRpcRequest.fromJsonString(json) ?: continue
                val resp = agent.handleRequest(req)
                runCatching {
                    synchronized(lock) {
                        LinkTcpChannel.writeFramedUtf8(out, resp.toJsonString())
                    }
                }.onFailure { break }
            }
        }
    }

    private fun failAllPending(reason: String) {
        pendingResponses.keys.toList().forEach { k ->
            pendingResponses.remove(k)?.complete(LinkRpcResponse(id = k, ok = false, error = reason))
        }
    }
}
