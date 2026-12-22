package com.example.core.scrcpy

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ScrcpyUhidCodecTest {

    @Test
    fun buildUhidCreatePacket_encodesHeaderNameAndDescriptor() {
        val pkt = ScrcpyUhidCodec.buildUhidCreatePacket(
            id = ScrcpyUhidCodec.UHID_ID_KEYBOARD,
            name = "DockLink Keyboard",
            reportDesc = ScrcpyUhidCodec.KEYBOARD_REPORT_DESC
        )
        val bb = ByteBuffer.wrap(pkt).order(ByteOrder.BIG_ENDIAN)
        assertEquals(ScrcpyUhidCodec.MSG_UHID_CREATE, bb.get())
        assertEquals(ScrcpyUhidCodec.UHID_ID_KEYBOARD.toShort(), bb.short)
        assertEquals(0x18D1.toShort(), bb.short)
        assertEquals((0x4EE0 + ScrcpyUhidCodec.UHID_ID_KEYBOARD).toShort(), bb.short)
        val nameLen = bb.get().toInt() and 0xFF
        val nameBytes = ByteArray(nameLen)
        bb.get(nameBytes)
        assertEquals("DockLink Keyboard", String(nameBytes, Charsets.UTF_8))
        val descLen = bb.short.toInt() and 0xFFFF
        assertEquals(ScrcpyUhidCodec.KEYBOARD_REPORT_DESC.size, descLen)
        assertEquals(descLen, bb.remaining())
    }

    @Test
    fun buildUhidInputAndDestroyPackets_matchWireFormat() {
        val mouseReport = ScrcpyUhidCodec.buildMouseReport(buttonsMask = 0x01, dx = 15, dy = -8, wheel = 1)
        assertEquals(4, mouseReport.size)
        assertEquals(0x01.toByte(), mouseReport[0])
        assertEquals(15.toByte(), mouseReport[1])
        assertEquals((-8).toByte(), mouseReport[2])
        assertEquals(1.toByte(), mouseReport[3])

        val inputPkt = ScrcpyUhidCodec.buildUhidInputPacket(ScrcpyUhidCodec.UHID_ID_MOUSE, mouseReport)
        val bb = ByteBuffer.wrap(inputPkt).order(ByteOrder.BIG_ENDIAN)
        assertEquals(ScrcpyUhidCodec.MSG_UHID_INPUT, bb.get())
        assertEquals(ScrcpyUhidCodec.UHID_ID_MOUSE.toShort(), bb.short)
        assertEquals(4.toShort(), bb.short)
        assertEquals(4, bb.remaining())

        val destroyPkt = ScrcpyUhidCodec.buildUhidDestroyPacket(ScrcpyUhidCodec.UHID_ID_GAMEPAD)
        assertEquals(3, destroyPkt.size)
        assertEquals(ScrcpyUhidCodec.MSG_UHID_DESTROY, destroyPkt[0])
        assertEquals(ScrcpyUhidCodec.UHID_ID_GAMEPAD, destroyPkt[2].toInt() and 0xFF)
    }

    @Test
    fun keyboardAndGamepadReports_clampAndMapAndroidKeys() {
        val kb = ScrcpyUhidCodec.buildKeyboardReport(
            modifierMask = ScrcpyUhidCodec.androidMetaToHidModifierMask(
                KeyEvent.META_CTRL_LEFT_ON or KeyEvent.META_SHIFT_LEFT_ON
            ),
            pressedUsages = listOf(
                ScrcpyUhidCodec.androidKeyCodeToHidUsage(KeyEvent.KEYCODE_A),
                ScrcpyUhidCodec.androidKeyCodeToHidUsage(KeyEvent.KEYCODE_ENTER)
            )
        )
        assertEquals(8, kb.size)
        assertEquals(0x03.toByte(), kb[0])
        assertEquals(0x04.toByte(), kb[2])
        assertEquals(0x28.toByte(), kb[3])

        val pad = ScrcpyUhidCodec.buildGamepadReport(
            buttonsMask = 0x0103,
            hat = 99, // neutral -> 8
            leftX = 500, // clamped to 127
            leftY = -500, // clamped to -127
            rightX = 0,
            rightY = 0,
            leftTrigger = 300, // clamped to 255
            rightTrigger = -5 // clamped to 0
        )
        assertEquals(9, pad.size)
        assertEquals(0x03.toByte(), pad[0])
        assertEquals(0x01.toByte(), pad[1])
        assertEquals(8.toByte(), pad[2])
        assertEquals(127.toByte(), pad[3])
        assertEquals((-127).toByte(), pad[4])
        assertEquals(0xFF.toByte(), pad[7])
        assertEquals(0.toByte(), pad[8])
        assertTrue(ScrcpyUhidCodec.GAMEPAD_REPORT_DESC.isNotEmpty())
    }
}
