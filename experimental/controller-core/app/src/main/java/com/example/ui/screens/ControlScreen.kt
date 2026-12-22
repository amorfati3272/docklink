package com.example.ui.screens

import android.view.InputDevice
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import com.example.ui.components.DockMotion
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
import com.example.ui.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.example.ui.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import com.example.ui.icons.automirrored.filled.VolumeDown
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.automirrored.filled.VolumeUp
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.BluetoothConnected
import com.example.ui.icons.filled.BluetoothSearching
import com.example.ui.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.ContentPaste
import com.example.ui.icons.filled.DarkMode
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Home
import com.example.ui.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.SkipPrevious
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.SwapVert
import com.example.ui.icons.filled.Touchpad
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.Usb
import com.example.ui.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.core.model.RemoteMode
import com.example.core.model.SavedDeviceProfile
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.ui.icons.filled.DesktopWindows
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
import com.example.ui.components.DockTerminalOverlay
import com.example.ui.components.FullScreenVirtualController
import com.example.ui.components.GamepadCustomizeDialog
import com.example.ui.components.MediaMacrosCustomizeDialog
import com.example.ui.components.RemoteKeyboardDeck
import com.example.ui.components.SettingOptionChipStrip
import com.example.ui.components.SettingToggleChip
import com.example.ui.components.VirtualControllerPanel
import com.example.ui.components.rememberVirtualGamepadState
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ControlTransport(val label: String, val shortCode: String) {
    BLUETOOTH_HID("Bluetooth HID", "BT"),
    WIRELESS_ADB("Wireless ADB", "ADB"),
    SCRCPY("scrcpy Control", "SCP"),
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
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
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
                ControlTransport.WIRELESS_ADB
            } else {
                when (settings.controlDeckTransportScope) {
                    ControlDeckTransportScope.ALL -> ControlTransport.BLUETOOTH_HID
                    ControlDeckTransportScope.ADB_CONTROL -> ControlTransport.WIRELESS_ADB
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
                ControlDeckTransportScope.ADB_CONTROL -> transport = ControlTransport.WIRELESS_ADB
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
    val generic = settings.gamepadHidProfile in listOf(HidControllerProfile.WINDOWS_DINPUT,
        HidControllerProfile.ANDROID_GAMEPAD, HidControllerProfile.ADVANCED_GAMEPAD)
    val analog = moonPad || (bluetooth && generic)
    val canShare = !vnc && (!bluetooth || generic)
    val panes = ControlPane.entries.filter { pane ->
        when (pane) {
            ControlPane.PASSTHROUGH -> canShare
            ControlPane.GAMEPAD -> !vnc
            ControlPane.TRACKPAD -> !moonPad && transport != ControlTransport.WIRELESS_ADB && !(bluetooth && hidState.padOnly)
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
            transport = ControlTransport.WIRELESS_ADB
            activePane = ControlPane.PASSTHROUGH
            onConsumedInitialPane()
        }
    }

    LaunchedEffect(initialControlMode) {
        if (!initialControlMode.isNullOrBlank()) {
            when (initialControlMode) {
                "mouse" -> activePane = if (transport == ControlTransport.WIRELESS_ADB) ControlPane.GAMEPAD else ControlPane.TRACKPAD
                "trackpad" -> {
                    activePane = if (transport == ControlTransport.WIRELESS_ADB) ControlPane.GAMEPAD else ControlPane.TRACKPAD
                    airMouseMode = false
                }
                "air_mouse" -> {
                    if (transport != ControlTransport.WIRELESS_ADB) {
                        activePane = ControlPane.TRACKPAD
                        airMouseMode = true
                    } else {
                        activePane = ControlPane.GAMEPAD
                    }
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
                onUpdateDsuGamepadState(p.buttons,p.hat,p.lx,p.ly,p.rx,p.ry,p.lt,p.rt)
                when {
                    bluetooth -> dock.bluetoothHidController.state.value.connectedHostAddress == selectedTarget &&
                        p.emit(dock.bluetoothHidController::sendGamepadReport)
                    moonPad -> dock.moonlightSessionClient.sendPad(p)
                    else -> p.emit(dock.scrcpyClient::forwardHardwareGamepadReport)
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

    val useRelativeMouse = transport != ControlTransport.WIRELESS_ADB

    val effectiveMouseMove: (Int, Int, Int) -> Unit = { dx, dy, wheel ->
        when (transport) {
            ControlTransport.BLUETOOTH_HID -> onHidMouseMove(dx, dy, wheel)
            ControlTransport.SCRCPY -> onScrcpyMouseMove(dx, dy, wheel)
            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Mouse ($dx,$dy) wheel=$wheel")
            ControlTransport.WIRELESS_ADB -> Unit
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
            ControlTransport.WIRELESS_ADB -> Unit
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
            ControlTransport.WIRELESS_ADB -> Unit
        }
    }
    val effectiveZoomWheel: (Int) -> Unit = { wheel ->
        when (transport) {
            ControlTransport.BLUETOOTH_HID -> onHidZoomWheel(wheel)
            ControlTransport.SCRCPY -> onScrcpyMouseMove(0, 0, wheel)
            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Mouse zoom wheel=$wheel")
            ControlTransport.WIRELESS_ADB -> Unit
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
                    ControlTransport.WIRELESS_ADB -> Unit
                }
            },
            onDoublePinchClick = {
                when (latestTransport) {
                    ControlTransport.BLUETOOTH_HID -> latestOnHidClick(BluetoothHidController.MOUSE_LEFT)
                    ControlTransport.SCRCPY -> latestOnScrcpyClick(BluetoothHidController.MOUSE_LEFT)
                    ControlTransport.REMOTE_DESKTOP -> latestOnDispatchRdInput(latestActiveRdMode, "Mouse left click")
                    ControlTransport.WIRELESS_ADB -> latestOnAdbTap(0.5f, 0.5f)
                }
            },
            onLeftButtonHoldChanged = { held ->
                when (latestTransport) {
                    ControlTransport.BLUETOOTH_HID -> latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, held)
                    ControlTransport.SCRCPY -> latestOnSetScrcpyBtn(BluetoothHidController.MOUSE_LEFT, held)
                    ControlTransport.REMOTE_DESKTOP -> latestOnDispatchRdInput(latestActiveRdMode, "Mouse left ${if (held) "down" else "up"}")
                    ControlTransport.WIRELESS_ADB -> Unit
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
                                ControlTransport.WIRELESS_ADB -> if (isDown) {
                                    latestOnAdbTap(0.5f, 0.5f)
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
                                    ControlTransport.WIRELESS_ADB -> latestOnAdbKey(4)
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
            ControlTransport.WIRELESS_ADB, ControlTransport.SCRCPY -> {
                if (adbKeyCode != null) onAdbKey(adbKeyCode)
            }
        }
    }

    val effectiveHidGamepadReport: (Int, Int, Int, Int, Int, Int, Int, Int) -> Unit = { buttonsMask, hat, lx, ly, rx, ry, lt, rt ->
        if (transport == ControlTransport.REMOTE_DESKTOP) {
                if (moonPad) dock?.moonlightSessionClient?.sendPad(
                    com.example.core.hid.PadFrame(buttonsMask,hat,lx,ly,rx,ry,lt,rt))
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
        ControlTransport.WIRELESS_ADB, ControlTransport.SCRCPY -> activeAdbProfile?.displayName ?: connectedEndpoint
    }

    pendingHidProfileSwitch?.let { targetProfile ->
        AlertDialog(
            onDismissRequest = { pendingHidProfileSwitch = null },
            title = { Text("Switch Bluetooth HID Profile?") },
            text = {
                Text(
                    "Switching to ${targetProfile.title} while connected to " +
                        "${hidState.connectedHostName ?: "your host"} will briefly disconnect " +
                        "and re-register the Bluetooth HID service."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingHidProfileSwitch = null
                        onSetGamepadHidProfile(targetProfile)
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Switch Profile")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingHidProfileSwitch = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showGamepadCustomize && !vnc) {
        GamepadCustomizeDialog(
            bluetoothOptions = bluetooth, analogOptions = analog && (!moonPad || moonlightVPlusConfig.controllerSpoof.analogTriggers),
            controller = dock?.bluetoothHidController, controllerState = hidState,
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
            onSaveHidProfile = { nextProfile ->
                if (hidState.connectedHostName != null && nextProfile != settings.gamepadHidProfile) {
                    pendingHidProfileSwitch = nextProfile
                } else {
                    onSetGamepadHidProfile(nextProfile)
                }
            },
            onSaveButtonBoxCount = onSetGamepadButtonBoxCount,
            onSaveShowReadouts = onSetGamepadShowReadouts,
            onAddMacro = onAddGamepadMacro,
            onRenameMacro = onRenameGamepadMacro,
            onToggleMacroTurbo = onToggleGamepadMacroTurbo,
            onDeleteMacro = onDeleteGamepadMacro,
            onApplyGenrePreset = onApplyGamepadGenrePreset,
            onEnterEditLayoutMode = {
                activePane = ControlPane.GAMEPAD
                // Enter drag edit mode directly on active controller stage
                editGamepadLayoutMode = true
            },
            onResetAll = onResetGamepadCustomization,
            onDismiss = { showGamepadCustomize = false }
        )
    }

    if (showMediaMacrosDialog) {
        MediaMacrosCustomizeDialog(
            macros = settings.mediaMacros,
            isBluetoothHid = transport != ControlTransport.WIRELESS_ADB,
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
                                    when (transport) {
                                        ControlTransport.BLUETOOTH_HID -> onHidText(clip)
                                        ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Text: $clip")
                                        ControlTransport.WIRELESS_ADB, ControlTransport.SCRCPY -> onAdbText(clip)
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
                            when (transport) {
                                ControlTransport.BLUETOOTH_HID -> onHidText(quickText)
                                ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Text: $quickText")
                                ControlTransport.WIRELESS_ADB, ControlTransport.SCRCPY -> onAdbText(quickText)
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
        ControlTransport.WIRELESS_ADB, ControlTransport.SCRCPY -> adbState == AdbConnectionState.CONNECTED
    }
    val statusDotColor = when {
        transport == ControlTransport.REMOTE_DESKTOP && activeRdMode == RemoteMode.VNC && vncSessionState.inputReady -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.REMOTE_DESKTOP && activeRdMode == RemoteMode.VNC && vncSessionState.isConnected -> MaterialTheme.colorScheme.tertiary
        transport == ControlTransport.REMOTE_DESKTOP && activeRdMode == RemoteMode.MOONLIGHT && moonlightSessionState.enetConnected -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.REMOTE_DESKTOP && activeRdMode == RemoteMode.MOONLIGHT && moonlightSessionState.hostInfo?.isPaired == true -> MaterialTheme.colorScheme.primary
        transport == ControlTransport.REMOTE_DESKTOP -> MaterialTheme.colorScheme.tertiary
        transport == ControlTransport.BLUETOOTH_HID && hidState.connectedHostName != null -> MaterialTheme.colorScheme.secondary
        (transport == ControlTransport.WIRELESS_ADB || transport == ControlTransport.SCRCPY) && adbState == AdbConnectionState.CONNECTED -> MaterialTheme.colorScheme.primary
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
            "scrcpy · Connect ADB first"
        }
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
                                        transport == ControlTransport.SCRCPY && adbState == AdbConnectionState.CONNECTED -> "SCP READY"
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

                // Expandable Connection & Input Transport Panel
                AnimatedVisibility(
                    visible = connectionExpanded,
                    enter = DockMotion.panelEnter,
                    exit = DockMotion.panelExit
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Direct 4-way Input Transport Selector Chips (BT / ADB / SCP / RD)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableTransports.forEach { option ->
                                FilterChip(
                                    selected = transport == option,
                                    onClick = { transport = option },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = when (option) {
                                                ControlTransport.REMOTE_DESKTOP -> Icons.Filled.DesktopWindows
                                                ControlTransport.BLUETOOTH_HID -> Icons.Filled.Bluetooth
                                                ControlTransport.SCRCPY -> Icons.Filled.Touchpad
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
                            ControlTransport.REMOTE_DESKTOP -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = false,
                                        onClick = onOpenRemoteDesktopTab,
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.DesktopWindows,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "Setup",
                                                style = MonoTextStyle,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        modifier = Modifier.testTag("control_rd_open_remote_tab_btn")
                                    )
                                    availableRdModes.forEach { rdMode ->
                                        FilterChip(
                                            selected = activeRdMode == rdMode,
                                            onClick = { selectedRdModeId = rdMode.id },
                                            label = {
                                                Text(
                                                    text = rdMode.title,
                                                    style = MonoTextStyle,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            },
                                            modifier = Modifier.testTag("control_rd_solution_${rdMode.id}")
                                        )
                                    }
                                    if (activeRdMode == RemoteMode.MOONLIGHT) {
                                        FilterChip(
                                            selected = moonlightVPlusConfig.controllerSpoof != MoonlightControllerSpoof.AUTO,
                                            onClick = cycleGamepadStyle,
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Filled.SwapHoriz,
                                                    contentDescription = stringResource(R.string.gamepad_switch_style_cd),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = "${settings.gamepadStyle.label} → ${moonlightVPlusConfig.controllerSpoof.shortLabel}",
                                                    style = MonoTextStyle,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            },
                                            modifier = Modifier.testTag("control_gs_spoof_cycle_layout")
                                        )
                                        FilterChip(
                                            selected = moonlightVPlusConfig.controllerSpoof == MoonlightControllerSpoof.AUTO,
                                            onClick = {
                                                onUpdateMoonlightVPlusConfig {
                                                    it.copy(
                                                        controllerSpoof = if (it.controllerSpoof == MoonlightControllerSpoof.AUTO) {
                                                            when (settings.gamepadStyle) {
                                                                GamepadStyle.XBOX -> MoonlightControllerSpoof.XBOX_360
                                                                GamepadStyle.DUALSENSE -> MoonlightControllerSpoof.PS5_DUALSENSE
                                                                GamepadStyle.NINTENDO -> MoonlightControllerSpoof.SWITCH_PRO
                                                            }
                                                        } else {
                                                            MoonlightControllerSpoof.AUTO
                                                        }
                                                    )
                                                }
                                            },
                                            label = {
                                                Text(
                                                    text = MoonlightControllerSpoof.AUTO.shortLabel,
                                                    style = MonoTextStyle,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            },
                                            modifier = Modifier.testTag("control_gs_spoof_auto")
                                        )
                                    }
                                    if (activeRdMode == RemoteMode.VNC) {
                                        listOf("Ctrl+Alt+Del", "Alt+Tab", "Esc", "Tab", "Win").forEach { combo ->
                                            FilterChip(
                                                selected = false,
                                                onClick = { onDispatchRemoteDesktopInput(RemoteMode.VNC, "Special $combo") },
                                                label = {
                                                    Text(
                                                        text = combo,
                                                        style = MonoTextStyle,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                },
                                                modifier = Modifier.testTag("control_vnc_special_${combo.lowercase().replace('+', '_')}")
                                            )
                                        }
                                    }
                                }
                                val moonlightActiveHighlight = activeRdMode == RemoteMode.MOONLIGHT &&
                                    moonlightSessionState.enetConnected
                                val dsuBadge = if (dsuServerStatus.isRunning) {
                                    "DSU:${dsuServerStatus.port} ON"
                                } else {
                                    "DSU OFF"
                                }
                                Text(
                                    text = when {
                                        activeRdMode == RemoteMode.VNC && vncSessionState.inputReady ->
                                            "Binary RFB input LIVE • ${vncSessionState.endpoint} (${vncSessionState.rfbVersion})"
                                        activeRdMode == RemoteMode.VNC ->
                                            "Connect VNC in Stream tab (None or VNC Auth password) to enable binary RFB input."
                                        activeRdMode == RemoteMode.MOONLIGHT && moonlightSessionState.enetConnected -> {
                                            val rttPart = if (moonlightSessionState.enetRttMs > 0f) {
                                                " ${moonlightSessionState.enetRttMs.toInt()}ms"
                                            } else ""
                    "ENet connected · ${moonlightSessionState.enetPacketsSent} pkt$rttPart • $dsuBadge"
                                        }
                else -> "ENet · ${moonlightSessionState.enetStatus} • $dsuBadge"
                                    },
                                    style = if ((activeRdMode == RemoteMode.VNC && vncSessionState.inputReady) || moonlightActiveHighlight) {
                                        MonoTextStyle
                                    } else {
                                        MaterialTheme.typography.labelSmall
                                    },
                                    color = if ((activeRdMode == RemoteMode.VNC && vncSessionState.inputReady) || moonlightActiveHighlight) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            ControlTransport.BLUETOOTH_HID -> {
                                val activeHostProfile = remember(
                                    settings.savedDeviceProfiles,
                                    hidState.connectedHostAddress,
                                    hidState.connectedHostName
                                ) {
                                    if (hidState.connectedHostAddress.isNullOrBlank() && hidState.connectedHostName.isNullOrBlank()) null
                                    else DeviceProfileMatcher.findForBluetooth(
                                        profiles = settings.savedDeviceProfiles,
                                        macAddress = hidState.connectedHostAddress.orEmpty(),
                                        btName = hidState.connectedHostName.orEmpty()
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!hidState.isRegistered) {
                                        FilterChip(
                                            selected = true,
                                            onClick = onEnableHid,
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Filled.Bluetooth,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(R.string.control_enable_bt_hid),
                                                    style = MonoTextStyle,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            },
                                            modifier = Modifier.testTag("hid_enable_btn")
                                        )
                                    } else if (hidState.connectedHostName != null) {
                                        FilterChip(
                                            selected = true,
                                            onClick = onDisconnectHost,
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Filled.LinkOff,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(R.string.action_disconnect),
                                                    style = MonoTextStyle,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            },
                                            colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                                                selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer
                                            ),
                                            modifier = Modifier.testTag("hid_disconnect_btn")
                                        )
                                    }
                                    FilterChip(
                                        selected = false,
                                        onClick = onMakeDiscoverable,
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.BluetoothSearching,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(R.string.control_pair_new_host),
                                                style = MonoTextStyle,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        modifier = Modifier.testTag("hid_discoverable_btn")
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = onRefreshHosts,
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Refresh,
                                                contentDescription = "Refresh paired Bluetooth hosts",
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(R.string.action_refresh),
                                                style = MonoTextStyle,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        modifier = Modifier.testTag("hid_refresh_hosts_btn")
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = onOpenBluetoothSettings,
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Tune,
                                                contentDescription = "Open Bluetooth settings",
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "Open BT Settings",
                                                style = MonoTextStyle,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        modifier = Modifier.testTag("hid_open_bt_settings_btn")
                                    )
                                }
                                if (hidState.bondedHosts.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        hidState.bondedHosts.forEach { host ->
                                            val isConnected = hidState.connectedHostAddress == host.address
                                            val matchedProfile = remember(settings.savedDeviceProfiles, host) {
                                                DeviceProfileMatcher.findForBluetooth(
                                                    profiles = settings.savedDeviceProfiles,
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
                                                    if (isConnected) {
                                                        onDisconnectHost()
                                                    } else {
                                                        onConnectHost(host.address)
                                                        connectionExpanded = false
                                                    }
                                                },
                                                leadingIcon = if (isConnected) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Filled.BluetoothConnected,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                    }
                                                } else null,
                                                label = {
                                                    Text(
                                                        text = chipLabel,
                                                        style = MonoTextStyle,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                modifier = Modifier.testTag("hid_host_chip_${host.address}")
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${activeHostProfile?.displayName ?: hidState.connectedHostName ?: stringResource(R.string.control_bt_peripheral)} • ${hidState.statusDetail}",
                                    style = MonoTextStyle,
                                    color = if (hidState.connectedHostName != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            ControlTransport.WIRELESS_ADB -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = adbState == AdbConnectionState.CONNECTED,
                                        onClick = { transport = ControlTransport.BLUETOOTH_HID },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Wifi,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = if (adbState == AdbConnectionState.CONNECTED) {
                                                    stringResource(R.string.control_adb_target_prefix, connectedEndpoint ?: "")
                                                } else {
                                                    stringResource(R.string.control_no_adb_target)
                                                },
                                                style = MonoTextStyle,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        modifier = Modifier.testTag("control_adb_status_chip")
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = { transport = ControlTransport.SCRCPY },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Touchpad,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "Use scrcpy (SCP) for Mouse",
                                                style = MonoTextStyle,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        modifier = Modifier.testTag("control_adb_switch_scrcpy_chip")
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.control_adb_hint_switch_bt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            ControlTransport.SCRCPY -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = adbState == AdbConnectionState.CONNECTED,
                                        onClick = onConnectScrcpyControl,
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Touchpad,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "Connect Control",
                                                style = MonoTextStyle,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        modifier = Modifier.testTag("control_scrcpy_connect_chip")
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = onScrcpyExpandNotifs,
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.KeyboardArrowDown,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "Notif Shade",
                                                style = MonoTextStyle,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        modifier = Modifier.testTag("control_scrcpy_notifs_chip")
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = onScrcpyRotate,
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.ScreenRotation,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "Rotate",
                                                style = MonoTextStyle,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        modifier = Modifier.testTag("control_scrcpy_rotate_chip")
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            onScrcpyBackOrWake(true)
                                            onScrcpyBackOrWake(false)
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.PlayArrow,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = "Back/Wake",
                                                style = MonoTextStyle,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        modifier = Modifier.testTag("control_scrcpy_back_wake_chip")
                                    )
                                }
                                Text(
                                    text = if (adbState == AdbConnectionState.CONNECTED) {
                                        "scrcpy control-only socket (no video) • ${connectedEndpoint ?: ""}"
                                    } else {
                                        "Connect Wireless ADB first to start scrcpy control-only input"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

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
                                        .weight(1.48f)
                                        .heightIn(min = 48.dp)
                                        .testTag("control_mode_toggle_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (airMouseMode) Icons.Filled.Mouse else Icons.Filled.Touchpad,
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
                                        .weight(0.78f)
                                        .heightIn(min = 48.dp)
                                        .testTag("control_speed_toggle_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Tune,
                                            contentDescription = null,
                                            tint = if (speedPanelExpanded) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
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
                                            .weight(0.84f)
                                            .heightIn(min = 48.dp)
                                            .testTag("control_buttons_toggle")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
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
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(0.86f)
                                        .heightIn(min = 48.dp)
                                        .testTag("control_fullscreen_rotate_btn")
                                ) {
                                    Icon(Icons.Filled.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(3.dp))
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
                                        val activeSensitivity = if (airMouseMode) airMouseSensitivity else trackpadSensitivity
                                        val speedPresets = listOf(0.6f, 1.0f, 1.4f, 1.8f, 2.4f, 3.0f)
                                        SettingOptionChipStrip(
                                            title = stringResource(
                                                if (airMouseMode) R.string.control_speed_air else R.string.control_speed_pad,
                                                "%.1f".format(activeSensitivity)
                                            ),
                                            options = speedPresets,
                                            selected = speedPresets.minByOrNull { kotlin.math.abs(it - activeSensitivity) } ?: 1.4f,
                                            labelOf = { "${"%.1f".format(it)}x" },
                                            onSelect = { value ->
                                                if (airMouseMode) {
                                                    airMouseSensitivity = value
                                                    onSetAirMouseSensitivity(value)
                                                } else {
                                                    trackpadSensitivity = value
                                                    onSetTrackpadSensitivity(value)
                                                }
                                            },
                                            testTagPrefix = "control_sensitivity"
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            SettingToggleChip(
                                                label = stringResource(R.string.control_natural_scroll),
                                                selected = settings.naturalScroll,
                                                onToggle = onSetNaturalScroll,
                                                icon = Icons.Filled.SwapVert,
                                                testTag = "control_natural_scroll_toggle"
                                            )
                                            if (airMouseMode) {
                                                FilterChip(
                                                    selected = true,
                                                    onClick = {
                                                        sensorController.recenter()
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        recenteredFeedbackNonce += 1
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Filled.CenterFocusStrong,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    },
                                                    label = {
                                                        Text(
                                                            text = stringResource(R.string.control_recenter),
                                                            maxLines = 1,
                                                            softWrap = false
                                                        )
                                                    },
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("control_airmouse_recenter_btn")
                                                )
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
                                                        if (latestTransport != ControlTransport.WIRELESS_ADB) {
                                                            scrollAccum += deltaY
                                                            val rawSteps = (scrollAccum / 28f).toInt()
                                                            if (rawSteps != 0) {
                                                                scrollAccum -= rawSteps * 28f
                                                                val wheelSteps = if (latestNaturalScroll) -rawSteps else rawSteps
                                                                if (latestTransport == ControlTransport.BLUETOOTH_HID) {
                                                                    latestOnHidMove(0, 0, wheelSteps.coerceIn(-6, 6))
                                                                } else if (latestTransport == ControlTransport.SCRCPY) {
                                                                    latestOnScrcpyMove(0, 0, wheelSteps.coerceIn(-6, 6))
                                                                } else {
                                                                    latestOnDispatchRdInput(latestActiveRdMode, "Mouse wheel ${wheelSteps.coerceIn(-6, 6)}")
                                                                }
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
                                                        } else if (isDragging && latestTransport == ControlTransport.WIRELESS_ADB && kotlin.math.abs(totalDy) > 36f) {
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
                                        isBluetoothHid = useRelativeMouse,
                                        dragLocked = dragLocked,
                                        isExternallyPressed = volumeLeftPressed,
                                        isExternallyHeld = dragLocked || airMouseLeftHeld,
                                        cornerRadiusDp = 26,
                                        minHeightDp = 52,
                                        testTagName = "air_mouse_left_click_btn",
                                        onHeldChanged = { airMouseLeftHeld = it },
                                        onUnlockDrag = { dragLocked = false },
                                        onHidClick = effectiveMouseClick,
                                        onSetHidButton = effectiveSetMouseButton,
                                        onAdbTap = onAdbTap,
                                        modifier = Modifier.weight(1f)
                                    )
                                    CompactMiddleClickButton(
                                        enabled = useRelativeMouse,
                                        minHeightDp = 52,
                                        cornerRadiusDp = 26,
                                        testTagName = "air_mouse_middle_click_btn",
                                        onClick = { effectiveMouseClick(BluetoothHidController.MOUSE_MIDDLE) }
                                    )
                                    Button(
                                        onClick = {
                                            if (useRelativeMouse) {
                                                effectiveMouseClick(BluetoothHidController.MOUSE_RIGHT)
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
                                    isBluetoothHid = useRelativeMouse,
                                    sensitivity = trackpadSensitivity,
                                    naturalScroll = settings.naturalScroll,
                                    dragLocked = dragLocked || longPressHeld || touchpadLeftHeld,
                                    amoledBlack = false,
                                    accelCurve = settings.trackpadAccelCurve,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    onHidMove = effectiveMouseMove,
                                    onHidClick = effectiveMouseClick,
                                    onPinchZoom = effectiveZoomWheel,
                                    onSetHidButton = { bit, pressed ->
                                        if (bit == BluetoothHidController.MOUSE_LEFT) {
                                            longPressHeld = pressed
                                        }
                                        effectiveSetMouseButton(bit, pressed)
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
                                            isBluetoothHid = useRelativeMouse,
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
                                            onHidClick = effectiveMouseClick,
                                            onSetHidButton = effectiveSetMouseButton,
                                            onAdbTap = onAdbTap,
                                            modifier = Modifier.weight(1f)
                                        )
                                        CompactMiddleClickButton(
                                            enabled = useRelativeMouse,
                                            minHeightDp = 52,
                                            cornerRadiusDp = 26,
                                            testTagName = "control_middle_click_btn",
                                            onClick = { effectiveMouseClick(BluetoothHidController.MOUSE_MIDDLE) }
                                        )
                                        Button(
                                            onClick = {
                                                if (useRelativeMouse) {
                                                    effectiveMouseClick(BluetoothHidController.MOUSE_RIGHT)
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
                                    ControlTransport.WIRELESS_ADB, ControlTransport.SCRCPY -> onAdbText(payload)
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
                                    ControlTransport.WIRELESS_ADB, ControlTransport.SCRCPY -> if (adbKey != null) onAdbKey(adbKey)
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
                                        when (transport) {
                                            ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(BluetoothHidController.CONSUMER_PREV_TRACK)
                                            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Media PrevTrack")
                                            ControlTransport.WIRELESS_ADB, ControlTransport.SCRCPY -> onAdbKey(88)
                                        }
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
                                        when (transport) {
                                            ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(BluetoothHidController.CONSUMER_PLAY_PAUSE)
                                            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Media PlayPause")
                                            ControlTransport.WIRELESS_ADB, ControlTransport.SCRCPY -> onAdbKey(85)
                                        }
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
                                        when (transport) {
                                            ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(BluetoothHidController.CONSUMER_NEXT_TRACK)
                                            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Media NextTrack")
                                            ControlTransport.WIRELESS_ADB, ControlTransport.SCRCPY -> onAdbKey(87)
                                        }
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
                                        // In BT HID & RS modes only Media Key macros are shown; ADB mode shows TV app launchers & URLs too.
                                        val visibleMediaMacros = remember(settings.mediaMacros, transport) {
                                            if (transport != ControlTransport.WIRELESS_ADB) {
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
                                                                    if (transport == ControlTransport.REMOTE_DESKTOP) {
                                                                        onDispatchRemoteDesktopInput(activeRdMode, "Macro ${macro.label} (${macro.payload})")
                                                                    } else {
                                                                        onExecuteMediaMacro(macro, transport == ControlTransport.BLUETOOTH_HID)
                                                                    }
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
                                                        when (transport) {
                                                            ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(BluetoothHidController.CONSUMER_VOL_DOWN)
                                                            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Media VolDown")
                                                            ControlTransport.WIRELESS_ADB, ControlTransport.SCRCPY -> onAdbKey(25)
                                                        }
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
                                                                when (transport) {
                                                                    ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(BluetoothHidController.CONSUMER_MUTE)
                                                                    ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Media Mute")
                                                                    ControlTransport.WIRELESS_ADB, ControlTransport.SCRCPY -> onAdbKey(164)
                                                                }
                                                            },
                                                            onLongClick = {
                                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                if (transport == ControlTransport.REMOTE_DESKTOP) {
                                                                    onDispatchRemoteDesktopInput(activeRdMode, "Media Input")
                                                                } else {
                                                                    onExecuteMediaMacro(
                                                                        MediaRemoteMacro("quick_input", "Input", MediaMacroActionType.MEDIA_KEY, "TV_INPUT"),
                                                                        transport == ControlTransport.BLUETOOTH_HID
                                                                    )
                                                                }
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
                                                        when (transport) {
                                                            ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(BluetoothHidController.CONSUMER_VOL_UP)
                                                            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Media VolUp")
                                                            ControlTransport.WIRELESS_ADB, ControlTransport.SCRCPY -> onAdbKey(24)
                                                        }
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
                                        when (transport) {
                                            ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(BluetoothHidController.CONSUMER_BACK)
                                            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Media Back")
                                            ControlTransport.WIRELESS_ADB, ControlTransport.SCRCPY -> onAdbKey(4)
                                        }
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
                                                when (transport) {
                                                    ControlTransport.BLUETOOTH_HID -> onHidConsumerKey(BluetoothHidController.CONSUMER_HOME)
                                                    ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Media Home")
                                                    ControlTransport.WIRELESS_ADB, ControlTransport.SCRCPY -> onAdbKey(3)
                                                }
                                            },
                                            onLongClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                if (transport == ControlTransport.REMOTE_DESKTOP) {
                                                    onDispatchRemoteDesktopInput(activeRdMode, "Media Power")
                                                } else {
                                                    onExecuteMediaMacro(
                                                        MediaRemoteMacro("quick_power", "Power", MediaMacroActionType.MEDIA_KEY, "POWER"),
                                                        transport == ControlTransport.BLUETOOTH_HID
                                                    )
                                                }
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
                        Column(Modifier.fillMaxSize().padding(8.dp)) {
                            Text("Share input · " + transport.label, style = MaterialTheme.typography.titleMedium)
                            if (padDevices.isEmpty()) Text("Connect a USB or Bluetooth gamepad to this device.")
                            if (selectedTarget == null) Text(if (bluetooth || moonPad) "Connect the target before sharing."
                                else "Start UHID with Controller or All, then choose a gamepad.")
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                            padDevices.forEach { (id, name) ->
                                OutlinedButton(enabled = selectedTarget != null,
                                    onClick = { source = if (source == id) null else id }
                                ) { Text(if (source == id) "Stop sharing · $name" else "Share $name · #$id") }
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

