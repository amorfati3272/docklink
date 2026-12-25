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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.ModuleInstallState
import com.example.core.moonlight.MoonlightHostRoute
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.moonlight.SunshineHostProfile
import com.example.core.moonlight.isLaunchPermissionErrorMessage
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Computer
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.Key
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.PictureInPictureAlt
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Stop
import com.example.ui.theme.MonoTextStyle

/**
 * Compact Moonlight client setup rows (Routing, Merged LAN/Tailnet Hosts, Actions, Multi-Host Switcher)
 * housed in the middle control slot above the Pipeline card.
 */
@Composable
fun MoonlightSetupSection(
    sunshineHost: String,
    moonlightAppInstalled: Boolean,
    routingPreference: ClientRoutingPreference,
    moduleState: ModuleInstallState,
    vPlusConfig: MoonlightVPlusConfig,
    sessionState: MoonlightSessionState,
    fallbackWireGuardIp: String = "",
    onSetRoutingPreference: (ClientRoutingPreference) -> Unit,
    onInstallModule: () -> Unit,
    onLaunchInstalledApp: () -> Unit,
    onUpdateHost: (String) -> Unit,
    onProbeHost: (String) -> Unit,
    onPairHost: (String) -> Unit,
    onOpenSunshineWebUi: () -> Unit,
    onUpdateVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit,
    onStartEmbeddedStream: () -> Unit,
    onStopEmbeddedStream: (quitRemoteApp: Boolean) -> Unit,
    onEnterPipMode: () -> Unit = {},
    onDisableModule: () -> Unit = {},
    onRemoveFromList: () -> Unit = {},
    discoveredHosts: List<com.example.core.network.DiscoveredRemoteHost> = emptyList(),
    isScanningHosts: Boolean = false,
    onScanHosts: () -> Unit = {},
    onSelectDiscoveredHost: (com.example.core.network.DiscoveredRemoteHost) -> Unit = {},
    showRoutingChips: Boolean = true,
    modifier: Modifier = Modifier
) {
    var hostDraft by remember(sunshineHost, vPlusConfig.activeHostId) { mutableStateOf(sunshineHost) }
    var tailnetDraft by remember(vPlusConfig.tailnetHost, vPlusConfig.activeHostId) {
        mutableStateOf(vPlusConfig.tailnetHost)
    }
    var wireguardDraft by remember(vPlusConfig.wireguardHost, vPlusConfig.activeHostId) {
        mutableStateOf(vPlusConfig.wireguardHost)
    }
    var showAutoLanChips by rememberSaveable { mutableStateOf(false) }
    var showHostEditor by rememberSaveable { mutableStateOf(false) }
    var showTailnetEditor by rememberSaveable { mutableStateOf(false) }
    var showWireGuardEditor by rememberSaveable { mutableStateOf(false) }
    var showAddHostEditor by rememberSaveable { mutableStateOf(false) }
    var newHostNameDraft by rememberSaveable { mutableStateOf("") }
    var newHostLanDraft by rememberSaveable { mutableStateOf("") }
    var newHostTailnetDraft by rememberSaveable { mutableStateOf("") }
    var newHostWireGuardDraft by rememberSaveable { mutableStateOf("") }

    val effectiveWireGuardDraft = wireguardDraft.ifBlank { fallbackWireGuardIp }
    val activeEndpointDraft = vPlusConfig.hostRoute.resolveEndpoint(
        lanHost = hostDraft,
        tailnetHost = tailnetDraft,
        wireguardHost = effectiveWireGuardDraft
    )
    val preferInstalledApp =
        routingPreference == ClientRoutingPreference.EXTERNAL_APP
    val showEmbeddedControls = !preferInstalledApp

    val activeSavedHost = vPlusConfig.activeSavedHost()
    val probeMatchesCurrentHost = sessionState.hostInfo?.let { info ->
        val h = info.host.trim()
        h.equals(hostDraft.trim(), ignoreCase = true) ||
            h.equals(tailnetDraft.trim(), ignoreCase = true) ||
            (effectiveWireGuardDraft.isNotBlank() && h.equals(effectiveWireGuardDraft.trim(), ignoreCase = true))
    } == true
    val isConnectedOrPaired = sessionState.isStreaming ||
        sessionState.isConnected ||
        (sessionState.hostInfo?.isPaired == true && probeMatchesCurrentHost) ||
        (activeSavedHost?.isPaired == true && !(probeMatchesCurrentHost && sessionState.hostInfo?.isPaired == false))

    fun updateActiveLanHost(raw: String) {
        hostDraft = raw
        onUpdateHost(raw)
        val clean = raw.trim()
        val activeId = vPlusConfig.activeSavedHost()?.id ?: return
        onUpdateVPlusConfig { cfg ->
            val updated = cfg.savedHosts.map { host ->
                if (host.id == activeId && host.lanHost.trim() != clean) {
                    host.copy(lanHost = clean, isPaired = false)
                } else {
                    host
                }
            }
            cfg.copy(savedHosts = updated)
        }
    }

    fun updateActiveTailnetHost(raw: String) {
        tailnetDraft = raw
        val clean = raw.trim()
        onUpdateVPlusConfig { cfg ->
            val activeId = cfg.activeSavedHost()?.id
            val updated = if (activeId != null) {
                cfg.savedHosts.map { host ->
                    if (host.id == activeId && host.tailnetHost.trim() != clean) {
                        host.copy(tailnetHost = clean, isPaired = false)
                    } else {
                        host
                    }
                }
            } else {
                cfg.savedHosts
            }
            cfg.copy(tailnetHost = clean, savedHosts = updated)
        }
    }

    fun updateActiveWireGuardHost(raw: String) {
        wireguardDraft = raw
        val clean = raw.trim()
        onUpdateVPlusConfig { cfg ->
            val activeId = cfg.activeSavedHost()?.id
            val updated = if (activeId != null) {
                cfg.savedHosts.map { host ->
                    if (host.id == activeId && host.wireguardHost.trim() != clean) {
                        host.copy(wireguardHost = clean, isPaired = false)
                    } else {
                        host
                    }
                }
            } else {
                cfg.savedHosts
            }
            cfg.copy(wireguardHost = clean, savedHosts = updated)
        }
    }

    val isAutoOrLanRoute = vPlusConfig.hostRoute == MoonlightHostRoute.AUTO_DUAL ||
        vPlusConfig.hostRoute == MoonlightHostRoute.LAN

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = DockMotion.sizeSpring),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Rows 1–2: Client routing + Auto (with inline LAN chips) / Tailnet / WireGuard + actions + multi-host switcher
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy((-10).dp)
        ) {
            // Row 1: Client Routing Chip + Auto (merged LAN) / Tailnet / WireGuard route tabs
            if (showRoutingChips || showEmbeddedControls) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showRoutingChips) {
                    PipelineRoutingChips(
                        selected = routingPreference,
                        onSelect = onSetRoutingPreference,
                        testTagPrefix = "moonlight_routing",
                        embeddedLabel = "Moonlight",
                        externalLabel = "Moonlight"
                    )
                }
                if (showEmbeddedControls) {
                    if (showRoutingChips) {
                        ChipGroupSeparator()
                    }
                    // Primary Auto chip (all LAN settings & inline chips expand underneath — no popup)
                    val autoLabel = when {
                        vPlusConfig.hostRoute == MoonlightHostRoute.LAN && hostDraft.isNotBlank() -> "Auto · LAN $hostDraft"
                        hostDraft.isNotBlank() -> "Auto · $hostDraft"
                        else -> "Auto"
                    }
                    FilterChip(
                        selected = isAutoOrLanRoute || showAutoLanChips,
                        onClick = {
                            if (!isAutoOrLanRoute) {
                                onUpdateVPlusConfig { it.copy(hostRoute = MoonlightHostRoute.AUTO_DUAL) }
                                showAutoLanChips = true
                            } else {
                                showAutoLanChips = !showAutoLanChips
                            }
                            showTailnetEditor = false
                            showWireGuardEditor = false
                            showAddHostEditor = false
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = if (showAutoLanChips) Icons.Filled.Close else Icons.Filled.Edit,
                                contentDescription = if (showAutoLanChips) "Hide LAN chips" else "Expand LAN chips",
                                modifier = Modifier.size(13.dp)
                            )
                        },
                        label = {
                            Text(
                                text = autoLabel,
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_route_auto")
                    )

                    if (showRoutingChips || vPlusConfig.hostRoute == MoonlightHostRoute.TAILNET) {
                        FilterChip(
                            selected = vPlusConfig.hostRoute == MoonlightHostRoute.TAILNET || showTailnetEditor,
                            onClick = {
                                val wasSelected = vPlusConfig.hostRoute == MoonlightHostRoute.TAILNET
                                onUpdateVPlusConfig { it.copy(hostRoute = MoonlightHostRoute.TAILNET) }
                                showAutoLanChips = false
                                showHostEditor = false
                                showTailnetEditor = if (wasSelected || tailnetDraft.isBlank()) !showTailnetEditor else false
                                if (showTailnetEditor) {
                                    showWireGuardEditor = false
                                    showAddHostEditor = false
                                }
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
                                    text = if (tailnetDraft.isNotBlank()) "Tailnet · $tailnetDraft" else "Tailnet",
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_route_tailnet")
                        )
                    }

                    if (showRoutingChips || vPlusConfig.hostRoute == MoonlightHostRoute.WIREGUARD) {
                        FilterChip(
                            selected = vPlusConfig.hostRoute == MoonlightHostRoute.WIREGUARD || showWireGuardEditor,
                            onClick = {
                                val wasSelected = vPlusConfig.hostRoute == MoonlightHostRoute.WIREGUARD
                                onUpdateVPlusConfig { it.copy(hostRoute = MoonlightHostRoute.WIREGUARD) }
                                showAutoLanChips = false
                                showHostEditor = false
                                showWireGuardEditor = if (wasSelected || effectiveWireGuardDraft.isBlank()) !showWireGuardEditor else false
                                if (showWireGuardEditor) {
                                    showTailnetEditor = false
                                    showAddHostEditor = false
                                }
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
                                    text = if (effectiveWireGuardDraft.isNotBlank()) "WireGuard · $effectiveWireGuardDraft" else "WireGuard",
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_route_wireguard")
                        )
                    }
                }
            }
            }

            // Inline LAN sub-chips opened by Auto (replaces standalone LAN tab and popups)
            AnimatedVisibility(
                visible = showEmbeddedControls && showAutoLanChips,
                enter = DockMotion.rowEnter,
                exit = DockMotion.rowExit
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = showHostEditor,
                        onClick = {
                            showHostEditor = !showHostEditor
                            if (showHostEditor) {
                                showTailnetEditor = false
                                showWireGuardEditor = false
                                showAddHostEditor = false
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (hostDraft.isNotBlank()) {
                                    stringResource(R.string.moonlight_lan_ip_fmt, hostDraft)
                                } else {
                                    stringResource(R.string.moonlight_set_lan_ip)
                                },
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_auto_lan_ip_chip")
                    )
                    FindHostActionChip(
                        isScanning = isScanningHosts,
                        onScan = onScanHosts,
                        testTag = "moonlight_find_host_btn"
                    )
                    FilterChip(
                        selected = vPlusConfig.hostRoute == MoonlightHostRoute.LAN,
                        onClick = {
                            val nextRoute = if (vPlusConfig.hostRoute == MoonlightHostRoute.LAN) {
                                MoonlightHostRoute.AUTO_DUAL
                            } else {
                                MoonlightHostRoute.LAN
                            }
                            onUpdateVPlusConfig { it.copy(hostRoute = nextRoute) }
                        },
                        label = {
                            Text(
                                text = if (vPlusConfig.hostRoute == MoonlightHostRoute.LAN) {
                                    stringResource(R.string.moonlight_lan_only_on)
                                } else {
                                    stringResource(R.string.moonlight_lan_only)
                                },
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_route_lan")
                    )
                    if (!showRoutingChips) {
                        FilterChip(
                            selected = vPlusConfig.hostRoute == MoonlightHostRoute.TAILNET || showTailnetEditor,
                            onClick = {
                                onUpdateVPlusConfig { it.copy(hostRoute = MoonlightHostRoute.TAILNET) }
                                showTailnetEditor = !showTailnetEditor
                                showHostEditor = false
                                showWireGuardEditor = false
                            },
                            label = {
                                Text(
                                    text = if (tailnetDraft.isNotBlank()) {
                                        stringResource(R.string.moonlight_tailnet_ip_fmt, tailnetDraft)
                                    } else {
                                        stringResource(R.string.moonlight_tailnet_ip_label)
                                    },
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_auto_tailnet_chip")
                        )
                        FilterChip(
                            selected = vPlusConfig.hostRoute == MoonlightHostRoute.WIREGUARD || showWireGuardEditor,
                            onClick = {
                                onUpdateVPlusConfig { it.copy(hostRoute = MoonlightHostRoute.WIREGUARD) }
                                showWireGuardEditor = !showWireGuardEditor
                                showHostEditor = false
                                showTailnetEditor = false
                            },
                            label = {
                                Text(
                                    text = if (effectiveWireGuardDraft.isNotBlank()) {
                                        stringResource(R.string.moonlight_wg_ip_fmt, effectiveWireGuardDraft)
                                    } else {
                                        stringResource(R.string.moonlight_wg_ip_label)
                                    },
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_auto_wg_chip")
                        )
                    }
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
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.moonlight_ping_host),
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_auto_ping_chip")
                    )
                }
            }

            // Row 2: Client Action + Multi-Host Switcher + Conditional Pair PIN + Sunshine UI + Ping
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (preferInstalledApp) {
                    if (showRoutingChips) {
                        PipelineActionChip(
                            label = stringResource(R.string.moonlight_launch_app_btn),
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            emphasized = true,
                            onClick = onLaunchInstalledApp,
                            testTag = "moonlight_pipeline_launch_app_btn"
                        )
                    }
                    if (!moduleState.isReady) {
                        PipelineActionChip(
                            label = stringResource(R.string.action_install_module),
                            icon = Icons.Filled.Download,
                            enabled = !moduleState.isInstalling,
                            onClick = onInstallModule,
                            testTag = "moonlight_install_module_btn"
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
                    if (showRoutingChips && !moonlightAppInstalled) {
                        PipelineActionChip(
                            label = stringResource(R.string.action_get_app),
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            onClick = onLaunchInstalledApp,
                            testTag = "moonlight_get_external_app_btn"
                        )
                    }
                } else {
                    if (sessionState.isStreaming || sessionState.isConnected || sessionState.isConnecting) {
                        PipelineActionChip(
                            label = if (sessionState.isConnecting && !sessionState.isConnected && !sessionState.isStreaming) {
                                "Cancel"
                            } else {
                                stringResource(R.string.moonlight_disconnect_btn)
                            },
                            icon = Icons.Filled.LinkOff,
                            emphasized = true,
                            onClick = { onStopEmbeddedStream(false) },
                            testTag = "moonlight_disconnect_btn"
                        )
                        if (sessionState.isStreaming || sessionState.isConnected) {
                            PipelineActionChip(
                                label = stringResource(R.string.moonlight_quit_app_btn),
                                icon = Icons.Filled.Stop,
                                emphasized = true,
                                destructive = true,
                                onClick = { onStopEmbeddedStream(true) },
                                testTag = "moonlight_quit_app_btn"
                            )
                        }
                    } else if (showRoutingChips) {
                        PipelineActionChip(
                            label = stringResource(R.string.moonlight_start_embedded_btn),
                            icon = Icons.Filled.PlayArrow,
                            emphasized = true,
                            onClick = onStartEmbeddedStream,
                            testTag = "moonlight_embedded_toggle_btn"
                        )
                    }
                }

                val hasLeadingActionChip = when {
                    preferInstalledApp -> showRoutingChips || !moduleState.isReady
                    !moduleState.isReady -> true
                    sessionState.isStreaming || sessionState.isConnected || sessionState.isConnecting -> true
                    else -> showRoutingChips
                }
                val hasPairPinChip = showRoutingChips && showEmbeddedControls && activeEndpointDraft.isNotBlank() && !isConnectedOrPaired
                if (hasPairPinChip || sessionState.isPairing) {
                    PipelineActionChip(
                        label = sessionState.activePairPin?.let {
                            if (sessionState.isPairing) {
                                stringResource(R.string.moonlight_pin_cancel_fmt, it)
                            } else {
                                "PIN $it"
                            }
                        } ?: if (sessionState.isPairing) {
                            stringResource(R.string.moonlight_cancel_pair)
                        } else {
                            stringResource(R.string.moonlight_pair_pin)
                        },
                        icon = if (sessionState.isPairing) Icons.Filled.Close else Icons.Filled.Key,
                        enabled = true,
                        emphasized = sessionState.activePairPin != null || sessionState.isPairing,
                        destructive = sessionState.isPairing,
                        onClick = { onPairHost(activeEndpointDraft) },
                        testTag = "moonlight_pair_pin_btn"
                    )
                }

                if (showEmbeddedControls) {
                    if (hasLeadingActionChip || hasPairPinChip || sessionState.isPairing) {
                        ChipGroupSeparator()
                    }
                    vPlusConfig.savedHosts.forEach { host ->
                        val selected = host.id == (activeSavedHost?.id ?: "")
                        FilterChip(
                            selected = selected,
                            onClick = {
                                showHostEditor = false
                                showTailnetEditor = false
                                showWireGuardEditor = false
                                showAddHostEditor = false
                                onUpdateVPlusConfig { cfg ->
                                    cfg.copy(
                                        activeHostId = host.id,
                                        tailnetHost = host.tailnetHost,
                                        wireguardHost = host.wireguardHost
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (host.isPaired) Icons.Filled.Check else Icons.Filled.Computer,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = host.displayLabel(),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("sunshine_host_chip_${host.id}")
                        )
                    }

                    FilterChip(
                        selected = showAddHostEditor,
                        onClick = {
                            showAddHostEditor = !showAddHostEditor
                            if (showAddHostEditor) {
                                showHostEditor = false
                                showTailnetEditor = false
                                showWireGuardEditor = false
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.moonlight_host_short_label),
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("moonlight_add_host_chip")
                    )

                    ChipGroupSeparator()

                    PipelineActionChip(
                        label = stringResource(R.string.moonlight_open_sunshine_ui),
                        icon = Icons.Filled.Language,
                        onClick = onOpenSunshineWebUi,
                        testTag = "moonlight_open_sunshine_browser_btn"
                    )

                    if (showRoutingChips) {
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
                                    text = stringResource(R.string.moonlight_ping_short),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_probe_host_btn")
                        )
                    }
                }

                ChipGroupSeparator()
                if (moduleState.isReady) {
                    PipelineActionChip(
                        label = stringResource(R.string.action_disable),
                        icon = Icons.Filled.PowerSettingsNew,
                        onClick = onDisableModule,
                        testTag = "moonlight_disable_module_btn"
                    )
                }
                PipelineActionChip(
                    label = stringResource(R.string.action_remove),
                    icon = Icons.Filled.Close,
                    destructive = true,
                    onClick = onRemoveFromList,
                    testTag = "moonlight_remove_mode_btn"
                )
            }
        }

        if (showEmbeddedControls) {
            DiscoveredHostsStrip(
                hosts = discoveredHosts,
                activeHost = hostDraft,
                onSelectHost = onSelectDiscoveredHost,
                testTagPrefix = "moonlight_discovered_host"
            )
        }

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

        // Expandable inline LAN Host input (+ delete saved host if multiple exist)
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
                    onValueChange = ::updateActiveLanHost,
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
                if (vPlusConfig.savedHosts.size > 1 && activeSavedHost != null) {
                    IconButton(
                        onClick = {
                            val remaining = vPlusConfig.savedHosts.filterNot { it.id == activeSavedHost.id }
                            val nextActive = remaining.firstOrNull()
                            onUpdateVPlusConfig { cfg ->
                                cfg.copy(
                                    savedHosts = remaining,
                                    activeHostId = nextActive?.id.orEmpty(),
                                    tailnetHost = nextActive?.tailnetHost.orEmpty(),
                                    wireguardHost = nextActive?.wireguardHost.orEmpty()
                                )
                            }
                            if (nextActive != null) {
                                onUpdateHost(nextActive.lanHost)
                            }
                            showHostEditor = false
                        },
                        modifier = Modifier.testTag("moonlight_delete_host_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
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
        PipelineInlineFieldEditor(
            visible = showEmbeddedControls && showTailnetEditor,
            value = tailnetDraft,
            onValueChange = ::updateActiveTailnetHost,
            label = stringResource(R.string.moonlight_tailnet_host_short),
            placeholder = "100.x.y.z or pc.tailnet.ts.net",
            onDone = {
                if (tailnetDraft.isNotBlank()) onProbeHost(tailnetDraft)
                showTailnetEditor = false
            },
            testTag = "moonlight_tailnet_host_input",
            doneButtonTestTag = "moonlight_tailnet_host_done_btn"
        )

        // Expandable inline WireGuard IP input
        PipelineInlineFieldEditor(
            visible = showEmbeddedControls && showWireGuardEditor,
            value = wireguardDraft,
            onValueChange = ::updateActiveWireGuardHost,
            label = stringResource(R.string.moonlight_wireguard_host_short),
            placeholder = fallbackWireGuardIp.ifBlank { "10.66.66.2" },
            onDone = {
                val target = wireguardDraft.ifBlank { fallbackWireGuardIp }
                if (target.isNotBlank()) onProbeHost(target)
                showWireGuardEditor = false
            },
            testTag = "moonlight_wireguard_host_input",
            doneButtonTestTag = "moonlight_wireguard_host_done_btn"
        )

        // Expandable inline "+ Host" creator for adding additional Sunshine PCs
        AnimatedVisibility(
            visible = showEmbeddedControls && showAddHostEditor,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newHostNameDraft,
                        onValueChange = { newHostNameDraft = it.take(24) },
                        label = { Text(stringResource(R.string.moonlight_name_optional), maxLines = 1) },
                        placeholder = { Text("Living Room PC") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("moonlight_new_host_name_input")
                    )
                    OutlinedTextField(
                        value = newHostLanDraft,
                        onValueChange = { newHostLanDraft = it },
                        label = { Text(stringResource(R.string.moonlight_lan_ip_label), maxLines = 1) },
                        placeholder = { Text("192.168.1.50") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("moonlight_new_host_lan_input")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newHostTailnetDraft,
                        onValueChange = { newHostTailnetDraft = it },
                        label = { Text(stringResource(R.string.moonlight_tailnet_ip_label), maxLines = 1) },
                        placeholder = { Text("100.x.y.z or *.ts.net") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("moonlight_new_host_tailnet_input")
                    )
                    OutlinedTextField(
                        value = newHostWireGuardDraft,
                        onValueChange = { newHostWireGuardDraft = it },
                        label = { Text(stringResource(R.string.moonlight_wg_ip_label), maxLines = 1) },
                        placeholder = { Text(fallbackWireGuardIp.ifBlank { "10.66.66.2" }) },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("moonlight_new_host_wireguard_input")
                    )
                    val canSaveNew = newHostLanDraft.isNotBlank() || newHostTailnetDraft.isNotBlank() || newHostWireGuardDraft.isNotBlank()
                    IconButton(
                        enabled = canSaveNew,
                        onClick = {
                            val cleanLan = newHostLanDraft.trim()
                            val cleanTailnet = newHostTailnetDraft.trim()
                            val cleanWg = newHostWireGuardDraft.trim()
                            val created = SunshineHostProfile(
                                id = "host_${System.currentTimeMillis()}",
                                name = newHostNameDraft.trim(),
                                lanHost = cleanLan,
                                tailnetHost = cleanTailnet,
                                wireguardHost = cleanWg,
                                isPaired = false
                            )
                            val seededExisting = if (
                                vPlusConfig.savedHosts.isEmpty() &&
                                (hostDraft.isNotBlank() || tailnetDraft.isNotBlank() || wireguardDraft.isNotBlank())
                            ) {
                                listOf(
                                    SunshineHostProfile(
                                        id = "host_default",
                                        name = "",
                                        lanHost = hostDraft.trim(),
                                        tailnetHost = tailnetDraft.trim(),
                                        wireguardHost = wireguardDraft.trim(),
                                        isPaired = isConnectedOrPaired
                                    )
                                )
                            } else {
                                vPlusConfig.savedHosts
                            }
                            onUpdateVPlusConfig { cfg ->
                                cfg.copy(
                                    savedHosts = seededExisting + created,
                                    activeHostId = created.id,
                                    tailnetHost = created.tailnetHost,
                                    wireguardHost = created.wireguardHost
                                )
                            }
                            onUpdateHost(created.lanHost)
                            newHostNameDraft = ""
                            newHostLanDraft = ""
                            newHostTailnetDraft = ""
                            newHostWireGuardDraft = ""
                            showAddHostEditor = false
                        },
                        modifier = Modifier.testTag("moonlight_new_host_save_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = stringResource(R.string.action_save),
                            tint = if (canSaveNew) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        )
                    }
                    IconButton(
                        onClick = { showAddHostEditor = false },
                        modifier = Modifier.testTag("moonlight_new_host_cancel_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Show status/error line when active, pairing, querying, editing, or erroring
        AnimatedVisibility(
            visible = showEmbeddedControls && (
                sessionState.error != null ||
                    sessionState.activePairPin != null ||
                    sessionState.isQueryingHost ||
                    sessionState.isConnecting ||
                    sessionState.isConnected ||
                    showHostEditor ||
                    showTailnetEditor ||
                    showWireGuardEditor
                ),
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = sessionState.error ?: sessionState.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (sessionState.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (sessionState.error != null) 5 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("moonlight_pipeline_status_text")
                )
                if (isLaunchPermissionErrorMessage(sessionState.error)) {
                    PipelineActionChip(
                        label = stringResource(R.string.moonlight_open_clients_permissions_btn),
                        icon = Icons.Filled.Language,
                        emphasized = true,
                        onClick = onOpenSunshineWebUi,
                        testTag = "moonlight_permission_webui_btn"
                    )
                }
            }
        }
    }
}

