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
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.ModuleInstallState
import com.example.core.rdp.FreeRdpConfig
import com.example.core.rdp.FreeRdpSessionState
import com.example.core.rdp.RdpAudioMode
import com.example.core.rdp.RdpColorDepth
import com.example.core.rdp.RdpHostRoute
import com.example.core.rdp.RdpSecurityMode
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.Mic
import com.example.ui.icons.filled.Monitor
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.Speed
import com.example.ui.icons.filled.Storage
import com.example.ui.icons.filled.Tune
import com.example.ui.theme.MonoTextStyle

/**
 * Middle control slot in Stream screen for Windows RD
 * with internal FreeRDP X.224/NLA negotiation ($) and external app routing (#).
 * Matches MoonlightSetupSection's 2-row compact chip layout and styling.
 */
@Composable
fun RdpPipelinePanel(
    rdpInstalled: Boolean,
    freeRdpAppInstalled: Boolean,
    routingPreference: ClientRoutingPreference,
    moduleState: ModuleInstallState,
    rdpConfig: FreeRdpConfig,
    rdpState: FreeRdpSessionState,
    fallbackLanIp: String,
    fallbackTailnetIp: String,
    fallbackWireGuardIp: String,
    onSetRoutingPreference: (ClientRoutingPreference) -> Unit,
    onUpdateConfig: ((FreeRdpConfig) -> FreeRdpConfig) -> Unit,
    onEnableModule: () -> Unit,
    onProbeHost: () -> Unit,
    onConnectEmbedded: () -> Unit,
    onDisconnectEmbedded: () -> Unit,
    onOpenExternalRdp: (String) -> Unit,
    onDisableModule: () -> Unit = {},
    onRemoveFromList: () -> Unit = {},
    onNotify: (String) -> Unit = {},
    discoveredHosts: List<com.example.core.network.DiscoveredRemoteHost> = emptyList(),
    isScanningHosts: Boolean = false,
    onScanHosts: () -> Unit = {},
    onSelectDiscoveredHost: (com.example.core.network.DiscoveredRemoteHost) -> Unit = {},
    showRoutingChips: Boolean = true,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var editingRoute by rememberSaveable { mutableStateOf<String?>(null) }
    var hostDraft by rememberSaveable { mutableStateOf("") }

    val effectiveLan = rdpConfig.lanHost.ifBlank { fallbackLanIp }
    val effectiveTn = rdpConfig.tailnetHost.ifBlank { fallbackTailnetIp }
    val effectiveWg = rdpConfig.wireguardHost.ifBlank { fallbackWireGuardIp }
    val resolvedHost = rdpConfig.resolveEndpoint(fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp)
    val preferExternal = routingPreference == ClientRoutingPreference.EXTERNAL_APP

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = DockMotion.sizeSpring),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Rows 1-2: Client routing + merged LAN/Tailnet/WireGuard route chips + actions
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy((-10).dp)
        ) {
            // Row 1: Client Routing Chip + Merged IP Route Chips (embedded mode only)
            if (showRoutingChips || !preferExternal) {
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
                            testTagPrefix = "rdp_routing",
                            embeddedLabel = "RDP",
                            externalLabel = "RDP"
                        )
                        if (!preferExternal) ChipGroupSeparator()
                    }
                    if (!preferExternal) {
                        FindHostActionChip(
                            isScanning = isScanningHosts,
                            onScan = onScanHosts,
                            testTag = "rdp_find_host_btn"
                        )
                        RdpHostRoute.entries.forEach { route ->
                            val chipIp = when (route) {
                                RdpHostRoute.AUTO -> ""
                                RdpHostRoute.LAN -> effectiveLan
                                RdpHostRoute.TAILNET -> effectiveTn
                                RdpHostRoute.WIREGUARD -> effectiveWg
                            }
                            val isEditingThis = editingRoute == route.id
                            val selected = rdpConfig.hostRoute == route || isEditingThis
                            val labelText = if (chipIp.isNotBlank() && route != RdpHostRoute.AUTO) {
                                "${route.label} · $chipIp"
                            } else {
                                route.label
                            }
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (route == RdpHostRoute.AUTO) {
                                        onUpdateConfig { it.copy(hostRoute = route) }
                                        editingRoute = null
                                    } else {
                                        val wasSelected = rdpConfig.hostRoute == route
                                        onUpdateConfig { it.copy(hostRoute = route) }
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
                                trailingIcon = if (route != RdpHostRoute.AUTO) {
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
                                modifier = Modifier.testTag("rdp_route_${route.id}")
                            )
                        }
                    }
                }
            }

            // Row 2: Client Action (+ Copy xfreerdp + Ping in embedded mode only)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (preferExternal) {
                    if (showRoutingChips) {
                        PipelineActionChip(
                            label = if (freeRdpAppInstalled) "aFreeRDP" else "Windows RD",
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            emphasized = true,
                            onClick = { onOpenExternalRdp(resolvedHost) },
                            testTag = "rdp_open_external_btn"
                        )
                    }
                    if (!moduleState.isReady) {
                        PipelineActionChip(
                            label = stringResource(R.string.action_install_module),
                            icon = Icons.Filled.Download,
                            enabled = !moduleState.isInstalling,
                            onClick = onEnableModule,
                            testTag = "rdp_enable_freerdp_btn"
                        )
                    }
                } else if (!moduleState.isReady) {
                    PipelineActionChip(
                        label = "Enable RDP",
                        icon = Icons.Filled.Download,
                        emphasized = true,
                        enabled = !moduleState.isInstalling,
                        onClick = onEnableModule,
                        testTag = "rdp_enable_freerdp_btn"
                    )
                    if (showRoutingChips) {
                        PipelineActionChip(
                            label = "RDP",
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            onClick = { onOpenExternalRdp(resolvedHost) },
                            testTag = "rdp_open_external_btn"
                        )
                    }
                } else {
                    val hasNative = moduleState.hasNativeCore && rdpState.isNativeAvailable
                    if (rdpState.isConnected) {
                        PipelineActionChip(
                            label = "Disconnect",
                            icon = Icons.Filled.LinkOff,
                            emphasized = true,
                            destructive = true,
                            onClick = onDisconnectEmbedded,
                            testTag = "rdp_disconnect_btn"
                        )
                    } else if (showRoutingChips) {
                        PipelineActionChip(
                            label = when {
                                rdpState.isConnecting -> "Negotiating…"
                                hasNative -> "RDP"
                                else -> "Probe X.224"
                            },
                            icon = Icons.Filled.PlayArrow,
                            emphasized = hasNative && !rdpState.isConnecting,
                            enabled = !rdpState.isConnecting,
                            onClick = if (hasNative) onConnectEmbedded else onProbeHost,
                            testTag = "rdp_connect_freerdp_btn"
                        )
                    }
                    if (showRoutingChips) {
                        PipelineActionChip(
                            label = if (freeRdpAppInstalled) "aFreeRDP" else if (rdpInstalled) "Windows App" else "RDP App",
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            emphasized = !hasNative,
                            onClick = { onOpenExternalRdp(resolvedHost) },
                            testTag = "rdp_open_external_btn"
                        )
                    }
                }

                if (!preferExternal) {
                    if (showRoutingChips || !moduleState.isReady || rdpState.isConnected) {
                        ChipGroupSeparator()
                    }

                    PipelineActionChip(
                        label = "Copy xfreerdp",
                        icon = Icons.Filled.ContentCopy,
                        onClick = {
                            val cmd = rdpConfig.buildFreeRdpCommand(fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp)
                            clipboard.setText(AnnotatedString(cmd))
                            onNotify("Copied xfreerdp command")
                        },
                        testTag = "rdp_copy_cmd_btn"
                    )

                    FilterChip(
                        selected = false,
                        enabled = !rdpState.isProbing && resolvedHost.isNotBlank(),
                        onClick = onProbeHost,
                        leadingIcon = {
                            if (rdpState.isProbing) {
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
                                text = "Ping :${rdpConfig.port}",
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("rdp_probe_btn")
                    )
                }

                ChipGroupSeparator()
                if (moduleState.isReady) {
                    PipelineActionChip(
                        label = "Disable",
                        icon = Icons.Filled.PowerSettingsNew,
                        onClick = onDisableModule,
                        testTag = "rdp_disable_module_btn"
                    )
                }
                PipelineActionChip(
                    label = "Remove",
                    icon = Icons.Filled.Close,
                    destructive = true,
                    onClick = onRemoveFromList,
                    testTag = "rdp_remove_mode_btn"
                )
            }
        }

        if (!preferExternal) {
            DiscoveredHostsStrip(
                hosts = discoveredHosts,
                activeHost = effectiveLan,
                onSelectHost = onSelectDiscoveredHost,
                testTagPrefix = "rdp_discovered_host"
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

        // Expandable inline host editor
        AnimatedVisibility(
            visible = editingRoute != null,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            val routeEnum = RdpHostRoute.fromId(editingRoute)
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
                            text = "${routeEnum.label} Windows RD Host",
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    placeholder = { Text("192.168.1.100 or pc.tailnet.ts.net") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("rdp_host_input")
                )
                IconButton(
                    onClick = {
                        val clean = hostDraft.trim()
                        onUpdateConfig { cfg ->
                            when (routeEnum) {
                                RdpHostRoute.LAN -> cfg.copy(lanHost = clean)
                                RdpHostRoute.TAILNET -> cfg.copy(tailnetHost = clean)
                                RdpHostRoute.WIREGUARD -> cfg.copy(wireguardHost = clean)
                                RdpHostRoute.AUTO -> cfg
                            }
                        }
                        if (clean.isNotBlank()) onProbeHost()
                        editingRoute = null
                    },
                    modifier = Modifier.testTag("rdp_host_save_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.action_save),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Show compact status/error line only when relevant
        AnimatedVisibility(
            visible = rdpState.error != null ||
                rdpState.isConnecting ||
                rdpState.isProbing ||
                rdpState.isConnected ||
                rdpState.latencyMs != null ||
                editingRoute != null,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            val statusLine = buildString {
                append(resolvedHost.ifBlank { "No host set" })
                append(":${rdpConfig.port}")
                if (rdpState.negotiatedProtocol.isNotBlank()) append(" · ${rdpState.negotiatedProtocol}")
                if (rdpState.latencyMs != null) append(" · ${rdpState.latencyMs}ms")
                if (rdpState.statusDetail.isNotBlank()) append(" · ${rdpState.statusDetail}")
            }
            Text(
                text = rdpState.error ?: statusLine,
                style = MaterialTheme.typography.bodySmall,
                color = if (rdpState.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
    }
}

/**
 * Inline Windows RD (FreeRDP) display, audio/I/O, and security chips docked inside StreamTuningCard,
 * matching MoonlightDisplaySettingsSection's chip-row design.
 */
@Composable
fun FreeRdpDisplaySettingsSection(
    routingPreference: ClientRoutingPreference,
    moduleState: ModuleInstallState,
    rdpConfig: FreeRdpConfig,
    onUpdateConfig: ((FreeRdpConfig) -> FreeRdpConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val showEmbeddedControls = routingPreference != ClientRoutingPreference.EXTERNAL_APP
    AnimatedVisibility(
        visible = showEmbeddedControls,
        enter = DockMotion.panelEnter,
        exit = DockMotion.panelExit,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy((-8).dp)
        ) {
            // Row 1: Color Depth + GFX/AVC444, Resize, ClearType, Multi-Mon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RdpColorDepth.entries.forEach { depth ->
                    FilterChip(
                        selected = rdpConfig.colorDepth == depth,
                        onClick = { onUpdateConfig { it.copy(colorDepth = depth) } },
                        label = { Text(depth.label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("rdp_depth_${depth.id}")
                    )
                }
                ChipGroupSeparator()
                PipelineFeatureChip(
                    selected = rdpConfig.gfxRemoteFx,
                    label = "GFX/AVC444",
                    icon = Icons.Filled.Speed,
                    onClick = { onUpdateConfig { it.copy(gfxRemoteFx = !it.gfxRemoteFx) } },
                    testTag = "rdp_feat_gfx"
                )
                PipelineFeatureChip(
                    selected = rdpConfig.dynamicResize,
                    label = "Resize",
                    icon = Icons.Filled.Monitor,
                    onClick = { onUpdateConfig { it.copy(dynamicResize = !it.dynamicResize) } },
                    testTag = "rdp_feat_resize"
                )
                PipelineFeatureChip(
                    selected = rdpConfig.fontSmoothing,
                    label = "ClearType",
                    icon = Icons.Filled.Tune,
                    onClick = { onUpdateConfig { it.copy(fontSmoothing = !it.fontSmoothing) } },
                    testTag = "rdp_feat_cleartype"
                )
                PipelineFeatureChip(
                    selected = rdpConfig.multiMonitor,
                    label = "Multi-Mon",
                    icon = Icons.Filled.Monitor,
                    onClick = { onUpdateConfig { it.copy(multiMonitor = !it.multiMonitor) } },
                    testTag = "rdp_feat_multimon"
                )
            }

            // Row 2: Audio Mode + Clipboard, Drives, Mic Redirection
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RdpAudioMode.entries.forEach { audio ->
                    FilterChip(
                        selected = rdpConfig.audioMode == audio,
                        onClick = { onUpdateConfig { it.copy(audioMode = audio) } },
                        label = { Text(audio.label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("rdp_audio_${audio.id}")
                    )
                }
                ChipGroupSeparator()
                PipelineFeatureChip(
                    selected = rdpConfig.clipboardSync,
                    label = "Clipboard",
                    icon = Icons.Filled.Tune,
                    onClick = { onUpdateConfig { it.copy(clipboardSync = !it.clipboardSync) } },
                    testTag = "rdp_feat_clipboard"
                )
                PipelineFeatureChip(
                    selected = rdpConfig.driveRedirect,
                    label = "Drives",
                    icon = Icons.Filled.Storage,
                    onClick = { onUpdateConfig { it.copy(driveRedirect = !it.driveRedirect) } },
                    testTag = "rdp_feat_drives"
                )
                PipelineFeatureChip(
                    selected = rdpConfig.micRedirect,
                    label = "Mic",
                    icon = Icons.Filled.Mic,
                    onClick = { onUpdateConfig { it.copy(micRedirect = !it.micRedirect) } },
                    testTag = "rdp_feat_mic"
                )
            }

            // Row 3: Security Negotiation Mode + Trust Cert & Compression
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RdpSecurityMode.entries.forEach { sec ->
                    FilterChip(
                        selected = rdpConfig.securityMode == sec,
                        onClick = { onUpdateConfig { it.copy(securityMode = sec) } },
                        label = { Text(sec.label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("rdp_sec_${sec.id}")
                    )
                }
                ChipGroupSeparator()
                PipelineFeatureChip(
                    selected = rdpConfig.ignoreCertErrors,
                    label = "Ignore cert (export only)",
                    icon = Icons.Filled.Security,
                    onClick = { onUpdateConfig { it.copy(ignoreCertErrors = !it.ignoreCertErrors) } },
                    testTag = "rdp_feat_trust_cert"
                )
                PipelineFeatureChip(
                    selected = rdpConfig.compression,
                    label = "Compress",
                    icon = Icons.Filled.Tune,
                    onClick = { onUpdateConfig { it.copy(compression = !it.compression) } },
                    testTag = "rdp_feat_compression"
                )
            }
        }
    }
}
