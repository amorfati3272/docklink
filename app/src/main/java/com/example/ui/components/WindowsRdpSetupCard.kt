package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.example.ui.icons.filled.Computer
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.Mic
import com.example.ui.icons.filled.Monitor
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.Speed
import com.example.ui.icons.filled.Storage
import com.example.ui.icons.filled.Tune
import com.example.ui.theme.MonoTextStyle

/**
 * Middle control slot in Stream screen for Windows RD
 * with embedded FreeRDP X.224/NLA negotiation and external app routing (aFreeRDP / Windows App).
 * Matches MoonlightSetupSection's 2-row compact chip layout and styling.
 */
@Composable
fun WindowsRdpSetupCard(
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
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var editingRoute by rememberSaveable { mutableStateOf<String?>(null) }
    var hostDraft by rememberSaveable { mutableStateOf("") }

    val effectiveLan = rdpConfig.lanHost.ifBlank { fallbackLanIp }
    val effectiveTn = rdpConfig.tailnetHost.ifBlank { fallbackTailnetIp }
    val effectiveWg = rdpConfig.wireguardHost.ifBlank { fallbackWireGuardIp }
    val resolvedHost = rdpConfig.resolveEndpoint(fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp)
    val preferExternal = rdpInstalled && routingPreference != ClientRoutingPreference.EMBEDDED

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = DockMotion.sizeSpring),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Rows 1-2: Client routing + merged LAN/Tailnet/WireGuard route chips + actions (tight -10dp overlap matching Moonlight)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy((-10).dp)
        ) {
            // Row 1: Client Routing Chips (Auto / Embedded / External) + Merged IP Route Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ClientRoutingPreference.entries.forEach { pref ->
                    val shortLabel = when (pref) {
                        ClientRoutingPreference.AUTO_PREFER_APP -> "Auto"
                        ClientRoutingPreference.EMBEDDED -> "Embedded"
                        ClientRoutingPreference.EXTERNAL_APP -> "External"
                    }
                    FilterChip(
                        selected = routingPreference == pref,
                        onClick = { onSetRoutingPreference(pref) },
                        label = {
                            Text(
                                text = shortLabel,
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("rdp_routing_${pref.id}")
                    )
                }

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

            // Row 2: Client Action + External + Copy xfreerdp + Ping (matches Moonlight's PipelineActionChip strip)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (preferExternal) {
                    PipelineActionChip(
                        label = if (freeRdpAppInstalled) "Open aFreeRDP" else "Open Windows RD",
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        emphasized = true,
                        onClick = { onOpenExternalRdp(resolvedHost) },
                        testTag = "rdp_open_external_btn"
                    )
                    if (!moduleState.isReady) {
                        PipelineActionChip(
                            label = stringResource(R.string.action_install_module),
                            icon = Icons.Filled.Download,
                            enabled = !moduleState.isInstalling,
                            onClick = onEnableModule,
                            testTag = "rdp_enable_freerdp_btn"
                        )
                    } else {
                        PipelineActionChip(
                            label = "Embedded",
                            icon = Icons.Filled.Computer,
                            onClick = { onSetRoutingPreference(ClientRoutingPreference.EMBEDDED) },
                            testTag = "rdp_switch_embedded_btn"
                        )
                    }
                } else if (!moduleState.isReady) {
                    PipelineActionChip(
                        label = "Enable FreeRDP",
                        icon = Icons.Filled.Download,
                        emphasized = true,
                        enabled = !moduleState.isInstalling,
                        onClick = onEnableModule,
                        testTag = "rdp_enable_freerdp_btn"
                    )
                    PipelineActionChip(
                        label = "External",
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        onClick = { onOpenExternalRdp(resolvedHost) },
                        testTag = "rdp_open_external_btn"
                    )
                } else {
                    if (rdpState.isConnected) {
                        PipelineActionChip(
                            label = "Disconnect",
                            icon = Icons.Filled.LinkOff,
                            emphasized = true,
                            destructive = true,
                            onClick = onDisconnectEmbedded,
                            testTag = "rdp_disconnect_btn"
                        )
                    } else {
                        PipelineActionChip(
                            label = if (rdpState.isConnecting) "Negotiating…" else "Connect FreeRDP",
                            icon = Icons.Filled.PlayArrow,
                            emphasized = true,
                            enabled = !rdpState.isConnecting,
                            onClick = onConnectEmbedded,
                            testTag = "rdp_connect_freerdp_btn"
                        )
                    }
                    PipelineActionChip(
                        label = "External",
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        onClick = { onOpenExternalRdp(resolvedHost) },
                        testTag = "rdp_open_external_btn"
                    )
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

        // Expandable inline host editor (matches Moonlight's inline LAN/Tailnet editor)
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

        // Show compact status/error line only when relevant (keeps idle height identical to Moonlight)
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

private enum class FreeRdpFeatureTab(val id: String, val label: String) {
    DISPLAY("display", "Display"),
    IO("io", "Audio & I/O"),
    SECURITY("security", "Security")
}

/**
 * Compact tabbed FreeRDP parity panel inside StreamTuningCard matching QuickMoonlightForkPanel.
 */
@Composable
fun QuickFreeRdpFeaturesPanel(
    rdpConfig: FreeRdpConfig,
    onUpdateConfig: ((FreeRdpConfig) -> FreeRdpConfig) -> Unit,
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var activeTab by rememberSaveable { mutableStateOf(FreeRdpFeatureTab.DISPLAY) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("rdp_feature_config_panel")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FreeRdpFeatureTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = {
                                Text(
                                    text = tab.label,
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("rdp_feature_tab_${tab.id}")
                        )
                    }
                }
                IconButton(
                    onClick = {
                        onUpdateConfig { cfg ->
                            val defaults = FreeRdpConfig()
                            cfg.copy(
                                securityMode = defaults.securityMode,
                                colorDepth = defaults.colorDepth,
                                audioMode = defaults.audioMode,
                                gfxRemoteFx = defaults.gfxRemoteFx,
                                dynamicResize = defaults.dynamicResize,
                                clipboardSync = defaults.clipboardSync,
                                driveRedirect = defaults.driveRedirect,
                                micRedirect = defaults.micRedirect,
                                multiMonitor = defaults.multiMonitor,
                                ignoreCertErrors = defaults.ignoreCertErrors,
                                fontSmoothing = defaults.fontSmoothing,
                                compression = defaults.compression
                            )
                        }
                    },
                    modifier = Modifier.testTag("rdp_feature_reset_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.action_reset),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("rdp_feature_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when (activeTab) {
                FreeRdpFeatureTab.DISPLAY -> {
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
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                }

                FreeRdpFeatureTab.IO -> {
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
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                }

                FreeRdpFeatureTab.SECURITY -> {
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
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PipelineFeatureChip(
                            selected = rdpConfig.ignoreCertErrors,
                            label = "Trust Cert",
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
    }
}
