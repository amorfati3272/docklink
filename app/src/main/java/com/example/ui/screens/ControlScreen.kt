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
import com.example.ui.components.DockMotion
import com.example.ui.components.DockTerminalOverlay
import com.example.ui.components.FullScreenVirtualController
import com.example.ui.components.RemoteKeyboardDeck
import com.example.ui.components.VirtualControllerPanel
import com.example.ui.components.rememberVirtualGamepadState
import com.example.ui.icons.filled.Devices
import com.example.ui.icons.filled.Fullscreen
import com.example.ui.icons.filled.StayCurrentLandscape
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Keyboard
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.PlayCircle
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Touchpad
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.Usb
import com.example.ui.icons.filled.Wifi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


internal enum class ControlTransport(val label: String, val shortCode: String) {
    ALL("All Solutions", "ALL"),
    SCRCPY("scrcpy / ADB", "SCRCPY"),
    BLUETOOTH_HID("Bluetooth HID", "BT"),
    REMOTE_DESKTOP("Remote Desktop Control", "RD"),
    SHARE_INPUT("Share Input", "SH")
}

internal enum class ShareInputTarget(val label: String, val shortCode: String) {
    ADB_UHID("ADB UHID", "UHID"),
    BLUETOOTH_HID("Bluetooth HID", "BT"),
    MOONLIGHT("Moonlight", "ML")
}

internal enum class ControlPane(val labelRes: Int, val icon: ImageVector) {
    TRACKPAD(R.string.control_pane_mouse, Icons.Filled.Mouse),
    GAMEPAD(R.string.control_pane_gamepad, Icons.Filled.SportsEsports),
    KEYBOARD(R.string.control_pane_keyboard, Icons.Filled.Keyboard),
    MEDIA(R.string.control_pane_media, Icons.Filled.PlayCircle)
}

internal fun resolveEffectiveControlTransport(
    transport: ControlTransport,
    shareTarget: ShareInputTarget
): ControlTransport = when (transport) {
    ControlTransport.SHARE_INPUT -> when (shareTarget) {
        ShareInputTarget.ADB_UHID -> ControlTransport.SCRCPY
        ShareInputTarget.BLUETOOTH_HID -> ControlTransport.BLUETOOTH_HID
        ShareInputTarget.MOONLIGHT -> ControlTransport.REMOTE_DESKTOP
    }
    ControlTransport.ALL -> ControlTransport.BLUETOOTH_HID
    else -> transport
}

internal fun resolveEffectiveRdMode(
    transport: ControlTransport,
    shareTarget: ShareInputTarget,
    activeRdMode: RemoteMode
): RemoteMode = if (transport == ControlTransport.SHARE_INPUT && shareTarget == ShareInputTarget.MOONLIGHT) {
    RemoteMode.MOONLIGHT
} else {
    activeRdMode
}

internal fun isPhysicalGamepadSharingActive(
    transport: ControlTransport,
    canShare: Boolean,
    selectedPadId: Int?,
    selectedTarget: String?
): Boolean = transport == ControlTransport.SHARE_INPUT && canShare && selectedPadId != null && !selectedTarget.isNullOrBlank()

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
    onSetGamepadGeometryLayout: (com.example.data.GamepadGeometryLayout) -> Unit = {},
    onSaveGamepadSpecialistSubModes: (Int, Boolean, Boolean) -> Unit = { _, _, _ -> },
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
                ControlTransport.SHARE_INPUT
            } else {
                when (settings.controlDeckTransportScope) {
                    ControlDeckTransportScope.ALL -> ControlTransport.ALL
                    ControlDeckTransportScope.ADB_CONTROL -> ControlTransport.SCRCPY
                    ControlDeckTransportScope.BT_CONTROL -> ControlTransport.BLUETOOTH_HID
                    ControlDeckTransportScope.MOONLIGHT_CONTROL -> ControlTransport.REMOTE_DESKTOP
                }
            }
        )
    }
    var shareTargetId by rememberSaveable { mutableStateOf(ShareInputTarget.ADB_UHID.name) }
    var connectionExpanded by rememberSaveable {
        mutableStateOf(openSharePaneInitially || initialControlMode == "passthrough")
    }
    LaunchedEffect(settings.controlDeckTransportScope) {
        if (!openSharePaneInitially && initialControlMode != "passthrough") {
            when (settings.controlDeckTransportScope) {
                ControlDeckTransportScope.ALL -> if (transport != ControlTransport.SHARE_INPUT) transport = ControlTransport.ALL
                ControlDeckTransportScope.ADB_CONTROL -> if (transport != ControlTransport.SHARE_INPUT) transport = ControlTransport.SCRCPY
                ControlDeckTransportScope.BT_CONTROL -> transport = ControlTransport.BLUETOOTH_HID
                ControlDeckTransportScope.MOONLIGHT_CONTROL -> transport = ControlTransport.REMOTE_DESKTOP
            }
        }
    }
    var activePane by remember { mutableStateOf(ControlPane.TRACKPAD) }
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
    var keyboardMechanicalMode by remember { mutableStateOf(false) }
    var keyboardT9Mode by remember { mutableStateOf(false) }
    var keyboardTuneExpanded by remember { mutableStateOf(false) }
    var mechSwitchSound by remember { mutableStateOf(com.example.ui.components.MechSwitchSound.MX_BROWN) }
    var mechKeycapTheme by remember { mutableStateOf(com.example.ui.components.MechKeycapTheme.BLUSH) }
    var mediaMultimediaMode by remember { mutableStateOf(false) }
    var mediaTuneExpanded by remember { mutableStateOf(false) }
    var multimediaPointerSpeed by remember { mutableFloatStateOf(1.0f) }
    var multimediaScrollSpeed by remember { mutableFloatStateOf(1.0f) }
    var octagonalStickGate by rememberSaveable { mutableStateOf(false) }
    var showRadialMenu by remember { mutableStateOf(false) }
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

    var showShareInputScreen by rememberSaveable { mutableStateOf(false) }
    val availableTransports = ControlTransport.entries.filter {
        when (it) {
            ControlTransport.SHARE_INPUT -> false
            ControlTransport.REMOTE_DESKTOP -> availableRdModes.isNotEmpty()
            ControlTransport.BLUETOOTH_HID -> hidState.isSupported
            else -> true
        }
    }
    LaunchedEffect(availableTransports, transport) {
        if (transport == ControlTransport.SHARE_INPUT) {
            showShareInputScreen = true
            transport = availableTransports.first()
        } else if (transport !in availableTransports) {
            transport = availableTransports.first()
        }
    }
    val generic = settings.gamepadHidProfile in listOf(
        HidControllerProfile.WINDOWS_DINPUT,
        HidControllerProfile.ANDROID_GAMEPAD,
        HidControllerProfile.ADVANCED_GAMEPAD
    )
    val availableShareTargets = ShareInputTarget.entries.filter { target ->
        when (target) {
            ShareInputTarget.ADB_UHID -> true
            ShareInputTarget.BLUETOOTH_HID -> hidState.isSupported && generic
            ShareInputTarget.MOONLIGHT -> RemoteMode.MOONLIGHT in enabledRemoteDesktopModes
        }
    }
    val shareTarget = availableShareTargets.firstOrNull { it.name == shareTargetId } ?: ShareInputTarget.ADB_UHID
    val effectiveTransport = remember(transport, shareTarget, hidState.connectedHostName, adbState, moonlightSessionState.enetConnected, vncSessionState.isConnected) {
        if (transport == ControlTransport.ALL) {
            when {
                hidState.connectedHostName != null -> ControlTransport.BLUETOOTH_HID
                adbState == AdbConnectionState.CONNECTED -> ControlTransport.SCRCPY
                moonlightSessionState.enetConnected || vncSessionState.isConnected -> ControlTransport.REMOTE_DESKTOP
                else -> ControlTransport.BLUETOOTH_HID
            }
        } else {
            resolveEffectiveControlTransport(transport, shareTarget)
        }
    }
    val effectiveRdMode = resolveEffectiveRdMode(transport, shareTarget, activeRdMode)
    val bluetooth = effectiveTransport == ControlTransport.BLUETOOTH_HID
    val moonPad = effectiveTransport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.MOONLIGHT
    val vnc = effectiveTransport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.VNC
    val analog = moonPad || (bluetooth && generic)
    val canShare = !vnc && (!bluetooth || generic)
    val panes = ControlPane.entries.filter { pane ->
        when (pane) {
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
            showShareInputScreen = true
            connectionExpanded = false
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
                    showShareInputScreen = true
                    connectionExpanded = false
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
    val selectedTarget = when (shareTarget) {
        ShareInputTarget.BLUETOOTH_HID -> hidState.connectedHostAddress
        ShareInputTarget.MOONLIGHT -> if (moonlightSessionState.enetConnected) sunshineHost else null
        ShareInputTarget.ADB_UHID -> connectedEndpoint?.takeIf {
            streamTelemetry.isStreaming && streamTelemetry.transportLabel.startsWith("UHID") &&
                dock?.scrcpyClient?.gamepadReady() == true
        }
    }
    val padDevices = physicalPads?.devices.orEmpty()
    // Preserve active physical gamepad sharing across Trackpad / Gamepad / Keyboard / Media pane switches.
    var source by rememberSaveable(selectedTarget) { mutableStateOf<Int?>(null) }
    LaunchedEffect(padDevices) {
        if (source != null && padDevices.none { it.first == source }) {
            source = null
        }
    }
    val sharing = isPhysicalGamepadSharingActive(
        transport = if (showShareInputScreen || source != null) ControlTransport.SHARE_INPUT else transport,
        canShare = canShare,
        selectedPadId = source,
        selectedTarget = selectedTarget
    )
    DisposableEffect(sharing, source, shareTarget, selectedTarget, physicalPads) {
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
                when (shareTarget) {
                    ShareInputTarget.BLUETOOTH_HID -> dock.bluetoothHidController.state.value.connectedHostAddress == selectedTarget &&
                        p.emit(dock.bluetoothHidController::sendGamepadReport16)
                    ShareInputTarget.MOONLIGHT -> dock.moonlightSessionClient.sendPad(p)
                    ShareInputTarget.ADB_UHID -> dock.scrcpyClient.forwardHardwareGamepadReport(p.buttons, p.hat, lx8, ly8, rx8, ry8, lt8, rt8)
                }
            }
        }
        onDispose { if (sharing) physicalPads?.route(null, null) }
    }
    val latestTransport by rememberUpdatedState(effectiveTransport)
    val latestOnHidMove by rememberUpdatedState(onHidMouseMove)
    val latestOnHidClick by rememberUpdatedState(onHidMouseClick)
    val latestOnSetHidBtn by rememberUpdatedState(onSetHidMouseButton)
    val latestOnScrcpyMove by rememberUpdatedState(onScrcpyMouseMove)
    val latestOnScrcpyClick by rememberUpdatedState(onScrcpyMouseClick)
    val latestOnSetScrcpyBtn by rememberUpdatedState(onSetScrcpyMouseButton)
    val latestOnAdbTap by rememberUpdatedState(onAdbTap)
    val latestOnAdbSwipe by rememberUpdatedState(onAdbSwipe)
    val latestOnAdbKey by rememberUpdatedState(onAdbKey)
    val latestActiveRdMode by rememberUpdatedState(effectiveRdMode)
    val latestOnDispatchRdInput by rememberUpdatedState(onDispatchRemoteDesktopInput)
    val latestVolumeClickMode by rememberUpdatedState(settings.volumeKeyClickMode)
    val latestNaturalScroll by rememberUpdatedState(settings.naturalScroll)
    val haptics = LocalHapticFeedback.current

    val useRelativeMouse = true

    val effectiveMouseMove: (Int, Int, Int) -> Unit = { dx, dy, wheel ->
        when (effectiveTransport) {
            ControlTransport.BLUETOOTH_HID -> onHidMouseMove(dx, dy, wheel)
            ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> onScrcpyMouseMove(dx, dy, wheel)
            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(effectiveRdMode, "Mouse ($dx,$dy) wheel=$wheel")
        }
    }
    val effectiveMouseClick: (Int) -> Unit = { buttonBit ->
        when (effectiveTransport) {
            ControlTransport.BLUETOOTH_HID -> onHidMouseClick(buttonBit)
            ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> onScrcpyMouseClick(buttonBit)
            ControlTransport.REMOTE_DESKTOP -> {
                val label = when (buttonBit) {
                    BluetoothHidController.MOUSE_RIGHT -> "right"
                    BluetoothHidController.MOUSE_MIDDLE -> "middle"
                    else -> "left"
                }
                onDispatchRemoteDesktopInput(effectiveRdMode, "Mouse $label click")
            }
        }
    }
    val effectiveSetMouseButton: (Int, Boolean) -> Unit = { buttonBit, pressed ->
        when (effectiveTransport) {
            ControlTransport.BLUETOOTH_HID -> onSetHidMouseButton(buttonBit, pressed)
            ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> onSetScrcpyMouseButton(buttonBit, pressed)
            ControlTransport.REMOTE_DESKTOP -> {
                val label = when (buttonBit) {
                    BluetoothHidController.MOUSE_RIGHT -> "right"
                    BluetoothHidController.MOUSE_MIDDLE -> "middle"
                    else -> "left"
                }
                onDispatchRemoteDesktopInput(effectiveRdMode, "Mouse $label ${if (pressed) "down" else "up"}")
            }
        }
    }
    val effectiveZoomWheel: (Int) -> Unit = { wheel ->
        when (effectiveTransport) {
            ControlTransport.BLUETOOTH_HID -> onHidZoomWheel(wheel)
            ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> onScrcpyMouseMove(0, 0, wheel)
            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(effectiveRdMode, "Mouse zoom wheel=$wheel")
        }
    }

    val sensorController = remember(context) {
        AirMouseSensorController(
            context = context,
            onPointerDelta = { dx, dy ->
                when (latestTransport) {
                    ControlTransport.BLUETOOTH_HID -> latestOnHidMove(dx, dy, 0)
                    ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> latestOnScrcpyMove(dx, dy, 0)
                    ControlTransport.REMOTE_DESKTOP -> latestOnDispatchRdInput(latestActiveRdMode, "Mouse ($dx,$dy)")
                }
            },
            onDoublePinchClick = {
                when (latestTransport) {
                    ControlTransport.BLUETOOTH_HID -> latestOnHidClick(BluetoothHidController.MOUSE_LEFT)
                    ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> latestOnScrcpyClick(BluetoothHidController.MOUSE_LEFT)
                    ControlTransport.REMOTE_DESKTOP -> latestOnDispatchRdInput(latestActiveRdMode, "Mouse left click")
                }
            },
            onLeftButtonHoldChanged = { held ->
                when (latestTransport) {
                    ControlTransport.BLUETOOTH_HID -> latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, held)
                    ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> latestOnSetScrcpyBtn(BluetoothHidController.MOUSE_LEFT, held)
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
                                ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> {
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
            volumeLeftHoldJob?.cancel()
            volumeLeftHoldJob = null
            if (volumeLeftHoldActive || airMouseLeftHeld) {
                volumeLeftHoldActive = false
                airMouseLeftHeld = false
                if (latestTransport == ControlTransport.BLUETOOTH_HID) {
                    latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, false)
                } else if (latestTransport == ControlTransport.SCRCPY || latestTransport == ControlTransport.SHARE_INPUT || latestTransport == ControlTransport.ALL) {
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
        when (effectiveTransport) {
            ControlTransport.BLUETOOTH_HID -> {
                onHidKeyTap(hidUsage, activeModifiers)
                ctrlHeld = false
                altHeld = false
                shiftHeld = false
                metaHeld = false
            }
            ControlTransport.REMOTE_DESKTOP -> {
                onDispatchRemoteDesktopInput(effectiveRdMode, "Key usage=${hidUsage.toInt() and 0xFF} mod=${activeModifiers.toInt() and 0xFF}")
                ctrlHeld = false
                altHeld = false
                shiftHeld = false
                metaHeld = false
            }
            ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> {
                if (adbKeyCode != null) onAdbKey(adbKeyCode)
            }
        }
    }

    val effectiveHidGamepadReport: (Int, Int, Int, Int, Int, Int, Int, Int) -> Unit = { buttonsMask, hat, lx, ly, rx, ry, lt, rt ->
        if (effectiveTransport == ControlTransport.REMOTE_DESKTOP) {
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

    DisposableEffect(effectiveTransport, effectiveRdMode, activePane) {
        val wasGamepad = activePane == ControlPane.GAMEPAD
        onDispose {
            if (wasGamepad) {
                if (moonPad) dock?.moonlightSessionClient?.sendPad(com.example.core.hid.PadFrame())
                if (bluetooth) dock?.bluetoothHidController?.resetGamepad()
            }
        }
    }

    val gamepadState = rememberVirtualGamepadState(
        isBluetoothHid = effectiveTransport == ControlTransport.BLUETOOTH_HID || effectiveTransport == ControlTransport.REMOTE_DESKTOP,
        digitalTriggerButtonsEnabled = settings.gamepadDigitalTriggerButtonsEnabled,
        onSendHidGamepad = effectiveHidGamepadReport,
        onSendHidGamepad16 = if (effectiveTransport == ControlTransport.REMOTE_DESKTOP) null else onHidGamepadReport16,
        onResetHidGamepad = {
            if (effectiveTransport == ControlTransport.REMOTE_DESKTOP) {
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

    var gamepadQuickSlots by remember {
        mutableStateOf(com.example.ui.components.loadGamepadQuickSlots(context))
    }
    var showGamepadSlotsDialog by remember { mutableStateOf(false) }
    var specialistSlotOverride by rememberSaveable { mutableStateOf<com.example.ui.components.GamepadQuickSlot?>(null) }

    val selectGamepadStyle: (GamepadStyle) -> Unit = { nextStyle ->
        specialistSlotOverride = null
        onSetGamepadStyle(nextStyle)
        val mappedSpoof = when (nextStyle) {
            GamepadStyle.XBOX -> MoonlightControllerSpoof.XBOX_360
            GamepadStyle.DUALSENSE -> MoonlightControllerSpoof.PS5_DUALSENSE
            GamepadStyle.NINTENDO -> MoonlightControllerSpoof.SWITCH_PRO
        }
        onUpdateMoonlightVPlusConfig { it.copy(controllerSpoof = mappedSpoof) }
    }

    val activeGamepadQuickSlot = remember(
        specialistSlotOverride,
        settings.gamepadStyle,
        settings.gamepadGeometryLayout,
        settings.gamepadHidProfile,
        bluetooth
    ) {
        val override = specialistSlotOverride
        when {
            override != null -> override
            bluetooth && settings.gamepadHidProfile == HidControllerProfile.BUTTON_BOX ->
                com.example.ui.components.GamepadQuickSlot.BUTTON_BOX
            bluetooth && settings.gamepadHidProfile == HidControllerProfile.FLIGHT_STICK ->
                com.example.ui.components.GamepadQuickSlot.FLIGHT
            bluetooth && settings.gamepadHidProfile == HidControllerProfile.RACING_WHEEL ->
                com.example.ui.components.GamepadQuickSlot.WHEEL
            settings.gamepadGeometryLayout == com.example.data.GamepadGeometryLayout.ARCADE_6 ->
                com.example.ui.components.GamepadQuickSlot.ARCADE
            settings.gamepadGeometryLayout == com.example.data.GamepadGeometryLayout.RETRO ->
                com.example.ui.components.GamepadQuickSlot.RETRO
            else -> when (settings.gamepadStyle) {
                GamepadStyle.XBOX -> com.example.ui.components.GamepadQuickSlot.XBOX
                GamepadStyle.NINTENDO -> com.example.ui.components.GamepadQuickSlot.SWITCH
                GamepadStyle.DUALSENSE -> com.example.ui.components.GamepadQuickSlot.DUALSENSE
            }
        }
    }

    val applyGamepadQuickSlot: (com.example.ui.components.GamepadQuickSlot) -> Unit = { slot ->
        specialistSlotOverride = if (slot.isSpecialistStage) slot else null
        slot.mappedStyle?.let { nextStyle ->
            onSetGamepadStyle(nextStyle)
            val mappedSpoof = when (nextStyle) {
                GamepadStyle.XBOX -> MoonlightControllerSpoof.XBOX_360
                GamepadStyle.DUALSENSE -> MoonlightControllerSpoof.PS5_DUALSENSE
                GamepadStyle.NINTENDO -> MoonlightControllerSpoof.SWITCH_PRO
            }
            onUpdateMoonlightVPlusConfig { it.copy(controllerSpoof = mappedSpoof) }
        }
        slot.mappedGeometry?.let(onSetGamepadGeometryLayout)
        slot.mappedGenrePreset?.let(onApplyGamepadGenrePreset)
        if (bluetooth && slot.mappedHidProfile != settings.gamepadHidProfile) {
            if (hidState.connectedHostName != null) {
                pendingHidProfileSwitch = slot.mappedHidProfile
            } else {
                onSetGamepadHidProfile(slot.mappedHidProfile)
            }
        }
    }

    val cycleGamepadQuickSlot = {
        val slots = gamepadQuickSlots.ifEmpty { com.example.ui.components.GamepadQuickSlot.DEFAULT_SLOTS }
        val currentIdx = slots.indexOf(activeGamepadQuickSlot)
        val nextSlot = slots[(currentIdx + 1) % slots.size]
        applyGamepadQuickSlot(nextSlot)
    }

    val cycleGamepadStyle = {
        val styles = GamepadStyle.entries
        selectGamepadStyle(styles[(settings.gamepadStyle.ordinal + 1) % styles.size])
    }

    val effectiveHidProfile = when {
        specialistSlotOverride != null -> specialistSlotOverride!!.mappedHidProfile
        bluetooth -> settings.gamepadHidProfile
        else -> HidControllerProfile.WINDOWS_DINPUT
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
    val activeControllerProfileName = when (effectiveTransport) {
        ControlTransport.REMOTE_DESKTOP -> if (effectiveRdMode == RemoteMode.MOONLIGHT) {
            moonlightSessionState.hostInfo?.hostName?.ifBlank { sunshineHost }
                ?: sunshineHost.ifBlank { effectiveRdMode.title }
        } else {
            effectiveRdMode.title
        }
        ControlTransport.BLUETOOTH_HID -> activeBtProfile?.displayName ?: hidState.connectedHostName
        ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> activeAdbProfile?.displayName ?: connectedEndpoint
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
        onSetGamepadGeometryLayout = onSetGamepadGeometryLayout,
        onSaveGamepadSpecialistSubModes = onSaveGamepadSpecialistSubModes,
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
        transport = effectiveTransport,
        activeRdMode = effectiveRdMode,
        onHidText = onHidText,
        onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
        onAdbText = onAdbText,
        onSendKeyWithStickyMods = ::sendKeyWithStickyMods
    )

    val radialActions = remember(effectiveTransport, effectiveRdMode, dragLocked, octagonalStickGate) {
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
            com.example.ui.components.RadialShortcutAction("cad", "Ctrl+Alt+Del", emphasized = true) {
                sendCombo(com.example.core.hid.HidKeyMap.KEY_DELETE, (ctrl or alt).toByte(), 112)
            },
            com.example.ui.components.RadialShortcutAction("taskmgr", "TaskMgr") {
                sendCombo(com.example.core.hid.HidKeyMap.KEY_ESC, (ctrl or shift).toByte(), 111)
            },
            com.example.ui.components.RadialShortcutAction("alttab", "Alt+Tab") {
                sendCombo(com.example.core.hid.HidKeyMap.KEY_TAB, alt.toByte(), 187)
            },
            com.example.ui.components.RadialShortcutAction("osd", "OS+D") {
                sendCombo(0x07.toByte(), meta.toByte(), 3)
            },
            com.example.ui.components.RadialShortcutAction("copy", "Copy") {
                sendCombo(0x06.toByte(), ctrl.toByte(), 278)
            },
            com.example.ui.components.RadialShortcutAction("paste", "Paste") {
                sendCombo(0x19.toByte(), ctrl.toByte(), 279)
            },
            com.example.ui.components.RadialShortcutAction(
                "gate",
                if (octagonalStickGate) "8-Gate ON" else "8-Gate",
                emphasized = octagonalStickGate
            ) {
                octagonalStickGate = !octagonalStickGate
            },
            com.example.ui.components.RadialShortcutAction("esc", "Esc") {
                sendCombo(com.example.core.hid.HidKeyMap.KEY_ESC, 0, 111)
            }
        )
    }

    com.example.ui.components.RadialShortcutDialog(
        visible = showRadialMenu,
        actions = radialActions,
        onDismiss = { showRadialMenu = false }
    )

    if (showGamepadSlotsDialog) {
        com.example.ui.components.GamepadQuickSlotsDialog(
            selectedSlots = gamepadQuickSlots,
            onSave = { nextSlots ->
                gamepadQuickSlots = nextSlots
                com.example.ui.components.saveGamepadQuickSlots(context, nextSlots)
                showGamepadSlotsDialog = false
            },
            onDismiss = { showGamepadSlotsDialog = false }
        )
    }

    if (showShareInputScreen) {
        val targetEndpointLabel = when (shareTarget) {
            ShareInputTarget.BLUETOOTH_HID -> hidState.connectedHostName ?: hidState.connectedHostAddress
            ShareInputTarget.MOONLIGHT -> if (moonlightSessionState.enetConnected) sunshineHost else null
            ShareInputTarget.ADB_UHID -> connectedEndpoint
        }
        ShareInputScreen(
            availableShareTargets = availableShareTargets,
            shareTarget = shareTarget,
            onSelectShareTarget = { shareTargetId = it.name },
            targetEndpointLabel = targetEndpointLabel,
            targetConnected = selectedTarget != null,
            uhidShareActive = streamTelemetry.isStreaming && streamTelemetry.transportLabel.startsWith("UHID Share"),
            padDevices = padDevices,
            sharedPadId = source,
            onToggleSharedPad = { id -> source = if (source == id) null else id },
            adbState = adbState,
            connectedEndpoint = connectedEndpoint,
            streamConfig = streamConfig,
            streamTelemetry = streamTelemetry,
            onUpdateStreamConfig = onUpdateStreamConfig,
            onStartInputPassthrough = onStartInputPassthrough,
            onStopInputPassthrough = onStopInputPassthrough,
            onBack = { showShareInputScreen = false }
        )
        return
    }

    if (isFullScreen) {
        if (activePane == ControlPane.GAMEPAD) {
            androidx.compose.runtime.CompositionLocalProvider(
                com.example.ui.components.LocalOctagonalStickGate provides octagonalStickGate
            ) {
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
                gyroTarget = if (bluetooth && settings.gamepadHidProfile == HidControllerProfile.ADVANCED_GAMEPAD) settings.gamepadGyroTarget else GamepadGyroTarget.RIGHT_STICK,
                analogTriggersEnabled = settings.gamepadAnalogTriggersEnabled &&
                    analog &&
                    settings.gamepadStyle != GamepadStyle.NINTENDO &&
                    !(effectiveTransport == ControlTransport.REMOTE_DESKTOP && moonlightVPlusConfig.controllerSpoof == MoonlightControllerSpoof.SWITCH_PRO),
                freeSticksEnabled = settings.gamepadFreeSticksEnabled,
                abxyHoldLockEnabled = settings.gamepadAbxyHoldLockEnabled,
                stickClickL3R3Enabled = settings.gamepadStickClickL3R3Enabled,
                showReadouts = settings.gamepadShowReadouts,
                controlOffsets = settings.gamepadControlOffsets,
                editLayoutMode = editGamepadLayoutMode,
                onEditLayoutModeChange = { editGamepadLayoutMode = it },
                onControlOffsetsChange = onSetGamepadControlOffsets,
                hidProfile = effectiveHidProfile,
                geometryLayout = settings.gamepadGeometryLayout,
                dualTouchpads = settings.gamepadGeometryLayout.dualTouchpads,
                buttonBoxCount = settings.gamepadButtonBoxCount,
                tapDeckLanes = settings.gamepadButtonBoxTapLanes,
                wheelThreePedal = settings.gamepadWheelThreePedal,
                flightHotas = settings.gamepadFlightHotas,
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
                    if (effectiveTransport == ControlTransport.BLUETOOTH_HID) {
                        onHidMouseMove(dx, dy, 0)
                    }
                },
                onTouchpadClick = {
                    if (effectiveTransport == ControlTransport.BLUETOOTH_HID) {
                        onHidMouseClick(BluetoothHidController.MOUSE_LEFT)
                    } else {
                        gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, true)
                        gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, false)
                    }
                },
                macros = settings.gamepadMacros,
                onOpenCustomize = { showGamepadCustomize = true },
                dsuServerRunning = dsuServerStatus.isRunning,
                dsuPort = dsuServerStatus.port,
                onToggleAmoled = {
                    val next = !amoledBlack
                    amoledBlack = next
                    onSetAmoledFullScreen(next)
                },
                onToggleRotate = {
                    val next = !fullScreenLandscapeLocked
                    fullScreenLandscapeLocked = next
                    enteredFullScreenByRotation = false
                    onFullScreenChanged(true, next)
                },
                landscapeLocked = fullScreenLandscapeLocked,
                onExitFullScreen = {
                    enteredFullScreenByRotation = false
                    fullScreenLandscapeLocked = false
                    onFullScreenChanged(false, false)
                }
            )
            }
        } else if (activePane == ControlPane.TRACKPAD) {
            if (airMouseMode) {
                FullScreenAirMousePad(
                    volumeClickMode = settings.volumeKeyClickMode,
                    isBluetoothHid = useRelativeMouse,
                    leftHeld = airMouseLeftHeld,
                    naturalScroll = settings.naturalScroll,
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
        } else if (activePane == ControlPane.KEYBOARD) {
            FullScreenKeyboardStage(
                isBluetoothHid = effectiveTransport == ControlTransport.BLUETOOTH_HID,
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
                onMechanicalModeChange = { keyboardMechanicalMode = it },
                mechSwitchSound = mechSwitchSound,
                onMechSwitchSoundChange = { mechSwitchSound = it },
                mechKeycapTheme = mechKeycapTheme,
                onMechKeycapThemeChange = { mechKeycapTheme = it },
                onRequestLandscape = {
                    fullScreenLandscapeLocked = true
                    enteredFullScreenByRotation = false
                    onFullScreenChanged(true, true)
                }
            )
        } else {
            FullScreenMediaStage(
                transport = effectiveTransport,
                activeRdMode = effectiveRdMode,
                settings = settings,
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
                onHidConsumerKey = onHidConsumerKey,
                onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
                onAdbKey = onAdbKey,
                onSendKeyWithStickyMods = ::sendKeyWithStickyMods,
                onExecuteMediaMacro = onExecuteMediaMacro,
                onShowMediaMacrosDialog = { showMediaMacrosDialog = true },
                onShowMediaQuickKeyboard = { showMediaQuickKeyboard = true },
                onHidKeyTap = onHidKeyTap,
                onHidMouseMove = effectiveMouseMove,
                onHidMouseClick = effectiveMouseClick,
                onSetHidMouseButton = effectiveSetMouseButton,
                multimediaMode = mediaMultimediaMode,
                pointerSpeed = multimediaPointerSpeed,
                onPointerSpeedChange = { multimediaPointerSpeed = it },
                scrollSpeed = multimediaScrollSpeed,
                onScrollSpeedChange = { multimediaScrollSpeed = it },
                tuneExpanded = mediaTuneExpanded,
                onToggleTuneExpanded = { mediaTuneExpanded = !mediaTuneExpanded }
            )
        }
        return
    }

    var speedPanelExpanded by remember { mutableStateOf(false) }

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
        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.VNC && vncSessionState.isConnected -> MaterialTheme.colorScheme.tertiary
        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.MOONLIGHT && moonlightSessionState.enetConnected -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.MOONLIGHT && moonlightSessionState.hostInfo?.isPaired == true -> MaterialTheme.colorScheme.primary
        transport == ControlTransport.REMOTE_DESKTOP -> MaterialTheme.colorScheme.tertiary
        transport == ControlTransport.BLUETOOTH_HID && hidState.connectedHostName != null -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.SCRCPY && adbState == AdbConnectionState.CONNECTED -> MaterialTheme.colorScheme.primary
        transport == ControlTransport.BLUETOOTH_HID && hidState.isRegistered -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outline
    }
    val sharedPadName = padDevices.firstOrNull { it.first == source }?.second
    val compactConnectionTitle = when (transport) {
        ControlTransport.ALL -> when {
            hidState.connectedHostName != null -> "All · BT LIVE (${hidState.connectedHostName})"
            adbState == AdbConnectionState.CONNECTED -> "All · scrcpy LIVE (${connectedEndpoint ?: ""})"
            moonlightSessionState.enetConnected -> "All · Moonlight LIVE"
            vncSessionState.isConnected -> "All · VNC LIVE"
            sharing || uhidShareActive -> "All · UHID Share LIVE"
            else -> "All Solutions · Merged BT • SCRCPY • RD • SH"
        }
        ControlTransport.SHARE_INPUT -> when {
            sharing && sharedPadName != null -> "Share · $sharedPadName → ${shareTarget.shortCode}"
            uhidShareActive -> "Share · ${shareTarget.label} LIVE"
            else -> "Share Input · ${shareTarget.label}"
        }
        ControlTransport.REMOTE_DESKTOP -> when (effectiveRdMode) {
            RemoteMode.VNC -> {
                val target = vncSessionState.endpoint.ifBlank { "VNC" }
                "$target · RFB"
            }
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

                    // Context-aware Tune button (replaces Terminal; Terminal moved inside top dropdown)
                    val tuneActive = (activePane == ControlPane.TRACKPAD && speedPanelExpanded) ||
                        (activePane == ControlPane.KEYBOARD && if (keyboardMechanicalMode) keyboardTuneExpanded else settings.showKeyboardModifiers) ||
                        (activePane == ControlPane.MEDIA && mediaMultimediaMode && mediaTuneExpanded)
                    Surface(
                        onClick = {
                            connectionExpanded = false
                            when (activePane) {
                                ControlPane.TRACKPAD -> speedPanelExpanded = !speedPanelExpanded
                                ControlPane.GAMEPAD -> showGamepadCustomize = true
                                ControlPane.KEYBOARD -> if (keyboardMechanicalMode) {
                                    keyboardTuneExpanded = !keyboardTuneExpanded
                                } else {
                                    onSetShowKeyboardModifiers(!settings.showKeyboardModifiers)
                                }
                                ControlPane.MEDIA -> if (mediaMultimediaMode) {
                                    mediaTuneExpanded = !mediaTuneExpanded
                                } else {
                                    showMediaMacrosDialog = true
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
                                    ControlPane.KEYBOARD -> "Toggle keyboard modifiers"
                                    ControlPane.MEDIA -> if (mediaMultimediaMode) "Tune pointer and scroll speed" else "Open media macros"
                                },
                                tint = if (tuneActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Standard-size 4-way SCP / BT / RD / SH / ALL cycle tile
                    val isBtTransport = transport == ControlTransport.BLUETOOTH_HID
                    val isGsTransport = transport == ControlTransport.REMOTE_DESKTOP
                    val isScpTransport = transport == ControlTransport.SCRCPY
                    val isShareTransport = transport == ControlTransport.SHARE_INPUT
                    val isAllTransport = transport == ControlTransport.ALL
                    com.example.ui.components.StandardTransportCycleTile(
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
                            transport = next
                            if (next == ControlTransport.SHARE_INPUT && source == null) {
                                connectionExpanded = true
                            }
                        },
                        stripChoices = availableTransports.map { candidate ->
                            com.example.ui.components.StripChoice(
                                id = candidate.name,
                                label = "${candidate.shortCode} · ${candidate.label.substringBefore(' ')}",
                                selected = candidate == transport,
                                onSelect = {
                                    transport = candidate
                                    if (candidate == ControlTransport.SHARE_INPUT && source == null) {
                                        connectionExpanded = true
                                    }
                                }
                            )
                        },
                        testTag = "control_transport_toggle"
                    )
                }

                ControlConnectionDrawer(
                    visible = connectionExpanded,
                    transport = transport,
                    availableTransports = availableTransports,
                    onSelectTransport = { selected ->
                        transport = selected
                        if (selected == ControlTransport.SHARE_INPUT && source == null) {
                            connectionExpanded = true
                        }
                    },
                    onCollapseDrawer = { connectionExpanded = false },
                    availableRdModes = availableRdModes,
                    activeRdMode = effectiveRdMode,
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
                    onScrcpyBackOrWake = onScrcpyBackOrWake,
                    availableShareTargets = availableShareTargets,
                    shareTarget = shareTarget,
                    onSelectShareTarget = { shareTargetId = it.name },
                    shareTargetConnected = selectedTarget != null,
                    padDevices = padDevices,
                    sharedPadId = source,
                    onToggleSharedPad = { id -> source = if (source == id) null else id },
                    streamConfig = streamConfig,
                    streamTelemetry = streamTelemetry,
                    onUpdateStreamConfig = onUpdateStreamConfig,
                    onStartInputPassthrough = onStartInputPassthrough,
                    onStopInputPassthrough = onStopInputPassthrough,
                    activePane = activePane,
                    airMouseMode = airMouseMode,
                    onSetAirMouseMode = { airMouseMode = it },
                    activeMouseSensitivity = if (airMouseMode) airMouseSensitivity else trackpadSensitivity,
                    showPhysicalButtons = showPhysicalButtons,
                    onTogglePhysicalButtons = {
                        val next = !showPhysicalButtons
                        showPhysicalButtons = next
                        onSetShowTrackpadButtons(next)
                    },
                    onSetNaturalScroll = onSetNaturalScroll,
                    onOpenMouseTuning = { speedPanelExpanded = true },
                    onSelectGamepadStyle = selectGamepadStyle,
                    gyroEnabled = analog && settings.gamepadGyroEnabled,
                    onToggleGyro = { onSetGamepadGyro(!settings.gamepadGyroEnabled, settings.gamepadGyroSensitivity) },
                    editGamepadLayoutMode = editGamepadLayoutMode,
                    onToggleEditGamepadLayout = { editGamepadLayoutMode = !editGamepadLayoutMode },
                    onOpenGamepadCustomize = { showGamepadCustomize = true },
                    onToggleKeyboardModifiers = { onSetShowKeyboardModifiers(!settings.showKeyboardModifiers) },
                    onOpenMediaMacros = { showMediaMacrosDialog = true },
                    onOpenTerminal = { showTerminalOverlay = true },
                    onOpenShareInput = { showShareInputScreen = true }
                )

                ControlModeTabBar(
                    panes = panes,
                    activePane = activePane,
                    airMouseMode = airMouseMode,
                    keyboardMechanicalMode = keyboardMechanicalMode,
                    keyboardT9Mode = keyboardT9Mode,
                    mediaMultimediaMode = mediaMultimediaMode,
                    activeGamepadQuickSlot = activeGamepadQuickSlot,
                    gamepadQuickSlots = gamepadQuickSlots,
                    onSelectPane = { activePane = it; connectionExpanded = false },
                    onToggleAirMouse = { airMouseMode = !airMouseMode; connectionExpanded = false },
                    onSetAirMouse = { activePane = ControlPane.TRACKPAD; airMouseMode = it; connectionExpanded = false },
                    onCycleGamepadSlot = { cycleGamepadQuickSlot(); connectionExpanded = false },
                    onApplyGamepadSlot = { slot ->
                        activePane = ControlPane.GAMEPAD
                        applyGamepadQuickSlot(slot)
                        connectionExpanded = false
                    },
                    onOpenGamepadSlots = { showGamepadSlotsDialog = true; connectionExpanded = false },
                    onToggleKeyboardMode = {
                        when {
                            !keyboardMechanicalMode -> { keyboardMechanicalMode = true; keyboardT9Mode = false }
                            !keyboardT9Mode -> { keyboardT9Mode = true }
                            else -> { keyboardMechanicalMode = false; keyboardT9Mode = false }
                        }
                        connectionExpanded = false
                    },
                    onSetKeyboardMode = { mech, t9 ->
                        activePane = ControlPane.KEYBOARD
                        keyboardMechanicalMode = mech
                        keyboardT9Mode = t9
                        connectionExpanded = false
                    },
                    onToggleMediaMode = { mediaMultimediaMode = !mediaMultimediaMode; connectionExpanded = false },
                    onSetMediaMode = { activePane = ControlPane.MEDIA; mediaMultimediaMode = it; connectionExpanded = false },
                    onEnterFullScreen = {
                        val lockLandscape = activePane == ControlPane.KEYBOARD && keyboardMechanicalMode && !keyboardT9Mode
                        enteredFullScreenByRotation = false
                        fullScreenLandscapeLocked = lockLandscape
                        onFullScreenChanged(true, lockLandscape)
                    }
                )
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
                            onToggleCtrl = { ctrlHeld = !ctrlHeld },
                            onToggleAlt = { altHeld = !altHeld },
                            onToggleShift = { shiftHeld = !shiftHeld },
                            onToggleMeta = { metaHeld = !metaHeld },
                            onSendKeyWithStickyMods = ::sendKeyWithStickyMods,
                            onOpenRadialMenu = { showRadialMenu = true }
                        )
                    }

                    ControlPane.GAMEPAD -> {
                        // 100% Pinned Non-Scrollable Virtual Gamepad Stage
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            androidx.compose.runtime.CompositionLocalProvider(
                                com.example.ui.components.LocalOctagonalStickGate provides octagonalStickGate
                            ) {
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
                                gyroTarget = if (bluetooth && settings.gamepadHidProfile == HidControllerProfile.ADVANCED_GAMEPAD) settings.gamepadGyroTarget else GamepadGyroTarget.RIGHT_STICK,
                                analogTriggersEnabled = settings.gamepadAnalogTriggersEnabled &&
                                    analog &&
                                    settings.gamepadStyle != GamepadStyle.NINTENDO &&
                                    !(effectiveTransport == ControlTransport.REMOTE_DESKTOP && moonlightVPlusConfig.controllerSpoof == MoonlightControllerSpoof.SWITCH_PRO),
                                freeSticksEnabled = settings.gamepadFreeSticksEnabled,
                                abxyHoldLockEnabled = settings.gamepadAbxyHoldLockEnabled,
                                stickClickL3R3Enabled = settings.gamepadStickClickL3R3Enabled,
                                showReadouts = settings.gamepadShowReadouts,
                                controlOffsets = settings.gamepadControlOffsets,
                                editLayoutMode = editGamepadLayoutMode,
                                onEditLayoutModeChange = { editGamepadLayoutMode = it },
                                onControlOffsetsChange = onSetGamepadControlOffsets,
                                hidProfile = effectiveHidProfile,
                                geometryLayout = settings.gamepadGeometryLayout,
                                dualTouchpads = settings.gamepadGeometryLayout.dualTouchpads,
                                buttonBoxCount = settings.gamepadButtonBoxCount,
                                tapDeckLanes = settings.gamepadButtonBoxTapLanes,
                                wheelThreePedal = settings.gamepadWheelThreePedal,
                                flightHotas = settings.gamepadFlightHotas,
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
                                onSelectStyle = selectGamepadStyle,
                                onToggleGyro = { onSetGamepadGyro(!settings.gamepadGyroEnabled, settings.gamepadGyroSensitivity) },
                                onTouchpadMove = { dx, dy ->
                                    if (effectiveTransport == ControlTransport.BLUETOOTH_HID) {
                                        onHidMouseMove(dx, dy, 0)
                                    } else if (effectiveTransport == ControlTransport.SCRCPY) {
                                        onScrcpyMouseMove(dx, dy, 0)
                                    }
                                },
                                onTouchpadClick = {
                                    if (effectiveTransport == ControlTransport.BLUETOOTH_HID) {
                                        onHidMouseClick(BluetoothHidController.MOUSE_LEFT)
                                    } else if (effectiveTransport == ControlTransport.SCRCPY) {
                                        onScrcpyMouseClick(BluetoothHidController.MOUSE_LEFT)
                                    } else {
                                        gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, true)
                                        gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, false)
                                    }
                                },
                                macros = settings.gamepadMacros,
                                onOpenCustomize = { showGamepadCustomize = true },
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
                        ControlKeyboardPane(
                            isBluetoothHid = effectiveTransport == ControlTransport.BLUETOOTH_HID,
                            keyboardMechanicalMode = keyboardMechanicalMode,
                            keyboardT9Mode = keyboardT9Mode,
                            keyboardTuneExpanded = keyboardTuneExpanded,
                            mechSwitchSound = mechSwitchSound,
                            onSelectSound = { mechSwitchSound = it },
                            mechKeycapTheme = mechKeycapTheme,
                            onSelectTheme = { mechKeycapTheme = it },
                            showModifiers = settings.showKeyboardModifiers,
                            onToggleShowModifiers = onSetShowKeyboardModifiers,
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
                            onSendText = { payload ->
                                when (effectiveTransport) {
                                    ControlTransport.BLUETOOTH_HID -> onHidText(payload)
                                    ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(effectiveRdMode, "Text: $payload")
                                    ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> onAdbText(payload)
                                }
                            },
                            onRequestLandscape = {
                                fullScreenLandscapeLocked = true
                                enteredFullScreenByRotation = false
                                onFullScreenChanged(true, true)
                            },
                            onSwitchToLive = { keyboardMechanicalMode = false; keyboardT9Mode = false }
                        )
                    }

                    ControlPane.MEDIA -> {
                        ControlMediaPane(
                            transport = effectiveTransport,
                            activeRdMode = effectiveRdMode,
                            settings = settings,
                            onHidConsumerKey = onHidConsumerKey,
                            onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
                            onAdbKey = onAdbKey,
                            onSendKeyWithStickyMods = ::sendKeyWithStickyMods,
                            onExecuteMediaMacro = onExecuteMediaMacro,
                            onShowMediaMacrosDialog = { showMediaMacrosDialog = true },
                            onShowMediaQuickKeyboard = { showMediaQuickKeyboard = true },
                            onHidKeyTap = onHidKeyTap,
                            onHidMouseMove = effectiveMouseMove,
                            onHidMouseClick = effectiveMouseClick,
                            onSetHidMouseButton = effectiveSetMouseButton,
                            multimediaMode = mediaMultimediaMode,
                            pointerSpeed = multimediaPointerSpeed,
                            onPointerSpeedChange = { multimediaPointerSpeed = it },
                            scrollSpeed = multimediaScrollSpeed,
                            onScrollSpeedChange = { multimediaScrollSpeed = it },
                            tuneExpanded = mediaTuneExpanded,
                            onToggleTuneExpanded = { mediaTuneExpanded = !mediaTuneExpanded }
                        )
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

@Composable
private fun ControlModeTabBar(
    panes: List<ControlPane>,
    activePane: ControlPane,
    airMouseMode: Boolean,
    keyboardMechanicalMode: Boolean,
    keyboardT9Mode: Boolean,
    mediaMultimediaMode: Boolean,
    activeGamepadQuickSlot: com.example.ui.components.GamepadQuickSlot,
    gamepadQuickSlots: List<com.example.ui.components.GamepadQuickSlot>,
    onSelectPane: (ControlPane) -> Unit,
    onToggleAirMouse: () -> Unit,
    onSetAirMouse: (Boolean) -> Unit,
    onCycleGamepadSlot: () -> Unit,
    onApplyGamepadSlot: (com.example.ui.components.GamepadQuickSlot) -> Unit,
    onOpenGamepadSlots: () -> Unit,
    onToggleKeyboardMode: () -> Unit,
    onSetKeyboardMode: (mechanical: Boolean, t9: Boolean) -> Unit,
    onToggleMediaMode: () -> Unit,
    onSetMediaMode: (Boolean) -> Unit,
    onEnterFullScreen: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        panes.forEach { pane ->
            val selected = activePane == pane
            val paneIcon = when {
                pane == ControlPane.TRACKPAD && selected ->
                    if (airMouseMode) Icons.Filled.Mouse else Icons.Filled.Touchpad
                else -> pane.icon
            }
            val paneLabel = when {
                pane == ControlPane.TRACKPAD && selected -> stringResource(
                    if (airMouseMode) R.string.control_mode_air_mouse else R.string.control_mode_trackpad
                )
                pane == ControlPane.GAMEPAD && selected -> activeGamepadQuickSlot.shortLabel
                pane == ControlPane.KEYBOARD && selected -> when {
                    keyboardMechanicalMode && keyboardT9Mode -> "T9"
                    keyboardMechanicalMode -> "Mechanical"
                    else -> "Live"
                }
                pane == ControlPane.MEDIA && selected -> if (mediaMultimediaMode) "Multimedia" else "Remote"
                else -> stringResource(pane.labelRes)
            }
            val paneStripChoices = when (pane) {
                ControlPane.TRACKPAD -> listOf(
                    com.example.ui.components.StripChoice("trackpad", "Trackpad", !airMouseMode && selected, Icons.Filled.Touchpad) {
                        onSetAirMouse(false)
                    },
                    com.example.ui.components.StripChoice("air_mouse", "Air Mouse", airMouseMode && selected, Icons.Filled.Mouse) {
                        onSetAirMouse(true)
                    }
                )
                ControlPane.GAMEPAD -> gamepadQuickSlots.map { slot ->
                    com.example.ui.components.StripChoice(
                        id = "slot_${slot.id}",
                        label = slot.shortLabel,
                        selected = selected && activeGamepadQuickSlot == slot,
                        icon = Icons.Filled.SportsEsports
                    ) { onApplyGamepadSlot(slot) }
                } + com.example.ui.components.StripChoice(
                    id = "edit_gamepad_slots",
                    label = "Slots…",
                    selected = false,
                    icon = Icons.Filled.Tune
                ) { onOpenGamepadSlots() }
                ControlPane.KEYBOARD -> listOf(
                    com.example.ui.components.StripChoice("live", "Live", !keyboardMechanicalMode && selected, Icons.Filled.Keyboard) {
                        onSetKeyboardMode(false, false)
                    },
                    com.example.ui.components.StripChoice("mechanical", "Mechanical", keyboardMechanicalMode && !keyboardT9Mode && selected, Icons.Filled.Keyboard) {
                        onSetKeyboardMode(true, false)
                    },
                    com.example.ui.components.StripChoice("t9", "T9", keyboardMechanicalMode && keyboardT9Mode && selected, Icons.Filled.Keyboard) {
                        onSetKeyboardMode(true, true)
                    }
                )
                ControlPane.MEDIA -> listOf(
                    com.example.ui.components.StripChoice("remote", "Remote", !mediaMultimediaMode && selected, Icons.Filled.PlayCircle) {
                        onSetMediaMode(false)
                    },
                    com.example.ui.components.StripChoice("multimedia", "Multimedia", mediaMultimediaMode && selected, Icons.Filled.PlayCircle) {
                        onSetMediaMode(true)
                    }
                )
            }
            com.example.ui.components.TapCycleStripSurface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                stripChoices = paneStripChoices,
                popupAlignment = Alignment.BottomCenter,
                popupOffset = androidx.compose.ui.unit.IntOffset(0, -148),
                fillSurfaceWidth = true,
                onClick = {
                    if (selected) {
                        when (pane) {
                            ControlPane.TRACKPAD -> onToggleAirMouse()
                            ControlPane.GAMEPAD -> onCycleGamepadSlot()
                            ControlPane.KEYBOARD -> onToggleKeyboardMode()
                            ControlPane.MEDIA -> onToggleMediaMode()
                        }
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } else {
                        onSelectPane(pane)
                    }
                },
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
                        imageVector = paneIcon,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = paneLabel,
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
        Surface(
            onClick = onEnterFullScreen,
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("control_fullscreen_toggle_btn")
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                val isMechLandscapeFullscreen = activePane == ControlPane.KEYBOARD && keyboardMechanicalMode && !keyboardT9Mode
                Icon(
                    imageVector = if (isMechLandscapeFullscreen) Icons.Filled.StayCurrentLandscape else Icons.Filled.Fullscreen,
                    contentDescription = if (isMechLandscapeFullscreen) "Enter full screen landscape keyboard" else "Enter full screen control",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}


