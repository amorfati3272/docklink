package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.cast.CastReceiverState
import com.example.core.link.DarkModeState
import com.example.core.link.DeviceLinkState
import com.example.core.link.DndMode
import com.example.core.link.PeerDeviceTelemetry
import com.example.core.link.VolumeStreamType
import com.example.core.link.transports.LinkTransportState
import com.example.core.model.AdbConnectionState
import com.example.core.model.DeviceTelemetry
import com.example.core.model.StreamTelemetry
import com.example.data.DockTileOrientation
import com.example.data.LinkQuickToggleOption
import com.example.ui.icons.filled.BatteryChargingFull
import com.example.ui.icons.filled.BatterySaver
import com.example.ui.icons.filled.BatteryStd
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.BrightnessAuto
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.CenterFocusStrong
import com.example.ui.icons.filled.DarkMode
import com.example.ui.icons.filled.DoNotDisturbOn
import com.example.ui.icons.filled.Memory
import com.example.ui.icons.filled.NightlightRound
import com.example.ui.icons.filled.NotificationsActive
import com.example.ui.icons.filled.Pause
import com.example.ui.icons.filled.Public
import com.example.ui.icons.filled.ScreenLockRotation
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.SkipPrevious
import com.example.ui.icons.filled.Speed
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.Thermostat
import com.example.ui.icons.filled.Tv
import com.example.ui.icons.filled.VolumeOff
import com.example.ui.icons.filled.VolumeUp
import com.example.ui.icons.filled.Wifi
import com.example.ui.theme.MonoTextStyle
import kotlin.math.roundToInt

fun isLinkQuickToggleActive(
    option: LinkQuickToggleOption,
    linkDeviceState: DeviceLinkState
): Boolean = when (option) {
    LinkQuickToggleOption.MUTE -> {
        val curVol = linkDeviceState.soundMedia.volumes[VolumeStreamType.MEDIA]?.current ?: 0
        curVol <= 0
    }
    LinkQuickToggleOption.AUTO_BRIGHTNESS -> linkDeviceState.display.autoBrightness
    LinkQuickToggleOption.DARK_MODE -> linkDeviceState.display.darkMode == DarkModeState.YES
    LinkQuickToggleOption.NIGHT_LIGHT -> linkDeviceState.display.nightLightEnabled
    LinkQuickToggleOption.BATTERY_SAVER -> linkDeviceState.powerSystem.batterySaverEnabled
    LinkQuickToggleOption.AUTO_ROTATE -> linkDeviceState.display.autoRotation
    LinkQuickToggleOption.DND -> linkDeviceState.soundMedia.dndMode != DndMode.OFF
    LinkQuickToggleOption.WIFI -> linkDeviceState.quickToggles.wifiEnabled
    LinkQuickToggleOption.BLUETOOTH -> linkDeviceState.quickToggles.bluetoothEnabled
    LinkQuickToggleOption.FIND_DEVICE -> linkDeviceState.soundMedia.isFindingDevice
}

fun iconForLinkQuickToggle(
    option: LinkQuickToggleOption,
    active: Boolean
): ImageVector = when (option) {
    LinkQuickToggleOption.MUTE -> if (active) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp
    LinkQuickToggleOption.AUTO_BRIGHTNESS -> Icons.Filled.BrightnessAuto
    LinkQuickToggleOption.DARK_MODE -> Icons.Filled.DarkMode
    LinkQuickToggleOption.NIGHT_LIGHT -> Icons.Filled.NightlightRound
    LinkQuickToggleOption.BATTERY_SAVER -> Icons.Filled.BatterySaver
    LinkQuickToggleOption.AUTO_ROTATE -> Icons.Filled.ScreenLockRotation
    LinkQuickToggleOption.DND -> Icons.Filled.DoNotDisturbOn
    LinkQuickToggleOption.WIFI -> Icons.Filled.Wifi
    LinkQuickToggleOption.BLUETOOTH -> Icons.Filled.Bluetooth
    LinkQuickToggleOption.FIND_DEVICE -> Icons.Filled.NotificationsActive
}

@Composable
fun DockMediaControlsBar(
    orientation: DockTileOrientation,
    isPlaying: Boolean,
    trackTitle: String,
    accent: Color,
    onMediaAction: (String) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (orientation != DockTileOrientation.COMPACT) {
            Text(
                text = trackTitle.ifBlank { "No active media session" },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockTransportButton(
                icon = Icons.Filled.SkipPrevious,
                label = null,
                contentDescription = "Previous track",
                selected = false,
                accent = accent,
                onClick = { onMediaAction("previous") },
                testTag = "${testTagPrefix}_media_prev_btn",
                modifier = Modifier.weight(1f)
            )
            DockTransportButton(
                icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                label = if (orientation == DockTileOrientation.HORIZONTAL) {
                    if (isPlaying) "Pause" else "Play"
                } else null,
                contentDescription = if (isPlaying) "Pause media" else "Play media",
                selected = isPlaying,
                accent = accent,
                onClick = { onMediaAction("play_pause") },
                testTag = "${testTagPrefix}_media_play_pause_btn",
                modifier = Modifier.weight(if (orientation == DockTileOrientation.HORIZONTAL) 1.5f else 1.2f)
            )
            DockTransportButton(
                icon = Icons.Filled.SkipNext,
                label = null,
                contentDescription = "Next track",
                selected = false,
                accent = accent,
                onClick = { onMediaAction("next") },
                testTag = "${testTagPrefix}_media_next_btn",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DockTransportButton(
    icon: ImageVector,
    label: String?,
    contentDescription: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) accent.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
            if (!label.isNullOrBlank()) {
                Spacer(Modifier.size(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun DockQuickToggleMatrix(
    toggles: List<LinkQuickToggleOption>,
    linkDeviceState: DeviceLinkState,
    orientation: DockTileOrientation,
    accent: Color,
    onToggleById: (String) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val shown = when (orientation) {
        DockTileOrientation.COMPACT -> toggles.take(2)
        DockTileOrientation.VERTICAL -> toggles.take(4)
        DockTileOrientation.HORIZONTAL -> toggles.take(6)
    }
    val columns = when (orientation) {
        DockTileOrientation.HORIZONTAL -> if (shown.size <= 4) shown.size.coerceAtLeast(2) else 3
        DockTileOrientation.VERTICAL -> 2
        DockTileOrientation.COMPACT -> 2
    }
    val rows = shown.chunked(columns)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                rowItems.forEach { opt ->
                    val active = isLinkQuickToggleActive(opt, linkDeviceState)
                    Surface(
                        onClick = { onToggleById(opt.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) accent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (active) accent.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("${testTagPrefix}_toggle_${opt.id}")
                    ) {
                        if (orientation == DockTileOrientation.VERTICAL) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = iconForLinkQuickToggle(opt, active),
                                    contentDescription = opt.label,
                                    tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = opt.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) accent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = iconForLinkQuickToggle(opt, active),
                                    contentDescription = null,
                                    tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.size(5.dp))
                                Text(
                                    text = opt.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) accent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (rowItems.size < columns) {
                    repeat(columns - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun DockHardwareMonitorPanel(
    linkDeviceState: DeviceLinkState,
    adbTelemetry: DeviceTelemetry,
    localTelemetry: PeerDeviceTelemetry?,
    streamTelemetry: StreamTelemetry,
    adbState: AdbConnectionState,
    linkTransportState: LinkTransportState,
    orientation: DockTileOrientation,
    accent: Color,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val batPct = linkDeviceState.powerSystem.batteryPercent.takeIf { it in 0..100 }
        ?: adbTelemetry.batteryLevel.takeIf { it in 0..100 }
        ?: localTelemetry?.batteryPercent?.takeIf { it in 0..100 }
    val isCharging = when {
        linkDeviceState.powerSystem.batteryPercent in 0..100 -> linkDeviceState.powerSystem.isCharging
        adbTelemetry.batteryLevel in 0..100 -> adbTelemetry.isCharging
        else -> localTelemetry?.isCharging == true
    }
    val tempC = linkDeviceState.powerSystem.batteryTempC?.takeIf { it > 0f }
        ?: linkDeviceState.powerSystem.cpuTempC?.takeIf { it > 0f }
        ?: adbTelemetry.tempC?.takeIf { it > 0f }
        ?: localTelemetry?.batteryTempC?.takeIf { it > 0f }
    val ramPct = when {
        linkDeviceState.powerSystem.ramTotalBytes > 0L ->
            ((linkDeviceState.powerSystem.ramUsedBytes.toFloat() / linkDeviceState.powerSystem.ramTotalBytes.toFloat()) * 100f)
                .roundToInt().coerceIn(0, 100)
        adbTelemetry.ramUsedMb != null && (adbTelemetry.ramTotalMb ?: 0) > 0 ->
            ((adbTelemetry.ramUsedMb!!.toFloat() / adbTelemetry.ramTotalMb!!.toFloat()) * 100f)
                .roundToInt().coerceIn(0, 100)
        else -> localTelemetry?.ramUsedPercent?.takeIf { it in 0..100 }
    }
    val netOrStreamLabel = when {
        streamTelemetry.isStreaming -> "${streamTelemetry.fps.toInt()} FPS · ${streamTelemetry.decodeLatencyMs.toInt()}ms"
        !localTelemetry?.networkLabel().isNullOrBlank() && localTelemetry?.networkLabel() != "Offline" ->
            localTelemetry?.networkLabel() ?: "Online"
        adbState == AdbConnectionState.CONNECTED -> "ADB Live"
        linkTransportState.isDirectPeerConnected -> linkTransportState.selectedTransport.shortLabel
        else -> "Standby"
    }

    val metrics = listOf(
        Triple(
            if (batPct != null) "$batPct%${if (isCharging) "+" else ""}" else "—",
            "Battery",
            if (isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd
        ),
        Triple(
            tempC?.let { "${it.roundToInt()}°C" } ?: "—",
            "Thermal",
            Icons.Filled.Thermostat
        ),
        Triple(
            ramPct?.let { "$it%" } ?: "—",
            "Memory",
            Icons.Filled.Memory
        ),
        Triple(
            netOrStreamLabel,
            if (streamTelemetry.isStreaming) "Stream" else "Link",
            Icons.Filled.Speed
        )
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_hardware_monitor"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (orientation == DockTileOrientation.HORIZONTAL) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                metrics.forEach { (value, label, icon) ->
                    HardwareMetricBlock(
                        value = value,
                        label = label,
                        icon = icon,
                        accent = accent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (batPct != null || ramPct != null) {
                val barValue = ((batPct ?: ramPct ?: 0) / 100f).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { barValue },
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(99.dp))
                )
            }
        } else {
            val shown = if (orientation == DockTileOrientation.COMPACT) metrics.take(2) else metrics
            shown.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pair.forEach { (value, label, icon) ->
                        HardwareMetricBlock(
                            value = value,
                            label = label,
                            icon = icon,
                            accent = accent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DockPowerDeviceWidget(
    linkDeviceState: DeviceLinkState,
    adbTelemetry: DeviceTelemetry,
    localTelemetry: PeerDeviceTelemetry?,
    orientation: DockTileOrientation,
    accent: Color,
    onToggleQuickSettingById: (String) -> Unit,
    onExecuteDeviceAction: (String) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val batPct = linkDeviceState.powerSystem.batteryPercent.takeIf { it in 0..100 }
        ?: adbTelemetry.batteryLevel.takeIf { it in 0..100 }
        ?: localTelemetry?.batteryPercent?.takeIf { it in 0..100 }
    val saverActive = linkDeviceState.powerSystem.batterySaverEnabled

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_power_device_widget"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (batPct != null && orientation != DockTileOrientation.COMPACT) {
            LinearProgressIndicator(
                progress = { (batPct / 100f).coerceIn(0f, 1f) },
                color = if (saverActive) MaterialTheme.colorScheme.tertiary else accent,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(99.dp))
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DockTransportButton(
                icon = Icons.Filled.BatterySaver,
                label = if (saverActive) "Saver ON" else "Saver",
                contentDescription = "Toggle battery saver",
                selected = saverActive,
                accent = MaterialTheme.colorScheme.tertiary,
                onClick = { onToggleQuickSettingById(LinkQuickToggleOption.BATTERY_SAVER.id) },
                testTag = "${testTagPrefix}_power_saver_btn",
                modifier = Modifier.weight(1f)
            )
            DockTransportButton(
                icon = Icons.Filled.CenterFocusStrong,
                label = if (orientation == DockTileOrientation.HORIZONTAL) "Capture" else null,
                contentDescription = "Take screenshot",
                selected = false,
                accent = accent,
                onClick = { onExecuteDeviceAction("screenshot") },
                testTag = "${testTagPrefix}_power_screenshot_btn",
                modifier = Modifier.weight(1f)
            )
            if (orientation != DockTileOrientation.COMPACT) {
                DockTransportButton(
                    icon = Icons.Filled.Lock,
                    label = if (orientation == DockTileOrientation.HORIZONTAL) "Lock" else null,
                    contentDescription = "Lock screen",
                    selected = false,
                    accent = accent,
                    onClick = { onExecuteDeviceAction("lock") },
                    testTag = "${testTagPrefix}_power_lock_btn",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun DockDisplayShortcutsWidget(
    linkDeviceState: DeviceLinkState,
    orientation: DockTileOrientation,
    accent: Color,
    onToggleQuickSettingById: (String) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    DockQuickToggleMatrix(
        toggles = listOf(
            LinkQuickToggleOption.DARK_MODE,
            LinkQuickToggleOption.NIGHT_LIGHT,
            LinkQuickToggleOption.AUTO_BRIGHTNESS,
            LinkQuickToggleOption.AUTO_ROTATE
        ),
        linkDeviceState = linkDeviceState,
        orientation = orientation,
        accent = accent,
        onToggleById = onToggleQuickSettingById,
        testTagPrefix = "${testTagPrefix}_display",
        modifier = modifier
    )
}

@Composable
private fun HardwareMetricBlock(
    value: String,
    label: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MonoTextStyle,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun DockCastControlWidget(
    castReceiverState: CastReceiverState,
    orientation: DockTileOrientation,
    accent: Color,
    onCastAction: (String) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val active = castReceiverState.activeMedia
    val isRunning = castReceiverState.running

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_cast_controls"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (orientation != DockTileOrientation.COMPACT) {
            val subtitle = when {
                active != null -> "${active.protocol.displayName} · ${active.title}"
                isRunning -> castReceiverState.webCasterUrl ?: "Receiver ready on LAN"
                else -> "Receiver standby · Tap Start or Web Caster"
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = if (active != null || isRunning) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }

        if (active != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DockTransportButton(
                    icon = if (active.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    label = if (orientation == DockTileOrientation.HORIZONTAL) {
                        if (active.isPlaying) "Pause" else "Play"
                    } else null,
                    contentDescription = if (active.isPlaying) "Pause Cast media" else "Play Cast media",
                    selected = active.isPlaying,
                    accent = accent,
                    onClick = { onCastAction("play_pause") },
                    testTag = "${testTagPrefix}_cast_play_pause_btn",
                    modifier = Modifier.weight(1f)
                )
                DockTransportButton(
                    icon = Icons.Filled.Tv,
                    label = if (orientation == DockTileOrientation.HORIZONTAL) "Stage" else null,
                    contentDescription = "Open Cast Stage",
                    selected = true,
                    accent = accent,
                    onClick = { onCastAction("open_stage") },
                    testTag = "${testTagPrefix}_cast_stage_btn",
                    modifier = Modifier.weight(1f)
                )
                DockTransportButton(
                    icon = Icons.Filled.Stop,
                    label = null,
                    contentDescription = "Stop Cast media",
                    selected = false,
                    accent = MaterialTheme.colorScheme.error,
                    onClick = { onCastAction("stop_cast") },
                    testTag = "${testTagPrefix}_cast_stop_btn",
                    modifier = Modifier.weight(0.85f)
                )
            }
            if (orientation != DockTileOrientation.COMPACT) {
                DockTransportButton(
                    icon = Icons.Filled.Public,
                    label = "Web Caster",
                    contentDescription = "Open Web Caster",
                    selected = false,
                    accent = accent,
                    onClick = { onCastAction("web_caster") },
                    testTag = "${testTagPrefix}_cast_web_caster_btn",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DockTransportButton(
                    icon = if (isRunning) Icons.Filled.Stop else Icons.Filled.Cast,
                    label = if (orientation == DockTileOrientation.HORIZONTAL) {
                        if (isRunning) "Stop" else "Start"
                    } else null,
                    contentDescription = if (isRunning) "Stop Cast Receiver" else "Start Cast Receiver",
                    selected = isRunning,
                    accent = accent,
                    onClick = { onCastAction("toggle_receiver") },
                    testTag = "${testTagPrefix}_cast_toggle_btn",
                    modifier = Modifier.weight(1f)
                )
                DockTransportButton(
                    icon = Icons.Filled.Tv,
                    label = if (orientation == DockTileOrientation.HORIZONTAL) "Stage" else null,
                    contentDescription = "Open Cast Stage",
                    selected = false,
                    accent = accent,
                    onClick = { onCastAction("open_stage") },
                    testTag = "${testTagPrefix}_cast_stage_btn",
                    modifier = Modifier.weight(1f)
                )
                DockTransportButton(
                    icon = Icons.Filled.Public,
                    label = if (orientation == DockTileOrientation.HORIZONTAL) "Web Cast" else null,
                    contentDescription = "Open Web Caster",
                    selected = false,
                    accent = MaterialTheme.colorScheme.primary,
                    onClick = { onCastAction("web_caster") },
                    testTag = "${testTagPrefix}_cast_web_caster_btn",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun DockCastLiveStrip(
    castReceiverState: CastReceiverState,
    onCastAction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val active = castReceiverState.activeMedia
    val accent = MaterialTheme.colorScheme.secondary
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = 1.dp,
            color = if (active != null) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("dock_cast_live_strip")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Cast,
                    contentDescription = "Cast Receiver",
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = active?.title?.takeIf { it.isNotBlank() } ?: "Cast Receiver Live",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            active != null -> "${active.protocol.displayName} · ${if (active.isPlaying) "Playing" else "Paused"}"
                            else -> castReceiverState.webCasterUrl ?: "AirPlay · Cast/DIAL · DLNA ready"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TelemetryPill(
                    label = if (active != null) {
                        if (active.isPlaying) "CASTING" else "PAUSED"
                    } else {
                        "RECEIVER ON"
                    },
                    dotColor = accent
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (active != null) {
                    DockTransportButton(
                        icon = if (active.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        label = if (active.isPlaying) "Pause" else "Play",
                        contentDescription = if (active.isPlaying) "Pause Cast media" else "Play Cast media",
                        selected = active.isPlaying,
                        accent = accent,
                        onClick = { onCastAction("play_pause") },
                        testTag = "dock_cast_strip_play_pause_btn",
                        modifier = Modifier.weight(1f)
                    )
                }
                DockTransportButton(
                    icon = Icons.Filled.Tv,
                    label = "Stage",
                    contentDescription = "Open Cast Stage",
                    selected = false,
                    accent = accent,
                    onClick = { onCastAction("open_stage") },
                    testTag = "dock_cast_strip_stage_btn",
                    modifier = Modifier.weight(1f)
                )
                DockTransportButton(
                    icon = Icons.Filled.Public,
                    label = "Web Caster",
                    contentDescription = "Open Web Caster",
                    selected = false,
                    accent = MaterialTheme.colorScheme.primary,
                    onClick = { onCastAction("web_caster") },
                    testTag = "dock_cast_strip_web_caster_btn",
                    modifier = Modifier.weight(1.1f)
                )
                DockTransportButton(
                    icon = Icons.Filled.Stop,
                    label = null,
                    contentDescription = if (active != null) "Stop Cast media" else "Stop Cast Receiver",
                    selected = false,
                    accent = MaterialTheme.colorScheme.error,
                    onClick = { onCastAction(if (active != null) "stop_cast" else "toggle_receiver") },
                    testTag = "dock_cast_strip_stop_btn",
                    modifier = Modifier.weight(0.6f)
                )
            }
        }
    }
}
