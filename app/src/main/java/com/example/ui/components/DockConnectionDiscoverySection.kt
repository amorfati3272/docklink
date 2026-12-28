package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.core.hid.BluetoothHidState
import com.example.core.network.DiscoveredRemoteHost
import com.example.core.network.RemoteDiscoveryService
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.BluetoothConnected
import com.example.ui.icons.filled.BluetoothSearching
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.DeveloperMode
import com.example.ui.icons.filled.Devices
import com.example.ui.icons.filled.Hub
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.Radar
import com.example.ui.icons.filled.Tune
import com.example.ui.theme.MonoTextStyle

/**
 * Unified filter categories for the Connection card on DockScreen.
 */
enum class ConnectionTypeFilter(
    val id: String,
    @param:StringRes val labelRes: Int
) {
    ALL("all", R.string.conn_filter_all),
    ADB("adb", R.string.conn_filter_adb),
    LINK("link", R.string.conn_filter_link),
    RD("rd", R.string.conn_filter_rd);

    fun iconVector(): ImageVector = when (this) {
        ALL -> Icons.Filled.Devices
        ADB -> Icons.Filled.DeveloperMode
        LINK -> Icons.Filled.Hub
        RD -> Icons.Filled.DesktopWindows
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConnectionTypeFilterRow(
    selected: ConnectionTypeFilter,
    onSelect: (ConnectionTypeFilter) -> Unit,
    availableFilters: List<ConnectionTypeFilter> = ConnectionTypeFilter.entries,
    counts: Map<ConnectionTypeFilter, Int> = emptyMap(),
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        availableFilters.forEach { filter ->
            val isSelected = selected == filter
            val count = counts[filter]
            val baseLabel = stringResource(filter.labelRes)
            val labelText = if (count != null && count > 0) "$baseLabel ($count)" else baseLabel
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(filter) },
                leadingIcon = {
                    Icon(
                        imageVector = filter.iconVector(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("connection_filter_${filter.id}")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConnectionBtHidPanel(
    hidState: BluetoothHidState,
    onEnableHid: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onRefreshHosts: () -> Unit,
    onConnectHost: (String) -> Unit,
    onDisconnectHost: () -> Unit,
    onScanNearby: () -> Unit,
    onStopScanNearby: () -> Unit,
    onPairDiscoveredHost: (String) -> Unit,
    onOpenBtSettings: () -> Unit,
    showContainer: Boolean = true,
    showControls: Boolean = true,
    modifier: Modifier = Modifier
) {
    val isConnected = !hidState.connectedHostName.isNullOrBlank()
    val panelBody: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (showContainer) 12.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isConnected) Icons.Filled.BluetoothConnected else Icons.Filled.Bluetooth,
                    contentDescription = null,
                    tint = if (isConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.conn_bt_hid_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isConnected) {
                            "${hidState.connectedHostName} · ${hidState.statusDetail}"
                        } else {
                            hidState.statusDetail
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val isDroppedOrDriverIssue = hidState.statusDetail.contains("dropped", ignoreCase = true) ||
                hidState.statusDetail.contains("re-pair", ignoreCase = true) ||
                hidState.statusDetail.contains("declined", ignoreCase = true)

            if (isDroppedOrDriverIssue) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bt_hid_troubleshoot_card")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Filled.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.conn_bt_driver_help_title),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        val hostHint = hidState.bondedHosts.firstOrNull()?.name ?: "PC"
                        Text(
                            text = stringResource(R.string.conn_bt_driver_help_body, hostHint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onMakeDiscoverable,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("bt_troubleshoot_pair_new_btn")
                            ) {
                                Icon(Icons.Filled.BluetoothSearching, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.control_pair_new_host),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenBtSettings,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("bt_troubleshoot_bt_settings_btn")
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.conn_bt_settings),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }

            if (hidState.isScanning) {
                com.example.ui.components.common.DockLinearProgressBar(
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (showControls) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                if (!hidState.isRegistered) {
                    FilterChip(
                        selected = true,
                        onClick = onEnableHid,
                        leadingIcon = {
                            Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.control_enable_bt_hid),
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("connection_hid_enable_btn")
                    )
                } else if (isConnected) {
                    FilterChip(
                        selected = true,
                        onClick = onDisconnectHost,
                        leadingIcon = {
                            Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.action_disconnect),
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier.testTag("connection_hid_disconnect_btn")
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = onMakeDiscoverable,
                    leadingIcon = {
                        Icon(Icons.Filled.BluetoothSearching, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.control_pair_new_host),
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("connection_hid_discoverable_btn")
                )
                FilterChip(
                    selected = hidState.isScanning,
                    onClick = { if (hidState.isScanning) onStopScanNearby() else onScanNearby() },
                    leadingIcon = {
                        Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    label = {
                        Text(
                            text = stringResource(
                                if (hidState.isScanning) R.string.conn_bt_scanning else R.string.conn_bt_scan_nearby
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("connection_hid_scan_btn")
                )
                FilterChip(
                    selected = false,
                    onClick = onRefreshHosts,
                    leadingIcon = {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.action_refresh),
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("connection_hid_refresh_btn")
                )
                FilterChip(
                    selected = false,
                    onClick = onOpenBtSettings,
                    leadingIcon = {
                        Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.conn_bt_settings),
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("connection_hid_settings_btn")
                )
                }
            }

            if (hidState.bondedHosts.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.conn_bt_paired_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    hidState.bondedHosts.forEach { host ->
                        val active = hidState.connectedHostAddress == host.address
                        FilterChip(
                            selected = active,
                            onClick = {
                                if (active) onDisconnectHost() else onConnectHost(host.address)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (active) Icons.Filled.BluetoothConnected else Icons.Filled.Bluetooth,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = host.name,
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("connection_hid_bonded_${host.address}")
                        )
                    }
                }
            }

            if (hidState.discoveredHosts.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.conn_bt_nearby_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    hidState.discoveredHosts.forEach { host ->
                        FilterChip(
                            selected = false,
                            onClick = { onPairDiscoveredHost(host.address) },
                            leadingIcon = {
                                Icon(Icons.Filled.BluetoothSearching, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = {
                                Text(
                                    text = "${stringResource(R.string.action_pair)} ${host.name}",
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("connection_hid_discovered_${host.address}")
                        )
                    }
                }
            }
        }
    }

    if (showContainer) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(
                1.dp,
                if (isConnected) MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = modifier
                .fillMaxWidth()
                .testTag("connection_bt_hid_panel")
        ) {
            panelBody()
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .testTag("connection_bt_hid_inline_panel")
        ) {
            panelBody()
        }
    }
}

@Composable
fun ConnectionRemoteHostsPanel(
    discoveredRemoteHosts: Map<String, List<DiscoveredRemoteHost>>,
    scanningRemoteServices: Set<String>,
    onSelectHost: (RemoteDiscoveryService, DiscoveredRemoteHost) -> Unit,
    showEmptyHint: Boolean,
    modifier: Modifier = Modifier
) {
    val isScanning = scanningRemoteServices.isNotEmpty()
    val entries = discoveredRemoteHosts.entries
        .mapNotNull { (svcId, hosts) ->
            val svc = RemoteDiscoveryService.fromId(svcId) ?: return@mapNotNull null
            if (hosts.isEmpty()) null else svc to hosts
        }
        .flatMap { (svc, hosts) -> hosts.map { svc to it } }

    if (entries.isEmpty() && !isScanning && !showEmptyHint) return

    Column(
        modifier = modifier.fillMaxWidth(),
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
                    imageVector = Icons.Filled.DesktopWindows,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(
                        if (isScanning) R.string.conn_rd_scanning else R.string.conn_rd_title
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (isScanning) {
            com.example.ui.components.common.DockLinearProgressBar(
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (entries.isEmpty() && showEmptyHint && !isScanning) {
            Text(
                text = stringResource(R.string.conn_rd_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        entries.forEach { (svc, host) ->
            Surface(
                onClick = { onSelectHost(svc, host) },
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("connection_rd_host_${svc.id}_${host.hostAddress.replace('.', '_')}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DesktopWindows,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = host.displayName.ifBlank { host.hostAddress },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${host.hostAddress}:${host.port}",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        val badge = if (svc == RemoteDiscoveryService.MOONLIGHT) "Sunshine" else svc.label
                        Text(
                            text = "$badge · ${host.source}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
