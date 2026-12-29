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
import androidx.compose.ui.unit.sp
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
import com.example.core.rdp.FreeRdpSessionState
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
import com.example.ui.icons.filled.ViewCarousel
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
    freeRdpSessionState: FreeRdpSessionState = FreeRdpSessionState(),
    deskflowConnected: Boolean = false,
    deskflowStatusDetail: String = "",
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
    val onAdbKeyWithMeta = callbacks.onAdbKeyWithMeta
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
    val onOpenConnectionHub = callbacks.onOpenConnectionHub
    var showTerminalOverlay by rememberSaveable { mutableStateOf(false) }
    var selectedRdModeId by rememberSaveable { mutableStateOf(RemoteMode.MOONLIGHT.id) }
    val availableRdModes = remember(enabledRemoteDesktopModes) {
        listOf(RemoteMode.VNC, RemoteMode.MOONLIGHT, RemoteMode.RDP, RemoteMode.DESKFLOW)
            .filter { it in enabledRemoteDesktopModes }
    }
    val activeRdMode = remember(selectedRdModeId, availableRdModes) {
        availableRdModes.firstOrNull { it.id == selectedRdModeId } ?: availableRdModes.firstOrNull() ?: RemoteMode.VNC
    }
    var transport by rememberSaveable {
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
    var showShareInputScreen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(settings.controlDeckTransportScope) {
        if (!openSharePaneInitially && initialControlMode != "passthrough" && !showShareInputScreen) {
            when (settings.controlDeckTransportScope) {
                ControlDeckTransportScope.ALL -> if (transport != ControlTransport.SHARE_INPUT) transport = ControlTransport.ALL
                ControlDeckTransportScope.ADB_CONTROL -> if (transport != ControlTransport.SHARE_INPUT) transport = ControlTransport.SCRCPY
                ControlDeckTransportScope.BT_CONTROL -> if (transport != ControlTransport.SHARE_INPUT) transport = ControlTransport.BLUETOOTH_HID
                ControlDeckTransportScope.MOONLIGHT_CONTROL -> if (transport != ControlTransport.SHARE_INPUT) transport = ControlTransport.REMOTE_DESKTOP
            }
        }
    }
    val context = LocalContext.current
    val dock = context.applicationContext as? com.example.DockLinkApplication
    var mouseLayout by remember { mutableStateOf(com.example.ui.components.loadMouseLayoutVariant(context)) }
    var lastTouchpadLayout by remember { mutableStateOf(com.example.ui.components.loadLastTouchpadVariant(context)) }
    var keyboardLayout by remember { mutableStateOf(com.example.ui.components.loadKeyboardLayoutVariant(context)) }
    var mediaLayout by remember { mutableStateOf(com.example.ui.components.loadMediaLayoutVariant(context)) }
    var keyboardQuickSlots by remember { mutableStateOf(com.example.ui.components.loadKeyboardQuickSlots(context)) }
    var mediaQuickSlots by remember { mutableStateOf(com.example.ui.components.loadMediaQuickSlots(context)) }
    var mouseQuickSlots by remember { mutableStateOf(com.example.ui.components.loadMouseQuickSlots(context)) }
    var touchpadButtonLayout by remember {
        mutableStateOf(
            com.example.ui.components.loadTouchpadButtonLayout(context)
                ?: when (mouseLayout) {
                    com.example.ui.components.MouseLayoutVariant.CLICKPAD -> com.example.ui.components.TouchpadButtonLayout.NONE
                    else -> if (settings.showTrackpadButtons) com.example.ui.components.TouchpadButtonLayout.THREE else com.example.ui.components.TouchpadButtonLayout.NONE
                }
        )
    }
    var activePane by rememberSaveable { mutableStateOf(ControlPane.TRACKPAD) }
    var airMouseMode by remember {
        mutableStateOf(mouseLayout == com.example.ui.components.MouseLayoutVariant.AIR_MOUSE)
    }
    var longPressHeld by remember { mutableStateOf(false) }
    var touchpadLeftHeld by remember { mutableStateOf(false) }
    var airMouseLeftHeld by remember { mutableStateOf(false) }
    var volumeLeftPressed by remember { mutableStateOf(false) }
    var volumeRightPressed by remember { mutableStateOf(false) }
    var trackpadSensitivity by remember { mutableFloatStateOf(settings.trackpadSensitivity) }
    var airMouseSensitivity by remember { mutableFloatStateOf(settings.airMouseSensitivity) }
    var dragLocked by remember { mutableStateOf(false) }
    var showPhysicalButtons by remember { mutableStateOf(settings.showTrackpadButtons) }
    var amoledBlack by remember { mutableStateOf(settings.amoledFullScreen) }
    var showGamepadCustomize by remember { mutableStateOf(false) }
    var editGamepadLayoutMode by remember { mutableStateOf(false) }
    var showMediaMacrosDialog by remember { mutableStateOf(false) }
    var showMediaQuickKeyboard by remember { mutableStateOf(false) }
    var keyboardMechanicalMode by remember {
        mutableStateOf(
            keyboardLayout == com.example.ui.components.KeyboardLayoutVariant.MECHANICAL ||
                keyboardLayout == com.example.ui.components.KeyboardLayoutVariant.T9
        )
    }
    var keyboardT9Mode by remember {
        mutableStateOf(keyboardLayout == com.example.ui.components.KeyboardLayoutVariant.T9)
    }
    var t9Language by rememberSaveable {
        val sysLang = java.util.Locale.getDefault().language.lowercase()
        mutableStateOf(
            when (sysLang) {
                "tr" -> com.example.ui.components.T9Language.TR
                "de" -> com.example.ui.components.T9Language.DE
                "es" -> com.example.ui.components.T9Language.ES
                "fr" -> com.example.ui.components.T9Language.FR
                else -> com.example.ui.components.T9Language.EN
            }
        )
    }
    var keyboardTuneExpanded by remember { mutableStateOf(false) }
    var mechSwitchSound by remember { mutableStateOf(com.example.ui.components.loadMechSwitchSound(context)) }
    var mechKeycapTheme by remember { mutableStateOf(com.example.ui.components.loadMechKeycapTheme(context)) }
    var mediaMultimediaMode by remember {
        mutableStateOf(mediaLayout == com.example.ui.components.MediaLayoutVariant.MULTIMEDIA)
    }
    var showMouseSlotsDialog by remember { mutableStateOf(false) }
    var showKeyboardSlotsDialog by remember { mutableStateOf(false) }
    var showMediaSlotsDialog by remember { mutableStateOf(false) }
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

    // Auto-reconnect BT HID to last bonded host when switching into BT HID or once registration completes
    LaunchedEffect(transport, hidState.isRegistered) {
        if (transport == ControlTransport.BLUETOOTH_HID && hidState.isRegistered && hidState.connectedHostName == null) {
            onAutoReconnectHid()
        }
    }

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
            transport = ControlTransport.ALL.takeIf { it in availableTransports } ?: availableTransports.first()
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
    val effectiveTransport = remember(
        transport,
        shareTarget,
        hidState.connectedHostName,
        adbState,
        moonlightSessionState.enetConnected,
        vncSessionState.isConnected,
        freeRdpSessionState.isConnected,
        deskflowConnected
    ) {
        if (transport == ControlTransport.ALL) {
            when {
                hidState.connectedHostName != null -> ControlTransport.BLUETOOTH_HID
                adbState == AdbConnectionState.CONNECTED -> ControlTransport.SCRCPY
                moonlightSessionState.enetConnected ||
                    vncSessionState.isConnected ||
                    freeRdpSessionState.isConnected ||
                    deskflowConnected -> ControlTransport.REMOTE_DESKTOP
                else -> ControlTransport.BLUETOOTH_HID
            }
        } else {
            resolveEffectiveControlTransport(transport, shareTarget)
        }
    }
    val effectiveRdMode = resolveEffectiveRdMode(transport, shareTarget, activeRdMode)
    val bluetooth = effectiveTransport == ControlTransport.BLUETOOTH_HID
    val moonPad = effectiveTransport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.MOONLIGHT
    val isDesktopOnlyRd = effectiveTransport == ControlTransport.REMOTE_DESKTOP &&
        (effectiveRdMode == RemoteMode.VNC || effectiveRdMode == RemoteMode.RDP || effectiveRdMode == RemoteMode.DESKFLOW)
    val analog = moonPad || (bluetooth && generic)
    val canShare = !isDesktopOnlyRd && (!bluetooth || generic)
    val panes = ControlPane.entries.filter { pane ->
        when (pane) {
            ControlPane.GAMEPAD -> !isDesktopOnlyRd
            ControlPane.TRACKPAD -> !moonPad && !(bluetooth && hidState.padOnly)
            else -> !moonPad && !(bluetooth && hidState.padOnly)
        }
    }
    LaunchedEffect(panes, activePane, isDesktopOnlyRd) {
        if (activePane !in panes) activePane = panes.first()
        if (isDesktopOnlyRd) showGamepadCustomize = false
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
                "passthrough", "share" -> {
                    showShareInputScreen = true
                    connectionExpanded = false
                }
                "scrcpy" -> transport = ControlTransport.SCRCPY
                "bt" -> transport = ControlTransport.BLUETOOTH_HID
                "rd" -> transport = ControlTransport.REMOTE_DESKTOP
            }
            onConsumedInitialControlMode()
        }
    }

    // Rotate-to-fullscreen state for Touchpad
    var enteredFullScreenByRotation by remember { mutableStateOf(false) }
    var fullScreenLandscapeLocked by remember { mutableStateOf(false) }
    var lastObservedLandscape by remember { mutableStateOf<Boolean?>(null) }
    val latestIsFullScreen by rememberUpdatedState(isFullScreen)

    // Ensure full-screen / landscape lock resets & all HID inputs unstick when leaving ControlScreen
    DisposableEffect(Unit) {
        onDispose {
            onVolumeMouseHandlerChanged(null)
            onReleaseAllHidInputs()
            if (latestIsFullScreen) {
                onFullScreenChanged(false, false)
            }
        }
    }

    var ctrlHeld by remember { mutableStateOf(false) }
    var altHeld by remember { mutableStateOf(false) }
    var shiftHeld by remember { mutableStateOf(false) }
    var metaHeld by remember { mutableStateOf(false) }

    var scrcpyConnectNonce by remember { mutableIntStateOf(0) }
    var scrcpyControlConnected by remember { mutableStateOf(false) }
    LaunchedEffect(effectiveTransport, adbState, activePane, connectionExpanded, scrcpyConnectNonce) {
        val connectedNow = adbState == AdbConnectionState.CONNECTED &&
            dock?.scrcpyClient?.isControlSocketConnected() == true
        scrcpyControlConnected = connectedNow
        if (effectiveTransport == ControlTransport.SCRCPY &&
            adbState == AdbConnectionState.CONNECTED &&
            (activePane == ControlPane.TRACKPAD || activePane == ControlPane.MEDIA || activePane == ControlPane.KEYBOARD) &&
            !connectedNow
        ) {
            onConnectScrcpyControl()
            delay(800L)
            scrcpyControlConnected = dock?.scrcpyClient?.isControlSocketConnected() == true
        } else if (scrcpyConnectNonce > 0 && adbState == AdbConnectionState.CONNECTED) {
            delay(800L)
            scrcpyControlConnected = dock?.scrcpyClient?.isControlSocketConnected() == true
        }
    }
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
        transport = if (showShareInputScreen || shareInputState.isRoutingActive) ControlTransport.SHARE_INPUT else transport,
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
            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(effectiveRdMode, "Mouse ($dx,$dy) wheel=$wheel")
            else -> onScrcpyMouseMove(dx, dy, wheel)
        }
    }
    val effectiveMouseClick: (Int) -> Unit = { buttonBit ->
        when (effectiveTransport) {
            ControlTransport.BLUETOOTH_HID -> onHidMouseClick(buttonBit)
            ControlTransport.REMOTE_DESKTOP -> {
                val label = when (buttonBit) {
                    BluetoothHidController.MOUSE_RIGHT -> "right"
                    BluetoothHidController.MOUSE_MIDDLE -> "middle"
                    else -> "left"
                }
                onDispatchRemoteDesktopInput(effectiveRdMode, "Mouse $label click")
            }
            else -> onScrcpyMouseClick(buttonBit)
        }
    }
    val effectiveSetMouseButton: (Int, Boolean) -> Unit = { buttonBit, pressed ->
        when (effectiveTransport) {
            ControlTransport.BLUETOOTH_HID -> onSetHidMouseButton(buttonBit, pressed)
            ControlTransport.REMOTE_DESKTOP -> {
                val label = when (buttonBit) {
                    BluetoothHidController.MOUSE_RIGHT -> "right"
                    BluetoothHidController.MOUSE_MIDDLE -> "middle"
                    else -> "left"
                }
                onDispatchRemoteDesktopInput(effectiveRdMode, "Mouse $label ${if (pressed) "down" else "up"}")
            }
            else -> onSetScrcpyMouseButton(buttonBit, pressed)
        }
    }
    val effectiveZoomWheel: (Int) -> Unit = { wheel ->
        when (effectiveTransport) {
            ControlTransport.BLUETOOTH_HID -> onHidZoomWheel(wheel)
            ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(effectiveRdMode, "Mouse zoom wheel=$wheel")
            else -> onScrcpyMouseMove(0, 0, wheel)
        }
    }

    val sensorController = remember(context) {
        AirMouseSensorController(
            context = context,
            onPointerDelta = { dx, dy ->
                when (latestTransport) {
                    ControlTransport.BLUETOOTH_HID -> latestOnHidMove(dx, dy, 0)
                    ControlTransport.REMOTE_DESKTOP -> latestOnDispatchRdInput(latestActiveRdMode, "Mouse ($dx,$dy)")
                    else -> latestOnScrcpyMove(dx, dy, 0)
                }
            },
            onDoublePinchClick = {
                when (latestTransport) {
                    ControlTransport.BLUETOOTH_HID -> latestOnHidClick(BluetoothHidController.MOUSE_LEFT)
                    ControlTransport.REMOTE_DESKTOP -> latestOnDispatchRdInput(latestActiveRdMode, "Mouse left click")
                    else -> latestOnScrcpyClick(BluetoothHidController.MOUSE_LEFT)
                }
            },
            onLeftButtonHoldChanged = { held ->
                when (latestTransport) {
                    ControlTransport.BLUETOOTH_HID -> latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, held)
                    ControlTransport.REMOTE_DESKTOP -> latestOnDispatchRdInput(latestActiveRdMode, "Mouse left ${if (held) "down" else "up"}")
                    else -> latestOnSetScrcpyBtn(BluetoothHidController.MOUSE_LEFT, held)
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
        val dispatched = when (effectiveTransport) {
            ControlTransport.BLUETOOTH_HID -> {
                onHidKeyTap(hidUsage, activeModifiers)
                true
            }
            ControlTransport.REMOTE_DESKTOP -> {
                onDispatchRemoteDesktopInput(effectiveRdMode, "Key usage=${hidUsage.toInt() and 0xFF} mod=${activeModifiers.toInt() and 0xFF}")
                true
            }
            else -> {
                val resolvedKey = adbKeyCode ?: hidUsageToAndroidKeyCode(hidUsage)
                if (resolvedKey != null) {
                    val metaState = (if (ctrlHeld) KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON else 0) or
                        (if (shiftHeld) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0) or
                        (if (altHeld) KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON else 0) or
                        (if (metaHeld) KeyEvent.META_META_ON or KeyEvent.META_META_LEFT_ON else 0)
                    onAdbKeyWithMeta(resolvedKey, metaState)
                    true
                } else {
                    false
                }
            }
        }
        if (dispatched) {
            ctrlHeld = false
            altHeld = false
            shiftHeld = false
            metaHeld = false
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
        if (moonPad) {
            val mappedSpoof = when (nextStyle) {
                GamepadStyle.XBOX -> MoonlightControllerSpoof.XBOX_360
                GamepadStyle.DUALSENSE -> MoonlightControllerSpoof.PS5_DUALSENSE
                GamepadStyle.NINTENDO -> MoonlightControllerSpoof.SWITCH_PRO
            }
            onUpdateMoonlightVPlusConfig { it.copy(controllerSpoof = mappedSpoof) }
        }
    }

    val activeGamepadQuickSlot = remember(
        specialistSlotOverride,
        settings.gamepadStyle,
        settings.gamepadGeometryLayout,
        settings.gamepadHidProfile,
        bluetooth
    ) {
        resolveActiveGamepadQuickSlot(
            specialistSlotOverride = specialistSlotOverride,
            style = settings.gamepadStyle,
            geometry = settings.gamepadGeometryLayout,
            hidProfile = settings.gamepadHidProfile,
            bluetooth = bluetooth
        )
    }

    val applyGamepadQuickSlot: (com.example.ui.components.GamepadQuickSlot) -> Unit = { slot ->
        specialistSlotOverride = if (slot.isSpecialistStage) slot else null
        slot.mappedStyle?.let { nextStyle ->
            onSetGamepadStyle(nextStyle)
            if (moonPad) {
                val mappedSpoof = when (nextStyle) {
                    GamepadStyle.XBOX -> MoonlightControllerSpoof.XBOX_360
                    GamepadStyle.DUALSENSE -> MoonlightControllerSpoof.PS5_DUALSENSE
                    GamepadStyle.NINTENDO -> MoonlightControllerSpoof.SWITCH_PRO
                }
                onUpdateMoonlightVPlusConfig { it.copy(controllerSpoof = mappedSpoof) }
            }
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
        else -> activeAdbProfile?.displayName ?: connectedEndpoint
    }

    ControlDialogsLauncher(
        context = context,
        callbacks = callbacks,
        pendingHidProfileSwitch = pendingHidProfileSwitch,
        onClearPendingHidProfileSwitch = { pendingHidProfileSwitch = null },
        showGamepadCustomize = showGamepadCustomize,
        onDismissGamepadCustomize = { showGamepadCustomize = false },
        vnc = isDesktopOnlyRd,
        bluetooth = bluetooth,
        analog = analog,
        moonPad = moonPad,
        dock = dock,
        hidState = hidState,
        settings = settings,
        moonlightVPlusConfig = moonlightVPlusConfig,
        dsuServerStatus = dsuServerStatus,
        activeControllerProfileName = activeControllerProfileName,
        onPromptHidProfileSwitch = { pendingHidProfileSwitch = it },
        onEnterEditLayoutMode = {
            activePane = ControlPane.GAMEPAD
            editGamepadLayoutMode = true
        },
        showMediaMacrosDialog = showMediaMacrosDialog,
        onDismissMediaMacrosDialog = { showMediaMacrosDialog = false },
        showMediaQuickKeyboard = showMediaQuickKeyboard,
        onDismissMediaQuickKeyboard = { showMediaQuickKeyboard = false },
        effectiveTransport = effectiveTransport,
        effectiveRdMode = effectiveRdMode,
        onSendKeyWithStickyMods = ::sendKeyWithStickyMods,
        showRadialMenu = showRadialMenu,
        onDismissRadialMenu = { showRadialMenu = false },
        octagonalStickGate = octagonalStickGate,
        onToggleOctagonalStickGate = { octagonalStickGate = !octagonalStickGate },
        showGamepadSlotsDialog = showGamepadSlotsDialog,
        gamepadQuickSlots = gamepadQuickSlots,
        onSaveGamepadQuickSlots = { gamepadQuickSlots = it },
        onDismissGamepadSlotsDialog = { showGamepadSlotsDialog = false },
        showMouseSlotsDialog = showMouseSlotsDialog,
        mouseQuickSlots = mouseQuickSlots,
        onSaveMouseQuickSlots = { mouseQuickSlots = it },
        onDismissMouseSlotsDialog = { showMouseSlotsDialog = false },
        showKeyboardSlotsDialog = showKeyboardSlotsDialog,
        keyboardQuickSlots = keyboardQuickSlots,
        onSaveKeyboardQuickSlots = { keyboardQuickSlots = it },
        onDismissKeyboardSlotsDialog = { showKeyboardSlotsDialog = false },
        showMediaSlotsDialog = showMediaSlotsDialog,
        mediaQuickSlots = mediaQuickSlots,
        onSaveMediaQuickSlots = { mediaQuickSlots = it },
        onDismissMediaSlotsDialog = { showMediaSlotsDialog = false }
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
            uhidShareActive = streamTelemetry.isStreaming && streamTelemetry.transportLabel.startsWith("UHID"),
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
        ControlFullScreenLauncher(
            callbacks = callbacks,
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
            onCycleStyle = cycleGamepadStyle,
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
            keyboardMechanicalMode = keyboardMechanicalMode,
            onKeyboardMechanicalModeChange = {
                keyboardMechanicalMode = it
                if (!it) {
                    keyboardT9Mode = false
                }
            },
            keyboardT9Mode = keyboardT9Mode,
            onSelectKeyboardMode = { mode ->
                keyboardMechanicalMode = mode != com.example.ui.components.DockKeyboardMode.LIVE
                keyboardT9Mode = mode == com.example.ui.components.DockKeyboardMode.T9
            },
            t9Language = t9Language,
            onT9LanguageChange = { t9Language = it },
            mechSwitchSound = mechSwitchSound,
            onMechSwitchSoundChange = {
                mechSwitchSound = it
                com.example.ui.components.saveMechSwitchSound(context, it)
            },
            mechKeycapTheme = mechKeycapTheme,
            onMechKeycapThemeChange = {
                mechKeycapTheme = it
                com.example.ui.components.saveMechKeycapTheme(context, it)
            },
            onSendKeyWithStickyMods = ::sendKeyWithStickyMods,
            onShowMediaMacrosDialog = { showMediaMacrosDialog = true },
            onShowMediaQuickKeyboard = { showMediaQuickKeyboard = true },
            mediaMultimediaMode = mediaMultimediaMode,
            multimediaPointerSpeed = multimediaPointerSpeed,
            onMultimediaPointerSpeedChange = { multimediaPointerSpeed = it },
            multimediaScrollSpeed = multimediaScrollSpeed,
            onMultimediaScrollSpeedChange = { multimediaScrollSpeed = it },
            mediaTuneExpanded = mediaTuneExpanded,
            onToggleMediaTuneExpanded = { mediaTuneExpanded = !mediaTuneExpanded },
            buttonLayout = touchpadButtonLayout,
            onButtonLayoutChange = { next ->
                touchpadButtonLayout = next
                com.example.ui.components.saveTouchpadButtonLayout(context, next)
                val shouldShow = next != com.example.ui.components.TouchpadButtonLayout.NONE
                if (shouldShow != showPhysicalButtons) {
                    showPhysicalButtons = shouldShow
                    onSetShowTrackpadButtons(shouldShow)
                }
            },
            keyboardLayout = keyboardLayout,
            mediaLayout = mediaLayout
        )
        return
    }

    var speedPanelExpanded by remember { mutableStateOf(false) }

    ControlDeckLauncher(
        context = context,
        callbacks = callbacks,
        transport = transport,
        availableTransports = availableTransports,
        onSelectTransport = { selected ->
            transport = selected
        },
        connectionExpanded = connectionExpanded,
        onConnectionExpandedChange = { connectionExpanded = it },
        activePane = activePane,
        panes = panes,
        onSelectPane = { activePane = it },
        availableRdModes = availableRdModes,
        effectiveRdMode = effectiveRdMode,
        onSelectRdModeId = { selectedRdModeId = it },
        effectiveTransport = effectiveTransport,
        effectiveHidProfile = effectiveHidProfile,
        bluetooth = bluetooth,
        analog = analog,
        useRelativeMouse = useRelativeMouse,
        settings = settings,
        moonlightVPlusConfig = moonlightVPlusConfig,
        moonlightSessionState = moonlightSessionState,
        vncSessionState = vncSessionState,
        freeRdpSessionState = freeRdpSessionState,
        deskflowConnected = deskflowConnected,
        deskflowStatusDetail = deskflowStatusDetail,
        sunshineHost = sunshineHost,
        dsuServerStatus = dsuServerStatus,
        hidState = hidState,
        adbState = adbState,
        scrcpyControlConnected = scrcpyControlConnected,
        onScrcpyControlConnectTriggered = { scrcpyConnectNonce++ },
        connectedEndpoint = connectedEndpoint,
        availableShareTargets = availableShareTargets,
        shareTarget = shareTarget,
        selectedTarget = selectedTarget,
        sharing = sharing,
        padDevices = padDevices,
        source = source,
        streamTelemetry = streamTelemetry,
        gamepadState = gamepadState,
        octagonalStickGate = octagonalStickGate,
        editGamepadLayoutMode = editGamepadLayoutMode,
        onEditGamepadLayoutModeChange = { editGamepadLayoutMode = it },
        cycleGamepadStyle = cycleGamepadStyle,
        selectGamepadStyle = selectGamepadStyle,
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
        onRecenterAirMouse = {
            sensorController.recenter()
            recenteredFeedbackNonce += 1
        },
        dragLocked = dragLocked,
        onDragLockedChange = { dragLocked = it },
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
        onSelectKeyboardMode = { mode ->
            keyboardMechanicalMode = mode != com.example.ui.components.DockKeyboardMode.LIVE
            keyboardT9Mode = mode == com.example.ui.components.DockKeyboardMode.T9
        },
        t9Language = t9Language,
        onSelectT9Language = { t9Language = it },
        keyboardTuneExpanded = keyboardTuneExpanded,
        onToggleKeyboardTuneExpanded = { keyboardTuneExpanded = !keyboardTuneExpanded },
        mechSwitchSound = mechSwitchSound,
        onSelectSound = {
            mechSwitchSound = it
            com.example.ui.components.saveMechSwitchSound(context, it)
        },
        mechKeycapTheme = mechKeycapTheme,
        onSelectTheme = {
            mechKeycapTheme = it
            com.example.ui.components.saveMechKeycapTheme(context, it)
        },
        touchpadButtonLayout = touchpadButtonLayout,
        onTouchpadButtonLayoutChange = { next ->
            touchpadButtonLayout = next
            com.example.ui.components.saveTouchpadButtonLayout(context, next)
            val shouldShow = next != com.example.ui.components.TouchpadButtonLayout.NONE
            if (shouldShow != showPhysicalButtons) {
                showPhysicalButtons = shouldShow
                onSetShowTrackpadButtons(shouldShow)
            }
        },
        onEnterFullScreen = {
            val lockLandscape = activePane == ControlPane.KEYBOARD &&
                keyboardMechanicalMode && !keyboardT9Mode
            enteredFullScreenByRotation = false
            fullScreenLandscapeLocked = lockLandscape
            onFullScreenChanged(true, lockLandscape)
        },
        onRequestLandscape = {
            fullScreenLandscapeLocked = true
            enteredFullScreenByRotation = false
            onFullScreenChanged(true, true)
        },
        onShowMediaMacrosDialog = { showMediaMacrosDialog = true },
        onShowMediaQuickKeyboard = { showMediaQuickKeyboard = true },
        mediaMultimediaMode = mediaMultimediaMode,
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
        onOpenShareInput = { showShareInputScreen = true },
        mouseLayout = mouseLayout,
        mouseQuickSlots = mouseQuickSlots,
        onCycleMouseSlot = {
            val slots = mouseQuickSlots.ifEmpty { com.example.ui.components.MouseLayoutVariant.DEFAULT_SLOTS }
            val idx = slots.indexOf(mouseLayout)
            val next = slots[(idx + 1) % slots.size]
            mouseLayout = next
            if (next.isTouchpadOption) {
                lastTouchpadLayout = next
            }
            airMouseMode = next == com.example.ui.components.MouseLayoutVariant.AIR_MOUSE
            com.example.ui.components.saveMouseLayoutVariant(context, next)
        },
        onOpenMouseSlots = { showMouseSlotsDialog = true },
        onSelectMouseLayout = { variant ->
            mouseLayout = variant
            if (variant.isTouchpadOption) {
                lastTouchpadLayout = variant
            }
            airMouseMode = variant == com.example.ui.components.MouseLayoutVariant.AIR_MOUSE
            com.example.ui.components.saveMouseLayoutVariant(context, variant)
        },
        onToggleMouseMode = {
            val next = if (airMouseMode || mouseLayout == com.example.ui.components.MouseLayoutVariant.AIR_MOUSE) {
                lastTouchpadLayout
            } else {
                com.example.ui.components.MouseLayoutVariant.AIR_MOUSE
            }
            mouseLayout = next
            airMouseMode = next == com.example.ui.components.MouseLayoutVariant.AIR_MOUSE
            com.example.ui.components.saveMouseLayoutVariant(context, next)
        },
        keyboardLayout = keyboardLayout,
        keyboardQuickSlots = keyboardQuickSlots,
        onCycleKeyboardSlot = {
            val slots = keyboardQuickSlots.ifEmpty { com.example.ui.components.KeyboardLayoutVariant.DEFAULT_SLOTS }
            val idx = slots.indexOf(keyboardLayout)
            val next = slots[(idx + 1) % slots.size]
            keyboardLayout = next
            keyboardMechanicalMode = next == com.example.ui.components.KeyboardLayoutVariant.MECHANICAL ||
                next == com.example.ui.components.KeyboardLayoutVariant.T9
            keyboardT9Mode = next == com.example.ui.components.KeyboardLayoutVariant.T9
            com.example.ui.components.saveKeyboardLayoutVariant(context, next)
        },
        onOpenKeyboardSlots = { showKeyboardSlotsDialog = true },
        onSelectKeyboardLayout = { variant ->
            keyboardLayout = variant
            keyboardMechanicalMode = variant == com.example.ui.components.KeyboardLayoutVariant.MECHANICAL ||
                variant == com.example.ui.components.KeyboardLayoutVariant.T9
            keyboardT9Mode = variant == com.example.ui.components.KeyboardLayoutVariant.T9
            com.example.ui.components.saveKeyboardLayoutVariant(context, variant)
        },
        mediaLayout = mediaLayout,
        mediaQuickSlots = mediaQuickSlots,
        onCycleMediaSlot = {
            val slots = mediaQuickSlots.ifEmpty { com.example.ui.components.MediaLayoutVariant.DEFAULT_SLOTS }
            val idx = slots.indexOf(mediaLayout)
            val next = slots[(idx + 1) % slots.size]
            mediaLayout = next
            mediaMultimediaMode = next == com.example.ui.components.MediaLayoutVariant.MULTIMEDIA
            com.example.ui.components.saveMediaLayoutVariant(context, next)
        },
        onOpenMediaSlots = { showMediaSlotsDialog = true },
        onSelectMediaLayout = { variant ->
            mediaLayout = variant
            mediaMultimediaMode = variant == com.example.ui.components.MediaLayoutVariant.MULTIMEDIA
            com.example.ui.components.saveMediaLayoutVariant(context, variant)
        }
    )
}

@Composable
private fun ControlDeckLauncher(
    context: android.content.Context,
    callbacks: ControlScreenCallbacks,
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
    effectiveTransport: ControlTransport,
    effectiveHidProfile: HidControllerProfile,
    bluetooth: Boolean,
    analog: Boolean,
    useRelativeMouse: Boolean,
    settings: DockSettings,
    moonlightVPlusConfig: MoonlightVPlusConfig,
    moonlightSessionState: MoonlightSessionState,
    vncSessionState: VncSessionState,
    freeRdpSessionState: FreeRdpSessionState = FreeRdpSessionState(),
    deskflowConnected: Boolean = false,
    deskflowStatusDetail: String = "",
    sunshineHost: String,
    dsuServerStatus: DsuServerStatus,
    hidState: BluetoothHidState,
    adbState: AdbConnectionState,
    scrcpyControlConnected: Boolean,
    onScrcpyControlConnectTriggered: () -> Unit,
    connectedEndpoint: String?,
    availableShareTargets: List<ShareInputTarget>,
    shareTarget: ShareInputTarget,
    selectedTarget: String?,
    sharing: Boolean,
    padDevices: List<Pair<Int, String>>,
    source: Int?,
    streamTelemetry: StreamTelemetry,
    gamepadState: com.example.ui.components.VirtualGamepadControllerState,
    octagonalStickGate: Boolean,
    editGamepadLayoutMode: Boolean,
    onEditGamepadLayoutModeChange: (Boolean) -> Unit,
    cycleGamepadStyle: () -> Unit,
    selectGamepadStyle: (GamepadStyle) -> Unit,
    onShowGamepadCustomize: () -> Unit,
    activeGamepadQuickSlot: com.example.ui.components.GamepadQuickSlot,
    gamepadQuickSlots: List<com.example.ui.components.GamepadQuickSlot>,
    onCycleGamepadSlot: () -> Unit,
    onApplyGamepadSlot: (com.example.ui.components.GamepadQuickSlot) -> Unit,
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
    onRecenterAirMouse: () -> Unit,
    dragLocked: Boolean,
    onDragLockedChange: (Boolean) -> Unit,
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
    onSelectKeyboardMode: (com.example.ui.components.DockKeyboardMode) -> Unit,
    t9Language: com.example.ui.components.T9Language,
    onSelectT9Language: (com.example.ui.components.T9Language) -> Unit,
    keyboardTuneExpanded: Boolean,
    onToggleKeyboardTuneExpanded: () -> Unit,
    mechSwitchSound: com.example.ui.components.MechSwitchSound,
    onSelectSound: (com.example.ui.components.MechSwitchSound) -> Unit,
    mechKeycapTheme: com.example.ui.components.MechKeycapTheme,
    onSelectTheme: (com.example.ui.components.MechKeycapTheme) -> Unit,
    touchpadButtonLayout: com.example.ui.components.TouchpadButtonLayout,
    onTouchpadButtonLayoutChange: (com.example.ui.components.TouchpadButtonLayout) -> Unit,
    onEnterFullScreen: () -> Unit,
    onRequestLandscape: () -> Unit,
    onShowMediaMacrosDialog: () -> Unit,
    onShowMediaQuickKeyboard: () -> Unit,
    mediaMultimediaMode: Boolean,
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
    onOpenShareInput: () -> Unit,
    mouseLayout: com.example.ui.components.MouseLayoutVariant,
    mouseQuickSlots: List<com.example.ui.components.MouseLayoutVariant>,
    onCycleMouseSlot: () -> Unit,
    onOpenMouseSlots: () -> Unit,
    onSelectMouseLayout: (com.example.ui.components.MouseLayoutVariant) -> Unit,
    onToggleMouseMode: () -> Unit,
    keyboardLayout: com.example.ui.components.KeyboardLayoutVariant,
    keyboardQuickSlots: List<com.example.ui.components.KeyboardLayoutVariant>,
    onCycleKeyboardSlot: () -> Unit,
    onOpenKeyboardSlots: () -> Unit,
    onSelectKeyboardLayout: (com.example.ui.components.KeyboardLayoutVariant) -> Unit,
    mediaLayout: com.example.ui.components.MediaLayoutVariant,
    mediaQuickSlots: List<com.example.ui.components.MediaLayoutVariant>,
    onCycleMediaSlot: () -> Unit,
    onOpenMediaSlots: () -> Unit,
    onSelectMediaLayout: (com.example.ui.components.MediaLayoutVariant) -> Unit
) {
    ControlMainDeckShell(
        transport = transport,
        availableTransports = availableTransports,
        onSelectTransport = onSelectTransport,
        connectionExpanded = connectionExpanded,
        onConnectionExpandedChange = onConnectionExpandedChange,
        activePane = activePane,
        panes = panes,
        onSelectPane = onSelectPane,
        availableRdModes = availableRdModes,
        effectiveRdMode = effectiveRdMode,
        onSelectRdModeId = onSelectRdModeId,
        onOpenRemoteDesktopTab = callbacks.onOpenRemoteDesktopTab,
        effectiveTransport = effectiveTransport,
        effectiveHidProfile = effectiveHidProfile,
        bluetooth = bluetooth,
        analog = analog,
        useRelativeMouse = useRelativeMouse,
        settings = settings,
        moonlightVPlusConfig = moonlightVPlusConfig,
        moonlightSessionState = moonlightSessionState,
        vncSessionState = vncSessionState,
        freeRdpSessionState = freeRdpSessionState,
        deskflowConnected = deskflowConnected,
        deskflowStatusDetail = deskflowStatusDetail,
        sunshineHost = sunshineHost,
        dsuServerStatus = dsuServerStatus,
        hidState = hidState,
        adbState = adbState,
        connectedEndpoint = connectedEndpoint,
        availableShareTargets = availableShareTargets,
        shareTarget = shareTarget,
        selectedTarget = selectedTarget,
        sharing = sharing,
        padDevices = padDevices,
        source = source,
        streamTelemetry = streamTelemetry,
        gamepadState = gamepadState,
        octagonalStickGate = octagonalStickGate,
        editGamepadLayoutMode = editGamepadLayoutMode,
        onEditGamepadLayoutModeChange = onEditGamepadLayoutModeChange,
        onSetGamepadControlOffsets = callbacks.onSetGamepadControlOffsets,
        onRenameButtonBoxLabel = callbacks.onSetGamepadButtonBoxLabel,
        onHidWheelReport = callbacks.onHidWheelReport,
        onHidFlightReport = callbacks.onHidFlightReport,
        onHidMotionReport = callbacks.onHidMotionReport,
        onHidButtonBoxReport = callbacks.onHidButtonBoxReport,
        onHidAdvancedExtras = callbacks.onHidAdvancedExtras,
        onHidAdvancedGyroAxes = callbacks.onHidAdvancedGyroAxes,
        onResetHidGamepad = callbacks.onResetHidGamepad,
        cycleGamepadStyle = cycleGamepadStyle,
        selectGamepadStyle = selectGamepadStyle,
        onSetGamepadGyro = callbacks.onSetGamepadGyro,
        onShowGamepadCustomize = onShowGamepadCustomize,
        activeGamepadQuickSlot = activeGamepadQuickSlot,
        gamepadQuickSlots = gamepadQuickSlots,
        onCycleGamepadSlot = onCycleGamepadSlot,
        onApplyGamepadSlot = onApplyGamepadSlot,
        onOpenGamepadSlots = onOpenGamepadSlots,
        airMouseMode = airMouseMode,
        onAirMouseModeChange = onAirMouseModeChange,
        airMouseSensitivity = airMouseSensitivity,
        onAirMouseSensitivityChange = onAirMouseSensitivityChange,
        trackpadSensitivity = trackpadSensitivity,
        onTrackpadSensitivityChange = onTrackpadSensitivityChange,
        speedPanelExpanded = speedPanelExpanded,
        onSpeedPanelExpandedChange = onSpeedPanelExpandedChange,
        showPhysicalButtons = showPhysicalButtons,
        onTogglePhysicalButtons = onTogglePhysicalButtons,
        onSetNaturalScroll = callbacks.onSetNaturalScroll,
        onSetVolumeKeyClickMode = callbacks.onSetVolumeKeyClickMode,
        onSetTrackpadAccelCurve = callbacks.onSetTrackpadAccelCurve,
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
        effectiveMouseMove = effectiveMouseMove,
        effectiveMouseClick = effectiveMouseClick,
        effectiveSetMouseButton = effectiveSetMouseButton,
        effectiveZoomWheel = effectiveZoomWheel,
        onHidMouseMove = callbacks.onHidMouseMove,
        onHidMouseClick = callbacks.onHidMouseClick,
        onScrcpyMouseMove = callbacks.onScrcpyMouseMove,
        onScrcpyMouseClick = callbacks.onScrcpyMouseClick,
        onAdbTap = callbacks.onAdbTap,
        onAdbSwipe = callbacks.onAdbSwipe,
        onAdbKey = callbacks.onAdbKey,
        onAdbText = callbacks.onAdbText,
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
        t9Language = t9Language,
        onSelectT9Language = onSelectT9Language,
        keyboardTuneExpanded = keyboardTuneExpanded,
        onToggleKeyboardTuneExpanded = onToggleKeyboardTuneExpanded,
        mechSwitchSound = mechSwitchSound,
        onSelectSound = onSelectSound,
        mechKeycapTheme = mechKeycapTheme,
        onSelectTheme = onSelectTheme,
        onSetShowKeyboardModifiers = callbacks.onSetShowKeyboardModifiers,
        onHidKeyTap = callbacks.onHidKeyTap,
        onHidText = callbacks.onHidText,
        onUpdateMoonlightVPlusConfig = callbacks.onUpdateMoonlightVPlusConfig,
        onDispatchRemoteDesktopInput = callbacks.onDispatchRemoteDesktopInput,
        onEnableHid = callbacks.onEnableHid,
        onDisconnectHost = callbacks.onDisconnectHost,
        onRefreshHosts = callbacks.onRefreshHosts,
        onOpenConnectionHub = callbacks.onOpenConnectionHub,
        onConnectHost = callbacks.onConnectHost,
        scrcpyControlConnected = scrcpyControlConnected,
        onConnectScrcpyControl = {
            callbacks.onConnectScrcpyControl()
            onScrcpyControlConnectTriggered()
        },
        onScrcpyExpandNotifs = callbacks.onScrcpyExpandNotifs,
        onScrcpyRotate = callbacks.onScrcpyRotate,
        onScrcpyBackOrWake = callbacks.onScrcpyBackOrWake,
        onEnterFullScreen = onEnterFullScreen,
        onRequestLandscape = onRequestLandscape,
        onHidConsumerKey = callbacks.onHidConsumerKey,
        onExecuteMediaMacro = callbacks.onExecuteMediaMacro,
        onShowMediaMacrosDialog = onShowMediaMacrosDialog,
        onShowMediaQuickKeyboard = onShowMediaQuickKeyboard,
        mediaMultimediaMode = mediaMultimediaMode,
        multimediaPointerSpeed = multimediaPointerSpeed,
        onMultimediaPointerSpeedChange = onMultimediaPointerSpeedChange,
        multimediaScrollSpeed = multimediaScrollSpeed,
        onMultimediaScrollSpeedChange = onMultimediaScrollSpeedChange,
        mediaTuneExpanded = mediaTuneExpanded,
        onToggleMediaTuneExpanded = onToggleMediaTuneExpanded,
        showTerminalOverlay = showTerminalOverlay,
        onShowTerminalOverlayChange = onShowTerminalOverlayChange,
        terminalLines = terminalLines,
        termuxInstalled = termuxInstalled,
        onRunTerminalCommand = callbacks.onRunTerminalCommand,
        onOpenTermux = callbacks.onOpenTermux,
        onOpenShareInput = onOpenShareInput,
        mouseLayout = mouseLayout,
        mouseQuickSlots = mouseQuickSlots,
        onCycleMouseSlot = onCycleMouseSlot,
        onOpenMouseSlots = onOpenMouseSlots,
        onSelectMouseLayout = onSelectMouseLayout,
        onToggleMouseMode = onToggleMouseMode,
        keyboardLayout = keyboardLayout,
        keyboardQuickSlots = keyboardQuickSlots,
        onCycleKeyboardSlot = onCycleKeyboardSlot,
        onOpenKeyboardSlots = onOpenKeyboardSlots,
        onSelectKeyboardLayout = onSelectKeyboardLayout,
        mediaLayout = mediaLayout,
        mediaQuickSlots = mediaQuickSlots,
        onCycleMediaSlot = onCycleMediaSlot,
        onOpenMediaSlots = onOpenMediaSlots,
        onSelectMediaLayout = onSelectMediaLayout,
        touchpadButtonLayout = touchpadButtonLayout,
        onTouchpadButtonLayoutChange = onTouchpadButtonLayoutChange
    )
}

private fun resolveActiveGamepadQuickSlot(
    specialistSlotOverride: com.example.ui.components.GamepadQuickSlot?,
    style: GamepadStyle,
    geometry: com.example.data.GamepadGeometryLayout,
    hidProfile: HidControllerProfile,
    bluetooth: Boolean
): com.example.ui.components.GamepadQuickSlot = when {
    specialistSlotOverride != null -> specialistSlotOverride
    bluetooth && hidProfile == HidControllerProfile.BUTTON_BOX ->
        com.example.ui.components.GamepadQuickSlot.BUTTON_BOX
    bluetooth && hidProfile == HidControllerProfile.FLIGHT_STICK ->
        com.example.ui.components.GamepadQuickSlot.FLIGHT
    bluetooth && hidProfile == HidControllerProfile.RACING_WHEEL ->
        com.example.ui.components.GamepadQuickSlot.WHEEL
    geometry == com.example.data.GamepadGeometryLayout.ARCADE_6 ->
        com.example.ui.components.GamepadQuickSlot.ARCADE
    geometry == com.example.data.GamepadGeometryLayout.RETRO ->
        com.example.ui.components.GamepadQuickSlot.RETRO
    else -> when (style) {
        GamepadStyle.XBOX -> com.example.ui.components.GamepadQuickSlot.XBOX
        GamepadStyle.NINTENDO -> com.example.ui.components.GamepadQuickSlot.SWITCH
        GamepadStyle.DUALSENSE -> com.example.ui.components.GamepadQuickSlot.DUALSENSE
    }
}

@Composable
private fun ControlDialogsLauncher(
    context: android.content.Context,
    callbacks: ControlScreenCallbacks,
    pendingHidProfileSwitch: HidControllerProfile?,
    onClearPendingHidProfileSwitch: () -> Unit,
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
    onPromptHidProfileSwitch: (HidControllerProfile) -> Unit,
    onEnterEditLayoutMode: () -> Unit,
    showMediaMacrosDialog: Boolean,
    onDismissMediaMacrosDialog: () -> Unit,
    showMediaQuickKeyboard: Boolean,
    onDismissMediaQuickKeyboard: () -> Unit,
    effectiveTransport: ControlTransport,
    effectiveRdMode: RemoteMode,
    onSendKeyWithStickyMods: (Byte, Int?) -> Unit,
    showRadialMenu: Boolean,
    onDismissRadialMenu: () -> Unit,
    octagonalStickGate: Boolean,
    onToggleOctagonalStickGate: () -> Unit,
    showGamepadSlotsDialog: Boolean,
    gamepadQuickSlots: List<com.example.ui.components.GamepadQuickSlot>,
    onSaveGamepadQuickSlots: (List<com.example.ui.components.GamepadQuickSlot>) -> Unit,
    onDismissGamepadSlotsDialog: () -> Unit,
    showMouseSlotsDialog: Boolean,
    mouseQuickSlots: List<com.example.ui.components.MouseLayoutVariant>,
    onSaveMouseQuickSlots: (List<com.example.ui.components.MouseLayoutVariant>) -> Unit,
    onDismissMouseSlotsDialog: () -> Unit,
    showKeyboardSlotsDialog: Boolean,
    keyboardQuickSlots: List<com.example.ui.components.KeyboardLayoutVariant>,
    onSaveKeyboardQuickSlots: (List<com.example.ui.components.KeyboardLayoutVariant>) -> Unit,
    onDismissKeyboardSlotsDialog: () -> Unit,
    showMediaSlotsDialog: Boolean,
    mediaQuickSlots: List<com.example.ui.components.MediaLayoutVariant>,
    onSaveMediaQuickSlots: (List<com.example.ui.components.MediaLayoutVariant>) -> Unit,
    onDismissMediaSlotsDialog: () -> Unit
) {
    ControlDialogsHost(
        context = context,
        pendingHidProfileSwitch = pendingHidProfileSwitch,
        onDismissHidProfileSwitch = onClearPendingHidProfileSwitch,
        onConfirmHidProfileSwitch = { targetProfile ->
            onClearPendingHidProfileSwitch()
            callbacks.onSetGamepadHidProfile(targetProfile)
        },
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
        onSetGamepadAppearance = callbacks.onSetGamepadAppearance,
        onSetGamepadVibrationIntensity = callbacks.onSetGamepadVibrationIntensity,
        onTestGamepadVibration = callbacks.onTestGamepadVibration,
        onSetGamepadStyle = callbacks.onSetGamepadStyle,
        onSetGamepadLayoutConfig = callbacks.onSetGamepadLayoutConfig,
        onSetGamepadGyro = callbacks.onSetGamepadGyro,
        onSetGamepadGyroTarget = callbacks.onSetGamepadGyroTarget,
        onSetGamepadAnalogTriggers = callbacks.onSetGamepadAnalogTriggers,
        onSetGamepadDigitalTriggerButtons = callbacks.onSetGamepadDigitalTriggerButtons,
        onSetGamepadReportIntervalMs = callbacks.onSetGamepadReportIntervalMs,
        onSetGamepadFreeSticks = callbacks.onSetGamepadFreeSticks,
        onSetGamepadAbxyHoldLock = callbacks.onSetGamepadAbxyHoldLock,
        onSetGamepadStickClickL3R3 = callbacks.onSetGamepadStickClickL3R3,
        onSetGamepadDsuServerEnabled = callbacks.onSetGamepadDsuServerEnabled,
        onSetGamepadHidProfile = callbacks.onSetGamepadHidProfile,
        onPromptHidProfileSwitch = onPromptHidProfileSwitch,
        onSetGamepadButtonBoxCount = callbacks.onSetGamepadButtonBoxCount,
        onSetGamepadShowReadouts = callbacks.onSetGamepadShowReadouts,
        onAddGamepadMacro = callbacks.onAddGamepadMacro,
        onRenameGamepadMacro = callbacks.onRenameGamepadMacro,
        onToggleGamepadMacroTurbo = callbacks.onToggleGamepadMacroTurbo,
        onDeleteGamepadMacro = callbacks.onDeleteGamepadMacro,
        onApplyGamepadGenrePreset = callbacks.onApplyGamepadGenrePreset,
        onSetGamepadGeometryLayout = callbacks.onSetGamepadGeometryLayout,
        onSaveGamepadSpecialistSubModes = callbacks.onSaveGamepadSpecialistSubModes,
        onEnterEditLayoutMode = onEnterEditLayoutMode,
        onResetGamepadCustomization = callbacks.onResetGamepadCustomization,
        showMediaMacrosDialog = showMediaMacrosDialog,
        onDismissMediaMacrosDialog = onDismissMediaMacrosDialog,
        onAddMediaMacro = callbacks.onAddMediaMacro,
        onUpdateMediaMacro = callbacks.onUpdateMediaMacro,
        onDeleteMediaMacro = callbacks.onDeleteMediaMacro,
        onResetMediaMacros = callbacks.onResetMediaMacros,
        showMediaQuickKeyboard = showMediaQuickKeyboard,
        onDismissMediaQuickKeyboard = onDismissMediaQuickKeyboard,
        effectiveTransport = effectiveTransport,
        effectiveRdMode = effectiveRdMode,
        onHidText = callbacks.onHidText,
        onDispatchRemoteDesktopInput = callbacks.onDispatchRemoteDesktopInput,
        onAdbText = callbacks.onAdbText,
        onSendKeyWithStickyMods = onSendKeyWithStickyMods,
        showRadialMenu = showRadialMenu,
        onDismissRadialMenu = onDismissRadialMenu,
        octagonalStickGate = octagonalStickGate,
        onToggleOctagonalStickGate = onToggleOctagonalStickGate,
        onHidKeyTap = callbacks.onHidKeyTap,
        onAdbKey = callbacks.onAdbKey,
        onAdbKeyWithMeta = callbacks.onAdbKeyWithMeta,
        showGamepadSlotsDialog = showGamepadSlotsDialog,
        gamepadQuickSlots = gamepadQuickSlots,
        onSaveGamepadQuickSlots = onSaveGamepadQuickSlots,
        onDismissGamepadSlotsDialog = onDismissGamepadSlotsDialog,
        showMouseSlotsDialog = showMouseSlotsDialog,
        mouseQuickSlots = mouseQuickSlots,
        onSaveMouseQuickSlots = onSaveMouseQuickSlots,
        onDismissMouseSlotsDialog = onDismissMouseSlotsDialog,
        showKeyboardSlotsDialog = showKeyboardSlotsDialog,
        keyboardQuickSlots = keyboardQuickSlots,
        onSaveKeyboardQuickSlots = onSaveKeyboardQuickSlots,
        onDismissKeyboardSlotsDialog = onDismissKeyboardSlotsDialog,
        showMediaSlotsDialog = showMediaSlotsDialog,
        mediaQuickSlots = mediaQuickSlots,
        onSaveMediaQuickSlots = onSaveMediaQuickSlots,
        onDismissMediaSlotsDialog = onDismissMediaSlotsDialog
    )
}

@Composable
private fun ControlFullScreenLauncher(
    callbacks: ControlScreenCallbacks,
    activePane: ControlPane,
    gamepadState: com.example.ui.components.VirtualGamepadControllerState,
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
    onCycleStyle: () -> Unit,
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
    keyboardMechanicalMode: Boolean,
    onKeyboardMechanicalModeChange: (Boolean) -> Unit,
    keyboardT9Mode: Boolean,
    onSelectKeyboardMode: (com.example.ui.components.DockKeyboardMode) -> Unit,
    t9Language: com.example.ui.components.T9Language,
    onT9LanguageChange: (com.example.ui.components.T9Language) -> Unit,
    mechSwitchSound: com.example.ui.components.MechSwitchSound,
    onMechSwitchSoundChange: (com.example.ui.components.MechSwitchSound) -> Unit,
    mechKeycapTheme: com.example.ui.components.MechKeycapTheme,
    onMechKeycapThemeChange: (com.example.ui.components.MechKeycapTheme) -> Unit,
    onSendKeyWithStickyMods: (Byte, Int?) -> Unit,
    onShowMediaMacrosDialog: () -> Unit,
    onShowMediaQuickKeyboard: () -> Unit,
    mediaMultimediaMode: Boolean,
    multimediaPointerSpeed: Float,
    onMultimediaPointerSpeedChange: (Float) -> Unit,
    multimediaScrollSpeed: Float,
    onMultimediaScrollSpeedChange: (Float) -> Unit,
    mediaTuneExpanded: Boolean,
    onToggleMediaTuneExpanded: () -> Unit,
    buttonLayout: com.example.ui.components.TouchpadButtonLayout,
    onButtonLayoutChange: (com.example.ui.components.TouchpadButtonLayout) -> Unit,
    keyboardLayout: com.example.ui.components.KeyboardLayoutVariant,
    mediaLayout: com.example.ui.components.MediaLayoutVariant
) {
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
        onEditGamepadLayoutModeChange = onEditGamepadLayoutModeChange,
        onSetGamepadControlOffsets = callbacks.onSetGamepadControlOffsets,
        onRenameButtonBoxLabel = callbacks.onSetGamepadButtonBoxLabel,
        onHidWheelReport = callbacks.onHidWheelReport,
        onHidFlightReport = callbacks.onHidFlightReport,
        onHidMotionReport = callbacks.onHidMotionReport,
        onHidButtonBoxReport = callbacks.onHidButtonBoxReport,
        onHidAdvancedExtras = callbacks.onHidAdvancedExtras,
        onHidAdvancedGyroAxes = callbacks.onHidAdvancedGyroAxes,
        onResetHidGamepad = callbacks.onResetHidGamepad,
        onCycleStyle = onCycleStyle,
        onSetGamepadGyro = callbacks.onSetGamepadGyro,
        onHidMouseMove = callbacks.onHidMouseMove,
        onHidMouseClick = callbacks.onHidMouseClick,
        onScrcpyMouseMove = callbacks.onScrcpyMouseMove,
        onScrcpyMouseClick = callbacks.onScrcpyMouseClick,
        onShowGamepadCustomize = onShowGamepadCustomize,
        onToggleAmoled = onToggleAmoled,
        onToggleRotate = onToggleRotate,
        onExitFullScreen = onExitFullScreen,
        onRequestLandscape = onRequestLandscape,
        airMouseMode = airMouseMode,
        airMouseLeftHeld = airMouseLeftHeld,
        trackpadSensitivity = trackpadSensitivity,
        dragLocked = dragLocked,
        sensorController = sensorController,
        effectiveMouseMove = effectiveMouseMove,
        effectiveMouseClick = effectiveMouseClick,
        effectiveSetMouseButton = effectiveSetMouseButton,
        effectiveZoomWheel = effectiveZoomWheel,
        onAdbTap = callbacks.onAdbTap,
        onAdbSwipe = callbacks.onAdbSwipe,
        onSetShowKeyboardModifiers = callbacks.onSetShowKeyboardModifiers,
        onHidText = callbacks.onHidText,
        onAdbText = callbacks.onAdbText,
        onHidKeyTap = callbacks.onHidKeyTap,
        onAdbKey = callbacks.onAdbKey,
        onDispatchRemoteDesktopInput = callbacks.onDispatchRemoteDesktopInput,
        keyboardMechanicalMode = keyboardMechanicalMode,
        onKeyboardMechanicalModeChange = onKeyboardMechanicalModeChange,
        keyboardT9Mode = keyboardT9Mode,
        onSelectKeyboardMode = onSelectKeyboardMode,
        t9Language = t9Language,
        onT9LanguageChange = onT9LanguageChange,
        mechSwitchSound = mechSwitchSound,
        onMechSwitchSoundChange = onMechSwitchSoundChange,
        mechKeycapTheme = mechKeycapTheme,
        onMechKeycapThemeChange = onMechKeycapThemeChange,
        onHidConsumerKey = callbacks.onHidConsumerKey,
        onSendKeyWithStickyMods = onSendKeyWithStickyMods,
        onExecuteMediaMacro = callbacks.onExecuteMediaMacro,
        onShowMediaMacrosDialog = onShowMediaMacrosDialog,
        onShowMediaQuickKeyboard = onShowMediaQuickKeyboard,
        mediaMultimediaMode = mediaMultimediaMode,
        multimediaPointerSpeed = multimediaPointerSpeed,
        onMultimediaPointerSpeedChange = onMultimediaPointerSpeedChange,
        multimediaScrollSpeed = multimediaScrollSpeed,
        onMultimediaScrollSpeedChange = onMultimediaScrollSpeedChange,
        mediaTuneExpanded = mediaTuneExpanded,
        onToggleMediaTuneExpanded = onToggleMediaTuneExpanded,
        buttonLayout = buttonLayout,
        onButtonLayoutChange = onButtonLayoutChange,
        keyboardLayout = keyboardLayout,
        mediaLayout = mediaLayout
    )
}


@Composable
internal fun ControlModeTabBar(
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
    onEnterFullScreen: () -> Unit,
    mouseLayout: com.example.ui.components.MouseLayoutVariant = com.example.ui.components.MouseLayoutVariant.TRACKPAD,
    mouseQuickSlots: List<com.example.ui.components.MouseLayoutVariant> = com.example.ui.components.MouseLayoutVariant.DEFAULT_SLOTS,
    onCycleMouseSlot: () -> Unit = onToggleAirMouse,
    onOpenMouseSlots: () -> Unit = {},
    onSelectMouseLayout: (com.example.ui.components.MouseLayoutVariant) -> Unit = {},
    onOpenTouchpadOptions: () -> Unit = {},
    keyboardLayout: com.example.ui.components.KeyboardLayoutVariant = com.example.ui.components.KeyboardLayoutVariant.LIVE,
    keyboardQuickSlots: List<com.example.ui.components.KeyboardLayoutVariant> = com.example.ui.components.KeyboardLayoutVariant.DEFAULT_SLOTS,
    onCycleKeyboardSlot: () -> Unit = {},
    onOpenKeyboardSlots: () -> Unit = {},
    onSelectKeyboardLayout: (com.example.ui.components.KeyboardLayoutVariant) -> Unit = {},
    mediaLayout: com.example.ui.components.MediaLayoutVariant = com.example.ui.components.MediaLayoutVariant.REMOTE,
    mediaQuickSlots: List<com.example.ui.components.MediaLayoutVariant> = com.example.ui.components.MediaLayoutVariant.DEFAULT_SLOTS,
    onCycleMediaSlot: () -> Unit = {},
    onOpenMediaSlots: () -> Unit = {},
    onSelectMediaLayout: (com.example.ui.components.MediaLayoutVariant) -> Unit = {}
) {
    val haptics = LocalHapticFeedback.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val popupOffsetPx = remember(density) { with(density) { (-64).dp.roundToPx() } }
    val slotsMoreLabel = stringResource(R.string.control_slots_more)
    val airMouseLabel = stringResource(R.string.control_mode_air_mouse)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        panes.forEach { pane ->
            val selected = activePane == pane
            val paneIcon = when (pane) {
                ControlPane.TRACKPAD ->
                    if (airMouseMode || mouseLayout == com.example.ui.components.MouseLayoutVariant.AIR_MOUSE) {
                        Icons.Filled.Mouse
                    } else {
                        mouseLayout.iconVector()
                    }
                ControlPane.GAMEPAD -> activeGamepadQuickSlot.iconVector()
                ControlPane.KEYBOARD -> keyboardLayout.iconVector()
                ControlPane.MEDIA -> mediaLayout.iconVector()
            }
            val paneContentDescription = when (pane) {
                ControlPane.TRACKPAD -> if (airMouseMode) airMouseLabel else stringResource(mouseLayout.labelRes)
                ControlPane.GAMEPAD -> activeGamepadQuickSlot.label
                ControlPane.KEYBOARD -> stringResource(keyboardLayout.labelRes)
                ControlPane.MEDIA -> stringResource(mediaLayout.labelRes)
            }
            val slotCount: Int
            val activeSlotIndex: Int
            when (pane) {
                ControlPane.TRACKPAD -> {
                    slotCount = mouseQuickSlots.size
                    activeSlotIndex = mouseQuickSlots.indexOf(mouseLayout)
                }
                ControlPane.GAMEPAD -> {
                    slotCount = gamepadQuickSlots.size
                    activeSlotIndex = gamepadQuickSlots.indexOf(activeGamepadQuickSlot)
                }
                ControlPane.KEYBOARD -> {
                    slotCount = keyboardQuickSlots.size
                    activeSlotIndex = keyboardQuickSlots.indexOf(keyboardLayout)
                }
                ControlPane.MEDIA -> {
                    slotCount = mediaQuickSlots.size
                    activeSlotIndex = mediaQuickSlots.indexOf(mediaLayout)
                }
            }
            val paneStripChoices = when (pane) {
                ControlPane.TRACKPAD -> mouseQuickSlots.map { variant ->
                    com.example.ui.components.StripChoice(
                        id = "mouse_${variant.id}",
                        label = stringResource(variant.labelRes),
                        selected = selected && mouseLayout == variant,
                        icon = variant.iconVector(),
                        iconOnly = true
                    ) { onSelectMouseLayout(variant) }
                } + com.example.ui.components.StripChoice(
                    id = "edit_mouse_slots",
                    label = slotsMoreLabel,
                    selected = false,
                    icon = Icons.Filled.ViewCarousel,
                    iconOnly = true,
                    isAction = true
                ) { onOpenMouseSlots() }
                ControlPane.GAMEPAD -> gamepadQuickSlots.map { slot ->
                    com.example.ui.components.StripChoice(
                        id = "slot_${slot.id}",
                        label = slot.label,
                        selected = selected && activeGamepadQuickSlot == slot,
                        icon = slot.iconVector(),
                        iconOnly = true
                    ) { onApplyGamepadSlot(slot) }
                } + com.example.ui.components.StripChoice(
                    id = "edit_gamepad_slots",
                    label = slotsMoreLabel,
                    selected = false,
                    icon = Icons.Filled.ViewCarousel,
                    iconOnly = true,
                    isAction = true
                ) { onOpenGamepadSlots() }
                ControlPane.KEYBOARD -> keyboardQuickSlots.map { variant ->
                    com.example.ui.components.StripChoice(
                        id = "kb_${variant.id}",
                        label = stringResource(variant.labelRes),
                        selected = selected && keyboardLayout == variant,
                        icon = variant.iconVector(),
                        iconOnly = true
                    ) { onSelectKeyboardLayout(variant) }
                } + com.example.ui.components.StripChoice(
                    id = "edit_kb_slots",
                    label = slotsMoreLabel,
                    selected = false,
                    icon = Icons.Filled.ViewCarousel,
                    iconOnly = true,
                    isAction = true
                ) { onOpenKeyboardSlots() }
                ControlPane.MEDIA -> mediaQuickSlots.map { variant ->
                    com.example.ui.components.StripChoice(
                        id = "media_${variant.id}",
                        label = stringResource(variant.labelRes),
                        selected = selected && mediaLayout == variant,
                        icon = variant.iconVector(),
                        iconOnly = true
                    ) { onSelectMediaLayout(variant) }
                } + com.example.ui.components.StripChoice(
                    id = "edit_media_slots",
                    label = slotsMoreLabel,
                    selected = false,
                    icon = Icons.Filled.ViewCarousel,
                    iconOnly = true,
                    isAction = true
                ) { onOpenMediaSlots() }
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
                popupOffset = androidx.compose.ui.unit.IntOffset(0, popupOffsetPx),
                fillSurfaceWidth = true,
                onClick = {
                    if (selected) {
                        when (pane) {
                            ControlPane.TRACKPAD -> onCycleMouseSlot()
                            ControlPane.GAMEPAD -> onCycleGamepadSlot()
                            ControlPane.KEYBOARD -> onCycleKeyboardSlot()
                            ControlPane.MEDIA -> onCycleMediaSlot()
                        }
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } else {
                        onSelectPane(pane)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .testTag("control_pane_${pane.name.lowercase()}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                ) {
                    val paneLabel = stringResource(pane.labelRes)
                    Icon(
                        imageVector = paneIcon,
                        contentDescription = paneContentDescription.takeUnless { it.equals(paneLabel, ignoreCase = true) },
                        tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (selected) paneContentDescription else paneLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 1.dp)
                    ) {
                        repeat(slotCount.coerceIn(1, 5)) { dotIdx ->
                            val isActiveDot = selected && dotIdx == activeSlotIndex
                            Box(
                                modifier = Modifier
                                    .size(if (isActiveDot) 5.dp else 3.5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isActiveDot -> MaterialTheme.colorScheme.primary
                                            selected -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.28f)
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                                        }
                                    )
                            )
                        }
                    }
                }
            }
        }
        Surface(
            onClick = onEnterFullScreen,
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .heightIn(min = 56.dp)
                .testTag("control_fullscreen_toggle_btn")
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                val isMechLandscapeFullscreen = activePane == ControlPane.KEYBOARD &&
                    keyboardMechanicalMode && !keyboardT9Mode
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

private fun hidUsageToAndroidKeyCode(usage: Byte): Int? = when (usage.toInt() and 0xFF) {
    in 0x04..0x1D -> android.view.KeyEvent.KEYCODE_A + ((usage.toInt() and 0xFF) - 0x04)
    in 0x1E..0x26 -> android.view.KeyEvent.KEYCODE_1 + ((usage.toInt() and 0xFF) - 0x1E)
    0x27 -> android.view.KeyEvent.KEYCODE_0
    0x28 -> android.view.KeyEvent.KEYCODE_ENTER
    0x29 -> android.view.KeyEvent.KEYCODE_ESCAPE
    0x2A -> android.view.KeyEvent.KEYCODE_DEL
    0x2B -> android.view.KeyEvent.KEYCODE_TAB
    0x2C -> android.view.KeyEvent.KEYCODE_SPACE
    0x2D -> android.view.KeyEvent.KEYCODE_MINUS
    0x2E -> android.view.KeyEvent.KEYCODE_EQUALS
    0x2F -> android.view.KeyEvent.KEYCODE_LEFT_BRACKET
    0x30 -> android.view.KeyEvent.KEYCODE_RIGHT_BRACKET
    0x31 -> android.view.KeyEvent.KEYCODE_BACKSLASH
    0x33 -> android.view.KeyEvent.KEYCODE_SEMICOLON
    0x34 -> android.view.KeyEvent.KEYCODE_APOSTROPHE
    0x35 -> android.view.KeyEvent.KEYCODE_GRAVE
    0x36 -> android.view.KeyEvent.KEYCODE_COMMA
    0x37 -> android.view.KeyEvent.KEYCODE_PERIOD
    0x38 -> android.view.KeyEvent.KEYCODE_SLASH
    in 0x3A..0x45 -> android.view.KeyEvent.KEYCODE_F1 + ((usage.toInt() and 0xFF) - 0x3A)
    0x49 -> android.view.KeyEvent.KEYCODE_INSERT
    0x4A -> android.view.KeyEvent.KEYCODE_MOVE_HOME
    0x4B -> android.view.KeyEvent.KEYCODE_PAGE_UP
    0x4C -> android.view.KeyEvent.KEYCODE_FORWARD_DEL
    0x4D -> android.view.KeyEvent.KEYCODE_MOVE_END
    0x4E -> android.view.KeyEvent.KEYCODE_PAGE_DOWN
    0x4F -> android.view.KeyEvent.KEYCODE_DPAD_RIGHT
    0x50 -> android.view.KeyEvent.KEYCODE_DPAD_LEFT
    0x51 -> android.view.KeyEvent.KEYCODE_DPAD_DOWN
    0x52 -> android.view.KeyEvent.KEYCODE_DPAD_UP
    else -> null
}



