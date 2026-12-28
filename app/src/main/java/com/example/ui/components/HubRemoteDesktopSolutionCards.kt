package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.RemoteMode
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.FeatureModulesState
import com.example.core.remotedesktop.ExtraRemoteConfig
import com.example.core.remotedesktop.ExtraRemoteProtocol
import com.example.core.remotedesktop.ExtraRemoteRoute
import com.example.core.remotedesktop.ExtraRemoteState
import com.example.core.remotedesktop.SteamAudioChannels
import com.example.core.remotedesktop.SteamStreamQuality
import com.example.core.steam.SteamLinkSessionState
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.Monitor
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.theme.MonoTextStyle

/**
 * Canonical ordering of all 10 PC Remote Desktop solutions.
 * Default ON: Moonlight, Windows RD, Chrome RD, Steam Link.
 * Default OFF: VNC, RustDesk, Xpra, Selkies, NoMachine, Deskflow.
 */
val REMOTE_DESKTOP_SOLUTIONS: List<RemoteMode> = listOf(
    RemoteMode.MOONLIGHT,
    RemoteMode.RDP,
    RemoteMode.CHROME_REMOTE,
    RemoteMode.STEAM_REMOTE,
    RemoteMode.VNC,
    RemoteMode.RUSTDESK,
    RemoteMode.XPRA,
    RemoteMode.SELKIES,
    RemoteMode.NOMACHINE,
    RemoteMode.DESKFLOW
)

fun isRemoteDesktopModeEnabled(
    mode: RemoteMode,
    featureModulesState: FeatureModulesState,
    extraRemoteConfig: ExtraRemoteConfig
): Boolean = when (mode) {
    RemoteMode.MOONLIGHT -> featureModulesState.moonlight.isReady
    RemoteMode.RDP -> featureModulesState.freerdp.isReady
    RemoteMode.VNC -> featureModulesState.vnc.isReady
    RemoteMode.CHROME_REMOTE -> RemoteMode.CHROME_REMOTE.id !in extraRemoteConfig.disabledProtocols
    else -> {
        val proto = mode.toExtraRemoteProtocolOrNull()
        proto == null || !extraRemoteConfig.isProtocolDisabled(proto)
    }
}

fun shortRemoteSolutionLabel(mode: RemoteMode): String = when (mode) {
    RemoteMode.MOONLIGHT -> "Moonlight"
    RemoteMode.RDP -> "Windows RD"
    RemoteMode.CHROME_REMOTE -> "Chrome RD"
    RemoteMode.STEAM_REMOTE -> "Steam Link"
    RemoteMode.VNC -> "VNC"
    RemoteMode.RUSTDESK -> "RustDesk"
    RemoteMode.XPRA -> "Xpra"
    RemoteMode.SELKIES -> "Selkies"
    RemoteMode.NOMACHINE -> "NoMachine"
    RemoteMode.DESKFLOW -> "Deskflow"
    else -> mode.title
}

private enum class SolutionCardTab(val labelRes: Int) {
    VIDEO(R.string.hub_tab_video),
    INPUT(R.string.hub_tab_input),
    AUDIO(R.string.hub_tab_audio),
    HOST(R.string.hub_tab_host)
}

@Composable
fun HubSettingsToggleButton(
    expanded: Boolean,
    onClick: () -> Unit,
    testTag: String,
    label: String = stringResource(R.string.nav_settings),
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(text = label, maxLines = 1, softWrap = false)
    }
}

@Composable
fun HubRemoteDesktopSolutionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingPill: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailingPill?.invoke()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemoteDesktopSolutionsStrip(
    featureModulesState: FeatureModulesState,
    extraRemoteConfig: ExtraRemoteConfig,
    onToggleSolution: (RemoteMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val enabledCount = REMOTE_DESKTOP_SOLUTIONS.count {
        isRemoteDesktopModeEnabled(it, featureModulesState, extraRemoteConfig)
    }
    MachinedCard(
        borderColor = MaterialTheme.colorScheme.outlineVariant,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Active Solutions",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            TelemetryPill(
                label = "$enabledCount / ${REMOTE_DESKTOP_SOLUTIONS.size} ON",
                dotColor = if (enabledCount > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
            )
        }
        Text(
            text = "Toggle solutions on or off. Turned-off solutions hide their config tiles everywhere.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy((-6).dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            REMOTE_DESKTOP_SOLUTIONS.forEach { mode ->
                val enabled = isRemoteDesktopModeEnabled(mode, featureModulesState, extraRemoteConfig)
                FilterChip(
                    selected = enabled,
                    onClick = { onToggleSolution(mode) },
                    label = {
                        Text(
                            text = shortRemoteSolutionLabel(mode),
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("rd_solution_toggle_${mode.id}")
                )
            }
        }
    }
}

@Composable
fun HubChromeRemoteSettingsCard(
    config: ExtraRemoteConfig,
    onUpdateConfig: ((ExtraRemoteConfig) -> ExtraRemoteConfig) -> Unit,
    onOpenAppOrBrowser: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onOpenStore: () -> Unit,
    onDisable: () -> Unit,
    setupOnlyMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var activeTabName by rememberSaveable { mutableStateOf(SolutionCardTab.HOST.name) }
    val activeTab = SolutionCardTab.entries.firstOrNull { it.name == activeTabName } ?: SolutionCardTab.HOST
    var showPin by rememberSaveable { mutableStateOf(false) }

    MachinedCard(
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
        modifier = modifier.animateContentSize(animationSpec = DockMotion.sizeSpring)
    ) {
        val chromeRoutingLabel = if (config.chromeRemoteRouting == ClientRoutingPreference.EXTERNAL_APP) {
            "Chrome RD #"
        } else {
            "Chrome RD $"
        }
        HubRemoteDesktopSolutionHeader(
            icon = Icons.Filled.Language,
            title = "Chrome Remote Desktop",
            subtitle = "$chromeRoutingLabel · Web & Companion App",
            trailingPill = {
                TelemetryPill(label = "ON", dotColor = MaterialTheme.colorScheme.secondary)
            }
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PipelineRoutingChips(
                selected = config.chromeRemoteRouting,
                onSelect = { pref -> onUpdateConfig { it.copy(chromeRemoteRouting = pref) } },
                testTagPrefix = "chrome_rd_routing",
                embeddedLabel = "Chrome RD $",
                externalLabel = "Chrome RD #",
                hasEmbedded = true,
                hasExternal = true
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onOpenAppOrBrowser,
                modifier = Modifier.heightIn(min = 48.dp).testTag("chrome_rd_launch_btn")
            ) {
                Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (setupOnlyMode) "Open in Stream" else "Open", fontWeight = FontWeight.Bold, maxLines = 1)
            }
            if (!setupOnlyMode) {
                FilledTonalButton(
                    onClick = onOpenInBrowser,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("chrome_rd_web_btn")
                ) {
                    Icon(Icons.Filled.Language, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Web", maxLines = 1)
                }
            }
            HubSettingsToggleButton(
                expanded = expanded,
                onClick = { expanded = !expanded },
                testTag = "hub_chrome_rd_toggle_btn"
            )
        }

        AnimatedVisibility(visible = expanded, enter = DockMotion.panelEnter, exit = DockMotion.panelExit) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SolutionTabRow(activeTab = activeTab, onSelect = { activeTabName = it.name }, testTagPrefix = "chrome_rd_tab")

                when (activeTab) {
                    SolutionCardTab.VIDEO -> {
                        SettingToggleChip(
                            label = "Full-Screen Viewport",
                            selected = config.chromeRemoteFullScreen,
                            onToggle = { v -> onUpdateConfig { it.copy(chromeRemoteFullScreen = v) } },
                            testTag = "chrome_rd_fullscreen_toggle"
                        )
                    }
                    SolutionCardTab.INPUT -> {
                        SettingToggleChip(
                            label = "Clipboard Sync",
                            selected = config.chromeRemoteClipboardSync,
                            onToggle = { v -> onUpdateConfig { it.copy(chromeRemoteClipboardSync = v) } },
                            testTag = "chrome_rd_clipboard_toggle"
                        )
                    }
                    SolutionCardTab.AUDIO -> {
                        SettingToggleChip(
                            label = "Forward Remote Audio",
                            selected = config.chromeRemoteAudio,
                            onToggle = { v -> onUpdateConfig { it.copy(chromeRemoteAudio = v) } },
                            testTag = "chrome_rd_audio_toggle"
                        )
                    }
                    SolutionCardTab.HOST -> {
                        OutlinedTextField(
                            value = config.chromeRemoteWebUrl,
                            onValueChange = { v -> onUpdateConfig { it.copy(chromeRemoteWebUrl = v) } },
                            label = { Text("Access URL") },
                            singleLine = true,
                            textStyle = MonoTextStyle,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = config.chromeRemotePin,
                            onValueChange = { v -> onUpdateConfig { it.copy(chromeRemotePin = v) } },
                            label = { Text("Saved Access PIN (optional)") },
                            singleLine = true,
                            visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                TextButton(onClick = { showPin = !showPin }) {
                                    Text(if (showPin) "Hide" else "Show")
                                }
                            },
                            textStyle = MonoTextStyle,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenStore,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("chrome_rd_store_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Get App", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onDisable,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chrome_rd_disable_btn")
                    ) {
                        Icon(Icons.Filled.Close, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Disable", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun HubSteamLinkSettingsCard(
    config: ExtraRemoteConfig,
    state: ExtraRemoteState,
    steamLinkState: SteamLinkSessionState = SteamLinkSessionState(),
    steamLinkInstalled: Boolean,
    fallbackLanIp: String,
    fallbackTailnetIp: String,
    fallbackWireGuardIp: String,
    onUpdateConfig: ((ExtraRemoteConfig) -> ExtraRemoteConfig) -> Unit,
    onProbe: () -> Unit,
    onDiscoverSteamHosts: () -> Unit = onProbe,
    onPairSteamHost: (String) -> Unit = {},
    onConnectSteamClient: (String, String) -> Unit = { _, _ -> },
    onDisconnectSteamClient: () -> Unit = {},
    onOpenExternalApp: () -> Unit,
    onEmbedInStream: () -> Unit,
    onDisable: () -> Unit,
    setupOnlyMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var activeTabName by rememberSaveable { mutableStateOf(SolutionCardTab.VIDEO.name) }
    val activeTab = SolutionCardTab.entries.firstOrNull { it.name == activeTabName } ?: SolutionCardTab.VIDEO
    val summary = config.buildEndpointSummary(ExtraRemoteProtocol.STEAM_REMOTE, fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp)
    val resolvedHost = config.resolveHost(fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp)
        .ifBlank { steamLinkState.discoveredHosts.firstOrNull()?.host.orEmpty() }
    val isStreaming = steamLinkState.isStreaming
    val isLive = isStreaming || steamLinkState.isConnected

    MachinedCard(
        borderColor = if (isLive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f),
        modifier = modifier.animateContentSize(animationSpec = DockMotion.sizeSpring)
    ) {
        HubRemoteDesktopSolutionHeader(
            icon = Icons.Filled.SportsEsports,
            title = "Steam Link Client",
            subtitle = if (isLive) {
                "${steamLinkState.activeHostName} · ${steamLinkState.rttMs.toInt()}ms · TX ${steamLinkState.packetsSent} ACK ${steamLinkState.packetsAcknowledged} FAIL ${steamLinkState.packetsFailed}"
            } else {
                "${config.steamQuality.label} · $summary"
            },
            trailingPill = {
                val label = when {
                    isStreaming -> "STREAM ${steamLinkState.rttMs.toInt()}ms"
                    steamLinkState.isConnected -> "CTRL ${steamLinkState.rttMs.toInt()}ms"
                    steamLinkState.discoveredHosts.isNotEmpty() -> "${steamLinkState.discoveredHosts.size} HOST"
                    state.activeProtocol == ExtraRemoteProtocol.STEAM_REMOTE && state.isReachable -> "${state.latencyMs ?: 0}ms"
                    steamLinkInstalled -> "CLIENT"
                    else -> "ON"
                }
                TelemetryPill(label = label, dotColor = MaterialTheme.colorScheme.secondary)
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PipelineRoutingChips(
                selected = config.routingFor(ExtraRemoteProtocol.STEAM_REMOTE),
                onSelect = { pref -> onUpdateConfig { it.withRoutingFor(ExtraRemoteProtocol.STEAM_REMOTE, pref) } },
                testTagPrefix = "steam_link_routing",
                embeddedLabel = "Steam Link $",
                externalLabel = "Steam Link #",
                hasEmbedded = true,
                hasExternal = true
            )
        }

        if (steamLinkState.activePairPin != null) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().testTag("steam_hub_pin_banner")
            ) {
                Text(
                    text = "PIN ${steamLinkState.activePairPin} — Enter in Steam -> Settings -> Remote Play",
                    style = MonoTextStyle,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        } else if (!steamLinkState.error.isNullOrBlank() && !expanded) {
            Text(
                text = steamLinkState.error.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!setupOnlyMode) {
                if (isLive) {
                    OutlinedButton(
                        onClick = onDisconnectSteamClient,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("steam_client_disconnect_btn")
                    ) {
                        Icon(Icons.Filled.Close, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Disconnect", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                } else {
                    Button(
                        onClick = { onConnectSteamClient(resolvedHost, config.steamAppId) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("steam_client_connect_btn")
                    ) {
                        Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (config.steamAppId.isNotBlank()) "Play #${config.steamAppId}" else "Connect",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            } else {
                Button(
                    onClick = onEmbedInStream,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("steam_embed_stream_btn")
                ) {
                    Icon(Icons.Filled.SportsEsports, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Open in Stream", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            FilledTonalButton(
                onClick = { onPairSteamHost(resolvedHost) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("steam_client_quick_pair_btn")
            ) {
                if (steamLinkState.isPairing) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Check, null, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = steamLinkState.activePairPin?.let { "PIN $it" } ?: "Pair PIN",
                    maxLines = 1
                )
            }
            FilledTonalButton(
                onClick = onDiscoverSteamHosts,
                enabled = !steamLinkState.isDiscovering,
                modifier = Modifier.heightIn(min = 48.dp).testTag("steam_client_discover_btn")
            ) {
                if (steamLinkState.isDiscovering) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(4.dp))
                Text("Scan", maxLines = 1)
            }
            if (!setupOnlyMode) {
                FilledTonalButton(
                    onClick = onEmbedInStream,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("steam_embed_stream_btn")
                ) {
                    Icon(Icons.Filled.SportsEsports, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Moonlight", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onOpenExternalApp,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("steam_open_app_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (steamLinkInstalled) "App" else "Get", maxLines = 1)
                }
            }
            HubSettingsToggleButton(
                expanded = expanded,
                onClick = { expanded = !expanded },
                testTag = "hub_steam_link_toggle_btn"
            )
        }

        if (steamLinkState.discoveredHosts.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                steamLinkState.discoveredHosts.forEach { discovered ->
                    FilterChip(
                        selected = discovered.host.equals(resolvedHost, ignoreCase = true),
                        onClick = {
                            onUpdateConfig { it.copy(lanHost = discovered.host) }
                            onConnectSteamClient(discovered.host, config.steamAppId)
                        },
                        label = {
                            Text(
                                text = "${discovered.displayName()} (${discovered.rttMs}ms)",
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("steam_discovered_host_${discovered.host}")
                    )
                }
            }
        }

        AnimatedVisibility(visible = expanded, enter = DockMotion.panelEnter, exit = DockMotion.panelExit) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SolutionTabRow(activeTab = activeTab, onSelect = { activeTabName = it.name }, testTagPrefix = "steam_tab")

                when (activeTab) {
                    SolutionCardTab.VIDEO -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SteamStreamQuality.entries.forEach { q ->
                                FilterChip(
                                    selected = config.steamQuality == q,
                                    onClick = { onUpdateConfig { it.copy(steamQuality = q) } },
                                    label = { Text(q.label, style = MonoTextStyle, maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                        SettingToggleChipFlow(
                            items = listOf(
                                ToggleChipSpec("HEVC", config.steamHevc, { v -> onUpdateConfig { it.copy(steamHevc = v) } }),
                                ToggleChipSpec("HW Decode", config.steamHardwareDecode, { v -> onUpdateConfig { it.copy(steamHardwareDecode = v) } }),
                                ToggleChipSpec("Match Display", config.steamMatchDisplayResolution, { v -> onUpdateConfig { it.copy(steamMatchDisplayResolution = v) } }),
                                ToggleChipSpec("Perf Overlay", config.steamPerformanceOverlay, { v -> onUpdateConfig { it.copy(steamPerformanceOverlay = v) } }),
                                ToggleChipSpec("Low Latency", config.steamLowLatencyNetwork, { v -> onUpdateConfig { it.copy(steamLowLatencyNetwork = v) } })
                            )
                        )
                    }
                    SolutionCardTab.INPUT -> {
                        SettingToggleChipFlow(
                            items = listOf(
                                ToggleChipSpec("Touch Controls", config.steamTouchControls, { v -> onUpdateConfig { it.copy(steamTouchControls = v) } }),
                                ToggleChipSpec("Start Desktop", config.steamStartDesktop, { v -> onUpdateConfig { it.copy(steamStartDesktop = v) } })
                            )
                        )
                    }
                    SolutionCardTab.AUDIO -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SteamAudioChannels.entries.forEach { ch ->
                                FilterChip(
                                    selected = config.steamAudioChannels == ch,
                                    onClick = { onUpdateConfig { it.copy(steamAudioChannels = ch) } },
                                    label = { Text(ch.label, style = MonoTextStyle, maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                        SettingToggleChipFlow(
                            items = listOf(
                                ToggleChipSpec("Host Audio", config.steamHostAudio, { v -> onUpdateConfig { it.copy(steamHostAudio = v) } }),
                                ToggleChipSpec("Mic Pass", config.steamMicPassthrough, { v -> onUpdateConfig { it.copy(steamMicPassthrough = v) } })
                            )
                        )
                    }
                    SolutionCardTab.HOST -> {
                        RouteAndHostFields(config, fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp, onUpdateConfig)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = config.steamPort.toString(),
                                onValueChange = { v -> v.toIntOrNull()?.let { p -> onUpdateConfig { it.copy(steamPort = p.coerceIn(1, 65535)) } } },
                                label = { Text("Port") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = config.steamAppId,
                                onValueChange = { v -> onUpdateConfig { it.copy(steamAppId = v.filter { c -> c.isDigit() }) } },
                                label = { Text("Steam AppID") },
                                placeholder = { Text("730") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (steamLinkState.statusMessage.isNotBlank()) {
                            Text(
                                text = steamLinkState.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (steamLinkState.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (steamLinkState.packetsSent > 0L || steamLinkState.packetsFailed > 0L || steamLinkState.droppedVideoPackets > 0) {
                            Text(
                                text = "Packets TX:${steamLinkState.packetsSent} · ACK:${steamLinkState.packetsAcknowledged} · FAIL:${steamLinkState.packetsFailed} · Drops:${steamLinkState.droppedVideoPackets}",
                                style = MonoTextStyle,
                                color = if (steamLinkState.packetsFailed > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onPairSteamHost(resolvedHost) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("steam_client_pair_btn")
                    ) {
                        if (steamLinkState.isPairing) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Filled.Check, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (steamLinkState.isPairing) "Cancel PIN" else "Pair PIN",
                            maxLines = 1
                        )
                    }
                    OutlinedButton(onClick = onProbe, enabled = !state.isBusy, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        if (state.isBusy) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Probe", maxLines = 1)
                    }
                    OutlinedButton(onClick = onDisable, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Close, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Off", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun HubSingleExtraProtocolCard(
    proto: ExtraRemoteProtocol,
    config: ExtraRemoteConfig,
    state: ExtraRemoteState,
    appInstalled: Boolean,
    fallbackLanIp: String,
    fallbackTailnetIp: String,
    fallbackWireGuardIp: String,
    onUpdateConfig: ((ExtraRemoteConfig) -> ExtraRemoteConfig) -> Unit,
    onProbeOrConnect: () -> Unit,
    onDisconnectDeskflow: () -> Unit,
    onOpenWebClient: () -> Unit,
    onOpenExternalApp: () -> Unit,
    onOpenInStream: () -> Unit,
    onDisable: () -> Unit,
    onNotify: (String) -> Unit = {},
    setupOnlyMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var expanded by rememberSaveable(proto.id) { mutableStateOf(false) }
    val summary = config.buildEndpointSummary(proto, fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp)
    val webUrl = config.buildWebClientUrl(proto, fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp)

    MachinedCard(
        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f),
        modifier = modifier.animateContentSize(animationSpec = DockMotion.sizeSpring)
    ) {
        val modeBadge = when {
            proto == ExtraRemoteProtocol.DESKFLOW -> "Native KVM"
            proto.hasWebClient && proto.hasExternalApp -> "WebView / App"
            proto.hasWebClient -> "WebView"
            else -> "Companion App"
        }
        HubRemoteDesktopSolutionHeader(
            icon = Icons.Filled.Monitor,
            title = proto.label,
            subtitle = "$summary · $modeBadge",
            trailingPill = {
                TelemetryPill(
                    label = when {
                        proto == ExtraRemoteProtocol.DESKFLOW && state.isKvmConnected -> "KVM LIVE"
                        state.activeProtocol == proto && state.isReachable -> "${state.latencyMs ?: 0}ms"
                        else -> "ON"
                    },
                    dotColor = MaterialTheme.colorScheme.secondary
                )
            }
        )
        if (proto.hasWebClient && proto.hasExternalApp) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PipelineRoutingChips(
                    selected = config.routingFor(proto),
                    onSelect = { pref -> onUpdateConfig { it.withRoutingFor(proto, pref) } },
                    testTagPrefix = "hub_extra_${proto.id}_routing",
                    embeddedLabel = "${proto.label} Web",
                    externalLabel = "${proto.label} App",
                    hasEmbedded = proto.hasWebClient,
                    hasExternal = proto.hasExternalApp
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = if (proto == ExtraRemoteProtocol.DESKFLOW && state.isKvmConnected) onDisconnectDeskflow else onOpenInStream,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (proto == ExtraRemoteProtocol.DESKFLOW && state.isKvmConnected) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(
                    if (proto == ExtraRemoteProtocol.DESKFLOW && state.isKvmConnected) Icons.Filled.Close else Icons.Filled.PlayArrow,
                    null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = when {
                        proto == ExtraRemoteProtocol.DESKFLOW && state.isKvmConnected -> "Disconnect"
                        setupOnlyMode -> "Open in Stream"
                        else -> "Stream"
                    },
                    maxLines = 1
                )
            }
            if (!setupOnlyMode) {
                if (proto.hasWebClient && webUrl != null) {
                    FilledTonalButton(onClick = onOpenWebClient, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Language, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Web", maxLines = 1)
                    }
                }
                if (proto.hasExternalApp) {
                    FilledTonalButton(onClick = onOpenExternalApp, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (appInstalled) "App" else "Get", maxLines = 1)
                    }
                }
            }
            HubSettingsToggleButton(
                expanded = expanded,
                onClick = { expanded = !expanded },
                testTag = "hub_extra_${proto.id}_toggle_btn"
            )
        }

        AnimatedVisibility(visible = expanded, enter = DockMotion.panelEnter, exit = DockMotion.panelExit) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                RouteAndHostFields(config, fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp, onUpdateConfig)

                when (proto) {
                    ExtraRemoteProtocol.RUSTDESK -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = config.rustdeskId,
                                onValueChange = { v -> onUpdateConfig { it.copy(rustdeskId = v) } },
                                label = { Text("RustDesk ID") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = config.rustdeskPort.toString(),
                                onValueChange = { v -> v.toIntOrNull()?.let { p -> onUpdateConfig { it.copy(rustdeskPort = p.coerceIn(1, 65535)) } } },
                                label = { Text("Port") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.width(96.dp)
                            )
                        }
                        OutlinedTextField(
                            value = config.rustdeskRelayHost,
                            onValueChange = { v -> onUpdateConfig { it.copy(rustdeskRelayHost = v) } },
                            label = { Text("Relay / hbbs host (optional)") },
                            singleLine = true,
                            textStyle = MonoTextStyle,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = config.rustdeskWebUrl,
                            onValueChange = { v -> onUpdateConfig { it.copy(rustdeskWebUrl = v) } },
                            label = { Text("Web Client URL") },
                            singleLine = true,
                            textStyle = MonoTextStyle,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    ExtraRemoteProtocol.XPRA -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = config.xpraPort.toString(),
                                onValueChange = { v -> v.toIntOrNull()?.let { p -> onUpdateConfig { it.copy(xpraPort = p.coerceIn(1, 65535)) } } },
                                label = { Text("Port") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = config.xpraDisplay,
                                onValueChange = { v -> onUpdateConfig { it.copy(xpraDisplay = v) } },
                                label = { Text("Display") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        SettingToggleChipFlow(
                            items = listOf(
                                ToggleChipSpec("HTTPS", config.xpraUseHttps, { v -> onUpdateConfig { it.copy(xpraUseHttps = v) } }),
                                ToggleChipSpec("Sound", config.xpraSound, { v -> onUpdateConfig { it.copy(xpraSound = v) } }),
                                ToggleChipSpec("Clipboard", config.xpraClipboard, { v -> onUpdateConfig { it.copy(xpraClipboard = v) } })
                            )
                        )
                    }
                    ExtraRemoteProtocol.SELKIES -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = config.selkiesPort.toString(),
                                onValueChange = { v -> v.toIntOrNull()?.let { p -> onUpdateConfig { it.copy(selkiesPort = p.coerceIn(1, 65535)) } } },
                                label = { Text("Port") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = config.selkiesPath,
                                onValueChange = { v -> onUpdateConfig { it.copy(selkiesPath = v) } },
                                label = { Text("Path") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        SettingToggleChip(
                            label = "Use HTTPS / WSS",
                            selected = config.selkiesUseHttps,
                            onToggle = { v -> onUpdateConfig { it.copy(selkiesUseHttps = v) } }
                        )
                    }
                    ExtraRemoteProtocol.NOMACHINE -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = config.nomachinePort.toString(),
                                onValueChange = { v -> v.toIntOrNull()?.let { p -> onUpdateConfig { it.copy(nomachinePort = p.coerceIn(1, 65535)) } } },
                                label = { Text("NX Port") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = config.nomachineWebPort.toString(),
                                onValueChange = { v -> v.toIntOrNull()?.let { p -> onUpdateConfig { it.copy(nomachineWebPort = p.coerceIn(1, 65535)) } } },
                                label = { Text("Web Port") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    ExtraRemoteProtocol.DESKFLOW -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = config.deskflowScreenName,
                                onValueChange = { v -> onUpdateConfig { it.copy(deskflowScreenName = v) } },
                                label = { Text("Screen Name") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = config.deskflowPort.toString(),
                                onValueChange = { v -> v.toIntOrNull()?.let { p -> onUpdateConfig { it.copy(deskflowPort = p.coerceIn(1, 65535)) } } },
                                label = { Text("Port") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.width(96.dp)
                            )
                        }
                        SettingToggleChip(
                            label = "Use TLS",
                            selected = config.deskflowUseTls,
                            onToggle = { v -> onUpdateConfig { it.copy(deskflowUseTls = v) } }
                        )
                    }
                    ExtraRemoteProtocol.STEAM_REMOTE -> Unit
                }

                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onProbeOrConnect, enabled = !state.isBusy, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Probe", maxLines = 1)
                    }
                    if (webUrl != null) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(webUrl))
                                onNotify("Copied ${proto.label} URL")
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.ContentCopy, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy URL", maxLines = 1)
                        }
                    }
                    OutlinedButton(onClick = onDisable, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Close, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Disable", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun SolutionTabRow(
    activeTab: SolutionCardTab,
    onSelect: (SolutionCardTab) -> Unit,
    testTagPrefix: String
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SolutionCardTab.entries.forEach { tab ->
            FilterChip(
                selected = activeTab == tab,
                onClick = { onSelect(tab) },
                label = { Text(stringResource(tab.labelRes), style = MonoTextStyle, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("${testTagPrefix}_${tab.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun RouteAndHostFields(
    config: ExtraRemoteConfig,
    fallbackLanIp: String,
    fallbackTailnetIp: String,
    fallbackWireGuardIp: String,
    onUpdateConfig: ((ExtraRemoteConfig) -> ExtraRemoteConfig) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ExtraRemoteRoute.entries.forEach { r ->
            FilterChip(
                selected = config.route == r,
                onClick = { onUpdateConfig { it.copy(route = r) } },
                label = { Text(r.label, style = MonoTextStyle, maxLines = 1, softWrap = false) }
            )
        }
    }
    OutlinedTextField(
        value = config.lanHost,
        onValueChange = { v -> onUpdateConfig { it.copy(lanHost = v) } },
        label = { Text("LAN Host (fallback: ${fallbackLanIp.ifBlank { "—" }})") },
        singleLine = true,
        textStyle = MonoTextStyle,
        modifier = Modifier.fillMaxWidth()
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = config.tailnetHost,
            onValueChange = { v -> onUpdateConfig { it.copy(tailnetHost = v) } },
            label = { Text("Tailnet (${fallbackTailnetIp.ifBlank { "—" }})") },
            singleLine = true,
            textStyle = MonoTextStyle,
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = config.wireguardHost,
            onValueChange = { v -> onUpdateConfig { it.copy(wireguardHost = v) } },
            label = { Text("WG (${fallbackWireGuardIp.ifBlank { "—" }})") },
            singleLine = true,
            textStyle = MonoTextStyle,
            modifier = Modifier.weight(1f)
        )
    }
}
