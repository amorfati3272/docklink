package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.DsuServerStatus
import com.example.core.hid.HidControllerProfile
import com.example.core.model.MediaRemoteMacro
import com.example.core.model.RemoteMode
import com.example.core.moonlight.MoonlightControllerSpoof
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.wear.AirMouseSensorController
import com.example.data.DockSettings
import com.example.data.GamepadControlOffset
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadStyle
import com.example.data.TrackpadAccelCurve
import com.example.data.VolumeKeyClickMode
import com.example.ui.components.DockKeyboardMode
import com.example.ui.components.FullScreenVirtualController
import com.example.ui.components.LocalOctagonalStickGate
import com.example.ui.components.MechKeycapTheme
import com.example.ui.components.MechSwitchSound
import com.example.ui.components.T9Language
import com.example.ui.components.VirtualControllerPanel
import com.example.ui.components.VirtualGamepadControllerState

@Composable
internal fun ControlFullScreenStage(
    activePane: ControlPane,
    gamepadState: VirtualGamepadControllerState,
    effectiveTransport: ControlTransport,
    effectiveRdMode: RemoteMode,
    effectiveHidProfile: HidControllerProfile,
    bluetooth: Boolean,
    analog: Boolean,
    useRelativeMouse: Boolean,
    settings: DockSettings,
    moonlightVPlusConfig: MoonlightVPlusConfig,
    dsuServerStatus: DsuServerStatus,
    octagonalStickGate: Boolean,
    amoledBlack: Boolean,
    fullScreenLandscapeLocked: Boolean,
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
    onCycleStyle: () -> Unit,
    onSetGamepadGyro: (Boolean, Float) -> Unit,
    onHidMouseMove: (Int, Int, Int) -> Unit,
    onHidMouseClick: (Int) -> Unit,
    onScrcpyMouseMove: (Int, Int, Int) -> Unit = { _, _, _ -> },
    onScrcpyMouseClick: (Int) -> Unit = {},
    onShowGamepadCustomize: () -> Unit,
    onToggleAmoled: () -> Unit,
    onToggleRotate: () -> Unit,
    onExitFullScreen: () -> Unit,
    onRequestLandscape: () -> Unit,
    airMouseMode: Boolean,
    airMouseLeftHeld: Boolean,
    trackpadSensitivity: Float,
    dragLocked: Boolean,
    sensorController: AirMouseSensorController,
    effectiveMouseMove: (Int, Int, Int) -> Unit,
    effectiveMouseClick: (Int) -> Unit,
    effectiveSetMouseButton: (Int, Boolean) -> Unit,
    effectiveZoomWheel: (Int) -> Unit,
    onAdbTap: (Float, Float) -> Unit,
    onAdbSwipe: (Float, Float, Float, Float) -> Unit,
    onSetShowKeyboardModifiers: (Boolean) -> Unit,
    onHidText: (String) -> Unit,
    onAdbText: (String) -> Unit,
    onHidKeyTap: (Byte, Byte) -> Unit,
    onAdbKey: (Int) -> Unit,
    onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit,
    keyboardMechanicalMode: Boolean,
    onKeyboardMechanicalModeChange: (Boolean) -> Unit,
    keyboardT9Mode: Boolean,
    onSelectKeyboardMode: (DockKeyboardMode) -> Unit,
    t9Language: T9Language,
    onT9LanguageChange: (T9Language) -> Unit,
    mechSwitchSound: MechSwitchSound,
    onMechSwitchSoundChange: (MechSwitchSound) -> Unit,
    mechKeycapTheme: MechKeycapTheme,
    onMechKeycapThemeChange: (MechKeycapTheme) -> Unit,
    onHidConsumerKey: (Int) -> Unit,
    onSendKeyWithStickyMods: (Byte, Int?) -> Unit,
    onExecuteMediaMacro: (MediaRemoteMacro, Boolean) -> Unit,
    onShowMediaMacrosDialog: () -> Unit,
    onShowMediaQuickKeyboard: () -> Unit,
    mediaMultimediaMode: Boolean,
    multimediaPointerSpeed: Float,
    onMultimediaPointerSpeedChange: (Float) -> Unit,
    multimediaScrollSpeed: Float,
    onMultimediaScrollSpeedChange: (Float) -> Unit,
    mediaTuneExpanded: Boolean,
    onToggleMediaTuneExpanded: () -> Unit,
    buttonLayout: com.example.ui.components.TouchpadButtonLayout = com.example.ui.components.TouchpadButtonLayout.NONE,
    onButtonLayoutChange: (com.example.ui.components.TouchpadButtonLayout) -> Unit = {},
    keyboardLayout: com.example.ui.components.KeyboardLayoutVariant = com.example.ui.components.KeyboardLayoutVariant.LIVE,
    mediaLayout: com.example.ui.components.MediaLayoutVariant = if (mediaMultimediaMode) {
        com.example.ui.components.MediaLayoutVariant.MULTIMEDIA
    } else {
        com.example.ui.components.MediaLayoutVariant.REMOTE
    }
) {
    val haptics = LocalHapticFeedback.current
    when (activePane) {
        ControlPane.GAMEPAD -> {
            CompositionLocalProvider(LocalOctagonalStickGate provides octagonalStickGate) {
                FullScreenVirtualController(
                    gamepadState = gamepadState,
                    isBluetoothHid = effectiveTransport == ControlTransport.BLUETOOTH_HID,
                    amoledBlack = amoledBlack,
                    controlScale = settings.gamepadScale,
                    controlOpacity = settings.gamepadOpacity,
                    hapticsEnabled = settings.gamepadHapticsEnabled,
                    vibrationIntensity = settings.gamepadVibrationIntensity,
                    gamepadStyle = settings.gamepadStyle,
                    layoutMode = settings.gamepadLayoutMode,
                    touchpadVisibility = settings.gamepadTouchpadVisibility,
                    showL3R3 = settings.gamepadShowL3R3,
                    gyroEnabled = analog && settings.gamepadGyroEnabled,
                    gyroSensitivity = settings.gamepadGyroSensitivity,
                    gyroTarget = if (bluetooth && settings.gamepadHidProfile == HidControllerProfile.ADVANCED_GAMEPAD) {
                        settings.gamepadGyroTarget
                    } else {
                        GamepadGyroTarget.RIGHT_STICK
                    },
                    analogTriggersEnabled = settings.gamepadAnalogTriggersEnabled &&
                        analog &&
                        settings.gamepadStyle != GamepadStyle.NINTENDO &&
                        !(effectiveTransport == ControlTransport.REMOTE_DESKTOP &&
                            moonlightVPlusConfig.controllerSpoof == MoonlightControllerSpoof.SWITCH_PRO),
                    freeSticksEnabled = settings.gamepadFreeSticksEnabled,
                    abxyHoldLockEnabled = settings.gamepadAbxyHoldLockEnabled,
                    stickClickL3R3Enabled = settings.gamepadStickClickL3R3Enabled,
                    showReadouts = settings.gamepadShowReadouts,
                    controlOffsets = settings.gamepadControlOffsets,
                    editLayoutMode = editGamepadLayoutMode,
                    onEditLayoutModeChange = onEditGamepadLayoutModeChange,
                    onControlOffsetsChange = onSetGamepadControlOffsets,
                    hidProfile = effectiveHidProfile,
                    geometryLayout = settings.gamepadGeometryLayout,
                    dualTouchpads = settings.gamepadGeometryLayout.dualTouchpads,
                    buttonBoxCount = settings.gamepadButtonBoxCount,
                    tapDeckLanes = settings.gamepadButtonBoxTapLanes,
                    wheelThreePedal = settings.gamepadWheelThreePedal,
                    flightHotas = settings.gamepadFlightHotas,
                    buttonBoxLabels = settings.gamepadButtonBoxLabels,
                    onRenameButtonBoxLabel = onRenameButtonBoxLabel,
                    onSendWheelReport = onHidWheelReport,
                    onSendFlightReport = onHidFlightReport,
                    onSendMotionReport = onHidMotionReport,
                    onSendButtonBoxReport = onHidButtonBoxReport,
                    onUpdateAdvancedExtras = onHidAdvancedExtras,
                    onUpdateAdvancedGyroAxes = onHidAdvancedGyroAxes,
                    onResetSpecialized = onResetHidGamepad,
                    onCycleStyle = onCycleStyle,
                    onToggleGyro = { onSetGamepadGyro(!settings.gamepadGyroEnabled, settings.gamepadGyroSensitivity) },
                    onTouchpadMove = { dx, dy ->
                        when (effectiveTransport) {
                            ControlTransport.BLUETOOTH_HID -> onHidMouseMove(dx, dy, 0)
                            ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> onScrcpyMouseMove(dx, dy, 0)
                            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(effectiveRdMode, "Mouse ($dx,$dy)")
                        }
                    },
                    onTouchpadClick = {
                        when (effectiveTransport) {
                            ControlTransport.BLUETOOTH_HID -> onHidMouseClick(BluetoothHidController.MOUSE_LEFT)
                            ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> onScrcpyMouseClick(BluetoothHidController.MOUSE_LEFT)
                            ControlTransport.REMOTE_DESKTOP -> {
                                gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, true)
                                gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, false)
                            }
                        }
                    },
                    macros = settings.gamepadMacros,
                    onOpenCustomize = onShowGamepadCustomize,
                    dsuServerRunning = dsuServerStatus.isRunning,
                    dsuPort = dsuServerStatus.port,
                    onToggleAmoled = onToggleAmoled,
                    onToggleRotate = onToggleRotate,
                    landscapeLocked = fullScreenLandscapeLocked,
                    onExitFullScreen = onExitFullScreen
                )
            }
        }
        ControlPane.TRACKPAD -> {
            if (airMouseMode) {
                FullScreenAirMousePad(
                    volumeClickMode = settings.volumeKeyClickMode,
                    isBluetoothHid = useRelativeMouse,
                    leftHeld = airMouseLeftHeld,
                    naturalScroll = settings.naturalScroll,
                    amoledBlack = amoledBlack,
                    landscapeLocked = fullScreenLandscapeLocked,
                    onToggleRotate = onToggleRotate,
                    onToggleAmoled = onToggleAmoled,
                    onRecenter = {
                        sensorController.recenter()
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    onHidMove = effectiveMouseMove,
                    onAdbSwipe = onAdbSwipe,
                    onExitFullScreen = onExitFullScreen
                )
            } else {
                FullScreenMousePad(
                    isBluetoothHid = useRelativeMouse,
                    sensitivity = trackpadSensitivity,
                    naturalScroll = settings.naturalScroll,
                    dragLocked = dragLocked,
                    amoledBlack = amoledBlack,
                    landscapeLocked = fullScreenLandscapeLocked,
                    onToggleRotate = onToggleRotate,
                    onToggleAmoled = onToggleAmoled,
                    onExitFullScreen = onExitFullScreen,
                    onHidMove = effectiveMouseMove,
                    onHidClick = effectiveMouseClick,
                    onSetHidButton = effectiveSetMouseButton,
                    onPinchZoom = effectiveZoomWheel,
                    accelCurve = settings.trackpadAccelCurve,
                    onAdbTap = onAdbTap,
                    onAdbSwipe = onAdbSwipe,
                    buttonLayout = buttonLayout,
                    onButtonLayoutChange = onButtonLayoutChange
                )
            }
        }
        ControlPane.KEYBOARD -> {
            FullScreenKeyboardStage(
                isBluetoothHid = effectiveTransport == ControlTransport.BLUETOOTH_HID,
                amoledBlack = amoledBlack,
                landscapeLocked = fullScreenLandscapeLocked,
                onToggleRotate = onToggleRotate,
                onToggleAmoled = onToggleAmoled,
                onExitFullScreen = onExitFullScreen,
                showModifiers = settings.showKeyboardModifiers,
                onToggleShowModifiers = onSetShowKeyboardModifiers,
                onSendText = { payload ->
                    when (effectiveTransport) {
                        ControlTransport.BLUETOOTH_HID -> onHidText(payload)
                        ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(effectiveRdMode, "Text: $payload")
                        ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> onAdbText(payload)
                    }
                },
                onSendKey = { hidUsage, hidMods, adbKey ->
                    when (effectiveTransport) {
                        ControlTransport.BLUETOOTH_HID -> if (hidUsage != null) onHidKeyTap(hidUsage, hidMods)
                        ControlTransport.REMOTE_DESKTOP -> if (hidUsage != null) {
                            onDispatchRemoteDesktopInput(effectiveRdMode, "Key usage=${hidUsage.toInt() and 0xFF} mod=${hidMods.toInt() and 0xFF}")
                        } else if (adbKey != null) {
                            onDispatchRemoteDesktopInput(effectiveRdMode, "Key adb=$adbKey")
                        }
                        ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> if (adbKey != null) onAdbKey(adbKey)
                    }
                },
                mechanicalMode = keyboardMechanicalMode,
                onMechanicalModeChange = onKeyboardMechanicalModeChange,
                t9Mode = keyboardT9Mode,
                onSelectKeyboardMode = onSelectKeyboardMode,
                t9Language = t9Language,
                onT9LanguageChange = onT9LanguageChange,
                mechSwitchSound = mechSwitchSound,
                onMechSwitchSoundChange = onMechSwitchSoundChange,
                mechKeycapTheme = mechKeycapTheme,
                onMechKeycapThemeChange = onMechKeycapThemeChange,
                onRequestLandscape = if (keyboardT9Mode) null else onRequestLandscape,
                keyboardLayout = keyboardLayout
            )
        }
        ControlPane.MEDIA -> {
            FullScreenMediaStage(
                transport = effectiveTransport,
                activeRdMode = effectiveRdMode,
                settings = settings,
                amoledBlack = amoledBlack,
                landscapeLocked = fullScreenLandscapeLocked,
                onToggleRotate = onToggleRotate,
                onToggleAmoled = onToggleAmoled,
                onExitFullScreen = onExitFullScreen,
                onHidConsumerKey = onHidConsumerKey,
                onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
                onAdbKey = onAdbKey,
                onSendKeyWithStickyMods = onSendKeyWithStickyMods,
                onExecuteMediaMacro = onExecuteMediaMacro,
                onShowMediaMacrosDialog = onShowMediaMacrosDialog,
                onShowMediaQuickKeyboard = onShowMediaQuickKeyboard,
                onHidKeyTap = onHidKeyTap,
                onHidMouseMove = effectiveMouseMove,
                onHidMouseClick = effectiveMouseClick,
                onSetHidMouseButton = effectiveSetMouseButton,
                multimediaMode = mediaMultimediaMode,
                pointerSpeed = multimediaPointerSpeed,
                onPointerSpeedChange = onMultimediaPointerSpeedChange,
                scrollSpeed = multimediaScrollSpeed,
                onScrollSpeedChange = onMultimediaScrollSpeedChange,
                tuneExpanded = mediaTuneExpanded,
                onToggleTuneExpanded = onToggleMediaTuneExpanded,
                mediaLayout = mediaLayout
            )
        }
    }
}

@Composable
internal fun ControlPinnedActiveStage(
    modifier: Modifier = Modifier,
    activePane: ControlPane,
    gamepadState: VirtualGamepadControllerState,
    effectiveTransport: ControlTransport,
    effectiveRdMode: RemoteMode,
    effectiveHidProfile: HidControllerProfile,
    bluetooth: Boolean,
    analog: Boolean,
    useRelativeMouse: Boolean,
    settings: DockSettings,
    moonlightVPlusConfig: MoonlightVPlusConfig,
    dsuServerStatus: DsuServerStatus,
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
    onCycleStyle: () -> Unit,
    onSelectStyle: (GamepadStyle) -> Unit,
    onSetGamepadGyro: (Boolean, Float) -> Unit,
    onHidMouseMove: (Int, Int, Int) -> Unit,
    onHidMouseClick: (Int) -> Unit,
    onScrcpyMouseMove: (Int, Int, Int) -> Unit,
    onScrcpyMouseClick: (Int) -> Unit,
    onShowGamepadCustomize: () -> Unit,
    airMouseMode: Boolean,
    onToggleAirMouseMode: () -> Unit,
    airMouseSensitivity: Float,
    onAirMouseSensitivityChange: (Float) -> Unit,
    trackpadSensitivity: Float,
    onTrackpadSensitivityChange: (Float) -> Unit,
    speedPanelExpanded: Boolean,
    onToggleSpeedPanel: () -> Unit,
    showPhysicalButtons: Boolean,
    onTogglePhysicalButtons: () -> Unit,
    onSetNaturalScroll: (Boolean) -> Unit,
    onSetVolumeKeyClickMode: (VolumeKeyClickMode) -> Unit = {},
    onSetTrackpadAccelCurve: (TrackpadAccelCurve) -> Unit = {},
    onRecenterAirMouse: () -> Unit,
    dragLocked: Boolean,
    onDragLockedChange: (Boolean) -> Unit = {},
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
    onSelectKeyboardMode: (DockKeyboardMode) -> Unit,
    onSwitchToLiveKeyboard: () -> Unit,
    t9Language: T9Language,
    onSelectT9Language: (T9Language) -> Unit,
    keyboardTuneExpanded: Boolean,
    mechSwitchSound: MechSwitchSound,
    onSelectSound: (MechSwitchSound) -> Unit,
    mechKeycapTheme: MechKeycapTheme,
    onSelectTheme: (MechKeycapTheme) -> Unit,
    onSetShowKeyboardModifiers: (Boolean) -> Unit,
    onHidKeyTap: (Byte, Byte) -> Unit,
    onHidText: (String) -> Unit,
    onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit,
    onRequestLandscape: () -> Unit,
    onHidConsumerKey: (Int) -> Unit,
    onExecuteMediaMacro: (MediaRemoteMacro, Boolean) -> Unit,
    onShowMediaMacrosDialog: () -> Unit,
    onShowMediaQuickKeyboard: () -> Unit,
    mediaMultimediaMode: Boolean,
    multimediaPointerSpeed: Float,
    onMultimediaPointerSpeedChange: (Float) -> Unit,
    multimediaScrollSpeed: Float,
    onMultimediaScrollSpeedChange: (Float) -> Unit,
    mediaTuneExpanded: Boolean,
    onToggleMediaTuneExpanded: () -> Unit,
    mouseLayout: com.example.ui.components.MouseLayoutVariant = com.example.ui.components.MouseLayoutVariant.TRACKPAD,
    onSelectMouseLayout: (com.example.ui.components.MouseLayoutVariant) -> Unit = {},
    keyboardLayout: com.example.ui.components.KeyboardLayoutVariant = com.example.ui.components.KeyboardLayoutVariant.LIVE,
    mediaLayout: com.example.ui.components.MediaLayoutVariant = com.example.ui.components.MediaLayoutVariant.REMOTE,
    buttonLayout: com.example.ui.components.TouchpadButtonLayout = com.example.ui.components.TouchpadButtonLayout.THREE,
    onButtonLayoutChange: (com.example.ui.components.TouchpadButtonLayout) -> Unit = {}
) {
    Box(modifier = modifier) {
        when (activePane) {
            ControlPane.TRACKPAD -> {
                ControlTrackpadPane(
                    airMouseMode = airMouseMode,
                    onToggleAirMouseMode = onToggleAirMouseMode,
                    airMouseSensitivity = airMouseSensitivity,
                    onAirMouseSensitivityChange = onAirMouseSensitivityChange,
                    trackpadSensitivity = trackpadSensitivity,
                    onTrackpadSensitivityChange = onTrackpadSensitivityChange,
                    speedPanelExpanded = speedPanelExpanded,
                    onToggleSpeedPanel = onToggleSpeedPanel,
                    showPhysicalButtons = showPhysicalButtons,
                    onTogglePhysicalButtons = onTogglePhysicalButtons,
                    settings = settings,
                    onSetNaturalScroll = onSetNaturalScroll,
                    onSetVolumeKeyClickMode = onSetVolumeKeyClickMode,
                    onSetTrackpadAccelCurve = onSetTrackpadAccelCurve,
                    onRecenterAirMouse = onRecenterAirMouse,
                    dragLocked = dragLocked,
                    onDragLockedChange = onDragLockedChange,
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
                    useRelativeMouse = useRelativeMouse,
                    transport = effectiveTransport,
                    activeRdMode = effectiveRdMode,
                    onHidMove = onHidMouseMove,
                    onScrcpyMove = onScrcpyMouseMove,
                    onDispatchRdInput = onDispatchRemoteDesktopInput,
                    effectiveMouseMove = effectiveMouseMove,
                    effectiveMouseClick = effectiveMouseClick,
                    effectiveSetMouseButton = effectiveSetMouseButton,
                    effectiveZoomWheel = effectiveZoomWheel,
                    onAdbTap = onAdbTap,
                    onAdbSwipe = onAdbSwipe,
                    onAdbKey = onAdbKey,
                    showTopToolbar = false,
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
                    mouseLayout = mouseLayout,
                    onSelectMouseLayout = onSelectMouseLayout,
                    buttonLayout = buttonLayout,
                    onButtonLayoutChange = onButtonLayoutChange
                )
            }

            ControlPane.GAMEPAD -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    CompositionLocalProvider(LocalOctagonalStickGate provides octagonalStickGate) {
                        VirtualControllerPanel(
                            gamepadState = gamepadState,
                            isBluetoothHid = effectiveTransport == ControlTransport.BLUETOOTH_HID,
                            controlScale = settings.gamepadScale,
                            controlOpacity = settings.gamepadOpacity,
                            hapticsEnabled = settings.gamepadHapticsEnabled,
                            vibrationIntensity = settings.gamepadVibrationIntensity,
                            gamepadStyle = settings.gamepadStyle,
                            layoutMode = settings.gamepadLayoutMode,
                            touchpadVisibility = settings.gamepadTouchpadVisibility,
                            showL3R3 = settings.gamepadShowL3R3,
                            gyroEnabled = analog && settings.gamepadGyroEnabled,
                            gyroSensitivity = settings.gamepadGyroSensitivity,
                            gyroTarget = if (bluetooth && settings.gamepadHidProfile == HidControllerProfile.ADVANCED_GAMEPAD) {
                                settings.gamepadGyroTarget
                            } else {
                                GamepadGyroTarget.RIGHT_STICK
                            },
                            analogTriggersEnabled = settings.gamepadAnalogTriggersEnabled &&
                                analog &&
                                settings.gamepadStyle != GamepadStyle.NINTENDO &&
                                !(effectiveTransport == ControlTransport.REMOTE_DESKTOP &&
                                    moonlightVPlusConfig.controllerSpoof == MoonlightControllerSpoof.SWITCH_PRO),
                            freeSticksEnabled = settings.gamepadFreeSticksEnabled,
                            abxyHoldLockEnabled = settings.gamepadAbxyHoldLockEnabled,
                            stickClickL3R3Enabled = settings.gamepadStickClickL3R3Enabled,
                            showReadouts = settings.gamepadShowReadouts,
                            controlOffsets = settings.gamepadControlOffsets,
                            editLayoutMode = editGamepadLayoutMode,
                            onEditLayoutModeChange = onEditGamepadLayoutModeChange,
                            onControlOffsetsChange = onSetGamepadControlOffsets,
                            hidProfile = effectiveHidProfile,
                            geometryLayout = settings.gamepadGeometryLayout,
                            dualTouchpads = settings.gamepadGeometryLayout.dualTouchpads,
                            buttonBoxCount = settings.gamepadButtonBoxCount,
                            tapDeckLanes = settings.gamepadButtonBoxTapLanes,
                            wheelThreePedal = settings.gamepadWheelThreePedal,
                            flightHotas = settings.gamepadFlightHotas,
                            buttonBoxLabels = settings.gamepadButtonBoxLabels,
                            onRenameButtonBoxLabel = onRenameButtonBoxLabel,
                            onSendWheelReport = onHidWheelReport,
                            onSendFlightReport = onHidFlightReport,
                            onSendMotionReport = onHidMotionReport,
                            onSendButtonBoxReport = onHidButtonBoxReport,
                            onUpdateAdvancedExtras = onHidAdvancedExtras,
                            onUpdateAdvancedGyroAxes = onHidAdvancedGyroAxes,
                            onResetSpecialized = onResetHidGamepad,
                            onCycleStyle = onCycleStyle,
                            onSelectStyle = onSelectStyle,
                            onToggleGyro = { onSetGamepadGyro(!settings.gamepadGyroEnabled, settings.gamepadGyroSensitivity) },
                            onTouchpadMove = { dx, dy ->
                                when (effectiveTransport) {
                                    ControlTransport.BLUETOOTH_HID -> onHidMouseMove(dx, dy, 0)
                                    ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> onScrcpyMouseMove(dx, dy, 0)
                                    ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(effectiveRdMode, "Mouse ($dx,$dy)")
                                }
                            },
                            onTouchpadClick = {
                                when (effectiveTransport) {
                                    ControlTransport.BLUETOOTH_HID -> onHidMouseClick(BluetoothHidController.MOUSE_LEFT)
                                    ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> onScrcpyMouseClick(BluetoothHidController.MOUSE_LEFT)
                                    ControlTransport.REMOTE_DESKTOP -> {
                                        gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, true)
                                        gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, false)
                                    }
                                }
                            },
                            macros = settings.gamepadMacros,
                            onOpenCustomize = onShowGamepadCustomize,
                            onEnterFullScreenLandscape = null,
                            showToolbar = false,
                            dsuServerRunning = dsuServerStatus.isRunning,
                            dsuPort = dsuServerStatus.port,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            ControlPane.KEYBOARD -> {
                val kbKeyDispatch: (Byte?, Byte, Int?) -> Unit = { hidUsage, hidMods, adbKey ->
                    when (effectiveTransport) {
                        ControlTransport.BLUETOOTH_HID -> if (hidUsage != null) onHidKeyTap(hidUsage, hidMods)
                        ControlTransport.REMOTE_DESKTOP -> if (hidUsage != null) {
                            onDispatchRemoteDesktopInput(effectiveRdMode, "Key usage=${hidUsage.toInt() and 0xFF} mod=${hidMods.toInt() and 0xFF}")
                        } else if (adbKey != null) {
                            onDispatchRemoteDesktopInput(effectiveRdMode, "Key adb=$adbKey")
                        }
                        ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> if (adbKey != null) onAdbKey(adbKey)
                    }
                }
                when (keyboardLayout) {
                    com.example.ui.components.KeyboardLayoutVariant.ARROWS -> {
                        KeyboardArrowsDeck(onSendKey = kbKeyDispatch)
                    }
                    com.example.ui.components.KeyboardLayoutVariant.FKEYS -> {
                        KeyboardFKeysDeck(onSendKey = kbKeyDispatch)
                    }
                    com.example.ui.components.KeyboardLayoutVariant.NUMPAD -> {
                        KeyboardStandaloneNumpadDeck(onSendKey = kbKeyDispatch)
                    }
                    else -> {
                        ControlKeyboardPane(
                            isBluetoothHid = effectiveTransport == ControlTransport.BLUETOOTH_HID,
                            keyboardMechanicalMode = keyboardMechanicalMode,
                            keyboardT9Mode = keyboardT9Mode,
                            onSelectKeyboardMode = onSelectKeyboardMode,
                            t9Language = t9Language,
                            onSelectT9Language = onSelectT9Language,
                            keyboardTuneExpanded = keyboardTuneExpanded,
                            mechSwitchSound = mechSwitchSound,
                            onSelectSound = onSelectSound,
                            mechKeycapTheme = mechKeycapTheme,
                            onSelectTheme = onSelectTheme,
                            showModifiers = settings.showKeyboardModifiers,
                            onToggleShowModifiers = onSetShowKeyboardModifiers,
                            onSendKey = kbKeyDispatch,
                            onSendText = { payload ->
                                when (effectiveTransport) {
                                    ControlTransport.BLUETOOTH_HID -> onHidText(payload)
                                    ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(effectiveRdMode, "Text: $payload")
                                    ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> onAdbText(payload)
                                }
                            },
                            onRequestLandscape = onRequestLandscape,
                            onSwitchToLive = onSwitchToLiveKeyboard
                        )
                    }
                }
            }

            ControlPane.MEDIA -> {
                ControlMediaPane(
                    transport = effectiveTransport,
                    activeRdMode = effectiveRdMode,
                    settings = settings,
                    onHidConsumerKey = onHidConsumerKey,
                    onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
                    onAdbKey = onAdbKey,
                    onSendKeyWithStickyMods = onSendKeyWithStickyMods,
                    onExecuteMediaMacro = onExecuteMediaMacro,
                    onShowMediaMacrosDialog = onShowMediaMacrosDialog,
                    onShowMediaQuickKeyboard = onShowMediaQuickKeyboard,
                    onHidKeyTap = onHidKeyTap,
                    onHidMouseMove = effectiveMouseMove,
                    onHidMouseClick = effectiveMouseClick,
                    onSetHidMouseButton = effectiveSetMouseButton,
                    multimediaMode = mediaMultimediaMode,
                    pointerSpeed = multimediaPointerSpeed,
                    onPointerSpeedChange = onMultimediaPointerSpeedChange,
                    scrollSpeed = multimediaScrollSpeed,
                    onScrollSpeedChange = onMultimediaScrollSpeedChange,
                    tuneExpanded = mediaTuneExpanded,
                    onToggleTuneExpanded = onToggleMediaTuneExpanded,
                    mediaLayout = mediaLayout
                )
            }
        }
    }
}
