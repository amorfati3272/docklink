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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.ModuleInstallState
import com.example.core.tailnet.EmbeddedTailnetConfig
import com.example.core.tailnet.EmbeddedTailnetState
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.VpnLock
import com.example.ui.theme.MonoTextStyle
import kotlin.math.roundToInt

/**
 * Hub card for Tailscale / Embedded Tailnet module management, inline full Tailnet settings
 * (Control URL / Headscale, Auth Key, SOCKS5 Proxy, Exit Node, Subnet Routes, MagicDNS, MTU,
 * Local LAN bypass), and 1-tap Built-in Browser access.
 */
@Composable
fun EmbeddedTailnetCard(
    tailscaleAppInstalled: Boolean,
    systemTailscaleIp: String?,
    routingPreference: ClientRoutingPreference,
    moduleState: ModuleInstallState,
    tailnetConfig: EmbeddedTailnetConfig,
    tailnetState: EmbeddedTailnetState,
    onSetRoutingPreference: (ClientRoutingPreference) -> Unit,
    onInstallModule: () -> Unit,
    onSetModuleEnabled: (Boolean) -> Unit = {},
    onToggleEmbeddedConnect: () -> Unit,
    onOpenTailscaleApp: () -> Unit,
    onUpdateConfig: (EmbeddedTailnetConfig, reconnectIfConnected: Boolean) -> Unit,
    onOpenBuiltInBrowser: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSettingsPanel by rememberSaveable { mutableStateOf(false) }

    val preferInstalledApp = tailscaleAppInstalled &&
        routingPreference != ClientRoutingPreference.EMBEDDED &&
        !tailnetState.isConnected

    MachinedCard(
        borderColor = when {
            tailnetState.isConnected -> MaterialTheme.colorScheme.primary
            systemTailscaleIp != null -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
        },
        modifier = modifier.animateContentSize(animationSpec = DockMotion.sizeSpring)
    ) {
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
                    imageVector = Icons.Filled.VpnLock,
                    contentDescription = null,
                    tint = if (tailnetState.isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = stringResource(R.string.tailnet_card_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = when {
                            tailnetState.isConnected -> tailnetState.statusDetail
                            preferInstalledApp && systemTailscaleIp != null -> "Tailscale App • $systemTailscaleIp"
                            preferInstalledApp -> stringResource(R.string.tailnet_using_installed_app)
                            moduleState.isReady -> moduleState.statusDetail
                            else -> stringResource(R.string.tailnet_module_hint)
                        },
                        style = if (systemTailscaleIp != null || tailnetState.isConnected) MonoTextStyle else MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TelemetryPill(
                    label = when {
                        tailnetState.isConnected -> "EMBEDDED"
                        systemTailscaleIp != null -> "APP LIVE"
                        preferInstalledApp -> "APP"
                        moduleState.isReady -> "READY"
                        else -> "DISABLED"
                    },
                    dotColor = when {
                        tailnetState.isConnected || systemTailscaleIp != null -> MaterialTheme.colorScheme.secondary
                        moduleState.isReady || preferInstalledApp -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.tertiary
                    }
                )
                IconButton(
                    onClick = { showSettingsPanel = !showSettingsPanel },
                    modifier = Modifier.testTag("tailnet_config_btn")
                ) {
                    Icon(
                        imageVector = if (showSettingsPanel) Icons.Filled.ExpandLess else Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.tailnet_configure_cd),
                        tint = if (showSettingsPanel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Routing preference row: Auto (Prefer App) / Embedded / External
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
                                    if (tailscaleAppInstalled) "Auto (App)" else "Auto"
                                ClientRoutingPreference.EMBEDDED -> "Embedded"
                                ClientRoutingPreference.EXTERNAL_APP -> "External"
                            },
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("tailnet_routing_${pref.id}")
                )
            }
        }

        if (moduleState.isInstalling) {
            Spacer(Modifier.height(6.dp))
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

        if (!tailnetState.error.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = tailnetState.error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(Modifier.height(10.dp))

        // Primary actions: Use Installed App or Install/Toggle Embedded Tailnet + Remove toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (preferInstalledApp) {
                Button(
                    onClick = onOpenTailscaleApp,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("tailnet_open_app_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.tailnet_open_app), fontWeight = FontWeight.Bold, maxLines = 1)
                }
                if (!moduleState.isReady) {
                    OutlinedButton(
                        onClick = onInstallModule,
                        enabled = !moduleState.isInstalling,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tailnet_install_module_btn")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_install_module), maxLines = 1)
                    }
                } else {
                    FilledTonalButton(
                        onClick = onToggleEmbeddedConnect,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tailnet_connect_embedded_btn")
                    ) {
                        Text(stringResource(R.string.tailnet_use_embedded), maxLines = 1)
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
                        .testTag("tailnet_install_module_btn")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.tailnet_install_module), fontWeight = FontWeight.Bold, maxLines = 1)
                }
                if (!tailscaleAppInstalled) {
                    OutlinedButton(
                        onClick = onOpenTailscaleApp,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tailnet_get_app_btn")
                    ) {
                        Text(stringResource(R.string.action_get_app), maxLines = 1)
                    }
                }
            } else {
                Button(
                    onClick = onToggleEmbeddedConnect,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (tailnetState.isConnected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        contentColor = if (tailnetState.isConnected) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("tailnet_toggle_embedded_btn")
                ) {
                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (tailnetState.isConnected) stringResource(R.string.tailnet_disconnect_embedded)
                        else stringResource(R.string.tailnet_connect_embedded),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            if (moduleState.isReady) {
                OutlinedButton(
                    onClick = { onSetModuleEnabled(false) },
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tailnet_remove_module_btn")
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(4.dp))
                    Text("Remove", maxLines = 1)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Always-available Built-in Browser button
            FilledTonalButton(
                onClick = onOpenBuiltInBrowser,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("tailnet_open_builtin_browser_btn")
            ) {
                Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_open_builtin_browser),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = { showSettingsPanel = !showSettingsPanel },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("tailnet_expand_settings_btn")
            ) {
                Icon(
                    imageVector = if (showSettingsPanel) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("Settings", maxLines = 1)
            }
        }

        AnimatedVisibility(
            visible = showSettingsPanel,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            InlineTailnetSettingsPanel(
                tailnetConfig = tailnetConfig,
                tailnetState = tailnetState,
                onSave = onUpdateConfig
            )
        }
    }
}

@Composable
private fun InlineTailnetSettingsPanel(
    tailnetConfig: EmbeddedTailnetConfig,
    tailnetState: EmbeddedTailnetState,
    onSave: (EmbeddedTailnetConfig, reconnectIfConnected: Boolean) -> Unit
) {
    var controlUrl by remember(tailnetConfig.controlUrl) { mutableStateOf(tailnetConfig.controlUrl) }
    var hostname by remember(tailnetConfig.hostname) { mutableStateOf(tailnetConfig.hostname) }
    var authKey by remember(tailnetConfig.authKey) { mutableStateOf(tailnetConfig.authKey) }
    var revealAuthKey by remember { mutableStateOf(false) }
    var upstreamProxy by remember(tailnetConfig.upstreamProxyAddress) { mutableStateOf(tailnetConfig.upstreamProxyAddress) }
    var exitNode by remember(tailnetConfig.exitNode) { mutableStateOf(tailnetConfig.exitNode) }
    var advertiseRoutes by remember(tailnetConfig.advertiseRoutes) { mutableStateOf(tailnetConfig.advertiseRoutes) }
    var acceptDns by remember(tailnetConfig.acceptDns) { mutableStateOf(tailnetConfig.acceptDns) }
    var acceptRoutes by remember(tailnetConfig.acceptRoutes) { mutableStateOf(tailnetConfig.acceptRoutes) }
    var bypassLocalLan by remember(tailnetConfig.bypassLocalLan) { mutableStateOf(tailnetConfig.bypassLocalLan) }
    var useBuiltInBrowser by remember(tailnetConfig.useBuiltInBrowserForTailnet) {
        mutableStateOf(tailnetConfig.useBuiltInBrowserForTailnet)
    }
    var mtu by remember(tailnetConfig.mtu) { mutableStateOf(tailnetConfig.mtu.coerceIn(1100, 1500)) }

    fun buildConfig(): EmbeddedTailnetConfig = EmbeddedTailnetConfig(
        controlUrl = controlUrl.trim().ifBlank { EmbeddedTailnetConfig.DEFAULT_CONTROL_URL },
        hostname = hostname.trim().ifBlank { "docklink-android" },
        authKey = authKey.trim(),
        upstreamProxyAddress = upstreamProxy.trim(),
        useBuiltInBrowserForTailnet = useBuiltInBrowser,
        acceptDns = acceptDns,
        acceptRoutes = acceptRoutes,
        exitNode = exitNode.trim(),
        advertiseRoutes = advertiseRoutes.trim(),
        bypassLocalLan = bypassLocalLan,
        mtu = mtu.coerceIn(1100, 1500)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Text(
            text = "TAILNET NODE & PROXY SETTINGS",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )

        // Control Plane quick presets (Tailscale Cloud vs Headscale)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val isOfficial = controlUrl.trim().equals(EmbeddedTailnetConfig.DEFAULT_CONTROL_URL, ignoreCase = true)
            FilterChip(
                selected = isOfficial,
                onClick = { controlUrl = EmbeddedTailnetConfig.DEFAULT_CONTROL_URL },
                label = { Text("Tailscale Cloud", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("tailnet_preset_cloud")
            )
            FilterChip(
                selected = !isOfficial,
                onClick = {
                    if (isOfficial) controlUrl = EmbeddedTailnetConfig.DEFAULT_HEADSCALE_HINT
                },
                label = { Text("Headscale (Self-Hosted)", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("tailnet_preset_headscale")
            )
        }

        OutlinedTextField(
            value = controlUrl,
            onValueChange = { controlUrl = it },
            label = { Text("Control URL (Tailscale / Headscale)") },
            singleLine = true,
            textStyle = MonoTextStyle,
            modifier = Modifier.fillMaxWidth().testTag("tailnet_control_url_input")
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = hostname,
                onValueChange = { hostname = it },
                label = { Text("Node Hostname") },
                singleLine = true,
                textStyle = MonoTextStyle,
                modifier = Modifier.weight(1f).testTag("tailnet_hostname_input")
            )
            OutlinedTextField(
                value = upstreamProxy,
                onValueChange = { upstreamProxy = it },
                label = { Text("SOCKS5 Proxy") },
                placeholder = { Text("127.0.0.1:1055") },
                singleLine = true,
                textStyle = MonoTextStyle,
                modifier = Modifier.weight(1f).testTag("tailnet_proxy_input")
            )
        }

        OutlinedTextField(
            value = authKey,
            onValueChange = { authKey = it },
            label = { Text("Pre-Auth Key (optional tskey-auth-...)") },
            singleLine = true,
            visualTransformation = if (revealAuthKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { revealAuthKey = !revealAuthKey }) {
                    Text(if (revealAuthKey) "Hide" else "Show")
                }
            },
            textStyle = MonoTextStyle,
            modifier = Modifier.fillMaxWidth().testTag("tailnet_authkey_input")
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = exitNode,
                onValueChange = { exitNode = it },
                label = { Text("Exit Node (optional)") },
                placeholder = { Text("100.x.y.z or node.ts.net") },
                singleLine = true,
                textStyle = MonoTextStyle,
                modifier = Modifier.weight(1f).testTag("tailnet_exit_node_input")
            )
            OutlinedTextField(
                value = advertiseRoutes,
                onValueChange = { advertiseRoutes = it },
                label = { Text("Subnet Routes") },
                placeholder = { Text("192.168.1.0/24") },
                singleLine = true,
                textStyle = MonoTextStyle,
                modifier = Modifier.weight(1f).testTag("tailnet_subnet_routes_input")
            )
        }

        // WireGuard MTU slider
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("WireGuard MTU", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text("$mtu B", style = MonoTextStyle, color = MaterialTheme.colorScheme.primary)
            }
            Slider(
                value = mtu.toFloat(),
                onValueChange = { mtu = it.roundToInt().coerceIn(1100, 1500) },
                valueRange = 1100f..1500f,
                steps = 39,
                modifier = Modifier.fillMaxWidth().testTag("tailnet_mtu_slider")
            )
        }

        TailnetSwitchRow(
            title = "Accept MagicDNS (*.ts.net)",
            subtitle = "Resolve Tailnet node names remotely via the userspace SOCKS5 bridge.",
            checked = acceptDns,
            onCheckedChange = { acceptDns = it },
            testTag = "tailnet_accept_dns_switch"
        )
        TailnetSwitchRow(
            title = "Accept Subnet Routes",
            subtitle = "Allow reaching advertised LAN subnets on remote Tailnet routers.",
            checked = acceptRoutes,
            onCheckedChange = { acceptRoutes = it },
            testTag = "tailnet_accept_routes_switch"
        )
        TailnetSwitchRow(
            title = "Bypass Proxy for Local LAN",
            subtitle = "Connect directly to 192.168.x.x / 10.x.x.x / localhost targets without SOCKS5 overhead.",
            checked = bypassLocalLan,
            onCheckedChange = { bypassLocalLan = it },
            testTag = "tailnet_bypass_lan_switch"
        )
        TailnetSwitchRow(
            title = stringResource(R.string.tailnet_default_builtin_browser),
            subtitle = "Route Home PC dashboards and *.ts.net portals through DockLink's proxied WebView.",
            checked = useBuiltInBrowser,
            onCheckedChange = { useBuiltInBrowser = it },
            testTag = "tailnet_builtin_browser_switch"
        )

        // Diagnostics summary box
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "BRIDGE DIAGNOSTICS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = buildString {
                        append(if (tailnetState.isConnected) "Bridge :${tailnetState.localBridgePort}" else "Bridge Idle")
                        tailnetState.controlLatencyMs?.let { append(" · Control ${it}ms") }
                        append(if (tailnetState.upstreamProxyActive) " · SOCKS5 UP" else " · Direct")
                        append(" · MTU ${if (tailnetState.isConnected) tailnetState.effectiveMtu else mtu}")
                    },
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { onSave(buildConfig(), true) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("tailnet_config_save_btn")
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (tailnetState.isConnected) "Save & Reconnect" else "Save Settings", maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    controlUrl = EmbeddedTailnetConfig.DEFAULT_CONTROL_URL
                    hostname = "docklink-android"
                    authKey = ""
                    upstreamProxy = "127.0.0.1:1055"
                    exitNode = ""
                    advertiseRoutes = ""
                    acceptDns = true
                    acceptRoutes = true
                    bypassLocalLan = true
                    useBuiltInBrowser = true
                    mtu = 1280
                    onSave(EmbeddedTailnetConfig(), false)
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("tailnet_config_reset_btn")
            ) {
                Text("Reset", maxLines = 1)
            }
        }
    }
}

@Composable
private fun TailnetSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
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
