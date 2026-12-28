package com.example.ui.components.link

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.example.ui.components.common.HeaderActionGrid
import com.example.ui.components.common.HeaderActionItem
import com.example.ui.components.common.HeaderActionTone
import com.example.ui.components.common.HeaderDrawerCard
import com.example.ui.components.common.HeaderDrawerDivider
import com.example.ui.components.common.HeaderDrawerSectionLabel
import com.example.ui.components.iconVector
import com.example.ui.icons.filled.AutoAwesome
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.DeveloperMode
import com.example.ui.icons.filled.Devices
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.PhoneAndroid
import com.example.ui.icons.filled.Public
import com.example.ui.icons.filled.Radar
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.Sensors
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.Sync
import com.example.ui.icons.filled.Watch
import com.example.ui.icons.filled.Wifi
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

fun LinkTransportType.iconVector(): ImageVector = when (this) {
    LinkTransportType.AUTO -> Icons.Filled.AutoAwesome
    LinkTransportType.NEARBY -> Icons.Filled.Sensors
    LinkTransportType.WIFI_MDNS -> Icons.Filled.Wifi
    LinkTransportType.BT_RFCOMM -> Icons.Filled.Bluetooth
    LinkTransportType.WEAR_DATA_LAYER -> Icons.Filled.Watch
    LinkTransportType.WIRELESS_ADB -> Icons.Filled.DeveloperMode
}

@OptIn(ExperimentalLayoutApi::class)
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
    @Suppress("UNUSED_PARAMETER")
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
    var showResetTrustConfirm by remember { mutableStateOf(false) }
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

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Pinned Top Bar: Connection Pill + Context Sync/Stop/Scan Pill + Cycle Devices Tile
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

            // Context-aware 48dp Sync All / Stop Scan / Scan action pill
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

            // Standard-size Recycle Devices Tile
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

        // Unified 3-zone Expandable Drawer (framed card, zero horizontal clipping)
        AnimatedVisibility(
            visible = drawerExpanded,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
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

            HeaderDrawerCard(maxHeight = 420.dp) {
                // Zone 1: Transport Mode 3-column grid (all modes visible at once, zero clipping)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeaderDrawerSectionLabel(text = stringResource(R.string.drawer_section_transport))
                    HeaderActionGrid(
                        columns = 3,
                        items = LinkTransportType.cycleOrder.map { mode ->
                            HeaderActionItem(
                                label = mode.shortLabel,
                                icon = mode.iconVector(),
                                selected = transportState.selectedTransport == mode,
                                testTag = "link_header_transport_${mode.id}",
                                onClick = { onSelectTransport(mode) }
                            )
                        }
                    )
                }

                // Zone 2: Target Device Switcher (shown when connected so switching doesn't need disconnecting;
                // when disconnected, the full picker list is already displayed directly below the header)
                if (isConnected) {
                    HeaderDrawerDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HeaderDrawerSectionLabel(text = stringResource(R.string.drawer_section_target_device))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("link_this_device_chip")
                            )
                            dedupedPeers.forEach { (peer, matchedProfile) ->
                                val isSelected = transportState.connectedPeer?.id == peer.id
                                val peerLabel = "${matchedProfile?.displayName ?: peer.name} · ${peer.transport.badgeTag}"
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

                // Zone 3: Balanced 2-column Action Grid (removes duplicate top-bar Scan/Stop button)
                HeaderDrawerDivider()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeaderDrawerSectionLabel(text = stringResource(R.string.drawer_section_actions))
                    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
                    LaunchedEffect(drawerExpanded, lastSyncedAtMs) {
                        if (!drawerExpanded || lastSyncedAtMs <= 0L) return@LaunchedEffect
                        while (isActive) {
                            nowMs = System.currentTimeMillis()
                            delay(1_000L)
                        }
                    }
                    val syncAgeSuffix = if (lastSyncedAtMs > 0L) {
                        val secAgo = ((nowMs - lastSyncedAtMs) / 1000L).coerceAtLeast(0L)
                        val age = when {
                            secAgo < 60L -> "${secAgo}s"
                            secAgo < 3600L -> "${secAgo / 60L}m"
                            else -> "${secAgo / 3600L}h"
                        }
                        " · $age"
                    } else ""

                    val actions = buildList {
                        if (isConnected) {
                            add(
                                HeaderActionItem(
                                    label = "${stringResource(R.string.link_sync_all)}$syncAgeSuffix",
                                    icon = Icons.Filled.Sync,
                                    testTag = "link_refresh_all_btn",
                                    onClick = onSyncAll
                                )
                            )
                            if (!transportState.isControllingLocalDevice) {
                                add(
                                    HeaderActionItem(
                                        label = stringResource(R.string.action_disconnect),
                                        icon = Icons.Filled.LinkOff,
                                        tone = HeaderActionTone.DESTRUCTIVE,
                                        testTag = "link_disconnect_btn",
                                        onClick = {
                                            onDisconnectLink()
                                            onDrawerExpandedChange(false)
                                        }
                                    )
                                )
                            }
                        } else {
                            add(
                                HeaderActionItem(
                                    label = stringResource(R.string.this_device_label),
                                    icon = Icons.Filled.PhoneAndroid,
                                    testTag = "link_this_device_chip",
                                    onClick = {
                                        onSelectLocalDevice()
                                        onDrawerExpandedChange(false)
                                    }
                                )
                            )
                        }
                        add(
                            HeaderActionItem(
                                label = stringResource(R.string.nav_settings),
                                icon = Icons.Filled.Settings,
                                selected = settingsExpanded,
                                testTag = "link_open_settings_btn",
                                onClick = { onSettingsExpandedChange(!settingsExpanded) }
                            )
                        )
                        if (needsPermissions) {
                            add(
                                HeaderActionItem(
                                    label = stringResource(R.string.action_permissions),
                                    icon = Icons.Filled.Security,
                                    selected = true,
                                    tone = HeaderActionTone.SECONDARY,
                                    testTag = "settings_link_grant_perms_btn",
                                    onClick = onRequestLinkPermissions
                                )
                            )
                        }
                        add(
                            HeaderActionItem(
                                label = stringResource(R.string.action_watch_ui),
                                icon = Icons.Filled.Watch,
                                testTag = "open_wear_preview_button",
                                onClick = {
                                    onDrawerExpandedChange(false)
                                    onOpenWearPreview()
                                }
                            )
                        )
                    }
                    HeaderActionGrid(items = actions, columns = 2)
                }

                // Inline Link Settings in a clean 2-column grid (zero horizontal clipping)
                AnimatedVisibility(
                    visible = settingsExpanded,
                    enter = DockMotion.rowEnter,
                    exit = DockMotion.rowExit
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HeaderDrawerDivider()
                        HeaderDrawerSectionLabel(text = stringResource(R.string.drawer_section_link_settings))
                        HeaderActionGrid(
                            columns = 2,
                            items = listOf(
                                HeaderActionItem(
                                    label = stringResource(R.string.link_setting_auto_connect),
                                    selected = autoConnectEnabled,
                                    testTag = "settings_link_auto_connect_switch",
                                    onClick = { onSetAutoConnect(!autoConnectEnabled) }
                                ),
                                HeaderActionItem(
                                    label = stringResource(R.string.link_setting_live_sync),
                                    icon = Icons.Filled.Sync,
                                    selected = liveAutoSyncEnabled,
                                    testTag = "settings_link_live_sync_switch",
                                    onClick = { onSetLiveAutoSyncEnabled(!liveAutoSyncEnabled) }
                                ),
                                HeaderActionItem(
                                    label = stringResource(R.string.link_setting_incoming),
                                    selected = transportState.hostServerRunning,
                                    testTag = "settings_link_host_server_switch",
                                    onClick = { onToggleHostServer(!transportState.hostServerRunning) }
                                ),
                                HeaderActionItem(
                                    label = stringResource(R.string.link_setting_direct_ip),
                                    icon = Icons.Filled.Public,
                                    selected = tailscaleEditorVisible,
                                    testTag = "link_tailscale_direct_toggle_chip",
                                    onClick = { tailscaleEditorVisible = !tailscaleEditorVisible }
                                ),
                                HeaderActionItem(
                                    label = stringResource(R.string.link_setting_destructive),
                                    selected = allowDestructiveLinkOps,
                                    tone = if (allowDestructiveLinkOps) HeaderActionTone.DESTRUCTIVE else HeaderActionTone.NEUTRAL,
                                    testTag = "settings_allow_destructive_link",
                                    onClick = { onSetAllowDestructiveLinkOps(!allowDestructiveLinkOps) }
                                ),
                                HeaderActionItem(
                                    label = stringResource(R.string.link_setting_reset_trust),
                                    testTag = "settings_clear_trusted_peers",
                                    onClick = { showResetTrustConfirm = true }
                                )
                            )
                        )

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
                            if (configuredWireGuardIp.isNotBlank() &&
                                configuredWireGuardIp != avail.localLanIp &&
                                configuredWireGuardIp != avail.localTailscaleIp
                            ) {
                                add("WG $configuredWireGuardIp")
                            }
                        }.joinToString(" • ")
                        if (listenInfo.isNotBlank()) {
                            Text(
                                text = listenInfo,
                                style = MonoTextStyle,
                                color = if (transportState.tlsEnabled) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    if (showResetTrustConfirm) {
        AlertDialog(
            onDismissRequest = { showResetTrustConfirm = false },
            title = { Text("Reset Trusted Peers?") },
            text = {
                Text("This clears all saved Link pairing trust certificates. You will need to re-pair remote devices on next connection.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetTrustConfirm = false
                        onClearTrustedLinkPeers()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("link_confirm_reset_trust_btn")
                ) {
                    Text("Reset Trust")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetTrustConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
