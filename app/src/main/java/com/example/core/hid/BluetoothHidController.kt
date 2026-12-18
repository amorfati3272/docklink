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
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
    @Volatile private var activeGamepadButtons: Int = 0
    @Volatile private var activeGamepadHat: Int = GAMEPAD_HAT_CENTER
    @Volatile private var activeGamepadLx: Int = 0
    @Volatile private var activeGamepadLy: Int = 0
    @Volatile private var activeGamepadRx: Int = 0
    @Volatile private var activeGamepadRy: Int = 0

    private val gamepadLock = Any()
    @Volatile private var lastGamepadSendMs: Long = 0L
    private var pendingGamepadFlushJob: Job? = null
    private var lastSentGamepadButtons: Int = 0
    private var lastSentGamepadHat: Int = GAMEPAD_HAT_CENTER
    private var lastSentGamepadLx: Int = 0
    private var lastSentGamepadLy: Int = 0
    private var lastSentGamepadRx: Int = 0
    private var lastSentGamepadRy: Int = 0

    @Volatile private var isMonitoringBluetooth: Boolean = false
    @Volatile private var wasRegisteredBeforeBtOff: Boolean = false
    @Volatile private var onBluetoothTurnedOnCallback: (() -> Unit)? = null

    private val btStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val btState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    when (btState) {
                        BluetoothAdapter.STATE_TURNING_OFF,
                        BluetoothAdapter.STATE_OFF -> {
                            if (_state.value.isRegistered) {
                                wasRegisteredBeforeBtOff = true
                            }
                            synchronized(gamepadLock) {
                                pendingGamepadFlushJob?.cancel()
                                pendingGamepadFlushJob = null
                                activeGamepadButtons = 0
                                activeGamepadHat = GAMEPAD_HAT_CENTER
                                activeGamepadLx = 0
                                activeGamepadLy = 0
                                activeGamepadRx = 0
                                activeGamepadRy = 0
                                lastSentGamepadButtons = 0
                                lastSentGamepadHat = GAMEPAD_HAT_CENTER
                                lastSentGamepadLx = 0
                                lastSentGamepadLy = 0
                                lastSentGamepadRx = 0
                                lastSentGamepadRy = 0
                            }
                            hidDevice = null
                            connectedDevice = null
                            activeMouseButtons = 0
                            _state.update {
                                it.copy(
                                    isBluetoothEnabled = false,
                                    isRegistered = false,
                                    connectedHostName = null,
                                    connectedHostAddress = null,
                                    bondedHosts = emptyList(),
                                    statusDetail = "Bluetooth turned off"
                                )
                            }
                        }
                        BluetoothAdapter.STATE_ON -> {
                            _state.update {
                                it.copy(
                                    isBluetoothEnabled = true,
                                    statusDetail = "Bluetooth turned on — refreshing paired hosts"
                                )
                            }
                            refreshBondedHosts()
                            if (wasRegisteredBeforeBtOff && hasConnectPermission()) {
                                wasRegisteredBeforeBtOff = false
                                registerHidProfile()
                            }
                            onBluetoothTurnedOnCallback?.invoke()
                        }
                    }
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)
                    if (bondState == BluetoothDevice.BOND_BONDED || bondState == BluetoothDevice.BOND_NONE) {
                        refreshBondedHosts()
                    }
                }
            }
        }
    }

    private val _state = MutableStateFlow(
        BluetoothHidState(
            isSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH),
            isBluetoothEnabled = bluetoothAdapter?.isEnabled == true,
            hasPermission = hasConnectPermission()
        )
    )
    val state: StateFlow<BluetoothHidState> = _state.asStateFlow()

    fun startMonitoring(onBluetoothTurnedOn: () -> Unit = {}) {
        onBluetoothTurnedOnCallback = onBluetoothTurnedOn
        if (isMonitoringBluetooth) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(
                context.applicationContext,
                btStateReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            isMonitoringBluetooth = true
        }
        refreshBondedHosts()
    }

    fun stopMonitoring() {
        onBluetoothTurnedOnCallback = null
        if (!isMonitoringBluetooth) return
        isMonitoringBluetooth = false
        runCatching { context.applicationContext.unregisterReceiver(btStateReceiver) }
    }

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
        releaseAllInputs()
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
        releaseAllInputs()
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

    /**
     * Sends a 7-byte standard Bluetooth HID Gamepad report (Report ID 4):
     * - Bytes 0..1: 16-bit button mask (A/B/X/Y/L1/R1/L2/R2/Select/Start/L3/R3/Home)
     * - Byte 2: 4-bit Hat Switch (0=N, 1=NE, ..., 7=NW, 8=Center)
     * - Bytes 3..6: Signed 8-bit Left Stick (X, Y) and Right Stick (Z, Rz) in [-127..127]
     *
     * Button transitions, D-pad changes, and stick releases are dispatched immediately, while
     * high-frequency analog stick movement is paced & coalesced at ~120 Hz (8 ms) to prevent
     * Bluetooth HID L2CAP queue congestion and latency spikes.
     */
    @SuppressLint("MissingPermission")
    fun sendGamepadReport(
        buttonsMask: Int = activeGamepadButtons,
        hat: Int = activeGamepadHat,
        leftX: Int = activeGamepadLx,
        leftY: Int = activeGamepadLy,
        rightX: Int = activeGamepadRx,
        rightY: Int = activeGamepadRy
    ): Boolean {
        val nextButtons = buttonsMask and 0xFFFF
        val nextHat = hat and 0x0F
        val nextLx = leftX.coerceIn(-127, 127)
        val nextLy = leftY.coerceIn(-127, 127)
        val nextRx = rightX.coerceIn(-127, 127)
        val nextRy = rightY.coerceIn(-127, 127)

        synchronized(gamepadLock) {
            activeGamepadButtons = nextButtons
            activeGamepadHat = nextHat
            activeGamepadLx = nextLx
            activeGamepadLy = nextLy
            activeGamepadRx = nextRx
            activeGamepadRy = nextRy

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return false
            if (hidDevice == null || connectedDevice == null) return false

            val unchangedFromSent = pendingGamepadFlushJob == null &&
                nextButtons == lastSentGamepadButtons &&
                nextHat == lastSentGamepadHat &&
                nextLx == lastSentGamepadLx &&
                nextLy == lastSentGamepadLy &&
                nextRx == lastSentGamepadRx &&
                nextRy == lastSentGamepadRy
            if (unchangedFromSent) return true

            val isPriorityEvent = (nextButtons != lastSentGamepadButtons) ||
                (nextHat != lastSentGamepadHat) ||
                (nextLx == 0 && nextLy == 0 && nextRx == 0 && nextRy == 0)

            val now = SystemClock.elapsedRealtime()
            val elapsed = now - lastGamepadSendMs
            if (isPriorityEvent || elapsed >= GAMEPAD_REPORT_MIN_INTERVAL_MS) {
                pendingGamepadFlushJob?.cancel()
                pendingGamepadFlushJob = null
                return flushGamepadReportLocked()
            }

            if (pendingGamepadFlushJob?.isActive != true) {
                val waitMs = (GAMEPAD_REPORT_MIN_INTERVAL_MS - elapsed)
                    .coerceIn(1L, GAMEPAD_REPORT_MIN_INTERVAL_MS)
                pendingGamepadFlushJob = scope.launch {
                    delay(waitMs)
                    synchronized(gamepadLock) {
                        pendingGamepadFlushJob = null
                        flushGamepadReportLocked()
                    }
                }
            }
            return true
        }
    }

    @SuppressLint("MissingPermission")
    private fun flushGamepadReportLocked(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return false
        val proxy = hidDevice ?: return false
        val dev = connectedDevice ?: return false

        val report = byteArrayOf(
            (activeGamepadButtons and 0xFF).toByte(),
            ((activeGamepadButtons ushr 8) and 0xFF).toByte(),
            (activeGamepadHat and 0x0F).toByte(),
            activeGamepadLx.toByte(),
            activeGamepadLy.toByte(),
            activeGamepadRx.toByte(),
            activeGamepadRy.toByte()
        )
        val sent = runCatching { proxy.sendReport(dev, REPORT_ID_GAMEPAD, report) }.getOrDefault(false)
        if (sent) {
            lastGamepadSendMs = SystemClock.elapsedRealtime()
            lastSentGamepadButtons = activeGamepadButtons
            lastSentGamepadHat = activeGamepadHat
            lastSentGamepadLx = activeGamepadLx
            lastSentGamepadLy = activeGamepadLy
            lastSentGamepadRx = activeGamepadRx
            lastSentGamepadRy = activeGamepadRy
        }
        return sent
    }

    fun resetGamepad() {
        synchronized(gamepadLock) {
            pendingGamepadFlushJob?.cancel()
            pendingGamepadFlushJob = null
        }
        sendGamepadReport(0, GAMEPAD_HAT_CENTER, 0, 0, 0, 0)
    }

    /**
     * Releases all held mouse buttons, keyboard modifiers/keys, and gamepad controls.
     * Prevents stuck inputs when backgrounding the app, switching panes, or disconnecting HID.
     */
    fun releaseAllInputs() {
        activeMouseButtons = 0
        sendMouseReport(0, 0, 0, 0)
        sendKeyboardReport(0, 0)
        resetGamepad()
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
                "Wireless Mouse, Keyboard, Media & Gamepad",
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
        private const val GAMEPAD_REPORT_MIN_INTERVAL_MS = 8L

        const val REPORT_ID_MOUSE = 1
        const val REPORT_ID_KEYBOARD = 2
        const val REPORT_ID_CONSUMER = 3
        const val REPORT_ID_GAMEPAD = 4

        const val GAMEPAD_BTN_A = 1 shl 0
        const val GAMEPAD_BTN_B = 1 shl 1
        const val GAMEPAD_BTN_X = 1 shl 2
        const val GAMEPAD_BTN_Y = 1 shl 3
        const val GAMEPAD_BTN_L1 = 1 shl 4
        const val GAMEPAD_BTN_R1 = 1 shl 5
        const val GAMEPAD_BTN_L2 = 1 shl 6
        const val GAMEPAD_BTN_R2 = 1 shl 7
        const val GAMEPAD_BTN_SELECT = 1 shl 8
        const val GAMEPAD_BTN_START = 1 shl 9
        const val GAMEPAD_BTN_L3 = 1 shl 10
        const val GAMEPAD_BTN_R3 = 1 shl 11
        const val GAMEPAD_BTN_HOME = 1 shl 12

        const val GAMEPAD_HAT_UP = 0
        const val GAMEPAD_HAT_UP_RIGHT = 1
        const val GAMEPAD_HAT_RIGHT = 2
        const val GAMEPAD_HAT_DOWN_RIGHT = 3
        const val GAMEPAD_HAT_DOWN = 4
        const val GAMEPAD_HAT_DOWN_LEFT = 5
        const val GAMEPAD_HAT_LEFT = 6
        const val GAMEPAD_HAT_UP_LEFT = 7
        const val GAMEPAD_HAT_CENTER = 8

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
        // Report ID 4: 16-button Dual-Stick + Hat-Switch Gamepad (7 bytes)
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
            0xC0.toByte(),    // End Collection

            // --- Gamepad (Report ID 4) ---
            0x05, 0x01,       // Usage Page (Generic Desktop)
            0x09, 0x05,       // Usage (Game Pad)
            0xA1.toByte(), 0x01, // Collection (Application)
            0x85.toByte(), REPORT_ID_GAMEPAD.toByte(),
            0x05, 0x09,       //   Usage Page (Buttons)
            0x19, 0x01,       //   Usage Minimum (Button 1)
            0x29, 0x10,       //   Usage Maximum (Button 16)
            0x15, 0x00,       //   Logical Minimum (0)
            0x25, 0x01,       //   Logical Maximum (1)
            0x75, 0x01,       //   Report Size (1)
            0x95.toByte(), 0x10, // Report Count (16) -> 2 bytes
            0x81.toByte(), 0x02, // Input (Data, Variable, Absolute)
            0x05, 0x01,       //   Usage Page (Generic Desktop)
            0x09, 0x39,       //   Usage (Hat switch)
            0x15, 0x00,       //   Logical Minimum (0)
            0x25, 0x07,       //   Logical Maximum (7)
            0x35, 0x00,       //   Physical Minimum (0)
            0x46, 0x3B, 0x01, //   Physical Maximum (315)
            0x65, 0x14,       //   Unit (Degrees)
            0x75, 0x04,       //   Report Size (4)
            0x95.toByte(), 0x01, // Report Count (1)
            0x81.toByte(), 0x42, // Input (Data, Variable, Absolute, Null State)
            0x75, 0x04,       //   Report Size (4)
            0x95.toByte(), 0x01, // Report Count (1) -> 4-bit padding
            0x81.toByte(), 0x01, // Input (Constant)
            0x05, 0x01,       //   Usage Page (Generic Desktop)
            0x09, 0x30,       //   Usage (X - Left Stick X)
            0x09, 0x31,       //   Usage (Y - Left Stick Y)
            0x09, 0x32,       //   Usage (Z - Right Stick X)
            0x09, 0x35,       //   Usage (Rz - Right Stick Y)
            0x15, 0x81.toByte(), // Logical Minimum (-127)
            0x25, 0x7F,       //   Logical Maximum (127)
            0x75, 0x08,       //   Report Size (8)
            0x95.toByte(), 0x04, // Report Count (4) -> 4 bytes
            0x81.toByte(), 0x02, // Input (Data, Variable, Absolute)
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
