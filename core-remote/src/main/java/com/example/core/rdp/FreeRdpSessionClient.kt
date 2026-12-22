package com.example.core.rdp

import com.example.core.network.NetworkEndpointUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicLong

/**
 * Pure-Kotlin FreeRDP / X.224 (MS-RDPBCGR) handshake probe and session manager.
 * Performs a real TCP connection to port 3389 and sends a valid TPKT + X.224 Connection Request
 * PDU (`TYPE_RDP_NEG_REQ`), decoding the server's `TYPE_RDP_NEG_RSP` (Standard RDP / TLS / NLA).
 */
class FreeRdpSessionClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(FreeRdpSessionState())
    val state: StateFlow<FreeRdpSessionState> = _state.asStateFlow()

    private val socketLock = Any()
    @Volatile
    private var activeSocket: Socket? = null
    private var connectJob: Job? = null
    private var probeJob: Job? = null
    private val connectGen = AtomicLong(0L)
    private val probeGen = AtomicLong(0L)

    fun probeHost(
        rawHost: String,
        config: FreeRdpConfig,
        routeLabel: String = "",
        onLog: (String) -> Unit = {}
    ) {
        val (host, port) = parseHostPort(rawHost, config.port)
        if (host.isBlank()) {
            _state.update { it.copy(error = "Enter a Windows RD host IP or hostname") }
            return
        }
        probeJob?.cancel()
        val gen = probeGen.incrementAndGet()
        _state.update {
            it.copy(
                isProbing = true,
                endpoint = "$host:$port",
                routeLabel = routeLabel,
                error = null,
                statusDetail = "Probing RDP $host:$port…"
            )
        }
        probeJob = scope.launch {
            try {
                val res = performX224Handshake(host, port, config.securityMode.requestedProtocols)
                val failure = res.exceptionOrNull()
                if (failure is CancellationException) throw failure
                if (gen != probeGen.get()) return@launch
                res.onSuccess { info ->
                    _state.update {
                        it.copy(
                            isProbing = false,
                            negotiatedProtocol = info.protocolLabel,
                            latencyMs = info.latencyMs,
                            statusDetail = "RDP Ready · ${info.protocolLabel} · ${info.latencyMs}ms",
                            error = null
                        )
                    }
                    onLog("FreeRDP probe OK: $host:$port (${info.protocolLabel}, ${info.latencyMs}ms)")
                }.onFailure { err ->
                    _state.update {
                        it.copy(
                            isProbing = false,
                            latencyMs = null,
                            statusDetail = "Unreachable",
                            error = err.message ?: "Unable to reach Windows RD host"
                        )
                    }
                    onLog("FreeRDP probe failed: $host:$port (${err.message})")
                }
            } catch (ce: CancellationException) {
                if (gen == probeGen.get()) {
                    _state.update { it.copy(isProbing = false) }
                }
                throw ce
            }
        }
    }

    fun connect(
        rawHost: String,
        config: FreeRdpConfig,
        routeLabel: String = "",
        onLog: (String) -> Unit = {}
    ) {
        disconnect()
        val (host, port) = parseHostPort(rawHost, config.port)
        if (host.isBlank()) {
            _state.update { it.copy(error = "Enter a Windows RD host IP or hostname") }
            return
        }
        val gen = connectGen.incrementAndGet()
        _state.update {
            it.copy(
                isConnecting = true,
                isConnected = false,
                endpoint = "$host:$port",
                routeLabel = routeLabel,
                error = null,
                statusDetail = "Negotiating FreeRDP $host:$port…"
            )
        }
        connectJob = scope.launch {
            val start = System.currentTimeMillis()
            try {
                val res = runCatching {
                    val socket = Socket()
                    synchronized(socketLock) {
                        if (gen != connectGen.get()) {
                            runCatching { socket.close() }
                            throw CancellationException("Superseded FreeRDP connect")
                        }
                        runCatching { activeSocket?.close() }
                        activeSocket = socket
                    }
                    socket.tcpNoDelay = true
                    socket.soTimeout = 8_000
                    socket.connect(InetSocketAddress(host, port), 5_000)
                    val req = buildX224NegRequest(config.securityMode.requestedProtocols)
                    socket.getOutputStream().write(req)
                    socket.getOutputStream().flush()
                    val inp = BufferedInputStream(socket.getInputStream())
                    val resp = ByteArray(19)
                    val n = inp.read(resp)
                    val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                    val proto = decodeNegResponse(resp, n)
                    proto to latency
                }
                val failure = res.exceptionOrNull()
                if (failure is CancellationException) throw failure
                if (gen != connectGen.get()) return@launch
                res.onSuccess { (proto, latency) ->
                    _state.value = FreeRdpSessionState(
                        isConnecting = false,
                        isConnected = true,
                        endpoint = "$host:$port",
                        routeLabel = routeLabel,
                        negotiatedProtocol = proto,
                        latencyMs = latency,
                        statusDetail = "FreeRDP Connected · $proto · ${config.colorDepth.label} · ${latency}ms",
                        error = null
                    )
                    onLog("FreeRDP connected to $host:$port ($proto, ${latency}ms)")
                }.onFailure { err ->
                    closeActiveSocket()
                    _state.value = FreeRdpSessionState(
                        isConnecting = false,
                        isConnected = false,
                        endpoint = "$host:$port",
                        routeLabel = routeLabel,
                        statusDetail = "Connection failed",
                        error = err.message ?: "FreeRDP connection failed"
                    )
                    onLog("FreeRDP connect failed: $host:$port (${err.message})")
                }
            } catch (ce: CancellationException) {
                closeActiveSocket()
                throw ce
            }
        }
    }

    /** Pure X.224 handshake does not carry encrypted RDP Fast-Path input without native FreeRDP JNI. */
    fun isInputReady(): Boolean = false

    fun sendInputEvent(summary: String, onLog: (String) -> Unit = {}): Boolean {
        onLog("FreeRDP input requires native FreeRDP session ($summary) — use BT HID or VNC.")
        return false
    }

    fun disconnect(onLog: (String) -> Unit = {}) {
        connectGen.incrementAndGet()
        connectJob?.cancel()
        connectJob = null
        val wasActive = _state.value.isConnected || _state.value.isConnecting
        closeActiveSocket()
        _state.update {
            it.copy(
                isConnecting = false,
                isConnected = false,
                statusDetail = "Disconnected"
            )
        }
        if (wasActive) onLog("FreeRDP session disconnected")
    }

    fun release() {
        probeGen.incrementAndGet()
        probeJob?.cancel()
        probeJob = null
        disconnect()
        scope.cancel()
    }

    private fun closeActiveSocket() {
        synchronized(socketLock) {
            runCatching { activeSocket?.close() }
            activeSocket = null
        }
    }

    private data class HandshakeResult(val protocolLabel: String, val latencyMs: Long)

    private fun performX224Handshake(host: String, port: Int, requestedProtocols: Int): Result<HandshakeResult> =
        runCatching {
            val start = System.currentTimeMillis()
            Socket().use { socket ->
                socket.tcpNoDelay = true
                socket.soTimeout = 4_000
                socket.connect(InetSocketAddress(host, port), 4_000)
                val req = buildX224NegRequest(requestedProtocols)
                socket.getOutputStream().write(req)
                socket.getOutputStream().flush()
                val inp = BufferedInputStream(socket.getInputStream())
                val resp = ByteArray(19)
                val n = inp.read(resp)
                val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                HandshakeResult(decodeNegResponse(resp, n), latency)
            }
        }

    private fun buildX224NegRequest(requestedProtocols: Int): ByteArray {
        val cookie = "Cookie: mstshash=docklink\r\n".toByteArray(Charsets.US_ASCII)
        val rdpNegReq = byteArrayOf(
            0x01, 0x00, 0x08, 0x00,
            requestedProtocols.toByte(), 0x00, 0x00, 0x00
        )
        val x224Len = 6 + cookie.size + rdpNegReq.size
        val tpktLen = 4 + 1 + x224Len
        val out = ByteArray(tpktLen)
        var i = 0
        out[i++] = 0x03; out[i++] = 0x00
        out[i++] = ((tpktLen shr 8) and 0xFF).toByte()
        out[i++] = (tpktLen and 0xFF).toByte()
        out[i++] = x224Len.toByte()
        out[i++] = 0xE0.toByte()
        out[i++] = 0x00; out[i++] = 0x00
        out[i++] = 0x00; out[i++] = 0x00
        out[i++] = 0x00
        System.arraycopy(cookie, 0, out, i, cookie.size); i += cookie.size
        System.arraycopy(rdpNegReq, 0, out, i, rdpNegReq.size)
        return out
    }

    private fun decodeNegResponse(resp: ByteArray, length: Int): String {
        if (length < 11 || resp[0] != 0x03.toByte()) return "TCP Open"
        if (length >= 19 && resp[11] == 0x02.toByte()) {
            val selected = resp[15].toInt() and 0xFF
            return when {
                (selected and 0x02) != 0 -> "NLA (CredSSP)"
                (selected and 0x01) != 0 -> "TLS"
                else -> "Standard RDP"
            }
        }
        if (length >= 19 && resp[11] == 0x03.toByte()) {
            val code = resp[15].toInt() and 0xFF
            return "Neg Failure (#$code)"
        }
        return "X.224 Confirm"
    }

    private fun parseHostPort(rawHost: String, defaultPort: Int): Pair<String, Int> =
        NetworkEndpointUtils.parseHostPort(rawHost, defaultPort)
}
