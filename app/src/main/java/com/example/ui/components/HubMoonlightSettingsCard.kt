package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.moonlight.MoonlightAudioBitrate
import com.example.core.moonlight.MoonlightAudioChannels
import com.example.core.moonlight.MoonlightAudioLatency
import com.example.core.moonlight.MoonlightBackButtonAction
import com.example.core.moonlight.MoonlightBrightnessSyncMode
import com.example.core.moonlight.MoonlightControllerSpoof
import com.example.core.moonlight.MoonlightFramePacingMode
import com.example.core.moonlight.MoonlightHostRoute
import com.example.core.moonlight.MoonlightPreferredCodec
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightTouchMode
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.moonlight.MoonlightVideoStretchMode
import com.example.core.moonlight.SunshineHostProfile
import com.example.ui.icons.filled.Brightness6
import com.example.ui.icons.filled.Computer
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Tune
import com.example.ui.theme.MonoTextStyle
import kotlin.math.roundToInt

private enum class HubMoonlightTab(val label: String) {
    VIDEO("Bitrate & Video"),
    INPUT("Controller & Input"),
    AUDIO_BRIGHT("Brightness & Audio"),
    HOSTS_WOL("Hosts & WoL")
}

/**
 * Hub-exclusive Moonlight settings panel hosting sliders, multi-choice spoof/protocol profiles,
 * verbose feature switches, and full multi-host/Wake-on-LAN management that do not fit compact Stream chips.
 */
@Composable
fun HubMoonlightSettingsCard(
    sunshineHost: String,
    fallbackWireGuardIp: String = "",
    vPlusConfig: MoonlightVPlusConfig,
    sessionState: MoonlightSessionState,
    onUpdateSunshineHost: (String) -> Unit,
    onUpdateVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit,
    onSetSyncedBrightness: (Int) -> Unit,
    onProbeHost: (String) -> Unit,
    onWakeHost: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var activeTab by rememberSaveable { mutableStateOf(HubMoonlightTab.VIDEO) }

    MachinedCard(
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f),
        modifier = modifier.animateContentSize(animationSpec = DockMotion.sizeSpring)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Moonlight Advanced Settings",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "ABR ${vPlusConfig.adaptiveFloorMbps.roundToInt()}–${vPlusConfig.adaptiveCeilingMbps.roundToInt()} Mbps · ${vPlusConfig.controllerSpoof.shortLabel} · DZ ${vPlusConfig.stickDeadzonePct}%",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("hub_moonlight_settings_expand_btn")
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse Moonlight settings" else "Expand Moonlight settings"
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = DockMotion.panelEnter,
                exit = DockMotion.panelExit
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HubMoonlightTab.entries.forEach { tab ->
                            FilterChip(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                label = { Text(tab.label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("hub_moonlight_tab_${tab.name.lowercase()}")
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    when (activeTab) {
                        HubMoonlightTab.VIDEO -> VideoAndBitrateTab(
                            vPlusConfig = vPlusConfig,
                            onUpdateVPlusConfig = onUpdateVPlusConfig
                        )
                        HubMoonlightTab.INPUT -> ControllerAndInputTab(
                            vPlusConfig = vPlusConfig,
                            onUpdateVPlusConfig = onUpdateVPlusConfig
                        )
                        HubMoonlightTab.AUDIO_BRIGHT -> BrightnessAndAudioTab(
                            vPlusConfig = vPlusConfig,
                            sessionState = sessionState,
                            onUpdateVPlusConfig = onUpdateVPlusConfig,
                            onSetSyncedBrightness = onSetSyncedBrightness
                        )
                        HubMoonlightTab.HOSTS_WOL -> HostsAndWolTab(
                            sunshineHost = sunshineHost,
                            fallbackWireGuardIp = fallbackWireGuardIp,
                            vPlusConfig = vPlusConfig,
                            sessionState = sessionState,
                            onUpdateSunshineHost = onUpdateSunshineHost,
                            onUpdateVPlusConfig = onUpdateVPlusConfig,
                            onProbeHost = onProbeHost,
                            onWakeHost = onWakeHost
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoAndBitrateTab(
    vPlusConfig: MoonlightVPlusConfig,
    onUpdateVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingSwitchItem(
            title = "Adaptive Bitrate (ABR)",
            subtitle = "Dynamically scales stream bitrate between floor and ceiling based on packet loss and jitter.",
            checked = vPlusConfig.adaptiveBitrate,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(adaptiveBitrate = v) } },
            testTag = "hub_ml_abr_switch"
        )

        SettingSliderItem(
            title = "ABR Bitrate Floor",
            valueLabel = "${vPlusConfig.adaptiveFloorMbps.roundToInt()} Mbps",
            value = vPlusConfig.adaptiveFloorMbps,
            valueRange = 1f..100f,
            steps = 98,
            enabled = vPlusConfig.adaptiveBitrate,
            onValueChange = { raw ->
                val floor = raw.roundToInt().coerceIn(1, 100).toFloat()
                onUpdateVPlusConfig {
                    it.copy(
                        adaptiveFloorMbps = floor,
                        adaptiveCeilingMbps = maxOf(it.adaptiveCeilingMbps, floor)
                    )
                }
            },
            testTag = "hub_ml_abr_floor_slider"
        )

        SettingSliderItem(
            title = "ABR Bitrate Ceiling",
            valueLabel = "${vPlusConfig.adaptiveCeilingMbps.roundToInt()} Mbps",
            value = vPlusConfig.adaptiveCeilingMbps,
            valueRange = 4f..150f,
            steps = 145,
            enabled = vPlusConfig.adaptiveBitrate,
            onValueChange = { raw ->
                val ceil = raw.roundToInt().coerceIn(4, 150).toFloat()
                onUpdateVPlusConfig {
                    it.copy(
                        adaptiveCeilingMbps = ceil,
                        adaptiveFloorMbps = minOf(it.adaptiveFloorMbps, ceil)
                    )
                }
            },
            testTag = "hub_ml_abr_ceil_slider"
        )

        ChipSelectorRow(
            title = "Video Stretch Mode",
            items = MoonlightVideoStretchMode.entries,
            selected = vPlusConfig.videoStretchMode,
            labelFor = { it.label },
            tagFor = { "hub_ml_stretch_${it.id}" },
            onSelect = { m -> onUpdateVPlusConfig { it.copy(videoStretchMode = m) } }
        )

        ChipSelectorRow(
            title = "Frame Pacing",
            items = MoonlightFramePacingMode.entries,
            selected = vPlusConfig.framePacing,
            labelFor = { it.label },
            tagFor = { "hub_ml_pacing_${it.id}" },
            onSelect = { p -> onUpdateVPlusConfig { it.copy(framePacing = p) } }
        )

        ChipSelectorRow(
            title = "Preferred Codec",
            items = MoonlightPreferredCodec.entries,
            selected = vPlusConfig.preferredCodec,
            labelFor = { it.label },
            tagFor = { "hub_ml_codec_${it.id}" },
            onSelect = { c -> onUpdateVPlusConfig { it.copy(preferredCodec = c) } }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        SettingSwitchItem(
            title = "Low-Latency MediaCodec Decode",
            subtitle = "Use Android low-latency hardware decoder flags (Artemis/Noir parity).",
            checked = vPlusConfig.lowLatencyDecode,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(lowLatencyDecode = v) } },
            testTag = "hub_ml_low_lat_decode"
        )
        SettingSwitchItem(
            title = "Unlock FPS Cap",
            subtitle = "Disable decoder frame-pacing cap on high-refresh displays (90–144 Hz).",
            checked = vPlusConfig.unlockFps,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(unlockFps = v) } },
            testTag = "hub_ml_unlock_fps"
        )
        SettingSwitchItem(
            title = "Full Color Range (0–255)",
            subtitle = "Prevent crushed blacks or washed highlights when host outputs Full RGB.",
            checked = vPlusConfig.fullColorRange,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(fullColorRange = v) } },
            testTag = "hub_ml_full_range"
        )
        SettingSwitchItem(
            title = "Optimize Game Settings (SOPS)",
            subtitle = "Let Sunshine/Apollo match host resolution and display settings at launch.",
            checked = vPlusConfig.sopsEnabled,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(sopsEnabled = v) } },
            testTag = "hub_ml_sops"
        )
        SettingSwitchItem(
            title = "Virtual Display on Host (Apollo)",
            subtitle = "Create a headless host display sized cleanly to this device's resolution.",
            checked = vPlusConfig.virtualDisplayOnHost,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(virtualDisplayOnHost = v) } },
            testTag = "hub_ml_vdisplay"
        )
        SettingSwitchItem(
            title = "HDR 10-bit Streaming",
            subtitle = "Request 10-bit HEVC/AV1 HDR pipeline when host monitor supports HDR.",
            checked = vPlusConfig.hdrEnabled,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(hdrEnabled = v) } },
            testTag = "hub_ml_hdr"
        )
        SettingSwitchItem(
            title = "YUV 4:4:4 Chroma",
            subtitle = "Sharper desktop text and UI edges at the cost of extra decoder bandwidth.",
            checked = vPlusConfig.chroma444,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(chroma444 = v) } },
            testTag = "hub_ml_chroma444"
        )
        SettingSwitchItem(
            title = "Stats HUD Overlay",
            subtitle = "Show FPS, bitrate, packet drops, jitter, and RTT sparkline while streaming.",
            checked = vPlusConfig.showStatsOverlay,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(showStatsOverlay = v) } },
            testTag = "hub_ml_stats_hud"
        )
    }
}

@Composable
private fun ControllerAndInputTab(
    vPlusConfig: MoonlightVPlusConfig,
    onUpdateVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChipSelectorRow(
            title = "Controller Spoof Profile (Host ViGEm)",
            items = MoonlightControllerSpoof.entries,
            selected = vPlusConfig.controllerSpoof,
            labelFor = { it.label },
            tagFor = { "hub_ml_spoof_${it.id}" },
            onSelect = { spoof -> onUpdateVPlusConfig { it.copy(controllerSpoof = spoof) } }
        )

        SettingSliderItem(
            title = "Analog Stick Deadzone",
            valueLabel = "${vPlusConfig.stickDeadzonePct}%",
            value = vPlusConfig.stickDeadzonePct.toFloat(),
            valueRange = 0f..30f,
            steps = 29,
            onValueChange = { raw ->
                val pct = raw.roundToInt().coerceIn(0, 30)
                onUpdateVPlusConfig { it.copy(stickDeadzonePct = pct) }
            },
            testTag = "hub_ml_deadzone_slider"
        )

        ChipSelectorRow(
            title = "Touchscreen Input Mode",
            items = MoonlightTouchMode.entries,
            selected = vPlusConfig.touchMode,
            labelFor = { it.label },
            tagFor = { "hub_ml_touch_${it.id}" },
            onSelect = { t -> onUpdateVPlusConfig { it.copy(touchMode = t) } }
        )

        ChipSelectorRow(
            title = "Fullscreen Back Button Action",
            items = MoonlightBackButtonAction.entries,
            selected = vPlusConfig.backButtonAction,
            labelFor = { it.label },
            tagFor = { "hub_ml_back_${it.id}" },
            onSelect = { b -> onUpdateVPlusConfig { it.copy(backButtonAction = b) } }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        SettingSwitchItem(
            title = "Controller Rumble & Haptics",
            subtitle = "Forward host game vibration feedback to this device's actuators.",
            checked = vPlusConfig.rumbleEnabled,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(rumbleEnabled = v) } },
            testTag = "hub_ml_rumble"
        )
        SettingSwitchItem(
            title = "Gyro Aiming",
            subtitle = "Translate device IMU motion into right-stick / mouse aiming deltas.",
            checked = vPlusConfig.gyroAimEnabled,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(gyroAimEnabled = v) } },
            testTag = "hub_ml_gyro"
        )
        SettingSwitchItem(
            title = "Swap A/B & X/Y Face Buttons",
            subtitle = "Use Nintendo face button positions when mapping Xbox/PlayStation controllers.",
            checked = vPlusConfig.swapFaceButtons,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(swapFaceButtons = v) } },
            testTag = "hub_ml_swap_abxy"
        )
        SettingSwitchItem(
            title = "Invert Mouse Wheel Scroll",
            subtitle = "Reverse vertical scroll direction in Trackpad and Direct Mouse modes.",
            checked = vPlusConfig.invertScroll,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(invertScroll = v) } },
            testTag = "hub_ml_invert_scroll"
        )
        SettingSwitchItem(
            title = "Forward Volume Keys to Host",
            subtitle = "Send hardware Volume Up/Down presses to the remote PC instead of local volume.",
            checked = vPlusConfig.volumeKeysRemote,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(volumeKeysRemote = v) } },
            testTag = "hub_ml_volume_remote"
        )
        SettingSwitchItem(
            title = "Host ↔ Client Clipboard Sync",
            subtitle = "Sync copied text automatically when launching or resuming a Moonlight session.",
            checked = vPlusConfig.clipboardSync,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(clipboardSync = v) } },
            testTag = "hub_ml_clipboard_sync"
        )
    }
}

@Composable
private fun BrightnessAndAudioTab(
    vPlusConfig: MoonlightVPlusConfig,
    sessionState: MoonlightSessionState,
    onUpdateVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit,
    onSetSyncedBrightness: (Int) -> Unit
) {
    val activePct = (sessionState.hostBrightnessPct ?: vPlusConfig.syncedBrightnessPct).coerceIn(1, 100)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChipSelectorRow(
            title = "DDC/CI Host Monitor Brightness Sync",
            items = MoonlightBrightnessSyncMode.entries,
            selected = vPlusConfig.brightnessSyncMode,
            labelFor = { it.label },
            tagFor = { "hub_ml_ddc_${it.id}" },
            onSelect = { m -> onUpdateVPlusConfig { it.copy(brightnessSyncMode = m) } }
        )

        SettingSliderItem(
            title = "Target Synced Brightness",
            valueLabel = "$activePct%",
            value = activePct.toFloat(),
            valueRange = 1f..100f,
            steps = 98,
            enabled = vPlusConfig.brightnessSyncMode != MoonlightBrightnessSyncMode.OFF,
            onValueChange = { raw -> onSetSyncedBrightness(raw.roundToInt().coerceIn(1, 100)) },
            testTag = "hub_ml_brightness_slider"
        )

        if (sessionState.brightnessBridgeStatus.isNotBlank()) {
            Text(
                text = sessionState.brightnessBridgeStatus,
                style = MonoTextStyle,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        ChipSelectorRow(
            title = "Audio Channels",
            items = MoonlightAudioChannels.entries,
            selected = vPlusConfig.audioChannels,
            labelFor = { it.label },
            tagFor = { "hub_ml_audio_ch_${it.id}" },
            onSelect = { ch -> onUpdateVPlusConfig { it.copy(audioChannels = ch) } }
        )

        ChipSelectorRow(
            title = "Opus Audio Bitrate",
            items = MoonlightAudioBitrate.entries,
            selected = vPlusConfig.audioBitrate,
            labelFor = { it.label },
            tagFor = { "hub_ml_audio_br_${it.id}" },
            onSelect = { br -> onUpdateVPlusConfig { it.copy(audioBitrate = br) } }
        )

        ChipSelectorRow(
            title = "Audio Buffer Latency",
            items = MoonlightAudioLatency.entries,
            selected = vPlusConfig.audioLatency,
            labelFor = { it.label },
            tagFor = { "hub_ml_audio_lat_${it.id}" },
            onSelect = { lat -> onUpdateVPlusConfig { it.copy(audioLatency = lat) } }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        SettingSwitchItem(
            title = "Background Play",
            subtitle = "Keep Moonlight audio & session foreground service active when switching apps.",
            checked = vPlusConfig.backgroundPlay,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(backgroundPlay = v) } },
            testTag = "hub_ml_bg_play"
        )
        SettingSwitchItem(
            title = "Play Audio on Host PC",
            subtitle = "Leave sound playing out of the Windows host speakers while streaming.",
            checked = vPlusConfig.playAudioOnHost,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(playAudioOnHost = v) } },
            testTag = "hub_ml_host_audio"
        )
        SettingSwitchItem(
            title = "Mute Client Audio",
            subtitle = "Use DockLink strictly as a remote display/gamepad without local audio.",
            checked = vPlusConfig.muteClientAudio,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(muteClientAudio = v) } },
            testTag = "hub_ml_mute_client"
        )
        SettingSwitchItem(
            title = "Microphone Passthrough",
            subtitle = "Forward Android microphone input to host virtual mic (Artemis/Apollo).",
            checked = vPlusConfig.micPassthrough,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(micPassthrough = v) } },
            testTag = "hub_ml_mic_pass"
        )
        SettingSwitchItem(
            title = "Quit Remote App on Disconnect",
            subtitle = "Automatically send /cancel to end the running Sunshine app when disconnecting.",
            checked = vPlusConfig.quitOnDisconnect,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(quitOnDisconnect = v) } },
            testTag = "hub_ml_quit_on_dc"
        )
    }
}

@Composable
private fun HostsAndWolTab(
    sunshineHost: String,
    fallbackWireGuardIp: String,
    vPlusConfig: MoonlightVPlusConfig,
    sessionState: MoonlightSessionState,
    onUpdateSunshineHost: (String) -> Unit,
    onUpdateVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit,
    onProbeHost: (String) -> Unit,
    onWakeHost: (String) -> Unit
) {
    val activeSaved = vPlusConfig.activeSavedHost()
    var nameDraft by remember(activeSaved?.id, activeSaved?.name) { mutableStateOf(activeSaved?.name.orEmpty()) }
    var lanDraft by remember(sunshineHost, activeSaved?.id) { mutableStateOf(sunshineHost) }
    var tailnetDraft by remember(vPlusConfig.tailnetHost, activeSaved?.id) { mutableStateOf(vPlusConfig.tailnetHost) }
    var wgDraft by remember(vPlusConfig.wireguardHost, activeSaved?.id) { mutableStateOf(vPlusConfig.wireguardHost) }
    var macDraft by remember(vPlusConfig.hostMacAddress, activeSaved?.id) { mutableStateOf(vPlusConfig.hostMacAddress) }

    var showNewHostForm by rememberSaveable { mutableStateOf(false) }
    var newName by rememberSaveable { mutableStateOf("") }
    var newLan by rememberSaveable { mutableStateOf("") }
    var newTailnet by rememberSaveable { mutableStateOf("") }
    var newWg by rememberSaveable { mutableStateOf("") }
    var newMac by rememberSaveable { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChipSelectorRow(
            title = "Host Transport Route",
            items = MoonlightHostRoute.entries,
            selected = vPlusConfig.hostRoute,
            labelFor = { it.label },
            tagFor = { "hub_ml_route_${it.id}" },
            onSelect = { r -> onUpdateVPlusConfig { it.copy(hostRoute = r) } }
        )

        OutlinedTextField(
            value = nameDraft,
            onValueChange = { raw ->
                nameDraft = raw.take(32)
                val id = activeSaved?.id ?: return@OutlinedTextField
                onUpdateVPlusConfig { cfg ->
                    cfg.copy(savedHosts = cfg.savedHosts.map { if (it.id == id) it.copy(name = raw.trim()) else it })
                }
            },
            label = { Text("Active PC Label") },
            placeholder = { Text("Gaming Rig / Office PC") },
            singleLine = true,
            textStyle = MonoTextStyle,
            modifier = Modifier.fillMaxWidth().testTag("hub_ml_host_name_input")
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = lanDraft,
                onValueChange = { raw ->
                    lanDraft = raw
                    onUpdateSunshineHost(raw)
                    val clean = raw.trim()
                    val id = activeSaved?.id ?: return@OutlinedTextField
                    onUpdateVPlusConfig { cfg ->
                        cfg.copy(savedHosts = cfg.savedHosts.map { if (it.id == id) it.copy(lanHost = clean, isPaired = false) else it })
                    }
                },
                label = { Text("LAN IP") },
                placeholder = { Text("192.168.1.50") },
                singleLine = true,
                textStyle = MonoTextStyle,
                modifier = Modifier.weight(1f).testTag("hub_ml_lan_input")
            )
            OutlinedTextField(
                value = tailnetDraft,
                onValueChange = { raw ->
                    tailnetDraft = raw
                    val clean = raw.trim()
                    onUpdateVPlusConfig { cfg ->
                        val id = cfg.activeSavedHost()?.id
                        val updated = if (id != null) {
                            cfg.savedHosts.map { if (it.id == id) it.copy(tailnetHost = clean, isPaired = false) else it }
                        } else cfg.savedHosts
                        cfg.copy(tailnetHost = clean, savedHosts = updated)
                    }
                },
                label = { Text("Tailnet IP") },
                placeholder = { Text("100.x.y.z") },
                singleLine = true,
                textStyle = MonoTextStyle,
                modifier = Modifier.weight(1f).testTag("hub_ml_tailnet_input")
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = wgDraft,
                onValueChange = { raw ->
                    wgDraft = raw
                    val clean = raw.trim()
                    onUpdateVPlusConfig { cfg ->
                        val id = cfg.activeSavedHost()?.id
                        val updated = if (id != null) {
                            cfg.savedHosts.map { if (it.id == id) it.copy(wireguardHost = clean, isPaired = false) else it }
                        } else cfg.savedHosts
                        cfg.copy(wireguardHost = clean, savedHosts = updated)
                    }
                },
                label = { Text("WireGuard IP") },
                placeholder = { Text(fallbackWireGuardIp.ifBlank { "10.66.66.2" }) },
                singleLine = true,
                textStyle = MonoTextStyle,
                modifier = Modifier.weight(1f).testTag("hub_ml_wg_input")
            )
            OutlinedTextField(
                value = macDraft,
                onValueChange = { raw ->
                    macDraft = raw.uppercase().take(17)
                    val clean = raw.trim().uppercase()
                    onUpdateVPlusConfig { cfg ->
                        val id = cfg.activeSavedHost()?.id
                        val updated = if (id != null) {
                            cfg.savedHosts.map { if (it.id == id) it.copy(macAddress = clean) else it }
                        } else cfg.savedHosts
                        cfg.copy(hostMacAddress = clean, savedHosts = updated)
                    }
                },
                label = { Text("Host MAC (WoL)") },
                placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                singleLine = true,
                textStyle = MonoTextStyle,
                modifier = Modifier.weight(1f).testTag("hub_ml_mac_input")
            )
        }

        SettingSwitchItem(
            title = "Auto-Wake on Stream Start",
            subtitle = "Send a Wake-on-LAN UDP magic packet automatically before connecting.",
            checked = vPlusConfig.wolEnabled,
            onCheckedChange = { v -> onUpdateVPlusConfig { it.copy(wolEnabled = v) } },
            testTag = "hub_ml_wol_switch"
        )

        val effectiveWg = wgDraft.ifBlank { fallbackWireGuardIp }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = {
                    val target = vPlusConfig.hostRoute.resolveEndpoint(lanDraft, tailnetDraft, effectiveWg)
                    if (target.isNotBlank()) onProbeHost(target)
                },
                enabled = !sessionState.isQueryingHost && (lanDraft.isNotBlank() || tailnetDraft.isNotBlank() || effectiveWg.isNotBlank()),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hub_ml_ping_host_btn")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ping Host", maxLines = 1)
            }
            OutlinedButton(
                onClick = { onWakeHost(macDraft) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hub_ml_wake_pc_btn")
            ) {
                Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Wake PC", maxLines = 1)
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SAVED SUNSHINE HOSTS (${vPlusConfig.savedHosts.size})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = { showNewHostForm = !showNewHostForm },
                modifier = Modifier.heightIn(min = 48.dp).testTag("hub_ml_add_host_toggle")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (showNewHostForm) "Close" else "Add Host")
            }
        }

        AnimatedVisibility(visible = showNewHostForm, enter = DockMotion.rowEnter, exit = DockMotion.rowExit) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it.take(32) },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newLan,
                        onValueChange = { newLan = it },
                        label = { Text("LAN IP") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = newTailnet,
                        onValueChange = { newTailnet = it },
                        label = { Text("Tailnet IP") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newWg,
                        onValueChange = { newWg = it },
                        label = { Text("WireGuard IP") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newMac,
                        onValueChange = { newMac = it.uppercase().take(17) },
                        label = { Text("MAC") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = {
                        val cLan = newLan.trim()
                        val cTail = newTailnet.trim()
                        val cWg = newWg.trim()
                        if (cLan.isNotBlank() || cTail.isNotBlank() || cWg.isNotBlank()) {
                            val profile = SunshineHostProfile(
                                id = "host_${System.currentTimeMillis()}",
                                name = newName.trim().ifBlank { cLan.ifBlank { cTail.ifBlank { cWg } } },
                                lanHost = cLan,
                                tailnetHost = cTail,
                                wireguardHost = cWg,
                                macAddress = newMac.trim().uppercase()
                            )
                            onUpdateVPlusConfig { cfg ->
                                cfg.copy(
                                    savedHosts = cfg.savedHosts + profile,
                                    activeHostId = profile.id,
                                    tailnetHost = profile.tailnetHost,
                                    wireguardHost = profile.wireguardHost,
                                    hostMacAddress = profile.macAddress
                                )
                            }
                            if (cLan.isNotBlank()) onUpdateSunshineHost(cLan)
                            newName = ""
                            newLan = ""
                            newTailnet = ""
                            newWg = ""
                            newMac = ""
                            showNewHostForm = false
                        }
                    },
                    enabled = newLan.isNotBlank() || newTailnet.isNotBlank() || newWg.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("hub_ml_save_new_host_btn")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save PC Profile")
                }
            }
        }

        vPlusConfig.savedHosts.forEach { host ->
            val isSelected = host.id == activeSaved?.id
            Surface(
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                else MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(
                    1.dp,
                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(host.displayLabel(), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = listOfNotNull(
                                host.lanHost.takeIf { it.isNotBlank() },
                                host.tailnetHost.takeIf { it.isNotBlank() },
                                host.wireguardHost.takeIf { it.isNotBlank() },
                                host.macAddress.takeIf { it.isNotBlank() }
                            ).joinToString(" · ").ifBlank { "No endpoint set" },
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isSelected) {
                            TextButton(
                                onClick = {
                                    onUpdateVPlusConfig { cfg ->
                                        cfg.copy(
                                            activeHostId = host.id,
                                            tailnetHost = host.tailnetHost,
                                            wireguardHost = host.wireguardHost,
                                            hostMacAddress = host.macAddress
                                        )
                                    }
                                    if (host.lanHost.isNotBlank()) onUpdateSunshineHost(host.lanHost)
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Use")
                            }
                        } else {
                            TelemetryPill(label = "ACTIVE", dotColor = MaterialTheme.colorScheme.secondary)
                        }
                        if (vPlusConfig.savedHosts.size > 1) {
                            IconButton(
                                onClick = {
                                    val remaining = vPlusConfig.savedHosts.filterNot { it.id == host.id }
                                    val next = remaining.firstOrNull()
                                    onUpdateVPlusConfig { cfg ->
                                        cfg.copy(
                                            savedHosts = remaining,
                                            activeHostId = if (isSelected) next?.id.orEmpty() else cfg.activeHostId,
                                            tailnetHost = if (isSelected) next?.tailnetHost.orEmpty() else cfg.tailnetHost,
                                            wireguardHost = if (isSelected) next?.wireguardHost.orEmpty() else cfg.wireguardHost,
                                            hostMacAddress = if (isSelected) next?.macAddress.orEmpty() else cfg.hostMacAddress
                                        )
                                    }
                                    if (isSelected && next != null && next.lanHost.isNotBlank()) {
                                        onUpdateSunshineHost(next.lanHost)
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete host", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> ChipSelectorRow(
    title: String,
    items: List<T>,
    selected: T,
    labelFor: (T) -> String,
    tagFor: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.forEach { item ->
                FilterChip(
                    selected = item == selected,
                    onClick = { onSelect(item) },
                    label = { Text(labelFor(item), style = MonoTextStyle, maxLines = 1, softWrap = false) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag(tagFor(item))
                )
            }
        }
    }
}

@Composable
private fun SettingSliderItem(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
    testTag: String,
    enabled: Boolean = true
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueLabel,
                style = MonoTextStyle,
                color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().testTag(testTag)
        )
    }
}

@Composable
private fun SettingSwitchItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
