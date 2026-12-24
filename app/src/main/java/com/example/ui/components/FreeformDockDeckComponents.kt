package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.core.link.DeviceLinkState
import com.example.core.link.PeerDeviceTelemetry
import com.example.core.link.transports.LinkTransportState
import com.example.core.model.AdbConnectionState
import com.example.core.model.DeviceTelemetry
import com.example.core.model.StreamTelemetry
import com.example.data.DeckHeroBannerStyle
import com.example.data.DockTileCustomConfig
import com.example.data.DockTileOrientation
import com.example.data.DockTileWidgetStyle
import com.example.data.FreeformDeckFeature
import com.example.data.FreeformDockDeck
import com.example.data.LinkQuickToggleOption
import com.example.ui.icons.filled.AutoAwesome
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.Memory
import com.example.ui.icons.filled.MusicNote
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.Terminal
import com.example.ui.icons.filled.ToggleOn
import com.example.ui.icons.filled.TouchApp
import com.example.ui.theme.ObsidianBg

@Composable
internal fun freeformAccentColor(accentKey: String): Color = when (accentKey.lowercase()) {
    "secondary" -> MaterialTheme.colorScheme.secondary
    "tertiary" -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.primary
}

@Composable
internal fun freeformOnAccentColor(accentKey: String): Color = when (accentKey.lowercase()) {
    "secondary" -> MaterialTheme.colorScheme.onSecondary
    "tertiary" -> MaterialTheme.colorScheme.onTertiary
    else -> MaterialTheme.colorScheme.onPrimary
}

internal fun iconForFreeformFeature(feature: FreeformDeckFeature): ImageVector = when (feature) {
    FreeformDeckFeature.MEDIA_DECK -> Icons.Filled.MusicNote
    FreeformDeckFeature.QUICK_TOGGLE -> Icons.Filled.ToggleOn
    FreeformDeckFeature.HARDWARE_MONITOR -> Icons.Filled.Memory
    FreeformDeckFeature.CONTROL_SHORTCUT -> Icons.Filled.TouchApp
    FreeformDeckFeature.STREAM_SHORTCUT -> Icons.Filled.Cast
    FreeformDeckFeature.TERMINAL_ACTION -> Icons.Filled.Terminal
    FreeformDeckFeature.LINK_JUMP -> Icons.Filled.Link
}

private fun freeformLiveStatusLabel(
    deck: FreeformDockDeck,
    linkDeviceState: DeviceLinkState,
    adbTelemetry: DeviceTelemetry,
    localTelemetry: PeerDeviceTelemetry?,
    streamTelemetry: StreamTelemetry,
    adbState: AdbConnectionState
): Pair<String, Boolean> = when (deck.feature) {
    FreeformDeckFeature.MEDIA_DECK -> {
        val media = linkDeviceState.soundMedia.activeMedia
        val label = when {
            media.isPlaying -> "PLAYING"
            media.title.isNotBlank() -> "PAUSED"
            else -> "MEDIA"
        }
        label to media.isPlaying
    }
    FreeformDeckFeature.QUICK_TOGGLE -> {
        val opt = LinkQuickToggleOption.fromId(deck.actionKey)
        val active = opt != null && isLinkQuickToggleActive(opt, linkDeviceState)
        (if (active) "ON" else "OFF") to active
    }
    FreeformDeckFeature.HARDWARE_MONITOR -> {
        val bat = linkDeviceState.powerSystem.batteryPercent.takeIf { it in 0..100 }
            ?: adbTelemetry.batteryLevel.takeIf { it in 0..100 }
            ?: localTelemetry?.batteryPercent?.takeIf { it in 0..100 }
        (bat?.let { "BAT $it%" } ?: "STATS") to (bat != null)
    }
    FreeformDeckFeature.CONTROL_SHORTCUT -> "READY" to (adbState == AdbConnectionState.CONNECTED)
    FreeformDeckFeature.STREAM_SHORTCUT -> {
        if (streamTelemetry.isStreaming) "LIVE ${streamTelemetry.fps.toInt()} FPS" to true
        else "STREAM" to false
    }
    FreeformDeckFeature.TERMINAL_ACTION -> {
        (if (adbState == AdbConnectionState.CONNECTED) "ADB LIVE" else "CLI") to (adbState == AdbConnectionState.CONNECTED)
    }
    FreeformDeckFeature.LINK_JUMP -> {
        val ringing = deck.actionKey == "ring" && linkDeviceState.soundMedia.isFindingDevice
        (if (ringing) "RINGING" else "LINK") to ringing
    }
}

private fun freeformActionButtonLabel(deck: FreeformDockDeck): String {
    val activeOpt = deck.activeOption()
    return when (deck.feature) {
        FreeformDeckFeature.MEDIA_DECK -> when (activeOpt.key) {
            "previous" -> "Prev"
            "next" -> "Next"
            "mute" -> "Mute"
            else -> "Play/Pause"
        }
        FreeformDeckFeature.QUICK_TOGGLE -> {
            val shortName = LinkQuickToggleOption.fromId(activeOpt.key)?.shortLabel ?: activeOpt.label
            "Toggle $shortName"
        }
        FreeformDeckFeature.HARDWARE_MONITOR -> if (activeOpt.key == "open_link") "Open Stats" else "Refresh"
        FreeformDeckFeature.CONTROL_SHORTCUT -> "Open ${activeOpt.label}"
        FreeformDeckFeature.STREAM_SHORTCUT -> "Start ${activeOpt.label}"
        FreeformDeckFeature.TERMINAL_ACTION -> if (activeOpt.key == "open_console") "Console" else "Run ${activeOpt.label}"
        FreeformDeckFeature.LINK_JUMP -> activeOpt.label
    }
}

@Composable
fun FreeformDeckBanner(
    deck: FreeformDockDeck,
    linkDeviceState: DeviceLinkState,
    adbTelemetry: DeviceTelemetry,
    localTelemetry: PeerDeviceTelemetry?,
    streamTelemetry: StreamTelemetry,
    adbState: AdbConnectionState,
    heroBannerStyle: DeckHeroBannerStyle,
    customHeroBannerPath: String,
    onExecuteAction: () -> Unit,
    onCycleOption: () -> Unit,
    onEditDeck: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accent = freeformAccentColor(deck.accentKey)
    val onAccent = freeformOnAccentColor(deck.accentKey)
    val lightTextSurface = deckBannerUsesLightSurface(heroBannerStyle)
    val bannerFg = if (lightTextSurface) MaterialTheme.colorScheme.onSurface else Color.White
    val bannerPillBg = if (lightTextSurface) MaterialTheme.colorScheme.surface.copy(alpha = 0.72f) else ObsidianBg.copy(alpha = 0.58f)
    val (statusLabel, isLive) = freeformLiveStatusLabel(
        deck = deck,
        linkDeviceState = linkDeviceState,
        adbTelemetry = adbTelemetry,
        localTelemetry = localTelemetry,
        streamTelemetry = streamTelemetry,
        adbState = adbState
    )
    val options = remember(deck.feature) { deck.resolvedOptions() }
    val activeOption = remember(deck.actionKey, options) {
        options.firstOrNull { it.key == deck.actionKey } ?: options.first()
    }
    val showTapToChange = deck.tapToChangeEnabled && options.size > 1
    val featureIcon = remember(deck.feature) { iconForFreeformFeature(deck.feature) }
    val liveSummary = deck.subtitle.ifBlank {
        when (deck.feature) {
            FreeformDeckFeature.MEDIA_DECK ->
                linkDeviceState.soundMedia.activeMedia.title.ifBlank { deck.feature.description }
            FreeformDeckFeature.HARDWARE_MONITOR ->
                localTelemetry?.compactSummary() ?: deck.feature.description
            else -> deck.feature.description
        }
    }

    ClassicDeckBannerCard(
        drawableRes = R.drawable.img_deck_link_bg,
        backdropDescription = stringResource(R.string.cd_hero_backdrop),
        accentColor = accent,
        lightTextSurface = lightTextSurface,
        heroBannerStyle = heroBannerStyle,
        customHeroBannerPath = customHeroBannerPath,
        onClick = onEditDeck,
        onLongClick = onLongClick,
        modifier = modifier.testTag("freeform_deck_banner_${deck.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = deck.title.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = liveSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = bannerFg,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TelemetryPill(
                    label = statusLabel,
                    dotColor = if (isLive) MaterialTheme.colorScheme.secondary else accent
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showTapToChange) {
                    ExcludeFromParentRipple(modifier = Modifier.weight(1f)) {
                        Surface(
                            onClick = onCycleOption,
                            shape = RoundedCornerShape(14.dp),
                            color = bannerPillBg,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("freeform_banner_cycle_${deck.id}")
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
                                        imageVector = featureIcon,
                                        contentDescription = null,
                                        tint = accent,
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
                                    contentDescription = "Tap to change ${deck.title} option",
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                ExcludeFromParentRipple(
                    modifier = if (showTapToChange) Modifier else Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onExecuteAction,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = onAccent
                        ),
                        modifier = Modifier
                            .then(if (showTapToChange) Modifier.width(142.dp) else Modifier.fillMaxWidth())
                            .heightIn(min = 48.dp)
                            .testTag("freeform_banner_action_${deck.id}")
                    ) {
                        Icon(
                            imageVector = if (deck.feature == FreeformDeckFeature.STREAM_SHORTCUT) {
                                Icons.Filled.PlayArrow
                            } else {
                                featureIcon
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = freeformActionButtonLabel(deck),
                            fontWeight = FontWeight.Bold,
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
        adbState = adbState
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
            tileTestTag = "freeform_grid_tile_${deck.id}"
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
