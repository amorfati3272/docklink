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

data class StreamConfig(
    val mode: RemoteMode = RemoteMode.VIRTUAL_DISPLAY,
    val width: Int = 1920,
    val height: Int = 1080,
    val dpi: Int = 240,
    val maxFps: Int = 60,
    val bitrateMbps: Int = 12,
    val videoCodec: VideoCodecType = VideoCodecType.H264,
    val audioCodec: AudioCodecType = AudioCodecType.OPUS,
    val cameraFacing: CameraFacing = CameraFacing.BACK,
    val turnScreenOff: Boolean = true,
    val stayAwake: Boolean = true,
    val lowLatencyDecoder: Boolean = true,
    val scrcpyPort: Int = 27183
) {
    fun buildScrcpyCommand(serial: String): String {
        val parts = mutableListOf("scrcpy", "-s", serial)
        when (mode) {
            RemoteMode.VIRTUAL_DISPLAY -> {
                parts += "--new-display=${width}x${height}/$dpi"
                parts += "--video-codec=${videoCodec.scrcpyArg}"
                parts += "--max-fps=$maxFps"
                parts += "--video-bit-rate=${bitrateMbps}M"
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
