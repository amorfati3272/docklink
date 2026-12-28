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

class ScrcpyVirtualDisplayAndDeskflowTest {

    @Test
    fun buildManagedServerArgs_virtualDisplayUsesScrcpy52AndNewDisplayFlags() {
        assertEquals("5.2", ScrcpySessionClient.SCRCPY_SERVER_VERSION)
        assertEquals("scrcpy-server-v5.2.jar", ScrcpySessionClient.BUNDLED_SCRCPY_SERVER_ASSET)
        assertEquals(
            "/data/local/tmp/docklink-scrcpy-server-5.2.jar",
            ScrcpySessionClient.TEMP_REMOTE_SCRCPY_SERVER_PATH
        )

        val args = ScrcpySessionClient.buildManagedServerArgs(
            config = StreamConfig(
                mode = RemoteMode.VIRTUAL_DISPLAY,
                width = 1920,
                height = 1080,
                dpi = 320,
                maxFps = 60,
                bitrateMbps = 12f,
                videoCodec = VideoCodecType.HEVC,
                vdDesktopMode = true
            ),
            controlOnly = false
        )

        assertEquals("5.2", args.first())
        assertTrue("send_stream_meta=true" in args)
        assertTrue("new_display=1920x1080/320" in args)
        assertTrue("vd_destroy_content=true" in args)
        assertTrue("display_ime_policy=local" in args)
        assertTrue("vd_name=DockLink" in args)
        assertTrue("vd_desktop_mode=true" in args)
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
        assertTrue("send_codec_meta=true" in camArgs)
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
    fun buildManagedServerArgs_singleAppModeHidesDecorationsAndStartAppPacketEncodes() {
        val args = ScrcpySessionClient.buildManagedServerArgs(
            config = StreamConfig(
                mode = RemoteMode.VIRTUAL_DISPLAY,
                vdSingleAppMode = true,
                vdDesktopMode = true,
                launchAppPackage = "com.retroarch.aarch64"
            ),
            controlOnly = false
        )
        assertTrue("vd_system_decorations=false" in args)
        assertFalse("vd_desktop_mode=true" in args)

        val cmd = StreamConfig(
            mode = RemoteMode.VIRTUAL_DISPLAY,
            vdSingleAppMode = true,
            launchAppPackage = "com.retroarch.aarch64"
        ).buildScrcpyCommand("127.0.0.1:5555")
        assertTrue("--vd-system-decorations=false" in cmd)
        assertTrue("--gamepad=uhid" in cmd)
        assertTrue("--start-app=com.retroarch.aarch64" in cmd)

        val pkg = "com.example.game"
        val pkt = ScrcpyProtocolCodec.buildStartAppPacket(pkg)!!
        assertEquals(ScrcpyProtocolCodec.SC_CONTROL_MSG_TYPE_START_APP, pkt[0])
        assertEquals(pkg.length.toByte(), pkt[1])
        assertEquals(pkg, pkt.copyOfRange(2, pkt.size).toString(Charsets.UTF_8))
        assertEquals(null, ScrcpyProtocolCodec.buildStartAppPacket("bad pkg; rm -rf /"))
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
        assertTrue("send_stream_meta=false" in ctrlArgs)
        assertTrue("send_frame_meta=false" in ctrlArgs)
    }

    @Test
    fun readScrcpyVideoHandshake_supportsV5SessionMetaAndLegacyV3CodecMeta() {
        val v5Buf = java.nio.ByteBuffer.allocate(1 + 64 + 4 + 12).order(java.nio.ByteOrder.BIG_ENDIAN)
        v5Buf.put(0)
        val nameBytes = ByteArray(64)
        "Pixel 9".toByteArray(Charsets.UTF_8).copyInto(nameBytes)
        v5Buf.put(nameBytes)
        v5Buf.putInt(0x68323634)
        v5Buf.putInt(Int.MIN_VALUE)
        v5Buf.putInt(1920)
        v5Buf.putInt(1080)

        val v5Handshake = ScrcpySessionClient.readScrcpyVideoHandshake(
            input = java.io.ByteArrayInputStream(v5Buf.array()),
            fallbackWidth = 1280,
            fallbackHeight = 720
        )
        assertEquals("Pixel 9", v5Handshake.deviceName)
        assertEquals(0x68323634, v5Handshake.codecId)
        assertEquals(1920, v5Handshake.width)
        assertEquals(1080, v5Handshake.height)
        assertTrue(v5Handshake.isV5Protocol)

        val v3Buf = java.nio.ByteBuffer.allocate(1 + 64 + 12).order(java.nio.ByteOrder.BIG_ENDIAN)
        v3Buf.put(0)
        v3Buf.put(nameBytes)
        v3Buf.putInt(0x68323635)
        v3Buf.putInt(2560)
        v3Buf.putInt(1440)

        val v3Handshake = ScrcpySessionClient.readScrcpyVideoHandshake(
            input = java.io.ByteArrayInputStream(v3Buf.array()),
            fallbackWidth = 1280,
            fallbackHeight = 720
        )
        assertEquals("Pixel 9", v3Handshake.deviceName)
        assertEquals(0x68323635, v3Handshake.codecId)
        assertEquals(2560, v3Handshake.width)
        assertEquals(1440, v3Handshake.height)
        assertFalse(v3Handshake.isV5Protocol)
    }

    @Test
    fun buildScrcpyTouchPacket_encodesMouseHoverAndClick() {
        val hover = ScrcpySessionClient.buildScrcpyTouchPacket(
            action = 7,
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
        assertEquals(2.toByte(), hoverBb.get())
        assertEquals(7.toByte(), hoverBb.get())
        assertEquals(ScrcpySessionClient.POINTER_ID_MOUSE, hoverBb.long)
        assertEquals(640, hoverBb.int)
        assertEquals(360, hoverBb.int)
        assertEquals(1920.toShort(), hoverBb.short)
        assertEquals(1080.toShort(), hoverBb.short)
        assertEquals(0.toShort(), hoverBb.short)
        assertEquals(0, hoverBb.int)
        assertEquals(0, hoverBb.int)

        val clickDown = ScrcpySessionClient.buildScrcpyTouchPacket(
            action = 0,
            x = 640,
            y = 360,
            w = 1920,
            h = 1080,
            pointerId = ScrcpySessionClient.POINTER_ID_MOUSE,
            actionButton = 1,
            buttons = 1
        )
        val clickBb = java.nio.ByteBuffer.wrap(clickDown).order(java.nio.ByteOrder.BIG_ENDIAN)
        clickBb.position(22)
        assertEquals(0xFFFF.toShort(), clickBb.short)
        assertEquals(1, clickBb.int)
        assertEquals(1, clickBb.int)
    }
}
