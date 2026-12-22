package com.example.core.moonlight

import com.example.core.steam.SteamGameShortcut

const val MOONLIGHT_STEAM_VIRTUAL_APP_ID = -100

enum class MoonlightFramePacingMode(val id: String, val label: String) {
    ULTRA_LOW_LATENCY("low_latency", "Ultra-Low Latency"),
    BALANCED("balanced", "Balanced"),
    SMOOTHEST("smoothest", "Smoothest");

    companion object {
        fun fromId(id: String?): MoonlightFramePacingMode =
            entries.firstOrNull { it.id == id } ?: ULTRA_LOW_LATENCY
    }
}

enum class MoonlightPreferredCodec(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    H264("h264", "H.264"),
    HEVC("hevc", "HEVC"),
    AV1("av1", "AV1");

    companion object {
        fun fromId(id: String?): MoonlightPreferredCodec =
            entries.firstOrNull { it.id == id } ?: AUTO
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

enum class MoonlightAudioBitrate(val id: String, val label: String, val kbps: Int) {
    KBPS_64("64k", "64k", 64),
    KBPS_128("128k", "128k", 128),
    KBPS_256("256k", "256k", 256),
    KBPS_512("512k", "512k", 512);

    companion object {
        fun fromId(id: String?): MoonlightAudioBitrate =
            entries.firstOrNull { it.id == id } ?: KBPS_256
    }
}

enum class MoonlightAudioLatency(val id: String, val label: String) {
    LOW("low", "Low Buf"),
    BALANCED("balanced", "Bal Buf"),
    SAFE("safe", "Safe Buf");

    companion object {
        fun fromId(id: String?): MoonlightAudioLatency =
            entries.firstOrNull { it.id == id } ?: LOW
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

/**
 * Controller type hint requested for Sunshine / Apollo / ViGEm host emulation.
 * Actual emulation depends on the host driver (e.g. ViGEmBus / uinput support).
 */
enum class MoonlightControllerSpoof(
    val id: String,
    val label: String,
    val shortLabel: String,
    val queryValue: String,
    val supportsNativeGyro: Boolean,
    val analogTriggers: Boolean,
    val spoofNote: String
) {
    AUTO("auto", "Auto (Host Default)", "Auto", "auto", false, true, "Uses host ViGEm / uinput default + optional DSU UDP gyro"),
    XBOX_360("x360", "Xbox 360 (XInput)", "X360", "x360", false, true, "Best PC compatibility; pair with DSU UDP 26760 for gyro aim"),
    XBOX_ONE("xone", "Xbox One", "XOne", "xone", false, true, "XInput + analog triggers; pair with DSU UDP 26760 for gyro aim"),
    PS4_DS4("ds4", "PS4 DualShock 4", "DS4", "ds4", true, true, "6-axis IMU + analog triggers + touchpad via DS4 / DSU bridge"),
    PS5_DUALSENSE("dualsense", "PS5 DualSense", "DS5", "dualsense", true, true, "6-axis IMU + analog triggers + haptics via DualSense / DSU"),
    SWITCH_PRO("switch", "Switch Pro", "Switch", "switch", true, false, "6-axis IMU + digital ZL/ZR triggers via Switch Pro / DSU");

    companion object {
        fun fromId(id: String?): MoonlightControllerSpoof =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

/**
 * DDC/CI (Display Data Channel / Command Interface) brightness sync mode between
 * Windows/Sunshine host monitor brightness (VCP 0x10) and client window brightness.
 */
enum class MoonlightBrightnessSyncMode(val id: String, val label: String) {
    OFF("off", "Off"),
    HOST_TO_CLIENT("host_to_client", "Host → Client"),
    TWO_WAY("two_way", "Two-Way");

    companion object {
        fun fromId(id: String?): MoonlightBrightnessSyncMode =
            entries.firstOrNull { it.id == id } ?: OFF
    }
}

enum class MoonlightHostRoute(val id: String, val label: String) {
    AUTO_DUAL("auto", "Auto"),
    LAN("lan", "LAN"),
    TAILNET("tailnet", "Tailnet"),
    WIREGUARD("wireguard", "WireGuard");

    fun resolveEndpoint(
        lanHost: String,
        tailnetHost: String,
        wireguardHost: String = "",
        preferTailnetOnAuto: Boolean = false,
        preferWireGuardOnAuto: Boolean = false
    ): String {
        val cleanLan = lanHost.trim()
        val cleanTailnet = tailnetHost.trim()
        val cleanWg = wireguardHost.trim()
        return when (this) {
            TAILNET -> cleanTailnet.ifBlank { cleanWg.ifBlank { cleanLan } }
            WIREGUARD -> cleanWg.ifBlank { cleanTailnet.ifBlank { cleanLan } }
            LAN -> cleanLan.ifBlank { cleanTailnet.ifBlank { cleanWg } }
            AUTO_DUAL -> when {
                preferTailnetOnAuto && cleanTailnet.isNotBlank() -> cleanTailnet
                preferWireGuardOnAuto && cleanWg.isNotBlank() -> cleanWg
                cleanLan.isNotBlank() -> cleanLan
                cleanTailnet.isNotBlank() -> cleanTailnet
                else -> cleanWg
            }
        }
    }

    companion object {
        fun fromId(id: String?): MoonlightHostRoute =
            entries.firstOrNull { it.id == id } ?: AUTO_DUAL
    }
}

enum class MoonlightVideoStretchMode(val id: String, val label: String) {
    FIT("fit", "Fit"),
    FILL("fill", "Fill Crop"),
    STRETCH("stretch", "Stretch");

    companion object {
        fun fromId(id: String?): MoonlightVideoStretchMode =
            entries.firstOrNull { it.id == id } ?: FIT
    }
}

enum class MoonlightBackButtonAction(val id: String, val label: String) {
    EXIT_FULLSCREEN("exit", "Exit Fullscreen"),
    SEND_ESC("esc", "Send Esc"),
    GAMEPAD_GUIDE("guide", "Home / Guide");

    companion object {
        fun fromId(id: String?): MoonlightBackButtonAction =
            entries.firstOrNull { it.id == id } ?: EXIT_FULLSCREEN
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
    val localIp: String = "",
    val externalIp: String = "",
    val ipv6Address: String = "",
    val isPaired: Boolean = false,
    val currentGameId: Int = 0,
    val supportsHevc: Boolean = false,
    val supportsAv1: Boolean = false,
    val supportsHdr: Boolean = false,
    val httpPort: Int = 47989,
    val httpsPort: Int = 47984
)

data class SunshineHostProfile(
    val id: String,
    val name: String = "",
    val lanHost: String = "",
    val tailnetHost: String = "",
    val wireguardHost: String = "",
    val isPaired: Boolean = false,
    val macAddress: String = "",
    val uniqueId: String = "",
    val hostName: String = "",
    val externalHost: String = "",
    val ipv6Host: String = ""
) {
    fun matchesEndpoint(endpoint: String): Boolean {
        val clean = endpoint.trim()
        if (clean.isBlank()) return false
        return lanHost.trim().equals(clean, ignoreCase = true) ||
            tailnetHost.trim().equals(clean, ignoreCase = true) ||
            wireguardHost.trim().equals(clean, ignoreCase = true) ||
            externalHost.trim().equals(clean, ignoreCase = true) ||
            ipv6Host.trim().equals(clean, ignoreCase = true)
    }

    /**
     * Persistent identity match matching regular Moonlight / Artemis V+:
     * prefers server UUID (`uniqueId`), then hardware MAC address, then hostname, then saved endpoint.
     */
    fun matchesIdentity(info: MoonlightHostInfo): Boolean {
        val savedUid = uniqueId.trim()
        val infoUid = info.uniqueId.trim()
        if (savedUid.isNotBlank() && infoUid.isNotBlank()) {
            return savedUid.equals(infoUid, ignoreCase = true)
        }
        val savedMac = macAddress.filter { it.isLetterOrDigit() }.lowercase()
        val infoMac = info.macAddress.filter { it.isLetterOrDigit() }.lowercase()
        if (savedMac.length == 12 && infoMac.length == 12) {
            return savedMac == infoMac
        }
        val savedHostName = hostName.trim()
        val infoHostName = info.hostName.trim()
        if (savedHostName.isNotBlank() && infoHostName.isNotBlank() &&
            savedHostName.equals(infoHostName, ignoreCase = true)
        ) {
            return true
        }
        return matchesEndpoint(info.host) ||
            (info.localIp.isNotBlank() && matchesEndpoint(info.localIp))
    }

    fun hasPersistentIdentity(): Boolean =
        uniqueId.isNotBlank() ||
            macAddress.filter { it.isLetterOrDigit() }.length == 12 ||
            hostName.isNotBlank()

    fun displayLabel(): String =
        name.trim().ifBlank {
            hostName.trim().ifBlank {
                lanHost.trim().ifBlank {
                    tailnetHost.trim().ifBlank {
                        wireguardHost.trim().ifBlank { "PC Host" }
                    }
                }
            }
        }
}

/**
 * Embedded Moonlight enhanced feature set integrated into DockLink's Stream pipeline.
 */
data class MoonlightVPlusConfig(
    val backgroundPlay: Boolean = true,
    val adaptiveBitrate: Boolean = true,
    val adaptiveFloorMbps: Float = 4f,
    val adaptiveCeilingMbps: Float = 50f,
    val framePacing: MoonlightFramePacingMode = MoonlightFramePacingMode.ULTRA_LOW_LATENCY,
    val preferredCodec: MoonlightPreferredCodec = MoonlightPreferredCodec.AUTO,
    val chroma444: Boolean = false,
    val hdrEnabled: Boolean = false,
    val virtualDisplayOnHost: Boolean = true,
    val audioChannels: MoonlightAudioChannels = MoonlightAudioChannels.STEREO,
    val audioBitrate: MoonlightAudioBitrate = MoonlightAudioBitrate.KBPS_256,
    val audioLatency: MoonlightAudioLatency = MoonlightAudioLatency.LOW,
    val muteClientAudio: Boolean = false,
    val micPassthrough: Boolean = false,
    val playAudioOnHost: Boolean = false,
    val touchMode: MoonlightTouchMode = MoonlightTouchMode.NATIVE_MULTITOUCH,
    val controllerSpoof: MoonlightControllerSpoof = MoonlightControllerSpoof.AUTO,
    val brightnessSyncMode: MoonlightBrightnessSyncMode = MoonlightBrightnessSyncMode.OFF,
    val syncedBrightnessPct: Int = 70,
    val wolEnabled: Boolean = false,
    val tailnetHost: String = "",
    val wireguardHost: String = "",
    val hostRoute: MoonlightHostRoute = MoonlightHostRoute.AUTO_DUAL,
    val showStatsOverlay: Boolean = true,
    val rumbleEnabled: Boolean = true,
    val gyroAimEnabled: Boolean = false,
    val selectedAppId: Int = 0,
    val selectedAppTitle: String = "Desktop",
    val savedHosts: List<SunshineHostProfile> = emptyList(),
    val activeHostId: String = "",
    // Fork feature parity (Artemis / Noir / Apollo / Moonlight-Android)
    val lowLatencyDecode: Boolean = true,
    val unlockFps: Boolean = false,
    val fullColorRange: Boolean = false,
    val sopsEnabled: Boolean = true,
    val clipboardSync: Boolean = true,
    val quitOnDisconnect: Boolean = false,
    val swapFaceButtons: Boolean = false,
    val invertScroll: Boolean = false,
    val stickDeadzonePct: Int = 5,
    val volumeKeysRemote: Boolean = false,
    val hostMacAddress: String = "",
    val videoStretchMode: MoonlightVideoStretchMode = MoonlightVideoStretchMode.FIT,
    val backButtonAction: MoonlightBackButtonAction = MoonlightBackButtonAction.EXIT_FULLSCREEN,
    val steamAppId: String = "",
    val steamAutoLaunchAppId: Boolean = false,
    val savedSteamGames: List<SteamGameShortcut> = emptyList()
) {
    fun activeSavedHost(): SunshineHostProfile? =
        savedHosts.firstOrNull { it.id == activeHostId } ?: savedHosts.firstOrNull()

    fun isSteamSelected(): Boolean =
        selectedAppId == MOONLIGHT_STEAM_VIRTUAL_APP_ID ||
            selectedAppTitle.equals("Steam", ignoreCase = true) ||
            selectedAppTitle.startsWith("Steam #", ignoreCase = true)

    fun steamLaunchUri(appIdOverride: String = steamAppId): String {
        val cleanId = appIdOverride.filter { it.isDigit() }
        return if (cleanId.isNotBlank()) "steam://rungameid/$cleanId" else "steam://open/main"
    }
}

data class MoonlightSessionState(
    val hostInfo: MoonlightHostInfo? = null,
    val apps: List<MoonlightAppEntry> = emptyList(),
    val isQueryingHost: Boolean = false,
    val isPairing: Boolean = false,
    val activePairPin: String? = null,
    val isConnecting: Boolean = false,
    val isConnected: Boolean = false,
    val isStreaming: Boolean = false,
    val isBackgroundPlayActive: Boolean = false,
    val activeAppTitle: String = "",
    val effectiveBitrateMbps: Float = 0f,
    val rttMs: Float = 0f,
    val jitterMs: Float = 0f,
    val packetLossPct: Float = 0f,
    val decodeMs: Float = 0f,
    val fps: Float = 0f,
    val droppedNetworkFrames: Int = 0,
    val droppedDecodeFrames: Int = 0,
    val rttHistoryMs: List<Float> = emptyList(),
    val hostBrightnessPct: Int? = null,
    val brightnessBridgeStatus: String = "",
    val lastInputPacketsSent: Long = 0L,
    val lastInputPacketsFailed: Long = 0L,
    val lastInputSummary: String = "",
    val controllerSpoofActive: MoonlightControllerSpoof = MoonlightControllerSpoof.AUTO,
    val activeCodec: String = "H.264",
    val activeHostRouteLabel: String = "",
    val activeSteamLaunchUri: String = "",
    val enetConnected: Boolean = false,
    val enetPacketsSent: Long = 0L,
    val enetPacketsAcknowledged: Long = 0L,
    val enetPacketsFailed: Long = 0L,
    val enetRttMs: Float = 0f,
    val enetStatus: String = "",
    val statusMessage: String = "Ready to connect to Sunshine / Apollo",
    val error: String? = null
)
