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

/**
 * Hub card for Tailscale / Tailnet module management, inline full Tailnet settings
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
    onOpenAuthUrl: (String) -> Unit = { _ -> onOpenBuiltInBrowser() },
    modifier: Modifier = Modifier
) {
    var showSettingsPanel by rememberSaveable { mutableStateOf(false) }

    val hasVerifiedTailnet = tailnetState.isConnected && tailnetState.hasActiveTailnetTransport
    val preferInstalledApp = tailscaleAppInstalled &&
        routingPreference != ClientRoutingPreference.EMBEDDED &&
        !hasVerifiedTailnet

    MachinedCard(
        borderColor = when {
            hasVerifiedTailnet -> MaterialTheme.colorScheme.primary
            tailnetState.localProxyAvailable -> MaterialTheme.colorScheme.tertiary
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
                    tint = if (hasVerifiedTailnet) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = if (tailnetConfig.isHeadscale || tailnetState.isHeadscaleControl) {
                            "Tailnet · Headscale"
                        } else {
                            stringResource(R.string.tailnet_card_title)
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = when {
                            hasVerifiedTailnet -> tailnetState.statusDetail
                            tailnetState.isConnecting -> tailnetState.statusDetail
                            tailnetState.pendingAuthUrl.isNotBlank() -> "Login required to authorize this node"
                            tailnetState.localProxyAvailable -> tailnetState.statusDetail
                            preferInstalledApp && systemTailscaleIp != null -> "Tailscale App • $systemTailscaleIp"
                            preferInstalledApp -> stringResource(R.string.tailnet_using_installed_app)
                            moduleState.isReady -> moduleState.statusDetail
                            else -> stringResource(R.string.tailnet_module_hint)
                        },
                        style = if (systemTailscaleIp != null || hasVerifiedTailnet) MonoTextStyle else MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            TelemetryPill(
                label = when {
                    tailnetState.vpnTunnelActive && tailnetState.handshakeEstablished ->
                        if (tailnetState.isHeadscaleControl) "HEADSCALE VPN" else "TAILNET VPN"
                    tailnetState.vpnTunnelActive -> "VPN TUN UP"
                    hasVerifiedTailnet -> "TAILNET LIVE"
                    tailnetState.pendingAuthUrl.isNotBlank() -> "LOGIN REQ"
                    tailnetState.isConnecting -> "CONNECTING"
                    tailnetState.localProxyAvailable -> "PROXY ONLY"
                    systemTailscaleIp != null -> "APP LIVE"
                    preferInstalledApp -> "APP"
                    moduleState.isReady -> "READY"
                    else -> "DISABLED"
                },
                dotColor = when {
                    tailnetState.vpnTunnelActive || hasVerifiedTailnet || systemTailscaleIp != null -> MaterialTheme.colorScheme.secondary
                    tailnetState.pendingAuthUrl.isNotBlank() || tailnetState.localProxyAvailable || tailnetState.isConnecting -> MaterialTheme.colorScheme.tertiary
                    moduleState.isReady || preferInstalledApp -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.tertiary
                }
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PipelineRoutingChips(
                selected = routingPreference,
                onSelect = onSetRoutingPreference,
                testTagPrefix = "tailnet_routing",
                autoLabel = if (tailscaleAppInstalled) stringResource(R.string.label_auto_app) else stringResource(R.string.label_auto),
                embeddedLabel = "Tailscale",
                externalLabel = "Tailscale",
                chipModifier = Modifier
            )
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

        val tailnetError = tailnetState.error
        if (!tailnetError.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = tailnetError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (tailnetState.pendingAuthUrl.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(
                onClick = { onOpenAuthUrl(tailnetState.pendingAuthUrl) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("tailnet_open_auth_url_btn")
            ) {
                Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Complete Tailscale / Headscale Login", fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }

        if (tailnetState.tailnetPeers.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tailnetState.tailnetPeers.take(6).forEach { peer ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(
                            1.dp,
                            if (peer.isOnline) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Text(
                            text = buildString {
                                append(if (peer.isOnline) "● " else "○ ")
                                append(peer.hostname.ifBlank { peer.tailnetIp })
                                if (peer.tailnetIp.isNotBlank()) append(" (${peer.tailnetIp})")
                            },
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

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
                        containerColor = if (hasVerifiedTailnet || tailnetState.localProxyAvailable) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        contentColor = if (hasVerifiedTailnet || tailnetState.localProxyAvailable) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("tailnet_toggle_embedded_btn")
                ) {
                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (hasVerifiedTailnet || tailnetState.localProxyAvailable) stringResource(R.string.tailnet_disconnect_embedded)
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
                Text(stringResource(R.string.nav_settings), maxLines = 1)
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
    val clipboard = LocalClipboardManager.current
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
    val hasVerifiedTailnet = tailnetState.isConnected && tailnetState.hasActiveTailnetTransport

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
                modifier = Modifier.testTag("tailnet_preset_cloud")
            )
            FilterChip(
                selected = !isOfficial,
                onClick = {
                    if (isOfficial) controlUrl = EmbeddedTailnetConfig.DEFAULT_HEADSCALE_HINT
                },
                label = { Text("Headscale (Self-Hosted)", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("tailnet_preset_headscale")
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

        val mtuPresets = listOf(1200, 1280, 1360, 1420, 1500)
        SettingOptionChipStrip(
            title = "WireGuard MTU",
            valueBadge = "$mtu B",
            options = mtuPresets,
            selected = mtuPresets.minByOrNull { kotlin.math.abs(it - mtu) } ?: 1280,
            labelOf = { "$it" },
            onSelect = { mtu = it },
            testTagPrefix = "tailnet_mtu"
        )

        SettingToggleChipFlow(
            items = listOf(
                ToggleChipSpec(
                    label = "MagicDNS (*.ts.net)",
                    selected = acceptDns,
                    onToggle = { acceptDns = it },
                    testTag = "tailnet_accept_dns_switch"
                ),
                ToggleChipSpec(
                    label = "Subnet Routes",
                    selected = acceptRoutes,
                    onToggle = { acceptRoutes = it },
                    testTag = "tailnet_accept_routes_switch"
                ),
                ToggleChipSpec(
                    label = "Bypass Local LAN",
                    selected = bypassLocalLan,
                    onToggle = { bypassLocalLan = it },
                    testTag = "tailnet_bypass_lan_switch"
                ),
                ToggleChipSpec(
                    label = stringResource(R.string.tailnet_default_builtin_browser),
                    selected = useBuiltInBrowser,
                    onToggle = { useBuiltInBrowser = it },
                    testTag = "tailnet_builtin_browser_switch"
                )
            )
        )

        if (tailnetState.nodeKeyPublic.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Node Key: ${tailnetState.nodeKeyPublic.take(24)}…",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(tailnetState.nodeKeyPublic))
                }) {
                    Text("Copy NodeKey")
                }
            }
        }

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
                    text = if (tailnetState.isHeadscaleControl || tailnetConfig.isHeadscale) {
                        "HEADSCALE & TS2021 DIAGNOSTICS"
                    } else {
                        "TAILNET & WIREGUARD DIAGNOSTICS"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = buildString {
                        when {
                            tailnetState.vpnTunnelActive -> {
                                append("TUN ${tailnetState.nodeIpV4.ifBlank { "UP" }}")
                                append(" · ${tailnetState.tailnetPeers.size} peers")
                                append(" · ↓${tailnetState.rxBytes / 1024L}KB ↑${tailnetState.txBytes / 1024L}KB")
                            }
                            hasVerifiedTailnet -> append("Bridge :${tailnetState.localBridgePort}")
                            tailnetState.localProxyAvailable -> append("Proxy :${tailnetState.localBridgePort}")
                            else -> append("Tunnel Idle")
                        }
                        tailnetState.controlLatencyMs?.let { append(" · Ctrl ${it}ms") }
                        if (tailnetState.derpRegionCount > 0) append(" · ${tailnetState.derpRegionCount} DERP")
                        append(" · MTU ${if (hasVerifiedTailnet || tailnetState.localProxyAvailable) tailnetState.effectiveMtu else mtu}")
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
                Text(if (hasVerifiedTailnet) "Save & Reconnect" else "Save Settings", maxLines = 1)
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
