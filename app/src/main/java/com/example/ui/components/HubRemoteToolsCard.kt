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
import androidx.compose.material3.FilterChip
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
import com.example.core.modules.ModuleInstallState
import com.example.core.remotetools.RemoteToolProtocol
import com.example.core.remotetools.RemoteToolRoute
import com.example.core.remotetools.RemoteToolsConfig
import com.example.core.remotetools.RemoteToolsState
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Terminal
import com.example.ui.theme.MonoTextStyle

/**
 * Hub card for **SSH / SFTP / FTP / WebDAV** using real TCP/RFC 959/PROPFIND probes & listings,
 * LAN / Tailnet / WireGuard alt IPs, external SSH app launcher, and Remove/Enable toggle.
 */
@Composable
fun HubRemoteToolsCard(
    moduleState: ModuleInstallState,
    config: RemoteToolsConfig,
    state: RemoteToolsState,
    fallbackLanIp: String,
    fallbackTailnetIp: String,
    fallbackWireGuardIp: String,
    onSetModuleEnabled: (Boolean) -> Unit,
    onUpdateConfig: ((RemoteToolsConfig) -> RemoteToolsConfig) -> Unit,
    onRunAction: () -> Unit,
    onOpenExternalSshApp: () -> Unit,
    onNotify: (String) -> Unit = {},
    title: String = "SSH / SFTP / FTP / WebDAV",
    allowedProtocols: List<RemoteToolProtocol> = RemoteToolProtocol.entries,
    showExternalAppButton: Boolean = true,
    onRunProtocolAction: ((RemoteToolProtocol) -> Unit)? = null,
    testTagPrefix: String = "hub_remote_tools",
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    val effectiveProtocols = allowedProtocols.ifEmpty { RemoteToolProtocol.entries }
    val activeProtocol = if (config.protocol in effectiveProtocols) config.protocol else effectiveProtocols.first()
    val effectiveConfig = if (config.protocol == activeProtocol) config else config.copy(
        protocol = activeProtocol,
        port = activeProtocol.defaultPort
    )
    val uri = effectiveConfig.buildUri(fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp)

    MachinedCard(
        borderColor = when {
            state.isReachable && config.protocol == activeProtocol -> MaterialTheme.colorScheme.primary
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
                Icon(Icons.Filled.Terminal, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (moduleState.isReady) state.statusDetail else "Disabled · external client only",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (moduleState.isReady) {
                OutlinedButton(
                    onClick = { onSetModuleEnabled(false) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("${testTagPrefix}_remove_btn")
                ) {
                    Icon(Icons.Filled.Delete, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Remove")
                }
            } else {
                Button(
                    onClick = { onSetModuleEnabled(true) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("${testTagPrefix}_enable_btn")
                ) {
                    Icon(Icons.Filled.Download, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Enable")
                }
            }
        }

        // Protocol selector chips (when multiple protocols in this card)
        if (effectiveProtocols.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                effectiveProtocols.forEach { proto ->
                    FilterChip(
                        selected = activeProtocol == proto,
                        onClick = {
                            onUpdateConfig { it.copy(protocol = proto, port = proto.defaultPort) }
                        },
                        label = { Text("${proto.label} :${proto.defaultPort}", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        // Route chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteToolRoute.entries.forEach { route ->
                FilterChip(
                    selected = effectiveConfig.route == route,
                    onClick = {
                        onUpdateConfig { it.copy(protocol = activeProtocol, route = route) }
                    },
                    label = { Text(route.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            ChipGroupSeparator()
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Filled.Settings, null, Modifier.size(16.dp))
                Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null, Modifier.size(16.dp))
            }
        }

        // Actions
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (moduleState.isReady) {
                Button(
                    onClick = {
                        if (onRunProtocolAction != null) onRunProtocolAction(activeProtocol)
                        else {
                            if (config.protocol != activeProtocol) {
                                onUpdateConfig { it.copy(protocol = activeProtocol, port = activeProtocol.defaultPort) }
                            }
                            onRunAction()
                        }
                    },
                    enabled = !state.isBusy,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("${testTagPrefix}_connect_btn")
                ) {
                    Text(
                        if (state.isBusy) "Working…"
                        else if (activeProtocol == RemoteToolProtocol.FTP || activeProtocol == RemoteToolProtocol.WEBDAV) "List ${activeProtocol.label}"
                        else "Probe ${activeProtocol.label}"
                    )
                }
            }
            OutlinedButton(
                onClick = {
                    clipboard.setText(AnnotatedString(uri))
                    onNotify("Copied $uri")
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Copy URI")
            }
            if (showExternalAppButton) {
                OutlinedButton(
                    onClick = onOpenExternalSshApp,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("SSH App")
                }
            }
        }

        if (state.banner.isNotBlank() || state.entries.isNotEmpty() || state.error != null) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (state.error != null) {
                        Text(state.error, style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize), color = MaterialTheme.colorScheme.error)
                    }
                    if (state.banner.isNotBlank()) {
                        Text(
                            state.banner,
                            style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    state.entries.take(8).forEach { entry ->
                        Text(
                            entry,
                            style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = config.lanHost,
                        onValueChange = { v -> onUpdateConfig { it.copy(lanHost = v) } },
                        label = { Text("LAN IP") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = config.port.toString(),
                        onValueChange = { raw ->
                            val p = raw.filter(Char::isDigit).toIntOrNull() ?: return@OutlinedTextField
                            onUpdateConfig { it.copy(port = p.coerceIn(1, 65535)) }
                        },
                        label = { Text("Port") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(0.55f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = config.tailnetHost,
                        onValueChange = { v -> onUpdateConfig { it.copy(tailnetHost = v) } },
                        label = { Text("Tailnet IP") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = config.wireguardHost,
                        onValueChange = { v -> onUpdateConfig { it.copy(wireguardHost = v) } },
                        label = { Text("WireGuard IP") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = config.username,
                        onValueChange = { v -> onUpdateConfig { it.copy(username = v) } },
                        label = { Text("User") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = config.remotePath,
                        onValueChange = { v -> onUpdateConfig { it.copy(remotePath = v) } },
                        label = { Text("Path") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = config.password,
                    onValueChange = { v -> onUpdateConfig { it.copy(password = v) } },
                    label = { Text("Password (optional)") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showPassword = !showPassword }) {
                            Text(if (showPassword) "Hide" else "Show")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (config.protocol == RemoteToolProtocol.WEBDAV) {
                    CompactSwitchRow("Use HTTPS (WebDAV)", config.useHttpsForWebDav) { v ->
                        onUpdateConfig { it.copy(useHttpsForWebDav = v) }
                    }
                }
            }
        }
    }
}
