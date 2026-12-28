package com.example.ui.screens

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.DsuServerStatus
import com.example.core.hid.HidControllerProfile
import com.example.core.model.AdbConnectionState
import com.example.core.model.MediaRemoteMacro
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.rdp.FreeRdpSessionState
import com.example.core.terminal.DockTerminalContext
import com.example.core.vnc.VncSessionState
import com.example.data.DockSettings
import com.example.data.GamepadControlOffset
import com.example.data.GamepadStyle
import com.example.data.TrackpadAccelCurve
import com.example.data.VolumeKeyClickMode
import com.example.ui.components.DockKeyboardMode
import com.example.ui.components.DockTerminalOverlay
import com.example.ui.components.GamepadQuickSlot
import com.example.ui.components.KeyboardLayoutVariant
import com.example.ui.components.LocalIsAndroidTv
import com.example.ui.components.MechKeycapTheme
import com.example.ui.components.MechSwitchSound
import com.example.ui.components.MediaLayoutVariant
import com.example.ui.components.MouseLayoutVariant
import com.example.ui.components.StandardTransportCycleTile
import com.example.ui.components.StripChoice
import com.example.ui.components.T9Language
import com.example.ui.components.VirtualGamepadControllerState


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
    freeRdpSessionState: FreeRdpSessionState = FreeRdpSessionState(),
    deskflowConnected: Boolean = false,
    deskflowStatusDetail: String = "",
    sunshineHost: String,
    dsuServerStatus: DsuServerStatus,
    hidState: BluetoothHidState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    availableShareTargets: List<ShareInputTarget>,
    shareTarget: ShareInputTarget,
    selectedTarget: String?,
    sharing: Boolean,
    padDevices: List<Pair<Int, String>>,
    source: Int?,
    streamTelemetry: StreamTelemetry,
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
    onRefreshHosts: () -> Unit,
    onOpenConnectionHub: () -> Unit = {},
    onConnectHost: (String) -> Unit,
    scrcpyControlConnected: Boolean = false,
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
    mouseQuickSlots: List<MouseLayoutVariant> = MouseLayoutVariant.DEFAULT_SLOTS,
    onCycleMouseSlot: () -> Unit = {},
    onOpenMouseSlots: () -> Unit = {},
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
    onOpenMediaSlots: () -> Unit = {},
    touchpadButtonLayout: com.example.ui.components.TouchpadButtonLayout = com.example.ui.components.TouchpadButtonLayout.THREE,
    onTouchpadButtonLayoutChange: (com.example.ui.components.TouchpadButtonLayout) -> Unit = {}
) {
    val uhidShareActive = streamTelemetry.isStreaming && streamTelemetry.transportLabel.startsWith("UHID")
    val isLiveConnected = when (transport) {
        ControlTransport.ALL -> (hidState.connectedHostName != null) ||
            (adbState == AdbConnectionState.CONNECTED && scrcpyControlConnected) ||
            moonlightSessionState.enetConnected ||
            (vncSessionState.isConnected && vncSessionState.inputReady) ||
            freeRdpSessionState.isConnected ||
            deskflowConnected ||
            sharing ||
            uhidShareActive
        ControlTransport.REMOTE_DESKTOP -> when (effectiveRdMode) {
            RemoteMode.VNC -> vncSessionState.isConnected && vncSessionState.inputReady
            RemoteMode.MOONLIGHT -> moonlightSessionState.enetConnected
            RemoteMode.RDP -> freeRdpSessionState.isConnected
            RemoteMode.DESKFLOW -> deskflowConnected
            else -> false
        }
        ControlTransport.BLUETOOTH_HID -> hidState.connectedHostName != null
        ControlTransport.SCRCPY -> adbState == AdbConnectionState.CONNECTED && scrcpyControlConnected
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
        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.RDP && freeRdpSessionState.isConnected -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.RDP -> MaterialTheme.colorScheme.tertiary
        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.DESKFLOW && deskflowConnected -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.DESKFLOW -> MaterialTheme.colorScheme.tertiary
        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.MOONLIGHT && moonlightSessionState.enetConnected -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.MOONLIGHT && moonlightSessionState.hostInfo?.isPaired == true -> MaterialTheme.colorScheme.primary
        transport == ControlTransport.REMOTE_DESKTOP -> MaterialTheme.colorScheme.tertiary
        transport == ControlTransport.BLUETOOTH_HID && hidState.connectedHostName != null -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.SCRCPY && adbState == AdbConnectionState.CONNECTED && scrcpyControlConnected -> MaterialTheme.colorScheme.secondary
        transport == ControlTransport.SCRCPY && adbState == AdbConnectionState.CONNECTED -> MaterialTheme.colorScheme.tertiary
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
            freeRdpSessionState.isConnected -> "$activeModeSummary · RDP"
            deskflowConnected -> "$activeModeSummary · Deskflow"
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
            RemoteMode.RDP -> "${freeRdpSessionState.endpoint.ifBlank { "Windows RD" }} · RDP"
            RemoteMode.DESKFLOW -> "Deskflow · KVM"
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
                                            stringResource(R.string.control_share_pad_live)
                                        transport == ControlTransport.SHARE_INPUT && uhidShareActive ->
                                            stringResource(R.string.control_uhid_share_live_fmt, padDevices.size)
                                        transport == ControlTransport.SHARE_INPUT ->
                                            stringResource(R.string.control_share_transport_hint)
                                        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.VNC && vncSessionState.inputReady ->
                                            stringResource(R.string.control_rfb_input_on)
                                        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.VNC ->
                                            stringResource(R.string.control_vnc_standby)
                                        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.RDP && freeRdpSessionState.isConnected ->
                                            "RDP live · ${freeRdpSessionState.routeLabel.ifBlank { "input ready" }}"
                                        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.RDP ->
                                            "RDP standby"
                                        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.DESKFLOW && deskflowConnected ->
                                            "Deskflow KVM live"
                                        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.DESKFLOW ->
                                            "Deskflow standby"
                                        transport == ControlTransport.REMOTE_DESKTOP && effectiveRdMode == RemoteMode.MOONLIGHT && moonlightSessionState.enetConnected ->
                                            stringResource(R.string.control_gs_live)
                                        transport == ControlTransport.REMOTE_DESKTOP ->
                                            stringResource(R.string.control_gs_ready)
                                        transport == ControlTransport.BLUETOOTH_HID && hidState.connectedHostName != null ->
                                            stringResource(R.string.control_hid_live)
                                        transport == ControlTransport.BLUETOOTH_HID && hidState.isRegistered ->
                                            stringResource(R.string.control_hid_ready)
                                        transport == ControlTransport.SCRCPY && adbState == AdbConnectionState.CONNECTED ->
                                            stringResource(R.string.control_scrcpy_adb_live)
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

                    val isMultimediaActive = mediaLayout == MediaLayoutVariant.MULTIMEDIA || mediaMultimediaMode
                    val isKeyboardTuneSupported = keyboardLayout == KeyboardLayoutVariant.LIVE ||
                        keyboardLayout == KeyboardLayoutVariant.MECHANICAL ||
                        keyboardLayout == KeyboardLayoutVariant.T9 ||
                        keyboardLayout == KeyboardLayoutVariant.STREAM_DECK
                    val showHeaderTuneButton = activePane != ControlPane.KEYBOARD || isKeyboardTuneSupported
                    if (showHeaderTuneButton) {
                        val tuneActive = (activePane == ControlPane.TRACKPAD && speedPanelExpanded) ||
                            (activePane == ControlPane.KEYBOARD &&
                                keyboardLayout != KeyboardLayoutVariant.STREAM_DECK &&
                                keyboardTuneExpanded) ||
                            (activePane == ControlPane.MEDIA && isMultimediaActive && mediaTuneExpanded)
                        Surface(
                            onClick = {
                                onConnectionExpandedChange(false)
                                when (activePane) {
                                    ControlPane.TRACKPAD -> onSpeedPanelExpandedChange(!speedPanelExpanded)
                                    ControlPane.GAMEPAD -> onShowGamepadCustomize()
                                    ControlPane.KEYBOARD -> if (keyboardLayout == KeyboardLayoutVariant.STREAM_DECK) {
                                        onShowMediaMacrosDialog()
                                    } else {
                                        onToggleKeyboardTuneExpanded()
                                    }
                                    ControlPane.MEDIA -> if (isMultimediaActive) {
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
                                        ControlPane.KEYBOARD -> if (keyboardLayout == KeyboardLayoutVariant.STREAM_DECK) {
                                            stringResource(R.string.tune_open_macros_cd)
                                        } else {
                                            "Tune keyboard options"
                                        }
                                        ControlPane.MEDIA -> if (isMultimediaActive) {
                                            "Tune pointer and scroll speed"
                                        } else {
                                            "Open media macros"
                                        }
                                    },
                                    tint = if (tuneActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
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
                    freeRdpSessionState = freeRdpSessionState,
                    deskflowConnected = deskflowConnected,
                    deskflowStatusDetail = deskflowStatusDetail,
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
                    onRefreshHosts = onRefreshHosts,
                    onOpenConnectionHub = onOpenConnectionHub,
                    onConnectHost = onConnectHost,
                    scrcpyControlConnected = scrcpyControlConnected,
                    onConnectScrcpyControl = onConnectScrcpyControl,
                    onScrcpyExpandNotifs = onScrcpyExpandNotifs,
                    onScrcpyRotate = onScrcpyRotate,
                    onScrcpyBackOrWake = onScrcpyBackOrWake,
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
                    onEnterFullScreen = onEnterFullScreen,
                    mouseLayout = mouseLayout,
                    mouseQuickSlots = mouseQuickSlots,
                    onCycleMouseSlot = { onCycleMouseSlot(); onConnectionExpandedChange(false) },
                    onOpenMouseSlots = { onOpenMouseSlots(); onConnectionExpandedChange(false) },
                    onSelectMouseLayout = { variant ->
                        onSelectPane(ControlPane.TRACKPAD)
                        onSelectMouseLayout(variant)
                        onConnectionExpandedChange(false)
                    },
                    onOpenTouchpadOptions = {
                        onSelectPane(ControlPane.TRACKPAD)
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
                mediaLayout = mediaLayout,
                buttonLayout = touchpadButtonLayout,
                onButtonLayoutChange = onTouchpadButtonLayoutChange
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
