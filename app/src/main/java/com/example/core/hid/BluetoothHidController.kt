package com.example.core.hid

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppQosSettings
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

data class BondedBtHost(
    val name: String,
    val address: String
)

data class BluetoothHidState(
    val isSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P,
    val isBluetoothEnabled: Boolean = false,
    val hasPermission: Boolean = false,
    val isRegistered: Boolean = false,
    val connectedHostName: String? = null,
    val connectedHostAddress: String? = null,
    val bondedHosts: List<BondedBtHost> = emptyList(),
    val statusDetail: String = "Tap Enable BT HID to act as a Bluetooth Mouse & Keyboard"
)

/**
 * Turns the Android phone or Wear OS smartwatch into a real Bluetooth HID Composite Peripheral
 * (3-button Mouse + Scroll Wheel, 104-key USB HID Keyboard, and Consumer Media Remote) using
 * Android's official [BluetoothHidDevice] API (API 28+). Zero server software needed on target PC/TV/Mac.
 */
class BluetoothHidController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val callbackExecutor = Executors.newSingleThreadExecutor()

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    @Volatile private var hidDevice: BluetoothHidDevice? = null
    @Volatile private var connectedDevice: BluetoothDevice? = null
    @Volatile private var activeMouseButtons: Int = 0

    private val _state = MutableStateFlow(
        BluetoothHidState(
            isSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH),
            isBluetoothEnabled = bluetoothAdapter?.isEnabled == true,
            hasPermission = hasConnectPermission()
        )
    )
    val state: StateFlow<BluetoothHidState> = _state.asStateFlow()

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshBondedHosts() {
        val adapter = bluetoothAdapter
        val btOn = adapter?.isEnabled == true
        val perm = hasConnectPermission()
        if (adapter == null || !btOn || !perm) {
            _state.update {
                it.copy(
                    isBluetoothEnabled = btOn,
                    hasPermission = perm,
                    bondedHosts = emptyList()
                )
            }
            return
        }
        val hosts = runCatching {
            adapter.bondedDevices.orEmpty().map { dev ->
                BondedBtHost(
                    name = dev.name?.takeIf { n -> n.isNotBlank() } ?: dev.address,
                    address = dev.address
                )
            }.sortedBy { it.name.lowercase() }
        }.getOrDefault(emptyList())

        _state.update {
            it.copy(
                isBluetoothEnabled = true,
                hasPermission = true,
                bondedHosts = hosts
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun registerHidProfile(): Result<Unit> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            val msg = "Bluetooth HID Device requires Android 9 (API 28) or higher."
            _state.update { it.copy(statusDetail = msg) }
            return Result.failure(UnsupportedOperationException(msg))
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            val msg = "Enable Bluetooth on this device first."
            _state.update { it.copy(isBluetoothEnabled = false, statusDetail = msg) }
            return Result.failure(IllegalStateException(msg))
        }
        if (!hasConnectPermission()) {
            val msg = "Grant Nearby Devices (Bluetooth) permission to enable HID Mouse & Keyboard."
            _state.update { it.copy(hasPermission = false, statusDetail = msg) }
            return Result.failure(SecurityException(msg))
        }

        refreshBondedHosts()
        if (hidDevice != null && _state.value.isRegistered) {
            return Result.success(Unit)
        }

        _state.update { it.copy(statusDetail = "Registering Bluetooth HID Mouse & Keyboard profile...") }
        val ok = adapter.getProfileProxy(context, serviceListener, BluetoothProfile.HID_DEVICE)
        return if (ok) {
            Result.success(Unit)
        } else {
            val msg = "Device Bluetooth stack declined HID_DEVICE profile."
            _state.update { it.copy(statusDetail = msg) }
            Result.failure(IllegalStateException(msg))
        }
    }

    @SuppressLint("MissingPermission")
    fun connectHost(address: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return
        val adapter = bluetoothAdapter ?: return
        val proxy = hidDevice
        if (proxy == null || !_state.value.isRegistered) {
            registerHidProfile()
            return
        }
        val target = adapter.bondedDevices?.firstOrNull { it.address == address }
        if (target == null) {
            _state.update { it.copy(statusDetail = "Host not paired in system Bluetooth settings.") }
            return
        }
        _state.update { it.copy(statusDetail = "Connecting HID to ${target.name ?: target.address}...") }
        runCatching { proxy.connect(target) }.onFailure { err ->
            _state.update { it.copy(statusDetail = "HID connect failed: ${err.message}") }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnectHost() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return
        val dev = connectedDevice ?: return
        runCatching { hidDevice?.disconnect(dev) }
        connectedDevice = null
        activeMouseButtons = 0
        _state.update {
            it.copy(
                connectedHostName = null,
                connectedHostAddress = null,
                statusDetail = "HID disconnected. Pick a paired host to reconnect."
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun unregister() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                if (hasConnectPermission()) {
                    hidDevice?.unregisterApp()
                }
                bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hidDevice)
            }
        }
        hidDevice = null
        connectedDevice = null
        activeMouseButtons = 0
        _state.update {
            it.copy(
                isRegistered = false,
                connectedHostName = null,
                connectedHostAddress = null,
                statusDetail = "Bluetooth HID offline"
            )
        }
    }

    fun isConnected(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
        hidDevice != null && connectedDevice != null

    @SuppressLint("MissingPermission")
    fun sendMouseReport(dx: Int, dy: Int, wheel: Int = 0, buttonsMask: Int = activeMouseButtons): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return false
        val proxy = hidDevice ?: return false
        val dev = connectedDevice ?: return false
        activeMouseButtons = buttonsMask and 0x07
        val report = byteArrayOf(
            activeMouseButtons.toByte(),
            dx.coerceIn(-127, 127).toByte(),
            dy.coerceIn(-127, 127).toByte(),
            wheel.coerceIn(-127, 127).toByte()
        )
        return runCatching { proxy.sendReport(dev, REPORT_ID_MOUSE, report) }.getOrDefault(false)
    }

    fun setMouseButton(buttonBit: Int, pressed: Boolean) {
        val next = if (pressed) activeMouseButtons or buttonBit else activeMouseButtons and buttonBit.inv()
        sendMouseReport(0, 0, 0, next)
    }

    fun sendMouseClick(buttonBit: Int) {
        scope.launch {
            setMouseButton(buttonBit, true)
            delay(28L)
            setMouseButton(buttonBit, false)
        }
    }

    @SuppressLint("MissingPermission")
    fun sendKeyboardReport(modifiers: Byte, keyUsage: Byte): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return false
        val proxy = hidDevice ?: return false
        val dev = connectedDevice ?: return false
        val report = byteArrayOf(modifiers, 0, keyUsage, 0, 0, 0, 0, 0)
        return runCatching { proxy.sendReport(dev, REPORT_ID_KEYBOARD, report) }.getOrDefault(false)
    }

    fun sendKeyTap(keyUsage: Byte, modifiers: Byte = 0) {
        scope.launch {
            sendKeyboardReport(modifiers, keyUsage)
            delay(20L)
            sendKeyboardReport(0, 0)
        }
    }

    fun sendText(text: String) {
        if (text.isEmpty() || !isConnected()) return
        scope.launch {
            for (ch in text) {
                val mapped = HidKeyMap.mapChar(ch) ?: continue
                sendKeyboardReport(mapped.modifiers, mapped.usage)
                delay(18L)
                sendKeyboardReport(0, 0)
                delay(14L)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun sendConsumerKey(usage16: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return
        val proxy = hidDevice ?: return
        val dev = connectedDevice ?: return
        scope.launch {
            val press = byteArrayOf((usage16 and 0xFF).toByte(), ((usage16 ushr 8) and 0xFF).toByte())
            val release = byteArrayOf(0, 0)
            runCatching { proxy.sendReport(dev, REPORT_ID_CONSUMER, press) }
            delay(28L)
            runCatching { proxy.sendReport(dev, REPORT_ID_CONSUMER, release) }
        }
    }

    private val serviceListener = object : BluetoothProfile.ServiceListener {
        @SuppressLint("MissingPermission")
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
            if (profile != BluetoothProfile.HID_DEVICE || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
            val hid = proxy as? BluetoothHidDevice ?: return
            hidDevice = hid
            if (!hasConnectPermission()) return
            val sdp = BluetoothHidDeviceAppSdpSettings(
                "DockLink HID",
                "Wireless Mouse, Keyboard & Media Remote",
                "DockLink",
                BluetoothHidDevice.SUBCLASS1_COMBO,
                HID_REPORT_DESCRIPTOR
            )
            val outQos = BluetoothHidDeviceAppQosSettings(
                BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
                800,
                9,
                0,
                11_250,
                BluetoothHidDeviceAppQosSettings.MAX
            )
            val registered = runCatching {
                hid.registerApp(sdp, null, outQos, callbackExecutor, hidCallback)
            }.getOrDefault(false)
            if (!registered) {
                _state.update { it.copy(isRegistered = false, statusDetail = "Failed to register HID SDP app.") }
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hidDevice = null
                connectedDevice = null
                _state.update {
                    it.copy(
                        isRegistered = false,
                        connectedHostName = null,
                        connectedHostAddress = null,
                        statusDetail = "Bluetooth HID service disconnected"
                    )
                }
            }
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            _state.update {
                it.copy(
                    isRegistered = registered,
                    statusDetail = if (registered) {
                        "BT HID Ready — select a paired PC, TV, or phone to connect"
                    } else {
                        "BT HID unregistered"
                    }
                )
            }
            if (registered) refreshBondedHosts()
        }

        @SuppressLint("MissingPermission")
        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedDevice = device
                    val name = if (hasConnectPermission()) device?.name else null
                    _state.update {
                        it.copy(
                            connectedHostName = name ?: device?.address ?: "Bluetooth Host",
                            connectedHostAddress = device?.address,
                            statusDetail = "HID Connected to ${name ?: device?.address}"
                        )
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (connectedDevice?.address == device?.address) {
                        connectedDevice = null
                        activeMouseButtons = 0
                    }
                    _state.update {
                        it.copy(
                            connectedHostName = null,
                            connectedHostAddress = null,
                            statusDetail = "HID Disconnected"
                        )
                    }
                }
            }
        }
    }

    companion object {
        const val REPORT_ID_MOUSE = 1
        const val REPORT_ID_KEYBOARD = 2
        const val REPORT_ID_CONSUMER = 3

        const val MOUSE_LEFT = 0x01
        const val MOUSE_RIGHT = 0x02
        const val MOUSE_MIDDLE = 0x04

        const val MOD_CTRL: Byte = 0x01
        const val MOD_SHIFT: Byte = 0x02
        const val MOD_ALT: Byte = 0x04
        const val MOD_META: Byte = 0x08

        const val CONSUMER_PLAY_PAUSE = 0x00CD
        const val CONSUMER_NEXT_TRACK = 0x00B5
        const val CONSUMER_PREV_TRACK = 0x00B6
        const val CONSUMER_MUTE = 0x00E2
        const val CONSUMER_VOL_UP = 0x00E9
        const val CONSUMER_VOL_DOWN = 0x00EA
        const val CONSUMER_HOME = 0x0223
        const val CONSUMER_BACK = 0x0224

        // Standard Composite USB HID Descriptor:
        // Report ID 1: 3-button Relative Mouse + Scroll Wheel (4 bytes)
        // Report ID 2: 104-key Keyboard (8 bytes: mod, reserved, 6 keys)
        // Report ID 3: Consumer Media Control (2 bytes: 16-bit usage)
        val HID_REPORT_DESCRIPTOR: ByteArray = byteArrayOf(
            // --- Mouse (Report ID 1) ---
            0x05, 0x01,       // Usage Page (Generic Desktop)
            0x09, 0x02,       // Usage (Mouse)
            0xA1.toByte(), 0x01, // Collection (Application)
            0x85.toByte(), REPORT_ID_MOUSE.toByte(),
            0x09, 0x01,       //   Usage (Pointer)
            0xA1.toByte(), 0x00, //   Collection (Physical)
            0x05, 0x09,       //     Usage Page (Buttons)
            0x19, 0x01,       //     Usage Minimum (1)
            0x29, 0x03,       //     Usage Maximum (3)
            0x15, 0x00,       //     Logical Minimum (0)
            0x25, 0x01,       //     Logical Maximum (1)
            0x95.toByte(), 0x03, //   Report Count (3)
            0x75, 0x01,       //     Report Size (1)
            0x81.toByte(), 0x02, //   Input (Data, Variable, Absolute)
            0x95.toByte(), 0x01, //   Report Count (1)
            0x75, 0x05,       //     Report Size (5)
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
            0xC0.toByte(),    // End Collection

            // --- Keyboard (Report ID 2) ---
            0x05, 0x01,       // Usage Page (Generic Desktop)
            0x09, 0x06,       // Usage (Keyboard)
            0xA1.toByte(), 0x01, // Collection (Application)
            0x85.toByte(), REPORT_ID_KEYBOARD.toByte(),
            0x05, 0x07,       //   Usage Page (Keyboard/Keypad)
            0x19, 0xE0.toByte(), // Usage Minimum (224)
            0x29, 0xE7.toByte(), // Usage Maximum (231)
            0x15, 0x00,       //   Logical Minimum (0)
            0x25, 0x01,       //   Logical Maximum (1)
            0x75, 0x01,       //   Report Size (1)
            0x95.toByte(), 0x08, // Report Count (8)
            0x81.toByte(), 0x02, // Input (Data, Variable, Absolute)
            0x95.toByte(), 0x01, // Report Count (1)
            0x75, 0x08,       //   Report Size (8)
            0x81.toByte(), 0x01, // Input (Constant — reserved byte)
            0x95.toByte(), 0x06, // Report Count (6)
            0x75, 0x08,       //   Report Size (8)
            0x15, 0x00,       //   Logical Minimum (0)
            0x25, 0x65,       //   Logical Maximum (101)
            0x05, 0x07,       //   Usage Page (Keyboard/Keypad)
            0x19, 0x00,       //   Usage Minimum (0)
            0x29, 0x65,       //   Usage Maximum (101)
            0x81.toByte(), 0x00, // Input (Data, Array)
            0xC0.toByte(),    // End Collection

            // --- Consumer Control / Media Keys (Report ID 3) ---
            0x05, 0x0C,       // Usage Page (Consumer)
            0x09, 0x01,       // Usage (Consumer Control)
            0xA1.toByte(), 0x01, // Collection (Application)
            0x85.toByte(), REPORT_ID_CONSUMER.toByte(),
            0x19, 0x00,       //   Usage Minimum (0)
            0x2A, 0xFF.toByte(), 0x03, // Usage Maximum (0x03FF)
            0x15, 0x00,       //   Logical Minimum (0)
            0x26, 0xFF.toByte(), 0x03, // Logical Maximum (0x03FF)
            0x95.toByte(), 0x01, // Report Count (1)
            0x75, 0x10,       //   Report Size (16)
            0x81.toByte(), 0x00, // Input (Data, Array)
            0xC0.toByte()     // End Collection
        )
    }
}

data class HidKeyStroke(val usage: Byte, val modifiers: Byte = 0)

/**
 * Standard US QWERTY ASCII-to-USB-HID Usage Page 0x07 lookup table.
 */
object HidKeyMap {
    const val KEY_ENTER: Byte = 0x28
    const val KEY_ESC: Byte = 0x29
    const val KEY_BACKSPACE: Byte = 0x2A
    const val KEY_TAB: Byte = 0x2B
    const val KEY_SPACE: Byte = 0x2C
    const val KEY_DELETE: Byte = 0x4C
    const val KEY_RIGHT: Byte = 0x4F
    const val KEY_LEFT: Byte = 0x50
    const val KEY_DOWN: Byte = 0x51
    const val KEY_UP: Byte = 0x52
    const val KEY_PAGE_UP: Byte = 0x4B
    const val KEY_PAGE_DOWN: Byte = 0x4E
    const val KEY_F11: Byte = 0x44

    private val SHIFT = BluetoothHidController.MOD_SHIFT

    fun mapChar(c: Char): HidKeyStroke? = when (c) {
        in 'a'..'z' -> HidKeyStroke((0x04 + (c - 'a')).toByte())
        in 'A'..'Z' -> HidKeyStroke((0x04 + (c - 'A')).toByte(), SHIFT)
        in '1'..'9' -> HidKeyStroke((0x1E + (c - '1')).toByte())
        '0' -> HidKeyStroke(0x27)
        '\n', '\r' -> HidKeyStroke(KEY_ENTER)
        '\t' -> HidKeyStroke(KEY_TAB)
        ' ' -> HidKeyStroke(KEY_SPACE)
        '!' -> HidKeyStroke(0x1E, SHIFT)
        '@' -> HidKeyStroke(0x1F, SHIFT)
        '#' -> HidKeyStroke(0x20, SHIFT)
        '$' -> HidKeyStroke(0x21, SHIFT)
        '%' -> HidKeyStroke(0x22, SHIFT)
        '^' -> HidKeyStroke(0x23, SHIFT)
        '&' -> HidKeyStroke(0x24, SHIFT)
        '*' -> HidKeyStroke(0x25, SHIFT)
        '(' -> HidKeyStroke(0x26, SHIFT)
        ')' -> HidKeyStroke(0x27, SHIFT)
        '-' -> HidKeyStroke(0x2D)
        '_' -> HidKeyStroke(0x2D, SHIFT)
        '=' -> HidKeyStroke(0x2E)
        '+' -> HidKeyStroke(0x2E, SHIFT)
        '[' -> HidKeyStroke(0x2F)
        '{' -> HidKeyStroke(0x2F, SHIFT)
        ']' -> HidKeyStroke(0x30)
        '}' -> HidKeyStroke(0x30, SHIFT)
        '\\' -> HidKeyStroke(0x31)
        '|' -> HidKeyStroke(0x31, SHIFT)
        ';' -> HidKeyStroke(0x33)
        ':' -> HidKeyStroke(0x33, SHIFT)
        '\'' -> HidKeyStroke(0x34)
        '"' -> HidKeyStroke(0x34, SHIFT)
        '`' -> HidKeyStroke(0x35)
        '~' -> HidKeyStroke(0x35, SHIFT)
        ',' -> HidKeyStroke(0x36)
        '<' -> HidKeyStroke(0x36, SHIFT)
        '.' -> HidKeyStroke(0x37)
        '>' -> HidKeyStroke(0x37, SHIFT)
        '/' -> HidKeyStroke(0x38)
        '?' -> HidKeyStroke(0x38, SHIFT)
        else -> null
    }
}
