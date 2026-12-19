package com.example.core.model

import com.example.core.hid.BluetoothHidController

data class GamepadComboMacro(
    val id: String,
    val label: String,
    val buttonMask: Int,
    val adbKeyCodes: List<Int> = emptyList()
) {
    fun buttonLabels(): String = buildList {
        if ((buttonMask and BluetoothHidController.GAMEPAD_BTN_L2) != 0) add("L2")
        if ((buttonMask and BluetoothHidController.GAMEPAD_BTN_L1) != 0) add("L1")
        if ((buttonMask and BluetoothHidController.GAMEPAD_BTN_R1) != 0) add("R1")
        if ((buttonMask and BluetoothHidController.GAMEPAD_BTN_R2) != 0) add("R2")
        if ((buttonMask and BluetoothHidController.GAMEPAD_BTN_Y) != 0) add("Y")
        if ((buttonMask and BluetoothHidController.GAMEPAD_BTN_X) != 0) add("X")
        if ((buttonMask and BluetoothHidController.GAMEPAD_BTN_B) != 0) add("B")
        if ((buttonMask and BluetoothHidController.GAMEPAD_BTN_A) != 0) add("A")
        if ((buttonMask and BluetoothHidController.GAMEPAD_BTN_L3) != 0) add("L3")
        if ((buttonMask and BluetoothHidController.GAMEPAD_BTN_R3) != 0) add("R3")
        if ((buttonMask and BluetoothHidController.GAMEPAD_BTN_SELECT) != 0) add("SEL")
        if ((buttonMask and BluetoothHidController.GAMEPAD_BTN_START) != 0) add("STA")
        if ((buttonMask and BluetoothHidController.GAMEPAD_BTN_HOME) != 0) add("HOME")
    }.joinToString("+").ifBlank { "Custom" }

    companion object {
        val DEFAULT_MACROS: List<GamepadComboMacro> = listOf(
            GamepadComboMacro(
                id = "macro_ab",
                label = "A+B",
                buttonMask = BluetoothHidController.GAMEPAD_BTN_A or BluetoothHidController.GAMEPAD_BTN_B,
                adbKeyCodes = listOf(96, 97)
            ),
            GamepadComboMacro(
                id = "macro_l1r1",
                label = "L1+R1",
                buttonMask = BluetoothHidController.GAMEPAD_BTN_L1 or BluetoothHidController.GAMEPAD_BTN_R1,
                adbKeyCodes = listOf(102, 103)
            ),
            GamepadComboMacro(
                id = "macro_selsta",
                label = "SEL+STA",
                buttonMask = BluetoothHidController.GAMEPAD_BTN_SELECT or BluetoothHidController.GAMEPAD_BTN_START,
                adbKeyCodes = listOf(109, 108)
            )
        )

        fun serializeList(list: List<GamepadComboMacro>): String = list.joinToString(";;") { m ->
            val safeId = m.id.replace("|", "").replace(";;", "")
            val safeLabel = m.label.replace("|", "").replace(";;", "").take(16)
            val keys = m.adbKeyCodes.joinToString(",")
            "$safeId|$safeLabel|${m.buttonMask}|$keys"
        }

        fun deserializeList(raw: String): List<GamepadComboMacro> {
            if (raw.isBlank()) return DEFAULT_MACROS
            val parsed = raw.split(";;").mapNotNull { chunk ->
                val parts = chunk.split("|")
                if (parts.size < 3) return@mapNotNull null
                val id = parts[0].trim()
                val label = parts[1].trim()
                val mask = parts[2].toIntOrNull() ?: return@mapNotNull null
                if (id.isBlank() || label.isBlank() || mask == 0) return@mapNotNull null
                val keys = parts.getOrNull(3)
                    ?.split(",")
                    ?.mapNotNull { it.trim().toIntOrNull() }
                    ?: emptyList()
                GamepadComboMacro(id = id, label = label, buttonMask = mask, adbKeyCodes = keys)
            }
            return if (parsed.isEmpty()) DEFAULT_MACROS else parsed
        }
    }
}

data class DeviceStreamProfile(
    val modeId: String = RemoteMode.VIRTUAL_DISPLAY.id,
    val resolutionTierId: String = ResolutionTier.P1080.id,
    val ratioId: String = DisplayAspectRatio.RATIO_16_9.id,
    val ratioLabel: String = "16:9",
    val ratioW: Int = 16,
    val ratioH: Int = 9,
    val ratioIsCustom: Boolean = false,
    val orientationId: String = DisplayOrientation.HORIZONTAL.id,
    val isCustomResolution: Boolean = false,
    val width: Int = 1920,
    val height: Int = 1080,
    val dpi: Int = 240,
    val maxFps: Int = 60,
    val bitrateMbps: Float = 12f,
    val videoCodecId: String = VideoCodecType.AUTO.id,
    val audioCodecId: String = AudioCodecType.OPUS.id,
    val audioSourceId: String = AudioSourceType.OUTPUT.id,
    val scrcpyPort: Int = 27183,
    val turnScreenOff: Boolean = true,
    val stayAwake: Boolean = true
) {
    fun applyTo(base: StreamConfig): StreamConfig {
        val tier = ResolutionTier.entries.firstOrNull { it.id == resolutionTierId } ?: base.resolutionTier
        val orient = DisplayOrientation.entries.firstOrNull { it.id == orientationId } ?: base.orientation
        val ratioEnum = DisplayAspectRatio.entries.firstOrNull { it.id == ratioId } ?: base.aspectRatio
        val ratioOpt = AspectRatioOption(
            id = ratioId,
            label = ratioLabel.ifBlank { "${ratioW}:${ratioH}" },
            widthRatio = ratioW.coerceAtLeast(1),
            heightRatio = ratioH.coerceAtLeast(1),
            isNative = ratioId.startsWith("native_"),
            isCustom = ratioIsCustom
        )
        return base.copy(
            mode = RemoteMode.fromId(modeId),
            resolutionTier = tier,
            aspectRatio = ratioEnum,
            aspectRatioOption = ratioOpt,
            orientation = orient,
            isCustomResolution = isCustomResolution,
            width = if (isCustomResolution) StreamConfig.alignToEven(width) else StreamConfig.alignToMacroblock(width),
            height = if (isCustomResolution) StreamConfig.alignToEven(height) else StreamConfig.alignToMacroblock(height),
            dpi = if (dpi <= 0) 0 else dpi.coerceIn(120, 640),
            maxFps = maxFps.coerceIn(15, 144),
            bitrateMbps = if (bitrateMbps <= 0f) 0f else bitrateMbps.coerceIn(0.5f, 64f),
            videoCodec = VideoCodecType.fromId(videoCodecId),
            audioCodec = AudioCodecType.fromId(audioCodecId),
            audioSource = AudioSourceType.fromId(audioSourceId),
            scrcpyPort = scrcpyPort.coerceIn(1024, 65535),
            turnScreenOff = turnScreenOff,
            stayAwake = stayAwake
        )
    }

    companion object {
        fun fromConfig(config: StreamConfig): DeviceStreamProfile = DeviceStreamProfile(
            modeId = config.mode.id,
            resolutionTierId = config.resolutionTier.id,
            ratioId = config.aspectRatioOption.id,
            ratioLabel = config.aspectRatioOption.label,
            ratioW = config.aspectRatioOption.widthRatio,
            ratioH = config.aspectRatioOption.heightRatio,
            ratioIsCustom = config.aspectRatioOption.isCustom,
            orientationId = config.orientation.id,
            isCustomResolution = config.isCustomResolution,
            width = config.width,
            height = config.height,
            dpi = config.dpi,
            maxFps = config.maxFps,
            bitrateMbps = config.bitrateMbps,
            videoCodecId = config.videoCodec.id,
            audioCodecId = config.audioCodec.id,
            audioSourceId = config.audioSource.id,
            scrcpyPort = config.scrcpyPort,
            turnScreenOff = config.turnScreenOff,
            stayAwake = config.stayAwake
        )
    }
}

object StreamModeDefaults {
    fun applyDefaultsForMode(mode: RemoteMode, base: StreamConfig): StreamConfig = when (mode) {
        RemoteMode.VIRTUAL_DISPLAY -> base
            .withDisplayGeometry(
                tier = ResolutionTier.P1080,
                ratioOption = AspectRatioOption.DEFAULT_16_9,
                orient = DisplayOrientation.HORIZONTAL
            )
            .copy(
                mode = mode,
                dpi = 240,
                maxFps = 60,
                bitrateMbps = 12f,
                turnScreenOff = true,
                stayAwake = true
            )
        RemoteMode.MIRROR -> base
            .withDisplayGeometry(
                tier = ResolutionTier.P1080,
                ratioOption = AspectRatioOption.DEFAULT_16_9,
                orient = DisplayOrientation.VERTICAL
            )
            .copy(
                mode = mode,
                maxFps = 60,
                bitrateMbps = 10f,
                turnScreenOff = false,
                stayAwake = true
            )
        RemoteMode.GAME_MODE -> base
            .withDisplayGeometry(
                tier = ResolutionTier.P1080,
                ratioOption = AspectRatioOption.DEFAULT_16_9,
                orient = DisplayOrientation.HORIZONTAL
            )
            .copy(
                mode = mode,
                dpi = 320,
                maxFps = 90,
                bitrateMbps = 16f,
                turnScreenOff = true,
                stayAwake = true
            )
        RemoteMode.MIC_AUDIO -> base.copy(
            mode = mode,
            audioSource = AudioSourceType.OUTPUT,
            audioCodec = AudioCodecType.OPUS
        )
        RemoteMode.REMOTE_CAM -> base
            .withDisplayGeometry(
                tier = ResolutionTier.P1080,
                ratioOption = AspectRatioOption.DEFAULT_16_9,
                orient = DisplayOrientation.HORIZONTAL
            )
            .copy(
                mode = mode,
                maxFps = 30,
                bitrateMbps = 10f,
                turnScreenOff = false,
                stayAwake = true
            )
    }

    fun resolveConfig(
        mode: RemoteMode,
        base: StreamConfig,
        modeProfiles: Map<String, DeviceStreamProfile>,
        deviceKey: String? = null
    ): StreamConfig {
        val deviceScoped = if (!deviceKey.isNullOrBlank()) modeProfiles["$deviceKey#${mode.id}"] else null
        val saved = deviceScoped ?: modeProfiles[mode.id]
        return if (saved != null) {
            saved.applyTo(base).copy(mode = mode)
        } else {
            applyDefaultsForMode(mode, base)
        }
    }
}

object DeviceStreamProfileCodec {
    fun encodeMap(map: Map<String, DeviceStreamProfile>): String = map.entries.joinToString(";;") { (key, p) ->
        val safeKey = key.replace("==", "").replace(";;", "").replace("|", "")
        val fields = listOf(
            p.modeId,
            p.resolutionTierId,
            p.ratioId,
            p.ratioLabel.replace("|", ""),
            p.ratioW.toString(),
            p.ratioH.toString(),
            if (p.ratioIsCustom) "1" else "0",
            p.orientationId,
            if (p.isCustomResolution) "1" else "0",
            p.width.toString(),
            p.height.toString(),
            p.dpi.toString(),
            p.maxFps.toString(),
            p.bitrateMbps.toString(),
            p.videoCodecId,
            p.audioCodecId,
            p.scrcpyPort.toString(),
            if (p.turnScreenOff) "1" else "0",
            if (p.stayAwake) "1" else "0",
            p.audioSourceId
        ).joinToString("|")
        "$safeKey==$fields"
    }

    fun decodeMap(raw: String): Map<String, DeviceStreamProfile> {
        if (raw.isBlank()) return emptyMap()
        val result = linkedMapOf<String, DeviceStreamProfile>()
        raw.split(";;").forEach { entry ->
            val sep = entry.indexOf("==")
            if (sep <= 0) return@forEach
            val key = entry.substring(0, sep).trim()
            val parts = entry.substring(sep + 2).split("|")
            if (key.isBlank() || parts.size < 19) return@forEach
            result[key] = DeviceStreamProfile(
                modeId = parts[0],
                resolutionTierId = parts[1],
                ratioId = parts[2],
                ratioLabel = parts[3],
                ratioW = parts[4].toIntOrNull() ?: 16,
                ratioH = parts[5].toIntOrNull() ?: 9,
                ratioIsCustom = parts[6] == "1",
                orientationId = parts[7],
                isCustomResolution = parts[8] == "1",
                width = parts[9].toIntOrNull() ?: 1920,
                height = parts[10].toIntOrNull() ?: 1080,
                dpi = parts[11].toIntOrNull() ?: 240,
                maxFps = parts[12].toIntOrNull() ?: 60,
                bitrateMbps = parts[13].toFloatOrNull() ?: 12f,
                videoCodecId = parts[14],
                audioCodecId = parts[15],
                scrcpyPort = parts[16].toIntOrNull() ?: 27183,
                turnScreenOff = parts[17] == "1",
                stayAwake = parts[18] == "1",
                audioSourceId = parts.getOrNull(19)?.ifBlank { null } ?: AudioSourceType.OUTPUT.id
            )
        }
        return result
    }
}

data class PinnedRemoteApp(
    val packageName: String,
    val label: String,
    val deviceName: String,
    val deviceHost: String,
    val adbPort: Int,
    val category: String = TargetAppEntry.Category.OTHER.name
) {
    val uniqueKey: String get() = "$deviceHost:$adbPort/$packageName"

    companion object {
        fun serializeList(list: List<PinnedRemoteApp>): String = list.joinToString(";;") { app ->
            listOf(
                app.packageName.replace("|", "").replace(";;", ""),
                app.label.replace("|", "").replace(";;", "").take(36),
                app.deviceName.replace("|", "").replace(";;", "").take(32),
                app.deviceHost.replace("|", "").replace(";;", ""),
                app.adbPort.toString(),
                app.category.replace("|", "")
            ).joinToString("|")
        }

        fun deserializeList(raw: String): List<PinnedRemoteApp> {
            if (raw.isBlank()) return emptyList()
            return raw.split(";;").mapNotNull { chunk ->
                val parts = chunk.split("|")
                if (parts.size < 5) return@mapNotNull null
                val pkg = parts[0].trim()
                val label = parts[1].trim()
                val devName = parts[2].trim()
                val host = parts[3].trim()
                val port = parts[4].toIntOrNull() ?: return@mapNotNull null
                if (pkg.isBlank() || host.isBlank() || port !in 1..65535) return@mapNotNull null
                PinnedRemoteApp(
                    packageName = pkg,
                    label = label.ifBlank { pkg.substringAfterLast('.') },
                    deviceName = devName.ifBlank { host },
                    deviceHost = host,
                    adbPort = port,
                    category = parts.getOrNull(5)?.ifBlank { null } ?: TargetAppEntry.Category.OTHER.name
                )
            }
        }
    }
}
