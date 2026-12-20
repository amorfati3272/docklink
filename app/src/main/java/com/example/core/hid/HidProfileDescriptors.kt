package com.example.core.hid

import android.bluetooth.BluetoothHidDevice

/**
 * Hardware-level Bluetooth HID controller profiles supported by DockLink.
 * Each profile exposes a tailored USB HID Report Descriptor on Report ID 4
 * (alongside Mouse ID 1, Keyboard ID 2, and Consumer Media ID 3).
 */
enum class HidControllerProfile(
    val id: String,
    val title: String,
    val shortLabel: String,
    val description: String,
    val sdpName: String
) {
    WINDOWS_DINPUT(
        id = "windows_dinput",
        title = "Windows DirectInput",
        shortLabel = "Win DInput",
        description = "PC-oriented axis mapping",
        sdpName = "DockLink DirectInput Pad"
    ),
    ANDROID_GAMEPAD(
        id = "android_gamepad",
        title = "Android Gamepad",
        shortLabel = "Android Pad",
        description = "Android-oriented button and axis mapping",
        sdpName = "DockLink Android Gamepad"
    ),
    RACING_WHEEL(
        id = "racing_wheel",
        title = "Racing Wheel",
        shortLabel = "Wheel",
        description = "Steering, accelerator, brake, clutch",
        sdpName = "DockLink Racing Wheel"
    ),
    FLIGHT_STICK(
        id = "flight_stick",
        title = "Flight Stick",
        shortLabel = "Flight",
        description = "Pitch, roll, yaw, throttle",
        sdpName = "DockLink Flight Stick"
    ),
    MOTION_CONTROLLER(
        id = "motion_controller",
        title = "Motion Controller",
        shortLabel = "Motion",
        description = "Independent sensor axes",
        sdpName = "DockLink Motion Controller"
    ),
    BUTTON_BOX(
        id = "button_box",
        title = "Button Box",
        shortLabel = "Btn Box",
        description = "32–128 customizable buttons",
        sdpName = "DockLink Button Box"
    ),
    ADVANCED_GAMEPAD(
        id = "advanced_gamepad",
        title = "Advanced Gamepad",
        shortLabel = "Adv 16-bit",
        description = "16-bit sticks, triggers and extra axes",
        sdpName = "DockLink Pro 16-bit Pad"
    );

    companion object {
        val ALLOWED_BUTTON_BOX_COUNTS = listOf(32, 64, 96, 128)

        fun fromId(id: String?): HidControllerProfile =
            entries.firstOrNull { it.id == id } ?: WINDOWS_DINPUT

        fun sanitizeButtonBoxCount(count: Int): Int =
            ALLOWED_BUTTON_BOX_COUNTS.minByOrNull { kotlin.math.abs(it - count) } ?: 32
    }
}

/**
 * Builds valid USB-HID Composite Report Descriptors for every [HidControllerProfile].
 * Report IDs 1 (Mouse), 2 (Keyboard), and 3 (Consumer Media) remain constant across profiles,
 * while Report ID 4 switches to the active controller profile's exact HID specification.
 */
object HidProfileDescriptors {

    fun buildCompositeDescriptor(
        profile: HidControllerProfile,
        buttonBoxCount: Int = 32
    ): ByteArray {
        val controllerSection = when (profile) {
            HidControllerProfile.WINDOWS_DINPUT -> buildWindowsDirectInputDescriptor()
            HidControllerProfile.ANDROID_GAMEPAD -> buildAndroidGamepadDescriptor()
            HidControllerProfile.RACING_WHEEL -> buildRacingWheelDescriptor()
            HidControllerProfile.FLIGHT_STICK -> buildFlightStickDescriptor()
            HidControllerProfile.MOTION_CONTROLLER -> buildMotionControllerDescriptor()
            HidControllerProfile.BUTTON_BOX -> buildButtonBoxDescriptor(
                HidControllerProfile.sanitizeButtonBoxCount(buttonBoxCount)
            )
            HidControllerProfile.ADVANCED_GAMEPAD -> buildAdvancedGamepadDescriptor()
        }
        return BASE_COMPOSITE_PREFIX + controllerSection
    }

    fun defaultNeutralReport(
        profile: HidControllerProfile,
        buttonBoxCount: Int = 32
    ): ByteArray = when (profile) {
        HidControllerProfile.WINDOWS_DINPUT,
        HidControllerProfile.ANDROID_GAMEPAD -> byteArrayOf(
            0, 0, BluetoothHidController.GAMEPAD_HAT_CENTER.toByte(), 0, 0, 0, 0, 0, 0
        )
        HidControllerProfile.RACING_WHEEL,
        HidControllerProfile.FLIGHT_STICK -> ByteArray(11).apply {
            this[2] = BluetoothHidController.GAMEPAD_HAT_CENTER.toByte()
        }
        HidControllerProfile.MOTION_CONTROLLER -> ByteArray(15).apply {
            this[2] = BluetoothHidController.GAMEPAD_HAT_CENTER.toByte()
        }
        HidControllerProfile.BUTTON_BOX -> {
            val count = HidControllerProfile.sanitizeButtonBoxCount(buttonBoxCount)
            ByteArray(count / 8)
        }
        HidControllerProfile.ADVANCED_GAMEPAD -> ByteArray(20).apply {
            this[3] = BluetoothHidController.GAMEPAD_HAT_CENTER.toByte()
        }
    }

    fun sdpSubclassFor(profile: HidControllerProfile): Byte = when (profile) {
        HidControllerProfile.WINDOWS_DINPUT,
        HidControllerProfile.ANDROID_GAMEPAD,
        HidControllerProfile.RACING_WHEEL,
        HidControllerProfile.FLIGHT_STICK,
        HidControllerProfile.MOTION_CONTROLLER,
        HidControllerProfile.BUTTON_BOX,
        HidControllerProfile.ADVANCED_GAMEPAD -> BluetoothHidDevice.SUBCLASS1_COMBO
    }

    /**
     * Remaps DockLink's internal button bitmask into Android's Generic.kl HID button indices
     * when [HidControllerProfile.ANDROID_GAMEPAD] is active:
     * Bit 0=A, 1=B, 3=X, 4=Y, 6=L1, 7=R1, 8=L2, 9=R2, 10=Select, 11=Start, 12=Home, 13=L3, 14=R3.
     */
    fun remapButtonsForAndroidGamepad(mask: Int): Int {
        var out = 0
        if ((mask and BluetoothHidController.GAMEPAD_BTN_A) != 0) out = out or (1 shl 0)
        if ((mask and BluetoothHidController.GAMEPAD_BTN_B) != 0) out = out or (1 shl 1)
        if ((mask and BluetoothHidController.GAMEPAD_BTN_X) != 0) out = out or (1 shl 3)
        if ((mask and BluetoothHidController.GAMEPAD_BTN_Y) != 0) out = out or (1 shl 4)
        if ((mask and BluetoothHidController.GAMEPAD_BTN_L1) != 0) out = out or (1 shl 6)
        if ((mask and BluetoothHidController.GAMEPAD_BTN_R1) != 0) out = out or (1 shl 7)
        if ((mask and BluetoothHidController.GAMEPAD_BTN_L2) != 0) out = out or (1 shl 8)
        if ((mask and BluetoothHidController.GAMEPAD_BTN_R2) != 0) out = out or (1 shl 9)
        if ((mask and BluetoothHidController.GAMEPAD_BTN_SELECT) != 0) out = out or (1 shl 10)
        if ((mask and BluetoothHidController.GAMEPAD_BTN_START) != 0) out = out or (1 shl 11)
        if ((mask and BluetoothHidController.GAMEPAD_BTN_HOME) != 0) out = out or (1 shl 12)
        if ((mask and BluetoothHidController.GAMEPAD_BTN_L3) != 0) out = out or (1 shl 13)
        if ((mask and BluetoothHidController.GAMEPAD_BTN_R3) != 0) out = out or (1 shl 14)
        return out
    }

    // Report IDs 1 (Mouse), 2 (Keyboard), 3 (Consumer Media)
    private val BASE_COMPOSITE_PREFIX: ByteArray = byteArrayOf(
        // --- Mouse (Report ID 1) ---
        0x05, 0x01,
        0x09, 0x02,
        0xA1.toByte(), 0x01,
        0x85.toByte(), BluetoothHidController.REPORT_ID_MOUSE.toByte(),
        0x09, 0x01,
        0xA1.toByte(), 0x00,
        0x05, 0x09,
        0x19, 0x01,
        0x29, 0x03,
        0x15, 0x00,
        0x25, 0x01,
        0x95.toByte(), 0x03,
        0x75, 0x01,
        0x81.toByte(), 0x02,
        0x95.toByte(), 0x01,
        0x75, 0x05,
        0x81.toByte(), 0x01,
        0x05, 0x01,
        0x09, 0x30,
        0x09, 0x31,
        0x09, 0x38,
        0x15, 0x81.toByte(),
        0x25, 0x7F,
        0x75, 0x08,
        0x95.toByte(), 0x03,
        0x81.toByte(), 0x06,
        0xC0.toByte(),
        0xC0.toByte(),

        // --- Keyboard (Report ID 2) ---
        0x05, 0x01,
        0x09, 0x06,
        0xA1.toByte(), 0x01,
        0x85.toByte(), BluetoothHidController.REPORT_ID_KEYBOARD.toByte(),
        0x05, 0x07,
        0x19, 0xE0.toByte(),
        0x29, 0xE7.toByte(),
        0x15, 0x00,
        0x25, 0x01,
        0x75, 0x01,
        0x95.toByte(), 0x08,
        0x81.toByte(), 0x02,
        0x95.toByte(), 0x01,
        0x75, 0x08,
        0x81.toByte(), 0x01,
        0x95.toByte(), 0x05,
        0x75, 0x01,
        0x05, 0x08,
        0x19, 0x01,
        0x29, 0x05,
        0x91.toByte(), 0x02,
        0x95.toByte(), 0x01,
        0x75, 0x03,
        0x91.toByte(), 0x01,
        0x95.toByte(), 0x06,
        0x75, 0x08,
        0x15, 0x00,
        0x25, 0x65,
        0x05, 0x07,
        0x19, 0x00,
        0x29, 0x65,
        0x81.toByte(), 0x00,
        0xC0.toByte(),

        // --- Consumer Control / Media Keys (Report ID 3) ---
        0x05, 0x0C,
        0x09, 0x01,
        0xA1.toByte(), 0x01,
        0x85.toByte(), BluetoothHidController.REPORT_ID_CONSUMER.toByte(),
        0x19, 0x00,
        0x2A, 0xFF.toByte(), 0x03,
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x03,
        0x95.toByte(), 0x01,
        0x75, 0x10,
        0x81.toByte(), 0x00,
        0xC0.toByte()
    )

    // 1. Windows DirectInput: 16 buttons + Hat + X/Y/Z/Rz (-127..127) + Rx/Ry (0..255) = 9 bytes
    private fun buildWindowsDirectInputDescriptor(): ByteArray = byteArrayOf(
        0x05, 0x01,
        0x09, 0x05, // Game Pad
        0xA1.toByte(), 0x01,
        0x85.toByte(), BluetoothHidController.REPORT_ID_GAMEPAD.toByte(),
        // 16 Buttons
        0x05, 0x09,
        0x19, 0x01,
        0x29, 0x10,
        0x15, 0x00,
        0x25, 0x01,
        0x75, 0x01,
        0x95.toByte(), 0x10,
        0x81.toByte(), 0x02,
        // 4-bit Hat Switch + 4-bit pad
        0x05, 0x01,
        0x09, 0x39,
        0x15, 0x00,
        0x25, 0x07,
        0x35, 0x00,
        0x46, 0x3B, 0x01,
        0x65, 0x14,
        0x75, 0x04,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x42,
        0x75, 0x04,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x01,
        // Reset Physical/Unit
        0x35, 0x00,
        0x45, 0x00,
        0x65, 0x00,
        // Sticks X, Y, Z, Rz (-127..127)
        0x05, 0x01,
        0x09, 0x30,
        0x09, 0x31,
        0x09, 0x32,
        0x09, 0x35,
        0x15, 0x81.toByte(),
        0x25, 0x7F,
        0x75, 0x08,
        0x95.toByte(), 0x04,
        0x81.toByte(), 0x02,
        // Triggers Rx, Ry (0..255)
        0x05, 0x01,
        0x09, 0x33,
        0x09, 0x34,
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x00,
        0x35, 0x00,
        0x46, 0xFF.toByte(), 0x00,
        0x75, 0x08,
        0x95.toByte(), 0x02,
        0x81.toByte(), 0x02,
        // Host-to-Controller 2-byte Rumble Output (Strong Motor, Weak Motor 0..255)
        0x05, 0x0F, // Usage Page (Physical Interface Device)
        0x09, 0x70, // Usage (Magnitude)
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x00,
        0x75, 0x08,
        0x95.toByte(), 0x02,
        0x91.toByte(), 0x02, // Output (Data, Variable, Absolute)
        0xC0.toByte()
    )

    // 2. Android Gamepad: 16 buttons + Hat + X/Y/Z/Rz (-127..127) + Brake/Accelerator (0..255) = 9 bytes
    private fun buildAndroidGamepadDescriptor(): ByteArray = byteArrayOf(
        0x05, 0x01,
        0x09, 0x05, // Game Pad
        0xA1.toByte(), 0x01,
        0x85.toByte(), BluetoothHidController.REPORT_ID_GAMEPAD.toByte(),
        // 16 Buttons
        0x05, 0x09,
        0x19, 0x01,
        0x29, 0x10,
        0x15, 0x00,
        0x25, 0x01,
        0x75, 0x01,
        0x95.toByte(), 0x10,
        0x81.toByte(), 0x02,
        // Hat Switch + pad
        0x05, 0x01,
        0x09, 0x39,
        0x15, 0x00,
        0x25, 0x07,
        0x35, 0x00,
        0x46, 0x3B, 0x01,
        0x65, 0x14,
        0x75, 0x04,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x42,
        0x75, 0x04,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x01,
        0x35, 0x00,
        0x45, 0x00,
        0x65, 0x00,
        // X, Y, Z, Rz (-127..127)
        0x05, 0x01,
        0x09, 0x30,
        0x09, 0x31,
        0x09, 0x32,
        0x09, 0x35,
        0x15, 0x81.toByte(),
        0x25, 0x7F,
        0x75, 0x08,
        0x95.toByte(), 0x04,
        0x81.toByte(), 0x02,
        // Android InputReader maps Simulation Brake (0xC5) -> LTRIGGER and Accelerator (0xC4) -> RTRIGGER
        0x05, 0x02, // Usage Page (Simulation Controls)
        0x09, 0xC5.toByte(), // Brake (LT)
        0x09, 0xC4.toByte(), // Accelerator (RT)
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x00,
        0x35, 0x00,
        0x46, 0xFF.toByte(), 0x00,
        0x75, 0x08,
        0x95.toByte(), 0x02,
        0x81.toByte(), 0x02,
        // Host-to-Controller 2-byte Rumble Output (Strong Motor, Weak Motor 0..255)
        0x05, 0x0F,
        0x09, 0x70,
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x00,
        0x75, 0x08,
        0x95.toByte(), 0x02,
        0x91.toByte(), 0x02,
        0xC0.toByte()
    )

    // 3. Racing Wheel: 16 buttons + Hat + 16-bit Steering (X) + 16-bit Gas/Brake/Clutch (Y/Z/Rz) = 11 bytes
    private fun buildRacingWheelDescriptor(): ByteArray = byteArrayOf(
        0x05, 0x01,
        0x09, 0x04, // Joystick (universally accepted by Windows DirectInput & sim titles)
        0xA1.toByte(), 0x01,
        0x85.toByte(), BluetoothHidController.REPORT_ID_GAMEPAD.toByte(),
        // 16 Buttons (paddles, handbrake, pit, view, etc.)
        0x05, 0x09,
        0x19, 0x01,
        0x29, 0x10,
        0x15, 0x00,
        0x25, 0x01,
        0x75, 0x01,
        0x95.toByte(), 0x10,
        0x81.toByte(), 0x02,
        // 4-bit Hat Switch + 4-bit pad
        0x05, 0x01,
        0x09, 0x39,
        0x15, 0x00,
        0x25, 0x07,
        0x35, 0x00,
        0x46, 0x3B, 0x01,
        0x65, 0x14,
        0x75, 0x04,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x42,
        0x75, 0x04,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x01,
        0x35, 0x00,
        0x45, 0x00,
        0x65, 0x00,
        // 16-bit Steering (X: -32767..32767)
        0x05, 0x01,
        0x09, 0x30,
        0x16, 0x01, 0x80.toByte(), // Logical Min (-32767)
        0x26, 0xFF.toByte(), 0x7F, // Logical Max (32767)
        0x75, 0x10,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x02,
        // 16-bit Pedals: Accelerator (Y), Brake (Z), Clutch (Rz) (0..65535)
        0x05, 0x01,
        0x09, 0x31, // Y (Accelerator)
        0x09, 0x32, // Z (Brake)
        0x09, 0x35, // Rz (Clutch)
        0x15, 0x00,
        0x27, 0xFF.toByte(), 0xFF.toByte(), 0x00, 0x00, // Logical Max (65535)
        0x75, 0x10,
        0x95.toByte(), 0x03,
        0x81.toByte(), 0x02,
        // Host-to-Wheel 2-byte Force/Rumble Output (0..255)
        0x05, 0x0F,
        0x09, 0x70,
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x00,
        0x75, 0x08,
        0x95.toByte(), 0x02,
        0x91.toByte(), 0x02,
        0xC0.toByte()
    )

    // 4. Flight Stick: 16 buttons + Hat + 16-bit Roll(X)/Pitch(Y)/Yaw(Rz) + 16-bit Throttle(Z) = 11 bytes
    private fun buildFlightStickDescriptor(): ByteArray = byteArrayOf(
        0x05, 0x01,
        0x09, 0x04, // Joystick
        0xA1.toByte(), 0x01,
        0x85.toByte(), BluetoothHidController.REPORT_ID_GAMEPAD.toByte(),
        // 16 Cockpit Buttons
        0x05, 0x09,
        0x19, 0x01,
        0x29, 0x10,
        0x15, 0x00,
        0x25, 0x01,
        0x75, 0x01,
        0x95.toByte(), 0x10,
        0x81.toByte(), 0x02,
        // 8-way POV Hat Switch + 4-bit pad
        0x05, 0x01,
        0x09, 0x39,
        0x15, 0x00,
        0x25, 0x07,
        0x35, 0x00,
        0x46, 0x3B, 0x01,
        0x65, 0x14,
        0x75, 0x04,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x42,
        0x75, 0x04,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x01,
        0x35, 0x00,
        0x45, 0x00,
        0x65, 0x00,
        // 16-bit Roll (X), Pitch (Y), Yaw (Rz) (-32767..32767)
        0x05, 0x01,
        0x09, 0x30, // X (Roll)
        0x09, 0x31, // Y (Pitch)
        0x09, 0x35, // Rz (Yaw / Rudder)
        0x16, 0x01, 0x80.toByte(),
        0x26, 0xFF.toByte(), 0x7F,
        0x75, 0x10,
        0x95.toByte(), 0x03,
        0x81.toByte(), 0x02,
        // 16-bit Throttle (Z: 0..65535)
        0x05, 0x01,
        0x09, 0x32, // Z (Throttle — universally read by MSFS, DCS, War Thunder, X-Plane)
        0x15, 0x00,
        0x27, 0xFF.toByte(), 0xFF.toByte(), 0x00, 0x00,
        0x75, 0x10,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x02,
        // Host-to-Stick 2-byte Rumble Output (0..255)
        0x05, 0x0F,
        0x09, 0x70,
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x00,
        0x75, 0x08,
        0x95.toByte(), 0x02,
        0x91.toByte(), 0x02,
        0xC0.toByte()
    )

    // 5. Motion Controller: 16 buttons + Hat + 6 independent 16-bit sensor axes (X,Y,Z = Accel; Rx,Ry,Rz = Gyro) = 15 bytes
    private fun buildMotionControllerDescriptor(): ByteArray = byteArrayOf(
        0x05, 0x01,
        0x09, 0x04, // Joystick (exposes all 6 independent axes in DirectInput, evdev & macOS)
        0xA1.toByte(), 0x01,
        0x85.toByte(), BluetoothHidController.REPORT_ID_GAMEPAD.toByte(),
        // 16 Buttons
        0x05, 0x09,
        0x19, 0x01,
        0x29, 0x10,
        0x15, 0x00,
        0x25, 0x01,
        0x75, 0x01,
        0x95.toByte(), 0x10,
        0x81.toByte(), 0x02,
        // Hat + pad
        0x05, 0x01,
        0x09, 0x39,
        0x15, 0x00,
        0x25, 0x07,
        0x35, 0x00,
        0x46, 0x3B, 0x01,
        0x65, 0x14,
        0x75, 0x04,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x42,
        0x75, 0x04,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x01,
        0x35, 0x00,
        0x45, 0x00,
        0x65, 0x00,
        // 6 independent 16-bit signed axes: X, Y, Z (Accel/Tilt) & Rx, Ry, Rz (Gyro)
        0x05, 0x01,
        0x09, 0x30, // X (Accel X)
        0x09, 0x31, // Y (Accel Y)
        0x09, 0x32, // Z (Accel Z)
        0x09, 0x33, // Rx (Gyro Pitch)
        0x09, 0x34, // Ry (Gyro Yaw)
        0x09, 0x35, // Rz (Gyro Roll)
        0x16, 0x01, 0x80.toByte(),
        0x26, 0xFF.toByte(), 0x7F,
        0x75, 0x10,
        0x95.toByte(), 0x06,
        0x81.toByte(), 0x02,
        // Host-to-Motion 2-byte Rumble Output (0..255)
        0x05, 0x0F,
        0x09, 0x70,
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x00,
        0x75, 0x08,
        0x95.toByte(), 0x02,
        0x91.toByte(), 0x02,
        0xC0.toByte()
    )

    // 6. Button Box: 32, 64, 96, or 128 independent HID buttons = 4..16 bytes
    private fun buildButtonBoxDescriptor(buttonCount: Int): ByteArray {
        val count = HidControllerProfile.sanitizeButtonBoxCount(buttonCount)
        val out = ArrayList<Byte>(28)
        out += 0x05.toByte(); out += 0x01.toByte() // Usage Page (Generic Desktop)
        out += 0x09.toByte(); out += 0x04.toByte() // Usage (Joystick)
        out += 0xA1.toByte(); out += 0x01.toByte() // Collection (Application)
        out += 0x85.toByte(); out += BluetoothHidController.REPORT_ID_GAMEPAD.toByte()
        out += 0x05.toByte(); out += 0x09.toByte() // Usage Page (Buttons)
        out += 0x19.toByte(); out += 0x01.toByte() // Usage Minimum (1)
        if (count <= 127) {
            out += 0x29.toByte(); out += count.toByte() // Usage Maximum (1-byte)
        } else {
            out += 0x2A.toByte()
            out += (count and 0xFF).toByte()
            out += ((count ushr 8) and 0xFF).toByte() // Usage Maximum (2-byte unsigned)
        }
        out += 0x15.toByte(); out += 0x00.toByte() // Logical Minimum (0)
        out += 0x25.toByte(); out += 0x01.toByte() // Logical Maximum (1)
        out += 0x75.toByte(); out += 0x01.toByte() // Report Size (1)
        if (count <= 127) {
            out += 0x95.toByte(); out += count.toByte() // Report Count (1-byte)
        } else {
            out += 0x96.toByte()
            out += (count and 0xFF).toByte()
            out += ((count ushr 8) and 0xFF).toByte() // Report Count (2-byte unsigned)
        }
        out += 0x81.toByte(); out += 0x02.toByte() // Input (Data, Variable, Absolute)
        out += 0xC0.toByte() // End Collection
        return out.toByteArray()
    }

    // 7. Advanced Gamepad: 24 buttons (3B) + Hat (1B) + 16-bit X/Y/Z/Rz sticks (8B) + 16-bit Rx/Ry triggers (4B) + 16-bit Slider/Dial (4B) = 20 bytes
    private fun buildAdvancedGamepadDescriptor(): ByteArray = byteArrayOf(
        0x05, 0x01,
        0x09, 0x05, // Game Pad
        0xA1.toByte(), 0x01,
        0x85.toByte(), BluetoothHidController.REPORT_ID_GAMEPAD.toByte(),
        // 24 Buttons (3 bytes)
        0x05, 0x09,
        0x19, 0x01,
        0x29, 0x18, // 24 buttons
        0x15, 0x00,
        0x25, 0x01,
        0x75, 0x01,
        0x95.toByte(), 0x18,
        0x81.toByte(), 0x02,
        // 4-bit Hat Switch + 4-bit pad (1 byte)
        0x05, 0x01,
        0x09, 0x39,
        0x15, 0x00,
        0x25, 0x07,
        0x35, 0x00,
        0x46, 0x3B, 0x01,
        0x65, 0x14,
        0x75, 0x04,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x42,
        0x75, 0x04,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x01,
        0x35, 0x00,
        0x45, 0x00,
        0x65, 0x00,
        // 16-bit Sticks: X, Y, Z, Rz (-32767..32767) -> 8 bytes
        0x05, 0x01,
        0x09, 0x30,
        0x09, 0x31,
        0x09, 0x32,
        0x09, 0x35,
        0x16, 0x01, 0x80.toByte(),
        0x26, 0xFF.toByte(), 0x7F,
        0x75, 0x10,
        0x95.toByte(), 0x04,
        0x81.toByte(), 0x02,
        // 16-bit Triggers + Extra Axes: Rx (LT), Ry (RT), Slider (0x36), Dial (0x37) (0..65535) -> 8 bytes
        0x05, 0x01,
        0x09, 0x33, // Rx (LT)
        0x09, 0x34, // Ry (RT)
        0x09, 0x36, // Slider (Extra Axis 1)
        0x09, 0x37, // Dial (Extra Axis 2)
        0x15, 0x00,
        0x27, 0xFF.toByte(), 0xFF.toByte(), 0x00, 0x00,
        0x75, 0x10,
        0x95.toByte(), 0x04,
        0x81.toByte(), 0x02,
        // Host-to-Controller 2-byte Rumble Output (Strong Motor, Weak Motor 0..255)
        0x05, 0x0F,
        0x09, 0x70,
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x00,
        0x75, 0x08,
        0x95.toByte(), 0x02,
        0x91.toByte(), 0x02,
        0xC0.toByte()
    )
}
