package com.example.core.scrcpy

import android.view.KeyEvent
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Clean-room scrcpy v2.4+ UHID control packet codec and Android-to-USB-HID translator.
 *
 * Implements:
 * - `SC_CONTROL_MSG_TYPE_UHID_CREATE` (12) with standard USB HID report descriptors
 * - `SC_CONTROL_MSG_TYPE_UHID_INPUT` (13) for keyboard (8B), mouse (4B), and gamepad (9B) reports
 * - `SC_CONTROL_MSG_TYPE_UHID_DESTROY` (14)
 */
object ScrcpyUhidCodec {
    const val MSG_UHID_CREATE: Byte = 12
    const val MSG_UHID_INPUT: Byte = 13
    const val MSG_UHID_DESTROY: Byte = 14

    const val UHID_ID_KEYBOARD: Int = 1
    const val UHID_ID_MOUSE: Int = 2
    const val UHID_ID_GAMEPAD: Int = 3

    // Standard USB Boot Keyboard HID Report Descriptor (8-byte report: [mods, reserved, k0..k5])
    val KEYBOARD_REPORT_DESC: ByteArray = byteArrayOf(
        0x05, 0x01,       // Usage Page (Generic Desktop)
        0x09, 0x06,       // Usage (Keyboard)
        0xA1.toByte(), 0x01, // Collection (Application)
        0x05, 0x07,       //   Usage Page (Key Codes)
        0x19, 0xE0.toByte(), // Usage Minimum (224)
        0x29, 0xE7.toByte(), // Usage Maximum (231)
        0x15, 0x00,       //   Logical Minimum (0)
        0x25, 0x01,       //   Logical Maximum (1)
        0x75, 0x01,       //   Report Size (1)
        0x95.toByte(), 0x08, // Report Count (8)
        0x81.toByte(), 0x02, // Input (Data, Variable, Absolute)
        0x95.toByte(), 0x01, // Report Count (1)
        0x75, 0x08,       //   Report Size (8)
        0x81.toByte(), 0x01, // Input (Constant)
        0x95.toByte(), 0x06, // Report Count (6)
        0x75, 0x08,       //   Report Size (8)
        0x15, 0x00,       //   Logical Minimum (0)
        0x25, 0x65,       //   Logical Maximum (101)
        0x05, 0x07,       //   Usage Page (Key Codes)
        0x19, 0x00,       //   Usage Minimum (0)
        0x29, 0x65,       //   Usage Maximum (101)
        0x81.toByte(), 0x00, // Input (Data, Array)
        0xC0.toByte()     // End Collection
    )

    // Standard 5-Button + Wheel Relative Mouse HID Report Descriptor (4-byte report: [buttons, dx, dy, wheel])
    val MOUSE_REPORT_DESC: ByteArray = byteArrayOf(
        0x05, 0x01,       // Usage Page (Generic Desktop)
        0x09, 0x02,       // Usage (Mouse)
        0xA1.toByte(), 0x01, // Collection (Application)
        0x09, 0x01,       //   Usage (Pointer)
        0xA1.toByte(), 0x00, // Collection (Physical)
        0x05, 0x09,       //     Usage Page (Buttons)
        0x19, 0x01,       //     Usage Minimum (1)
        0x29, 0x05,       //     Usage Maximum (5)
        0x15, 0x00,       //     Logical Minimum (0)
        0x25, 0x01,       //     Logical Maximum (1)
        0x95.toByte(), 0x05, //   Report Count (5)
        0x75, 0x01,       //     Report Size (1)
        0x81.toByte(), 0x02, //   Input (Data, Variable, Absolute)
        0x95.toByte(), 0x01, //   Report Count (1)
        0x75, 0x03,       //     Report Size (3)
        0x81.toByte(), 0x01, //   Input (Constant)
        0x05, 0x01,       //     Usage Page (Generic Desktop)
        0x09, 0x30,       //     Usage (X)
        0x09, 0x31,       //     Usage (Y)
        0x09, 0x38,       //     Usage (Wheel)
        0x15, 0x81.toByte(), //   Logical Minimum (-127)
        0x25, 0x7F,       //     Logical Maximum (127)
        0x75, 0x08,       //     Report Size (8)
        0x95.toByte(), 0x03, //   Report Count (3)
        0x81.toByte(), 0x06, //   Input (Data, Variable, Relative)
        0xC0.toByte(),    //   End Collection
        0xC0.toByte()     // End Collection
    )

    // Standard Gamepad HID Report Descriptor (9-byte report: [btnLo, btnHi, hat, lx, ly, rx, ry, lt, rt])
    val GAMEPAD_REPORT_DESC: ByteArray = byteArrayOf(
        0x05, 0x01,       // Usage Page (Generic Desktop)
        0x09, 0x05,       // Usage (Game Pad)
        0xA1.toByte(), 0x01, // Collection (Application)
        0x05, 0x09,       //   Usage Page (Buttons)
        0x19, 0x01,       //   Usage Minimum (1)
        0x29, 0x10,       //   Usage Maximum (16)
        0x15, 0x00,       //   Logical Minimum (0)
        0x25, 0x01,       //   Logical Maximum (1)
        0x75, 0x01,       //   Report Size (1)
        0x95.toByte(), 0x10, // Report Count (16)
        0x81.toByte(), 0x02, // Input (Data, Variable, Absolute)
        0x05, 0x01,       //   Usage Page (Generic Desktop)
        0x09, 0x39,       //   Usage (Hat switch)
        0x15, 0x00,       //   Logical Minimum (0)
        0x25, 0x07,       //   Logical Maximum (7)
        0x35, 0x00,       //   Physical Minimum (0)
        0x46, 0x3B, 0x01, //   Physical Maximum (315)
        0x65, 0x14,       //   Unit (Degrees)
        0x75, 0x08,       //   Report Size (8)
        0x95.toByte(), 0x01, // Report Count (1)
        0x81.toByte(), 0x42, // Input (Data, Variable, Absolute, Null State)
        0x09, 0x30,       //   Usage (X)
        0x09, 0x31,       //   Usage (Y)
        0x09, 0x32,       //   Usage (Z / RX)
        0x09, 0x35,       //   Usage (Rz / RY)
        0x15, 0x81.toByte(), // Logical Minimum (-127)
        0x25, 0x7F,       //   Logical Maximum (127)
        0x75, 0x08,       //   Report Size (8)
        0x95.toByte(), 0x04, // Report Count (4)
        0x81.toByte(), 0x02, // Input (Data, Variable, Absolute)
        0x05, 0x02,       //   Usage Page (Simulation Controls)
        0x09, 0xC5.toByte(), // Usage (Brake / LT)
        0x09, 0xC4.toByte(), // Usage (Accelerator / RT)
        0x15, 0x00,       //   Logical Minimum (0)
        0x26, 0xFF.toByte(), 0x00, // Logical Maximum (255)
        0x75, 0x08,       //   Report Size (8)
        0x95.toByte(), 0x02, // Report Count (2)
        0x81.toByte(), 0x02, // Input (Data, Variable, Absolute)
        0xC0.toByte()     // End Collection
    )

    /**
     * Encodes `SC_CONTROL_MSG_TYPE_UHID_CREATE` (scrcpy 2.4+ wire format):
     * `[type:1][id:2][vendorId:2][productId:2][nameLen:1][name:nameLen][reportDescLen:2][reportDesc]`
     */
    fun buildUhidCreatePacket(
        id: Int,
        name: String,
        reportDesc: ByteArray,
        vendorId: Int = 0x18D1,
        productId: Int = 0x4EE0 + id
    ): ByteArray {
        val nameBytes = name.take(127).toByteArray(Charsets.UTF_8)
        val bb = ByteBuffer.allocate(1 + 2 + 2 + 2 + 1 + nameBytes.size + 2 + reportDesc.size)
            .order(ByteOrder.BIG_ENDIAN)
        bb.put(MSG_UHID_CREATE)
        bb.putShort(id.toShort())
        bb.putShort(vendorId.toShort())
        bb.putShort(productId.toShort())
        bb.put(nameBytes.size.toByte())
        bb.put(nameBytes)
        bb.putShort(reportDesc.size.toShort())
        bb.put(reportDesc)
        return bb.array()
    }

    /**
     * Encodes `SC_CONTROL_MSG_TYPE_UHID_INPUT`:
     * `[type:1][id:2][size:2][report:size]`
     */
    fun buildUhidInputPacket(id: Int, report: ByteArray): ByteArray {
        val bb = ByteBuffer.allocate(1 + 2 + 2 + report.size).order(ByteOrder.BIG_ENDIAN)
        bb.put(MSG_UHID_INPUT)
        bb.putShort(id.toShort())
        bb.putShort(report.size.toShort())
        bb.put(report)
        return bb.array()
    }

    /**
     * Encodes `SC_CONTROL_MSG_TYPE_UHID_DESTROY`:
     * `[type:1][id:2]`
     */
    fun buildUhidDestroyPacket(id: Int): ByteArray {
        val bb = ByteBuffer.allocate(3).order(ByteOrder.BIG_ENDIAN)
        bb.put(MSG_UHID_DESTROY)
        bb.putShort(id.toShort())
        return bb.array()
    }

    fun buildKeyboardReport(modifierMask: Int, pressedUsages: Collection<Int>): ByteArray {
        val report = ByteArray(8)
        report[0] = (modifierMask and 0xFF).toByte()
        var idx = 2
        for (usage in pressedUsages) {
            if (idx >= 8) break
            if (usage in 1..0xE7) {
                report[idx++] = usage.toByte()
            }
        }
        return report
    }

    fun buildMouseReport(buttonsMask: Int, dx: Int, dy: Int, wheel: Int = 0): ByteArray =
        byteArrayOf(
            (buttonsMask and 0x1F).toByte(),
            dx.coerceIn(-127, 127).toByte(),
            dy.coerceIn(-127, 127).toByte(),
            wheel.coerceIn(-127, 127).toByte()
        )

    fun buildGamepadReport(
        buttonsMask: Int,
        hat: Int,
        leftX: Int,
        leftY: Int,
        rightX: Int,
        rightY: Int,
        leftTrigger: Int,
        rightTrigger: Int
    ): ByteArray = byteArrayOf(
        (buttonsMask and 0xFF).toByte(),
        ((buttonsMask shr 8) and 0xFF).toByte(),
        (if (hat in 0..7) hat else 8).toByte(),
        leftX.coerceIn(-127, 127).toByte(),
        leftY.coerceIn(-127, 127).toByte(),
        rightX.coerceIn(-127, 127).toByte(),
        rightY.coerceIn(-127, 127).toByte(),
        leftTrigger.coerceIn(0, 255).toByte(),
        rightTrigger.coerceIn(0, 255).toByte()
    )

    fun androidMetaToHidModifierMask(metaState: Int): Int {
        var mod = 0
        if ((metaState and KeyEvent.META_CTRL_LEFT_ON) != 0) mod = mod or 0x01
        if ((metaState and KeyEvent.META_SHIFT_LEFT_ON) != 0) mod = mod or 0x02
        if ((metaState and KeyEvent.META_ALT_LEFT_ON) != 0) mod = mod or 0x04
        if ((metaState and KeyEvent.META_META_LEFT_ON) != 0) mod = mod or 0x08
        if ((metaState and KeyEvent.META_CTRL_RIGHT_ON) != 0) mod = mod or 0x10
        if ((metaState and KeyEvent.META_SHIFT_RIGHT_ON) != 0) mod = mod or 0x20
        if ((metaState and KeyEvent.META_ALT_RIGHT_ON) != 0) mod = mod or 0x40
        if ((metaState and KeyEvent.META_META_RIGHT_ON) != 0) mod = mod or 0x80
        return mod
    }

    /** Maps common Android [KeyEvent] keycodes to USB HID Usage Page 0x07 scancodes (0 if unmapped). */
    fun androidKeyCodeToHidUsage(keyCode: Int): Int = when (keyCode) {
        in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> 0x04 + (keyCode - KeyEvent.KEYCODE_A)
        in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> 0x1E + (keyCode - KeyEvent.KEYCODE_1)
        KeyEvent.KEYCODE_0 -> 0x27
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> 0x28
        KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BACK -> 0x29
        KeyEvent.KEYCODE_DEL -> 0x2A
        KeyEvent.KEYCODE_TAB -> 0x2B
        KeyEvent.KEYCODE_SPACE -> 0x2C
        KeyEvent.KEYCODE_MINUS -> 0x2D
        KeyEvent.KEYCODE_EQUALS -> 0x2E
        KeyEvent.KEYCODE_LEFT_BRACKET -> 0x2F
        KeyEvent.KEYCODE_RIGHT_BRACKET -> 0x30
        KeyEvent.KEYCODE_BACKSLASH -> 0x31
        KeyEvent.KEYCODE_SEMICOLON -> 0x33
        KeyEvent.KEYCODE_APOSTROPHE -> 0x34
        KeyEvent.KEYCODE_GRAVE -> 0x35
        KeyEvent.KEYCODE_COMMA -> 0x36
        KeyEvent.KEYCODE_PERIOD -> 0x37
        KeyEvent.KEYCODE_SLASH -> 0x38
        KeyEvent.KEYCODE_CAPS_LOCK -> 0x39
        in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12 -> 0x3A + (keyCode - KeyEvent.KEYCODE_F1)
        KeyEvent.KEYCODE_INSERT -> 0x49
        KeyEvent.KEYCODE_MOVE_HOME -> 0x4A
        KeyEvent.KEYCODE_PAGE_UP -> 0x4B
        KeyEvent.KEYCODE_FORWARD_DEL -> 0x4C
        KeyEvent.KEYCODE_MOVE_END -> 0x4D
        KeyEvent.KEYCODE_PAGE_DOWN -> 0x4E
        KeyEvent.KEYCODE_DPAD_RIGHT -> 0x4F
        KeyEvent.KEYCODE_DPAD_LEFT -> 0x50
        KeyEvent.KEYCODE_DPAD_DOWN -> 0x51
        KeyEvent.KEYCODE_DPAD_UP -> 0x52
        else -> 0
    }
}
