package com.example.core.model

enum class RemoteMode(
    val id: String,
    val title: String,
    val shortLabel: String,
    val description: String
) {
    VIRTUAL_DISPLAY(
        id = "virtual_display",
        title = "Dock Mode",
        shortLabel = "Dock",
        description = "Virtual display session via --new-display"
    ),
    MIRROR(
        id = "mirror",
        title = "Mirror Mode",
        shortLabel = "Mirror",
        description = "Zero-copy low-latency primary screen mirror"
    ),
    GAME_MODE(
        id = "game_mode",
        title = "Game Mode",
        shortLabel = "Game",
        description = "Launch target games/emulators in low-latency stream"
    ),
    MIC_AUDIO(
        id = "mic_audio",
        title = "Audio Mode",
        shortLabel = "Audio",
        description = "Low-latency mic & device audio stream"
    ),
    REMOTE_CAM(
        id = "remote_cam",
        title = "Camera Mode",
        shortLabel = "Camera",
        description = "Live rear/front camera feed (--video-source=camera)"
    );

    companion object {
        fun fromId(id: String): RemoteMode = entries.firstOrNull { it.id == id } ?: VIRTUAL_DISPLAY
    }
}

enum class InputSubset(val id: String, val label: String) {
    ALL("all", "All Inputs"),
    MOUSE("mouse", "Mouse Only"),
    KEYBOARD("keyboard", "Keyboard Only"),
    CONTROLLER("controller", "Controller Only")
}

enum class CursorMode(val id: String, val label: String, val scrcpyMouseArg: String) {
    ANDROID_UHID("uhid", "Android (UHID)", "uhid"),
    SDK_POINTER("sdk", "SDK Pointer", "sdk")
}

enum class VideoCodecType(val id: String, val label: String, val mimeType: String, val scrcpyArg: String) {
    H264("h264", "H.264", "video/avc", "h264"),
    HEVC("h265", "H.265 / HEVC", "video/hevc", "h265"),
    AV1("av1", "AV1", "video/av01", "av1");

    companion object {
        fun fromId(id: String): VideoCodecType = entries.firstOrNull { it.id == id } ?: H264
    }
}

enum class AudioCodecType(val id: String, val label: String, val scrcpyArg: String) {
    OPUS("opus", "Opus (Low Latency)", "opus"),
    AAC("aac", "AAC", "aac"),
    RAW_PCM("raw", "Raw PCM", "raw");

    companion object {
        fun fromId(id: String): AudioCodecType = entries.firstOrNull { it.id == id } ?: OPUS
    }
}

enum class CameraFacing(val id: String, val label: String) {
    BACK("back", "Rear Camera"),
    FRONT("front", "Front Camera")
}

data class TargetAppEntry(
    val packageName: String,
    val label: String,
    val category: Category
) {
    enum class Category(val label: String) {
        LAUNCHER("Launchers"),
        GAME("Games"),
        OTHER("Other Apps")
    }
}

data class MoonlightFork(
    val id: String,
    val name: String,
    val packageName: String,
    val isInstalled: Boolean
)

enum class ResolutionTier(val id: String, val label: String, val shortEdge: Int) {
    P480("480p", "480p", 480),
    P720("720p", "720p", 720),
    P1080("1080p", "1080p", 1080),
    P1440("1440p", "1440p", 1440),
    P2160("2160p", "2160p 4K", 2160)
}

enum class DisplayAspectRatio(val id: String, val label: String, val widthRatio: Int, val heightRatio: Int) {
    RATIO_16_9("16_9", "16:9", 16, 9),
    RATIO_18_9("18_9", "18:9", 18, 9),
    RATIO_21_9("21_9", "21:9", 21, 9)
}

enum class DisplayOrientation(val id: String, val label: String) {
    HORIZONTAL("horizontal", "Horizontal"),
    VERTICAL("vertical", "Vertical")
}

data class StreamConfig(
    val mode: RemoteMode = RemoteMode.VIRTUAL_DISPLAY,
    val resolutionTier: ResolutionTier = ResolutionTier.P1080,
    val aspectRatio: DisplayAspectRatio = DisplayAspectRatio.RATIO_16_9,
    val orientation: DisplayOrientation = DisplayOrientation.HORIZONTAL,
    val width: Int = 1920,
    val height: Int = 1080,
    val dpi: Int = 240,
    val maxFps: Int = 60,
    val bitrateMbps: Int = 12,
    val videoCodec: VideoCodecType = VideoCodecType.H264,
    val audioCodec: AudioCodecType = AudioCodecType.OPUS,
    val cameraFacing: CameraFacing = CameraFacing.BACK,
    val inputSubset: InputSubset = InputSubset.ALL,
    val cursorMode: CursorMode = CursorMode.ANDROID_UHID,
    val launchAppPackage: String = "",
    val turnScreenOff: Boolean = true,
    val stayAwake: Boolean = true,
    val lowLatencyDecoder: Boolean = true,
    val scrcpyPort: Int = 27183
) {
    fun withDisplayGeometry(
        tier: ResolutionTier = this.resolutionTier,
        ratio: DisplayAspectRatio = this.aspectRatio,
        orient: DisplayOrientation = this.orientation
    ): StreamConfig {
        val shortEdge = tier.shortEdge
        val rawLong = (shortEdge * ratio.widthRatio) / ratio.heightRatio
        // Hardware video encoders (H.264 / HEVC / AV1) require 8-pixel macroblock alignment
        val longEdge = ((rawLong + 4) / 8) * 8
        val (w, h) = when (orient) {
            DisplayOrientation.HORIZONTAL -> longEdge to shortEdge
            DisplayOrientation.VERTICAL -> shortEdge to longEdge
        }
        return copy(
            resolutionTier = tier,
            aspectRatio = ratio,
            orientation = orient,
            width = w,
            height = h
        )
    }

    fun buildScrcpyCommand(serial: String): String {
        val parts = mutableListOf("scrcpy", "-s", serial)
        when (mode) {
            RemoteMode.VIRTUAL_DISPLAY -> {
                parts += "--new-display=${width}x${height}/$dpi"
                parts += "--video-codec=${videoCodec.scrcpyArg}"
                parts += "--max-fps=$maxFps"
                parts += "--video-bit-rate=${bitrateMbps}M"
                parts += "--mouse=${cursorMode.scrcpyMouseArg}"
                parts += "--audio-codec=${audioCodec.scrcpyArg}"
            }
            RemoteMode.MIRROR -> {
                parts += "--video-codec=${videoCodec.scrcpyArg}"
                parts += "--max-fps=$maxFps"
                parts += "--video-bit-rate=${bitrateMbps}M"
                parts += "--max-size=${maxOf(width, height)}"
                if (turnScreenOff) parts += "--turn-screen-off"
                if (stayAwake) parts += "--stay-awake"
            }
            RemoteMode.GAME_MODE -> {
                parts += "--new-display=${width}x${height}/$dpi"
                parts += "--video-codec=${videoCodec.scrcpyArg}"
                parts += "--max-fps=$maxFps"
                parts += "--video-bit-rate=${bitrateMbps}M"
                parts += "--mouse=${cursorMode.scrcpyMouseArg}"
                parts += "--gamepad=uhid"
                if (launchAppPackage.isNotBlank()) parts += "--start-app=$launchAppPackage"
            }
            RemoteMode.MIC_AUDIO -> {
                parts += "--no-video"
                parts += "--audio-source=mic"
                parts += "--audio-codec=${audioCodec.scrcpyArg}"
                parts += "--audio-buffer=20"
            }
            RemoteMode.REMOTE_CAM -> {
                parts += "--video-source=camera"
                parts += "--camera-facing=${cameraFacing.id}"
                parts += "--camera-size=${width}x${height}"
                parts += "--camera-fps=$maxFps"
                parts += "--video-codec=${videoCodec.scrcpyArg}"
                parts += "--video-bit-rate=${bitrateMbps}M"
            }
        }
        return parts.joinToString(" ")
    }

    fun buildUhidShareCommand(serial: String): String {
        val parts = mutableListOf("scrcpy", "-s", serial, "--no-video", "--no-audio")
        when (inputSubset) {
            InputSubset.ALL -> {
                parts += "--mouse=${cursorMode.scrcpyMouseArg}"
                parts += "--keyboard=uhid"
                parts += "--gamepad=uhid"
            }
            InputSubset.MOUSE -> parts += "--mouse=${cursorMode.scrcpyMouseArg}"
            InputSubset.KEYBOARD -> parts += "--keyboard=uhid"
            InputSubset.CONTROLLER -> parts += "--gamepad=uhid"
        }
        return parts.joinToString(" ")
    }
}

enum class AdbConnectionState {
    DISCONNECTED,
    CONNECTING,
    AWAITING_AUTHORIZATION,
    CONNECTED,
    ERROR
}

data class DeviceTelemetry(
    val model: String = "Unknown",
    val androidVersion: String = "-",
    val batteryLevel: Int = -1,
    val isCharging: Boolean = false,
    val resolution: String = "-",
    val displayCount: Int = 1
)

/**
 * Snapshot of a target device's screen & display settings captured right after ADB connects
 * (before DockLink applies any virtual display or screen overrides), used to restore the exact
 * pre-connection state manually or automatically when a stream/connection ends.
 */
data class TargetDisplaySnapshot(
    val endpoint: String = "",
    val capturedAtMs: Long = 0L,
    val physicalSize: String? = null,
    val overrideSize: String? = null,
    val physicalDensity: Int? = null,
    val overrideDensity: Int? = null,
    val overlayDisplayDevices: String? = null,
    val accelerometerRotation: Int? = null,
    val userRotation: Int? = null
) {
    fun summaryLabel(): String {
        val size = overrideSize ?: physicalSize ?: "Default size"
        val dpi = overrideDensity ?: physicalDensity
        val dpiPart = if (dpi != null) " • ${dpi} DPI" else ""
        val overlayPart = if (!overlayDisplayDevices.isNullOrBlank()) " • overlay" else ""
        return "$size$dpiPart$overlayPart"
    }

    fun serialize(): String = listOf(
        endpoint.replace("|", ""),
        capturedAtMs.toString(),
        physicalSize.orEmpty(),
        overrideSize.orEmpty(),
        physicalDensity?.toString().orEmpty(),
        overrideDensity?.toString().orEmpty(),
        overlayDisplayDevices.orEmpty().replace("|", ""),
        accelerometerRotation?.toString().orEmpty(),
        userRotation?.toString().orEmpty()
    ).joinToString("|")

    companion object {
        fun deserialize(raw: String): TargetDisplaySnapshot? {
            if (raw.isBlank()) return null
            val parts = raw.split("|")
            if (parts.size < 9) return null
            val ep = parts[0].trim()
            if (ep.isBlank()) return null
            return TargetDisplaySnapshot(
                endpoint = ep,
                capturedAtMs = parts[1].toLongOrNull() ?: 0L,
                physicalSize = parts[2].ifBlank { null },
                overrideSize = parts[3].ifBlank { null },
                physicalDensity = parts[4].toIntOrNull(),
                overrideDensity = parts[5].toIntOrNull(),
                overlayDisplayDevices = parts[6].ifBlank { null },
                accelerometerRotation = parts[7].toIntOrNull(),
                userRotation = parts[8].toIntOrNull()
            )
        }
    }
}

data class StreamTelemetry(
    val isStreaming: Boolean = false,
    val transportLabel: String = "Idle",
    val activeMode: RemoteMode = RemoteMode.VIRTUAL_DISPLAY,
    val fps: Float = 0f,
    val decodeLatencyMs: Float = 0f,
    val bitrateMbps: Float = 0f,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val totalFrames: Long = 0L,
    val audioLevelDb: Float = -60f,
    val codecName: String = "None",
    val statusDetail: String = "Ready"
)

data class DiscoveredAdbService(
    val serviceName: String,
    val host: String,
    val port: Int,
    val serviceType: String,
    val isPairingService: Boolean
)

data class NetworkSnapshot(
    val lanIp: String? = null,
    val tailscaleIp: String? = null,
    val isTailscaleActive: Boolean = false,
    val activeInterfaceName: String = "Offline",
    val dockBatteryPct: Int = -1,
    val dockIsCharging: Boolean = false,
    val dockTempC: Float = 0f
)

data class HardwareCodecInfo(
    val mimeType: String,
    val codecName: String,
    val isHardwareAccelerated: Boolean,
    val supportsLowLatency: Boolean
)
