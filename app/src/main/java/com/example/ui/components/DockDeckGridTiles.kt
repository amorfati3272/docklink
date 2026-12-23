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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.integrations.EcosystemLauncher
import com.example.core.link.DeviceLinkState
import com.example.core.link.VolumeStreamType
import com.example.core.link.transports.LinkTransportState
import com.example.core.model.AdbConnectionState
import com.example.core.model.CustomDockMode
import com.example.core.model.RemoteMode
import com.example.core.model.StreamTelemetry
import com.example.data.ControlDeckTransportScope
import com.example.data.StreamDeckModeScope
import com.example.data.TermuxDeckModeScope
import com.example.ui.DockUiState
import com.example.ui.icons.filled.BatteryChargingFull
import com.example.ui.icons.filled.BatteryStd
import com.example.ui.icons.filled.BrightnessAuto
import com.example.ui.icons.filled.BrightnessHigh
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.MusicNote
import com.example.ui.icons.filled.Pause
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.Terminal
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.VolumeOff
import com.example.ui.icons.filled.VolumeUp
import com.example.ui.theme.MonoTextStyle
import kotlin.math.roundToInt

/**
 * Outer Touch Grid tile container: non-clickable on the outer Surface so inner buttons (`Tune`,
 * quick pills, and swipeable sliders) never suffer ripple bleed behind them. Long-pressing anywhere
 * on the tile still enters Touch Grid rearrangement mode.
 */
@Composable
private fun TouchGridDeckSurface(
    isLive: Boolean,
    isExpandedTile: Boolean,
    accent: Color,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val shape = RoundedCornerShape(if (isExpandedTile) 22.dp else 18.dp)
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
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        currentOnLongClick()
                    }
                )
            }
    ) {
        val hPad = if (isExpandedTile) 16.dp else 12.dp
        val vPad = if (isExpandedTile) 12.dp else 10.dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hPad, vertical = vPad),
            verticalArrangement = Arrangement.spacedBy(if (isExpandedTile) 8.dp else 6.dp),
            content = content
        )
    }
}

/**
 * Clickable top body for a Touch Grid tile: wraps both the header-left identity and any summary
 * line cleanly up to the `Tune` button (excluding `Tune`) and down right above the interactive
 * control/swipe rows below it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TouchGridDeckPrimaryArea(
    title: String,
    icon: ImageVector,
    accent: Color,
    isLive: Boolean,
    statusLabel: String,
    isExpandedTile: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOpenDeckOptions: () -> Unit,
    tileTestTag: String,
    optionsTestTag: String,
    summaryContent: (@Composable () -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongClick()
                        }
                    )
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag(tileTestTag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isExpandedTile) 34.dp else 28.dp)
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
                        modifier = Modifier.size(if (isExpandedTile) 18.dp else 16.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = if (isExpandedTile) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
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
            }

            if (isExpandedTile) {
                IconButton(
                    onClick = onOpenDeckOptions,
                    modifier = Modifier.testTag(optionsTestTag)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "$title options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (summaryContent != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongClick()
                        }
                    )
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                summaryContent()
            }
        }
    }
}

@Composable
private fun TouchGridActionPill(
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
fun LinkGridDeckTile(
    isExpandedTile: Boolean,
    linkTransportState: LinkTransportState,
    linkDeviceState: DeviceLinkState,
    adbState: AdbConnectionState,
    activeDeviceName: String,
    fallbackBatteryPercent: Int?,
    fallbackIsCharging: Boolean,
    onOpenLink: () -> Unit,
    onLongClick: () -> Unit,
    onOpenDeckOptions: () -> Unit,
    onMediaAction: (String) -> Unit,
    onToggleMute: () -> Unit,
    onSetVolume: (Int) -> Unit = {},
    onSetBrightness: (Int) -> Unit = {},
    onToggleAutoBrightness: () -> Unit = {},
    modifier: Modifier = Modifier
) {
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
        linkTransportState.isControllingLocalDevice -> "This Device"
        isLive -> activeDeviceName.ifBlank { linkTransportState.connectedPeer?.name ?: "Connected" }
        else -> linkTransportState.selectedTransport.shortLabel
    }

    TouchGridDeckSurface(
        isLive = isLive,
        isExpandedTile = isExpandedTile,
        accent = accent,
        onLongClick = onLongClick,
        modifier = modifier
    ) {
        val primaryLine = when {
            media.title.isNotBlank() -> media.title
            batteryPct != null -> "$batteryPct%${if (isCharging) " · Charging" else " battery"}"
            isLive -> "Quick toggles, Sound & Display"
            else -> "Tap to link device"
        }

        TouchGridDeckPrimaryArea(
            title = "Link",
            icon = Icons.Filled.Link,
            accent = accent,
            isLive = isLive,
            statusLabel = statusLabel,
            isExpandedTile = isExpandedTile,
            onClick = onOpenLink,
            onLongClick = onLongClick,
            onOpenDeckOptions = onOpenDeckOptions,
            tileTestTag = "link_deck_banner",
            optionsTestTag = "link_deck_options_btn"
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
                if (isExpandedTile && batteryPct != null && media.title.isNotBlank()) {
                    Text(
                        text = "$batteryPct%${if (isCharging) "+" else ""}",
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (isExpandedTile) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TouchGridActionPill(
                    label = if (media.isPlaying) "Pause" else "Play",
                    selected = media.isPlaying,
                    accent = accent,
                    icon = if (media.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    onClick = { onMediaAction("play_pause") },
                    testTag = "link_deck_play_pause_btn",
                    modifier = Modifier.weight(1f)
                )
                TouchGridActionPill(
                    label = "Next",
                    selected = false,
                    accent = accent,
                    icon = Icons.Filled.SkipNext,
                    onClick = { onMediaAction("next") },
                    testTag = "link_deck_next_btn"
                )
            }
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
                testTag = "link_deck_compact_volume_pill",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun ControlGridDeckTile(
    isExpandedTile: Boolean,
    activeInputModeId: String,
    controlDeckTransportScope: ControlDeckTransportScope,
    isConnected: Boolean,
    onSelectInputMode: (String) -> Unit = {},
    onOpenControl: (String) -> Unit,
    onLongClick: () -> Unit,
    onOpenDeckOptions: () -> Unit,
    modifier: Modifier = Modifier
) {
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
        isExpandedTile = isExpandedTile,
        accent = accent,
        onLongClick = onLongClick,
        modifier = modifier
    ) {
        TouchGridDeckPrimaryArea(
            title = "Control",
            icon = Icons.Filled.TouchApp,
            accent = accent,
            isLive = isConnected,
            statusLabel = activeOption.label,
            isExpandedTile = isExpandedTile,
            onClick = { onOpenControl(activeOption.id) },
            onLongClick = onLongClick,
            onOpenDeckOptions = onOpenDeckOptions,
            tileTestTag = "control_deck_banner",
            optionsTestTag = "control_deck_options_btn"
        )

        SwipeableGridStepPill(
            label = activeOption.label,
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

        if (isExpandedTile) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                visibleOptions.forEach { opt ->
                    TouchGridActionPill(
                        label = opt.label,
                        selected = opt == activeOption,
                        accent = accent,
                        icon = opt.icon,
                        onClick = { onOpenControl(opt.id) },
                        testTag = "control_deck_quick_${opt.id}"
                    )
                }
            }
        }
    }
}

@Composable
fun StreamGridDeckTile(
    isExpandedTile: Boolean,
    uiState: DockUiState,
    streamTelemetry: StreamTelemetry,
    visibleModes: List<RemoteMode>,
    pinnedCustomModes: List<CustomDockMode>,
    streamDeckModeScope: StreamDeckModeScope,
    onSelectMode: (RemoteMode) -> Unit,
    onSelectCustomMode: (CustomDockMode) -> Unit,
    onLaunchStream: () -> Unit,
    onLongClick: () -> Unit,
    onOpenDeckOptions: () -> Unit,
    modifier: Modifier = Modifier
) {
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
        isExpandedTile = isExpandedTile,
        accent = accent,
        onLongClick = onLongClick,
        modifier = modifier
    ) {
        TouchGridDeckPrimaryArea(
            title = "Stream",
            icon = Icons.Filled.Cast,
            accent = accent,
            isLive = isLive,
            statusLabel = statusLabel,
            isExpandedTile = isExpandedTile,
            onClick = onLaunchStream,
            onLongClick = onLongClick,
            onOpenDeckOptions = onOpenDeckOptions,
            tileTestTag = "hero_open_stream_button",
            optionsTestTag = "stream_deck_options_btn"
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

        if (isExpandedTile) {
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
    }
}

@Composable
fun TerminalGridDeckTile(
    isExpandedTile: Boolean,
    adbState: AdbConnectionState,
    lastTerminalLine: String?,
    termuxInstalled: Boolean,
    termuxApps: List<EcosystemLauncher.InstalledAppOption>,
    selectedTerminalModeId: String = "embedded",
    termuxDeckModeScope: TermuxDeckModeScope = TermuxDeckModeScope.ALL,
    onSelectTerminalMode: (String) -> Unit = {},
    onLaunchEmbeddedTerminal: () -> Unit,
    onRunQuickCommand: (String) -> Unit,
    onOpenTermuxPackage: (String?) -> Unit,
    onLongClick: () -> Unit,
    onOpenDeckOptions: () -> Unit,
    modifier: Modifier = Modifier
) {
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
        isExpandedTile = isExpandedTile,
        accent = accent,
        onLongClick = onLongClick,
        modifier = modifier
    ) {
        TouchGridDeckPrimaryArea(
            title = "Terminal",
            icon = Icons.Filled.Terminal,
            accent = accent,
            isLive = isAdbLive,
            statusLabel = if (isAdbLive) "ADB LIVE" else "CLI READY",
            isExpandedTile = isExpandedTile,
            onClick = {
                if (activeOption.isEmbedded) onLaunchEmbeddedTerminal()
                else onOpenTermuxPackage(activeOption.packageName)
            },
            onLongClick = onLongClick,
            onOpenDeckOptions = onOpenDeckOptions,
            tileTestTag = "terminal_deck_banner",
            optionsTestTag = "terminal_deck_options_btn"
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

        if (isExpandedTile) {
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
    }
}
