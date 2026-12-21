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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.Security
import com.example.ui.theme.MonoTextStyle
import kotlin.math.roundToInt

/**
 * Hub card for **WireGuard / Userspace Bridge** matching EmbeddedTailnetCard.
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
                    Text("WireGuard (Embedded Bridge)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            state.isConnected -> state.statusDetail
                            !moduleState.isReady -> "Disabled · external WireGuard app only"
                            wireguardAppInstalled -> "Userspace bridge ready · app installed"
                            else -> "Userspace bridge ready · no VpnService"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (moduleState.isReady) {
                OutlinedButton(
                    onClick = { onSetModuleEnabled(false) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("hub_wireguard_remove_btn")
                ) {
                    Icon(Icons.Filled.Delete, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Remove")
                }
            } else {
                Button(
                    onClick = { onSetModuleEnabled(true) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("hub_wireguard_enable_btn")
                ) {
                    Icon(Icons.Filled.Download, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Enable")
                }
            }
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
                embeddedLabel = ClientRoutingPreference.EMBEDDED.label,
                externalLabel = ClientRoutingPreference.EXTERNAL_APP.label,
                chipModifier = Modifier.heightIn(min = 48.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (moduleState.isReady) {
                Button(
                    onClick = onToggleConnect,
                    colors = if (state.isConnected) {
                        ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("hub_wireguard_connect_btn")
                ) {
                    Icon(Icons.Filled.PowerSettingsNew, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            state.isConnected -> "Disconnect"
                            state.isConnecting -> "Starting…"
                            else -> "Start Bridge"
                        }
                    )
                }
            }
            OutlinedButton(
                onClick = onOpenWireGuardApp,
                modifier = Modifier.heightIn(min = 48.dp).testTag("hub_wireguard_open_app_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (wireguardAppInstalled) "WireGuard App" else "Get WireGuard")
            }
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Filled.Settings, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Settings")
                Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, Modifier.size(16.dp))
            }
        }

        if (state.error != null) {
            Text(state.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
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
                Text("Persistent Keepalive: ${config.persistentKeepaliveSec}s", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = config.persistentKeepaliveSec.toFloat(),
                    onValueChange = { v -> onUpdateConfig(config.copy(persistentKeepaliveSec = v.roundToInt()), false) },
                    valueRange = 0f..120f
                )
                Text("MTU: ${config.mtu}", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = config.mtu.toFloat(),
                    onValueChange = { v -> onUpdateConfig(config.copy(mtu = v.roundToInt()), false) },
                    valueRange = 1100f..1500f
                )
                CompactSwitchRow("Bypass Local LAN Subnets", config.bypassLocalLan) { v ->
                    onUpdateConfig(config.copy(bypassLocalLan = v), false)
                }
                CompactSwitchRow("Open WireGuard Links in Built-in Browser", config.useBuiltInBrowserForWg) { v ->
                    onUpdateConfig(config.copy(useBuiltInBrowserForWg = v), false)
                }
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
