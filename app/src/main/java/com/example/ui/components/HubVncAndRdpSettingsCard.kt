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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.ModuleInstallState
import com.example.core.rdp.FreeRdpConfig
import com.example.core.vnc.VncConfig
import com.example.ui.icons.filled.Computer
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.Monitor
import com.example.ui.theme.MonoTextStyle

/**
 * Hub Add-ons card for **VNC** — delegates all encoding, scale, quality, and session tuning
 * directly to the shared [VncDisplaySettingsSection] to avoid duplicating Stream settings UI.
 */
@Composable
fun HubVncSettingsCard(
    moduleState: ModuleInstallState,
    routingPreference: ClientRoutingPreference,
    vncConfig: VncConfig,
    onSetRoutingPreference: (ClientRoutingPreference) -> Unit,
    onSetModuleEnabled: (Boolean) -> Unit,
    onUpdateConfig: ((VncConfig) -> VncConfig) -> Unit,
    onOpenVncApp: () -> Unit,
    onOpenInStream: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    MachinedCard(
        borderColor = if (moduleState.isReady) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.outlineVariant,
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
                Icon(Icons.Filled.Monitor, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
                Column {
                    Text("VNC (RFB + External Apps)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (moduleState.isReady) "Embedded RFB ready · :${vncConfig.port}" else "Disabled · external VNC apps only",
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
                    modifier = Modifier.heightIn(min = 48.dp).testTag("hub_vnc_remove_btn")
                ) {
                    Icon(Icons.Filled.Delete, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Remove")
                }
            } else {
                Button(
                    onClick = { onSetModuleEnabled(true) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("hub_vnc_enable_btn")
                ) {
                    Icon(Icons.Filled.Download, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Enable")
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PipelineRoutingChips(
                selected = routingPreference,
                onSelect = onSetRoutingPreference,
                autoLabel = ClientRoutingPreference.AUTO_PREFER_APP.label,
                embeddedLabel = "VNC $",
                externalLabel = "VNC #",
                chipModifier = Modifier
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onOpenInStream != null) {
                OutlinedButton(onClick = onOpenInStream, modifier = Modifier.heightIn(min = 48.dp).testTag("hub_vnc_open_stream_btn")) {
                    Text("Stream", maxLines = 1)
                }
            }
            OutlinedButton(onClick = onOpenVncApp, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Open App", maxLines = 1)
            }
            HubSettingsToggleButton(
                expanded = expanded,
                onClick = { expanded = !expanded },
                testTag = "hub_vnc_settings_btn"
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = vncConfig.port.toString(),
                        onValueChange = { raw ->
                            val p = raw.filter(Char::isDigit).toIntOrNull() ?: return@OutlinedTextField
                            onUpdateConfig { it.copy(port = p.coerceIn(1, 65535)) }
                        },
                        label = { Text("Port") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(0.35f)
                    )
                    OutlinedTextField(
                        value = vncConfig.username,
                        onValueChange = { u -> onUpdateConfig { it.copy(username = u) } },
                        label = { Text("Username (optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.65f)
                    )
                }
                OutlinedTextField(
                    value = vncConfig.password,
                    onValueChange = { p -> onUpdateConfig { it.copy(password = p) } },
                    label = { Text("VNC Password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showPassword = !showPassword }) {
                            Text(if (showPassword) "Hide" else "Show")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                VncDisplaySettingsSection(
                    routingPreference = routingPreference,
                    moduleState = moduleState,
                    vncConfig = vncConfig,
                    onUpdateConfig = onUpdateConfig,
                    onSpecialAction = {}
                )
            }
        }
    }
}

/**
 * Hub Add-ons card for **Windows RD (FreeRDP)** — delegates display, audio, security, and
 * channel tuning directly to the shared [FreeRdpDisplaySettingsSection] to remove UI duplication.
 */
@Composable
fun HubWindowsRdpSettingsCard(
    moduleState: ModuleInstallState,
    routingPreference: ClientRoutingPreference,
    rdpConfig: FreeRdpConfig,
    onSetRoutingPreference: (ClientRoutingPreference) -> Unit,
    onSetModuleEnabled: (Boolean) -> Unit,
    onUpdateConfig: ((FreeRdpConfig) -> FreeRdpConfig) -> Unit,
    onOpenRdpApp: () -> Unit,
    onOpenInStream: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    MachinedCard(
        borderColor = if (moduleState.isReady) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.outlineVariant,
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
                Icon(Icons.Filled.Computer, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
                Column {
                    Text("Windows RD (FreeRDP)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (moduleState.isReady) "Embedded FreeRDP X.224 ready · :${rdpConfig.port}" else "Disabled · external RDP app only",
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
                    modifier = Modifier.heightIn(min = 48.dp).testTag("hub_freerdp_remove_btn")
                ) {
                    Icon(Icons.Filled.Delete, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Remove")
                }
            } else {
                Button(
                    onClick = { onSetModuleEnabled(true) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("hub_freerdp_enable_btn")
                ) {
                    Icon(Icons.Filled.Download, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Enable")
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PipelineRoutingChips(
                selected = routingPreference,
                onSelect = onSetRoutingPreference,
                embeddedLabel = "RDP $",
                externalLabel = "RDP #",
                chipModifier = Modifier
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onOpenInStream != null) {
                OutlinedButton(onClick = onOpenInStream, modifier = Modifier.heightIn(min = 48.dp).testTag("hub_rdp_open_stream_btn")) {
                    Text("Stream", maxLines = 1)
                }
            }
            OutlinedButton(onClick = onOpenRdpApp, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Open App", maxLines = 1)
            }
            HubSettingsToggleButton(
                expanded = expanded,
                onClick = { expanded = !expanded },
                testTag = "hub_rdp_settings_btn"
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = rdpConfig.port.toString(),
                        onValueChange = { raw ->
                            val p = raw.filter(Char::isDigit).toIntOrNull() ?: return@OutlinedTextField
                            onUpdateConfig { it.copy(port = p.coerceIn(1, 65535)) }
                        },
                        label = { Text("Port") },
                        singleLine = true,
                        textStyle = MonoTextStyle,
                        modifier = Modifier.weight(0.32f)
                    )
                    OutlinedTextField(
                        value = rdpConfig.username,
                        onValueChange = { u -> onUpdateConfig { it.copy(username = u) } },
                        label = { Text("User") },
                        singleLine = true,
                        modifier = Modifier.weight(0.36f)
                    )
                    OutlinedTextField(
                        value = rdpConfig.domain,
                        onValueChange = { d -> onUpdateConfig { it.copy(domain = d) } },
                        label = { Text("Domain") },
                        singleLine = true,
                        modifier = Modifier.weight(0.32f)
                    )
                }
                OutlinedTextField(
                    value = rdpConfig.password,
                    onValueChange = { p -> onUpdateConfig { it.copy(password = p) } },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showPassword = !showPassword }) {
                            Text(if (showPassword) "Hide" else "Show")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                FreeRdpDisplaySettingsSection(
                    routingPreference = routingPreference,
                    moduleState = moduleState,
                    rdpConfig = rdpConfig,
                    onUpdateConfig = onUpdateConfig
                )
            }
        }
    }
}
