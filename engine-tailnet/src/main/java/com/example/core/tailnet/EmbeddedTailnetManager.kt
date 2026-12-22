package com.example.core.tailnet

import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.DynamicModuleIds
import com.example.core.modules.FeatureModuleManager
import com.example.core.network.DockHttpClients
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.util.concurrent.atomic.AtomicLong

enum class TailnetEffectiveSource(val label: String) {
    TAILSCALE_APP("Tailscale App"),
    EMBEDDED_ACTIVE("Embedded Active"),
    EMBEDDED_READY("Embedded Ready"),
    INSTALL_NEEDED("Not Connected")
}

data class EmbeddedTailnetConfig(
    val controlUrl: String = DEFAULT_CONTROL_URL,
    val hostname: String = "docklink-android",
    val authKey: String = "",
    val upstreamProxyAddress: String = "127.0.0.1:1055",
    val useBuiltInBrowserForTailnet: Boolean = true,
    val acceptDns: Boolean = true,
    val acceptRoutes: Boolean = true,
    val exitNode: String = "",
    val advertiseRoutes: String = "",
    val bypassLocalLan: Boolean = true,
    val mtu: Int = 1280
) {
    companion object {
        const val DEFAULT_CONTROL_URL = "https://controlplane.tailscale.com"
        const val DEFAULT_HEADSCALE_HINT = "https://hs.example.com"
    }
}

data class EmbeddedTailnetState(
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val localBridgePort: Int = 0,
    val localProxyAvailable: Boolean = false,
    val upstreamProxyActive: Boolean = false,
    val hasNativeTsnet: Boolean = false,
    val controlPlaneReachable: Boolean = false,
    val controlLatencyMs: Long? = null,
    val assignedLabel: String = "",
    val acceptDnsActive: Boolean = true,
    val acceptRoutesActive: Boolean = true,
    val bypassLocalLanActive: Boolean = true,
    val activeExitNode: String = "",
    val activeAdvertiseRoutes: String = "",
    val effectiveMtu: Int = 1280,
    val statusDetail: String = "Disconnected",
    val error: String? = null
) {
    val hasActiveTailnetTransport: Boolean
        get() = hasNativeTsnet || upstreamProxyActive

    val localProxyRule: String?
        get() = if (isConnected && hasActiveTailnetTransport && localBridgePort in 1..65535) {
            "127.0.0.1:$localBridgePort"
        } else {
            null
        }
}

/**
 * Userspace Embedded Tailnet connector & local HTTP/CONNECT proxy bridge.
 *
 * - Operates completely in userspace (no `VpnService` permission required, won't disconnect
 *   other VPNs, and remains 100% Google Play & Creator Program compliant).
 * - When the `:feature_tailnet` native `libtailscale`/`tsnet` core or an upstream userspace
 *   `tailscaled` SOCKS5/HTTP proxy (e.g. `127.0.0.1:1055`) is available, bridges all
 *   `*.ts.net` and `100.64.0.0/10` requests from both `DockHttpClients` and DockLink's
 *   Built-in Tailnet Browser (`WebView` `ProxyController`).
 */
class EmbeddedTailnetManager(
    private val featureModuleManager: FeatureModuleManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(EmbeddedTailnetState())
    val state: StateFlow<EmbeddedTailnetState> = _state.asStateFlow()

    private val socketLock = Any()
    @Volatile
    private var serverSocket: ServerSocket? = null
    private var connectJob: Job? = null
    private var acceptJob: Job? = null
    private val sessionGen = AtomicLong(0L)

    fun resolveEffectiveSource(
        preference: ClientRoutingPreference,
        tailscaleAppInstalled: Boolean,
        systemTailscaleActive: Boolean
    ): TailnetEffectiveSource {
        val moduleReady = featureModuleManager.state.value.tailnet.isReady
        val embeddedConnected = _state.value.isConnected
        return when (preference) {
            ClientRoutingPreference.EXTERNAL_APP -> {
                if (tailscaleAppInstalled || systemTailscaleActive) TailnetEffectiveSource.TAILSCALE_APP
                else TailnetEffectiveSource.INSTALL_NEEDED
            }
            ClientRoutingPreference.EMBEDDED -> {
                when {
                    embeddedConnected -> TailnetEffectiveSource.EMBEDDED_ACTIVE
                    moduleReady -> TailnetEffectiveSource.EMBEDDED_READY
                    else -> TailnetEffectiveSource.INSTALL_NEEDED
                }
            }
            ClientRoutingPreference.AUTO_PREFER_APP -> {
                when {
                    tailscaleAppInstalled && !embeddedConnected -> TailnetEffectiveSource.TAILSCALE_APP
                    embeddedConnected -> TailnetEffectiveSource.EMBEDDED_ACTIVE
                    moduleReady -> TailnetEffectiveSource.EMBEDDED_READY
                    else -> TailnetEffectiveSource.INSTALL_NEEDED
                }
            }
        }
    }

    fun connect(config: EmbeddedTailnetConfig, onLog: (String) -> Unit = {}) {
        disconnect()
        val gen = sessionGen.incrementAndGet()
        _state.update {
            it.copy(
                isConnecting = true,
                isConnected = false,
                statusDetail = "Starting embedded Tailnet bridge…",
                error = null
            )
        }

        connectJob = scope.launch {
            try {
                val normalizedControl = config.controlUrl.trim()
                    .ifBlank { EmbeddedTailnetConfig.DEFAULT_CONTROL_URL }
                val (upstreamHost, upstreamPort) = parseHostPort(config.upstreamProxyAddress)

                val startMs = System.currentTimeMillis()
                val controlOk = probeControlPlane(normalizedControl)
                val latencyMs = if (controlOk) (System.currentTimeMillis() - startMs).coerceAtLeast(1L) else null

                val upstreamReachable = upstreamHost.isNotBlank() && upstreamPort in 1..65535 &&
                    probeSocks5Upstream(upstreamHost, upstreamPort)
                val hasNativeTsnet = featureModuleManager.resolveTailnetContract()?.hasNativeTsnetCore == true

                if (!isActive || gen != sessionGen.get()) return@launch

                if (!hasNativeTsnet && !upstreamReachable) {
                    DockHttpClients.clearTailnetProxy()
                    val cleanExit = config.exitNode.trim()
                    val cleanRoutes = config.advertiseRoutes.trim()
                    val clampedMtu = config.mtu.coerceIn(1100, 1500)
                    val detail = if (controlOk) {
                        "Control reachable, but no Tailnet tunnel or upstream SOCKS5 proxy active"
                    } else {
                        "Tailnet offline: no native tsnet core or reachable upstream SOCKS5 proxy"
                    }
                    _state.value = EmbeddedTailnetState(
                        isConnected = false,
                        isConnecting = false,
                        localBridgePort = 0,
                        localProxyAvailable = false,
                        upstreamProxyActive = false,
                        hasNativeTsnet = false,
                        controlPlaneReachable = controlOk,
                        controlLatencyMs = latencyMs,
                        assignedLabel = config.hostname.ifBlank { "docklink-android" },
                        acceptDnsActive = config.acceptDns,
                        acceptRoutesActive = config.acceptRoutes,
                        bypassLocalLanActive = config.bypassLocalLan,
                        activeExitNode = cleanExit,
                        activeAdvertiseRoutes = cleanRoutes,
                        effectiveMtu = clampedMtu,
                        statusDetail = detail,
                        error = "No Tailnet network path: start tailscaled SOCKS5 (${config.upstreamProxyAddress}) or use the Tailscale app"
                    )
                    onLog("Embedded Tailnet did not connect: $detail")
                    return@launch
                }

                val boundSocket = runCatching {
                    ServerSocket(0, 32, InetAddress.getByName("127.0.0.1"))
                }.getOrElse { exc ->
                    if (gen == sessionGen.get()) {
                        _state.update {
                            it.copy(
                                isConnecting = false,
                                isConnected = false,
                                localProxyAvailable = false,
                                statusDetail = "Local proxy failed to bind",
                                error = exc.message ?: "Unable to start local Tailnet bridge"
                            )
                        }
                    }
                    return@launch
                }

                synchronized(socketLock) {
                    if (!isActive || gen != sessionGen.get()) {
                        runCatching { boundSocket.close() }
                        return@launch
                    }
                    runCatching { serverSocket?.close() }
                    serverSocket = boundSocket
                }

                val localPort = boundSocket.localPort

                DockHttpClients.setTailnetProxy("127.0.0.1", localPort, Proxy.Type.HTTP)

                val cleanExit = config.exitNode.trim()
                val cleanRoutes = config.advertiseRoutes.trim()
                val clampedMtu = config.mtu.coerceIn(1100, 1500)
                val suffixParts = buildList {
                    if (config.acceptDns) add("MagicDNS")
                    if (cleanExit.isNotBlank()) add("Exit:${cleanExit.substringBefore('.')}")
                    if (config.bypassLocalLan) add("LAN direct")
                }
                val suffix = if (suffixParts.isNotEmpty()) " • ${suffixParts.joinToString(" · ")}" else ""

                val modeSummary = when {
                    hasNativeTsnet -> "Embedded tsnet node online (:$localPort)$suffix"
                    else -> "Userspace Tailnet proxy via $upstreamHost:$upstreamPort (:$localPort)$suffix"
                }

                _state.value = EmbeddedTailnetState(
                    isConnected = true,
                    isConnecting = false,
                    localBridgePort = localPort,
                    localProxyAvailable = true,
                    upstreamProxyActive = upstreamReachable,
                    hasNativeTsnet = hasNativeTsnet,
                    controlPlaneReachable = controlOk,
                    controlLatencyMs = latencyMs,
                    assignedLabel = config.hostname.ifBlank { "docklink-android" },
                    acceptDnsActive = config.acceptDns,
                    acceptRoutesActive = config.acceptRoutes,
                    bypassLocalLanActive = config.bypassLocalLan,
                    activeExitNode = cleanExit,
                    activeAdvertiseRoutes = cleanRoutes,
                    effectiveMtu = clampedMtu,
                    statusDetail = modeSummary,
                    error = null
                )
                onLog("Embedded Tailnet connected: $modeSummary (MTU $clampedMtu)")

                acceptJob = scope.launch {
                    while (isActive && !boundSocket.isClosed && gen == sessionGen.get()) {
                        val client = runCatching { boundSocket.accept() }.getOrNull() ?: break
                        launch {
                            handleProxyClient(
                                client = client,
                                upstreamHost = if (upstreamReachable) upstreamHost else null,
                                upstreamPort = upstreamPort,
                                bypassLocalLan = config.bypassLocalLan
                            )
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            }
        }
    }

    fun disconnect(onLog: (String) -> Unit = {}) {
        sessionGen.incrementAndGet()
        connectJob?.cancel()
        connectJob = null
        acceptJob?.cancel()
        acceptJob = null
        synchronized(socketLock) {
            runCatching { serverSocket?.close() }
            serverSocket = null
        }
        DockHttpClients.clearTailnetProxy()
        if (_state.value.isConnected || _state.value.isConnecting) {
            onLog("Embedded Tailnet disconnected")
        }
        _state.value = EmbeddedTailnetState(
            isConnected = false,
            isConnecting = false,
            statusDetail = "Disconnected"
        )
    }

    fun release() {
        disconnect()
        scope.cancel()
    }

    private fun handleProxyClient(
        client: Socket,
        upstreamHost: String?,
        upstreamPort: Int,
        bypassLocalLan: Boolean
    ) {
        client.use { sock ->
            sock.soTimeout = 15_000
            val input = BufferedInputStream(sock.getInputStream())
            val output = sock.getOutputStream()
            val headerBytes = readHttpHeaderBlock(input) ?: return
            val headerText = String(headerBytes, Charsets.ISO_8859_1)
            val requestLine = headerText.lineSequence().firstOrNull()?.trim().orEmpty()
            val parts = requestLine.split(" ")
            if (parts.size < 2) return

            val method = parts[0].uppercase()
            val target = parts[1]

            if (method == "CONNECT") {
                val hostPort = target.split(":")
                val targetHost = hostPort.getOrNull(0).orEmpty()
                val targetPort = hostPort.getOrNull(1)?.toIntOrNull() ?: 443
                val remote = openTargetSocket(targetHost, targetPort, upstreamHost, upstreamPort, bypassLocalLan)
                if (remote == null) {
                    output.write("HTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\n\r\n".toByteArray())
                    output.flush()
                    return
                }
                remote.use { upstream ->
                    output.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray())
                    output.flush()
                    relayBidirectional(input, output, upstream.getInputStream(), upstream.getOutputStream())
                }
            } else {
                // Standard HTTP proxy request (GET http://100.x.y.z:8096/path HTTP/1.1)
                val uri = runCatching { URI(target) }.getOrNull() ?: return
                val targetHost = uri.host.orEmpty()
                val targetPort = if (uri.port > 0) uri.port else if (uri.scheme == "https") 443 else 80
                val pathWithQuery = buildString {
                    append(uri.rawPath?.ifBlank { "/" } ?: "/")
                    if (!uri.rawQuery.isNullOrBlank()) {
                        append('?').append(uri.rawQuery)
                    }
                }
                val remote = openTargetSocket(targetHost, targetPort, upstreamHost, upstreamPort, bypassLocalLan)
                if (remote == null) {
                    output.write("HTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\n\r\n".toByteArray())
                    output.flush()
                    return
                }
                remote.use { upstream ->
                    val rewrittenHeaders = buildString {
                        append("$method $pathWithQuery ${parts.getOrNull(2) ?: "HTTP/1.1"}\r\n")
                        headerText.lineSequence().drop(1).forEach { line ->
                            if (!line.startsWith("Proxy-Connection:", ignoreCase = true) &&
                                !line.startsWith("Proxy-Authorization:", ignoreCase = true)
                            ) {
                                append(line).append("\r\n")
                            }
                        }
                        append("\r\n")
                    }
                    val upOut = upstream.getOutputStream()
                    upOut.write(rewrittenHeaders.toByteArray(Charsets.ISO_8859_1))
                    upOut.flush()
                    relayBidirectional(input, output, upstream.getInputStream(), upOut)
                }
            }
        }
    }

    private fun openTargetSocket(
        targetHost: String,
        targetPort: Int,
        upstreamHost: String?,
        upstreamPort: Int,
        bypassLocalLan: Boolean
    ): Socket? {
        if (targetHost.isBlank() || targetPort !in 1..65535) return null
        val shouldBypassProxy = bypassLocalLan && isLocalLanTarget(targetHost)
        if (shouldBypassProxy) {
            return runCatching {
                Socket().apply {
                    connect(InetSocketAddress(targetHost, targetPort), 6_000)
                    soTimeout = 15_000
                }
            }.getOrNull()
        }
        if (upstreamHost.isNullOrBlank() || upstreamPort !in 1..65535) return null
        return openViaSocks5(upstreamHost, upstreamPort, targetHost, targetPort)
    }

    private fun isLocalLanTarget(host: String): Boolean {
        val h = host.trim().lowercase().removeSurrounding("[", "]")
        if (h == "localhost" || h == "127.0.0.1" || h == "::1" || h.endsWith(".local")) return true
        val parts = h.split('.')
        if (parts.size == 4) {
            val a = parts[0].toIntOrNull() ?: return false
            val b = parts[1].toIntOrNull() ?: return false
            val c = parts[2].toIntOrNull() ?: return false
            val d = parts[3].toIntOrNull() ?: return false
            if (a !in 0..255 || b !in 0..255 || c !in 0..255 || d !in 0..255) return false
            if (a == 10 || a == 127) return true
            if (a == 192 && b == 168) return true
            if (a == 172 && b in 16..31) return true
            // Note: 100.64.0.0/10 is CGNAT/Tailnet — MUST NOT bypass proxy!
        }
        return false
    }

    /**
     * Minimal RFC 1928 SOCKS5 client supporting domain-name resolution on the Tailnet proxy side
     * (critical so MagicDNS `*.ts.net` names resolve inside `tailscaled`!).
     */
    private fun openViaSocks5(
        proxyHost: String,
        proxyPort: Int,
        targetHost: String,
        targetPort: Int
    ): Socket? = runCatching {
        val socket = Socket()
        socket.connect(InetSocketAddress(proxyHost, proxyPort), 4_000)
        socket.soTimeout = 12_000
        val out = socket.getOutputStream()
        val inp = socket.getInputStream()

        // Greeting: VER=5, NMETHODS=1, NO AUTH(0x00)
        out.write(byteArrayOf(0x05, 0x01, 0x00))
        out.flush()
        val greetResp = ByteArray(2)
        if (inp.read(greetResp) != 2 || greetResp[0] != 0x05.toByte() || greetResp[1] != 0x00.toByte()) {
            socket.close()
            return null
        }

        // CONNECT request using ATYP=DOMAINNAME (0x03) so MagicDNS resolves remotely
        val hostBytes = targetHost.toByteArray(Charsets.UTF_8)
        val req = ByteArrayOutputStream().apply {
            write(0x05)
            write(0x01) // CONNECT
            write(0x00) // RSV
            write(0x03) // DOMAINNAME
            write(hostBytes.size)
            write(hostBytes)
            write((targetPort shr 8) and 0xFF)
            write(targetPort and 0xFF)
        }.toByteArray()
        out.write(req)
        out.flush()

        val head = ByteArray(4)
        if (inp.read(head) != 4 || head[1] != 0x00.toByte()) {
            socket.close()
            return null
        }
        val skipLen = when (head[3].toInt() and 0xFF) {
            0x01 -> 4 + 2 // IPv4 + port
            0x04 -> 16 + 2 // IPv6 + port
            0x03 -> (inp.read().coerceAtLeast(0)) + 2
            else -> 0
        }
        if (skipLen > 0) inp.readNBytesCompat(skipLen)
        socket
    }.getOrNull()

    private fun InputStream.readNBytesCompat(count: Int) {
        var rem = count
        val buf = ByteArray(minOf(count, 64))
        while (rem > 0) {
            val n = read(buf, 0, minOf(rem, buf.size))
            if (n <= 0) break
            rem -= n
        }
    }

    private fun readHttpHeaderBlock(input: BufferedInputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        var state = 0
        while (out.size() < 16_384) {
            val b = input.read()
            if (b < 0) return if (out.size() > 0) out.toByteArray() else null
            out.write(b)
            state = when {
                state == 0 && b == '\r'.code -> 1
                state == 1 && b == '\n'.code -> 2
                state == 2 && b == '\r'.code -> 3
                state == 3 && b == '\n'.code -> return out.toByteArray()
                else -> 0
            }
        }
        return out.toByteArray()
    }

    private fun relayBidirectional(
        clientIn: InputStream,
        clientOut: OutputStream,
        serverIn: InputStream,
        serverOut: OutputStream
    ) {
        val t1 = Thread {
            runCatching {
                val buf = ByteArray(8192)
                while (true) {
                    val n = clientIn.read(buf)
                    if (n <= 0) break
                    serverOut.write(buf, 0, n)
                    serverOut.flush()
                }
            }
        }
        t1.start()
        runCatching {
            val buf = ByteArray(8192)
            while (true) {
                val n = serverIn.read(buf)
                if (n <= 0) break
                clientOut.write(buf, 0, n)
                clientOut.flush()
            }
        }
        t1.join(500)
    }

    private fun probeControlPlane(url: String): Boolean = runCatching {
        val req = Request.Builder()
            .url(url)
            .head()
            .build()
        DockHttpClients.shared.newCall(req).execute().use { res ->
            res.code in 200..499
        }
    }.getOrDefault(false)

    private fun probeSocks5Upstream(proxyHost: String, proxyPort: Int): Boolean {
        if (!probeTcp(proxyHost, proxyPort)) return false
        return runCatching {
            Socket().use { sock ->
                sock.connect(InetSocketAddress(proxyHost, proxyPort), 1_500)
                sock.soTimeout = 1_500
                val out = sock.getOutputStream()
                val inp = sock.getInputStream()
                out.write(byteArrayOf(0x05, 0x01, 0x00))
                out.flush()
                val resp = ByteArray(2)
                inp.read(resp) == 2 && resp[0] == 0x05.toByte() && resp[1] != 0xFF.toByte()
            }
        }.getOrDefault(false)
    }

    private fun probeTcp(host: String, port: Int): Boolean =
        NetworkEndpointUtils.isTcpReachable(host, port, timeoutMs = 1_200)

    private fun parseHostPort(raw: String): Pair<String, Int> =
        NetworkEndpointUtils.parseHostPort(raw, defaultPort = 1055)
}
