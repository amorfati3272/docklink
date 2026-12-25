package com.example.core.wireguard

import android.content.Context
import android.content.Intent
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.FeatureModuleManager
import com.example.core.network.NetworkEndpointUtils
import com.example.core.vpn.CidrExclusionUtils
import com.example.core.vpn.DockVpnBackendHost
import com.example.core.vpn.WireGuardKeyUtils
import com.wireguard.config.Config
import com.wireguard.config.InetEndpoint
import com.wireguard.config.InetNetwork
import com.wireguard.config.Interface
import com.wireguard.config.Peer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.util.concurrent.atomic.AtomicLong

data class EmbeddedWireGuardConfig(
    val endpoint: String = "",
    val peerPublicKey: String = "",
    val privateKey: String = "",
    val presharedKey: String = "",
    val tunnelIp: String = "10.8.0.2",
    val peerIp: String = "",
    val allowedIps: String = "10.8.0.0/24",
    val dnsServers: String = "1.1.1.1",
    val persistentKeepaliveSec: Int = 25,
    val mtu: Int = 1420,
    val upstreamProxyAddress: String = "127.0.0.1:1080",
    val bypassLocalLan: Boolean = true,
    val useBuiltInBrowserForWg: Boolean = true
) {
    fun derivedPublicKey(): String = WireGuardKeyUtils.derivePublicKey(privateKey).orEmpty()

    fun toWgQuickConfig(): String = buildString {
        appendLine("[Interface]")
        appendLine("Address = ${tunnelIp.ifBlank { "10.8.0.2" }.let { if ('/' in it) it else "$it/32" }}")
        if (privateKey.isNotBlank()) appendLine("PrivateKey = $privateKey")
        if (dnsServers.isNotBlank()) appendLine("DNS = $dnsServers")
        appendLine("MTU = ${mtu.coerceIn(1100, 1500)}")
        appendLine()
        appendLine("[Peer]")
        if (peerPublicKey.isNotBlank()) appendLine("PublicKey = $peerPublicKey")
        if (presharedKey.isNotBlank()) appendLine("PresharedKey = $presharedKey")
        if (endpoint.isNotBlank()) appendLine("Endpoint = $endpoint")
        appendLine("AllowedIPs = ${allowedIps.ifBlank { "0.0.0.0/0" }}")
        if (persistentKeepaliveSec > 0) appendLine("PersistentKeepalive = $persistentKeepaliveSec")
    }
}

data class EmbeddedWireGuardState(
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val localBridgePort: Int = 0,
    val upstreamProxyActive: Boolean = false,
    val vpnTunnelActive: Boolean = false,
    val handshakeEstablished: Boolean = false,
    val lastHandshakeEpochMs: Long = 0L,
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
    val clientPublicKey: String = "",
    val endpointReachable: Boolean = false,
    val endpointLatencyMs: Long? = null,
    val assignedTunnelIp: String = "",
    val effectiveMtu: Int = 1420,
    val statusDetail: String = "Disconnected",
    val error: String? = null
) {
    val localProxyRule: String?
        get() = if (isConnected && localBridgePort in 1..65535) "127.0.0.1:$localBridgePort" else null
}

/**
 * Full WireGuard tunnel & proxy manager powered by `com.wireguard.android:tunnel` [GoBackend].
 *
 * - Brings up a genuine OS-level WireGuard `VpnService` tunnel (`libwg-go.so`, Curve25519 +
 *   ChaCha20-Poly1305, Noise_IKpsk2) routing TCP and UDP traffic (Moonlight, SSH, RDP, VNC,
 *   WebView) directly over `AllowedIPs` with live Rx/Tx and handshake telemetry.
 * - Preserves optional SOCKS5/HTTP bridge support (`upstreamProxyAddress`) for headless proxy
 *   routing or when an external WireGuard SOCKS5 daemon is used without VPN permission.
 */
class EmbeddedWireGuardManager(
    private val context: Context,
    private val featureModuleManager: FeatureModuleManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(EmbeddedWireGuardState())
    val state: StateFlow<EmbeddedWireGuardState> = _state.asStateFlow()

    private val socketLock = Any()
    @Volatile
    private var serverSocket: ServerSocket? = null
    private var connectJob: Job? = null
    private var acceptJob: Job? = null
    private var statsJob: Job? = null
    private val sessionGen = AtomicLong(0L)

    @Volatile
    private var pendingConsentConfig: EmbeddedWireGuardConfig? = null
    private var pendingConsentLog: ((String) -> Unit)? = null

    fun prepareVpnConsentIntent(): Intent? = DockVpnBackendHost.prepareVpnConsentIntent(context)

    fun hasPendingConsent(): Boolean = pendingConsentConfig != null

    fun resumePendingConsent(granted: Boolean) {
        val cfg = pendingConsentConfig
        val log = pendingConsentLog
        pendingConsentConfig = null
        pendingConsentLog = null
        if (cfg == null) return
        if (!granted) {
            _state.update {
                it.copy(
                    isConnecting = false,
                    isConnected = false,
                    statusDetail = "VPN permission denied",
                    error = "Grant Android VPN permission to start the WireGuard tunnel"
                )
            }
            return
        }
        connect(cfg) { msg -> log?.invoke(msg) }
    }

    fun generateKeyPair(): Pair<String, String> = WireGuardKeyUtils.generateKeyPair()

    fun connect(
        config: EmbeddedWireGuardConfig,
        onNeedVpnConsent: ((Intent) -> Unit)? = null,
        onLog: (String) -> Unit = {}
    ) {
        disconnect()
        if (!featureModuleManager.state.value.wireguard.isReady) {
            _state.update { it.copy(error = "Enable Embedded WireGuard in Hub → Add-ons first") }
            return
        }

        val hasKeyConfig = WireGuardKeyUtils.isValidKey(config.privateKey) &&
            WireGuardKeyUtils.isValidKey(config.peerPublicKey) &&
            config.endpoint.isNotBlank()

        if (hasKeyConfig) {
            val consent = DockVpnBackendHost.prepareVpnConsentIntent(context)
            if (consent != null) {
                if (onNeedVpnConsent != null) {
                    pendingConsentConfig = config
                    pendingConsentLog = onLog
                    _state.update {
                        it.copy(
                            isConnecting = true,
                            isConnected = false,
                            statusDetail = "Requesting VPN permission…",
                            error = null
                        )
                    }
                    onNeedVpnConsent(consent)
                    return
                }
            }
        }

        val gen = sessionGen.incrementAndGet()
        val clientPubKey = WireGuardKeyUtils.derivePublicKey(config.privateKey).orEmpty()
        _state.update {
            it.copy(
                isConnecting = true,
                isConnected = false,
                clientPublicKey = clientPubKey,
                statusDetail = if (hasKeyConfig) "Starting WireGuard GoBackend tunnel…" else "Starting WireGuard bridge…",
                error = null
            )
        }

        connectJob = scope.launch {
            try {
                val (upHost, upPort) = parseHostPort(config.upstreamProxyAddress, 1080)
                val (epHost, epPort) = parseHostPort(config.endpoint, 51820)
                val start = System.currentTimeMillis()
                val epOk = epHost.isNotBlank() && probeUdpOrTcpEndpoint(epHost, epPort)
                val latencyMs = if (epOk) (System.currentTimeMillis() - start).coerceAtLeast(1L) else null
                val upstreamOk = upHost.isNotBlank() && probeTcp(upHost, upPort)

                if (!isActive || gen != sessionGen.get()) return@launch

                var vpnActive = false
                var vpnError: String? = null
                if (hasKeyConfig && DockVpnBackendHost.hasVpnConsent(context)) {
                    val wgRes = buildWireGuardConfig(config).mapCatching { wgCfg ->
                        DockVpnBackendHost.bringUp(
                            context = context,
                            owner = TUNNEL_OWNER,
                            tunnelName = "docklink-wg",
                            config = wgCfg
                        ).getOrThrow()
                    }
                    if (wgRes.isSuccess) {
                        vpnActive = true
                    } else {
                        vpnError = wgRes.exceptionOrNull()?.message ?: "Failed to bring up WireGuard tunnel"
                    }
                } else if (!upstreamOk) {
                    val missing = buildList {
                        if (!WireGuardKeyUtils.isValidKey(config.privateKey)) add("Client Private Key")
                        if (!WireGuardKeyUtils.isValidKey(config.peerPublicKey)) add("Peer Public Key")
                        if (config.endpoint.isBlank()) add("Endpoint (host:port)")
                    }
                    val message = if (missing.isNotEmpty()) {
                        "Configure ${missing.joinToString(", ")} (or start SOCKS5 ${config.upstreamProxyAddress})"
                    } else {
                        "VPN permission required to activate WireGuard tunnel"
                    }
                    _state.value = EmbeddedWireGuardState(
                        isConnected = false,
                        isConnecting = false,
                        clientPublicKey = clientPubKey,
                        endpointReachable = epOk,
                        endpointLatencyMs = latencyMs,
                        assignedTunnelIp = config.tunnelIp.ifBlank { "10.8.0.2" },
                        effectiveMtu = config.mtu.coerceIn(1100, 1500),
                        statusDetail = "WireGuard not configured",
                        error = message
                    )
                    onLog("WireGuard start aborted: $message")
                    return@launch
                }

                if (!isActive || gen != sessionGen.get()) {
                    if (vpnActive) DockVpnBackendHost.bringDown(TUNNEL_OWNER)
                    return@launch
                }

                if (!vpnActive && !upstreamOk) {
                    _state.value = EmbeddedWireGuardState(
                        isConnected = false,
                        isConnecting = false,
                        clientPublicKey = clientPubKey,
                        endpointReachable = epOk,
                        endpointLatencyMs = latencyMs,
                        assignedTunnelIp = config.tunnelIp.ifBlank { "10.8.0.2" },
                        effectiveMtu = config.mtu.coerceIn(1100, 1500),
                        statusDetail = "WireGuard tunnel failed",
                        error = vpnError ?: "Unable to establish WireGuard VPN or SOCKS5 path"
                    )
                    onLog("WireGuard failed: ${vpnError ?: "no path"}")
                    return@launch
                }

                // Always keep optional local HTTP bridge bound for WebView proxy rules or upstream SOCKS5
                val boundSocket = runCatching {
                    ServerSocket(0, 32, InetAddress.getByName("127.0.0.1"))
                }.getOrNull()

                if (boundSocket != null) {
                    synchronized(socketLock) {
                        if (!isActive || gen != sessionGen.get()) {
                            runCatching { boundSocket.close() }
                            if (vpnActive) DockVpnBackendHost.bringDown(TUNNEL_OWNER)
                            return@launch
                        }
                        runCatching { serverSocket?.close() }
                        serverSocket = boundSocket
                    }
                }

                val localPort = boundSocket?.localPort ?: 0
                val clampedMtu = config.mtu.coerceIn(1100, 1500)
                val cleanTunnelIp = config.tunnelIp.ifBlank { "10.8.0.2" }.substringBefore("/")
                val summary = when {
                    vpnActive -> "WireGuard VPN live • $cleanTunnelIp → ${config.endpoint.trim()}"
                    upstreamOk -> "Userspace WG proxy via $upHost:$upPort (:$localPort)"
                    else -> "WG bridge online (:$localPort)"
                }

                _state.value = EmbeddedWireGuardState(
                    isConnected = true,
                    isConnecting = false,
                    localBridgePort = localPort,
                    upstreamProxyActive = upstreamOk,
                    vpnTunnelActive = vpnActive,
                    handshakeEstablished = false,
                    clientPublicKey = clientPubKey,
                    endpointReachable = epOk,
                    endpointLatencyMs = latencyMs,
                    assignedTunnelIp = cleanTunnelIp,
                    effectiveMtu = clampedMtu,
                    statusDetail = summary,
                    error = null
                )
                onLog("WireGuard connected: $summary (MTU $clampedMtu)")

                if (vpnActive) {
                    startStatsLoop(gen, cleanTunnelIp, config.endpoint.trim(), onLog)
                }

                if (boundSocket != null) {
                    acceptJob = scope.launch {
                        while (isActive && !boundSocket.isClosed && gen == sessionGen.get()) {
                            val client = runCatching { boundSocket.accept() }.getOrNull() ?: break
                            launch {
                                handleProxyClient(
                                    client = client,
                                    upstreamHost = if (!vpnActive && upstreamOk) upHost else null,
                                    upstreamPort = upPort,
                                    bypassLocalLan = config.bypassLocalLan
                                )
                            }
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            }
        }
    }

    private fun startStatsLoop(
        gen: Long,
        tunnelIp: String,
        endpoint: String,
        onLog: (String) -> Unit
    ) {
        statsJob?.cancel()
        statsJob = scope.launch {
            var loggedHandshake = false
            while (isActive && gen == sessionGen.get()) {
                val stats = DockVpnBackendHost.readStatistics(TUNNEL_OWNER)
                if (stats != null) {
                    val hsOk = stats.latestHandshakeEpochMs > 0L
                    if (hsOk && !loggedHandshake) {
                        loggedHandshake = true
                        onLog("WireGuard Noise handshake completed with $endpoint")
                    }
                    _state.update { cur ->
                        if (!cur.isConnected || !cur.vpnTunnelActive) cur
                        else {
                            val detail = if (hsOk) {
                                "WG Tunnel • $tunnelIp · Handshake OK (Rx ${formatBytes(stats.rxBytes)} / Tx ${formatBytes(stats.txBytes)})"
                            } else {
                                "WG Tunnel • $tunnelIp · Awaiting handshake ($endpoint)"
                            }
                            cur.copy(
                                rxBytes = stats.rxBytes,
                                txBytes = stats.txBytes,
                                lastHandshakeEpochMs = stats.latestHandshakeEpochMs,
                                handshakeEstablished = hsOk,
                                statusDetail = detail
                            )
                        }
                    }
                }
                delay(2_000L)
            }
        }
    }

    fun buildWireGuardConfig(config: EmbeddedWireGuardConfig): Result<Config> = runCatching {
        val privKey = config.privateKey.trim()
        require(WireGuardKeyUtils.isValidKey(privKey)) { "Invalid WireGuard Client Private Key" }
        val peerPubKey = config.peerPublicKey.trim()
        require(WireGuardKeyUtils.isValidKey(peerPubKey)) { "Invalid WireGuard Peer Public Key" }
        val cleanEp = config.endpoint.trim()
        require(cleanEp.isNotBlank()) { "Endpoint (host:port) is required" }

        val ifaceBuilder = Interface.Builder().apply {
            parsePrivateKey(privKey)
            val addrSpec = config.tunnelIp.trim().ifBlank { "10.8.0.2/32" }
                .let { if ('/' in it) it else "$it/32" }
            addrSpec.split(",", " ").map { it.trim() }.filter { it.isNotBlank() }.forEach {
                addAddress(InetNetwork.parse(it))
            }
            if (config.dnsServers.isNotBlank()) {
                config.dnsServers.split(",", " ").map { it.trim() }.filter { it.isNotBlank() }.forEach {
                    addDnsServer(InetAddress.getByName(it))
                }
            }
            setMtu(config.mtu.coerceIn(1100, 1500))
        }

        val effectiveAllowed = CidrExclusionUtils.computeEffectiveAllowedIps(
            rawAllowedIps = config.allowedIps,
            bypassLocalLan = config.bypassLocalLan
        )

        val peerBuilder = Peer.Builder().apply {
            parsePublicKey(peerPubKey)
            if (config.presharedKey.isNotBlank()) {
                parsePreSharedKey(config.presharedKey.trim())
            }
            setEndpoint(InetEndpoint.parse(if (':' in cleanEp) cleanEp else "$cleanEp:51820"))
            effectiveAllowed.forEach { cidr ->
                addAllowedIp(InetNetwork.parse(cidr))
            }
            if (config.persistentKeepaliveSec > 0) {
                setPersistentKeepalive(config.persistentKeepaliveSec.coerceIn(1, 65535))
            }
        }

        Config.Builder()
            .setInterface(ifaceBuilder.build())
            .addPeer(peerBuilder.build())
            .build()
    }

    fun disconnect(onLog: (String) -> Unit = {}) {
        sessionGen.incrementAndGet()
        pendingConsentConfig = null
        pendingConsentLog = null
        connectJob?.cancel()
        connectJob = null
        acceptJob?.cancel()
        acceptJob = null
        statsJob?.cancel()
        statsJob = null
        DockVpnBackendHost.bringDown(TUNNEL_OWNER)
        synchronized(socketLock) {
            runCatching { serverSocket?.close() }
            serverSocket = null
        }
        val wasActive = _state.value.isConnected || _state.value.isConnecting
        if (wasActive) {
            onLog("WireGuard disconnected")
        }
        _state.update { cur ->
            EmbeddedWireGuardState(
                isConnected = false,
                isConnecting = false,
                clientPublicKey = cur.clientPublicKey,
                statusDetail = "Disconnected"
            )
        }
    }

    fun release() {
        disconnect()
        scope.cancel()
    }

    fun shouldUseEmbedded(pref: ClientRoutingPreference, appInstalled: Boolean): Boolean =
        when (pref) {
            ClientRoutingPreference.EMBEDDED -> true
            ClientRoutingPreference.EXTERNAL_APP -> false
            ClientRoutingPreference.AUTO_PREFER_APP -> !appInstalled || _state.value.isConnected
        }

    private fun handleProxyClient(
        client: Socket,
        upstreamHost: String?,
        upstreamPort: Int,
        bypassLocalLan: Boolean
    ) {
        client.use { sock ->
            sock.soTimeout = 15_000
            val inp = BufferedInputStream(sock.getInputStream())
            val out = sock.getOutputStream()
            val headerBytes = readHttpHeader(inp) ?: return
            val headerText = String(headerBytes, Charsets.ISO_8859_1)
            val requestLine = headerText.lineSequence().firstOrNull()?.trim().orEmpty()
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val target = parts[1]

            if (method == "CONNECT") {
                val (h, p) = parseHostPort(target, 443)
                val remote = openSocket(h, p, upstreamHost, upstreamPort, bypassLocalLan)
                if (remote == null) {
                    out.write("HTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\n\r\n".toByteArray())
                    out.flush()
                    return
                }
                remote.use { up ->
                    out.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray())
                    out.flush()
                    relay(inp, out, up.getInputStream(), up.getOutputStream())
                }
            } else {
                val uri = runCatching { URI(target) }.getOrNull() ?: return
                val h = uri.host.orEmpty()
                val p = if (uri.port > 0) uri.port else if (uri.scheme == "https") 443 else 80
                val remote = openSocket(h, p, upstreamHost, upstreamPort, bypassLocalLan)
                if (remote == null) {
                    out.write("HTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\n\r\n".toByteArray())
                    out.flush()
                    return
                }
                remote.use { up ->
                    val path = buildString {
                        append(uri.rawPath?.ifBlank { "/" } ?: "/")
                        if (!uri.rawQuery.isNullOrBlank()) append('?').append(uri.rawQuery)
                    }
                    val reqText = buildString {
                        append("$method $path ${parts.getOrNull(2) ?: "HTTP/1.1"}\r\n")
                        headerText.lineSequence().drop(1).forEach { line ->
                            if (!line.startsWith("Proxy-", ignoreCase = true)) append(line).append("\r\n")
                        }
                        append("\r\n")
                    }
                    up.getOutputStream().write(reqText.toByteArray(Charsets.ISO_8859_1))
                    up.getOutputStream().flush()
                    relay(inp, out, up.getInputStream(), up.getOutputStream())
                }
            }
        }
    }

    private fun openSocket(host: String, port: Int, upHost: String?, upPort: Int, bypassLan: Boolean): Socket? {
        if (host.isBlank() || port !in 1..65535) return null
        val skipProxy = bypassLan && isLocalLanHost(host)
        if (!skipProxy && !upHost.isNullOrBlank() && upPort in 1..65535) {
            val socks = openSocks5(upHost, upPort, host, port)
            if (socks != null) return socks
        }
        return runCatching {
            Socket().apply {
                connect(InetSocketAddress(host, port), 5_000)
                soTimeout = 15_000
            }
        }.getOrNull()
    }

    private fun openSocks5(proxyHost: String, proxyPort: Int, targetHost: String, targetPort: Int): Socket? =
        runCatching {
            val s = Socket().apply {
                connect(InetSocketAddress(proxyHost, proxyPort), 3_500)
                soTimeout = 12_000
            }
            val o = s.getOutputStream()
            val i = s.getInputStream()
            o.write(byteArrayOf(0x05, 0x01, 0x00)); o.flush()
            val g = ByteArray(2)
            if (i.read(g) != 2 || g[1] != 0x00.toByte()) { s.close(); return null }
            val hb = targetHost.toByteArray(Charsets.UTF_8)
            val req = ByteArrayOutputStream().apply {
                write(0x05); write(0x01); write(0x00); write(0x03)
                write(hb.size); write(hb)
                write((targetPort shr 8) and 0xFF); write(targetPort and 0xFF)
            }.toByteArray()
            o.write(req); o.flush()
            val resp = ByteArray(4)
            if (i.read(resp) != 4 || resp[1] != 0x00.toByte()) { s.close(); return null }
            val skip = when (resp[3].toInt() and 0xFF) {
                0x01 -> 6
                0x04 -> 18
                0x03 -> (i.read().coerceAtLeast(0)) + 2
                else -> 0
            }
            if (skip > 0) i.skip(skip.toLong())
            s
        }.getOrNull()

    private fun isLocalLanHost(host: String): Boolean {
        val h = host.trim().lowercase().removeSurrounding("[", "]")
        if (h == "localhost" || h == "127.0.0.1" || h == "::1" || h.endsWith(".local")) return true
        val p = h.split('.')
        if (p.size == 4) {
            val a = p[0].toIntOrNull() ?: return false
            val b = p[1].toIntOrNull() ?: return false
            if (a == 127 || a == 10) return true
            if (a == 192 && b == 168) return true
            if (a == 172 && b in 16..31) return true
        }
        return false
    }

    private fun readHttpHeader(inp: BufferedInputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        var st = 0
        while (out.size() < 16_384) {
            val b = inp.read()
            if (b < 0) return if (out.size() > 0) out.toByteArray() else null
            out.write(b)
            st = when {
                st == 0 && b == '\r'.code -> 1
                st == 1 && b == '\n'.code -> 2
                st == 2 && b == '\r'.code -> 3
                st == 3 && b == '\n'.code -> return out.toByteArray()
                else -> 0
            }
        }
        return out.toByteArray()
    }

    private fun relay(cIn: InputStream, cOut: OutputStream, sIn: InputStream, sOut: OutputStream) {
        val t = Thread {
            runCatching {
                val buf = ByteArray(8192)
                while (true) {
                    val n = cIn.read(buf); if (n <= 0) break
                    sOut.write(buf, 0, n); sOut.flush()
                }
            }
        }
        t.start()
        runCatching {
            val buf = ByteArray(8192)
            while (true) {
                val n = sIn.read(buf); if (n <= 0) break
                cOut.write(buf, 0, n); cOut.flush()
            }
        }
        t.join(500)
    }

    private fun probeUdpOrTcpEndpoint(host: String, port: Int): Boolean {
        if (host.isBlank() || port !in 1..65535) return false
        val dnsResolved = runCatching { InetAddress.getByName(host) }.getOrNull() ?: return false
        // WireGuard is UDP: check UDP socket connect + optional TCP reachability check
        val udpOk = runCatching {
            DatagramSocket().use { sock ->
                sock.connect(dnsResolved, port)
                val dummy = byteArrayOf(0)
                sock.send(DatagramPacket(dummy, 0, dnsResolved, port))
                true
            }
        }.getOrDefault(false)
        return udpOk || NetworkEndpointUtils.isTcpReachable(host, port, timeoutMs = 800)
    }

    private fun probeTcp(host: String, port: Int): Boolean =
        NetworkEndpointUtils.isTcpReachable(host, port, timeoutMs = 1_200)

    private fun parseHostPort(raw: String, defaultPort: Int): Pair<String, Int> =
        NetworkEndpointUtils.parseHostPort(raw, defaultPort)

    companion object {
        const val TUNNEL_OWNER = "wireguard"

        private fun formatBytes(bytes: Long): String = when {
            bytes < 1024L -> "${bytes}B"
            bytes < 1024L * 1024L -> "${bytes / 1024L}KB"
            bytes < 1024L * 1024L * 1024L -> "${"%.1f".format(bytes / (1024f * 1024f))}MB"
            else -> "${"%.2f".format(bytes / (1024f * 1024f * 1024f))}GB"
        }
    }
}
