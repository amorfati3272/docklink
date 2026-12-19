package com.example

import com.example.core.adb.DeviceTelemetryParser
import com.example.core.camera.CameraRotationHelper
import com.example.core.hid.BluetoothHidController
import com.example.core.integrations.WakeOnLanClient
import com.example.core.model.AudioSourceType
import com.example.core.model.DeviceStreamProfile
import com.example.core.model.DeviceStreamProfileCodec
import com.example.core.model.DisplayOrientation
import com.example.core.model.GamepadComboMacro
import com.example.core.model.PinnedRemoteApp
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.core.model.StreamModeDefaults
import com.example.data.VolumeKeyClickMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DockImprovementsTest {

    @Test
    fun wakeOnLanParsesFormatsAndBuildsMagicPacket() {
        val bytes = WakeOnLanClient.parseMacAddress("aa-bb-cc-dd-ee-ff")
        assertNotNull(bytes)
        assertEquals(6, bytes!!.size)
        assertEquals("AA:BB:CC:DD:EE:FF", WakeOnLanClient.formatMac("aabb.ccdd.eeff"))
        assertNull(WakeOnLanClient.parseMacAddress("not-a-mac"))

        val packet = WakeOnLanClient.buildMagicPacket(bytes)
        assertEquals(102, packet.size)
        for (i in 0 until 6) {
            assertEquals(0xFF.toByte(), packet[i])
        }
        for (rep in 0 until 16) {
            for (b in 0 until 6) {
                assertEquals(bytes[b], packet[6 + rep * 6 + b])
            }
        }
    }

    @Test
    fun deviceTelemetryParserExtractsBatteryRamUptimeAndCpu() {
        val battery = DeviceTelemetryParser.parseBattery(
            """
            Current Battery Service state:
              AC powered: false
              USB powered: true
              level: 83
              temperature: 342
            """.trimIndent()
        )
        assertEquals(83, battery.level)
        assertTrue(battery.isCharging)
        assertEquals(34.2f, battery.tempC ?: -1f, 0.01f)

        val ram = DeviceTelemetryParser.parseMemInfo(
            """
            MemTotal:        8192000 kB
            MemFree:         1024000 kB
            MemAvailable:    3072000 kB
            """.trimIndent()
        )
        assertNotNull(ram)
        assertEquals(8000, ram!!.totalMb)
        assertEquals(5000, ram.usedMb)

        assertEquals("2d 3h", DeviceTelemetryParser.parseUptimeLabel("${2 * 86400 + 3 * 3600 + 45}.12 1234.56"))
        assertEquals("4h 15m", DeviceTelemetryParser.parseUptimeLabel("${4 * 3600 + 15 * 60}.00 100.0"))
        assertEquals("12m", DeviceTelemetryParser.parseUptimeLabel("${12 * 60 + 5}.00 10.0"))

        val cpuStat = DeviceTelemetryParser.parseCpuUsageFromStat(
            "cpu  100 0 100 800 0 0 0 0 0 0",
            "cpu  150 0 150 900 0 0 0 0 0 0"
        )
        assertEquals(50, cpuStat)

        val cpuTop = DeviceTelemetryParser.parseCpuLineFromTop("800%cpu  120%user  40%sys  600%idle  0%iow")
        assertEquals(25, cpuTop)
    }

    @Test
    fun deviceStreamProfileCodecRoundTripsWithAudioSource() {
        val original = StreamConfig(
            mode = RemoteMode.GAME_MODE,
            width = 1600,
            height = 720,
            maxFps = 90,
            bitrateMbps = 18f,
            audioSource = AudioSourceType.PLAYBACK,
            turnScreenOff = false,
            stayAwake = true
        )
        val encoded = DeviceStreamProfileCodec.encodeMap(
            mapOf("100.64.0.10:5555" to DeviceStreamProfile.fromConfig(original))
        )
        val decoded = DeviceStreamProfileCodec.decodeMap(encoded)
        val profile = decoded["100.64.0.10:5555"]
        assertNotNull(profile)

        val restored = profile!!.applyTo(StreamConfig())
        assertEquals(RemoteMode.GAME_MODE, restored.mode)
        assertEquals(1600, restored.width)
        assertEquals(720, restored.height)
        assertEquals(90, restored.maxFps)
        assertEquals(18f, restored.bitrateMbps)
        assertEquals(AudioSourceType.PLAYBACK, restored.audioSource)
        assertEquals(false, restored.turnScreenOff)
        assertEquals(true, restored.stayAwake)
    }

    @Test
    fun streamConfigBuildsExpectedAudioSourceFlag() {
        val outputCmd = StreamConfig(mode = RemoteMode.MIC_AUDIO, audioSource = AudioSourceType.OUTPUT).buildScrcpyCommand("10.0.0.5")
        val playbackCmd = StreamConfig(mode = RemoteMode.MIC_AUDIO, audioSource = AudioSourceType.PLAYBACK).buildScrcpyCommand("10.0.0.5")
        val micCmd = StreamConfig(mode = RemoteMode.MIC_AUDIO, audioSource = AudioSourceType.MIC).buildScrcpyCommand("10.0.0.5")

        assertTrue(outputCmd.contains("--audio-source=output"))
        assertTrue(playbackCmd.contains("--audio-source=playback"))
        assertTrue(micCmd.contains("--audio-source=mic"))
    }

    @Test
    fun cameraRotationHelperParsesRemoteRotationAndHandlesHysteresis() {
        assertEquals(0, CameraRotationHelper.parseRemoteRotationDegrees("SurfaceOrientation: 0"))
        assertEquals(90, CameraRotationHelper.parseRemoteRotationDegrees("  SurfaceOrientation: 1"))
        assertEquals(180, CameraRotationHelper.parseRemoteRotationDegrees("mCurrentOrientation=2"))
        assertEquals(270, CameraRotationHelper.parseRemoteRotationDegrees("mRotation=ROTATION_270"))
        assertEquals(90, CameraRotationHelper.parseRemoteRotationDegrees("rotation=90"))
        assertNull(CameraRotationHelper.parseRemoteRotationDegrees("unrelated output"))

        // Hysteresis keeps previous angle at 50° wobble, flips past 55°
        assertEquals(0, CameraRotationHelper.quantizeWithHysteresis(50, 0))
        assertEquals(90, CameraRotationHelper.quantizeWithHysteresis(70, 0))
        assertEquals(270, CameraRotationHelper.quantizeWithHysteresis(280, 0))

        // Standard Camera2 rotation math
        assertEquals(90, CameraRotationHelper.computeCameraPreviewRotation(sensorOrientation = 90, isFrontFacing = false, deviceRotationDeg = 0))
        assertEquals(0, CameraRotationHelper.computeCameraPreviewRotation(sensorOrientation = 90, isFrontFacing = false, deviceRotationDeg = 90))
        assertEquals(90, CameraRotationHelper.computeCameraPreviewRotation(sensorOrientation = 270, isFrontFacing = true, deviceRotationDeg = 0))

        val (sx, sy) = CameraRotationHelper.computeRotatedFitScale(
            viewWidth = 1600f,
            viewHeight = 1000f,
            contentWidth = 1600f,
            contentHeight = 900f,
            rotationDeg = 90
        )
        assertTrue(sx > 0f && sy > 0f && sx <= 1f && sy <= 1f)
    }

    @Test
    fun gamepadMacrosAndPinnedAppsRoundTrip() {
        val macros = listOf(
            GamepadComboMacro(
                id = "m1",
                label = "Sprint+Jump",
                buttonMask = BluetoothHidController.GAMEPAD_BTN_A or BluetoothHidController.GAMEPAD_BTN_L3,
                adbKeyCodes = listOf(96, 106)
            )
        )
        val decodedMacros = GamepadComboMacro.deserializeList(GamepadComboMacro.serializeList(macros))
        assertEquals(1, decodedMacros.size)
        assertEquals("Sprint+Jump", decodedMacros[0].label)
        assertEquals(macros[0].buttonMask, decodedMacros[0].buttonMask)
        assertEquals(listOf(96, 106), decodedMacros[0].adbKeyCodes)

        val pinned = listOf(
            PinnedRemoteApp(
                packageName = "com.valvesoftware.steamlink",
                label = "Steam Link",
                deviceName = "Living Room TV",
                deviceHost = "100.64.0.22",
                adbPort = 5555,
                category = "GAME"
            )
        )
        val decodedPinned = PinnedRemoteApp.deserializeList(PinnedRemoteApp.serializeList(pinned))
        assertEquals(1, decodedPinned.size)
        assertEquals(pinned[0], decodedPinned[0])
    }

    @Test
    fun volumeKeyClickModeParsesAndFallsBackToDefault() {
        assertEquals(VolumeKeyClickMode.UP_LEFT_DOWN_RIGHT, VolumeKeyClickMode.fromId("up_left"))
        assertEquals(VolumeKeyClickMode.UP_RIGHT_DOWN_LEFT, VolumeKeyClickMode.fromId("up_right"))
        assertEquals(VolumeKeyClickMode.OFF, VolumeKeyClickMode.fromId("off"))
        assertEquals(VolumeKeyClickMode.UP_LEFT_DOWN_RIGHT, VolumeKeyClickMode.fromId(null))
        assertEquals(VolumeKeyClickMode.UP_LEFT_DOWN_RIGHT, VolumeKeyClickMode.fromId("unknown"))
    }

    @Test
    fun streamModeDefaultsAndOverridesResolvePerMode() {
        val base = StreamConfig()

        val mirrorDefault = StreamModeDefaults.resolveConfig(RemoteMode.MIRROR, base, emptyMap())
        assertEquals(RemoteMode.MIRROR, mirrorDefault.mode)
        assertEquals(DisplayOrientation.VERTICAL, mirrorDefault.orientation)
        assertEquals(false, mirrorDefault.turnScreenOff)

        val gameDefault = StreamModeDefaults.resolveConfig(RemoteMode.GAME_MODE, base, emptyMap())
        assertEquals(RemoteMode.GAME_MODE, gameDefault.mode)
        assertEquals(DisplayOrientation.HORIZONTAL, gameDefault.orientation)
        assertEquals(90, gameDefault.maxFps)

        val savedGlobalMirror = DeviceStreamProfile.fromConfig(
            mirrorDefault.copy(maxFps = 120, bitrateMbps = 22f)
        )
        val savedDeviceMirror = DeviceStreamProfile.fromConfig(
            mirrorDefault.copy(maxFps = 30, bitrateMbps = 6f)
        )
        val profiles = mapOf(
            RemoteMode.MIRROR.id to savedGlobalMirror,
            "10.0.0.5:5555#${RemoteMode.MIRROR.id}" to savedDeviceMirror
        )

        assertEquals(120, StreamModeDefaults.resolveConfig(RemoteMode.MIRROR, base, profiles).maxFps)
        assertEquals(
            30,
            StreamModeDefaults.resolveConfig(RemoteMode.MIRROR, base, profiles, "10.0.0.5:5555").maxFps
        )
    }
}
