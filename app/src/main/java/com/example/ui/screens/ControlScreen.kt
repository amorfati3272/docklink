package com.example.ui.screens

import android.view.InputDevice
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import com.example.ui.components.TrackpadSurface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.DsuServerStatus
import com.example.core.hid.HidControllerProfile
import com.example.core.hid.HidKeyMap
import com.example.core.model.AdbConnectionState
import com.example.core.model.CursorMode
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.InputSubset
import com.example.core.model.MediaMacroActionType
import com.example.core.model.MediaRemoteMacro
import com.example.core.model.SavedDeviceProfile
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.moonlight.MoonlightControllerSpoof
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.wear.AirMouseSensorController
import com.example.data.DockSettings
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.data.VolumeKeyClickMode
import com.example.ui.components.FullScreenVirtualController
import com.example.ui.components.GamepadCustomizeDialog
import com.example.ui.components.MediaMacrosCustomizeDialog
import com.example.ui.components.RemoteKeyboardDeck
import com.example.ui.components.VirtualControllerPanel
import com.example.ui.components.rememberVirtualGamepadState
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ControlTransport(val label: String, val shortCode: String) {
    GAMESTREAM("GameStream", "GS"),
    BLUETOOTH_HID("Bluetooth HID", "BT"),
    WIRELESS_ADB("Wireless ADB", "ADB")
}

private enum class ControlPane(val labelRes: Int, val icon: ImageVector) {
    TRACKPAD(R.string.control_pane_mouse, Icons.Filled.Mouse),
    GAMEPAD(R.string.control_pane_gamepad, Icons.Filled.SportsEsports),
    KEYBOARD(R.string.control_pane_keyboard, Icons.Filled.Keyboard),
    MEDIA(R.string.control_pane_media, Icons.Filled.Tv),
    PASSTHROUGH(R.string.control_pane_share, Icons.Filled.Gamepad)
}

/**
 * Bluke-inspired Wireless Controller Screen turning the phone into a Bluetooth HID
 * Mouse, Multi-Touch Trackpad, Keyboard with sticky modifiers, Media/TV Presenter Remote,
 * and USB/Bluetooth UHID Input Pass-Through to share connected peripherals with an ADB target.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ControlScreen(
    settings: DockSettings,
    hidState: BluetoothHidState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    streamConfig: StreamConfig,
    streamTelemetry: StreamTelemetry,
    onUpdateStreamConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onStartInputPassthrough: () -> Unit,
    onStopInputPassthrough: () -> Unit,
    onEnableHid: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onRefreshHosts: () -> Unit,
    onConnectHost: (String) -> Unit,
    onDisconnectHost: () -> Unit,
    onReleaseAllHidInputs: () -> Unit,
    onSetTrackpadSensitivity: (Float) -> Unit,
    onSetAirMouseSensitivity: (Float) -> Unit = {},
    onSetNaturalScroll: (Boolean) -> Unit = {},
    onSetShowTrackpadButtons: (Boolean) -> Unit,
    onSetAmoledFullScreen: (Boolean) -> Unit,
    onSetPinchCalibration: (Float, Float) -> Unit,
    onHidMouseMove: (dx: Int, dy: Int, wheel: Int) -> Unit,
    onSetHidMouseButton: (buttonBit: Int, pressed: Boolean) -> Unit,
    onHidMouseClick: (buttonBit: Int) -> Unit,
    onHidZoomWheel: (Int) -> Unit = {},
    onHidKeyTap: (usage: Byte, modifiers: Byte) -> Unit,
    onHidText: (String) -> Unit,
    onHidConsumerKey: (Int) -> Unit,
    onHidGamepadReport: (buttonsMask: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int, lt: Int, rt: Int) -> Unit,
    onHidGamepadReport16: ((buttonsMask: Int, hat: Int, lx16: Int, ly16: Int, rx16: Int, ry16: Int, lt16: Int, rt16: Int) -> Unit)? = null,
    onHidWheelReport: (Int, Int, Int, Int, Int, Int, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onHidFlightReport: (Int, Int, Int, Int, Int, Int, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onHidMotionReport: (Int, Int, Int, Int, Int, Int, Int, Int, Boolean) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onHidButtonBoxReport: (Set<Int>) -> Unit = {},
    onHidAdvancedExtras: (Int, Int, Int) -> Unit = { _, _, _ -> },
    onHidAdvancedGyroAxes: (Int, Int) -> Unit = { _, _ -> },
    onUpdateDsuGamepadState: (buttonsMask: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int, lt: Int, rt: Int) -> Unit = { _, _, _, _, _, _, _, _ -> },
    dsuServerStatus: DsuServerStatus = DsuServerStatus(),
    onResetHidGamepad: () -> Unit,
    onAdbTap: (Float, Float) -> Unit,
    onAdbSwipe: (Float, Float, Float, Float) -> Unit,
    onAdbKey: (Int) -> Unit,
    onAdbKeyAction: (Int, Boolean) -> Unit = { key, pressed -> if (pressed) onAdbKey(key) },
    onAdbText: (String) -> Unit,
    onSetGamepadAppearance: (scale: Float, opacity: Float, haptics: Boolean) -> Unit = { _, _, _ -> },
    onSetGamepadVibrationIntensity: (Float) -> Unit = {},
    onTestGamepadVibration: (Float) -> Unit = {},
    onSetGamepadStyle: (GamepadStyle) -> Unit = {},
    onSetGamepadGyro: (enabled: Boolean, sensitivity: Float) -> Unit = { _, _ -> },
    onSetGamepadGyroTarget: (GamepadGyroTarget) -> Unit = {},
    onSetGamepadAnalogTriggers: (Boolean) -> Unit = {},
    onSetGamepadDigitalTriggerButtons: (Boolean) -> Unit = {},
    onSetGamepadReportIntervalMs: (Int) -> Unit = {},
    onSetGamepadFreeSticks: (Boolean) -> Unit = {},
    onSetGamepadAbxyHoldLock: (Boolean) -> Unit = {},
    onSetGamepadStickClickL3R3: (Boolean) -> Unit = {},
    onSetGamepadDsuServerEnabled: (Boolean) -> Unit = {},
    onSetGamepadHidProfile: (HidControllerProfile) -> Unit = {},
    onSetGamepadButtonBoxCount: (Int) -> Unit = {},
    onSetGamepadButtonBoxLabel: (Int, String) -> Unit = { _, _ -> },
    onSetGamepadShowReadouts: (Boolean) -> Unit = {},
    onSetGamepadLayoutConfig: (GamepadLayoutMode, GamepadTouchpadVisibility, Boolean) -> Unit = { _, _, _ -> },
    onAddGamepadMacro: (label: String, mask: Int, adbKeys: List<Int>, turbo: Boolean) -> Unit = { _, _, _, _ -> },
    onRenameGamepadMacro: (id: String, newLabel: String) -> Unit = { _, _ -> },
    onToggleGamepadMacroTurbo: (String) -> Unit = {},
    onDeleteGamepadMacro: (String) -> Unit = {},
    moonlightSessionState: MoonlightSessionState = MoonlightSessionState(),
    moonlightVPlusConfig: MoonlightVPlusConfig = MoonlightVPlusConfig(),
    sunshineHost: String = "",
    onUpdateMoonlightVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit = {},
    onDispatchGameStreamInput: (String) -> Unit = {},
    onResetGamepadCustomization: () -> Unit = {},
    onExecuteMediaMacro: (MediaRemoteMacro, Boolean) -> Unit = { _, _ -> },
    onAddMediaMacro: (String, MediaMacroActionType, String) -> Unit = { _, _, _ -> },
    onUpdateMediaMacro: (MediaRemoteMacro) -> Unit = {},
    onDeleteMediaMacro: (String) -> Unit = {},
    onResetMediaMacros: () -> Unit = {},
    onSetShowKeyboardModifiers: (Boolean) -> Unit = {},
    openSharePaneInitially: Boolean = false,
    onConsumedInitialPane: () -> Unit = {},
    initialControlMode: String? = null,
    onConsumedInitialControlMode: () -> Unit = {},
    onVolumeMouseHandlerChanged: (((keyCode: Int, isDown: Boolean) -> Boolean)?) -> Unit = {},
    isFullScreen: Boolean = false,
    onFullScreenChanged: (fullScreen: Boolean, landscape: Boolean) -> Unit = { _, _ -> }
) {
    var transport by remember {
        mutableStateOf(
            if (openSharePaneInitially || initialControlMode == "passthrough") {
                ControlTransport.WIRELESS_ADB
            } else {
                ControlTransport.BLUETOOTH_HID
            }
        )
    }
    var activePane by remember { mutableStateOf(if (openSharePaneInitially) ControlPane.PASSTHROUGH else ControlPane.TRACKPAD) }
    var airMouseMode by remember { mutableStateOf(false) }
    var longPressHeld by remember { mutableStateOf(false) }
    var touchpadLeftHeld by remember { mutableStateOf(false) }
    var airMouseLeftHeld by remember { mutableStateOf(false) }
    var volumeLeftPressed by remember { mutableStateOf(false) }
    var volumeRightPressed by remember { mutableStateOf(false) }
    var volumeLeftHoldActive by remember { mutableStateOf(false) }
    val controlScope = rememberCoroutineScope()
    var volumeLeftHoldJob by remember { mutableStateOf<Job?>(null) }
    var trackpadSensitivity by remember { mutableFloatStateOf(settings.trackpadSensitivity) }
    var airMouseSensitivity by remember { mutableFloatStateOf(settings.airMouseSensitivity) }
    var dragLocked by remember { mutableStateOf(false) }
    var showPhysicalButtons by remember { mutableStateOf(settings.showTrackpadButtons) }
    var amoledBlack by remember { mutableStateOf(settings.amoledFullScreen) }
    var showGamepadCustomize by remember { mutableStateOf(false) }
    var showMediaMacrosDialog by remember { mutableStateOf(false) }
    var showMediaQuickKeyboard by remember { mutableStateOf(false) }
    var recenteredFeedbackNonce by remember { mutableIntStateOf(0) }
    var showRecenteredBadge by remember { mutableStateOf(false) }

    LaunchedEffect(recenteredFeedbackNonce) {
        if (recenteredFeedbackNonce > 0) {
            showRecenteredBadge = true
            delay(1400L)
            showRecenteredBadge = false
        }
    }

    // Share Input (UHID passthrough) is ADB-only; return to Mouse when switching away from ADB
    LaunchedEffect(transport) {
        if (transport != ControlTransport.WIRELESS_ADB && activePane == ControlPane.PASSTHROUGH) {
            activePane = ControlPane.TRACKPAD
        }
    }

    LaunchedEffect(settings.trackpadSensitivity) {
        trackpadSensitivity = settings.trackpadSensitivity
    }
    LaunchedEffect(settings.airMouseSensitivity) {
        airMouseSensitivity = settings.airMouseSensitivity
    }
    LaunchedEffect(settings.showTrackpadButtons) {
        showPhysicalButtons = settings.showTrackpadButtons
    }
    LaunchedEffect(settings.amoledFullScreen) {
        amoledBlack = settings.amoledFullScreen
    }

    LaunchedEffect(openSharePaneInitially) {
        if (openSharePaneInitially) {
            transport = ControlTransport.WIRELESS_ADB
            activePane = ControlPane.PASSTHROUGH
            onConsumedInitialPane()
        }
    }

    LaunchedEffect(initialControlMode) {
        if (!initialControlMode.isNullOrBlank()) {
            when (initialControlMode) {
                "mouse" -> activePane = ControlPane.TRACKPAD
                "trackpad" -> {
                    activePane = ControlPane.TRACKPAD
                    airMouseMode = false
                }
                "air_mouse" -> {
                    activePane = ControlPane.TRACKPAD
                    airMouseMode = true
                }
                "gamepad" -> activePane = ControlPane.GAMEPAD
                "keyboard" -> activePane = ControlPane.KEYBOARD
                "media" -> activePane = ControlPane.MEDIA
                "passthrough" -> {
                    transport = ControlTransport.WIRELESS_ADB
                    activePane = ControlPane.PASSTHROUGH
                }
            }
            onConsumedInitialControlMode()
        }
    }

    // Rotate-to-fullscreen state for Touchpad
    var enteredFullScreenByRotation by remember { mutableStateOf(false) }
    var fullScreenLandscapeLocked by remember { mutableStateOf(false) }
    var lastObservedLandscape by remember { mutableStateOf<Boolean?>(null) }

    // Ensure full-screen / landscape lock resets & all HID inputs unstick when leaving ControlScreen
    DisposableEffect(Unit) {
        onDispose {
            onVolumeMouseHandlerChanged(null)
            onReleaseAllHidInputs()
            onFullScreenChanged(false, false)
        }
    }

    val hostRootView = LocalView.current
    val latestActivePane by rememberUpdatedState(activePane)
    val latestAirMouseMode by rememberUpdatedState(airMouseMode)
    val latestIsFullScreen by rememberUpdatedState(isFullScreen)
    val latestOnFullScreenChanged by rememberUpdatedState(onFullScreenChanged)

    DisposableEffect(hostRootView) {
        val listener = android.view.View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            if (v.width <= 0 || v.height <= 0) return@OnLayoutChangeListener
            val isLandscape = v.width > v.height
            val prev = lastObservedLandscape
            if (prev == null) {
                lastObservedLandscape = isLandscape
                return@OnLayoutChangeListener
            }
            if (prev != isLandscape) {
                lastObservedLandscape = isLandscape
                if (isLandscape &&
                    latestActivePane == ControlPane.TRACKPAD &&
                    !latestAirMouseMode &&
                    !latestIsFullScreen
                ) {
                    enteredFullScreenByRotation = true
                    fullScreenLandscapeLocked = false
                    latestOnFullScreenChanged(true, false)
                } else if (!isLandscape && latestIsFullScreen && enteredFullScreenByRotation) {
                    enteredFullScreenByRotation = false
                    fullScreenLandscapeLocked = false
                    latestOnFullScreenChanged(false, false)
                }
            }
        }
        hostRootView.addOnLayoutChangeListener(listener)
        if (hostRootView.width > 0 && hostRootView.height > 0 && lastObservedLandscape == null) {
            lastObservedLandscape = hostRootView.width > hostRootView.height
        }
        onDispose {
            hostRootView.removeOnLayoutChangeListener(listener)
        }
    }

    if (isFullScreen) {
        BackHandler {
            enteredFullScreenByRotation = false
            fullScreenLandscapeLocked = false
            onFullScreenChanged(false, false)
        }
    }

    // Sticky keyboard modifiers
    var ctrlHeld by remember { mutableStateOf(false) }
    var altHeld by remember { mutableStateOf(false) }
    var shiftHeld by remember { mutableStateOf(false) }
    var metaHeld by remember { mutableStateOf(false) }

    // Air Mouse sensor controller (reused inside Trackpad -> Air Mouse mode)
    val context = LocalContext.current
    val latestTransport by rememberUpdatedState(transport)
    val latestOnHidMove by rememberUpdatedState(onHidMouseMove)
    val latestOnHidClick by rememberUpdatedState(onHidMouseClick)
    val latestOnSetHidBtn by rememberUpdatedState(onSetHidMouseButton)
    val latestOnAdbTap by rememberUpdatedState(onAdbTap)
    val latestOnAdbSwipe by rememberUpdatedState(onAdbSwipe)
    val latestOnAdbKey by rememberUpdatedState(onAdbKey)
    val latestVolumeClickMode by rememberUpdatedState(settings.volumeKeyClickMode)
    val latestNaturalScroll by rememberUpdatedState(settings.naturalScroll)
    val haptics = LocalHapticFeedback.current

    val sensorController = remember(context) {
        AirMouseSensorController(
            context = context,
            onPointerDelta = { dx, dy ->
                if (latestTransport == ControlTransport.BLUETOOTH_HID) {
                    latestOnHidMove(dx, dy, 0)
                }
            },
            onDoublePinchClick = {
                if (latestTransport == ControlTransport.BLUETOOTH_HID) {
                    latestOnHidClick(BluetoothHidController.MOUSE_LEFT)
                } else {
                    latestOnAdbTap(0.5f, 0.5f)
                }
            },
            onLeftButtonHoldChanged = { held ->
                if (latestTransport == ControlTransport.BLUETOOTH_HID) {
                    latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, held)
                }
            },
            onTelemetrySample = {}
        )
    }

    LaunchedEffect(airMouseMode, airMouseSensitivity, settings.pinchThresholdMs2, settings.pinchGyroGate) {
        sensorController.airMouseEnabled = airMouseMode
        sensorController.pinchClickEnabled = false
        sensorController.pointerSensitivity = (airMouseSensitivity * 10f).coerceIn(6f, 36f)
        sensorController.setThresholdMs2(settings.pinchThresholdMs2)
        sensorController.setMaxGyroGate(settings.pinchGyroGate)
    }

    DisposableEffect(activePane, airMouseMode) {
        dragLocked = false
        longPressHeld = false
        touchpadLeftHeld = false
        airMouseLeftHeld = false
        volumeLeftPressed = false
        volumeRightPressed = false
        volumeLeftHoldActive = false
        volumeLeftHoldJob?.cancel()
        volumeLeftHoldJob = null
        onReleaseAllHidInputs()
        if (activePane == ControlPane.TRACKPAD && airMouseMode) {
            sensorController.start()
        } else {
            sensorController.stop()
        }
        onDispose {
            sensorController.stop()
            volumeLeftHoldJob?.cancel()
            volumeLeftHoldJob = null
            longPressHeld = false
            touchpadLeftHeld = false
            airMouseLeftHeld = false
            volumeLeftPressed = false
            volumeRightPressed = false
            volumeLeftHoldActive = false
            onReleaseAllHidInputs()
        }
    }

    // Hardware volume button clicks while on Trackpad / Air Mouse (quick tap clicks; hold >= 280ms drags)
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
                            volumeLeftPressed = isDown
                            if (latestTransport == ControlTransport.BLUETOOTH_HID) {
                                if (isDown) {
                                    volumeLeftHoldJob?.cancel()
                                    volumeLeftHoldActive = false
                                    volumeLeftHoldJob = controlScope.launch {
                                        delay(LEFT_CLICK_HOLD_DELAY_MS)
                                        volumeLeftHoldActive = true
                                        airMouseLeftHeld = true
                                        latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, true)
                                    }
                                } else {
                                    volumeLeftHoldJob?.cancel()
                                    volumeLeftHoldJob = null
                                    if (volumeLeftHoldActive) {
                                        volumeLeftHoldActive = false
                                        airMouseLeftHeld = false
                                        latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, false)
                                    } else {
                                        latestOnHidClick(BluetoothHidController.MOUSE_LEFT)
                                    }
                                }
                            } else if (isDown) {
                                latestOnAdbTap(0.5f, 0.5f)
                            }
                            true
                        }
                        triggerRight -> {
                            volumeRightPressed = isDown
                            if (isDown) {
                                if (latestTransport == ControlTransport.BLUETOOTH_HID) {
                                    latestOnHidClick(BluetoothHidController.MOUSE_RIGHT)
                                } else {
                                    latestOnAdbKey(4)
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
            volumeLeftHoldJob?.cancel()
            volumeLeftHoldJob = null
            if (volumeLeftHoldActive || airMouseLeftHeld) {
                volumeLeftHoldActive = false
                airMouseLeftHeld = false
                if (latestTransport == ControlTransport.BLUETOOTH_HID) {
                    latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, false)
                }
            }
            volumeLeftPressed = false
            volumeRightPressed = false
            onVolumeMouseHandlerChanged(null)
        }
    }

    val activeModifiers: Byte = (
        (if (ctrlHeld) BluetoothHidController.MOD_CTRL.toInt() else 0) or
            (if (shiftHeld) BluetoothHidController.MOD_SHIFT.toInt() else 0) or
            (if (altHeld) BluetoothHidController.MOD_ALT.toInt() else 0) or
            (if (metaHeld) BluetoothHidController.MOD_META.toInt() else 0)
        ).toByte()

    fun sendKeyWithStickyMods(hidUsage: Byte, adbKeyCode: Int? = null) {
        when (transport) {
            ControlTransport.BLUETOOTH_HID -> {
                onHidKeyTap(hidUsage, activeModifiers)
                ctrlHeld = false
                altHeld = false
                shiftHeld = false
                metaHeld = false
            }
            ControlTransport.GAMESTREAM -> {
                onDispatchGameStreamInput("Key usage=${hidUsage.toInt() and 0xFF} mod=${activeModifiers.toInt() and 0xFF}")
                ctrlHeld = false
                altHeld = false
                shiftHeld = false
                metaHeld = false
            }
            ControlTransport.WIRELESS_ADB -> {
                if (adbKeyCode != null) onAdbKey(adbKeyCode)
            }
        }
    }

    val effectiveHidGamepadReport: (Int, Int, Int, Int, Int, Int, Int, Int) -> Unit = { buttonsMask, hat, lx, ly, rx, ry, lt, rt ->
        if (transport == ControlTransport.GAMESTREAM) {
            onDispatchGameStreamInput(
                "${moonlightVPlusConfig.controllerSpoof.shortLabel} btn=0x${buttonsMask.toString(16)} L=($lx,$ly)"
            )
        } else {
            onHidGamepadReport(buttonsMask, hat, lx, ly, rx, ry, lt, rt)
        }
    }

    val gamepadState = rememberVirtualGamepadState(
        isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID || transport == ControlTransport.GAMESTREAM,
        digitalTriggerButtonsEnabled = settings.gamepadDigitalTriggerButtonsEnabled,
        onSendHidGamepad = effectiveHidGamepadReport,
        onSendHidGamepad16 = if (transport == ControlTransport.GAMESTREAM) null else onHidGamepadReport16,
        onResetHidGamepad = {
            if (transport == ControlTransport.GAMESTREAM) {
                onDispatchGameStreamInput("${moonlightVPlusConfig.controllerSpoof.shortLabel} reset")
            } else {
                onResetHidGamepad()
            }
        },
        onSendAdbKey = onAdbKey,
        onSendAdbKeyAction = onAdbKeyAction,
        onSendAdbSwipe = onAdbSwipe,
        onGamepadSnapshot = onUpdateDsuGamepadState
    )

    val cycleGamepadStyle = {
        val styles = GamepadStyle.entries
        onSetGamepadStyle(styles[(settings.gamepadStyle.ordinal + 1) % styles.size])
    }

    val activeBtProfile = remember(settings.savedDeviceProfiles, hidState.connectedHostAddress, hidState.connectedHostName) {
        if (hidState.connectedHostAddress.isNullOrBlank() && hidState.connectedHostName.isNullOrBlank()) null
        else DeviceProfileMatcher.findForBluetooth(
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
            DeviceProfileMatcher.findForAdb(
                profiles = settings.savedDeviceProfiles,
                host = host,
                port = port
            )
        }
    }
    val activeControllerProfileName = when (transport) {
        ControlTransport.GAMESTREAM -> moonlightSessionState.hostInfo?.hostName?.ifBlank { sunshineHost }
            ?: sunshineHost.ifBlank { "GameStream" }
        ControlTransport.BLUETOOTH_HID -> activeBtProfile?.displayName ?: hidState.connectedHostName
        ControlTransport.WIRELESS_ADB -> activeAdbProfile?.displayName ?: connectedEndpoint
    }

    if (showGamepadCustomize) {
        GamepadCustomizeDialog(
            initialScale = settings.gamepadScale,
            initialOpacity = settings.gamepadOpacity,
            initialHaptics = settings.gamepadHapticsEnabled,
            initialVibrationIntensity = settings.gamepadVibrationIntensity,
            initialStyle = settings.gamepadStyle,
            initialLayoutMode = settings.gamepadLayoutMode,
            initialTouchpadVisibility = settings.gamepadTouchpadVisibility,
            initialShowL3R3 = settings.gamepadShowL3R3,
            initialGyroEnabled = settings.gamepadGyroEnabled,
            initialGyroSensitivity = settings.gamepadGyroSensitivity,
            initialGyroTarget = settings.gamepadGyroTarget,
            initialAnalogTriggers = settings.gamepadAnalogTriggersEnabled,
            initialDigitalTriggerButtons = settings.gamepadDigitalTriggerButtonsEnabled,
            initialReportIntervalMs = settings.gamepadReportIntervalMs,
            initialFreeSticks = settings.gamepadFreeSticksEnabled,
            initialAbxyHoldLock = settings.gamepadAbxyHoldLockEnabled,
            initialStickClickL3R3 = settings.gamepadStickClickL3R3Enabled,
            initialDsuServerEnabled = settings.gamepadDsuServerEnabled,
            initialHidProfile = settings.gamepadHidProfile,
            initialButtonBoxCount = settings.gamepadButtonBoxCount,
            dsuServerStatus = dsuServerStatus,
            initialShowReadouts = settings.gamepadShowReadouts,
            activeDeviceProfileName = activeControllerProfileName,
            macros = settings.gamepadMacros,
            onSaveAppearance = onSetGamepadAppearance,
            onSaveVibrationIntensity = onSetGamepadVibrationIntensity,
            onTestVibration = onTestGamepadVibration,
            onSaveStyle = onSetGamepadStyle,
            onSaveLayoutConfig = onSetGamepadLayoutConfig,
            onSaveGyro = onSetGamepadGyro,
            onSaveGyroTarget = onSetGamepadGyroTarget,
            onSaveAnalogTriggers = onSetGamepadAnalogTriggers,
            onSaveDigitalTriggerButtons = onSetGamepadDigitalTriggerButtons,
            onSaveReportIntervalMs = onSetGamepadReportIntervalMs,
            onSaveFreeSticks = onSetGamepadFreeSticks,
            onSaveAbxyHoldLock = onSetGamepadAbxyHoldLock,
            onSaveStickClickL3R3 = onSetGamepadStickClickL3R3,
            onSaveDsuServerEnabled = onSetGamepadDsuServerEnabled,
            onSaveHidProfile = onSetGamepadHidProfile,
            onSaveButtonBoxCount = onSetGamepadButtonBoxCount,
            onSaveShowReadouts = onSetGamepadShowReadouts,
            onAddMacro = onAddGamepadMacro,
            onRenameMacro = onRenameGamepadMacro,
            onToggleMacroTurbo = onToggleGamepadMacroTurbo,
            onDeleteMacro = onDeleteGamepadMacro,
            onResetAll = onResetGamepadCustomization,
            onDismiss = { showGamepadCustomize = false }
        )
    }

    if (showMediaMacrosDialog) {
        MediaMacrosCustomizeDialog(
            macros = settings.mediaMacros,
            isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
            onAddMacro = onAddMediaMacro,
            onUpdateMacro = { id, label, actionType, payload ->
                onUpdateMediaMacro(MediaRemoteMacro(id = id, label = label, actionType = actionType, payload = payload))
            },
            onDeleteMacro = onDeleteMediaMacro,
            onResetDefaults = onResetMediaMacros,
            onDismiss = { showMediaMacrosDialog = false }
        )
    }

    if (showMediaQuickKeyboard) {
        val clipboard = LocalClipboardManager.current
        var quickText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showMediaQuickKeyboard = false },
            title = {
                Text(
                    text = stringResource(R.string.media_quick_type_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = quickText,
                        onValueChange = { quickText = it },
                        placeholder = { Text(stringResource(R.string.media_quick_type_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("media_quick_type_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val clip = clipboard.getText()?.text.orEmpty()
                                if (clip.isNotEmpty()) {
                                    if (transport == ControlTransport.BLUETOOTH_HID) {
                                        onHidText(clip)
                                    } else {
                                        onAdbText(clip)
                                    }
                                    showMediaQuickKeyboard = false
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("media_quick_type_paste_btn")
                        ) {
                            Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Paste", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = { sendKeyWithStickyMods(HidKeyMap.KEY_BACKSPACE, 67) },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(0.8f)
                                .heightIn(min = 48.dp)
                                .testTag("media_quick_type_bksp_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Backspace",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = { sendKeyWithStickyMods(HidKeyMap.KEY_ENTER, 66) },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(0.8f)
                                .heightIn(min = 48.dp)
                                .testTag("media_quick_type_enter_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardReturn,
                                contentDescription = "Enter",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (quickText.isNotEmpty()) {
                            if (transport == ControlTransport.BLUETOOTH_HID) {
                                onHidText(quickText)
                            } else {
                                onAdbText(quickText)
                            }
                            quickText = ""
                        }
                        showMediaQuickKeyboard = false
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("media_quick_type_send_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Send")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showMediaQuickKeyboard = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }

    if (isFullScreen) {
        if (activePane == ControlPane.GAMEPAD) {
            FullScreenVirtualController(
                gamepadState = gamepadState,
                isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
                amoledBlack = amoledBlack,
                controlScale = settings.gamepadScale,
                controlOpacity = settings.gamepadOpacity,
                hapticsEnabled = settings.gamepadHapticsEnabled,
                vibrationIntensity = settings.gamepadVibrationIntensity,
                gamepadStyle = settings.gamepadStyle,
                layoutMode = settings.gamepadLayoutMode,
                touchpadVisibility = settings.gamepadTouchpadVisibility,
                showL3R3 = settings.gamepadShowL3R3,
                gyroEnabled = settings.gamepadGyroEnabled,
                gyroSensitivity = settings.gamepadGyroSensitivity,
                gyroTarget = settings.gamepadGyroTarget,
                analogTriggersEnabled = settings.gamepadAnalogTriggersEnabled,
                freeSticksEnabled = settings.gamepadFreeSticksEnabled,
                abxyHoldLockEnabled = settings.gamepadAbxyHoldLockEnabled,
                stickClickL3R3Enabled = settings.gamepadStickClickL3R3Enabled,
                showReadouts = settings.gamepadShowReadouts,
                hidProfile = settings.gamepadHidProfile,
                buttonBoxCount = settings.gamepadButtonBoxCount,
                buttonBoxLabels = settings.gamepadButtonBoxLabels,
                onRenameButtonBoxLabel = onSetGamepadButtonBoxLabel,
                onSendWheelReport = onHidWheelReport,
                onSendFlightReport = onHidFlightReport,
                onSendMotionReport = onHidMotionReport,
                onSendButtonBoxReport = onHidButtonBoxReport,
                onUpdateAdvancedExtras = onHidAdvancedExtras,
                onUpdateAdvancedGyroAxes = onHidAdvancedGyroAxes,
                onResetSpecialized = onResetHidGamepad,
                onCycleStyle = cycleGamepadStyle,
                onToggleGyro = { onSetGamepadGyro(!settings.gamepadGyroEnabled, settings.gamepadGyroSensitivity) },
                onTouchpadMove = { dx, dy ->
                    if (transport == ControlTransport.BLUETOOTH_HID) {
                        onHidMouseMove(dx, dy, 0)
                    }
                },
                onTouchpadClick = {
                    if (transport == ControlTransport.BLUETOOTH_HID) {
                        onHidMouseClick(BluetoothHidController.MOUSE_LEFT)
                    } else {
                        gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, true)
                        gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, false)
                    }
                },
                macros = settings.gamepadMacros,
                onOpenCustomize = { showGamepadCustomize = true },
                onToggleAmoled = {
                    val next = !amoledBlack
                    amoledBlack = next
                    onSetAmoledFullScreen(next)
                },
                onExitFullScreen = {
                    enteredFullScreenByRotation = false
                    fullScreenLandscapeLocked = false
                    onFullScreenChanged(false, false)
                }
            )
        } else if (airMouseMode) {
            FullScreenAirMousePad(
                volumeClickMode = settings.volumeKeyClickMode,
                isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
                leftHeld = airMouseLeftHeld,
                naturalScroll = settings.naturalScroll,
                amoledBlack = amoledBlack,
                onRecenter = {
                    sensorController.recenter()
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
                onHidMove = onHidMouseMove,
                onAdbSwipe = onAdbSwipe,
                onExitFullScreen = {
                    enteredFullScreenByRotation = false
                    fullScreenLandscapeLocked = false
                    onFullScreenChanged(false, false)
                }
            )
        } else {
            FullScreenMousePad(
                isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
                sensitivity = trackpadSensitivity,
                naturalScroll = settings.naturalScroll,
                dragLocked = dragLocked,
                amoledBlack = amoledBlack,
                landscapeLocked = fullScreenLandscapeLocked,
                onToggleRotate = {
                    val next = !fullScreenLandscapeLocked
                    fullScreenLandscapeLocked = next
                    enteredFullScreenByRotation = false
                    onFullScreenChanged(true, next)
                },
                onToggleAmoled = {
                    val next = !amoledBlack
                    amoledBlack = next
                    onSetAmoledFullScreen(next)
                },
                onExitFullScreen = {
                    enteredFullScreenByRotation = false
                    fullScreenLandscapeLocked = false
                    onFullScreenChanged(false, false)
                },
                onHidMove = onHidMouseMove,
                onHidClick = onHidMouseClick,
                onSetHidButton = onSetHidMouseButton,
                onPinchZoom = onHidZoomWheel,
                accelCurve = settings.trackpadAccelCurve,
                onAdbTap = onAdbTap,
                onAdbSwipe = onAdbSwipe
            )
        }
        return
    }

    var connectionExpanded by remember { mutableStateOf(false) }
    var speedPanelExpanded by remember { mutableStateOf(false) }

    val isLiveConnected = when (transport) {
        ControlTransport.GAMESTREAM -> moonlightSessionState.isStreaming || moonlightSessionState.hostInfo?.isPaired == true
        ControlTransport.BLUETOOTH_HID -> hidState.connectedHostName != null
        ControlTransport.WIRELESS_ADB -> adbState == AdbConnectionState.CONNECTED
    }
    val statusDotColor = when {
        transport == ControlTransport.GAMESTREAM && moonlightSessionState.isStreaming -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.GAMESTREAM && moonlightSessionState.hostInfo?.isPaired == true -> MaterialTheme.colorScheme.primary
        transport == ControlTransport.BLUETOOTH_HID && hidState.connectedHostName != null -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.WIRELESS_ADB && adbState == AdbConnectionState.CONNECTED -> MaterialTheme.colorScheme.primary
        transport == ControlTransport.BLUETOOTH_HID && hidState.isRegistered -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outline
    }
    val compactConnectionTitle = when (transport) {
        ControlTransport.GAMESTREAM -> {
            val target = moonlightSessionState.hostInfo?.hostName?.ifBlank { sunshineHost }
                ?: sunshineHost.ifBlank { "Sunshine / Apollo" }
            "$target · ${moonlightVPlusConfig.controllerSpoof.shortLabel}"
        }
        ControlTransport.BLUETOOTH_HID -> activeBtProfile?.displayName
            ?: hidState.connectedHostName
            ?: stringResource(
                if (hidState.isRegistered) R.string.control_hid_ready_tap else R.string.control_hid_standby_tap
            )
        ControlTransport.WIRELESS_ADB -> if (adbState == AdbConnectionState.CONNECTED) {
            stringResource(
                R.string.control_adb_connected,
                activeAdbProfile?.displayName ?: connectedEndpoint ?: stringResource(R.string.action_connect)
            )
        } else {
            stringResource(R.string.control_adb_not_connected)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        // Pinned Control Deck Architecture:
        // Top connection bar + pane selector NEVER scroll away, and Trackpad / Virtual Controller
        // occupy a locked, non-scrollable stage so thumb drags never slip the UI.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // 1. PINNED TOP BAR: Compact Connection Status + Quick Transport Toggle
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Compact clickable Connection Pill (opens/closes connection drawer)
                    Surface(
                        onClick = { connectionExpanded = !connectionExpanded },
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
                                        transport == ControlTransport.GAMESTREAM && moonlightSessionState.isStreaming ->
                                            stringResource(R.string.control_gs_live)
                                        transport == ControlTransport.GAMESTREAM ->
                                            stringResource(R.string.control_gs_ready)
                                        transport == ControlTransport.BLUETOOTH_HID && hidState.connectedHostName != null -> "HID LIVE"
                                        transport == ControlTransport.BLUETOOTH_HID && hidState.isRegistered -> "HID READY"
                                        transport == ControlTransport.WIRELESS_ADB && adbState == AdbConnectionState.CONNECTED -> "ADB LIVE"
                                        else -> stringResource(R.string.control_tap_pairing_hosts)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLiveConnected) statusDotColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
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

                    // 3-way GS / BT / ADB cycle pill — tap to switch transport quickly
                    val isBtTransport = transport == ControlTransport.BLUETOOTH_HID
                    val isGsTransport = transport == ControlTransport.GAMESTREAM
                    Surface(
                        onClick = {
                            val entries = ControlTransport.entries
                            transport = entries[(entries.indexOf(transport) + 1) % entries.size]
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            isGsTransport -> MaterialTheme.colorScheme.tertiaryContainer
                            isBtTransport -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.primaryContainer
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                isGsTransport -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
                                isBtTransport -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                            }
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("control_transport_toggle")
                    ) {
                        val contentTint = when {
                            isGsTransport -> MaterialTheme.colorScheme.onTertiaryContainer
                            isBtTransport -> MaterialTheme.colorScheme.onSecondaryContainer
                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                        }
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    isGsTransport -> Icons.Filled.SportsEsports
                                    isBtTransport -> Icons.Filled.Bluetooth
                                    else -> Icons.Filled.Wifi
                                },
                                contentDescription = stringResource(R.string.control_toggle_transport_cd),
                                tint = contentTint,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = transport.shortCode,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = contentTint,
                                maxLines = 1,
                                softWrap = false
                            )
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = null,
                                tint = contentTint.copy(alpha = 0.72f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                // Expandable Connection & Input Transport Panel
                AnimatedVisibility(visible = connectionExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Direct 3-way Input Transport Selector Chips (GS / BT / ADB)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ControlTransport.entries.forEach { option ->
                                FilterChip(
                                    selected = transport == option,
                                    onClick = { transport = option },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = when (option) {
                                                ControlTransport.GAMESTREAM -> Icons.Filled.SportsEsports
                                                ControlTransport.BLUETOOTH_HID -> Icons.Filled.Bluetooth
                                                ControlTransport.WIRELESS_ADB -> Icons.Filled.Wifi
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = "${option.label} (${option.shortCode})",
                                            style = MonoTextStyle,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier.testTag("control_input_chip_${option.shortCode.lowercase()}")
                                )
                            }
                        }

                        when (transport) {
                            ControlTransport.GAMESTREAM -> {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.SportsEsports,
                                                contentDescription = null,
                                                tint = if (moonlightSessionState.isStreaming) {
                                                    MaterialTheme.colorScheme.secondary
                                                } else {
                                                    MaterialTheme.colorScheme.tertiary
                                                }
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = stringResource(R.string.control_gs_spoof_title),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = stringResource(R.string.control_gs_spoof_note),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            MoonlightControllerSpoof.entries.forEach { spoof ->
                                                FilterChip(
                                                    selected = moonlightVPlusConfig.controllerSpoof == spoof,
                                                    onClick = {
                                                        onUpdateMoonlightVPlusConfig { it.copy(controllerSpoof = spoof) }
                                                    },
                                                    label = {
                                                        Text(
                                                            text = spoof.shortLabel,
                                                            style = MonoTextStyle,
                                                            maxLines = 1,
                                                            softWrap = false
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("control_gs_spoof_${spoof.id}")
                                                )
                                            }
                                        }
                                        if (moonlightSessionState.lastInputPacketsSent > 0L) {
                                            Text(
                                                text = "Packets: ${moonlightSessionState.lastInputPacketsSent} · ${moonlightSessionState.lastInputSummary}",
                                                style = MonoTextStyle,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            ControlTransport.BLUETOOTH_HID -> {
                                BluetoothHidConnectionCard(
                                    hidState = hidState,
                                    savedDeviceProfiles = settings.savedDeviceProfiles,
                                    onEnableHid = onEnableHid,
                                    onMakeDiscoverable = onMakeDiscoverable,
                                    onRefreshHosts = onRefreshHosts,
                                    onConnectHost = { addr ->
                                        onConnectHost(addr)
                                        connectionExpanded = false
                                    },
                                    onDisconnectHost = onDisconnectHost
                                )
                            }
                            ControlTransport.WIRELESS_ADB -> {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Wifi,
                                            contentDescription = null,
                                            tint = if (adbState == AdbConnectionState.CONNECTED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (adbState == AdbConnectionState.CONNECTED) {
                                                    stringResource(R.string.control_adb_target_prefix, connectedEndpoint ?: "")
                                                } else {
                                                    stringResource(R.string.control_no_adb_target)
                                                },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = stringResource(R.string.control_adb_hint_switch_bt),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. PINNED SUB-MODE SWITCHER BAR (no horizontal sliding; Share Input shown only in ADB mode)
                val visiblePanes = remember(transport) {
                    if (transport != ControlTransport.WIRELESS_ADB) {
                        ControlPane.entries.filter { it != ControlPane.PASSTHROUGH }
                    } else {
                        ControlPane.entries
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    visiblePanes.forEach { pane ->
                        val selected = activePane == pane
                        Surface(
                            onClick = {
                                activePane = pane
                                connectionExpanded = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("control_pane_${pane.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = pane.icon,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(pane.labelRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 3. PINNED ACTIVE STAGE (Trackpad & Controller have ZERO vertical scrolling)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (activePane) {
                    ControlPane.TRACKPAD -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Compact Pinned Trackpad / Air Mouse Toolbar (fitted full-width row, no horizontal sliding)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Merged Trackpad / Air Mouse mode chip — tap to switch
                                Surface(
                                    onClick = { airMouseMode = !airMouseMode },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (airMouseMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(
                                        1.dp,
                                        if (airMouseMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .weight(1.15f)
                                        .heightIn(min = 48.dp)
                                        .testTag("control_mode_toggle_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (airMouseMode) Icons.Filled.Mouse else Icons.Filled.TouchApp,
                                            contentDescription = null,
                                            tint = if (airMouseMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = stringResource(
                                                if (airMouseMode) R.string.control_mode_air_mouse else R.string.control_mode_trackpad
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (airMouseMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(
                                            imageVector = Icons.Filled.SwapHoriz,
                                            contentDescription = stringResource(R.string.control_switch_mouse_mode_cd),
                                            tint = if (airMouseMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                val activeSensitivity = if (airMouseMode) airMouseSensitivity else trackpadSensitivity
                                Surface(
                                    onClick = { speedPanelExpanded = !speedPanelExpanded },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (speedPanelExpanded) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(
                                        1.dp,
                                        if (speedPanelExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .weight(0.95f)
                                        .heightIn(min = 48.dp)
                                        .testTag("control_speed_toggle_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Tune,
                                            contentDescription = null,
                                            tint = if (speedPanelExpanded) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "${"%.1f".format(activeSensitivity)}x",
                                            style = MonoTextStyle,
                                            color = if (speedPanelExpanded) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                if (!airMouseMode) {
                                    Surface(
                                        onClick = {
                                            val next = !showPhysicalButtons
                                            showPhysicalButtons = next
                                            onSetShowTrackpadButtons(next)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (showPhysicalButtons) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(
                                            1.dp,
                                            if (showPhysicalButtons) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .weight(0.9f)
                                            .heightIn(min = 48.dp)
                                            .testTag("control_buttons_toggle")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    if (showPhysicalButtons) R.string.control_buttons_shown else R.string.control_buttons_hidden
                                                ),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (showPhysicalButtons) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        enteredFullScreenByRotation = false
                                        fullScreenLandscapeLocked = false
                                        onFullScreenChanged(true, false)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("control_fullscreen_rotate_btn")
                                ) {
                                    Icon(Icons.Filled.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.control_fullscreen_btn),
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            AnimatedVisibility(visible = speedPanelExpanded) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            val activeSensitivity = if (airMouseMode) airMouseSensitivity else trackpadSensitivity
                                            Text(
                                                text = stringResource(
                                                    if (airMouseMode) R.string.control_speed_air else R.string.control_speed_pad,
                                                    "%.1f".format(activeSensitivity)
                                                ),
                                                style = MonoTextStyle,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Slider(
                                                value = activeSensitivity,
                                                onValueChange = { value ->
                                                    if (airMouseMode) {
                                                        airMouseSensitivity = value
                                                    } else {
                                                        trackpadSensitivity = value
                                                    }
                                                },
                                                onValueChangeFinished = {
                                                    if (airMouseMode) {
                                                        onSetAirMouseSensitivity(airMouseSensitivity)
                                                    } else {
                                                        onSetTrackpadSensitivity(trackpadSensitivity)
                                                    }
                                                },
                                                valueRange = 0.6f..3.0f,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("control_sensitivity_slider")
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                onClick = { onSetNaturalScroll(!settings.naturalScroll) },
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (settings.naturalScroll) {
                                                    MaterialTheme.colorScheme.secondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                                },
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (settings.naturalScroll) {
                                                        MaterialTheme.colorScheme.secondary
                                                    } else {
                                                        MaterialTheme.colorScheme.outlineVariant
                                                    }
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("control_natural_scroll_toggle")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.SwapVert,
                                                        contentDescription = null,
                                                        tint = if (settings.naturalScroll) {
                                                            MaterialTheme.colorScheme.onSecondaryContainer
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = stringResource(R.string.control_natural_scroll),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (settings.naturalScroll) {
                                                            MaterialTheme.colorScheme.onSecondaryContainer
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurface
                                                        },
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                            if (airMouseMode) {
                                                Surface(
                                                    onClick = {
                                                        sensorController.recenter()
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        recenteredFeedbackNonce += 1
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("control_airmouse_recenter_btn")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.CenterFocusStrong,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Text(
                                                            text = stringResource(R.string.control_recenter),
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            maxLines = 1,
                                                            softWrap = false
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (airMouseMode) {
                                val isLeftHeld = dragLocked || airMouseLeftHeld
                                val accentColor = MaterialTheme.colorScheme.primary
                                val holdColor = MaterialTheme.colorScheme.tertiary
                                val padCenterColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                val padEdgeColor = MaterialTheme.colorScheme.surfaceContainerLow
                                val dotGridColor = MaterialTheme.colorScheme.outlineVariant
                                val hintTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                // Air Mouse stage matched 1:1 with TrackpadSurface: rounded 22dp, 1.5dp border, radial gradient, 36dp dot grid
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    border = BorderStroke(
                                        width = 1.5.dp,
                                        color = if (isLeftHeld) holdColor else accentColor.copy(alpha = 0.55f)
                                    ),
                                    color = padEdgeColor,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .clip(RoundedCornerShape(22.dp))
                                        .pointerInput(Unit) {
                                            awaitEachGesture {
                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                val downPos = down.position
                                                var prevPos = downPos
                                                val downTime = android.os.SystemClock.uptimeMillis()
                                                var maxTravel = 0f
                                                var isDragging = false
                                                var scrollAccum = 0f
                                                var totalDy = 0f

                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val change = event.changes.firstOrNull { it.id == down.id }
                                                        ?: event.changes.firstOrNull()
                                                        ?: break
                                                    val deltaY = change.position.y - prevPos.y
                                                    prevPos = change.position
                                                    val distFromDown = (change.position - downPos).getDistance()
                                                    if (distFromDown > maxTravel) maxTravel = distFromDown
                                                    if (maxTravel > 18f) isDragging = true

                                                    if (isDragging) {
                                                        change.consume()
                                                        totalDy += deltaY
                                                        if (latestTransport == ControlTransport.BLUETOOTH_HID) {
                                                            scrollAccum += deltaY
                                                            val rawSteps = (scrollAccum / 28f).toInt()
                                                            if (rawSteps != 0) {
                                                                scrollAccum -= rawSteps * 28f
                                                                val wheelSteps = if (latestNaturalScroll) -rawSteps else rawSteps
                                                                latestOnHidMove(0, 0, wheelSteps.coerceIn(-6, 6))
                                                            }
                                                        }
                                                    }

                                                    if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                                        val elapsed = android.os.SystemClock.uptimeMillis() - downTime
                                                        if (!isDragging && maxTravel <= 18f && elapsed <= 320L) {
                                                            // Quick single tap with no slide -> recenter gyro
                                                            sensorController.recenter()
                                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            recenteredFeedbackNonce += 1
                                                        } else if (isDragging && latestTransport != ControlTransport.BLUETOOTH_HID && kotlin.math.abs(totalDy) > 36f) {
                                                            val dirDy = if (latestNaturalScroll) -totalDy else totalDy
                                                            val endY = (0.5f + (dirDy / size.height.coerceAtLeast(1)).coerceIn(-0.35f, 0.35f))
                                                            latestOnAdbSwipe(0.5f, 0.5f, 0.5f, endY)
                                                        }
                                                        break
                                                    }
                                                }
                                            }
                                        }
                                        .testTag("control_air_mouse_surface")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.radialGradient(
                                                    colors = listOf(padCenterColor, padEdgeColor)
                                                )
                                            )
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val step = 36.dp.toPx()
                                            val dotColor = dotGridColor.copy(alpha = 0.72f)
                                            var x = step
                                            while (x < size.width) {
                                                var y = step
                                                while (y < size.height) {
                                                    drawCircle(color = dotColor, radius = 1.5.dp.toPx(), center = Offset(x, y))
                                                    y += step
                                                }
                                                x += step
                                            }
                                        }

                                        // Active Drag / Recentered status badge at top center
                                        androidx.compose.animation.AnimatedVisibility(
                                            visible = isLeftHeld || showRecenteredBadge,
                                            enter = fadeIn(),
                                            exit = fadeOut(),
                                            modifier = Modifier
                                                .align(Alignment.TopCenter)
                                                .padding(top = 12.dp)
                                        ) {
                                            val showingDrag = isLeftHeld
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = if (showingDrag) {
                                                    holdColor.copy(alpha = 0.18f)
                                                } else {
                                                    MaterialTheme.colorScheme.secondaryContainer
                                                },
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (showingDrag) holdColor else MaterialTheme.colorScheme.secondary
                                                )
                                            ) {
                                                Text(
                                                    text = stringResource(
                                                        if (showingDrag) R.string.control_dragging_badge else R.string.control_recentered_badge
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (showingDrag) holdColor else MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                                )
                                            }
                                        }

                                        Column(
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .padding(horizontal = 24.dp, vertical = 16.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Mouse,
                                                contentDescription = null,
                                                tint = if (isLeftHeld) holdColor else accentColor.copy(alpha = 0.75f),
                                                modifier = Modifier.size(34.dp)
                                            )
                                            Text(
                                                text = stringResource(
                                                    if (isLeftHeld) R.string.airmouse_title_holding else R.string.airmouse_title_default
                                                ),
                                                style = MaterialTheme.typography.labelLarge,
                                                textAlign = TextAlign.Center,
                                                color = if (isLeftHeld) holdColor else hintTextColor
                                            )
                                            Text(
                                                text = stringResource(R.string.airmouse_tap_recenter_hint),
                                                style = MaterialTheme.typography.labelSmall,
                                                textAlign = TextAlign.Center,
                                                color = hintTextColor.copy(alpha = 0.85f)
                                            )
                                        }

                                        val volHint = when (settings.volumeKeyClickMode) {
                                            VolumeKeyClickMode.UP_LEFT_DOWN_RIGHT -> stringResource(R.string.airmouse_vol_up_left_down_right)
                                            VolumeKeyClickMode.UP_RIGHT_DOWN_LEFT -> stringResource(R.string.airmouse_vol_up_right_down_left)
                                            VolumeKeyClickMode.OFF -> stringResource(R.string.airmouse_vol_off)
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                        ) {
                                            Text(
                                                text = volHint,
                                                style = MonoTextStyle,
                                                textAlign = TextAlign.Center,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }

                                // Bottom buttons for Air Mouse matched 1:1 with Trackpad (52.dp height, 26.dp pill corners)
                                val rightScale by animateFloatAsState(
                                    targetValue = if (volumeRightPressed) 0.95f else 1f,
                                    label = "air_mouse_right_scale"
                                )
                                val rightContainerColor by animateColorAsState(
                                    targetValue = if (volumeRightPressed) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    label = "air_mouse_right_bg"
                                )
                                val rightContentColor by animateColorAsState(
                                    targetValue = if (volumeRightPressed) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    label = "air_mouse_right_fg"
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    HoldableLeftClickButton(
                                        isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
                                        dragLocked = dragLocked,
                                        isExternallyPressed = volumeLeftPressed,
                                        isExternallyHeld = dragLocked || airMouseLeftHeld,
                                        cornerRadiusDp = 26,
                                        minHeightDp = 52,
                                        testTagName = "air_mouse_left_click_btn",
                                        onHeldChanged = { airMouseLeftHeld = it },
                                        onUnlockDrag = { dragLocked = false },
                                        onHidClick = onHidMouseClick,
                                        onSetHidButton = onSetHidMouseButton,
                                        onAdbTap = onAdbTap,
                                        modifier = Modifier.weight(1f)
                                    )
                                    CompactMiddleClickButton(
                                        enabled = transport == ControlTransport.BLUETOOTH_HID,
                                        minHeightDp = 52,
                                        cornerRadiusDp = 26,
                                        testTagName = "air_mouse_middle_click_btn",
                                        onClick = { onHidMouseClick(BluetoothHidController.MOUSE_MIDDLE) }
                                    )
                                    Button(
                                        onClick = {
                                            if (transport == ControlTransport.BLUETOOTH_HID) {
                                                onHidMouseClick(BluetoothHidController.MOUSE_RIGHT)
                                            } else {
                                                onAdbKey(4)
                                            }
                                        },
                                        shape = RoundedCornerShape(26.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = rightContainerColor,
                                            contentColor = rightContentColor
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 52.dp)
                                            .graphicsLayer {
                                                scaleX = rightScale
                                                scaleY = rightScale
                                            }
                                            .testTag("air_mouse_right_click_btn")
                                    ) {
                                        Text(
                                            text = stringResource(
                                                if (volumeRightPressed) R.string.control_right_pressed else R.string.control_right_click
                                            ),
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            } else {
                                // Pinned Full-Weight Trackpad Surface (never slips vertically)
                                TrackpadSurface(
                                    isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
                                    sensitivity = trackpadSensitivity,
                                    naturalScroll = settings.naturalScroll,
                                    dragLocked = dragLocked || longPressHeld || touchpadLeftHeld,
                                    amoledBlack = false,
                                    accelCurve = settings.trackpadAccelCurve,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    onHidMove = onHidMouseMove,
                                    onHidClick = onHidMouseClick,
                                    onPinchZoom = onHidZoomWheel,
                                    onSetHidButton = { bit, pressed ->
                                        if (bit == BluetoothHidController.MOUSE_LEFT) {
                                            longPressHeld = pressed
                                        }
                                        onSetHidMouseButton(bit, pressed)
                                    },
                                    onAdbTap = onAdbTap,
                                    onAdbSwipe = onAdbSwipe
                                )

                                // Pinned Bottom Physical Mouse Buttons
                                if (showPhysicalButtons) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        HoldableLeftClickButton(
                                            isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
                                            dragLocked = dragLocked || longPressHeld,
                                            isExternallyPressed = false,
                                            isExternallyHeld = dragLocked || longPressHeld || touchpadLeftHeld,
                                            cornerRadiusDp = 26,
                                            minHeightDp = 52,
                                            testTagName = "control_left_click_btn",
                                            onHeldChanged = { touchpadLeftHeld = it },
                                            onUnlockDrag = {
                                                dragLocked = false
                                                longPressHeld = false
                                            },
                                            onHidClick = onHidMouseClick,
                                            onSetHidButton = onSetHidMouseButton,
                                            onAdbTap = onAdbTap,
                                            modifier = Modifier.weight(1f)
                                        )
                                        CompactMiddleClickButton(
                                            enabled = transport == ControlTransport.BLUETOOTH_HID,
                                            minHeightDp = 52,
                                            cornerRadiusDp = 26,
                                            testTagName = "control_middle_click_btn",
                                            onClick = { onHidMouseClick(BluetoothHidController.MOUSE_MIDDLE) }
                                        )
                                        Button(
                                            onClick = {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidMouseClick(BluetoothHidController.MOUSE_RIGHT)
                                                } else {
                                                    onAdbKey(4)
                                                }
                                            },
                                            shape = RoundedCornerShape(26.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = MaterialTheme.colorScheme.onSurface
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 52.dp)
                                                .testTag("control_right_click_btn")
                                        ) {
                                            Text(
                                                text = stringResource(R.string.control_right_click),
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ControlPane.GAMEPAD -> {
                        // 100% Pinned Non-Scrollable Virtual Gamepad Stage
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            VirtualControllerPanel(
                                gamepadState = gamepadState,
                                isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
                                controlScale = settings.gamepadScale,
                                controlOpacity = settings.gamepadOpacity,
                                hapticsEnabled = settings.gamepadHapticsEnabled,
                                vibrationIntensity = settings.gamepadVibrationIntensity,
                                gamepadStyle = settings.gamepadStyle,
                                layoutMode = settings.gamepadLayoutMode,
                                touchpadVisibility = settings.gamepadTouchpadVisibility,
                                showL3R3 = settings.gamepadShowL3R3,
                                gyroEnabled = settings.gamepadGyroEnabled,
                                gyroSensitivity = settings.gamepadGyroSensitivity,
                                gyroTarget = settings.gamepadGyroTarget,
                                analogTriggersEnabled = settings.gamepadAnalogTriggersEnabled,
                                freeSticksEnabled = settings.gamepadFreeSticksEnabled,
                                abxyHoldLockEnabled = settings.gamepadAbxyHoldLockEnabled,
                                stickClickL3R3Enabled = settings.gamepadStickClickL3R3Enabled,
                                showReadouts = settings.gamepadShowReadouts,
                                hidProfile = settings.gamepadHidProfile,
                                buttonBoxCount = settings.gamepadButtonBoxCount,
                                buttonBoxLabels = settings.gamepadButtonBoxLabels,
                                onRenameButtonBoxLabel = onSetGamepadButtonBoxLabel,
                                onSendWheelReport = onHidWheelReport,
                                onSendFlightReport = onHidFlightReport,
                                onSendMotionReport = onHidMotionReport,
                                onSendButtonBoxReport = onHidButtonBoxReport,
                                onUpdateAdvancedExtras = onHidAdvancedExtras,
                                onUpdateAdvancedGyroAxes = onHidAdvancedGyroAxes,
                                onResetSpecialized = onResetHidGamepad,
                                onCycleStyle = cycleGamepadStyle,
                                onToggleGyro = { onSetGamepadGyro(!settings.gamepadGyroEnabled, settings.gamepadGyroSensitivity) },
                                onTouchpadMove = { dx, dy ->
                                    if (transport == ControlTransport.BLUETOOTH_HID) {
                                        onHidMouseMove(dx, dy, 0)
                                    }
                                },
                                onTouchpadClick = {
                                    if (transport == ControlTransport.BLUETOOTH_HID) {
                                        onHidMouseClick(BluetoothHidController.MOUSE_LEFT)
                                    } else {
                                        gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, true)
                                        gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, false)
                                    }
                                },
                                macros = settings.gamepadMacros,
                                onOpenCustomize = { showGamepadCustomize = true },
                                onEnterFullScreenLandscape = { onFullScreenChanged(true, true) },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    ControlPane.KEYBOARD -> {
                        RemoteKeyboardDeck(
                            isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
                            showModifiers = settings.showKeyboardModifiers,
                            onToggleShowModifiers = onSetShowKeyboardModifiers,
                            stageMode = true,
                            onSendText = { payload ->
                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                    onHidText(payload)
                                } else {
                                    onAdbText(payload)
                                }
                            },
                            onSendKey = { hidUsage, hidMods, adbKey ->
                                if (transport == ControlTransport.BLUETOOTH_HID && hidUsage != null) {
                                    onHidKeyTap(hidUsage, hidMods)
                                } else if (adbKey != null) {
                                    onAdbKey(adbKey)
                                }
                            }
                        )
                    }

                    ControlPane.MEDIA -> {
                        // 3-tier Mouse-matched stage: Top Prev / Play-Pause / Next bar + Center D-pad & Volume stage + Bottom nav/slide pills
                        val stageAccent = MaterialTheme.colorScheme.primary
                        val stageCenterColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        val stageEdgeColor = MaterialTheme.colorScheme.surfaceContainerLow
                        val dotGridColor = MaterialTheme.colorScheme.outlineVariant
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // 1. Pinned Top Transport Bar: Previous | Play / Pause | Next
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (transport == ControlTransport.BLUETOOTH_HID) {
                                            onHidConsumerKey(BluetoothHidController.CONSUMER_PREV_TRACK)
                                        } else onAdbKey(88)
                                    },
                                    shape = RoundedCornerShape(24.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("media_prev")
                                ) {
                                    Icon(Icons.Filled.SkipPrevious, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.media_prev),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = {
                                        if (transport == ControlTransport.BLUETOOTH_HID) {
                                            onHidConsumerKey(BluetoothHidController.CONSUMER_PLAY_PAUSE)
                                        } else onAdbKey(85)
                                    },
                                    shape = RoundedCornerShape(24.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1.35f)
                                        .heightIn(min = 48.dp)
                                        .testTag("media_play_pause")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.media_play_pause),
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (transport == ControlTransport.BLUETOOTH_HID) {
                                            onHidConsumerKey(BluetoothHidController.CONSUMER_NEXT_TRACK)
                                        } else onAdbKey(87)
                                    },
                                    shape = RoundedCornerShape(24.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("media_next")
                                ) {
                                    Text(
                                        text = stringResource(R.string.media_next),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.Filled.SkipNext, contentDescription = null, modifier = Modifier.size(20.dp))
                                }
                            }

                            // 2. Center Remote Focal Stage (matches Mouse rounded 22dp radial dot-grid canvas)
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                border = BorderStroke(1.5.dp, stageAccent.copy(alpha = 0.55f)),
                                color = stageEdgeColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(22.dp))
                            ) {
                                BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Brush.radialGradient(colors = listOf(stageCenterColor, stageEdgeColor)))
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val step = 36.dp.toPx()
                                        val dotColor = dotGridColor.copy(alpha = 0.72f)
                                        var x = step
                                        while (x < size.width) {
                                            var y = step
                                            while (y < size.height) {
                                                drawCircle(color = dotColor, radius = 1.5.dp.toPx(), center = Offset(x, y))
                                                y += step
                                            }
                                            x += step
                                        }
                                    }

                                    val dpadScale = when {
                                        maxHeight < 320.dp -> 0.78f
                                        maxHeight < 390.dp -> 0.90f
                                        else -> 1.0f
                                    }
                                    val petalLong = (88.dp * dpadScale).coerceAtLeast(66.dp)
                                    val petalShort = (68.dp * dpadScale).coerceAtLeast(54.dp)
                                    val okSize = (78.dp * dpadScale).coerceAtLeast(60.dp)
                                    val dpadGap = (10.dp * dpadScale).coerceAtLeast(6.dp)

                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        // Ergonomic, friendly soft-rounded D-pad cluster
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(dpadGap)
                                            ) {
                                                MediaDpadButton(
                                                    icon = Icons.Filled.KeyboardArrowUp,
                                                    contentDescription = "Up",
                                                    tag = "dpad_up",
                                                    width = petalLong,
                                                    height = petalShort,
                                                    shape = RoundedCornerShape(
                                                        topStart = 32.dp,
                                                        topEnd = 32.dp,
                                                        bottomStart = 18.dp,
                                                        bottomEnd = 18.dp
                                                    ),
                                                    repeatable = true
                                                ) {
                                                    sendKeyWithStickyMods(HidKeyMap.KEY_UP, 19)
                                                }
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(dpadGap),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    MediaDpadButton(
                                                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                                        contentDescription = "Left",
                                                        tag = "dpad_left",
                                                        width = petalShort,
                                                        height = petalLong,
                                                        shape = RoundedCornerShape(
                                                            topStart = 32.dp,
                                                            bottomStart = 32.dp,
                                                            topEnd = 18.dp,
                                                            bottomEnd = 18.dp
                                                        ),
                                                        repeatable = true
                                                    ) {
                                                        sendKeyWithStickyMods(HidKeyMap.KEY_LEFT, 21)
                                                    }
                                                    MediaDpadButton(
                                                        icon = Icons.AutoMirrored.Filled.KeyboardReturn,
                                                        label = "OK",
                                                        contentDescription = "Select / Enter",
                                                        tag = "dpad_ok",
                                                        width = okSize,
                                                        height = okSize,
                                                        shape = RoundedCornerShape(28.dp),
                                                        primary = true
                                                    ) {
                                                        sendKeyWithStickyMods(HidKeyMap.KEY_ENTER, 66)
                                                    }
                                                    MediaDpadButton(
                                                        icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                        contentDescription = "Right",
                                                        tag = "dpad_right",
                                                        width = petalShort,
                                                        height = petalLong,
                                                        shape = RoundedCornerShape(
                                                            topStart = 18.dp,
                                                            bottomStart = 18.dp,
                                                            topEnd = 32.dp,
                                                            bottomEnd = 32.dp
                                                        ),
                                                        repeatable = true
                                                    ) {
                                                        sendKeyWithStickyMods(HidKeyMap.KEY_RIGHT, 22)
                                                    }
                                                }
                                                MediaDpadButton(
                                                    icon = Icons.Filled.KeyboardArrowDown,
                                                    contentDescription = "Down",
                                                    tag = "dpad_down",
                                                    width = petalLong,
                                                    height = petalShort,
                                                    shape = RoundedCornerShape(
                                                        topStart = 18.dp,
                                                        topEnd = 18.dp,
                                                        bottomStart = 32.dp,
                                                        bottomEnd = 32.dp
                                                    ),
                                                    repeatable = true
                                                ) {
                                                    sendKeyWithStickyMods(HidKeyMap.KEY_DOWN, 20)
                                                }
                                            }
                                        }

                                        // Custom Media Macros Row (placed directly on top of Volume keys) + Tune button
                                        // In BT HID mode only BT-compatible Media Key macros are shown; ADB mode shows TV app launchers & URLs too.
                                        val visibleMediaMacros = remember(settings.mediaMacros, transport) {
                                            if (transport == ControlTransport.BLUETOOTH_HID) {
                                                settings.mediaMacros.filter { it.actionType == MediaMacroActionType.MEDIA_KEY }
                                            } else {
                                                settings.mediaMacros
                                            }
                                        }
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                FlowRow(
                                                    modifier = Modifier.weight(1f),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    if (visibleMediaMacros.isEmpty()) {
                                                        Surface(
                                                            onClick = { showMediaMacrosDialog = true },
                                                            shape = RoundedCornerShape(18.dp),
                                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                            modifier = Modifier
                                                                .heightIn(min = 48.dp)
                                                                .testTag("media_macros_add_empty")
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Filled.Tune,
                                                                    contentDescription = null,
                                                                    tint = MaterialTheme.colorScheme.primary,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                                Text(
                                                                    text = stringResource(R.string.media_macros_add_chip),
                                                                    style = MaterialTheme.typography.labelLarge,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    maxLines = 1
                                                                )
                                                            }
                                                        }
                                                    } else {
                                                        visibleMediaMacros.forEach { macro ->
                                                            val accentBg = when (macro.actionType) {
                                                                MediaMacroActionType.LAUNCH_APP -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                                                MediaMacroActionType.MEDIA_KEY -> MaterialTheme.colorScheme.surfaceContainerHigh
                                                                MediaMacroActionType.OPEN_URL -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
                                                            }
                                                            val accentFg = when (macro.actionType) {
                                                                MediaMacroActionType.LAUNCH_APP -> MaterialTheme.colorScheme.onPrimaryContainer
                                                                MediaMacroActionType.MEDIA_KEY -> MaterialTheme.colorScheme.onSurface
                                                                MediaMacroActionType.OPEN_URL -> MaterialTheme.colorScheme.onTertiaryContainer
                                                            }
                                                            val accentBorder = when (macro.actionType) {
                                                                MediaMacroActionType.LAUNCH_APP -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                                                MediaMacroActionType.MEDIA_KEY -> MaterialTheme.colorScheme.outlineVariant
                                                                MediaMacroActionType.OPEN_URL -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                                                            }
                                                            Surface(
                                                                onClick = {
                                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    onExecuteMediaMacro(macro, transport == ControlTransport.BLUETOOTH_HID)
                                                                },
                                                                shape = RoundedCornerShape(18.dp),
                                                                color = accentBg,
                                                                border = BorderStroke(1.dp, accentBorder),
                                                                modifier = Modifier
                                                                    .heightIn(min = 48.dp)
                                                                    .testTag("media_macro_btn_${macro.id}")
                                                            ) {
                                                                Box(
                                                                    contentAlignment = Alignment.Center,
                                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                                                ) {
                                                                    Text(
                                                                        text = macro.label,
                                                                        style = MaterialTheme.typography.labelLarge,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        color = accentFg,
                                                                        maxLines = 1,
                                                                        softWrap = false
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                Surface(
                                                    onClick = { showMediaQuickKeyboard = true },
                                                    shape = RoundedCornerShape(18.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("media_quick_type_btn")
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Keyboard,
                                                            contentDescription = stringResource(R.string.media_quick_type_cd),
                                                            tint = MaterialTheme.colorScheme.secondary,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                }
                                                Surface(
                                                    onClick = { showMediaMacrosDialog = true },
                                                    shape = RoundedCornerShape(18.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("media_macros_tune_btn")
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Tune,
                                                            contentDescription = stringResource(R.string.media_macros_tune_cd),
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            // Volume Rocker Bar on the main screen of the remote (hold Vol-/Vol+ to repeat, hold Mute for TV Input)
                                            Surface(
                                                shape = RoundedCornerShape(26.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(6.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                RepeatableMediaSurface(
                                                    onStep = {
                                                        if (transport == ControlTransport.BLUETOOTH_HID) {
                                                            onHidConsumerKey(BluetoothHidController.CONSUMER_VOL_DOWN)
                                                        } else onAdbKey(25)
                                                    },
                                                    shape = RoundedCornerShape(20.dp),
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    pressedColor = MaterialTheme.colorScheme.primaryContainer,
                                                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("media_vol_down")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp),
                                                        horizontalArrangement = Arrangement.Center,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            Icons.AutoMirrored.Filled.VolumeDown,
                                                            contentDescription = stringResource(R.string.media_vol_down),
                                                            tint = MaterialTheme.colorScheme.onSurface,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(
                                                            text = stringResource(R.string.media_vol_down),
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            softWrap = false
                                                        )
                                                    }
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(20.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                                                    modifier = Modifier
                                                        .weight(0.9f)
                                                        .heightIn(min = 48.dp)
                                                        .clip(RoundedCornerShape(20.dp))
                                                        .combinedClickable(
                                                            onClick = {
                                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                                    onHidConsumerKey(BluetoothHidController.CONSUMER_MUTE)
                                                                } else onAdbKey(164)
                                                            },
                                                            onLongClick = {
                                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                onExecuteMediaMacro(
                                                                    MediaRemoteMacro("quick_input", "Input", MediaMacroActionType.MEDIA_KEY, "TV_INPUT"),
                                                                    transport == ControlTransport.BLUETOOTH_HID
                                                                )
                                                            }
                                                        )
                                                        .testTag("media_mute")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp),
                                                        horizontalArrangement = Arrangement.Center,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            Icons.AutoMirrored.Filled.VolumeOff,
                                                            contentDescription = stringResource(R.string.media_mute),
                                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(
                                                            text = stringResource(R.string.media_mute),
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            maxLines = 1,
                                                            softWrap = false
                                                        )
                                                    }
                                                }
                                                RepeatableMediaSurface(
                                                    onStep = {
                                                        if (transport == ControlTransport.BLUETOOTH_HID) {
                                                            onHidConsumerKey(BluetoothHidController.CONSUMER_VOL_UP)
                                                        } else onAdbKey(24)
                                                    },
                                                    shape = RoundedCornerShape(20.dp),
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    pressedColor = MaterialTheme.colorScheme.primaryContainer,
                                                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("media_vol_up")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp),
                                                        horizontalArrangement = Arrangement.Center,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            Icons.AutoMirrored.Filled.VolumeUp,
                                                            contentDescription = stringResource(R.string.media_vol_up),
                                                            tint = MaterialTheme.colorScheme.onSurface,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(
                                                            text = stringResource(R.string.media_vol_up),
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            softWrap = false
                                                        )
                                                    }
                                                }
                                            }
                                            }
                                            Text(
                                                text = "${stringResource(R.string.media_hold_input_hint)}  •  ${stringResource(R.string.media_hold_power_hint)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }

                            // 3. Pinned Bottom Action Row (matches Mouse 52.dp pill row; hold Home for Power)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (transport == ControlTransport.BLUETOOTH_HID) {
                                            onHidConsumerKey(BluetoothHidController.CONSUMER_BACK)
                                        } else onAdbKey(4)
                                    },
                                    shape = RoundedCornerShape(26.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.media_back), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                                Surface(
                                    shape = RoundedCornerShape(26.dp),
                                    color = Color.Transparent,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .clip(RoundedCornerShape(26.dp))
                                        .combinedClickable(
                                            onClick = {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidConsumerKey(BluetoothHidController.CONSUMER_HOME)
                                                } else onAdbKey(3)
                                            },
                                            onLongClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onExecuteMediaMacro(
                                                    MediaRemoteMacro("quick_power", "Power", MediaMacroActionType.MEDIA_KEY, "POWER"),
                                                    transport == ControlTransport.BLUETOOTH_HID
                                                )
                                            }
                                        )
                                        .testTag("media_home_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.Home,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.media_home),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { sendKeyWithStickyMods(HidKeyMap.KEY_PAGE_UP, 92) },
                                    shape = RoundedCornerShape(26.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                ) {
                                    Text(stringResource(R.string.media_prev_slide), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { sendKeyWithStickyMods(HidKeyMap.KEY_PAGE_DOWN, 93) },
                                    shape = RoundedCornerShape(26.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                ) {
                                    Text(stringResource(R.string.media_next_slide), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    ControlPane.PASSTHROUGH -> {
                        InputDeviceShareCard(
                            adbState = adbState,
                            connectedEndpoint = connectedEndpoint,
                            streamConfig = streamConfig,
                            streamTelemetry = streamTelemetry,
                            onUpdateStreamConfig = onUpdateStreamConfig,
                            onStartPassthrough = onStartInputPassthrough,
                            onStopPassthrough = onStopInputPassthrough
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BluetoothHidConnectionCard(
    hidState: BluetoothHidState,
    savedDeviceProfiles: List<SavedDeviceProfile> = emptyList(),
    onEnableHid: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onRefreshHosts: () -> Unit,
    onConnectHost: (String) -> Unit,
    onDisconnectHost: () -> Unit
) {
    val activeHostProfile = remember(savedDeviceProfiles, hidState.connectedHostAddress, hidState.connectedHostName) {
        if (hidState.connectedHostAddress.isNullOrBlank() && hidState.connectedHostName.isNullOrBlank()) null
        else DeviceProfileMatcher.findForBluetooth(
            profiles = savedDeviceProfiles,
            macAddress = hidState.connectedHostAddress.orEmpty(),
            btName = hidState.connectedHostName.orEmpty()
        )
    }
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(
            1.dp,
            if (hidState.connectedHostName != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = when {
                        hidState.connectedHostName != null -> Icons.Filled.BluetoothConnected
                        hidState.isRegistered -> Icons.Filled.BluetoothSearching
                        else -> Icons.Filled.Bluetooth
                    },
                    contentDescription = null,
                    tint = if (hidState.connectedHostName != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = activeHostProfile?.displayName ?: hidState.connectedHostName ?: stringResource(R.string.control_bt_peripheral),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "• ${hidState.statusDetail}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRefreshHosts,
                    modifier = Modifier.testTag("hid_refresh_hosts_btn")
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = "Refresh paired Bluetooth hosts",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!hidState.isRegistered) {
                    Button(
                        onClick = onEnableHid,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hid_enable_btn")
                    ) {
                        Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.control_enable_bt_hid),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else if (hidState.connectedHostName != null) {
                    OutlinedButton(
                        onClick = onDisconnectHost,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hid_disconnect_btn")
                    ) {
                        Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_disconnect),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OutlinedButton(
                    onClick = onMakeDiscoverable,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("hid_discoverable_btn")
                ) {
                    Text(
                        text = stringResource(R.string.control_pair_new_host),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (hidState.bondedHosts.isNotEmpty()) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    hidState.bondedHosts.forEach { host ->
                        val isConnected = hidState.connectedHostAddress == host.address
                        val matchedProfile = remember(savedDeviceProfiles, host) {
                            DeviceProfileMatcher.findForBluetooth(
                                profiles = savedDeviceProfiles,
                                macAddress = host.address,
                                btName = host.name
                            )
                        }
                        val chipLabel = if (matchedProfile != null) {
                            val hidTag = matchedProfile.hidProfileId?.let { id ->
                                HidControllerProfile.fromId(id).shortLabel
                            }
                            if (hidTag != null) "${matchedProfile.displayName} • $hidTag"
                            else "${matchedProfile.displayName} • ${matchedProfile.role.shortBadge}"
                        } else {
                            host.name
                        }
                        FilterChip(
                            selected = isConnected,
                            onClick = {
                                if (isConnected) onDisconnectHost() else onConnectHost(host.address)
                            },
                            label = { Text(chipLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("hid_host_chip_${host.address}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InputDeviceShareCard(
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    streamConfig: StreamConfig,
    streamTelemetry: StreamTelemetry,
    onUpdateStreamConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onStartPassthrough: () -> Unit,
    onStopPassthrough: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var scanNonce by remember { mutableIntStateOf(0) }
    var liveEventCount by remember { mutableIntStateOf(0) }
    var lastEventSource by remember { mutableStateOf<String?>(null) }
    val activityFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { activityFocusRequester.requestFocus() }
    }
    val attachedPeripherals = remember(scanNonce) {
        InputDevice.getDeviceIds().toList().mapNotNull { id ->
            val dev = InputDevice.getDevice(id) ?: return@mapNotNull null
            if (dev.isVirtual) return@mapNotNull null
            val sources = dev.sources
            val isGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            val isMouse = (sources and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE
            val isKeyboard = (sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
                dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
            if (isGamepad || isMouse || isKeyboard) {
                val tag = when {
                    isGamepad -> "Controller"
                    isMouse -> "Mouse"
                    else -> "Keyboard"
                }
                "${dev.name} ($tag)"
            } else {
                null
            }
        }.distinct()
    }
    val serial = connectedEndpoint ?: "192.168.1.42:5555"
    val uhidCommand = remember(streamConfig, serial) { streamConfig.buildUhidShareCommand(serial) }
    val isSharingActive = streamTelemetry.isStreaming && streamTelemetry.transportLabel.startsWith("UHID Share")

    val stageAccent = if (isSharingActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
    val stageCenterColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val stageEdgeColor = MaterialTheme.colorScheme.surfaceContainerLow
    val dotGridColor = MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(activityFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown) {
                    val nativeDev = keyEvent.nativeKeyEvent.device
                    val sourceLabel = when {
                        nativeDev != null && !nativeDev.isVirtual -> nativeDev.name.take(22)
                        else -> "Key #${keyEvent.nativeKeyEvent.keyCode}"
                    }
                    liveEventCount += 1
                    lastEventSource = sourceLabel
                }
                false
            }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.any { it.type == PointerType.Mouse }) {
                            liveEventCount += 1
                            lastEventSource = "Mouse"
                        }
                    }
                }
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Pinned Top Toolbar (fixed non-scrolling rows: Input subset + Cursor mode / Rescan)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InputSubset.entries.forEach { subset ->
                    val selected = streamConfig.inputSubset == subset
                    Surface(
                        onClick = { onUpdateStreamConfig { it.copy(inputSubset = subset) } },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("control_input_subset_${subset.id}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = subset.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = {
                        val modes = CursorMode.entries
                        val next = modes[(streamConfig.cursorMode.ordinal + 1) % modes.size]
                        onUpdateStreamConfig { it.copy(cursorMode = next) }
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("control_cursor_mode_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = streamConfig.cursorMode.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Surface(
                    onClick = { scanNonce += 1 },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("refresh_attached_inputs_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.share_rescan),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 2. Center Stage Surface (matches Mouse rounded 22dp radial dot-grid stage)
        Surface(
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.5.dp, stageAccent.copy(alpha = if (isSharingActive) 0.9f else 0.55f)),
            color = stageEdgeColor,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.radialGradient(colors = listOf(stageCenterColor, stageEdgeColor)))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 36.dp.toPx()
                    val dotColor = dotGridColor.copy(alpha = 0.72f)
                    var x = step
                    while (x < size.width) {
                        var y = step
                        while (y < size.height) {
                            drawCircle(color = dotColor, radius = 1.5.dp.toPx(), center = Offset(x, y))
                            y += step
                        }
                        x += step
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Gamepad,
                        contentDescription = null,
                        tint = stageAccent.copy(alpha = 0.8f),
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = stringResource(R.string.share_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = stageAccent,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.share_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    // Live Peripheral Activity Monitor Card
                    Surface(
                        color = if (isSharingActive) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isSharingActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("share_live_activity_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSharingActive) MaterialTheme.colorScheme.secondary
                                                else MaterialTheme.colorScheme.outline
                                            )
                                    )
                                    Text(
                                        text = stringResource(
                                            if (isSharingActive) R.string.share_activity_live else R.string.share_activity_standby
                                        ),
                                        style = MonoTextStyle,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSharingActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${attachedPeripherals.size} USB/BT",
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            val eventSourceSnapshot = lastEventSource
                            Text(
                                text = if (liveEventCount > 0 && eventSourceSnapshot != null) {
                                    stringResource(R.string.share_activity_last_event, eventSourceSnapshot, liveEventCount)
                                } else {
                                    stringResource(R.string.share_activity_waiting)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (liveEventCount > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.share_attached_header, attachedPeripherals.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (attachedPeripherals.isNotEmpty()) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                            )
                            if (attachedPeripherals.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.share_no_devices),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                attachedPeripherals.forEach { label ->
                                    Text(
                                        text = "• $label",
                                        style = MonoTextStyle,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = uhidCommand,
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { clipboard.setText(AnnotatedString(uhidCommand)) },
                                modifier = Modifier.testTag("copy_uhid_command_btn")
                            ) {
                                Icon(
                                    Icons.Filled.ContentCopy,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Pinned Bottom Primary CTA (matches Mouse bottom action bar)
        Button(
            onClick = { if (isSharingActive) onStopPassthrough() else onStartPassthrough() },
            enabled = isSharingActive || adbState == AdbConnectionState.CONNECTED,
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isSharingActive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                contentColor = if (isSharingActive) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSecondary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("toggle_input_passthrough_btn")
        ) {
            Icon(
                imageVector = if (isSharingActive) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = when {
                    isSharingActive -> stringResource(R.string.share_stop)
                    adbState == AdbConnectionState.CONNECTED -> stringResource(
                        R.string.share_start_target,
                        connectedEndpoint ?: ""
                    )
                    else -> stringResource(R.string.share_connect_adb_first)
                },
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactMiddleClickButton(
    enabled: Boolean,
    minHeightDp: Int,
    cornerRadiusDp: Int,
    testTagName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentTint = if (enabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(cornerRadiusDp.dp),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .width(52.dp)
            .heightIn(min = minHeightDp.dp)
            .semantics { contentDescription = "Middle click" }
            .testTag(testTagName)
    ) {
        // Minimal scroll-wheel glyph (no "Mid" text label)
        Box(
            modifier = Modifier
                .width(10.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(contentTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(contentTint)
            )
        }
    }
}

private const val LEFT_CLICK_HOLD_DELAY_MS = 280L

@Composable
private fun HoldableLeftClickButton(
    isBluetoothHid: Boolean,
    dragLocked: Boolean,
    isExternallyPressed: Boolean,
    isExternallyHeld: Boolean,
    cornerRadiusDp: Int,
    minHeightDp: Int,
    testTagName: String,
    onHeldChanged: (Boolean) -> Unit,
    onUnlockDrag: () -> Unit,
    onHidClick: (buttonBit: Int) -> Unit,
    onSetHidButton: (buttonBit: Int, pressed: Boolean) -> Unit,
    onAdbTap: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestIsHid by rememberUpdatedState(isBluetoothHid)
    val latestDragLocked by rememberUpdatedState(dragLocked)
    val latestOnHeldChanged by rememberUpdatedState(onHeldChanged)
    val latestOnUnlockDrag by rememberUpdatedState(onUnlockDrag)
    val latestOnHidClick by rememberUpdatedState(onHidClick)
    val latestOnSetHidBtn by rememberUpdatedState(onSetHidButton)
    val latestOnAdbTap by rememberUpdatedState(onAdbTap)

    var isPressed by remember { mutableStateOf(false) }
    var isHolding by remember { mutableStateOf(false) }
    var holdTimerJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            holdTimerJob?.cancel()
            holdTimerJob = null
            if (isHolding) {
                isHolding = false
                latestOnHeldChanged(false)
                if (latestIsHid) {
                    latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, false)
                }
            }
            isPressed = false
        }
    }

    val showHeld = isHolding || isExternallyHeld
    val showPressed = (isPressed || isExternallyPressed) && !showHeld
    val buttonScale by animateFloatAsState(
        targetValue = if (showPressed || showHeld) 0.96f else 1f,
        label = "${testTagName}_scale"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            showHeld -> MaterialTheme.colorScheme.tertiary
            showPressed -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.primary
        },
        label = "${testTagName}_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            showHeld -> MaterialTheme.colorScheme.onTertiary
            showPressed -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onPrimary
        },
        label = "${testTagName}_fg"
    )
    val shape = RoundedCornerShape(cornerRadiusDp.dp)

    Surface(
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .heightIn(min = minHeightDp.dp)
            .graphicsLayer {
                scaleX = buttonScale
                scaleY = buttonScale
            }
            .clip(shape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    holdTimerJob?.cancel()
                    holdTimerJob = null
                    val wasDragLocked = latestDragLocked
                    var enteredHold = false
                    isPressed = true

                    if (latestIsHid && !wasDragLocked) {
                        holdTimerJob = scope.launch {
                            delay(LEFT_CLICK_HOLD_DELAY_MS)
                            enteredHold = true
                            isHolding = true
                            latestOnHeldChanged(true)
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, true)
                        }
                    }

                    val released = waitForUpOrCancellation() != null
                    holdTimerJob?.cancel()
                    holdTimerJob = null
                    isPressed = false

                    if (!released) {
                        if (enteredHold) {
                            isHolding = false
                            latestOnHeldChanged(false)
                            if (latestIsHid) {
                                latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, false)
                            }
                        } else if (wasDragLocked && latestIsHid) {
                            latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, false)
                            latestOnUnlockDrag()
                        }
                        return@awaitEachGesture
                    }

                    if (latestIsHid) {
                        when {
                            wasDragLocked -> {
                                latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, false)
                                latestOnUnlockDrag()
                                isHolding = false
                                latestOnHeldChanged(false)
                            }
                            enteredHold -> {
                                latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, false)
                                isHolding = false
                                latestOnHeldChanged(false)
                            }
                            else -> {
                                latestOnHidClick(BluetoothHidController.MOUSE_LEFT)
                            }
                        }
                    } else {
                        latestOnAdbTap(0.5f, 0.5f)
                    }
                }
            }
            .testTag(testTagName)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = stringResource(
                    when {
                        showHeld -> R.string.control_holding_left
                        showPressed -> R.string.control_left_pressed
                        else -> R.string.control_left_click
                    }
                ),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun FullScreenMousePad(
    isBluetoothHid: Boolean,
    sensitivity: Float,
    naturalScroll: Boolean = false,
    dragLocked: Boolean,
    amoledBlack: Boolean,
    landscapeLocked: Boolean,
    onToggleRotate: () -> Unit,
    onToggleAmoled: () -> Unit,
    onExitFullScreen: () -> Unit,
    onHidMove: (dx: Int, dy: Int, wheel: Int) -> Unit,
    onHidClick: (buttonBit: Int) -> Unit,
    onSetHidButton: (buttonBit: Int, pressed: Boolean) -> Unit,
    onPinchZoom: (Int) -> Unit = {},
    accelCurve: com.example.data.TrackpadAccelCurve = com.example.data.TrackpadAccelCurve.BALANCED,
    onAdbTap: (Float, Float) -> Unit,
    onAdbSwipe: (Float, Float, Float, Float) -> Unit
) {
    var showCornerControls by remember { mutableStateOf(true) }
    var showInitialHint by remember { mutableStateOf(true) }
    var longPressHeld by remember { mutableStateOf(false) }

    LaunchedEffect(showCornerControls, amoledBlack) {
        if (showCornerControls) {
            delay(3400L)
            showCornerControls = false
            showInitialHint = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (amoledBlack) Color.Black else MaterialTheme.colorScheme.background)
            .testTag("control_fullscreen_container")
    ) {
        TrackpadSurface(
            isBluetoothHid = isBluetoothHid,
            sensitivity = sensitivity,
            naturalScroll = naturalScroll,
            dragLocked = dragLocked || longPressHeld,
            amoledBlack = amoledBlack,
            isEdgeToEdge = true,
            accelCurve = accelCurve,
            modifier = Modifier.fillMaxSize(),
            onTripleTap = {
                showInitialHint = false
                showCornerControls = !showCornerControls
            },
            onHidMove = onHidMove,
            onHidClick = onHidClick,
            onPinchZoom = onPinchZoom,
            onSetHidButton = { bit, pressed ->
                if (bit == BluetoothHidController.MOUSE_LEFT) longPressHeld = pressed
                onSetHidButton(bit, pressed)
            },
            onAdbTap = onAdbTap,
            onAdbSwipe = onAdbSwipe
        )

        AnimatedVisibility(
            visible = showInitialHint,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = stringResource(R.string.trackpad_fs_hint),
                style = MonoTextStyle,
                color = if (amoledBlack) Color(0xFF4A4A4A) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(
            visible = showCornerControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = if (amoledBlack) Color(0xFF141414) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                border = BorderStroke(
                    1.dp,
                    if (amoledBlack) Color(0xFF2E2E2E) else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onToggleRotate,
                        modifier = Modifier.testTag("fullscreen_rotate_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ScreenRotation,
                            contentDescription = "Rotate full screen",
                            tint = if (landscapeLocked) MaterialTheme.colorScheme.primary
                            else if (amoledBlack) Color.White
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onToggleAmoled,
                        modifier = Modifier.testTag("fullscreen_amoled_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DarkMode,
                            contentDescription = "Toggle AMOLED Black mode",
                            tint = if (amoledBlack) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onExitFullScreen,
                        modifier = Modifier.testTag("fullscreen_exit_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Exit Full Screen",
                            tint = if (amoledBlack) Color(0xFFB5B5B5) else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FullScreenAirMousePad(
    volumeClickMode: VolumeKeyClickMode,
    isBluetoothHid: Boolean,
    leftHeld: Boolean,
    naturalScroll: Boolean = false,
    amoledBlack: Boolean = false,
    onRecenter: () -> Unit = {},
    onHidMove: (dx: Int, dy: Int, wheel: Int) -> Unit,
    onAdbSwipe: (Float, Float, Float, Float) -> Unit,
    onExitFullScreen: () -> Unit
) {
    val hostView = LocalView.current
    DisposableEffect(hostView) {
        val prevKeepOn = hostView.keepScreenOn
        hostView.keepScreenOn = true
        onDispose {
            hostView.keepScreenOn = prevKeepOn
        }
    }

    val latestIsHid by rememberUpdatedState(isBluetoothHid)
    val latestNaturalScroll by rememberUpdatedState(naturalScroll)
    val latestOnRecenter by rememberUpdatedState(onRecenter)
    val latestOnHidMove by rememberUpdatedState(onHidMove)
    val latestOnAdbSwipe by rememberUpdatedState(onAdbSwipe)

    var showExitControl by remember { mutableStateOf(false) }
    var showInitialHint by remember { mutableStateOf(true) }
    var tapStreak by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableStateOf(0L) }
    var recenteredNonce by remember { mutableIntStateOf(0) }
    var showRecentered by remember { mutableStateOf(false) }

    LaunchedEffect(recenteredNonce) {
        if (recenteredNonce > 0) {
            showRecentered = true
            delay(1300L)
            showRecentered = false
        }
    }

    LaunchedEffect(Unit) {
        delay(2800L)
        showInitialHint = false
    }

    LaunchedEffect(showExitControl) {
        if (showExitControl) {
            delay(3400L)
            showExitControl = false
        }
    }

    val volHint = when (volumeClickMode) {
        VolumeKeyClickMode.UP_LEFT_DOWN_RIGHT -> stringResource(R.string.airmouse_vol_up_left_down_right)
        VolumeKeyClickMode.UP_RIGHT_DOWN_LEFT -> stringResource(R.string.airmouse_vol_up_right_down_left)
        VolumeKeyClickMode.OFF -> stringResource(R.string.airmouse_vol_off)
    }
    val dotGridColor = MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (amoledBlack) Color.Black else MaterialTheme.colorScheme.background)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    var prevPos = downPos
                    val downTime = android.os.SystemClock.uptimeMillis()
                    var maxTravel = 0f
                    var isDragging = false
                    var scrollAccum = 0f
                    var totalDy = 0f

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                            ?: break
                        val deltaY = change.position.y - prevPos.y
                        prevPos = change.position
                        val distFromDown = (change.position - downPos).getDistance()
                        if (distFromDown > maxTravel) maxTravel = distFromDown
                        if (maxTravel > 18f) isDragging = true

                        if (isDragging) {
                            change.consume()
                            totalDy += deltaY
                            if (latestIsHid) {
                                scrollAccum += deltaY
                                val rawSteps = (scrollAccum / 28f).toInt()
                                if (rawSteps != 0) {
                                    scrollAccum -= rawSteps * 28f
                                    val wheelSteps = if (latestNaturalScroll) -rawSteps else rawSteps
                                    latestOnHidMove(0, 0, wheelSteps.coerceIn(-6, 6))
                                }
                            }
                        }

                        if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                            val now = android.os.SystemClock.uptimeMillis()
                            if (!isDragging && maxTravel <= 18f && (now - downTime) <= 320L) {
                                if (now - lastTapMs <= 450L) {
                                    tapStreak += 1
                                } else {
                                    tapStreak = 1
                                }
                                lastTapMs = now
                                if (tapStreak >= 3) {
                                    tapStreak = 0
                                    lastTapMs = 0L
                                    showInitialHint = false
                                    showExitControl = !showExitControl
                                } else if (tapStreak == 1) {
                                    latestOnRecenter()
                                    recenteredNonce += 1
                                }
                            } else if (isDragging && !latestIsHid && kotlin.math.abs(totalDy) > 36f) {
                                val dirDy = if (latestNaturalScroll) -totalDy else totalDy
                                val endY = (0.5f + (dirDy / size.height.coerceAtLeast(1)).coerceIn(-0.35f, 0.35f))
                                latestOnAdbSwipe(0.5f, 0.5f, 0.5f, endY)
                            }
                            break
                        }
                    }
                }
            }
            .testTag("air_mouse_fullscreen_container")
    ) {
        if (!amoledBlack) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 36.dp.toPx()
                val dotColor = dotGridColor.copy(alpha = 0.45f)
                var x = step
                while (x < size.width) {
                    var y = step
                    while (y < size.height) {
                        drawCircle(color = dotColor, radius = 1.5.dp.toPx(), center = Offset(x, y))
                        y += step
                    }
                    x += step
                }
            }
        }

        AnimatedVisibility(
            visible = showRecentered && !leftHeld,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 20.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (amoledBlack) Color(0xFF1A1A1A) else MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
            ) {
                Text(
                    text = stringResource(R.string.control_recentered_badge),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (amoledBlack) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = leftHeld,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = stringResource(R.string.airmouse_title_holding),
                style = MonoTextStyle,
                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f)
            )
        }

        AnimatedVisibility(
            visible = showInitialHint && !leftHeld,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = stringResource(R.string.airmouse_fs_hint, volHint),
                style = MonoTextStyle,
                color = if (amoledBlack) Color(0xFF4A4A4A) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(
            visible = showExitControl,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = if (amoledBlack) Color(0xFF141414) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                border = BorderStroke(
                    1.dp,
                    if (amoledBlack) Color(0xFF2E2E2E) else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                IconButton(
                    onClick = onExitFullScreen,
                    modifier = Modifier.testTag("air_mouse_fs_exit_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Exit Full Screen",
                        tint = if (amoledBlack) Color(0xFFB5B5B5) else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaDpadButton(
    icon: ImageVector,
    contentDescription: String,
    tag: String,
    width: Dp,
    height: Dp,
    shape: Shape,
    label: String? = null,
    primary: Boolean = false,
    repeatable: Boolean = false,
    onClick: () -> Unit
) {
    val content: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center) {
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
    }

    if (repeatable) {
        RepeatableMediaSurface(
            onStep = onClick,
            shape = shape,
            containerColor = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
            pressedColor = MaterialTheme.colorScheme.primaryContainer,
            borderColor = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            borderWidth = if (primary) 2.dp else 1.5.dp,
            tonalElevation = if (primary) 4.dp else 2.dp,
            modifier = Modifier
                .width(width)
                .height(height)
                .testTag(tag),
            content = content
        )
    } else {
        Surface(
            onClick = onClick,
            shape = shape,
            color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                width = if (primary) 2.dp else 1.5.dp,
                color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            ),
            tonalElevation = if (primary) 4.dp else 2.dp,
            modifier = Modifier
                .width(width)
                .height(height)
                .testTag(tag),
            content = content
        )
    }
}

@Composable
private fun RepeatableMediaSurface(
    onStep: () -> Unit,
    shape: Shape,
    containerColor: Color,
    pressedColor: Color,
    borderColor: Color,
    borderWidth: Dp = 1.dp,
    tonalElevation: Dp = 0.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestOnStep by rememberUpdatedState(onStep)
    var isPressed by remember { mutableStateOf(false) }
    var repeatJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            repeatJob?.cancel()
            repeatJob = null
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        label = "repeatable_media_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isPressed) pressedColor else containerColor,
        label = "repeatable_media_bg"
    )

    Surface(
        shape = shape,
        color = bgColor,
        border = BorderStroke(borderWidth, if (isPressed) MaterialTheme.colorScheme.primary else borderColor),
        tonalElevation = tonalElevation,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestOnStep()
                    repeatJob?.cancel()
                    repeatJob = scope.launch {
                        delay(360L)
                        while (true) {
                            latestOnStep()
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            delay(115L)
                        }
                    }
                    waitForUpOrCancellation()
                    repeatJob?.cancel()
                    repeatJob = null
                    isPressed = false
                }
            },
        content = content
    )
}
