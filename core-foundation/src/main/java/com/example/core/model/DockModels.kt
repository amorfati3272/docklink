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
    REMOTE_CAM(
        id = "remote_cam",
        title = "Camera Mode",
        shortLabel = "Camera",
        description = "Live rear/front camera feed (--video-source=camera)"
    ),
    MIC_AUDIO(
        id = "mic_audio",
        title = "Audio Mode",
        shortLabel = "Audio",
        description = "Low-latency mic & device audio stream"
    ),
    MOONLIGHT(
        id = "moonlight",
        title = "Moonlight",
        shortLabel = "Moonlight",
        description = "PC game & desktop stream (Sunshine / Apollo)"
    ),
    STEAM_REMOTE(
        id = "steam_remote",
        title = "Steam Link",
        shortLabel = "Steam Link",
        description = "Steam Remote Play · App & Big Picture Embed"
    ),
    RDP(
        id = "rdp",
        title = "Windows RD",
        shortLabel = "Windows RD",
        description = "Windows Remote Desktop (Embedded FreeRDP / Windows App)"
    ),
    VNC(
        id = "vnc",
        title = "VNC",
        shortLabel = "VNC",
        description = "RFB remote desktop (Embedded VNC / AVNC / bVNC / TigerVNC)"
    ),
    CHROME_REMOTE(
        id = "chrome_remote",
        title = "Chrome Remote",
        shortLabel = "Chrome RD",
        description = "Chrome Remote Desktop app or Built-in Browser"
    ),
    RUSTDESK(
        id = "rustdesk",
        title = "RustDesk",
        shortLabel = "RustDesk",
        description = "P2P / Relay remote desktop (App & Web Client)"
    ),
    XPRA(
        id = "xpra",
        title = "Xpra",
        shortLabel = "Xpra",
        description = "HTML5 remote desktop & seamless Linux/X11 apps"
    ),
    SELKIES(
        id = "selkies",
        title = "Selkies",
        shortLabel = "Selkies",
        description = "Low-latency WebRTC remote desktop"
    ),
    NOMACHINE(
        id = "nomachine",
        title = "NoMachine",
        shortLabel = "NoMachine",
        description = "NX remote desktop (App & Web Player)"
    ),
    DESKFLOW(
        id = "deskflow",
        title = "Deskflow",
        shortLabel = "Deskflow",
        description = "Software KVM (Shared mouse & keyboard over TCP :24800)"
    );

    val isPcRemote: Boolean
        get() = this == MOONLIGHT ||
            this == STEAM_REMOTE ||
            this == RDP ||
            this == VNC ||
            this == CHROME_REMOTE ||
            this == RUSTDESK ||
            this == XPRA ||
            this == SELKIES ||
            this == NOMACHINE ||
            this == DESKFLOW

    val isExtraRemote: Boolean
        get() = this == STEAM_REMOTE ||
            this == RUSTDESK ||
            this == XPRA ||
            this == SELKIES ||
            this == NOMACHINE ||
            this == DESKFLOW

    fun toExtraRemoteProtocolOrNull(): com.example.core.remotedesktop.ExtraRemoteProtocol? = when (this) {
        STEAM_REMOTE -> com.example.core.remotedesktop.ExtraRemoteProtocol.STEAM_REMOTE
        RUSTDESK -> com.example.core.remotedesktop.ExtraRemoteProtocol.RUSTDESK
        XPRA -> com.example.core.remotedesktop.ExtraRemoteProtocol.XPRA
        SELKIES -> com.example.core.remotedesktop.ExtraRemoteProtocol.SELKIES
        NOMACHINE -> com.example.core.remotedesktop.ExtraRemoteProtocol.NOMACHINE
        DESKFLOW -> com.example.core.remotedesktop.ExtraRemoteProtocol.DESKFLOW
        else -> null
    }

    companion object {
        fun fromId(id: String): RemoteMode = entries.firstOrNull { it.id == id } ?: VIRTUAL_DISPLAY

        fun fromExtraRemoteProtocol(protocol: com.example.core.remotedesktop.ExtraRemoteProtocol): RemoteMode = when (protocol) {
            com.example.core.remotedesktop.ExtraRemoteProtocol.STEAM_REMOTE -> STEAM_REMOTE
            com.example.core.remotedesktop.ExtraRemoteProtocol.RUSTDESK -> RUSTDESK
            com.example.core.remotedesktop.ExtraRemoteProtocol.XPRA -> XPRA
            com.example.core.remotedesktop.ExtraRemoteProtocol.SELKIES -> SELKIES
            com.example.core.remotedesktop.ExtraRemoteProtocol.NOMACHINE -> NOMACHINE
            com.example.core.remotedesktop.ExtraRemoteProtocol.DESKFLOW -> DESKFLOW
        }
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

enum class VideoCodecType(val id: String, val label: String, val mimeType: String, val scrcpyArg: String?) {
    AUTO("auto", "Auto", "video/avc", null),
    H264("h264", "H.264", "video/avc", "h264"),
    HEVC("h265", "H.265 / HEVC", "video/hevc", "h265"),
    AV1("av1", "AV1", "video/av01", "av1");

    companion object {
        fun fromId(id: String): VideoCodecType = entries.firstOrNull { it.id == id } ?: AUTO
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

enum class AudioSourceType(
    val id: String,
    val label: String,
    val scrcpyArg: String,
    val description: String
) {
    OUTPUT(
        id = "output",
        label = "Device Audio",
        scrcpyArg = "output",
        description = "Stream connected device internal audio only"
    ),
    PLAYBACK(
        id = "playback",
        label = "Keep Local + Stream",
        scrcpyArg = "playback",
        description = "Stream internal audio while keeping playback on target"
    ),
    MIC(
        id = "mic",
        label = "Microphone",
        scrcpyArg = "mic",
        description = "Stream target microphone input"
    );

    companion object {
        fun fromId(id: String?): AudioSourceType = entries.firstOrNull { it.id == id } ?: OUTPUT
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

enum class ResolutionLabelStyle(val id: String, val label: String, val summary: String) {
    PIXELS("pixels", "480p – 2160p", "Numeric pixel height (480p, 720p, 1080p, 1440p, 2160p)"),
    STANDARD("standard", "SD – UHD", "Broadcast tiers (SD, HD, FHD, QHD, UHD)"),
    K_SCALE("k_scale", "1K – 4K", "Horizontal width tiers (480p, 1K, 2K, 2.5K, 4K)");

    companion object {
        fun fromId(id: String?): ResolutionLabelStyle =
            entries.firstOrNull { it.id == id } ?: PIXELS
    }
}

enum class ResolutionTier(
    val id: String,
    val label: String,
    val standardLabel: String,
    val kLabel: String,
    val shortEdge: Int
) {
    P480("480p", "480p", "SD", "480p", 480),
    P720("720p", "720p", "HD", "1K", 720),
    P1080("1080p", "1080p", "FHD", "2K", 1080),
    P1440("1440p", "1440p", "QHD", "2.5K", 1440),
    P2160("2160p", "2160p", "UHD", "4K", 2160);

    fun labelFor(style: ResolutionLabelStyle): String = when (style) {
        ResolutionLabelStyle.PIXELS -> label
        ResolutionLabelStyle.STANDARD -> standardLabel
        ResolutionLabelStyle.K_SCALE -> kLabel
    }
}

enum class DisplayAspectRatio(val id: String, val label: String, val widthRatio: Int, val heightRatio: Int) {
    RATIO_16_9("16_9", "16:9", 16, 9),
    RATIO_18_9("18_9", "18:9", 18, 9),
    RATIO_21_9("21_9", "21:9", 21, 9)
}

data class AspectRatioOption(
    val id: String,
    val label: String,
    val widthRatio: Int,
    val heightRatio: Int,
    val isNative: Boolean = false,
    val isCustom: Boolean = false
) {
    companion object {
        val DEFAULT_16_9 = AspectRatioOption("16_9", "16:9", 16, 9, false)

        val QUICK_CUSTOM_RATIOS: List<AspectRatioOption> = listOf(
            AspectRatioOption("custom_16_10", "16:10", 16, 10, isCustom = true),
            AspectRatioOption("custom_4_3", "4:3", 4, 3, isCustom = true),
            AspectRatioOption("custom_3_2", "3:2", 3, 2, isCustom = true),
            AspectRatioOption("custom_19_5_9", "19.5:9", 39, 18, isCustom = true),
            AspectRatioOption("custom_20_9", "20:9", 20, 9, isCustom = true),
            AspectRatioOption("custom_32_9", "32:9", 32, 9, isCustom = true),
            AspectRatioOption("custom_1_1", "1:1", 1, 1, isCustom = true)
        )

        fun custom(widthPart: Float, heightPart: Float): AspectRatioOption {
            val safeW = widthPart.coerceIn(0.25f, 100f)
            val safeH = heightPart.coerceIn(0.25f, 100f)
            val longPart = maxOf(safeW, safeH)
            val shortPart = minOf(safeW, safeH)
            // Keep ratio within sane display bounds (1:1 to 4:1)
            val clampedLong = longPart.coerceAtMost(shortPart * 4f)
            val scaledW = kotlin.math.round(clampedLong * 100f).toInt().coerceAtLeast(1)
            val scaledH = kotlin.math.round(shortPart * 100f).toInt().coerceAtLeast(1)
            val g = gcd(scaledW, scaledH)
            val wInt = (scaledW / g).coerceAtLeast(1)
            val hInt = (scaledH / g).coerceAtLeast(1)
            val label = "${formatRatioPart(clampedLong)}:${formatRatioPart(shortPart)}"
            return AspectRatioOption(
                id = "custom_${wInt}_${hInt}",
                label = label,
                widthRatio = wInt,
                heightRatio = hInt,
                isNative = false,
                isCustom = true
            )
        }

        fun fromDimensions(widthPx: Int, heightPx: Int): AspectRatioOption {
            val longEdge = maxOf(widthPx, heightPx).coerceAtLeast(1)
            val shortEdge = minOf(widthPx, heightPx).coerceAtLeast(1)
            val ratio = longEdge.toFloat() / shortEdge.toFloat()
            val presetMatch = DisplayAspectRatio.entries.firstOrNull { preset ->
                kotlin.math.abs(ratio - preset.widthRatio.toFloat() / preset.heightRatio.toFloat()) <= 0.02f
            }
            if (presetMatch != null) {
                return AspectRatioOption(presetMatch.id, presetMatch.label, presetMatch.widthRatio, presetMatch.heightRatio)
            }
            val quickMatch = QUICK_CUSTOM_RATIOS.firstOrNull { opt ->
                kotlin.math.abs(ratio - opt.widthRatio.toFloat() / opt.heightRatio.toFloat()) <= 0.02f
            }
            if (quickMatch != null) return quickMatch
            val g = gcd(longEdge, shortEdge)
            val rw = (longEdge / g).coerceAtLeast(1)
            val rh = (shortEdge / g).coerceAtLeast(1)
            val friendlyLabel = if (rw <= 32 && rh <= 32) {
                "$rw:$rh"
            } else {
                val decimal = kotlin.math.round(ratio * 100f) / 100f
                "${formatRatioPart(decimal)}:1"
            }
            return AspectRatioOption(
                id = "custom_${rw}_${rh}",
                label = friendlyLabel,
                widthRatio = rw,
                heightRatio = rh,
                isNative = false,
                isCustom = true
            )
        }

        private fun formatRatioPart(value: Float): String {
            val rounded = kotlin.math.round(value * 100f) / 100f
            val asInt = rounded.toInt()
            return if (kotlin.math.abs(rounded - asInt) < 0.005f) {
                asInt.toString()
            } else {
                String.format(java.util.Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
            }
        }

        fun buildOptionsForDevice(screenWidthPx: Int, screenHeightPx: Int): List<AspectRatioOption> {
            val presets = DisplayAspectRatio.entries.map {
                AspectRatioOption(it.id, it.label, it.widthRatio, it.heightRatio, isNative = false)
            }
            if (screenWidthPx <= 0 || screenHeightPx <= 0) return presets

            val longEdge = maxOf(screenWidthPx, screenHeightPx)
            val shortEdge = minOf(screenWidthPx, screenHeightPx)
            val nativeRatio = longEdge.toFloat() / shortEdge.toFloat()

            // If native aspect ratio matches one of the standard presets (16:9, 18:9, 21:9), merge them
            val matchIndex = presets.indexOfFirst { preset ->
                val presetRatio = preset.widthRatio.toFloat() / preset.heightRatio.toFloat()
                kotlin.math.abs(nativeRatio - presetRatio) <= 0.045f
            }
            if (matchIndex >= 0) {
                return presets.mapIndexed { idx, opt ->
                    if (idx == matchIndex) opt.copy(label = "${opt.label} (Native)", isNative = true)
                    else opt
                }
            }

            // Otherwise compute a clean friendly native ratio option and suggest it first
            val nativeOpt = when {
                kotlin.math.abs(nativeRatio - 20f / 9f) <= 0.035f ->
                    AspectRatioOption("native_20_9", "20:9 (Native)", 20, 9, isNative = true)
                kotlin.math.abs(nativeRatio - 19.5f / 9f) <= 0.035f ->
                    AspectRatioOption("native_19_5_9", "19.5:9 (Native)", 39, 18, isNative = true)
                kotlin.math.abs(nativeRatio - 19f / 9f) <= 0.035f ->
                    AspectRatioOption("native_19_9", "19:9 (Native)", 19, 9, isNative = true)
                kotlin.math.abs(nativeRatio - 20.5f / 9f) <= 0.035f ->
                    AspectRatioOption("native_20_5_9", "20.5:9 (Native)", 41, 18, isNative = true)
                kotlin.math.abs(nativeRatio - 16f / 10f) <= 0.035f ->
                    AspectRatioOption("native_16_10", "16:10 (Native)", 16, 10, isNative = true)
                kotlin.math.abs(nativeRatio - 3f / 2f) <= 0.035f ->
                    AspectRatioOption("native_3_2", "3:2 (Native)", 3, 2, isNative = true)
                kotlin.math.abs(nativeRatio - 4f / 3f) <= 0.035f ->
                    AspectRatioOption("native_4_3", "4:3 (Native)", 4, 3, isNative = true)
                else -> {
                    val over9HalfSteps = kotlin.math.round(nativeRatio * 18f).toInt().coerceAtLeast(18)
                    val over9Label = if (over9HalfSteps % 2 == 0) {
                        "${over9HalfSteps / 2}:9"
                    } else {
                        "${over9HalfSteps / 2}.5:9"
                    }
                    val g = gcd(longEdge, shortEdge)
                    AspectRatioOption(
                        id = "native_custom",
                        label = "$over9Label (Native)",
                        widthRatio = (longEdge / g).coerceAtLeast(1),
                        heightRatio = (shortEdge / g).coerceAtLeast(1),
                        isNative = true
                    )
                }
            }
            return listOf(nativeOpt) + presets
        }

        private fun gcd(a: Int, b: Int): Int {
            var x = kotlin.math.abs(a)
            var y = kotlin.math.abs(b)
            while (y != 0) {
                val t = x % y
                x = y
                y = t
            }
            return x.coerceAtLeast(1)
        }
    }
}

enum class DisplayOrientation(val id: String, val label: String) {
    HORIZONTAL("horizontal", "Horizontal"),
    VERTICAL("vertical", "Vertical")
}

data class StreamConfig(
    val mode: RemoteMode = RemoteMode.VIRTUAL_DISPLAY,
    val resolutionTier: ResolutionTier = ResolutionTier.P1080,
    val aspectRatio: DisplayAspectRatio = DisplayAspectRatio.RATIO_16_9,
    val aspectRatioOption: AspectRatioOption = AspectRatioOption.DEFAULT_16_9,
    val orientation: DisplayOrientation = DisplayOrientation.HORIZONTAL,
    val isCustomResolution: Boolean = false,
    val width: Int = 1920,
    val height: Int = 1080,
    val dpi: Int = 240,
    val maxFps: Int = 60,
    val bitrateMbps: Float = 0f,
    val videoCodec: VideoCodecType = VideoCodecType.AUTO,
    val audioCodec: AudioCodecType = AudioCodecType.OPUS,
    val audioSource: AudioSourceType = AudioSourceType.OUTPUT,
    val cameraFacing: CameraFacing = CameraFacing.BACK,
    val inputSubset: InputSubset = InputSubset.ALL,
    val cursorMode: CursorMode = CursorMode.ANDROID_UHID,
    val launchAppPackage: String = "",
    val turnScreenOff: Boolean = true,
    val stayAwake: Boolean = true,
    val lowLatencyDecoder: Boolean = true,
    val scrcpyPort: Int = 27183,
    val audioBufferMs: Int = 50,
    val enableAudioWithVideo: Boolean = false,
    val vdDesktopMode: Boolean = false,
    val vdSingleAppMode: Boolean = false,
    val audioDup: Boolean = false,
    val showTouches: Boolean = false,
    val captureOrientationLock: Boolean = false
) {
    fun withDisplayGeometry(
        tier: ResolutionTier = this.resolutionTier,
        ratio: DisplayAspectRatio = this.aspectRatio,
        ratioOption: AspectRatioOption? = null,
        orient: DisplayOrientation = this.orientation
    ): StreamConfig {
        val resolvedOption = ratioOption ?: if (ratio != this.aspectRatio) {
            AspectRatioOption(ratio.id, ratio.label, ratio.widthRatio, ratio.heightRatio)
        } else {
            this.aspectRatioOption
        }
        val matchingEnum = DisplayAspectRatio.entries.firstOrNull { it.id == resolvedOption.id } ?: ratio
        val shortEdge = tier.shortEdge
        val rawLong = (shortEdge.toLong() * resolvedOption.widthRatio) / resolvedOption.heightRatio.coerceAtLeast(1)
        // Hardware video encoders (H.264 / HEVC / AV1) require 8-pixel macroblock alignment
        val longEdge = alignToMacroblock(rawLong.toInt(), min = shortEdge, max = MAX_STREAM_EDGE)
        val (w, h) = when (orient) {
            DisplayOrientation.HORIZONTAL -> longEdge to shortEdge
            DisplayOrientation.VERTICAL -> shortEdge to longEdge
        }
        return copy(
            resolutionTier = tier,
            aspectRatio = matchingEnum,
            aspectRatioOption = resolvedOption,
            orientation = orient,
            isCustomResolution = false,
            width = w,
            height = h
        )
    }

    fun withOrientation(orient: DisplayOrientation): StreamConfig {
        if (!isCustomResolution) return withDisplayGeometry(orient = orient)
        val longEdge = maxOf(width, height)
        val shortEdge = minOf(width, height)
        val (w, h) = when (orient) {
            DisplayOrientation.HORIZONTAL -> longEdge to shortEdge
            DisplayOrientation.VERTICAL -> shortEdge to longEdge
        }
        return copy(
            orientation = orient,
            width = w,
            height = h
        )
    }

    fun withCustomResolution(rawWidth: Int, rawHeight: Int, alignStep: Int = 2): StreamConfig {
        val w = alignToStep(rawWidth, alignStep, min = MIN_STREAM_EDGE, max = MAX_STREAM_EDGE)
        val h = alignToStep(rawHeight, alignStep, min = MIN_STREAM_EDGE, max = MAX_STREAM_EDGE)
        val orient = if (w >= h) DisplayOrientation.HORIZONTAL else DisplayOrientation.VERTICAL
        val derivedRatio = AspectRatioOption.fromDimensions(w, h)
        val matchingEnum = DisplayAspectRatio.entries.firstOrNull { it.id == derivedRatio.id } ?: aspectRatio
        return copy(
            aspectRatio = matchingEnum,
            aspectRatioOption = derivedRatio,
            orientation = orient,
            isCustomResolution = true,
            width = w,
            height = h
        )
    }

    fun withCustomAspectRatio(widthPart: Float, heightPart: Float, alignStep: Int = 8): StreamConfig {
        val orient = if (widthPart < heightPart) DisplayOrientation.VERTICAL else this.orientation
        val customRatio = AspectRatioOption.custom(widthPart, heightPart)
        val base = withDisplayGeometry(ratioOption = customRatio, orient = orient)
        val step = alignStep.coerceIn(2, 16)
        if (step == 8) return base
        val w = alignToStep(base.width, step, min = MIN_STREAM_EDGE, max = MAX_STREAM_EDGE)
        val h = alignToStep(base.height, step, min = MIN_STREAM_EDGE, max = MAX_STREAM_EDGE)
        return base.copy(width = w, height = h)
    }

    companion object {
        const val MIN_STREAM_EDGE = 320
        const val MAX_STREAM_EDGE = 5120

        fun alignToEven(value: Int, min: Int = MIN_STREAM_EDGE, max: Int = MAX_STREAM_EDGE): Int {
            val clamped = value.coerceIn(min, max)
            return if (clamped % 2 == 0) clamped else (clamped - 1).coerceAtLeast(min)
        }

        fun alignToMacroblock(value: Int, min: Int = MIN_STREAM_EDGE, max: Int = MAX_STREAM_EDGE): Int {
            val clamped = value.coerceIn(min, max)
            return (((clamped + 4) / 8) * 8).coerceIn(min, max)
        }

        fun alignToStep(value: Int, step: Int, min: Int = MIN_STREAM_EDGE, max: Int = MAX_STREAM_EDGE): Int {
            val safeStep = when {
                step >= 16 -> 16
                step >= 8 -> 8
                else -> 2
            }
            val clamped = value.coerceIn(min, max)
            if (safeStep == 2) {
                return alignToEven(clamped, min = min, max = max)
            }
            return (((clamped + safeStep / 2) / safeStep) * safeStep).coerceIn(min, max)
        }

        val BITRATE_STOPS_MBPS: List<Float> = listOf(
            0f, 0.5f, 1f, 2f, 3f, 4f, 5f, 6f, 8f, 10f, 12f, 16f, 20f, 24f, 32f, 40f, 50f, 64f, 80f, 100f, 150f
        )

        val FPS_PRESETS: List<Int> = listOf(0, 30, 60, 90, 120)

        val AUDIO_BUFFER_PRESETS_MS: List<Int> = listOf(10, 50, 100, 200, 300)

        const val MIN_AUDIO_BUFFER_MS: Int = 5
        const val MAX_AUDIO_BUFFER_MS: Int = 500

        fun formatFpsLabel(maxFps: Int): String = if (maxFps <= 0) "Auto" else "${maxFps}fps"

        fun formatFpsChipLabel(maxFps: Int): String = if (maxFps <= 0) "Auto" else "${maxFps} FPS"

        fun formatBitrateLabel(mbps: Float): String {
            if (mbps <= 0f) return "Auto"
            return if (mbps % 1f == 0f) {
                "${mbps.toInt()} Mbps"
            } else {
                val formatted = if (mbps * 10f % 1f == 0f) "%.1f".format(mbps) else "%.2f".format(mbps)
                "$formatted Mbps"
            }
        }

        fun formatBitrateArg(mbps: Float): String? {
            if (mbps <= 0f) return null
            return if (mbps < 1f || mbps % 1f != 0f) {
                "${(mbps * 1000f).toInt()}K"
            } else {
                "${mbps.toInt()}M"
            }
        }
    }

    fun buildScrcpyCommand(serial: String): String {
        val parts = mutableListOf("scrcpy", "-s", serial)
        val codecArg = videoCodec.scrcpyArg
        val bitrateArg = formatBitrateArg(bitrateMbps)
        val displaySpec = if (dpi > 0) "${width}x${height}/$dpi" else "${width}x${height}"
        when (mode) {
            RemoteMode.VIRTUAL_DISPLAY -> {
                parts += "--new-display=$displaySpec"
                if (vdSingleAppMode) {
                    parts += "--vd-system-decorations=false"
                } else if (vdDesktopMode) {
                    parts += "--vd-desktop-mode"
                }
                if (codecArg != null) parts += "--video-codec=$codecArg"
                if (maxFps > 0) parts += "--max-fps=$maxFps"
                if (bitrateArg != null) parts += "--video-bit-rate=$bitrateArg"
                parts += "--mouse=${cursorMode.scrcpyMouseArg}"
                parts += "--gamepad=uhid"
                parts += "--audio-codec=${audioCodec.scrcpyArg}"
                if (audioDup) parts += "--audio-dup"
                if (captureOrientationLock) parts += "--capture-orientation=@0"
                if (showTouches) parts += "--show-touches"
                if (launchAppPackage.isNotBlank()) parts += "--start-app=$launchAppPackage"
                if (turnScreenOff) parts += "--turn-screen-off"
            }
            RemoteMode.MIRROR -> {
                if (codecArg != null) parts += "--video-codec=$codecArg"
                if (maxFps > 0) parts += "--max-fps=$maxFps"
                if (bitrateArg != null) parts += "--video-bit-rate=$bitrateArg"
                parts += "--max-size=${maxOf(width, height)}"
                parts += "--mouse=${cursorMode.scrcpyMouseArg}"
                if (audioDup && enableAudioWithVideo) parts += "--audio-dup"
                if (captureOrientationLock) parts += "--capture-orientation=@0"
                if (showTouches) parts += "--show-touches"
                if (turnScreenOff) parts += "--turn-screen-off"
                if (stayAwake) parts += "--stay-awake"
            }
            RemoteMode.GAME_MODE -> {
                parts += "--new-display=$displaySpec"
                if (vdDesktopMode) parts += "--vd-desktop-mode"
                if (codecArg != null) parts += "--video-codec=$codecArg"
                if (maxFps > 0) parts += "--max-fps=$maxFps"
                if (bitrateArg != null) parts += "--video-bit-rate=$bitrateArg"
                parts += "--mouse=${cursorMode.scrcpyMouseArg}"
                parts += "--gamepad=uhid"
                if (audioDup && enableAudioWithVideo) parts += "--audio-dup"
                if (captureOrientationLock) parts += "--capture-orientation=@0"
                if (showTouches) parts += "--show-touches"
                if (launchAppPackage.isNotBlank()) parts += "--start-app=$launchAppPackage"
                if (turnScreenOff) parts += "--turn-screen-off"
            }
            RemoteMode.MIC_AUDIO -> {
                parts += "--no-video"
                parts += "--audio-source=${audioSource.scrcpyArg}"
                parts += "--audio-codec=${audioCodec.scrcpyArg}"
                parts += "--audio-buffer=${audioBufferMs.coerceIn(MIN_AUDIO_BUFFER_MS, MAX_AUDIO_BUFFER_MS)}"
                if (audioDup) parts += "--audio-dup"
                if (turnScreenOff) parts += "--turn-screen-off"
            }
            RemoteMode.REMOTE_CAM -> {
                parts += "--video-source=camera"
                parts += "--camera-facing=${cameraFacing.id}"
                parts += "--camera-size=${width}x${height}"
                if (maxFps > 0) parts += "--camera-fps=$maxFps"
                if (codecArg != null) parts += "--video-codec=$codecArg"
                if (bitrateArg != null) parts += "--video-bit-rate=$bitrateArg"
                if (turnScreenOff) parts += "--turn-screen-off"
            }
            RemoteMode.MOONLIGHT -> {
                parts.clear()
                parts += "moonlight"
                parts += "stream"
                parts += "--width=$width"
                parts += "--height=$height"
                if (maxFps > 0) parts += "--fps=$maxFps"
                if (bitrateArg != null) parts += "--bitrate=$bitrateArg"
                if (codecArg != null) parts += "--codec=$codecArg"
            }
            RemoteMode.RDP -> {
                parts.clear()
                parts += "xfreerdp /v:host:3389 /dynamic-resolution +clipboard"
            }
            RemoteMode.VNC -> {
                parts.clear()
                parts += "vnc://host:5900"
            }
            RemoteMode.CHROME_REMOTE -> {
                parts.clear()
                parts += "https://remotedesktop.google.com/access"
            }
            RemoteMode.RUSTDESK -> {
                parts.clear()
                parts += "rustdesk://peer-id"
            }
            RemoteMode.XPRA -> {
                parts.clear()
                parts += "xpra attach http://host:14500/"
            }
            RemoteMode.SELKIES -> {
                parts.clear()
                parts += "http://host:8080/"
            }
            RemoteMode.NOMACHINE -> {
                parts.clear()
                parts += "nx://host:4000"
            }
            RemoteMode.DESKFLOW -> {
                parts.clear()
                parts += "deskflow-core client host:24800"
            }
            RemoteMode.STEAM_REMOTE -> {
                parts.clear()
                parts += "steam://open/bigpicture"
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

/**
 * Ephemeral live telemetry snapshot for the currently connected target device.
 * Never persisted or collected — held strictly in memory while connected and cleared on disconnect.
 */
data class DeviceTelemetry(
    val model: String = "Unknown",
    val manufacturer: String = "",
    val brand: String = "",
    val deviceCode: String = "",
    val hardwareId: String = "",
    val androidVersion: String = "-",
    val sdkInt: Int = 0,
    val characteristics: String = "",
    val isTv: Boolean = false,
    val isWatch: Boolean = false,
    val isTablet: Boolean = false,
    val detectedRoleLabel: String = "",
    val scrcpyServerPath: String = "",
    val hasScrcpyServer: Boolean = false,
    val batteryLevel: Int = -1,
    val isCharging: Boolean = false,
    val resolution: String = "-",
    val displayCount: Int = 1,
    val tempC: Float? = null,
    val cpuUsagePct: Int? = null,
    val ramUsedMb: Int? = null,
    val ramTotalMb: Int? = null,
    val uptimeLabel: String = "-"
) {
    fun deviceSummary(): String {
        val role = detectedRoleLabel.ifBlank {
            when {
                isTv -> "TV"
                isWatch -> "Watch"
                isTablet -> "Tablet"
                else -> ""
            }
        }
        val name = listOf(manufacturer, model)
            .filter { it.isNotBlank() && !it.equals("Unknown", ignoreCase = true) }
            .distinctBy { it.lowercase() }
            .joinToString(" ")
            .trim()
        val os = buildString {
            if (androidVersion.isNotBlank() && androidVersion != "-") append(androidVersion)
            if (sdkInt > 0) {
                if (isNotEmpty()) append(" ")
                append("(API $sdkInt)")
            }
        }
        return listOf(role, name, os).filter { it.isNotBlank() }.joinToString(" · ")
    }
}

/**
 * Snapshot of a target device's screen & display settings captured before DockLink applies
 * any display override, persisted across crashes/reboots, and matched via persistent device
 * identity so restoration never hits an unrelated target.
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
    val userRotation: Int? = null,
    val deviceIdentity: TargetDeviceIdentity = TargetDeviceIdentity(),
    val displayId: Int = 0,
    val displayPowerOn: Boolean? = null,
    val dirty: Boolean = false,
    val lastAppliedState: AppliedDisplayState? = null,
    val commandSupport: DisplayCommandSupport = DisplayCommandSupport(),
    val lastResult: DisplayRecoveryResult? = null
) {
    val hasSizeOverride: Boolean get() = !overrideSize.isNullOrBlank()
    val hasDensityOverride: Boolean get() = overrideDensity != null
    val hasOverlayOverride: Boolean get() = !overlayDisplayDevices.isNullOrBlank()

    fun resolvedIdentity(): TargetDeviceIdentity {
        if (deviceIdentity.hasAnyIdentitySignal() || deviceIdentity.hostIp.isNotBlank()) {
            return if (deviceIdentity.displayId == displayId) deviceIdentity
            else deviceIdentity.copy(displayId = displayId)
        }
        return TargetDeviceIdentity.fromEndpoint(endpoint, displayId)
    }

    fun journalKey(): String = resolvedIdentity().journalKey()

    fun summaryLabel(): String {
        val size = overrideSize ?: physicalSize?.let { "$it (default)" } ?: "Default size"
        val dpi = overrideDensity?.let { "$it DPI" }
            ?: physicalDensity?.let { "$it DPI (default)" }
        val dpiPart = if (dpi != null) " • $dpi" else ""
        val overlayPart = if (!overlayDisplayDevices.isNullOrBlank()) " • overlay" else ""
        val displayPart = if (displayId > 0) " • D$displayId" else ""
        return "$size$dpiPart$overlayPart$displayPart"
    }

    fun matchesExternalChange(current: CurrentDisplayState): List<DisplayProperty> {
        val baselineSize = if (dirty) lastAppliedState?.overrideSize else overrideSize
        val baselineDensity = if (dirty) lastAppliedState?.overrideDensity else overrideDensity
        val baselineOverlay = if (dirty) lastAppliedState?.overlayDisplayDevices else overlayDisplayDevices
        val diffs = mutableListOf<DisplayProperty>()
        // If we know what DockLink last applied (or the clean snapshot baseline), detect drift.
        if (dirty && lastAppliedState == null) return emptyList()
        if (commandSupport.sizeSupported && current.commandSupport.sizeSupported &&
            current.overrideSize != baselineSize
        ) {
            diffs += DisplayProperty.SIZE
        }
        if (commandSupport.densitySupported && current.commandSupport.densitySupported &&
            current.overrideDensity != baselineDensity
        ) {
            diffs += DisplayProperty.DENSITY
        }
        if (commandSupport.overlaySupported && current.commandSupport.overlaySupported &&
            current.overlayDisplayDevices != baselineOverlay
        ) {
            diffs += DisplayProperty.OVERLAY
        }
        return diffs
    }

    fun serialize(): String = "v2:" + RecoveryCodec.encodeMap(
        linkedMapOf(
            "ep" to endpoint,
            "ts" to capturedAtMs.toString(),
            "ps" to physicalSize.orEmpty(),
            "os" to overrideSize.orEmpty(),
            "pd" to physicalDensity?.toString().orEmpty(),
            "od" to overrideDensity?.toString().orEmpty(),
            "ov" to overlayDisplayDevices.orEmpty(),
            "ar" to accelerometerRotation?.toString().orEmpty(),
            "ur" to userRotation?.toString().orEmpty(),
            "id" to resolvedIdentity().serialize(),
            "di" to displayId.toString(),
            "pw" to (displayPowerOn?.toString().orEmpty()),
            "dr" to dirty.toString(),
            "la" to (lastAppliedState?.serialize().orEmpty()),
            "cs" to commandSupport.serialize(),
            "lr" to (lastResult?.serialize().orEmpty())
        )
    )

    companion object {
        fun deserialize(raw: String): TargetDisplaySnapshot? {
            if (raw.isBlank()) return null
            return if (raw.startsWith("v2:")) {
                val map = RecoveryCodec.decodeMap(raw.removePrefix("v2:"))
                if (map.isEmpty()) return null
                val ep = map["ep"].orEmpty().trim()
                val displayId = map["di"]?.toIntOrNull() ?: 0
                val identity = map["id"]?.let { TargetDeviceIdentity.deserialize(it) }
                    ?.copy(displayId = displayId)
                    ?: TargetDeviceIdentity.fromEndpoint(ep, displayId)
                if (ep.isBlank() && !identity.hasAnyIdentitySignal() && identity.hostIp.isBlank()) {
                    return null
                }
                TargetDisplaySnapshot(
                    endpoint = ep.ifBlank { identity.endpoint() },
                    capturedAtMs = map["ts"]?.toLongOrNull() ?: 0L,
                    physicalSize = map["ps"]?.ifBlank { null },
                    overrideSize = map["os"]?.ifBlank { null },
                    physicalDensity = map["pd"]?.toIntOrNull(),
                    overrideDensity = map["od"]?.toIntOrNull(),
                    overlayDisplayDevices = map["ov"]?.ifBlank { null },
                    accelerometerRotation = map["ar"]?.toIntOrNull(),
                    userRotation = map["ur"]?.toIntOrNull(),
                    deviceIdentity = identity,
                    displayId = displayId,
                    displayPowerOn = map["pw"]?.ifBlank { null }?.toBooleanStrictOrNull(),
                    dirty = map["dr"]?.toBooleanStrictOrNull() ?: false,
                    lastAppliedState = map["la"]?.let { AppliedDisplayState.deserialize(it) },
                    commandSupport = map["cs"]?.let { DisplayCommandSupport.deserialize(it) }
                        ?: DisplayCommandSupport(),
                    lastResult = map["lr"]?.let { DisplayRecoveryResult.deserialize(it) }
                )
            } else {
                // Legacy v1 pipe-delimited format migration (IP-only -> NO_IDENTITY for auto-restore safety)
                val parts = raw.split("|")
                if (parts.size < 9) return null
                val ep = parts[0].trim()
                if (ep.isBlank()) return null
                TargetDisplaySnapshot(
                    endpoint = ep,
                    capturedAtMs = parts[1].toLongOrNull() ?: 0L,
                    physicalSize = parts[2].ifBlank { null },
                    overrideSize = parts[3].ifBlank { null },
                    physicalDensity = parts[4].toIntOrNull(),
                    overrideDensity = parts[5].toIntOrNull(),
                    overlayDisplayDevices = parts[6].ifBlank { null },
                    accelerometerRotation = parts[7].toIntOrNull(),
                    userRotation = parts[8].toIntOrNull(),
                    deviceIdentity = TargetDeviceIdentity.fromEndpoint(ep, 0)
                )
            }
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
    val statusDetail: String = "Ready",
    val remoteRotationDegrees: Int = 0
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
    val isWireGuardVpnActive: Boolean = false,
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
