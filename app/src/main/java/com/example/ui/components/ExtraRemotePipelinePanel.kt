package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.ModuleInstallState
import com.example.core.remotedesktop.ExtraRemoteConfig
import com.example.core.remotedesktop.ExtraRemoteProtocol
import com.example.core.remotedesktop.ExtraRemoteRoute
import com.example.core.remotedesktop.ExtraRemoteState
import com.example.core.remotedesktop.SteamAudioChannels
import com.example.core.remotedesktop.SteamStreamQuality
import com.example.core.steam.SteamLinkSessionState
import com.example.ui.icons.filled.Key
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.automirrored.filled.VolumeUp
import com.example.ui.icons.filled.Computer
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.Mic
import com.example.ui.icons.filled.Monitor
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.Speed
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Tune
import com.example.ui.theme.MonoTextStyle

/**
 * Middle control slot in Stream screen when RustDesk, Xpra, Selkies, NoMachine, Deskflow,
 * or Steam Link is selected. Matches MoonlightSetupSection, VncSetupSection, and RdpPipelinePanel.
 */
@Composable
fun ExtraRemoteSetupSection(
    protocol: ExtraRemoteProtocol,
    moduleState: ModuleInstallState,
    config: ExtraRemoteConfig,
    state: ExtraRemoteState,
    rustdeskInstalled: Boolean,
    nomachineInstalled: Boolean,
    steamLinkInstalled: Boolean,
    isInlineWebActive: Boolean,
    fallbackLanIp: String,
    fallbackTailnetIp: String,
    fallbackWireGuardIp: String,
    onEnableModule: () -> Unit,
    onUpdateConfig: ((ExtraRemoteConfig) -> ExtraRemoteConfig) -> Unit,
    onProbeOrConnect: (ExtraRemoteProtocol) -> Unit,
    onDisconnectDeskflow: () -> Unit,
    onEmbedWebClient: (ExtraRemoteProtocol) -> Unit,
    onStopEmbeddedWeb: () -> Unit,
    onOpenFullBrowser: (ExtraRemoteProtocol) -> Unit,
    onOpenExternalApp: (ExtraRemoteProtocol) -> Unit,
    onEmbedSteamBigPicture: () -> Unit,
    onToggleDisabled: (ExtraRemoteProtocol) -> Unit = {},
    onRemoveFromList: (ExtraRemoteProtocol) -> Unit = {},
    onNotify: (String) -> Unit = {},
    discoveredHosts: List<com.example.core.network.DiscoveredRemoteHost> = emptyList(),
    isScanningHosts: Boolean = false,
    onScanHosts: () -> Unit = {},
    onSelectDiscoveredHost: (com.example.core.network.DiscoveredRemoteHost) -> Unit = {},
    steamLinkState: SteamLinkSessionState = SteamLinkSessionState(),
    onPairSteamHost: (String) -> Unit = {},
    showRoutingChips: Boolean = true,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var editingRoute by rememberSaveable(protocol.id) { mutableStateOf<String?>(null) }
    var hostDraft by rememberSaveable(protocol.id) { mutableStateOf("") }

    val effectiveLan = config.lanHost.ifBlank { fallbackLanIp }
    val effectiveTn = config.tailnetHost.ifBlank { fallbackTailnetIp }
    val effectiveWg = config.wireguardHost.ifBlank { fallbackWireGuardIp }
    val resolvedHost = config.resolveHost(fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp)
    val endpointSummary = config.buildEndpointSummary(protocol, fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp)
    val activePort = config.activePort(protocol)
    val stateMatches = state.activeProtocol == protocol
    val isDisabled = config.isProtocolDisabled(protocol)

    val appInstalled = when (protocol) {
        ExtraRemoteProtocol.RUSTDESK -> rustdeskInstalled
        ExtraRemoteProtocol.NOMACHINE -> nomachineInstalled
        ExtraRemoteProtocol.STEAM_REMOTE -> steamLinkInstalled
        else -> false
    }
    val preferExternal = protocol.hasExternalApp &&
        config.routingFor(protocol) == ClientRoutingPreference.EXTERNAL_APP

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = DockMotion.sizeSpring),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Row 1: Client Routing Chips (for hybrid App + Embed modes) + LAN/Tailnet/WireGuard route chips
            val hasEmbeddedClient = protocol.hasWebClient || protocol == ExtraRemoteProtocol.STEAM_REMOTE
            val showRouteChips = !preferExternal || protocol == ExtraRemoteProtocol.DESKFLOW
            if (showRoutingChips || showRouteChips) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showRoutingChips && (hasEmbeddedClient || protocol.hasExternalApp)) {
                        PipelineRoutingChips(
                            selected = config.routingFor(protocol),
                            onSelect = { pref -> onUpdateConfig { it.withRoutingFor(protocol, pref) } },
                            testTagPrefix = "extra_remote_routing",
                            embeddedLabel = protocol.label,
                            externalLabel = protocol.label,
                            hasEmbedded = hasEmbeddedClient,
                            hasExternal = protocol.hasExternalApp
                        )
                        if (showRouteChips) ChipGroupSeparator()
                    }
                    if (showRouteChips) {
                        FindHostActionChip(
                            isScanning = isScanningHosts,
                            onScan = onScanHosts,
                            testTag = "extra_remote_${protocol.id}_find_host_btn"
                        )
                        ExtraRemoteRoute.entries.forEach { route ->
                            val chipIp = when (route) {
                                ExtraRemoteRoute.AUTO -> ""
                                ExtraRemoteRoute.LAN -> effectiveLan
                                ExtraRemoteRoute.TAILNET -> effectiveTn
                                ExtraRemoteRoute.WIREGUARD -> effectiveWg
                            }
                            val isEditingThis = editingRoute == route.id
                            val selected = config.route == route || isEditingThis
                            val labelText = if (chipIp.isNotBlank() && route != ExtraRemoteRoute.AUTO) {
                                "${route.label} · $chipIp"
                            } else {
                                route.label
                            }
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (route == ExtraRemoteRoute.AUTO) {
                                        onUpdateConfig { it.copy(route = route) }
                                        editingRoute = null
                                    } else {
                                        val wasSelected = config.route == route
                                        onUpdateConfig { it.copy(route = route) }
                                        if (wasSelected || chipIp.isBlank()) {
                                            if (editingRoute == route.id) {
                                                editingRoute = null
                                            } else {
                                                hostDraft = chipIp
                                                editingRoute = route.id
                                            }
                                        } else {
                                            editingRoute = null
                                        }
                                    }
                                },
                                trailingIcon = if (route != ExtraRemoteRoute.AUTO) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = null,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                } else null,
                                label = {
                                    Text(
                                        text = labelText,
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("extra_remote_stream_route_${route.id}")
                            )
                        }
                    }
                }
            }

            // Row 2: Protocol-specific Action Chips + Copy URI + Ping/Probe + Disable/Remove
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isDisabled) {
                    PipelineActionChip(
                        label = "Enable ${protocol.label}",
                        icon = Icons.Filled.PowerSettingsNew,
                        emphasized = true,
                        onClick = { onToggleDisabled(protocol) },
                        testTag = "extra_remote_stream_re_enable_btn"
                    )
                } else {
                    if (!moduleState.isReady && protocol != ExtraRemoteProtocol.XPRA && protocol != ExtraRemoteProtocol.SELKIES) {
                        PipelineActionChip(
                            label = "Enable Add-on",
                            icon = Icons.Filled.Download,
                            emphasized = true,
                            onClick = onEnableModule,
                            testTag = "extra_remote_stream_enable_btn"
                        )
                    }

                    when (protocol) {
                        ExtraRemoteProtocol.RUSTDESK,
                        ExtraRemoteProtocol.NOMACHINE -> {
                            if (isInlineWebActive) {
                                PipelineActionChip(
                                    label = "Stop",
                                    icon = Icons.Filled.LinkOff,
                                    emphasized = true,
                                    destructive = true,
                                    onClick = onStopEmbeddedWeb,
                                    testTag = "extra_remote_stream_stop_web_btn"
                                )
                            } else if (showRoutingChips) {
                                if (preferExternal) {
                                    PipelineActionChip(
                                        label = if (appInstalled) protocol.label else "Get ${protocol.label}",
                                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                                        emphasized = true,
                                        onClick = { onOpenExternalApp(protocol) },
                                        testTag = "extra_remote_stream_open_app_btn"
                                    )
                                } else {
                                    PipelineActionChip(
                                        label = protocol.label,
                                        icon = Icons.Filled.PlayArrow,
                                        emphasized = true,
                                        onClick = { onEmbedWebClient(protocol) },
                                        testTag = "extra_remote_stream_embed_web_btn"
                                    )
                                    PipelineActionChip(
                                        label = if (appInstalled) protocol.label else "Get App",
                                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                                        onClick = { onOpenExternalApp(protocol) },
                                        testTag = "extra_remote_stream_open_app_btn"
                                    )
                                }
                            }
                            if (!preferExternal) {
                                PipelineActionChip(
                                    label = "Browser",
                                    icon = Icons.Filled.Language,
                                    onClick = { onOpenFullBrowser(protocol) },
                                    testTag = "extra_remote_stream_browser_btn"
                                )
                            }
                        }
                        ExtraRemoteProtocol.XPRA,
                        ExtraRemoteProtocol.SELKIES -> {
                            if (isInlineWebActive) {
                                PipelineActionChip(
                                    label = "Stop",
                                    icon = Icons.Filled.LinkOff,
                                    emphasized = true,
                                    destructive = true,
                                    onClick = onStopEmbeddedWeb,
                                    testTag = "extra_remote_stream_stop_web_btn"
                                )
                            } else if (showRoutingChips) {
                                PipelineActionChip(
                                    label = if (protocol == ExtraRemoteProtocol.XPRA) "HTML5" else "WebRTC",
                                    icon = Icons.Filled.PlayArrow,
                                    emphasized = true,
                                    onClick = { onEmbedWebClient(protocol) },
                                    testTag = "extra_remote_stream_embed_web_btn"
                                )
                            }
                            PipelineActionChip(
                                label = "Full Browser",
                                icon = Icons.Filled.Language,
                                onClick = { onOpenFullBrowser(protocol) },
                                testTag = "extra_remote_stream_browser_btn"
                            )
                        }
                        ExtraRemoteProtocol.DESKFLOW -> {
                            if (state.isKvmConnected) {
                                PipelineActionChip(
                                    label = "Disconnect KVM",
                                    icon = Icons.Filled.LinkOff,
                                    emphasized = true,
                                    destructive = true,
                                    onClick = onDisconnectDeskflow,
                                    testTag = "extra_remote_stream_kvm_disconnect_btn"
                                )
                            } else if (showRoutingChips) {
                                PipelineActionChip(
                                    label = if (state.isBusy && stateMatches) "Connecting…" else "Connect KVM",
                                    icon = Icons.Filled.PlayArrow,
                                    emphasized = true,
                                    enabled = !(state.isBusy && stateMatches) && moduleState.isReady && resolvedHost.isNotBlank(),
                                    onClick = { onProbeOrConnect(ExtraRemoteProtocol.DESKFLOW) },
                                    testTag = "extra_remote_stream_kvm_connect_btn"
                                )
                            }
                        }
                        ExtraRemoteProtocol.STEAM_REMOTE -> {
                            PipelineActionChip(
                                label = steamLinkState.activePairPin?.let {
                                    if (steamLinkState.isPairing) "PIN $it · Cancel" else "PIN $it"
                                } ?: "Pair PIN",
                                icon = if (steamLinkState.isPairing) Icons.Filled.Close else Icons.Filled.Key,
                                emphasized = steamLinkState.activePairPin != null || steamLinkState.isPairing,
                                destructive = steamLinkState.isPairing,
                                onClick = { onPairSteamHost(resolvedHost) },
                                testTag = "extra_remote_stream_steam_pair_btn"
                            )
                            if (showRoutingChips) {
                                if (config.routingFor(protocol) != ClientRoutingPreference.EXTERNAL_APP) {
                                    PipelineActionChip(
                                        label = "Big Picture",
                                        icon = Icons.Filled.PlayArrow,
                                        emphasized = true,
                                        onClick = onEmbedSteamBigPicture,
                                        testTag = "extra_remote_stream_steam_embed_btn"
                                    )
                                    PipelineActionChip(
                                        label = if (steamLinkInstalled) "Steam Link" else "Get App",
                                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                                        onClick = { onOpenExternalApp(ExtraRemoteProtocol.STEAM_REMOTE) },
                                        testTag = "extra_remote_stream_open_app_btn"
                                    )
                                } else {
                                    PipelineActionChip(
                                        label = if (steamLinkInstalled) "Steam Link" else "Get Steam Link",
                                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                                        emphasized = true,
                                        onClick = { onOpenExternalApp(ExtraRemoteProtocol.STEAM_REMOTE) },
                                        testTag = "extra_remote_stream_open_app_btn"
                                    )
                                }
                            }
                        }
                    }

                    if (!preferExternal || protocol == ExtraRemoteProtocol.DESKFLOW) {
                        if (showRoutingChips || isInlineWebActive || state.isKvmConnected) {
                            ChipGroupSeparator()
                        }

                        PipelineActionChip(
                            label = "Copy URI",
                            icon = Icons.Filled.ContentCopy,
                            onClick = {
                                clipboard.setText(AnnotatedString(endpointSummary))
                                onNotify("Copied $endpointSummary")
                            },
                            testTag = "extra_remote_stream_copy_btn"
                        )
                    }

                    if (protocol != ExtraRemoteProtocol.DESKFLOW && !preferExternal) {
                        FilterChip(
                            selected = false,
                            enabled = !(state.isBusy && stateMatches) && resolvedHost.isNotBlank() &&
                                (moduleState.isReady || protocol == ExtraRemoteProtocol.XPRA || protocol == ExtraRemoteProtocol.SELKIES),
                            onClick = { onProbeOrConnect(protocol) },
                            leadingIcon = {
                                if (state.isBusy && stateMatches) {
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
                                    text = "Ping :$activePort",
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("extra_remote_stream_probe_btn")
                        )
                    }
                }

                if (!isDisabled) {
                    ChipGroupSeparator()
                    PipelineActionChip(
                        label = "Disable",
                        icon = Icons.Filled.PowerSettingsNew,
                        onClick = { onToggleDisabled(protocol) },
                        testTag = "extra_remote_stream_disable_btn"
                    )
                }
                PipelineActionChip(
                    label = "Remove",
                    icon = Icons.Filled.Close,
                    destructive = true,
                    onClick = { onRemoveFromList(protocol) },
                    testTag = "extra_remote_stream_remove_btn"
                )
            }
        }

        if (protocol == ExtraRemoteProtocol.STEAM_REMOTE && steamLinkState.activePairPin != null) {
            androidx.compose.material3.Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("extra_remote_steam_pin_banner")
            ) {
                Text(
                    text = "Steam Link PIN: ${steamLinkState.activePairPin}  •  Enter in Steam → Settings → Remote Play",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        if (!preferExternal || protocol == ExtraRemoteProtocol.DESKFLOW) {
            DiscoveredHostsStrip(
                hosts = discoveredHosts,
                activeHost = effectiveLan,
                onSelectHost = onSelectDiscoveredHost,
                testTagPrefix = "extra_remote_${protocol.id}_discovered_host"
            )
        }

        // Inline host IP editor
        AnimatedVisibility(
            visible = editingRoute != null,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            val routeEnum = ExtraRemoteRoute.fromId(editingRoute)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = hostDraft,
                    onValueChange = { hostDraft = it },
                    label = {
                        Text(
                            text = "${routeEnum.label} ${protocol.label} Host",
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    placeholder = { Text("192.168.1.100 or pc.tailnet.ts.net") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("extra_remote_stream_host_input")
                )
                IconButton(
                    onClick = {
                        val clean = hostDraft.trim()
                        onUpdateConfig { cfg ->
                            when (routeEnum) {
                                ExtraRemoteRoute.LAN -> cfg.copy(lanHost = clean)
                                ExtraRemoteRoute.TAILNET -> cfg.copy(tailnetHost = clean)
                                ExtraRemoteRoute.WIREGUARD -> cfg.copy(wireguardHost = clean)
                                ExtraRemoteRoute.AUTO -> cfg
                            }
                        }
                        if (clean.isNotBlank() && moduleState.isReady && protocol != ExtraRemoteProtocol.DESKFLOW) {
                            onProbeOrConnect(protocol)
                        }
                        editingRoute = null
                    },
                    modifier = Modifier.testTag("extra_remote_stream_host_save_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.action_save),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Compact status / telemetry line when active or error
        AnimatedVisibility(
            visible = isInlineWebActive ||
                editingRoute != null ||
                (stateMatches && (state.error != null || state.isBusy || state.isKvmConnected || state.latencyMs != null)),
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            val statusLine = when {
                stateMatches && !state.error.isNullOrBlank() -> state.error
                isInlineWebActive -> endpointSummary
                stateMatches -> buildString {
                    append(endpointSummary)
                    if (state.latencyMs != null) append(" · ${state.latencyMs}ms")
                    if (state.statusDetail.isNotBlank()) append(" · ${state.statusDetail}")
                }
                else -> endpointSummary
            }
            Text(
                text = statusLine ?: endpointSummary,
                style = MaterialTheme.typography.bodySmall,
                color = if (stateMatches && !state.error.isNullOrBlank()) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
    }
}

private enum class ExtraChipEditField(
    val id: String,
    val label: String,
    val placeholder: String,
    val digitsOnly: Boolean = false,
    val isPassword: Boolean = false
) {
    RUSTDESK_ID("rustdesk_id", "RustDesk Peer ID", "e.g. 123456789"),
    RUSTDESK_RELAY("rustdesk_relay", "Relay / hbbs Host", "optional self-hosted IP"),
    RUSTDESK_WEB("rustdesk_web", "RustDesk Web URL", "https://web.rustdesk.com"),
    RUSTDESK_PASS("rustdesk_pass", "Access Password", "optional", isPassword = true),
    RUSTDESK_PORT("rustdesk_port", "RustDesk Port", "21118", digitsOnly = true),
    XPRA_PORT("xpra_port", "Xpra HTML5 Port", "14500", digitsOnly = true),
    XPRA_DISPLAY("xpra_display", "Xpra Display", ":100"),
    SELKIES_PORT("selkies_port", "Selkies WebRTC Port", "8080", digitsOnly = true),
    SELKIES_PATH("selkies_path", "Selkies Base Path", "/"),
    NX_PORT("nx_port", "NoMachine NX Port", "4000", digitsOnly = true),
    NX_WEB_PORT("nx_web_port", "NoMachine Web Port", "4443", digitsOnly = true),
    DESKFLOW_PORT("deskflow_port", "Deskflow KVM Port", "24800", digitsOnly = true),
    DESKFLOW_SCREEN("deskflow_screen", "Screen Name", "DockLink-Android"),
    STEAM_PORT("steam_port", "Steam Discovery Port", "27036", digitsOnly = true),
    STEAM_APP_ID("steam_app_id", "Steam App ID", "730 (or blank)", digitsOnly = true)
}

/**
 * Chip-based settings docked inside StreamTuningCard directly under PC Remote mode chips,
 * matching MoonlightDisplaySettingsSection, VncDisplaySettingsSection, and FreeRdpDisplaySettingsSection.
 */
@Composable
fun ExtraRemoteDisplaySettingsSection(
    protocol: ExtraRemoteProtocol,
    config: ExtraRemoteConfig,
    onUpdateConfig: ((ExtraRemoteConfig) -> ExtraRemoteConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingFieldId by rememberSaveable(protocol.id) { mutableStateOf<String?>(null) }
    var draftValue by rememberSaveable(protocol.id) { mutableStateOf("") }
    val activeField = ExtraChipEditField.entries.firstOrNull { it.id == editingFieldId }

    fun toggleField(field: ExtraChipEditField, current: String) {
        if (editingFieldId == field.id) {
            editingFieldId = null
        } else {
            draftValue = current
            editingFieldId = field.id
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = DockMotion.sizeSpring),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            when (protocol) {
                ExtraRemoteProtocol.RUSTDESK -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PipelineEditableChip(
                            selected = config.rustdeskId.isNotBlank() || editingFieldId == ExtraChipEditField.RUSTDESK_ID.id,
                            label = if (config.rustdeskId.isNotBlank()) "ID · ${config.rustdeskId}" else "Peer ID",
                            onClick = { toggleField(ExtraChipEditField.RUSTDESK_ID, config.rustdeskId) },
                            testTag = "stream_rustdesk_id_chip"
                        )
                        PipelineEditableChip(
                            selected = config.rustdeskRelayHost.isNotBlank() || editingFieldId == ExtraChipEditField.RUSTDESK_RELAY.id,
                            label = if (config.rustdeskRelayHost.isNotBlank()) "hbbs · ${config.rustdeskRelayHost}" else "Relay hbbs",
                            onClick = { toggleField(ExtraChipEditField.RUSTDESK_RELAY, config.rustdeskRelayHost) },
                            testTag = "stream_rustdesk_relay_chip"
                        )
                        PipelineEditableChip(
                            selected = config.rustdeskPassword.isNotBlank() || editingFieldId == ExtraChipEditField.RUSTDESK_PASS.id,
                            label = if (config.rustdeskPassword.isNotBlank()) "Pass · Set" else "Password",
                            onClick = { toggleField(ExtraChipEditField.RUSTDESK_PASS, config.rustdeskPassword) },
                            testTag = "stream_rustdesk_pass_chip"
                        )
                        PipelineEditableChip(
                            selected = editingFieldId == ExtraChipEditField.RUSTDESK_WEB.id,
                            label = "Web · ${config.rustdeskWebUrl.removePrefix("https://").removePrefix("http://").take(22)}",
                            onClick = { toggleField(ExtraChipEditField.RUSTDESK_WEB, config.rustdeskWebUrl) },
                            testTag = "stream_rustdesk_web_chip"
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(21118, 21116, 21115).forEach { p ->
                            FilterChip(
                                selected = config.rustdeskPort == p,
                                onClick = { onUpdateConfig { it.copy(rustdeskPort = p) } },
                                label = { Text(":$p", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("stream_rustdesk_port_$p")
                            )
                        }
                        PipelineEditableChip(
                            selected = editingFieldId == ExtraChipEditField.RUSTDESK_PORT.id ||
                                config.rustdeskPort !in listOf(21118, 21116, 21115),
                            label = "Port · ${config.rustdeskPort}",
                            onClick = { toggleField(ExtraChipEditField.RUSTDESK_PORT, config.rustdeskPort.toString()) },
                            testTag = "stream_rustdesk_port_custom"
                        )
                    }
                }

                ExtraRemoteProtocol.XPRA -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PipelineFeatureChip(
                            selected = config.xpraUseHttps,
                            label = "HTTPS",
                            icon = Icons.Filled.Security,
                            onClick = { onUpdateConfig { it.copy(xpraUseHttps = !it.xpraUseHttps) } },
                            testTag = "stream_xpra_https"
                        )
                        PipelineFeatureChip(
                            selected = config.xpraSound,
                            label = "Sound",
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            onClick = { onUpdateConfig { it.copy(xpraSound = !it.xpraSound) } },
                            testTag = "stream_xpra_sound"
                        )
                        PipelineFeatureChip(
                            selected = config.xpraClipboard,
                            label = "Clipboard",
                            icon = Icons.Filled.Tune,
                            onClick = { onUpdateConfig { it.copy(xpraClipboard = !it.xpraClipboard) } },
                            testTag = "stream_xpra_clipboard"
                        )
                        ChipGroupSeparator()
                        listOf(14500, 10000, 443).forEach { p ->
                            FilterChip(
                                selected = config.xpraPort == p,
                                onClick = { onUpdateConfig { it.copy(xpraPort = p) } },
                                label = { Text(":$p", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("stream_xpra_port_$p")
                            )
                        }
                        PipelineEditableChip(
                            selected = editingFieldId == ExtraChipEditField.XPRA_PORT.id ||
                                config.xpraPort !in listOf(14500, 10000, 443),
                            label = "Port · ${config.xpraPort}",
                            onClick = { toggleField(ExtraChipEditField.XPRA_PORT, config.xpraPort.toString()) },
                            testTag = "stream_xpra_port_custom"
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(":100", ":0", ":10").forEach { disp ->
                            FilterChip(
                                selected = config.xpraDisplay == disp,
                                onClick = { onUpdateConfig { it.copy(xpraDisplay = disp) } },
                                label = { Text("Display $disp", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("stream_xpra_disp_${disp.removePrefix(":")}")
                            )
                        }
                        PipelineEditableChip(
                            selected = editingFieldId == ExtraChipEditField.XPRA_DISPLAY.id ||
                                config.xpraDisplay !in listOf(":100", ":0", ":10"),
                            label = "Disp · ${config.xpraDisplay.ifBlank { "Auto" }}",
                            onClick = { toggleField(ExtraChipEditField.XPRA_DISPLAY, config.xpraDisplay) },
                            testTag = "stream_xpra_disp_custom"
                        )
                    }
                }

                ExtraRemoteProtocol.SELKIES -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PipelineFeatureChip(
                            selected = config.selkiesUseHttps,
                            label = "HTTPS",
                            icon = Icons.Filled.Security,
                            onClick = { onUpdateConfig { it.copy(selkiesUseHttps = !it.selkiesUseHttps) } },
                            testTag = "stream_selkies_https"
                        )
                        ChipGroupSeparator()
                        listOf(8080, 8443, 3000).forEach { p ->
                            FilterChip(
                                selected = config.selkiesPort == p,
                                onClick = { onUpdateConfig { it.copy(selkiesPort = p) } },
                                label = { Text(":$p", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("stream_selkies_port_$p")
                            )
                        }
                        PipelineEditableChip(
                            selected = editingFieldId == ExtraChipEditField.SELKIES_PORT.id ||
                                config.selkiesPort !in listOf(8080, 8443, 3000),
                            label = "Port · ${config.selkiesPort}",
                            onClick = { toggleField(ExtraChipEditField.SELKIES_PORT, config.selkiesPort.toString()) },
                            testTag = "stream_selkies_port_custom"
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("/", "/webrtc/").forEach { path ->
                            FilterChip(
                                selected = config.selkiesPath == path,
                                onClick = { onUpdateConfig { it.copy(selkiesPath = path) } },
                                label = { Text("Path $path", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("stream_selkies_path_${path.replace("/", "_")}")
                            )
                        }
                        PipelineEditableChip(
                            selected = editingFieldId == ExtraChipEditField.SELKIES_PATH.id ||
                                config.selkiesPath !in listOf("/", "/webrtc/"),
                            label = "Path · ${config.selkiesPath}",
                            onClick = { toggleField(ExtraChipEditField.SELKIES_PATH, config.selkiesPath) },
                            testTag = "stream_selkies_path_custom"
                        )
                    }
                }

                ExtraRemoteProtocol.NOMACHINE -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(4000, 4022).forEach { p ->
                            FilterChip(
                                selected = config.nomachinePort == p,
                                onClick = { onUpdateConfig { it.copy(nomachinePort = p) } },
                                label = { Text("NX :$p", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("stream_nx_port_$p")
                            )
                        }
                        PipelineEditableChip(
                            selected = editingFieldId == ExtraChipEditField.NX_PORT.id ||
                                config.nomachinePort !in listOf(4000, 4022),
                            label = "NX · ${config.nomachinePort}",
                            onClick = { toggleField(ExtraChipEditField.NX_PORT, config.nomachinePort.toString()) },
                            testTag = "stream_nx_port_custom"
                        )
                        ChipGroupSeparator()
                        listOf(4443, 4080).forEach { p ->
                            FilterChip(
                                selected = config.nomachineWebPort == p,
                                onClick = { onUpdateConfig { it.copy(nomachineWebPort = p) } },
                                label = { Text("Web :$p", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("stream_nx_web_$p")
                            )
                        }
                        PipelineEditableChip(
                            selected = editingFieldId == ExtraChipEditField.NX_WEB_PORT.id ||
                                config.nomachineWebPort !in listOf(4443, 4080),
                            label = "Web · ${config.nomachineWebPort}",
                            onClick = { toggleField(ExtraChipEditField.NX_WEB_PORT, config.nomachineWebPort.toString()) },
                            testTag = "stream_nx_web_custom"
                        )
                    }
                }

                ExtraRemoteProtocol.DESKFLOW -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PipelineFeatureChip(
                            selected = config.deskflowUseTls,
                            label = "TLS",
                            icon = Icons.Filled.Security,
                            onClick = { onUpdateConfig { it.copy(deskflowUseTls = !it.deskflowUseTls) } },
                            testTag = "stream_deskflow_tls"
                        )
                        ChipGroupSeparator()
                        listOf(24800, 24801).forEach { p ->
                            FilterChip(
                                selected = config.deskflowPort == p,
                                onClick = { onUpdateConfig { it.copy(deskflowPort = p) } },
                                label = { Text(":$p", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("stream_deskflow_port_$p")
                            )
                        }
                        PipelineEditableChip(
                            selected = editingFieldId == ExtraChipEditField.DESKFLOW_PORT.id ||
                                config.deskflowPort !in listOf(24800, 24801),
                            label = "Port · ${config.deskflowPort}",
                            onClick = { toggleField(ExtraChipEditField.DESKFLOW_PORT, config.deskflowPort.toString()) },
                            testTag = "stream_deskflow_port_custom"
                        )
                        ChipGroupSeparator()
                        PipelineEditableChip(
                            selected = editingFieldId == ExtraChipEditField.DESKFLOW_SCREEN.id ||
                                config.deskflowScreenName.isNotBlank(),
                            label = "Screen · ${config.deskflowScreenName.ifBlank { "Set" }}",
                            onClick = { toggleField(ExtraChipEditField.DESKFLOW_SCREEN, config.deskflowScreenName) },
                            testTag = "stream_deskflow_screen_chip"
                        )
                    }
                }

                ExtraRemoteProtocol.STEAM_REMOTE -> {
                    // Row 1: Quality preset (Fast / Balanced / Beautiful) + HEVC + HW Decode + Low-Latency + Perf HUD
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SteamStreamQuality.entries.forEach { quality ->
                            FilterChip(
                                selected = config.steamQuality == quality,
                                onClick = { onUpdateConfig { it.copy(steamQuality = quality) } },
                                label = {
                                    Text(
                                        text = quality.label,
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("stream_steam_quality_${quality.id}")
                            )
                        }
                        ChipGroupSeparator()
                        PipelineFeatureChip(
                            selected = config.steamHevc,
                            label = "HEVC",
                            icon = Icons.Filled.Monitor,
                            onClick = { onUpdateConfig { it.copy(steamHevc = !it.steamHevc) } },
                            testTag = "stream_steam_hevc_chip"
                        )
                        PipelineFeatureChip(
                            selected = config.steamHardwareDecode,
                            label = "HW Decode",
                            icon = Icons.Filled.Speed,
                            onClick = { onUpdateConfig { it.copy(steamHardwareDecode = !it.steamHardwareDecode) } },
                            testTag = "stream_steam_hw_decode_chip"
                        )
                        PipelineFeatureChip(
                            selected = config.steamLowLatencyNetwork,
                            label = "Low-Lat Net",
                            icon = Icons.Filled.Speed,
                            onClick = { onUpdateConfig { it.copy(steamLowLatencyNetwork = !it.steamLowLatencyNetwork) } },
                            testTag = "stream_steam_low_lat_chip"
                        )
                        PipelineFeatureChip(
                            selected = config.steamPerformanceOverlay,
                            label = "Perf HUD",
                            icon = Icons.Filled.Tune,
                            onClick = { onUpdateConfig { it.copy(steamPerformanceOverlay = !it.steamPerformanceOverlay) } },
                            testTag = "stream_steam_perf_hud_chip"
                        )
                    }

                    // Row 2: Display Match + Desktop Mode + Audio Channels + Host Audio + Mic + Touch Overlay
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PipelineFeatureChip(
                            selected = config.steamMatchDisplayResolution,
                            label = "Match Display",
                            icon = Icons.Filled.Monitor,
                            onClick = { onUpdateConfig { it.copy(steamMatchDisplayResolution = !it.steamMatchDisplayResolution) } },
                            testTag = "stream_steam_match_res_chip"
                        )
                        PipelineFeatureChip(
                            selected = config.steamStartDesktop,
                            label = "Desktop Mode",
                            icon = Icons.Filled.Computer,
                            onClick = { onUpdateConfig { it.copy(steamStartDesktop = !it.steamStartDesktop) } },
                            testTag = "stream_steam_desktop_chip"
                        )
                        ChipGroupSeparator()
                        SteamAudioChannels.entries.forEach { ch ->
                            FilterChip(
                                selected = config.steamAudioChannels == ch,
                                onClick = { onUpdateConfig { it.copy(steamAudioChannels = ch) } },
                                label = {
                                    Text(
                                        text = ch.label,
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("stream_steam_audio_${ch.id}")
                            )
                        }
                        PipelineFeatureChip(
                            selected = config.steamHostAudio,
                            label = "Host Audio",
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            onClick = { onUpdateConfig { it.copy(steamHostAudio = !it.steamHostAudio) } },
                            testTag = "stream_steam_host_audio_chip"
                        )
                        PipelineFeatureChip(
                            selected = config.steamMicPassthrough,
                            label = "Mic",
                            icon = Icons.Filled.Mic,
                            onClick = { onUpdateConfig { it.copy(steamMicPassthrough = !it.steamMicPassthrough) } },
                            testTag = "stream_steam_mic_chip"
                        )
                        PipelineFeatureChip(
                            selected = config.steamTouchControls,
                            label = "Touch Overlay",
                            icon = Icons.Filled.TouchApp,
                            onClick = { onUpdateConfig { it.copy(steamTouchControls = !it.steamTouchControls) } },
                            testTag = "stream_steam_touch_chip"
                        )
                    }

                    // Row 3: Steam Link Discovery/Stream Ports + Launch Target (Big Picture / App ID)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(27036, 27031).forEach { p ->
                            FilterChip(
                                selected = config.steamPort == p,
                                onClick = { onUpdateConfig { it.copy(steamPort = p) } },
                                label = { Text(":$p", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("stream_steam_port_$p")
                            )
                        }
                        PipelineEditableChip(
                            selected = editingFieldId == ExtraChipEditField.STEAM_PORT.id ||
                                config.steamPort !in listOf(27036, 27031),
                            label = "Port · ${config.steamPort}",
                            onClick = { toggleField(ExtraChipEditField.STEAM_PORT, config.steamPort.toString()) },
                            testTag = "stream_steam_port_custom"
                        )
                        ChipGroupSeparator()
                        FilterChip(
                            selected = config.steamAppId.isBlank() && !config.steamStartDesktop,
                            onClick = {
                                editingFieldId = null
                                onUpdateConfig { it.copy(steamAppId = "", steamStartDesktop = false) }
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.Monitor, contentDescription = null, modifier = Modifier.size(14.dp))
                            },
                            label = { Text("Big Picture", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("stream_steam_big_picture_chip")
                        )
                        PipelineEditableChip(
                            selected = config.steamAppId.isNotBlank() || editingFieldId == ExtraChipEditField.STEAM_APP_ID.id,
                            label = if (config.steamAppId.isNotBlank()) "AppID · ${config.steamAppId}" else "App ID",
                            onClick = { toggleField(ExtraChipEditField.STEAM_APP_ID, config.steamAppId) },
                            testTag = "stream_steam_appid_chip"
                        )
                    }
                }
            }
        }

        // Inline chip setting editor (expands only when user taps an editable chip)
        AnimatedVisibility(
            visible = activeField != null,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            activeField?.let { field ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = draftValue,
                        onValueChange = { raw ->
                            draftValue = if (field.digitsOnly) raw.filter(Char::isDigit).take(12) else raw
                        },
                        label = { Text(field.label, maxLines = 1, softWrap = false) },
                        placeholder = { Text(field.placeholder) },
                        singleLine = true,
                        visualTransformation = if (field.isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                        textStyle = MonoTextStyle,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("extra_remote_setting_input_${field.id}")
                    )
                    IconButton(
                        onClick = {
                            val clean = draftValue.trim()
                            onUpdateConfig { cfg ->
                                when (field) {
                                    ExtraChipEditField.RUSTDESK_ID -> cfg.copy(rustdeskId = clean)
                                    ExtraChipEditField.RUSTDESK_RELAY -> cfg.copy(rustdeskRelayHost = clean)
                                    ExtraChipEditField.RUSTDESK_WEB -> cfg.copy(rustdeskWebUrl = clean.ifBlank { "https://web.rustdesk.com" })
                                    ExtraChipEditField.RUSTDESK_PASS -> cfg.copy(rustdeskPassword = draftValue)
                                    ExtraChipEditField.RUSTDESK_PORT -> cfg.copy(
                                        rustdeskPort = clean.toIntOrNull()?.coerceIn(1, 65535) ?: cfg.rustdeskPort
                                    )
                                    ExtraChipEditField.XPRA_PORT -> cfg.copy(
                                        xpraPort = clean.toIntOrNull()?.coerceIn(1, 65535) ?: cfg.xpraPort
                                    )
                                    ExtraChipEditField.XPRA_DISPLAY -> cfg.copy(xpraDisplay = clean.ifBlank { ":100" })
                                    ExtraChipEditField.SELKIES_PORT -> cfg.copy(
                                        selkiesPort = clean.toIntOrNull()?.coerceIn(1, 65535) ?: cfg.selkiesPort
                                    )
                                    ExtraChipEditField.SELKIES_PATH -> cfg.copy(
                                        selkiesPath = clean.ifBlank { "/" }.let { if (it.startsWith("/")) it else "/$it" }
                                    )
                                    ExtraChipEditField.NX_PORT -> cfg.copy(
                                        nomachinePort = clean.toIntOrNull()?.coerceIn(1, 65535) ?: cfg.nomachinePort
                                    )
                                    ExtraChipEditField.NX_WEB_PORT -> cfg.copy(
                                        nomachineWebPort = clean.toIntOrNull()?.coerceIn(1, 65535) ?: cfg.nomachineWebPort
                                    )
                                    ExtraChipEditField.DESKFLOW_PORT -> cfg.copy(
                                        deskflowPort = clean.toIntOrNull()?.coerceIn(1, 65535) ?: cfg.deskflowPort
                                    )
                                    ExtraChipEditField.DESKFLOW_SCREEN -> cfg.copy(
                                        deskflowScreenName = clean.ifBlank { "DockLink-Android" }
                                    )
                                    ExtraChipEditField.STEAM_PORT -> cfg.copy(
                                        steamPort = clean.toIntOrNull()?.coerceIn(1, 65535) ?: cfg.steamPort
                                    )
                                    ExtraChipEditField.STEAM_APP_ID -> cfg.copy(steamAppId = clean.filter(Char::isDigit))
                                }
                            }
                            editingFieldId = null
                        },
                        modifier = Modifier.testTag("extra_remote_setting_save_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = stringResource(R.string.action_save),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
