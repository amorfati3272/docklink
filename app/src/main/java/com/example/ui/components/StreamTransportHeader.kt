package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.annotation.StringRes
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.AudioCodecType
import com.example.core.model.AudioSourceType
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.core.moonlight.MoonlightHostRoute
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.Devices
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Fullscreen
import com.example.ui.icons.filled.PhoneAndroid
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.Terminal
import com.example.ui.theme.MonoTextStyle

enum class StreamTransportFamily(
    val label: String,
    val shortCode: String,
    @StringRes val labelRes: Int
) {
    ALL("All Transports", "ALL", R.string.stream_family_all),
    SCRCPY("Screen Copy", "SCRCPY", R.string.stream_family_scrcpy),
    REMOTE_DESKTOP("Remote Desktop", "RD", R.string.stream_family_rd)
}

/**
 * Pinned top bar matching ControlScreen and LinkTransportHeader:
 * Expandable mode/status pill + quick Start/Stop Stream pill + ALL/SCRCPY/RD transport cycle tile.
 * Dropdown houses Transport selector, Route switcher (Auto/LAN/Tailnet/WireGuard), Quick Actions,
 * Terminal, and a live session snapshot when streaming.
 */
@Composable
fun StreamTransportHeader(
    activeFamily: StreamTransportFamily,
    activeMode: RemoteMode,
    isStreaming: Boolean,
    statusTitle: String,
    statusSubtitle: String,
    onSelectFamily: (StreamTransportFamily) -> Unit,
    onCycleFamily: () -> Unit,
    onToggleStream: () -> Unit = {},
    onOpenTerminal: () -> Unit,
    activeHostRoute: MoonlightHostRoute = MoonlightHostRoute.AUTO_DUAL,
    onSelectHostRoute: (MoonlightHostRoute) -> Unit = {},
    audioSource: AudioSourceType = AudioSourceType.OUTPUT,
    audioCodec: AudioCodecType = AudioCodecType.OPUS,
    audioBufferMs: Int = 50,
    onSelectAudioSource: (AudioSourceType) -> Unit = {},
    onSelectAudioCodec: (AudioCodecType) -> Unit = {},
    onSelectAudioBufferMs: (Int) -> Unit = {},
    onReconnect: () -> Unit = {},
    onEnterFullScreen: (() -> Unit)? = null,
    onWakeHost: (() -> Unit)? = null,
    onCopyCommand: (() -> Unit)? = null,
    liveSnapshotText: String? = null,
    isTv: Boolean = false,
    modifier: Modifier = Modifier
) {
    var drawerExpanded by rememberSaveable { mutableStateOf(false) }
    val isRdFamily = activeFamily == StreamTransportFamily.REMOTE_DESKTOP
    val isAllFamily = activeFamily == StreamTransportFamily.ALL
    val isRdEffective = isRdFamily || (isAllFamily && activeMode.isPcRemote)
    val isMoonlight = activeMode == RemoteMode.MOONLIGHT
    val dotColor = when {
        isStreaming && isRdEffective -> MaterialTheme.colorScheme.tertiary
        isStreaming -> MaterialTheme.colorScheme.secondary
        isRdFamily -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f)
        isAllFamily -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.75f)
        else -> MaterialTheme.colorScheme.outline
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = { drawerExpanded = !drawerExpanded },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (isStreaming) dotColor.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .then(if (isTv) Modifier.tvFocusHighlight(RoundedCornerShape(14.dp), dotColor) else Modifier)
                    .testTag("stream_connection_drawer_toggle")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = statusTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = statusSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isStreaming) dotColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (drawerExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (drawerExpanded) "Collapse stream modes" else "Switch Screen Copy, Remote Desktop, or All Transports",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Quick 48dp Start/Stop Stream pill
            Surface(
                onClick = onToggleStream,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .widthIn(min = 48.dp)
                    .heightIn(min = 48.dp)
                    .then(if (isTv) Modifier.tvFocusHighlight(RoundedCornerShape(14.dp), MaterialTheme.colorScheme.primary) else Modifier)
                    .testTag("stream_header_quick_toggle_btn")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = if (isStreaming) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                        contentDescription = if (isStreaming) "Stop Stream" else "Start Stream",
                        tint = if (isStreaming) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            StandardTransportCycleTile(
                label = activeFamily.shortCode,
                icon = when (activeFamily) {
                    StreamTransportFamily.SCRCPY -> Icons.Filled.PhoneAndroid
                    StreamTransportFamily.REMOTE_DESKTOP -> Icons.Filled.DesktopWindows
                    StreamTransportFamily.ALL -> Icons.Filled.Devices
                },
                contentDescription = "Cycle Screen Copy, Remote Desktop, or All Transports",
                onClick = onCycleFamily,
                testTag = "stream_transport_cycle_btn"
            )
        }

        AnimatedVisibility(
            visible = drawerExpanded,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            val orderedFamilies = listOf(
                StreamTransportFamily.ALL,
                StreamTransportFamily.SCRCPY,
                StreamTransportFamily.REMOTE_DESKTOP
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.stream_drawer_transport_header),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        orderedFamilies.forEach { family ->
                            FilterChip(
                                selected = activeFamily == family,
                                onClick = {
                                    onSelectFamily(family)
                                    drawerExpanded = false
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = when (family) {
                                            StreamTransportFamily.REMOTE_DESKTOP -> Icons.Filled.DesktopWindows
                                            StreamTransportFamily.SCRCPY -> Icons.Filled.PhoneAndroid
                                            StreamTransportFamily.ALL -> Icons.Filled.Devices
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "${stringResource(family.labelRes)} (${family.shortCode})",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("stream_family_chip_${family.shortCode.lowercase()}")
                            )
                        }
                    }

                    if (isMoonlight) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                        Text(
                            text = stringResource(R.string.stream_drawer_route_header),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                MoonlightHostRoute.AUTO_DUAL,
                                MoonlightHostRoute.TAILNET,
                                MoonlightHostRoute.WIREGUARD
                            ).forEach { route ->
                                val isAutoSelected = route == MoonlightHostRoute.AUTO_DUAL &&
                                    (activeHostRoute == MoonlightHostRoute.AUTO_DUAL || activeHostRoute == MoonlightHostRoute.LAN)
                                FilterChip(
                                    selected = isAutoSelected || activeHostRoute == route,
                                    onClick = { onSelectHostRoute(route) },
                                    label = {
                                        Text(
                                            text = if (route == MoonlightHostRoute.AUTO_DUAL) {
                                                if (activeHostRoute == MoonlightHostRoute.LAN) {
                                                    stringResource(R.string.moonlight_auto_lan_route)
                                                } else {
                                                    stringResource(R.string.label_auto)
                                                }
                                            } else route.label,
                                            style = MonoTextStyle,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier.testTag("stream_drawer_route_${route.id}")
                                )
                            }
                            if (activeHostRoute == MoonlightHostRoute.AUTO_DUAL || activeHostRoute == MoonlightHostRoute.LAN) {
                                FilterChip(
                                    selected = activeHostRoute == MoonlightHostRoute.LAN,
                                    onClick = {
                                        onSelectHostRoute(
                                            if (activeHostRoute == MoonlightHostRoute.LAN) MoonlightHostRoute.AUTO_DUAL
                                            else MoonlightHostRoute.LAN
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(R.string.moonlight_lan_only),
                                            style = MonoTextStyle,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier.testTag("stream_drawer_route_lan")
                                )
                            }
                        }
                    }

                    if (activeMode == RemoteMode.MIC_AUDIO) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                        Text(
                            text = stringResource(R.string.custom_audio_codec_label),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AudioSourceType.entries.forEach { src ->
                                FilterChip(
                                    selected = audioSource == src,
                                    onClick = { onSelectAudioSource(src) },
                                    label = {
                                        Text(
                                            text = src.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("stream_drawer_audio_src_${src.id}")
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AudioCodecType.entries.forEach { codec ->
                                val shortLabel = when (codec) {
                                    AudioCodecType.OPUS -> "Opus"
                                    AudioCodecType.AAC -> "AAC"
                                    AudioCodecType.RAW_PCM -> "Raw PCM"
                                }
                                FilterChip(
                                    selected = audioCodec == codec,
                                    onClick = { onSelectAudioCodec(codec) },
                                    label = {
                                        Text(
                                            text = shortLabel,
                                            style = MonoTextStyle,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("stream_drawer_audio_codec_${codec.id}")
                                )
                            }
                            ChipGroupSeparator()
                            StreamConfig.AUDIO_BUFFER_PRESETS_MS.forEach { ms ->
                                FilterChip(
                                    selected = audioBufferMs == ms,
                                    onClick = { onSelectAudioBufferMs(ms) },
                                    label = {
                                        Text(
                                            text = stringResource(R.string.audio_delay_ms_fmt, ms),
                                            style = MonoTextStyle,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("stream_drawer_audio_delay_$ms")
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    Text(
                        text = stringResource(R.string.stream_drawer_quick_actions_header),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                drawerExpanded = false
                                onReconnect()
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = { Text(stringResource(R.string.stream_drawer_reconnect), style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("stream_drawer_reconnect_btn")
                        )
                        if (onEnterFullScreen != null && activeMode != RemoteMode.MIC_AUDIO) {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    drawerExpanded = false
                                    onEnterFullScreen()
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.Fullscreen, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = { Text(stringResource(R.string.stream_drawer_fullscreen), style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("stream_drawer_fullscreen_btn")
                            )
                        }
                        if (activeMode.isPcRemote && onWakeHost != null) {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    drawerExpanded = false
                                    onWakeHost()
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = { Text(stringResource(R.string.stream_drawer_wake_pc), style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("stream_drawer_wol_btn")
                            )
                        }
                        if (!activeMode.isPcRemote && onCopyCommand != null) {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    drawerExpanded = false
                                    onCopyCommand()
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = { Text(stringResource(R.string.stream_drawer_copy_cmd), style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("stream_drawer_copy_cmd_btn")
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = {
                                drawerExpanded = false
                                onOpenTerminal()
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.Terminal, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = { Text(stringResource(R.string.stream_drawer_terminal), style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("stream_header_terminal_btn")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    if (isStreaming && !liveSnapshotText.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("stream_drawer_live_snapshot")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Text(
                                text = liveSnapshotText,
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Text(
                            text = when (activeFamily) {
                                StreamTransportFamily.ALL -> stringResource(R.string.stream_drawer_active_all, activeMode.title)
                                StreamTransportFamily.REMOTE_DESKTOP,
                                StreamTransportFamily.SCRCPY -> stringResource(
                                    R.string.stream_drawer_active_family,
                                    activeMode.title,
                                    stringResource(activeFamily.labelRes)
                                )
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
