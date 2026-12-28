package com.example.ui.screens

import android.content.Context
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.DsuServerStatus
import com.example.core.hid.HidControllerProfile
import com.example.core.model.MediaMacroActionType
import com.example.core.model.MediaRemoteMacro
import com.example.core.model.RemoteMode
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.wear.AirMouseSensorController
import com.example.data.DockSettings
import com.example.data.GamepadGenrePreset
import com.example.data.GamepadGeometryLayout
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.data.VolumeKeyClickMode
import com.example.ui.components.GamepadQuickSlot
import com.example.ui.components.GamepadQuickSlotsDialog
import com.example.ui.components.KeyboardLayoutVariant
import com.example.ui.components.MediaLayoutVariant
import com.example.ui.components.RadialShortcutAction
import com.example.ui.components.RadialShortcutDialog
import com.example.ui.components.saveGamepadQuickSlots
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun ControlRotationAndSensorEffects(
    activePane: ControlPane,
    airMouseMode: Boolean,
    isFullScreen: Boolean,
    lastObservedLandscape: Boolean?,
    onLastObservedLandscapeChange: (Boolean?) -> Unit,
    enteredFullScreenByRotation: Boolean,
    onEnteredFullScreenByRotationChange: (Boolean) -> Unit,
    onFullScreenLandscapeLockedChange: (Boolean) -> Unit,
    onFullScreenChanged: (Boolean, Boolean) -> Unit,
    sensorController: AirMouseSensorController,
    airMouseSensitivity: Float,
    settings: DockSettings,
    effectiveTransport: ControlTransport,
    effectiveRdMode: RemoteMode,
    onReleaseAllHidInputs: () -> Unit,
    onResetTrackpadHoldState: () -> Unit,
    onHidMouseClick: (Int) -> Unit,
    onSetHidMouseButton: (Int, Boolean) -> Unit,
    onScrcpyMouseClick: (Int) -> Unit,
    onSetScrcpyMouseButton: (Int, Boolean) -> Unit,
    onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit,
    onVolumeLeftPressedChange: (Boolean) -> Unit,
    onVolumeRightPressedChange: (Boolean) -> Unit,
    onAirMouseLeftHeldChange: (Boolean) -> Unit,
    onVolumeMouseHandlerChanged: (((keyCode: Int, isDown: Boolean) -> Boolean)?) -> Unit
) {
    val hostRootView = LocalView.current
    val latestActivePane by rememberUpdatedState(activePane)
    val latestAirMouseMode by rememberUpdatedState(airMouseMode)
    val latestIsFullScreen by rememberUpdatedState(isFullScreen)
    val latestOnFullScreenChanged by rememberUpdatedState(onFullScreenChanged)
    val latestLastObservedLandscape by rememberUpdatedState(lastObservedLandscape)
    val latestEnteredByRotation by rememberUpdatedState(enteredFullScreenByRotation)

    DisposableEffect(hostRootView) {
        val listener = android.view.View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            if (v.width <= 0 || v.height <= 0) return@OnLayoutChangeListener
            val isLandscape = v.width > v.height
            val prev = latestLastObservedLandscape
            if (prev == null) {
                onLastObservedLandscapeChange(isLandscape)
                return@OnLayoutChangeListener
            }
            if (prev != isLandscape) {
                onLastObservedLandscapeChange(isLandscape)
                if (isLandscape &&
                    latestActivePane == ControlPane.TRACKPAD &&
                    !latestAirMouseMode &&
                    !latestIsFullScreen
                ) {
                    onEnteredFullScreenByRotationChange(true)
                    onFullScreenLandscapeLockedChange(false)
                    latestOnFullScreenChanged(true, false)
                } else if (!isLandscape && latestIsFullScreen && latestEnteredByRotation) {
                    onEnteredFullScreenByRotationChange(false)
                    onFullScreenLandscapeLockedChange(false)
                    latestOnFullScreenChanged(false, false)
                }
            }
        }
        hostRootView.addOnLayoutChangeListener(listener)
        if (hostRootView.width > 0 && hostRootView.height > 0 && latestLastObservedLandscape == null) {
            onLastObservedLandscapeChange(hostRootView.width > hostRootView.height)
        }
        onDispose {
            hostRootView.removeOnLayoutChangeListener(listener)
        }
    }

    if (isFullScreen) {
        BackHandler {
            onEnteredFullScreenByRotationChange(false)
            onFullScreenLandscapeLockedChange(false)
            onFullScreenChanged(false, false)
        }
    }

    LaunchedEffect(airMouseMode, airMouseSensitivity, settings.pinchThresholdMs2, settings.pinchGyroGate) {
        sensorController.airMouseEnabled = airMouseMode
        sensorController.pinchClickEnabled = false
        sensorController.pointerSensitivity = (airMouseSensitivity * 10f).coerceIn(6f, 36f)
        sensorController.setThresholdMs2(settings.pinchThresholdMs2)
        sensorController.setMaxGyroGate(settings.pinchGyroGate)
    }

    val controlScope = rememberCoroutineScope()
    val volumeState = remember {
        object {
            var holdActive = false
            var leftHeld = false
            var holdJob: Job? = null
        }
    }

    DisposableEffect(activePane, airMouseMode) {
        volumeState.holdActive = false
        volumeState.leftHeld = false
        volumeState.holdJob?.cancel()
        volumeState.holdJob = null
        onResetTrackpadHoldState()
        onReleaseAllHidInputs()
        if (activePane == ControlPane.TRACKPAD && airMouseMode) {
            sensorController.start()
        } else {
            sensorController.stop()
        }
        onDispose {
            sensorController.stop()
            volumeState.holdJob?.cancel()
            volumeState.holdJob = null
            volumeState.holdActive = false
            volumeState.leftHeld = false
            onResetTrackpadHoldState()
            onReleaseAllHidInputs()
        }
    }

    val latestTransport by rememberUpdatedState(effectiveTransport)
    val latestOnHidClick by rememberUpdatedState(onHidMouseClick)
    val latestOnSetHidBtn by rememberUpdatedState(onSetHidMouseButton)
    val latestOnScrcpyClick by rememberUpdatedState(onScrcpyMouseClick)
    val latestOnSetScrcpyBtn by rememberUpdatedState(onSetScrcpyMouseButton)
    val latestActiveRdMode by rememberUpdatedState(effectiveRdMode)
    val latestOnDispatchRdInput by rememberUpdatedState(onDispatchRemoteDesktopInput)
    val latestVolumeClickMode by rememberUpdatedState(settings.volumeKeyClickMode)

    DisposableEffect(activePane, settings.volumeKeyClickMode) {
        val handler: ((keyCode: Int, isDown: Boolean) -> Boolean)? =
            if (activePane == ControlPane.TRACKPAD && settings.volumeKeyClickMode != VolumeKeyClickMode.OFF) {
                { keyCode, isDown ->
                    val mode = latestVolumeClickMode
                    val triggerLeft = (mode == VolumeKeyClickMode.UP_LEFT_DOWN_RIGHT && keyCode == KeyEvent.KEYCODE_VOLUME_UP) ||
                        (mode == VolumeKeyClickMode.UP_RIGHT_DOWN_LEFT && keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
                    val triggerRight = (mode == VolumeKeyClickMode.UP_LEFT_DOWN_RIGHT && keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) ||
                        (mode == VolumeKeyClickMode.UP_RIGHT_DOWN_LEFT && keyCode == KeyEvent.KEYCODE_VOLUME_UP)
                    when {
                        triggerLeft -> {
                            onVolumeLeftPressedChange(isDown)
                            when (latestTransport) {
                                ControlTransport.BLUETOOTH_HID -> {
                                    if (isDown) {
                                        volumeState.holdJob?.cancel()
                                        volumeState.holdActive = false
                                        volumeState.holdJob = controlScope.launch {
                                            delay(280L)
                                            volumeState.holdActive = true
                                            volumeState.leftHeld = true
                                            onAirMouseLeftHeldChange(true)
                                            latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, true)
                                        }
                                    } else {
                                        volumeState.holdJob?.cancel()
                                        volumeState.holdJob = null
                                        if (volumeState.holdActive) {
                                            volumeState.holdActive = false
                                            volumeState.leftHeld = false
                                            onAirMouseLeftHeldChange(false)
                                            latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, false)
                                        } else {
                                            latestOnHidClick(BluetoothHidController.MOUSE_LEFT)
                                        }
                                    }
                                }
                                ControlTransport.REMOTE_DESKTOP -> {
                                    if (isDown) {
                                        volumeState.holdJob?.cancel()
                                        volumeState.holdActive = false
                                        volumeState.holdJob = controlScope.launch {
                                            delay(280L)
                                            volumeState.holdActive = true
                                            volumeState.leftHeld = true
                                            onAirMouseLeftHeldChange(true)
                                            latestOnDispatchRdInput(latestActiveRdMode, "Mouse left down")
                                        }
                                    } else {
                                        volumeState.holdJob?.cancel()
                                        volumeState.holdJob = null
                                        if (volumeState.holdActive) {
                                            volumeState.holdActive = false
                                            volumeState.leftHeld = false
                                            onAirMouseLeftHeldChange(false)
                                            latestOnDispatchRdInput(latestActiveRdMode, "Mouse left up")
                                        } else {
                                            latestOnDispatchRdInput(latestActiveRdMode, "Mouse left click")
                                        }
                                    }
                                }
                                else -> {
                                    if (isDown) {
                                        volumeState.holdJob?.cancel()
                                        volumeState.holdActive = false
                                        volumeState.holdJob = controlScope.launch {
                                            delay(280L)
                                            volumeState.holdActive = true
                                            volumeState.leftHeld = true
                                            onAirMouseLeftHeldChange(true)
                                            latestOnSetScrcpyBtn(BluetoothHidController.MOUSE_LEFT, true)
                                        }
                                    } else {
                                        volumeState.holdJob?.cancel()
                                        volumeState.holdJob = null
                                        if (volumeState.holdActive) {
                                            volumeState.holdActive = false
                                            volumeState.leftHeld = false
                                            onAirMouseLeftHeldChange(false)
                                            latestOnSetScrcpyBtn(BluetoothHidController.MOUSE_LEFT, false)
                                        } else {
                                            latestOnScrcpyClick(BluetoothHidController.MOUSE_LEFT)
                                        }
                                    }
                                }
                            }
                            true
                        }
                        triggerRight -> {
                            onVolumeRightPressedChange(isDown)
                            if (isDown) {
                                when (latestTransport) {
                                    ControlTransport.BLUETOOTH_HID -> latestOnHidClick(BluetoothHidController.MOUSE_RIGHT)
                                    ControlTransport.REMOTE_DESKTOP -> latestOnDispatchRdInput(latestActiveRdMode, "Mouse right click")
                                    else -> latestOnScrcpyClick(BluetoothHidController.MOUSE_RIGHT)
                                }
                            }
                            true
                        }
                        else -> false
                    }
                }
            } else {
                null
            }
        onVolumeMouseHandlerChanged(handler)
        onDispose {
            volumeState.holdJob?.cancel()
            volumeState.holdJob = null
            if (volumeState.holdActive || volumeState.leftHeld) {
                volumeState.holdActive = false
                volumeState.leftHeld = false
                onAirMouseLeftHeldChange(false)
                when (latestTransport) {
                    ControlTransport.BLUETOOTH_HID -> latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, false)
                    ControlTransport.REMOTE_DESKTOP -> latestOnDispatchRdInput(latestActiveRdMode, "Mouse left up")
                    else -> latestOnSetScrcpyBtn(BluetoothHidController.MOUSE_LEFT, false)
                }
            }
            onVolumeLeftPressedChange(false)
            onVolumeRightPressedChange(false)
            onVolumeMouseHandlerChanged(null)
        }
    }
}

@Composable
internal fun ControlDialogsHost(
    context: Context,
    pendingHidProfileSwitch: HidControllerProfile?,
    onDismissHidProfileSwitch: () -> Unit,
    onConfirmHidProfileSwitch: (HidControllerProfile) -> Unit,
    showGamepadCustomize: Boolean,
    onDismissGamepadCustomize: () -> Unit,
    vnc: Boolean,
    bluetooth: Boolean,
    analog: Boolean,
    moonPad: Boolean,
    dock: com.example.DockLinkApplication?,
    hidState: BluetoothHidState,
    settings: DockSettings,
    moonlightVPlusConfig: MoonlightVPlusConfig,
    dsuServerStatus: DsuServerStatus,
    activeControllerProfileName: String?,
    onSetGamepadAppearance: (Float, Float, Boolean) -> Unit,
    onSetGamepadVibrationIntensity: (Float) -> Unit,
    onTestGamepadVibration: (Float) -> Unit,
    onSetGamepadStyle: (GamepadStyle) -> Unit,
    onSetGamepadLayoutConfig: (GamepadLayoutMode, GamepadTouchpadVisibility, Boolean) -> Unit,
    onSetGamepadGyro: (Boolean, Float) -> Unit,
    onSetGamepadGyroTarget: (GamepadGyroTarget) -> Unit,
    onSetGamepadAnalogTriggers: (Boolean) -> Unit,
    onSetGamepadDigitalTriggerButtons: (Boolean) -> Unit,
    onSetGamepadReportIntervalMs: (Int) -> Unit,
    onSetGamepadFreeSticks: (Boolean) -> Unit,
    onSetGamepadAbxyHoldLock: (Boolean) -> Unit,
    onSetGamepadStickClickL3R3: (Boolean) -> Unit,
    onSetGamepadDsuServerEnabled: (Boolean) -> Unit,
    onSetGamepadHidProfile: (HidControllerProfile) -> Unit,
    onPromptHidProfileSwitch: (HidControllerProfile) -> Unit,
    onSetGamepadButtonBoxCount: (Int) -> Unit,
    onSetGamepadShowReadouts: (Boolean) -> Unit,
    onAddGamepadMacro: (String, Int, List<Int>, Boolean) -> Unit,
    onRenameGamepadMacro: (String, String) -> Unit,
    onToggleGamepadMacroTurbo: (String) -> Unit,
    onDeleteGamepadMacro: (String) -> Unit,
    onApplyGamepadGenrePreset: (GamepadGenrePreset) -> Unit,
    onSetGamepadGeometryLayout: (GamepadGeometryLayout) -> Unit,
    onSaveGamepadSpecialistSubModes: (Int, Boolean, Boolean) -> Unit,
    onEnterEditLayoutMode: () -> Unit,
    onResetGamepadCustomization: () -> Unit,
    showMediaMacrosDialog: Boolean,
    onDismissMediaMacrosDialog: () -> Unit,
    onAddMediaMacro: (String, MediaMacroActionType, String) -> Unit,
    onUpdateMediaMacro: (MediaRemoteMacro) -> Unit,
    onDeleteMediaMacro: (String) -> Unit,
    onResetMediaMacros: () -> Unit,
    showMediaQuickKeyboard: Boolean,
    onDismissMediaQuickKeyboard: () -> Unit,
    effectiveTransport: ControlTransport,
    effectiveRdMode: RemoteMode,
    onHidText: (String) -> Unit,
    onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit,
    onAdbText: (String) -> Unit,
    onSendKeyWithStickyMods: (Byte, Int?) -> Unit,
    showRadialMenu: Boolean,
    onDismissRadialMenu: () -> Unit,
    octagonalStickGate: Boolean,
    onToggleOctagonalStickGate: () -> Unit,
    onHidKeyTap: (Byte, Byte) -> Unit,
    onAdbKey: (Int) -> Unit,
    onAdbKeyWithMeta: (Int, Int) -> Unit = { key, _ -> onAdbKey(key) },
    showGamepadSlotsDialog: Boolean,
    gamepadQuickSlots: List<GamepadQuickSlot>,
    onSaveGamepadQuickSlots: (List<GamepadQuickSlot>) -> Unit,
    onDismissGamepadSlotsDialog: () -> Unit,
    showMouseSlotsDialog: Boolean = false,
    mouseQuickSlots: List<com.example.ui.components.MouseLayoutVariant> = com.example.ui.components.MouseLayoutVariant.DEFAULT_SLOTS,
    onSaveMouseQuickSlots: (List<com.example.ui.components.MouseLayoutVariant>) -> Unit = {},
    onDismissMouseSlotsDialog: () -> Unit = {},
    showKeyboardSlotsDialog: Boolean = false,
    keyboardQuickSlots: List<KeyboardLayoutVariant> = KeyboardLayoutVariant.DEFAULT_SLOTS,
    onSaveKeyboardQuickSlots: (List<KeyboardLayoutVariant>) -> Unit = {},
    onDismissKeyboardSlotsDialog: () -> Unit = {},
    showMediaSlotsDialog: Boolean = false,
    mediaQuickSlots: List<MediaLayoutVariant> = MediaLayoutVariant.DEFAULT_SLOTS,
    onSaveMediaQuickSlots: (List<MediaLayoutVariant>) -> Unit = {},
    onDismissMediaSlotsDialog: () -> Unit = {}
) {
    ControlScreenDialogs(
        pendingHidProfileSwitch = pendingHidProfileSwitch,
        onDismissHidProfileSwitch = onDismissHidProfileSwitch,
        onConfirmHidProfileSwitch = onConfirmHidProfileSwitch,
        showGamepadCustomize = showGamepadCustomize,
        onDismissGamepadCustomize = onDismissGamepadCustomize,
        vnc = vnc,
        bluetooth = bluetooth,
        analog = analog,
        moonPad = moonPad,
        dock = dock,
        hidState = hidState,
        settings = settings,
        moonlightVPlusConfig = moonlightVPlusConfig,
        dsuServerStatus = dsuServerStatus,
        activeControllerProfileName = activeControllerProfileName,
        onSetGamepadAppearance = onSetGamepadAppearance,
        onSetGamepadVibrationIntensity = onSetGamepadVibrationIntensity,
        onTestGamepadVibration = onTestGamepadVibration,
        onSetGamepadStyle = onSetGamepadStyle,
        onSetGamepadLayoutConfig = onSetGamepadLayoutConfig,
        onSetGamepadGyro = onSetGamepadGyro,
        onSetGamepadGyroTarget = onSetGamepadGyroTarget,
        onSetGamepadAnalogTriggers = onSetGamepadAnalogTriggers,
        onSetGamepadDigitalTriggerButtons = onSetGamepadDigitalTriggerButtons,
        onSetGamepadReportIntervalMs = onSetGamepadReportIntervalMs,
        onSetGamepadFreeSticks = onSetGamepadFreeSticks,
        onSetGamepadAbxyHoldLock = onSetGamepadAbxyHoldLock,
        onSetGamepadStickClickL3R3 = onSetGamepadStickClickL3R3,
        onSetGamepadDsuServerEnabled = onSetGamepadDsuServerEnabled,
        onSetGamepadHidProfile = onSetGamepadHidProfile,
        onPromptHidProfileSwitch = onPromptHidProfileSwitch,
        onSetGamepadButtonBoxCount = onSetGamepadButtonBoxCount,
        onSetGamepadShowReadouts = onSetGamepadShowReadouts,
        onAddGamepadMacro = onAddGamepadMacro,
        onRenameGamepadMacro = onRenameGamepadMacro,
        onToggleGamepadMacroTurbo = onToggleGamepadMacroTurbo,
        onDeleteGamepadMacro = onDeleteGamepadMacro,
        onApplyGamepadGenrePreset = onApplyGamepadGenrePreset,
        onSetGamepadGeometryLayout = onSetGamepadGeometryLayout,
        onSaveGamepadSpecialistSubModes = onSaveGamepadSpecialistSubModes,
        onEnterEditLayoutMode = onEnterEditLayoutMode,
        onResetGamepadCustomization = onResetGamepadCustomization,
        showMediaMacrosDialog = showMediaMacrosDialog,
        onDismissMediaMacrosDialog = onDismissMediaMacrosDialog,
        onAddMediaMacro = onAddMediaMacro,
        onUpdateMediaMacro = onUpdateMediaMacro,
        onDeleteMediaMacro = onDeleteMediaMacro,
        onResetMediaMacros = onResetMediaMacros,
        showMediaQuickKeyboard = showMediaQuickKeyboard,
        onDismissMediaQuickKeyboard = onDismissMediaQuickKeyboard,
        transport = effectiveTransport,
        activeRdMode = effectiveRdMode,
        onHidText = onHidText,
        onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
        onAdbText = onAdbText,
        onSendKeyWithStickyMods = onSendKeyWithStickyMods
    )

    val latestOnHidKeyTap by rememberUpdatedState(onHidKeyTap)
    val latestOnDispatchRd by rememberUpdatedState(onDispatchRemoteDesktopInput)
    val latestOnAdbKeyWithMeta by rememberUpdatedState(onAdbKeyWithMeta)
    val latestOnToggleGate by rememberUpdatedState(onToggleOctagonalStickGate)
    val radialActions = remember(effectiveTransport, effectiveRdMode, octagonalStickGate) {
        val ctrl = BluetoothHidController.MOD_CTRL.toInt()
        val alt = BluetoothHidController.MOD_ALT.toInt()
        val shift = BluetoothHidController.MOD_SHIFT.toInt()
        val meta = BluetoothHidController.MOD_META.toInt()
        fun hidModsToAndroidMeta(mod: Int): Int =
            (if ((mod and ctrl) != 0) KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON else 0) or
                (if ((mod and alt) != 0) KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON else 0) or
                (if ((mod and shift) != 0) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0) or
                (if ((mod and meta) != 0) KeyEvent.META_META_ON or KeyEvent.META_META_LEFT_ON else 0)
        fun sendCombo(usage: Byte, mod: Byte, adbKey: Int?) {
            val modInt = mod.toInt() and 0xFF
            when (effectiveTransport) {
                ControlTransport.BLUETOOTH_HID -> latestOnHidKeyTap(usage, mod)
                ControlTransport.REMOTE_DESKTOP -> latestOnDispatchRd(
                    effectiveRdMode,
                    "Key usage=${usage.toInt() and 0xFF} mod=$modInt"
                )
                else -> {
                    if (adbKey != null) latestOnAdbKeyWithMeta(adbKey, hidModsToAndroidMeta(modInt))
                }
            }
        }
        listOf(
            RadialShortcutAction("cad", "Ctrl+Alt+Del", emphasized = true) {
                sendCombo(com.example.core.hid.HidKeyMap.KEY_DELETE, (ctrl or alt).toByte(), 112)
            },
            RadialShortcutAction("taskmgr", "TaskMgr") {
                sendCombo(com.example.core.hid.HidKeyMap.KEY_ESC, (ctrl or shift).toByte(), 111)
            },
            RadialShortcutAction("alttab", "Alt+Tab") {
                sendCombo(com.example.core.hid.HidKeyMap.KEY_TAB, alt.toByte(), 61)
            },
            RadialShortcutAction("osd", "OS+D") {
                sendCombo(0x07.toByte(), meta.toByte(), KeyEvent.KEYCODE_D)
            },
            RadialShortcutAction("copy", "Copy") {
                sendCombo(0x06.toByte(), ctrl.toByte(), KeyEvent.KEYCODE_C)
            },
            RadialShortcutAction("paste", "Paste") {
                sendCombo(0x19.toByte(), ctrl.toByte(), KeyEvent.KEYCODE_V)
            },
            RadialShortcutAction(
                "gate",
                if (octagonalStickGate) "8-Gate ON" else "8-Gate",
                emphasized = octagonalStickGate
            ) {
                latestOnToggleGate()
            },
            RadialShortcutAction("esc", "Esc") {
                sendCombo(com.example.core.hid.HidKeyMap.KEY_ESC, 0, 111)
            }
        )
    }

    RadialShortcutDialog(
        visible = showRadialMenu,
        actions = radialActions,
        onDismiss = onDismissRadialMenu
    )

    if (showGamepadSlotsDialog) {
        GamepadQuickSlotsDialog(
            selectedSlots = gamepadQuickSlots,
            onSave = { nextSlots ->
                onSaveGamepadQuickSlots(nextSlots)
                saveGamepadQuickSlots(context, nextSlots)
                onDismissGamepadSlotsDialog()
            },
            onDismiss = onDismissGamepadSlotsDialog
        )
    }
    if (showMouseSlotsDialog) {
        com.example.ui.components.MouseQuickSlotsDialog(
            selectedSlots = mouseQuickSlots,
            onSave = { nextSlots ->
                onSaveMouseQuickSlots(nextSlots)
                com.example.ui.components.saveMouseQuickSlots(context, nextSlots)
                onDismissMouseSlotsDialog()
            },
            onDismiss = onDismissMouseSlotsDialog
        )
    }
    if (showKeyboardSlotsDialog) {
        com.example.ui.components.KeyboardQuickSlotsDialog(
            selectedSlots = keyboardQuickSlots,
            onSave = { nextSlots ->
                onSaveKeyboardQuickSlots(nextSlots)
                com.example.ui.components.saveKeyboardQuickSlots(context, nextSlots)
                onDismissKeyboardSlotsDialog()
            },
            onDismiss = onDismissKeyboardSlotsDialog
        )
    }
    if (showMediaSlotsDialog) {
        com.example.ui.components.MediaQuickSlotsDialog(
            selectedSlots = mediaQuickSlots,
            onSave = { nextSlots ->
                onSaveMediaQuickSlots(nextSlots)
                com.example.ui.components.saveMediaQuickSlots(context, nextSlots)
                onDismissMediaSlotsDialog()
            },
            onDismiss = onDismissMediaSlotsDialog
        )
    }
}
