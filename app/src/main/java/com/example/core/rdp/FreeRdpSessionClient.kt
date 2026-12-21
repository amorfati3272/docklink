package com.example.core.rdp

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Pure-Kotlin FreeRDP / X.224 (MS-RDPBCGR) handshake probe and session manager.
 * Performs a real TCP connection to port 3389 and sends a valid TPKT + X.224 Connection Request
 * PDU (`TYPE_RDP_NEG_REQ`), decoding the server's `TYPE_RDP_NEG_RSP` (Standard RDP / TLS / NLA).
 */
class FreeRdpSessionClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(FreeRdpSessionState())
    val state: StateFlow<FreeRdpSessionState> = _state.asStateFlow()

    @Volatile
    private var activeSocket: Socket? = null
    private var connectJob: Job? = null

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
        _state.update {
            it.copy(
                isProbing = true,
                endpoint = "$host:$port",
                routeLabel = routeLabel,
                error = null,
                statusDetail = "Probing RDP $host:$port…"
            )
        }
        scope.launch {
            performX224Handshake(host, port, config.securityMode.requestedProtocols)
                .onSuccess { res ->
                    _state.update {
                        it.copy(
                            isProbing = false,
                            negotiatedProtocol = res.protocolLabel,
                            latencyMs = res.latencyMs,
                            statusDetail = "RDP Ready · ${res.protocolLabel} · ${res.latencyMs}ms",
                            error = null
                        )
                    }
                    onLog("FreeRDP probe OK: $host:$port (${res.protocolLabel}, ${res.latencyMs}ms)")
                }
                .onFailure { err ->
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
            runCatching {
                val socket = Socket().apply {
                    tcpNoDelay = true
                    soTimeout = 8_000
                    connect(InetSocketAddress(host, port), 5_000)
                }
                activeSocket = socket
                val req = buildX224NegRequest(config.securityMode.requestedProtocols)
                socket.getOutputStream().write(req)
                socket.getOutputStream().flush()
                val inp = BufferedInputStream(socket.getInputStream())
                val resp = ByteArray(19)
                val n = inp.read(resp)
                val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                val proto = decodeNegResponse(resp, n)
                proto to latency
            }.onSuccess { (proto, latency) ->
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
                runCatching { activeSocket?.close() }
                activeSocket = null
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
        }
    }

    fun disconnect(onLog: (String) -> Unit = {}) {
        connectJob?.cancel()
        connectJob = null
        val wasActive = _state.value.isConnected || _state.value.isConnecting
        runCatching { activeSocket?.close() }
        activeSocket = null
        _state.update {
            it.copy(
                isConnecting = false,
                isConnected = false,
                statusDetail = "Disconnected"
            )
        }
        if (wasActive) onLog("FreeRDP session disconnected")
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
        // TPKT Header
        out[i++] = 0x03; out[i++] = 0x00
        out[i++] = ((tpktLen shr 8) and 0xFF).toByte()
        out[i++] = (tpktLen and 0xFF).toByte()
        // X.224 Connection Request
        out[i++] = x224Len.toByte()
        out[i++] = 0xE0.toByte() // CR TPDU
        out[i++] = 0x00; out[i++] = 0x00 // dst-ref
        out[i++] = 0x00; out[i++] = 0x00 // src-ref
        out[i++] = 0x00 // class 0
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

    private fun parseHostPort(rawHost: String, defaultPort: Int): Pair<String, Int> {
        val clean = rawHost.trim().removePrefix("rdp://").substringBefore('/')
        val idx = clean.lastIndexOf(':')
        return if (idx > 0 && !clean.endsWith("]")) {
            val h = clean.substring(0, idx).trim()
            val p = clean.substring(idx + 1).trim().toIntOrNull() ?: defaultPort
            h to p.coerceIn(1, 65535)
        } else {
            clean to defaultPort.coerceIn(1, 65535)
        }
    }
}
