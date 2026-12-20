package com.example.ui.components.link

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.link.transports.TransportLinkStatus
import com.example.core.model.AdbConnectionState
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.SavedDeviceProfile
import com.example.data.local.TargetDeviceEntity
import com.example.ui.components.MachinedCard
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
    onCycleTransport: () -> Unit = {},
    onSelectTransport: (LinkTransportType) -> Unit = {},
    onScanPeers: () -> Unit = {},
    onStopScan: () -> Unit = {},
    onConnectPeer: (DiscoveredLinkPeer) -> Unit,
    onConnectAdbDevice: (TargetDeviceEntity) -> Unit,
    onDisconnectLink: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var drawerExpanded by rememberSaveable { mutableStateOf(false) }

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
            "$roleTag${transportState.connectedPeer.transport.shortLabel}"
        }
        adbState == AdbConnectionState.CONNECTED -> {
            val roleTag = activePeerProfile?.role?.shortBadge?.let { "$it • " } ?: ""
            "${roleTag}ADB"
        }
        isScanning -> stringResource(R.string.link_auto_connecting)
        else -> stringResource(R.string.link_scan_stopped)
    }

    val hasAnySwitchTargets = transportState.discoveredPeers.isNotEmpty() || savedDevices.isNotEmpty()

    MachinedCard(
        borderColor = if (isConnected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.outlineVariant
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = { drawerExpanded = !drawerExpanded },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (isConnected) dotColor.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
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
                            style = MonoTextStyle,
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

            // Tap-to-change Transport Mode badge (matching Control tab BT/ADB switcher ergonomics)
            Surface(
                onClick = onCycleTransport,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("link_transport_cycle_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = transportState.selectedTransport.iconVector(),
                        contentDescription = stringResource(R.string.cd_link_cycle_transport),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = transportState.selectedTransport.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Filled.SwapHoriz,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            if (isConnected) {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("link_refresh_all_btn")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.cd_link_refresh_state)
                        )
                    }
                }
                IconButton(
                    onClick = onDisconnectLink,
                    modifier = Modifier.testTag("link_disconnect_btn")
                ) {
                    Icon(
                        Icons.Filled.LinkOff,
                        contentDescription = stringResource(R.string.action_disconnect),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            } else if (isScanning) {
                IconButton(
                    onClick = onStopScan,
                    modifier = Modifier.testTag("link_header_stop_scan_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Stop,
                        contentDescription = stringResource(R.string.cd_link_stop_scan),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            } else {
                IconButton(
                    onClick = onScanPeers,
                    modifier = Modifier.testTag("link_header_scan_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Radar,
                        contentDescription = stringResource(R.string.cd_link_start_scan),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("link_open_settings_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = stringResource(R.string.cd_link_settings),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Expandable Transport Mode selector + Device Switcher
        AnimatedVisibility(visible = drawerExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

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
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("link_header_transport_${mode.id}")
                        )
                    }
                }

                if (transportState.discoveredPeers.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        transportState.discoveredPeers.forEach { peer ->
                            val isSelected = transportState.connectedPeer?.id == peer.id
                            val matchedProfile = remember(savedDeviceProfiles, peer) {
                                DeviceProfileMatcher.findForLinkPeer(
                                    profiles = savedDeviceProfiles,
                                    peerName = peer.name,
                                    address = peer.address,
                                    transportId = peer.transport.id
                                )
                            }
                            Surface(
                                onClick = {
                                    if (!isSelected) {
                                        onConnectPeer(peer)
                                        drawerExpanded = false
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
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = peer.transport.iconVector(),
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
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (savedDevices.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        savedDevices.forEach { dev ->
                            val endpoint = "${dev.host}:${dev.adbPort}"
                            val matchedProfile = remember(savedDeviceProfiles, dev) {
                                DeviceProfileMatcher.findForAdb(
                                    profiles = savedDeviceProfiles,
                                    host = dev.host,
                                    port = dev.adbPort,
                                    adbTargetId = dev.id,
                                    friendlyName = dev.name
                                )
                            }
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
                                        drawerExpanded = false
                                    }
                                },
                                label = { Text(labelText, maxLines = 1) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.PhoneAndroid,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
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
}
