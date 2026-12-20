package com.example.ui.components.link

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.Public
import com.example.ui.icons.filled.Radar
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.SavedDeviceProfile
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.iconVector
import com.example.ui.theme.MonoTextStyle

@Composable
fun LinkSettingsCard(
    autoConnectEnabled: Boolean,
    transportState: LinkTransportState,
    savedDeviceProfiles: List<SavedDeviceProfile>,
    onSetAutoConnect: (Boolean) -> Unit,
    onToggleHostServer: (Boolean) -> Unit,
    onSelectTransport: (LinkTransportType) -> Unit,
    onScanPeers: () -> Unit,
    onStopScanPeers: () -> Unit = {},
    onRequestPermissions: () -> Unit,
    onConnectManualTailscale: (String, String) -> Unit,
    onConnectPeer: (DiscoveredLinkPeer) -> Unit,
    onDisconnectPeer: () -> Unit,
    onOpenWearPreview: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var tailscaleHostDraft by rememberSaveable { mutableStateOf("") }
    val avail = transportState.availability
    val needsPermissions = !avail.nearbyPermissionsGranted || !avail.bluetoothPermissionsGranted
    val isScanning = transportState.isScanning || transportState.status == TransportLinkStatus.DISCOVERING

    MachinedCard(modifier = modifier) {
        SectionHeader(
            title = stringResource(R.string.link_open_settings),
            icon = Icons.Filled.Link
        )
        Spacer(Modifier.height(10.dp))

        // Auto-Connect Switch
        LinkSettingsSwitchRow(
            title = stringResource(R.string.link_auto_connect_title),
            subtitle = stringResource(R.string.link_auto_connect_desc),
            checked = autoConnectEnabled,
            onCheckedChange = onSetAutoConnect,
            testTag = "settings_link_auto_connect_switch"
        )

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        // Accept Incoming Link Control Switch
        val listenInfo = buildList {
            avail.localLanIp?.let { add("LAN $it:$LINK_TCP_PORT") }
            avail.localTailscaleIp?.let { add("Tailscale $it:$LINK_TCP_PORT") }
        }.joinToString(" • ")

        LinkSettingsSwitchRow(
            title = stringResource(R.string.link_allow_incoming_title),
            subtitle = listenInfo.ifBlank { stringResource(R.string.link_allow_incoming_desc) },
            checked = transportState.hostServerRunning,
            onCheckedChange = onToggleHostServer,
            testTag = "settings_link_host_server_switch"
        )

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        // Preferred Transport Mode
        Text(
            text = "Preferred Link Transport",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = transportState.selectedTransport.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    modifier = Modifier.testTag("settings_link_transport_${mode.id}")
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Discovery & Permissions Action Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = if (isScanning) onStopScanPeers else onScanPeers,
                border = if (isScanning) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else null,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag(if (isScanning) "settings_link_stop_scan_btn" else "settings_link_scan_peers_btn")
            ) {
                Icon(
                    imageVector = if (isScanning) Icons.Filled.Stop else Icons.Filled.Radar,
                    contentDescription = null,
                    tint = if (isScanning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isScanning) {
                        stringResource(R.string.link_stop_scan)
                    } else {
                        stringResource(R.string.link_scan_peers)
                    },
                    color = if (isScanning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (needsPermissions) {
                Button(
                    onClick = onRequestPermissions,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_link_grant_perms_btn")
                ) {
                    Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.link_grant_nearby_perms),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                FilledTonalButton(
                    onClick = onOpenWearPreview,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("open_wear_preview_button")
                ) {
                    Icon(Icons.Filled.Watch, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Preview Watch UI",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (needsPermissions) {
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(
                onClick = onOpenWearPreview,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("open_wear_preview_button")
            ) {
                Icon(Icons.Filled.Watch, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Preview Watch UI")
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        // Tailscale Direct Host Connect
        Text(
            text = "Tailscale Direct Link",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = tailscaleHostDraft,
                onValueChange = { tailscaleHostDraft = it.trim() },
                label = { Text(stringResource(R.string.link_tailscale_host_hint)) },
                leadingIcon = {
                    Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_link_tailscale_input")
            )
            Button(
                onClick = {
                    if (tailscaleHostDraft.isNotBlank()) {
                        onConnectManualTailscale(tailscaleHostDraft, "")
                    }
                },
                enabled = tailscaleHostDraft.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 50.dp)
                    .testTag("settings_link_tailscale_connect_btn")
            ) {
                Text(stringResource(R.string.link_tailscale_connect), maxLines = 1, softWrap = false)
            }
        }

        // Connected Peer Status + Discovered Peers List
        val activePeer = transportState.connectedPeer
        if (activePeer != null || transportState.discoveredPeers.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(10.dp))
        }

        if (activePeer != null) {
            val activeProfile = remember(savedDeviceProfiles, activePeer) {
                DeviceProfileMatcher.findForLinkPeer(
                    profiles = savedDeviceProfiles,
                    peerName = activePeer.name,
                    address = activePeer.address,
                    transportId = activePeer.transport.id
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = activePeer.transport.iconVector(),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Connected: ${activeProfile?.displayName ?: activePeer.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${activePeer.transport.shortLabel} • ${activePeer.address}",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onDisconnectPeer,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_link_disconnect_btn")
                    ) {
                        Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_disconnect), maxLines = 1, softWrap = false)
                    }
                }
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
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.link_discovered_peers, dedupedPeers.size),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                dedupedPeers.forEach { (peer, matchedProfile) ->
                    val isSelected = transportState.connectedPeer?.id == peer.id
                    Surface(
                        onClick = { if (!isSelected) onConnectPeer(peer) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_link_peer_${peer.id}")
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
                                tint = MaterialTheme.colorScheme.primary,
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
                                    text = buildString {
                                        append(peer.transport.shortLabel)
                                        append(" • ")
                                        append(peer.address)
                                        if (peer.isPlayServicesFree) {
                                            append(" • ")
                                            append(stringResource(R.string.link_play_services_free))
                                        }
                                    },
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
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkSettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
