package com.example.core.remotedesktop

import com.example.core.modules.ClientRoutingPreference
import com.example.core.network.DockHttpClients
import com.example.core.network.NetworkEndpointUtils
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
import okhttp3.Request
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URLEncoder
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

enum class ExtraRemoteProtocol(
    val id: String,
    val label: String,
    val defaultPort: Int,
    val transportSummary: String,
    val hasExternalApp: Boolean,
    val hasWebClient: Boolean
) {
    STEAM_REMOTE(
        id = "steam",
        label = "Steam Link",
        defaultPort = 27036,
        transportSummary = "Steam Remote Play · App & Host Probe",
        hasExternalApp = true,
        hasWebClient = false
    ),
    RUSTDESK(
        id = "rustdesk",
        label = "RustDesk",
        defaultPort = 21118,
        transportSummary = "P2P / Relay · App & Web Client",
        hasExternalApp = true,
        hasWebClient = true
    ),
    XPRA(
        id = "xpra",
        label = "Xpra",
        defaultPort = 14500,
        transportSummary = "HTML5 Desktop & Seamless Apps",
        hasExternalApp = false,
        hasWebClient = true
    ),
    SELKIES(
        id = "selkies",
        label = "Selkies",
        defaultPort = 8080,
        transportSummary = "WebRTC Low-Latency Desktop",
        hasExternalApp = false,
        hasWebClient = true
    ),
    NOMACHINE(
        id = "nomachine",
        label = "NoMachine",
        defaultPort = 4000,
        transportSummary = "NX Protocol · App & Web Player",
        hasExternalApp = true,
        hasWebClient = true
    ),
    DESKFLOW(
        id = "deskflow",
        label = "Deskflow",
        defaultPort = 24800,
        transportSummary = "Software KVM (Shared Mouse & Keyboard)",
        hasExternalApp = false,
        hasWebClient = false
    );

    companion object {
        fun fromId(id: String?): ExtraRemoteProtocol = entries.firstOrNull { it.id == id } ?: STEAM_REMOTE
    }
}

enum class ExtraRemoteRoute(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    LAN("lan", "LAN"),
    TAILNET("tailnet", "Tailnet"),
    WIREGUARD("wireguard", "WireGuard");

    fun resolveHost(lan: String, tailnet: String, wg: String): String = when (this) {
        LAN -> lan.trim().ifBlank { tailnet.trim().ifBlank { wg.trim() } }
        TAILNET -> tailnet.trim().ifBlank { wg.trim().ifBlank { lan.trim() } }
        WIREGUARD -> wg.trim().ifBlank { tailnet.trim().ifBlank { lan.trim() } }
        AUTO -> lan.trim().ifBlank { tailnet.trim().ifBlank { wg.trim() } }
    }

    companion object {
        fun fromId(id: String?): ExtraRemoteRoute = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class SteamStreamQuality(val id: String, val label: String) {
    FAST("fast", "Fast"),
    BALANCED("balanced", "Balanced"),
    BEAUTIFUL("beautiful", "Beautiful");

    companion object {
        fun fromId(id: String?): SteamStreamQuality = entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

enum class SteamAudioChannels(val id: String, val label: String) {
    STEREO("stereo", "Stereo"),
    SURROUND_51("5.1", "5.1");

    companion object {
        fun fromId(id: String?): SteamAudioChannels = entries.firstOrNull { it.id == id } ?: STEREO
    }
}

data class ExtraRemoteConfig(
    val protocol: ExtraRemoteProtocol = ExtraRemoteProtocol.STEAM_REMOTE,
    val routingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    val route: ExtraRemoteRoute = ExtraRemoteRoute.AUTO,
    val lanHost: String = "",
    val tailnetHost: String = "",
    val wireguardHost: String = "",
    val rustdeskId: String = "",
    val rustdeskPassword: String = "",
    val rustdeskRelayHost: String = "",
    val rustdeskPort: Int = 21118,
    val rustdeskWebUrl: String = "https://web.rustdesk.com",
    val xpraPort: Int = 14500,
    val xpraUseHttps: Boolean = false,
    val xpraDisplay: String = ":100",
    val xpraSound: Boolean = true,
    val xpraClipboard: Boolean = true,
    val selkiesPort: Int = 8080,
    val selkiesUseHttps: Boolean = false,
    val selkiesPath: String = "/",
    val nomachinePort: Int = 4000,
    val nomachineWebPort: Int = 4443,
    val deskflowPort: Int = 24800,
    val deskflowScreenName: String = "DockLink-Android",
    val deskflowUseTls: Boolean = false,
    val steamPort: Int = 27036,
    val steamAppId: String = "",
    val steamQuality: SteamStreamQuality = SteamStreamQuality.BALANCED,
    val steamHevc: Boolean = true,
    val steamHardwareDecode: Boolean = true,
    val steamLowLatencyNetwork: Boolean = true,
    val steamPerformanceOverlay: Boolean = false,
    val steamMatchDisplayResolution: Boolean = true,
    val steamStartDesktop: Boolean = false,
    val steamHostAudio: Boolean = false,
    val steamAudioChannels: SteamAudioChannels = SteamAudioChannels.STEREO,
    val steamMicPassthrough: Boolean = false,
    val steamTouchControls: Boolean = true,
    val chromeRemoteRouting: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    val chromeRemoteWebUrl: String = "https://remotedesktop.google.com/access",
    val chromeRemotePin: String = "",
    val chromeRemoteClipboardSync: Boolean = true,
    val chromeRemoteFullScreen: Boolean = true,
    val chromeRemoteAudio: Boolean = true,
    val disabledProtocols: Set<String> = DEFAULT_DISABLED_PROTOCOLS,
    val hiddenProtocols: Set<String> = emptySet()
) {
    companion object {
        val DEFAULT_DISABLED_PROTOCOLS: Set<String> = setOf(
            ExtraRemoteProtocol.RUSTDESK.id,
            ExtraRemoteProtocol.XPRA.id,
            ExtraRemoteProtocol.SELKIES.id,
            ExtraRemoteProtocol.NOMACHINE.id,
            ExtraRemoteProtocol.DESKFLOW.id
        )
    }
    fun isProtocolDisabled(proto: ExtraRemoteProtocol = protocol): Boolean = proto.id in disabledProtocols
    fun isProtocolHidden(proto: ExtraRemoteProtocol = protocol): Boolean = proto.id in hiddenProtocols

    fun resolveHost(fallbackLan: String = "", fallbackTailnet: String = "", fallbackWg: String = ""): String =
        route.resolveHost(
            lan = lanHost.ifBlank { fallbackLan },
            tailnet = tailnetHost.ifBlank { fallbackTailnet },
            wg = wireguardHost.ifBlank { fallbackWg }
        ).removePrefix("http://").removePrefix("https://").substringBefore('/').substringBefore(':')

    fun activePort(protocolOverride: ExtraRemoteProtocol = protocol): Int = when (protocolOverride) {
        ExtraRemoteProtocol.RUSTDESK -> rustdeskPort.coerceIn(1, 65535)
        ExtraRemoteProtocol.XPRA -> xpraPort.coerceIn(1, 65535)
        ExtraRemoteProtocol.SELKIES -> selkiesPort.coerceIn(1, 65535)
        ExtraRemoteProtocol.NOMACHINE -> nomachinePort.coerceIn(1, 65535)
        ExtraRemoteProtocol.DESKFLOW -> deskflowPort.coerceIn(1, 65535)
        ExtraRemoteProtocol.STEAM_REMOTE -> steamPort.coerceIn(1, 65535)
    }

    fun buildWebClientUrl(
        protocolOverride: ExtraRemoteProtocol = protocol,
        fallbackLan: String = "",
        fallbackTailnet: String = "",
        fallbackWg: String = ""
    ): String? {
        val host = resolveHost(fallbackLan, fallbackTailnet, fallbackWg)
        return when (protocolOverride) {
            ExtraRemoteProtocol.RUSTDESK -> {
                val base = rustdeskWebUrl.trim().ifBlank { "https://web.rustdesk.com" }.trimEnd('/')
                val target = rustdeskId.trim().ifBlank { host }
                if (target.isNotBlank() && base == "https://web.rustdesk.com") {
                    "$base/#/${URLEncoder.encode(target, "UTF-8")}"
                } else base
            }
            ExtraRemoteProtocol.XPRA -> {
                if (host.isBlank()) return null
                val scheme = if (xpraUseHttps) "https" else "http"
                val qp = buildList {
                    if (xpraDisplay.isNotBlank()) add("display=${URLEncoder.encode(xpraDisplay.trim(), "UTF-8")}")
                    add("sound=$xpraSound")
                    add("clipboard=$xpraClipboard")
                    add("floating_menu=true")
                }.joinToString("&")
                "$scheme://$host:${xpraPort.coerceIn(1, 65535)}/?$qp"
            }
            ExtraRemoteProtocol.SELKIES -> {
                if (host.isBlank()) return null
                val scheme = if (selkiesUseHttps) "https" else "http"
                val cleanPath = selkiesPath.trim().let {
                    if (it.isBlank()) "/" else if (it.startsWith("/")) it else "/$it"
                }
                "$scheme://$host:${selkiesPort.coerceIn(1, 65535)}$cleanPath"
            }
            ExtraRemoteProtocol.NOMACHINE -> {
                if (host.isBlank()) return null
                "https://$host:${nomachineWebPort.coerceIn(1, 65535)}/"
            }
            ExtraRemoteProtocol.DESKFLOW,
            ExtraRemoteProtocol.STEAM_REMOTE -> null
        }
    }

    fun buildEndpointSummary(
        protocolOverride: ExtraRemoteProtocol = protocol,
        fallbackLan: String = "",
        fallbackTailnet: String = "",
        fallbackWg: String = ""
    ): String {
        val host = resolveHost(fallbackLan, fallbackTailnet, fallbackWg)
        return when (protocolOverride) {
            ExtraRemoteProtocol.RUSTDESK -> {
                val target = rustdeskId.trim().ifBlank { host.ifBlank { "peer-id" } }
                "rustdesk://$target"
            }
            ExtraRemoteProtocol.XPRA -> buildWebClientUrl(ExtraRemoteProtocol.XPRA, fallbackLan, fallbackTailnet, fallbackWg)
                ?: "http://${host.ifBlank { "host" }}:$xpraPort/"
            ExtraRemoteProtocol.SELKIES -> buildWebClientUrl(ExtraRemoteProtocol.SELKIES, fallbackLan, fallbackTailnet, fallbackWg)
                ?: "http://${host.ifBlank { "host" }}:$selkiesPort/"
            ExtraRemoteProtocol.NOMACHINE -> "${host.ifBlank { "host" }}:$nomachinePort (Web :$nomachineWebPort)"
            ExtraRemoteProtocol.DESKFLOW -> "${host.ifBlank { "host" }}:$deskflowPort (${deskflowScreenName.ifBlank { "DockLink-Android" }})"
            ExtraRemoteProtocol.STEAM_REMOTE -> {
                val cleanApp = steamAppId.trim().filter(Char::isDigit)
                if (cleanApp.isNotBlank()) "steam://rungameid/$cleanApp (${host.ifBlank { "host" }}:$steamPort)"
                else "steam://open/bigpicture (${host.ifBlank { "host" }}:$steamPort)"
            }
        }
    }
}

data class ExtraRemoteState(
    val isBusy: Boolean = false,
    val isReachable: Boolean = false,
    val isKvmConnected: Boolean = false,
    val activeProtocol: ExtraRemoteProtocol = ExtraRemoteProtocol.RUSTDESK,
    val resolvedEndpoint: String = "",
    val banner: String = "",
    val latencyMs: Long? = null,
    val statusDetail: String = "Ready",
    val error: String? = null
)

/**
 * Clean-room Kotlin handler for RustDesk, Xpra, Selkies, NoMachine, and Deskflow:
 * - RustDesk: probes direct IP port (:21118) + optional self-hosted hbbs relay (:21116).
 * - Xpra: HTTP/HTTPS HTML5 endpoint probe + parameterized HTML5 launcher URL builder.
 * - Selkies: HTTP/HTTPS WebRTC endpoint probe + low-latency WebRTC URL builder.
 * - NoMachine: NX TCP (:4000) + Web Player (:4443) probe.
 * - Deskflow: clean-room Synergy/Deskflow TCP (:24800) length-prefixed KVM handshake + keepalive (`CALV`).
 */
class ExtraRemoteClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(ExtraRemoteState())
    val state: StateFlow<ExtraRemoteState> = _state.asStateFlow()

    private val socketLock = Any()
    @Volatile
    private var kvmSocket: Socket? = null
    private var activeJob: Job? = null
    private val genCounter = AtomicLong(0L)

    fun probeOrConnect(
        config: ExtraRemoteConfig,
        fallbackLan: String = "",
        fallbackTailnet: String = "",
        fallbackWg: String = "",
        onLog: (String) -> Unit = {}
    ) {
        val protocol = config.protocol
        if (config.isProtocolDisabled(protocol)) {
            _state.update {
                it.copy(
                    isBusy = false,
                    isReachable = false,
                    isKvmConnected = false,
                    activeProtocol = protocol,
                    statusDetail = "${protocol.label} is disabled",
                    error = null
                )
            }
            return
        }
        if (protocol == ExtraRemoteProtocol.DESKFLOW && _state.value.isKvmConnected) {
            disconnectKvm(onLog)
            return
        }

        val host = config.resolveHost(fallbackLan, fallbackTailnet, fallbackWg)
        if (host.isBlank()) {
            _state.update {
                it.copy(
                    isBusy = false,
                    error = "Enter a LAN, Tailnet, or WireGuard host first",
                    statusDetail = "Host required"
                )
            }
            return
        }

        closeKvmSocketOnly()
        val gen = genCounter.incrementAndGet()
        activeJob?.cancel()

        _state.update {
            it.copy(
                isBusy = true,
                isReachable = false,
                isKvmConnected = false,
                activeProtocol = protocol,
                resolvedEndpoint = "$host:${config.activePort(protocol)}",
                statusDetail = "Probing ${protocol.label} on $host…",
                error = null
            )
        }

        activeJob = scope.launch {
            try {
                when (protocol) {
                    ExtraRemoteProtocol.RUSTDESK -> runRustDeskProbe(gen, host, config, onLog)
                    ExtraRemoteProtocol.XPRA -> runHttpProbe(gen, protocol, config.buildWebClientUrl(protocol, host, host, host)!!, onLog)
                    ExtraRemoteProtocol.SELKIES -> runHttpProbe(gen, protocol, config.buildWebClientUrl(protocol, host, host, host)!!, onLog)
                    ExtraRemoteProtocol.NOMACHINE -> runNoMachineProbe(gen, host, config, onLog)
                    ExtraRemoteProtocol.DESKFLOW -> runDeskflowKvmSession(gen, host, config, onLog)
                    ExtraRemoteProtocol.STEAM_REMOTE -> runSteamRemoteProbe(gen, host, config, onLog)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (gen == genCounter.get()) {
                    _state.update {
                        it.copy(
                            isBusy = false,
                            isReachable = false,
                            isKvmConnected = false,
                            statusDetail = "Connection failed",
                            error = t.message ?: "${protocol.label} probe failed"
                        )
                    }
                    onLog("${protocol.label} failed: ${t.message}")
                }
            }
        }
    }

    fun disconnectKvm(onLog: (String) -> Unit = {}) {
        genCounter.incrementAndGet()
        activeJob?.cancel()
        activeJob = null
        closeKvmSocketOnly()
        val wasKvm = _state.value.isKvmConnected
        _state.update {
            it.copy(
                isBusy = false,
                isKvmConnected = false,
                statusDetail = if (wasKvm) "Deskflow KVM disconnected" else "Disconnected",
                error = null
            )
        }
        if (wasKvm) onLog("Deskflow KVM disconnected")
    }

    private fun closeKvmSocketOnly() {
        synchronized(socketLock) {
            runCatching { kvmSocket?.close() }
            kvmSocket = null
        }
    }

    private fun runRustDeskProbe(gen: Long, host: String, cfg: ExtraRemoteConfig, onLog: (String) -> Unit) {
        val port = cfg.rustdeskPort.coerceIn(1, 65535)
        val directRtt = probeTcp(host, port)
        val relayHost = cfg.rustdeskRelayHost.trim()
        val relayRtt = if (relayHost.isNotBlank()) probeTcp(relayHost, 21116) else probeTcp(host, 21116)
        if (gen != genCounter.get()) return

        val ok = directRtt != null || relayRtt != null
        val bestRtt = directRtt ?: relayRtt
        val detail = when {
            directRtt != null -> "RustDesk direct :$port reachable (${directRtt}ms)"
            relayRtt != null -> "RustDesk ID/Relay :21116 reachable (${relayRtt}ms)"
            else -> "No TCP response on :$port / :21116 (P2P ID may still connect via relay)"
        }
        _state.update {
            it.copy(
                isBusy = false,
                isReachable = ok,
                activeProtocol = ExtraRemoteProtocol.RUSTDESK,
                resolvedEndpoint = cfg.rustdeskId.ifBlank { "$host:$port" },
                latencyMs = bestRtt,
                statusDetail = detail,
                error = if (ok) null else "Direct port unreachable (try opening RustDesk app with Peer ID)"
            )
        }
        onLog(detail)
    }

    private fun runSteamRemoteProbe(gen: Long, host: String, cfg: ExtraRemoteConfig, onLog: (String) -> Unit) {
        val port = cfg.steamPort.coerceIn(1, 65535)
        val udpResult = probeSteamUdpDiscovery(host, port)
        val tcpRtt = probeTcp(host, port)
        val altRtt = if (tcpRtt == null && udpResult == null) probeTcp(host, 27031) else null
        if (gen != genCounter.get()) return

        val bestRtt = udpResult?.first ?: tcpRtt ?: altRtt
        val ok = bestRtt != null
        val hostLabel = udpResult?.second?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        val detail = when {
            udpResult != null -> "Steam In-Home Discovery OK$hostLabel :$port (${bestRtt}ms)"
            tcpRtt != null -> "Steam Remote Play TCP :$port ready (${tcpRtt}ms)"
            altRtt != null -> "Steam streaming port :27031 reachable (${altRtt}ms)"
            else -> "Steam :$port unreachable (enable Remote Play in Steam Settings)"
        }
        _state.update {
            it.copy(
                isBusy = false,
                isReachable = ok,
                activeProtocol = ExtraRemoteProtocol.STEAM_REMOTE,
                resolvedEndpoint = "$host:$port",
                banner = udpResult?.second.orEmpty(),
                latencyMs = bestRtt,
                statusDetail = detail,
                error = if (ok) null else detail
            )
        }
        onLog(detail)
    }

    /**
     * Clean-room Valve In-Home Streaming UDP :27036 discovery packet:
     * 8-byte signature `FFFFFFFF A05F4C21` + 4-byte LE header length + CMsgRemoteClientBroadcastHeader + discovery payload.
     */
    private fun probeSteamUdpDiscovery(host: String, port: Int): Pair<Long, String>? = runCatching {
        val targetAddr = InetAddress.getByName(host)
        val header = byteArrayOf(0x08, 0x01) // client_id = 1, msg_type = k_ERemoteClientBroadcastMsgDiscovery (0/1)
        val body = byteArrayOf(0x08, 0x01) // seq_num = 1
        val pkt = ByteArray(8 + 4 + header.size + 4 + body.size)
        // Magic: FF FF FF FF A0 5F 4C 21
        pkt[0] = 0xFF.toByte(); pkt[1] = 0xFF.toByte(); pkt[2] = 0xFF.toByte(); pkt[3] = 0xFF.toByte()
        pkt[4] = 0xA0.toByte(); pkt[5] = 0x5F; pkt[6] = 0x4C; pkt[7] = 0x21
        // Header len (LE) = 2
        pkt[8] = header.size.toByte()
        header.copyInto(pkt, 12)
        // Body len (LE) = 2
        val bodyLenOffset = 12 + header.size
        pkt[bodyLenOffset] = body.size.toByte()
        body.copyInto(pkt, bodyLenOffset + 4)

        DatagramSocket().use { sock ->
            sock.soTimeout = 900
            val start = System.currentTimeMillis()
            sock.send(DatagramPacket(pkt, pkt.size, targetAddr, port))
            val rxBuf = ByteArray(1024)
            val rxPkt = DatagramPacket(rxBuf, rxBuf.size)
            sock.receive(rxPkt)
            val rtt = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val asciiTokens = String(rxBuf, 0, rxPkt.length, Charsets.ISO_8859_1)
                .replace(Regex("[^\\x20-\\x7E]"), " ")
                .trim()
                .split(Regex("\\s+"))
                .firstOrNull { it.length >= 3 }
                .orEmpty()
            rtt to asciiTokens
        }
    }.getOrNull()

    private fun runHttpProbe(gen: Long, protocol: ExtraRemoteProtocol, url: String, onLog: (String) -> Unit) {
        val start = System.currentTimeMillis()
        val req = Request.Builder().url(url).get().build()
        val resp = DockHttpClients.shared.newCall(req).execute()
        val code = resp.code
        resp.close()
        val rtt = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        if (gen != genCounter.get()) return

        val ok = code in 200..499
        val msg = "${protocol.label} HTTP $code ready (${rtt}ms)"
        _state.update {
            it.copy(
                isBusy = false,
                isReachable = ok,
                activeProtocol = protocol,
                resolvedEndpoint = url,
                latencyMs = rtt,
                statusDetail = msg,
                error = null
            )
        }
        onLog(msg)
    }

    private fun runNoMachineProbe(gen: Long, host: String, cfg: ExtraRemoteConfig, onLog: (String) -> Unit) {
        val nxPort = cfg.nomachinePort.coerceIn(1, 65535)
        val webPort = cfg.nomachineWebPort.coerceIn(1, 65535)
        val start = System.currentTimeMillis()
        val banner = runCatching {
            Socket().use { s ->
                s.connect(InetSocketAddress(host, nxPort), 3_000)
                s.soTimeout = 700
                val buf = ByteArray(128)
                val n = runCatching { s.getInputStream().read(buf) }.getOrDefault(-1)
                if (n > 0) String(buf, 0, n, Charsets.US_ASCII).trim() else ""
            }
        }.getOrNull()
        val nxRtt = if (banner != null) (System.currentTimeMillis() - start).coerceAtLeast(1L) else null
        val webRtt = probeTcp(host, webPort)
        if (gen != genCounter.get()) return

        val ok = nxRtt != null || webRtt != null
        val detail = when {
            nxRtt != null -> "NoMachine NX :$nxPort live (${nxRtt}ms)"
            webRtt != null -> "NoMachine Web Player :$webPort ready (${webRtt}ms)"
            else -> "NoMachine unreachable on :$nxPort or :$webPort"
        }
        _state.update {
            it.copy(
                isBusy = false,
                isReachable = ok,
                activeProtocol = ExtraRemoteProtocol.NOMACHINE,
                resolvedEndpoint = "$host:$nxPort",
                banner = banner.orEmpty(),
                latencyMs = nxRtt ?: webRtt,
                statusDetail = detail,
                error = if (ok) null else detail
            )
        }
        onLog(detail)
    }

    private suspend fun runDeskflowKvmSession(
        gen: Long,
        host: String,
        cfg: ExtraRemoteConfig,
        onLog: (String) -> Unit
    ) {
        val port = cfg.deskflowPort.coerceIn(1, 65535)
        val screenName = cfg.deskflowScreenName.trim().ifBlank { "DockLink-Android" }
        val start = System.currentTimeMillis()

        val sock = if (cfg.deskflowUseTls) {
            createTrustAllLocalSslSocket(host, port)
        } else {
            Socket().apply {
                connect(InetSocketAddress(host, port), 4_000)
            }
        }
        synchronized(socketLock) {
            if (gen != genCounter.get()) {
                runCatching { sock.close() }
                return
            }
            kvmSocket = sock
        }
        sock.soTimeout = 10_000
        sock.tcpNoDelay = true

        val inp = DataInputStream(sock.getInputStream())
        val out = DataOutputStream(sock.getOutputStream())

        // Synergy / Deskflow length-prefixed packet: 4-byte BE length + payload
        val len = inp.readInt()
        if (len !in 4..256) {
            throw IllegalStateException("Unexpected Deskflow greeting length ($len)")
        }
        val helloBytes = ByteArray(len)
        inp.readFully(helloBytes)
        val rtt = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        val bannerText = String(helloBytes, Charsets.US_ASCII)
        val protoTag = when {
            bannerText.startsWith("Synergy") -> "Synergy/Deskflow"
            bannerText.startsWith("Deskflow") -> "Deskflow"
            bannerText.startsWith("Barrier") -> "Barrier/Deskflow"
            else -> throw IllegalStateException("Host on :$port is not a Deskflow/Synergy server")
        }

        // Send clean-room Synergy/Deskflow client hello: "Synergy" + maj(1) + min(6) + screenName
        val nameBytes = screenName.toByteArray(Charsets.UTF_8)
        val replyPayload = ByteArray(7 + 2 + 2 + 4 + nameBytes.size)
        "Synergy".toByteArray(Charsets.US_ASCII).copyInto(replyPayload, 0)
        // Major = 1, Minor = 6 (widely compatible with Deskflow / Input Leap / Synergy servers)
        replyPayload[7] = 0; replyPayload[8] = 1
        replyPayload[9] = 0; replyPayload[10] = 6
        replyPayload[11] = ((nameBytes.size ushr 24) and 0xFF).toByte()
        replyPayload[12] = ((nameBytes.size ushr 16) and 0xFF).toByte()
        replyPayload[13] = ((nameBytes.size ushr 8) and 0xFF).toByte()
        replyPayload[14] = (nameBytes.size and 0xFF).toByte()
        nameBytes.copyInto(replyPayload, 15)

        out.writeInt(replyPayload.size)
        out.write(replyPayload)
        out.flush()

        if (gen != genCounter.get()) return
        val statusMsg = "$protoTag KVM live ($screenName @ $host:$port · ${rtt}ms)"
        _state.update {
            it.copy(
                isBusy = false,
                isReachable = true,
                isKvmConnected = true,
                activeProtocol = ExtraRemoteProtocol.DESKFLOW,
                resolvedEndpoint = "$host:$port",
                banner = protoTag,
                latencyMs = rtt,
                statusDetail = statusMsg,
                error = null
            )
        }
        onLog(statusMsg)

        // Lightweight keepalive loop: answer server `CALV` heartbeats & detect disconnect cleanly
        while (scope.isActive && gen == genCounter.get() && !sock.isClosed) {
            val pktLen = runCatching { inp.readInt() }.getOrElse { break }
            if (pktLen !in 1..65_536) break
            val payload = ByteArray(pktLen)
            val readOk = runCatching { inp.readFully(payload); true }.getOrDefault(false)
            if (!readOk) break
            if (pktLen >= 4 && payload[0] == 'C'.code.toByte() && payload[1] == 'A'.code.toByte() &&
                payload[2] == 'L'.code.toByte() && payload[3] == 'V'.code.toByte()
            ) {
                runCatching {
                    out.writeInt(4)
                    out.write(byteArrayOf('C'.code.toByte(), 'A'.code.toByte(), 'L'.code.toByte(), 'V'.code.toByte()))
                    out.flush()
                }.getOrElse { break }
            }
            delay(10)
        }

        closeKvmSocketOnly()
        if (gen == genCounter.get()) {
            _state.update {
                it.copy(
                    isBusy = false,
                    isKvmConnected = false,
                    statusDetail = "Deskflow KVM session ended"
                )
            }
        }
    }

    private fun createTrustAllLocalSslSocket(host: String, port: Int): SSLSocket {
        val tm = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        })
        val ctx = SSLContext.getInstance("TLS")
        ctx.init(null, tm, SecureRandom())
        val raw = Socket().apply { connect(InetSocketAddress(host, port), 4_000) }
        val ssl = ctx.socketFactory.createSocket(raw, host, port, true) as SSLSocket
        ssl.startHandshake()
        return ssl
    }

    private fun probeTcp(host: String, port: Int): Long? =
        NetworkEndpointUtils.probeTcpLatencyMs(host, port, timeoutMs = 1_600)

    fun release() {
        disconnectKvm()
        scope.cancel()
    }
}
