package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.core.rdp.FreeRdpSessionState
import com.example.core.vnc.VncSessionState
import com.example.data.DockSettings
import com.example.data.GamepadStyle
import com.example.ui.components.DockMotion
import com.example.ui.components.common.HeaderActionGrid
import com.example.ui.components.common.HeaderActionItem
import com.example.ui.components.common.HeaderActionTone
import com.example.ui.components.common.HeaderCompactStatusRow
import com.example.ui.components.common.HeaderDrawerCard
import com.example.ui.components.common.HeaderDrawerDivider
import com.example.ui.components.common.HeaderDrawerSectionLabel
import com.example.ui.components.common.HeaderSegmentItem
import com.example.ui.components.common.HeaderSegmentedRow
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.BluetoothConnected
import com.example.ui.icons.filled.BluetoothSearching
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.Devices
import com.example.ui.icons.filled.Keyboard
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.PlayCircle
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.SwapVert
import com.example.ui.icons.filled.Terminal
import com.example.ui.icons.filled.Touchpad
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.Usb
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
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
    freeRdpSessionState: FreeRdpSessionState = FreeRdpSessionState(),
    deskflowConnected: Boolean = false,
    deskflowStatusDetail: String = "",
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
    onRefreshHosts: () -> Unit,
    onOpenConnectionHub: () -> Unit = {},
    onConnectHost: (String) -> Unit,
    scrcpyControlConnected: Boolean = false,
    onConnectScrcpyControl: () -> Unit,
    onScrcpyExpandNotifs: () -> Unit,
    onScrcpyRotate: () -> Unit,
    onScrcpyBackOrWake: (Boolean) -> Unit,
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
    val drawerScope = rememberCoroutineScope()
    AnimatedVisibility(
        visible = visible,
        enter = DockMotion.panelEnter,
        exit = DockMotion.panelExit
    ) {
        HeaderDrawerCard(
            maxHeight = 440.dp,
            modifier = Modifier.testTag("control_connection_dropdown_card")
        ) {
            // Zone 1: Full-width segmented Transport selector (zero clipping, localized)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HeaderDrawerSectionLabel(text = stringResource(R.string.drawer_section_transport))
                HeaderSegmentedRow(
                    items = availableTransports.map { option ->
                        val shortLabel = when (option) {
                            ControlTransport.ALL -> stringResource(R.string.stream_family_all_short)
                            ControlTransport.SCRCPY -> "scrcpy"
                            ControlTransport.BLUETOOTH_HID -> "BT"
                            ControlTransport.REMOTE_DESKTOP -> "RD"
                            ControlTransport.SHARE_INPUT -> "USB"
                        }
                        HeaderSegmentItem(
                            label = shortLabel,
                            icon = when (option) {
                                ControlTransport.ALL -> Icons.Filled.Devices
                                ControlTransport.REMOTE_DESKTOP -> Icons.Filled.DesktopWindows
                                ControlTransport.BLUETOOTH_HID -> Icons.Filled.Bluetooth
                                ControlTransport.SCRCPY -> Icons.Filled.Touchpad
                                ControlTransport.SHARE_INPUT -> Icons.Filled.Usb
                            },
                            selected = transport == option,
                            testTag = "control_input_chip_${option.shortCode.lowercase()}",
                            onClick = { onSelectTransport(option) }
                        )
                    }
                )
            }

            // Zone 2: Compact Connection Status (1-line rows in ALL mode; focused controls when a transport is selected)
            HeaderDrawerDivider()
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HeaderDrawerSectionLabel(text = stringResource(R.string.drawer_section_status))

                when (transport) {
                    ControlTransport.ALL -> {
                        val btConnected = !hidState.connectedHostName.isNullOrBlank()
                        HeaderCompactStatusRow(
                            title = "Bluetooth HID",
                            subtitle = if (btConnected) {
                                stringResource(R.string.control_status_connected_fmt, hidState.connectedHostName.orEmpty())
                            } else {
                                hidState.statusDetail
                            },
                            icon = if (btConnected) Icons.Filled.BluetoothConnected else Icons.Filled.Bluetooth,
                            active = btConnected,
                            actionLabel = when {
                                btConnected -> stringResource(R.string.action_disconnect)
                                !hidState.isRegistered -> stringResource(R.string.control_enable_bt_hid)
                                else -> stringResource(R.string.conn_bt_pair_in_connection)
                            },
                            actionDestructive = btConnected,
                            actionTestTag = if (btConnected) "hid_disconnect_btn" else "hid_enable_btn",
                            onActionClick = {
                                when {
                                    btConnected -> onDisconnectHost()
                                    !hidState.isRegistered -> onEnableHid()
                                    else -> {
                                        onCollapseDrawer()
                                        onOpenConnectionHub()
                                    }
                                }
                            },
                            onRowClick = { onSelectTransport(ControlTransport.BLUETOOTH_HID) },
                            modifier = Modifier.testTag("merged_solution_card_bt")
                        )

                        val adbReady = adbState == AdbConnectionState.CONNECTED
                        val scrcpyActive = adbReady && scrcpyControlConnected
                        HeaderCompactStatusRow(
                            title = "scrcpy",
                            subtitle = when {
                                scrcpyActive -> stringResource(R.string.control_scrcpy_socket_live_fmt, connectedEndpoint ?: "ADB")
                                adbReady -> stringResource(R.string.control_scrcpy_ctrl_offline_fmt, connectedEndpoint ?: "ADB")
                                else -> stringResource(R.string.control_status_standby)
                            },
                            icon = Icons.Filled.Touchpad,
                            active = scrcpyActive,
                            actionLabel = stringResource(
                                if (scrcpyActive) R.string.control_scrcpy_reconnect else R.string.control_scrcpy_connect
                            ),
                            actionTestTag = "control_scrcpy_connect_chip",
                            onActionClick = onConnectScrcpyControl,
                            onRowClick = { onSelectTransport(ControlTransport.SCRCPY) },
                            modifier = Modifier.testTag("merged_solution_card_scp")
                        )

                        val rdActive = moonlightSessionState.enetConnected ||
                            vncSessionState.isConnected ||
                            freeRdpSessionState.isConnected ||
                            deskflowConnected
                        HeaderCompactStatusRow(
                            title = stringResource(R.string.stream_family_rd),
                            subtitle = when {
                                moonlightSessionState.enetConnected -> "Moonlight LIVE"
                                vncSessionState.isConnected -> "VNC LIVE"
                                freeRdpSessionState.isConnected -> "RDP LIVE"
                                deskflowConnected -> "Deskflow LIVE"
                                else -> "${activeRdMode.shortLabel} · ${stringResource(R.string.control_status_ready)}"
                            },
                            icon = Icons.Filled.DesktopWindows,
                            active = rdActive,
                            actionLabel = stringResource(R.string.control_rd_setup),
                            actionTestTag = "control_rd_open_remote_tab_btn",
                            onActionClick = {
                                onCollapseDrawer()
                                onOpenRemoteDesktopTab()
                            },
                            onRowClick = { onSelectTransport(ControlTransport.REMOTE_DESKTOP) },
                            modifier = Modifier.testTag("merged_solution_card_rd")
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
                        val btActions = buildList {
                            if (!hidState.isRegistered) {
                                add(
                                    HeaderActionItem(
                                        label = stringResource(R.string.control_enable_bt_hid),
                                        icon = Icons.Filled.Bluetooth,
                                        selected = true,
                                        testTag = "hid_enable_btn",
                                        onClick = onEnableHid
                                    )
                                )
                            } else if (hidState.connectedHostName != null) {
                                add(
                                    HeaderActionItem(
                                        label = stringResource(R.string.action_disconnect),
                                        icon = Icons.Filled.LinkOff,
                                        tone = HeaderActionTone.DESTRUCTIVE,
                                        testTag = "hid_disconnect_btn",
                                        onClick = onDisconnectHost
                                    )
                                )
                            }
                            add(
                                HeaderActionItem(
                                    label = stringResource(R.string.conn_bt_pair_in_connection),
                                    icon = Icons.Filled.BluetoothSearching,
                                    testTag = "hid_open_connection_hub_btn_expanded",
                                    onClick = {
                                        onCollapseDrawer()
                                        onOpenConnectionHub()
                                    }
                                )
                            )
                            add(
                                HeaderActionItem(
                                    label = stringResource(R.string.action_refresh),
                                    icon = Icons.Filled.Refresh,
                                    testTag = "hid_refresh_hosts_btn",
                                    onClick = onRefreshHosts
                                )
                            )
                        }
                        HeaderActionGrid(items = btActions, columns = 2)

                        if (hidState.bondedHosts.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                        val hidTag = matchedProfile.hidProfileId.takeIf { it.isNotBlank() }?.let { id ->
                                            HidControllerProfile.fromId(id).shortLabel
                                        }
                                        if (hidTag != null) "${matchedProfile.displayName} · $hidTag"
                                        else "${matchedProfile.displayName} · ${matchedProfile.role.shortBadge}"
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
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("hid_host_chip_${host.address}")
                                    )
                                }
                            }
                        }

                        Text(
                            text = "${activeHostProfile?.displayName ?: hidState.connectedHostName ?: stringResource(R.string.control_bt_peripheral)} · ${hidState.statusDetail}",
                            style = MonoTextStyle,
                            color = if (hidState.connectedHostName != null) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    ControlTransport.SCRCPY -> {
                        val adbReady = adbState == AdbConnectionState.CONNECTED
                        val scrcpyActive = adbReady && scrcpyControlConnected
                        HeaderActionGrid(
                            columns = 2,
                            items = listOf(
                                HeaderActionItem(
                                    label = stringResource(
                                        if (scrcpyActive) R.string.control_scrcpy_reconnect else R.string.control_scrcpy_connect
                                    ),
                                    icon = Icons.Filled.Touchpad,
                                    selected = scrcpyActive,
                                    tone = HeaderActionTone.SECONDARY,
                                    testTag = "control_scrcpy_connect_chip",
                                    onClick = onConnectScrcpyControl
                                ),
                                HeaderActionItem(
                                    label = stringResource(R.string.control_scrcpy_notifs),
                                    icon = Icons.Filled.KeyboardArrowDown,
                                    testTag = "control_scrcpy_notifs_chip",
                                    onClick = onScrcpyExpandNotifs
                                ),
                                HeaderActionItem(
                                    label = stringResource(R.string.control_scrcpy_rotate),
                                    icon = Icons.Filled.ScreenRotation,
                                    testTag = "control_scrcpy_rotate_chip",
                                    onClick = onScrcpyRotate
                                ),
                                HeaderActionItem(
                                    label = stringResource(R.string.control_scrcpy_back_wake),
                                    icon = Icons.Filled.PlayArrow,
                                    testTag = "control_scrcpy_back_wake_chip",
                                    onClick = {
                                        drawerScope.launch {
                                            onScrcpyBackOrWake(true)
                                            delay(50L)
                                            onScrcpyBackOrWake(false)
                                        }
                                    }
                                )
                            )
                        )
                        Text(
                            text = when {
                                scrcpyActive -> stringResource(R.string.control_scrcpy_socket_live_fmt, connectedEndpoint ?: "ADB")
                                adbReady -> stringResource(R.string.control_scrcpy_ctrl_offline_fmt, connectedEndpoint ?: "ADB")
                                else -> stringResource(R.string.control_status_standby)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (scrcpyActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    ControlTransport.REMOTE_DESKTOP -> {
                        if (availableRdModes.isNotEmpty()) {
                            HeaderSegmentedRow(
                                items = availableRdModes.map { rdMode ->
                                    HeaderSegmentItem(
                                        label = rdMode.shortLabel,
                                        selected = activeRdMode == rdMode,
                                        testTag = "control_rd_solution_${rdMode.id}",
                                        onClick = { onSelectRdModeId(rdMode.id) }
                                    )
                                }
                            )
                        }
                        val rdActions = buildList {
                            add(
                                HeaderActionItem(
                                    label = stringResource(R.string.control_rd_setup),
                                    icon = Icons.Filled.DesktopWindows,
                                    testTag = "control_rd_open_remote_tab_btn",
                                    onClick = {
                                        onCollapseDrawer()
                                        onOpenRemoteDesktopTab()
                                    }
                                )
                            )
                            if (activeRdMode == RemoteMode.MOONLIGHT) {
                                add(
                                    HeaderActionItem(
                                        label = "${settings.gamepadStyle.label} → ${moonlightVPlusConfig.controllerSpoof.shortLabel}",
                                        icon = Icons.Filled.SwapHoriz,
                                        selected = moonlightVPlusConfig.controllerSpoof != MoonlightControllerSpoof.AUTO,
                                        testTag = "control_gs_spoof_cycle_layout",
                                        onClick = cycleGamepadStyle
                                    )
                                )
                                add(
                                    HeaderActionItem(
                                        label = MoonlightControllerSpoof.AUTO.shortLabel,
                                        selected = moonlightVPlusConfig.controllerSpoof == MoonlightControllerSpoof.AUTO,
                                        testTag = "control_gs_spoof_auto",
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
                                        }
                                    )
                                )
                            }
                        }
                        HeaderActionGrid(items = rdActions, columns = 2)

                        if (activeRdMode == RemoteMode.VNC || activeRdMode == RemoteMode.RDP || activeRdMode == RemoteMode.DESKFLOW) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf("Ctrl+Alt+Del", "Alt+Tab", "Esc", "Tab", "Win").forEach { combo ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { onDispatchRemoteDesktopInput(activeRdMode, "Special $combo") },
                                        label = {
                                            Text(
                                                text = combo,
                                                style = MonoTextStyle,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("control_${activeRdMode.id}_special_${combo.lowercase().replace('+', '_')}")
                                    )
                                }
                            }
                        }

                        val moonlightActiveHighlight = activeRdMode == RemoteMode.MOONLIGHT &&
                            moonlightSessionState.enetConnected
                        val dsuBadge = if (dsuServerStatus.isRunning) "DSU:${dsuServerStatus.port} ON" else "DSU OFF"
                        Text(
                            text = when {
                                activeRdMode == RemoteMode.VNC && vncSessionState.inputReady ->
                                    "RFB LIVE · ${vncSessionState.endpoint}"
                                activeRdMode == RemoteMode.VNC ->
                                    "VNC · ${stringResource(R.string.control_status_ready)}"
                                activeRdMode == RemoteMode.RDP && freeRdpSessionState.isConnected ->
                                    "RDP LIVE · ${freeRdpSessionState.endpoint}"
                                activeRdMode == RemoteMode.RDP ->
                                    "RDP · ${freeRdpSessionState.statusDetail.ifBlank { stringResource(R.string.control_status_ready) }}"
                                activeRdMode == RemoteMode.DESKFLOW && deskflowConnected ->
                                    "Deskflow KVM LIVE · ${deskflowStatusDetail.ifBlank { "Connected" }}"
                                activeRdMode == RemoteMode.DESKFLOW ->
                                    "Deskflow · ${deskflowStatusDetail.ifBlank { stringResource(R.string.control_status_ready) }}"
                                moonlightActiveHighlight -> {
                                    val rttPart = if (moonlightSessionState.enetRttMs > 0f) {
                                        " ${moonlightSessionState.enetRttMs.toInt()}ms"
                                    } else ""
                                    "ENet · TX ${moonlightSessionState.enetPacketsSent} · ACK ${moonlightSessionState.enetPacketsAcknowledged}$rttPart · $dsuBadge"
                                }
                                else -> "ENet · ${moonlightSessionState.enetStatus} · $dsuBadge"
                            },
                            style = MonoTextStyle,
                            color = if (
                                (activeRdMode == RemoteMode.VNC && vncSessionState.inputReady) ||
                                (activeRdMode == RemoteMode.RDP && freeRdpSessionState.isConnected) ||
                                (activeRdMode == RemoteMode.DESKFLOW && deskflowConnected) ||
                                moonlightActiveHighlight
                            ) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    ControlTransport.SHARE_INPUT -> {
                        HeaderActionGrid(
                            columns = 1,
                            items = listOf(
                                HeaderActionItem(
                                    label = stringResource(R.string.control_share_input_short),
                                    icon = Icons.Filled.Usb,
                                    selected = true,
                                    tone = HeaderActionTone.SECONDARY,
                                    testTag = "control_drawer_goto_share_input",
                                    onClick = {
                                        onCollapseDrawer()
                                        onOpenShareInput()
                                    }
                                )
                            )
                        )
                    }
                }
            }

            // Zone 3: Active Input Pane Quick Actions (shared Share Input + Terminal footer row)
            HeaderDrawerDivider()
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HeaderDrawerSectionLabel(text = stringResource(R.string.drawer_section_quick_actions))

                when (activePane) {
                    ControlPane.TRACKPAD -> {
                        HeaderSegmentedRow(
                            items = listOf(
                                HeaderSegmentItem(
                                    label = stringResource(R.string.control_mode_trackpad),
                                    icon = Icons.Filled.Touchpad,
                                    selected = !airMouseMode,
                                    testTag = "control_drawer_mode_trackpad",
                                    onClick = { onSetAirMouseMode(false) }
                                ),
                                HeaderSegmentItem(
                                    label = stringResource(R.string.control_mode_air_mouse),
                                    icon = Icons.Filled.Mouse,
                                    selected = airMouseMode,
                                    testTag = "control_drawer_mode_airmouse",
                                    onClick = { onSetAirMouseMode(true) }
                                )
                            )
                        )
                        val trackpadActions = buildList {
                            add(
                                HeaderActionItem(
                                    label = "${"%.1f".format(activeMouseSensitivity)}x",
                                    icon = Icons.Filled.Tune,
                                    testTag = "control_drawer_mouse_speed",
                                    onClick = {
                                        onCollapseDrawer()
                                        onOpenMouseTuning()
                                    }
                                )
                            )
                            if (!airMouseMode) {
                                add(
                                    HeaderActionItem(
                                        label = stringResource(
                                            if (showPhysicalButtons) R.string.control_buttons_shown else R.string.control_buttons_hidden
                                        ),
                                        selected = showPhysicalButtons,
                                        testTag = "control_drawer_mouse_buttons",
                                        onClick = onTogglePhysicalButtons
                                    )
                                )
                            }
                            add(
                                HeaderActionItem(
                                    label = stringResource(R.string.control_natural_scroll),
                                    icon = Icons.Filled.SwapVert,
                                    selected = settings.naturalScroll,
                                    testTag = "control_drawer_natural_scroll",
                                    onClick = { onSetNaturalScroll(!settings.naturalScroll) }
                                )
                            )
                        }
                        HeaderActionGrid(items = trackpadActions, columns = 2)
                    }

                    ControlPane.GAMEPAD -> {
                        HeaderSegmentedRow(
                            items = GamepadStyle.entries.map { style ->
                                HeaderSegmentItem(
                                    label = style.label,
                                    icon = Icons.Filled.SportsEsports,
                                    selected = settings.gamepadStyle == style,
                                    testTag = "control_drawer_gamepad_${style.id}",
                                    onClick = { onSelectGamepadStyle(style) }
                                )
                            }
                        )
                        HeaderActionGrid(
                            columns = 2,
                            items = listOf(
                                HeaderActionItem(
                                    label = stringResource(if (gyroEnabled) R.string.gamepad_gyro_on else R.string.gamepad_gyro_off),
                                    icon = Icons.Filled.ScreenRotation,
                                    selected = gyroEnabled,
                                    testTag = "control_drawer_gamepad_gyro",
                                    onClick = onToggleGyro
                                ),
                                HeaderActionItem(
                                    label = stringResource(
                                        if (editGamepadLayoutMode) R.string.control_editing_layout else R.string.control_edit_layout
                                    ),
                                    selected = editGamepadLayoutMode,
                                    testTag = "control_drawer_gamepad_edit_layout",
                                    onClick = {
                                        onCollapseDrawer()
                                        onToggleEditGamepadLayout()
                                    }
                                ),
                                HeaderActionItem(
                                    label = stringResource(R.string.stream_tune_badge),
                                    icon = Icons.Filled.Tune,
                                    testTag = "control_drawer_gamepad_tune",
                                    onClick = {
                                        onCollapseDrawer()
                                        onOpenGamepadCustomize()
                                    }
                                )
                            )
                        )
                    }

                    ControlPane.KEYBOARD -> {
                        HeaderActionGrid(
                            columns = 1,
                            items = listOf(
                                HeaderActionItem(
                                    label = stringResource(
                                        if (settings.showKeyboardModifiers) R.string.control_kb_modifiers_on else R.string.control_kb_modifiers
                                    ),
                                    icon = Icons.Filled.Keyboard,
                                    selected = settings.showKeyboardModifiers,
                                    testTag = "control_drawer_kb_modifiers",
                                    onClick = onToggleKeyboardModifiers
                                )
                            )
                        )
                    }

                    ControlPane.MEDIA -> {
                        HeaderActionGrid(
                            columns = 1,
                            items = listOf(
                                HeaderActionItem(
                                    label = stringResource(R.string.control_media_macros),
                                    icon = Icons.Filled.PlayCircle,
                                    testTag = "control_drawer_media_macros",
                                    onClick = {
                                        onCollapseDrawer()
                                        onOpenMediaMacros()
                                    }
                                )
                            )
                        )
                    }
                }
                HeaderActionGrid(
                    columns = 2,
                    items = listOf(
                        HeaderActionItem(
                            label = stringResource(R.string.control_share_input_short),
                            icon = Icons.Filled.Usb,
                            tone = HeaderActionTone.SECONDARY,
                            selected = true,
                            testTag = "control_open_share_input_btn",
                            onClick = {
                                onCollapseDrawer()
                                onOpenShareInput()
                            }
                        ),
                        HeaderActionItem(
                            label = stringResource(R.string.stream_drawer_terminal),
                            icon = Icons.Filled.Terminal,
                            testTag = "control_open_terminal_btn",
                            onClick = {
                                onCollapseDrawer()
                                onOpenTerminal()
                            }
                        )
                    )
                )
            }
        }
    }
}
