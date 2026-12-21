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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.filled.AutoAwesome
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.DeveloperMode
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.PhoneAndroid
import com.example.ui.icons.filled.Public
import com.example.ui.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.Watch
import com.example.ui.icons.filled.Wifi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.link.transports.TransportLinkStatus
import com.example.core.model.AdbConnectionState
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.SavedDeviceProfile
import com.example.data.local.TargetDeviceEntity
import com.example.ui.components.iconVector
import com.example.ui.theme.MonoTextStyle

fun LinkTransportType.iconVector(): ImageVector = when (this) {
    LinkTransportType.AUTO -> Icons.Filled.AutoAwesome
    LinkTransportType.NEARBY -> Icons.Filled.Sensors
    LinkTransportType.TAILSCALE -> Icons.Filled.Public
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
    onCycleTransport: () -> Unit = {},
    onSelectTransport: (LinkTransportType) -> Unit = {},
    onScanPeers: () -> Unit = {},
    onStopScan: () -> Unit = {},
    onConnectPeer: (DiscoveredLinkPeer) -> Unit,
    onConnectAdbDevice: (TargetDeviceEntity) -> Unit,
    onDisconnectLink: () -> Unit,
    onSwitchToWatch: () -> Unit = {},
    onRefresh: () -> Unit,
    onOpenTerminal: () -> Unit = {},
    onOpenSettings: () -> Unit
) {
    val isConnected = transportState.isDirectPeerConnected || adbState == AdbConnectionState.CONNECTED
    val isScanning = transportState.isScanning || transportState.status == TransportLinkStatus.DISCOVERING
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

    val headerTitle = when {
        activePeerProfile != null && isConnected -> activePeerProfile.displayName
        transportState.connectedPeer != null -> transportState.connectedPeer.name
        adbState == AdbConnectionState.CONNECTED -> activeDeviceName ?: stringResource(R.string.link_connected_device)
        else -> stringResource(R.string.link_header_title)
    }

    val headerSubtitle = when {
        transportState.connectedPeer != null -> {
            val roleTag = activePeerProfile?.role?.shortBadge?.let { "$it • " } ?: ""
            "$roleTag${transportState.connectedPeer.transport.badgeTag} LIVE"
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

            com.example.ui.components.CompactTerminalIconPill(
                onClick = onOpenTerminal,
                contentDescription = "Open Link Terminal",
                testTag = "link_header_terminal_btn",
                accentColor = MaterialTheme.colorScheme.primary
            )

            // Merged Transport Toggle Pill (matches Control tab's compact BT/ADB pill)
            Surface(
                onClick = onCycleTransport,
                shape = RoundedCornerShape(14.dp),
                color = if (isAdbSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                border = BorderStroke(
                    1.dp,
                    if (isAdbSelected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                    }
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("link_transport_cycle_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = transportState.selectedTransport.iconVector(),
                        contentDescription = stringResource(R.string.cd_link_cycle_transport),
                        tint = if (isAdbSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = transportState.selectedTransport.badgeTag,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isAdbSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        maxLines = 1,
                        softWrap = false
                    )
                    Icon(
                        imageVector = Icons.Filled.SwapHoriz,
                        contentDescription = null,
                        tint = (if (isAdbSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        }).copy(alpha = 0.72f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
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

        // Expandable Connection & Transport Panel (matches Control tab's expandable drawer card)
        AnimatedVisibility(visible = drawerExpanded) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Quick Actions Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isConnected) {
                            FilledTonalButton(
                                onClick = onRefresh,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(0.85f)
                                    .heightIn(min = 48.dp)
                                    .testTag("link_refresh_all_btn")
                            ) {
                                if (isRefreshing) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.action_refresh),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    onDisconnectLink()
                                    onDrawerExpandedChange(false)
                                },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1.35f)
                                    .heightIn(min = 48.dp)
                                    .testTag("link_disconnect_btn")
                            ) {
                                Icon(
                                    Icons.Filled.LinkOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.action_disconnect),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else if (isScanning) {
                            FilledTonalButton(
                                onClick = onStopScan,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("link_header_stop_scan_btn")
                            ) {
                                Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.link_stop_scan),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onScanPeers,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("link_header_scan_btn")
                            ) {
                                Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.link_scan_peers),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                onDrawerExpandedChange(false)
                                onOpenSettings()
                            },
                            modifier = Modifier.testTag("link_open_settings_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = stringResource(R.string.cd_link_settings),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Transport Mode Chips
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
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(mode.shortLabel, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("link_header_transport_${mode.id}")
                            )
                        }
                    }

                    if (transportState.discoveredPeers.isNotEmpty()) {
                        val dedupedPeers = remember(transportState.discoveredPeers, savedDeviceProfiles, transportState.connectedPeer) {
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
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            dedupedPeers.forEach { (peer, matchedProfile) ->
                                val isSelected = transportState.connectedPeer?.id == peer.id
                                Surface(
                                    onClick = {
                                        if (!isSelected) {
                                            onConnectPeer(peer)
                                            onDrawerExpandedChange(false)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("link_peer_row_${peer.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = matchedProfile?.role?.iconVector() ?: peer.transport.iconVector(),
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = matchedProfile?.displayName ?: peer.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = matchedProfile?.hardwareModel?.takeIf { it.isNotBlank() }
                                                    ?: peer.address,
                                                style = MonoTextStyle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (matchedProfile != null) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = matchedProfile.role.shortBadge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surface
                                        ) {
                                            Text(
                                                text = peer.transport.badgeTag,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (savedDevices.isNotEmpty()) {
                        val dedupedSavedDevices = remember(savedDevices, savedDeviceProfiles, connectedEndpoint, adbState) {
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            dedupedSavedDevices.forEach { (dev, matchedProfile) ->
                                val endpoint = "${dev.host}:${dev.adbPort}"
                                val selected = adbState == AdbConnectionState.CONNECTED &&
                                    !transportState.isDirectPeerConnected &&
                                    (connectedEndpoint == endpoint || connectedEndpoint?.substringBefore(":") == dev.host)
                                val labelText = matchedProfile?.let { "${it.displayName} (${it.role.shortBadge})" }
                                    ?: "${dev.name} (ADB)"
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        if (!selected) {
                                            onConnectAdbDevice(dev)
                                            onDrawerExpandedChange(false)
                                        }
                                    },
                                    label = { Text(labelText, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = matchedProfile?.role?.iconVector() ?: Icons.Filled.PhoneAndroid,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("link_device_chip_${dev.id}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
