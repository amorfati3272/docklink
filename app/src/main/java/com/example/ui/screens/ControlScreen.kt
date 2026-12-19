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
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wifi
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.HidKeyMap
import com.example.core.model.AdbConnectionState
import com.example.core.model.CursorMode
import com.example.core.model.InputSubset
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.wear.AirMouseSensorController
import com.example.data.DockSettings
import com.example.data.VolumeKeyClickMode
import com.example.ui.components.FullScreenVirtualController
import com.example.ui.components.GamepadCustomizeDialog
import com.example.ui.components.RemoteKeyboardDeck
import com.example.ui.components.VirtualControllerPanel
import com.example.ui.components.rememberVirtualGamepadState
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.MeshEmerald
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryAmber
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class ControlTransport(val label: String) {
    BLUETOOTH_HID("Bluetooth HID"),
    WIRELESS_ADB("Wireless ADB")
}

private enum class ControlPane(val label: String, val icon: ImageVector) {
    TRACKPAD("Mouse", Icons.Filled.Mouse),
    GAMEPAD("Controller", Icons.Filled.SportsEsports),
    KEYBOARD("Keyboard", Icons.Filled.Keyboard),
    MEDIA("Media & TV", Icons.Filled.Tv),
    PASSTHROUGH("Share Input", Icons.Filled.Gamepad)
}

/**
 * Bluke-inspired Wireless Controller Screen turning the phone into a Bluetooth HID
 * Mouse, Multi-Touch Trackpad, Keyboard with sticky modifiers, Media/TV Presenter Remote,
 * and USB/Bluetooth UHID Input Pass-Through to share connected peripherals with an ADB target.
 */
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
    onHidGamepadReport: (buttonsMask: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int) -> Unit,
    onResetHidGamepad: () -> Unit,
    onAdbTap: (Float, Float) -> Unit,
    onAdbSwipe: (Float, Float, Float, Float) -> Unit,
    onAdbKey: (Int) -> Unit,
    onAdbText: (String) -> Unit,
    onSetGamepadAppearance: (scale: Float, opacity: Float, haptics: Boolean) -> Unit = { _, _, _ -> },
    onAddGamepadMacro: (label: String, mask: Int, adbKeys: List<Int>) -> Unit = { _, _, _ -> },
    onDeleteGamepadMacro: (String) -> Unit = {},
    onResetGamepadCustomization: () -> Unit = {},
    onSetShowKeyboardModifiers: (Boolean) -> Unit = {},
    openSharePaneInitially: Boolean = false,
    onConsumedInitialPane: () -> Unit = {},
    initialControlMode: String? = null,
    onConsumedInitialControlMode: () -> Unit = {},
    onVolumeMouseHandlerChanged: (((keyCode: Int, isDown: Boolean) -> Boolean)?) -> Unit = {},
    isFullScreen: Boolean = false,
    onFullScreenChanged: (fullScreen: Boolean, landscape: Boolean) -> Unit = { _, _ -> }
) {
    var transport by remember { mutableStateOf(ControlTransport.BLUETOOTH_HID) }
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
                "passthrough" -> activePane = ControlPane.PASSTHROUGH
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
    var textDraft by remember { mutableStateOf("") }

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
        if (transport == ControlTransport.BLUETOOTH_HID) {
            onHidKeyTap(hidUsage, activeModifiers)
            ctrlHeld = false
            altHeld = false
            shiftHeld = false
            metaHeld = false
        } else if (adbKeyCode != null) {
            onAdbKey(adbKeyCode)
        }
    }

    val gamepadState = rememberVirtualGamepadState(
        isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
        onSendHidGamepad = onHidGamepadReport,
        onResetHidGamepad = onResetHidGamepad,
        onSendAdbKey = onAdbKey
    )

    if (showGamepadCustomize) {
        GamepadCustomizeDialog(
            initialScale = settings.gamepadScale,
            initialOpacity = settings.gamepadOpacity,
            initialHaptics = settings.gamepadHapticsEnabled,
            macros = settings.gamepadMacros,
            onSaveAppearance = onSetGamepadAppearance,
            onAddMacro = onAddGamepadMacro,
            onDeleteMacro = onDeleteGamepadMacro,
            onResetAll = onResetGamepadCustomization,
            onDismiss = { showGamepadCustomize = false }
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
        ControlTransport.BLUETOOTH_HID -> hidState.connectedHostName != null
        ControlTransport.WIRELESS_ADB -> adbState == AdbConnectionState.CONNECTED
    }
    val statusDotColor = when {
        transport == ControlTransport.BLUETOOTH_HID && hidState.connectedHostName != null -> MeshEmerald
        transport == ControlTransport.WIRELESS_ADB && adbState == AdbConnectionState.CONNECTED -> SignalCyan
        transport == ControlTransport.BLUETOOTH_HID && hidState.isRegistered -> TelemetryAmber
        else -> MaterialTheme.colorScheme.outline
    }
    val compactConnectionTitle = when (transport) {
        ControlTransport.BLUETOOTH_HID -> hidState.connectedHostName
            ?: if (hidState.isRegistered) "BT HID Ready • Tap to connect" else "BT HID Standby • Tap to enable"
        ControlTransport.WIRELESS_ADB -> if (adbState == AdbConnectionState.CONNECTED) {
            "ADB • ${connectedEndpoint ?: "Connected"}"
        } else {
            "Wireless ADB • Not connected"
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
                                        transport == ControlTransport.BLUETOOTH_HID && hidState.connectedHostName != null -> "HID LIVE"
                                        transport == ControlTransport.BLUETOOTH_HID && hidState.isRegistered -> "HID READY"
                                        transport == ControlTransport.WIRELESS_ADB && adbState == AdbConnectionState.CONNECTED -> "ADB LIVE"
                                        else -> "Tap for pairing & hosts"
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

                    // Compact Transport Toggle Pills (BT / ADB)
                    FilterChip(
                        selected = transport == ControlTransport.BLUETOOTH_HID,
                        onClick = { transport = ControlTransport.BLUETOOTH_HID },
                        label = { Text("BT") },
                        leadingIcon = {
                            Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("control_transport_hid")
                    )
                    FilterChip(
                        selected = transport == ControlTransport.WIRELESS_ADB,
                        onClick = { transport = ControlTransport.WIRELESS_ADB },
                        label = { Text("ADB") },
                        leadingIcon = {
                            Icon(Icons.Filled.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("control_transport_adb")
                    )
                }

                // Expandable Connection Panel (stays collapsed during active play/control so layout stays locked)
                AnimatedVisibility(visible = connectionExpanded) {
                    if (transport == ControlTransport.BLUETOOTH_HID) {
                        BluetoothHidConnectionCard(
                            hidState = hidState,
                            onEnableHid = onEnableHid,
                            onMakeDiscoverable = onMakeDiscoverable,
                            onRefreshHosts = onRefreshHosts,
                            onConnectHost = { addr ->
                                onConnectHost(addr)
                                connectionExpanded = false
                            },
                            onDisconnectHost = onDisconnectHost
                        )
                    } else {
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
                                    tint = if (adbState == AdbConnectionState.CONNECTED) SignalCyan else TelemetryAmber
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (adbState == AdbConnectionState.CONNECTED) {
                                            "Wireless ADB Target: ${connectedEndpoint ?: "Connected"}"
                                        } else {
                                            "No Wireless ADB Target Connected"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Pair & connect on the Dock tab, or switch to BT for zero-setup PC, Mac, TV & phone control.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. PINNED SUB-MODE SWITCHER STRIP
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ControlPane.entries.forEach { pane ->
                        val selected = activePane == pane
                        FilterChip(
                            selected = selected,
                            onClick = {
                                activePane = pane
                                connectionExpanded = false
                            },
                            label = {
                                Text(
                                    text = pane.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(pane.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("control_pane_${pane.name.lowercase()}")
                        )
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
                            // Compact Pinned Trackpad / Air Mouse Toolbar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = !airMouseMode,
                                    onClick = { airMouseMode = false },
                                    label = { Text("Trackpad") },
                                    leadingIcon = {
                                        Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("control_trackpad_mode_chip")
                                )
                                FilterChip(
                                    selected = airMouseMode,
                                    onClick = { airMouseMode = true },
                                    label = { Text("Air Mouse") },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Mouse, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("control_air_mouse_mode_chip")
                                )
                                val activeSensitivity = if (airMouseMode) airMouseSensitivity else trackpadSensitivity
                                FilterChip(
                                    selected = speedPanelExpanded,
                                    onClick = { speedPanelExpanded = !speedPanelExpanded },
                                    label = { Text("${"%.1f".format(activeSensitivity)}x", style = MonoTextStyle) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("control_speed_toggle_chip")
                                )
                                Button(
                                    onClick = {
                                        enteredFullScreenByRotation = false
                                        fullScreenLandscapeLocked = false
                                        onFullScreenChanged(true, false)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SignalCyan,
                                        contentColor = ObsidianBg
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("control_fullscreen_rotate_btn")
                                ) {
                                    Icon(Icons.Filled.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Full", fontWeight = FontWeight.Bold)
                                }
                                if (!airMouseMode) {
                                    FilterChip(
                                        selected = showPhysicalButtons,
                                        onClick = {
                                            val next = !showPhysicalButtons
                                            showPhysicalButtons = next
                                            onSetShowTrackpadButtons(next)
                                        },
                                        label = { Text(if (showPhysicalButtons) "Buttons" else "No Buttons") },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("control_buttons_toggle")
                                    )
                                }
                            }

                            AnimatedVisibility(visible = speedPanelExpanded) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        val activeSensitivity = if (airMouseMode) airMouseSensitivity else trackpadSensitivity
                                        Text(
                                            text = "${if (airMouseMode) "Air" else "Pad"} Speed ${"%.1f".format(activeSensitivity)}x",
                                            style = MonoTextStyle,
                                            color = SignalCyan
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
                                }
                            }

                            if (airMouseMode) {
                                val isLeftHeld = dragLocked || airMouseLeftHeld
                                // Air Mouse active stage: 1-finger vertical swipe scrolls wheel + volume button hint
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    border = BorderStroke(1.5.dp, if (isLeftHeld) TelemetryAmber else SignalCyan.copy(alpha = 0.65f)),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .pointerInput(Unit) {
                                            var scrollAccum = 0f
                                            var totalDy = 0f
                                            detectVerticalDragGestures(
                                                onDragStart = {
                                                    scrollAccum = 0f
                                                    totalDy = 0f
                                                },
                                                onDragEnd = {
                                                    if (latestTransport != ControlTransport.BLUETOOTH_HID && kotlin.math.abs(totalDy) > 36f) {
                                                        val endY = (0.5f + (totalDy / size.height.coerceAtLeast(1)).coerceIn(-0.35f, 0.35f))
                                                        latestOnAdbSwipe(0.5f, 0.5f, 0.5f, endY)
                                                    }
                                                },
                                                onVerticalDrag = { change, dragAmount ->
                                                    change.consume()
                                                    totalDy += dragAmount
                                                    if (latestTransport == ControlTransport.BLUETOOTH_HID) {
                                                        scrollAccum += dragAmount
                                                        val steps = (scrollAccum / 28f).toInt()
                                                        if (steps != 0) {
                                                            scrollAccum -= steps * 28f
                                                            latestOnHidMove(0, 0, steps.coerceIn(-6, 6))
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                        .testTag("control_air_mouse_surface")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.radialGradient(
                                                    colors = listOf(Color(0xFF152538), Color(0xFF0A0F18))
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Mouse,
                                                contentDescription = null,
                                                tint = if (isLeftHeld) TelemetryAmber else SignalCyan,
                                                modifier = Modifier.size(48.dp)
                                            )
                                            Text(
                                                text = if (isLeftHeld) "AIR MOUSE • HOLDING LEFT" else "AIR MOUSE ACTIVE",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isLeftHeld) TelemetryAmber else SignalCyan
                                            )
                                            Text(
                                                text = "Tilt to move cursor • Swipe up/down to scroll • Hold Left Click to drag.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            val volHint = when (settings.volumeKeyClickMode) {
                                                VolumeKeyClickMode.UP_LEFT_DOWN_RIGHT -> "Vol+ = Left (Hold)  •  Vol− = Right"
                                                VolumeKeyClickMode.UP_RIGHT_DOWN_LEFT -> "Vol+ = Right  •  Vol− = Left (Hold)"
                                                VolumeKeyClickMode.OFF -> "Volume button clicks are Off in Settings"
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                            ) {
                                                Text(
                                                    text = volHint,
                                                    style = MonoTextStyle,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Two bottom buttons for Air Mouse (tap clicks; hold >= 280ms drags; volume keys mirror pressed state)
                                val rightScale by animateFloatAsState(
                                    targetValue = if (volumeRightPressed) 0.95f else 1f,
                                    label = "air_mouse_right_scale"
                                )
                                val rightContainerColor by animateColorAsState(
                                    targetValue = if (volumeRightPressed) SignalCyan else MaterialTheme.colorScheme.surfaceVariant,
                                    label = "air_mouse_right_bg"
                                )
                                val rightContentColor by animateColorAsState(
                                    targetValue = if (volumeRightPressed) ObsidianBg else MaterialTheme.colorScheme.onSurface,
                                    label = "air_mouse_right_fg"
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    HoldableLeftClickButton(
                                        isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
                                        dragLocked = dragLocked,
                                        isExternallyPressed = volumeLeftPressed,
                                        isExternallyHeld = dragLocked || airMouseLeftHeld,
                                        cornerRadiusDp = 32,
                                        minHeightDp = 64,
                                        testTagName = "air_mouse_left_click_btn",
                                        onHeldChanged = { airMouseLeftHeld = it },
                                        onUnlockDrag = { dragLocked = false },
                                        onHidClick = onHidMouseClick,
                                        onSetHidButton = onSetHidMouseButton,
                                        onAdbTap = onAdbTap,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = {
                                            if (transport == ControlTransport.BLUETOOTH_HID) {
                                                onHidMouseClick(BluetoothHidController.MOUSE_RIGHT)
                                            } else {
                                                onAdbKey(4)
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = rightContainerColor,
                                            contentColor = rightContentColor
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 64.dp)
                                            .graphicsLayer {
                                                scaleX = rightScale
                                                scaleY = rightScale
                                            }
                                            .testTag("air_mouse_right_click_btn")
                                    ) {
                                        Text(
                                            text = if (volumeRightPressed) "Right • Pressed" else "Right Click",
                                            fontWeight = FontWeight.Bold,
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
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                            modifier = Modifier.weight(1.3f)
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidMouseClick(BluetoothHidController.MOUSE_MIDDLE)
                                                }
                                            },
                                            enabled = transport == ControlTransport.BLUETOOTH_HID,
                                            modifier = Modifier
                                                .weight(0.8f)
                                                .heightIn(min = 52.dp)
                                                .testTag("control_middle_click_btn")
                                        ) {
                                            Text("Mid")
                                        }
                                        Button(
                                            onClick = {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidMouseClick(BluetoothHidController.MOUSE_RIGHT)
                                                } else {
                                                    onAdbKey(4)
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = MaterialTheme.colorScheme.onSurface
                                            ),
                                            modifier = Modifier
                                                .weight(1.3f)
                                                .heightIn(min = 52.dp)
                                                .testTag("control_right_click_btn")
                                        ) {
                                            Text("Right Click", fontWeight = FontWeight.SemiBold)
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
                                macros = settings.gamepadMacros,
                                onOpenCustomize = { showGamepadCustomize = true },
                                onEnterFullScreenLandscape = { onFullScreenChanged(true, true) },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    ControlPane.KEYBOARD -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                RemoteKeyboardDeck(
                                    isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID,
                                    showModifiers = settings.showKeyboardModifiers,
                                    onToggleShowModifiers = onSetShowKeyboardModifiers,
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
                        }
                    }

                    ControlPane.MEDIA -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "Media Playback & Volume",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceEvenly
                                        ) {
                                            RemoteIconButton(Icons.Filled.SkipPrevious, "Previous Track", "media_prev") {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidConsumerKey(BluetoothHidController.CONSUMER_PREV_TRACK)
                                                } else onAdbKey(88)
                                            }
                                            RemoteIconButton(Icons.Filled.PlayArrow, "Play / Pause", "media_play_pause", primary = true) {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidConsumerKey(BluetoothHidController.CONSUMER_PLAY_PAUSE)
                                                } else onAdbKey(85)
                                            }
                                            RemoteIconButton(Icons.Filled.SkipNext, "Next Track", "media_next") {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidConsumerKey(BluetoothHidController.CONSUMER_NEXT_TRACK)
                                                } else onAdbKey(87)
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceEvenly
                                        ) {
                                            RemoteIconButton(Icons.AutoMirrored.Filled.VolumeDown, "Volume Down", "media_vol_down") {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidConsumerKey(BluetoothHidController.CONSUMER_VOL_DOWN)
                                                } else onAdbKey(25)
                                            }
                                            RemoteIconButton(Icons.AutoMirrored.Filled.VolumeOff, "Mute", "media_mute") {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidConsumerKey(BluetoothHidController.CONSUMER_MUTE)
                                                } else onAdbKey(164)
                                            }
                                            RemoteIconButton(Icons.AutoMirrored.Filled.VolumeUp, "Volume Up", "media_vol_up") {
                                                if (transport == ControlTransport.BLUETOOTH_HID) {
                                                    onHidConsumerKey(BluetoothHidController.CONSUMER_VOL_UP)
                                                } else onAdbKey(24)
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "TV & Presenter D-Pad",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        RemoteIconButton(Icons.Filled.KeyboardArrowUp, "Up", "dpad_up") {
                                            sendKeyWithStickyMods(HidKeyMap.KEY_UP, 19)
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RemoteIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Left", "dpad_left") {
                                                sendKeyWithStickyMods(HidKeyMap.KEY_LEFT, 21)
                                            }
                                            RemoteIconButton(Icons.AutoMirrored.Filled.KeyboardReturn, "Select / Enter", "dpad_ok", primary = true) {
                                                sendKeyWithStickyMods(HidKeyMap.KEY_ENTER, 66)
                                            }
                                            RemoteIconButton(Icons.AutoMirrored.Filled.ArrowForward, "Right", "dpad_right") {
                                                sendKeyWithStickyMods(HidKeyMap.KEY_RIGHT, 22)
                                            }
                                        }
                                        RemoteIconButton(Icons.Filled.KeyboardArrowDown, "Down", "dpad_down") {
                                            sendKeyWithStickyMods(HidKeyMap.KEY_DOWN, 20)
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    if (transport == ControlTransport.BLUETOOTH_HID) {
                                                        onHidConsumerKey(BluetoothHidController.CONSUMER_BACK)
                                                    } else onAdbKey(4)
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Back")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    if (transport == ControlTransport.BLUETOOTH_HID) {
                                                        onHidConsumerKey(BluetoothHidController.CONSUMER_HOME)
                                                    } else onAdbKey(3)
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Home")
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { sendKeyWithStickyMods(HidKeyMap.KEY_PAGE_UP, 92) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Text("Prev Slide")
                                            }
                                            OutlinedButton(
                                                onClick = { sendKeyWithStickyMods(HidKeyMap.KEY_PAGE_DOWN, 93) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Text("Next Slide")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ControlPane.PASSTHROUGH -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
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
    }
}

@Composable
private fun BluetoothHidConnectionCard(
    hidState: BluetoothHidState,
    onEnableHid: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onRefreshHosts: () -> Unit,
    onConnectHost: (String) -> Unit,
    onDisconnectHost: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(
            1.dp,
            if (hidState.connectedHostName != null) MeshEmerald else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = when {
                            hidState.connectedHostName != null -> Icons.Filled.BluetoothConnected
                            hidState.isRegistered -> Icons.Filled.BluetoothSearching
                            else -> Icons.Filled.Bluetooth
                        },
                        contentDescription = null,
                        tint = if (hidState.connectedHostName != null) MeshEmerald else SignalCyan
                    )
                    Column {
                        Text(
                            text = hidState.connectedHostName ?: "Bluetooth HID Peripheral",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = hidState.statusDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onRefreshHosts,
                    modifier = Modifier.testTag("hid_refresh_hosts_btn")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh paired Bluetooth hosts")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!hidState.isRegistered) {
                    Button(
                        onClick = onEnableHid,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hid_enable_btn")
                    ) {
                        Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Enable BT HID")
                    }
                } else if (hidState.connectedHostName != null) {
                    OutlinedButton(
                        onClick = onDisconnectHost,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertCoral),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hid_disconnect_btn")
                    ) {
                        Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Disconnect")
                    }
                }
                OutlinedButton(
                    onClick = onMakeDiscoverable,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("hid_discoverable_btn")
                ) {
                    Text("Pair New Host")
                }
            }

            if (hidState.bondedHosts.isNotEmpty()) {
                Text(
                    text = "Paired Hosts (tap to connect)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    hidState.bondedHosts.forEach { host ->
                        val isConnected = hidState.connectedHostAddress == host.address
                        FilterChip(
                            selected = isConnected,
                            onClick = {
                                if (isConnected) onDisconnectHost() else onConnectHost(host.address)
                            },
                            label = { Text(host.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, if (isSharingActive) MeshEmerald else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SHARE CONNECTED INPUT DEVICES",
                        style = MaterialTheme.typography.labelMedium,
                        color = SignalCyan
                    )
                    Text(
                        text = "Forward USB or Bluetooth controllers, mice, and keyboards attached to this phone to your Wireless ADB target over UHID.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { scanNonce += 1 },
                    modifier = Modifier.testTag("refresh_attached_inputs_btn")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Rescan attached input devices")
                }
            }

            // Live detected hardware peripherals
            Surface(
                color = ObsidianBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "ATTACHED CONTROLLERS / KEYBOARDS / MICE (${attachedPeripherals.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (attachedPeripherals.isNotEmpty()) MeshEmerald else TelemetryAmber
                    )
                    if (attachedPeripherals.isEmpty()) {
                        Text(
                            text = "No external USB/BT controller, mouse, or keyboard detected yet. Plug in or pair one and tap refresh.",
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

            Text(
                text = "Input Subset (Zero-Video UHID)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InputSubset.entries.forEach { subset ->
                    FilterChip(
                        selected = streamConfig.inputSubset == subset,
                        onClick = { onUpdateStreamConfig { it.copy(inputSubset = subset) } },
                        label = { Text(subset.label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("control_input_subset_${subset.id}")
                    )
                }
            }

            Text(
                text = "Pointer Mode",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CursorMode.entries.forEach { cursor ->
                    FilterChip(
                        selected = streamConfig.cursorMode == cursor,
                        onClick = { onUpdateStreamConfig { it.copy(cursorMode = cursor) } },
                        label = { Text(cursor.label) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("control_cursor_mode_${cursor.id}")
                    )
                }
            }

            // Generated scrcpy UHID pass-through command
            Surface(
                color = ObsidianBg,
                shape = RoundedCornerShape(12.dp),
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
                        color = SignalCyan,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { clipboard.setText(AnnotatedString(uhidCommand)) },
                        modifier = Modifier.testTag("copy_uhid_command_btn")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy UHID scrcpy command")
                    }
                }
            }

            Button(
                onClick = { if (isSharingActive) onStopPassthrough() else onStartPassthrough() },
                enabled = isSharingActive || adbState == AdbConnectionState.CONNECTED,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSharingActive) AlertCoral else MeshEmerald,
                    contentColor = if (isSharingActive) Color.White else ObsidianBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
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
                        isSharingActive -> "Stop Sharing Input"
                        adbState == AdbConnectionState.CONNECTED -> "Share to ${connectedEndpoint ?: "Target"}"
                        else -> "Connect Wireless ADB Target First"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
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
            showHeld -> TelemetryAmber
            showPressed -> SignalCyan
            else -> MaterialTheme.colorScheme.primary
        },
        label = "${testTagName}_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            showHeld || showPressed -> ObsidianBg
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
                text = when {
                    showHeld -> "Holding Left…"
                    showPressed -> "Left • Pressed"
                    else -> "Left Click"
                },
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
            .background(if (amoledBlack) Color.Black else ObsidianBg)
            .testTag("control_fullscreen_container")
    ) {
        TrackpadSurface(
            isBluetoothHid = isBluetoothHid,
            sensitivity = sensitivity,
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
                text = "Triple-tap anywhere for AMOLED & X",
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
                            tint = if (landscapeLocked) SignalCyan else Color.White
                        )
                    }
                    IconButton(
                        onClick = onToggleAmoled,
                        modifier = Modifier.testTag("fullscreen_amoled_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DarkMode,
                            contentDescription = "Toggle AMOLED Black mode",
                            tint = if (amoledBlack) TelemetryAmber else Color.White
                        )
                    }
                    IconButton(
                        onClick = onExitFullScreen,
                        modifier = Modifier.testTag("fullscreen_exit_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Exit Full Screen",
                            tint = if (amoledBlack) Color(0xFFB5B5B5) else Color.White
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
    val latestOnHidMove by rememberUpdatedState(onHidMove)
    val latestOnAdbSwipe by rememberUpdatedState(onAdbSwipe)

    var showExitControl by remember { mutableStateOf(false) }
    var showInitialHint by remember { mutableStateOf(true) }
    var tapStreak by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableStateOf(0L) }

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
        VolumeKeyClickMode.UP_LEFT_DOWN_RIGHT -> "Vol+ Left (hold) • Vol− Right"
        VolumeKeyClickMode.UP_RIGHT_DOWN_LEFT -> "Vol+ Right • Vol− Left (hold)"
        VolumeKeyClickMode.OFF -> "Volume clicks Off in Settings"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        val now = android.os.SystemClock.uptimeMillis()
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
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                var scrollAccum = 0f
                var totalDy = 0f
                detectVerticalDragGestures(
                    onDragStart = {
                        scrollAccum = 0f
                        totalDy = 0f
                    },
                    onDragEnd = {
                        if (!latestIsHid && kotlin.math.abs(totalDy) > 36f) {
                            val endY = (0.5f + (totalDy / size.height.coerceAtLeast(1)).coerceIn(-0.35f, 0.35f))
                            latestOnAdbSwipe(0.5f, 0.5f, 0.5f, endY)
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        totalDy += dragAmount
                        if (latestIsHid) {
                            scrollAccum += dragAmount
                            val steps = (scrollAccum / 28f).toInt()
                            if (steps != 0) {
                                scrollAccum -= steps * 28f
                                latestOnHidMove(0, 0, steps.coerceIn(-6, 6))
                            }
                        }
                    }
                )
            }
            .testTag("air_mouse_fullscreen_container")
    ) {
        AnimatedVisibility(
            visible = leftHeld,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "HOLDING LEFT",
                style = MonoTextStyle,
                color = TelemetryAmber.copy(alpha = 0.55f)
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
                text = "$volHint • Swipe scroll • Triple-tap X",
                style = MonoTextStyle,
                color = Color(0xFF4A4A4A)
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
                color = Color(0xFF141414),
                border = BorderStroke(1.dp, Color(0xFF2E2E2E))
            ) {
                IconButton(
                    onClick = onExitFullScreen,
                    modifier = Modifier.testTag("air_mouse_fs_exit_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Exit Full Screen",
                        tint = Color(0xFFB5B5B5)
                    )
                }
            }
        }
    }
}


@Composable
private fun ModifierChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(tag)
    )
}

@Composable
private fun KeyButton(
    label: String,
    modifier: Modifier = Modifier,
    tag: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(tag)
    ) {
        Text(label, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun ComboChip(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun RemoteIconButton(
    icon: ImageVector,
    contentDescription: String,
    tag: String,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (primary) SignalCyan else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (primary) SignalCyan else MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .size(56.dp)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
