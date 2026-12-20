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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.core.link.transports.LINK_TCP_PORT
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.link.transports.TransportLinkStatus
import com.example.core.model.AdbConnectionState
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
    onCycleTransport: () -> Unit,
    onSelectTransport: (LinkTransportType) -> Unit,
    onScanPeers: () -> Unit,
    onRequestTransportPermissions: () -> Unit,
    onToggleHostServer: (Boolean) -> Unit,
    onConnectPeer: (DiscoveredLinkPeer) -> Unit,
    onConnectManualTailscale: (String, String) -> Unit,
    onConnectAdbDevice: (TargetDeviceEntity) -> Unit,
    onDisconnectLink: () -> Unit,
    onRefresh: () -> Unit
) {
    var drawerExpanded by rememberSaveable { mutableStateOf(!transportState.isDirectPeerConnected && adbState != AdbConnectionState.CONNECTED) }
    var tailscaleHostInput by rememberSaveable { mutableStateOf("") }

    val isConnected = transportState.isDirectPeerConnected || adbState == AdbConnectionState.CONNECTED
    val dotColor = when {
        isConnected -> MaterialTheme.colorScheme.secondary
        transportState.status == TransportLinkStatus.CONNECTING || adbState == AdbConnectionState.CONNECTING ->
            MaterialTheme.colorScheme.tertiary
        transportState.status == TransportLinkStatus.DISCOVERING ->
            MaterialTheme.colorScheme.primary
        transportState.status == TransportLinkStatus.ERROR ->
            MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outline
    }

    val headerTitle = when {
        transportState.connectedPeer != null -> transportState.connectedPeer.name
        adbState == AdbConnectionState.CONNECTED -> activeDeviceName ?: stringResource(R.string.link_connected_device)
        else -> stringResource(R.string.link_header_title)
    }

    val headerSubtitle = when {
        transportState.connectedPeer != null -> transportState.connectedPeer.detail
        adbState == AdbConnectionState.CONNECTED -> "ADB • ${connectedEndpoint ?: "Connected"}"
        else -> transportState.statusDetail
    }

    MachinedCard(
        borderColor = if (isConnected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.outlineVariant
    ) {
        // Pinned Top Bar: Connection Pill + Control-style Tap-to-Change Transport Box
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
                        contentDescription = if (drawerExpanded) "Collapse peer drawer" else "Expand peer drawer",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Tap-to-change Transport Icon Box (modeled on Control tab's BT / ADB toggle pill)
            val displayTransport = if (isConnected && transportState.selectedTransport == LinkTransportType.AUTO) {
                transportState.activeTransport
            } else {
                transportState.selectedTransport
            }
            val boxContainer = when (displayTransport) {
                LinkTransportType.NEARBY -> MaterialTheme.colorScheme.secondaryContainer
                LinkTransportType.TAILSCALE -> MaterialTheme.colorScheme.tertiaryContainer
                LinkTransportType.WIFI_MDNS -> MaterialTheme.colorScheme.primaryContainer
                LinkTransportType.BT_RFCOMM -> MaterialTheme.colorScheme.secondaryContainer
                LinkTransportType.WEAR_DATA_LAYER -> MaterialTheme.colorScheme.tertiaryContainer
                LinkTransportType.WIRELESS_ADB -> MaterialTheme.colorScheme.primaryContainer
                LinkTransportType.AUTO -> MaterialTheme.colorScheme.surfaceContainerHigh
            }
            val boxContent = when (displayTransport) {
                LinkTransportType.NEARBY, LinkTransportType.BT_RFCOMM -> MaterialTheme.colorScheme.onSecondaryContainer
                LinkTransportType.TAILSCALE, LinkTransportType.WEAR_DATA_LAYER -> MaterialTheme.colorScheme.onTertiaryContainer
                LinkTransportType.WIFI_MDNS, LinkTransportType.WIRELESS_ADB -> MaterialTheme.colorScheme.onPrimaryContainer
                LinkTransportType.AUTO -> MaterialTheme.colorScheme.onSurface
            }
            val boxBorder = when (displayTransport) {
                LinkTransportType.AUTO -> MaterialTheme.colorScheme.outline
                else -> boxContent.copy(alpha = 0.45f)
            }

            Surface(
                onClick = onCycleTransport,
                shape = RoundedCornerShape(14.dp),
                color = boxContainer,
                border = BorderStroke(1.dp, boxBorder),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("link_transport_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = displayTransport.iconVector(),
                        contentDescription = stringResource(R.string.cd_link_cycle_transport),
                        tint = boxContent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = displayTransport.shortLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = boxContent,
                        maxLines = 1,
                        softWrap = false
                    )
                    Icon(
                        imageVector = Icons.Filled.SwapHoriz,
                        contentDescription = null,
                        tint = boxContent.copy(alpha = 0.72f),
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
            }
        }

        // Expandable Transport Picker, Peer Discovery, Tailscale Manual Connect & Host Mode
        AnimatedVisibility(visible = drawerExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Direct 7-Transport Selector Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LinkTransportType.cycleOrder.forEach { t ->
                        val selected = transportState.selectedTransport == t
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectTransport(t) },
                            label = { Text(t.shortLabel, maxLines = 1) },
                            leadingIcon = {
                                Icon(
                                    imageVector = t.iconVector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("link_transport_chip_${t.id}")
                        )
                    }
                }

                // GMS / Play Services Availability Info + Permission / Scan Controls
                val avail = transportState.availability
                val needsPerms = (transportState.selectedTransport == LinkTransportType.NEARBY && !avail.nearbyPermissionsGranted) ||
                    (transportState.selectedTransport == LinkTransportType.BT_RFCOMM && !avail.bluetoothPermissionsGranted) ||
                    (transportState.selectedTransport == LinkTransportType.AUTO && (!avail.nearbyPermissionsGranted || !avail.bluetoothPermissionsGranted))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            if (needsPerms) onRequestTransportPermissions() else onScanPeers()
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("link_scan_peers_btn")
                    ) {
                        if (transportState.isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.link_scanning_peers))
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Radar,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (needsPerms) stringResource(R.string.link_grant_nearby_perms)
                                else stringResource(R.string.link_scan_peers),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!avail.playServicesAvailable) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = stringResource(R.string.link_play_services_free),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Incoming Peer Host Mode Switch (makes THIS device controllable via Nearby, mDNS, Tailscale, RFCOMM, Wear)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.link_allow_incoming_title),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            val ips = buildList {
                                avail.localLanIp?.let { add("LAN $it:$LINK_TCP_PORT") }
                                avail.localTailscaleIp?.let { add("TS $it:$LINK_TCP_PORT") }
                            }.joinToString(" • ")
                            Text(
                                text = if (ips.isNotBlank()) ips else stringResource(R.string.link_allow_incoming_desc),
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        Switch(
                            checked = transportState.hostServerRunning,
                            onCheckedChange = onToggleHostServer,
                            modifier = Modifier.testTag("link_host_server_switch")
                        )
                    }
                }

                // Tailscale Quick Connect Input (for long-distance remote control)
                if (transportState.selectedTransport == LinkTransportType.TAILSCALE ||
                    transportState.selectedTransport == LinkTransportType.AUTO
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = tailscaleHostInput,
                            onValueChange = { tailscaleHostInput = it },
                            placeholder = { Text(stringResource(R.string.link_tailscale_host_hint), maxLines = 1) },
                            singleLine = true,
                            leadingIcon = {
                                Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("link_tailscale_host_input")
                        )
                        OutlinedButton(
                            onClick = {
                                val h = tailscaleHostInput.trim()
                                if (h.isNotBlank()) {
                                    onConnectManualTailscale(h, h)
                                    drawerExpanded = false
                                }
                            },
                            enabled = tailscaleHostInput.isNotBlank(),
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .testTag("link_tailscale_connect_btn")
                        ) {
                            Text(stringResource(R.string.link_tailscale_connect))
                        }
                    }
                }

                // Discovered Multi-Transport Peers
                val visiblePeers = remember(transportState.discoveredPeers, transportState.selectedTransport) {
                    when (transportState.selectedTransport) {
                        LinkTransportType.AUTO -> transportState.discoveredPeers
                        LinkTransportType.WIRELESS_ADB -> emptyList()
                        else -> transportState.discoveredPeers.filter { it.transport == transportState.selectedTransport }
                    }
                }
                if (visiblePeers.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.link_discovered_peers, visiblePeers.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        visiblePeers.forEach { peer ->
                            val isSelected = transportState.connectedPeer?.id == peer.id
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
                                            text = peer.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = peer.detail,
                                            style = MonoTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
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
            }
        }

        // Quick Saved Wireless ADB Targets strip (always handy)
        if (savedDevices.isNotEmpty() &&
            (transportState.selectedTransport == LinkTransportType.AUTO ||
                transportState.selectedTransport == LinkTransportType.WIRELESS_ADB ||
                transportState.selectedTransport == LinkTransportType.TAILSCALE)
        ) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                savedDevices.forEach { dev ->
                    val endpoint = "${dev.host}:${dev.adbPort}"
                    val selected = adbState == AdbConnectionState.CONNECTED &&
                        !transportState.isDirectPeerConnected &&
                        (connectedEndpoint == endpoint || connectedEndpoint?.substringBefore(":") == dev.host)
                    FilterChip(
                        selected = selected,
                        onClick = { if (!selected) onConnectAdbDevice(dev) },
                        label = { Text("${dev.name} (ADB)", maxLines = 1) },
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
