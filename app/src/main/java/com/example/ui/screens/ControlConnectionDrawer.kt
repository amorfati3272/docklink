package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.example.ui.icons.filled.Touchpad
import com.example.ui.icons.filled.Tune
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
    onScrcpyBackOrWake: (Boolean) -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = DockMotion.panelEnter,
        exit = DockMotion.panelExit
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                availableTransports.forEach { option ->
                    FilterChip(
                        selected = transport == option,
                        onClick = { onSelectTransport(option) },
                        leadingIcon = {
                            Icon(
                                imageVector = when (option) {
                                    ControlTransport.REMOTE_DESKTOP -> Icons.Filled.DesktopWindows
                                    ControlTransport.BLUETOOTH_HID -> Icons.Filled.Bluetooth
                                    ControlTransport.SCRCPY -> Icons.Filled.Touchpad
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
                                "ENet connected · ${moonlightSessionState.enetPacketsSent} pkt$rttPart • $dsuBadge"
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
            }
        }
    }
}
