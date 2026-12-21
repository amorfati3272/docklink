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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import com.example.core.remotedesktop.ExtraRemoteConfig
import com.example.core.remotedesktop.ExtraRemoteProtocol
import com.example.core.remotedesktop.ExtraRemoteRoute
import com.example.core.remotedesktop.ExtraRemoteState
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.Monitor
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.icons.filled.Stop
import com.example.ui.theme.MonoTextStyle

/**
 * Hub Remote Desktop card for **RustDesk, Xpra, Selkies, NoMachine, and Deskflow**.
 * Matches DockLink's chip-driven design with route selection (Auto / LAN / Tailnet / WireGuard),
 * Built-in WebView launch for HTML5/WebRTC targets (Xpra, Selkies, NoMachine Web, RustDesk Web),
 * external app deep-links (RustDesk, NoMachine), and clean-room Deskflow TCP KVM keepalive.
 */
@Composable
fun HubExtraRemoteCard(
    moduleState: ModuleInstallState,
    config: ExtraRemoteConfig,
    state: ExtraRemoteState,
    rustdeskInstalled: Boolean,
    nomachineInstalled: Boolean,
    steamLinkInstalled: Boolean = false,
    fallbackLanIp: String,
    fallbackTailnetIp: String,
    fallbackWireGuardIp: String,
    onSetModuleEnabled: (Boolean) -> Unit,
    onUpdateConfig: ((ExtraRemoteConfig) -> ExtraRemoteConfig) -> Unit,
    onProbeOrConnect: (ExtraRemoteProtocol) -> Unit,
    onDisconnectDeskflow: () -> Unit,
    onOpenWebClient: (ExtraRemoteProtocol) -> Unit,
    onOpenExternalApp: (ExtraRemoteProtocol) -> Unit,
    onEmbedSteamInStream: () -> Unit = {},
    onOpenInStream: (ExtraRemoteProtocol) -> Unit = {},
    onToggleProtocolDisabled: (ExtraRemoteProtocol) -> Unit = {},
    onRemoveProtocol: (ExtraRemoteProtocol) -> Unit = {},
    onRestoreHiddenProtocols: () -> Unit = {},
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    val visibleProtocols = ExtraRemoteProtocol.entries.filterNot { config.isProtocolHidden(it) }
    val proto = if (visibleProtocols.contains(config.protocol)) {
        config.protocol
    } else {
        visibleProtocols.firstOrNull() ?: config.protocol
    }
    val isProtoDisabled = config.isProtocolDisabled(proto)
    val resolvedHost = config.resolveHost(fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp)
    val endpointSummary = config.buildEndpointSummary(proto, fallbackLanIp, fallbackTailnetIp, fallbackWireGuardIp)
    val stateMatchesProtocol = state.activeProtocol == proto

    MachinedCard(
        borderColor = when {
            stateMatchesProtocol && (state.isKvmConnected || state.isReachable) -> MaterialTheme.colorScheme.secondary
            moduleState.isReady -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        modifier = modifier.animateContentSize(animationSpec = DockMotion.sizeSpring)
    ) {
        // Header + Telemetry + Enable/Remove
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
                    imageVector = Icons.Filled.DesktopWindows,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "Steam Link · RustDesk · Xpra · Selkies · NoMachine · Deskflow",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            visibleProtocols.isEmpty() -> "All remote desktop protocols hidden · tap Restore"
                            !moduleState.isReady -> "Add-on disabled · tap Enable"
                            isProtoDisabled -> "${proto.label} disabled · tap Enable to reconnect"
                            stateMatchesProtocol && (state.statusDetail != "Ready" || state.error != null) ->
                                state.error ?: state.statusDetail
                            else -> "${proto.label} · ${proto.transportSummary}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (stateMatchesProtocol && state.error != null && !isProtoDisabled) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (stateMatchesProtocol && (state.isKvmConnected || state.latencyMs != null)) {
                TelemetryPill(
                    label = if (state.isKvmConnected) "KVM LIVE" else "${state.latencyMs}ms",
                    dotColor = if (state.isKvmConnected || state.isReachable) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                    containerColor = if (state.isKvmConnected || state.isReachable) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                )
                Spacer(Modifier.width(6.dp))
            }
            if (moduleState.isReady) {
                OutlinedButton(
                    onClick = { onSetModuleEnabled(false) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("hub_extra_remote_remove_btn")
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Remove")
                }
            } else {
                Button(
                    onClick = { onSetModuleEnabled(true) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("hub_extra_remote_enable_btn")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Enable")
                }
            }
        }

        // Protocol Selector Chips + Restore chip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            visibleProtocols.forEach { entry ->
                val entryDisabled = config.isProtocolDisabled(entry)
                FilterChip(
                    selected = proto == entry,
                    onClick = { onUpdateConfig { it.copy(protocol = entry) } },
                    label = {
                        Text(
                            text = if (entryDisabled) "${entry.label} · Off" else entry.label,
                            style = MonoTextStyle,
                            color = if (entryDisabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("extra_remote_proto_${entry.id}")
                )
            }
            if (config.hiddenProtocols.isNotEmpty()) {
                FilterChip(
                    selected = false,
                    onClick = onRestoreHiddenProtocols,
                    leadingIcon = {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                    },
                    label = {
                        Text(
                            text = "Restore (${config.hiddenProtocols.size})",
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("extra_remote_restore_hidden_btn")
                )
            }
        }

        if (visibleProtocols.isEmpty()) {
            return@MachinedCard
        }

        // Route Chips + Stream + Disable + Remove + Settings Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExtraRemoteRoute.entries.forEach { r ->
                FilterChip(
                    selected = config.route == r,
                    onClick = { onUpdateConfig { it.copy(route = r) } },
                    label = {
                        Text(
                            text = r.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("extra_remote_route_${r.id}")
                )
            }
            ChipGroupSeparator()
            PipelineActionChip(
                label = "Stream",
                icon = Icons.Filled.Monitor,
                onClick = { onOpenInStream(proto) },
                testTag = "extra_remote_open_in_stream_btn"
            )
            PipelineActionChip(
                label = if (isProtoDisabled) "Enable" else "Disable",
                icon = Icons.Filled.PowerSettingsNew,
                emphasized = isProtoDisabled,
                onClick = { onToggleProtocolDisabled(proto) },
                testTag = "extra_remote_toggle_proto_disabled_btn"
            )
            PipelineActionChip(
                label = "Remove",
                icon = Icons.Filled.Close,
                destructive = true,
                onClick = { onRemoveProtocol(proto) },
                testTag = "extra_remote_remove_proto_btn"
            )
            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.heightIn(min = 48.dp).testTag("extra_remote_settings_btn")
            ) {
                Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Settings")
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Endpoint summary line
        Text(
            text = endpointSummary,
            style = MonoTextStyle,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // Protocol-appropriate Primary Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isProtoDisabled) {
                Button(
                    onClick = { onToggleProtocolDisabled(proto) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("extra_remote_enable_proto_btn")
                ) {
                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Enable ${proto.label}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            } else {
            when (proto) {
                ExtraRemoteProtocol.RUSTDESK -> {
                    Button(
                        onClick = { onOpenExternalApp(ExtraRemoteProtocol.RUSTDESK) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("extra_remote_open_rustdesk_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (rustdeskInstalled) "Open RustDesk" else "Get RustDesk", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = { onOpenWebClient(ExtraRemoteProtocol.RUSTDESK) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("extra_remote_rustdesk_web_btn")
                    ) {
                        Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Web", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { onProbeOrConnect(ExtraRemoteProtocol.RUSTDESK) },
                        enabled = !state.isBusy && moduleState.isReady,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("extra_remote_probe_btn")
                    ) {
                        if (state.isBusy && stateMatchesProtocol) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                ExtraRemoteProtocol.XPRA -> {
                    Button(
                        onClick = { onOpenWebClient(ExtraRemoteProtocol.XPRA) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("extra_remote_open_xpra_btn")
                    ) {
                        Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Xpra HTML5", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = { onProbeOrConnect(ExtraRemoteProtocol.XPRA) },
                        enabled = !state.isBusy && moduleState.isReady,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("extra_remote_probe_btn")
                    ) {
                        if (state.isBusy && stateMatchesProtocol) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("Probe", maxLines = 1)
                    }
                }
                ExtraRemoteProtocol.SELKIES -> {
                    Button(
                        onClick = { onOpenWebClient(ExtraRemoteProtocol.SELKIES) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("extra_remote_open_selkies_btn")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Selkies WebRTC", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = { onProbeOrConnect(ExtraRemoteProtocol.SELKIES) },
                        enabled = !state.isBusy && moduleState.isReady,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("extra_remote_probe_btn")
                    ) {
                        if (state.isBusy && stateMatchesProtocol) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("Probe", maxLines = 1)
                    }
                }
                ExtraRemoteProtocol.NOMACHINE -> {
                    Button(
                        onClick = { onOpenExternalApp(ExtraRemoteProtocol.NOMACHINE) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("extra_remote_open_nomachine_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (nomachineInstalled) "Open NoMachine" else "Get NoMachine", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = { onOpenWebClient(ExtraRemoteProtocol.NOMACHINE) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("extra_remote_nomachine_web_btn")
                    ) {
                        Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Web", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { onProbeOrConnect(ExtraRemoteProtocol.NOMACHINE) },
                        enabled = !state.isBusy && moduleState.isReady,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("extra_remote_probe_btn")
                    ) {
                        if (state.isBusy && stateMatchesProtocol) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                ExtraRemoteProtocol.DESKFLOW -> {
                    if (state.isKvmConnected) {
                        Button(
                            onClick = onDisconnectDeskflow,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("extra_remote_deskflow_disconnect_btn")
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Disconnect KVM", maxLines = 1)
                        }
                    } else {
                        Button(
                            onClick = { onProbeOrConnect(ExtraRemoteProtocol.DESKFLOW) },
                            enabled = !state.isBusy && moduleState.isReady,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("extra_remote_deskflow_connect_btn")
                        ) {
                            if (state.isBusy && stateMatchesProtocol) {
                                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("Connect KVM", maxLines = 1)
                        }
                    }
                }
                ExtraRemoteProtocol.STEAM_REMOTE -> {
                    Button(
                        onClick = { onOpenExternalApp(ExtraRemoteProtocol.STEAM_REMOTE) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("extra_remote_open_steam_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (steamLinkInstalled) "Steam Link" else "Get App", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = onEmbedSteamInStream,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("extra_remote_embed_steam_btn")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Embed", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = { onProbeOrConnect(ExtraRemoteProtocol.STEAM_REMOTE) },
                        enabled = !state.isBusy && moduleState.isReady,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("extra_remote_probe_btn")
                    ) {
                        if (state.isBusy && stateMatchesProtocol) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            }

            OutlinedButton(
                onClick = {
                    val copyValue = if (resolvedHost.isNotBlank() || config.rustdeskId.isNotBlank()) {
                        endpointSummary
                    } else {
                        ""
                    }
                    if (copyValue.isNotBlank()) {
                        clipboard.setText(AnnotatedString(copyValue))
                        onNotify("Copied $copyValue")
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("extra_remote_copy_btn")
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy endpoint", modifier = Modifier.size(16.dp))
            }
        }

        // Expandable Settings Drawer
        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OutlinedTextField(
                    value = config.lanHost,
                    onValueChange = { v -> onUpdateConfig { it.copy(lanHost = v) } },
                    label = { Text("LAN Host (default: ${fallbackLanIp.ifBlank { "none" }})") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = config.tailnetHost,
                        onValueChange = { v -> onUpdateConfig { it.copy(tailnetHost = v) } },
                        label = { Text("Tailnet IP") },
                        placeholder = { Text(fallbackTailnetIp.ifBlank { "100.x.y.z" }) },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = config.wireguardHost,
                        onValueChange = { v -> onUpdateConfig { it.copy(wireguardHost = v) } },
                        label = { Text("WireGuard IP") },
                        placeholder = { Text(fallbackWireGuardIp.ifBlank { "10.8.0.x" }) },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(1f)
                    )
                }

                when (proto) {
                    ExtraRemoteProtocol.RUSTDESK -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = config.rustdeskId,
                                onValueChange = { v -> onUpdateConfig { it.copy(rustdeskId = v) } },
                                label = { Text("RustDesk Peer ID") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(0.65f)
                            )
                            OutlinedTextField(
                                value = config.rustdeskPort.toString(),
                                onValueChange = { raw ->
                                    val p = raw.filter(Char::isDigit).toIntOrNull() ?: return@OutlinedTextField
                                    onUpdateConfig { it.copy(rustdeskPort = p.coerceIn(1, 65535)) }
                                },
                                label = { Text("Port") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(0.35f)
                            )
                        }
                        OutlinedTextField(
                            value = config.rustdeskRelayHost,
                            onValueChange = { v -> onUpdateConfig { it.copy(rustdeskRelayHost = v) } },
                            label = { Text("Self-hosted ID/Relay (hbbs, optional)") },
                            singleLine = true,
                            textStyle = MonoTextStyle,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = config.rustdeskWebUrl,
                            onValueChange = { v -> onUpdateConfig { it.copy(rustdeskWebUrl = v) } },
                            label = { Text("RustDesk Web URL") },
                            singleLine = true,
                            textStyle = MonoTextStyle,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = config.rustdeskPassword,
                            onValueChange = { v -> onUpdateConfig { it.copy(rustdeskPassword = v) } },
                            label = { Text("Access Password (optional)") },
                            singleLine = true,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                TextButton(onClick = { showPassword = !showPassword }) {
                                    Text(if (showPassword) "Hide" else "Show")
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    ExtraRemoteProtocol.XPRA -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = config.xpraPort.toString(),
                                onValueChange = { raw ->
                                    val p = raw.filter(Char::isDigit).toIntOrNull() ?: return@OutlinedTextField
                                    onUpdateConfig { it.copy(xpraPort = p.coerceIn(1, 65535)) }
                                },
                                label = { Text("HTML5 Port") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(0.4f)
                            )
                            OutlinedTextField(
                                value = config.xpraDisplay,
                                onValueChange = { v -> onUpdateConfig { it.copy(xpraDisplay = v) } },
                                label = { Text("Display") },
                                placeholder = { Text(":100") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(0.6f)
                            )
                        }
                        ExtraToggleRow("Use HTTPS", config.xpraUseHttps) { v -> onUpdateConfig { it.copy(xpraUseHttps = v) } }
                        ExtraToggleRow("Forward Audio", config.xpraSound) { v -> onUpdateConfig { it.copy(xpraSound = v) } }
                        ExtraToggleRow("Sync Clipboard", config.xpraClipboard) { v -> onUpdateConfig { it.copy(xpraClipboard = v) } }
                    }
                    ExtraRemoteProtocol.SELKIES -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = config.selkiesPort.toString(),
                                onValueChange = { raw ->
                                    val p = raw.filter(Char::isDigit).toIntOrNull() ?: return@OutlinedTextField
                                    onUpdateConfig { it.copy(selkiesPort = p.coerceIn(1, 65535)) }
                                },
                                label = { Text("WebRTC Port") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(0.4f)
                            )
                            OutlinedTextField(
                                value = config.selkiesPath,
                                onValueChange = { v -> onUpdateConfig { it.copy(selkiesPath = v) } },
                                label = { Text("Base Path") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(0.6f)
                            )
                        }
                        ExtraToggleRow("Use HTTPS", config.selkiesUseHttps) { v -> onUpdateConfig { it.copy(selkiesUseHttps = v) } }
                    }
                    ExtraRemoteProtocol.NOMACHINE -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = config.nomachinePort.toString(),
                                onValueChange = { raw ->
                                    val p = raw.filter(Char::isDigit).toIntOrNull() ?: return@OutlinedTextField
                                    onUpdateConfig { it.copy(nomachinePort = p.coerceIn(1, 65535)) }
                                },
                                label = { Text("NX Port") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = config.nomachineWebPort.toString(),
                                onValueChange = { raw ->
                                    val p = raw.filter(Char::isDigit).toIntOrNull() ?: return@OutlinedTextField
                                    onUpdateConfig { it.copy(nomachineWebPort = p.coerceIn(1, 65535)) }
                                },
                                label = { Text("Web Player Port") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    ExtraRemoteProtocol.DESKFLOW -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = config.deskflowPort.toString(),
                                onValueChange = { raw ->
                                    val p = raw.filter(Char::isDigit).toIntOrNull() ?: return@OutlinedTextField
                                    onUpdateConfig { it.copy(deskflowPort = p.coerceIn(1, 65535)) }
                                },
                                label = { Text("KVM Port") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(0.35f)
                            )
                            OutlinedTextField(
                                value = config.deskflowScreenName,
                                onValueChange = { v -> onUpdateConfig { it.copy(deskflowScreenName = v) } },
                                label = { Text("Client Screen Name") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(0.65f)
                            )
                        }
                        ExtraToggleRow("Use TLS", config.deskflowUseTls) { v -> onUpdateConfig { it.copy(deskflowUseTls = v) } }
                    }
                    ExtraRemoteProtocol.STEAM_REMOTE -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = config.steamPort.toString(),
                                onValueChange = { raw ->
                                    val p = raw.filter(Char::isDigit).toIntOrNull() ?: return@OutlinedTextField
                                    onUpdateConfig { it.copy(steamPort = p.coerceIn(1, 65535)) }
                                },
                                label = { Text("Steam Port") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(0.38f)
                            )
                            OutlinedTextField(
                                value = config.steamAppId,
                                onValueChange = { v -> onUpdateConfig { it.copy(steamAppId = v.filter(Char::isDigit)) } },
                                label = { Text("Steam App ID (optional)") },
                                placeholder = { Text("e.g. 730 (or blank)") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                modifier = Modifier.weight(0.62f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtraToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
