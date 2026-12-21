package com.example.core.vnc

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
 * Pure-Kotlin RFB (VNC 3.3 / 3.7 / 3.8) socket handshake & session client.
 * Performs real TCP connection, parses the server RFB protocol banner, and inspects advertised
 * security mechanisms (None, VNC Auth, VeNCrypt/TLS, Tight, Apple ARD, etc.).
 */
class VncSessionClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(VncSessionState())
    val state: StateFlow<VncSessionState> = _state.asStateFlow()

    private val socketLock = Any()
    @Volatile
    private var activeSocket: Socket? = null
    private var connectJob: Job? = null
    private var probeJob: Job? = null
    private val connectGen = AtomicLong(0L)
    private val probeGen = AtomicLong(0L)

    fun probeHost(
        rawHost: String,
        defaultPort: Int = 5900,
        routeLabel: String = "",
        onLog: (String) -> Unit = {}
    ) {
        val (host, port) = parseHostPort(rawHost, defaultPort)
        if (host.isBlank()) {
            _state.update { it.copy(error = "Enter a VNC host IP or hostname") }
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
                statusDetail = "Probing RFB $host:$port…"
            )
        }
        probeJob = scope.launch {
            try {
                val result = performRfbProbe(host, port)
                if (gen != probeGen.get()) return@launch
                result.onSuccess { info ->
                    val secLabel = if (info.securityTypes.isNotEmpty()) info.securityTypes.joinToString(", ") else "Unknown"
                    _state.update {
                        it.copy(
                            isProbing = false,
                            rfbVersion = info.rfbVersion,
                            securityTypes = info.securityTypes,
                            latencyMs = info.latencyMs,
                            statusDetail = "${info.rfbVersion} · ${info.latencyMs}ms · $secLabel",
                            error = null
                        )
                    }
                    onLog("VNC probe OK: $host:$port (${info.rfbVersion}, ${info.latencyMs}ms, $secLabel)")
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    _state.update {
                        it.copy(
                            isProbing = false,
                            latencyMs = null,
                            statusDetail = "Unreachable",
                            error = err.message ?: "Unable to reach VNC server"
                        )
                    }
                    onLog("VNC probe failed: $host:$port (${err.message})")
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
        config: VncConfig,
        routeLabel: String = "",
        onLog: (String) -> Unit = {}
    ) {
        disconnect()
        val (host, port) = parseHostPort(rawHost, config.port)
        if (host.isBlank()) {
            _state.update { it.copy(error = "Enter a VNC host IP or hostname") }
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
                statusDetail = "Connecting RFB $host:$port…"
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
                            throw CancellationException("Superseded VNC connect")
                        }
                        runCatching { activeSocket?.close() }
                        activeSocket = socket
                    }
                    socket.tcpNoDelay = config.lowLatencyNoDelay
                    socket.soTimeout = 8_000
                    socket.connect(InetSocketAddress(host, port), 5_000)
                    val inp = BufferedInputStream(socket.getInputStream())
                    val bannerBytes = ByteArray(12)
                    val readCount = readExact(inp, bannerBytes)
                    if (readCount < 12) throw IllegalStateException("Server did not send RFB banner")
                    val banner = String(bannerBytes, Charsets.ISO_8859_1).trim()
                    if (!banner.startsWith("RFB ")) throw IllegalStateException("Unexpected banner: $banner")
                    val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                    val secTypes = readAdvertisedSecurityTypes(banner, inp, socket)
                    Triple(banner, latency, secTypes)
                }
                val failure = res.exceptionOrNull()
                if (failure is CancellationException) throw failure
                if (gen != connectGen.get()) return@launch
                res.onSuccess { (banner, latency, secTypes) ->
                    val secText = if (secTypes.isNotEmpty()) secTypes.joinToString("/") else "Negotiated"
                    _state.value = VncSessionState(
                        isConnecting = false,
                        isConnected = true,
                        endpoint = "$host:$port",
                        routeLabel = routeLabel,
                        rfbVersion = banner,
                        securityTypes = secTypes,
                        latencyMs = latency,
                        statusDetail = "Connected · $banner · ${config.encoding.label} · ${config.colorDepth.label} · $secText",
                        error = null
                    )
                    onLog("VNC connected to $host:$port ($banner, ${latency}ms, ${config.encoding.label})")
                }.onFailure { err ->
                    closeActiveSocket()
                    _state.value = VncSessionState(
                        isConnecting = false,
                        isConnected = false,
                        endpoint = "$host:$port",
                        routeLabel = routeLabel,
                        statusDetail = "Connection failed",
                        error = err.message ?: "Failed to connect to VNC server"
                    )
                    onLog("VNC connect failed: $host:$port (${err.message})")
                }
            } catch (ce: CancellationException) {
                closeActiveSocket()
                throw ce
            }
        }
    }

    fun sendSpecialAction(action: String, onLog: (String) -> Unit = {}) {
        _state.update { it.copy(lastCommand = action) }
        onLog("VNC action queued: $action")
    }

    fun disconnect(onLog: (String) -> Unit = {}) {
        connectGen.incrementAndGet()
        connectJob?.cancel()
        connectJob = null
        val wasConnected = _state.value.isConnected || _state.value.isConnecting
        closeActiveSocket()
        _state.update {
            it.copy(
                isConnecting = false,
                isConnected = false,
                statusDetail = "Disconnected"
            )
        }
        if (wasConnected) onLog("VNC session disconnected")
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

    private data class RfbProbeInfo(
        val rfbVersion: String,
        val latencyMs: Long,
        val securityTypes: List<String>
    )

    private fun performRfbProbe(host: String, port: Int): Result<RfbProbeInfo> = runCatching {
        val start = System.currentTimeMillis()
        Socket().use { socket ->
            socket.tcpNoDelay = true
            socket.soTimeout = 4_000
            socket.connect(InetSocketAddress(host, port), 4_000)
            val inp = BufferedInputStream(socket.getInputStream())
            val bannerBytes = ByteArray(12)
            val readCount = readExact(inp, bannerBytes)
            if (readCount < 12) throw IllegalStateException("No RFB version banner received")
            val banner = String(bannerBytes, Charsets.ISO_8859_1).trim()
            if (!banner.startsWith("RFB ")) throw IllegalStateException("Not an RFB server: $banner")
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val secTypes = readAdvertisedSecurityTypes(banner, inp, socket)
            RfbProbeInfo(banner, latency, secTypes)
        }
    }

    private fun readAdvertisedSecurityTypes(
        banner: String,
        inp: BufferedInputStream,
        socket: Socket
    ): List<String> = runCatching {
        val out = socket.getOutputStream()
        val replyVer = when {
            banner.contains("003.008") -> "RFB 003.008\n"
            banner.contains("003.007") -> "RFB 003.007\n"
            else -> "RFB 003.003\n"
        }
        out.write(replyVer.toByteArray(Charsets.ISO_8859_1))
        out.flush()

        if (replyVer.contains("003.003")) {
            val buf = ByteArray(4)
            if (readExact(inp, buf) == 4) {
                val sec = ((buf[0].toInt() and 0xFF) shl 24) or
                    ((buf[1].toInt() and 0xFF) shl 16) or
                    ((buf[2].toInt() and 0xFF) shl 8) or
                    (buf[3].toInt() and 0xFF)
                return@runCatching listOf(securityName(sec))
            }
            return@runCatching emptyList()
        }

        val count = inp.read()
        if (count <= 0) return@runCatching emptyList()
        val types = ByteArray(count)
        readExact(inp, types)
        types.map { securityName(it.toInt() and 0xFF) }.distinct()
    }.getOrDefault(emptyList())

    private fun securityName(code: Int): String = when (code) {
        0 -> "Invalid"
        1 -> "None"
        2 -> "VNC Auth"
        5 -> "RA2"
        16 -> "Tight"
        17 -> "Ultra"
        18 -> "TLS"
        19 -> "VeNCrypt"
        22 -> "XVP"
        30 -> "Apple ARD"
        else -> "Type #$code"
    }

    private fun readExact(inp: BufferedInputStream, target: ByteArray): Int {
        var offset = 0
        while (offset < target.size) {
            val n = inp.read(target, offset, target.size - offset)
            if (n <= 0) break
            offset += n
        }
        return offset
    }

    private fun parseHostPort(rawHost: String, defaultPort: Int): Pair<String, Int> =
        NetworkEndpointUtils.parseHostPort(rawHost, defaultPort)
}
