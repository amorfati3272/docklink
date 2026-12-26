package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.cast.CastReceiverState
import com.example.core.link.DeviceLinkState
import com.example.core.link.PeerDeviceTelemetry
import com.example.core.link.transports.LinkTransportState
import com.example.core.model.AdbConnectionState
import com.example.core.model.DeviceTelemetry
import com.example.core.model.StreamTelemetry
import com.example.data.DockTileCustomConfig
import com.example.data.DockTileOrientation
import com.example.data.DockTileWidgetStyle
import com.example.data.FreeformDeckFeature
import com.example.data.FreeformDockDeck

@Composable
fun FreeformGridDeckTile(
    deck: FreeformDockDeck,
    linkTransportState: LinkTransportState,
    linkDeviceState: DeviceLinkState,
    adbState: AdbConnectionState,
    adbTelemetry: DeviceTelemetry,
    localTelemetry: PeerDeviceTelemetry?,
    streamTelemetry: StreamTelemetry,
    onExecuteAction: () -> Unit,
    onCycleOption: () -> Unit,
    onLongClick: () -> Unit,
    onMediaAction: (String) -> Unit,
    onToggleMute: () -> Unit,
    onSetVolume: (Int) -> Unit,
    onSetBrightness: (Int) -> Unit,
    onToggleAutoBrightness: () -> Unit,
    onToggleQuickSettingById: (String) -> Unit,
    onSelectQuickOptionKey: (String) -> Unit,
    onExecuteDeviceAction: (String) -> Unit = {},
    castReceiverState: CastReceiverState = CastReceiverState(),
    onCastAction: (String) -> Unit = {},
    isTv: Boolean = false,
    modifier: Modifier = Modifier
) {
    val orientation = deck.orientation
    val accent = freeformAccentColor(deck.accentKey)
    val (statusLabel, isLive) = freeformLiveStatusLabel(
        deck = deck,
        linkDeviceState = linkDeviceState,
        adbTelemetry = adbTelemetry,
        localTelemetry = localTelemetry,
        streamTelemetry = streamTelemetry,
        adbState = adbState,
        castReceiverState = castReceiverState
    )
    val featureIcon = remember(deck.feature) { iconForFreeformFeature(deck.feature) }
    val tileConfig = remember(deck) {
        DockTileCustomConfig(
            orientation = deck.orientation,
            widgetStyle = deck.widgetStyle,
            quickToggleIds = deck.quickToggleIds
        )
    }
    val resolvedStyle = if (deck.widgetStyle != DockTileWidgetStyle.AUTO) {
        deck.widgetStyle
    } else {
        when (deck.feature) {
            FreeformDeckFeature.MEDIA_DECK -> DockTileWidgetStyle.MEDIA_CONTROLS
            FreeformDeckFeature.QUICK_TOGGLE -> DockTileWidgetStyle.QUICK_TOGGLES
            FreeformDeckFeature.HARDWARE_MONITOR -> DockTileWidgetStyle.HARDWARE_MONITOR
            FreeformDeckFeature.CAST_CONTROL -> DockTileWidgetStyle.CAST_CONTROLS
            FreeformDeckFeature.CONTROL_SHORTCUT,
            FreeformDeckFeature.STREAM_SHORTCUT,
            FreeformDeckFeature.TERMINAL_ACTION,
            FreeformDeckFeature.LINK_JUMP -> DockTileWidgetStyle.ACTIONS_PAD
        }
    }

    TouchGridDeckSurface(
        isLive = isLive,
        orientation = orientation,
        accent = accent,
        onLongClick = onLongClick,
        modifier = modifier
    ) {
        TouchGridDeckPrimaryArea(
            title = deck.title,
            icon = featureIcon,
            accent = accent,
            isLive = isLive,
            statusLabel = statusLabel,
            orientation = orientation,
            onClick = onExecuteAction,
            onLongClick = onLongClick,
            tileTestTag = "freeform_grid_tile_${deck.id}",
            isTv = isTv
        ) {
            if (deck.subtitle.isNotBlank()) {
                Text(
                    text = deck.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (resolvedStyle != DockTileWidgetStyle.ACTIONS_PAD) {
            CustomWidgetOverlayForTile(
                style = resolvedStyle,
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
                testTagPrefix = "freeform_${deck.id}"
            )
            if (orientation == DockTileOrientation.HORIZONTAL && deck.feature == FreeformDeckFeature.HARDWARE_MONITOR) {
                TouchGridActionPill(
                    label = freeformActionButtonLabel(deck),
                    selected = true,
                    accent = accent,
                    icon = featureIcon,
                    onClick = onExecuteAction,
                    testTag = "freeform_grid_action_${deck.id}",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            val opts = remember(deck.feature) { deck.resolvedOptions() }
            val activeOpt = remember(deck.actionKey, opts) {
                opts.firstOrNull { it.key == deck.actionKey } ?: opts.first()
            }
            val activeIdx = remember(activeOpt, opts) { opts.indexOf(activeOpt).coerceAtLeast(0) }

            SwipeableGridStepPill(
                label = freeformActionButtonLabel(deck),
                icon = featureIcon,
                accent = accent,
                active = isLive,
                currentIndex = activeIdx,
                totalSteps = opts.size.coerceAtLeast(1),
                onTap = onExecuteAction,
                onStepDelta = { _ -> onCycleOption() },
                testTag = "freeform_grid_action_${deck.id}",
                modifier = Modifier.fillMaxWidth()
            )

            if (orientation != DockTileOrientation.COMPACT) {
                val quickOpts = opts.take(if (orientation == DockTileOrientation.HORIZONTAL) 4 else 2)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickOpts.forEach { opt ->
                        TouchGridActionPill(
                            label = opt.label,
                            selected = opt.key == activeOpt.key,
                            accent = accent,
                            onClick = { onSelectQuickOptionKey(opt.key) },
                            testTag = "freeform_grid_opt_${deck.id}_${opt.key}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
