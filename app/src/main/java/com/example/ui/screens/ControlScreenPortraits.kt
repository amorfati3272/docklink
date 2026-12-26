package com.example.ui.screens

import android.content.Context
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.Devices
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Touchpad
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.Usb
import com.example.ui.icons.filled.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.DsuServerStatus
import com.example.core.hid.HidControllerProfile
import com.example.core.model.AdbConnectionState
import com.example.core.model.MediaMacroActionType
import com.example.core.model.MediaRemoteMacro
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.terminal.DockTerminalContext
import com.example.core.vnc.VncSessionState
import com.example.core.wear.AirMouseSensorController
import com.example.data.DockSettings
import com.example.data.GamepadControlOffset
import com.example.data.GamepadGenrePreset
import com.example.data.GamepadGeometryLayout
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.data.TrackpadAccelCurve
import com.example.data.VolumeKeyClickMode
import com.example.ui.components.DockKeyboardMode
import com.example.ui.components.DockTerminalOverlay
import com.example.ui.components.LocalIsAndroidTv
import com.example.ui.components.GamepadQuickSlot
import com.example.ui.components.GamepadQuickSlotsDialog
import com.example.ui.components.KeyboardLayoutVariant
import com.example.ui.components.MechKeycapTheme
import com.example.ui.components.MechSwitchSound
import com.example.ui.components.MediaLayoutVariant
import com.example.ui.components.MouseLayoutVariant
import com.example.ui.components.RadialShortcutAction
import com.example.ui.components.RadialShortcutDialog
import com.example.ui.components.StandardTransportCycleTile
import com.example.ui.components.StripChoice
import com.example.ui.components.T9Language
import com.example.ui.components.VirtualGamepadControllerState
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
                                ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> {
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
                                ControlTransport.REMOTE_DESKTOP -> if (isDown) {
                                    latestOnDispatchRdInput(latestActiveRdMode, "Mouse left click")
                                }
                            }
                            true
                        }
                        triggerRight -> {
                            onVolumeRightPressedChange(isDown)
                            if (isDown) {
                                when (latestTransport) {
                                    ControlTransport.BLUETOOTH_HID -> latestOnHidClick(BluetoothHidController.MOUSE_RIGHT)
                                    ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> latestOnScrcpyClick(BluetoothHidController.MOUSE_RIGHT)
                                    ControlTransport.REMOTE_DESKTOP -> latestOnDispatchRdInput(latestActiveRdMode, "Mouse right click")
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
                if (latestTransport == ControlTransport.BLUETOOTH_HID) {
                    latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, false)
                } else if (latestTransport == ControlTransport.SCRCPY || latestTransport == ControlTransport.SHARE_INPUT || latestTransport == ControlTransport.ALL) {
                    latestOnSetScrcpyBtn(BluetoothHidController.MOUSE_LEFT, false)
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
    showGamepadSlotsDialog: Boolean,
    gamepadQuickSlots: List<GamepadQuickSlot>,
    onSaveGamepadQuickSlots: (List<GamepadQuickSlot>) -> Unit,
    onDismissGamepadSlotsDialog: () -> Unit,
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

    val radialActions = remember(effectiveTransport, effectiveRdMode, octagonalStickGate) {
        val ctrl = BluetoothHidController.MOD_CTRL.toInt()
        val alt = BluetoothHidController.MOD_ALT.toInt()
        val shift = BluetoothHidController.MOD_SHIFT.toInt()
        val meta = BluetoothHidController.MOD_META.toInt()
        fun sendCombo(usage: Byte, mod: Byte, adbKey: Int?) {
            when (effectiveTransport) {
                ControlTransport.BLUETOOTH_HID -> onHidKeyTap(usage, mod)
                ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(
                    effectiveRdMode,
                    "Key usage=${usage.toInt() and 0xFF} mod=${mod.toInt() and 0xFF}"
                )
                ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> {
                    if (adbKey != null) onAdbKey(adbKey)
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
                sendCombo(com.example.core.hid.HidKeyMap.KEY_TAB, alt.toByte(), 187)
            },
            RadialShortcutAction("osd", "OS+D") {
                sendCombo(0x07.toByte(), meta.toByte(), 3)
            },
            RadialShortcutAction("copy", "Copy") {
                sendCombo(0x06.toByte(), ctrl.toByte(), 278)
            },
            RadialShortcutAction("paste", "Paste") {
                sendCombo(0x19.toByte(), ctrl.toByte(), 279)
            },
            RadialShortcutAction(
                "gate",
                if (octagonalStickGate) "8-Gate ON" else "8-Gate",
                emphasized = octagonalStickGate
            ) {
                onToggleOctagonalStickGate()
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

@Composable
internal fun ControlMainDeckShell(
    transport: ControlTransport,
    availableTransports: List<ControlTransport>,
    onSelectTransport: (ControlTransport) -> Unit,
    connectionExpanded: Boolean,
    onConnectionExpandedChange: (Boolean) -> Unit,
    activePane: ControlPane,
    panes: List<ControlPane>,
    onSelectPane: (ControlPane) -> Unit,
    availableRdModes: List<RemoteMode>,
    effectiveRdMode: RemoteMode,
    onSelectRdModeId: (String) -> Unit,
    onOpenRemoteDesktopTab: () -> Unit,
    effectiveTransport: ControlTransport,
    effectiveHidProfile: HidControllerProfile,
    bluetooth: Boolean,
    analog: Boolean,
    useRelativeMouse: Boolean,
    settings: DockSettings,
    moonlightVPlusConfig: MoonlightVPlusConfig,
    moonlightSessionState: MoonlightSessionState,
    vncSessionState: VncSessionState,
    sunshineHost: String,
    dsuServerStatus: DsuServerStatus,
    hidState: BluetoothHidState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    availableShareTargets: List<ShareInputTarget>,
    shareTarget: ShareInputTarget,
    onSelectShareTarget: (ShareInputTarget) -> Unit,
    selectedTarget: String?,
    sharing: Boolean,
    padDevices: List<Pair<Int, String>>,
    source: Int?,
    onToggleSharedPad: (Int) -> Unit,
    streamConfig: StreamConfig,
    streamTelemetry: StreamTelemetry,
    onUpdateStreamConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onStartInputPassthrough: () -> Unit,
    onStopInputPassthrough: () -> Unit,
    gamepadState: VirtualGamepadControllerState,
    octagonalStickGate: Boolean,
    editGamepadLayoutMode: Boolean,
    onEditGamepadLayoutModeChange: (Boolean) -> Unit,
    onSetGamepadControlOffsets: (Map<String, GamepadControlOffset>) -> Unit,
    onRenameButtonBoxLabel: (Int, String) -> Unit,
    onHidWheelReport: (Int, Int, Int, Int, Int, Int, Boolean) -> Unit,
    onHidFlightReport: (Int, Int, Int, Int, Int, Int, Boolean) -> Unit,
    onHidMotionReport: (Int, Int, Int, Int, Int, Int, Int, Int, Boolean) -> Unit,
    onHidButtonBoxReport: (Set<Int>) -> Unit,
    onHidAdvancedExtras: (Int, Int, Int) -> Unit,
    onHidAdvancedGyroAxes: (Int, Int) -> Unit,
    onResetHidGamepad: () -> Unit,
    cycleGamepadStyle: () -> Unit,
    selectGamepadStyle: (GamepadStyle) -> Unit,
    onSetGamepadGyro: (Boolean, Float) -> Unit,
    onShowGamepadCustomize: () -> Unit,
    activeGamepadQuickSlot: GamepadQuickSlot,
    gamepadQuickSlots: List<GamepadQuickSlot>,
    onCycleGamepadSlot: () -> Unit,
    onApplyGamepadSlot: (GamepadQuickSlot) -> Unit,
    onOpenGamepadSlots: () -> Unit,
    airMouseMode: Boolean,
    onAirMouseModeChange: (Boolean) -> Unit,
    airMouseSensitivity: Float,
    onAirMouseSensitivityChange: (Float) -> Unit,
    trackpadSensitivity: Float,
    onTrackpadSensitivityChange: (Float) -> Unit,
    speedPanelExpanded: Boolean,
    onSpeedPanelExpandedChange: (Boolean) -> Unit,
    showPhysicalButtons: Boolean,
    onTogglePhysicalButtons: () -> Unit,
    onSetNaturalScroll: (Boolean) -> Unit,
    onSetVolumeKeyClickMode: (VolumeKeyClickMode) -> Unit = {},
    onSetTrackpadAccelCurve: (TrackpadAccelCurve) -> Unit = {},
    onRecenterAirMouse: () -> Unit,
    dragLocked: Boolean,
    onUnlockDrag: () -> Unit,
    longPressHeld: Boolean,
    onLongPressHeldChange: (Boolean) -> Unit,
    touchpadLeftHeld: Boolean,
    onTouchpadLeftHeldChange: (Boolean) -> Unit,
    airMouseLeftHeld: Boolean,
    onAirMouseLeftHeldChange: (Boolean) -> Unit,
    volumeLeftPressed: Boolean,
    volumeRightPressed: Boolean,
    showRecenteredBadge: Boolean,
    effectiveMouseMove: (Int, Int, Int) -> Unit,
    effectiveMouseClick: (Int) -> Unit,
    effectiveSetMouseButton: (Int, Boolean) -> Unit,
    effectiveZoomWheel: (Int) -> Unit,
    onHidMouseMove: (Int, Int, Int) -> Unit,
    onHidMouseClick: (Int) -> Unit,
    onScrcpyMouseMove: (Int, Int, Int) -> Unit,
    onScrcpyMouseClick: (Int) -> Unit,
    onAdbTap: (Float, Float) -> Unit,
    onAdbSwipe: (Float, Float, Float, Float) -> Unit,
    onAdbKey: (Int) -> Unit,
    onAdbText: (String) -> Unit,
    ctrlHeld: Boolean,
    altHeld: Boolean,
    shiftHeld: Boolean,
    metaHeld: Boolean,
    onToggleCtrl: () -> Unit,
    onToggleAlt: () -> Unit,
    onToggleShift: () -> Unit,
    onToggleMeta: () -> Unit,
    onSendKeyWithStickyMods: (Byte, Int?) -> Unit,
    onOpenRadialMenu: () -> Unit,
    keyboardMechanicalMode: Boolean,
    keyboardT9Mode: Boolean,
    onToggleKeyboardMode: () -> Unit,
    onSelectKeyboardMode: (DockKeyboardMode) -> Unit,
    t9Language: T9Language,
    onSelectT9Language: (T9Language) -> Unit,
    keyboardTuneExpanded: Boolean,
    onToggleKeyboardTuneExpanded: () -> Unit,
    mechSwitchSound: MechSwitchSound,
    onSelectSound: (MechSwitchSound) -> Unit,
    mechKeycapTheme: MechKeycapTheme,
    onSelectTheme: (MechKeycapTheme) -> Unit,
    onSetShowKeyboardModifiers: (Boolean) -> Unit,
    onHidKeyTap: (Byte, Byte) -> Unit,
    onHidText: (String) -> Unit,
    onUpdateMoonlightVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit,
    onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit,
    onEnableHid: () -> Unit,
    onDisconnectHost: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onRefreshHosts: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onOpenConnectionHub: () -> Unit = {},
    onConnectHost: (String) -> Unit,
    onConnectScrcpyControl: () -> Unit,
    onScrcpyExpandNotifs: () -> Unit,
    onScrcpyRotate: () -> Unit,
    onScrcpyBackOrWake: (Boolean) -> Unit,
    onEnterFullScreen: () -> Unit,
    onRequestLandscape: () -> Unit,
    onHidConsumerKey: (Int) -> Unit,
    onExecuteMediaMacro: (MediaRemoteMacro, Boolean) -> Unit,
    onShowMediaMacrosDialog: () -> Unit,
    onShowMediaQuickKeyboard: () -> Unit,
    mediaMultimediaMode: Boolean,
    onSetMediaMode: (Boolean) -> Unit,
    multimediaPointerSpeed: Float,
    onMultimediaPointerSpeedChange: (Float) -> Unit,
    multimediaScrollSpeed: Float,
    onMultimediaScrollSpeedChange: (Float) -> Unit,
    mediaTuneExpanded: Boolean,
    onToggleMediaTuneExpanded: () -> Unit,
    showTerminalOverlay: Boolean,
    onShowTerminalOverlayChange: (Boolean) -> Unit,
    terminalLines: List<String>,
    termuxInstalled: Boolean,
    onRunTerminalCommand: (String) -> Unit,
    onOpenTermux: () -> Unit,
    onOpenShareInput: () -> Unit,
    mouseLayout: MouseLayoutVariant = MouseLayoutVariant.TRACKPAD,
    onSelectMouseLayout: (MouseLayoutVariant) -> Unit = {},
    onToggleMouseMode: () -> Unit = {},
    keyboardLayout: KeyboardLayoutVariant = KeyboardLayoutVariant.LIVE,
    onSelectKeyboardLayout: (KeyboardLayoutVariant) -> Unit = {},
    keyboardQuickSlots: List<KeyboardLayoutVariant> = KeyboardLayoutVariant.DEFAULT_SLOTS,
    onCycleKeyboardSlot: () -> Unit = {},
    onOpenKeyboardSlots: () -> Unit = {},
    mediaLayout: MediaLayoutVariant = MediaLayoutVariant.REMOTE,
    onSelectMediaLayout: (MediaLayoutVariant) -> Unit = {},
    mediaQuickSlots: List<MediaLayoutVariant> = MediaLayoutVariant.DEFAULT_SLOTS,
    onCycleMediaSlot: () -> Unit = {},
    onOpenMediaSlots: () -> Unit = {}
) {
    val uhidShareActive = streamTelemetry.isStreaming && streamTelemetry.transportLabel.startsWith("UHID Share")
    val isLiveConnected = when (transport) {
        ControlTransport.ALL -> (hidState.connectedHostName != null) || (adbState == AdbConnectionState.CONNECTED) || moonlightSessionState.enetConnected || (vncSessionState.isConnected && vncSessionState.inputReady) || sharing || uhidShareActive
        ControlTransport.REMOTE_DESKTOP -> when (effectiveRdMode) {
            RemoteMode.VNC -> vncSessionState.isConnected && vncSessionState.inputReady
            RemoteMode.MOONLIGHT -> moonlightSessionState.enetConnected
            else -> true
        }
        ControlTransport.BLUETOOTH_HID -> hidState.connectedHostName != null
        ControlTransport.SCRCPY -> adbState == AdbConnectionState.CONNECTED
        ControlTransport.SHARE_INPUT -> sharing || uhidShareActive || selectedTarget != null
    }
    val statusDotColor = when {
        transport == ControlTransport.ALL && isLiveConnected -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.ALL -> MaterialTheme.colorScheme.primary
        transport == ControlTransport.SHARE_INPUT && (sharing || uhidShareActive) -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.SHARE_INPUT && selectedTarget != null -> MaterialTheme.colorScheme.primary
        transport == ControlTransport.SHARE_INPUT -> MaterialTheme.colorScheme.tertiary
        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.VNC && vncSessionState.inputReady -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.VNC -> MaterialTheme.colorScheme.tertiary
        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.MOONLIGHT && moonlightSessionState.enetConnected -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.MOONLIGHT && moonlightSessionState.hostInfo?.isPaired == true -> MaterialTheme.colorScheme.primary
        transport == ControlTransport.REMOTE_DESKTOP -> MaterialTheme.colorScheme.tertiary
        transport == ControlTransport.BLUETOOTH_HID && hidState.connectedHostName != null -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.SCRCPY && adbState == AdbConnectionState.CONNECTED -> MaterialTheme.colorScheme.primary
        transport == ControlTransport.BLUETOOTH_HID && hidState.isRegistered -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outline
    }
    val sharedPadName = padDevices.firstOrNull { it.first == source }?.second
    val activeBtProfile = remember(settings.savedDeviceProfiles, hidState.connectedHostAddress, hidState.connectedHostName) {
        if (hidState.connectedHostAddress.isNullOrBlank() && hidState.connectedHostName.isNullOrBlank()) null
        else com.example.core.model.DeviceProfileMatcher.findForBluetooth(
            profiles = settings.savedDeviceProfiles,
            macAddress = hidState.connectedHostAddress.orEmpty(),
            btName = hidState.connectedHostName.orEmpty()
        )
    }
    val activeAdbProfile = remember(settings.savedDeviceProfiles, connectedEndpoint) {
        if (connectedEndpoint.isNullOrBlank()) null
        else {
            val host = connectedEndpoint.substringBefore(":")
            val port = connectedEndpoint.substringAfter(":", "5555").toIntOrNull() ?: 5555
            com.example.core.model.DeviceProfileMatcher.findForAdb(
                profiles = settings.savedDeviceProfiles,
                host = host,
                port = port
            )
        }
    }
    val activeLayoutLabel = when (activePane) {
        ControlPane.TRACKPAD -> stringResource(
            if (airMouseMode) MouseLayoutVariant.AIR_MOUSE.labelRes else mouseLayout.labelRes
        )
        ControlPane.GAMEPAD -> activeGamepadQuickSlot.label
        ControlPane.KEYBOARD -> when {
            keyboardT9Mode -> stringResource(KeyboardLayoutVariant.T9.labelRes)
            keyboardMechanicalMode && keyboardLayout == KeyboardLayoutVariant.LIVE ->
                stringResource(KeyboardLayoutVariant.MECHANICAL.labelRes)
            else -> stringResource(keyboardLayout.labelRes)
        }
        ControlPane.MEDIA -> if (mediaMultimediaMode && mediaLayout == MediaLayoutVariant.REMOTE) {
            stringResource(MediaLayoutVariant.MULTIMEDIA.labelRes)
        } else {
            stringResource(mediaLayout.labelRes)
        }
    }
    val activeModeSummary = activeLayoutLabel

    val compactConnectionTitle = when (transport) {
        ControlTransport.ALL -> when {
            hidState.connectedHostName != null -> "$activeModeSummary · BT (${hidState.connectedHostName})"
            adbState == AdbConnectionState.CONNECTED -> "$activeModeSummary · scrcpy (${connectedEndpoint ?: ""})"
            moonlightSessionState.enetConnected -> "$activeModeSummary · Moonlight"
            vncSessionState.isConnected -> "$activeModeSummary · VNC"
            sharing || uhidShareActive -> "$activeModeSummary · UHID Share"
            else -> activeModeSummary
        }
        ControlTransport.SHARE_INPUT -> when {
            sharing && sharedPadName != null -> "Share · $sharedPadName → ${shareTarget.shortCode}"
            uhidShareActive -> "Share · ${shareTarget.label} LIVE"
            else -> "Share Input · ${shareTarget.label}"
        }
        ControlTransport.REMOTE_DESKTOP -> when (effectiveRdMode) {
            RemoteMode.VNC -> "${vncSessionState.endpoint.ifBlank { "VNC" }} · RFB"
            RemoteMode.MOONLIGHT -> {
                val target = moonlightSessionState.hostInfo?.hostName?.ifBlank { sunshineHost }
                    ?: sunshineHost.ifBlank { "Moonlight" }
                "$target · ${moonlightVPlusConfig.controllerSpoof.shortLabel}"
            }
            else -> "${effectiveRdMode.title} · RD"
        }
        ControlTransport.BLUETOOTH_HID -> activeBtProfile?.displayName
            ?: hidState.connectedHostName
            ?: stringResource(
                if (hidState.isRegistered) R.string.control_hid_ready_tap else R.string.control_hid_standby_tap
            )
        ControlTransport.SCRCPY -> if (adbState == AdbConnectionState.CONNECTED) {
            "scrcpy · ${activeAdbProfile?.displayName ?: connectedEndpoint ?: stringResource(R.string.action_connect)}"
        } else {
            "scrcpy / ADB · Not connected"
        }
    }

    val isTv = LocalIsAndroidTv.current
    val effectivePanes = remember(panes, isTv) {
        if (isTv) {
            panes.filter { it == ControlPane.MEDIA || it == ControlPane.KEYBOARD }
                .ifEmpty { listOf(ControlPane.MEDIA, ControlPane.KEYBOARD) }
        } else {
            panes
        }
    }
    LaunchedEffect(isTv, activePane) {
        if (isTv && (activePane == ControlPane.TRACKPAD || activePane == ControlPane.GAMEPAD)) {
            onSelectPane(ControlPane.MEDIA)
        }
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isPhoneLandscape = !isTv && maxWidth > maxHeight && maxHeight < 520.dp
        val isWide = isTv || maxWidth >= 760.dp
        val contentMaxWidth = if (isWide || isPhoneLandscape) 1040.dp else 680.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = contentMaxWidth)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Transparent)
                    .padding(
                        horizontal = if (isWide) 16.dp else 12.dp,
                        vertical = if (isPhoneLandscape) 4.dp else 8.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(if (isPhoneLandscape) 4.dp else 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = { onConnectionExpandedChange(!connectionExpanded) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (isLiveConnected) statusDotColor.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("control_connection_drawer_toggle")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(statusDotColor)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = compactConnectionTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        transport == ControlTransport.SHARE_INPUT && sharing ->
                                            "SHARING PAD LIVE • tap to configure"
                                        transport == ControlTransport.SHARE_INPUT && uhidShareActive ->
                                            "UHID SHARE LIVE • ${padDevices.size} USB/BT"
                                        transport == ControlTransport.SHARE_INPUT ->
                                            "SHARE TRANSPORT • tap to select pad or start UHID"
                                        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.VNC && vncSessionState.inputReady ->
                                            "RFB INPUT ON"
                                        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.VNC ->
                                            "VNC STANDBY"
                                        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.MOONLIGHT && moonlightSessionState.enetConnected ->
                                            stringResource(R.string.control_gs_live)
                                        transport == ControlTransport.REMOTE_DESKTOP ->
                                            stringResource(R.string.control_gs_ready)
                                        transport == ControlTransport.BLUETOOTH_HID && hidState.connectedHostName != null -> "HID LIVE"
                                        transport == ControlTransport.BLUETOOTH_HID && hidState.isRegistered -> "HID READY"
                                        transport == ControlTransport.SCRCPY && adbState == AdbConnectionState.CONNECTED -> "SCRCPY / ADB LIVE"
                                        else -> stringResource(R.string.control_tap_pairing_hosts)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLiveConnected) statusDotColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = if (connectionExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (connectionExpanded) "Collapse connection panel" else "Expand connection panel",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    val tuneActive = (activePane == ControlPane.TRACKPAD && speedPanelExpanded) ||
                        (activePane == ControlPane.KEYBOARD && keyboardTuneExpanded) ||
                        (activePane == ControlPane.MEDIA && mediaMultimediaMode && mediaTuneExpanded)
                    Surface(
                        onClick = {
                            onConnectionExpandedChange(false)
                            when (activePane) {
                                ControlPane.TRACKPAD -> onSpeedPanelExpandedChange(!speedPanelExpanded)
                                ControlPane.GAMEPAD -> onShowGamepadCustomize()
                                ControlPane.KEYBOARD -> onToggleKeyboardTuneExpanded()
                                ControlPane.MEDIA -> if (mediaMultimediaMode) {
                                    onToggleMediaTuneExpanded()
                                } else {
                                    onShowMediaMacrosDialog()
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (tuneActive) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (tuneActive) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .widthIn(min = 48.dp)
                            .heightIn(min = 48.dp)
                            .testTag("control_header_tune_btn")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = when (activePane) {
                                    ControlPane.TRACKPAD -> "Tune mouse and trackpad"
                                    ControlPane.GAMEPAD -> stringResource(R.string.cd_customize_gamepad)
                                    ControlPane.KEYBOARD -> "Tune keyboard options"
                                    ControlPane.MEDIA -> if (mediaMultimediaMode) "Tune pointer and scroll speed" else "Open media macros"
                                },
                                tint = if (tuneActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    val isBtTransport = transport == ControlTransport.BLUETOOTH_HID
                    val isGsTransport = transport == ControlTransport.REMOTE_DESKTOP
                    val isScpTransport = transport == ControlTransport.SCRCPY
                    val isShareTransport = transport == ControlTransport.SHARE_INPUT
                    val isAllTransport = transport == ControlTransport.ALL
                    StandardTransportCycleTile(
                        label = transport.shortCode,
                        icon = when {
                            isAllTransport -> Icons.Filled.Devices
                            isShareTransport -> Icons.Filled.Usb
                            isGsTransport -> Icons.Filled.SportsEsports
                            isBtTransport -> Icons.Filled.Bluetooth
                            isScpTransport -> Icons.Filled.Touchpad
                            else -> Icons.Filled.Wifi
                        },
                        contentDescription = stringResource(R.string.control_toggle_transport_cd),
                        onClick = {
                            val entries = availableTransports
                            val next = entries[(entries.indexOf(transport) + 1) % entries.size]
                            onSelectTransport(next)
                        },
                        stripChoices = availableTransports.map { candidate ->
                            StripChoice(
                                id = candidate.name,
                                label = "${candidate.shortCode} · ${candidate.label.substringBefore(' ')}",
                                selected = candidate == transport,
                                onSelect = { onSelectTransport(candidate) }
                            )
                        },
                        testTag = "control_transport_toggle"
                    )
                }

                ControlConnectionDrawer(
                    visible = connectionExpanded,
                    transport = transport,
                    availableTransports = availableTransports,
                    onSelectTransport = onSelectTransport,
                    onCollapseDrawer = { onConnectionExpandedChange(false) },
                    availableRdModes = availableRdModes,
                    activeRdMode = effectiveRdMode,
                    onSelectRdModeId = onSelectRdModeId,
                    onOpenRemoteDesktopTab = onOpenRemoteDesktopTab,
                    moonlightVPlusConfig = moonlightVPlusConfig,
                    moonlightSessionState = moonlightSessionState,
                    vncSessionState = vncSessionState,
                    dsuServerStatus = dsuServerStatus,
                    settings = settings,
                    hidState = hidState,
                    adbState = adbState,
                    connectedEndpoint = connectedEndpoint,
                    cycleGamepadStyle = cycleGamepadStyle,
                    onUpdateMoonlightVPlusConfig = onUpdateMoonlightVPlusConfig,
                    onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
                    onEnableHid = onEnableHid,
                    onDisconnectHost = onDisconnectHost,
                    onMakeDiscoverable = onMakeDiscoverable,
                    onRefreshHosts = onRefreshHosts,
                    onOpenBluetoothSettings = onOpenBluetoothSettings,
                    onOpenConnectionHub = onOpenConnectionHub,
                    onConnectHost = onConnectHost,
                    onConnectScrcpyControl = onConnectScrcpyControl,
                    onScrcpyExpandNotifs = onScrcpyExpandNotifs,
                    onScrcpyRotate = onScrcpyRotate,
                    onScrcpyBackOrWake = onScrcpyBackOrWake,
                    availableShareTargets = availableShareTargets,
                    shareTarget = shareTarget,
                    onSelectShareTarget = onSelectShareTarget,
                    shareTargetConnected = selectedTarget != null,
                    padDevices = padDevices,
                    sharedPadId = source,
                    onToggleSharedPad = onToggleSharedPad,
                    streamConfig = streamConfig,
                    streamTelemetry = streamTelemetry,
                    onUpdateStreamConfig = onUpdateStreamConfig,
                    onStartInputPassthrough = onStartInputPassthrough,
                    onStopInputPassthrough = onStopInputPassthrough,
                    activePane = activePane,
                    airMouseMode = airMouseMode,
                    onSetAirMouseMode = onAirMouseModeChange,
                    activeMouseSensitivity = if (airMouseMode) airMouseSensitivity else trackpadSensitivity,
                    showPhysicalButtons = showPhysicalButtons,
                    onTogglePhysicalButtons = onTogglePhysicalButtons,
                    onSetNaturalScroll = onSetNaturalScroll,
                    onOpenMouseTuning = { onSpeedPanelExpandedChange(true) },
                    onSelectGamepadStyle = selectGamepadStyle,
                    gyroEnabled = analog && settings.gamepadGyroEnabled,
                    onToggleGyro = { onSetGamepadGyro(!settings.gamepadGyroEnabled, settings.gamepadGyroSensitivity) },
                    editGamepadLayoutMode = editGamepadLayoutMode,
                    onToggleEditGamepadLayout = { onEditGamepadLayoutModeChange(!editGamepadLayoutMode) },
                    onOpenGamepadCustomize = onShowGamepadCustomize,
                    onToggleKeyboardModifiers = { onSetShowKeyboardModifiers(!settings.showKeyboardModifiers) },
                    onOpenMediaMacros = onShowMediaMacrosDialog,
                    onOpenTerminal = { onShowTerminalOverlayChange(true) },
                    onOpenShareInput = onOpenShareInput
                )

                ControlModeTabBar(
                    panes = effectivePanes,
                    activePane = activePane,
                    airMouseMode = airMouseMode,
                    keyboardMechanicalMode = keyboardMechanicalMode,
                    keyboardT9Mode = keyboardT9Mode,
                    mediaMultimediaMode = mediaMultimediaMode,
                    activeGamepadQuickSlot = activeGamepadQuickSlot,
                    gamepadQuickSlots = gamepadQuickSlots,
                    onSelectPane = { onSelectPane(it); onConnectionExpandedChange(false) },
                    onToggleAirMouse = { onToggleMouseMode(); onConnectionExpandedChange(false) },
                    onSetAirMouse = { onSelectPane(ControlPane.TRACKPAD); onAirMouseModeChange(it); onConnectionExpandedChange(false) },
                    onCycleGamepadSlot = { onCycleGamepadSlot(); onConnectionExpandedChange(false) },
                    onApplyGamepadSlot = { slot ->
                        onSelectPane(ControlPane.GAMEPAD)
                        onApplyGamepadSlot(slot)
                        onConnectionExpandedChange(false)
                    },
                    onOpenGamepadSlots = { onOpenGamepadSlots(); onConnectionExpandedChange(false) },
                    onToggleKeyboardMode = {
                        onToggleKeyboardMode()
                        onConnectionExpandedChange(false)
                    },
                    onSetKeyboardMode = { mode ->
                        onSelectPane(ControlPane.KEYBOARD)
                        onSelectKeyboardMode(mode)
                        onConnectionExpandedChange(false)
                    },
                    onToggleMediaMode = { onSetMediaMode(!mediaMultimediaMode); onConnectionExpandedChange(false) },
                    onSetMediaMode = { onSelectPane(ControlPane.MEDIA); onSetMediaMode(it); onConnectionExpandedChange(false) },
                    onEnterFullScreen = onEnterFullScreen,
                    mouseLayout = mouseLayout,
                    onSelectMouseLayout = { variant ->
                        onSelectPane(ControlPane.TRACKPAD)
                        onSelectMouseLayout(variant)
                        onConnectionExpandedChange(false)
                    },
                    onOpenTouchpadOptions = {
                        onSelectPane(ControlPane.TRACKPAD)
                        if (airMouseMode) onToggleMouseMode()
                        onSpeedPanelExpandedChange(true)
                        onConnectionExpandedChange(false)
                    },
                    keyboardLayout = keyboardLayout,
                    keyboardQuickSlots = keyboardQuickSlots,
                    onCycleKeyboardSlot = { onCycleKeyboardSlot(); onConnectionExpandedChange(false) },
                    onOpenKeyboardSlots = { onOpenKeyboardSlots(); onConnectionExpandedChange(false) },
                    onSelectKeyboardLayout = { variant ->
                        onSelectPane(ControlPane.KEYBOARD)
                        onSelectKeyboardLayout(variant)
                        onConnectionExpandedChange(false)
                    },
                    mediaLayout = mediaLayout,
                    mediaQuickSlots = mediaQuickSlots,
                    onCycleMediaSlot = { onCycleMediaSlot(); onConnectionExpandedChange(false) },
                    onOpenMediaSlots = { onOpenMediaSlots(); onConnectionExpandedChange(false) },
                    onSelectMediaLayout = { variant ->
                        onSelectPane(ControlPane.MEDIA)
                        onSelectMediaLayout(variant)
                        onConnectionExpandedChange(false)
                    }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            ControlPinnedActiveStage(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                activePane = activePane,
                gamepadState = gamepadState,
                effectiveTransport = effectiveTransport,
                effectiveRdMode = effectiveRdMode,
                effectiveHidProfile = effectiveHidProfile,
                bluetooth = bluetooth,
                analog = analog,
                useRelativeMouse = useRelativeMouse,
                settings = settings,
                moonlightVPlusConfig = moonlightVPlusConfig,
                dsuServerStatus = dsuServerStatus,
                octagonalStickGate = octagonalStickGate,
                editGamepadLayoutMode = editGamepadLayoutMode,
                onEditGamepadLayoutModeChange = onEditGamepadLayoutModeChange,
                onSetGamepadControlOffsets = onSetGamepadControlOffsets,
                onRenameButtonBoxLabel = onRenameButtonBoxLabel,
                onHidWheelReport = onHidWheelReport,
                onHidFlightReport = onHidFlightReport,
                onHidMotionReport = onHidMotionReport,
                onHidButtonBoxReport = onHidButtonBoxReport,
                onHidAdvancedExtras = onHidAdvancedExtras,
                onHidAdvancedGyroAxes = onHidAdvancedGyroAxes,
                onResetHidGamepad = onResetHidGamepad,
                onCycleStyle = cycleGamepadStyle,
                onSelectStyle = selectGamepadStyle,
                onSetGamepadGyro = onSetGamepadGyro,
                onHidMouseMove = onHidMouseMove,
                onHidMouseClick = onHidMouseClick,
                onScrcpyMouseMove = onScrcpyMouseMove,
                onScrcpyMouseClick = onScrcpyMouseClick,
                onShowGamepadCustomize = onShowGamepadCustomize,
                airMouseMode = airMouseMode,
                onToggleAirMouseMode = { onAirMouseModeChange(!airMouseMode) },
                airMouseSensitivity = airMouseSensitivity,
                onAirMouseSensitivityChange = onAirMouseSensitivityChange,
                trackpadSensitivity = trackpadSensitivity,
                onTrackpadSensitivityChange = onTrackpadSensitivityChange,
                speedPanelExpanded = speedPanelExpanded,
                onToggleSpeedPanel = { onSpeedPanelExpandedChange(!speedPanelExpanded) },
                showPhysicalButtons = showPhysicalButtons,
                onTogglePhysicalButtons = onTogglePhysicalButtons,
                onSetNaturalScroll = onSetNaturalScroll,
                onSetVolumeKeyClickMode = onSetVolumeKeyClickMode,
                onSetTrackpadAccelCurve = onSetTrackpadAccelCurve,
                onRecenterAirMouse = onRecenterAirMouse,
                dragLocked = dragLocked,
                onUnlockDrag = onUnlockDrag,
                longPressHeld = longPressHeld,
                onLongPressHeldChange = onLongPressHeldChange,
                touchpadLeftHeld = touchpadLeftHeld,
                onTouchpadLeftHeldChange = onTouchpadLeftHeldChange,
                airMouseLeftHeld = airMouseLeftHeld,
                onAirMouseLeftHeldChange = onAirMouseLeftHeldChange,
                volumeLeftPressed = volumeLeftPressed,
                volumeRightPressed = volumeRightPressed,
                showRecenteredBadge = showRecenteredBadge,
                effectiveMouseMove = effectiveMouseMove,
                effectiveMouseClick = effectiveMouseClick,
                effectiveSetMouseButton = effectiveSetMouseButton,
                effectiveZoomWheel = effectiveZoomWheel,
                onAdbTap = onAdbTap,
                onAdbSwipe = onAdbSwipe,
                onAdbKey = onAdbKey,
                onAdbText = onAdbText,
                ctrlHeld = ctrlHeld,
                altHeld = altHeld,
                shiftHeld = shiftHeld,
                metaHeld = metaHeld,
                onToggleCtrl = onToggleCtrl,
                onToggleAlt = onToggleAlt,
                onToggleShift = onToggleShift,
                onToggleMeta = onToggleMeta,
                onSendKeyWithStickyMods = onSendKeyWithStickyMods,
                onOpenRadialMenu = onOpenRadialMenu,
                keyboardMechanicalMode = keyboardMechanicalMode,
                keyboardT9Mode = keyboardT9Mode,
                onSelectKeyboardMode = onSelectKeyboardMode,
                onSwitchToLiveKeyboard = { onSelectKeyboardMode(DockKeyboardMode.LIVE) },
                t9Language = t9Language,
                onSelectT9Language = onSelectT9Language,
                keyboardTuneExpanded = keyboardTuneExpanded,
                mechSwitchSound = mechSwitchSound,
                onSelectSound = onSelectSound,
                mechKeycapTheme = mechKeycapTheme,
                onSelectTheme = onSelectTheme,
                onSetShowKeyboardModifiers = onSetShowKeyboardModifiers,
                onHidKeyTap = onHidKeyTap,
                onHidText = onHidText,
                onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
                onRequestLandscape = onRequestLandscape,
                onHidConsumerKey = onHidConsumerKey,
                onExecuteMediaMacro = onExecuteMediaMacro,
                onShowMediaMacrosDialog = onShowMediaMacrosDialog,
                onShowMediaQuickKeyboard = onShowMediaQuickKeyboard,
                mediaMultimediaMode = mediaMultimediaMode,
                multimediaPointerSpeed = multimediaPointerSpeed,
                onMultimediaPointerSpeedChange = onMultimediaPointerSpeedChange,
                multimediaScrollSpeed = multimediaScrollSpeed,
                onMultimediaScrollSpeedChange = onMultimediaScrollSpeedChange,
                mediaTuneExpanded = mediaTuneExpanded,
                onToggleMediaTuneExpanded = onToggleMediaTuneExpanded,
                mouseLayout = mouseLayout,
                onSelectMouseLayout = onSelectMouseLayout,
                keyboardLayout = keyboardLayout,
                mediaLayout = mediaLayout
            )
        }

        if (showTerminalOverlay) {
            DockTerminalOverlay(
                terminalContext = DockTerminalContext.CONTROL,
                adbState = adbState,
                connectedEndpoint = connectedEndpoint,
                statusSubtitle = "${transport.label} · $compactConnectionTitle",
                terminalLines = terminalLines,
                termuxInstalled = termuxInstalled,
                onRunCommand = onRunTerminalCommand,
                onOpenTermux = onOpenTermux,
                onClose = { onShowTerminalOverlayChange(false) }
            )
        }
    }
}
