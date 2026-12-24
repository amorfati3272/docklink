package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.ModuleInstallState
import com.example.core.wireguard.EmbeddedWireGuardConfig
import com.example.core.wireguard.EmbeddedWireGuardState
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.Security
import com.example.ui.theme.MonoTextStyle

/**
 * Hub card for **WireGuard / Userspace Bridge** matching TailnetCard.
 * Zero VpnService permission — pure userspace HTTP/CONNECT + SOCKS5 bridge.
 */
@Composable
fun EmbeddedWireGuardCard(
    wireguardAppInstalled: Boolean,
    routingPreference: ClientRoutingPreference,
    moduleState: ModuleInstallState,
    config: EmbeddedWireGuardConfig,
    state: EmbeddedWireGuardState,
    onSetRoutingPreference: (ClientRoutingPreference) -> Unit,
    onSetModuleEnabled: (Boolean) -> Unit,
    onToggleConnect: () -> Unit,
    onOpenWireGuardApp: () -> Unit,
    onUpdateConfig: (EmbeddedWireGuardConfig, reconnectIfConnected: Boolean) -> Unit,
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    var showPrivateKey by rememberSaveable { mutableStateOf(false) }
    var showPsk by rememberSaveable { mutableStateOf(false) }

    MachinedCard(
        borderColor = when {
            state.isConnected -> MaterialTheme.colorScheme.primary
            moduleState.isReady -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        modifier = modifier.animateContentSize(animationSpec = DockMotion.sizeSpring)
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
                    imageVector = Icons.Filled.Security,
                    contentDescription = null,
                    tint = if (state.isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text("WireGuard", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = when {
                            state.isConnected -> state.statusDetail
                            state.isConnecting -> state.statusDetail
                            !moduleState.isReady -> "Disabled · external app only"
                            wireguardAppInstalled -> "Userspace bridge ready · app installed"
                            else -> "Userspace bridge ready · no VpnService"
                        },
                        style = if (state.isConnected) MonoTextStyle else MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            TelemetryPill(
                label = when {
                    state.isConnected -> "WG LIVE"
                    state.isConnecting -> "CONNECTING"
                    moduleState.isReady -> "READY"
                    else -> "DISABLED"
                },
                dotColor = when {
                    state.isConnected -> MaterialTheme.colorScheme.secondary
                    state.isConnecting -> MaterialTheme.colorScheme.tertiary
                    moduleState.isReady -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.tertiary
                }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PipelineRoutingChips(
                selected = routingPreference,
                onSelect = onSetRoutingPreference,
                autoLabel = ClientRoutingPreference.AUTO_PREFER_APP.label,
                embeddedLabel = "WireGuard",
                externalLabel = "WireGuard",
                chipModifier = Modifier
            )
        }

        state.error?.let { err ->
            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (moduleState.isReady) {
                Button(
                    onClick = onToggleConnect,
                    colors = if (state.isConnected) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hub_wireguard_connect_btn")
                ) {
                    Icon(Icons.Filled.PowerSettingsNew, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            state.isConnected -> "Disconnect"
                            state.isConnecting -> "Starting…"
                            else -> "Start Bridge"
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = { onSetModuleEnabled(false) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("hub_wireguard_remove_btn")
                ) {
                    Icon(Icons.Filled.Delete, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(4.dp))
                    Text("Remove", maxLines = 1)
                }
            } else {
                Button(
                    onClick = { onSetModuleEnabled(true) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hub_wireguard_enable_btn")
                ) {
                    Icon(Icons.Filled.Download, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Enable WireGuard Bridge", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.material3.FilledTonalButton(
                onClick = onOpenWireGuardApp,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hub_wireguard_open_app_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (wireguardAppInstalled) "Open WireGuard" else "Get WireGuard",
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HubSettingsToggleButton(
                expanded = expanded,
                onClick = { expanded = !expanded },
                testTag = "hub_wireguard_settings_btn"
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Diagnostics: Proxy ${state.localProxyRule ?: "Stopped"} · Upstream ${if (state.upstreamProxyActive) "Active" else "Off"}",
                            style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize)
                        )
                        Text(
                            "Endpoint: ${if (state.endpointReachable) "Reachable (${state.endpointLatencyMs ?: "?"}ms)" else "Unchecked"} · MTU ${state.effectiveMtu}",
                            style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = config.endpoint,
                        onValueChange = { v -> onUpdateConfig(config.copy(endpoint = v), false) },
                        label = { Text("Endpoint (host:51820)") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = config.peerIp,
                        onValueChange = { v -> onUpdateConfig(config.copy(peerIp = v), false) },
                        label = { Text("Default Peer IP") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(0.9f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = config.tunnelIp,
                        onValueChange = { v -> onUpdateConfig(config.copy(tunnelIp = v), false) },
                        label = { Text("Tunnel IP") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = config.allowedIps,
                        onValueChange = { v -> onUpdateConfig(config.copy(allowedIps = v), false) },
                        label = { Text("Allowed IPs") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = config.peerPublicKey,
                    onValueChange = { v -> onUpdateConfig(config.copy(peerPublicKey = v), false) },
                    label = { Text("Peer Public Key") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = config.privateKey,
                    onValueChange = { v -> onUpdateConfig(config.copy(privateKey = v), false) },
                    label = { Text("Client Private Key") },
                    singleLine = true,
                    visualTransformation = if (showPrivateKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showPrivateKey = !showPrivateKey }) {
                            Text(if (showPrivateKey) "Hide" else "Show")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = config.presharedKey,
                    onValueChange = { v -> onUpdateConfig(config.copy(presharedKey = v), false) },
                    label = { Text("Preshared Key (optional)") },
                    singleLine = true,
                    visualTransformation = if (showPsk) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showPsk = !showPsk }) {
                            Text(if (showPsk) "Hide" else "Show")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = config.dnsServers,
                        onValueChange = { v -> onUpdateConfig(config.copy(dnsServers = v), false) },
                        label = { Text("DNS") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(0.9f)
                    )
                    OutlinedTextField(
                        value = config.upstreamProxyAddress,
                        onValueChange = { v -> onUpdateConfig(config.copy(upstreamProxyAddress = v), false) },
                        label = { Text("SOCKS5 Proxy") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1.1f)
                    )
                }
                val keepAlivePresets = listOf(0, 15, 25, 45, 60, 120)
                SettingOptionChipStrip(
                    title = "Persistent Keepalive",
                    valueBadge = if (config.persistentKeepaliveSec == 0) "Off" else "${config.persistentKeepaliveSec}s",
                    options = keepAlivePresets,
                    selected = keepAlivePresets.minByOrNull { kotlin.math.abs(it - config.persistentKeepaliveSec) } ?: 25,
                    labelOf = { if (it == 0) "Off" else "${it}s" },
                    onSelect = { sec -> onUpdateConfig(config.copy(persistentKeepaliveSec = sec), false) }
                )
                val mtuPresets = listOf(1200, 1280, 1360, 1420, 1500)
                SettingOptionChipStrip(
                    title = "MTU",
                    valueBadge = "${config.mtu} B",
                    options = mtuPresets,
                    selected = mtuPresets.minByOrNull { kotlin.math.abs(it - config.mtu) } ?: 1280,
                    labelOf = { "$it" },
                    onSelect = { m -> onUpdateConfig(config.copy(mtu = m), false) }
                )
                SettingToggleChipFlow(
                    items = listOf(
                        ToggleChipSpec(
                            label = "Bypass Local LAN",
                            selected = config.bypassLocalLan,
                            onToggle = { v -> onUpdateConfig(config.copy(bypassLocalLan = v), false) }
                        ),
                        ToggleChipSpec(
                            label = "Built-in Browser for WG Links",
                            selected = config.useBuiltInBrowserForWg,
                            onToggle = { v -> onUpdateConfig(config.copy(useBuiltInBrowserForWg = v), false) }
                        )
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(config.toWgQuickConfig()))
                            onNotify("Copied wg-quick config")
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Copy wg-quick")
                    }
                    Button(
                        onClick = { onUpdateConfig(config, true) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Apply & Reconnect")
                    }
                }
            }
        }
    }
}
