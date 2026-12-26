package com.example.ui.components.link

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.filled.AutoAwesome
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.DeveloperMode
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Hub
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.PhoneAndroid
import com.example.ui.icons.filled.Public
import com.example.ui.icons.filled.Radar
import com.example.ui.icons.filled.Devices
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.Sync
import com.example.ui.icons.filled.Watch
import com.example.ui.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LINK_TCP_PORT
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.link.transports.TransportLinkStatus
import com.example.core.model.AdbConnectionState
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.SavedDeviceProfile
import com.example.data.local.TargetDeviceEntity
import com.example.ui.components.DockMotion
import com.example.ui.components.PipelineInlineFieldEditor
import com.example.ui.components.iconVector
import com.example.ui.theme.MonoTextStyle

fun LinkTransportType.iconVector(): ImageVector = when (this) {
    LinkTransportType.AUTO -> Icons.Filled.AutoAwesome
    LinkTransportType.NEARBY -> Icons.Filled.Sensors
    LinkTransportType.WIFI_MDNS -> Icons.Filled.Wifi
    LinkTransportType.BT_RFCOMM -> Icons.Filled.Bluetooth
    LinkTransportType.WEAR_DATA_LAYER -> Icons.Filled.Watch
    LinkTransportType.WIRELESS_ADB -> Icons.Filled.DeveloperMode
}

@Composable
fun LinkTransportHeaderCard(
    transportState: LinkTransportState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    activeDeviceName: String?,
    isRefreshing: Boolean,
    savedDevices: List<TargetDeviceEntity>,
    savedDeviceProfiles: List<SavedDeviceProfile> = emptyList(),
    drawerExpanded: Boolean = false,
    onDrawerExpandedChange: (Boolean) -> Unit = {},
    settingsExpanded: Boolean = false,
    onSettingsExpandedChange: (Boolean) -> Unit = {},
    autoConnectEnabled: Boolean = true,
    onSetAutoConnect: (Boolean) -> Unit = {},
    onToggleHostServer: (Boolean) -> Unit = {},
    onRequestLinkPermissions: () -> Unit = {},
    onConnectManualTailscale: (String, String) -> Unit = { _, _ -> },
    onOpenWearPreview: () -> Unit = {},
    allowDestructiveLinkOps: Boolean = false,
    onSetAllowDestructiveLinkOps: (Boolean) -> Unit = {},
    onClearTrustedLinkPeers: () -> Unit = {},
    configuredWireGuardIp: String = "",
    onCycleTransport: () -> Unit = {},
    onSelectTransport: (LinkTransportType) -> Unit = {},
    onScanPeers: () -> Unit = {},
    onStopScan: () -> Unit = {},
    onConnectPeer: (DiscoveredLinkPeer) -> Unit,
    onConnectAdbDevice: (TargetDeviceEntity) -> Unit,
    onSelectLocalDevice: () -> Unit = {},
    onDisconnectLink: () -> Unit,
    onSwitchToWatch: () -> Unit = {},
    onRefresh: () -> Unit,
    onSyncAll: () -> Unit = onRefresh,
    lastSyncedAtMs: Long = 0L,
    onCycleDevice: () -> Unit = onCycleTransport,
    liveAutoSyncEnabled: Boolean = true,
    onSetLiveAutoSyncEnabled: (Boolean) -> Unit = {},
    onOpenSettings: () -> Unit
) {
    val isConnected = transportState.isControllingLocalDevice ||
        transportState.isDirectPeerConnected ||
        adbState == AdbConnectionState.CONNECTED
    val isScanning = transportState.isScanning || transportState.status == TransportLinkStatus.DISCOVERING
    val avail = transportState.availability
    val needsPermissions = !avail.nearbyPermissionsGranted ||
        !avail.bluetoothPermissionsGranted ||
        !avail.localNetworkPermissionGranted
    var tailscaleEditorVisible by rememberSaveable { mutableStateOf(false) }
    var tailscaleHostDraft by rememberSaveable { mutableStateOf("") }
    val activePeerProfile = remember(
        transportState.connectedPeer,
        connectedEndpoint,
        savedDeviceProfiles
    ) {
        val peer = transportState.connectedPeer
        when {
            peer != null -> DeviceProfileMatcher.findForLinkPeer(
                profiles = savedDeviceProfiles,
                peerName = peer.name,
                address = peer.address,
                transportId = peer.transport.id
            )
            !connectedEndpoint.isNullOrBlank() -> {
                val host = connectedEndpoint.substringBefore(":")
                val port = connectedEndpoint.substringAfter(":", "5555").toIntOrNull() ?: 5555
                DeviceProfileMatcher.findForAdb(
                    profiles = savedDeviceProfiles,
                    host = host,
                    port = port
                )
            }
            else -> null
        }
    }

    val dotColor = when {
        isConnected -> MaterialTheme.colorScheme.secondary
        transportState.status == TransportLinkStatus.CONNECTING ||
            transportState.status == TransportLinkStatus.DISCOVERING ||
            transportState.isScanning ||
            adbState == AdbConnectionState.CONNECTING -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }

    val connectedPeer = transportState.connectedPeer
    val headerTitle = when {
        transportState.isControllingLocalDevice -> stringResource(R.string.this_device_label)
        activePeerProfile != null && isConnected -> activePeerProfile.displayName
        connectedPeer != null -> connectedPeer.name
        adbState == AdbConnectionState.CONNECTED -> activeDeviceName ?: stringResource(R.string.link_connected_device)
        else -> stringResource(R.string.link_header_title)
    }

    val headerSubtitle = when {
        transportState.isControllingLocalDevice -> {
            val localModel = android.os.Build.MODEL.orEmpty().ifBlank { "Local Settings" }
            "LOCAL LIVE · $localModel"
        }
        connectedPeer != null -> {
            val roleTag = activePeerProfile?.role?.shortBadge?.let { "$it • " } ?: ""
            "$roleTag${connectedPeer.transport.badgeTag} LIVE"
        }
        adbState == AdbConnectionState.CONNECTED -> {
            val roleTag = activePeerProfile?.role?.shortBadge?.let { "$it • " } ?: ""
            "${roleTag}ADB LIVE"
        }
        isScanning -> stringResource(R.string.link_auto_connecting)
        else -> stringResource(R.string.link_scan_stopped)
    }

    val isAdbSelected = transportState.selectedTransport == LinkTransportType.WIRELESS_ADB

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Control-matched single top bar: Connection Pill (weight 1f) + Compact Transport Toggle Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = { onDrawerExpandedChange(!drawerExpanded) },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (isConnected) dotColor.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("link_connection_drawer_toggle")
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
                            .background(dotColor)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = headerSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isConnected) dotColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (drawerExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (drawerExpanded) "Collapse devices & modes" else "Switch device or transport mode",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Context-aware 48dp Sync All / Scan action pill
            Surface(
                onClick = {
                    when {
                        isConnected -> onSyncAll()
                        isScanning -> onStopScan()
                        else -> onScanPeers()
                    }
                },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .widthIn(min = 48.dp)
                    .heightIn(min = 48.dp)
                    .testTag("link_header_quick_action_btn")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (isConnected && isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Icon(
                            imageVector = when {
                                isConnected -> Icons.Filled.Sync
                                isScanning -> Icons.Filled.Stop
                                else -> Icons.Filled.Radar
                            },
                            contentDescription = when {
                                isConnected -> stringResource(R.string.link_sync_all)
                                isScanning -> stringResource(R.string.link_stop_scan)
                                else -> stringResource(R.string.link_scan_peers)
                            },
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Standard-size Recycle Devices Tile (tap cycles devices; long-press opens scrollable transport strip)
            com.example.ui.components.StandardTransportCycleTile(
                label = stringResource(R.string.link_cycle_devices_short),
                icon = Icons.Filled.Devices,
                contentDescription = stringResource(R.string.cd_link_recycle_devices),
                onClick = onCycleDevice,
                stripChoices = LinkTransportType.cycleOrder.map { mode ->
                    com.example.ui.components.StripChoice(
                        id = mode.id,
                        label = mode.shortLabel,
                        selected = mode == transportState.selectedTransport,
                        icon = mode.iconVector(),
                        onSelect = { onSelectTransport(mode) }
                    )
                },
                testTag = "link_recycle_devices_btn"
            )
        }

        // Always-connected Wear OS watch indicator when Link page is controlling another device or idle
        val watchPeer = transportState.connectedWatchPeer
        val isViewingWatch = transportState.connectedPeer?.transport == LinkTransportType.WEAR_DATA_LAYER
        if (transportState.isWatchConnected && watchPeer != null && !isViewingWatch) {
            val watchProfile = remember(savedDeviceProfiles, watchPeer) {
                DeviceProfileMatcher.findForLinkPeer(
                    profiles = savedDeviceProfiles,
                    peerName = watchPeer.name,
                    address = watchPeer.address,
                    transportId = watchPeer.transport.id
                )
            }
            val watchLabel = watchProfile?.displayName?.takeIf { it.isNotBlank() } ?: watchPeer.name
            Surface(
                onClick = {
                    onSwitchToWatch()
                    onDrawerExpandedChange(false)
                },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("link_watch_always_connected_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondary)
                    )
                    Icon(
                        imageVector = Icons.Filled.Watch,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.link_watch_always_connected_named, watchLabel),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = stringResource(R.string.link_switch_to_watch),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Expandable Connection, Transport & Link Settings Chip Rows (matches Stream & Control tabs)
        AnimatedVisibility(
            visible = drawerExpanded,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Row 1: Quick Action Chips + Link Settings Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isConnected) {
                        var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
                        LaunchedEffect(drawerExpanded, lastSyncedAtMs) {
                            if (!drawerExpanded || lastSyncedAtMs <= 0L) return@LaunchedEffect
                            while (isActive) {
                                nowMs = System.currentTimeMillis()
                                delay(1_000L)
                            }
                        }
                        val syncChipLabel = if (lastSyncedAtMs > 0L) {
                            val secAgo = ((nowMs - lastSyncedAtMs) / 1000L).coerceAtLeast(0L)
                            val age = when {
                                secAgo < 60L -> "${secAgo}s"
                                secAgo < 3600L -> "${secAgo / 60L}m"
                                else -> "${secAgo / 3600L}h"
                            }
                            "${stringResource(R.string.link_sync_all)} · $age"
                        } else {
                            stringResource(R.string.link_sync_all)
                        }
                        FilterChip(
                            selected = false,
                            onClick = onSyncAll,
                            leadingIcon = {
                                if (isRefreshing) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(15.dp))
                                }
                            },
                            label = {
                                Text(
                                    text = syncChipLabel,
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("link_refresh_all_btn")
                        )
                        if (!transportState.isControllingLocalDevice) {
                            FilterChip(
                                selected = true,
                                onClick = {
                                    onDisconnectLink()
                                    onDrawerExpandedChange(false)
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(15.dp))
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
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("link_disconnect_btn")
                            )
                        }
                    } else if (isScanning) {
                        FilterChip(
                            selected = true,
                            onClick = onStopScan,
                            leadingIcon = {
                                Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.link_stop_scan),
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
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("link_header_stop_scan_btn")
                        )
                    } else {
                        FilterChip(
                            selected = true,
                            onClick = onScanPeers,
                            leadingIcon = {
                                Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.link_scan_peers),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("link_header_scan_btn")
                        )
                    }

                    FilterChip(
                        selected = settingsExpanded,
                        onClick = { onSettingsExpandedChange(!settingsExpanded) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = stringResource(R.string.cd_link_settings),
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.nav_settings),
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("link_open_settings_btn")
                    )

                    if (needsPermissions) {
                        FilterChip(
                            selected = true,
                            onClick = onRequestLinkPermissions,
                            leadingIcon = {
                                Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.action_permissions),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("settings_link_grant_perms_btn")
                        )
                    }

                    FilterChip(
                        selected = false,
                        onClick = onOpenWearPreview,
                        leadingIcon = {
                            Icon(Icons.Filled.Watch, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.action_watch_ui),
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("open_wear_preview_button")
                    )
                }

                // Inline Link Settings Chips (tight, scannable, moved from SettingsScreen)
                AnimatedVisibility(
                    visible = settingsExpanded,
                    enter = DockMotion.rowEnter,
                    exit = DockMotion.rowExit
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = autoConnectEnabled,
                                onClick = { onSetAutoConnect(!autoConnectEnabled) },
                                label = {
                                    Text(
                                        text = "Auto-Connect",
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_link_auto_connect_switch")
                            )
                            FilterChip(
                                selected = liveAutoSyncEnabled,
                                onClick = { onSetLiveAutoSyncEnabled(!liveAutoSyncEnabled) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = {
                                    Text(
                                        text = "Live Sync",
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_link_live_sync_switch")
                            )
                            FilterChip(
                                selected = transportState.hostServerRunning,
                                onClick = { onToggleHostServer(!transportState.hostServerRunning) },
                                label = {
                                    Text(
                                        text = "Incoming",
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_link_host_server_switch")
                            )
                            FilterChip(
                                selected = tailscaleEditorVisible,
                                onClick = { tailscaleEditorVisible = !tailscaleEditorVisible },
                                leadingIcon = {
                                    Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = {
                                    Text(
                                        text = "Direct IP",
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("link_tailscale_direct_toggle_chip")
                            )
                            FilterChip(
                                selected = allowDestructiveLinkOps,
                                onClick = { onSetAllowDestructiveLinkOps(!allowDestructiveLinkOps) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer
                                ),
                                label = {
                                    Text(
                                        text = "Reboot/Wipe",
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_allow_destructive_link")
                            )
                            FilterChip(
                                selected = false,
                                onClick = onClearTrustedLinkPeers,
                                label = {
                                    Text(
                                        text = "Reset Trust",
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_clear_trusted_peers")
                            )
                        }

                        PipelineInlineFieldEditor(
                            visible = tailscaleEditorVisible,
                            value = tailscaleHostDraft,
                            onValueChange = { tailscaleHostDraft = it.trim() },
                            label = "LAN, Tailscale (100.x), or WireGuard IP",
                            placeholder = "100.x.y.z / 192.168.1.x / 10.x.x.x",
                            onDone = {
                                if (tailscaleHostDraft.isNotBlank()) {
                                    onConnectManualTailscale(tailscaleHostDraft, "")
                                    tailscaleEditorVisible = false
                                }
                            },
                            testTag = "settings_link_tailscale_input",
                            doneButtonTestTag = "settings_link_tailscale_connect_btn"
                        )

                        val listenInfo = buildList {
                            add(if (transportState.tlsEnabled) "TLS ON" else "TCP")
                            avail.localLanIp?.let { add("LAN $it:$LINK_TCP_PORT") }
                            avail.localTailscaleIp?.let { add("Tailnet $it:$LINK_TCP_PORT") }
                            if (configuredWireGuardIp.isNotBlank() && configuredWireGuardIp != avail.localLanIp && configuredWireGuardIp != avail.localTailscaleIp) {
                                add("WG $configuredWireGuardIp")
                            }
                        }.joinToString(" • ")
                        if (listenInfo.isNotBlank()) {
                            Text(
                                text = listenInfo,
                                style = MonoTextStyle,
                                color = if (transportState.tlsEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Row 2: Transport Mode Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LinkTransportType.cycleOrder.forEach { mode ->
                        FilterChip(
                            selected = transportState.selectedTransport == mode,
                            onClick = { onSelectTransport(mode) },
                            leadingIcon = {
                                Icon(
                                    imageVector = mode.iconVector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = mode.shortLabel,
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("link_header_transport_${mode.id}")
                        )
                    }
                }

                // Row 3: Discovered Peers & Saved Devices as Chips
                val dedupedPeers = remember(transportState.discoveredPeers, savedDeviceProfiles, transportState.connectedPeer) {
                    if (transportState.discoveredPeers.isEmpty()) emptyList()
                    else {
                        val entries = transportState.discoveredPeers.map { peer ->
                            val profile = DeviceProfileMatcher.findForLinkPeer(
                                profiles = savedDeviceProfiles,
                                peerName = peer.name,
                                address = peer.address,
                                transportId = peer.transport.id
                            )
                            peer to profile
                        }
                        entries
                            .groupBy { (peer, profile) ->
                                val identityKey = profile?.profileId
                                    ?: peer.name.trim().lowercase().ifBlank { peer.address.lowercase() }
                                "$identityKey::${peer.transport.id}"
                            }
                            .values
                            .map { group ->
                                group.firstOrNull { (peer, _) -> transportState.connectedPeer?.id == peer.id }
                                    ?: group.first()
                            }
                    }
                }
                val dedupedSavedDevices = remember(savedDevices, savedDeviceProfiles, connectedEndpoint, adbState) {
                    if (savedDevices.isEmpty()) emptyList()
                    else {
                        val entries = savedDevices.map { dev ->
                            val profile = DeviceProfileMatcher.findForAdb(
                                profiles = savedDeviceProfiles,
                                host = dev.host,
                                port = dev.adbPort,
                                adbTargetId = dev.id,
                                friendlyName = dev.name
                            )
                            dev to profile
                        }
                        entries
                            .groupBy { (dev, profile) ->
                                profile?.profileId ?: dev.host.trim().lowercase().ifBlank { dev.name.trim().lowercase() }
                            }
                            .values
                            .map { group ->
                                group.firstOrNull { (dev, _) ->
                                    adbState == AdbConnectionState.CONNECTED &&
                                        (connectedEndpoint == "${dev.host}:${dev.adbPort}" ||
                                            connectedEndpoint?.substringBefore(":") == dev.host)
                                } ?: group.maxByOrNull { (dev, _) -> dev.lastConnectedAt } ?: group.first()
                            }
                    }
                }
                // Row 3: This Device + Discovered Peers & Saved Devices as Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = transportState.isControllingLocalDevice,
                        onClick = {
                            if (!transportState.isControllingLocalDevice) {
                                onSelectLocalDevice()
                                onDrawerExpandedChange(false)
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.PhoneAndroid,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.this_device_label),
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("link_this_device_chip")
                    )
                    dedupedPeers.forEach { (peer, matchedProfile) ->
                            val isSelected = transportState.connectedPeer?.id == peer.id
                            val peerLabel = "${matchedProfile?.displayName ?: peer.name} • ${peer.transport.badgeTag}"
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (!isSelected) {
                                        onConnectPeer(peer)
                                        onDrawerExpandedChange(false)
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = matchedProfile?.role?.iconVector() ?: peer.transport.iconVector(),
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = peerLabel,
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("link_peer_row_${peer.id}")
                            )
                        }
                        dedupedSavedDevices.forEach { (dev, matchedProfile) ->
                            val endpoint = "${dev.host}:${dev.adbPort}"
                            val selected = adbState == AdbConnectionState.CONNECTED &&
                                !transportState.isDirectPeerConnected &&
                                (connectedEndpoint == endpoint || connectedEndpoint?.substringBefore(":") == dev.host)
                            val labelText = matchedProfile?.displayName ?: "${dev.name} (ADB)"
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        onConnectAdbDevice(dev)
                                        onDrawerExpandedChange(false)
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = matchedProfile?.role?.iconVector() ?: Icons.Filled.PhoneAndroid,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = labelText,
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("link_device_chip_${dev.id}")
                            )
                        }
                    }
            }
        }
    }
}
