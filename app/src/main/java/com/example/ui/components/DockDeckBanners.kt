package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.BatteryChargingFull
import com.example.ui.icons.filled.BatteryStd
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.Devices
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Keyboard
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.Memory
import com.example.ui.icons.filled.Mic
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.PlayCircle
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Storage
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.Terminal
import com.example.ui.icons.filled.Thermostat
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Usb
import com.example.ui.icons.filled.Videocam
import com.example.ui.icons.filled.Wifi
import com.example.ui.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.integrations.EcosystemLauncher
import com.example.core.link.DeviceLinkState
import com.example.core.link.PeerDeviceTelemetry
import com.example.core.link.transports.LinkTransportState
import com.example.core.model.AdbConnectionState
import com.example.core.model.CustomDockMode
import com.example.core.model.DeviceRole
import com.example.core.model.DeviceTelemetry
import com.example.core.model.RemoteMode
import com.example.core.model.StreamTelemetry
import com.example.data.ControlDeckTransportScope
import com.example.data.DeckHeroBannerStyle
import com.example.data.StreamDeckModeScope
import com.example.data.TermuxDeckModeScope
import com.example.ui.DockUiState
import com.example.ui.components.link.FleetMetricChip
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg

private val DECK_ACTION_BUTTON_WIDTH = 124.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DockAmbientHeader(
    subtitle: String,
    isAdbConnected: Boolean,
    onOpenSettings: () -> Unit,
    isConnected: Boolean = isAdbConnected,
    connectedDeviceName: String = "",
    connectedDeviceRole: DeviceRole = DeviceRole.OTHER,
    connectedDeviceSubtitle: String = "",
    deviceTelemetry: DeviceTelemetry = DeviceTelemetry(),
    linkDeviceState: DeviceLinkState = DeviceLinkState(),
    localTelemetry: PeerDeviceTelemetry? = null,
    peerTelemetryList: List<PeerDeviceTelemetry> = emptyList(),
    isRefreshingFleetTelemetry: Boolean = false,
    onRefreshFleetTelemetry: () -> Unit = {},
    onTogglePeerTelemetryPermission: (String, Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val onlinePeerCount = remember(peerTelemetryList) {
        peerTelemetryList.count { it.isOnline }
    }
    val hasAnyConnectedDevice = isConnected || onlinePeerCount > 0
    var userToggledExpanded by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(hasAnyConnectedDevice) }

    LaunchedEffect(hasAnyConnectedDevice) {
        if (!userToggledExpanded) {
            expanded = hasAnyConnectedDevice
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val onHeaderColor = colorScheme.onBackground
    val onHeaderMuted = colorScheme.onSurfaceVariant
    val pillBg = colorScheme.surface.copy(alpha = if (colorScheme.background.luminance() > 0.5f) 0.72f else 0.48f)

    val connectedBatteryPct = linkDeviceState.powerSystem.batteryPercent.takeIf { it >= 0 }
        ?: deviceTelemetry.batteryLevel.takeIf { it >= 0 }
    val connectedCharging = if (linkDeviceState.powerSystem.batteryPercent >= 0) {
        linkDeviceState.powerSystem.isCharging
    } else {
        deviceTelemetry.isCharging
    }
    val connectedTempC = linkDeviceState.powerSystem.batteryTempC ?: deviceTelemetry.tempC
    val connectedRes = linkDeviceState.display.effectiveResolution
        .takeIf { it.isNotBlank() && it != "Unknown" }
        ?: deviceTelemetry.resolution.takeIf { it.isNotBlank() && it != "-" }

    val compactStatusLine = remember(
        isConnected,
        connectedDeviceName,
        connectedBatteryPct,
        connectedCharging,
        subtitle,
        localTelemetry,
        peerTelemetryList.size,
        onlinePeerCount
    ) {
        buildList {
            if (isConnected && connectedDeviceName.isNotBlank()) {
                add(connectedDeviceName)
                connectedBatteryPct?.let { add("$it%${if (connectedCharging) "+" else ""}") }
            } else {
                add(subtitle)
                localTelemetry?.takeIf { it.batteryPercent in 0..100 }?.let {
                    add("This ${it.batteryLabel()}")
                }
            }
            if (peerTelemetryList.isNotEmpty()) {
                add("$onlinePeerCount/${peerTelemetryList.size} DockLink")
            }
        }.joinToString(" · ")
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = DockMotion.sizeSpring)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top borderless bar: DockLink name + live summary (tap to expand) + Settings button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable {
                            userToggledExpanded = true
                            expanded = !expanded
                        }
                        .padding(end = 8.dp)
                        .testTag("dock_header_expand_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = onHeaderColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (expanded) "Collapse device telemetry" else "Expand device telemetry",
                                tint = onHeaderMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(
                                        color = if (isConnected) colorScheme.secondary else colorScheme.primary,
                                        shape = CircleShape
                                    )
                            )
                            Text(
                                text = compactStatusLine,
                                style = MonoTextStyle,
                                color = onHeaderMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(14.dp),
                    color = pillBg,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("open_settings_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.nav_settings),
                            tint = onHeaderColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.nav_settings),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = onHeaderColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Collapsed quick telemetry strip when a device is connected or local stats exist
            AnimatedVisibility(
                visible = !expanded && (isConnected || localTelemetry != null),
                enter = DockMotion.rowEnter,
                exit = DockMotion.rowExit
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            userToggledExpanded = true
                            expanded = true
                        }
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isConnected) {
                        if (connectedBatteryPct != null) {
                            FleetMetricChip(
                                icon = if (connectedCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                                label = "${connectedDeviceRole.shortBadge} $connectedBatteryPct%${if (connectedCharging) "+" else ""}",
                                tint = colorScheme.secondary
                            )
                        }
                        deviceTelemetry.androidVersion.takeIf { it.isNotBlank() && it != "-" }?.let {
                            FleetMetricChip(icon = Icons.Filled.Devices, label = "Android $it")
                        }
                        connectedRes?.let {
                            FleetMetricChip(icon = Icons.Filled.DesktopWindows, label = it)
                        }
                        connectedTempC?.takeIf { it > 0f }?.let {
                            FleetMetricChip(icon = Icons.Filled.Thermostat, label = "${it.toInt()}°C")
                        }
                    } else if (localTelemetry != null) {
                        if (localTelemetry.batteryPercent in 0..100) {
                            FleetMetricChip(
                                icon = if (localTelemetry.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                                label = localTelemetry.batteryLabel(),
                                tint = if (localTelemetry.isCharging) colorScheme.secondary else colorScheme.primary
                            )
                        }
                        FleetMetricChip(
                            icon = if (localTelemetry.networkType.equals("Offline", true)) Icons.Filled.WifiOff else Icons.Filled.Wifi,
                            label = localTelemetry.networkLabel()
                        )
                        localTelemetry.ramUsedPercent?.let {
                            FleetMetricChip(icon = Icons.Filled.Memory, label = "RAM $it%")
                        }
                    }
                    if (peerTelemetryList.isNotEmpty()) {
                        FleetMetricChip(
                            icon = Icons.Filled.Link,
                            label = "$onlinePeerCount/${peerTelemetryList.size} peers",
                            tint = if (onlinePeerCount > 0) colorScheme.secondary else onHeaderMuted
                        )
                    }
                }
            }

            // Expanded borderless telemetry drawer (connected target + this device + concurrent DockLink peers)
            AnimatedVisibility(
                visible = expanded,
                enter = DockMotion.panelEnter,
                exit = DockMotion.panelExit
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Connected Device Telemetry Block
                    if (isConnected) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = pillBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = connectedDeviceRole.iconVector(),
                                            contentDescription = connectedDeviceRole.label,
                                            tint = colorScheme.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = connectedDeviceName.ifBlank { "Connected Device" },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = onHeaderColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = connectedDeviceRole.shortBadge,
                                        style = MonoTextStyle,
                                        color = colorScheme.secondary
                                    )
                                }
                                val transportMeta = buildList {
                                    connectedDeviceSubtitle.takeIf { it.isNotBlank() }?.let { add(it) }
                                    deviceTelemetry.model.takeIf {
                                        it.isNotBlank() && !it.equals("Unknown", ignoreCase = true) && !it.equals(connectedDeviceName, ignoreCase = true)
                                    }?.let { add(it) }
                                }.joinToString(" · ")
                                if (transportMeta.isNotBlank()) {
                                    Text(
                                        text = transportMeta,
                                        style = MonoTextStyle,
                                        color = onHeaderMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    connectedBatteryPct?.let {
                                        FleetMetricChip(
                                            icon = if (connectedCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                                            label = "Bat $it%${if (connectedCharging) "+" else ""}",
                                            tint = colorScheme.secondary
                                        )
                                    }
                                    deviceTelemetry.androidVersion.takeIf { it.isNotBlank() && it != "-" }?.let {
                                        FleetMetricChip(icon = Icons.Filled.Devices, label = "Android $it")
                                    }
                                    connectedRes?.let {
                                        FleetMetricChip(icon = Icons.Filled.DesktopWindows, label = it)
                                    }
                                    connectedTempC?.takeIf { it > 0f }?.let {
                                        FleetMetricChip(icon = Icons.Filled.Thermostat, label = "${it.toInt()}°C")
                                    }
                                }
                            }
                        }
                    }

                    // Local Device Snapshot Block
                    if (localTelemetry != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = pillBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "This Device · ${localTelemetry.deviceName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = onHeaderColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = PeerDeviceTelemetry.formatAge(localTelemetry.updatedAtMs),
                                        style = MonoTextStyle,
                                        color = onHeaderMuted
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (localTelemetry.batteryPercent in 0..100) {
                                        FleetMetricChip(
                                            icon = if (localTelemetry.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                                            label = localTelemetry.batteryLabel(),
                                            tint = if (localTelemetry.isCharging) colorScheme.secondary else colorScheme.primary
                                        )
                                    }
                                    FleetMetricChip(
                                        icon = if (localTelemetry.networkType.equals("Offline", true)) Icons.Filled.WifiOff else Icons.Filled.Wifi,
                                        label = localTelemetry.networkLabel()
                                    )
                                    localTelemetry.batteryTempC?.takeIf { it > 0f }?.let {
                                        FleetMetricChip(icon = Icons.Filled.Thermostat, label = "${it.toInt()}°C")
                                    }
                                    localTelemetry.ramUsedPercent?.let {
                                        FleetMetricChip(icon = Icons.Filled.Memory, label = "RAM $it%")
                                    }
                                    localTelemetry.freeStorageGb?.let {
                                        FleetMetricChip(icon = Icons.Filled.Storage, label = "%.1f GB".format(it))
                                    }
                                }
                            }
                        }
                    }

                    // DockLink Fleet Concurrent Telemetry Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (peerTelemetryList.isEmpty()) {
                                "Other DockLink devices"
                            } else {
                                "DockLink Fleet · $onlinePeerCount/${peerTelemetryList.size} live"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = onHeaderMuted
                        )
                        Surface(
                            onClick = onRefreshFleetTelemetry,
                            enabled = !isRefreshingFleetTelemetry,
                            shape = RoundedCornerShape(12.dp),
                            color = pillBg,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dock_header_refresh_fleet")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isRefreshingFleetTelemetry) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(14.dp),
                                        color = colorScheme.primary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "Refresh all DockLink devices",
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = if (isRefreshingFleetTelemetry) "Polling..." else "Refresh",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = onHeaderColor
                                )
                            }
                        }
                    }

                    if (peerTelemetryList.isEmpty()) {
                        Text(
                            text = "No DockLink peers discovered yet. Open Link to pair devices or scan LAN/Tailscale.",
                            style = MaterialTheme.typography.bodySmall,
                            color = onHeaderMuted
                        )
                    } else {
                        peerTelemetryList.forEach { peer ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = pillBg,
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
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .background(
                                                        color = if (peer.isOnline) colorScheme.secondary else colorScheme.outline,
                                                        shape = CircleShape
                                                    )
                                            )
                                            Text(
                                                text = peer.deviceName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = onHeaderColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = if (peer.updatedAtMs > 0L) PeerDeviceTelemetry.formatAge(peer.updatedAtMs) else "Pending",
                                            style = MonoTextStyle,
                                            color = onHeaderMuted
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (peer.batteryPercent in 0..100) {
                                                FleetMetricChip(
                                                    icon = if (peer.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                                                    label = peer.batteryLabel(),
                                                    tint = if (peer.isCharging) colorScheme.secondary else colorScheme.primary
                                                )
                                            }
                                            if (peer.networkType.isNotBlank() || peer.wifiSpeedMbps != null) {
                                                FleetMetricChip(
                                                    icon = Icons.Filled.Wifi,
                                                    label = peer.networkLabel()
                                                )
                                            }
                                            peer.error?.takeIf { it.isNotBlank() }?.let { err ->
                                                FleetMetricChip(
                                                    icon = Icons.Filled.Security,
                                                    label = err,
                                                    tint = colorScheme.error
                                                )
                                            }
                                        }
                                        FilterChip(
                                            selected = peer.permissionAllowed,
                                            onClick = { onTogglePeerTelemetryPermission(peer.deviceKey, !peer.permissionAllowed) },
                                            label = {
                                                Text(
                                                    text = if (peer.permissionAllowed) "Allowed" else "Revoked",
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (peer.permissionAllowed) Icons.Filled.Check else Icons.Filled.Close,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("dock_header_perm_${peer.deviceKey}")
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
}

@Composable
private fun deckBannerUsesLightSurface(heroBannerStyle: DeckHeroBannerStyle): Boolean {
    return (heroBannerStyle == DeckHeroBannerStyle.THEME_GRADIENT || heroBannerStyle == DeckHeroBannerStyle.MINIMAL) &&
        MaterialTheme.colorScheme.surfaceContainer.luminance() > 0.5f
}

@Composable
private fun DeckBannerBackdrop(
    drawableRes: Int,
    contentDescription: String,
    accentColor: Color,
    heroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    modifier: Modifier = Modifier
) {
    val resolvedRes = when (heroBannerStyle) {
        DeckHeroBannerStyle.STUDIO_DEFAULT -> drawableRes
        DeckHeroBannerStyle.STUDIO_LINK -> R.drawable.img_deck_link_bg
        DeckHeroBannerStyle.STUDIO_CONTROL -> R.drawable.img_deck_control_bg
        DeckHeroBannerStyle.STUDIO_STREAM -> R.drawable.img_dock_hero_banner_1797562393701
        DeckHeroBannerStyle.STUDIO_TERMINAL -> R.drawable.img_deck_terminal_bg
        DeckHeroBannerStyle.THEME_GRADIENT, DeckHeroBannerStyle.MINIMAL -> null
    }
    if (resolvedRes != null) {
        Image(
            painter = painterResource(id = resolvedRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        Box(
            modifier = modifier.background(
                Brush.verticalGradient(
                    colors = listOf(
                        ObsidianBg.copy(alpha = 0.44f),
                        ObsidianBg.copy(alpha = 0.78f),
                        ObsidianBg.copy(alpha = 0.92f)
                    )
                )
            )
        )
        Box(
            modifier = modifier.background(
                Brush.horizontalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.16f),
                        Color.Transparent
                    )
                )
            )
        )
    } else if (heroBannerStyle == DeckHeroBannerStyle.THEME_GRADIENT) {
        val scheme = MaterialTheme.colorScheme
        Box(
            modifier = modifier.background(
                Brush.linearGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.28f),
                        scheme.surfaceContainerHigh,
                        scheme.surfaceContainer
                    )
                )
            )
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
        )
    }
}

@Composable
fun DockHeroBanner(
    uiState: DockUiState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    isTv: Boolean,
    streamTelemetry: StreamTelemetry,
    pinnedCustomModes: List<CustomDockMode>,
    allCustomModes: List<CustomDockMode>,
    onCycleMode: () -> Unit,
    onSelectCustomMode: (CustomDockMode) -> Unit,
    onEditCustomMode: (CustomDockMode) -> Unit,
    onLaunchStream: () -> Unit,
    onOpenSettings: () -> Unit,
    streamDeckModeScope: StreamDeckModeScope = StreamDeckModeScope.ALL,
    heroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    onExpandDeck: () -> Unit = onCycleMode
) {
    val lightTextSurface = deckBannerUsesLightSurface(heroBannerStyle)
    val bannerFg = if (lightTextSurface) MaterialTheme.colorScheme.onSurface else Color.White
    val bannerMutedFg = if (lightTextSurface) MaterialTheme.colorScheme.onSurfaceVariant else Color.White.copy(alpha = 0.72f)
    val bannerPillBg = if (lightTextSurface) MaterialTheme.colorScheme.surface.copy(alpha = 0.72f) else ObsidianBg.copy(alpha = 0.55f)
    Surface(
        onClick = onExpandDeck,
        shape = MaterialTheme.shapes.extraLarge,
        color = if (lightTextSurface) MaterialTheme.colorScheme.surfaceContainer else ObsidianBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            DeckBannerBackdrop(
                drawableRes = R.drawable.img_dock_hero_banner_1797562393701,
                contentDescription = stringResource(R.string.cd_hero_backdrop),
                accentColor = MaterialTheme.colorScheme.primary,
                heroBannerStyle = heroBannerStyle,
                modifier = Modifier.matchParentSize()
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val streamBadgeLabel = when {
                    streamTelemetry.isStreaming -> "STREAM LIVE"
                    streamDeckModeScope == StreamDeckModeScope.ADB_MODES -> "ADB MODES"
                    streamDeckModeScope == StreamDeckModeScope.REMOTE_DESKTOP -> "REMOTE PC"
                    else -> "ADB / PC"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "STREAM DECK",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Wireless virtual display, Android mirroring, and PC game streaming.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = bannerFg,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TelemetryPill(
                        label = streamBadgeLabel,
                        dotColor = if (streamTelemetry.isStreaming) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                    )
                }

                val activeCustomMode = remember(uiState.activeCustomModeId, allCustomModes) {
                    uiState.activeCustomModeId?.let { id -> allCustomModes.firstOrNull { it.id == id } }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onCycleMode,
                        shape = RoundedCornerShape(14.dp),
                        color = bannerPillBg,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("hero_cycle_stream_mode")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val displayedMode = remember(uiState.streamConfig.mode, streamDeckModeScope) {
                                val mode = uiState.streamConfig.mode
                                when (streamDeckModeScope) {
                                    StreamDeckModeScope.ALL -> mode
                                    StreamDeckModeScope.ADB_MODES -> if (!mode.isPcRemote) mode else RemoteMode.VIRTUAL_DISPLAY
                                    StreamDeckModeScope.REMOTE_DESKTOP -> if (mode.isPcRemote) mode else RemoteMode.MOONLIGHT
                                }
                            }
                            val modeIcon = when {
                                activeCustomMode != null -> resolveCustomModeIcon(activeCustomMode.iconKey)
                                else -> iconForRemoteMode(displayedMode)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                if (activeCustomMode?.usesEmoji == true) {
                                    Text(
                                        text = activeCustomMode.emoji,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                } else {
                                    Icon(
                                        imageVector = modeIcon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = activeCustomMode?.name ?: displayedMode.shortLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = bannerFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = "Cycle stream mode",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Button(
                        onClick = onLaunchStream,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .width(DECK_ACTION_BUTTON_WIDTH)
                            .heightIn(min = 48.dp)
                            .testTag("hero_open_stream_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Stream", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }

                if (pinnedCustomModes.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        pinnedCustomModes.forEach { customMode ->
                            val selected = uiState.activeCustomModeId == customMode.id
                            Surface(
                                onClick = {
                                    if (selected) onEditCustomMode(customMode)
                                    else onSelectCustomMode(customMode)
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                } else {
                                    bannerPillBg
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else bannerFg.copy(alpha = 0.22f)
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("dock_deck_custom_mode_${customMode.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (customMode.usesEmoji) {
                                        Text(
                                            text = customMode.emoji,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    } else {
                                        Icon(
                                            imageVector = resolveCustomModeIcon(customMode.iconKey),
                                            contentDescription = null,
                                            tint = if (selected) MaterialTheme.colorScheme.primary else bannerFg,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = customMode.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = bannerFg,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = customMode.summaryLabel(),
                                            style = MonoTextStyle,
                                            color = bannerMutedFg,
                                            maxLines = 1,
                                            softWrap = false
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
}

private enum class ControlLaunchOption(
    val id: String,
    val label: String,
    val description: String,
    val icon: ImageVector
) {
    MOUSE("mouse", "Mouse", "Trackpad & Air Mouse pointer", Icons.Filled.Mouse),
    GAMEPAD("gamepad", "Controller", "Virtual gamepad & macros", Icons.Filled.SportsEsports),
    KEYBOARD("keyboard", "Keyboard", "Live typing & OS modifiers", Icons.Filled.Keyboard),
    MEDIA("media", "Media", "Playback, volume & D-pad", Icons.Filled.PlayCircle),
    PASSTHROUGH("passthrough", "Share Input", "Forward USB/BT peripherals", Icons.Filled.Usb);

    companion object {
        fun fromId(id: String?): ControlLaunchOption = when (id) {
            "trackpad", "air_mouse", "mouse" -> MOUSE
            else -> entries.firstOrNull { it.id == id } ?: MOUSE
        }

        fun optionsForScope(scope: ControlDeckTransportScope): List<ControlLaunchOption> = when (scope) {
            ControlDeckTransportScope.ALL -> entries
            ControlDeckTransportScope.ADB_CONTROL -> listOf(MOUSE, KEYBOARD, MEDIA, PASSTHROUGH)
            ControlDeckTransportScope.BT_CONTROL -> listOf(MOUSE, GAMEPAD, KEYBOARD, MEDIA)
            ControlDeckTransportScope.MOONLIGHT_CONTROL -> listOf(MOUSE, GAMEPAD, KEYBOARD, MEDIA)
        }
    }
}

@Composable
fun ControlDeckBanner(
    activeInputModeId: String,
    controlDeckTransportScope: ControlDeckTransportScope = ControlDeckTransportScope.BT_CONTROL,
    onCycleInputMode: (String) -> Unit,
    onOpenControl: (String) -> Unit,
    heroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    onExpandDeck: () -> Unit = {}
) {
    val lightTextSurface = deckBannerUsesLightSurface(heroBannerStyle)
    val bannerFg = if (lightTextSurface) MaterialTheme.colorScheme.onSurface else Color.White
    val bannerPillBg = if (lightTextSurface) MaterialTheme.colorScheme.surface.copy(alpha = 0.72f) else ObsidianBg.copy(alpha = 0.58f)
    val visibleOptions = remember(controlDeckTransportScope) {
        ControlLaunchOption.optionsForScope(controlDeckTransportScope)
    }
    val activeOption = remember(activeInputModeId, visibleOptions) {
        val parsed = ControlLaunchOption.fromId(activeInputModeId)
        if (parsed in visibleOptions) parsed else visibleOptions.first()
    }
    val scopeDescription = when (controlDeckTransportScope) {
        ControlDeckTransportScope.ADB_CONTROL ->
            "Wireless trackpad, air mouse, keyboard, media & ADB Share Input."
        ControlDeckTransportScope.BT_CONTROL ->
            "Bluetooth HID trackpad, air mouse, virtual gamepad, keyboard & media."
        ControlDeckTransportScope.MOONLIGHT_CONTROL ->
            "Remote desktop trackpad, air mouse, controller spoof, keyboard & media."
        ControlDeckTransportScope.ALL ->
            "Trackpad, air mouse, virtual gamepad, keyboard, media & Share Input."
    }

    Surface(
        onClick = onExpandDeck,
        shape = MaterialTheme.shapes.extraLarge,
        color = if (lightTextSurface) MaterialTheme.colorScheme.surfaceContainer else ObsidianBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.42f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            DeckBannerBackdrop(
                drawableRes = R.drawable.img_deck_control_bg,
                contentDescription = stringResource(R.string.cd_control_deck_backdrop),
                accentColor = MaterialTheme.colorScheme.secondary,
                heroBannerStyle = heroBannerStyle,
                modifier = Modifier.matchParentSize()
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "CONTROL DECK",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = scopeDescription,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = bannerFg,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TelemetryPill(
                        label = controlDeckTransportScope.shortBadge,
                        dotColor = MaterialTheme.colorScheme.secondary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = {
                            val idx = visibleOptions.indexOf(activeOption)
                            val next = visibleOptions[(idx + 1).mod(visibleOptions.size)]
                            onCycleInputMode(next.id)
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = bannerPillBg,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("control_deck_cycle_mode")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = activeOption.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = activeOption.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = bannerFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = "Cycle control input mode",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Button(
                        onClick = { onOpenControl(activeOption.id) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .width(DECK_ACTION_BUTTON_WIDTH)
                            .heightIn(min = 48.dp)
                            .testTag("control_deck_open_button")
                    ) {
                        Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Control", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

private data class TerminalLaunchOption(
    val id: String,
    val label: String,
    val badge: String,
    val isEmbedded: Boolean,
    val packageName: String? = null,
    val isInstalled: Boolean = true
)

@Composable
fun TerminalDeckBanner(
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    lastTerminalLine: String?,
    termuxInstalled: Boolean,
    termuxApps: List<EcosystemLauncher.InstalledAppOption> = emptyList(),
    selectedTerminalModeId: String = "embedded",
    termuxDeckModeScope: TermuxDeckModeScope = TermuxDeckModeScope.ALL,
    onSelectTerminalMode: (String) -> Unit = {},
    onExpandTerminal: () -> Unit,
    onLaunchEmbeddedTerminal: () -> Unit = onExpandTerminal,
    onOpenTermux: () -> Unit,
    onOpenTermuxPackage: (String?) -> Unit = { onOpenTermux() },
    heroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT
) {
    val lightTextSurface = deckBannerUsesLightSurface(heroBannerStyle)
    val bannerFg = if (lightTextSurface) MaterialTheme.colorScheme.onSurface else Color.White
    val bannerPillBg = if (lightTextSurface) MaterialTheme.colorScheme.surface.copy(alpha = 0.72f) else ObsidianBg.copy(alpha = 0.58f)
    val isAdbLive = adbState == AdbConnectionState.CONNECTED

    val launchOptions = remember(termuxInstalled, termuxApps, termuxDeckModeScope) {
        val embeddedOption = TerminalLaunchOption(
            id = "embedded",
            label = "Embedded",
            badge = if (isAdbLive) "ADB LIVE" else "EMBEDDED",
            isEmbedded = true,
            isInstalled = true
        )
        val externalOptions = when {
            termuxApps.isNotEmpty() -> termuxApps.map { app ->
                val isOfficial = app.packageName == EcosystemLauncher.PKG_TERMUX
                TerminalLaunchOption(
                    id = "pkg:${app.packageName}",
                    label = app.appName,
                    badge = if (isOfficial) "EXTERNAL" else "FORK",
                    isEmbedded = false,
                    packageName = app.packageName,
                    isInstalled = true
                )
            }
            termuxInstalled -> listOf(
                TerminalLaunchOption(
                    id = "pkg:${EcosystemLauncher.PKG_TERMUX}",
                    label = "Termux",
                    badge = "EXTERNAL",
                    isEmbedded = false,
                    packageName = EcosystemLauncher.PKG_TERMUX,
                    isInstalled = true
                )
            )
            else -> listOf(
                TerminalLaunchOption(
                    id = "get_termux",
                    label = "Get Termux",
                    badge = "EXTERNAL",
                    isEmbedded = false,
                    packageName = null,
                    isInstalled = false
                )
            )
        }
        when (termuxDeckModeScope) {
            TermuxDeckModeScope.EMBEDDED_ONLY -> listOf(embeddedOption)
            TermuxDeckModeScope.EXTERNAL_AND_FORKS -> externalOptions
            TermuxDeckModeScope.ALL -> listOf(embeddedOption) + externalOptions
        }
    }

    val activeOption = remember(launchOptions, selectedTerminalModeId) {
        launchOptions.firstOrNull { it.id == selectedTerminalModeId } ?: launchOptions.first()
    }
    val canCycle = launchOptions.size > 1
    val statusBadge = when {
        activeOption.isEmbedded && isAdbLive -> "ADB LIVE"
        activeOption.isEmbedded -> "CLI READY"
        activeOption.isInstalled -> activeOption.badge
        else -> "GET TERMUX"
    }

    Surface(
        onClick = onExpandTerminal,
        shape = MaterialTheme.shapes.extraLarge,
        color = if (lightTextSurface) MaterialTheme.colorScheme.surfaceContainer else ObsidianBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("terminal_deck_banner")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            DeckBannerBackdrop(
                drawableRes = R.drawable.img_deck_terminal_bg,
                contentDescription = stringResource(R.string.cd_terminal_deck_backdrop),
                accentColor = MaterialTheme.colorScheme.tertiary,
                heroBannerStyle = heroBannerStyle,
                modifier = Modifier.matchParentSize()
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "TERMINAL DECK",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            text = "Embedded mode CLI, package tools, wireless ADB shell & Termux providers.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = bannerFg,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TelemetryPill(
                        label = statusBadge,
                        dotColor = if (isAdbLive || !activeOption.isEmbedded) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left pill: cycles Embedded / External Termux / installed Termux forks
                    Surface(
                        onClick = {
                            if (canCycle) {
                                val next = launchOptions[(launchOptions.indexOf(activeOption) + 1) % launchOptions.size]
                                onSelectTerminalMode(next.id)
                            } else if (!activeOption.isEmbedded) {
                                onOpenTermuxPackage(activeOption.packageName)
                            } else {
                                onExpandTerminal()
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = bannerPillBg,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("terminal_deck_cycle_mode")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (activeOption.isEmbedded) {
                                        Icons.Filled.Terminal
                                    } else {
                                        Icons.AutoMirrored.Filled.OpenInNew
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = activeOption.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = bannerFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = if (canCycle) Icons.Filled.SwapHoriz else Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = if (canCycle) "Switch terminal mode" else "Open ${activeOption.label}",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Right action button: launches whichever provider is selected on the left switch
                    Button(
                        onClick = {
                            if (activeOption.isEmbedded) {
                                onLaunchEmbeddedTerminal()
                            } else {
                                onOpenTermuxPackage(activeOption.packageName)
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ),
                        modifier = Modifier
                            .width(DECK_ACTION_BUTTON_WIDTH)
                            .heightIn(min = 48.dp)
                            .testTag("terminal_deck_open_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Terminal,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Terminal",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LinkDeckBanner(
    linkTransportState: LinkTransportState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    activeDeviceName: String = "",
    activeDeviceRole: DeviceRole = DeviceRole.OTHER,
    activeDeviceSubtitle: String = "",
    deviceCount: Int = 0,
    heroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    onCycleDevice: () -> Unit,
    onOpenLink: () -> Unit,
    onExpandDeck: () -> Unit
) {
    val lightTextSurface = deckBannerUsesLightSurface(heroBannerStyle)
    val bannerFg = if (lightTextSurface) MaterialTheme.colorScheme.onSurface else Color.White
    val bannerPillBg = if (lightTextSurface) MaterialTheme.colorScheme.surface.copy(alpha = 0.72f) else ObsidianBg.copy(alpha = 0.58f)
    val isConnected = linkTransportState.isDirectPeerConnected || adbState == AdbConnectionState.CONNECTED
    val statusBadge = when {
        isConnected -> activeDeviceRole.shortBadge
        deviceCount > 0 -> linkTransportState.selectedTransport.badgeTag
        else -> "LINK"
    }
    val devicePillLabel = activeDeviceName.ifBlank {
        linkTransportState.connectedPeer?.name
            ?: connectedEndpoint?.takeIf { adbState == AdbConnectionState.CONNECTED }
            ?: "Select Device"
    }

    Surface(
        onClick = onExpandDeck,
        shape = MaterialTheme.shapes.extraLarge,
        color = if (lightTextSurface) MaterialTheme.colorScheme.surfaceContainer else ObsidianBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("link_deck_banner")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            DeckBannerBackdrop(
                drawableRes = R.drawable.img_deck_link_bg,
                contentDescription = stringResource(R.string.cd_link_deck_backdrop),
                accentColor = MaterialTheme.colorScheme.primary,
                heroBannerStyle = heroBannerStyle,
                modifier = Modifier.matchParentSize()
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "LINK DECK",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Remote volume, media playback, display controls, apps & device switching.",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = bannerFg,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TelemetryPill(
                        label = statusBadge,
                        dotColor = if (isConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onCycleDevice,
                        shape = RoundedCornerShape(14.dp),
                        color = bannerPillBg,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("link_deck_cycle_device")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = activeDeviceRole.iconVector(),
                                    contentDescription = activeDeviceRole.label,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = devicePillLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = bannerFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = "Switch linked device",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Button(
                        onClick = onOpenLink,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .width(DECK_ACTION_BUTTON_WIDTH)
                            .heightIn(min = 48.dp)
                            .testTag("link_deck_open_button")
                    ) {
                        Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Link", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
