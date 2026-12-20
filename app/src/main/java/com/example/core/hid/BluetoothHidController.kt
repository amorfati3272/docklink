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
import android.util.Log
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
    val activeProfile: HidControllerProfile = HidControllerProfile.WINDOWS_DINPUT,
    val buttonBoxCount: Int = 32,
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
    @Volatile private var activeGamepadL2: Int = 0
    @Volatile private var activeGamepadR2: Int = 0

    private val mouseLock = Any()
    private val mouseReportBuffer = ByteArray(4)
    private val pendingButtonStates = ArrayDeque<Int>()
    private var lastSentButtons: Int = 0
    private var pendingMouseDx: Int = 0
    private var pendingMouseDy: Int = 0
    private var pendingMouseWheel: Int = 0
    private var mouseFlushScheduled: Boolean = false
    private val mouseSendExecutor = Executors.newSingleThreadExecutor()

    private val gamepadLock = Any()
    @Volatile private var lastGamepadSendMs: Long = 0L
    private var pendingGamepadFlushJob: Job? = null
    private var lastSentGamepadButtons: Int = 0
    private var lastSentGamepadHat: Int = GAMEPAD_HAT_CENTER
    private var lastSentGamepadLx: Int = 0
    private var lastSentGamepadLy: Int = 0
    private var lastSentGamepadRx: Int = 0
    private var lastSentGamepadRy: Int = 0
    private var lastSentGamepadL2: Int = 0
    private var lastSentGamepadR2: Int = 0

    @Volatile private var activeControllerProfile: HidControllerProfile = HidControllerProfile.WINDOWS_DINPUT
    @Volatile private var activeButtonBoxCount: Int = 32
    @Volatile private var pendingReconnectAddressAfterProfileSwitch: String? = null
    @Volatile private var activeAdvExtraButtons: Int = 0
    @Volatile private var activeAdvSlider: Int = 0
    @Volatile private var activeAdvDial: Int = 0
    @Volatile private var lastCustomReportSendMs: Long = 0L
    @Volatile var onHostRumble: ((strongMotor: Int, weakMotor: Int) -> Unit)? = null

    @Volatile private var isMonitoringBluetooth: Boolean = false
    @Volatile private var wasRegisteredBeforeBtOff: Boolean = false
    @Volatile private var onBluetoothTurnedOnCallback: (() -> Unit)? = null
    @Volatile private var currentProtocol: Byte = BluetoothHidDevice.PROTOCOL_REPORT_MODE
    @Volatile private var lastSendErrorMs: Long = 0L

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
                                activeGamepadL2 = 0
                                activeGamepadR2 = 0
                                lastSentGamepadButtons = 0
                                lastSentGamepadHat = GAMEPAD_HAT_CENTER
                                lastSentGamepadLx = 0
                                lastSentGamepadLy = 0
                                lastSentGamepadRx = 0
                                lastSentGamepadRy = 0
                                lastSentGamepadL2 = 0
                                lastSentGamepadR2 = 0
                            }
                            hidDevice = null
                            connectedDevice = null
                            resetMouseState()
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
        syncConnectedDeviceFromProxy(hidDevice)
    }

    @SuppressLint("MissingPermission")
    private fun syncConnectedDeviceFromProxy(proxy: BluetoothHidDevice?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || proxy == null || !hasConnectPermission()) return
        if (connectedDevice != null) return
        val existing = runCatching {
            proxy.getDevicesMatchingConnectionStates(intArrayOf(BluetoothProfile.STATE_CONNECTED))
        }.getOrDefault(emptyList()).firstOrNull() ?: return
        connectedDevice = existing
        val name = existing.name?.takeIf { it.isNotBlank() } ?: existing.address
        Log.i(TAG, "Adopted already-connected HID host: $name (${existing.address})")
        _state.update {
            it.copy(
                connectedHostName = name,
                connectedHostAddress = existing.address,
                statusDetail = "HID Connected to $name"
            )
        }
    }

    private fun noteSendResult(ok: Boolean, reportLabel: String, err: Throwable? = null) {
        if (ok) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastSendErrorMs < 2_000L) return
        lastSendErrorMs = now
        val detail = err?.message ?: "host declined $reportLabel report"
        Log.w(TAG, "BT HID sendReport($reportLabel) failed: $detail")
        _state.update {
            it.copy(statusDetail = "HID send failed ($reportLabel) — unpair & re-pair host if no cursor")
        }
    }

    @SuppressLint("MissingPermission")
    fun setControllerProfile(
        profile: HidControllerProfile,
        buttonBoxCount: Int = activeButtonBoxCount
    ) {
        val cleanCount = HidControllerProfile.sanitizeButtonBoxCount(buttonBoxCount)
        val changed = profile != activeControllerProfile ||
            (profile == HidControllerProfile.BUTTON_BOX && cleanCount != activeButtonBoxCount)
        activeControllerProfile = profile
        activeButtonBoxCount = cleanCount
        _state.update {
            it.copy(
                activeProfile = profile,
                buttonBoxCount = cleanCount
            )
        }
        if (!changed) return

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return
        val proxy = hidDevice ?: return
        if (!_state.value.isRegistered) return

        val reconnectAddr = connectedDevice?.address
        pendingReconnectAddressAfterProfileSwitch = reconnectAddr
        resetGamepad()
        _state.update {
            it.copy(
                statusDetail = "Switching BT HID profile to ${profile.title}..."
            )
        }
        scope.launch {
            runCatching {
                connectedDevice?.let { dev -> proxy.disconnect(dev) }
                proxy.unregisterApp()
            }
            delay(180L)
            registerActiveDescriptorOnProxy(proxy)
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerActiveDescriptorOnProxy(hid: BluetoothHidDevice) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return
        val profile = activeControllerProfile
        val count = activeButtonBoxCount
        val descriptor = HidProfileDescriptors.buildCompositeDescriptor(profile, count)
        val sdp = BluetoothHidDeviceAppSdpSettings(
            profile.sdpName,
            "Wireless Mouse, Keyboard, Media & ${profile.title}",
            "DockLink",
            HidProfileDescriptors.sdpSubclassFor(profile),
            descriptor
        )
        val registered = runCatching {
            hid.registerApp(sdp, null, null, callbackExecutor, hidCallback)
        }.onFailure { err ->
            Log.w(TAG, "registerApp(${profile.id}) threw: ${err.message}", err)
        }.getOrDefault(false)
        Log.i(TAG, "BluetoothHidDevice.registerApp(${profile.id}, btns=$count) -> $registered")
        if (!registered) {
            _state.update { it.copy(isRegistered = false, statusDetail = "Failed to register HID SDP app.") }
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
            syncConnectedDeviceFromProxy(hidDevice)
            return Result.success(Unit)
        }

        _state.update { it.copy(statusDetail = "Registering Bluetooth HID (${activeControllerProfile.title})...") }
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
        resetMouseState()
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
        resetMouseState()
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

    private fun resetMouseState() {
        synchronized(mouseLock) {
            pendingMouseDx = 0
            pendingMouseDy = 0
            pendingMouseWheel = 0
            pendingButtonStates.clear()
            activeMouseButtons = 0
            lastSentButtons = 0
            mouseFlushScheduled = false
        }
    }

    @SuppressLint("MissingPermission")
    fun sendMouseReport(dx: Int, dy: Int, wheel: Int = 0, buttonsMask: Int = activeMouseButtons): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return false
        if (hidDevice == null || connectedDevice == null) return false

        val shouldSchedule: Boolean
        synchronized(mouseLock) {
            val nextButtons = buttonsMask and 0x07
            val buttonChanged = nextButtons != activeMouseButtons
            activeMouseButtons = nextButtons
            if (buttonChanged) {
                // Preserve exact button transitions in FIFO order so rapid press+release taps are never collapsed.
                if (pendingButtonStates.size >= 16) {
                    pendingButtonStates.removeFirst()
                }
                pendingButtonStates.addLast(nextButtons)
            }
            if (dx != 0) pendingMouseDx = (pendingMouseDx + dx).coerceIn(-512, 512)
            if (dy != 0) pendingMouseDy = (pendingMouseDy + dy).coerceIn(-512, 512)
            if (wheel != 0) pendingMouseWheel = (pendingMouseWheel + wheel).coerceIn(-127, 127)
            if (!mouseFlushScheduled) {
                mouseFlushScheduled = true
                shouldSchedule = true
            } else {
                shouldSchedule = false
            }
        }
        if (shouldSchedule) {
            mouseSendExecutor.execute(::flushPendingMouseReports)
        }
        return true
    }

    @SuppressLint("MissingPermission")
    private fun flushPendingMouseReports() {
        while (true) {
            val proxy = hidDevice
            val dev = connectedDevice
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || proxy == null || dev == null || !hasConnectPermission()) {
                synchronized(mouseLock) {
                    pendingMouseDx = 0
                    pendingMouseDy = 0
                    pendingMouseWheel = 0
                    pendingButtonStates.clear()
                    lastSentButtons = activeMouseButtons
                    mouseFlushScheduled = false
                }
                return
            }

            val buttons: Int
            val stepDx: Int
            val stepDy: Int
            val stepWheel: Int
            val morePending: Boolean
            synchronized(mouseLock) {
                buttons = if (pendingButtonStates.isNotEmpty()) {
                    pendingButtonStates.removeFirst().also { lastSentButtons = it }
                } else {
                    lastSentButtons
                }
                stepDx = pendingMouseDx.coerceIn(-127, 127)
                stepDy = pendingMouseDy.coerceIn(-127, 127)
                stepWheel = pendingMouseWheel.coerceIn(-127, 127)
                pendingMouseDx -= stepDx
                pendingMouseDy -= stepDy
                pendingMouseWheel -= stepWheel
                mouseReportBuffer[0] = buttons.toByte()
                mouseReportBuffer[1] = stepDx.toByte()
                mouseReportBuffer[2] = stepDy.toByte()
                mouseReportBuffer[3] = stepWheel.toByte()
                morePending = pendingButtonStates.isNotEmpty() || pendingMouseDx != 0 || pendingMouseDy != 0 || pendingMouseWheel != 0
                if (!morePending) {
                    mouseFlushScheduled = false
                }
            }
            val result = runCatching { proxy.sendReport(dev, REPORT_ID_MOUSE, mouseReportBuffer) }
            val ok = result.getOrDefault(false)
            noteSendResult(ok, "mouse", result.exceptionOrNull())
            if (!morePending || !ok) {
                if (!ok) {
                    synchronized(mouseLock) {
                        pendingMouseDx = 0
                        pendingMouseDy = 0
                        pendingMouseWheel = 0
                        pendingButtonStates.clear()
                        lastSentButtons = activeMouseButtons
                        mouseFlushScheduled = false
                    }
                }
                return
            }
        }
    }

    fun setMouseButton(buttonBit: Int, pressed: Boolean) {
        val next = synchronized(mouseLock) {
            if (pressed) activeMouseButtons or buttonBit else activeMouseButtons and buttonBit.inv()
        }
        sendMouseReport(0, 0, 0, next)
    }

    fun sendMouseClick(buttonBit: Int) {
        scope.launch {
            setMouseButton(buttonBit, true)
            delay(45L)
            setMouseButton(buttonBit, false)
        }
    }

    @SuppressLint("MissingPermission")
    fun sendKeyboardReport(modifiers: Byte, keyUsage: Byte): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return false
        val proxy = hidDevice ?: return false
        val dev = connectedDevice ?: return false
        val report = byteArrayOf(modifiers, 0, keyUsage, 0, 0, 0, 0, 0)
        val result = runCatching { proxy.sendReport(dev, REPORT_ID_KEYBOARD, report) }
        val ok = result.getOrDefault(false)
        noteSendResult(ok, "keyboard", result.exceptionOrNull())
        return ok
    }

    fun sendKeyTap(keyUsage: Byte, modifiers: Byte = 0) {
        scope.launch {
            sendKeyboardReport(modifiers, keyUsage)
            delay(20L)
            sendKeyboardReport(0, 0)
        }
    }

    fun sendZoomWheel(wheelSteps: Int) {
        if (wheelSteps == 0 || !isConnected()) return
        scope.launch {
            sendKeyboardReport(MOD_CTRL, 0)
            delay(8L)
            sendMouseReport(0, 0, wheelSteps.coerceIn(-4, 4))
            delay(16L)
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
            val r1 = runCatching { proxy.sendReport(dev, REPORT_ID_CONSUMER, press) }
            noteSendResult(r1.getOrDefault(false), "media", r1.exceptionOrNull())
            delay(28L)
            val r2 = runCatching { proxy.sendReport(dev, REPORT_ID_CONSUMER, release) }
            noteSendResult(r2.getOrDefault(false), "media-release", r2.exceptionOrNull())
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
        rightY: Int = activeGamepadRy,
        leftTrigger: Int = activeGamepadL2,
        rightTrigger: Int = activeGamepadR2
    ): Boolean {
        val nextButtons = buttonsMask and 0xFFFF
        val nextHat = hat and 0x0F
        val nextLx = leftX.coerceIn(-127, 127)
        val nextLy = leftY.coerceIn(-127, 127)
        val nextRx = rightX.coerceIn(-127, 127)
        val nextRy = rightY.coerceIn(-127, 127)
        val nextL2 = leftTrigger.coerceIn(0, 255)
        val nextR2 = rightTrigger.coerceIn(0, 255)

        synchronized(gamepadLock) {
            activeGamepadButtons = nextButtons
            activeGamepadHat = nextHat
            activeGamepadLx = nextLx
            activeGamepadLy = nextLy
            activeGamepadRx = nextRx
            activeGamepadRy = nextRy
            activeGamepadL2 = nextL2
            activeGamepadR2 = nextR2

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return false
            if (hidDevice == null || connectedDevice == null) return false

            val unchangedFromSent = pendingGamepadFlushJob == null &&
                nextButtons == lastSentGamepadButtons &&
                nextHat == lastSentGamepadHat &&
                nextLx == lastSentGamepadLx &&
                nextLy == lastSentGamepadLy &&
                nextRx == lastSentGamepadRx &&
                nextRy == lastSentGamepadRy &&
                nextL2 == lastSentGamepadL2 &&
                nextR2 == lastSentGamepadR2
            if (unchangedFromSent) return true

            val isPriorityEvent = (nextButtons != lastSentGamepadButtons) ||
                (nextHat != lastSentGamepadHat) ||
                (nextLx == 0 && nextLy == 0 && nextRx == 0 && nextRy == 0 && nextL2 == 0 && nextR2 == 0)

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

        val report: ByteArray = when (activeControllerProfile) {
            HidControllerProfile.ANDROID_GAMEPAD -> {
                val mappedButtons = HidProfileDescriptors.remapButtonsForAndroidGamepad(activeGamepadButtons)
                byteArrayOf(
                    (mappedButtons and 0xFF).toByte(),
                    ((mappedButtons ushr 8) and 0xFF).toByte(),
                    (activeGamepadHat and 0x0F).toByte(),
                    activeGamepadLx.toByte(),
                    activeGamepadLy.toByte(),
                    activeGamepadRx.toByte(),
                    activeGamepadRy.toByte(),
                    (activeGamepadL2 and 0xFF).toByte(),
                    (activeGamepadR2 and 0xFF).toByte()
                )
            }
            HidControllerProfile.ADVANCED_GAMEPAD -> {
                val mask24 = (activeGamepadButtons and 0xFFFF) or ((activeAdvExtraButtons and 0xFF) shl 16)
                buildAdvancedGamepadBytes(
                    buttonsMask24 = mask24,
                    hat = activeGamepadHat,
                    lx16 = scale8SignedTo16(activeGamepadLx),
                    ly16 = scale8SignedTo16(activeGamepadLy),
                    rx16 = scale8SignedTo16(activeGamepadRx),
                    ry16 = scale8SignedTo16(activeGamepadRy),
                    lt16 = scale8UnsignedTo16(activeGamepadL2),
                    rt16 = scale8UnsignedTo16(activeGamepadR2),
                    slider16 = activeAdvSlider,
                    dial16 = activeAdvDial
                )
            }
            HidControllerProfile.WINDOWS_DINPUT -> byteArrayOf(
                (activeGamepadButtons and 0xFF).toByte(),
                ((activeGamepadButtons ushr 8) and 0xFF).toByte(),
                (activeGamepadHat and 0x0F).toByte(),
                activeGamepadLx.toByte(),
                activeGamepadLy.toByte(),
                activeGamepadRx.toByte(),
                activeGamepadRy.toByte(),
                (activeGamepadL2 and 0xFF).toByte(),
                (activeGamepadR2 and 0xFF).toByte()
            )
            else -> return false
        }
        val result = runCatching { proxy.sendReport(dev, REPORT_ID_GAMEPAD, report) }
        val sent = result.getOrDefault(false)
        noteSendResult(sent, "gamepad", result.exceptionOrNull())
        if (sent) {
            lastGamepadSendMs = SystemClock.elapsedRealtime()
            lastSentGamepadButtons = activeGamepadButtons
            lastSentGamepadHat = activeGamepadHat
            lastSentGamepadLx = activeGamepadLx
            lastSentGamepadLy = activeGamepadLy
            lastSentGamepadRx = activeGamepadRx
            lastSentGamepadRy = activeGamepadRy
            lastSentGamepadL2 = activeGamepadL2
            lastSentGamepadR2 = activeGamepadR2
        }
        return sent
    }

    fun updateAdvancedExtras(extraButtons8: Int, slider16: Int, dial16: Int): Boolean {
        synchronized(gamepadLock) {
            activeAdvExtraButtons = extraButtons8 and 0xFF
            activeAdvSlider = slider16.coerceIn(0, 65535)
            activeAdvDial = dial16.coerceIn(0, 65535)
            if (activeControllerProfile != HidControllerProfile.ADVANCED_GAMEPAD) return false
            return flushGamepadReportLocked()
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendSpecialistReport(report: ByteArray, label: String, priority: Boolean = false): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return false
        val proxy = hidDevice ?: return false
        val dev = connectedDevice ?: return false
        val now = SystemClock.elapsedRealtime()
        if (!priority && now - lastCustomReportSendMs < GAMEPAD_REPORT_MIN_INTERVAL_MS) {
            return true
        }
        val result = runCatching { proxy.sendReport(dev, REPORT_ID_GAMEPAD, report) }
        val ok = result.getOrDefault(false)
        noteSendResult(ok, label, result.exceptionOrNull())
        if (ok) {
            lastCustomReportSendMs = now
        }
        return ok
    }

    fun sendRacingWheelReport(
        buttonsMask: Int,
        hat: Int,
        steering: Int,
        accelerator: Int,
        brake: Int,
        clutch: Int,
        priority: Boolean = false
    ): Boolean {
        if (activeControllerProfile != HidControllerProfile.RACING_WHEEL) return false
        val report = ByteArray(11)
        report[0] = (buttonsMask and 0xFF).toByte()
        report[1] = ((buttonsMask ushr 8) and 0xFF).toByte()
        report[2] = (hat and 0x0F).toByte()
        putLe16(report, 3, steering.coerceIn(-32767, 32767))
        putLe16(report, 5, accelerator.coerceIn(0, 65535))
        putLe16(report, 7, brake.coerceIn(0, 65535))
        putLe16(report, 9, clutch.coerceIn(0, 65535))
        return sendSpecialistReport(report, "wheel", priority)
    }

    fun sendFlightStickReport(
        buttonsMask: Int,
        hat: Int,
        roll: Int,
        pitch: Int,
        yaw: Int,
        throttle: Int,
        priority: Boolean = false
    ): Boolean {
        if (activeControllerProfile != HidControllerProfile.FLIGHT_STICK) return false
        val report = ByteArray(11)
        report[0] = (buttonsMask and 0xFF).toByte()
        report[1] = ((buttonsMask ushr 8) and 0xFF).toByte()
        report[2] = (hat and 0x0F).toByte()
        putLe16(report, 3, roll.coerceIn(-32767, 32767))
        putLe16(report, 5, pitch.coerceIn(-32767, 32767))
        putLe16(report, 7, yaw.coerceIn(-32767, 32767))
        putLe16(report, 9, throttle.coerceIn(0, 65535))
        return sendSpecialistReport(report, "flight", priority)
    }

    fun sendMotionControllerReport(
        buttonsMask: Int,
        hat: Int,
        accelX: Int,
        accelY: Int,
        accelZ: Int,
        gyroPitch: Int,
        gyroYaw: Int,
        gyroRoll: Int,
        priority: Boolean = false
    ): Boolean {
        if (activeControllerProfile != HidControllerProfile.MOTION_CONTROLLER) return false
        val report = ByteArray(15)
        report[0] = (buttonsMask and 0xFF).toByte()
        report[1] = ((buttonsMask ushr 8) and 0xFF).toByte()
        report[2] = (hat and 0x0F).toByte()
        putLe16(report, 3, accelX.coerceIn(-32767, 32767))
        putLe16(report, 5, accelY.coerceIn(-32767, 32767))
        putLe16(report, 7, accelZ.coerceIn(-32767, 32767))
        putLe16(report, 9, gyroPitch.coerceIn(-32767, 32767))
        putLe16(report, 11, gyroYaw.coerceIn(-32767, 32767))
        putLe16(report, 13, gyroRoll.coerceIn(-32767, 32767))
        return sendSpecialistReport(report, "motion", priority)
    }

    fun sendButtonBoxReport(pressedButtonIndices: Set<Int>): Boolean {
        if (activeControllerProfile != HidControllerProfile.BUTTON_BOX) return false
        val count = HidControllerProfile.sanitizeButtonBoxCount(activeButtonBoxCount)
        val report = ByteArray(count / 8)
        for (btn1Based in pressedButtonIndices) {
            if (btn1Based in 1..count) {
                val zeroBased = btn1Based - 1
                val byteIdx = zeroBased / 8
                val bitIdx = zeroBased % 8
                report[byteIdx] = (report[byteIdx].toInt() or (1 shl bitIdx)).toByte()
            }
        }
        return sendSpecialistReport(report, "buttonbox", priority = true)
    }

    private fun buildAdvancedGamepadBytes(
        buttonsMask24: Int,
        hat: Int,
        lx16: Int,
        ly16: Int,
        rx16: Int,
        ry16: Int,
        lt16: Int,
        rt16: Int,
        slider16: Int,
        dial16: Int
    ): ByteArray {
        val report = ByteArray(20)
        report[0] = (buttonsMask24 and 0xFF).toByte()
        report[1] = ((buttonsMask24 ushr 8) and 0xFF).toByte()
        report[2] = ((buttonsMask24 ushr 16) and 0xFF).toByte()
        report[3] = (hat and 0x0F).toByte()
        putLe16(report, 4, lx16.coerceIn(-32767, 32767))
        putLe16(report, 6, ly16.coerceIn(-32767, 32767))
        putLe16(report, 8, rx16.coerceIn(-32767, 32767))
        putLe16(report, 10, ry16.coerceIn(-32767, 32767))
        putLe16(report, 12, lt16.coerceIn(0, 65535))
        putLe16(report, 14, rt16.coerceIn(0, 65535))
        putLe16(report, 16, slider16.coerceIn(0, 65535))
        putLe16(report, 18, dial16.coerceIn(0, 65535))
        return report
    }

    private fun putLe16(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }

    private fun scale8SignedTo16(v: Int): Int =
        ((v.coerceIn(-127, 127) / 127f) * 32767f).toInt().coerceIn(-32767, 32767)

    private fun scale8UnsignedTo16(v: Int): Int =
        ((v.coerceIn(0, 255) / 255f) * 65535f).toInt().coerceIn(0, 65535)

    @SuppressLint("MissingPermission")
    fun resetGamepad() {
        synchronized(gamepadLock) {
            pendingGamepadFlushJob?.cancel()
            pendingGamepadFlushJob = null
            activeAdvExtraButtons = 0
            activeAdvSlider = 0
            activeAdvDial = 0
        }
        when (activeControllerProfile) {
            HidControllerProfile.WINDOWS_DINPUT,
            HidControllerProfile.ANDROID_GAMEPAD,
            HidControllerProfile.ADVANCED_GAMEPAD -> {
                sendGamepadReport(0, GAMEPAD_HAT_CENTER, 0, 0, 0, 0, 0, 0)
            }
            else -> {
                val neutral = HidProfileDescriptors.defaultNeutralReport(activeControllerProfile, activeButtonBoxCount)
                sendSpecialistReport(neutral, "reset", priority = true)
            }
        }
    }

    /**
     * Releases all held mouse buttons, keyboard modifiers/keys, and gamepad controls.
     * Prevents stuck inputs when backgrounding the app, switching panes, or disconnecting HID.
     */
    fun releaseAllInputs() {
        val shouldSchedule: Boolean
        synchronized(mouseLock) {
            pendingMouseDx = 0
            pendingMouseDy = 0
            pendingMouseWheel = 0
            pendingButtonStates.clear()
            pendingButtonStates.addLast(0)
            activeMouseButtons = 0
            shouldSchedule = if (!mouseFlushScheduled &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                hasConnectPermission() &&
                hidDevice != null &&
                connectedDevice != null
            ) {
                mouseFlushScheduled = true
                true
            } else {
                false
            }
        }
        if (shouldSchedule) {
            mouseSendExecutor.execute(::flushPendingMouseReports)
        }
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
            registerActiveDescriptorOnProxy(hid)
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
            Log.i(TAG, "onAppStatusChanged registered=$registered plugged=${pluggedDevice?.address}")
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
            if (registered) {
                refreshBondedHosts()
                syncConnectedDeviceFromProxy(hidDevice)
                val pendingReconnect = pendingReconnectAddressAfterProfileSwitch
                if (!pendingReconnect.isNullOrBlank()) {
                    pendingReconnectAddressAfterProfileSwitch = null
                    scope.launch {
                        delay(200L)
                        connectHost(pendingReconnect)
                    }
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            Log.i(TAG, "onConnectionStateChanged device=${device?.address} state=$state")
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedDevice = device
                    currentProtocol = BluetoothHidDevice.PROTOCOL_REPORT_MODE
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
                        resetMouseState()
                        currentProtocol = BluetoothHidDevice.PROTOCOL_REPORT_MODE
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

        @SuppressLint("MissingPermission")
        override fun onGetReport(device: BluetoothDevice?, type: Byte, id: Byte, bufferSize: Int) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || device == null || !hasConnectPermission()) return
            val payload = when (id.toInt()) {
                REPORT_ID_MOUSE -> ByteArray(4)
                REPORT_ID_KEYBOARD -> ByteArray(8)
                REPORT_ID_CONSUMER -> ByteArray(2)
                REPORT_ID_GAMEPAD -> HidProfileDescriptors.defaultNeutralReport(
                    activeControllerProfile,
                    activeButtonBoxCount
                )
                else -> null
            }
            if (payload != null) {
                runCatching { hidDevice?.replyReport(device, type, id, payload) }
            } else {
                runCatching { hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID) }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onSetReport(device: BluetoothDevice?, type: Byte, id: Byte, data: ByteArray?) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || device == null || !hasConnectPermission()) return
            if (id.toInt() == REPORT_ID_GAMEPAD && data != null && data.isNotEmpty()) {
                val strong = data[0].toInt() and 0xFF
                val weak = if (data.size >= 2) data[1].toInt() and 0xFF else strong
                onHostRumble?.invoke(strong, weak)
            }
            // Acknowledge keyboard LED / rumble host output reports so the host never stalls enumeration
            runCatching { hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS) }
        }

        @SuppressLint("MissingPermission")
        override fun onSetProtocol(device: BluetoothDevice?, protocol: Byte) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || device == null || !hasConnectPermission()) return
            currentProtocol = protocol
            Log.i(TAG, "onSetProtocol device=${device.address} protocol=$protocol")
            runCatching { hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS) }
        }

        override fun onInterruptData(device: BluetoothDevice?, reportId: Byte, data: ByteArray?) {
            if (reportId.toInt() == REPORT_ID_GAMEPAD && data != null && data.isNotEmpty()) {
                val strong = data[0].toInt() and 0xFF
                val weak = if (data.size >= 2) data[1].toInt() and 0xFF else strong
                onHostRumble?.invoke(strong, weak)
            }
        }

        @SuppressLint("MissingPermission")
        override fun onVirtualCableUnplug(device: BluetoothDevice?) {
            Log.i(TAG, "onVirtualCableUnplug device=${device?.address}")
            if (connectedDevice?.address == device?.address) {
                connectedDevice = null
                resetMouseState()
            }
            _state.update {
                it.copy(
                    connectedHostName = null,
                    connectedHostAddress = null,
                    statusDetail = "HID unplugged by host"
                )
            }
        }
    }

    companion object {
        private const val TAG = "DockLinkHID"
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
            // Standard 1-byte LED Output report (5 LED bits + 3-bit padding)
            0x95.toByte(), 0x05, // Report Count (5)
            0x75, 0x01,       //   Report Size (1)
            0x05, 0x08,       //   Usage Page (LEDs)
            0x19, 0x01,       //   Usage Minimum (Num Lock)
            0x29, 0x05,       //   Usage Maximum (Kana)
            0x91.toByte(), 0x02, // Output (Data, Variable, Absolute)
            0x95.toByte(), 0x01, // Report Count (1)
            0x75, 0x03,       //   Report Size (3)
            0x91.toByte(), 0x01, // Output (Constant — padding)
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
            // Reset global Physical Min/Max and Unit so analog sticks aren't tagged as 0..315 Degrees
            0x35, 0x00,       //   Physical Minimum (0)
            0x45, 0x00,       //   Physical Maximum (0)
            0x65, 0x00,       //   Unit (None)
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
            // Use Generic Desktop Rx (Left Trigger) & Ry (Right Trigger) instead of
            // Simulation Controls Brake/Accelerator so Windows DirectInput, Steam Input,
            // Linux evdev, and Android natively read true 0..255 analog trigger axes.
            0x05, 0x01,       //   Usage Page (Generic Desktop)
            0x09, 0x33,       //   Usage (Rx - Left Trigger L2/LT/ZL)
            0x09, 0x34,       //   Usage (Ry - Right Trigger R2/RT/ZR)
            0x15, 0x00,       //   Logical Minimum (0)
            0x26, 0xFF.toByte(), 0x00, // Logical Maximum (255)
            0x35, 0x00,       //   Physical Minimum (0)
            0x46, 0xFF.toByte(), 0x00, // Physical Maximum (255)
            0x75, 0x08,       //   Report Size (8)
            0x95.toByte(), 0x02, // Report Count (2) -> 2 bytes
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
    const val KEY_F5: Byte = 0x3E
    const val KEY_F11: Byte = 0x44
    const val KEY_B: Byte = 0x05
    const val KEY_D: Byte = 0x07
    const val KEY_L: Byte = 0x0F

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
