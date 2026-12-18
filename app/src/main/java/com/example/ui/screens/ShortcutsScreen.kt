package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.AdbConnectionState
import com.example.data.DockSettings
import com.example.data.local.AppShortcutEntity
import com.example.ui.DockUiState
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryPill
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.MeshEmerald
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryAmber

@Composable
fun ShortcutsScreen(
    uiState: DockUiState,
    settings: DockSettings,
    adbState: AdbConnectionState,
    shortcuts: List<AppShortcutEntity>,
    onLaunchShortcut: (AppShortcutEntity) -> Unit,
    onProbeHost: (AppShortcutEntity) -> Unit,
    onUpdateSunshineEndpoint: (String, Int) -> Unit,
    onSelectMoonlightFork: (String) -> Unit,
    onAddCustomShortcut: (String, String, String) -> Unit,
    onDeleteCustomShortcut: (Long) -> Unit,
    onRefreshEnvironment: () -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onOpenWearPreview: () -> Unit,
    onInstallSelfToTarget: () -> Unit,
    onLaunchSelfOnTarget: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddShortcutDialog by remember { mutableStateOf(false) }
    var showEditSunshineDialog by remember { mutableStateOf(false) }
    var showCustomMoonlightDialog by remember { mutableStateOf(false) }

    if (showCustomMoonlightDialog) {
        var customPkg by remember {
            mutableStateOf(settings.preferredMoonlightPackage.ifBlank { uiState.installedStatus.moonlightPackage })
        }
        AlertDialog(
            onDismissRequest = { showCustomMoonlightDialog = false },
            title = { Text("Custom Moonlight Fork", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter the exact Android package name for your Moonlight fork (for example com.limelight.vplus, com.limelight.noir, or a custom build package ID).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = customPkg,
                        onValueChange = { customPkg = it.trim() },
                        label = { Text("Fork Package Name") },
                        placeholder = { Text("com.limelight.vplus") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_moonlight_pkg_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSelectMoonlightFork(customPkg.trim())
                        showCustomMoonlightDialog = false
                    },
                    enabled = customPkg.isNotBlank(),
                    modifier = Modifier.testTag("save_custom_moonlight_button")
                ) {
                    Text("Use Fork")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            onSelectMoonlightFork("")
                            showCustomMoonlightDialog = false
                        }
                    ) {
                        Text("Auto")
                    }
                    TextButton(onClick = { showCustomMoonlightDialog = false }) { Text("Cancel") }
                }
            }
        )
    }

    if (showEditSunshineDialog) {
        var host by remember { mutableStateOf(settings.sunshineHost) }
        var port by remember { mutableStateOf(settings.sunshinePort.toString()) }
        AlertDialog(
            onDismissRequest = { showEditSunshineDialog = false },
            title = { Text("Configure Sunshine Host", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter your Sunshine PC's LAN IP or Tailscale IP (100.x.y.z). Default HTTPS Web UI port is 47990.",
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
                        onUpdateSunshineEndpoint(host, port.toIntOrNull() ?: 47990)
                        showEditSunshineDialog = false
                    },
                    enabled = host.isNotBlank(),
                    modifier = Modifier.testTag("save_sunshine_button")
                ) {
                    Text("Save Host")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditSunshineDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddShortcutDialog) {
        var title by remember { mutableStateOf("") }
        var subtitle by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddShortcutDialog = false },
            title = { Text("Add Dock Shortcut", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter an Android package name (e.g. com.termux) or an HTTP/HTTPS web panel URL (e.g. http://100.64.0.10:8123).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    OutlinedTextField(
                        value = target,
                        onValueChange = { target = it },
                        label = { Text("App Package or URL") },
                        placeholder = { Text("https://... or com.package.name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("custom_shortcut_target")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddCustomShortcut(title, subtitle, target)
                        showAddShortcutDialog = false
                    },
                    enabled = title.isNotBlank() && target.isNotBlank(),
                    modifier = Modifier.testTag("confirm_add_shortcut_button")
                ) {
                    Text("Add Shortcut")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddShortcutDialog = false }) { Text("Cancel") }
            }
        )
    }

    val builtIn = shortcuts.filter { it.isBuiltIn }
    val custom = shortcuts.filterNot { it.isBuiltIn }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Live Tailscale Mesh Status Banner
        item {
            val tsActive = uiState.networkSnapshot.isTailscaleActive
            MachinedCard(
                borderColor = if (tsActive) MeshEmerald else TelemetryAmber.copy(alpha = 0.5f)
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
                            tint = if (tsActive) MeshEmerald else TelemetryAmber,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "TAILSCALE MESH TUNNEL",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (tsActive) MeshEmerald else TelemetryAmber
                            )
                            Text(
                                text = if (tsActive) "Mesh Active • ${uiState.networkSnapshot.tailscaleIp}"
                                else "Mesh Tunnel Inactive",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (tsActive) "Reachable across your Tailnet for remote ADB, Sunshine, & Web Hub."
                                else "Launch Tailscale to enable remote 100.x.y.z streaming outside your home LAN.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onRefreshEnvironment,
                        modifier = Modifier.testTag("refresh_tailscale_button")
                    ) {
                        Text("Refresh")
                    }
                }
            }
        }

        // 2. Built-in Streaming & Mesh Ecosystem (Moonlight, Sunshine, Tailscale)
        item {
            SectionHeader(
                title = stringResource(R.string.section_ecosystem_integrations),
                icon = Icons.Filled.SportsEsports
            )
        }

        builtIn.forEach { item ->
            item(key = "builtin_${item.id}") {
                val activeMoonlightPkg = settings.preferredMoonlightPackage
                    .ifBlank { uiState.installedStatus.moonlightPackage }
                val activeMoonlightFork = uiState.installedStatus.moonlightForks
                    .firstOrNull { it.packageName == activeMoonlightPkg }
                val isSelectedMoonlightInstalled = activeMoonlightFork?.isInstalled
                    ?: uiState.installedStatus.moonlightInstalled

                val (icon, accent, statusText, statusColor) = when (item.category) {
                    "MOONLIGHT" -> Quad(
                        Icons.Filled.SportsEsports,
                        SignalCyan,
                        if (isSelectedMoonlightInstalled) "INSTALLED" else "GET APP",
                        if (isSelectedMoonlightInstalled) MeshEmerald else TelemetryAmber
                    )
                    "SUNSHINE" -> {
                        val rtt = uiState.probeLatenciesMs[item.id]
                        val probed = uiState.probeLatenciesMs.containsKey(item.id)
                        Quad(
                            Icons.Filled.WbSunny,
                            TelemetryAmber,
                            when {
                                !probed -> "${settings.sunshineHost}:${settings.sunshinePort}"
                                rtt != null -> "ONLINE • ${rtt}ms"
                                else -> "OFFLINE"
                            },
                            when {
                                !probed -> SignalCyan
                                rtt != null -> MeshEmerald
                                else -> AlertCoral
                            }
                        )
                    }
                    else -> Quad(
                        Icons.Filled.VpnLock,
                        MeshEmerald,
                        when {
                            uiState.networkSnapshot.isTailscaleActive -> "MESH UP"
                            uiState.installedStatus.tailscaleInstalled -> "INSTALLED"
                            else -> "GET APP"
                        },
                        if (uiState.networkSnapshot.isTailscaleActive) MeshEmerald else TelemetryAmber
                    )
                }

                MachinedCard(borderColor = accent.copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = accent.copy(alpha = 0.16f)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier
                                        .padding(10.dp)
                                        .size(24.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = if (item.category == "MOONLIGHT" && activeMoonlightFork != null) {
                                        activeMoonlightFork.name
                                    } else {
                                        item.title
                                    },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (item.category == "MOONLIGHT") {
                                        "$activeMoonlightPkg • ${item.subtitle}"
                                    } else {
                                        item.subtitle
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        TelemetryPill(label = statusText, dotColor = statusColor)
                    }

                    if (item.category == "MOONLIGHT" && uiState.installedStatus.moonlightForks.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Moonlight Fork (green dot = installed)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(
                                onClick = { showCustomMoonlightDialog = true },
                                modifier = Modifier.testTag("edit_moonlight_fork_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Set custom Moonlight fork package",
                                    tint = SignalCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.installedStatus.moonlightForks.forEach { fork ->
                                FilterChip(
                                    selected = fork.packageName == activeMoonlightPkg,
                                    onClick = { onSelectMoonlightFork(fork.packageName) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (fork.isInstalled) MeshEmerald
                                                    else MaterialTheme.colorScheme.outlineVariant
                                                )
                                        )
                                    },
                                    label = { Text(fork.name) },
                                    modifier = Modifier.testTag("moonlight_fork_${fork.id}")
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { onLaunchShortcut(item) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("launch_shortcut_${item.slug}")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = when (item.category) {
                                    "SUNSHINE" -> "Open Web UI"
                                    "MOONLIGHT" -> {
                                        val forkName = activeMoonlightFork?.name ?: "Moonlight"
                                        if (isSelectedMoonlightInstalled) "Launch $forkName" else "Install $forkName"
                                    }
                                    else -> if (uiState.installedStatus.tailscaleInstalled) "Open Tailscale" else "Install Tailscale"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (item.category == "SUNSHINE") {
                            val probing = item.id in uiState.probingShortcutIds
                            FilledTonalButton(
                                onClick = { onProbeHost(item) },
                                enabled = !probing,
                                modifier = Modifier.testTag("probe_sunshine_button")
                            ) {
                                if (probing) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Filled.NetworkPing, contentDescription = stringResource(R.string.cd_probe_host), modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Text("Ping")
                            }
                            IconButton(
                                onClick = { showEditSunshineDialog = true },
                                modifier = Modifier.testTag("edit_sunshine_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Edit Sunshine host",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Custom User Dock Shortcuts
        item {
            SectionHeader(
                title = "Custom Dock Shortcuts",
                icon = Icons.Filled.Apps,
                trailing = {
                    FilledTonalButton(
                        onClick = { showAddShortcutDialog = true },
                        modifier = Modifier.testTag("add_custom_shortcut_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_add_shortcut))
                    }
                }
            )
        }

        if (custom.isEmpty()) {
            item {
                MachinedCard {
                    Text(
                        text = "Pin any companion app (Parsec, RustDesk, Termux) or local web dashboard (Home Assistant, Proxmox, OctoPrint) for one-tap dock launching.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            custom.forEach { shortcut ->
                item(key = "custom_${shortcut.id}") {
                    MachinedCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(shortcut.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = shortcut.launchUrl.ifBlank { shortcut.packageName },
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FilledTonalButton(
                                    onClick = { onLaunchShortcut(shortcut) },
                                    modifier = Modifier.testTag("launch_custom_${shortcut.id}")
                                ) {
                                    Text("Open")
                                }
                                IconButton(
                                    onClick = { onDeleteCustomShortcut(shortcut.id) },
                                    modifier = Modifier.testTag("delete_custom_${shortcut.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Delete custom shortcut",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Wear OS Watch Companion & Dock Display Settings
        item {
            MachinedCard(borderColor = SignalCyan.copy(alpha = 0.4f)) {
                SectionHeader(
                    title = "Wear OS Watch & Display",
                    icon = Icons.Filled.Watch,
                    trailing = {
                        TelemetryPill(label = "WATCH APP", dotColor = MeshEmerald)
                    }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Connect your Wear OS watch via Wireless ADB on the Dock tab to push or launch DockLink directly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onInstallSelfToTarget,
                        enabled = adbState == AdbConnectionState.CONNECTED && !uiState.isInstallingSelf,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MeshEmerald,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("shortcuts_install_watch_adb_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (uiState.isInstallingSelf) "Installing..." else "Install (ADB)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = onLaunchSelfOnTarget,
                        enabled = adbState == AdbConnectionState.CONNECTED,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("shortcuts_launch_watch_adb_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Launch Watch")
                    }
                }
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = onOpenWearPreview,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_wear_preview_button")
                ) {
                    Icon(Icons.Filled.Watch, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Preview & Test Wear OS Watch UI")
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Keep Dock Display Awake", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Prevents screen sleep while using DockLink",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.keepScreenOn,
                        onCheckedChange = onSetKeepScreenOn,
                        modifier = Modifier.testTag("keep_screen_on_switch")
                    )
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
