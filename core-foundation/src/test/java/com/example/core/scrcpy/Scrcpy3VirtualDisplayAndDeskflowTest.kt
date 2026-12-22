package com.example.core.scrcpy

import com.example.core.model.AudioSourceType
import com.example.core.model.CameraFacing
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.core.model.VideoCodecType
import com.example.core.remotedesktop.DeskflowInputEvent
import com.example.core.remotedesktop.DeskflowProtocolCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Scrcpy3VirtualDisplayAndDeskflowTest {

    @Test
    fun buildManagedServerArgs_virtualDisplayUsesScrcpy334AndNewDisplayFlags() {
        assertEquals("3.3.4", ScrcpySessionClient.SCRCPY_SERVER_VERSION)

        val args = ScrcpySessionClient.buildManagedServerArgs(
            config = StreamConfig(
                mode = RemoteMode.VIRTUAL_DISPLAY,
                width = 1920,
                height = 1080,
                dpi = 320,
                maxFps = 60,
                bitrateMbps = 12f,
                videoCodec = VideoCodecType.HEVC
            ),
            controlOnly = false
        )

        assertEquals("3.3.4", args.first())
        assertTrue("new_display=1920x1080/320" in args)
        assertTrue("vd_destroy_content=true" in args)
        assertTrue("display_ime_policy=local" in args)
        assertTrue("video=true" in args)
        assertTrue("control=true" in args)
        assertTrue("audio=false" in args)
        assertTrue("video_codec=h265" in args)
        assertTrue("video_bit_rate=12000000" in args)
        assertTrue("cleanup=true" in args)
    }

    @Test
    fun buildManagedServerArgs_cameraAudioAndControlOnlyModes() {
        val camArgs = ScrcpySessionClient.buildManagedServerArgs(
            config = StreamConfig(
                mode = RemoteMode.REMOTE_CAM,
                width = 1280,
                height = 720,
                maxFps = 30,
                cameraFacing = CameraFacing.FRONT
            ),
            controlOnly = false,
            serverVersion = "3.3.1"
        )
        assertEquals("3.3.1", camArgs.first())
        assertTrue("video_source=camera" in camArgs)
        assertTrue("camera_facing=front" in camArgs)
        assertTrue("camera_size=1280x720" in camArgs)
        assertTrue("camera_fps=30" in camArgs)

        val audioArgs = ScrcpySessionClient.buildManagedServerArgs(
            config = StreamConfig(
                mode = RemoteMode.MIC_AUDIO,
                audioSource = AudioSourceType.OUTPUT
            ),
            controlOnly = false
        )
        assertTrue("video=false" in audioArgs)
        assertTrue("audio=true" in audioArgs)
        assertTrue("control=false" in audioArgs)
        assertTrue("audio_codec=raw" in audioArgs)

        val uhidArgs = ScrcpySessionClient.buildManagedServerArgs(
            config = StreamConfig(mode = RemoteMode.MIRROR),
            controlOnly = true
        )
        assertTrue("video=false" in uhidArgs)
        assertTrue("audio=false" in uhidArgs)
        assertTrue("control=true" in uhidArgs)
        assertFalse(uhidArgs.any { it.startsWith("new_display=") })
    }

    @Test
    fun deskflowClipboardCodec_preservesUtf8TextAcrossRoundTrip() {
        val text = "DockLink clipboard sync — UTF-8 ✓ 1234"
        val packet = DeskflowProtocolCodec.buildClipboardData(text)
        val parsed = DeskflowProtocolCodec.parseServerPacket(packet)
        assertEquals(DeskflowInputEvent.ClipboardText(text), parsed)
    }
}
