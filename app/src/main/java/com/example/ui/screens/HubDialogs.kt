package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import com.example.ui.icons.filled.ContentPaste
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.integrations.EcosystemLauncher
import com.example.core.integrations.HomeServerClient
import com.example.data.local.AppShortcutEntity
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.launch

@Composable
fun MoonlightAppPickerDialog(
    installedApps: List<EcosystemLauncher.InstalledAppOption>,
    currentSelectedPackage: String,
    onRefreshApps: () -> Unit,
    onSelectPackage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val trimmedQuery = searchQuery.trim()
    val filteredApps = remember(installedApps, trimmedQuery) {
        if (trimmedQuery.isBlank()) installedApps
        else installedApps.filter { app ->
            app.appName.contains(trimmedQuery, ignoreCase = true) ||
                app.packageName.contains(trimmedQuery, ignoreCase = true)
        }
    }
    val limelightApps = remember(filteredApps) { filteredApps.filter { it.isLimelightPrefix } }
    val otherApps = remember(filteredApps) { filteredApps.filterNot { it.isLimelightPrefix } }
    val looksLikeCustomPkg = trimmedQuery.contains('.') &&
        !trimmedQuery.contains(' ') &&
        installedApps.none { it.packageName.equals(trimmedQuery, ignoreCase = true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pick Moonlight App",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRefreshApps,
                    modifier = Modifier.testTag("refresh_moonlight_picker_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Rescan installed apps",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Installed com.limelight* apps are shown first. Pick any installed app or type a custom package ID.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search apps or package ID") },
                    placeholder = { Text("com.limelight") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_moonlight_pkg_input")
                )

                if (looksLikeCustomPkg) {
                    OutlinedButton(
                        onClick = {
                            onSelectPackage(trimmedQuery)
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("save_custom_moonlight_button")
                    ) {
                        Text("Use package: $trimmedQuery", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (filteredApps.isEmpty()) {
                    Text(
                        text = if (installedApps.isEmpty()) {
                            "No launcher apps reported. Tap Refresh or type a package name like com.limelight."
                        } else {
                            "No installed apps match \"$trimmedQuery\"."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (limelightApps.isNotEmpty()) {
                            item(key = "hdr_limelight") {
                                Text(
                                    text = "INSTALLED COM.LIMELIGHT APPS (${limelightApps.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }
                            items(limelightApps, key = { "lm_${it.packageName}" }) { app ->
                                PickerAppRow(
                                    appName = app.appName,
                                    packageName = app.packageName,
                                    isLimelight = true,
                                    isSelected = app.packageName == currentSelectedPackage,
                                    onClick = {
                                        onSelectPackage(app.packageName)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                        if (otherApps.isNotEmpty()) {
                            item(key = "hdr_other") {
                                Text(
                                    text = "OTHER INSTALLED APPS (${otherApps.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                                )
                            }
                            items(otherApps, key = { "app_${it.packageName}" }) { app ->
                                PickerAppRow(
                                    appName = app.appName,
                                    packageName = app.packageName,
                                    isLimelight = false,
                                    isSelected = app.packageName == currentSelectedPackage,
                                    onClick = {
                                        onSelectPackage(app.packageName)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSelectPackage("")
                    onDismiss()
                },
                modifier = Modifier.testTag("moonlight_picker_auto_button")
            ) {
                Text(stringResource(R.string.label_auto))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun PickerAppRow(
    appName: String,
    packageName: String,
    isLimelight: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer
            isLimelight -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isSelected -> MaterialTheme.colorScheme.primary
                isLimelight -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .testTag("moonlight_picker_app_${packageName.replace('.', '_')}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isLimelight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isLimelight || isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = packageName,
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Selected Moonlight app",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun ConfigureHomeServerDialog(
    initialUrl: String,
    initialMac: String = "",
    initialBroadcast: String = "255.255.255.255",
    initialWolPort: Int = 9,
    onSave: (url: String, mac: String, broadcast: String, wolPort: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val client = remember { HomeServerClient() }

    var url by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialUrl) }
    var mac by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialMac) }
    var broadcast by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialBroadcast) }
    var wolPort by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialWolPort.toString()) }
    var showWolOptions by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialMac.isNotBlank()) }
    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<HomeServerClient.ConnectionTestResult?>(null) }

    val normalizedPreview = remember(url) { client.normalizeBaseUrl(url) }
    val hasValidUrl = url.isBlank() || normalizedPreview.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tailscale Web UI & Home PC", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste your Tailscale Serve URL (e.g. https://my-pc.tailnet.ts.net/index.html) or Tailscale IP (100.x.y.z). Any /index.html suffix is cleaned automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        testResult = null
                    },
                    label = { Text("Tailscale Web UI URL or IP") },
                    placeholder = { Text("https://my-pc.tailnet.ts.net/index.html") },
                    singleLine = true,
                    isError = !hasValidUrl,
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                if (pasted.isNotBlank()) {
                                    url = pasted
                                    testResult = null
                                }
                            },
                            modifier = Modifier.testTag("paste_home_server_url_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentPaste,
                                contentDescription = "Paste URL from clipboard",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_server_url_input")
                )

                if (url.isNotBlank()) {
                    Text(
                        text = if (normalizedPreview.isNotBlank()) {
                            "Connects to: $normalizedPreview"
                        } else {
                            "Enter a valid http(s) URL, *.ts.net host, or Tailscale IP"
                        },
                        style = MonoTextStyle,
                        color = if (normalizedPreview.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    OutlinedButton(
                        onClick = {
                            if (normalizedPreview.isBlank() || isTesting) return@OutlinedButton
                            isTesting = true
                            testResult = null
                            scope.launch {
                                testResult = client.testConnection(url)
                                isTesting = false
                            }
                        },
                        enabled = normalizedPreview.isNotBlank() && !isTesting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("test_home_server_button")
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Testing connection…")
                        } else {
                            Icon(Icons.Filled.NetworkPing, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Test Connection")
                        }
                    }

                    testResult?.let { res ->
                        val (bg, fg, msg) = when (res) {
                            is HomeServerClient.ConnectionTestResult.DashboardApiReady -> Triple(
                                MaterialTheme.colorScheme.secondaryContainer,
                                MaterialTheme.colorScheme.onSecondaryContainer,
                                "Connected: ${res.deviceName}${res.tailscaleIp.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()}"
                            )
                            is HomeServerClient.ConnectionTestResult.WebUiReachable -> Triple(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer,
                                "Web UI reachable (HTTP ${res.statusCode}). Open Web is ready."
                            )
                            is HomeServerClient.ConnectionTestResult.Unreachable -> Triple(
                                MaterialTheme.colorScheme.errorContainer,
                                MaterialTheme.colorScheme.onErrorContainer,
                                "Unreachable: ${res.reason}"
                            )
                        }
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = bg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = fg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // Optional Wake-on-LAN settings (collapsible to keep URL setup uncluttered)
                Surface(
                    onClick = { showWolOptions = !showWolOptions },
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("toggle_wol_options_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (mac.isNotBlank()) "Wake-on-LAN ($mac)" else "Wake-on-LAN (Optional)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (showWolOptions) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (showWolOptions) "Hide Wake-on-LAN options" else "Show Wake-on-LAN options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = showWolOptions) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = mac,
                            onValueChange = { mac = it },
                            label = { Text("PC MAC Address") },
                            placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_pc_mac_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = broadcast,
                                onValueChange = { broadcast = it },
                                label = { Text("Broadcast IP") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("home_pc_broadcast_input")
                            )
                            OutlinedTextField(
                                value = wolPort,
                                onValueChange = { wolPort = it.filter(Char::isDigit).take(5) },
                                label = { Text("Port") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(0.6f)
                                    .testTag("home_pc_wol_port_input")
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        url,
                        mac,
                        broadcast.ifBlank { "255.255.255.255" },
                        wolPort.toIntOrNull()?.coerceIn(1, 65535) ?: 9
                    )
                    onDismiss()
                },
                enabled = hasValidUrl,
                modifier = Modifier.testTag("save_home_server_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ConfigureSunshineDialog(
    initialHost: String,
    initialPort: Int,
    onSave: (String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var host by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialHost) }
    var port by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialPort.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure Sunshine Host", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Enter your Sunshine / Vibepollo PC LAN or Tailscale IP. Default HTTPS Web UI port is 47990.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text("Sunshine Host IP") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("sunshine_host_input")
                )
                OutlinedTextField(
                    value = port,
                    onValueChange = { port = it.filter(Char::isDigit).take(5) },
                    label = { Text("Web UI Port") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("sunshine_port_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(host, port.toIntOrNull() ?: 47990)
                    onDismiss()
                },
                enabled = host.isNotBlank(),
                modifier = Modifier.testTag("save_sunshine_button")
            ) {
                Text("Save Host")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AddHubShortcutDialog(
    onAdd: (title: String, subtitle: String, target: String) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var title by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var subtitle by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var target by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Hub Shortcut", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Paste a Tailscale Web UI URL (https://pc.tailnet.ts.net/index.html), any HTTP/HTTPS URL, or an Android package ID. Use {host} for your dynamic Home Server host.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = { Text("URL or App Package") },
                    placeholder = { Text("https://pc.tailnet.ts.net/index.html or com.termux") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                if (pasted.isNotBlank()) {
                                    target = pasted
                                    if (title.isBlank()) {
                                        val host = HomeServerClient().extractHost(pasted)
                                        if (host.isNotBlank()) {
                                            title = host.substringBefore('.').replaceFirstChar { it.uppercase() }
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.testTag("paste_shortcut_target_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentPaste,
                                contentDescription = "Paste URL from clipboard",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("custom_shortcut_target")
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Shortcut Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_shortcut_title")
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Description (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(title, subtitle, target)
                    onDismiss()
                },
                enabled = title.isNotBlank() && target.isNotBlank(),
                modifier = Modifier.testTag("confirm_add_shortcut_button")
            ) {
                Text("Add Shortcut")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun EditHubShortcutDialog(
    shortcut: AppShortcutEntity,
    onSave: (title: String, subtitle: String, target: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(shortcut.id) { mutableStateOf(shortcut.title) }
    var subtitle by remember(shortcut.id) { mutableStateOf(shortcut.subtitle) }
    var target by remember(shortcut.id) {
        mutableStateOf(shortcut.launchUrl.ifBlank { shortcut.packageName })
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.shortcut_edit_title), style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Shortcut Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_shortcut_title_input")
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Description (Optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_shortcut_subtitle_input")
                )
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = { Text("App Package or URL") },
                    placeholder = { Text("http://{host}:8096 or com.termux") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_shortcut_target_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(title, subtitle, target)
                    onDismiss()
                },
                enabled = title.trim().isNotBlank() && target.trim().isNotBlank(),
                modifier = Modifier.testTag("confirm_edit_shortcut_button")
            ) {
                Text(stringResource(R.string.shortcut_save_changes))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
