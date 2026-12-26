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

    @Test
    fun buildManagedServerArgs_simultaneousVideoAudioAndControlOnlyNoMeta() {
        val comboArgs = ScrcpySessionClient.buildManagedServerArgs(
            config = StreamConfig(
                mode = RemoteMode.MIRROR,
                enableAudioWithVideo = true,
                audioSource = AudioSourceType.OUTPUT
            ),
            controlOnly = false,
            enableAudio = true
        )
        assertTrue("video=true" in comboArgs)
        assertTrue("audio=true" in comboArgs)
        assertTrue("control=true" in comboArgs)
        assertTrue("audio_codec=raw" in comboArgs)

        val ctrlArgs = ScrcpySessionClient.buildManagedServerArgs(
            config = StreamConfig(mode = RemoteMode.MIRROR),
            controlOnly = true
        )
        assertTrue("send_dummy_byte=false" in ctrlArgs)
        assertTrue("send_device_meta=false" in ctrlArgs)
        assertTrue("send_codec_meta=false" in ctrlArgs)
        assertTrue("send_frame_meta=false" in ctrlArgs)
    }

    @Test
    fun buildScrcpyTouchPacket_encodesMouseHoverAndClick() {
        val hover = ScrcpySessionClient.buildScrcpyTouchPacket(
            action = 7, // ACTION_HOVER_MOVE
            x = 640,
            y = 360,
            w = 1920,
            h = 1080,
            pointerId = ScrcpySessionClient.POINTER_ID_MOUSE,
            actionButton = 0,
            buttons = 0
        )
        assertEquals(32, hover.size)
        val hoverBb = java.nio.ByteBuffer.wrap(hover).order(java.nio.ByteOrder.BIG_ENDIAN)
        assertEquals(2.toByte(), hoverBb.get()) // SC_CONTROL_MSG_TYPE_INJECT_TOUCH_EVENT
        assertEquals(7.toByte(), hoverBb.get())
        assertEquals(ScrcpySessionClient.POINTER_ID_MOUSE, hoverBb.long)
        assertEquals(640, hoverBb.int)
        assertEquals(360, hoverBb.int)
        assertEquals(1920.toShort(), hoverBb.short)
        assertEquals(1080.toShort(), hoverBb.short)
        assertEquals(0.toShort(), hoverBb.short) // hover pressure must be 0
        assertEquals(0, hoverBb.int)
        assertEquals(0, hoverBb.int)

        val clickDown = ScrcpySessionClient.buildScrcpyTouchPacket(
            action = 0, // ACTION_DOWN
            x = 640,
            y = 360,
            w = 1920,
            h = 1080,
            pointerId = ScrcpySessionClient.POINTER_ID_MOUSE,
            actionButton = 1, // BUTTON_PRIMARY
            buttons = 1
        )
        val clickBb = java.nio.ByteBuffer.wrap(clickDown).order(java.nio.ByteOrder.BIG_ENDIAN)
        clickBb.position(22)
        assertEquals(0xFFFF.toShort(), clickBb.short)
        assertEquals(1, clickBb.int)
        assertEquals(1, clickBb.int)
    }
}
