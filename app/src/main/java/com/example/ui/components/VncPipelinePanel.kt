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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
    modifier: Modifier = Modifier
) {
    var editingRoute by rememberSaveable { mutableStateOf<String?>(null) }
    var hostDraft by rememberSaveable { mutableStateOf("") }
    var showAppPicker by rememberSaveable { mutableStateOf(false) }

    val effectiveLan = vncConfig.lanHost.ifBlank { fallbackLanIp }
    val effectiveTn = vncConfig.tailnetHost.ifBlank { fallbackTailnetIp }
    val effectiveWg = vncConfig.wireguardHost.ifBlank { fallbackWireGuardIp }
    val resolvedHost = vncConfig.resolveEndpoint(fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp)
    val preferExternal = vncInstalled && routingPreference != ClientRoutingPreference.EMBEDDED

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
                        modifier = Modifier.testTag("vnc_routing_${pref.id}")
                    )
                }

                VncHostRoute.entries.forEach { route ->
                    val chipIp = when (route) {
                        VncHostRoute.AUTO -> ""
                        VncHostRoute.LAN -> effectiveLan
                        VncHostRoute.TAILNET -> effectiveTn
                        VncHostRoute.WIREGUARD -> effectiveWg
                    }
                    val isEditingThis = editingRoute == route.id
                    val selected = vncConfig.hostRoute == route || isEditingThis
                    val labelText = if (chipIp.isNotBlank() && route != VncHostRoute.AUTO) {
                        "${route.label} · $chipIp"
                    } else {
                        route.label
                    }
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (route == VncHostRoute.AUTO) {
                                onUpdateConfig { it.copy(hostRoute = route) }
                                editingRoute = null
                            } else {
                                val wasSelected = vncConfig.hostRoute == route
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
                        trailingIcon = if (route != VncHostRoute.AUTO) {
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
                        modifier = Modifier.testTag("vnc_route_${route.id}")
                    )
                }
            }

            // Row 2: Client Action + App Picker + External + Ping (matches Moonlight's PipelineActionChip strip)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (preferExternal) {
                    PipelineActionChip(
                        label = "Open $knownAppName",
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        emphasized = true,
                        onClick = onOpenVncApp,
                        testTag = "vnc_open_app_btn"
                    )
                    if (!moduleState.isReady) {
                        PipelineActionChip(
                            label = stringResource(R.string.action_install_module),
                            icon = Icons.Filled.Download,
                            enabled = !moduleState.isInstalling,
                            onClick = onEnableModule,
                            testTag = "vnc_enable_module_btn"
                        )
                    } else {
                        PipelineActionChip(
                            label = "Embedded",
                            icon = Icons.Filled.Monitor,
                            onClick = { onSetRoutingPreference(ClientRoutingPreference.EMBEDDED) },
                            testTag = "vnc_switch_embedded_btn"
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
                    PipelineActionChip(
                        label = "External",
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        onClick = onOpenVncApp,
                        testTag = "vnc_open_app_btn"
                    )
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
                    } else {
                        PipelineActionChip(
                            label = if (vncState.isConnecting) "Connecting…" else "Connect RFB",
                            icon = Icons.Filled.PlayArrow,
                            emphasized = true,
                            enabled = !vncState.isConnecting,
                            onClick = onConnectEmbedded,
                            testTag = "vnc_connect_embedded_btn"
                        )
                    }
                    PipelineActionChip(
                        label = "External",
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        onClick = onOpenVncApp,
                        testTag = "vnc_open_app_btn"
                    )
                }

                PipelineActionChip(
                    label = if (vncInstalled) "App · $knownAppName" else "Pick App",
                    icon = Icons.Filled.Computer,
                    onClick = { showAppPicker = true },
                    testTag = "vnc_pick_app_btn"
                )

                FilterChip(
                    selected = false,
                    enabled = !vncState.isProbing && resolvedHost.isNotBlank(),
                    onClick = onProbeHost,
                    leadingIcon = {
                        if (vncState.isProbing) {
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
                            text = "Ping :${vncConfig.port}",
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("vnc_probe_btn")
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

        // Show compact status/error line only when relevant (keeps idle height identical to Moonlight)
        AnimatedVisibility(
            visible = vncState.error != null ||
                vncState.isConnecting ||
                vncState.isProbing ||
                vncState.isConnected ||
                vncState.latencyMs != null ||
                editingRoute != null,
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

private enum class VncFeatureTab(val id: String, val label: String) {
    DISPLAY("display", "Display"),
    INPUT("input", "Input"),
    SESSION("session", "Session")
}

/**
 * Compact tabbed VNC parity panel inside StreamTuningCard matching QuickMoonlightForkPanel.
 */
@Composable
fun QuickVncFeaturesPanel(
    vncConfig: VncConfig,
    onUpdateConfig: ((VncConfig) -> VncConfig) -> Unit,
    onSpecialAction: (String) -> Unit,
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var activeTab by rememberSaveable { mutableStateOf(VncFeatureTab.DISPLAY) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("vnc_feature_config_panel")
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
                    VncFeatureTab.entries.forEach { tab ->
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
                            modifier = Modifier.testTag("vnc_feature_tab_${tab.id}")
                        )
                    }
                }
                IconButton(
                    onClick = {
                        onUpdateConfig { cfg ->
                            val defaults = VncConfig()
                            cfg.copy(
                                encoding = defaults.encoding,
                                colorDepth = defaults.colorDepth,
                                scaleMode = defaults.scaleMode,
                                inputMode = defaults.inputMode,
                                compressionLevel = defaults.compressionLevel,
                                jpegQuality = defaults.jpegQuality,
                                viewOnly = defaults.viewOnly,
                                sharedSession = defaults.sharedSession,
                                clipboardSync = defaults.clipboardSync,
                                useTls = defaults.useTls,
                                showRemoteCursor = defaults.showRemoteCursor,
                                ignoreBell = defaults.ignoreBell,
                                keepScreenAwake = defaults.keepScreenAwake,
                                autoReconnect = defaults.autoReconnect,
                                lowLatencyNoDelay = defaults.lowLatencyNoDelay
                            )
                        }
                    },
                    modifier = Modifier.testTag("vnc_feature_reset_btn")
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
                    modifier = Modifier.testTag("vnc_feature_close_btn")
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
                VncFeatureTab.DISPLAY -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VncScaleMode.entries.forEach { scale ->
                            FilterChip(
                                selected = vncConfig.scaleMode == scale,
                                onClick = { onUpdateConfig { it.copy(scaleMode = scale) } },
                                label = { Text(scale.label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("vnc_scale_${scale.id}")
                            )
                        }
                        VncColorDepth.entries.forEach { depth ->
                            FilterChip(
                                selected = vncConfig.colorDepth == depth,
                                onClick = { onUpdateConfig { it.copy(colorDepth = depth) } },
                                label = { Text(depth.label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("vnc_depth_${depth.id}")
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
                        VncEncoding.entries.forEach { enc ->
                            FilterChip(
                                selected = vncConfig.encoding == enc,
                                onClick = { onUpdateConfig { it.copy(encoding = enc) } },
                                label = { Text(enc.label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("vnc_enc_${enc.id}")
                            )
                        }
                        PipelineFeatureChip(
                            selected = vncConfig.showRemoteCursor,
                            label = "Cursor",
                            icon = Icons.Filled.TouchApp,
                            onClick = { onUpdateConfig { it.copy(showRemoteCursor = !it.showRemoteCursor) } },
                            testTag = "vnc_feat_cursor"
                        )
                        PipelineFeatureChip(
                            selected = vncConfig.lowLatencyNoDelay,
                            label = "LowDelay",
                            icon = Icons.Filled.Speed,
                            onClick = { onUpdateConfig { it.copy(lowLatencyNoDelay = !it.lowLatencyNoDelay) } },
                            testTag = "vnc_feat_nodelay"
                        )
                    }
                }

                VncFeatureTab.INPUT -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VncInputMode.entries.forEach { mode ->
                            FilterChip(
                                selected = vncConfig.inputMode == mode,
                                onClick = {
                                    onUpdateConfig {
                                        it.copy(inputMode = mode, viewOnly = mode == VncInputMode.VIEW_ONLY)
                                    }
                                },
                                label = { Text(mode.label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("vnc_input_${mode.id}")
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
                            selected = vncConfig.viewOnly,
                            label = "View Only",
                            icon = Icons.Filled.Monitor,
                            onClick = { onUpdateConfig { it.copy(viewOnly = !it.viewOnly) } },
                            testTag = "vnc_feat_view_only"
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
                        PipelineActionChip(
                            label = "Ctrl+Alt+Del",
                            icon = Icons.Filled.Key,
                            onClick = { onSpecialAction("Ctrl+Alt+Del") },
                            testTag = "vnc_panel_cad_btn"
                        )
                        PipelineActionChip(
                            label = "Refresh",
                            icon = Icons.Filled.Refresh,
                            onClick = { onSpecialAction("Refresh Frame") },
                            testTag = "vnc_panel_refresh_btn"
                        )
                    }
                }

                VncFeatureTab.SESSION -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PipelineFeatureChip(
                            selected = vncConfig.sharedSession,
                            label = "Shared",
                            icon = Icons.Filled.Computer,
                            onClick = { onUpdateConfig { it.copy(sharedSession = !it.sharedSession) } },
                            testTag = "vnc_feat_shared"
                        )
                        PipelineFeatureChip(
                            selected = vncConfig.useTls,
                            label = "TLS",
                            icon = Icons.Filled.Security,
                            onClick = { onUpdateConfig { it.copy(useTls = !it.useTls) } },
                            testTag = "vnc_feat_tls"
                        )
                        PipelineFeatureChip(
                            selected = vncConfig.autoReconnect,
                            label = "Auto Reconnect",
                            icon = Icons.Filled.PowerSettingsNew,
                            onClick = { onUpdateConfig { it.copy(autoReconnect = !it.autoReconnect) } },
                            testTag = "vnc_feat_autoreconnect"
                        )
                        PipelineFeatureChip(
                            selected = vncConfig.keepScreenAwake,
                            label = "Keep Awake",
                            icon = Icons.Filled.Monitor,
                            onClick = { onUpdateConfig { it.copy(keepScreenAwake = !it.keepScreenAwake) } },
                            testTag = "vnc_feat_awake"
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(3, 6, 9).forEach { level ->
                            FilterChip(
                                selected = vncConfig.jpegQuality == level,
                                onClick = { onUpdateConfig { it.copy(jpegQuality = level) } },
                                label = { Text("JPEG Q$level", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("vnc_jpeg_q$level")
                            )
                        }
                        listOf(1, 6, 9).forEach { comp ->
                            FilterChip(
                                selected = vncConfig.compressionLevel == comp,
                                onClick = { onUpdateConfig { it.copy(compressionLevel = comp) } },
                                label = { Text("Zlib $comp", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("vnc_comp_$comp")
                            )
                        }
                    }
                }
            }
        }
    }
}
