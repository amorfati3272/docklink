package com.example.core.hid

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
        buttonBoxCount: Int = 32,
        padOnly: Boolean = false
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
        if (padOnly) {
            val end = controllerSection.lastIndex
            val pidStart = end - PID_FORCE_FEEDBACK_DESCRIPTOR.size
            return if (pidStart >= 0 && controllerSection.copyOfRange(pidStart, end)
                    .contentEquals(PID_FORCE_FEEDBACK_DESCRIPTOR)
            ) {
                controllerSection.copyOf(pidStart) + byteArrayOf(0xC0.toByte())
            } else {
                controllerSection
            }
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
        HidControllerProfile.ADVANCED_GAMEPAD -> SDP_SUBCLASS1_COMBO
    }

    private const val SDP_SUBCLASS1_COMBO: Byte = (-64).toByte() // BluetoothHidDevice.SUBCLASS1_COMBO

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
        // Host-to-Controller standard USB-HID PID 1.0 Force Feedback reports (IDs 5..16)
    ) + PID_FORCE_FEEDBACK_DESCRIPTOR + byteArrayOf(0xC0.toByte())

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
        0x81.toByte(), 0x02
    ) + PID_FORCE_FEEDBACK_DESCRIPTOR + byteArrayOf(0xC0.toByte())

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
        0x81.toByte(), 0x02
    ) + PID_FORCE_FEEDBACK_DESCRIPTOR + byteArrayOf(0xC0.toByte())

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
        0x81.toByte(), 0x02
    ) + PID_FORCE_FEEDBACK_DESCRIPTOR + byteArrayOf(0xC0.toByte())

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
        0x81.toByte(), 0x02
    ) + PID_FORCE_FEEDBACK_DESCRIPTOR + byteArrayOf(0xC0.toByte())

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
        0x09, 0x36, // Slider (Extra Axis 1 / Independent Gyro X)
        0x09, 0x37, // Dial (Extra Axis 2 / Independent Gyro Y)
        0x15, 0x00,
        0x27, 0xFF.toByte(), 0xFF.toByte(), 0x00, 0x00,
        0x75, 0x10,
        0x95.toByte(), 0x04,
        0x81.toByte(), 0x02
    ) + PID_FORCE_FEEDBACK_DESCRIPTOR + byteArrayOf(0xC0.toByte())

    /**
     * Standard USB-HID Physical Interface Device (PID 1.0, Usage Page 0x0F) descriptor block.
     * Embedded inside the controller Application Collection so Windows DirectInput (pid.dll),
     * Linux hid-pidff, and Steam Input recognize standard Force Feedback capabilities:
     * - Output ID 5:  Set Effect Report (15B)
     * - Output ID 6:  Set Envelope Report (7B)
     * - Output ID 7:  Set Constant Force Report (3B)
     * - Output ID 8:  Set Periodic Report (8B)
     * - Output ID 9:  Effect Operation Report (3B)
     * - Output ID 10: PID Block Free Report (1B)
     * - Output ID 11: PID Device Control Report (1B)
     * - Output ID 12: Device Gain Report (1B)
     * - Feature ID 13: Create New Effect Report (1B)
     * - Feature ID 14: PID Block Load Report (4B)
     * - Feature ID 15: PID Pool Report (4B)
     * - Input ID 16:   PID State Report (2B)
     */
    private val PID_FORCE_FEEDBACK_DESCRIPTOR: ByteArray = byteArrayOf(
        // Reset global Physical / Unit state before PID collections
        0x35, 0x00,
        0x45, 0x00,
        0x65, 0x00,
        0x55, 0x00,
        0x05, 0x0F, // Usage Page (Physical Interface Device)

        // --- Input Report ID 16: PID State Report (2 bytes) ---
        0x09, 0x92.toByte(), // Usage (PID State Report)
        0xA1.toByte(), 0x02, // Collection (Logical)
        0x85.toByte(), HidPidForceFeedbackEngine.REPORT_ID_PID_STATE.toByte(),
        0x09, 0x9F.toByte(), //   Device Paused
        0x09, 0xA0.toByte(), //   Actuators Enabled
        0x09, 0xA4.toByte(), //   Safety Switch
        0x09, 0xA5.toByte(), //   Actuator Override Switch
        0x09, 0xA6.toByte(), //   Actuator Power
        0x15, 0x00,
        0x25, 0x01,
        0x75, 0x01,
        0x95.toByte(), 0x05,
        0x81.toByte(), 0x02, //   Input (Data, Var, Abs)
        0x95.toByte(), 0x03,
        0x81.toByte(), 0x03, //   Input (Const, Var, Abs) — 3-bit pad
        0x09, 0x94.toByte(), //   Effect Playing
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x02,
        0x09, 0x22,          //   Effect Block Index (1..8)
        0x15, 0x01,
        0x25, HidPidForceFeedbackEngine.MAX_EFFECTS.toByte(),
        0x75, 0x07,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x02,
        0xC0.toByte(),

        // --- Output Report ID 5: Set Effect Report (15 bytes) ---
        0x09, 0x21,          // Usage (Set Effect Report)
        0xA1.toByte(), 0x02, // Collection (Logical)
        0x85.toByte(), HidPidForceFeedbackEngine.REPORT_ID_PID_SET_EFFECT.toByte(),
        0x09, 0x22,          //   Effect Block Index (1..8)
        0x15, 0x01,
        0x25, HidPidForceFeedbackEngine.MAX_EFFECTS.toByte(),
        0x75, 0x08,
        0x95.toByte(), 0x01,
        0x91.toByte(), 0x02,
        0x09, 0x25,          //   Effect Type (1..7)
        0xA1.toByte(), 0x02,
        0x09, 0x26,          //     ET Constant Force (1)
        0x09, 0x27,          //     ET Ramp (2)
        0x09, 0x30,          //     ET Square (3)
        0x09, 0x31,          //     ET Sine (4)
        0x09, 0x32,          //     ET Triangle (5)
        0x09, 0x33,          //     ET Sawtooth Up (6)
        0x09, 0x34,          //     ET Sawtooth Down (7)
        0x15, 0x01,
        0x25, 0x07,
        0x75, 0x08,
        0x95.toByte(), 0x01,
        0x91.toByte(), 0x00, //   Output (Data, Array, Abs)
        0xC0.toByte(),
        0x09, 0x50,          //   Duration (ms)
        0x09, 0x54,          //   Trigger Repeat Interval
        0x09, 0x51,          //   Sample Period
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x7F,
        0x75, 0x10,
        0x95.toByte(), 0x03,
        0x91.toByte(), 0x02,
        0x09, 0x52,          //   Gain (0..255)
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x00,
        0x75, 0x08,
        0x95.toByte(), 0x01,
        0x91.toByte(), 0x02,
        0x09, 0x53,          //   Trigger Button (0..8)
        0x15, 0x00,
        0x25, 0x08,
        0x91.toByte(), 0x02,
        0x09, 0x55,          //   Axes Enable
        0xA1.toByte(), 0x02,
        0x05, 0x01,          //     Usage Page (Generic Desktop)
        0x09, 0x30,          //     X
        0x09, 0x31,          //     Y
        0x15, 0x00,
        0x25, 0x01,
        0x75, 0x01,
        0x95.toByte(), 0x02,
        0x91.toByte(), 0x02,
        0xC0.toByte(),
        0x05, 0x0F,          //   Usage Page (PID)
        0x09, 0x56,          //   Direction Enable
        0x95.toByte(), 0x01,
        0x91.toByte(), 0x02,
        0x95.toByte(), 0x05,
        0x91.toByte(), 0x03, //   5-bit pad
        0x09, 0x57,          //   Direction (2 bytes)
        0xA1.toByte(), 0x02,
        0x05, 0x0A,          //     Usage Page (Ordinal)
        0x09, 0x01,          //     Instance 1
        0x09, 0x02,          //     Instance 2
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x00,
        0x75, 0x08,
        0x95.toByte(), 0x02,
        0x91.toByte(), 0x02,
        0xC0.toByte(),
        0x05, 0x0F,          //   Usage Page (PID)
        0x09, 0xA7.toByte(), //   Start Delay (16-bit ms)
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x7F,
        0x75, 0x10,
        0x95.toByte(), 0x01,
        0x91.toByte(), 0x02,
        0xC0.toByte(),

        // --- Output Report ID 6: Set Envelope Report (7 bytes) ---
        0x09, 0x5A,          // Usage (Set Envelope Report)
        0xA1.toByte(), 0x02,
        0x85.toByte(), HidPidForceFeedbackEngine.REPORT_ID_PID_SET_ENVELOPE.toByte(),
        0x09, 0x22,          //   Effect Block Index
        0x15, 0x01,
        0x25, HidPidForceFeedbackEngine.MAX_EFFECTS.toByte(),
        0x75, 0x08,
        0x95.toByte(), 0x01,
        0x91.toByte(), 0x02,
        0x09, 0x5B,          //   Attack Level
        0x09, 0x5D,          //   Fade Level
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x00,
        0x95.toByte(), 0x02,
        0x91.toByte(), 0x02,
        0x09, 0x5C,          //   Attack Time
        0x09, 0x5E,          //   Fade Time
        0x26, 0xFF.toByte(), 0x7F,
        0x75, 0x10,
        0x95.toByte(), 0x02,
        0x91.toByte(), 0x02,
        0xC0.toByte(),

        // --- Output Report ID 7: Set Constant Force Report (3 bytes) ---
        0x09, 0x73,          // Usage (Set Constant Force Report)
        0xA1.toByte(), 0x02,
        0x85.toByte(), HidPidForceFeedbackEngine.REPORT_ID_PID_SET_CONSTANT.toByte(),
        0x09, 0x22,          //   Effect Block Index
        0x15, 0x01,
        0x25, HidPidForceFeedbackEngine.MAX_EFFECTS.toByte(),
        0x75, 0x08,
        0x95.toByte(), 0x01,
        0x91.toByte(), 0x02,
        0x09, 0x70,          //   Magnitude (-10000..10000)
        0x16, 0xF0.toByte(), 0xD8.toByte(), // Logical Min (-10000)
        0x26, 0x10, 0x27,                   // Logical Max (10000)
        0x75, 0x10,
        0x95.toByte(), 0x01,
        0x91.toByte(), 0x02,
        0xC0.toByte(),

        // --- Output Report ID 8: Set Periodic Report (8 bytes) ---
        0x09, 0x6E,          // Usage (Set Periodic Report)
        0xA1.toByte(), 0x02,
        0x85.toByte(), HidPidForceFeedbackEngine.REPORT_ID_PID_SET_PERIODIC.toByte(),
        0x09, 0x22,          //   Effect Block Index
        0x15, 0x01,
        0x25, HidPidForceFeedbackEngine.MAX_EFFECTS.toByte(),
        0x75, 0x08,
        0x95.toByte(), 0x01,
        0x91.toByte(), 0x02,
        0x09, 0x70,          //   Magnitude (0..10000)
        0x15, 0x00,
        0x26, 0x10, 0x27,
        0x75, 0x10,
        0x95.toByte(), 0x01,
        0x91.toByte(), 0x02,
        0x09, 0x6F,          //   Offset (-10000..10000)
        0x16, 0xF0.toByte(), 0xD8.toByte(),
        0x26, 0x10, 0x27,
        0x91.toByte(), 0x02,
        0x09, 0x71,          //   Phase (0..255)
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x00,
        0x75, 0x08,
        0x91.toByte(), 0x02,
        0x09, 0x72,          //   Period (0..32767 ms)
        0x26, 0xFF.toByte(), 0x7F,
        0x75, 0x10,
        0x91.toByte(), 0x02,
        0xC0.toByte(),

        // --- Output Report ID 9: Effect Operation Report (3 bytes) ---
        0x09, 0x77,          // Usage (Effect Operation Report)
        0xA1.toByte(), 0x02,
        0x85.toByte(), HidPidForceFeedbackEngine.REPORT_ID_PID_EFFECT_OP.toByte(),
        0x09, 0x22,          //   Effect Block Index
        0x15, 0x01,
        0x25, HidPidForceFeedbackEngine.MAX_EFFECTS.toByte(),
        0x75, 0x08,
        0x95.toByte(), 0x01,
        0x91.toByte(), 0x02,
        0x09, 0x78,          //   Effect Operation
        0xA1.toByte(), 0x02,
        0x09, 0x79,          //     Op Effect Start (1)
        0x09, 0x7A,          //     Op Effect Start Solo (2)
        0x09, 0x7B,          //     Op Effect Stop (3)
        0x15, 0x01,
        0x25, 0x03,
        0x91.toByte(), 0x00, //   Output (Data, Array)
        0xC0.toByte(),
        0x09, 0x7C,          //   Loop Count (0..255)
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x00,
        0x91.toByte(), 0x02,
        0xC0.toByte(),

        // --- Output Report ID 10: PID Block Free Report (1 byte) ---
        0x09, 0x90.toByte(), // Usage (PID Block Free Report)
        0xA1.toByte(), 0x02,
        0x85.toByte(), HidPidForceFeedbackEngine.REPORT_ID_PID_BLOCK_FREE.toByte(),
        0x09, 0x22,          //   Effect Block Index
        0x15, 0x01,
        0x25, HidPidForceFeedbackEngine.MAX_EFFECTS.toByte(),
        0x75, 0x08,
        0x95.toByte(), 0x01,
        0x91.toByte(), 0x02,
        0xC0.toByte(),

        // --- Output Report ID 11: PID Device Control Report (1 byte) ---
        0x09, 0x96.toByte(), // Usage (PID Device Control)
        0xA1.toByte(), 0x02,
        0x85.toByte(), HidPidForceFeedbackEngine.REPORT_ID_PID_DEVICE_CONTROL.toByte(),
        0x09, 0x97.toByte(), //   DC Enable Actuators (1)
        0x09, 0x98.toByte(), //   DC Disable Actuators (2)
        0x09, 0x99.toByte(), //   DC Stop All Effects (3)
        0x09, 0x9A.toByte(), //   DC Device Reset (4)
        0x09, 0x9B.toByte(), //   DC Device Pause (5)
        0x09, 0x9C.toByte(), //   DC Device Continue (6)
        0x15, 0x01,
        0x25, 0x06,
        0x75, 0x08,
        0x95.toByte(), 0x01,
        0x91.toByte(), 0x00, //   Output (Data, Array)
        0xC0.toByte(),

        // --- Output Report ID 12: Device Gain Report (1 byte) ---
        0x09, 0x7D,          // Usage (Device Gain Report)
        0xA1.toByte(), 0x02,
        0x85.toByte(), HidPidForceFeedbackEngine.REPORT_ID_PID_DEVICE_GAIN.toByte(),
        0x09, 0x7E,          //   Device Gain (0..255)
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x00,
        0x75, 0x08,
        0x95.toByte(), 0x01,
        0x91.toByte(), 0x02,
        0xC0.toByte(),

        // --- Feature Report ID 13: Create New Effect Report (1 byte) ---
        0x09, 0xAB.toByte(), // Usage (Create New Effect Report)
        0xA1.toByte(), 0x02,
        0x85.toByte(), HidPidForceFeedbackEngine.REPORT_ID_PID_CREATE_NEW_EFFECT.toByte(),
        0x09, 0x25,          //   Effect Type
        0xA1.toByte(), 0x02,
        0x09, 0x26,          //     ET Constant Force
        0x09, 0x27,          //     ET Ramp
        0x09, 0x30,          //     ET Square
        0x09, 0x31,          //     ET Sine
        0x09, 0x32,          //     ET Triangle
        0x09, 0x33,          //     ET Sawtooth Up
        0x09, 0x34,          //     ET Sawtooth Down
        0x15, 0x01,
        0x25, 0x07,
        0x75, 0x08,
        0x95.toByte(), 0x01,
        0xB1.toByte(), 0x00, //   Feature (Data, Array)
        0xC0.toByte(),
        0xC0.toByte(),

        // --- Feature Report ID 14: PID Block Load Report (4 bytes) ---
        0x09, 0x89.toByte(), // Usage (PID Block Load Report)
        0xA1.toByte(), 0x02,
        0x85.toByte(), HidPidForceFeedbackEngine.REPORT_ID_PID_BLOCK_LOAD.toByte(),
        0x09, 0x22,          //   Effect Block Index
        0x15, 0x01,
        0x25, HidPidForceFeedbackEngine.MAX_EFFECTS.toByte(),
        0x75, 0x08,
        0x95.toByte(), 0x01,
        0xB1.toByte(), 0x02,
        0x09, 0x8B.toByte(), //   Block Load Status
        0xA1.toByte(), 0x02,
        0x09, 0x8C.toByte(), //     Block Load Success (1)
        0x09, 0x8D.toByte(), //     Block Load Full (2)
        0x09, 0x8E.toByte(), //     Block Load Error (3)
        0x15, 0x01,
        0x25, 0x03,
        0xB1.toByte(), 0x00, //   Feature (Data, Array)
        0xC0.toByte(),
        0x09, 0xAC.toByte(), //   RAM Pool Available (16-bit)
        0x15, 0x00,
        0x27, 0xFF.toByte(), 0xFF.toByte(), 0x00, 0x00,
        0x75, 0x10,
        0x95.toByte(), 0x01,
        0xB1.toByte(), 0x02,
        0xC0.toByte(),

        // --- Feature Report ID 15: PID Pool Report (4 bytes) ---
        0x09, 0x7F,          // Usage (PID Pool Report)
        0xA1.toByte(), 0x02,
        0x85.toByte(), HidPidForceFeedbackEngine.REPORT_ID_PID_POOL.toByte(),
        0x09, 0x80.toByte(), //   RAM Pool Size (16-bit)
        0x15, 0x00,
        0x27, 0xFF.toByte(), 0xFF.toByte(), 0x00, 0x00,
        0x75, 0x10,
        0x95.toByte(), 0x01,
        0xB1.toByte(), 0x02,
        0x09, 0x83.toByte(), //   Simultaneous Effects Max (8-bit)
        0x26, 0xFF.toByte(), 0x00,
        0x75, 0x08,
        0xB1.toByte(), 0x02,
        0x09, 0xA8.toByte(), //   Device Managed Pool
        0x09, 0xAA.toByte(), //   Shared Parameter Blocks
        0x25, 0x01,
        0x75, 0x01,
        0x95.toByte(), 0x02,
        0xB1.toByte(), 0x02,
        0x95.toByte(), 0x06,
        0xB1.toByte(), 0x03, //   6-bit pad
        0xC0.toByte()
    )
}
