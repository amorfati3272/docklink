package com.example.ui.wear

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.hid.BluetoothHidState
import com.example.core.link.DeviceLinkState
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.link.transports.TransportLinkStatus
import com.example.core.power.BatteryPowerMode
import com.example.core.power.PowerBudgetState
import com.example.core.wear.WatchQuickShortcut
import com.example.core.wear.WearHubClient
import com.example.core.wear.WatchSyncPayload
import com.example.data.AppThemeMode
import com.example.data.DockSettings
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.MeshEmerald
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryAmber
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

enum class WearSettingsSubTab(val id: String, val label: String) {
    SHORTCUTS("shortcuts", "Shortcuts"),
    WEB("web", "Web"),
    SETTINGS("settings", "Settings")
}

/**
 * Adds Link transport & connection settings inside the Wear OS Link tab [LazyColumn]
 * so users can manage transports, auto-connect, incoming host mode, and discovered peers with the bezel.
 */
fun LazyListScope.wearLinkSettingsItems(
    autoConnectEnabled: Boolean,
    transportState: LinkTransportState,
    haptics: HapticFeedback,
    onFeedback: (String) -> Unit,
    onSetAutoConnectLink: (Boolean) -> Unit,
    onToggleLinkHostServer: (Boolean) -> Unit,
    onSelectLinkTransport: (LinkTransportType) -> Unit,
    onScanLinkPeers: () -> Unit,
    onStopScanLinkPeers: () -> Unit = {},
    onConnectLinkPeer: (DiscoveredLinkPeer) -> Unit,
    onDisconnectLinkPeer: () -> Unit
) {
    item(key = "wear_link_settings_transport_card") {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF17181C),
            border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wear_link_settings_card")
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = null,
                            tint = SignalCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Transport",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Text(
                        text = transportState.selectedTransport.shortLabel,
                        style = MonoTextStyle,
                        fontSize = 10.sp,
                        color = SignalCyan
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    LinkTransportType.cycleOrder.forEach { mode ->
                        val selected = transportState.selectedTransport == mode
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectLinkTransport(mode)
                                onFeedback("Link: ${mode.shortLabel}")
                            },
                            shape = RoundedCornerShape(99.dp),
                            color = if (selected) SignalCyan else Color(0xFF22242C),
                            border = BorderStroke(1.dp, if (selected) SignalCyan else Color(0xFF363943)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("wear_link_transport_${mode.id}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Text(
                                    text = mode.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) ObsidianBg else Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                WearSettingToggleRow(
                    icon = Icons.Filled.Link,
                    title = "Auto-Connect",
                    checked = autoConnectEnabled,
                    accent = MeshEmerald,
                    onToggle = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetAutoConnectLink(!autoConnectEnabled)
                    },
                    testTag = "wear_link_auto_connect_toggle"
                )

                WearSettingToggleRow(
                    icon = Icons.Filled.Watch,
                    title = "Host Server",
                    checked = transportState.hostServerRunning,
                    accent = SignalCyan,
                    onToggle = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleLinkHostServer(!transportState.hostServerRunning)
                    },
                    testTag = "wear_link_host_server_toggle"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val isScanning = transportState.isScanning || transportState.status == TransportLinkStatus.DISCOVERING
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (isScanning) {
                                onStopScanLinkPeers()
                                onFeedback("Scan stopped")
                            } else {
                                onScanLinkPeers()
                                onFeedback("Scanning peers…")
                            }
                        },
                        shape = RoundedCornerShape(99.dp),
                        color = if (isScanning) AlertCoral.copy(alpha = 0.22f) else Color(0xFF22242C),
                        border = BorderStroke(1.dp, if (isScanning) AlertCoral else SignalCyan.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag(if (isScanning) "wear_link_stop_scan_peers_btn" else "wear_link_scan_peers_btn")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (isScanning) Icons.Filled.Stop else Icons.Filled.Radar,
                                contentDescription = null,
                                tint = if (isScanning) AlertCoral else SignalCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isScanning) "Stop" else "Scan",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }

                    if (transportState.isDirectPeerConnected) {
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDisconnectLinkPeer()
                                onFeedback("Disconnected")
                            },
                            shape = RoundedCornerShape(99.dp),
                            color = AlertCoral.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, AlertCoral),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wear_link_disconnect_peer_btn")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Filled.LinkOff, contentDescription = null, tint = AlertCoral, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Disconnect",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (transportState.discoveredPeers.isNotEmpty()) {
        items(
            count = transportState.discoveredPeers.size,
            key = { idx -> "wear_link_settings_peer_${transportState.discoveredPeers[idx].id}" }
        ) { idx ->
            val peer = transportState.discoveredPeers[idx]
            val isConnected = transportState.connectedPeer?.id == peer.id
            Surface(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (isConnected) onDisconnectLinkPeer() else onConnectLinkPeer(peer)
                    onFeedback(if (isConnected) "Disconnected" else "Connecting ${peer.name}")
                },
                shape = RoundedCornerShape(16.dp),
                color = if (isConnected) MeshEmerald.copy(alpha = 0.2f) else Color(0xFF1C1E23),
                border = BorderStroke(1.dp, if (isConnected) MeshEmerald else Color(0xFF363943)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("wear_link_settings_peer_${peer.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = peer.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isConnected) "${peer.transport.badgeTag} • ON" else peer.transport.badgeTag,
                        style = MonoTextStyle,
                        fontSize = 10.sp,
                        color = if (isConnected) MeshEmerald else SignalCyan
                    )
                }
            }
        }
    }
}

/**
 * Adds Web Hub endpoint / sync controls inside the Wear OS Settings tab (`Web` sub-tab).
 */
fun LazyListScope.wearSettingsWebItems(
    settings: DockSettings,
    hasRemoteHub: Boolean,
    hubConnected: Boolean,
    wearHubClient: WearHubClient,
    scope: CoroutineScope,
    onFeedback: (String) -> Unit,
    onSaveWatchHubEndpoint: (String, Int, String) -> Unit,
    onApplyWatchSync: (WatchSyncPayload) -> Unit
) {
    item(key = "wear_settings_web_hub_card") {
        var hostInput by remember(settings.watchHubHost) { mutableStateOf(settings.watchHubHost) }
        var portInput by remember(settings.watchHubPort) { mutableStateOf(settings.watchHubPort.toString()) }
        var pinInput by remember(settings.watchHubPin) { mutableStateOf(settings.watchHubPin) }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF17181C),
            border = BorderStroke(
                1.dp,
                if (hubConnected) MeshEmerald.copy(alpha = 0.6f) else TelemetryAmber.copy(alpha = 0.45f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wear_settings_web_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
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
                        Icon(Icons.Filled.Hub, contentDescription = null, tint = TelemetryAmber, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Web Hub",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Text(
                        text = when {
                            hubConnected -> "LIVE"
                            hasRemoteHub -> "OFFLINE"
                            else -> "LOCAL"
                        },
                        style = MonoTextStyle,
                        fontSize = 10.sp,
                        color = if (hubConnected) MeshEmerald else TelemetryAmber
                    )
                }

                OutlinedTextField(
                    value = hostInput,
                    onValueChange = { hostInput = it },
                    label = { Text("Dock IP") },
                    placeholder = { Text("192.168.1.42") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wear_hub_host_input")
                )
                OutlinedTextField(
                    value = portInput,
                    onValueChange = { portInput = it.filter(Char::isDigit).take(5) },
                    label = { Text("Port") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wear_hub_port_input")
                )
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { pinInput = it.filter(Char::isDigit).take(6) },
                    label = { Text("6-Digit PIN") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wear_hub_pin_input")
                )

                Surface(
                    onClick = {
                        onSaveWatchHubEndpoint(
                            hostInput.trim(),
                            portInput.toIntOrNull() ?: 8765,
                            pinInput.trim()
                        )
                        onFeedback("Web Hub saved")
                    },
                    shape = RoundedCornerShape(99.dp),
                    color = SignalCyan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("wear_save_hub_btn")
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Icon(Icons.Filled.Hub, contentDescription = null, tint = ObsidianBg, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Web Hub", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = ObsidianBg)
                    }
                }

                if (hasRemoteHub) {
                    Surface(
                        onClick = {
                            scope.launch {
                                val res = wearHubClient.fetchWatchSync(
                                    settings.watchHubHost,
                                    settings.watchHubPort,
                                    settings.watchHubPin
                                )
                                res.onSuccess { payload ->
                                    onApplyWatchSync(payload)
                                    onFeedback("Synced (${payload.shortcuts.size} links)")
                                }.onFailure {
                                    onFeedback("Sync failed")
                                }
                            }
                        },
                        shape = RoundedCornerShape(99.dp),
                        color = MeshEmerald,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("wear_sync_hub_btn")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, tint = ObsidianBg, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sync Shortcuts", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = ObsidianBg)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            onSaveWatchHubEndpoint("", 8765, "")
                            onFeedback("Local mode")
                        },
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("wear_clear_hub_btn")
                    ) {
                        Text("Clear Web Hub")
                    }
                }
            }
        }
    }
}

/**
 * Adds Bluetooth HID setup, Watch Card tile customization, Pointer, and App Settings
 * inside the Wear OS Settings tab (`Settings` sub-tab).
 */
fun LazyListScope.wearSettingsAppItems(
    settings: DockSettings,
    isPreviewMode: Boolean,
    hidState: BluetoothHidState = BluetoothHidState(),
    isHidConnected: Boolean = false,
    onEnableHid: () -> Unit = {},
    onMakeDiscoverable: () -> Unit = {},
    onConnectHidHost: (String) -> Unit = {},
    onDisconnectHid: () -> Unit = {},
    airMouseSpeedLevel: Int,
    pinchClickEnabled: Boolean,
    haptics: HapticFeedback,
    onFeedback: (String) -> Unit,
    onCycleAirMouseSpeed: () -> Unit,
    onTogglePinchClick: () -> Unit,
    onSetWearShowClockHeader: (Boolean) -> Unit,
    onSetAutoReconnectHid: (Boolean) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    powerBudgetState: PowerBudgetState = PowerBudgetState(isWearOs = true),
    onSetBatteryPowerMode: (BatteryPowerMode) -> Unit = {},
    clockText: String = "",
    phoneBatteryPercent: Int? = null,
    phoneIsCharging: Boolean = false,
    isPhoneLinked: Boolean = false,
    isStreaming: Boolean = false,
    deviceLinkState: DeviceLinkState = DeviceLinkState(),
    onRefreshPhoneStatus: () -> Unit = {},
    onToggleQuickShortcut: (WatchQuickShortcut) -> Unit = {},
    onSetWatchQuickCardCount: (Int) -> Unit = {},
    onSetWatchQuickShortcutSlot: (Int, WatchQuickShortcut) -> Unit = { _, _ -> },
    onResetWatchQuickShortcuts: () -> Unit = {},
    onExitPreview: (() -> Unit)?
) {
    item(key = "wear_settings_bt_hid_card") {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF17181C),
            border = BorderStroke(
                1.dp,
                when {
                    isHidConnected -> MeshEmerald.copy(alpha = 0.65f)
                    hidState.isRegistered -> SignalCyan.copy(alpha = 0.45f)
                    else -> Color(0xFF2D313B)
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wear_settings_bt_card")
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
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
                            imageVector = if (isHidConnected) Icons.Filled.BluetoothConnected else Icons.Filled.Bluetooth,
                            contentDescription = null,
                            tint = if (isHidConnected) MeshEmerald else SignalCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Bluetooth HID",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Text(
                        text = when {
                            isHidConnected -> "ON"
                            hidState.isRegistered -> "READY"
                            else -> "OFF"
                        },
                        style = MonoTextStyle,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isHidConnected -> MeshEmerald
                            hidState.isRegistered -> SignalCyan
                            else -> Color(0xFF9AA0AA)
                        }
                    )
                }

                Text(
                    text = hidState.statusDetail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("wear_bt_status_detail")
                )

                if (!hidState.isRegistered) {
                    WearBtActionButton(
                        label = "Enable BT",
                        icon = Icons.Filled.Bluetooth,
                        containerColor = MeshEmerald,
                        contentColor = ObsidianBg,
                        onClick = onEnableHid,
                        testTag = "wear_enable_bt_hid_btn"
                    )
                } else if (isHidConnected) {
                    WearBtActionButton(
                        label = "Disconnect",
                        icon = Icons.Filled.LinkOff,
                        containerColor = AlertCoral,
                        contentColor = Color.White,
                        onClick = onDisconnectHid,
                        testTag = "wear_disconnect_bt_hid_btn"
                    )
                }

                WearBtActionButton(
                    label = "Pair Host",
                    icon = Icons.Filled.BluetoothConnected,
                    containerColor = Color(0xFF252830),
                    contentColor = SignalCyan,
                    onClick = onMakeDiscoverable,
                    testTag = "wear_discoverable_btn"
                )

                hidState.bondedHosts.take(4).forEach { host ->
                    val connected = hidState.connectedHostAddress == host.address
                    WearBtActionButton(
                        label = host.name,
                        icon = Icons.Filled.Bluetooth,
                        containerColor = if (connected) MeshEmerald else Color(0xFF1C1E23),
                        contentColor = if (connected) ObsidianBg else Color.White,
                        onClick = {
                            if (connected) onDisconnectHid() else onConnectHidHost(host.address)
                        },
                        testTag = "wear_bt_host_${host.address}"
                    )
                }

                WearSettingToggleRow(
                    icon = Icons.Filled.Bluetooth,
                    title = "Auto-BT HID",
                    checked = settings.autoReconnectHidOnResume,
                    accent = MeshEmerald,
                    onToggle = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetAutoReconnectHid(!settings.autoReconnectHidOnResume)
                    },
                    testTag = "wear_setting_auto_bt"
                )
            }
        }
    }

    item(key = "wear_settings_watch_card_tile_editor") {
        var editorExpanded by remember { mutableStateOf(false) }
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF17181C),
            border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wear_settings_watch_tile_section")
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        editorExpanded = !editorExpanded
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF22242C),
                    border = BorderStroke(1.dp, if (editorExpanded) SignalCyan else Color(0xFF363943)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("wear_setting_watch_card_editor_toggle")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Tune, contentDescription = null, tint = SignalCyan, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Watch Tile (${WatchQuickShortcut.sanitizeCount(settings.watchQuickCardCount)}x)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = if (editorExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (editorExpanded) "Collapse watch tile editor" else "Expand watch tile editor",
                            tint = SignalCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = "Add DockLink Quick Card as a Wear OS Watch Tile. Edit slots below:",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = Color(0xFF9AA0AA)
                )

                if (editorExpanded) {
                    WearWatchFaceQuickCard(
                        clockText = clockText,
                        showClockInCard = !settings.wearShowClockHeader,
                        phoneBatteryPercent = phoneBatteryPercent,
                        phoneIsCharging = phoneIsCharging,
                        isPhoneLinked = isPhoneLinked,
                        isStreaming = isStreaming,
                        deviceLinkState = deviceLinkState,
                        cardCount = settings.watchQuickCardCount,
                        configuredSlots = settings.watchQuickShortcuts,
                        haptics = haptics,
                        onRefreshPhoneStatus = onRefreshPhoneStatus,
                        onToggleQuickShortcut = onToggleQuickShortcut,
                        onSetCardCount = onSetWatchQuickCardCount,
                        onSetSlotShortcut = onSetWatchQuickShortcutSlot,
                        onResetShortcuts = onResetWatchQuickShortcuts
                    )
                }
            }
        }
    }

    item(key = "wear_settings_preferences_card") {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF17181C),
            border = BorderStroke(1.dp, Color(0xFF2D313B)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("wear_settings_prefs_card")
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WearSettingToggleRow(
                    icon = Icons.Filled.Watch,
                    title = "Clock Header",
                    checked = settings.wearShowClockHeader,
                    accent = SignalCyan,
                    onToggle = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetWearShowClockHeader(!settings.wearShowClockHeader)
                    },
                    testTag = "wear_setting_clock_header"
                )

                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val nextCount = if (settings.watchQuickCardCount == 6) 9 else 6
                        onSetWatchQuickCardCount(nextCount)
                        onFeedback("Watch tile: $nextCount shortcuts")
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF22242C),
                    border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("wear_setting_watchface_count")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.GridView, contentDescription = null, tint = SignalCyan, modifier = Modifier.size(16.dp))
                            Text("Watch Tile Grid", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = if (settings.watchQuickCardCount >= 9) "9 Cards" else "6 Cards",
                            style = MonoTextStyle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SignalCyan
                        )
                    }
                }

                WearSettingToggleRow(
                    icon = Icons.Filled.ScreenLockPortrait,
                    title = "Keep Awake",
                    checked = settings.keepScreenOn,
                    accent = TelemetryAmber,
                    onToggle = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetKeepScreenOn(!settings.keepScreenOn)
                    },
                    testTag = "wear_setting_keep_awake"
                )

                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val modes = BatteryPowerMode.entries
                        val next = modes[(modes.indexOf(settings.batteryPowerMode) + 1) % modes.size]
                        onSetBatteryPowerMode(next)
                        onFeedback("Battery: ${next.label}")
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF22242C),
                    border = BorderStroke(1.dp, MeshEmerald.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("wear_setting_battery_mode_cycle")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.BatterySaver, contentDescription = null, tint = MeshEmerald, modifier = Modifier.size(16.dp))
                            Text("Battery", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = powerBudgetState.summaryLabel,
                            style = MonoTextStyle,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MeshEmerald
                        )
                    }
                }

                WearSettingToggleRow(
                    icon = Icons.Filled.TouchApp,
                    title = "Pinch Click",
                    checked = pinchClickEnabled,
                    accent = MeshEmerald,
                    onToggle = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTogglePinchClick()
                    },
                    testTag = "wear_setting_pinch_click"
                )

                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCycleAirMouseSpeed()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF22242C),
                    border = BorderStroke(1.dp, Color(0xFF363943)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("wear_setting_air_speed")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Speed, contentDescription = null, tint = SignalCyan, modifier = Modifier.size(16.dp))
                            Text("Air Speed", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = when (airMouseSpeedLevel) {
                                0 -> "Slow"
                                2 -> "Fast"
                                else -> "Normal"
                            },
                            style = MonoTextStyle,
                            fontSize = 11.sp,
                            color = SignalCyan
                        )
                    }
                }

                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val modes = AppThemeMode.entries
                        val next = modes[(modes.indexOf(settings.themeMode) + 1) % modes.size]
                        onSetThemeMode(next)
                        onFeedback("Theme: ${next.label}")
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF22242C),
                    border = BorderStroke(1.dp, Color(0xFF363943)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("wear_setting_theme_cycle")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Palette, contentDescription = null, tint = TelemetryAmber, modifier = Modifier.size(16.dp))
                            Text("Theme", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = settings.themeMode.label,
                            style = MonoTextStyle,
                            fontSize = 11.sp,
                            color = TelemetryAmber
                        )
                    }
                }
            }
        }
    }

    if (isPreviewMode && onExitPreview != null) {
        item(key = "wear_settings_exit_preview") {
            Surface(
                onClick = onExitPreview,
                shape = RoundedCornerShape(99.dp),
                color = AlertCoral.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, AlertCoral),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("wear_settings_exit_preview_btn")
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp)
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, tint = AlertCoral, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Exit Preview", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun WearSettingToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    accent: Color,
    onToggle: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(14.dp),
        color = if (checked) accent.copy(alpha = 0.16f) else Color(0xFF22242C),
        border = BorderStroke(1.dp, if (checked) accent else Color(0xFF363943)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) accent else Color(0xFF9AA0AA),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (checked) "ON" else "OFF",
                style = MonoTextStyle,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (checked) accent else Color(0xFF9AA0AA)
            )
        }
    }
}

@androidx.compose.runtime.Composable
private fun WearBtActionButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(99.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
