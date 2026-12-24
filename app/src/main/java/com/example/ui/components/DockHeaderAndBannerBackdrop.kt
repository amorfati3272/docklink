package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.link.PeerDeviceTelemetry
import com.example.core.model.DeviceRole
import com.example.data.DeckHeroBannerStyle
import com.example.ui.components.link.FleetMetricChip
import com.example.ui.components.link.iconVector
import com.example.ui.icons.filled.BatteryChargingFull
import com.example.ui.icons.filled.BatteryStd
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.Devices
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Memory
import com.example.ui.icons.filled.PushPin
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.SignalCellularAlt
import com.example.ui.icons.filled.Storage
import com.example.ui.icons.filled.Thermostat
import com.example.ui.icons.filled.Wifi
import com.example.ui.icons.filled.WifiOff
import com.example.ui.icons.outlined.PushPin
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class DockHeaderDeviceItem(
    val key: String,
    val displayName: String,
    val role: DeviceRole = DeviceRole.OTHER,
    val subtitle: String = "",
    val isOnline: Boolean = false,
    val isActiveConnected: Boolean = false,
    val batteryPercent: Int? = null,
    val isCharging: Boolean = false,
    val androidVersion: String? = null,
    val resolution: String? = null,
    val tempC: Float? = null,
    val networkLabel: String? = null,
    val ramUsedPercent: Int? = null,
    val freeStorageGb: Float? = null,
    val updatedAtMs: Long = 0L,
    val error: String? = null,
    val onConnect: (() -> Unit)? = null
)

private fun formatAndroidVersionLabel(raw: String): String? {
    val clean = raw.trim()
        .removePrefix("Android")
        .removePrefix("android")
        .trim()
    return clean.takeIf { it.isNotBlank() && it != "-" }?.let { "Android $it" }
}

private const val LOCAL_HEADER_DEVICE_KEY = "local_this_device"

private fun networkIconForLabel(label: String): ImageVector {
    val lower = label.lowercase()
    return when {
        lower.contains("offline") || lower.contains("none") -> Icons.Filled.WifiOff
        lower.contains("cell") || lower.contains("mobile") ||
            lower.contains("5g") || lower.contains("4g") ||
            lower.contains("lte") || lower.contains("3g") -> Icons.Filled.SignalCellularAlt
        else -> Icons.Filled.Wifi
    }
}

private fun compactNetworkLabel(raw: String): String {
    val trimmed = raw.trim()
    val lower = trimmed.lowercase()
    return when {
        lower.contains("offline") || lower.contains("none") -> "Offline"
        lower.contains("5g") -> "5G"
        lower.contains("lte") -> "LTE"
        lower.contains("4g") -> "4G"
        lower.contains("3g") -> "3G"
        lower.contains("cell") || lower.contains("mobile") -> "Mobile"
        lower.contains("wi-fi") || lower.contains("wifi") -> "Wi-Fi"
        else -> trimmed.substringBefore(" ").take(8)
    }
}

@Composable
private fun CompactHeaderChip(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(11.dp))
            Text(
                text = label,
                style = MonoTextStyle.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DockAmbientHeader(
    subtitle: String,
    isAdbConnected: Boolean,
    onOpenSettings: () -> Unit,
    isConnected: Boolean = isAdbConnected,
    headerDevices: List<DockHeaderDeviceItem> = emptyList(),
    pinnedDeviceKey: String = "",
    onPinDevice: (String) -> Unit = {},
    localTelemetry: PeerDeviceTelemetry? = null,
    onOpenThisDeviceLink: (() -> Unit)? = null,
    isRefreshingFleetTelemetry: Boolean = false,
    onRefreshFleetTelemetry: () -> Unit = {},
    isEditingDecks: Boolean = false,
    editTitle: String = "Edit Grid",
    onDoneEditingDecks: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Show only live / connected remote devices in the header drawer (plus This Device below)
    val connectedHeaderDevices = remember(headerDevices) {
        headerDevices.filter { it.isActiveConnected || it.isOnline }
    }
    var expanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(isEditingDecks) {
        if (isEditingDecks) {
            expanded = false
        }
    }

    val isLocalPinned = pinnedDeviceKey == LOCAL_HEADER_DEVICE_KEY
    val spotlightDevice = remember(connectedHeaderDevices, pinnedDeviceKey) {
        if (pinnedDeviceKey == LOCAL_HEADER_DEVICE_KEY) {
            null
        } else {
            connectedHeaderDevices.firstOrNull { pinnedDeviceKey.isNotBlank() && it.key == pinnedDeviceKey }
                ?: connectedHeaderDevices.firstOrNull { it.role == DeviceRole.WATCH && it.isActiveConnected }
                ?: connectedHeaderDevices.firstOrNull { it.role == DeviceRole.WATCH }
                ?: connectedHeaderDevices.firstOrNull { it.isActiveConnected }
                ?: connectedHeaderDevices.firstOrNull()
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val onHeaderColor = colorScheme.onBackground
    val onHeaderMuted = colorScheme.onSurfaceVariant
    val pillBg = colorScheme.surface.copy(alpha = if (colorScheme.background.luminance() > 0.5f) 0.72f else 0.48f)

    val compactStatusLine = remember(
        spotlightDevice,
        subtitle,
        localTelemetry,
        connectedHeaderDevices.size
    ) {
        buildList {
            if (spotlightDevice != null) {
                add(spotlightDevice.displayName.ifBlank { "Connected Device" })
                spotlightDevice.batteryPercent?.takeIf { it in 0..100 }?.let {
                    add("$it%${if (spotlightDevice.isCharging) "+" else ""}")
                }
            } else if (localTelemetry != null) {
                add("This Device")
                localTelemetry.takeIf { it.batteryPercent in 0..100 }?.let {
                    add(it.batteryLabel())
                }
            } else {
                add(subtitle)
            }
            if (connectedHeaderDevices.size > 1) {
                add("${connectedHeaderDevices.size} live")
            }
        }.joinToString(" · ")
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = DockMotion.sizeSpring)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (expanded) 10.dp else 0.dp)
        ) {
            val headerDeviceName = spotlightDevice?.displayName?.ifBlank { "Connected Device" }
                ?: if (localTelemetry != null) "This Device" else subtitle
            val headerBatteryText = when {
                spotlightDevice?.batteryPercent in 0..100 ->
                    "${spotlightDevice?.batteryPercent}%${if (spotlightDevice?.isCharging == true) "+" else ""}"
                localTelemetry != null && localTelemetry.batteryPercent in 0..100 ->
                    localTelemetry.batteryLabel()
                else -> null
            }
            val headerBatteryCharging = spotlightDevice?.isCharging ?: (localTelemetry?.isCharging == true)
            val headerRawNetwork = when {
                spotlightDevice != null -> spotlightDevice.networkLabel?.takeIf { it.isNotBlank() }
                localTelemetry != null -> localTelemetry.networkLabel().takeIf { it.isNotBlank() }
                else -> null
            }
            val glowPrimary = colorScheme.primary
            val glowSecondary = colorScheme.secondary
            val headerAccentLineColor = when {
                expanded || isConnected || connectedHeaderDevices.isNotEmpty() ->
                    colorScheme.primary.copy(alpha = 0.28f)
                else -> colorScheme.outlineVariant.copy(alpha = 0.35f)
            }

            // Full-width interactive top bar over the seamless full-tab ambient background;
            // Settings / Refresh / Done child controls consume their own clicks independently.
            val screenRipple = LocalDockScreenRipple.current
            val headerInteraction = remember { MutableInteractionSource() }
            var headerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            var headerLastPressInWindow by remember { mutableStateOf<Offset?>(null) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { headerCoords = it }
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                event.changes.firstOrNull { it.changedToDown() && !it.isConsumed }?.let { down ->
                                    val coords = headerCoords
                                    if (coords != null && coords.isAttached) {
                                        headerLastPressInWindow = coords.localToWindow(down.position)
                                    }
                                }
                            }
                        }
                    }
                    .then(
                        if (screenRipple != null) {
                            Modifier.clickable(
                                enabled = !isEditingDecks,
                                interactionSource = headerInteraction,
                                indication = null
                            ) {
                                val origin = headerLastPressInWindow ?: headerCoords?.takeIf { it.isAttached }?.let {
                                    it.localToWindow(Offset(it.size.width / 2f, it.size.height / 2f))
                                }
                                if (origin != null) {
                                    screenRipple.trigger(origin, glowPrimary)
                                }
                                expanded = !expanded
                            }
                        } else {
                            Modifier.clickable(enabled = !isEditingDecks) { expanded = !expanded }
                        }
                    )
                    .testTag("dock_header_expand_toggle")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = 12.dp,
                            top = 10.dp,
                            bottom = if (isEditingDecks) 8.dp else 10.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Row 1: DockLink title aligned cleanly at exact vertical center/height of Settings button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (isEditingDecks) editTitle else stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = onHeaderColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!isEditingDecks) {
                                Icon(
                                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = if (expanded) "Collapse device telemetry" else "Expand device telemetry",
                                    tint = onHeaderMuted,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        ExcludeFromParentRipple {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (expanded && !isEditingDecks) {
                                    IconButton(
                                        onClick = onRefreshFleetTelemetry,
                                        enabled = !isRefreshingFleetTelemetry,
                                        modifier = Modifier.testTag("dock_header_refresh_devices")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = "Refresh device telemetry",
                                            tint = if (isRefreshingFleetTelemetry) onHeaderMuted.copy(alpha = 0.6f) else onHeaderColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                if (isEditingDecks) {
                                    Surface(
                                        onClick = onDoneEditingDecks,
                                        shape = RoundedCornerShape(14.dp),
                                        color = colorScheme.primary,
                                        modifier = Modifier
                                            .widthIn(min = 84.dp)
                                            .heightIn(min = 48.dp)
                                            .testTag("dock_deck_edit_done_btn")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .padding(horizontal = 14.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "Done editing grid",
                                                tint = colorScheme.onPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Done",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = colorScheme.onPrimary,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                } else {
                                    Surface(
                                        onClick = onOpenSettings,
                                        shape = RoundedCornerShape(14.dp),
                                        color = colorScheme.surfaceContainer,
                                        border = BorderStroke(1.dp, colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .widthIn(min = 48.dp)
                                            .heightIn(min = 48.dp)
                                            .testTag("open_settings_button")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .padding(horizontal = 12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Settings,
                                                contentDescription = stringResource(R.string.nav_settings),
                                                tint = colorScheme.onSurface,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.nav_settings),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = colorScheme.onSurface,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Row 2: Live device telemetry strip cleanly tucked under the header row
                    if (!isEditingDecks) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (spotlightDevice != null) {
                                Icon(
                                    imageVector = spotlightDevice.role.iconVector(),
                                    contentDescription = spotlightDevice.role.label,
                                    tint = colorScheme.secondary,
                                    modifier = Modifier.size(12.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(
                                            color = if (isConnected || localTelemetry != null) colorScheme.secondary else colorScheme.primary,
                                            shape = CircleShape
                                        )
                                )
                            }
                            Text(
                                text = if (!expanded) headerDeviceName else compactStatusLine,
                                style = MonoTextStyle.copy(fontSize = 11.sp),
                                color = onHeaderMuted,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (!expanded) {
                                if (headerBatteryText != null) {
                                    CompactHeaderChip(
                                        icon = if (headerBatteryCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                                        label = headerBatteryText,
                                        tint = if (headerBatteryCharging) colorScheme.secondary else colorScheme.primary
                                    )
                                }
                                if (headerRawNetwork != null) {
                                    CompactHeaderChip(
                                        icon = networkIconForLabel(headerRawNetwork),
                                        label = compactNetworkLabel(headerRawNetwork)
                                    )
                                }
                                if (connectedHeaderDevices.size > 1) {
                                    CompactHeaderChip(
                                        icon = Icons.Filled.Devices,
                                        label = "${connectedHeaderDevices.size} live",
                                        tint = colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }
                if (expanded) {
                    HorizontalDivider(thickness = 1.dp, color = headerAccentLineColor)
                }
            }

            // Expanded borderless telemetry drawer (connected devices only + This Device)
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
                    connectedHeaderDevices.forEach { dev ->
                        val isPinned = pinnedDeviceKey.isNotBlank() && dev.key == pinnedDeviceKey
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = pillBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .let { base ->
                                    if (dev.onConnect != null) {
                                        base
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                expanded = false
                                                dev.onConnect.invoke()
                                            }
                                    } else base
                                }
                                .testTag("dock_header_device_${dev.key}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                            imageVector = dev.role.iconVector(),
                                            contentDescription = dev.role.label,
                                            tint = colorScheme.secondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = dev.displayName.ifBlank { "Device" },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = onHeaderColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .background(
                                                    color = colorScheme.secondary,
                                                    shape = CircleShape
                                                )
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (dev.updatedAtMs > 0L) {
                                            Text(
                                                text = PeerDeviceTelemetry.formatAge(dev.updatedAtMs),
                                                style = MonoTextStyle,
                                                color = onHeaderMuted,
                                                maxLines = 1
                                            )
                                        }
                                        IconButton(
                                            onClick = { onPinDevice(if (isPinned) "" else dev.key) },
                                            modifier = Modifier.testTag("dock_header_pin_${dev.key}")
                                        ) {
                                            Icon(
                                                imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                                contentDescription = if (isPinned) "Unpin ${dev.displayName} from top bar" else "Pin ${dev.displayName} to top bar",
                                                tint = if (isPinned) colorScheme.primary else onHeaderMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                if (dev.subtitle.isNotBlank()) {
                                    Text(
                                        text = dev.subtitle,
                                        style = MonoTextStyle,
                                        color = onHeaderMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(end = 10.dp)
                                    )
                                }
                                val hasAnyChip = dev.batteryPercent in 0..100 ||
                                    !dev.androidVersion.isNullOrBlank() ||
                                    !dev.resolution.isNullOrBlank() ||
                                    (dev.tempC != null && dev.tempC > 0f) ||
                                    !dev.networkLabel.isNullOrBlank() ||
                                    dev.ramUsedPercent != null ||
                                    dev.freeStorageGb != null ||
                                    !dev.error.isNullOrBlank()
                                if (hasAnyChip) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(end = 10.dp, top = 2.dp)
                                    ) {
                                        dev.batteryPercent?.takeIf { it in 0..100 }?.let { pct ->
                                            FleetMetricChip(
                                                icon = if (dev.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                                                label = "Bat $pct%${if (dev.isCharging) "+" else ""}",
                                                tint = if (dev.isCharging) colorScheme.secondary else colorScheme.primary
                                            )
                                        }
                                        dev.androidVersion?.let(::formatAndroidVersionLabel)?.let { label ->
                                            FleetMetricChip(icon = Icons.Filled.Devices, label = label)
                                        }
                                        dev.resolution?.takeIf { it.isNotBlank() && it != "-" }?.let {
                                            FleetMetricChip(icon = Icons.Filled.DesktopWindows, label = it)
                                        }
                                        dev.tempC?.takeIf { it > 0f }?.let {
                                            FleetMetricChip(icon = Icons.Filled.Thermostat, label = "${it.toInt()}°C")
                                        }
                                        dev.networkLabel?.takeIf { it.isNotBlank() }?.let {
                                            FleetMetricChip(icon = Icons.Filled.Wifi, label = it)
                                        }
                                        dev.ramUsedPercent?.let {
                                            FleetMetricChip(icon = Icons.Filled.Memory, label = "RAM $it%")
                                        }
                                        dev.freeStorageGb?.let {
                                            FleetMetricChip(icon = Icons.Filled.Storage, label = "%.1f GB".format(it))
                                        }
                                        dev.error?.takeIf { it.isNotBlank() }?.let { err ->
                                            FleetMetricChip(
                                                icon = Icons.Filled.Security,
                                                label = compactConnectionError(err),
                                                tint = colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Local Device Snapshot Block (tapping opens Link controlling This Device)
                    if (localTelemetry != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = pillBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .let { base ->
                                    if (onOpenThisDeviceLink != null) {
                                        base
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                expanded = false
                                                onOpenThisDeviceLink()
                                            }
                                    } else base
                                }
                                .testTag("dock_header_this_device_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 12.dp),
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
                                            imageVector = Icons.Filled.Devices,
                                            contentDescription = "This Device",
                                            tint = colorScheme.secondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "This Device · ${localTelemetry.deviceName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = onHeaderColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .background(
                                                    color = colorScheme.secondary,
                                                    shape = CircleShape
                                                )
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = PeerDeviceTelemetry.formatAge(localTelemetry.updatedAtMs),
                                            style = MonoTextStyle,
                                            color = onHeaderMuted
                                        )
                                        IconButton(
                                            onClick = { onPinDevice(if (isLocalPinned) "" else LOCAL_HEADER_DEVICE_KEY) },
                                            modifier = Modifier.testTag("dock_header_pin_local")
                                        ) {
                                            Icon(
                                                imageVector = if (isLocalPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                                contentDescription = if (isLocalPinned) "Unpin This Device from top bar" else "Pin This Device to top bar",
                                                tint = if (isLocalPinned) colorScheme.primary else onHeaderMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(end = 10.dp)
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
                }
            }
        }
    }
}

@Composable
internal fun deckBannerUsesLightSurface(heroBannerStyle: DeckHeroBannerStyle): Boolean {
    return (heroBannerStyle == DeckHeroBannerStyle.THEME_GRADIENT || heroBannerStyle == DeckHeroBannerStyle.MINIMAL) &&
        MaterialTheme.colorScheme.surfaceContainer.luminance() > 0.5f
}

@Composable
internal fun DeckBannerBackdrop(
    drawableRes: Int,
    contentDescription: String,
    accentColor: Color,
    heroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    customHeroBannerPath: String = "",
    modifier: Modifier = Modifier
) {
    val customBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = heroBannerStyle,
        key2 = customHeroBannerPath
    ) {
        value = if (heroBannerStyle == DeckHeroBannerStyle.CUSTOM_IMAGE && customHeroBannerPath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(customHeroBannerPath)
                    if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
                }.getOrNull()
            }
        } else {
            null
        }
    }

    val resolvedRes = when (heroBannerStyle) {
        DeckHeroBannerStyle.STUDIO_DEFAULT -> drawableRes
        DeckHeroBannerStyle.STUDIO_LINK -> R.drawable.img_deck_link_bg
        DeckHeroBannerStyle.STUDIO_CONTROL -> R.drawable.img_deck_control_bg
        DeckHeroBannerStyle.STUDIO_STREAM -> R.drawable.img_dock_hero_banner_1797562393701
        DeckHeroBannerStyle.STUDIO_TERMINAL -> R.drawable.img_deck_terminal_bg
        DeckHeroBannerStyle.CUSTOM_IMAGE -> if (customBitmap == null) drawableRes else null
        DeckHeroBannerStyle.THEME_GRADIENT, DeckHeroBannerStyle.MINIMAL -> null
    }
    if (customBitmap != null || resolvedRes != null) {
        if (customBitmap != null) {
            Image(
                bitmap = customBitmap!!,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        } else if (resolvedRes != null) {
            Image(
                painter = painterResource(id = resolvedRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }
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

/**
 * Full-bleed Dock tab ambient canvas so the top radial glow & theme tint flow
 * continuously across the entire Dock tab without stopping at a header seam.
 */
@Composable
internal fun DockTabAmbientBackground(
    isConnected: Boolean,
    heroBannerStyle: DeckHeroBannerStyle,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val topAlpha = if (heroBannerStyle == DeckHeroBannerStyle.MINIMAL) 0.04f else 0.13f
    val secondaryAlpha = if (isConnected) 0.08f else 0.045f
    Box(
        modifier = modifier
            .background(scheme.background)
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            scheme.primary.copy(alpha = topAlpha * 0.55f),
                            scheme.primary.copy(alpha = topAlpha * 0.22f),
                            scheme.surfaceContainerLow.copy(alpha = 0.28f),
                            Color.Transparent
                        )
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            scheme.primary.copy(alpha = topAlpha),
                            scheme.secondary.copy(alpha = secondaryAlpha * 0.5f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.18f, size.height * 0.09f),
                        radius = size.width * 0.95f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            scheme.secondary.copy(alpha = secondaryAlpha),
                            scheme.tertiary.copy(alpha = secondaryAlpha * 0.35f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.86f, size.height * 0.62f),
                        radius = size.width * 1.05f
                    )
                )
            }
    )
}
