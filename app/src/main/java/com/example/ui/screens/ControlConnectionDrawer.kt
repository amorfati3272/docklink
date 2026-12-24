package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.icons.filled.Devices
import com.example.ui.icons.filled.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.DsuServerStatus
import com.example.core.hid.HidControllerProfile
import com.example.core.model.AdbConnectionState
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.RemoteMode
import com.example.core.moonlight.MoonlightControllerSpoof
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.vnc.VncSessionState
import com.example.data.DockSettings
import com.example.data.GamepadStyle
import com.example.ui.components.DockMotion
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.BluetoothConnected
import com.example.ui.icons.filled.BluetoothSearching
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.SwapHoriz
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.ui.icons.filled.Keyboard
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.PlayCircle
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.SwapVert
import com.example.ui.icons.filled.Terminal
import com.example.ui.icons.filled.Touchpad
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.Usb
import com.example.ui.theme.MonoTextStyle

@Composable
internal fun ControlConnectionDrawer(
    visible: Boolean,
    transport: ControlTransport,
    availableTransports: List<ControlTransport>,
    onSelectTransport: (ControlTransport) -> Unit,
    onCollapseDrawer: () -> Unit,
    availableRdModes: List<RemoteMode>,
    activeRdMode: RemoteMode,
    onSelectRdModeId: (String) -> Unit,
    onOpenRemoteDesktopTab: () -> Unit,
    moonlightVPlusConfig: MoonlightVPlusConfig,
    moonlightSessionState: MoonlightSessionState,
    vncSessionState: VncSessionState,
    dsuServerStatus: DsuServerStatus,
    settings: DockSettings,
    hidState: BluetoothHidState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    cycleGamepadStyle: () -> Unit,
    onUpdateMoonlightVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit,
    onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit,
    onEnableHid: () -> Unit,
    onDisconnectHost: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onRefreshHosts: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onConnectHost: (String) -> Unit,
    onConnectScrcpyControl: () -> Unit,
    onScrcpyExpandNotifs: () -> Unit,
    onScrcpyRotate: () -> Unit,
    onScrcpyBackOrWake: (Boolean) -> Unit,
    availableShareTargets: List<ShareInputTarget> = ShareInputTarget.entries,
    shareTarget: ShareInputTarget = ShareInputTarget.ADB_UHID,
    onSelectShareTarget: (ShareInputTarget) -> Unit = {},
    shareTargetConnected: Boolean = false,
    padDevices: List<Pair<Int, String>> = emptyList(),
    sharedPadId: Int? = null,
    onToggleSharedPad: (Int) -> Unit = {},
    streamConfig: StreamConfig = StreamConfig(),
    streamTelemetry: StreamTelemetry = StreamTelemetry(),
    onUpdateStreamConfig: ((StreamConfig) -> StreamConfig) -> Unit = {},
    onStartInputPassthrough: () -> Unit = {},
    onStopInputPassthrough: () -> Unit = {},
    activePane: ControlPane = ControlPane.TRACKPAD,
    airMouseMode: Boolean = false,
    onSetAirMouseMode: (Boolean) -> Unit = {},
    activeMouseSensitivity: Float = 1.4f,
    showPhysicalButtons: Boolean = true,
    onTogglePhysicalButtons: () -> Unit = {},
    onSetNaturalScroll: (Boolean) -> Unit = {},
    onOpenMouseTuning: () -> Unit = {},
    onSelectGamepadStyle: (GamepadStyle) -> Unit = {},
    gyroEnabled: Boolean = false,
    onToggleGyro: () -> Unit = {},
    editGamepadLayoutMode: Boolean = false,
    onToggleEditGamepadLayout: () -> Unit = {},
    onOpenGamepadCustomize: () -> Unit = {},
    onToggleKeyboardModifiers: () -> Unit = {},
    onOpenMediaMacros: () -> Unit = {},
    onOpenTerminal: () -> Unit = {},
    onOpenShareInput: () -> Unit = {}
) {
    AnimatedVisibility(
        visible = visible,
        enter = DockMotion.panelEnter,
        exit = DockMotion.panelExit
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 3.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("control_connection_dropdown_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header: Title + dedicated Share Input button + Terminal + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Connection & Tools",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = {
                            onCollapseDrawer()
                            onOpenShareInput()
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("control_open_share_input_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Usb,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Share Input",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            onCollapseDrawer()
                            onOpenTerminal()
                        },
                        modifier = Modifier.testTag("control_header_terminal_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Terminal,
                            contentDescription = "Open Terminal",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onCollapseDrawer,
                        modifier = Modifier.testTag("control_drawer_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close dropdown",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

                // Section 1: Transport selector (virtual control transports only)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "TRANSPORT",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableTransports.forEach { option ->
                            val cleanLabel = when (option) {
                                ControlTransport.ALL -> "All"
                                ControlTransport.SCRCPY -> "scrcpy"
                                ControlTransport.BLUETOOTH_HID -> "Bluetooth"
                                ControlTransport.REMOTE_DESKTOP -> stringResource(R.string.transport_remote)
                                ControlTransport.SHARE_INPUT -> "Share"
                            }
                            FilterChip(
                                selected = transport == option,
                                onClick = { onSelectTransport(option) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = when (option) {
                                            ControlTransport.ALL -> Icons.Filled.Devices
                                            ControlTransport.REMOTE_DESKTOP -> Icons.Filled.DesktopWindows
                                            ControlTransport.BLUETOOTH_HID -> Icons.Filled.Bluetooth
                                            ControlTransport.SCRCPY -> Icons.Filled.Touchpad
                                            ControlTransport.SHARE_INPUT -> Icons.Filled.Usb
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = cleanLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (transport == option) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("control_input_chip_${option.shortCode.lowercase()}")
                            )
                        }
                    }
                }

                // Section 2: Active mode quick actions
                Text(
                    text = "QUICK ACTIONS",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

            // Active Input Pane Controls + Terminal shortcut (moved from per-pane sub-toolbars)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (activePane) {
                    ControlPane.TRACKPAD -> {
                        FilterChip(
                            selected = !airMouseMode,
                            onClick = { onSetAirMouseMode(false) },
                            leadingIcon = {
                                Icon(Icons.Filled.Touchpad, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.control_mode_trackpad),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("control_drawer_mode_trackpad")
                        )
                        FilterChip(
                            selected = airMouseMode,
                            onClick = { onSetAirMouseMode(true) },
                            leadingIcon = {
                                Icon(Icons.Filled.Mouse, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.control_mode_air_mouse),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("control_drawer_mode_airmouse")
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                onCollapseDrawer()
                                onOpenMouseTuning()
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = {
                                Text(
                                    text = "${"%.1f".format(activeMouseSensitivity)}x",
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("control_drawer_mouse_speed")
                        )
                        if (!airMouseMode) {
                            FilterChip(
                                selected = showPhysicalButtons,
                                onClick = onTogglePhysicalButtons,
                                label = {
                                    Text(
                                        text = stringResource(
                                            if (showPhysicalButtons) R.string.control_buttons_shown else R.string.control_buttons_hidden
                                        ),
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("control_drawer_mouse_buttons")
                            )
                        }
                        FilterChip(
                            selected = settings.naturalScroll,
                            onClick = { onSetNaturalScroll(!settings.naturalScroll) },
                            leadingIcon = {
                                Icon(Icons.Filled.SwapVert, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.control_natural_scroll),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("control_drawer_natural_scroll")
                        )
                    }

                    ControlPane.GAMEPAD -> {
                        GamepadStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.gamepadStyle == style,
                                onClick = { onSelectGamepadStyle(style) },
                                leadingIcon = {
                                    Icon(Icons.Filled.SportsEsports, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = {
                                    Text(
                                        text = style.label,
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("control_drawer_gamepad_${style.id}")
                            )
                        }
                        FilterChip(
                            selected = gyroEnabled,
                            onClick = onToggleGyro,
                            leadingIcon = {
                                Icon(Icons.Filled.ScreenRotation, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = {
                                Text(
                                    text = stringResource(if (gyroEnabled) R.string.gamepad_gyro_on else R.string.gamepad_gyro_off),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("control_drawer_gamepad_gyro")
                        )
                        FilterChip(
                            selected = editGamepadLayoutMode,
                            onClick = {
                                onCollapseDrawer()
                                onToggleEditGamepadLayout()
                            },
                            label = {
                                Text(
                                    text = if (editGamepadLayoutMode) "Editing Layout" else "Edit Layout",
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("control_drawer_gamepad_edit_layout")
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                onCollapseDrawer()
                                onOpenGamepadCustomize()
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.stream_tune_badge),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("control_drawer_gamepad_tune")
                        )
                    }

                    ControlPane.KEYBOARD -> {
                        FilterChip(
                            selected = settings.showKeyboardModifiers,
                            onClick = onToggleKeyboardModifiers,
                            leadingIcon = {
                                Icon(Icons.Filled.Keyboard, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = {
                                Text(
                                    text = if (settings.showKeyboardModifiers) "Modifiers ON" else "Modifiers",
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("control_drawer_kb_modifiers")
                        )
                    }

                    ControlPane.MEDIA -> {
                        FilterChip(
                            selected = false,
                            onClick = {
                                onCollapseDrawer()
                                onOpenMediaMacros()
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = {
                                Text(
                                    text = "Media Macros",
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("control_drawer_media_macros")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            Text(
                text = "HOSTS & STATUS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when (transport) {
                ControlTransport.ALL -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // 1. Bluetooth HID Solution
                        MergedSolutionCard(
                            title = "Bluetooth HID (BT)",
                            subtitle = if (hidState.connectedHostName != null) "Connected • ${hidState.connectedHostName}" else hidState.statusDetail,
                            icon = Icons.Filled.Bluetooth,
                            active = hidState.connectedHostName != null,
                            modifier = Modifier.testTag("merged_solution_card_bt")
                        ) {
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
                                        leadingIcon = { Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        label = { Text(stringResource(R.string.control_enable_bt_hid), style = MonoTextStyle) },
                                        modifier = Modifier.testTag("hid_enable_btn")
                                    )
                                } else if (hidState.connectedHostName != null) {
                                    FilterChip(
                                        selected = true,
                                        onClick = onDisconnectHost,
                                        leadingIcon = { Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        label = { Text(stringResource(R.string.action_disconnect), style = MonoTextStyle) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                                        ),
                                        modifier = Modifier.testTag("hid_disconnect_btn")
                                    )
                                }
                                FilterChip(
                                    selected = false,
                                    onClick = onMakeDiscoverable,
                                    leadingIcon = { Icon(Icons.Filled.BluetoothSearching, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    label = { Text(stringResource(R.string.control_pair_new_host), style = MonoTextStyle) },
                                    modifier = Modifier.testTag("hid_discoverable_btn")
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = onRefreshHosts,
                                    leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    label = { Text(stringResource(R.string.action_refresh), style = MonoTextStyle) },
                                    modifier = Modifier.testTag("hid_refresh_hosts_btn")
                                )
                                val btCtx = androidx.compose.ui.platform.LocalContext.current
                                val btController = (btCtx.applicationContext as? com.example.DockLinkApplication)?.bluetoothHidController
                                FilterChip(
                                    selected = hidState.isScanning,
                                    onClick = {
                                        if (hidState.isScanning) btController?.stopDiscoveryScan()
                                        else btController?.startDiscoveryScan()
                                    },
                                    leadingIcon = { Icon(Icons.Filled.BluetoothSearching, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    label = { Text(if (hidState.isScanning) "Scanning…" else "Scan Nearby", style = MonoTextStyle) },
                                    modifier = Modifier.testTag("hid_scan_nearby_btn")
                                )
                                hidState.bondedHosts.forEach { host ->
                                    val isConnected = hidState.connectedHostAddress == host.address
                                    FilterChip(
                                        selected = isConnected,
                                        onClick = {
                                            if (isConnected) onDisconnectHost()
                                            else onConnectHost(host.address)
                                        },
                                        leadingIcon = if (isConnected) { { Icon(Icons.Filled.BluetoothConnected, contentDescription = null, modifier = Modifier.size(14.dp)) } } else null,
                                        label = { Text(host.name, style = MonoTextStyle) },
                                        modifier = Modifier.testTag("hid_host_chip_${host.address}")
                                    )
                                }
                                hidState.discoveredHosts.forEach { host ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { btController?.pairAndConnectHost(host.address) },
                                        leadingIcon = { Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        label = { Text("Pair ${host.name}", style = MonoTextStyle) },
                                        modifier = Modifier.testTag("hid_discovered_chip_${host.address}")
                                    )
                                }
                            }
                        }

                        // 2. scrcpy / ADB Solution
                        MergedSolutionCard(
                            title = "scrcpy Control",
                            subtitle = if (adbState == AdbConnectionState.CONNECTED) "Connected • ${connectedEndpoint ?: ""}" else "ADB Standby",
                            icon = Icons.Filled.Touchpad,
                            active = adbState == AdbConnectionState.CONNECTED,
                            modifier = Modifier.testTag("merged_solution_card_scp")
                        ) {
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
                                    leadingIcon = { Icon(Icons.Filled.Touchpad, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    label = { Text("Connect Control", style = MonoTextStyle) },
                                    modifier = Modifier.testTag("control_scrcpy_connect_chip")
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = onScrcpyExpandNotifs,
                                    leadingIcon = { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    label = { Text("Notif Shade", style = MonoTextStyle) },
                                    modifier = Modifier.testTag("control_scrcpy_notifs_chip")
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = onScrcpyRotate,
                                    leadingIcon = { Icon(Icons.Filled.ScreenRotation, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    label = { Text("Rotate", style = MonoTextStyle) },
                                    modifier = Modifier.testTag("control_scrcpy_rotate_chip")
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        onScrcpyBackOrWake(true)
                                        onScrcpyBackOrWake(false)
                                    },
                                    leadingIcon = { Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    label = { Text("Back/Wake", style = MonoTextStyle) },
                                    modifier = Modifier.testTag("control_scrcpy_back_wake_chip")
                                )
                            }
                        }

                        // 3. Remote Desktop Solution
                        MergedSolutionCard(
                            title = "Remote Desktop (RD)",
                            subtitle = if (moonlightSessionState.enetConnected) "Moonlight LIVE" else if (vncSessionState.isConnected) "VNC LIVE" else "Ready",
                            icon = Icons.Filled.DesktopWindows,
                            active = moonlightSessionState.enetConnected || vncSessionState.isConnected,
                            modifier = Modifier.testTag("merged_solution_card_rd")
                        ) {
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
                                    leadingIcon = { Icon(Icons.Filled.DesktopWindows, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    label = { Text("Setup", style = MonoTextStyle) },
                                    modifier = Modifier.testTag("control_rd_open_remote_tab_btn")
                                )
                                availableRdModes.forEach { rdMode ->
                                    FilterChip(
                                        selected = activeRdMode == rdMode,
                                        onClick = { onSelectRdModeId(rdMode.id) },
                                        label = { Text(rdMode.title, style = MonoTextStyle) },
                                        modifier = Modifier.testTag("control_rd_solution_${rdMode.id}")
                                    )
                                }
                                if (activeRdMode == RemoteMode.MOONLIGHT) {
                                    FilterChip(
                                        selected = moonlightVPlusConfig.controllerSpoof != MoonlightControllerSpoof.AUTO,
                                        onClick = cycleGamepadStyle,
                                        leadingIcon = { Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        label = { Text("${settings.gamepadStyle.label} → ${moonlightVPlusConfig.controllerSpoof.shortLabel}", style = MonoTextStyle) },
                                        modifier = Modifier.testTag("control_gs_spoof_cycle_layout")
                                    )
                                }
                            }
                        }

                    }
                }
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
                                onClick = { onSelectRdModeId(rdMode.id) },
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
                                "ENet · TX ${moonlightSessionState.enetPacketsSent} · ACK ${moonlightSessionState.enetPacketsAcknowledged} · FAIL ${moonlightSessionState.enetPacketsFailed}$rttPart • $dsuBadge"
                            }
                            else ->
                                "ENet · ${moonlightSessionState.enetStatus} • $dsuBadge"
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
                                colors = FilterChipDefaults.filterChipColors(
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
                        val btCtx = androidx.compose.ui.platform.LocalContext.current
                        val btController = (btCtx.applicationContext as? com.example.DockLinkApplication)?.bluetoothHidController
                        FilterChip(
                            selected = hidState.isScanning,
                            onClick = {
                                if (hidState.isScanning) btController?.stopDiscoveryScan()
                                else btController?.startDiscoveryScan()
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.BluetoothSearching,
                                    contentDescription = "Scan nearby Bluetooth devices",
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (hidState.isScanning) "Scanning…" else "Scan Nearby",
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("hid_scan_nearby_btn_expanded")
                        )
                    }
                    if (hidState.discoveredHosts.isNotEmpty()) {
                        val btCtxDisc = androidx.compose.ui.platform.LocalContext.current
                        val btCtrlDisc = (btCtxDisc.applicationContext as? com.example.DockLinkApplication)?.bluetoothHidController
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            hidState.discoveredHosts.forEach { host ->
                                FilterChip(
                                    selected = false,
                                    onClick = { btCtrlDisc?.pairAndConnectHost(host.address) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Bluetooth,
                                            contentDescription = "Pair discovered Bluetooth host",
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = "Pair ${host.name}",
                                            style = MonoTextStyle,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier.testTag("hid_discovered_chip_exp_${host.address}")
                                )
                            }
                        }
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
                                            onCollapseDrawer()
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
                ControlTransport.SHARE_INPUT -> {
                    Surface(
                        onClick = {
                            onCollapseDrawer()
                            onOpenShareInput()
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("control_drawer_goto_share_input")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Usb,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Open Share Input Screen",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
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
private fun MergedSolutionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = title,
                        style = MonoTextStyle,
                        fontWeight = FontWeight.Bold,
                        color = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            content()
        }
    }
}

