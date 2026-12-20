package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.HdrOn
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Monitor
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.ModuleInstallState
import com.example.core.moonlight.MoonlightAudioChannels
import com.example.core.moonlight.MoonlightFramePacingMode
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightTouchMode
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.ui.theme.MonoTextStyle

/**
 * Moonlight V+ pro feature panel embedded directly inside the Stream Pipeline card when
 * `RemoteMode.MOONLIGHT` is selected.
 *
 * Respects "if apps installed use them" via `routingPreference` while offering on-demand
 * `:feature_moonlight` module install + full V+ controls (Background Play, Adaptive Bitrate,
 * Frame Pacing, HDR 10-bit, Virtual Display, Surround Audio, Touch Mode, Stats Overlay, Rumble/Gyro).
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
    modifier: Modifier = Modifier
) {
    var hostDraft by remember(sunshineHost) { mutableStateOf(sunshineHost) }
    val preferInstalledApp = moonlightAppInstalled &&
        routingPreference != ClientRoutingPreference.EMBEDDED

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Client Source & Dynamic Feature Module Status Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(
                1.dp,
                if (sessionState.isStreaming) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            imageVector = Icons.Filled.SportsEsports,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.moonlight_vplus_header),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    preferInstalledApp -> stringResource(R.string.moonlight_using_installed_app, moonlightAppName)
                                    moduleState.isReady -> moduleState.statusDetail
                                    else -> stringResource(R.string.module_not_installed_hint)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    TelemetryPill(
                        label = when {
                            sessionState.isStreaming && vPlusConfig.adaptiveBitrate ->
                                "ABR ${"%.1f".format(sessionState.effectiveBitrateMbps)}M"
                            sessionState.isStreaming -> "LIVE"
                            preferInstalledApp -> "APP"
                            moduleState.isReady -> "V+ READY"
                            else -> "MODULE"
                        },
                        dotColor = when {
                            sessionState.isStreaming -> MaterialTheme.colorScheme.secondary
                            preferInstalledApp || moduleState.isReady -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.tertiary
                        }
                    )
                }

                // Routing selector: Auto (Prefer App) / Embedded V+ / App Only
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
                                        ClientRoutingPreference.AUTO_PREFER_APP ->
                                            if (moonlightAppInstalled) "Auto ($moonlightAppName)" else "Auto"
                                        ClientRoutingPreference.EMBEDDED -> "Embedded V+"
                                        ClientRoutingPreference.EXTERNAL_APP -> "Installed App"
                                    },
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_routing_${pref.id}")
                        )
                    }
                }

                if (moduleState.isInstalling) {
                    LinearProgressIndicator(
                        progress = { moduleState.downloadProgress.coerceIn(0.05f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = moduleState.statusDetail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Action row: Launch Installed App (when preferred) OR Install/Start Embedded V+
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (preferInstalledApp) {
                        Button(
                            onClick = onLaunchInstalledApp,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("moonlight_pipeline_launch_app_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.moonlight_launch_app_btn, moonlightAppName),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!moduleState.isReady) {
                            OutlinedButton(
                                onClick = onInstallModule,
                                enabled = !moduleState.isInstalling,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("moonlight_install_module_btn")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.action_install_module), maxLines = 1)
                            }
                        } else {
                            FilledTonalButton(
                                onClick = { onSetRoutingPreference(ClientRoutingPreference.EMBEDDED) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("moonlight_switch_embedded_btn")
                            ) {
                                Text("Embedded", maxLines = 1)
                            }
                        }
                    } else if (!moduleState.isReady) {
                        Button(
                            onClick = onInstallModule,
                            enabled = !moduleState.isInstalling,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("moonlight_install_module_btn")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.moonlight_install_vplus_module),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        if (!moonlightAppInstalled) {
                            OutlinedButton(
                                onClick = onLaunchInstalledApp,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("moonlight_get_external_app_btn")
                            ) {
                                Text(stringResource(R.string.action_get_app), maxLines = 1)
                            }
                        }
                    } else {
                        Button(
                            onClick = {
                                if (sessionState.isStreaming) onStopEmbeddedStream(false)
                                else onStartEmbeddedStream()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (sessionState.isStreaming) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                contentColor = if (sessionState.isStreaming) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("moonlight_embedded_toggle_btn")
                        ) {
                            Icon(
                                imageVector = if (sessionState.isStreaming) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (sessionState.isStreaming) stringResource(R.string.action_stop_stream)
                                else stringResource(R.string.moonlight_start_embedded_btn),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onUninstallModule,
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("moonlight_remove_module_btn")
                        ) {
                            Text(stringResource(R.string.action_remove), maxLines = 1)
                        }
                    }
                }
            }
        }

        // 2. Sunshine / Apollo Host + PIN Pairing + App Picker (shown when Embedded V+ is ready or selected)
        if (moduleState.isReady || routingPreference == ClientRoutingPreference.EMBEDDED) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = hostDraft,
                    onValueChange = {
                        hostDraft = it
                        onUpdateHost(it)
                    },
                    label = { Text(stringResource(R.string.moonlight_host_label)) },
                    placeholder = { Text("192.168.1.100 or pc.tailnet.ts.net") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("moonlight_host_input")
                )
                IconButton(
                    onClick = { onProbeHost(hostDraft) },
                    enabled = !sessionState.isQueryingHost && hostDraft.isNotBlank(),
                    modifier = Modifier.testTag("moonlight_probe_host_btn")
                ) {
                    if (sessionState.isQueryingHost) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSunshineWebUi,
                    modifier = Modifier.testTag("moonlight_open_sunshine_browser_btn")
                ) {
                    Icon(
                        Icons.Filled.Language,
                        contentDescription = stringResource(R.string.moonlight_open_sunshine_ui),
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            // Host status, Pair PIN banner, and Apps chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = sessionState.error ?: sessionState.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (sessionState.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (sessionState.hostInfo?.isPaired != true) {
                    FilledTonalButton(
                        onClick = { onPairHost(hostDraft) },
                        enabled = !sessionState.isPairing && hostDraft.isNotBlank(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("moonlight_pair_pin_btn")
                    ) {
                        Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = sessionState.activePairPin?.let { "PIN $it" }
                                ?: stringResource(R.string.moonlight_pair_pin),
                            maxLines = 1
                        )
                    }
                }
            }

            if (sessionState.apps.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sessionState.apps.forEach { app ->
                        val selected = vPlusConfig.selectedAppId == app.id
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onUpdateVPlusConfig {
                                    it.copy(selectedAppId = app.id, selectedAppTitle = app.title)
                                }
                            },
                            label = { Text(app.title, maxLines = 1) },
                            modifier = Modifier.testTag("moonlight_app_${app.id}")
                        )
                    }
                }
            }

            // 3. Moonlight V+ Core Feature Chips (Background Play, Adaptive Bitrate, HDR, Virtual Display, Stats, Rumble, Gyro)
            Text(
                text = stringResource(R.string.moonlight_vplus_features_title),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VPlusToggleChip(
                    selected = vPlusConfig.backgroundPlay,
                    label = stringResource(R.string.moonlight_feat_background_play),
                    icon = Icons.Filled.Headphones,
                    onClick = { onUpdateVPlusConfig { it.copy(backgroundPlay = !it.backgroundPlay) } },
                    testTag = "moonlight_vplus_bg_play"
                )
                VPlusToggleChip(
                    selected = vPlusConfig.adaptiveBitrate,
                    label = stringResource(R.string.moonlight_feat_adaptive_bitrate),
                    icon = Icons.Filled.Speed,
                    onClick = { onUpdateVPlusConfig { it.copy(adaptiveBitrate = !it.adaptiveBitrate) } },
                    testTag = "moonlight_vplus_abr"
                )
                VPlusToggleChip(
                    selected = vPlusConfig.virtualDisplayOnHost,
                    label = stringResource(R.string.moonlight_feat_virtual_display),
                    icon = Icons.Filled.Monitor,
                    onClick = { onUpdateVPlusConfig { it.copy(virtualDisplayOnHost = !it.virtualDisplayOnHost) } },
                    testTag = "moonlight_vplus_vdisplay"
                )
                VPlusToggleChip(
                    selected = vPlusConfig.hdrEnabled,
                    label = stringResource(R.string.moonlight_feat_hdr),
                    icon = Icons.Filled.HdrOn,
                    onClick = { onUpdateVPlusConfig { it.copy(hdrEnabled = !it.hdrEnabled) } },
                    testTag = "moonlight_vplus_hdr"
                )
                VPlusToggleChip(
                    selected = vPlusConfig.showStatsOverlay,
                    label = stringResource(R.string.moonlight_feat_stats_hud),
                    icon = Icons.Filled.Tune,
                    onClick = { onUpdateVPlusConfig { it.copy(showStatsOverlay = !it.showStatsOverlay) } },
                    testTag = "moonlight_vplus_stats"
                )
                VPlusToggleChip(
                    selected = vPlusConfig.rumbleEnabled,
                    label = stringResource(R.string.moonlight_feat_rumble),
                    icon = Icons.Filled.Vibration,
                    onClick = { onUpdateVPlusConfig { it.copy(rumbleEnabled = !it.rumbleEnabled) } },
                    testTag = "moonlight_vplus_rumble"
                )
                VPlusToggleChip(
                    selected = vPlusConfig.gyroAimEnabled,
                    label = stringResource(R.string.moonlight_feat_gyro),
                    icon = Icons.Filled.SportsEsports,
                    onClick = { onUpdateVPlusConfig { it.copy(gyroAimEnabled = !it.gyroAimEnabled) } },
                    testTag = "moonlight_vplus_gyro"
                )
            }

            // 4. Frame Pacing + Audio Channels + Touch Input Mode row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MoonlightFramePacingMode.entries.forEach { pacing ->
                    FilterChip(
                        selected = vPlusConfig.framePacing == pacing,
                        onClick = { onUpdateVPlusConfig { it.copy(framePacing = pacing) } },
                        label = { Text(pacing.label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("moonlight_pacing_${pacing.id}")
                    )
                }
            }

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
                        label = { Text(ch.label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("moonlight_audio_${ch.id}")
                    )
                }
                FilterChip(
                    selected = vPlusConfig.playAudioOnHost,
                    onClick = { onUpdateVPlusConfig { it.copy(playAudioOnHost = !it.playAudioOnHost) } },
                    label = { Text(stringResource(R.string.moonlight_feat_host_audio), style = MonoTextStyle, maxLines = 1) },
                    modifier = Modifier.testTag("moonlight_host_audio")
                )
                MoonlightTouchMode.entries.forEach { touch ->
                    FilterChip(
                        selected = vPlusConfig.touchMode == touch,
                        onClick = { onUpdateVPlusConfig { it.copy(touchMode = touch) } },
                        leadingIcon = if (vPlusConfig.touchMode == touch) {
                            { Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        } else null,
                        label = { Text(touch.label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("moonlight_touch_${touch.id}")
                    )
                }
            }

            // 5. Live Moonlight V+ Telemetry Strip when streaming
            if (sessionState.isStreaming && vPlusConfig.showStatsOverlay) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("moonlight_vplus_live_stats")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${sessionState.activeCodec} · ${sessionState.fps.toInt()} FPS",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${"%.1f".format(sessionState.effectiveBitrateMbps)} Mbps${if (vPlusConfig.adaptiveBitrate) " (ABR)" else ""}",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "RTT ${"%.1f".format(sessionState.rttMs)}ms · Dec ${"%.1f".format(sessionState.decodeMs)}ms",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (sessionState.isBackgroundPlayActive) {
                            Text(
                                text = "BG PLAY ON",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VPlusToggleChip(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
        label = { Text(label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
        ),
        modifier = Modifier.testTag(testTag)
    )
}
