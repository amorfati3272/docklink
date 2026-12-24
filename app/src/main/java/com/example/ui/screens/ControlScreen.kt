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

internal typealias ShareInputTarget = com.example.ui.ShareInputTarget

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
    shareInputState: com.example.ui.ShareInputSessionState = com.example.ui.ShareInputSessionState(),
    settings: DockSettings,
    hidState: BluetoothHidState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    streamConfig: StreamConfig,
    streamTelemetry: StreamTelemetry,
    dsuServerStatus: DsuServerStatus = DsuServerStatus(),
    moonlightSessionState: MoonlightSessionState = MoonlightSessionState(),
    moonlightVPlusConfig: MoonlightVPlusConfig = MoonlightVPlusConfig(),
    vncSessionState: VncSessionState = VncSessionState(),
    sunshineHost: String = "",
    enabledRemoteDesktopModes: List<RemoteMode> = listOf(
        RemoteMode.MOONLIGHT,
        RemoteMode.VNC,
        RemoteMode.RDP,
        RemoteMode.CHROME_REMOTE,
        RemoteMode.STEAM_REMOTE
    ),
    openSharePaneInitially: Boolean = false,
    initialControlMode: String? = null,
    isFullScreen: Boolean = false,
    terminalLines: List<String> = emptyList(),
    termuxInstalled: Boolean = false,
    callbacks: ControlScreenCallbacks
) {
    val onUpdateStreamConfig = callbacks.onUpdateStreamConfig
    val onStartInputPassthrough = callbacks.onStartInputPassthrough
    val onStopInputPassthrough = callbacks.onStopInputPassthrough
    val onEnableHid = callbacks.onEnableHid
    val onMakeDiscoverable = callbacks.onMakeDiscoverable
    val onRefreshHosts = callbacks.onRefreshHosts
    val onConnectHost = callbacks.onConnectHost
    val onDisconnectHost = callbacks.onDisconnectHost
    val onReleaseAllHidInputs = callbacks.onReleaseAllHidInputs
    val onSetTrackpadSensitivity = callbacks.onSetTrackpadSensitivity
    val onSetAirMouseSensitivity = callbacks.onSetAirMouseSensitivity
    val onSetNaturalScroll = callbacks.onSetNaturalScroll
    val onSetShowTrackpadButtons = callbacks.onSetShowTrackpadButtons
    val onSetAmoledFullScreen = callbacks.onSetAmoledFullScreen
    val onHidMouseMove = callbacks.onHidMouseMove
    val onSetHidMouseButton = callbacks.onSetHidMouseButton
    val onHidMouseClick = callbacks.onHidMouseClick
    val onHidZoomWheel = callbacks.onHidZoomWheel
    val onHidKeyTap = callbacks.onHidKeyTap
    val onHidText = callbacks.onHidText
    val onHidConsumerKey = callbacks.onHidConsumerKey
    val onHidGamepadReport = callbacks.onHidGamepadReport
    val onHidGamepadReport16 = callbacks.onHidGamepadReport16
    val onHidWheelReport = callbacks.onHidWheelReport
    val onHidFlightReport = callbacks.onHidFlightReport
    val onHidMotionReport = callbacks.onHidMotionReport
    val onHidButtonBoxReport = callbacks.onHidButtonBoxReport
    val onHidAdvancedExtras = callbacks.onHidAdvancedExtras
    val onHidAdvancedGyroAxes = callbacks.onHidAdvancedGyroAxes
    val onUpdateDsuGamepadState = callbacks.onUpdateDsuGamepadState
    val onResetHidGamepad = callbacks.onResetHidGamepad
    val onAdbTap = callbacks.onAdbTap
    val onAdbSwipe = callbacks.onAdbSwipe
    val onAdbKey = callbacks.onAdbKey
    val onAdbKeyAction = callbacks.onAdbKeyAction
    val onAdbText = callbacks.onAdbText
    val onSetGamepadAppearance = callbacks.onSetGamepadAppearance
    val onSetGamepadVibrationIntensity = callbacks.onSetGamepadVibrationIntensity
    val onTestGamepadVibration = callbacks.onTestGamepadVibration
    val onSetGamepadStyle = callbacks.onSetGamepadStyle
    val onSetGamepadGyro = callbacks.onSetGamepadGyro
    val onSetGamepadGyroTarget = callbacks.onSetGamepadGyroTarget
    val onSetGamepadAnalogTriggers = callbacks.onSetGamepadAnalogTriggers
    val onSetGamepadDigitalTriggerButtons = callbacks.onSetGamepadDigitalTriggerButtons
    val onSetGamepadReportIntervalMs = callbacks.onSetGamepadReportIntervalMs
    val onSetGamepadFreeSticks = callbacks.onSetGamepadFreeSticks
    val onSetGamepadAbxyHoldLock = callbacks.onSetGamepadAbxyHoldLock
    val onSetGamepadStickClickL3R3 = callbacks.onSetGamepadStickClickL3R3
    val onSetGamepadDsuServerEnabled = callbacks.onSetGamepadDsuServerEnabled
    val onSetGamepadHidProfile = callbacks.onSetGamepadHidProfile
    val onSetGamepadButtonBoxCount = callbacks.onSetGamepadButtonBoxCount
    val onSetGamepadButtonBoxLabel = callbacks.onSetGamepadButtonBoxLabel
    val onSetGamepadShowReadouts = callbacks.onSetGamepadShowReadouts
    val onSetGamepadControlOffsets = callbacks.onSetGamepadControlOffsets
    val onApplyGamepadGenrePreset = callbacks.onApplyGamepadGenrePreset
    val onSetGamepadGeometryLayout = callbacks.onSetGamepadGeometryLayout
    val onSaveGamepadSpecialistSubModes = callbacks.onSaveGamepadSpecialistSubModes
    val onSetGamepadLayoutConfig = callbacks.onSetGamepadLayoutConfig
    val onAddGamepadMacro = callbacks.onAddGamepadMacro
    val onRenameGamepadMacro = callbacks.onRenameGamepadMacro
    val onToggleGamepadMacroTurbo = callbacks.onToggleGamepadMacroTurbo
    val onDeleteGamepadMacro = callbacks.onDeleteGamepadMacro
    val onUpdateMoonlightVPlusConfig = callbacks.onUpdateMoonlightVPlusConfig
    val onDispatchRemoteDesktopInput = callbacks.onDispatchRemoteDesktopInput
    val onOpenRemoteDesktopTab = callbacks.onOpenRemoteDesktopTab
    val onResetGamepadCustomization = callbacks.onResetGamepadCustomization
    val onExecuteMediaMacro = callbacks.onExecuteMediaMacro
    val onAddMediaMacro = callbacks.onAddMediaMacro
    val onUpdateMediaMacro = callbacks.onUpdateMediaMacro
    val onDeleteMediaMacro = callbacks.onDeleteMediaMacro
    val onResetMediaMacros = callbacks.onResetMediaMacros
    val onSetShowKeyboardModifiers = callbacks.onSetShowKeyboardModifiers
    val onSetVolumeKeyClickMode = callbacks.onSetVolumeKeyClickMode
    val onSetTrackpadAccelCurve = callbacks.onSetTrackpadAccelCurve
    val onConsumedInitialPane = callbacks.onConsumedInitialPane
    val onConsumedInitialControlMode = callbacks.onConsumedInitialControlMode
    val onVolumeMouseHandlerChanged = callbacks.onVolumeMouseHandlerChanged
    val onFullScreenChanged = callbacks.onFullScreenChanged
    val onRunTerminalCommand = callbacks.onRunTerminalCommand
    val onOpenTermux = callbacks.onOpenTermux
    val onConnectScrcpyControl = callbacks.onConnectScrcpyControl
    val onScrcpyMouseMove = callbacks.onScrcpyMouseMove
    val onSetScrcpyMouseButton = callbacks.onSetScrcpyMouseButton
    val onScrcpyMouseClick = callbacks.onScrcpyMouseClick
    val onScrcpyExpandNotifs = callbacks.onScrcpyExpandNotifs
    val onScrcpyRotate = callbacks.onScrcpyRotate
    val onScrcpyBackOrWake = callbacks.onScrcpyBackOrWake
    val onAutoReconnectHid = callbacks.onAutoReconnectHid
    val onOpenBluetoothSettings = callbacks.onOpenBluetoothSettings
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
    var keyboardNumpadMode by remember { mutableStateOf(false) }
    var t9Language by rememberSaveable {
        val sysLang = java.util.Locale.getDefault().language.lowercase()
        mutableStateOf(
            when (sysLang) {
                "tr" -> com.example.ui.components.T9Language.TR
                "de" -> com.example.ui.components.T9Language.DE
                "es" -> com.example.ui.components.T9Language.ES
                "fr" -> com.example.ui.components.T9Language.FR
                "ja" -> com.example.ui.components.T9Language.JA
                else -> com.example.ui.components.T9Language.EN
            }
        )
    }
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
    val shareTarget = availableShareTargets.firstOrNull { it == shareInputState.target }
        ?: availableShareTargets.firstOrNull()
        ?: ShareInputTarget.ADB_UHID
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

    var ctrlHeld by remember { mutableStateOf(false) }
    var altHeld by remember { mutableStateOf(false) }
    var shiftHeld by remember { mutableStateOf(false) }
    var metaHeld by remember { mutableStateOf(false) }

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
    val padDevices = shareInputState.availablePads.ifEmpty { physicalPads?.devices.orEmpty() }
    val source = shareInputState.selectedPadId
    val sharing = isPhysicalGamepadSharingActive(
        transport = if (showShareInputScreen || source != null || shareInputState.isRoutingActive) ControlTransport.SHARE_INPUT else transport,
        canShare = canShare,
        selectedPadId = source,
        selectedTarget = selectedTarget
    )
    val latestTransport by rememberUpdatedState(effectiveTransport)
    val latestOnHidMove by rememberUpdatedState(onHidMouseMove)
    val latestOnHidClick by rememberUpdatedState(onHidMouseClick)
    val latestOnSetHidBtn by rememberUpdatedState(onSetHidMouseButton)
    val latestOnScrcpyMove by rememberUpdatedState(onScrcpyMouseMove)
    val latestOnScrcpyClick by rememberUpdatedState(onScrcpyMouseClick)
    val latestOnSetScrcpyBtn by rememberUpdatedState(onSetScrcpyMouseButton)
    val latestActiveRdMode by rememberUpdatedState(effectiveRdMode)
    val latestOnDispatchRdInput by rememberUpdatedState(onDispatchRemoteDesktopInput)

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

    ControlRotationAndSensorEffects(
        activePane = activePane,
        airMouseMode = airMouseMode,
        isFullScreen = isFullScreen,
        lastObservedLandscape = lastObservedLandscape,
        onLastObservedLandscapeChange = { lastObservedLandscape = it },
        enteredFullScreenByRotation = enteredFullScreenByRotation,
        onEnteredFullScreenByRotationChange = { enteredFullScreenByRotation = it },
        onFullScreenLandscapeLockedChange = { fullScreenLandscapeLocked = it },
        onFullScreenChanged = onFullScreenChanged,
        sensorController = sensorController,
        airMouseSensitivity = airMouseSensitivity,
        settings = settings,
        effectiveTransport = effectiveTransport,
        effectiveRdMode = effectiveRdMode,
        onReleaseAllHidInputs = onReleaseAllHidInputs,
        onResetTrackpadHoldState = {
            dragLocked = false
            longPressHeld = false
            touchpadLeftHeld = false
            airMouseLeftHeld = false
            volumeLeftPressed = false
            volumeRightPressed = false
        },
        onHidMouseClick = onHidMouseClick,
        onSetHidMouseButton = onSetHidMouseButton,
        onScrcpyMouseClick = onScrcpyMouseClick,
        onSetScrcpyMouseButton = onSetScrcpyMouseButton,
        onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
        onVolumeLeftPressedChange = { volumeLeftPressed = it },
        onVolumeRightPressedChange = { volumeRightPressed = it },
        onAirMouseLeftHeldChange = { airMouseLeftHeld = it },
        onVolumeMouseHandlerChanged = onVolumeMouseHandlerChanged
    )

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

    ControlDialogsHost(
        context = context,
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
        effectiveTransport = effectiveTransport,
        effectiveRdMode = effectiveRdMode,
        onHidText = onHidText,
        onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
        onAdbText = onAdbText,
        onSendKeyWithStickyMods = ::sendKeyWithStickyMods,
        showRadialMenu = showRadialMenu,
        onDismissRadialMenu = { showRadialMenu = false },
        octagonalStickGate = octagonalStickGate,
        onToggleOctagonalStickGate = { octagonalStickGate = !octagonalStickGate },
        onHidKeyTap = onHidKeyTap,
        onAdbKey = onAdbKey,
        showGamepadSlotsDialog = showGamepadSlotsDialog,
        gamepadQuickSlots = gamepadQuickSlots,
        onSaveGamepadQuickSlots = { gamepadQuickSlots = it },
        onDismissGamepadSlotsDialog = { showGamepadSlotsDialog = false }
    )

    if (showShareInputScreen) {
        val targetEndpointLabel = when (shareTarget) {
            ShareInputTarget.BLUETOOTH_HID -> hidState.connectedHostName ?: hidState.connectedHostAddress
            ShareInputTarget.MOONLIGHT -> if (moonlightSessionState.enetConnected) sunshineHost else null
            ShareInputTarget.ADB_UHID -> connectedEndpoint
        }
        ShareInputScreen(
            availableShareTargets = availableShareTargets,
            shareTarget = shareTarget,
            onSelectShareTarget = { callbacks.onSelectShareInputTarget(it) },
            targetEndpointLabel = targetEndpointLabel,
            targetConnected = selectedTarget != null,
            uhidShareActive = streamTelemetry.isStreaming && streamTelemetry.transportLabel.startsWith("UHID Share"),
            padDevices = padDevices,
            sharedPadId = source,
            onToggleSharedPad = { id -> callbacks.onToggleShareInputPad(id) },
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
        ControlFullScreenStage(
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
            amoledBlack = amoledBlack,
            fullScreenLandscapeLocked = fullScreenLandscapeLocked,
            editGamepadLayoutMode = editGamepadLayoutMode,
            onEditGamepadLayoutModeChange = { editGamepadLayoutMode = it },
            onSetGamepadControlOffsets = onSetGamepadControlOffsets,
            onRenameButtonBoxLabel = onSetGamepadButtonBoxLabel,
            onHidWheelReport = onHidWheelReport,
            onHidFlightReport = onHidFlightReport,
            onHidMotionReport = onHidMotionReport,
            onHidButtonBoxReport = onHidButtonBoxReport,
            onHidAdvancedExtras = onHidAdvancedExtras,
            onHidAdvancedGyroAxes = onHidAdvancedGyroAxes,
            onResetHidGamepad = onResetHidGamepad,
            onCycleStyle = cycleGamepadStyle,
            onSetGamepadGyro = onSetGamepadGyro,
            onHidMouseMove = onHidMouseMove,
            onHidMouseClick = onHidMouseClick,
            onShowGamepadCustomize = { showGamepadCustomize = true },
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
            onExitFullScreen = {
                enteredFullScreenByRotation = false
                fullScreenLandscapeLocked = false
                onFullScreenChanged(false, false)
            },
            onRequestLandscape = {
                fullScreenLandscapeLocked = true
                enteredFullScreenByRotation = false
                onFullScreenChanged(true, true)
            },
            airMouseMode = airMouseMode,
            airMouseLeftHeld = airMouseLeftHeld,
            trackpadSensitivity = trackpadSensitivity,
            dragLocked = dragLocked,
            sensorController = sensorController,
            effectiveMouseMove = effectiveMouseMove,
            effectiveMouseClick = effectiveMouseClick,
            effectiveSetMouseButton = effectiveSetMouseButton,
            effectiveZoomWheel = effectiveZoomWheel,
            onAdbTap = onAdbTap,
            onAdbSwipe = onAdbSwipe,
            onSetShowKeyboardModifiers = onSetShowKeyboardModifiers,
            onHidText = onHidText,
            onAdbText = onAdbText,
            onHidKeyTap = onHidKeyTap,
            onAdbKey = onAdbKey,
            onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
            keyboardMechanicalMode = keyboardMechanicalMode,
            onKeyboardMechanicalModeChange = {
                keyboardMechanicalMode = it
                if (!it) {
                    keyboardT9Mode = false
                    keyboardNumpadMode = false
                }
            },
            keyboardT9Mode = keyboardT9Mode,
            keyboardNumpadMode = keyboardNumpadMode,
            onSelectKeyboardMode = { mode ->
                keyboardMechanicalMode = mode != com.example.ui.components.DockKeyboardMode.LIVE
                keyboardT9Mode = mode == com.example.ui.components.DockKeyboardMode.T9
                keyboardNumpadMode = mode == com.example.ui.components.DockKeyboardMode.NUMPAD
            },
            t9Language = t9Language,
            onT9LanguageChange = { t9Language = it },
            mechSwitchSound = mechSwitchSound,
            onMechSwitchSoundChange = { mechSwitchSound = it },
            mechKeycapTheme = mechKeycapTheme,
            onMechKeycapThemeChange = { mechKeycapTheme = it },
            onHidConsumerKey = onHidConsumerKey,
            onSendKeyWithStickyMods = ::sendKeyWithStickyMods,
            onExecuteMediaMacro = onExecuteMediaMacro,
            onShowMediaMacrosDialog = { showMediaMacrosDialog = true },
            onShowMediaQuickKeyboard = { showMediaQuickKeyboard = true },
            mediaMultimediaMode = mediaMultimediaMode,
            multimediaPointerSpeed = multimediaPointerSpeed,
            onMultimediaPointerSpeedChange = { multimediaPointerSpeed = it },
            multimediaScrollSpeed = multimediaScrollSpeed,
            onMultimediaScrollSpeedChange = { multimediaScrollSpeed = it },
            mediaTuneExpanded = mediaTuneExpanded,
            onToggleMediaTuneExpanded = { mediaTuneExpanded = !mediaTuneExpanded }
        )
        return
    }

    var speedPanelExpanded by remember { mutableStateOf(false) }

    ControlMainDeckShell(
        transport = transport,
        availableTransports = availableTransports,
        onSelectTransport = { selected ->
            transport = selected
            if (selected == ControlTransport.SHARE_INPUT && source == null) {
                connectionExpanded = true
            }
        },
        connectionExpanded = connectionExpanded,
        onConnectionExpandedChange = { connectionExpanded = it },
        activePane = activePane,
        panes = panes,
        onSelectPane = { activePane = it },
        availableRdModes = availableRdModes,
        effectiveRdMode = effectiveRdMode,
        onSelectRdModeId = { selectedRdModeId = it },
        onOpenRemoteDesktopTab = onOpenRemoteDesktopTab,
        effectiveTransport = effectiveTransport,
        effectiveHidProfile = effectiveHidProfile,
        bluetooth = bluetooth,
        analog = analog,
        useRelativeMouse = useRelativeMouse,
        settings = settings,
        moonlightVPlusConfig = moonlightVPlusConfig,
        moonlightSessionState = moonlightSessionState,
        vncSessionState = vncSessionState,
        sunshineHost = sunshineHost,
        dsuServerStatus = dsuServerStatus,
        hidState = hidState,
        adbState = adbState,
        connectedEndpoint = connectedEndpoint,
        availableShareTargets = availableShareTargets,
        shareTarget = shareTarget,
        onSelectShareTarget = { callbacks.onSelectShareInputTarget(it) },
        selectedTarget = selectedTarget,
        sharing = sharing,
        padDevices = padDevices,
        source = source,
        onToggleSharedPad = { id -> callbacks.onToggleShareInputPad(id) },
        streamConfig = streamConfig,
        streamTelemetry = streamTelemetry,
        onUpdateStreamConfig = onUpdateStreamConfig,
        onStartInputPassthrough = onStartInputPassthrough,
        onStopInputPassthrough = onStopInputPassthrough,
        gamepadState = gamepadState,
        octagonalStickGate = octagonalStickGate,
        editGamepadLayoutMode = editGamepadLayoutMode,
        onEditGamepadLayoutModeChange = { editGamepadLayoutMode = it },
        onSetGamepadControlOffsets = onSetGamepadControlOffsets,
        onRenameButtonBoxLabel = onSetGamepadButtonBoxLabel,
        onHidWheelReport = onHidWheelReport,
        onHidFlightReport = onHidFlightReport,
        onHidMotionReport = onHidMotionReport,
        onHidButtonBoxReport = onHidButtonBoxReport,
        onHidAdvancedExtras = onHidAdvancedExtras,
        onHidAdvancedGyroAxes = onHidAdvancedGyroAxes,
        onResetHidGamepad = onResetHidGamepad,
        cycleGamepadStyle = cycleGamepadStyle,
        selectGamepadStyle = selectGamepadStyle,
        onSetGamepadGyro = onSetGamepadGyro,
        onShowGamepadCustomize = { showGamepadCustomize = true },
        activeGamepadQuickSlot = activeGamepadQuickSlot,
        gamepadQuickSlots = gamepadQuickSlots,
        onCycleGamepadSlot = cycleGamepadQuickSlot,
        onApplyGamepadSlot = applyGamepadQuickSlot,
        onOpenGamepadSlots = { showGamepadSlotsDialog = true },
        airMouseMode = airMouseMode,
        onAirMouseModeChange = { airMouseMode = it },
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
        onSpeedPanelExpandedChange = { speedPanelExpanded = it },
        showPhysicalButtons = showPhysicalButtons,
        onTogglePhysicalButtons = {
            val next = !showPhysicalButtons
            showPhysicalButtons = next
            onSetShowTrackpadButtons(next)
        },
        onSetNaturalScroll = onSetNaturalScroll,
        onSetVolumeKeyClickMode = onSetVolumeKeyClickMode,
        onSetTrackpadAccelCurve = onSetTrackpadAccelCurve,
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
        effectiveMouseMove = effectiveMouseMove,
        effectiveMouseClick = effectiveMouseClick,
        effectiveSetMouseButton = effectiveSetMouseButton,
        effectiveZoomWheel = effectiveZoomWheel,
        onHidMouseMove = onHidMouseMove,
        onHidMouseClick = onHidMouseClick,
        onScrcpyMouseMove = onScrcpyMouseMove,
        onScrcpyMouseClick = onScrcpyMouseClick,
        onAdbTap = onAdbTap,
        onAdbSwipe = onAdbSwipe,
        onAdbKey = onAdbKey,
        onAdbText = onAdbText,
        ctrlHeld = ctrlHeld,
        altHeld = altHeld,
        shiftHeld = shiftHeld,
        metaHeld = metaHeld,
        onToggleCtrl = { ctrlHeld = !ctrlHeld },
        onToggleAlt = { altHeld = !altHeld },
        onToggleShift = { shiftHeld = !shiftHeld },
        onToggleMeta = { metaHeld = !metaHeld },
        onSendKeyWithStickyMods = ::sendKeyWithStickyMods,
        onOpenRadialMenu = { showRadialMenu = true },
        keyboardMechanicalMode = keyboardMechanicalMode,
        keyboardT9Mode = keyboardT9Mode,
        keyboardNumpadMode = keyboardNumpadMode,
        onToggleKeyboardMode = {
            when {
                !keyboardMechanicalMode -> { keyboardMechanicalMode = true; keyboardNumpadMode = false; keyboardT9Mode = false }
                !keyboardNumpadMode && !keyboardT9Mode -> { keyboardNumpadMode = true; keyboardT9Mode = false }
                keyboardNumpadMode -> { keyboardNumpadMode = false; keyboardT9Mode = true }
                else -> { keyboardMechanicalMode = false; keyboardNumpadMode = false; keyboardT9Mode = false }
            }
        },
        onSelectKeyboardMode = { mode ->
            keyboardMechanicalMode = mode != com.example.ui.components.DockKeyboardMode.LIVE
            keyboardNumpadMode = mode == com.example.ui.components.DockKeyboardMode.NUMPAD
            keyboardT9Mode = mode == com.example.ui.components.DockKeyboardMode.T9
        },
        t9Language = t9Language,
        onSelectT9Language = { t9Language = it },
        keyboardTuneExpanded = keyboardTuneExpanded,
        onToggleKeyboardTuneExpanded = { keyboardTuneExpanded = !keyboardTuneExpanded },
        mechSwitchSound = mechSwitchSound,
        onSelectSound = { mechSwitchSound = it },
        mechKeycapTheme = mechKeycapTheme,
        onSelectTheme = { mechKeycapTheme = it },
        onSetShowKeyboardModifiers = onSetShowKeyboardModifiers,
        onHidKeyTap = onHidKeyTap,
        onHidText = onHidText,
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
        onEnterFullScreen = {
            val lockLandscape = activePane == ControlPane.KEYBOARD &&
                keyboardMechanicalMode && !keyboardT9Mode && !keyboardNumpadMode
            enteredFullScreenByRotation = false
            fullScreenLandscapeLocked = lockLandscape
            onFullScreenChanged(true, lockLandscape)
        },
        onRequestLandscape = {
            fullScreenLandscapeLocked = true
            enteredFullScreenByRotation = false
            onFullScreenChanged(true, true)
        },
        onHidConsumerKey = onHidConsumerKey,
        onExecuteMediaMacro = onExecuteMediaMacro,
        onShowMediaMacrosDialog = { showMediaMacrosDialog = true },
        onShowMediaQuickKeyboard = { showMediaQuickKeyboard = true },
        mediaMultimediaMode = mediaMultimediaMode,
        onSetMediaMode = { mediaMultimediaMode = it },
        multimediaPointerSpeed = multimediaPointerSpeed,
        onMultimediaPointerSpeedChange = { multimediaPointerSpeed = it },
        multimediaScrollSpeed = multimediaScrollSpeed,
        onMultimediaScrollSpeedChange = { multimediaScrollSpeed = it },
        mediaTuneExpanded = mediaTuneExpanded,
        onToggleMediaTuneExpanded = { mediaTuneExpanded = !mediaTuneExpanded },
        showTerminalOverlay = showTerminalOverlay,
        onShowTerminalOverlayChange = { showTerminalOverlay = it },
        terminalLines = terminalLines,
        termuxInstalled = termuxInstalled,
        onRunTerminalCommand = onRunTerminalCommand,
        onOpenTermux = onOpenTermux,
        onOpenShareInput = { showShareInputScreen = true }
    )
}

@Composable
internal fun ControlModeTabBar(
    panes: List<ControlPane>,
    activePane: ControlPane,
    airMouseMode: Boolean,
    keyboardMechanicalMode: Boolean,
    keyboardT9Mode: Boolean,
    keyboardNumpadMode: Boolean = false,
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
    onSetKeyboardMode: (com.example.ui.components.DockKeyboardMode) -> Unit,
    onToggleMediaMode: () -> Unit,
    onSetMediaMode: (Boolean) -> Unit,
    onEnterFullScreen: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val trackpadLabel = stringResource(R.string.control_mode_trackpad)
    val airMouseLabel = stringResource(R.string.control_mode_air_mouse)
    val liveLabel = stringResource(R.string.control_mode_live)
    val mechanicalLabel = stringResource(R.string.control_mode_mechanical)
    val numpadLabel = stringResource(R.string.control_mode_numpad)
    val t9Label = stringResource(R.string.control_mode_t9)
    val remoteLabel = stringResource(R.string.control_mode_remote)
    val multimediaLabel = stringResource(R.string.control_mode_multimedia)
    val slotsMoreLabel = stringResource(R.string.control_slots_more)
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
                pane == ControlPane.TRACKPAD && selected ->
                    if (airMouseMode) airMouseLabel else trackpadLabel
                pane == ControlPane.GAMEPAD && selected -> activeGamepadQuickSlot.shortLabel
                pane == ControlPane.KEYBOARD && selected -> when {
                    keyboardMechanicalMode && keyboardT9Mode -> t9Label
                    keyboardMechanicalMode && keyboardNumpadMode -> numpadLabel
                    keyboardMechanicalMode -> mechanicalLabel
                    else -> liveLabel
                }
                pane == ControlPane.MEDIA && selected -> if (mediaMultimediaMode) multimediaLabel else remoteLabel
                else -> stringResource(pane.labelRes)
            }
            val paneStripChoices = when (pane) {
                ControlPane.TRACKPAD -> listOf(
                    com.example.ui.components.StripChoice("trackpad", trackpadLabel, !airMouseMode && selected, Icons.Filled.Touchpad) {
                        onSetAirMouse(false)
                    },
                    com.example.ui.components.StripChoice("air_mouse", airMouseLabel, airMouseMode && selected, Icons.Filled.Mouse) {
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
                    label = slotsMoreLabel,
                    selected = false,
                    icon = Icons.Filled.Tune
                ) { onOpenGamepadSlots() }
                ControlPane.KEYBOARD -> listOf(
                    com.example.ui.components.StripChoice("live", liveLabel, !keyboardMechanicalMode && selected, Icons.Filled.Keyboard) {
                        onSetKeyboardMode(com.example.ui.components.DockKeyboardMode.LIVE)
                    },
                    com.example.ui.components.StripChoice("mechanical", mechanicalLabel, keyboardMechanicalMode && !keyboardT9Mode && !keyboardNumpadMode && selected, Icons.Filled.Keyboard) {
                        onSetKeyboardMode(com.example.ui.components.DockKeyboardMode.MECHANICAL)
                    },
                    com.example.ui.components.StripChoice("numpad", numpadLabel, keyboardMechanicalMode && keyboardNumpadMode && selected, Icons.Filled.Keyboard) {
                        onSetKeyboardMode(com.example.ui.components.DockKeyboardMode.NUMPAD)
                    },
                    com.example.ui.components.StripChoice("t9", t9Label, keyboardMechanicalMode && keyboardT9Mode && selected, Icons.Filled.Keyboard) {
                        onSetKeyboardMode(com.example.ui.components.DockKeyboardMode.T9)
                    }
                )
                ControlPane.MEDIA -> listOf(
                    com.example.ui.components.StripChoice("remote", remoteLabel, !mediaMultimediaMode && selected, Icons.Filled.PlayCircle) {
                        onSetMediaMode(false)
                    },
                    com.example.ui.components.StripChoice("multimedia", multimediaLabel, mediaMultimediaMode && selected, Icons.Filled.PlayCircle) {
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
                val isMechLandscapeFullscreen = activePane == ControlPane.KEYBOARD &&
                    keyboardMechanicalMode && !keyboardT9Mode && !keyboardNumpadMode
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


