package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.example.core.moonlight.MoonlightBackButtonAction
import com.example.core.moonlight.MoonlightBrightnessSyncMode
import com.example.core.moonlight.MoonlightFramePacingMode
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightTouchMode
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.moonlight.MoonlightVideoStretchMode
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.filled.Brightness6
import com.example.ui.icons.filled.Headphones
import com.example.ui.icons.filled.Mic
import com.example.ui.icons.filled.Monitor
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.Speed
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.Vibration
import com.example.ui.theme.MonoTextStyle

private val STICK_DEADZONE_PRESETS = listOf(0, 5, 10, 15, 20)

/**
 * Moonlight stream, frame pacing, fork options, audio, touch, two-way DDC/CI brightness chips,
 * and live HUD stats docked inside the Display settings section below resolution/FPS/bitrate/codec.
 */
@Composable
fun MoonlightDisplaySettingsSection(
    routingPreference: ClientRoutingPreference,
    moduleState: ModuleInstallState,
    vPlusConfig: MoonlightVPlusConfig,
    sessionState: MoonlightSessionState,
    onUpdateVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit,
    onSetSyncedBrightness: (Int) -> Unit = {},
    onWakeHost: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val showEmbeddedControls = routingPreference != ClientRoutingPreference.EXTERNAL_APP
    val discoveredMac = sessionState.hostInfo?.macAddress.orEmpty().trim()
    val savedHostMac = vPlusConfig.activeSavedHost()?.macAddress.orEmpty().trim()
    val effectiveMac = vPlusConfig.hostMacAddress.ifBlank { savedHostMac.ifBlank { discoveredMac } }
    var showMacEditor by rememberSaveable { mutableStateOf(false) }
    var macDraft by remember(vPlusConfig.hostMacAddress, savedHostMac, discoveredMac) {
        mutableStateOf(effectiveMac)
    }

    AnimatedVisibility(
        visible = showEmbeddedControls,
        enter = DockMotion.panelEnter,
        exit = DockMotion.panelExit,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy((-8).dp)
            ) {
                // Row 1: Frame Pacing + Stretch Mode + Video/Decode Fork Features
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MoonlightFramePacingMode.entries.forEach { pacing ->
                        val pacingLabel = when (pacing) {
                            MoonlightFramePacingMode.ULTRA_LOW_LATENCY -> stringResource(R.string.pipeline_pacing_ultra_low)
                            MoonlightFramePacingMode.BALANCED -> stringResource(R.string.pipeline_pacing_balanced)
                            MoonlightFramePacingMode.SMOOTHEST -> stringResource(R.string.pipeline_pacing_smoothest)
                        }
                        FilterChip(
                            selected = vPlusConfig.framePacing == pacing,
                            onClick = { onUpdateVPlusConfig { it.copy(framePacing = pacing) } },
                            label = {
                                Text(
                                    text = pacingLabel,
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_pacing_${pacing.id}")
                        )
                    }
                    ChipGroupSeparator()
                    val stretchLabel = when (vPlusConfig.videoStretchMode) {
                        MoonlightVideoStretchMode.FIT -> stringResource(R.string.pipeline_stretch_fit)
                        MoonlightVideoStretchMode.FILL -> stringResource(R.string.pipeline_stretch_fill)
                        MoonlightVideoStretchMode.STRETCH -> stringResource(R.string.pipeline_stretch_stretch)
                    }
                    FilterChip(
                        selected = true,
                        onClick = {
                            val vals = MoonlightVideoStretchMode.entries
                            val next = vals[(vals.indexOf(vPlusConfig.videoStretchMode) + 1) % vals.size]
                            onUpdateVPlusConfig { it.copy(videoStretchMode = next) }
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.pipeline_stretch_prefix, stretchLabel),
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_fork_stretch_cycle")
                    )
                    ChipGroupSeparator()
                    PipelineFeatureChip(
                        selected = vPlusConfig.virtualDisplayOnHost,
                        label = stringResource(R.string.moonlight_feat_virtual_display),
                        icon = Icons.Filled.Monitor,
                        onClick = { onUpdateVPlusConfig { it.copy(virtualDisplayOnHost = !it.virtualDisplayOnHost) } },
                        testTag = "moonlight_vplus_vdisplay"
                    )
                    PipelineFeatureChip(
                        selected = vPlusConfig.lowLatencyDecode,
                        label = stringResource(R.string.pipeline_low_lat_decode),
                        icon = Icons.Filled.Speed,
                        onClick = { onUpdateVPlusConfig { it.copy(lowLatencyDecode = !it.lowLatencyDecode) } },
                        testTag = "moonlight_fork_low_latency"
                    )
                    PipelineFeatureChip(
                        selected = vPlusConfig.unlockFps,
                        label = stringResource(R.string.pipeline_unlock_fps),
                        icon = Icons.Filled.PlayArrow,
                        onClick = { onUpdateVPlusConfig { it.copy(unlockFps = !it.unlockFps) } },
                        testTag = "moonlight_fork_unlock_fps"
                    )
                    PipelineFeatureChip(
                        selected = vPlusConfig.fullColorRange,
                        label = stringResource(R.string.pipeline_full_range),
                        icon = Icons.Filled.Tune,
                        onClick = { onUpdateVPlusConfig { it.copy(fullColorRange = !it.fullColorRange) } },
                        testTag = "moonlight_fork_full_range"
                    )
                    PipelineFeatureChip(
                        selected = vPlusConfig.sopsEnabled,
                        label = "SOPS",
                        icon = Icons.Filled.Monitor,
                        onClick = { onUpdateVPlusConfig { it.copy(sopsEnabled = !it.sopsEnabled) } },
                        testTag = "moonlight_fork_sops"
                    )
                    PipelineFeatureChip(
                        selected = vPlusConfig.showStatsOverlay,
                        label = stringResource(R.string.moonlight_feat_stats_hud),
                        icon = Icons.Filled.Tune,
                        onClick = { onUpdateVPlusConfig { it.copy(showStatsOverlay = !it.showStatsOverlay) } },
                        testTag = "moonlight_vplus_stats"
                    )
                }

                // Row 2: Audio Settings Chips (Channels, Bitrate, Buffer, Host Audio, Mute Client, Mic Pass)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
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
                    ChipGroupSeparator()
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
                    ChipGroupSeparator()
                    MoonlightAudioLatency.entries.forEach { lat ->
                        val latLabel = when (lat) {
                            MoonlightAudioLatency.LOW -> stringResource(R.string.pipeline_audio_buf_low)
                            MoonlightAudioLatency.BALANCED -> stringResource(R.string.pipeline_audio_buf_bal)
                            MoonlightAudioLatency.SAFE -> stringResource(R.string.pipeline_audio_buf_safe)
                        }
                        FilterChip(
                            selected = vPlusConfig.audioLatency == lat,
                            onClick = { onUpdateVPlusConfig { it.copy(audioLatency = lat) } },
                            label = {
                                Text(
                                    text = latLabel,
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_audio_lat_${lat.id}")
                        )
                    }
                    ChipGroupSeparator()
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

                // Row 3: Touch Mode + Back Button Action + Stick Deadzone + Controller Fork Features
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MoonlightTouchMode.entries.forEach { touch ->
                        val touchLabel = when (touch) {
                            MoonlightTouchMode.NATIVE_MULTITOUCH -> stringResource(R.string.pipeline_touch_multitouch)
                            MoonlightTouchMode.TRACKPAD -> stringResource(R.string.pipeline_touch_trackpad)
                            MoonlightTouchMode.DIRECT_MOUSE -> stringResource(R.string.pipeline_touch_mouse)
                        }
                        FilterChip(
                            selected = vPlusConfig.touchMode == touch,
                            onClick = { onUpdateVPlusConfig { it.copy(touchMode = touch) } },
                            leadingIcon = if (vPlusConfig.touchMode == touch) {
                                { Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            } else null,
                            label = {
                                Text(
                                    text = touchLabel,
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_touch_${touch.id}")
                        )
                    }
                    ChipGroupSeparator()
                    FilterChip(
                        selected = true,
                        onClick = {
                            val vals = MoonlightBackButtonAction.entries
                            val next = vals[(vals.indexOf(vPlusConfig.backButtonAction) + 1) % vals.size]
                            onUpdateVPlusConfig { it.copy(backButtonAction = next) }
                        },
                        label = {
                            Text(
                                text = "Back · ${vPlusConfig.backButtonAction.label}",
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_fork_back_cycle")
                    )
                    FilterChip(
                        selected = true,
                        onClick = {
                            val idx = STICK_DEADZONE_PRESETS.indexOf(vPlusConfig.stickDeadzonePct)
                            val next = STICK_DEADZONE_PRESETS[if (idx < 0) 1 else (idx + 1) % STICK_DEADZONE_PRESETS.size]
                            onUpdateVPlusConfig { it.copy(stickDeadzonePct = next) }
                        },
                        label = {
                            Text(
                                text = "DZ · ${vPlusConfig.stickDeadzonePct}%",
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_fork_dz_cycle")
                    )
                    ChipGroupSeparator()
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
                    PipelineFeatureChip(
                        selected = vPlusConfig.swapFaceButtons,
                        label = "Swap A/B·X/Y",
                        icon = Icons.Filled.SportsEsports,
                        onClick = { onUpdateVPlusConfig { it.copy(swapFaceButtons = !it.swapFaceButtons) } },
                        testTag = "moonlight_fork_swap_abxy"
                    )
                    PipelineFeatureChip(
                        selected = vPlusConfig.invertScroll,
                        label = "Invert Scroll",
                        icon = Icons.Filled.TouchApp,
                        onClick = { onUpdateVPlusConfig { it.copy(invertScroll = !it.invertScroll) } },
                        testTag = "moonlight_fork_invert_scroll"
                    )
                    PipelineFeatureChip(
                        selected = vPlusConfig.volumeKeysRemote,
                        label = "Vol → Host",
                        icon = Icons.Filled.Headphones,
                        onClick = { onUpdateVPlusConfig { it.copy(volumeKeysRemote = !it.volumeKeysRemote) } },
                        testTag = "moonlight_fork_vol_keys"
                    )
                }

                // Row 4: DDC/CI Brightness Sync + Host Lifecycle / WoL Fork Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                    ChipGroupSeparator()
                    PipelineFeatureChip(
                        selected = vPlusConfig.backgroundPlay,
                        label = stringResource(R.string.moonlight_feat_background_play),
                        icon = Icons.Filled.Headphones,
                        onClick = { onUpdateVPlusConfig { it.copy(backgroundPlay = !it.backgroundPlay) } },
                        testTag = "moonlight_vplus_bg_play"
                    )
                    PipelineFeatureChip(
                        selected = vPlusConfig.wolEnabled,
                        label = "Wake-on-LAN",
                        icon = Icons.Filled.PowerSettingsNew,
                        onClick = { onUpdateVPlusConfig { it.copy(wolEnabled = !it.wolEnabled) } },
                        testTag = "moonlight_fork_wol"
                    )
                    PipelineFeatureChip(
                        selected = vPlusConfig.clipboardSync,
                        label = "Clipboard Sync",
                        icon = Icons.Filled.Tune,
                        onClick = { onUpdateVPlusConfig { it.copy(clipboardSync = !it.clipboardSync) } },
                        testTag = "moonlight_fork_clipboard"
                    )
                    PipelineFeatureChip(
                        selected = vPlusConfig.quitOnDisconnect,
                        label = "Quit on Exit",
                        icon = Icons.Filled.Stop,
                        onClick = { onUpdateVPlusConfig { it.copy(quitOnDisconnect = !it.quitOnDisconnect) } },
                        testTag = "moonlight_fork_quit_on_dc"
                    )
                    ChipGroupSeparator()
                    PipelineEditableChip(
                        selected = showMacEditor || effectiveMac.isNotBlank(),
                        label = if (effectiveMac.isNotBlank()) "MAC · $effectiveMac" else "Host MAC",
                        onClick = { showMacEditor = !showMacEditor },
                        testTag = "moonlight_fork_mac_chip"
                    )
                    PipelineActionChip(
                        label = "Wake PC",
                        icon = Icons.Filled.PowerSettingsNew,
                        enabled = effectiveMac.isNotBlank(),
                        onClick = { onWakeHost(effectiveMac) },
                        testTag = "moonlight_wake_pc_btn"
                    )
                }

                // Inline Host MAC editor toggled from MAC chip
                PipelineInlineFieldEditor(
                    visible = showMacEditor,
                    value = macDraft,
                    onValueChange = { raw ->
                        macDraft = raw.uppercase().take(17)
                        val clean = raw.trim().uppercase()
                        onUpdateVPlusConfig { cfg ->
                            val activeId = cfg.activeSavedHost()?.id
                            val updated = if (activeId != null) {
                                cfg.savedHosts.map { host ->
                                    if (host.id == activeId) host.copy(macAddress = clean) else host
                                }
                            } else {
                                cfg.savedHosts
                            }
                            cfg.copy(hostMacAddress = clean, savedHosts = updated)
                        }
                    },
                    label = "Host MAC",
                    placeholder = "AA:BB:CC:DD:EE:FF",
                    onDone = { showMacEditor = false },
                    testTag = "moonlight_fork_mac_input",
                    doneButtonTestTag = "moonlight_fork_mac_done_btn"
                )

                // DDC/CI Brightness preset & step chips — ONLY shown in Two-Way mode
                AnimatedVisibility(
                    visible = vPlusConfig.brightnessSyncMode == MoonlightBrightnessSyncMode.TWO_WAY,
                    enter = DockMotion.rowEnter,
                    exit = DockMotion.rowExit
                ) {
                    val displayPct = (sessionState.hostBrightnessPct ?: vPlusConfig.syncedBrightnessPct).coerceIn(1, 100)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = true,
                                onClick = { onSetSyncedBrightness(displayPct) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Brightness6,
                                        contentDescription = stringResource(R.string.moonlight_feat_ddc_brightness),
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "$displayPct%",
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("moonlight_ddc_current")
                            )
                            FilterChip(
                                selected = false,
                                enabled = displayPct > 1,
                                onClick = { onSetSyncedBrightness((displayPct - 10).coerceIn(1, 100)) },
                                label = {
                                    Text(
                                        text = "-10%",
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("moonlight_ddc_dec")
                            )
                            FilterChip(
                                selected = false,
                                enabled = displayPct < 100,
                                onClick = { onSetSyncedBrightness((displayPct + 10).coerceIn(1, 100)) },
                                label = {
                                    Text(
                                        text = "+10%",
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("moonlight_ddc_inc")
                            )
                            ChipGroupSeparator()
                            listOf(25, 50, 75, 100).forEach { pct ->
                                FilterChip(
                                    selected = displayPct == pct,
                                    onClick = { onSetSyncedBrightness(pct) },
                                    label = {
                                        Text(
                                            text = "$pct%",
                                            style = MonoTextStyle,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier.testTag("moonlight_ddc_pct_$pct")
                                )
                            }
                        }
                        if (sessionState.brightnessBridgeStatus.isNotBlank()) {
                            Text(
                                text = sessionState.brightnessBridgeStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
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
                            Text(
                                text = "ENet TX:${sessionState.enetPacketsSent} ACK:${sessionState.enetPacketsAcknowledged} FAIL:${sessionState.enetPacketsFailed}",
                                style = MonoTextStyle,
                                color = if (sessionState.enetPacketsFailed > 0L) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = "Input TX:${sessionState.lastInputPacketsSent} FAIL:${sessionState.lastInputPacketsFailed}",
                                style = MonoTextStyle,
                                color = if (sessionState.lastInputPacketsFailed > 0L) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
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
