package com.example.core.scrcpy

import com.example.core.model.AudioSourceType
import com.example.core.model.DeviceTelemetry
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrcpyTvCompatTest {

    @Test
    fun parseScreenSizePx_prefersOverrideOverPhysicalAndRejectsInvalid() {
        val output = """
            Physical size: 1920x1080
            Override size: 1280x720
        """.trimIndent()
        assertEquals(1280 to 720, ScrcpySessionClient.parseScreenSizePx(output))
        assertEquals(3840 to 2160, ScrcpySessionClient.parseScreenSizePx("Physical size: 3840x2160"))
        assertNull(ScrcpySessionClient.parseScreenSizePx("No size info here"))
    }

    @Test
    fun findAnnexBStartCode_detectsBothThreeByteAndFourByteStartCodes() {
        val threeByte = byteArrayOf(0x11, 0x22, 0x00, 0x00, 0x01, 0x67, 0x42)
        assertEquals(2, ScrcpySessionClient.findAnnexBStartCode(threeByte, 0))

        val fourByte = byteArrayOf(0x55, 0x00, 0x00, 0x00, 0x01, 0x65, 0x88.toByte())
        assertEquals(1, ScrcpySessionClient.findAnnexBStartCode(fourByte, 0))
        assertEquals(-1, ScrcpySessionClient.findAnnexBStartCode(fourByte, 3))
    }

    @Test
    fun buildAdbScreenRecordCandidates_alignsAndMatchesTvLandscapeOrientation() {
        val candidates = ScrcpySessionClient.buildAdbScreenRecordCandidates(
            requestedWidth = 1082,
            requestedHeight = 1922,
            requestedBitrateMbps = 0f,
            physicalSize = 1920 to 1080
        )
        assertTrue(candidates.size >= 3)
        // First candidate matches TV landscape and 16-pixel alignment
        val first = candidates.first()
        assertEquals(1920, first.width)
        assertEquals(1072, first.height)
        assertEquals(0, first.width % 16)
        assertEquals(0, first.height % 16)
        assertTrue(candidates.any { it.width == 1280 && it.height == 720 })
        assertTrue(candidates.any { it.width == 848 && it.height == 480 })
        assertEquals("screenrecord --output-format=h264 -", candidates.last().command)
    }

    @Test
    fun buildManagedServerArgs_and_cliCommand_includeAudioBufferDelay() {
        val cfg = StreamConfig(
            mode = RemoteMode.MIC_AUDIO,
            audioSource = AudioSourceType.OUTPUT,
            audioBufferMs = 150
        )
        val args = ScrcpySessionClient.buildManagedServerArgs(cfg, controlOnly = false)
        assertTrue("audio=true" in args)
        assertTrue("audio_buffer=150" in args)

        val cli = cfg.buildScrcpyCommand("192.168.1.55:5555")
        assertTrue(cli.contains("--audio-buffer=150"))

        val clampedArgs = ScrcpySessionClient.buildManagedServerArgs(
            cfg.copy(audioBufferMs = 9999),
            controlOnly = false
        )
        assertTrue("audio_buffer=${StreamConfig.MAX_AUDIO_BUFFER_MS}" in clampedArgs)
    }

    @Test
    fun deviceTelemetry_deviceSummaryFormatsRoleManufacturerModelAndApi() {
        val tv = DeviceTelemetry(
            model = "Mi Box S",
            manufacturer = "Xiaomi",
            androidVersion = "Android 12",
            sdkInt = 31,
            isTv = true,
            detectedRoleLabel = "TV"
        )
        assertEquals("TV · Xiaomi Mi Box S · Android 12 (API 31)", tv.deviceSummary())
        assertNotNull(DeviceTelemetry().deviceSummary())
    }
}
