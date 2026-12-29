package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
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
import com.example.data.local.TargetDeviceEntity
import com.example.ui.components.common.HeaderActionGrid
import com.example.ui.components.common.HeaderActionItem
import com.example.ui.components.common.HeaderDrawerCard
import com.example.ui.components.common.HeaderDrawerDivider
import com.example.ui.components.common.HeaderDrawerSectionLabel
import com.example.ui.components.common.HeaderSegmentItem
import com.example.ui.components.common.HeaderSegmentedRow
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.Devices
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Fullscreen
import com.example.ui.icons.filled.PhoneAndroid
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.StayCurrentPortrait
import com.example.ui.icons.filled.Stop
import com.example.ui.theme.MonoTextStyle

enum class StreamTransportFamily(
    val label: String,
    val shortCode: String,
    @StringRes val labelRes: Int
) {
    ALL("All Transports", "ALL", R.string.stream_family_all),
    SCRCPY("Screen Copy", "SCRCPY", R.string.stream_family_scrcpy),
    REMOTE_DESKTOP("Remote Desktop", "RD", R.string.stream_family_rd),
    THIS_DEVICE("This Device", "LOCAL", R.string.stream_family_local)
}

/**
 * Pinned top bar matching ControlScreen, LinkTransportHeader, and HubTransportHeader:
 * Expandable mode/status pill + quick Start/Stop Stream pill + ALL/SCRCPY/RD transport cycle tile.
 * Unified 3-zone drawer: Transport segmented bar, Route / Audio context, and non-clipping Quick Action grid.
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
    @Suppress("UNUSED_PARAMETER")
    onOpenTerminal: () -> Unit = {},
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
    savedDevices: List<TargetDeviceEntity> = emptyList(),
    selectedDeviceId: Long? = null,
    connectedEndpoint: String? = null,
    embeddedLocalAdbEndpoint: String = "",
    onSelectDevice: (TargetDeviceEntity) -> Unit = {},
    onSelectLocalAdbDevice: (() -> Unit)? = null,
    onDisconnectDevice: (() -> Unit)? = null,
    videoStretchMode: com.example.core.moonlight.MoonlightVideoStretchMode = com.example.core.moonlight.MoonlightVideoStretchMode.FIT,
    onSelectVideoStretchMode: ((com.example.core.moonlight.MoonlightVideoStretchMode) -> Unit)? = null,
    isTv: Boolean = false,
    modifier: Modifier = Modifier
) {
    var drawerExpanded by rememberSaveable { mutableStateOf(false) }
    val isRdFamily = activeFamily == StreamTransportFamily.REMOTE_DESKTOP
    val isAllFamily = activeFamily == StreamTransportFamily.ALL
    val isLocalFamily = activeFamily == StreamTransportFamily.THIS_DEVICE
    val isRdEffective = isRdFamily || (isAllFamily && activeMode.isPcRemote)
    val isMoonlight = activeMode == RemoteMode.MOONLIGHT
    val dotColor = when {
        isStreaming && isRdEffective -> MaterialTheme.colorScheme.tertiary
        isStreaming -> MaterialTheme.colorScheme.secondary
        isRdFamily -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f)
        isLocalFamily -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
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
                    StreamTransportFamily.THIS_DEVICE -> Icons.Filled.StayCurrentPortrait
                    StreamTransportFamily.ALL -> Icons.Filled.Devices
                },
                contentDescription = "Cycle Screen Copy, Remote Desktop, This Device, or All Transports",
                onClick = onCycleFamily,
                testTag = "stream_transport_cycle_btn"
            )
        }

        AnimatedVisibility(
            visible = drawerExpanded,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            HeaderDrawerCard(maxHeight = 440.dp) {
                // Zone 1: Full-width segmented Transport selector (zero clipping)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeaderDrawerSectionLabel(text = stringResource(R.string.stream_drawer_transport_header))
                    HeaderSegmentedRow(
                        items = listOf(
                            HeaderSegmentItem(
                                label = stringResource(R.string.stream_family_all_short),
                                icon = Icons.Filled.Devices,
                                selected = activeFamily == StreamTransportFamily.ALL,
                                testTag = "stream_family_chip_all",
                                onClick = {
                                    onSelectFamily(StreamTransportFamily.ALL)
                                    drawerExpanded = false
                                }
                            ),
                            HeaderSegmentItem(
                                label = stringResource(R.string.stream_family_scrcpy_short),
                                icon = Icons.Filled.PhoneAndroid,
                                selected = activeFamily == StreamTransportFamily.SCRCPY,
                                testTag = "stream_family_chip_scrcpy",
                                onClick = {
                                    onSelectFamily(StreamTransportFamily.SCRCPY)
                                    drawerExpanded = false
                                }
                            ),
                            HeaderSegmentItem(
                                label = stringResource(R.string.stream_family_rd_short),
                                icon = Icons.Filled.DesktopWindows,
                                selected = activeFamily == StreamTransportFamily.REMOTE_DESKTOP,
                                testTag = "stream_family_chip_rd",
                                onClick = {
                                    onSelectFamily(StreamTransportFamily.REMOTE_DESKTOP)
                                    drawerExpanded = false
                                }
                            ),
                            HeaderSegmentItem(
                                label = stringResource(R.string.stream_family_local_short),
                                icon = Icons.Filled.StayCurrentPortrait,
                                selected = activeFamily == StreamTransportFamily.THIS_DEVICE,
                                testTag = "stream_family_chip_local",
                                onClick = {
                                    onSelectFamily(StreamTransportFamily.THIS_DEVICE)
                                    drawerExpanded = false
                                }
                            )
                        )
                    )
                }

                // Zone 1.5: Device selector (split between Local ADB / This Device and remote scrcpy targets)
                if (savedDevices.isNotEmpty() || onSelectLocalAdbDevice != null || embeddedLocalAdbEndpoint.isNotBlank()) {
                    val connectedDotColor = MaterialTheme.colorScheme.secondary
                    val showLocalAdbItem = onSelectLocalAdbDevice != null &&
                        (activeFamily == StreamTransportFamily.THIS_DEVICE || activeFamily == StreamTransportFamily.ALL)
                    val showRemoteDevices = activeFamily != StreamTransportFamily.THIS_DEVICE
                    val deviceItems = buildList {
                        if (showLocalAdbItem) {
                            val isLocalConnected = embeddedLocalAdbEndpoint.isNotBlank() &&
                                (connectedEndpoint.isNullOrBlank() || connectedEndpoint.equals(embeddedLocalAdbEndpoint, ignoreCase = true))
                            val isLocalSelected = activeFamily == StreamTransportFamily.THIS_DEVICE ||
                                isLocalConnected ||
                                (!connectedEndpoint.isNullOrBlank() && connectedEndpoint.startsWith("127.0.0.1"))
                            add(
                                HeaderActionItem(
                                    label = stringResource(R.string.stream_drawer_device_local_adb),
                                    subtitle = embeddedLocalAdbEndpoint.ifBlank { "127.0.0.1 · Local Dock" },
                                    icon = Icons.Filled.PhoneAndroid,
                                    selected = isLocalSelected,
                                    statusDotColor = if (isLocalConnected || isLocalSelected) connectedDotColor else null,
                                    testTag = "stream_drawer_device_local_adb",
                                    onClick = {
                                        drawerExpanded = false
                                        if (activeFamily != StreamTransportFamily.THIS_DEVICE) {
                                            onSelectFamily(StreamTransportFamily.THIS_DEVICE)
                                        } else {
                                            onSelectLocalAdbDevice?.invoke()
                                        }
                                    }
                                )
                            )
                        }
                        if (showRemoteDevices) {
                            savedDevices.filterNot {
                                val h = it.host.trim().lowercase()
                                h == "127.0.0.1" || h == "localhost" || h == "::1"
                            }.forEach { dev ->
                                val ep = "${dev.host}:${dev.adbPort}"
                                val isConnected = ep.equals(connectedEndpoint, ignoreCase = true)
                                val isSelected = isConnected ||
                                    (connectedEndpoint.isNullOrBlank() && selectedDeviceId == dev.id)
                                add(
                                    HeaderActionItem(
                                        label = dev.name.ifBlank { dev.host },
                                        subtitle = ep,
                                        icon = Icons.Filled.Devices,
                                        selected = isSelected,
                                        statusDotColor = if (isConnected) connectedDotColor else null,
                                        testTag = "stream_drawer_device_${dev.id}",
                                        onClick = {
                                            drawerExpanded = false
                                            onSelectDevice(dev)
                                        }
                                    )
                                )
                            }
                        }
                    }
                    if (deviceItems.isNotEmpty()) {
                        HeaderDrawerDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HeaderDrawerSectionLabel(text = stringResource(R.string.stream_drawer_device_header))
                            HeaderActionGrid(items = deviceItems, columns = 2)
                        }
                    }
                }

                // Zone 2: Context row (Route for Moonlight, Audio for Mic/Audio, Live snapshot when active)
                if (isMoonlight) {
                    HeaderDrawerDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HeaderDrawerSectionLabel(text = stringResource(R.string.stream_drawer_route_header))
                        HeaderSegmentedRow(
                            items = listOf(
                                HeaderSegmentItem(
                                    label = stringResource(R.string.stream_route_auto_short),
                                    selected = activeHostRoute == MoonlightHostRoute.AUTO_DUAL,
                                    testTag = "stream_drawer_route_auto_dual",
                                    onClick = { onSelectHostRoute(MoonlightHostRoute.AUTO_DUAL) }
                                ),
                                HeaderSegmentItem(
                                    label = MoonlightHostRoute.TAILNET.label,
                                    selected = activeHostRoute == MoonlightHostRoute.TAILNET,
                                    testTag = "stream_drawer_route_tailnet",
                                    onClick = { onSelectHostRoute(MoonlightHostRoute.TAILNET) }
                                ),
                                HeaderSegmentItem(
                                    label = stringResource(R.string.stream_route_wg_short),
                                    selected = activeHostRoute == MoonlightHostRoute.WIREGUARD,
                                    testTag = "stream_drawer_route_wireguard",
                                    onClick = { onSelectHostRoute(MoonlightHostRoute.WIREGUARD) }
                                ),
                                HeaderSegmentItem(
                                    label = stringResource(R.string.stream_route_lan_short),
                                    selected = activeHostRoute == MoonlightHostRoute.LAN,
                                    testTag = "stream_drawer_route_lan",
                                    onClick = { onSelectHostRoute(MoonlightHostRoute.LAN) }
                                )
                            )
                        )
                    }
                }

                if (activeMode != RemoteMode.MIC_AUDIO && onSelectVideoStretchMode != null) {
                    HeaderDrawerDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HeaderDrawerSectionLabel(text = "Viewport Scaling")
                        HeaderSegmentedRow(
                            items = listOf(
                                HeaderSegmentItem(
                                    label = stringResource(R.string.pipeline_stretch_fit),
                                    selected = videoStretchMode == com.example.core.moonlight.MoonlightVideoStretchMode.FIT,
                                    testTag = "stream_drawer_stretch_fit",
                                    onClick = {
                                        onSelectVideoStretchMode(com.example.core.moonlight.MoonlightVideoStretchMode.FIT)
                                    }
                                ),
                                HeaderSegmentItem(
                                    label = stringResource(R.string.pipeline_stretch_fill),
                                    selected = videoStretchMode == com.example.core.moonlight.MoonlightVideoStretchMode.FILL,
                                    testTag = "stream_drawer_stretch_fill",
                                    onClick = {
                                        onSelectVideoStretchMode(com.example.core.moonlight.MoonlightVideoStretchMode.FILL)
                                    }
                                ),
                                HeaderSegmentItem(
                                    label = stringResource(R.string.pipeline_stretch_stretch),
                                    selected = videoStretchMode == com.example.core.moonlight.MoonlightVideoStretchMode.STRETCH,
                                    testTag = "stream_drawer_stretch_stretch",
                                    onClick = {
                                        onSelectVideoStretchMode(com.example.core.moonlight.MoonlightVideoStretchMode.STRETCH)
                                    }
                                )
                            )
                        )
                    }
                }

                if (activeMode == RemoteMode.MIC_AUDIO) {
                    HeaderDrawerDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HeaderDrawerSectionLabel(text = stringResource(R.string.custom_audio_codec_label))
                        HeaderSegmentedRow(
                            items = AudioSourceType.entries.map { src ->
                                HeaderSegmentItem(
                                    label = src.label,
                                    selected = audioSource == src,
                                    testTag = "stream_drawer_audio_src_${src.id}",
                                    onClick = { onSelectAudioSource(src) }
                                )
                            }
                        )
                        HeaderSegmentedRow(
                            items = AudioCodecType.entries.map { codec ->
                                val shortLabel = when (codec) {
                                    AudioCodecType.OPUS -> "Opus"
                                    AudioCodecType.AAC -> "AAC"
                                    AudioCodecType.RAW_PCM -> "PCM"
                                }
                                HeaderSegmentItem(
                                    label = shortLabel,
                                    selected = audioCodec == codec,
                                    testTag = "stream_drawer_audio_codec_${codec.id}",
                                    onClick = { onSelectAudioCodec(codec) }
                                )
                            }
                        )
                        HeaderSegmentedRow(
                            items = StreamConfig.AUDIO_BUFFER_PRESETS_MS.map { ms ->
                                HeaderSegmentItem(
                                    label = stringResource(R.string.audio_delay_ms_fmt, ms),
                                    selected = audioBufferMs == ms,
                                    testTag = "stream_drawer_audio_delay_$ms",
                                    onClick = { onSelectAudioBufferMs(ms) }
                                )
                            }
                        )
                    }
                }

                // Zone 3: Quick Actions 2-column grid (Terminal removed, zero horizontal clipping)
                val quickActions = buildList {
                    add(
                        HeaderActionItem(
                            label = stringResource(R.string.stream_drawer_reconnect),
                            icon = Icons.Filled.Refresh,
                            testTag = "stream_drawer_reconnect_btn",
                            onClick = {
                                drawerExpanded = false
                                onReconnect()
                            }
                        )
                    )
                    if (onEnterFullScreen != null && activeMode != RemoteMode.MIC_AUDIO) {
                        add(
                            HeaderActionItem(
                                label = stringResource(R.string.stream_drawer_fullscreen),
                                icon = Icons.Filled.Fullscreen,
                                testTag = "stream_drawer_fullscreen_btn",
                                onClick = {
                                    drawerExpanded = false
                                    onEnterFullScreen()
                                }
                            )
                        )
                    }
                    if (activeMode.isPcRemote && onWakeHost != null) {
                        add(
                            HeaderActionItem(
                                label = stringResource(R.string.stream_drawer_wake_pc),
                                icon = Icons.Filled.PowerSettingsNew,
                                testTag = "stream_drawer_wol_btn",
                                onClick = {
                                    drawerExpanded = false
                                    onWakeHost()
                                }
                            )
                        )
                    }
                    if (!activeMode.isPcRemote && onCopyCommand != null) {
                        add(
                            HeaderActionItem(
                                label = stringResource(R.string.stream_drawer_copy_cmd),
                                icon = Icons.Filled.ContentCopy,
                                testTag = "stream_drawer_copy_cmd_btn",
                                onClick = {
                                    drawerExpanded = false
                                    onCopyCommand()
                                }
                            )
                        )
                    }
                    if (onDisconnectDevice != null && (!connectedEndpoint.isNullOrBlank() || isStreaming || selectedDeviceId != null || activeFamily == StreamTransportFamily.THIS_DEVICE)) {
                        add(
                            HeaderActionItem(
                                label = "Unlink",
                                icon = Icons.Filled.PowerSettingsNew,
                                testTag = "stream_drawer_unlink_btn",
                                onClick = {
                                    drawerExpanded = false
                                    onDisconnectDevice()
                                }
                            )
                        )
                    }
                }

                if (quickActions.isNotEmpty()) {
                    HeaderDrawerDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HeaderDrawerSectionLabel(text = stringResource(R.string.stream_drawer_quick_actions_header))
                        HeaderActionGrid(items = quickActions, columns = 2)
                    }
                }

                if (isStreaming && !liveSnapshotText.isNullOrBlank()) {
                    HeaderDrawerDivider()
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
                }
            }
        }
    }
}
