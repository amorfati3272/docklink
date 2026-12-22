package com.example.ui.screens

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.MediaMacroActionType
import com.example.core.model.MediaRemoteMacro
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.moonlight.MoonlightControllerSpoof
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.terminal.DockTerminalContext
import com.example.core.vnc.VncSessionState
import com.example.core.wear.AirMouseSensorController
import com.example.data.ControlDeckTransportScope
import com.example.data.DockSettings
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.data.VolumeKeyClickMode
import com.example.ui.components.CompactTerminalIconPill
import com.example.ui.components.DockMotion
import com.example.ui.components.DockTerminalOverlay
import com.example.ui.components.FullScreenVirtualController
import com.example.ui.components.RemoteKeyboardDeck
import com.example.ui.components.VirtualControllerPanel
import com.example.ui.components.rememberVirtualGamepadState
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Keyboard
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.PlayCircle
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Touchpad
import com.example.ui.icons.filled.Usb
import com.example.ui.icons.filled.Wifi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


internal enum class ControlTransport(val label: String, val shortCode: String) {
    SCRCPY("scrcpy / ADB", "SCP"),
    BLUETOOTH_HID("Bluetooth HID", "BT"),
    REMOTE_DESKTOP("Remote Desktop Control", "RD")
}

private enum class ControlPane(val labelRes: Int, val icon: ImageVector) {
    TRACKPAD(R.string.control_pane_mouse, Icons.Filled.Mouse),
    GAMEPAD(R.string.control_pane_gamepad, Icons.Filled.SportsEsports),
    KEYBOARD(R.string.control_pane_keyboard, Icons.Filled.Keyboard),
    MEDIA(R.string.control_pane_media, Icons.Filled.PlayCircle),
    PASSTHROUGH(R.string.control_pane_share, Icons.Filled.Usb)
}

/**
 * Bluke-inspired Wireless Controller Screen turning the phone into a Bluetooth HID
 * Mouse, Multi-Touch Trackpad, Keyboard with sticky modifiers, Media/TV Presenter Remote,
 * and USB/Bluetooth UHID Input Pass-Through to share connected peripherals with an ADB target.
 */
@Composable
fun ControlScreen(
    physicalPads: com.example.PhysicalPads? = null,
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
    onSetGamepadControlOffsets: (Map<String, com.example.data.GamepadControlOffset>) -> Unit = {},
    onApplyGamepadGenrePreset: (com.example.data.GamepadGenrePreset) -> Unit = {},
    onSetGamepadLayoutConfig: (GamepadLayoutMode, GamepadTouchpadVisibility, Boolean) -> Unit = { _, _, _ -> },
    onAddGamepadMacro: (label: String, mask: Int, adbKeys: List<Int>, turbo: Boolean) -> Unit = { _, _, _, _ -> },
    onRenameGamepadMacro: (id: String, newLabel: String) -> Unit = { _, _ -> },
    onToggleGamepadMacroTurbo: (String) -> Unit = {},
    onDeleteGamepadMacro: (String) -> Unit = {},
    moonlightSessionState: MoonlightSessionState = MoonlightSessionState(),
    moonlightVPlusConfig: MoonlightVPlusConfig = MoonlightVPlusConfig(),
    vncSessionState: VncSessionState = VncSessionState(),
    sunshineHost: String = "",
    onUpdateMoonlightVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit = {},
    onDispatchGameStreamInput: (String) -> Unit = {},
    enabledRemoteDesktopModes: List<RemoteMode> = listOf(
        RemoteMode.MOONLIGHT,
        RemoteMode.VNC,
        RemoteMode.RDP,
        RemoteMode.CHROME_REMOTE,
        RemoteMode.STEAM_REMOTE
    ),
    onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit = { _, summary -> onDispatchGameStreamInput(summary) },
    onOpenRemoteDesktopTab: () -> Unit = {},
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
    onFullScreenChanged: (fullScreen: Boolean, landscape: Boolean) -> Unit = { _, _ -> },
    terminalLines: List<String> = emptyList(),
    termuxInstalled: Boolean = false,
    onRunTerminalCommand: (String) -> Unit = {},
    onOpenTermux: () -> Unit = {},
    onConnectScrcpyControl: () -> Unit = {},
    onScrcpyMouseMove: (dx: Int, dy: Int, wheel: Int) -> Unit = { _, _, _ -> },
    onSetScrcpyMouseButton: (buttonBit: Int, pressed: Boolean) -> Unit = { _, _ -> },
    onScrcpyMouseClick: (buttonBit: Int) -> Unit = {},
    onScrcpyExpandNotifs: () -> Unit = {},
    onScrcpyRotate: () -> Unit = {},
    onScrcpyBackOrWake: (Boolean) -> Unit = {},
    onAutoReconnectHid: () -> Unit = {},
    onOpenBluetoothSettings: () -> Unit = {}
) {
    var showTerminalOverlay by rememberSaveable { mutableStateOf(false) }
    var selectedRdModeId by rememberSaveable { mutableStateOf(RemoteMode.MOONLIGHT.id) }
    val availableRdModes = remember(enabledRemoteDesktopModes) {
        listOf(RemoteMode.VNC, RemoteMode.MOONLIGHT).filter { it in enabledRemoteDesktopModes }
    }
    val activeRdMode = remember(selectedRdModeId, availableRdModes) {
        availableRdModes.firstOrNull { it.id == selectedRdModeId } ?: availableRdModes.firstOrNull() ?: RemoteMode.VNC
    }
    var transport by remember {
        mutableStateOf(
            if (openSharePaneInitially || initialControlMode == "passthrough") {
                ControlTransport.SCRCPY
            } else {
                when (settings.controlDeckTransportScope) {
                    ControlDeckTransportScope.ALL -> ControlTransport.SCRCPY
                    ControlDeckTransportScope.ADB_CONTROL -> ControlTransport.SCRCPY
                    ControlDeckTransportScope.BT_CONTROL -> ControlTransport.BLUETOOTH_HID
                    ControlDeckTransportScope.MOONLIGHT_CONTROL -> ControlTransport.REMOTE_DESKTOP
                }
            }
        )
    }
    LaunchedEffect(settings.controlDeckTransportScope) {
        if (!openSharePaneInitially && initialControlMode != "passthrough") {
            when (settings.controlDeckTransportScope) {
                ControlDeckTransportScope.ALL -> Unit
                ControlDeckTransportScope.ADB_CONTROL -> transport = ControlTransport.SCRCPY
                ControlDeckTransportScope.BT_CONTROL -> transport = ControlTransport.BLUETOOTH_HID
                ControlDeckTransportScope.MOONLIGHT_CONTROL -> transport = ControlTransport.REMOTE_DESKTOP
            }
        }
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
    var editGamepadLayoutMode by remember { mutableStateOf(false) }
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

    var pendingHidProfileSwitch by remember { mutableStateOf<HidControllerProfile?>(null) }

    // Auto-reconnect BT HID to last bonded host when switching into BT HID while idle
    LaunchedEffect(transport) {
        if (transport == ControlTransport.BLUETOOTH_HID && hidState.isRegistered && hidState.connectedHostName == null) {
            onAutoReconnectHid()
        }
    }

    val availableTransports = ControlTransport.entries.filter {
        when (it) {
            ControlTransport.REMOTE_DESKTOP -> availableRdModes.isNotEmpty()
            ControlTransport.BLUETOOTH_HID -> hidState.isSupported
            else -> true
        }
    }
    LaunchedEffect(availableTransports, transport) {
        if (transport !in availableTransports) transport = availableTransports.first()
    }
    val bluetooth = transport == ControlTransport.BLUETOOTH_HID
    val moonPad = transport == ControlTransport.REMOTE_DESKTOP && activeRdMode == RemoteMode.MOONLIGHT
    val vnc = transport == ControlTransport.REMOTE_DESKTOP && activeRdMode == RemoteMode.VNC
    val generic = settings.gamepadHidProfile in listOf(
        HidControllerProfile.WINDOWS_DINPUT,
        HidControllerProfile.ANDROID_GAMEPAD,
        HidControllerProfile.ADVANCED_GAMEPAD
    )
    val analog = moonPad || (bluetooth && generic)
    val canShare = !vnc && (!bluetooth || generic)
    val panes = ControlPane.entries.filter { pane ->
        when (pane) {
            ControlPane.PASSTHROUGH -> canShare
            ControlPane.GAMEPAD -> !vnc
            ControlPane.TRACKPAD -> !moonPad && !(bluetooth && hidState.padOnly)
            else -> !moonPad && !(bluetooth && hidState.padOnly)
        }
    }
    LaunchedEffect(panes, activePane) {
        if (activePane !in panes) activePane = panes.first()
        if (vnc) showGamepadCustomize = false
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
            transport = ControlTransport.SCRCPY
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
                    transport = ControlTransport.SCRCPY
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
    val dock = context.applicationContext as? com.example.DockLinkApplication
    val selectedTarget = when {
        bluetooth -> hidState.connectedHostAddress
        moonPad -> if (moonlightSessionState.enetConnected) sunshineHost else null
        else -> connectedEndpoint?.takeIf {
            streamTelemetry.isStreaming && streamTelemetry.transportLabel.startsWith("UHID Kernel HID") &&
                dock?.scrcpyClient?.gamepadReady() == true
        }
    }
    val padDevices = physicalPads?.devices.orEmpty()
    var source by remember(transport, selectedTarget, activePane, padDevices, canShare) { mutableStateOf<Int?>(null) }
    val sharing = activePane == ControlPane.PASSTHROUGH && canShare && source != null
    DisposableEffect(sharing, source, transport, selectedTarget, physicalPads) {
        val selected = source
        if (sharing && selected != null && dock != null) {
            physicalPads?.route(selected) { p ->
                val lx8 = ((p.lx.coerceIn(-32767, 32767) / 32767f) * 127f).toInt().coerceIn(-127, 127)
                val ly8 = ((p.ly.coerceIn(-32767, 32767) / 32767f) * 127f).toInt().coerceIn(-127, 127)
                val rx8 = ((p.rx.coerceIn(-32767, 32767) / 32767f) * 127f).toInt().coerceIn(-127, 127)
                val ry8 = ((p.ry.coerceIn(-32767, 32767) / 32767f) * 127f).toInt().coerceIn(-127, 127)
                val lt8 = ((p.lt.coerceIn(0, 65535) / 65535f) * 255f).toInt().coerceIn(0, 255)
                val rt8 = ((p.rt.coerceIn(0, 65535) / 65535f) * 255f).toInt().coerceIn(0, 255)
                onUpdateDsuGamepadState(p.buttons, p.hat, lx8, ly8, rx8, ry8, lt8, rt8)
                when {
                    bluetooth -> dock.bluetoothHidController.state.value.connectedHostAddress == selectedTarget &&
                        p.emit(dock.bluetoothHidController::sendGamepadReport16)
                    moonPad -> dock.moonlightSessionClient.sendPad(p)
                    else -> dock.scrcpyClient.forwardHardwareGamepadReport(p.buttons, p.hat, lx8, ly8, rx8, ry8, lt8, rt8)
                }
            }
        }
        onDispose { if (sharing) physicalPads?.route(null, null) }
    }
    val latestTransport by rememberUpdatedState(transport)
    val latestOnHidMove by rememberUpdatedState(onHidMouseMove)
    val latestOnHidClick by rememberUpdatedState(onHidMouseClick)
    val latestOnSetHidBtn by rememberUpdatedState(onSetHidMouseButton)
    val latestOnScrcpyMove by rememberUpdatedState(onScrcpyMouseMove)
    val latestOnScrcpyClick by rememberUpdatedState(onScrcpyMouseClick)
    val latestOnSetScrcpyBtn by rememberUpdatedState(onSetScrcpyMouseButton)
    val latestOnAdbTap by rememberUpdatedState(onAdbTap)
    val latestOnAdbSwipe by rememberUpdatedState(onAdbSwipe)
    val latestOnAdbKey by rememberUpdatedState(onAdbKey)
    val latestActiveRdMode by rememberUpdatedState(activeRdMode)
    val latestOnDispatchRdInput by rememberUpdatedState(onDispatchRemoteDesktopInput)
    val latestVolumeClickMode by rememberUpdatedState(settings.volumeKeyClickMode)
    val latestNaturalScroll by rememberUpdatedState(settings.naturalScroll)
    val haptics = LocalHapticFeedback.current

    val useRelativeMouse = true

    val effectiveMouseMove: (Int, Int, Int) -> Unit = { dx, dy, wheel ->
        when (transport) {
            ControlTransport.BLUETOOTH_HID -> onHidMouseMove(dx, dy, wheel)
            ControlTransport.SCRCPY -> onScrcpyMouseMove(dx, dy, wheel)
            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Mouse ($dx,$dy) wheel=$wheel")
        }
    }
    val effectiveMouseClick: (Int) -> Unit = { buttonBit ->
        when (transport) {
            ControlTransport.BLUETOOTH_HID -> onHidMouseClick(buttonBit)
            ControlTransport.SCRCPY -> onScrcpyMouseClick(buttonBit)
            ControlTransport.REMOTE_DESKTOP -> {
                val label = when (buttonBit) {
                    BluetoothHidController.MOUSE_RIGHT -> "right"
                    BluetoothHidController.MOUSE_MIDDLE -> "middle"
                    else -> "left"
                }
                onDispatchRemoteDesktopInput(activeRdMode, "Mouse $label click")
            }
        }
    }
    val effectiveSetMouseButton: (Int, Boolean) -> Unit = { buttonBit, pressed ->
        when (transport) {
            ControlTransport.BLUETOOTH_HID -> onSetHidMouseButton(buttonBit, pressed)
            ControlTransport.SCRCPY -> onSetScrcpyMouseButton(buttonBit, pressed)
            ControlTransport.REMOTE_DESKTOP -> {
                val label = when (buttonBit) {
                    BluetoothHidController.MOUSE_RIGHT -> "right"
                    BluetoothHidController.MOUSE_MIDDLE -> "middle"
                    else -> "left"
                }
                onDispatchRemoteDesktopInput(activeRdMode, "Mouse $label ${if (pressed) "down" else "up"}")
            }
        }
    }
    val effectiveZoomWheel: (Int) -> Unit = { wheel ->
        when (transport) {
            ControlTransport.BLUETOOTH_HID -> onHidZoomWheel(wheel)
            ControlTransport.SCRCPY -> onScrcpyMouseMove(0, 0, wheel)
            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Mouse zoom wheel=$wheel")
        }
    }

    val sensorController = remember(context) {
        AirMouseSensorController(
            context = context,
            onPointerDelta = { dx, dy ->
                when (latestTransport) {
                    ControlTransport.BLUETOOTH_HID -> latestOnHidMove(dx, dy, 0)
                    ControlTransport.SCRCPY -> latestOnScrcpyMove(dx, dy, 0)
                    ControlTransport.REMOTE_DESKTOP -> latestOnDispatchRdInput(latestActiveRdMode, "Mouse ($dx,$dy)")
                }
            },
            onDoublePinchClick = {
                when (latestTransport) {
                    ControlTransport.BLUETOOTH_HID -> latestOnHidClick(BluetoothHidController.MOUSE_LEFT)
                    ControlTransport.SCRCPY -> latestOnScrcpyClick(BluetoothHidController.MOUSE_LEFT)
                    ControlTransport.REMOTE_DESKTOP -> latestOnDispatchRdInput(latestActiveRdMode, "Mouse left click")
                }
            },
            onLeftButtonHoldChanged = { held ->
                when (latestTransport) {
                    ControlTransport.BLUETOOTH_HID -> latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, held)
                    ControlTransport.SCRCPY -> latestOnSetScrcpyBtn(BluetoothHidController.MOUSE_LEFT, held)
                    ControlTransport.REMOTE_DESKTOP -> latestOnDispatchRdInput(latestActiveRdMode, "Mouse left ${if (held) "down" else "up"}")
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
                            when (latestTransport) {
                                ControlTransport.BLUETOOTH_HID -> {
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
                                }
                                ControlTransport.SCRCPY -> {
                                    if (isDown) {
                                        volumeLeftHoldJob?.cancel()
                                        volumeLeftHoldActive = false
                                        volumeLeftHoldJob = controlScope.launch {
                                            delay(LEFT_CLICK_HOLD_DELAY_MS)
                                            volumeLeftHoldActive = true
                                            airMouseLeftHeld = true
                                            latestOnSetScrcpyBtn(BluetoothHidController.MOUSE_LEFT, true)
                                        }
                                    } else {
                                        volumeLeftHoldJob?.cancel()
                                        volumeLeftHoldJob = null
                                        if (volumeLeftHoldActive) {
                                            volumeLeftHoldActive = false
                                            airMouseLeftHeld = false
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
                            volumeRightPressed = isDown
                            if (isDown) {
                                when (latestTransport) {
                                    ControlTransport.BLUETOOTH_HID -> latestOnHidClick(BluetoothHidController.MOUSE_RIGHT)
                                    ControlTransport.SCRCPY -> latestOnScrcpyClick(BluetoothHidController.MOUSE_RIGHT)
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
            volumeLeftHoldJob?.cancel()
            volumeLeftHoldJob = null
            if (volumeLeftHoldActive || airMouseLeftHeld) {
                volumeLeftHoldActive = false
                airMouseLeftHeld = false
                if (latestTransport == ControlTransport.BLUETOOTH_HID) {
                    latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, false)
                } else if (latestTransport == ControlTransport.SCRCPY) {
                    latestOnSetScrcpyBtn(BluetoothHidController.MOUSE_LEFT, false)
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
            ControlTransport.REMOTE_DESKTOP -> {
                onDispatchRemoteDesktopInput(activeRdMode, "Key usage=${hidUsage.toInt() and 0xFF} mod=${activeModifiers.toInt() and 0xFF}")
                ctrlHeld = false
                altHeld = false
                shiftHeld = false
                metaHeld = false
            }
            ControlTransport.SCRCPY -> {
                if (adbKeyCode != null) onAdbKey(adbKeyCode)
            }
        }
    }

    val effectiveHidGamepadReport: (Int, Int, Int, Int, Int, Int, Int, Int) -> Unit = { buttonsMask, hat, lx, ly, rx, ry, lt, rt ->
        if (transport == ControlTransport.REMOTE_DESKTOP) {
            if (moonPad) {
                dock?.moonlightSessionClient?.sendPad(
                    com.example.core.hid.PadFrame(
                        buttons = buttonsMask,
                        hat = hat,
                        lx = ((lx.coerceIn(-127, 127) / 127f) * 32767f).toInt().coerceIn(-32767, 32767),
                        ly = ((ly.coerceIn(-127, 127) / 127f) * 32767f).toInt().coerceIn(-32767, 32767),
                        rx = ((rx.coerceIn(-127, 127) / 127f) * 32767f).toInt().coerceIn(-32767, 32767),
                        ry = ((ry.coerceIn(-127, 127) / 127f) * 32767f).toInt().coerceIn(-32767, 32767),
                        lt = ((lt.coerceIn(0, 255) / 255f) * 65535f).toInt().coerceIn(0, 65535),
                        rt = ((rt.coerceIn(0, 255) / 255f) * 65535f).toInt().coerceIn(0, 65535)
                    )
                )
            }
        } else {
            onHidGamepadReport(buttonsMask, hat, lx, ly, rx, ry, lt, rt)
        }
    }

    DisposableEffect(transport, activeRdMode, activePane) {
        val wasGamepad = activePane == ControlPane.GAMEPAD
        onDispose {
            if (wasGamepad) {
                if (moonPad) dock?.moonlightSessionClient?.sendPad(com.example.core.hid.PadFrame())
                if (bluetooth) dock?.bluetoothHidController?.resetGamepad()
            }
        }
    }

    val gamepadState = rememberVirtualGamepadState(
        isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID || transport == ControlTransport.REMOTE_DESKTOP,
        digitalTriggerButtonsEnabled = settings.gamepadDigitalTriggerButtonsEnabled,
        onSendHidGamepad = effectiveHidGamepadReport,
        onSendHidGamepad16 = if (transport == ControlTransport.REMOTE_DESKTOP) null else onHidGamepadReport16,
        onResetHidGamepad = {
            if (transport == ControlTransport.REMOTE_DESKTOP) {
                if (moonPad) dock?.moonlightSessionClient?.sendPad(com.example.core.hid.PadFrame())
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
        val nextStyle = styles[(settings.gamepadStyle.ordinal + 1) % styles.size]
        onSetGamepadStyle(nextStyle)
        val mappedSpoof = when (nextStyle) {
            GamepadStyle.XBOX -> MoonlightControllerSpoof.XBOX_360
            GamepadStyle.DUALSENSE -> MoonlightControllerSpoof.PS5_DUALSENSE
            GamepadStyle.NINTENDO -> MoonlightControllerSpoof.SWITCH_PRO
        }
        onUpdateMoonlightVPlusConfig { it.copy(controllerSpoof = mappedSpoof) }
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
        ControlTransport.REMOTE_DESKTOP -> if (activeRdMode == RemoteMode.MOONLIGHT) {
            moonlightSessionState.hostInfo?.hostName?.ifBlank { sunshineHost }
                ?: sunshineHost.ifBlank { activeRdMode.title }
        } else {
            activeRdMode.title
        }
        ControlTransport.BLUETOOTH_HID -> activeBtProfile?.displayName ?: hidState.connectedHostName
        ControlTransport.SCRCPY -> activeAdbProfile?.displayName ?: connectedEndpoint
    }

    ControlScreenDialogs(
        pendingHidProfileSwitch = pendingHidProfileSwitch,
        onDismissHidProfileSwitch = { pendingHidProfileSwitch = null },
        onConfirmHidProfileSwitch = { targetProfile ->
            pendingHidProfileSwitch = null
            onSetGamepadHidProfile(targetProfile)
        },
        showGamepadCustomize = showGamepadCustomize,
        onDismissGamepadCustomize = { showGamepadCustomize = false },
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
        onPromptHidProfileSwitch = { nextProfile -> pendingHidProfileSwitch = nextProfile },
        onSetGamepadButtonBoxCount = onSetGamepadButtonBoxCount,
        onSetGamepadShowReadouts = onSetGamepadShowReadouts,
        onAddGamepadMacro = onAddGamepadMacro,
        onRenameGamepadMacro = onRenameGamepadMacro,
        onToggleGamepadMacroTurbo = onToggleGamepadMacroTurbo,
        onDeleteGamepadMacro = onDeleteGamepadMacro,
        onApplyGamepadGenrePreset = onApplyGamepadGenrePreset,
        onEnterEditLayoutMode = {
            activePane = ControlPane.GAMEPAD
            editGamepadLayoutMode = true
        },
        onResetGamepadCustomization = onResetGamepadCustomization,
        showMediaMacrosDialog = showMediaMacrosDialog,
        onDismissMediaMacrosDialog = { showMediaMacrosDialog = false },
        onAddMediaMacro = onAddMediaMacro,
        onUpdateMediaMacro = onUpdateMediaMacro,
        onDeleteMediaMacro = onDeleteMediaMacro,
        onResetMediaMacros = onResetMediaMacros,
        showMediaQuickKeyboard = showMediaQuickKeyboard,
        onDismissMediaQuickKeyboard = { showMediaQuickKeyboard = false },
        transport = transport,
        activeRdMode = activeRdMode,
        onHidText = onHidText,
        onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
        onAdbText = onAdbText,
        onSendKeyWithStickyMods = ::sendKeyWithStickyMods
    )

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
                gyroEnabled = analog && settings.gamepadGyroEnabled,
                gyroSensitivity = settings.gamepadGyroSensitivity,
                gyroTarget = if (bluetooth && settings.gamepadHidProfile == HidControllerProfile.ADVANCED_GAMEPAD) settings.gamepadGyroTarget else GamepadGyroTarget.RIGHT_STICK,
                analogTriggersEnabled = settings.gamepadAnalogTriggersEnabled &&
                    analog &&
                    settings.gamepadStyle != GamepadStyle.NINTENDO &&
                    !(transport == ControlTransport.REMOTE_DESKTOP && moonlightVPlusConfig.controllerSpoof == MoonlightControllerSpoof.SWITCH_PRO),
                freeSticksEnabled = settings.gamepadFreeSticksEnabled,
                abxyHoldLockEnabled = settings.gamepadAbxyHoldLockEnabled,
                stickClickL3R3Enabled = settings.gamepadStickClickL3R3Enabled,
                showReadouts = settings.gamepadShowReadouts,
                controlOffsets = settings.gamepadControlOffsets,
                editLayoutMode = editGamepadLayoutMode,
                onEditLayoutModeChange = { editGamepadLayoutMode = it },
                onControlOffsetsChange = onSetGamepadControlOffsets,
                hidProfile = if (bluetooth) settings.gamepadHidProfile else HidControllerProfile.WINDOWS_DINPUT,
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
                isBluetoothHid = useRelativeMouse,
                leftHeld = airMouseLeftHeld,
                naturalScroll = settings.naturalScroll,
                amoledBlack = amoledBlack,
                onRecenter = {
                    sensorController.recenter()
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
                onHidMove = effectiveMouseMove,
                onAdbSwipe = onAdbSwipe,
                onExitFullScreen = {
                    enteredFullScreenByRotation = false
                    fullScreenLandscapeLocked = false
                    onFullScreenChanged(false, false)
                }
            )
        } else {
            FullScreenMousePad(
                isBluetoothHid = useRelativeMouse,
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
                onHidMove = effectiveMouseMove,
                onHidClick = effectiveMouseClick,
                onSetHidButton = effectiveSetMouseButton,
                onPinchZoom = effectiveZoomWheel,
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
        ControlTransport.REMOTE_DESKTOP -> when (activeRdMode) {
            RemoteMode.VNC -> vncSessionState.isConnected && vncSessionState.inputReady
            RemoteMode.MOONLIGHT -> moonlightSessionState.enetConnected
            else -> true
        }
        ControlTransport.BLUETOOTH_HID -> hidState.connectedHostName != null
        ControlTransport.SCRCPY -> adbState == AdbConnectionState.CONNECTED
    }
    val statusDotColor = when {
        transport == ControlTransport.REMOTE_DESKTOP && activeRdMode == RemoteMode.VNC && vncSessionState.inputReady -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.REMOTE_DESKTOP && activeRdMode == RemoteMode.VNC && vncSessionState.isConnected -> MaterialTheme.colorScheme.tertiary
        transport == ControlTransport.REMOTE_DESKTOP && activeRdMode == RemoteMode.MOONLIGHT && moonlightSessionState.enetConnected -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.REMOTE_DESKTOP && activeRdMode == RemoteMode.MOONLIGHT && moonlightSessionState.hostInfo?.isPaired == true -> MaterialTheme.colorScheme.primary
        transport == ControlTransport.REMOTE_DESKTOP -> MaterialTheme.colorScheme.tertiary
        transport == ControlTransport.BLUETOOTH_HID && hidState.connectedHostName != null -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.SCRCPY && adbState == AdbConnectionState.CONNECTED -> MaterialTheme.colorScheme.primary
        transport == ControlTransport.BLUETOOTH_HID && hidState.isRegistered -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outline
    }
    val compactConnectionTitle = when (transport) {
        ControlTransport.REMOTE_DESKTOP -> when (activeRdMode) {
            RemoteMode.VNC -> {
                val target = vncSessionState.endpoint.ifBlank { "VNC" }
                "$target · RFB"
            }
            RemoteMode.MOONLIGHT -> {
                val target = moonlightSessionState.hostInfo?.hostName?.ifBlank { sunshineHost }
                    ?: sunshineHost.ifBlank { "Moonlight" }
                "$target · ${moonlightVPlusConfig.controllerSpoof.shortLabel}"
            }
            else -> "${activeRdMode.title} · RD"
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
                    .background(Color.Transparent)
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
                                        transport == ControlTransport.REMOTE_DESKTOP && activeRdMode == RemoteMode.VNC && vncSessionState.inputReady ->
                                            "RFB INPUT ON"
                                        transport == ControlTransport.REMOTE_DESKTOP && activeRdMode == RemoteMode.VNC ->
                                            "VNC STANDBY"
                                        transport == ControlTransport.REMOTE_DESKTOP && activeRdMode == RemoteMode.MOONLIGHT && moonlightSessionState.enetConnected ->
                                            stringResource(R.string.control_gs_live)
                                        transport == ControlTransport.REMOTE_DESKTOP ->
                                            stringResource(R.string.control_gs_ready)
                                        transport == ControlTransport.BLUETOOTH_HID && hidState.connectedHostName != null -> "HID LIVE"
                                        transport == ControlTransport.BLUETOOTH_HID && hidState.isRegistered -> "HID READY"
                                        transport == ControlTransport.SCRCPY && adbState == AdbConnectionState.CONNECTED -> "SCP / ADB LIVE"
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

                    // Context-aware Control Terminal trigger immediately left of BT/ADB/GS transport pill
                    CompactTerminalIconPill(
                        onClick = { showTerminalOverlay = true },
                        contentDescription = "Open Control Terminal",
                        testTag = "control_header_terminal_btn",
                        accentColor = MaterialTheme.colorScheme.secondary
                    )

                    // Standard-size 4-way BT / ADB / SCP / RD cycle tile (matches Link tab)
                    val isBtTransport = transport == ControlTransport.BLUETOOTH_HID
                    val isGsTransport = transport == ControlTransport.REMOTE_DESKTOP
                    val isScpTransport = transport == ControlTransport.SCRCPY
                    com.example.ui.components.StandardTransportCycleTile(
                        label = transport.shortCode,
                        icon = when {
                            isGsTransport -> Icons.Filled.SportsEsports
                            isBtTransport -> Icons.Filled.Bluetooth
                            isScpTransport -> Icons.Filled.Touchpad
                            else -> Icons.Filled.Wifi
                        },
                        contentDescription = stringResource(R.string.control_toggle_transport_cd),
                        containerColor = when {
                            isGsTransport -> MaterialTheme.colorScheme.tertiaryContainer
                            isBtTransport -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.primaryContainer
                        },
                        contentColor = when {
                            isGsTransport -> MaterialTheme.colorScheme.onTertiaryContainer
                            isBtTransport -> MaterialTheme.colorScheme.onSecondaryContainer
                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        borderColor = when {
                            isGsTransport -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
                            isBtTransport -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                            isScpTransport -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                        },
                        onClick = {
                            val entries = availableTransports
                            transport = entries[(entries.indexOf(transport) + 1) % entries.size]
                        },
                        testTag = "control_transport_toggle"
                    )
                }

                ControlConnectionDrawer(
                    visible = connectionExpanded,
                    transport = transport,
                    availableTransports = availableTransports,
                    onSelectTransport = { transport = it },
                    onCollapseDrawer = { connectionExpanded = false },
                    availableRdModes = availableRdModes,
                    activeRdMode = activeRdMode,
                    onSelectRdModeId = { selectedRdModeId = it },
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
                    onConnectHost = onConnectHost,
                    onConnectScrcpyControl = onConnectScrcpyControl,
                    onScrcpyExpandNotifs = onScrcpyExpandNotifs,
                    onScrcpyRotate = onScrcpyRotate,
                    onScrcpyBackOrWake = onScrcpyBackOrWake
                )

                val corePanes = panes.filterNot { it == ControlPane.PASSTHROUGH }
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val passthroughButtonWidth = ((maxWidth - 24.dp) / 5f).coerceAtLeast(62.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        corePanes.forEachIndexed { index, pane ->
                            val selected = activePane == pane
                            if (index > 0) {
                                Spacer(Modifier.width(6.dp))
                            }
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

                        AnimatedVisibility(
                            visible = canShare,
                            enter = DockMotion.chipEnter,
                            exit = DockMotion.chipExit
                        ) {
                            val selected = activePane == ControlPane.PASSTHROUGH
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Spacer(Modifier.width(6.dp))
                                Surface(
                                    onClick = {
                                        activePane = ControlPane.PASSTHROUGH
                                        connectionExpanded = false
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .width(passthroughButtonWidth)
                                        .heightIn(min = 48.dp)
                                        .testTag("control_pane_${ControlPane.PASSTHROUGH.name.lowercase()}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(
                                            imageVector = ControlPane.PASSTHROUGH.icon,
                                            contentDescription = null,
                                            tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = stringResource(ControlPane.PASSTHROUGH.labelRes),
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
                        ControlTrackpadPane(
                            airMouseMode = airMouseMode,
                            onToggleAirMouseMode = { airMouseMode = !airMouseMode },
                            airMouseSensitivity = airMouseSensitivity,
                            onAirMouseSensitivityChange = { value ->
                                airMouseSensitivity = value
                                onSetAirMouseSensitivity(value)
                            },
                            trackpadSensitivity = trackpadSensitivity,
                            onTrackpadSensitivityChange = { value ->
                                trackpadSensitivity = value
                                onSetTrackpadSensitivity(value)
                            },
                            speedPanelExpanded = speedPanelExpanded,
                            onToggleSpeedPanel = { speedPanelExpanded = !speedPanelExpanded },
                            showPhysicalButtons = showPhysicalButtons,
                            onTogglePhysicalButtons = {
                                val next = !showPhysicalButtons
                                showPhysicalButtons = next
                                onSetShowTrackpadButtons(next)
                            },
                            onEnterFullScreen = {
                                enteredFullScreenByRotation = false
                                fullScreenLandscapeLocked = false
                                onFullScreenChanged(true, false)
                            },
                            settings = settings,
                            onSetNaturalScroll = onSetNaturalScroll,
                            onRecenterAirMouse = {
                                sensorController.recenter()
                                recenteredFeedbackNonce += 1
                            },
                            dragLocked = dragLocked,
                            onUnlockDrag = { dragLocked = false },
                            longPressHeld = longPressHeld,
                            onLongPressHeldChange = { longPressHeld = it },
                            touchpadLeftHeld = touchpadLeftHeld,
                            onTouchpadLeftHeldChange = { touchpadLeftHeld = it },
                            airMouseLeftHeld = airMouseLeftHeld,
                            onAirMouseLeftHeldChange = { airMouseLeftHeld = it },
                            volumeLeftPressed = volumeLeftPressed,
                            volumeRightPressed = volumeRightPressed,
                            showRecenteredBadge = showRecenteredBadge,
                            useRelativeMouse = useRelativeMouse,
                            transport = transport,
                            activeRdMode = activeRdMode,
                            onHidMove = onHidMouseMove,
                            onScrcpyMove = onScrcpyMouseMove,
                            onDispatchRdInput = onDispatchRemoteDesktopInput,
                            effectiveMouseMove = effectiveMouseMove,
                            effectiveMouseClick = effectiveMouseClick,
                            effectiveSetMouseButton = effectiveSetMouseButton,
                            effectiveZoomWheel = effectiveZoomWheel,
                            onAdbTap = onAdbTap,
                            onAdbSwipe = onAdbSwipe,
                            onAdbKey = onAdbKey
                        )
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
                                gyroEnabled = analog && settings.gamepadGyroEnabled,
                                gyroSensitivity = settings.gamepadGyroSensitivity,
                                gyroTarget = if (bluetooth && settings.gamepadHidProfile == HidControllerProfile.ADVANCED_GAMEPAD) settings.gamepadGyroTarget else GamepadGyroTarget.RIGHT_STICK,
                                analogTriggersEnabled = settings.gamepadAnalogTriggersEnabled &&
                                    analog &&
                                    settings.gamepadStyle != GamepadStyle.NINTENDO &&
                                    !(transport == ControlTransport.REMOTE_DESKTOP && moonlightVPlusConfig.controllerSpoof == MoonlightControllerSpoof.SWITCH_PRO),
                                freeSticksEnabled = settings.gamepadFreeSticksEnabled,
                                abxyHoldLockEnabled = settings.gamepadAbxyHoldLockEnabled,
                                stickClickL3R3Enabled = settings.gamepadStickClickL3R3Enabled,
                                showReadouts = settings.gamepadShowReadouts,
                                controlOffsets = settings.gamepadControlOffsets,
                                editLayoutMode = editGamepadLayoutMode,
                                onEditLayoutModeChange = { editGamepadLayoutMode = it },
                                onControlOffsetsChange = onSetGamepadControlOffsets,
                                hidProfile = if (bluetooth) settings.gamepadHidProfile else HidControllerProfile.WINDOWS_DINPUT,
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
                                    } else if (transport == ControlTransport.SCRCPY) {
                                        onScrcpyMouseMove(dx, dy, 0)
                                    }
                                },
                                onTouchpadClick = {
                                    if (transport == ControlTransport.BLUETOOTH_HID) {
                                        onHidMouseClick(BluetoothHidController.MOUSE_LEFT)
                                    } else if (transport == ControlTransport.SCRCPY) {
                                        onScrcpyMouseClick(BluetoothHidController.MOUSE_LEFT)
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
                                when (transport) {
                                    ControlTransport.BLUETOOTH_HID -> onHidText(payload)
                                    ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Text: $payload")
                                    ControlTransport.SCRCPY -> onAdbText(payload)
                                }
                            },
                            onSendKey = { hidUsage, hidMods, adbKey ->
                                when (transport) {
                                    ControlTransport.BLUETOOTH_HID -> if (hidUsage != null) onHidKeyTap(hidUsage, hidMods)
                                    ControlTransport.REMOTE_DESKTOP -> if (hidUsage != null) {
                                        onDispatchRemoteDesktopInput(activeRdMode, "Key usage=${hidUsage.toInt() and 0xFF} mod=${hidMods.toInt() and 0xFF}")
                                    } else if (adbKey != null) {
                                        onDispatchRemoteDesktopInput(activeRdMode, "Key adb=$adbKey")
                                    }
                                    ControlTransport.SCRCPY -> if (adbKey != null) onAdbKey(adbKey)
                                }
                            }
                        )
                    }

                    ControlPane.MEDIA -> {
                        ControlMediaPane(
                            transport = transport,
                            activeRdMode = activeRdMode,
                            settings = settings,
                            onHidConsumerKey = onHidConsumerKey,
                            onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
                            onAdbKey = onAdbKey,
                            onSendKeyWithStickyMods = ::sendKeyWithStickyMods,
                            onExecuteMediaMacro = onExecuteMediaMacro,
                            onShowMediaMacrosDialog = { showMediaMacrosDialog = true },
                            onShowMediaQuickKeyboard = { showMediaQuickKeyboard = true }
                        )
                    }

                    ControlPane.PASSTHROUGH -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.share_input_header, transport.label),
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (padDevices.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.share_input_empty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selectedTarget == null) {
                                Text(
                                    text = stringResource(
                                        if (bluetooth || moonPad) R.string.share_input_connect_target
                                        else R.string.share_input_start_uhid
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                padDevices.forEach { (id, name) ->
                                    OutlinedButton(
                                        enabled = selectedTarget != null,
                                        onClick = { source = if (source == id) null else id },
                                        modifier = Modifier.testTag("share_pad_$id")
                                    ) {
                                        Text(
                                            text = if (source == id) {
                                                stringResource(R.string.share_input_stop_device, name)
                                            } else {
                                                stringResource(R.string.share_input_start_device, name, id)
                                            },
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                            if (!bluetooth && !moonPad) {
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
                onClose = { showTerminalOverlay = false }
            )
        }
    }
}

