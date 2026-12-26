package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.cast.CastReceiverState
import com.example.core.integrations.EcosystemLauncher
import com.example.core.link.DeviceLinkState
import com.example.core.link.PeerDeviceTelemetry
import com.example.core.link.VolumeStreamType
import com.example.core.link.transports.LinkTransportState
import com.example.core.model.AdbConnectionState
import com.example.core.model.CustomDockMode
import com.example.core.model.DeviceTelemetry
import com.example.core.model.PinnedRemoteApp
import com.example.core.model.RemoteMode
import com.example.core.model.StreamTelemetry
import com.example.data.ControlDeckTransportScope
import com.example.data.DockTileCustomConfig
import com.example.data.DockTileOrientation
import com.example.data.DockTileWidgetStyle
import com.example.data.StreamDeckModeScope
import com.example.data.TermuxDeckModeScope
import com.example.ui.DockUiState
import com.example.ui.icons.filled.Apps
import com.example.ui.icons.filled.BatteryChargingFull
import com.example.ui.icons.filled.BatteryStd
import com.example.ui.icons.filled.BrightnessAuto
import com.example.ui.icons.filled.BrightnessHigh
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.MusicNote
import com.example.ui.icons.filled.Terminal
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.VolumeOff
import com.example.ui.icons.filled.VolumeUp
import com.example.ui.theme.MonoTextStyle
import kotlin.math.roundToInt

/**
 * Outer Touch Grid tile container: supports Compact, Horizontal (2x1), and Vertical (1x2)
 * layouts cleanly while keeping long-press edit mode accessible without inner ripple bleed.
 */
@Composable
internal fun TouchGridDeckSurface(
    isLive: Boolean,
    orientation: DockTileOrientation,
    accent: Color,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val isFullWidth = orientation.isFullWidth
    val isVertical = orientation == DockTileOrientation.VERTICAL
    val shape = RoundedCornerShape(
        when {
            isFullWidth -> 22.dp
            isVertical -> 20.dp
            else -> 18.dp
        }
    )
    val containerColor = if (isLive) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val borderColor = if (isLive) {
        accent.copy(alpha = 0.52f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .then(if (isVertical) Modifier.heightIn(min = 196.dp) else Modifier)
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        currentOnLongClick()
                    }
                )
            }
    ) {
        val hPad = if (isFullWidth) 16.dp else 12.dp
        val vPad = when (orientation) {
            DockTileOrientation.HORIZONTAL -> 12.dp
            DockTileOrientation.VERTICAL -> 14.dp
            DockTileOrientation.COMPACT -> 10.dp
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hPad, vertical = vPad),
            verticalArrangement = Arrangement.spacedBy(if (isFullWidth || isVertical) 8.dp else 6.dp),
            content = content
        )
    }
}

/**
 * Clickable top identity area for a Touch Grid tile (no Tune/Option icon button on the tile).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TouchGridDeckPrimaryArea(
    title: String,
    icon: ImageVector,
    accent: Color,
    isLive: Boolean,
    statusLabel: String,
    orientation: DockTileOrientation,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    tileTestTag: String,
    isTv: Boolean = false,
    trailingBadge: (@Composable () -> Unit)? = null,
    summaryContent: (@Composable () -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val isWide = orientation.isFullWidth

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isTv) Modifier.tvFocusHighlight(RoundedCornerShape(14.dp), accent) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag(tileTestTag),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (isWide) 34.dp else 28.dp)
                    .background(
                        color = if (isLive) accent.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isLive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(if (isWide) 18.dp else 16.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = if (isWide) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(
                                color = if (isLive) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                shape = CircleShape
                            )
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isLive) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isLive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            trailingBadge?.invoke()
        }

        if (summaryContent != null) {
            summaryContent()
        }
    }
}

@Composable
internal fun TouchGridActionPill(
    label: String,
    selected: Boolean,
    accent: Color,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun CustomWidgetOverlayForTile(
    style: DockTileWidgetStyle,
    orientation: DockTileOrientation,
    tileConfig: DockTileCustomConfig,
    linkDeviceState: DeviceLinkState,
    adbTelemetry: DeviceTelemetry,
    localTelemetry: PeerDeviceTelemetry?,
    streamTelemetry: StreamTelemetry,
    adbState: AdbConnectionState,
    linkTransportState: LinkTransportState,
    accent: Color,
    onMediaAction: (String) -> Unit,
    onToggleMute: () -> Unit,
    onSetVolume: (Int) -> Unit,
    onSetBrightness: (Int) -> Unit,
    onToggleAutoBrightness: () -> Unit,
    onToggleQuickSettingById: (String) -> Unit,
    onExecuteDeviceAction: (String) -> Unit = {},
    castReceiverState: CastReceiverState = CastReceiverState(),
    onCastAction: (String) -> Unit = {},
    testTagPrefix: String
) {
    val media = linkDeviceState.soundMedia.activeMedia
    val mediaVol = linkDeviceState.soundMedia.volumes[VolumeStreamType.MEDIA]
    val maxVol = (mediaVol?.max ?: 15).coerceAtLeast(1)
    val curVol = (mediaVol?.current ?: 0).coerceIn(0, maxVol)
    val isMuted = curVol <= 0
    val volFraction = (curVol.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f)
    val volPct = (volFraction * 100f).roundToInt()

    val brightnessRaw = linkDeviceState.display.brightness.coerceIn(1, 255)
    val isAutoBrightness = linkDeviceState.display.autoBrightness
    val brightnessFraction = ((brightnessRaw - 1).coerceAtLeast(0) / 254f).coerceIn(0f, 1f)
    val brightnessPct = ((brightnessRaw / 255f) * 100f).roundToInt().coerceIn(1, 100)

    when (style) {
        DockTileWidgetStyle.MEDIA_CONTROLS -> {
            DockMediaControlsBar(
                orientation = orientation,
                isPlaying = media.isPlaying,
                trackTitle = media.title,
                accent = accent,
                onMediaAction = onMediaAction,
                testTagPrefix = testTagPrefix
            )
            if (orientation != DockTileOrientation.COMPACT) {
                SwipeableGridSliderPill(
                    label = if (isMuted) "Muted" else "Vol $volPct%",
                    fraction = volFraction,
                    stepCount = maxVol,
                    active = isMuted,
                    accent = accent,
                    icon = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                    onTap = onToggleMute,
                    onFractionChange = { frac ->
                        onSetVolume((frac * maxVol).roundToInt().coerceIn(0, maxVol))
                    },
                    testTag = "${testTagPrefix}_widget_vol_slider",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        DockTileWidgetStyle.QUICK_TOGGLES -> {
            DockQuickToggleMatrix(
                toggles = tileConfig.resolvedQuickToggles(),
                linkDeviceState = linkDeviceState,
                orientation = orientation,
                accent = accent,
                onToggleById = onToggleQuickSettingById,
                testTagPrefix = testTagPrefix
            )
        }
        DockTileWidgetStyle.HARDWARE_MONITOR -> {
            DockHardwareMonitorPanel(
                linkDeviceState = linkDeviceState,
                adbTelemetry = adbTelemetry,
                localTelemetry = localTelemetry,
                streamTelemetry = streamTelemetry,
                adbState = adbState,
                linkTransportState = linkTransportState,
                orientation = orientation,
                accent = accent,
                testTagPrefix = testTagPrefix
            )
        }
        DockTileWidgetStyle.POWER_DEVICE -> {
            DockPowerDeviceWidget(
                linkDeviceState = linkDeviceState,
                adbTelemetry = adbTelemetry,
                localTelemetry = localTelemetry,
                orientation = orientation,
                accent = accent,
                onToggleQuickSettingById = onToggleQuickSettingById,
                onExecuteDeviceAction = onExecuteDeviceAction,
                testTagPrefix = testTagPrefix
            )
        }
        DockTileWidgetStyle.DISPLAY_SHORTCUTS -> {
            DockDisplayShortcutsWidget(
                linkDeviceState = linkDeviceState,
                orientation = orientation,
                accent = accent,
                onToggleQuickSettingById = onToggleQuickSettingById,
                testTagPrefix = testTagPrefix
            )
        }
        DockTileWidgetStyle.SLIDERS_MIX -> {
            if (orientation == DockTileOrientation.HORIZONTAL) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SwipeableGridSliderPill(
                        label = if (isMuted) "Muted" else "Vol $volPct%",
                        fraction = volFraction,
                        stepCount = maxVol,
                        active = isMuted,
                        accent = accent,
                        icon = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                        onTap = onToggleMute,
                        onFractionChange = { frac ->
                            onSetVolume((frac * maxVol).roundToInt().coerceIn(0, maxVol))
                        },
                        testTag = "${testTagPrefix}_widget_vol_slider",
                        modifier = Modifier.weight(1f)
                    )
                    SwipeableGridSliderPill(
                        label = if (isAutoBrightness) "Auto $brightnessPct%" else "Bright $brightnessPct%",
                        fraction = brightnessFraction,
                        stepCount = 50,
                        active = isAutoBrightness,
                        accent = MaterialTheme.colorScheme.secondary,
                        icon = if (isAutoBrightness) Icons.Filled.BrightnessAuto else Icons.Filled.BrightnessHigh,
                        onTap = onToggleAutoBrightness,
                        onFractionChange = { frac ->
                            onSetBrightness((1 + (frac * 254f).roundToInt()).coerceIn(1, 255))
                        },
                        testTag = "${testTagPrefix}_widget_bright_slider",
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                SwipeableGridSliderPill(
                    label = if (isMuted) "Muted" else "Vol $volPct%",
                    fraction = volFraction,
                    stepCount = maxVol,
                    active = isMuted,
                    accent = accent,
                    icon = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                    onTap = onToggleMute,
                    onFractionChange = { frac ->
                        onSetVolume((frac * maxVol).roundToInt().coerceIn(0, maxVol))
                    },
                    testTag = "${testTagPrefix}_widget_vol_slider",
                    modifier = Modifier.fillMaxWidth()
                )
                if (orientation == DockTileOrientation.VERTICAL) {
                    SwipeableGridSliderPill(
                        label = if (isAutoBrightness) "Auto $brightnessPct%" else "Bright $brightnessPct%",
                        fraction = brightnessFraction,
                        stepCount = 50,
                        active = isAutoBrightness,
                        accent = MaterialTheme.colorScheme.secondary,
                        icon = if (isAutoBrightness) Icons.Filled.BrightnessAuto else Icons.Filled.BrightnessHigh,
                        onTap = onToggleAutoBrightness,
                        onFractionChange = { frac ->
                            onSetBrightness((1 + (frac * 254f).roundToInt()).coerceIn(1, 255))
                        },
                        testTag = "${testTagPrefix}_widget_bright_slider",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        DockTileWidgetStyle.CAST_CONTROLS -> {
            DockCastControlWidget(
                castReceiverState = castReceiverState,
                orientation = orientation,
                accent = accent,
                onCastAction = onCastAction,
                testTagPrefix = testTagPrefix
            )
        }
        DockTileWidgetStyle.AUTO,
        DockTileWidgetStyle.ACTIONS_PAD -> Unit
    }
}

@Composable
fun LinkGridDeckTile(
    tileConfig: DockTileCustomConfig,
    linkTransportState: LinkTransportState,
    linkDeviceState: DeviceLinkState,
    adbState: AdbConnectionState,
    adbTelemetry: DeviceTelemetry,
    localTelemetry: PeerDeviceTelemetry?,
    streamTelemetry: StreamTelemetry,
    activeDeviceName: String,
    fallbackBatteryPercent: Int?,
    fallbackIsCharging: Boolean,
    onOpenLink: () -> Unit,
    onLongClick: () -> Unit,
    onMediaAction: (String) -> Unit,
    onToggleMute: () -> Unit,
    onSetVolume: (Int) -> Unit = {},
    onSetBrightness: (Int) -> Unit = {},
    onToggleAutoBrightness: () -> Unit = {},
    onToggleQuickSettingById: (String) -> Unit = {},
    onExecuteDeviceAction: (String) -> Unit = {},
    castReceiverState: CastReceiverState = CastReceiverState(),
    onCastAction: (String) -> Unit = {},
    isTv: Boolean = false,
    modifier: Modifier = Modifier
) {
    val orientation = tileConfig.orientation
    val widgetStyle = tileConfig.widgetStyle
    val accent = MaterialTheme.colorScheme.primary
    val isLive = linkTransportState.isDirectPeerConnected ||
        linkTransportState.isControllingLocalDevice ||
        adbState == AdbConnectionState.CONNECTED
    val media = linkDeviceState.soundMedia.activeMedia
    val mediaVol = linkDeviceState.soundMedia.volumes[VolumeStreamType.MEDIA]
    val maxVol = (mediaVol?.max ?: 15).coerceAtLeast(1)
    val curVol = (mediaVol?.current ?: 0).coerceIn(0, maxVol)
    val isMuted = curVol <= 0
    val volFraction = (curVol.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f)
    val volPct = (volFraction * 100f).roundToInt()

    val brightnessRaw = linkDeviceState.display.brightness.coerceIn(1, 255)
    val isAutoBrightness = linkDeviceState.display.autoBrightness
    val brightnessFraction = ((brightnessRaw - 1).coerceAtLeast(0) / 254f).coerceIn(0f, 1f)
    val brightnessPct = ((brightnessRaw / 255f) * 100f).roundToInt().coerceIn(1, 100)

    val batteryPct = linkDeviceState.powerSystem.batteryPercent.takeIf { it in 0..100 } ?: fallbackBatteryPercent
    val isCharging = if (linkDeviceState.powerSystem.batteryPercent in 0..100) {
        linkDeviceState.powerSystem.isCharging
    } else fallbackIsCharging

    val statusLabel = when {
        linkTransportState.isControllingLocalDevice -> stringResource(R.string.this_device_label)
        isLive -> activeDeviceName.ifBlank { linkTransportState.connectedPeer?.name ?: stringResource(R.string.deck_link_connected) }
        else -> linkTransportState.selectedTransport.shortLabel
    }

    TouchGridDeckSurface(
        isLive = isLive,
        orientation = orientation,
        accent = accent,
        onLongClick = onLongClick,
        modifier = modifier
    ) {
        val primaryLine = when {
            media.title.isNotBlank() -> media.title
            batteryPct != null -> stringResource(
                if (isCharging) R.string.deck_link_battery_charging else R.string.deck_link_battery_level,
                batteryPct
            )
            isLive -> stringResource(R.string.deck_link_quick_toggles)
            else -> stringResource(R.string.deck_link_tap_to_link)
        }

        TouchGridDeckPrimaryArea(
            title = "Link",
            icon = Icons.Filled.Link,
            accent = accent,
            isLive = isLive,
            statusLabel = statusLabel,
            orientation = orientation,
            onClick = onOpenLink,
            onLongClick = onLongClick,
            tileTestTag = "link_deck_banner",
            isTv = isTv,
            trailingBadge = if (batteryPct != null && (orientation != DockTileOrientation.COMPACT || media.title.isNotBlank())) {
                {
                    Text(
                        text = "$batteryPct%${if (isCharging) "+" else ""}",
                        style = MonoTextStyle,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            } else null
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = when {
                        media.title.isNotBlank() -> Icons.Filled.MusicNote
                        isCharging -> Icons.Filled.BatteryChargingFull
                        else -> Icons.Filled.BatteryStd
                    },
                    contentDescription = null,
                    tint = if (isLive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = primaryLine,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (widgetStyle != DockTileWidgetStyle.AUTO && widgetStyle != DockTileWidgetStyle.ACTIONS_PAD) {
            CustomWidgetOverlayForTile(
                style = widgetStyle,
                orientation = orientation,
                tileConfig = tileConfig,
                linkDeviceState = linkDeviceState,
                adbTelemetry = adbTelemetry,
                localTelemetry = localTelemetry,
                streamTelemetry = streamTelemetry,
                adbState = adbState,
                linkTransportState = linkTransportState,
                accent = accent,
                onMediaAction = onMediaAction,
                onToggleMute = onToggleMute,
                onSetVolume = onSetVolume,
                onSetBrightness = onSetBrightness,
                onToggleAutoBrightness = onToggleAutoBrightness,
                onToggleQuickSettingById = onToggleQuickSettingById,
                onExecuteDeviceAction = onExecuteDeviceAction,
                castReceiverState = castReceiverState,
                onCastAction = onCastAction,
                testTagPrefix = "link_deck"
            )
            if (orientation == DockTileOrientation.HORIZONTAL && widgetStyle == DockTileWidgetStyle.MEDIA_CONTROLS) {
                DockQuickToggleMatrix(
                    toggles = tileConfig.resolvedQuickToggles().take(4),
                    linkDeviceState = linkDeviceState,
                    orientation = orientation,
                    accent = MaterialTheme.colorScheme.secondary,
                    onToggleById = onToggleQuickSettingById,
                    testTagPrefix = "link_deck"
                )
            }
        } else {
            // Link Smart Default: Prev/Play/Next + Vol/Brightness sliders + Quick Toggles
            when (orientation) {
                DockTileOrientation.HORIZONTAL -> {
                    DockMediaControlsBar(
                        orientation = orientation,
                        isPlaying = media.isPlaying,
                        trackTitle = media.title,
                        accent = accent,
                        onMediaAction = onMediaAction,
                        testTagPrefix = "link_deck"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SwipeableGridSliderPill(
                            label = if (isMuted) "Muted" else "Vol $volPct%",
                            fraction = volFraction,
                            stepCount = maxVol,
                            active = isMuted,
                            accent = accent,
                            icon = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                            onTap = onToggleMute,
                            onFractionChange = { frac ->
                                onSetVolume((frac * maxVol).roundToInt().coerceIn(0, maxVol))
                            },
                            testTag = "link_deck_volume_slider_pill",
                            modifier = Modifier.weight(1f)
                        )
                        SwipeableGridSliderPill(
                            label = if (isAutoBrightness) "Auto $brightnessPct%" else "Bright $brightnessPct%",
                            fraction = brightnessFraction,
                            stepCount = 50,
                            active = isAutoBrightness,
                            accent = MaterialTheme.colorScheme.secondary,
                            icon = if (isAutoBrightness) Icons.Filled.BrightnessAuto else Icons.Filled.BrightnessHigh,
                            onTap = onToggleAutoBrightness,
                            onFractionChange = { frac ->
                                onSetBrightness((1 + (frac * 254f).roundToInt()).coerceIn(1, 255))
                            },
                            testTag = "link_deck_brightness_slider_pill",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    DockQuickToggleMatrix(
                        toggles = tileConfig.resolvedQuickToggles().take(4),
                        linkDeviceState = linkDeviceState,
                        orientation = orientation,
                        accent = MaterialTheme.colorScheme.secondary,
                        onToggleById = onToggleQuickSettingById,
                        testTagPrefix = "link_deck"
                    )
                }
                DockTileOrientation.VERTICAL -> {
                    DockMediaControlsBar(
                        orientation = orientation,
                        isPlaying = media.isPlaying,
                        trackTitle = media.title,
                        accent = accent,
                        onMediaAction = onMediaAction,
                        testTagPrefix = "link_deck"
                    )
                    SwipeableGridSliderPill(
                        label = if (isMuted) "Muted" else "Vol $volPct%",
                        fraction = volFraction,
                        stepCount = maxVol,
                        active = isMuted,
                        accent = accent,
                        icon = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                        onTap = onToggleMute,
                        onFractionChange = { frac ->
                            onSetVolume((frac * maxVol).roundToInt().coerceIn(0, maxVol))
                        },
                        testTag = "link_deck_vertical_volume_pill",
                        modifier = Modifier.fillMaxWidth()
                    )
                    DockQuickToggleMatrix(
                        toggles = tileConfig.resolvedQuickToggles().take(2),
                        linkDeviceState = linkDeviceState,
                        orientation = orientation,
                        accent = MaterialTheme.colorScheme.secondary,
                        onToggleById = onToggleQuickSettingById,
                        testTagPrefix = "link_deck"
                    )
                }
                DockTileOrientation.COMPACT -> {
                    DockMediaControlsBar(
                        orientation = orientation,
                        isPlaying = media.isPlaying,
                        trackTitle = media.title,
                        accent = accent,
                        onMediaAction = onMediaAction,
                        testTagPrefix = "link_deck"
                    )
                    SwipeableGridSliderPill(
                        label = if (isMuted) "Muted" else "Vol $volPct%",
                        fraction = volFraction,
                        stepCount = maxVol,
                        active = isMuted,
                        accent = accent,
                        icon = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                        onTap = onToggleMute,
                        onFractionChange = { frac ->
                            onSetVolume((frac * maxVol).roundToInt().coerceIn(0, maxVol))
                        },
                        testTag = "link_deck_compact_volume_pill",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun ControlGridDeckTile(
    tileConfig: DockTileCustomConfig,
    activeInputModeId: String,
    controlDeckTransportScope: ControlDeckTransportScope,
    isConnected: Boolean,
    linkTransportState: LinkTransportState,
    linkDeviceState: DeviceLinkState,
    adbState: AdbConnectionState,
    adbTelemetry: DeviceTelemetry,
    localTelemetry: PeerDeviceTelemetry?,
    streamTelemetry: StreamTelemetry,
    onSelectInputMode: (String) -> Unit = {},
    onOpenControl: (String) -> Unit,
    onLongClick: () -> Unit,
    onMediaAction: (String) -> Unit = {},
    onToggleMute: () -> Unit = {},
    onSetVolume: (Int) -> Unit = {},
    onSetBrightness: (Int) -> Unit = {},
    onToggleAutoBrightness: () -> Unit = {},
    onToggleQuickSettingById: (String) -> Unit = {},
    onExecuteDeviceAction: (String) -> Unit = {},
    castReceiverState: CastReceiverState = CastReceiverState(),
    onCastAction: (String) -> Unit = {},
    isTv: Boolean = false,
    modifier: Modifier = Modifier
) {
    val orientation = tileConfig.orientation
    val widgetStyle = tileConfig.widgetStyle
    val accent = MaterialTheme.colorScheme.secondary
    val visibleOptions = remember(controlDeckTransportScope) {
        ControlLaunchOption.optionsForScope(controlDeckTransportScope)
    }
    val activeOption = remember(activeInputModeId, visibleOptions) {
        val parsed = ControlLaunchOption.fromId(activeInputModeId)
        if (parsed in visibleOptions) parsed else visibleOptions.first()
    }
    val activeIndex = remember(activeOption, visibleOptions) {
        visibleOptions.indexOf(activeOption).coerceAtLeast(0)
    }

    TouchGridDeckSurface(
        isLive = isConnected,
        orientation = orientation,
        accent = accent,
        onLongClick = onLongClick,
        modifier = modifier
    ) {
        TouchGridDeckPrimaryArea(
            title = stringResource(R.string.deck_control_title),
            icon = Icons.Filled.TouchApp,
            accent = accent,
            isLive = isConnected,
            statusLabel = stringResource(activeOption.labelRes),
            orientation = orientation,
            onClick = { onOpenControl(activeOption.id) },
            onLongClick = onLongClick,
            tileTestTag = "control_deck_banner",
            isTv = isTv
        )

        if (widgetStyle != DockTileWidgetStyle.AUTO && widgetStyle != DockTileWidgetStyle.ACTIONS_PAD) {
            CustomWidgetOverlayForTile(
                style = widgetStyle,
                orientation = orientation,
                tileConfig = tileConfig,
                linkDeviceState = linkDeviceState,
                adbTelemetry = adbTelemetry,
                localTelemetry = localTelemetry,
                streamTelemetry = streamTelemetry,
                adbState = adbState,
                linkTransportState = linkTransportState,
                accent = accent,
                onMediaAction = onMediaAction,
                onToggleMute = onToggleMute,
                onSetVolume = onSetVolume,
                onSetBrightness = onSetBrightness,
                onToggleAutoBrightness = onToggleAutoBrightness,
                onToggleQuickSettingById = onToggleQuickSettingById,
                onExecuteDeviceAction = onExecuteDeviceAction,
                castReceiverState = castReceiverState,
                onCastAction = onCastAction,
                testTagPrefix = "control_deck"
            )
            SwipeableGridStepPill(
                label = stringResource(activeOption.labelRes),
                icon = activeOption.icon,
                accent = accent,
                active = true,
                currentIndex = activeIndex,
                totalSteps = visibleOptions.size,
                onTap = { onOpenControl(activeOption.id) },
                onStepDelta = { dir ->
                    val nextIdx = (activeIndex + dir + visibleOptions.size) % visibleOptions.size
                    onSelectInputMode(visibleOptions[nextIdx].id)
                },
                testTag = "control_deck_swipe_mode_pill",
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            SwipeableGridStepPill(
                label = stringResource(activeOption.labelRes),
                icon = activeOption.icon,
                accent = accent,
                active = true,
                currentIndex = activeIndex,
                totalSteps = visibleOptions.size,
                onTap = { onOpenControl(activeOption.id) },
                onStepDelta = { dir ->
                    val nextIdx = (activeIndex + dir + visibleOptions.size) % visibleOptions.size
                    onSelectInputMode(visibleOptions[nextIdx].id)
                },
                testTag = "control_deck_swipe_mode_pill",
                modifier = Modifier.fillMaxWidth()
            )

            when (orientation) {
                DockTileOrientation.HORIZONTAL -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        visibleOptions.forEach { opt ->
                            TouchGridActionPill(
                                label = stringResource(opt.labelRes),
                                selected = opt == activeOption,
                                accent = accent,
                                icon = opt.icon,
                                onClick = { onOpenControl(opt.id) },
                                testTag = "control_deck_quick_${opt.id}"
                            )
                        }
                    }
                }
                DockTileOrientation.VERTICAL -> {
                    visibleOptions.take(4).chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pair.forEach { opt ->
                                TouchGridActionPill(
                                    label = stringResource(opt.labelRes),
                                    selected = opt == activeOption,
                                    accent = accent,
                                    icon = opt.icon,
                                    onClick = { onOpenControl(opt.id) },
                                    testTag = "control_deck_quick_${opt.id}",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                DockTileOrientation.COMPACT -> Unit
            }
        }
    }
}

@Composable
fun StreamGridDeckTile(
    tileConfig: DockTileCustomConfig,
    uiState: DockUiState,
    streamTelemetry: StreamTelemetry,
    linkTransportState: LinkTransportState,
    linkDeviceState: DeviceLinkState,
    adbState: AdbConnectionState,
    localTelemetry: PeerDeviceTelemetry?,
    visibleModes: List<RemoteMode>,
    pinnedCustomModes: List<CustomDockMode>,
    streamDeckModeScope: StreamDeckModeScope,
    onSelectMode: (RemoteMode) -> Unit,
    onSelectCustomMode: (CustomDockMode) -> Unit,
    onLaunchStream: () -> Unit,
    onLongClick: () -> Unit,
    onMediaAction: (String) -> Unit = {},
    onToggleMute: () -> Unit = {},
    onSetVolume: (Int) -> Unit = {},
    onSetBrightness: (Int) -> Unit = {},
    onToggleAutoBrightness: () -> Unit = {},
    onToggleQuickSettingById: (String) -> Unit = {},
    onExecuteDeviceAction: (String) -> Unit = {},
    castReceiverState: CastReceiverState = CastReceiverState(),
    onCastAction: (String) -> Unit = {},
    isTv: Boolean = false,
    modifier: Modifier = Modifier
) {
    val orientation = tileConfig.orientation
    val widgetStyle = tileConfig.widgetStyle
    val accent = MaterialTheme.colorScheme.primary
    val isLive = streamTelemetry.isStreaming
    val displayedMode = remember(uiState.streamConfig.mode, streamDeckModeScope) {
        val mode = uiState.streamConfig.mode
        when (streamDeckModeScope) {
            StreamDeckModeScope.ALL -> mode
            StreamDeckModeScope.ADB_MODES -> if (!mode.isPcRemote) mode else RemoteMode.VIRTUAL_DISPLAY
            StreamDeckModeScope.REMOTE_DESKTOP -> if (mode.isPcRemote) mode else RemoteMode.MOONLIGHT
        }
    }
    val activeCustom = remember(uiState.activeCustomModeId, pinnedCustomModes) {
        uiState.activeCustomModeId?.let { id -> pinnedCustomModes.firstOrNull { it.id == id } }
    }
    val modeIdx = remember(displayedMode, visibleModes) {
        visibleModes.indexOf(displayedMode).coerceAtLeast(0)
    }
    val statusLabel = when {
        isLive -> "LIVE ${streamTelemetry.fps.toInt()} FPS"
        streamDeckModeScope == StreamDeckModeScope.ADB_MODES -> "ADB"
        streamDeckModeScope == StreamDeckModeScope.REMOTE_DESKTOP -> "PC"
        else -> displayedMode.shortLabel
    }
    val resSummary = if (isLive) {
        val w = streamTelemetry.videoWidth.takeIf { it > 0 } ?: uiState.streamConfig.width
        val h = streamTelemetry.videoHeight.takeIf { it > 0 } ?: uiState.streamConfig.height
        buildString {
            append("${w}×${h}")
            if (streamTelemetry.fps > 0f) append(" · ${streamTelemetry.fps.toInt()}fps")
            if (streamTelemetry.decodeLatencyMs > 0f) append(" · ${streamTelemetry.decodeLatencyMs.toInt()}ms")
        }
    } else {
        "${uiState.streamConfig.width}×${uiState.streamConfig.height} · ${uiState.streamConfig.maxFps}fps"
    }

    TouchGridDeckSurface(
        isLive = isLive,
        orientation = orientation,
        accent = accent,
        onLongClick = onLongClick,
        modifier = modifier
    ) {
        TouchGridDeckPrimaryArea(
            title = stringResource(R.string.deck_stream_title),
            icon = Icons.Filled.Cast,
            accent = accent,
            isLive = isLive,
            statusLabel = statusLabel,
            orientation = orientation,
            onClick = onLaunchStream,
            onLongClick = onLongClick,
            tileTestTag = "hero_open_stream_button",
            isTv = isTv
        ) {
            Text(
                text = resSummary,
                style = MonoTextStyle,
                color = if (isLive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        SwipeableGridStepPill(
            label = activeCustom?.name ?: displayedMode.shortLabel,
            icon = if (activeCustom != null) resolveCustomModeIcon(activeCustom.iconKey) else iconForRemoteMode(displayedMode),
            accent = accent,
            active = true,
            currentIndex = modeIdx,
            totalSteps = visibleModes.size.coerceAtLeast(1),
            onTap = onLaunchStream,
            onStepDelta = { dir ->
                if (visibleModes.isNotEmpty()) {
                    val nextIdx = (modeIdx + dir + visibleModes.size) % visibleModes.size
                    onSelectMode(visibleModes[nextIdx])
                }
            },
            testTag = "stream_deck_swipe_mode_pill",
            modifier = Modifier.fillMaxWidth()
        )

        if (widgetStyle != DockTileWidgetStyle.AUTO && widgetStyle != DockTileWidgetStyle.ACTIONS_PAD) {
            CustomWidgetOverlayForTile(
                style = widgetStyle,
                orientation = orientation,
                tileConfig = tileConfig,
                linkDeviceState = linkDeviceState,
                adbTelemetry = uiState.deviceTelemetry,
                localTelemetry = localTelemetry,
                streamTelemetry = streamTelemetry,
                adbState = adbState,
                linkTransportState = linkTransportState,
                accent = accent,
                onMediaAction = onMediaAction,
                onToggleMute = onToggleMute,
                onSetVolume = onSetVolume,
                onSetBrightness = onSetBrightness,
                onToggleAutoBrightness = onToggleAutoBrightness,
                onToggleQuickSettingById = onToggleQuickSettingById,
                onExecuteDeviceAction = onExecuteDeviceAction,
                castReceiverState = castReceiverState,
                onCastAction = onCastAction,
                testTagPrefix = "stream_deck"
            )
        } else {
            when (orientation) {
                DockTileOrientation.HORIZONTAL -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pinnedCustomModes.forEach { custom ->
                            TouchGridActionPill(
                                label = custom.name,
                                selected = uiState.activeCustomModeId == custom.id,
                                accent = accent,
                                onClick = { onSelectCustomMode(custom) },
                                testTag = "stream_deck_custom_${custom.id}"
                            )
                        }
                        visibleModes.take(5).forEach { mode ->
                            TouchGridActionPill(
                                label = mode.shortLabel,
                                selected = uiState.activeCustomModeId == null && displayedMode == mode,
                                accent = accent,
                                onClick = { onSelectMode(mode) },
                                testTag = "stream_deck_mode_${mode.id}"
                            )
                        }
                    }
                }
                DockTileOrientation.VERTICAL -> {
                    visibleModes.take(4).chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pair.forEach { mode ->
                                TouchGridActionPill(
                                    label = mode.shortLabel,
                                    selected = uiState.activeCustomModeId == null && displayedMode == mode,
                                    accent = accent,
                                    icon = iconForRemoteMode(mode),
                                    onClick = { onSelectMode(mode) },
                                    testTag = "stream_deck_mode_${mode.id}",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                DockTileOrientation.COMPACT -> Unit
            }
        }
    }
}

@Composable
fun TerminalGridDeckTile(
    tileConfig: DockTileCustomConfig,
    adbState: AdbConnectionState,
    lastTerminalLine: String?,
    termuxInstalled: Boolean,
    termuxApps: List<EcosystemLauncher.InstalledAppOption>,
    linkTransportState: LinkTransportState,
    linkDeviceState: DeviceLinkState,
    adbTelemetry: DeviceTelemetry,
    localTelemetry: PeerDeviceTelemetry?,
    streamTelemetry: StreamTelemetry,
    selectedTerminalModeId: String = "embedded",
    termuxDeckModeScope: TermuxDeckModeScope = TermuxDeckModeScope.ALL,
    onSelectTerminalMode: (String) -> Unit = {},
    onLaunchEmbeddedTerminal: () -> Unit,
    onRunQuickCommand: (String) -> Unit,
    onOpenTermuxPackage: (String?) -> Unit,
    onLongClick: () -> Unit,
    onMediaAction: (String) -> Unit = {},
    onToggleMute: () -> Unit = {},
    onSetVolume: (Int) -> Unit = {},
    onSetBrightness: (Int) -> Unit = {},
    onToggleAutoBrightness: () -> Unit = {},
    onToggleQuickSettingById: (String) -> Unit = {},
    onExecuteDeviceAction: (String) -> Unit = {},
    castReceiverState: CastReceiverState = CastReceiverState(),
    onCastAction: (String) -> Unit = {},
    isTv: Boolean = false,
    modifier: Modifier = Modifier
) {
    val orientation = tileConfig.orientation
    val widgetStyle = tileConfig.widgetStyle
    val accent = MaterialTheme.colorScheme.tertiary
    val isAdbLive = adbState == AdbConnectionState.CONNECTED
    val launchOptions = remember(isAdbLive, termuxInstalled, termuxApps, termuxDeckModeScope) {
        buildTerminalLaunchOptions(
            isAdbLive = isAdbLive,
            termuxInstalled = termuxInstalled,
            termuxApps = termuxApps,
            termuxDeckModeScope = termuxDeckModeScope
        )
    }
    val activeOption = remember(launchOptions, selectedTerminalModeId) {
        launchOptions.firstOrNull { it.id == selectedTerminalModeId } ?: launchOptions.first()
    }
    val activeIndex = remember(activeOption, launchOptions) {
        launchOptions.indexOf(activeOption).coerceAtLeast(0)
    }

    TouchGridDeckSurface(
        isLive = isAdbLive,
        orientation = orientation,
        accent = accent,
        onLongClick = onLongClick,
        modifier = modifier
    ) {
        TouchGridDeckPrimaryArea(
            title = stringResource(R.string.deck_terminal_title),
            icon = Icons.Filled.Terminal,
            accent = accent,
            isLive = isAdbLive,
            statusLabel = stringResource(if (isAdbLive) R.string.deck_badge_adb_live else R.string.deck_badge_cli_ready),
            orientation = orientation,
            onClick = {
                if (activeOption.isEmbedded) onLaunchEmbeddedTerminal()
                else onOpenTermuxPackage(activeOption.packageName)
            },
            onLongClick = onLongClick,
            tileTestTag = "terminal_deck_banner",
            isTv = isTv
        ) {
            Text(
                text = lastTerminalLine?.trim()?.takeIf { it.isNotBlank() } ?: "status · devices · shell",
                style = MonoTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        SwipeableGridStepPill(
            label = activeOption.label,
            icon = Icons.Filled.Terminal,
            accent = accent,
            active = true,
            currentIndex = activeIndex,
            totalSteps = launchOptions.size,
            onTap = {
                if (activeOption.isEmbedded) onLaunchEmbeddedTerminal()
                else onOpenTermuxPackage(activeOption.packageName)
            },
            onStepDelta = { dir ->
                if (launchOptions.size > 1) {
                    val nextIdx = (activeIndex + dir + launchOptions.size) % launchOptions.size
                    onSelectTerminalMode(launchOptions[nextIdx].id)
                }
            },
            testTag = "terminal_deck_swipe_mode_pill",
            modifier = Modifier.fillMaxWidth()
        )

        if (widgetStyle != DockTileWidgetStyle.AUTO && widgetStyle != DockTileWidgetStyle.ACTIONS_PAD) {
            CustomWidgetOverlayForTile(
                style = widgetStyle,
                orientation = orientation,
                tileConfig = tileConfig,
                linkDeviceState = linkDeviceState,
                adbTelemetry = adbTelemetry,
                localTelemetry = localTelemetry,
                streamTelemetry = streamTelemetry,
                adbState = adbState,
                linkTransportState = linkTransportState,
                accent = accent,
                onMediaAction = onMediaAction,
                onToggleMute = onToggleMute,
                onSetVolume = onSetVolume,
                onSetBrightness = onSetBrightness,
                onToggleAutoBrightness = onToggleAutoBrightness,
                onToggleQuickSettingById = onToggleQuickSettingById,
                onExecuteDeviceAction = onExecuteDeviceAction,
                castReceiverState = castReceiverState,
                onCastAction = onCastAction,
                testTagPrefix = "terminal_deck"
            )
        } else {
            when (orientation) {
                DockTileOrientation.HORIZONTAL -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TouchGridActionPill(
                            label = "status",
                            selected = false,
                            accent = accent,
                            onClick = { onRunQuickCommand("status") },
                            testTag = "terminal_deck_quick_status"
                        )
                        TouchGridActionPill(
                            label = "devices",
                            selected = false,
                            accent = accent,
                            onClick = { onRunQuickCommand("devices") },
                            testTag = "terminal_deck_quick_devices"
                        )
                        if (termuxInstalled || termuxApps.isNotEmpty()) {
                            val primaryPkg = termuxApps.firstOrNull()?.packageName ?: EcosystemLauncher.PKG_TERMUX
                            val label = termuxApps.firstOrNull()?.appName ?: "Termux"
                            TouchGridActionPill(
                                label = label,
                                selected = false,
                                accent = accent,
                                onClick = { onOpenTermuxPackage(primaryPkg) },
                                testTag = "terminal_deck_quick_termux"
                            )
                        }
                    }
                }
                DockTileOrientation.VERTICAL -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TouchGridActionPill(
                            label = "status",
                            selected = false,
                            accent = accent,
                            onClick = { onRunQuickCommand("status") },
                            testTag = "terminal_deck_quick_status",
                            modifier = Modifier.weight(1f)
                        )
                        TouchGridActionPill(
                            label = "devices",
                            selected = false,
                            accent = accent,
                            onClick = { onRunQuickCommand("devices") },
                            testTag = "terminal_deck_quick_devices",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                DockTileOrientation.COMPACT -> Unit
            }
        }
    }
}

@Composable
fun AppsGridDeckTile(
    tileConfig: DockTileCustomConfig,
    pinnedApps: List<PinnedRemoteApp>,
    connectedEndpoint: String?,
    linkTransportState: LinkTransportState,
    linkDeviceState: DeviceLinkState,
    adbState: AdbConnectionState,
    adbTelemetry: DeviceTelemetry,
    localTelemetry: PeerDeviceTelemetry?,
    streamTelemetry: StreamTelemetry,
    onLaunchApp: (PinnedRemoteApp) -> Unit,
    onExpandApps: () -> Unit,
    onLongClick: () -> Unit,
    onMediaAction: (String) -> Unit = {},
    onToggleMute: () -> Unit = {},
    onSetVolume: (Int) -> Unit = {},
    onSetBrightness: (Int) -> Unit = {},
    onToggleAutoBrightness: () -> Unit = {},
    onToggleQuickSettingById: (String) -> Unit = {},
    onExecuteDeviceAction: (String) -> Unit = {},
    castReceiverState: CastReceiverState = CastReceiverState(),
    onCastAction: (String) -> Unit = {},
    isTv: Boolean = false,
    modifier: Modifier = Modifier
) {
    val orientation = tileConfig.orientation
    val widgetStyle = tileConfig.widgetStyle
    val accent = MaterialTheme.colorScheme.secondary
    val quickApps = remember(pinnedApps) { pinnedApps.take(4) }
    val hasOnlineApp = remember(quickApps, connectedEndpoint) {
        quickApps.any { connectedEndpoint == "${it.deviceHost}:${it.adbPort}" }
    }

    TouchGridDeckSurface(
        isLive = hasOnlineApp,
        orientation = orientation,
        accent = accent,
        onLongClick = onLongClick,
        modifier = modifier
    ) {
        TouchGridDeckPrimaryArea(
            title = stringResource(R.string.deck_apps_title),
            icon = Icons.Filled.Apps,
            accent = accent,
            isLive = hasOnlineApp,
            statusLabel = when {
                pinnedApps.isEmpty() -> stringResource(R.string.deck_badge_empty)
                hasOnlineApp -> stringResource(R.string.deck_badge_online)
                else -> stringResource(R.string.deck_badge_pinned_count, pinnedApps.size)
            },
            orientation = orientation,
            onClick = onExpandApps,
            onLongClick = onLongClick,
            tileTestTag = "apps_deck_banner",
            isTv = isTv
        ) {
            Text(
                text = if (quickApps.isEmpty()) stringResource(R.string.deck_apps_open_menu) else quickApps.joinToString(" · ") { it.label },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (widgetStyle != DockTileWidgetStyle.AUTO && widgetStyle != DockTileWidgetStyle.ACTIONS_PAD) {
            CustomWidgetOverlayForTile(
                style = widgetStyle,
                orientation = orientation,
                tileConfig = tileConfig,
                linkDeviceState = linkDeviceState,
                adbTelemetry = adbTelemetry,
                localTelemetry = localTelemetry,
                streamTelemetry = streamTelemetry,
                adbState = adbState,
                linkTransportState = linkTransportState,
                accent = accent,
                onMediaAction = onMediaAction,
                onToggleMute = onToggleMute,
                onSetVolume = onSetVolume,
                onSetBrightness = onSetBrightness,
                onToggleAutoBrightness = onToggleAutoBrightness,
                onToggleQuickSettingById = onToggleQuickSettingById,
                onExecuteDeviceAction = onExecuteDeviceAction,
                castReceiverState = castReceiverState,
                onCastAction = onCastAction,
                testTagPrefix = "apps_deck"
            )
        } else if (quickApps.isNotEmpty()) {
            when (orientation) {
                DockTileOrientation.HORIZONTAL -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickApps.forEachIndexed { idx, app ->
                            TouchGridActionPill(
                                label = app.label,
                                selected = connectedEndpoint == "${app.deviceHost}:${app.adbPort}",
                                accent = accent,
                                onClick = { onLaunchApp(app) },
                                testTag = "apps_grid_slot_$idx"
                            )
                        }
                    }
                }
                DockTileOrientation.VERTICAL -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickApps.forEachIndexed { idx, app ->
                            TouchGridActionPill(
                                label = app.label,
                                selected = connectedEndpoint == "${app.deviceHost}:${app.adbPort}",
                                accent = accent,
                                onClick = { onLaunchApp(app) },
                                testTag = "apps_grid_slot_$idx",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                DockTileOrientation.COMPACT -> Unit
            }
        }
    }
}

