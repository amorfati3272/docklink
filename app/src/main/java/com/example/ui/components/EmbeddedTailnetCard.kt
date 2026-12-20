package com.example.ui.components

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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.ModuleInstallState
import com.example.core.tailnet.EmbeddedTailnetConfig
import com.example.core.tailnet.EmbeddedTailnetState
import com.example.ui.theme.MonoTextStyle

/**
 * Hub card for Tailscale / Embedded Tailnet module management and 1-tap Built-in Browser access.
 *
 * - Prefers the installed Tailscale app (`com.tailscale.ipn`) by default when installed.
 * - Offers on-demand `:feature_tailnet` Dynamic Feature Module installation & userspace embedded
 *   Tailnet connection (no `VpnService` conflict).
 * - Built-in Browser is always accessible regardless of whether the Tailnet module is installed.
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
    onUninstallModule: () -> Unit,
    onToggleEmbeddedConnect: () -> Unit,
    onOpenTailscaleApp: () -> Unit,
    onUpdateConfig: (EmbeddedTailnetConfig) -> Unit,
    onOpenBuiltInBrowser: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showConfigDialog by remember { mutableStateOf(false) }

    val preferInstalledApp = tailscaleAppInstalled &&
        routingPreference != ClientRoutingPreference.EMBEDDED &&
        !tailnetState.isConnected

    if (showConfigDialog) {
        ConfigureEmbeddedTailnetDialog(
            initial = tailnetConfig,
            onSave = {
                onUpdateConfig(it)
                showConfigDialog = false
            },
            onDismiss = { showConfigDialog = false }
        )
    }

    MachinedCard(
        borderColor = when {
            tailnetState.isConnected -> MaterialTheme.colorScheme.primary
            systemTailscaleIp != null -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
        },
        modifier = modifier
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
                        else -> "MODULE"
                    },
                    dotColor = when {
                        tailnetState.isConnected || systemTailscaleIp != null -> MaterialTheme.colorScheme.secondary
                        moduleState.isReady || preferInstalledApp -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.tertiary
                    }
                )
                IconButton(
                    onClick = { showConfigDialog = true },
                    modifier = Modifier.testTag("tailnet_config_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.tailnet_configure_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Routing preference row: Auto (Prefer App) / Embedded / App Only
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
                                ClientRoutingPreference.EXTERNAL_APP -> "Tailscale App"
                            },
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("tailnet_routing_${pref.id}")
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

        // Primary actions: Use Installed App or Install/Toggle Embedded Tailnet + Built-in Browser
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
                OutlinedButton(
                    onClick = onUninstallModule,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tailnet_remove_module_btn")
                ) {
                    Text(stringResource(R.string.action_remove), maxLines = 1)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Always-available Built-in Browser button (works for ALL links even without Tailnet module)
        FilledTonalButton(
            onClick = onOpenBuiltInBrowser,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("tailnet_open_builtin_browser_btn")
        ) {
            Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.action_open_builtin_browser),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ConfigureEmbeddedTailnetDialog(
    initial: EmbeddedTailnetConfig,
    onSave: (EmbeddedTailnetConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var controlUrl by remember { mutableStateOf(initial.controlUrl) }
    var hostname by remember { mutableStateOf(initial.hostname) }
    var authKey by remember { mutableStateOf(initial.authKey) }
    var upstreamProxy by remember { mutableStateOf(initial.upstreamProxyAddress) }
    var useBuiltInBrowser by remember { mutableStateOf(initial.useBuiltInBrowserForTailnet) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tailnet_config_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = controlUrl,
                    onValueChange = { controlUrl = it },
                    label = { Text("Control URL (Tailscale / Headscale)") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hostname,
                    onValueChange = { hostname = it },
                    label = { Text("Node Hostname") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = authKey,
                    onValueChange = { authKey = it },
                    label = { Text("Auth Key (optional tskey-auth-...)") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = upstreamProxy,
                    onValueChange = { upstreamProxy = it },
                    label = { Text("Userspace SOCKS5 Proxy (optional)") },
                    placeholder = { Text("127.0.0.1:1055") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.tailnet_default_builtin_browser),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = useBuiltInBrowser,
                        onCheckedChange = { useBuiltInBrowser = it }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        EmbeddedTailnetConfig(
                            controlUrl = controlUrl.trim().ifBlank { EmbeddedTailnetConfig.DEFAULT_CONTROL_URL },
                            hostname = hostname.trim().ifBlank { "docklink-android" },
                            authKey = authKey.trim(),
                            upstreamProxyAddress = upstreamProxy.trim(),
                            useBuiltInBrowserForTailnet = useBuiltInBrowser
                        )
                    )
                },
                modifier = Modifier.testTag("tailnet_config_save_btn")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
