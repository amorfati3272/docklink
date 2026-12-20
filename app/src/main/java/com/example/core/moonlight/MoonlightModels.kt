package com.example.core.moonlight

enum class MoonlightFramePacingMode(val id: String, val label: String) {
    ULTRA_LOW_LATENCY("low_latency", "Ultra-Low Latency"),
    BALANCED("balanced", "Balanced"),
    SMOOTHEST("smoothest", "Smoothest");

    companion object {
        fun fromId(id: String?): MoonlightFramePacingMode =
            entries.firstOrNull { it.id == id } ?: ULTRA_LOW_LATENCY
    }
}

enum class MoonlightAudioChannels(val id: String, val label: String, val surroundInfo: Int) {
    STEREO("stereo", "Stereo", 0x30002),
    SURROUND_5_1("5_1", "5.1", 0x3F0006),
    SURROUND_7_1("7_1", "7.1", 0x63F0008);

    companion object {
        fun fromId(id: String?): MoonlightAudioChannels =
            entries.firstOrNull { it.id == id } ?: STEREO
    }
}

enum class MoonlightTouchMode(val id: String, val label: String) {
    NATIVE_MULTITOUCH("multitouch", "Multi-Touch"),
    TRACKPAD("trackpad", "Trackpad"),
    DIRECT_MOUSE("mouse", "Direct Mouse");

    companion object {
        fun fromId(id: String?): MoonlightTouchMode =
            entries.firstOrNull { it.id == id } ?: NATIVE_MULTITOUCH
    }
}

data class MoonlightAppEntry(
    val id: Int,
    val title: String,
    val isHdrSupported: Boolean = false
)

data class MoonlightHostInfo(
    val host: String,
    val hostName: String,
    val appVersion: String = "",
    val gfeVersion: String = "",
    val uniqueId: String = "",
    val macAddress: String = "",
    val isPaired: Boolean = false,
    val currentGameId: Int = 0,
    val supportsHevc: Boolean = false,
    val supportsAv1: Boolean = false,
    val supportsHdr: Boolean = false,
    val httpPort: Int = 47989,
    val httpsPort: Int = 47984
)

/**
 * Moonlight V+ enhanced feature set integrated into DockLink's Stream pipeline.
 */
data class MoonlightVPlusConfig(
    val backgroundPlay: Boolean = true,
    val adaptiveBitrate: Boolean = true,
    val adaptiveFloorMbps: Float = 4f,
    val adaptiveCeilingMbps: Float = 50f,
    val framePacing: MoonlightFramePacingMode = MoonlightFramePacingMode.ULTRA_LOW_LATENCY,
    val hdrEnabled: Boolean = false,
    val virtualDisplayOnHost: Boolean = true,
    val audioChannels: MoonlightAudioChannels = MoonlightAudioChannels.STEREO,
    val playAudioOnHost: Boolean = false,
    val touchMode: MoonlightTouchMode = MoonlightTouchMode.NATIVE_MULTITOUCH,
    val showStatsOverlay: Boolean = true,
    val rumbleEnabled: Boolean = true,
    val gyroAimEnabled: Boolean = false,
    val selectedAppId: Int = 0,
    val selectedAppTitle: String = "Desktop"
)

data class MoonlightSessionState(
    val hostInfo: MoonlightHostInfo? = null,
    val apps: List<MoonlightAppEntry> = emptyList(),
    val isQueryingHost: Boolean = false,
    val isPairing: Boolean = false,
    val activePairPin: String? = null,
    val isStreaming: Boolean = false,
    val isBackgroundPlayActive: Boolean = false,
    val activeAppTitle: String = "",
    val effectiveBitrateMbps: Float = 0f,
    val rttMs: Float = 0f,
    val jitterMs: Float = 0f,
    val packetLossPct: Float = 0f,
    val decodeMs: Float = 0f,
    val fps: Float = 0f,
    val activeCodec: String = "H.264",
    val statusMessage: String = "Ready to connect to Sunshine / Apollo",
    val error: String? = null
)
