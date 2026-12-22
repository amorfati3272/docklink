package com.example.core.vnc

enum class VncHostRoute(val id: String, val label: String) {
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
            AUTO -> lan.ifBlank { tn.ifBlank { wg } }
        }
    }

    companion object {
        fun fromId(id: String?): VncHostRoute = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class VncEncoding(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    TIGHT("tight", "Tight"),
    ZRLE("zrle", "ZRLE"),
    HEXTILE("hextile", "Hextile"),
    RAW("raw", "Raw");

    companion object {
        fun fromId(id: String?): VncEncoding = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class VncColorDepth(val id: String, val label: String, val bpp: Int) {
    BPP_24("24", "24-bit", 32),
    BPP_16("16", "16-bit", 16),
    BPP_8("8", "8-bit", 8);

    companion object {
        fun fromId(id: String?): VncColorDepth = entries.firstOrNull { it.id == id } ?: BPP_24
    }
}

enum class VncScaleMode(val id: String, val label: String) {
    FIT("fit", "Fit"),
    FILL("fill", "Fill"),
    ONE_TO_ONE("1_1", "1:1");

    companion object {
        fun fromId(id: String?): VncScaleMode = entries.firstOrNull { it.id == id } ?: FIT
    }
}

enum class VncInputMode(val id: String, val label: String) {
    TRACKPAD("trackpad", "Trackpad"),
    DIRECT_TOUCH("touch", "Direct Touch"),
    VIEW_ONLY("view", "View Only");

    companion object {
        fun fromId(id: String?): VncInputMode = entries.firstOrNull { it.id == id } ?: TRACKPAD
    }
}

data class VncConfig(
    val hostRoute: VncHostRoute = VncHostRoute.AUTO,
    val lanHost: String = "",
    val tailnetHost: String = "",
    val wireguardHost: String = "",
    val port: Int = 5900,
    val username: String = "",
    val password: String = "",
    val preferredAppPackage: String = "",
    val encoding: VncEncoding = VncEncoding.AUTO,
    val colorDepth: VncColorDepth = VncColorDepth.BPP_24,
    val scaleMode: VncScaleMode = VncScaleMode.FIT,
    val inputMode: VncInputMode = VncInputMode.TRACKPAD,
    val compressionLevel: Int = 6,
    val jpegQuality: Int = 6,
    val viewOnly: Boolean = false,
    val sharedSession: Boolean = true,
    val clipboardSync: Boolean = true,
    val useTls: Boolean = false,
    val showRemoteCursor: Boolean = true,
    val ignoreBell: Boolean = false,
    val keepScreenAwake: Boolean = true,
    val autoReconnect: Boolean = true,
    val lowLatencyNoDelay: Boolean = true
) {
    fun resolveEndpoint(fallbackLan: String = "", fallbackTailnet: String = "", fallbackWg: String = ""): String =
        hostRoute.resolveHost(
            lanHost = lanHost.ifBlank { fallbackLan },
            tailnetHost = tailnetHost.ifBlank { fallbackTailnet },
            wireguardHost = wireguardHost.ifBlank { fallbackWg }
        )

    fun buildVncUri(fallbackLan: String = "", fallbackTailnet: String = "", fallbackWg: String = ""): String {
        val h = resolveEndpoint(fallbackLan, fallbackTailnet, fallbackWg).ifBlank { "192.168.1.100" }
        val cleanHost = h.substringBefore(':')
        val parsedPort = h.substringAfter(':', "").toIntOrNull() ?: port.coerceIn(1, 65535)
        return "vnc://$cleanHost:$parsedPort"
    }
}

data class VncSessionState(
    val isConnecting: Boolean = false,
    val isConnected: Boolean = false,
    val isProbing: Boolean = false,
    val endpoint: String = "",
    val routeLabel: String = "",
    val rfbVersion: String = "",
    val securityTypes: List<String> = emptyList(),
    val latencyMs: Long? = null,
    val inputReady: Boolean = false,
    val framebufferWidth: Int = 0,
    val framebufferHeight: Int = 0,
    val framesRendered: Long = 0L,
    val measuredFps: Float = 0f,
    val remoteClipboard: String = "",
    val lastCommand: String = "",
    val statusDetail: String = "Idle",
    val error: String? = null
)
