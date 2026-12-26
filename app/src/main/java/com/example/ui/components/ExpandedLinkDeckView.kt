package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.link.DeviceLinkState
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.model.AdbConnectionState
import com.example.core.model.DeviceRole
import com.example.core.model.DeviceTelemetry
import com.example.ui.components.link.iconVector
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.PhoneAndroid
import com.example.ui.icons.filled.Radar
import com.example.ui.icons.filled.Stop
import com.example.ui.theme.MonoTextStyle

@Composable
internal fun ExpandedLinkDeckView(
    linkTransportState: LinkTransportState,
    linkDeviceState: DeviceLinkState,
    deviceTelemetry: DeviceTelemetry,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    linkDevices: List<LinkDeckDeviceCandidate>,
    selectedLinkDeviceId: String?,
    onSelectDevice: (LinkDeckDeviceCandidate) -> Unit,
    onSelectLocalDevice: (() -> Unit)? = null,
    onScanPeers: () -> Unit,
    onStopScan: () -> Unit = {},
    onSelectTransport: (LinkTransportType) -> Unit,
    onOpenLink: () -> Unit,
    onMoveEarlier: (() -> Unit)? = null,
    onMoveLater: (() -> Unit)? = null,
    onHideDeck: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    var scopeFilter by rememberSaveable { mutableStateOf("all") }
    val isLocalActive = linkTransportState.isControllingLocalDevice
    val isConnected = linkTransportState.isDirectPeerConnected || isLocalActive || adbState == AdbConnectionState.CONNECTED
    val activeDevice = remember(linkDevices, selectedLinkDeviceId, isLocalActive) {
        if (isLocalActive) null
        else linkDevices.firstOrNull { it.id == selectedLinkDeviceId }
            ?: linkDevices.firstOrNull { it.isConnected }
            ?: linkDevices.firstOrNull()
    }
    val filteredDevices = remember(linkDevices, scopeFilter) {
        when (scopeFilter) {
            "all", LinkTransportType.AUTO.id -> linkDevices
            LinkTransportType.WIFI_MDNS.id, LinkTransportType.WIRELESS_ADB.id -> linkDevices.filter { it.supportsAdbWifi || it.supportsTailscale || it.isConnected }
            LinkTransportType.BT_RFCOMM.id -> linkDevices.filter { it.supportsBluetooth || it.isConnected }
            LinkTransportType.NEARBY.id -> linkDevices.filter { it.supportsNearby || it.isConnected }
            LinkTransportType.WEAR_DATA_LAYER.id -> linkDevices.filter { it.supportsWear || it.role == DeviceRole.WATCH }
            else -> linkDevices
        }
    }
    val thisDeviceLabel = stringResource(R.string.this_device_label)
    val headerTitle = if (isLocalActive) {
        thisDeviceLabel
    } else {
        activeDevice?.name
            ?: linkTransportState.connectedPeer?.name
            ?: connectedEndpoint?.takeIf { adbState == AdbConnectionState.CONNECTED }
            ?: stringResource(R.string.expanded_deck_link_devices)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ExpandedDeckHeader(
            eyebrow = stringResource(R.string.deck_link_eyebrow),
            title = headerTitle,
            accent = MaterialTheme.colorScheme.primary,
            trailing = {
                TelemetryPill(
                    label = when {
                        isLocalActive -> "LOCAL LIVE"
                        isConnected -> "LINK LIVE"
                        else -> linkTransportState.selectedTransport.badgeTag
                    },
                    dotColor = if (isConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                )
            },
            onClose = onClose
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = scopeFilter == "all",
                        onClick = { scopeFilter = "all" },
                        label = { Text(stringResource(R.string.expanded_deck_all_modes), maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("expanded_link_scope_all")
                    )
                    LinkTransportType.cycleOrder.forEach { transport ->
                        FilterChip(
                            selected = scopeFilter == transport.id,
                            onClick = {
                                scopeFilter = transport.id
                                onSelectTransport(transport)
                            },
                            label = { Text(transport.shortLabel, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_link_transport_chip_${transport.id}")
                        )
                    }
                    AssistChip(
                        onClick = {
                            if (linkTransportState.isScanning) onStopScan() else onScanPeers()
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (linkTransportState.isScanning) Icons.Filled.Stop else Icons.Filled.Radar,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(
                                    if (linkTransportState.isScanning) R.string.expanded_deck_stop
                                    else R.string.expanded_deck_scan
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = if (linkTransportState.isScanning) {
                            AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                labelColor = MaterialTheme.colorScheme.onErrorContainer,
                                leadingIconContentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        } else {
                            AssistChipDefaults.assistChipColors()
                        },
                        modifier = Modifier.testTag("expanded_link_scan_btn")
                    )
                    if (onHideDeck != null) {
                        AssistChip(
                            onClick = onHideDeck,
                            leadingIcon = {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(stringResource(R.string.expanded_deck_remove), maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_link_hide_deck_btn")
                        )
                    }
                }
            }

            if (isConnected) {
                item {
                    val isTvActive = activeDevice?.role == com.example.core.model.DeviceRole.TV || deviceTelemetry.isTv
                    val connectedBattery = if (isTvActive) null else {
                        linkDeviceState.powerSystem.batteryPercent.takeIf { it >= 0 }
                            ?: deviceTelemetry.batteryLevel.takeIf { it >= 0 }
                    }
                    val connectedRes = linkDeviceState.display.effectiveResolution
                        .takeIf { it.isNotBlank() && it != "Unknown" }
                        ?: deviceTelemetry.resolution.takeIf { it.isNotBlank() && it != "-" }
                    val connectedPeer = linkTransportState.connectedPeer
                    val transportLine = when {
                        isLocalActive -> "This Device · Local Android Control"
                        connectedPeer != null ->
                            "${connectedPeer.transport.title} · ${connectedPeer.address}"
                        adbState == AdbConnectionState.CONNECTED && !connectedEndpoint.isNullOrBlank() ->
                            "Wireless ADB · $connectedEndpoint"
                        else -> linkTransportState.selectedTransport.title
                    }
                    val detailLine = buildList {
                        activeDevice?.role?.label?.let { add(it) }
                        deviceTelemetry.model.takeIf { it.isNotBlank() && !it.equals("Unknown", true) }?.let { add(it) }
                        connectedBattery?.let { add("Battery $it%") }
                        deviceTelemetry.androidVersion.takeIf { it.isNotBlank() && it != "-" }?.let { add("Android $it") }
                        connectedRes?.let { add(it) }
                    }.joinToString(" · ")
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expanded_link_connected_info_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.expanded_deck_connected_device),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = headerTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = transportLine,
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (detailLine.isNotBlank()) {
                                Text(
                                    text = detailLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.expanded_deck_discovered_devices),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (onSelectLocalDevice != null) {
                item(key = "this_device_local") {
                    Surface(
                        onClick = {
                            onSelectLocalDevice()
                            onOpenLink()
                        },
                        shape = MaterialTheme.shapes.large,
                        color = if (isLocalActive) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            width = if (isLocalActive) 1.5.dp else 1.dp,
                            color = if (isLocalActive) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 76.dp)
                            .testTag("expanded_link_device_this_device")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isLocalActive) {
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.PhoneAndroid,
                                        contentDescription = thisDeviceLabel,
                                        tint = if (isLocalActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = thisDeviceLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.expanded_deck_local_controls, android.os.Build.MODEL),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TelemetryPill(
                                label = stringResource(if (isLocalActive) R.string.deck_badge_live else R.string.deck_badge_local),
                                dotColor = if (isLocalActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (filteredDevices.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.expanded_deck_no_devices),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(R.string.expanded_deck_no_devices_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                filteredDevices.forEach { device ->
                    item(key = device.id) {
                        val selected = activeDevice?.id == device.id
                        Surface(
                            onClick = { onSelectDevice(device) },
                            shape = MaterialTheme.shapes.large,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            border = BorderStroke(
                                width = if (selected || device.isConnected) 1.5.dp else 1.dp,
                                color = when {
                                    device.isConnected -> MaterialTheme.colorScheme.secondary
                                    selected -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 76.dp)
                                .testTag("expanded_link_device_${device.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (device.isConnected) {
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = device.role.iconVector(),
                                            contentDescription = device.role.label,
                                            tint = if (device.isConnected) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = device.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Text(
                                            text = device.transportBadge.ifBlank { device.role.shortBadge },
                                            style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                            color = if (device.isConnected) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            }
                                        )
                                    }
                                    Text(
                                        text = "${device.role.label} · ${device.subtitle}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = (activeDevice?.role ?: DeviceRole.OTHER).iconVector(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeDevice?.name ?: linkTransportState.selectedTransport.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isConnected) stringResource(R.string.expanded_deck_connected_short, linkTransportState.selectedTransport.shortLabel) else stringResource(R.string.expanded_deck_open_link_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onOpenLink,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("expanded_link_open_btn")
                ) {
                    Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.expanded_deck_open_link), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
