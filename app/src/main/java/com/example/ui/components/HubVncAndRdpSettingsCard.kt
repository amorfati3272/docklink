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
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import com.example.core.rdp.RdpAudioMode
import com.example.core.rdp.RdpColorDepth
import com.example.core.rdp.RdpSecurityMode
import com.example.core.vnc.VncColorDepth
import com.example.core.vnc.VncConfig
import com.example.core.vnc.VncEncoding
import com.example.core.vnc.VncInputMode
import com.example.core.vnc.VncScaleMode
import com.example.ui.icons.filled.Computer
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Monitor
import com.example.ui.theme.MonoTextStyle

/**
 * Hub Add-ons settings card for **Embedded VNC** with disable/enable control, routing,
 * credentials, compression/JPEG sliders, encoding/scale/input selectors, and toggles.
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
                embeddedLabel = ClientRoutingPreference.EMBEDDED.label,
                externalLabel = ClientRoutingPreference.EXTERNAL_APP.label,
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
                SettingOptionChipStrip(
                    title = "Tight Compression",
                    valueBadge = "${vncConfig.compressionLevel}/9",
                    options = listOf(0, 2, 4, 6, 8, 9),
                    selected = listOf(0, 2, 4, 6, 8, 9).minByOrNull { kotlin.math.abs(it - vncConfig.compressionLevel) } ?: 6,
                    labelOf = { "$it" },
                    onSelect = { lvl -> onUpdateConfig { it.copy(compressionLevel = lvl) } }
                )
                SettingOptionChipStrip(
                    title = "JPEG Quality",
                    valueBadge = "${vncConfig.jpegQuality}/9",
                    options = listOf(1, 3, 5, 7, 8, 9),
                    selected = listOf(1, 3, 5, 7, 8, 9).minByOrNull { kotlin.math.abs(it - vncConfig.jpegQuality) } ?: 7,
                    labelOf = { "$it" },
                    onSelect = { q -> onUpdateConfig { it.copy(jpegQuality = q) } }
                )
                SettingToggleChipFlow(
                    items = listOf(
                        ToggleChipSpec("TLS / VeNCrypt", vncConfig.useTls, { v -> onUpdateConfig { it.copy(useTls = v) } }),
                        ToggleChipSpec("Shared Session", vncConfig.sharedSession, { v -> onUpdateConfig { it.copy(sharedSession = v) } }),
                        ToggleChipSpec("Clipboard Sync", vncConfig.clipboardSync, { v -> onUpdateConfig { it.copy(clipboardSync = v) } }),
                        ToggleChipSpec("Remote Cursor", vncConfig.showRemoteCursor, { v -> onUpdateConfig { it.copy(showRemoteCursor = v) } }),
                        ToggleChipSpec("Ignore Bell", vncConfig.ignoreBell, { v -> onUpdateConfig { it.copy(ignoreBell = v) } }),
                        ToggleChipSpec("Keep Awake", vncConfig.keepScreenAwake, { v -> onUpdateConfig { it.copy(keepScreenAwake = v) } }),
                        ToggleChipSpec("Auto-Reconnect", vncConfig.autoReconnect, { v -> onUpdateConfig { it.copy(autoReconnect = v) } }),
                        ToggleChipSpec("TCP NoDelay", vncConfig.lowLatencyNoDelay, { v -> onUpdateConfig { it.copy(lowLatencyNoDelay = v) } })
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VncEncoding.entries.forEach { enc ->
                        FilterChip(
                            selected = vncConfig.encoding == enc,
                            onClick = { onUpdateConfig { it.copy(encoding = enc) } },
                            label = { Text(enc.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    ChipGroupSeparator()
                    VncColorDepth.entries.forEach { depth ->
                        FilterChip(
                            selected = vncConfig.colorDepth == depth,
                            onClick = { onUpdateConfig { it.copy(colorDepth = depth) } },
                            label = { Text(depth.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    ChipGroupSeparator()
                    VncScaleMode.entries.forEach { sm ->
                        FilterChip(
                            selected = vncConfig.scaleMode == sm,
                            onClick = { onUpdateConfig { it.copy(scaleMode = sm) } },
                            label = { Text(sm.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    ChipGroupSeparator()
                    VncInputMode.entries.forEach { im ->
                        FilterChip(
                            selected = vncConfig.inputMode == im,
                            onClick = { onUpdateConfig { it.copy(inputMode = im) } },
                            label = { Text(im.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Hub Add-ons settings card for **Windows RD (Embedded FreeRDP)** with disable/enable control,
 * routing, credentials, security/color/audio selectors, keepalive slider, and feature switches.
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
                embeddedLabel = "FreeRDP",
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
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RdpSecurityMode.entries.forEach { sec ->
                        FilterChip(
                            selected = rdpConfig.securityMode == sec,
                            onClick = { onUpdateConfig { it.copy(securityMode = sec) } },
                            label = { Text(sec.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    ChipGroupSeparator()
                    RdpColorDepth.entries.forEach { d ->
                        FilterChip(
                            selected = rdpConfig.colorDepth == d,
                            onClick = { onUpdateConfig { it.copy(colorDepth = d) } },
                            label = { Text(d.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    ChipGroupSeparator()
                    RdpAudioMode.entries.forEach { a ->
                        FilterChip(
                            selected = rdpConfig.audioMode == a,
                            onClick = { onUpdateConfig { it.copy(audioMode = a) } },
                            label = { Text(a.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                val keepAlivePresets = listOf(0, 15, 30, 60, 90, 120)
                SettingOptionChipStrip(
                    title = "Keepalive",
                    valueBadge = if (rdpConfig.keepAliveSec == 0) "Off" else "${rdpConfig.keepAliveSec}s",
                    options = keepAlivePresets,
                    selected = keepAlivePresets.minByOrNull { kotlin.math.abs(it - rdpConfig.keepAliveSec) } ?: 30,
                    labelOf = { if (it == 0) "Off" else "${it}s" },
                    onSelect = { sec -> onUpdateConfig { it.copy(keepAliveSec = sec) } }
                )
                SettingToggleChipFlow(
                    items = listOf(
                        ToggleChipSpec("GFX / AVC444", rdpConfig.gfxRemoteFx, { v -> onUpdateConfig { it.copy(gfxRemoteFx = v) } }),
                        ToggleChipSpec("Dynamic Resize", rdpConfig.dynamicResize, { v -> onUpdateConfig { it.copy(dynamicResize = v) } }),
                        ToggleChipSpec("Clipboard", rdpConfig.clipboardSync, { v -> onUpdateConfig { it.copy(clipboardSync = v) } }),
                        ToggleChipSpec("Drive Redirect", rdpConfig.driveRedirect, { v -> onUpdateConfig { it.copy(driveRedirect = v) } }),
                        ToggleChipSpec("Mic Redirect", rdpConfig.micRedirect, { v -> onUpdateConfig { it.copy(micRedirect = v) } }),
                        ToggleChipSpec("Multi-Monitor", rdpConfig.multiMonitor, { v -> onUpdateConfig { it.copy(multiMonitor = v) } }),
                        ToggleChipSpec("ClearType", rdpConfig.fontSmoothing, { v -> onUpdateConfig { it.copy(fontSmoothing = v) } }),
                        ToggleChipSpec("Ignore Cert", rdpConfig.ignoreCertErrors, { v -> onUpdateConfig { it.copy(ignoreCertErrors = v) } }),
                        ToggleChipSpec("Compression", rdpConfig.compression, { v -> onUpdateConfig { it.copy(compression = v) } })
                    )
                )
            }
        }
    }
}

