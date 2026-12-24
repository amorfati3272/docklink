package com.example.ui

import com.example.core.hid.BluetoothHidController
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.ControllerVibrationEngine
import com.example.core.hid.DsuMotionServer
import com.example.core.hid.DsuServerStatus
import com.example.core.hid.HidControllerProfile
import com.example.core.model.GamepadComboMacro
import com.example.core.model.SavedDeviceProfile
import com.example.data.DockPreferences
import com.example.data.DockSettings
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Owns Bluetooth HID transport, USB-HID PID force feedback routing, 6-axis DSU UDP motion server,
 * and gamepad preference/macro configuration.
 */
class GamepadHidDelegate(
    private val scope: CoroutineScope,
    private val bluetoothHidController: BluetoothHidController,
    private val vibrationEngine: ControllerVibrationEngine,
    private val dsuMotionServer: DsuMotionServer,
    private val preferences: DockPreferences,
    private val settingsProvider: () -> DockSettings,
    private val profileCoordinator: DeviceProfileCoordinator? = null,
    private val logEvent: (category: String, message: String) -> Unit,
    private val showBanner: (String) -> Unit
) {
    @Volatile
    private var pendingHidAutoConnectAddress: String? = null

    @Volatile
    private var isInsideControlTab: Boolean = false

    @Volatile
    private var userManuallyDisconnectedHid: Boolean = false

    val hidState: StateFlow<BluetoothHidState> = bluetoothHidController.state
    val dsuServerStatus: StateFlow<DsuServerStatus> = dsuMotionServer.status

    fun isConnected(): Boolean = bluetoothHidController.isConnected()

    fun controllerRumble(low: Int, high: Int) = vibrationEngine.playHostRumble(low, high)

    fun latestMotionSnapshot() = dsuMotionServer.latestMotionSnapshot()

    fun initialize(savedSettings: DockSettings) {
        bluetoothHidController.setControllerProfile(
            savedSettings.gamepadHidProfile,
            savedSettings.gamepadButtonBoxCount
        )
        bluetoothHidController.setGamepadReportIntervalMs(savedSettings.gamepadReportIntervalMs)
        vibrationEngine.enabled = savedSettings.gamepadHapticsEnabled
        vibrationEngine.intensity = savedSettings.gamepadVibrationIntensity

        bluetoothHidController.onHostRumble = { strong, weak ->
            vibrationEngine.playHostRumble(strong, weak)
        }
        bluetoothHidController.onForceFeedback = { cmd ->
            if (!cmd.active || cmd.level < 0.03f || cmd.durationMs <= 0L) {
                vibrationEngine.stop()
            } else {
                vibrationEngine.playForceFeedback(
                    level = cmd.level,
                    durationMs = cmd.durationMs,
                    periodMs = cmd.periodMs,
                    waveformSteps = cmd.waveformSteps
                )
            }
        }

        // Do NOT auto-reconnect to last Bluetooth HID host on app launch;
        // auto-reconnect is strictly scoped to when the user opens the Control tab.
        if (savedSettings.gamepadDsuServerEnabled) {
            dsuMotionServer.start()
        }
    }

    fun onControlTabVisibilityChanged(inControlTab: Boolean) {
        isInsideControlTab = inControlTab
        if (!inControlTab) {
            pendingHidAutoConnectAddress = null
            return
        }
        if (userManuallyDisconnectedHid || bluetoothHidController.isConnected()) return
        val cur = settingsProvider()
        if (cur.autoReconnectHidOnResume &&
            cur.lastHidHostAddress.isNotBlank() &&
            bluetoothHidController.hasConnectPermission()
        ) {
            if (bluetoothHidController.state.value.isRegistered) {
                logEvent("HID", "Auto-reconnecting BT HID host ${cur.lastHidHostAddress} in Control tab...")
                bluetoothHidController.connectHost(cur.lastHidHostAddress)
            } else {
                pendingHidAutoConnectAddress = cur.lastHidHostAddress
                bluetoothHidController.registerHidProfile()
            }
        }
    }

    fun startObservers() {
        scope.launch(Dispatchers.IO) {
            var lastSavedAddr: String? = null
            var lastHandledAddr: String? = null
            bluetoothHidController.state.collect { hid ->
                val connectedAddr = hid.connectedHostAddress
                if (!connectedAddr.isNullOrBlank()) {
                    pendingHidAutoConnectAddress = null
                    if (connectedAddr != lastSavedAddr) {
                        lastSavedAddr = connectedAddr
                        preferences.setLastHidHostAddress(connectedAddr)
                    }
                    if (connectedAddr != lastHandledAddr) {
                        lastHandledAddr = connectedAddr
                        val coordinator = profileCoordinator
                        if (coordinator != null) {
                            val curSettings = preferences.settingsFlow.first()
                            val (profile, shouldRestore) = coordinator.onBtHidConnected(
                                macAddress = connectedAddr,
                                hostName = hid.connectedHostName ?: connectedAddr,
                                currentSettings = curSettings
                            )
                            if (shouldRestore) {
                                applyControllerProfileToSettings(profile)
                                val hidTitle = HidControllerProfile.fromId(profile.hidProfileId).shortLabel
                                showBanner("Loaded ${profile.displayName} • $hidTitle")
                            }
                        }
                    }
                } else {
                    if (lastHandledAddr != null) {
                        lastHandledAddr = null
                        profileCoordinator?.onBtHidDisconnected()
                    }
                    if (hid.isRegistered && isInsideControlTab && !userManuallyDisconnectedHid) {
                        val pending = pendingHidAutoConnectAddress
                        if (!pending.isNullOrBlank()) {
                            pendingHidAutoConnectAddress = null
                            logEvent("HID", "Auto-reconnecting BT HID host $pending...")
                            bluetoothHidController.connectHost(pending)
                        }
                    } else if (!isInsideControlTab) {
                        pendingHidAutoConnectAddress = null
                    }
                }
            }
        }

        bluetoothHidController.startMonitoring {
            scope.launch(Dispatchers.IO) {
                if (!isInsideControlTab || userManuallyDisconnectedHid) return@launch
                val cur = settingsProvider()
                if (cur.autoReconnectHidOnResume &&
                    cur.lastHidHostAddress.isNotBlank() &&
                    bluetoothHidController.hasConnectPermission()
                ) {
                    pendingHidAutoConnectAddress = cur.lastHidHostAddress
                    bluetoothHidController.registerHidProfile()
                }
            }
        }
    }

    fun enableBluetoothHid() {
        val result = bluetoothHidController.registerHidProfile()
        result.onSuccess {
            logEvent("HID", "Bluetooth HID profile requested")
        }.onFailure { err ->
            showBanner(err.message ?: "Bluetooth HID unavailable")
        }
    }

    fun refreshBluetoothHosts() {
        bluetoothHidController.refreshBondedHosts()
    }

    fun connectBluetoothHost(address: String) {
        userManuallyDisconnectedHid = false
        bluetoothHidController.connectHost(address)
        logEvent("HID", "Connecting BT HID host $address")
    }

    fun disconnectBluetoothHost() {
        userManuallyDisconnectedHid = true
        pendingHidAutoConnectAddress = null
        bluetoothHidController.disconnectHost()
        logEvent("HID", "Disconnected BT HID host")
    }

    fun sendHidMouseMove(dx: Int, dy: Int, wheel: Int = 0) {
        bluetoothHidController.sendMouseReport(dx, dy, wheel)
    }

    fun setHidMouseButton(buttonBit: Int, pressed: Boolean) {
        bluetoothHidController.setMouseButton(buttonBit, pressed)
    }

    fun sendHidMouseClick(buttonBit: Int) {
        bluetoothHidController.sendMouseClick(buttonBit)
    }

    fun sendHidZoomWheel(wheelSteps: Int) {
        bluetoothHidController.sendZoomWheel(wheelSteps)
    }

    fun sendHidKeyTap(usage: Byte, modifiers: Byte = 0) {
        bluetoothHidController.sendKeyTap(usage, modifiers)
    }

    suspend fun sendHidKeyTapSuspending(usage: Byte, modifiers: Byte = 0): Boolean =
        bluetoothHidController.sendKeyTapSuspending(usage, modifiers)

    fun sendHidText(text: String) {
        if (text.isBlank()) return
        bluetoothHidController.sendText(text)
        logEvent("HID", "Sent HID text (${text.length} chars)")
    }

    fun sendHidConsumerKey(usage16: Int) {
        bluetoothHidController.sendConsumerKey(usage16)
    }

    fun sendHidGamepadReport(
        buttonsMask: Int,
        hat: Int,
        leftX: Int,
        leftY: Int,
        rightX: Int,
        rightY: Int,
        leftTrigger: Int = 0,
        rightTrigger: Int = 0
    ) {
        bluetoothHidController.sendGamepadReport(
            buttonsMask = buttonsMask,
            hat = hat,
            leftX = leftX,
            leftY = leftY,
            rightX = rightX,
            rightY = rightY,
            leftTrigger = leftTrigger,
            rightTrigger = rightTrigger
        )
        dsuMotionServer.updateGamepadState(
            buttonsMask = buttonsMask,
            hat = hat,
            leftX = leftX,
            leftY = leftY,
            rightX = rightX,
            rightY = rightY,
            leftTrigger = leftTrigger,
            rightTrigger = rightTrigger
        )
    }

    fun sendHidGamepadReport16(
        buttonsMask: Int,
        hat: Int,
        leftX16: Int,
        leftY16: Int,
        rightX16: Int,
        rightY16: Int,
        leftTrigger16: Int = 0,
        rightTrigger16: Int = 0
    ) {
        bluetoothHidController.sendGamepadReport16(
            buttonsMask = buttonsMask,
            hat = hat,
            leftX16 = leftX16,
            leftY16 = leftY16,
            rightX16 = rightX16,
            rightY16 = rightY16,
            leftTrigger16 = leftTrigger16,
            rightTrigger16 = rightTrigger16
        )
        dsuMotionServer.updateGamepadState(
            buttonsMask = buttonsMask,
            hat = hat,
            leftX = ((leftX16.coerceIn(-32767, 32767) / 32767f) * 127f).roundToInt().coerceIn(-127, 127),
            leftY = ((leftY16.coerceIn(-32767, 32767) / 32767f) * 127f).roundToInt().coerceIn(-127, 127),
            rightX = ((rightX16.coerceIn(-32767, 32767) / 32767f) * 127f).roundToInt().coerceIn(-127, 127),
            rightY = ((rightY16.coerceIn(-32767, 32767) / 32767f) * 127f).roundToInt().coerceIn(-127, 127),
            leftTrigger = ((leftTrigger16.coerceIn(0, 65535) / 65535f) * 255f).roundToInt().coerceIn(0, 255),
            rightTrigger = ((rightTrigger16.coerceIn(0, 65535) / 65535f) * 255f).roundToInt().coerceIn(0, 255)
        )
    }

    fun updateHidAdvancedAxesOnly(slider16: Int, dial16: Int) {
        bluetoothHidController.updateAdvancedAxesOnly(slider16, dial16)
    }

    fun updateDsuGamepadState(
        buttonsMask: Int,
        hat: Int,
        leftX: Int,
        leftY: Int,
        rightX: Int,
        rightY: Int,
        leftTrigger: Int = 0,
        rightTrigger: Int = 0
    ) {
        dsuMotionServer.updateGamepadState(
            buttonsMask = buttonsMask,
            hat = hat,
            leftX = leftX,
            leftY = leftY,
            rightX = rightX,
            rightY = rightY,
            leftTrigger = leftTrigger,
            rightTrigger = rightTrigger
        )
    }

    fun sendHidRacingWheelReport(
        buttonsMask: Int,
        hat: Int,
        steering: Int,
        accelerator: Int,
        brake: Int,
        clutch: Int,
        priority: Boolean = false
    ) {
        bluetoothHidController.sendRacingWheelReport(
            buttonsMask = buttonsMask,
            hat = hat,
            steering = steering,
            accelerator = accelerator,
            brake = brake,
            clutch = clutch,
            priority = priority
        )
        dsuMotionServer.updateGamepadState(
            buttonsMask = buttonsMask,
            hat = hat,
            leftX = ((steering / 32767f) * 127f).toInt().coerceIn(-127, 127),
            leftY = 0,
            rightX = 0,
            rightY = 0,
            leftTrigger = ((brake / 65535f) * 255f).toInt().coerceIn(0, 255),
            rightTrigger = ((accelerator / 65535f) * 255f).toInt().coerceIn(0, 255)
        )
    }

    fun sendHidFlightStickReport(
        buttonsMask: Int,
        hat: Int,
        roll: Int,
        pitch: Int,
        yaw: Int,
        throttle: Int,
        priority: Boolean = false
    ) {
        bluetoothHidController.sendFlightStickReport(
            buttonsMask = buttonsMask,
            hat = hat,
            roll = roll,
            pitch = pitch,
            yaw = yaw,
            throttle = throttle,
            priority = priority
        )
        dsuMotionServer.updateGamepadState(
            buttonsMask = buttonsMask,
            hat = hat,
            leftX = ((roll / 32767f) * 127f).toInt().coerceIn(-127, 127),
            leftY = ((pitch / 32767f) * 127f).toInt().coerceIn(-127, 127),
            rightX = ((yaw / 32767f) * 127f).toInt().coerceIn(-127, 127),
            rightY = 0,
            leftTrigger = 0,
            rightTrigger = ((throttle / 65535f) * 255f).toInt().coerceIn(0, 255)
        )
    }

    fun sendHidMotionControllerReport(
        buttonsMask: Int,
        hat: Int,
        accelX: Int,
        accelY: Int,
        accelZ: Int,
        gyroPitch: Int,
        gyroYaw: Int,
        gyroRoll: Int,
        priority: Boolean = false
    ) {
        bluetoothHidController.sendMotionControllerReport(
            buttonsMask = buttonsMask,
            hat = hat,
            accelX = accelX,
            accelY = accelY,
            accelZ = accelZ,
            gyroPitch = gyroPitch,
            gyroYaw = gyroYaw,
            gyroRoll = gyroRoll,
            priority = priority
        )
    }

    fun sendHidButtonBoxReport(pressedButtonIndices: Set<Int>) {
        bluetoothHidController.sendButtonBoxReport(pressedButtonIndices)
    }

    fun updateHidAdvancedExtras(extraButtons8: Int, slider16: Int, dial16: Int) {
        bluetoothHidController.updateAdvancedExtras(extraButtons8, slider16, dial16)
    }

    fun resetHidGamepad() {
        bluetoothHidController.resetGamepad()
        dsuMotionServer.resetGamepadState()
    }

    fun releaseAllHidInputs() {
        bluetoothHidController.releaseAllInputs()
    }

    fun setGamepadAppearance(scale: Float, opacity: Float, haptics: Boolean) {
        vibrationEngine.enabled = haptics
        if (!haptics) vibrationEngine.stop()
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadAppearance(scale, opacity, haptics)
        }
    }

    fun setGamepadVibrationIntensity(intensity: Float) {
        vibrationEngine.intensity = intensity.coerceIn(0.2f, 1.0f)
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadVibrationIntensity(intensity)
        }
    }

    fun testGamepadVibration(intensity: Float = settingsProvider().gamepadVibrationIntensity) {
        vibrationEngine.intensity = intensity.coerceIn(0.2f, 1.0f)
        vibrationEngine.playTestPattern()
    }

    suspend fun applyControllerProfileToSettings(profile: SavedDeviceProfile) {
        if (!profile.hasControllerProfile) return
        val hidProfile = HidControllerProfile.fromId(profile.hidProfileId)
        val style = GamepadStyle.fromId(profile.gamepadStyleId)
        val gyroTarget = GamepadGyroTarget.fromId(profile.gyroTargetId)
        val btnCount = HidControllerProfile.sanitizeButtonBoxCount(profile.buttonBoxCount)
        val interval = if (profile.reportIntervalMs == 4 || profile.reportIntervalMs == 8 || profile.reportIntervalMs == 16) {
            profile.reportIntervalMs
        } else 8

        preferences.setGamepadHidProfile(hidProfile)
        preferences.setGamepadButtonBoxCount(btnCount)
        preferences.setGamepadStyle(style)
        preferences.setGamepadReportIntervalMs(interval)
        preferences.setGamepadAnalogTriggers(profile.analogTriggersEnabled)
        preferences.setGamepadDigitalTriggerButtons(profile.digitalTriggerButtonsEnabled)
        preferences.setGamepadGyro(profile.gyroEnabled, profile.gyroSensitivity)
        preferences.setGamepadGyroTarget(gyroTarget)
        preferences.setGamepadFreeSticks(profile.freeSticksEnabled)
        preferences.setGamepadAbxyHoldLock(profile.abxyHoldLockEnabled)
        preferences.setGamepadStickClickL3R3(profile.stickClickL3R3Enabled)
        preferences.setTrackpadSensitivity(profile.trackpadSensitivity)

        bluetoothHidController.setGamepadReportIntervalMs(interval)
        bluetoothHidController.setControllerProfile(hidProfile, btnCount)
    }

    private suspend fun syncToActiveDeviceProfile() {
        profileCoordinator?.saveControllerSettingsToActiveHost(
            settings = preferences.settingsFlow.first(),
            fallbackToAdbDevice = true
        )
    }

    fun setGamepadStyle(style: GamepadStyle) {
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadStyle(style)
            syncToActiveDeviceProfile()
        }
    }

    fun setGamepadGyro(enabled: Boolean, sensitivity: Float) {
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadGyro(enabled, sensitivity)
            syncToActiveDeviceProfile()
        }
    }

    fun setGamepadGyroTarget(target: GamepadGyroTarget) {
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadGyroTarget(target)
            syncToActiveDeviceProfile()
        }
    }

    fun setGamepadAnalogTriggers(enabled: Boolean) {
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadAnalogTriggers(enabled)
            syncToActiveDeviceProfile()
        }
    }

    fun setGamepadDigitalTriggerButtons(enabled: Boolean) {
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadDigitalTriggerButtons(enabled)
            syncToActiveDeviceProfile()
        }
    }

    fun setGamepadReportIntervalMs(intervalMs: Int) {
        val clean = when (intervalMs) {
            4, 8, 16 -> intervalMs
            else -> 8
        }
        bluetoothHidController.setGamepadReportIntervalMs(clean)
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadReportIntervalMs(clean)
            syncToActiveDeviceProfile()
            logEvent("HID", "Gamepad report interval -> ${clean}ms")
        }
    }

    fun setGamepadFreeSticks(enabled: Boolean) {
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadFreeSticks(enabled)
            syncToActiveDeviceProfile()
        }
    }

    fun setGamepadAbxyHoldLock(enabled: Boolean) {
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadAbxyHoldLock(enabled)
            syncToActiveDeviceProfile()
        }
    }

    fun setGamepadStickClickL3R3(enabled: Boolean) {
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadStickClickL3R3(enabled)
            syncToActiveDeviceProfile()
        }
    }

    fun setGamepadDsuServerEnabled(enabled: Boolean) {
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadDsuServerEnabled(enabled)
            if (enabled) {
                val res = dsuMotionServer.start()
                res.onSuccess { port ->
                    val ip = dsuMotionServer.status.value.localIp
                    logEvent("HID", "DSU 6-Axis UDP server started on $ip:$port")
                    showBanner("6-Axis DSU server live on $ip:$port")
                }.onFailure { err ->
                    logEvent("HID", "DSU server failed: ${err.message}")
                    showBanner(err.message ?: "Could not start DSU UDP server")
                }
            } else {
                dsuMotionServer.stop()
                logEvent("HID", "DSU 6-Axis UDP server stopped")
            }
        }
    }

    fun setGamepadHidProfile(profile: HidControllerProfile) {
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadHidProfile(profile)
            val count = settingsProvider().gamepadButtonBoxCount
            bluetoothHidController.setControllerProfile(profile, count)
            syncToActiveDeviceProfile()
            logEvent("HID", "Controller profile -> ${profile.title}")
            showBanner("HID Profile: ${profile.title}")
        }
    }

    fun setGamepadButtonBoxCount(count: Int) {
        val clean = HidControllerProfile.sanitizeButtonBoxCount(count)
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadButtonBoxCount(clean)
            bluetoothHidController.setControllerProfile(settingsProvider().gamepadHidProfile, clean)
            syncToActiveDeviceProfile()
            logEvent("HID", "Button Box size -> $clean buttons")
        }
    }

    fun setGamepadButtonBoxLabel(buttonIndex: Int, label: String) {
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadButtonBoxLabel(buttonIndex, label)
        }
    }

    fun setGamepadShowReadouts(show: Boolean) {
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadShowReadouts(show)
        }
    }

    fun setGamepadControlOffsets(offsets: Map<String, com.example.data.GamepadControlOffset>) {
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadControlOffsets(offsets)
        }
    }

    fun applyGamepadGenrePreset(preset: com.example.data.GamepadGenrePreset) {
        scope.launch(Dispatchers.IO) {
            preferences.applyGamepadGenrePreset(preset)
            syncToActiveDeviceProfile()
            logEvent("HID", "Applied gamepad profile -> ${preset.label}")
            showBanner("${preset.label} profile applied")
        }
    }

    fun setGamepadGeometryLayout(layout: com.example.data.GamepadGeometryLayout) {
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadGeometryLayout(layout)
            logEvent("HID", "Switched gamepad layout -> ${layout.label}")
            showBanner("${layout.label} layout active")
        }
    }

    fun setGamepadSpecialistSubModes(tapLanes: Int, wheelThreePedal: Boolean, flightHotas: Boolean) {
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadSpecialistSubModes(tapLanes, wheelThreePedal, flightHotas)
        }
    }

    fun setGamepadLayoutConfig(
        layoutMode: GamepadLayoutMode,
        touchpadVisibility: GamepadTouchpadVisibility,
        showL3R3: Boolean
    ) {
        scope.launch(Dispatchers.IO) {
            preferences.setGamepadLayoutConfig(layoutMode, touchpadVisibility, showL3R3)
        }
    }

    fun addGamepadMacro(label: String, mask: Int, adbKeys: List<Int>, turbo: Boolean = false) {
        val cleanLabel = label.trim().take(16)
        if (cleanLabel.isBlank() || mask == 0) return
        scope.launch(Dispatchers.IO) {
            val next = settingsProvider().gamepadMacros + GamepadComboMacro(
                id = "macro_${System.currentTimeMillis()}",
                label = cleanLabel,
                buttonMask = mask,
                adbKeyCodes = adbKeys,
                turbo = turbo
            )
            preferences.setGamepadMacros(next)
            showBanner(if (turbo) "Saved turbo macro $cleanLabel" else "Saved macro $cleanLabel")
        }
    }

    fun toggleGamepadMacroTurbo(id: String) {
        scope.launch(Dispatchers.IO) {
            val next = settingsProvider().gamepadMacros.map { existing ->
                if (existing.id == id) existing.copy(turbo = !existing.turbo) else existing
            }
            preferences.setGamepadMacros(next)
        }
    }

    fun renameGamepadMacro(id: String, newLabel: String) {
        val cleanLabel = newLabel.trim().take(16)
        if (cleanLabel.isBlank()) return
        scope.launch(Dispatchers.IO) {
            val next = settingsProvider().gamepadMacros.map { existing ->
                if (existing.id == id) existing.copy(label = cleanLabel) else existing
            }
            preferences.setGamepadMacros(next)
            showBanner("Renamed macro to $cleanLabel")
        }
    }

    fun deleteGamepadMacro(id: String) {
        scope.launch(Dispatchers.IO) {
            val next = settingsProvider().gamepadMacros.filterNot { it.id == id }
            preferences.setGamepadMacros(next)
        }
    }

    fun resetGamepadCustomization() {
        scope.launch(Dispatchers.IO) {
            preferences.resetGamepadCustomization()
            bluetoothHidController.setControllerProfile(HidControllerProfile.WINDOWS_DINPUT, 32)
            bluetoothHidController.setGamepadReportIntervalMs(8)
            vibrationEngine.enabled = true
            vibrationEngine.intensity = 0.75f
            dsuMotionServer.stop()
            showBanner("Gamepad layout & macros reset")
        }
    }

    fun release() {
        bluetoothHidController.onHostRumble = null
        bluetoothHidController.onForceFeedback = null
        bluetoothHidController.stopMonitoring()
        vibrationEngine.stop()
        dsuMotionServer.stop()
    }
}
