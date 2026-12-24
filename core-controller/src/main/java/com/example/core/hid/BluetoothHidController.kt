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
import androidx.annotation.RequiresApi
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
    val padOnly: Boolean = false,
    val reportHz: Int = 0,
    val failedReports: Long = 0,
    val tuning: PadTuning = PadTuning(),
    val isSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P,
    val isBluetoothEnabled: Boolean = false,
    val hasPermission: Boolean = false,
    val isRegistered: Boolean = false,
    val connectedHostName: String? = null,
    val connectedHostAddress: String? = null,
    val bondedHosts: List<BondedBtHost> = emptyList(),
    val discoveredHosts: List<BondedBtHost> = emptyList(),
    val isScanning: Boolean = false,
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

    @Volatile private var api28Bridge: Any? = null
    @Volatile private var connectedDevice: BluetoothDevice? = null
    @Volatile private var activeMouseButtons: Int = 0
    @Volatile private var activeGamepadButtons: Int = 0
    @Volatile private var activeGamepadHat: Int = GAMEPAD_HAT_CENTER
    @Volatile private var activeGamepadLx16: Int = 0
    @Volatile private var activeGamepadLy16: Int = 0
    @Volatile private var activeGamepadRx16: Int = 0
    @Volatile private var activeGamepadRy16: Int = 0
    @Volatile private var activeGamepadL2_16: Int = 0
    @Volatile private var activeGamepadR2_16: Int = 0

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
    @Volatile private var gamepadReportIntervalMs: Long = DEFAULT_GAMEPAD_REPORT_INTERVAL_MS
    @Volatile private var lastGamepadSendMs: Long = 0L
    private var pendingGamepadFlushJob: Job? = null
    private var lastSentGamepadButtons: Int = 0
    private var lastSentGamepadHat: Int = GAMEPAD_HAT_CENTER
    private var lastSentGamepadLx16: Int = 0
    private var lastSentGamepadLy16: Int = 0
    private var lastSentGamepadRx16: Int = 0
    private var lastSentGamepadRy16: Int = 0
    private var lastSentGamepadL2_16: Int = 0
    private var lastSentGamepadR2_16: Int = 0
    private var lastSentAdvExtraButtons: Int = 0
    private var lastSentAdvSlider: Int = 0
    private var lastSentAdvDial: Int = 0

    private var pendingSpecialistReport: ByteArray? = null
    private var pendingSpecialistLabel: String = ""
    private var pendingSpecialistFlushJob: Job? = null

    private val reportStateLock = Any()
    private var lastMouseReport: ByteArray = ByteArray(4)
    private var lastKeyboardReport: ByteArray = ByteArray(8)
    private var lastConsumerReport: ByteArray = ByteArray(2)
    private var lastGamepadReport: ByteArray =
        HidProfileDescriptors.defaultNeutralReport(HidControllerProfile.WINDOWS_DINPUT, 32)

    @Volatile private var activeControllerProfile: HidControllerProfile = HidControllerProfile.WINDOWS_DINPUT
    @Volatile private var activeButtonBoxCount: Int = 32
    @Volatile private var pendingReconnectAddressAfterProfileSwitch: String? = null
    @Volatile private var activeAdvExtraButtons: Int = 0
    @Volatile private var activeAdvSlider: Int = 0
    @Volatile private var activeAdvDial: Int = 0
    @Volatile private var lastCustomReportSendMs: Long = 0L
    @Volatile var onHostRumble: ((strongMotor: Int, weakMotor: Int) -> Unit)? = null
    @Volatile var onForceFeedback: ((HidPidForceFeedbackEngine.ForceFeedbackCommand) -> Unit)? = null

    private val pidEngine = HidPidForceFeedbackEngine(scope).also { engine ->
        engine.onForceFeedbackChanged = { cmd ->
            onForceFeedback?.invoke(cmd)
        }
    }

    @Volatile private var isMonitoringBluetooth: Boolean = false
    @Volatile private var wasRegisteredBeforeBtOff: Boolean = false
    @Volatile private var onBluetoothTurnedOnCallback: (() -> Unit)? = null
    @Volatile private var currentProtocol: Byte = PROTOCOL_REPORT_MODE_VALUE
    @Volatile private var lastSendErrorMs: Long = 0L
    @Volatile private var userInitiatedDisconnect: Boolean = false
    private val hidPrefs = context.getSharedPreferences("docklink_hid_prefs", Context.MODE_PRIVATE)
    @Volatile private var switching = false
    @Volatile private var simplePad = hidPrefs.getBoolean("pad_only", false)
    private var specialistRetry: Job? = null
    private var metricsStart = 0L
    private var reports = 0
    private var retry: Job? = null
    private var retryCount = 0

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
                            clearAllInternalInputState()
                            pidEngine.reset()
                            clearBridgeProxy()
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
                BluetoothDevice.ACTION_FOUND -> {
                    if (!hasConnectPermission()) return
                    @Suppress("DEPRECATION")
                    val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    if (device != null && device.address != null) {
                        val name = runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: device.address
                        val addr = device.address
                        _state.update { cur ->
                            if (cur.bondedHosts.any { it.address == addr } || cur.discoveredHosts.any { it.address == addr }) {
                                cur
                            } else {
                                cur.copy(
                                    discoveredHosts = (cur.discoveredHosts + BondedBtHost(name = name, address = addr))
                                        .sortedBy { it.name.lowercase() }
                                )
                            }
                        }
                    }
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _state.update { it.copy(isScanning = false) }
                }
            }
        }
    }

    private val _state = MutableStateFlow(
        BluetoothHidState(
            padOnly = simplePad,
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
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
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

    fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun startDiscoveryScan(): Boolean {
        val adapter = bluetoothAdapter ?: return false
        if (!adapter.isEnabled || !hasScanPermission() || !hasConnectPermission()) return false
        runCatching { if (adapter.isDiscovering) adapter.cancelDiscovery() }
        _state.update { it.copy(discoveredHosts = emptyList(), isScanning = true, statusDetail = "Scanning nearby Bluetooth hosts…") }
        val started = runCatching { adapter.startDiscovery() }.getOrDefault(false)
        if (!started) {
            _state.update { it.copy(isScanning = false, statusDetail = "Could not start Bluetooth scan") }
        }
        return started
    }

    @SuppressLint("MissingPermission")
    fun stopDiscoveryScan() {
        val adapter = bluetoothAdapter ?: return
        if (hasScanPermission()) {
            runCatching { if (adapter.isDiscovering) adapter.cancelDiscovery() }
        }
        _state.update { it.copy(isScanning = false) }
    }

    @SuppressLint("MissingPermission")
    fun pairAndConnectHost(address: String): Boolean {
        val adapter = bluetoothAdapter ?: return false
        if (!hasConnectPermission()) return false
        stopDiscoveryScan()
        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull() ?: return false
        return if (device.bondState == BluetoothDevice.BOND_BONDED) {
            connectHost(address)
            true
        } else {
            _state.update { it.copy(statusDetail = "Pairing with ${device.name ?: address}…") }
            runCatching { device.createBond() }.getOrDefault(false)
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
        syncConnectedDeviceFromProxy()
    }

    @SuppressLint("MissingPermission")
    private fun syncConnectedDeviceFromProxy() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return
        bridgeOrNull()?.syncConnectedDevice()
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

    fun tune(t: PadTuning) {
        _state.update { it.copy(tuning = t) }
        val address = connectedDevice?.address ?: return
        hidPrefs.edit()
            .putString("tune.$address", listOf(t.dead, t.anti, t.curve, t.limit, t.trigger).joinToString(","))
            .apply()
    }

    fun setPadOnly(enabled: Boolean) {
        hidPrefs.edit().putBoolean("pad_only", enabled).apply()
        setControllerProfile(activeControllerProfile, activeButtonBoxCount, enabled)
    }

    fun setGamepadReportIntervalMs(intervalMs: Int) {
        gamepadReportIntervalMs = sanitizeReportIntervalMs(intervalMs).toLong()
    }

    @SuppressLint("MissingPermission")
    @Synchronized
    fun setControllerProfile(
        profile: HidControllerProfile,
        buttonBoxCount: Int = activeButtonBoxCount,
        padOnly: Boolean = simplePad
    ) {
        val cleanCount = HidControllerProfile.sanitizeButtonBoxCount(buttonBoxCount)
        val changed = padOnly != simplePad || profile != activeControllerProfile ||
            (profile == HidControllerProfile.BUTTON_BOX && cleanCount != activeButtonBoxCount)
        if (!changed) return
        // Neutral belongs to the OLD descriptor, including its report length.
        resetGamepad()
        simplePad = padOnly
        activeControllerProfile = profile
        activeButtonBoxCount = cleanCount
        synchronized(reportStateLock) {
            lastGamepadReport = HidProfileDescriptors.defaultNeutralReport(profile, cleanCount)
        }
        _state.update {
            it.copy(
                activeProfile = profile,
                padOnly = padOnly,
                buttonBoxCount = cleanCount
            )
        }

        pidEngine.reset()

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return
        val bridge = bridgeOrNull()
        if (bridge == null || !bridge.hasProxy() || !_state.value.isRegistered) return

        val reconnectAddr = connectedDevice?.address
        pendingReconnectAddressAfterProfileSwitch = reconnectAddr
        _state.update {
            it.copy(
                statusDetail = "Switching BT HID profile to ${profile.title}..."
            )
        }
        if (switching) return
        switching = true
        userInitiatedDisconnect = true
        scope.launch {
            if (!bridge.disconnectAndUnregisterForSwitch(connectedDevice)) {
                switching = false
                _state.update { it.copy(statusDetail = "HID unregister failed. Re-enable Bluetooth HID.") }
            }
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
        val bridge = getOrCreateBridge()
        if (bridge != null && bridge.hasProxy() && _state.value.isRegistered) {
            syncConnectedDeviceFromProxy()
            return Result.success(Unit)
        }

        _state.update { it.copy(statusDetail = "Registering Bluetooth HID (${activeControllerProfile.title})...") }
        val ok = bridge?.requestProfileProxy(adapter) == true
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
        val bridge = bridgeOrNull()
        if (bridge == null || !bridge.hasProxy() || !_state.value.isRegistered) {
            registerHidProfile()
            return
        }
        val target = adapter.bondedDevices?.firstOrNull { it.address == address }
        if (target == null) {
            _state.update { it.copy(statusDetail = "Host not paired in system Bluetooth settings.") }
            return
        }
        _state.update { it.copy(statusDetail = "Connecting HID to ${target.name ?: target.address}...") }
        bridge.connect(target).onFailure { err ->
            _state.update { it.copy(statusDetail = "HID connect failed: ${err.message}") }
        }
    }

    fun getLastConnectedHostAddress(): String? =
        hidPrefs.getString("last_host_address", null)?.takeIf { it.isNotBlank() }

    /**
     * Auto-reconnects to the last bonded Bluetooth HID host if HID is registered and idle.
     */
    @SuppressLint("MissingPermission")
    fun autoReconnectLastHostIfIdle(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return false
        if (connectedDevice != null) return false
        val bridge = bridgeOrNull()
        if (bridge == null || !bridge.hasProxy()) return false
        if (!_state.value.isRegistered) return false
        val lastAddr = getLastConnectedHostAddress() ?: return false
        val target = bluetoothAdapter?.bondedDevices?.firstOrNull { it.address == lastAddr } ?: return false
        _state.update { it.copy(statusDetail = "Auto-reconnecting to ${target.name ?: target.address}...") }
        return bridge.connect(target).isSuccess
    }

    @SuppressLint("MissingPermission")
    fun disconnectHost() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return
        val dev = connectedDevice ?: return
        userInitiatedDisconnect = true
        releaseAllInputs()
        pidEngine.reset()
        bridgeOrNull()?.disconnect(dev)
        connectedDevice = null
        clearAllInternalInputState()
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
        pidEngine.reset()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            bridgeOrNull()?.unregisterAndClose(bluetoothAdapter, hasConnectPermission())
        }
        clearBridgeProxy()
        connectedDevice = null
        clearAllInternalInputState()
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
        bridgeOrNull()?.hasProxy() == true && connectedDevice != null

    private fun clearAllInternalInputState() {
        specialistRetry?.cancel()
        specialistRetry = null
        retry?.cancel()
        retry = null
        retryCount = 0
        reports = 0
        metricsStart = 0L
        synchronized(gamepadLock) {
            pendingGamepadFlushJob?.cancel()
            pendingGamepadFlushJob = null
            pendingSpecialistFlushJob?.cancel()
            pendingSpecialistFlushJob = null
            pendingSpecialistReport = null
            activeGamepadButtons = 0
            activeGamepadHat = GAMEPAD_HAT_CENTER
            activeGamepadLx16 = 0
            activeGamepadLy16 = 0
            activeGamepadRx16 = 0
            activeGamepadRy16 = 0
            activeGamepadL2_16 = 0
            activeGamepadR2_16 = 0
            activeAdvExtraButtons = 0
            activeAdvSlider = 0
            activeAdvDial = 0
            lastSentGamepadButtons = 0
            lastSentGamepadHat = GAMEPAD_HAT_CENTER
            lastSentGamepadLx16 = 0
            lastSentGamepadLy16 = 0
            lastSentGamepadRx16 = 0
            lastSentGamepadRy16 = 0
            lastSentGamepadL2_16 = 0
            lastSentGamepadR2_16 = 0
            lastSentAdvExtraButtons = 0
            lastSentAdvSlider = 0
            lastSentAdvDial = 0
        }
        synchronized(reportStateLock) {
            lastMouseReport = ByteArray(4)
            lastKeyboardReport = ByteArray(8)
            lastConsumerReport = ByteArray(2)
            lastGamepadReport = HidProfileDescriptors.defaultNeutralReport(
                activeControllerProfile,
                activeButtonBoxCount
            )
        }
    }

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
        synchronized(reportStateLock) {
            lastMouseReport = ByteArray(4)
        }
    }

    @SuppressLint("MissingPermission")
    fun sendMouseReport(dx: Int, dy: Int, wheel: Int = 0, buttonsMask: Int = activeMouseButtons): Boolean {
        if (simplePad) return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return false
        if (bridgeOrNull()?.hasProxy() != true || connectedDevice == null) return false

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
            val bridge = bridgeOrNull()
            val dev = connectedDevice
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || bridge == null || !bridge.hasProxy() || dev == null || !hasConnectPermission()) {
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
                synchronized(reportStateLock) {
                    // For relative mice, GET_REPORT reflects live held buttons with zero delta
                    lastMouseReport[0] = buttons.toByte()
                    lastMouseReport[1] = 0
                    lastMouseReport[2] = 0
                    lastMouseReport[3] = 0
                }
                morePending = pendingButtonStates.isNotEmpty() || pendingMouseDx != 0 || pendingMouseDy != 0 || pendingMouseWheel != 0
                if (!morePending) {
                    mouseFlushScheduled = false
                }
            }
            val result = bridge.sendReport(dev, REPORT_ID_MOUSE, mouseReportBuffer)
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
        if (simplePad) return false
        val report = byteArrayOf(modifiers, 0, keyUsage, 0, 0, 0, 0, 0)
        synchronized(reportStateLock) {
            lastKeyboardReport = report.copyOf()
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return false
        val bridge = bridgeOrNull() ?: return false
        if (!bridge.hasProxy()) return false
        val dev = connectedDevice ?: return false
        val result = bridge.sendReport(dev, REPORT_ID_KEYBOARD, report)
        val ok = result.getOrDefault(false)
        noteSendResult(ok, "keyboard", result.exceptionOrNull())
        return ok
    }

    fun sendKeyTap(keyUsage: Byte, modifiers: Byte = 0) {
        scope.launch {
            sendKeyTapSuspending(keyUsage, modifiers)
        }
    }

    suspend fun sendKeyTapSuspending(keyUsage: Byte, modifiers: Byte = 0): Boolean {
        if (simplePad || !isConnected()) return false
        val downOk = sendKeyboardReport(modifiers, keyUsage)
        delay(20L)
        val upOk = sendKeyboardReport(0, 0)
        return downOk && upOk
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
        if (simplePad) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return
        val bridge = bridgeOrNull() ?: return
        if (!bridge.hasProxy()) return
        val dev = connectedDevice ?: return
        scope.launch {
            val press = byteArrayOf((usage16 and 0xFF).toByte(), ((usage16 ushr 8) and 0xFF).toByte())
            val release = byteArrayOf(0, 0)
            synchronized(reportStateLock) { lastConsumerReport = press.copyOf() }
            val r1 = bridge.sendReport(dev, REPORT_ID_CONSUMER, press)
            noteSendResult(r1.getOrDefault(false), "media", r1.exceptionOrNull())
            delay(28L)
            synchronized(reportStateLock) { lastConsumerReport = release.copyOf() }
            val r2 = bridge.sendReport(dev, REPORT_ID_CONSUMER, release)
            noteSendResult(r2.getOrDefault(false), "media-release", r2.exceptionOrNull())
        }
    }

    /**
     * Sends a Bluetooth HID Gamepad report (Report ID 4) using genuine end-to-end 16-bit precision:
     * - Sticks: signed 16-bit [-32767..32767]
     * - Triggers: unsigned 16-bit [0..65535]
     *
     * For [HidControllerProfile.ADVANCED_GAMEPAD], raw 16-bit stick and trigger values are packed
     * directly without 8-bit quantization. For 8-bit profiles (Windows DirectInput & Android Gamepad),
     * values are cleanly scaled down only at wire serialization time.
     *
     * Button transitions, D-pad changes, and full neutral releases dispatch immediately, while
     * continuous analog motion is coalesced at the user-configured [gamepadReportIntervalMs] (4/8/16 ms)
     * with guaranteed trailing-edge delivery so final positions are never dropped.
     */
    @SuppressLint("MissingPermission")
    fun sendGamepadReport16(
        buttonsMask: Int = activeGamepadButtons,
        hat: Int = activeGamepadHat,
        leftX16: Int = activeGamepadLx16,
        leftY16: Int = activeGamepadLy16,
        rightX16: Int = activeGamepadRx16,
        rightY16: Int = activeGamepadRy16,
        leftTrigger16: Int = activeGamepadL2_16,
        rightTrigger16: Int = activeGamepadR2_16
    ): Boolean {
        val nextButtons = buttonsMask and 0xFFFF
        val nextHat = hat and 0x0F
        val tune = _state.value.tuning
        val nextLx = tune.axis(leftX16)
        val nextLy = tune.axis(leftY16)
        val nextRx = tune.axis(rightX16)
        val nextRy = tune.axis(rightY16)
        val nextL2 = tune.pedal(leftTrigger16)
        val nextR2 = tune.pedal(rightTrigger16)

        synchronized(gamepadLock) {
            activeGamepadButtons = nextButtons
            activeGamepadHat = nextHat
            activeGamepadLx16 = nextLx
            activeGamepadLy16 = nextLy
            activeGamepadRx16 = nextRx
            activeGamepadRy16 = nextRy
            activeGamepadL2_16 = nextL2
            activeGamepadR2_16 = nextR2

            updateCachedGamepadReportLocked()

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return false
            if (bridgeOrNull()?.hasProxy() != true || connectedDevice == null) return false

            val unchangedFromSent = pendingGamepadFlushJob == null &&
                nextButtons == lastSentGamepadButtons &&
                nextHat == lastSentGamepadHat &&
                nextLx == lastSentGamepadLx16 &&
                nextLy == lastSentGamepadLy16 &&
                nextRx == lastSentGamepadRx16 &&
                nextRy == lastSentGamepadRy16 &&
                nextL2 == lastSentGamepadL2_16 &&
                nextR2 == lastSentGamepadR2_16 &&
                activeAdvExtraButtons == lastSentAdvExtraButtons &&
                activeAdvSlider == lastSentAdvSlider &&
                activeAdvDial == lastSentAdvDial
            if (unchangedFromSent) return true

            val isPriorityEvent = (nextButtons != lastSentGamepadButtons) ||
                (nextHat != lastSentGamepadHat) ||
                (nextLx == 0 && nextLy == 0 && nextRx == 0 && nextRy == 0 && nextL2 == 0 && nextR2 == 0)

            return dispatchGamepadLocked(isPriorityEvent)
        }
    }

    /**
     * Compatibility 8-bit entry point scaling [-127..127] / [0..255] into the 16-bit pipeline.
     */
    fun sendGamepadReport(
        buttonsMask: Int = activeGamepadButtons,
        hat: Int = activeGamepadHat,
        leftX: Int = scale16SignedTo8(activeGamepadLx16),
        leftY: Int = scale16SignedTo8(activeGamepadLy16),
        rightX: Int = scale16SignedTo8(activeGamepadRx16),
        rightY: Int = scale16SignedTo8(activeGamepadRy16),
        leftTrigger: Int = scale16UnsignedTo8(activeGamepadL2_16),
        rightTrigger: Int = scale16UnsignedTo8(activeGamepadR2_16)
    ): Boolean = sendGamepadReport16(
        buttonsMask = buttonsMask,
        hat = hat,
        leftX16 = scale8SignedTo16(leftX),
        leftY16 = scale8SignedTo16(leftY),
        rightX16 = scale8SignedTo16(rightX),
        rightY16 = scale8SignedTo16(rightY),
        leftTrigger16 = scale8UnsignedTo16(leftTrigger),
        rightTrigger16 = scale8UnsignedTo16(rightTrigger)
    )

    private fun dispatchGamepadLocked(isPriorityEvent: Boolean): Boolean {
        val intervalMs = gamepadReportIntervalMs.coerceIn(4L, 16L)
        val now = SystemClock.elapsedRealtime()
        val elapsed = now - lastGamepadSendMs
        if (isPriorityEvent || elapsed >= intervalMs) {
            pendingGamepadFlushJob?.cancel()
            pendingGamepadFlushJob = null
            return flushGamepadReportLocked()
        }
        if (pendingGamepadFlushJob?.isActive != true) {
            val waitMs = (intervalMs - elapsed).coerceIn(1L, intervalMs)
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

    private fun buildCurrentStandardOrAdvancedReportLocked(): ByteArray? = when (activeControllerProfile) {
        HidControllerProfile.ANDROID_GAMEPAD -> {
            val mappedButtons = HidProfileDescriptors.remapButtonsForAndroidGamepad(activeGamepadButtons)
            byteArrayOf(
                (mappedButtons and 0xFF).toByte(),
                ((mappedButtons ushr 8) and 0xFF).toByte(),
                (activeGamepadHat and 0x0F).toByte(),
                scale16SignedTo8(activeGamepadLx16).toByte(),
                scale16SignedTo8(activeGamepadLy16).toByte(),
                scale16SignedTo8(activeGamepadRx16).toByte(),
                scale16SignedTo8(activeGamepadRy16).toByte(),
                (scale16UnsignedTo8(activeGamepadL2_16) and 0xFF).toByte(),
                (scale16UnsignedTo8(activeGamepadR2_16) and 0xFF).toByte()
            )
        }
        HidControllerProfile.ADVANCED_GAMEPAD -> {
            val mask24 = (activeGamepadButtons and 0xFFFF) or ((activeAdvExtraButtons and 0xFF) shl 16)
            buildAdvancedGamepadBytes(
                buttonsMask24 = mask24,
                hat = activeGamepadHat,
                lx16 = activeGamepadLx16,
                ly16 = activeGamepadLy16,
                rx16 = activeGamepadRx16,
                ry16 = activeGamepadRy16,
                lt16 = activeGamepadL2_16,
                rt16 = activeGamepadR2_16,
                slider16 = activeAdvSlider,
                dial16 = activeAdvDial
            )
        }
        HidControllerProfile.WINDOWS_DINPUT -> byteArrayOf(
            (activeGamepadButtons and 0xFF).toByte(),
            ((activeGamepadButtons ushr 8) and 0xFF).toByte(),
            (activeGamepadHat and 0x0F).toByte(),
            scale16SignedTo8(activeGamepadLx16).toByte(),
            scale16SignedTo8(activeGamepadLy16).toByte(),
            scale16SignedTo8(activeGamepadRx16).toByte(),
            scale16SignedTo8(activeGamepadRy16).toByte(),
            (scale16UnsignedTo8(activeGamepadL2_16) and 0xFF).toByte(),
            (scale16UnsignedTo8(activeGamepadR2_16) and 0xFF).toByte()
        )
        else -> null
    }

    private fun updateCachedGamepadReportLocked() {
        val built = buildCurrentStandardOrAdvancedReportLocked() ?: return
        synchronized(reportStateLock) {
            lastGamepadReport = built
        }
    }

    private fun recordReport(ok: Boolean) {
        if (!ok) _state.update { it.copy(failedReports = it.failedReports + 1) }
        val now = SystemClock.elapsedRealtime()
        if (metricsStart == 0L) metricsStart = now
        if (ok) reports++
        if (now - metricsStart >= 1000L) {
            val hz = (reports * 1000L / (now - metricsStart)).toInt()
            _state.update { it.copy(reportHz = hz) }
            reports = 0
            metricsStart = now
        }
    }

    @SuppressLint("MissingPermission")
    private fun flushGamepadReportLocked(): Boolean {
        if (switching) return false
        val report = buildCurrentStandardOrAdvancedReportLocked() ?: return false
        synchronized(reportStateLock) {
            lastGamepadReport = report
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return false
        val bridge = bridgeOrNull() ?: return false
        if (!bridge.hasProxy()) return false
        val dev = connectedDevice ?: return false

        val result = bridge.sendReport(dev, REPORT_ID_GAMEPAD, report)
        val sent = result.getOrDefault(false)
        noteSendResult(sent, "gamepad", result.exceptionOrNull())
        recordReport(sent)
        if (sent) {
            retry?.cancel()
            retry = null
            retryCount = 0
        } else if (retry == null && retryCount < 3) {
            retryCount++
            retry = scope.launch {
                delay(12L)
                synchronized(gamepadLock) {
                    retry = null
                    if (connectedDevice == dev && !switching) flushGamepadReportLocked()
                }
            }
        }
        if (sent) {
            lastGamepadSendMs = SystemClock.elapsedRealtime()
            lastSentGamepadButtons = activeGamepadButtons
            lastSentGamepadHat = activeGamepadHat
            lastSentGamepadLx16 = activeGamepadLx16
            lastSentGamepadLy16 = activeGamepadLy16
            lastSentGamepadRx16 = activeGamepadRx16
            lastSentGamepadRy16 = activeGamepadRy16
            lastSentGamepadL2_16 = activeGamepadL2_16
            lastSentGamepadR2_16 = activeGamepadR2_16
            lastSentAdvExtraButtons = activeAdvExtraButtons
            lastSentAdvSlider = activeAdvSlider
            lastSentAdvDial = activeAdvDial
        }
        return sent
    }

    fun updateAdvancedExtras(
        extraButtons8: Int,
        slider16: Int,
        dial16: Int,
        priority: Boolean = false
    ): Boolean {
        val nextExtra = extraButtons8 and 0xFF
        val nextSlider = slider16.coerceIn(0, 65535)
        val nextDial = dial16.coerceIn(0, 65535)
        synchronized(gamepadLock) {
            val buttonChanged = nextExtra != activeAdvExtraButtons
            val axesChanged = nextSlider != activeAdvSlider || nextDial != activeAdvDial
            activeAdvExtraButtons = nextExtra
            activeAdvSlider = nextSlider
            activeAdvDial = nextDial
            if (activeControllerProfile != HidControllerProfile.ADVANCED_GAMEPAD) return false
            updateCachedGamepadReportLocked()
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return false
            if (bridgeOrNull()?.hasProxy() != true || connectedDevice == null) return false
            if (!buttonChanged && !axesChanged && pendingGamepadFlushJob == null) return true
            return dispatchGamepadLocked(priority || buttonChanged)
        }
    }

    fun updateAdvancedAxesOnly(slider16: Int, dial16: Int): Boolean {
        val nextSlider = slider16.coerceIn(0, 65535)
        val nextDial = dial16.coerceIn(0, 65535)
        synchronized(gamepadLock) {
            val axesChanged = nextSlider != activeAdvSlider || nextDial != activeAdvDial
            activeAdvSlider = nextSlider
            activeAdvDial = nextDial
            if (activeControllerProfile != HidControllerProfile.ADVANCED_GAMEPAD) return false
            updateCachedGamepadReportLocked()
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return false
            if (bridgeOrNull()?.hasProxy() != true || connectedDevice == null) return false
            if (!axesChanged && pendingGamepadFlushJob == null) return true
            return dispatchGamepadLocked(false)
        }
    }

    private fun sendSpecialistReport(report: ByteArray, label: String, priority: Boolean = false): Boolean {
        val snapshot = report.copyOf()
        synchronized(gamepadLock) {
            synchronized(reportStateLock) {
                lastGamepadReport = snapshot.copyOf()
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return false
            if (bridgeOrNull()?.hasProxy() != true || connectedDevice == null) return false

            val intervalMs = gamepadReportIntervalMs.coerceIn(4L, 16L)
            val now = SystemClock.elapsedRealtime()
            val elapsed = now - lastCustomReportSendMs

            if (priority || elapsed >= intervalMs) {
                pendingSpecialistFlushJob?.cancel()
                pendingSpecialistFlushJob = null
                pendingSpecialistReport = null
                return flushSpecialistReportLocked(snapshot, label)
            }

            // Trailing-edge coalescing: store latest state and guarantee delayed flush so final reports are never dropped
            pendingSpecialistReport = snapshot
            pendingSpecialistLabel = label
            if (pendingSpecialistFlushJob?.isActive != true) {
                val waitMs = (intervalMs - elapsed).coerceIn(1L, intervalMs)
                pendingSpecialistFlushJob = scope.launch {
                    delay(waitMs)
                    synchronized(gamepadLock) {
                        pendingSpecialistFlushJob = null
                        val pending = pendingSpecialistReport ?: return@synchronized
                        val pendingLbl = pendingSpecialistLabel
                        pendingSpecialistReport = null
                        flushSpecialistReportLocked(pending, pendingLbl)
                    }
                }
            }
            return true
        }
    }

    @SuppressLint("MissingPermission")
    private fun flushSpecialistReportLocked(report: ByteArray, label: String, attempt: Int = 0): Boolean {
        if (switching) return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasConnectPermission()) return false
        val bridge = bridgeOrNull() ?: return false
        if (!bridge.hasProxy()) return false
        val dev = connectedDevice ?: return false
        val result = bridge.sendReport(dev, REPORT_ID_GAMEPAD, report)
        val ok = result.getOrDefault(false)
        recordReport(ok)
        noteSendResult(ok, label, result.exceptionOrNull())
        if (ok) {
            lastCustomReportSendMs = SystemClock.elapsedRealtime()
        } else if (attempt < 3) {
            specialistRetry?.cancel()
            specialistRetry = scope.launch {
                delay(12L)
                synchronized(gamepadLock) {
                    if (connectedDevice == dev && !switching && synchronized(reportStateLock) { lastGamepadReport.contentEquals(report) }) {
                        flushSpecialistReportLocked(report, label, attempt + 1)
                    }
                }
            }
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

    private fun scale16SignedTo8(v: Int): Int =
        ((v.coerceIn(-32767, 32767) / 32767f) * 127f).toInt().coerceIn(-127, 127)

    private fun scale16UnsignedTo8(v: Int): Int =
        ((v.coerceIn(0, 65535) / 65535f) * 255f).toInt().coerceIn(0, 255)

    @SuppressLint("MissingPermission")
    fun resetGamepad() {
        val profile = activeControllerProfile
        val boxCount = activeButtonBoxCount
        specialistRetry?.cancel()
        specialistRetry = null
        retry?.cancel()
        retry = null
        retryCount = 0
        synchronized(gamepadLock) {
            pendingGamepadFlushJob?.cancel()
            pendingGamepadFlushJob = null
            pendingSpecialistFlushJob?.cancel()
            pendingSpecialistFlushJob = null
            pendingSpecialistReport = null
            activeGamepadButtons = 0
            activeGamepadHat = GAMEPAD_HAT_CENTER
            activeGamepadLx16 = 0
            activeGamepadLy16 = 0
            activeGamepadRx16 = 0
            activeGamepadRy16 = 0
            activeGamepadL2_16 = 0
            activeGamepadR2_16 = 0
            activeAdvExtraButtons = 0
            activeAdvSlider = 0
            activeAdvDial = 0

            when (profile) {
                HidControllerProfile.WINDOWS_DINPUT,
                HidControllerProfile.ANDROID_GAMEPAD,
                HidControllerProfile.ADVANCED_GAMEPAD -> {
                    // Always force-flush neutral state (even if base axes were already 0 while extra axes/buttons were non-zero)
                    flushGamepadReportLocked()
                }
                else -> {
                    val neutral = HidProfileDescriptors.defaultNeutralReport(profile, boxCount)
                    synchronized(reportStateLock) {
                        lastGamepadReport = neutral.copyOf()
                    }
                    flushSpecialistReportLocked(neutral, "reset")
                }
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
                bridgeOrNull()?.hasProxy() == true &&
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

    private fun bridgeOrNull(): Api28HidBridge? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) api28Bridge as? Api28HidBridge else null

    private fun getOrCreateBridge(): Api28HidBridge? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        val existing = api28Bridge as? Api28HidBridge
        if (existing != null) return existing
        return Api28HidBridge().also { api28Bridge = it }
    }

    private fun clearBridgeProxy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            (api28Bridge as? Api28HidBridge)?.clearProxy()
        }
    }

    /**
     * Lazy API 28+ wrapper isolating all `BluetoothHidDevice` classes and callbacks so
     * Android 7–8 (API 24–27) never loads or verifies `BluetoothHidDevice$Callback`.
     */
    @RequiresApi(Build.VERSION_CODES.P)
    private inner class Api28HidBridge {
        @Volatile var hidDevice: BluetoothHidDevice? = null

        fun hasProxy(): Boolean = hidDevice != null

        fun clearProxy() {
            hidDevice = null
        }

        @SuppressLint("MissingPermission")
        fun requestProfileProxy(adapter: BluetoothAdapter): Boolean =
            adapter.getProfileProxy(context, serviceListener, BluetoothProfile.HID_DEVICE)

        @SuppressLint("MissingPermission")
        fun connect(target: BluetoothDevice): Result<Unit> = runCatching {
            val unused = hidDevice?.connect(target)
        }

        @SuppressLint("MissingPermission")
        fun disconnect(device: BluetoothDevice) {
            runCatching { hidDevice?.disconnect(device) }
        }

        @SuppressLint("MissingPermission")
        fun disconnectAndUnregisterForSwitch(device: BluetoothDevice?): Boolean {
            val proxy = hidDevice ?: return false
            runCatching { device?.let { proxy.disconnect(it) } }
            return runCatching { proxy.unregisterApp() }.getOrDefault(false)
        }

        @SuppressLint("MissingPermission")
        fun unregisterAndClose(adapter: BluetoothAdapter?, hasPerm: Boolean) {
            val proxy = hidDevice
            runCatching {
                if (hasPerm) {
                    proxy?.unregisterApp()
                }
                if (proxy != null) {
                    adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy)
                }
            }
            hidDevice = null
        }

        @SuppressLint("MissingPermission")
        fun sendReport(device: BluetoothDevice, reportId: Int, data: ByteArray): Result<Boolean> {
            val proxy = hidDevice ?: return Result.failure(IllegalStateException("HID proxy offline"))
            return runCatching { proxy.sendReport(device, reportId, data) }
        }

        @SuppressLint("MissingPermission")
        fun syncConnectedDevice() {
            val proxy = hidDevice ?: return
            if (!hasConnectPermission() || connectedDevice != null) return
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

        @SuppressLint("MissingPermission")
        fun registerActiveDescriptor(proxyOverride: BluetoothHidDevice? = hidDevice) {
            val hid = proxyOverride ?: return
            if (!hasConnectPermission()) return
            val profile = activeControllerProfile
            val count = activeButtonBoxCount
            val descriptor = HidProfileDescriptors.buildCompositeDescriptor(profile, count, simplePad)
            val sdp = BluetoothHidDeviceAppSdpSettings(
                profile.sdpName,
                "Wireless Mouse, Keyboard, Media & ${profile.title}",
                "DockLink",
                if (simplePad) BluetoothHidDevice.SUBCLASS2_GAMEPAD else HidProfileDescriptors.sdpSubclassFor(profile),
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

        private val serviceListener = object : BluetoothProfile.ServiceListener {
            @SuppressLint("MissingPermission")
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
                if (profile != BluetoothProfile.HID_DEVICE) return
                val hid = proxy as? BluetoothHidDevice ?: return
                hidDevice = hid
                if (!hasConnectPermission()) return
                registerActiveDescriptor(hid)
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
                if (!registered && switching) {
                    switching = false
                    registerActiveDescriptor()
                }
                if (registered) {
                    refreshBondedHosts()
                    syncConnectedDevice()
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
                        userInitiatedDisconnect = false
                        currentProtocol = BluetoothHidDevice.PROTOCOL_REPORT_MODE
                        device?.address?.let { addr ->
                            hidPrefs.edit().putString("last_host_address", addr).apply()
                            val v = hidPrefs.getString("tune.$addr", null)?.split(",")?.mapNotNull { it.toIntOrNull() }
                            val t = if (v != null && v.size == 5) PadTuning(v[0], v[1], v[2], v[3], v[4]) else PadTuning()
                            _state.update { it.copy(tuning = t, reportHz = 0, failedReports = 0) }
                        }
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
                        val wasUnexpected = !userInitiatedDisconnect
                        userInitiatedDisconnect = false
                        if (connectedDevice?.address == device?.address) {
                            connectedDevice = null
                            clearAllInternalInputState()
                            pidEngine.reset()
                            resetMouseState()
                            currentProtocol = BluetoothHidDevice.PROTOCOL_REPORT_MODE
                        }
                        _state.update {
                            it.copy(
                                connectedHostName = null,
                                connectedHostAddress = null,
                                statusDetail = if (wasUnexpected) {
                                    "HID socket dropped — disable battery optimization or re-pair host"
                                } else {
                                    "HID Disconnected"
                                }
                            )
                        }
                    }
                }
            }

            @SuppressLint("MissingPermission")
            override fun onGetReport(device: BluetoothDevice?, type: Byte, id: Byte, bufferSize: Int) {
                if (device == null || !hasConnectPermission()) return
                val reportId = id.toInt() and 0xFF
                val payload: ByteArray? = when (type) {
                    BluetoothHidDevice.REPORT_TYPE_FEATURE -> {
                        pidEngine.buildGetReportPayload(reportId)
                    }
                    else -> {
                        when (reportId) {
                            REPORT_ID_MOUSE -> synchronized(reportStateLock) { lastMouseReport.copyOf() }
                            REPORT_ID_KEYBOARD -> synchronized(reportStateLock) { lastKeyboardReport.copyOf() }
                            REPORT_ID_CONSUMER -> synchronized(reportStateLock) { lastConsumerReport.copyOf() }
                            REPORT_ID_GAMEPAD -> synchronized(reportStateLock) { lastGamepadReport.copyOf() }
                            HidPidForceFeedbackEngine.REPORT_ID_PID_STATE -> pidEngine.buildGetReportPayload(reportId)
                            else -> pidEngine.buildGetReportPayload(reportId)
                        }
                    }
                }
                if (payload != null) {
                    val response = if (bufferSize > 0 && payload.size > bufferSize) {
                        payload.copyOf(bufferSize)
                    } else {
                        payload
                    }
                    runCatching { hidDevice?.replyReport(device, type, id, response) }
                } else {
                    runCatching { hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID) }
                }
            }

            @SuppressLint("MissingPermission")
            override fun onSetReport(device: BluetoothDevice?, type: Byte, id: Byte, data: ByteArray?) {
                if (device == null || !hasConnectPermission()) return
                val reportId = id.toInt() and 0xFF
                val handled = when {
                    type == BluetoothHidDevice.REPORT_TYPE_FEATURE ||
                        HidPidForceFeedbackEngine.isPidFeatureReport(reportId) -> {
                        pidEngine.handleFeatureSetReport(reportId, data)
                    }
                    HidPidForceFeedbackEngine.isPidOutputReport(reportId) -> {
                        pidEngine.handleOutputReport(reportId, data)
                    }
                    reportId == REPORT_ID_GAMEPAD && data != null && data.isNotEmpty() -> {
                        val strong = data[0].toInt() and 0xFF
                        val weak = if (data.size >= 2) data[1].toInt() and 0xFF else strong
                        onHostRumble?.invoke(strong, weak)
                        true
                    }
                    reportId == REPORT_ID_KEYBOARD -> true
                    else -> false
                }
                val rsp = if (handled || reportId == 0) {
                    BluetoothHidDevice.ERROR_RSP_SUCCESS
                } else {
                    BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID
                }
                runCatching { hidDevice?.reportError(device, rsp) }
            }

            @SuppressLint("MissingPermission")
            override fun onSetProtocol(device: BluetoothDevice?, protocol: Byte) {
                if (device == null || !hasConnectPermission()) return
                currentProtocol = protocol
                Log.i(TAG, "onSetProtocol device=${device.address} protocol=$protocol")
                runCatching { hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS) }
            }

            override fun onInterruptData(device: BluetoothDevice?, reportId: Byte, data: ByteArray?) {
                val idInt = reportId.toInt() and 0xFF
                if (HidPidForceFeedbackEngine.isPidOutputReport(idInt)) {
                    pidEngine.handleOutputReport(idInt, data)
                } else if (idInt == REPORT_ID_GAMEPAD && data != null && data.isNotEmpty()) {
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
                    clearAllInternalInputState()
                    pidEngine.reset()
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
    }

    companion object {
        private const val TAG = "DockLinkHID"
        private const val PROTOCOL_REPORT_MODE_VALUE: Byte = 1
        const val DEFAULT_GAMEPAD_REPORT_INTERVAL_MS = 8L
        val ALLOWED_REPORT_INTERVALS_MS = listOf(4, 8, 16)

        fun sanitizeReportIntervalMs(ms: Int): Int =
            ALLOWED_REPORT_INTERVALS_MS.minByOrNull { kotlin.math.abs(it - ms) } ?: 8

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
