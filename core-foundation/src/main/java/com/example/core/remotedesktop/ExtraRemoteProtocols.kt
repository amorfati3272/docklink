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
    val hiddenProtocols: Set<String> = emptySet(),
    val routingByProtocol: Map<String, ClientRoutingPreference> = emptyMap()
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
    fun routingFor(proto: ExtraRemoteProtocol = protocol): ClientRoutingPreference =
        routingByProtocol[proto.id] ?: routingPreference

    fun withRoutingFor(proto: ExtraRemoteProtocol, pref: ClientRoutingPreference): ExtraRemoteConfig =
        copy(
            routingByProtocol = routingByProtocol + (proto.id to pref),
            routingPreference = if (proto == protocol) pref else routingPreference
        )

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
    val error: String? = null,
    val kvmEventsReceived: Long = 0L,
    val kvmEventsSent: Long = 0L,
    val kvmCursorOnScreen: Boolean = false,
    val kvmLastClipboard: String = ""
)

sealed interface DeskflowInputEvent {
    data class ScreenEnter(val x: Int, val y: Int, val seqNum: Int, val modifierMask: Int) : DeskflowInputEvent
    data object ScreenLeave : DeskflowInputEvent
    data class MouseMove(val x: Int, val y: Int) : DeskflowInputEvent
    data class MouseRelMove(val dx: Int, val dy: Int) : DeskflowInputEvent
    data class MouseButton(val buttonId: Int, val pressed: Boolean) : DeskflowInputEvent
    data class MouseWheel(val xDelta: Int, val yDelta: Int) : DeskflowInputEvent
    data class KeyEvent(val keyId: Int, val modifierMask: Int, val buttonCode: Int, val pressed: Boolean) : DeskflowInputEvent
    data class ClipboardText(val text: String) : DeskflowInputEvent
}

/**
 * Pure-Kotlin Synergy / Deskflow 1.6 wire-format packet codec.
 * Supports `QINF`/`DINF`, `CALV`, `CINN`, `COUT`, `DMMV`, `DMRM`, `DMDN`, `DMUP`, `DMWM`,
 * `DKDN`, `DKUP`, `DKRP`, and `DCLP`.
 */
object DeskflowProtocolCodec {
    fun buildClientHello(screenName: String): ByteArray {
        val nameBytes = screenName.toByteArray(Charsets.UTF_8)
        val bb = java.nio.ByteBuffer.allocate(7 + 2 + 2 + 4 + nameBytes.size)
        bb.put("Synergy".toByteArray(Charsets.US_ASCII))
        bb.putShort(1)
        bb.putShort(6)
        bb.putInt(nameBytes.size)
        bb.put(nameBytes)
        return bb.array()
    }

    fun buildScreenInfo(width: Int, height: Int, cursorX: Int = 0, cursorY: Int = 0): ByteArray {
        val bb = java.nio.ByteBuffer.allocate(4 + 14)
        bb.put("DINF".toByteArray(Charsets.US_ASCII))
        bb.putShort(0) // left
        bb.putShort(0) // top
        bb.putShort(width.coerceIn(320, 7680).toShort())
        bb.putShort(height.coerceIn(240, 4320).toShort())
        bb.putShort(0) // warp size
        bb.putShort(cursorX.coerceIn(0, width).toShort())
        bb.putShort(cursorY.coerceIn(0, height).toShort())
        return bb.array()
    }

    fun buildKeepAlive(): ByteArray = "CALV".toByteArray(Charsets.US_ASCII)

    fun buildMouseMove(x: Int, y: Int): ByteArray = java.nio.ByteBuffer.allocate(8).apply {
        put("DMMV".toByteArray(Charsets.US_ASCII))
        putShort(x.toShort())
        putShort(y.toShort())
    }.array()

    fun buildMouseRelMove(dx: Int, dy: Int): ByteArray = java.nio.ByteBuffer.allocate(8).apply {
        put("DMRM".toByteArray(Charsets.US_ASCII))
        putShort(dx.toShort())
        putShort(dy.toShort())
    }.array()

    fun buildMouseButton(buttonId: Int, pressed: Boolean): ByteArray = java.nio.ByteBuffer.allocate(5).apply {
        put((if (pressed) "DMDN" else "DMUP").toByteArray(Charsets.US_ASCII))
        put(buttonId.coerceIn(1, 5).toByte())
    }.array()

    fun buildMouseWheel(xDelta: Int, yDelta: Int): ByteArray = java.nio.ByteBuffer.allocate(8).apply {
        put("DMWM".toByteArray(Charsets.US_ASCII))
        putShort(xDelta.toShort())
        putShort(yDelta.toShort())
    }.array()

    fun buildKeyEvent(keyId: Int, modifierMask: Int, buttonCode: Int, pressed: Boolean): ByteArray =
        java.nio.ByteBuffer.allocate(10).apply {
            put((if (pressed) "DKDN" else "DKUP").toByteArray(Charsets.US_ASCII))
            putShort(keyId.toShort())
            putShort(modifierMask.toShort())
            putShort(buttonCode.toShort())
        }.array()

    fun buildClipboardData(text: String, seqNum: Int = 1): ByteArray {
        val utf8 = text.toByteArray(Charsets.UTF_8)
        // Synergy clipboard format: [numFormats:4][formatId=0(text):4][len:4][utf8]
        val fmtPayload = java.nio.ByteBuffer.allocate(12 + utf8.size).apply {
            putInt(1)
            putInt(0) // kText
            putInt(utf8.size)
            put(utf8)
        }.array()
        return java.nio.ByteBuffer.allocate(4 + 1 + 4 + 1 + 4 + fmtPayload.size).apply {
            put("DCLP".toByteArray(Charsets.US_ASCII))
            put(0) // clipboard id 0
            putInt(seqNum)
            put(0) // mark: single chunk
            putInt(fmtPayload.size)
            put(fmtPayload)
        }.array()
    }

    fun parseServerPacket(payload: ByteArray): DeskflowInputEvent? {
        if (payload.size < 4) return null
        val tag = String(payload, 0, 4, Charsets.US_ASCII)
        val bb = java.nio.ByteBuffer.wrap(payload, 4, payload.size - 4)
        return when (tag) {
            "CINN" -> if (bb.remaining() >= 10) {
                DeskflowInputEvent.ScreenEnter(
                    x = bb.short.toInt(),
                    y = bb.short.toInt(),
                    seqNum = bb.int,
                    modifierMask = bb.short.toInt() and 0xFFFF
                )
            } else null
            "COUT" -> DeskflowInputEvent.ScreenLeave
            "DMMV" -> if (bb.remaining() >= 4) {
                DeskflowInputEvent.MouseMove(bb.short.toInt(), bb.short.toInt())
            } else null
            "DMRM" -> if (bb.remaining() >= 4) {
                DeskflowInputEvent.MouseRelMove(bb.short.toInt(), bb.short.toInt())
            } else null
            "DMDN" -> if (bb.remaining() >= 1) {
                DeskflowInputEvent.MouseButton(bb.get().toInt() and 0xFF, pressed = true)
            } else null
            "DMUP" -> if (bb.remaining() >= 1) {
                DeskflowInputEvent.MouseButton(bb.get().toInt() and 0xFF, pressed = false)
            } else null
            "DMWM" -> if (bb.remaining() >= 4) {
                DeskflowInputEvent.MouseWheel(bb.short.toInt(), bb.short.toInt())
            } else null
            "DKDN", "DKRP" -> if (bb.remaining() >= 6) {
                val keyId = bb.short.toInt() and 0xFFFF
                val mod = bb.short.toInt() and 0xFFFF
                val btn = bb.short.toInt() and 0xFFFF
                DeskflowInputEvent.KeyEvent(keyId, mod, btn, pressed = true)
            } else null
            "DKUP" -> if (bb.remaining() >= 6) {
                val keyId = bb.short.toInt() and 0xFFFF
                val mod = bb.short.toInt() and 0xFFFF
                val btn = bb.short.toInt() and 0xFFFF
                DeskflowInputEvent.KeyEvent(keyId, mod, btn, pressed = false)
            } else null
            "DCLP" -> {
                // Skip [id:1][seq:4][mark:1][dataLen:4] and extract first UTF-8 text entry
                if (bb.remaining() >= 10) {
                    bb.get() // id
                    bb.int // seq
                    bb.get() // mark
                    val dataLen = bb.int
                    if (dataLen in 12..bb.remaining()) {
                        val fmtCount = bb.int
                        if (fmtCount >= 1 && bb.remaining() >= 8) {
                            bb.int // fmtId
                            val txtLen = bb.int
                            if (txtLen in 1..bb.remaining()) {
                                val txtBytes = ByteArray(txtLen)
                                bb.get(txtBytes)
                                DeskflowInputEvent.ClipboardText(String(txtBytes, Charsets.UTF_8))
                            } else null
                        } else null
                    } else null
                } else null
            }
            else -> null
        }
    }
}

/**
 * Clean-room Kotlin handler for RustDesk, Xpra, Selkies, NoMachine, and Deskflow:
 * - RustDesk: probes direct IP port (:21118) + optional self-hosted hbbs relay (:21116).
 * - Xpra: HTTP/HTTPS HTML5 endpoint probe + parameterized HTML5 launcher URL builder.
 * - Selkies: HTTP/HTTPS WebRTC endpoint probe + low-latency WebRTC URL builder.
 * - NoMachine: NX TCP (:4000) + Web Player (:4443) probe.
 * - Deskflow: clean-room Synergy/Deskflow 1.6 TCP/TLS KVM client with bidirectional mouse,
 *   keyboard, wheel, screen enter/leave, clipboard sync, and keepalive (`CALV`).
 */
class ExtraRemoteClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(ExtraRemoteState())
    val state: StateFlow<ExtraRemoteState> = _state.asStateFlow()

    private val socketLock = Any()
    private val writeLock = Any()
    @Volatile
    private var kvmSocket: Socket? = null
    @Volatile
    private var kvmOut: DataOutputStream? = null
    private var activeJob: Job? = null
    private val genCounter = AtomicLong(0L)

    /** Callback invoked whenever the Deskflow server sends mouse, keyboard, wheel, or clipboard input to this device. */
    @Volatile var onDeskflowInput: ((DeskflowInputEvent) -> Unit)? = null

    /** Screen dimensions reported to the Deskflow server in `DINF`. */
    @Volatile var deskflowScreenWidth: Int = 1080
    @Volatile var deskflowScreenHeight: Int = 2400

    private fun writeKvmPacket(payload: ByteArray): Boolean {
        val ok = synchronized(writeLock) {
            val out = kvmOut ?: return@synchronized false
            runCatching {
                out.writeInt(payload.size)
                out.write(payload)
                out.flush()
                true
            }.getOrDefault(false)
        }
        if (ok) {
            _state.update { it.copy(kvmEventsSent = it.kvmEventsSent + 1L) }
        }
        return ok
    }

    fun sendDeskflowMouseMove(x: Int, y: Int): Boolean =
        writeKvmPacket(DeskflowProtocolCodec.buildMouseMove(x, y))

    fun sendDeskflowMouseRelMove(dx: Int, dy: Int): Boolean =
        writeKvmPacket(DeskflowProtocolCodec.buildMouseRelMove(dx, dy))

    fun sendDeskflowMouseButton(buttonId: Int, pressed: Boolean): Boolean =
        writeKvmPacket(DeskflowProtocolCodec.buildMouseButton(buttonId, pressed))

    fun sendDeskflowMouseWheel(xDelta: Int, yDelta: Int): Boolean =
        writeKvmPacket(DeskflowProtocolCodec.buildMouseWheel(xDelta, yDelta))

    fun sendDeskflowKey(keyId: Int, modifierMask: Int = 0, buttonCode: Int = 0, pressed: Boolean): Boolean =
        writeKvmPacket(DeskflowProtocolCodec.buildKeyEvent(keyId, modifierMask, buttonCode, pressed))

    fun sendDeskflowClipboard(text: String): Boolean {
        if (text.isBlank()) return false
        return writeKvmPacket(DeskflowProtocolCodec.buildClipboardData(text))
    }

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

        // Send clean-room Synergy/Deskflow 1.6 client hello
        val replyPayload = DeskflowProtocolCodec.buildClientHello(screenName)
        synchronized(writeLock) {
            kvmOut = out
            out.writeInt(replyPayload.size)
            out.write(replyPayload)
            out.flush()
        }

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
                kvmEventsReceived = 0L,
                kvmEventsSent = 0L,
                kvmCursorOnScreen = false,
                statusDetail = statusMsg,
                error = null
            )
        }
        onLog(statusMsg)

        // Full bidirectional Synergy/Deskflow 1.6 packet loop
        while (scope.isActive && gen == genCounter.get() && !sock.isClosed) {
            val pktLen = runCatching { inp.readInt() }.getOrElse { break }
            if (pktLen !in 1..524_288) break
            val payload = ByteArray(pktLen)
            val readOk = runCatching { inp.readFully(payload); true }.getOrDefault(false)
            if (!readOk) break
            if (pktLen < 4) continue

            val tag = String(payload, 0, 4, Charsets.US_ASCII)
            when (tag) {
                "QINF" -> {
                    val dinf = DeskflowProtocolCodec.buildScreenInfo(deskflowScreenWidth, deskflowScreenHeight)
                    if (!writeKvmPacket(dinf)) break
                }
                "CALV" -> {
                    if (!writeKvmPacket(DeskflowProtocolCodec.buildKeepAlive())) break
                }
                "CIAK", "CROP", "DSOP", "CNOP" -> {
                    // Info acknowledged / reset options / set options / noop
                }
                "CBYE" -> break
                else -> {
                    val event = DeskflowProtocolCodec.parseServerPacket(payload)
                    if (event != null) {
                        _state.update { cur ->
                            val nextOnScreen = when (event) {
                                is DeskflowInputEvent.ScreenEnter -> true
                                is DeskflowInputEvent.ScreenLeave -> false
                                else -> cur.kvmCursorOnScreen
                            }
                            val nextClip = if (event is DeskflowInputEvent.ClipboardText) event.text else cur.kvmLastClipboard
                            cur.copy(
                                kvmEventsReceived = cur.kvmEventsReceived + 1L,
                                kvmCursorOnScreen = nextOnScreen,
                                kvmLastClipboard = nextClip
                            )
                        }
                        onDeskflowInput?.invoke(event)
                    }
                }
            }
        }

        synchronized(writeLock) { kvmOut = null }
        closeKvmSocketOnly()
        if (gen == genCounter.get()) {
            _state.update {
                it.copy(
                    isBusy = false,
                    isKvmConnected = false,
                    kvmCursorOnScreen = false,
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
