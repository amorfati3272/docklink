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

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.freerdp.freerdpcore.services.LibFreeRDP

/** X.224 is a reachability probe only. Native sessions are owned by the application. */
class FreeRdpSessionClient(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(FreeRdpSessionState())
    val state: StateFlow<FreeRdpSessionState> = _state.asStateFlow()

    data class Login(val host: String, val port: Int, val config: FreeRdpConfig, val fingerprint: String? = null)
    private val pending = MutableStateFlow<Login?>(null)
    val login = pending.asStateFlow()
    private val main = Handler(Looper.getMainLooper())
    private var active: LibFreeRDP.Listener? = null
    private var probeJob: Job? = null
    private val connectGen = AtomicLong(0L)
    private val probeGen = AtomicLong(0L)

    fun probeHost(
        rawHost: String,
        config: FreeRdpConfig,
        routeLabel: String = "",
        onLog: (String) -> Unit = {}
    ) {
        if (state.value.isConnected || state.value.isConnecting) return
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

    fun isNativeAvailable(): Boolean = LibFreeRDP.isNativeAvailable()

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
        probeGen.incrementAndGet()
        probeJob?.cancel()
        val endpoint = if (':' in host) "[$host]:$port" else "$host:$port"
        if (!LibFreeRDP.isNativeAvailable()) {
            val detail = "Built-in FreeRDP JNI library is not included in this build. Use Open App (Windows App / aFreeRDP) or Probe :$port."
            _state.value = FreeRdpSessionState(
                isNativeAvailable = false,
                endpoint = endpoint,
                routeLabel = routeLabel,
                statusDetail = "External RDP App required",
                error = detail
            )
            onLog("FREERDP: $detail")
            return
        }
        if (config.securityMode == RdpSecurityMode.RDP) {
            _state.value = FreeRdpSessionState(error = "Select NLA or TLS for embedded connections")
            return
        }
        _state.value = FreeRdpSessionState(
            isConnecting = true,
            isNativeAvailable = true,
            endpoint = endpoint,
            routeLabel = routeLabel,
            statusDetail = "Waiting for sign-in"
        )
        pending.value = Login(host, port, config.copy(password = ""))
        onLog("Requested embedded desktop at $endpoint")
    }

    fun signIn(request: Login, username: String, domain: String, password: String) {
        if (pending.value !== request || username.isBlank()) return
        pending.value = null
        val config = request.config
        val gen = connectGen.incrementAndGet()
        val target = if (':' in request.host) "[${request.host}]" else request.host
        val args = buildList {
            add("DockLink")
            add("/v:$target")
            add("/port:${request.port}")
            add("/u:${username.trim()}")
            if (domain.isNotBlank()) add("/d:${domain.trim()}")
            add("/p:$password")
            add(if (config.securityMode == RdpSecurityMode.TLS) "/sec:tls" else "/sec:nla")
            add("/gdi:sw")
            add("/kbd:unicode:on")
            add("/log-level:WARN")
            add("/size:1280x720")
            add("/bpp:${config.colorDepth.bpp}")
            add(if (config.fontSmoothing) "+fonts" else "-fonts")
            add(if (config.compression) "+compression" else "-compression")
            add("-clipboard")
            add(if (config.audioMode == RdpAudioMode.REMOTE) "/audio-mode:1" else "/audio-mode:2")
        }
        _state.update { it.copy(statusDetail = "Connecting to FreeRDP…", error = null) }
        val listener = object : LibFreeRDP.Listener {
            override fun connected(ready: Boolean) {
                main.post {
                    if (gen != connectGen.get()) return@post
                    _state.update { it.copy(isConnecting = !ready, isConnected = ready,
                        statusDetail = if (ready) "FreeRDP connected" else "Reconnecting…") }
                }
            }

            override fun ended(failure: String?, fingerprint: String?) {
                main.post {
                    if (gen != connectGen.get()) return@post
                    active = null
                    if (fingerprint != null) {
                        pending.value = request.copy(fingerprint = fingerprint, config =
                            config.copy(username = username, domain = domain))
                        _state.update { it.copy(isConnecting = true, isConnected = false,
                            statusDetail = "Verify server certificate") }
                    } else {
                        _state.update { it.copy(isConnecting = false, isConnected = false,
                            statusDetail = failure ?: "Disconnected", error = failure) }
                    }
                }
            }
        }
        active = listener
        LibFreeRDP.start(context, args.toTypedArray(), request.fingerprint, listener)
    }

    fun isInputReady() = state.value.isConnected

    // Never interpret free-form telemetry summaries as keystrokes.
    fun sendInputEvent(summary: String, onLog: (String) -> Unit = {}): Boolean {
        if (!isInputReady()) return false
        val vk = when (summary.lowercase()) {
            "enter" -> 13
            "escape", "esc" -> 27
            "tab" -> 9
            "backspace" -> 8
            else -> { onLog("Use the desktop input toolbar"); return false }
        }
        return LibFreeRDP.key(vk)
    }

    fun disconnect(onLog: (String) -> Unit = {}) {
        connectGen.incrementAndGet()
        pending.value = null
        active?.let { LibFreeRDP.stop(it) }
        active = null
        val wasActive = state.value.isConnected || state.value.isConnecting
        _state.update { it.copy(isConnecting = false, isConnected = false, statusDetail = "Disconnected") }
        if (wasActive) onLog("FreeRDP session disconnected")
    }

    fun release() {
        probeGen.incrementAndGet()
        probeJob?.cancel()
        probeJob = null
        disconnect()
        scope.cancel()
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
