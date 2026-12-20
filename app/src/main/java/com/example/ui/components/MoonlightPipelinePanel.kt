package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Check
import com.example.ui.icons.filled.Computer
import androidx.compose.material.icons.filled.Delete
import com.example.ui.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.filled.Headphones
import com.example.ui.icons.filled.HdrOn
import com.example.ui.icons.filled.Key
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.Mic
import com.example.ui.icons.filled.Monitor
import com.example.ui.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.filled.Speed
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.Vibration
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.ModuleInstallState
import com.example.core.moonlight.MoonlightAudioBitrate
import com.example.core.moonlight.MoonlightAudioChannels
import com.example.core.moonlight.MoonlightAudioLatency
import com.example.core.moonlight.MoonlightBrightnessSyncMode
import com.example.core.moonlight.MoonlightFramePacingMode
import com.example.core.moonlight.MoonlightHostRoute
import com.example.core.moonlight.MoonlightPreferredCodec
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightTouchMode
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.ui.theme.MonoTextStyle

/**
 * Moonlight client controls rendered natively as flat, scrollable Stream Pipeline chip rows
 * directly inside the Stream Pipeline card when `RemoteMode.MOONLIGHT` is selected.
 */
@Composable
fun MoonlightPipelinePanel(
    sunshineHost: String,
    sunshinePort: Int,
    moonlightAppInstalled: Boolean,
    moonlightAppName: String,
    routingPreference: ClientRoutingPreference,
    moduleState: ModuleInstallState,
    vPlusConfig: MoonlightVPlusConfig,
    sessionState: MoonlightSessionState,
    onSetRoutingPreference: (ClientRoutingPreference) -> Unit,
    onInstallModule: () -> Unit,
    onUninstallModule: () -> Unit,
    onLaunchInstalledApp: () -> Unit,
    onUpdateHost: (String) -> Unit,
    onProbeHost: (String) -> Unit,
    onPairHost: (String) -> Unit,
    onOpenSunshineWebUi: () -> Unit,
    onUpdateVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit,
    onStartEmbeddedStream: () -> Unit,
    onStopEmbeddedStream: (quitRemoteApp: Boolean) -> Unit,
    onEnterPipMode: () -> Unit = {},
    onSetSyncedBrightness: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var hostDraft by remember(sunshineHost) { mutableStateOf(sunshineHost) }
    var tailnetDraft by remember(vPlusConfig.tailnetHost) { mutableStateOf(vPlusConfig.tailnetHost) }
    var showHostEditor by rememberSaveable { mutableStateOf(false) }
    var showTailnetEditor by rememberSaveable { mutableStateOf(false) }
    val activeEndpointDraft = when (vPlusConfig.hostRoute) {
        MoonlightHostRoute.TAILNET -> tailnetDraft.ifBlank { hostDraft }
        MoonlightHostRoute.LAN -> hostDraft.ifBlank { tailnetDraft }
        MoonlightHostRoute.AUTO_DUAL -> hostDraft.ifBlank { tailnetDraft }
    }
    val preferInstalledApp = moonlightAppInstalled &&
        routingPreference != ClientRoutingPreference.EMBEDDED
    val showEmbeddedControls = moduleState.isReady || routingPreference == ClientRoutingPreference.EMBEDDED

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = DockMotion.sizeSpring),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            modifier = Modifier.padding(vertical = 4.dp)
        )

        // Section Header (matches Stream Pipeline card chrome)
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
                    imageVector = Icons.Filled.SportsEsports,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = stringResource(R.string.moonlight_vplus_header),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TelemetryPill(
                label = when {
                    sessionState.isStreaming && vPlusConfig.adaptiveBitrate ->
                        "ABR ${"%.1f".format(sessionState.effectiveBitrateMbps)}M"
                    sessionState.isStreaming -> "LIVE"
                    preferInstalledApp -> "APP"
                    moduleState.isReady -> "READY"
                    else -> "MODULE"
                },
                dotColor = when {
                    sessionState.isStreaming -> MaterialTheme.colorScheme.secondary
                    preferInstalledApp || moduleState.isReady -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.tertiary
                }
            )
        }

        // Rows 1–2: Client routing + actions + dual IP hosts (tight 8dp visual rhythm)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy((-8).dp)
        ) {
        // Row 1: Client Routing Chips (Auto / Embedded / External) + Dual IP Route Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ClientRoutingPreference.entries.forEach { pref ->
                FilterChip(
                    selected = routingPreference == pref,
                    onClick = { onSetRoutingPreference(pref) },
                    label = {
                        Text(
                            text = when (pref) {
                                ClientRoutingPreference.AUTO_PREFER_APP -> "Auto"
                                ClientRoutingPreference.EMBEDDED -> "Embedded"
                                ClientRoutingPreference.EXTERNAL_APP -> "External"
                            },
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("moonlight_routing_${pref.id}")
                )
            }
            if (showEmbeddedControls) {
                MoonlightHostRoute.entries.forEach { route ->
                    FilterChip(
                        selected = vPlusConfig.hostRoute == route,
                        onClick = { onUpdateVPlusConfig { it.copy(hostRoute = route) } },
                        label = {
                            Text(
                                text = route.label,
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_route_${route.id}")
                    )
                }
            }
        }

        // Row 2: Client Action + Host + Pairing Pipeline Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (preferInstalledApp) {
                PipelineActionChip(
                    label = stringResource(R.string.moonlight_launch_app_btn),
                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                    emphasized = true,
                    onClick = onLaunchInstalledApp,
                    testTag = "moonlight_pipeline_launch_app_btn"
                )
                if (!moduleState.isReady) {
                    PipelineActionChip(
                        label = stringResource(R.string.action_install_module),
                        icon = Icons.Filled.Download,
                        enabled = !moduleState.isInstalling,
                        onClick = onInstallModule,
                        testTag = "moonlight_install_module_btn"
                    )
                } else {
                    PipelineActionChip(
                        label = "Embedded",
                        icon = Icons.Filled.SportsEsports,
                        onClick = { onSetRoutingPreference(ClientRoutingPreference.EMBEDDED) },
                        testTag = "moonlight_switch_embedded_btn"
                    )
                }
            } else if (!moduleState.isReady) {
                PipelineActionChip(
                    label = stringResource(R.string.moonlight_install_vplus_module),
                    icon = Icons.Filled.Download,
                    emphasized = true,
                    enabled = !moduleState.isInstalling,
                    onClick = onInstallModule,
                    testTag = "moonlight_install_module_btn"
                )
                if (!moonlightAppInstalled) {
                    PipelineActionChip(
                        label = stringResource(R.string.action_get_app),
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        onClick = onLaunchInstalledApp,
                        testTag = "moonlight_get_external_app_btn"
                    )
                }
            } else {
                if (sessionState.isStreaming) {
                    PipelineActionChip(
                        label = stringResource(R.string.moonlight_disconnect_btn),
                        icon = Icons.Filled.LinkOff,
                        emphasized = true,
                        onClick = { onStopEmbeddedStream(false) },
                        testTag = "moonlight_disconnect_btn"
                    )
                    PipelineActionChip(
                        label = stringResource(R.string.moonlight_quit_app_btn),
                        icon = Icons.Filled.Stop,
                        emphasized = true,
                        destructive = true,
                        onClick = { onStopEmbeddedStream(true) },
                        testTag = "moonlight_quit_app_btn"
                    )
                } else {
                    PipelineActionChip(
                        label = stringResource(R.string.moonlight_start_embedded_btn),
                        icon = Icons.Filled.PlayArrow,
                        emphasized = true,
                        onClick = onStartEmbeddedStream,
                        testTag = "moonlight_embedded_toggle_btn"
                    )
                }
                PipelineActionChip(
                    label = stringResource(R.string.moonlight_feat_pip),
                    icon = Icons.Filled.PictureInPictureAlt,
                    onClick = onEnterPipMode,
                    testTag = "moonlight_pip_btn"
                )
            }

            if (showEmbeddedControls && sessionState.hostInfo?.isPaired != true) {
                PipelineActionChip(
                    label = sessionState.activePairPin?.let { "PIN $it" }
                        ?: stringResource(R.string.moonlight_pair_pin),
                    icon = Icons.Filled.Key,
                    enabled = !sessionState.isPairing && activeEndpointDraft.isNotBlank(),
                    emphasized = sessionState.activePairPin != null,
                    onClick = { onPairHost(activeEndpointDraft) },
                    testTag = "moonlight_pair_pin_btn"
                )
            }

            if (moduleState.isReady && !preferInstalledApp) {
                PipelineActionChip(
                    label = stringResource(R.string.action_remove),
                    icon = Icons.Filled.Delete,
                    onClick = onUninstallModule,
                    testTag = "moonlight_remove_module_btn"
                )
            }

            if (showEmbeddedControls) {
                FilterChip(
                    selected = showHostEditor,
                    onClick = {
                        showHostEditor = !showHostEditor
                        if (showHostEditor) showTailnetEditor = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Computer,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp)
                        )
                    },
                    label = {
                        Text(
                            text = hostDraft.ifBlank { "LAN Host" },
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("moonlight_host_chip")
                )

                FilterChip(
                    selected = showTailnetEditor || vPlusConfig.hostRoute == MoonlightHostRoute.TAILNET,
                    onClick = {
                        showTailnetEditor = !showTailnetEditor
                        if (showTailnetEditor) showHostEditor = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp)
                        )
                    },
                    label = {
                        Text(
                            text = tailnetDraft.ifBlank { stringResource(R.string.moonlight_tailnet_host_short) },
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("moonlight_tailnet_host_chip")
                )

                PipelineActionChip(
                    label = stringResource(R.string.moonlight_open_sunshine_ui),
                    icon = Icons.Filled.Language,
                    onClick = onOpenSunshineWebUi,
                    testTag = "moonlight_open_sunshine_browser_btn"
                )

                FilterChip(
                    selected = false,
                    enabled = !sessionState.isQueryingHost && activeEndpointDraft.isNotBlank(),
                    onClick = { onProbeHost(activeEndpointDraft) },
                    leadingIcon = {
                        if (sessionState.isQueryingHost) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.action_refresh),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    },
                    label = {
                        Text(
                            text = "Ping",
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("moonlight_probe_host_btn")
                )
            }
        }
        } // end rows 1-2 chip stack

        if (moduleState.isInstalling) {
            LinearProgressIndicator(
                progress = { moduleState.downloadProgress.coerceIn(0.05f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
            )
            Text(
                text = moduleState.statusDetail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Expandable inline Host input (keeps the pipeline compact until tapped)
        AnimatedVisibility(
            visible = showEmbeddedControls && showHostEditor,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = hostDraft,
                    onValueChange = {
                        hostDraft = it
                        onUpdateHost(it)
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.moonlight_host_short_label),
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    placeholder = { Text("192.168.1.100 or pc.tailnet.ts.net") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("moonlight_host_input")
                )
                IconButton(
                    onClick = {
                        if (hostDraft.isNotBlank()) onProbeHost(hostDraft)
                        showHostEditor = false
                    },
                    modifier = Modifier.testTag("moonlight_host_done_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.action_save),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Expandable inline Tailnet IP input
        AnimatedVisibility(
            visible = showEmbeddedControls && showTailnetEditor,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = tailnetDraft,
                    onValueChange = {
                        tailnetDraft = it
                        onUpdateVPlusConfig { cfg -> cfg.copy(tailnetHost = it.trim()) }
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.moonlight_tailnet_host_short),
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    placeholder = { Text("100.x.y.z or pc.tailnet.ts.net") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("moonlight_tailnet_host_input")
                )
                IconButton(
                    onClick = {
                        if (tailnetDraft.isNotBlank()) onProbeHost(tailnetDraft)
                        showTailnetEditor = false
                    },
                    modifier = Modifier.testTag("moonlight_tailnet_host_done_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.action_save),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Show status/error line only when relevant (error, active pairing PIN, or querying)
        AnimatedVisibility(
            visible = showEmbeddedControls && (
                sessionState.error != null ||
                    sessionState.activePairPin != null ||
                    sessionState.isQueryingHost ||
                    showHostEditor ||
                    showTailnetEditor
                ),
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Text(
                text = sessionState.error ?: sessionState.statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (sessionState.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }

        AnimatedVisibility(
            visible = showEmbeddedControls,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy((-8).dp)
            ) {
            // Row 3: Stream Feature Chips (consistent with Stream Pipeline chip style)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PipelineFeatureChip(
                    selected = vPlusConfig.backgroundPlay,
                    label = stringResource(R.string.moonlight_feat_background_play),
                    icon = Icons.Filled.Headphones,
                    onClick = { onUpdateVPlusConfig { it.copy(backgroundPlay = !it.backgroundPlay) } },
                    testTag = "moonlight_vplus_bg_play"
                )
                PipelineFeatureChip(
                    selected = vPlusConfig.adaptiveBitrate,
                    label = stringResource(R.string.moonlight_feat_adaptive_bitrate),
                    icon = Icons.Filled.Speed,
                    onClick = { onUpdateVPlusConfig { it.copy(adaptiveBitrate = !it.adaptiveBitrate) } },
                    testTag = "moonlight_vplus_abr"
                )
                PipelineFeatureChip(
                    selected = vPlusConfig.virtualDisplayOnHost,
                    label = stringResource(R.string.moonlight_feat_virtual_display),
                    icon = Icons.Filled.Monitor,
                    onClick = { onUpdateVPlusConfig { it.copy(virtualDisplayOnHost = !it.virtualDisplayOnHost) } },
                    testTag = "moonlight_vplus_vdisplay"
                )
                PipelineFeatureChip(
                    selected = vPlusConfig.hdrEnabled,
                    label = stringResource(R.string.moonlight_feat_hdr),
                    icon = Icons.Filled.HdrOn,
                    onClick = { onUpdateVPlusConfig { it.copy(hdrEnabled = !it.hdrEnabled) } },
                    testTag = "moonlight_vplus_hdr"
                )
                PipelineFeatureChip(
                    selected = vPlusConfig.showStatsOverlay,
                    label = stringResource(R.string.moonlight_feat_stats_hud),
                    icon = Icons.Filled.Tune,
                    onClick = { onUpdateVPlusConfig { it.copy(showStatsOverlay = !it.showStatsOverlay) } },
                    testTag = "moonlight_vplus_stats"
                )
                PipelineFeatureChip(
                    selected = vPlusConfig.rumbleEnabled,
                    label = stringResource(R.string.moonlight_feat_rumble),
                    icon = Icons.Filled.Vibration,
                    onClick = { onUpdateVPlusConfig { it.copy(rumbleEnabled = !it.rumbleEnabled) } },
                    testTag = "moonlight_vplus_rumble"
                )
                PipelineFeatureChip(
                    selected = vPlusConfig.gyroAimEnabled,
                    label = stringResource(R.string.moonlight_feat_gyro),
                    icon = Icons.Filled.SportsEsports,
                    onClick = { onUpdateVPlusConfig { it.copy(gyroAimEnabled = !it.gyroAimEnabled) } },
                    testTag = "moonlight_vplus_gyro"
                )
            }

            // Row 4: Codec + YUV 4:4:4 Chroma + Frame Pacing Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MoonlightPreferredCodec.entries.forEach { codec ->
                    FilterChip(
                        selected = vPlusConfig.preferredCodec == codec,
                        onClick = { onUpdateVPlusConfig { it.copy(preferredCodec = codec) } },
                        label = {
                            Text(
                                text = codec.label,
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_codec_${codec.id}")
                    )
                }
                FilterChip(
                    selected = vPlusConfig.chroma444,
                    onClick = { onUpdateVPlusConfig { it.copy(chroma444 = !it.chroma444) } },
                    label = {
                        Text(
                            text = stringResource(R.string.moonlight_feat_chroma444),
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("moonlight_chroma_444")
                )
                MoonlightFramePacingMode.entries.forEach { pacing ->
                    FilterChip(
                        selected = vPlusConfig.framePacing == pacing,
                        onClick = { onUpdateVPlusConfig { it.copy(framePacing = pacing) } },
                        label = {
                            Text(
                                text = pacing.label,
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_pacing_${pacing.id}")
                    )
                }
            }

            // Row 5: Audio Settings Chips (Channels, Bitrate, Buffer, Host Audio, Mute Client, Mic Pass)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MoonlightAudioChannels.entries.forEach { ch ->
                    FilterChip(
                        selected = vPlusConfig.audioChannels == ch,
                        onClick = { onUpdateVPlusConfig { it.copy(audioChannels = ch) } },
                        label = {
                            Text(
                                text = ch.label,
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_audio_${ch.id}")
                    )
                }
                MoonlightAudioBitrate.entries.forEach { br ->
                    FilterChip(
                        selected = vPlusConfig.audioBitrate == br,
                        onClick = { onUpdateVPlusConfig { it.copy(audioBitrate = br) } },
                        label = {
                            Text(
                                text = br.label,
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_audio_br_${br.id}")
                    )
                }
                MoonlightAudioLatency.entries.forEach { lat ->
                    FilterChip(
                        selected = vPlusConfig.audioLatency == lat,
                        onClick = { onUpdateVPlusConfig { it.copy(audioLatency = lat) } },
                        label = {
                            Text(
                                text = lat.label,
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_audio_lat_${lat.id}")
                    )
                }
                FilterChip(
                    selected = vPlusConfig.playAudioOnHost,
                    onClick = { onUpdateVPlusConfig { it.copy(playAudioOnHost = !it.playAudioOnHost) } },
                    label = {
                        Text(
                            text = stringResource(R.string.moonlight_feat_host_audio),
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("moonlight_host_audio")
                )
                PipelineFeatureChip(
                    selected = vPlusConfig.muteClientAudio,
                    label = stringResource(R.string.moonlight_feat_mute_client),
                    icon = Icons.AutoMirrored.Filled.VolumeOff,
                    onClick = { onUpdateVPlusConfig { it.copy(muteClientAudio = !it.muteClientAudio) } },
                    testTag = "moonlight_mute_client"
                )
                PipelineFeatureChip(
                    selected = vPlusConfig.micPassthrough,
                    label = stringResource(R.string.moonlight_feat_mic),
                    icon = Icons.Filled.Mic,
                    onClick = { onUpdateVPlusConfig { it.copy(micPassthrough = !it.micPassthrough) } },
                    testTag = "moonlight_mic_pass"
                )
            }

            // Row 6: Touch Mode + DDC/CI Monitor Brightness Sync Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MoonlightTouchMode.entries.forEach { touch ->
                    FilterChip(
                        selected = vPlusConfig.touchMode == touch,
                        onClick = { onUpdateVPlusConfig { it.copy(touchMode = touch) } },
                        leadingIcon = if (vPlusConfig.touchMode == touch) {
                            { Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        } else null,
                        label = {
                            Text(
                                text = touch.label,
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_touch_${touch.id}")
                    )
                }
                MoonlightBrightnessSyncMode.entries.forEach { mode ->
                    FilterChip(
                        selected = vPlusConfig.brightnessSyncMode == mode,
                        onClick = { onUpdateVPlusConfig { it.copy(brightnessSyncMode = mode) } },
                        leadingIcon = if (mode != MoonlightBrightnessSyncMode.OFF) {
                            { Icon(Icons.Filled.Brightness6, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        } else null,
                        label = {
                            Text(
                                text = if (mode == MoonlightBrightnessSyncMode.OFF) {
                                    "${stringResource(R.string.moonlight_feat_ddc_brightness)}: Off"
                                } else {
                                    "DDC/CI ${mode.label}"
                                },
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_ddc_${mode.id}")
                    )
                }
            }
            } // end rows 3-6 chip stack

            // Compact inline DDC/CI Brightness Sync slider when active
            AnimatedVisibility(
                visible = vPlusConfig.brightnessSyncMode != MoonlightBrightnessSyncMode.OFF,
                enter = DockMotion.rowEnter,
                exit = DockMotion.rowExit
            ) {
                val displayPct = (sessionState.hostBrightnessPct ?: vPlusConfig.syncedBrightnessPct).coerceIn(1, 100)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Brightness6,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Slider(
                            value = displayPct.toFloat(),
                            onValueChange = { onSetSyncedBrightness(it.toInt()) },
                            valueRange = 1f..100f,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("moonlight_ddc_slider")
                        )
                        Text(
                            text = "$displayPct%",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (sessionState.brightnessBridgeStatus.isNotBlank()) {
                        Text(
                            text = sessionState.brightnessBridgeStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Expanded Live Telemetry Strip with Jitter, Loss, Drops & RTT Sparkline
            AnimatedVisibility(
                visible = sessionState.isStreaming && vPlusConfig.showStatsOverlay,
                enter = DockMotion.rowEnter,
                exit = DockMotion.rowExit
            ) {
                val sparkBarColor = MaterialTheme.colorScheme.primary
                val sparkWarnColor = MaterialTheme.colorScheme.error
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .testTag("moonlight_vplus_live_stats")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${sessionState.activeCodec} · ${sessionState.fps.toInt()} FPS",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (sessionState.activeHostRouteLabel.isNotBlank()) {
                                Text(
                                    text = sessionState.activeHostRouteLabel,
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            Text(
                                text = "${"%.1f".format(sessionState.effectiveBitrateMbps)} Mbps${if (vPlusConfig.adaptiveBitrate) " (ABR)" else ""}",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            if (sessionState.isBackgroundPlayActive) {
                                Text(
                                    text = "BG PLAY",
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "RTT ${"%.1f".format(sessionState.rttMs)}ms",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Jit ${"%.1f".format(sessionState.jitterMs)}ms",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Loss ${"%.1f".format(sessionState.packetLossPct)}%",
                                style = MonoTextStyle,
                                color = if (sessionState.packetLossPct > 0.5f) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = "Dec ${"%.1f".format(sessionState.decodeMs)}ms",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Drops N:${sessionState.droppedNetworkFrames} D:${sessionState.droppedDecodeFrames}",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (sessionState.rttHistoryMs.isNotEmpty()) {
                            val samples = sessionState.rttHistoryMs
                            val maxVal = (samples.maxOrNull() ?: 20f).coerceAtLeast(10f)
                            Canvas(
                                modifier = Modifier
                                    .width(200.dp)
                                    .height(16.dp)
                            ) {
                                val slotW = size.width / 24f
                                val barW = (slotW * 0.7f).coerceAtLeast(2f)
                                samples.forEachIndexed { idx, value ->
                                    val ratio = (value / maxVal).coerceIn(0.08f, 1f)
                                    val barH = size.height * ratio
                                    drawRect(
                                        color = if (value > 60f) sparkWarnColor else sparkBarColor,
                                        topLeft = Offset(idx * slotW, size.height - barH),
                                        size = Size(barW, barH)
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
private fun PipelineActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    emphasized: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true
) {
    FilterChip(
        selected = emphasized,
        enabled = enabled,
        onClick = onClick,
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
        },
        label = {
            Text(
                text = label,
                style = MonoTextStyle,
                maxLines = 1,
                softWrap = false
            )
        },
        colors = when {
            destructive -> FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer
            )
            emphasized -> FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
            else -> FilterChipDefaults.filterChipColors()
        },
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun PipelineFeatureChip(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
        },
        label = {
            Text(
                text = label,
                style = MonoTextStyle,
                maxLines = 1,
                softWrap = false
            )
        },
        modifier = Modifier.testTag(testTag)
    )
}
