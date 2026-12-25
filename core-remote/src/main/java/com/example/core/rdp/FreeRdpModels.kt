package com.example.core.rdp

enum class RdpHostRoute(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    LAN("lan", "LAN"),
    TAILNET("tailnet", "Tailnet"),
    WIREGUARD("wireguard", "WireGuard");

    fun resolveHost(
        lanHost: String,
        tailnetHost: String,
        wireguardHost: String
    ): String {
        val lan = lanHost.trim()
        val tn = tailnetHost.trim()
        val wg = wireguardHost.trim()
        return when (this) {
            LAN -> lan.ifBlank { tn.ifBlank { wg } }
            TAILNET -> tn.ifBlank { wg.ifBlank { lan } }
            WIREGUARD -> wg.ifBlank { tn.ifBlank { lan } }
            AUTO -> tn.ifBlank { wg.ifBlank { lan } }
        }
    }

    companion object {
        fun fromId(id: String?): RdpHostRoute = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class RdpSecurityMode(val id: String, val label: String, val requestedProtocols: Int) {
    AUTO("auto", "Auto (NLA/TLS)", 0x03),
    NLA("nla", "NLA (CredSSP)", 0x02),
    TLS("tls", "TLS", 0x01),
    RDP("rdp", "Standard RDP", 0x00);

    companion object {
        fun fromId(id: String?): RdpSecurityMode = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class RdpColorDepth(val id: String, val label: String, val bpp: Int) {
    BPP_32("32", "32-bit", 32),
    BPP_24("24", "24-bit", 24),
    BPP_16("16", "16-bit", 16);

    companion object {
        fun fromId(id: String?): RdpColorDepth = entries.firstOrNull { it.id == id } ?: BPP_32
    }
}

enum class RdpAudioMode(val id: String, val label: String) {
    LOCAL("local", "Play Here"),
    REMOTE("remote", "Host PC"),
    OFF("off", "Muted");

    companion object {
        fun fromId(id: String?): RdpAudioMode = entries.firstOrNull { it.id == id } ?: LOCAL
    }
}

data class FreeRdpConfig(
    val hostRoute: RdpHostRoute = RdpHostRoute.AUTO,
    val lanHost: String = "",
    val tailnetHost: String = "",
    val wireguardHost: String = "",
    val port: Int = 3389,
    val username: String = "",
    val domain: String = "",
    val password: String = "",
    val securityMode: RdpSecurityMode = RdpSecurityMode.AUTO,
    val colorDepth: RdpColorDepth = RdpColorDepth.BPP_32,
    val audioMode: RdpAudioMode = RdpAudioMode.LOCAL,
    val gfxRemoteFx: Boolean = true,
    val dynamicResize: Boolean = true,
    val clipboardSync: Boolean = true,
    val driveRedirect: Boolean = false,
    val micRedirect: Boolean = false,
    val multiMonitor: Boolean = false,
    val ignoreCertErrors: Boolean = true,
    val fontSmoothing: Boolean = true,
    val compression: Boolean = true,
    val keepAliveSec: Int = 30
) {
    fun resolveEndpoint(fallbackLan: String = "", fallbackTailnet: String = "", fallbackWg: String = ""): String =
        hostRoute.resolveHost(
            lanHost = lanHost.ifBlank { fallbackLan },
            tailnetHost = tailnetHost.ifBlank { fallbackTailnet },
            wireguardHost = wireguardHost.ifBlank { fallbackWg }
        )

    fun buildFreeRdpCommand(fallbackLan: String = "", fallbackTailnet: String = "", fallbackWg: String = ""): String {
        val h = resolveEndpoint(fallbackLan, fallbackTailnet, fallbackWg).ifBlank { "192.168.1.100" }
        val cleanHost = h.substringBefore(':')
        val parsedPort = h.substringAfter(':', "").toIntOrNull() ?: port.coerceIn(1, 65535)
        return buildList {
            add("xfreerdp /v:$cleanHost:$parsedPort")
            if (username.isNotBlank()) add("/u:$username")
            if (domain.isNotBlank()) add("/d:$domain")
            add("/bpp:${colorDepth.bpp}")
            if (dynamicResize) add("/dynamic-resolution")
            if (clipboardSync) add("+clipboard")
            if (gfxRemoteFx) add("/gfx:AVC444")
            if (fontSmoothing) add("+fonts")
            if (driveRedirect) add("+home-drive")
            if (micRedirect) add("/microphone")
            if (multiMonitor) add("/multimon")
            if (ignoreCertErrors) add("/cert:ignore")
            when (audioMode) {
                RdpAudioMode.LOCAL -> add("/sound:sys:pulse")
                RdpAudioMode.REMOTE -> add("/audio-mode:1")
                RdpAudioMode.OFF -> add("/audio-mode:2")
            }
            when (securityMode) {
                RdpSecurityMode.NLA -> add("/sec:nla")
                RdpSecurityMode.TLS -> add("/sec:tls")
                RdpSecurityMode.RDP -> add("/sec:rdp")
                RdpSecurityMode.AUTO -> Unit
            }
        }.joinToString(" ")
    }
}

data class FreeRdpSessionState(
    val isConnecting: Boolean = false,
    val isConnected: Boolean = false,
    val isProbing: Boolean = false,
    val isNativeAvailable: Boolean = true,
    val endpoint: String = "",
    val routeLabel: String = "",
    val negotiatedProtocol: String = "",
    val latencyMs: Long? = null,
    val needsCredentials: Boolean = false,
    val framebufferWidth: Int = 0,
    val framebufferHeight: Int = 0,
    val measuredFps: Float = 0f,
    val framesRendered: Long = 0L,
    val pendingFingerprint: String? = null,
    val statusDetail: String = "Idle",
    val error: String? = null
)
