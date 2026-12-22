package com.example.core.remotedesktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer

class DeskflowProtocolCodecTest {

    @Test
    fun buildClientHelloAndScreenInfo_matchSynergy16Header() {
        val hello = DeskflowProtocolCodec.buildClientHello("DockLink-Phone")
        assertEquals("Synergy", String(hello, 0, 7, Charsets.US_ASCII))
        val bb = ByteBuffer.wrap(hello, 7, hello.size - 7)
        assertEquals(1.toShort(), bb.short)
        assertEquals(6.toShort(), bb.short)
        val len = bb.int
        val name = ByteArray(len)
        bb.get(name)
        assertEquals("DockLink-Phone", String(name, Charsets.UTF_8))

        val dinf = DeskflowProtocolCodec.buildScreenInfo(1920, 1080, 960, 540)
        assertEquals("DINF", String(dinf, 0, 4, Charsets.US_ASCII))
        assertEquals(18, dinf.size)
    }

    @Test
    fun roundTripMouseKeyboardAndClipboardPackets() {
        val move = DeskflowProtocolCodec.parseServerPacket(DeskflowProtocolCodec.buildMouseMove(640, 360))
        assertEquals(DeskflowInputEvent.MouseMove(640, 360), move)

        val rel = DeskflowProtocolCodec.parseServerPacket(DeskflowProtocolCodec.buildMouseRelMove(-12, 25))
        assertEquals(DeskflowInputEvent.MouseRelMove(-12, 25), rel)

        val down = DeskflowProtocolCodec.parseServerPacket(DeskflowProtocolCodec.buildMouseButton(1, true))
        assertEquals(DeskflowInputEvent.MouseButton(1, true), down)

        val up = DeskflowProtocolCodec.parseServerPacket(DeskflowProtocolCodec.buildMouseButton(3, false))
        assertEquals(DeskflowInputEvent.MouseButton(3, false), up)

        val wheel = DeskflowProtocolCodec.parseServerPacket(DeskflowProtocolCodec.buildMouseWheel(0, 120))
        assertEquals(DeskflowInputEvent.MouseWheel(0, 120), wheel)

        val keyDown = DeskflowProtocolCodec.parseServerPacket(DeskflowProtocolCodec.buildKeyEvent(0x61, 0x01, 30, true))
        assertEquals(DeskflowInputEvent.KeyEvent(0x61, 0x01, 30, true), keyDown)

        val keyUp = DeskflowProtocolCodec.parseServerPacket(DeskflowProtocolCodec.buildKeyEvent(0x61, 0x00, 30, false))
        assertEquals(DeskflowInputEvent.KeyEvent(0x61, 0x00, 30, false), keyUp)

        val clip = DeskflowProtocolCodec.parseServerPacket(DeskflowProtocolCodec.buildClipboardData("hello deskflow"))
        assertEquals(DeskflowInputEvent.ClipboardText("hello deskflow"), clip)
    }

    @Test
    fun parseScreenEnterAndLeave() {
        val cinn = ByteBuffer.allocate(14).apply {
            put("CINN".toByteArray(Charsets.US_ASCII))
            putShort(100)
            putShort(200)
            putInt(42)
            putShort(0)
        }.array()
        val parsed = DeskflowProtocolCodec.parseServerPacket(cinn)
        assertTrue(parsed is DeskflowInputEvent.ScreenEnter)
        val enter = parsed as DeskflowInputEvent.ScreenEnter
        assertEquals(100, enter.x)
        assertEquals(200, enter.y)
        assertEquals(42, enter.seqNum)

        val cout = DeskflowProtocolCodec.parseServerPacket("COUT".toByteArray(Charsets.US_ASCII))
        assertEquals(DeskflowInputEvent.ScreenLeave, cout)
    }
}
