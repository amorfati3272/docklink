package com.example.ui.components.link

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.link.PeerDeviceTelemetry
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.model.DeviceRole
import com.example.core.model.SavedDeviceProfile
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingToggleChip
import com.example.ui.components.TelemetryPill
import com.example.ui.components.compactConnectionError
import com.example.ui.components.iconVector
import com.example.ui.icons.filled.BatteryChargingFull
import com.example.ui.icons.filled.BatteryStd
import com.example.ui.icons.filled.Devices
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.Memory
import com.example.ui.icons.filled.MergeType
import com.example.ui.icons.filled.Pin
import com.example.ui.icons.filled.Public
import com.example.ui.icons.filled.Radar
import com.example.ui.icons.filled.Save
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.Storage
import com.example.ui.icons.filled.Thermostat
import com.example.ui.icons.filled.Wifi
import com.example.ui.icons.filled.WifiOff
import com.example.ui.theme.MonoTextStyle
import java.util.Locale

@Composable
internal fun DevicesFleetControlsRow(
    isRefreshing: Boolean,
    isScanningLink: Boolean = false,
    isMdnsScanning: Boolean = false,
    directIpVisible: Boolean = false,
    canMergeProfiles: Boolean = false,
    showTelemetryToggles: Boolean = true,
    shareTelemetryEnabled: Boolean,
    backgroundTelemetryEnabled: Boolean,
    onRefreshAll: () -> Unit,
    onSearchAllDevices: (() -> Unit)? = null,
    onStopSearchAllDevices: (() -> Unit)? = null,
    onScanLinkPeers: (() -> Unit)? = null,
    onStopLinkScan: (() -> Unit)? = null,
    onToggleMdnsScan: (() -> Unit)? = null,
    onOpenPairAdb: (() -> Unit)? = null,
    onOpenAddIp: (() -> Unit)? = null,
    onToggleDirectIp: (() -> Unit)? = null,
    onOpenMergeDialog: (() -> Unit)? = null,
    onSetShareEnabled: (Boolean) -> Unit,
    onSetBackgroundEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AssistChip(
            onClick = onRefreshAll,
            enabled = !isRefreshing,
            leadingIcon = {
                if (isRefreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            },
            label = {
                Text(
                    text = stringResource(R.string.link_refresh_all),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false
                )
            },
            colors = AssistChipDefaults.assistChipColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                leadingIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ),
            border = null,
            modifier = Modifier.testTag("link_fleet_refresh_all_btn")
        )
        val hasSearchAction = onSearchAllDevices != null ||
            onStopSearchAllDevices != null ||
            onScanLinkPeers != null ||
            onStopLinkScan != null ||
            onToggleMdnsScan != null
        if (hasSearchAction) {
            val isSearchingAny = isScanningLink || isMdnsScanning
            AssistChip(
                onClick = {
                    if (isSearchingAny) {
                        if (onStopSearchAllDevices != null) {
                            onStopSearchAllDevices()
                        } else {
                            if (isScanningLink) onStopLinkScan?.invoke()
                            if (isMdnsScanning) onToggleMdnsScan?.invoke()
                        }
                    } else {
                        if (onSearchAllDevices != null) {
                            onSearchAllDevices()
                        } else {
                            onScanLinkPeers?.invoke()
                            if (!isMdnsScanning) onToggleMdnsScan?.invoke()
                        }
                    }
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (isSearchingAny) Icons.Filled.Stop else Icons.Filled.Radar,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    Text(
                        text = stringResource(if (isSearchingAny) R.string.action_stop_search else R.string.action_search),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                colors = if (isSearchingAny) {
                    AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        labelColor = MaterialTheme.colorScheme.onErrorContainer,
                        leadingIconContentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                } else {
                    AssistChipDefaults.assistChipColors()
                },
                modifier = Modifier.testTag("devices_search_all_btn")
            )
        }
        if (onToggleDirectIp != null) {
            FilterChip(
                selected = directIpVisible,
                onClick = onToggleDirectIp,
                leadingIcon = {
                    Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = {
                    Text(
                        text = stringResource(R.string.action_direct_ip),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                modifier = Modifier.testTag("devices_direct_ip_btn")
            )
        }
        if (onOpenPairAdb != null) {
            AssistChip(
                onClick = onOpenPairAdb,
                leadingIcon = {
                    Icon(Icons.Filled.Pin, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = {
                    Text(
                        text = stringResource(R.string.action_pair_adb),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                modifier = Modifier.testTag("devices_pair_adb_btn")
            )
        }
        if (onOpenAddIp != null) {
            AssistChip(
                onClick = onOpenAddIp,
                leadingIcon = {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = {
                    Text(
                        text = stringResource(R.string.action_add_ip),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                modifier = Modifier.testTag("devices_add_ip_btn")
            )
        }
        if (canMergeProfiles && onOpenMergeDialog != null) {
            AssistChip(
                onClick = onOpenMergeDialog,
                leadingIcon = {
                    Icon(Icons.Filled.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = {
                    Text(
                        text = "Merge",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    labelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    leadingIconContentColor = MaterialTheme.colorScheme.onTertiaryContainer
                ),
                border = null,
                modifier = Modifier.testTag("devices_open_merge_dialog_btn")
            )
        }
        if (showTelemetryToggles) {
            SettingToggleChip(
                label = "Share Telemetry",
                selected = shareTelemetryEnabled,
                onToggle = onSetShareEnabled,
                testTag = "link_fleet_share_toggle"
            )
            SettingToggleChip(
                label = "5m Background",
                selected = backgroundTelemetryEnabled,
                onToggle = onSetBackgroundEnabled,
                testTag = "link_fleet_bg_toggle"
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DockLinkFleetTelemetryCard(
    localTelemetry: PeerDeviceTelemetry?,
    peerTelemetryList: List<PeerDeviceTelemetry>,
    savedDeviceProfiles: List<SavedDeviceProfile>,
    shareTelemetryEnabled: Boolean,
    backgroundTelemetryEnabled: Boolean,
    isRefreshing: Boolean,
    onRefreshAll: () -> Unit,
    onSetShareEnabled: (Boolean) -> Unit,
    onSetBackgroundEnabled: (Boolean) -> Unit,
    onTogglePeerPermission: (deviceKey: String, allowed: Boolean) -> Unit,
    onSavePeerAsProfile: (PeerDeviceTelemetry) -> Unit,
    modifier: Modifier = Modifier
) {
    val onlineCount = remember(peerTelemetryList) {
        peerTelemetryList.count { it.isOnline }
    }
    val savedKeysAndHosts = remember(savedDeviceProfiles) {
        buildSet {
            savedDeviceProfiles.forEach { p ->
                add(p.profileId)
                if (p.adbHost.isNotBlank()) add(p.adbHost.lowercase(Locale.US))
                if (p.tailscaleHost.isNotBlank()) add(p.tailscaleHost.lowercase(Locale.US))
            }
        }
    }

    MachinedCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionHeader(
                title = stringResource(R.string.link_devices_title),
                icon = Icons.Filled.Devices,
                modifier = Modifier.weight(1f)
            )
            TelemetryPill(
                label = if (peerTelemetryList.isEmpty()) "LOCAL" else "$onlineCount/${peerTelemetryList.size} LIVE",
                dotColor = if (onlineCount > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.heightIn(min = 6.dp))

        DevicesFleetControlsRow(
            isRefreshing = isRefreshing,
            shareTelemetryEnabled = shareTelemetryEnabled,
            backgroundTelemetryEnabled = backgroundTelemetryEnabled,
            onRefreshAll = onRefreshAll,
            onSetShareEnabled = onSetShareEnabled,
            onSetBackgroundEnabled = onSetBackgroundEnabled
        )

        if (localTelemetry != null) {
            Spacer(Modifier.heightIn(min = 8.dp))
            FleetDeviceTelemetryRow(
                telemetry = localTelemetry,
                isLocal = true,
                isSavedProfile = true,
                onTogglePermission = null,
                onSaveProfile = null
            )
        }

        if (peerTelemetryList.isEmpty()) {
            Spacer(Modifier.heightIn(min = 8.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No other devices discovered or saved yet. Pull down or tap Refresh All after pairing a device over Wi-Fi, Tailscale, or ADB.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            Spacer(Modifier.heightIn(min = 8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.heightIn(min = 8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                peerTelemetryList.forEach { peer ->
                    val alreadySaved = peer.deviceKey in savedKeysAndHosts ||
                        (peer.ipAddress.isNotBlank() && peer.ipAddress.lowercase(Locale.US) in savedKeysAndHosts)
                    FleetDeviceTelemetryRow(
                        telemetry = peer,
                        isLocal = false,
                        isSavedProfile = alreadySaved,
                        onTogglePermission = { allowed -> onTogglePeerPermission(peer.deviceKey, allowed) },
                        onSaveProfile = if (!alreadySaved) ({ onSavePeerAsProfile(peer) }) else null
                    )
                }
            }
        }
    }
}

@Composable
internal fun DiscoveredLinkPeerRow(
    peer: DiscoveredLinkPeer,
    isConnected: Boolean,
    onConnect: () -> Unit,
    onSaveProfile: (() -> Unit)?
) {
    val inferredRole = remember(peer.name, peer.transport) {
        DeviceRole.infer(
            name = peer.name,
            isWear = peer.transport == com.example.core.link.transports.LinkTransportType.WEAR_DATA_LAYER
        )
    }
    val accentColor = if (isConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isConnected) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isConnected) accentColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dock_discovered_peer_${peer.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = inferredRole.iconVector(),
                        contentDescription = inferredRole.label,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = peer.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${peer.transport.shortLabel} · ${peer.address}",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TelemetryPill(
                    label = if (isConnected) stringResource(R.string.label_live_upper) else peer.transport.badgeTag,
                    dotColor = accentColor
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = isConnected,
                    onClick = onConnect,
                    leadingIcon = {
                        Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = {
                        Text(
                            text = if (isConnected) "Linked" else "Connect Link",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("dock_peer_connect_${peer.id}")
                )
                if (onSaveProfile != null) {
                    AssistChip(
                        onClick = onSaveProfile,
                        leadingIcon = {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(
                                text = "Save Device",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("dock_peer_save_${peer.id}")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FleetDeviceTelemetryRow(
    telemetry: PeerDeviceTelemetry,
    isLocal: Boolean,
    isSavedProfile: Boolean,
    onTogglePermission: ((Boolean) -> Unit)?,
    onSaveProfile: (() -> Unit)?,
    onConnectPeer: (() -> Unit)? = null,
    isPeerConnected: Boolean = false
) {
    val badgeColor = when {
        !telemetry.permissionAllowed -> MaterialTheme.colorScheme.error
        isLocal -> MaterialTheme.colorScheme.primary
        telemetry.isOnline -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.outline
    }
    val badgeText = when {
        !telemetry.permissionAllowed -> "REVOKED"
        isLocal -> "THIS DEVICE"
        telemetry.source == "http" && telemetry.isOnline -> stringResource(R.string.label_live_upper)
        telemetry.source == "adb" && telemetry.isOnline -> "ADB"
        telemetry.source == "cached" -> "CACHED"
        else -> "OFFLINE"
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isLocal) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = 1.dp,
            color = when {
                !telemetry.permissionAllowed -> MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                telemetry.isOnline -> badgeColor.copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = telemetry.role.iconVector(),
                        contentDescription = telemetry.role.label,
                        tint = badgeColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = telemetry.deviceName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                if (telemetry.endpoint.isNotBlank()) append(telemetry.endpoint)
                                else append(telemetry.role.label)
                                if (telemetry.updatedAtMs > 0L) {
                                    append(" · ")
                                    append(PeerDeviceTelemetry.formatAge(telemetry.updatedAtMs))
                                }
                            },
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TelemetryPill(label = badgeText, dotColor = badgeColor)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (telemetry.role != com.example.core.model.DeviceRole.TV && telemetry.batteryPercent in 0..100) {
                    FleetMetricChip(
                        icon = if (telemetry.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                        label = telemetry.batteryLabel(),
                        tint = if (telemetry.batteryPercent <= 15 && !telemetry.isCharging) {
                            MaterialTheme.colorScheme.error
                        } else if (telemetry.isCharging) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
                if (telemetry.networkType.isNotBlank() || telemetry.wifiSpeedMbps != null) {
                    FleetMetricChip(
                        icon = if (telemetry.networkType.equals("Offline", ignoreCase = true)) Icons.Filled.WifiOff else Icons.Filled.Wifi,
                        label = telemetry.networkLabel(),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (telemetry.role != com.example.core.model.DeviceRole.TV) {
                    telemetry.batteryTempC?.takeIf { it > 0f }?.let { t ->
                        FleetMetricChip(
                            icon = Icons.Filled.Thermostat,
                            label = "${t.toInt()}°C",
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
                telemetry.ramUsedPercent?.takeIf { it in 0..100 }?.let { ram ->
                    FleetMetricChip(
                        icon = Icons.Filled.Memory,
                        label = "RAM $ram%",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                telemetry.freeStorageGb?.takeIf { it >= 0f }?.let { gb ->
                    FleetMetricChip(
                        icon = Icons.Filled.Storage,
                        label = String.format(Locale.US, "%.0f GB free", gb),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val errText = telemetry.error
                if (!errText.isNullOrBlank() && !telemetry.isOnline) {
                    Text(
                        text = compactConnectionError(errText),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (!telemetry.permissionAllowed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }

            if (onConnectPeer != null || onTogglePermission != null || onSaveProfile != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onConnectPeer != null) {
                        FilterChip(
                            selected = isPeerConnected,
                            onClick = onConnectPeer,
                            leadingIcon = {
                                Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = {
                                Text(
                                    text = if (isPeerConnected) "Linked" else "Connect Link",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("fleet_connect_${telemetry.deviceKey}")
                        )
                    }
                    if (onTogglePermission != null) {
                        FilterChip(
                            selected = telemetry.permissionAllowed,
                            onClick = { onTogglePermission(!telemetry.permissionAllowed) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (telemetry.permissionAllowed) Icons.Filled.Security else Icons.Filled.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (telemetry.permissionAllowed) "Allowed · Revoke" else "Revoked · Allow",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("fleet_perm_${telemetry.deviceKey}")
                        )
                    }
                    if (onSaveProfile != null && !isSavedProfile) {
                        AssistChip(
                            onClick = onSaveProfile,
                            leadingIcon = {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = {
                                Text(
                                    text = "Save Device",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("fleet_save_profile_${telemetry.deviceKey}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FleetMetricChip(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                style = MonoTextStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
