package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.integrations.EcosystemLauncher
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.ModuleInstallState
import com.example.core.vnc.VncColorDepth
import com.example.core.vnc.VncConfig
import com.example.core.vnc.VncEncoding
import com.example.core.vnc.VncHostRoute
import com.example.core.vnc.VncInputMode
import com.example.core.vnc.VncScaleMode
import com.example.core.vnc.VncSessionState
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Computer
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.Key
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.Monitor
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.Speed
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Tune
import com.example.ui.theme.MonoTextStyle

/**
 * Middle control slot in Stream screen when RemoteMode.VNC is selected.
 * Matches MoonlightSetupSection's 2-row compact chip architecture and styling.
 */
@Composable
fun VncSetupSection(
    vncInstalled: Boolean,
    vncPackage: String,
    vncApps: List<EcosystemLauncher.InstalledAppOption>,
    routingPreference: ClientRoutingPreference,
    moduleState: ModuleInstallState,
    vncConfig: VncConfig,
    vncState: VncSessionState,
    fallbackLanIp: String,
    fallbackTailnetIp: String,
    fallbackWireGuardIp: String,
    onSetRoutingPreference: (ClientRoutingPreference) -> Unit,
    onUpdateConfig: ((VncConfig) -> VncConfig) -> Unit,
    onSelectVncApp: (String) -> Unit,
    onEnableModule: () -> Unit,
    onProbeHost: () -> Unit,
    onConnectEmbedded: () -> Unit,
    onDisconnectEmbedded: () -> Unit,
    onOpenVncApp: () -> Unit,
    onDisableModule: () -> Unit = {},
    onRemoveFromList: () -> Unit = {},
    discoveredHosts: List<com.example.core.network.DiscoveredRemoteHost> = emptyList(),
    isScanningHosts: Boolean = false,
    onScanHosts: () -> Unit = {},
    onSelectDiscoveredHost: (com.example.core.network.DiscoveredRemoteHost) -> Unit = {},
    showRoutingChips: Boolean = true,
    modifier: Modifier = Modifier
) {
    var editingRoute by rememberSaveable { mutableStateOf<String?>(null) }
    var hostDraft by rememberSaveable { mutableStateOf("") }
    var editingPassword by rememberSaveable { mutableStateOf(false) }
    var passwordDraft by rememberSaveable { mutableStateOf(vncConfig.password) }
    var showAppPicker by rememberSaveable { mutableStateOf(false) }
    var hasTappedFindHost by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(vncState.needsPassword) {
        if (vncState.needsPassword) {
            passwordDraft = vncConfig.password
            editingPassword = true
        }
    }

    val effectiveLan = vncConfig.lanHost.ifBlank { fallbackLanIp }
    val effectiveTn = vncConfig.tailnetHost.ifBlank { fallbackTailnetIp }
    val effectiveWg = vncConfig.wireguardHost.ifBlank { fallbackWireGuardIp }
    val resolvedHost = vncConfig.resolveEndpoint(fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp)
    val preferExternal = routingPreference == ClientRoutingPreference.EXTERNAL_APP

    val knownAppName = remember(vncPackage, vncApps) {
        vncApps.firstOrNull { it.packageName == vncPackage }?.appName
            ?: when (vncPackage) {
                EcosystemLauncher.PKG_AVNC -> "AVNC"
                EcosystemLauncher.PKG_BVNC -> "bVNC Pro"
                EcosystemLauncher.PKG_BVNC_FREE -> "bVNC Free"
                EcosystemLauncher.PKG_REALVNC -> "RealVNC"
                EcosystemLauncher.PKG_MULTIVNC -> "MultiVNC"
                else -> "VNC App"
            }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = DockMotion.sizeSpring),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Single scrollable row: Find Host (+ Host after tap) + discovered hosts + optional routing + actions + Pick App + Password
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!preferExternal) {
                FindHostActionChip(
                    isScanning = isScanningHosts,
                    onScan = {
                        hasTappedFindHost = true
                        onScanHosts()
                    },
                    testTag = "vnc_find_host_btn"
                )
                if (hasTappedFindHost || discoveredHosts.isNotEmpty()) {
                    AddHostActionChip(
                        selected = editingRoute != null,
                        onClick = {
                            if (editingRoute != null) {
                                editingRoute = null
                            } else {
                                hostDraft = effectiveLan
                                editingRoute = VncHostRoute.LAN.id
                            }
                        },
                        testTag = "vnc_add_host_chip"
                    )
                }
                InlineDiscoveredHostChips(
                    hosts = discoveredHosts,
                    activeHost = effectiveLan,
                    onSelectHost = onSelectDiscoveredHost,
                    testTagPrefix = "vnc_discovered_host"
                )
            }
            if (showRoutingChips) {
                if (!preferExternal) ChipGroupSeparator()
                PipelineRoutingChips(
                    selected = routingPreference,
                    onSelect = onSetRoutingPreference,
                    testTagPrefix = "vnc_routing",
                    embeddedLabel = "VNC",
                    externalLabel = "VNC"
                )
            }
            if (!preferExternal || showRoutingChips) {
                ChipGroupSeparator()
            }
                if (preferExternal) {
                    if (showRoutingChips) {
                        PipelineActionChip(
                            label = knownAppName,
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            emphasized = true,
                            onClick = onOpenVncApp,
                            testTag = "vnc_open_app_btn"
                        )
                    }
                    if (!moduleState.isReady) {
                        PipelineActionChip(
                            label = stringResource(R.string.action_install_module),
                            icon = Icons.Filled.Download,
                            enabled = !moduleState.isInstalling,
                            onClick = onEnableModule,
                            testTag = "vnc_enable_module_btn"
                        )
                    }
                } else if (!moduleState.isReady) {
                    PipelineActionChip(
                        label = "Enable VNC",
                        icon = Icons.Filled.Download,
                        emphasized = true,
                        enabled = !moduleState.isInstalling,
                        onClick = onEnableModule,
                        testTag = "vnc_enable_module_btn"
                    )
                    if (showRoutingChips) {
                        PipelineActionChip(
                            label = "VNC",
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            onClick = onOpenVncApp,
                            testTag = "vnc_open_app_btn"
                        )
                    }
                } else {
                    if (vncState.isConnected) {
                        PipelineActionChip(
                            label = "Disconnect",
                            icon = Icons.Filled.LinkOff,
                            emphasized = true,
                            destructive = true,
                            onClick = onDisconnectEmbedded,
                            testTag = "vnc_disconnect_btn"
                        )
                    } else if (showRoutingChips) {
                        PipelineActionChip(
                            label = if (vncState.isConnecting) "Connecting…" else "VNC",
                            icon = Icons.Filled.PlayArrow,
                            emphasized = true,
                            enabled = !vncState.isConnecting,
                            onClick = onConnectEmbedded,
                            testTag = "vnc_connect_embedded_btn"
                        )
                    }
                    if (showRoutingChips) {
                        PipelineActionChip(
                            label = "VNC",
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            onClick = onOpenVncApp,
                            testTag = "vnc_open_app_btn"
                        )
                    }
                }

                if (showRoutingChips || !moduleState.isReady || vncState.isConnected) {
                    ChipGroupSeparator()
                }

                PipelineActionChip(
                    label = if (vncInstalled) "App · $knownAppName" else "Pick App",
                    icon = Icons.Filled.Computer,
                    onClick = { showAppPicker = true },
                    testTag = "vnc_pick_app_btn"
                )

                if (!preferExternal) {
                    PipelineActionChip(
                        label = if (vncConfig.password.isNotEmpty()) "Password ✓" else "Password",
                        icon = Icons.Filled.Key,
                        emphasized = vncState.needsPassword,
                        onClick = {
                            if (!editingPassword) {
                                passwordDraft = vncConfig.password
                            }
                            editingPassword = !editingPassword
                        },
                        testTag = "vnc_password_toggle_btn"
                    )
                }
        }

        if (moduleState.isInstalling) {
            com.example.ui.components.common.DockLinearProgressBar(
                progress = { moduleState.downloadProgress.coerceIn(0.05f, 1f) },
                nodeCount = 5,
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
            val routeEnum = VncHostRoute.fromId(editingRoute)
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
                            text = "${routeEnum.label} VNC Host",
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    placeholder = { Text("192.168.1.100 or host:5900") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vnc_host_input")
                )
                IconButton(
                    onClick = {
                        val clean = hostDraft.trim()
                        onUpdateConfig { cfg ->
                            when (routeEnum) {
                                VncHostRoute.LAN -> cfg.copy(lanHost = clean)
                                VncHostRoute.TAILNET -> cfg.copy(tailnetHost = clean)
                                VncHostRoute.WIREGUARD -> cfg.copy(wireguardHost = clean)
                                VncHostRoute.AUTO -> cfg
                            }
                        }
                        if (clean.isNotBlank()) onProbeHost()
                        editingRoute = null
                    },
                    modifier = Modifier.testTag("vnc_host_save_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(R.string.action_save),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Expandable inline VNC password editor (auto-revealed if TightVNC / VNC server requires password)
        AnimatedVisibility(
            visible = editingPassword,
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
                    value = passwordDraft,
                    onValueChange = { passwordDraft = it },
                    label = {
                        Text(
                            text = "VNC Password",
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    placeholder = { Text("Enter TightVNC / VNC password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vnc_inline_password_input")
                )
                IconButton(
                    onClick = {
                        val nextPw = passwordDraft
                        onUpdateConfig { it.copy(password = nextPw) }
                        editingPassword = false
                        if (resolvedHost.isNotBlank()) onConnectEmbedded()
                    },
                    modifier = Modifier.testTag("vnc_inline_password_save_btn")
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
            visible = vncState.error != null ||
                vncState.isConnecting ||
                vncState.isProbing ||
                vncState.isConnected ||
                vncState.latencyMs != null ||
                editingRoute != null ||
                editingPassword,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            val statusLine = buildString {
                append(resolvedHost.ifBlank { "No host set" })
                append(":${vncConfig.port}")
                if (vncState.rfbVersion.isNotBlank()) append(" · ${vncState.rfbVersion}")
                if (vncState.latencyMs != null) append(" · ${vncState.latencyMs}ms")
                if (vncState.statusDetail.isNotBlank()) append(" · ${vncState.statusDetail}")
            }
            Text(
                text = vncState.error ?: statusLine,
                style = MaterialTheme.typography.bodySmall,
                color = if (vncState.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
    }

    if (showAppPicker) {
        val suggested = listOf(
            EcosystemLauncher.PKG_AVNC to "AVNC (Open Source)",
            EcosystemLauncher.PKG_BVNC_FREE to "bVNC Free (Open Source)",
            EcosystemLauncher.PKG_MULTIVNC to "MultiVNC (Open Source)",
            EcosystemLauncher.PKG_BVNC to "bVNC Pro",
            EcosystemLauncher.PKG_REALVNC to "RealVNC Viewer"
        )
        AlertDialog(
            onDismissRequest = { showAppPicker = false },
            title = { Text("Choose VNC App") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    suggested.forEach { (pkg, title) ->
                        val isInstalled = vncApps.any { it.packageName == pkg }
                        val isSelected = vncPackage == pkg
                        Surface(
                            onClick = {
                                onSelectVncApp(pkg)
                                showAppPicker = false
                            },
                            shape = MaterialTheme.shapes.medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        if (isInstalled) "Installed · $pkg" else "Not installed · $pkg",
                                        style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                        color = if (isInstalled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelected) {
                                    Icon(Icons.Filled.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                    vncApps.filter { app -> suggested.none { it.first == app.packageName } }.forEach { extra ->
                        val isSelected = vncPackage == extra.packageName
                        TextButton(
                            onClick = {
                                onSelectVncApp(extra.packageName)
                                showAppPicker = false
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(
                                "${extra.appName} (${extra.packageName})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppPicker = false }) { Text(stringResource(R.string.action_close)) }
            }
        )
    }
}

/**
 * Inline VNC display, compression, TLS/session, input, and action chips docked inside StreamTuningCard,
 * matching MoonlightDisplaySettingsSection's chip-row design.
 */
@Composable
fun VncDisplaySettingsSection(
    routingPreference: ClientRoutingPreference,
    moduleState: ModuleInstallState,
    vncConfig: VncConfig,
    onUpdateConfig: ((VncConfig) -> VncConfig) -> Unit,
    onSpecialAction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val showEmbeddedControls = routingPreference != ClientRoutingPreference.EXTERNAL_APP
    AnimatedVisibility(
        visible = showEmbeddedControls,
        enter = DockMotion.panelEnter,
        exit = DockMotion.panelExit,
        modifier = modifier
    ) {
        // Only settings actively wired into the embedded pure-Kotlin RFB client
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = true,
                onClick = {
                    val vals = VncEncoding.entries
                    val next = vals[(vals.indexOf(vncConfig.encoding) + 1) % vals.size]
                    onUpdateConfig { it.copy(encoding = next) }
                },
                label = {
                    Text(
                        text = "Enc · ${vncConfig.encoding.label}",
                        style = MonoTextStyle,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                modifier = Modifier.testTag("stream_vnc_quick_enc")
            )
            ChipGroupSeparator()
            PipelineFeatureChip(
                selected = vncConfig.lowLatencyNoDelay,
                label = "LowDelay",
                icon = Icons.Filled.Speed,
                onClick = { onUpdateConfig { it.copy(lowLatencyNoDelay = !it.lowLatencyNoDelay) } },
                testTag = "vnc_feat_nodelay"
            )
            PipelineFeatureChip(
                selected = vncConfig.sharedSession,
                label = "Shared",
                icon = Icons.Filled.Computer,
                onClick = { onUpdateConfig { it.copy(sharedSession = !it.sharedSession) } },
                testTag = "vnc_feat_shared"
            )
            PipelineFeatureChip(
                selected = vncConfig.clipboardSync,
                label = "Clipboard",
                icon = Icons.Filled.Tune,
                onClick = { onUpdateConfig { it.copy(clipboardSync = !it.clipboardSync) } },
                testTag = "vnc_feat_clipboard"
            )
            PipelineFeatureChip(
                selected = vncConfig.ignoreBell,
                label = "No Bell",
                icon = Icons.Filled.Tune,
                onClick = { onUpdateConfig { it.copy(ignoreBell = !it.ignoreBell) } },
                testTag = "vnc_feat_no_bell"
            )
            ChipGroupSeparator()
            PipelineActionChip(
                label = "Ctrl+Alt+Del",
                icon = Icons.Filled.Key,
                onClick = { onSpecialAction("Ctrl+Alt+Del") },
                testTag = "stream_vnc_quick_cad"
            )
            PipelineActionChip(
                label = "Refresh",
                icon = Icons.Filled.Refresh,
                onClick = { onSpecialAction("Refresh Frame") },
                testTag = "stream_vnc_quick_refresh"
            )
        }
    }
}
