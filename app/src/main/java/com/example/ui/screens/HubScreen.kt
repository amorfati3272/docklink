package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.integrations.HomeServerClient
import com.example.core.model.AdbConnectionState
import com.example.data.DockSettings
import com.example.data.local.AppShortcutEntity
import com.example.data.local.SessionLogEntity
import com.example.ui.DockUiState
import com.example.ui.HomeServerUiState
import com.example.ui.components.MachinedCard
import com.example.ui.components.QrCodeCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MonoTextStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HubFilter(val label: String) {
    ALL("All"),
    APPS("Apps"),
    HOME_SERVER("Home PC"),
    WEB_WATCH("Web & Watch")
}

/**
 * Single unified Hub menu combining Moonlight (+ Pick App), Ecosystem & Personal Shortcuts,
 * Tailscale Home Server dashboard, Local Web Hub, Wear OS Watch Companion, and Activity Log.
 */
@Composable
fun HubScreen(
    uiState: DockUiState,
    settings: DockSettings,
    homeServerState: HomeServerUiState,
    resolvedHomeHost: String,
    adbState: AdbConnectionState,
    isRunning: Boolean,
    activePort: Int,
    clientCount: Int,
    lastError: String?,
    sessionLogs: List<SessionLogEntity>,
    shortcuts: List<AppShortcutEntity>,
    onToggleHub: () -> Unit,
    onRotatePin: () -> Unit,
    onClearLogs: () -> Unit,
    onOpenWearPreview: () -> Unit,
    onInstallSelfToTarget: () -> Unit,
    onPickCustomApkForTarget: () -> Unit,
    onLaunchSelfOnTarget: () -> Unit,
    onLaunchShortcut: (AppShortcutEntity) -> Unit,
    onProbeHost: (AppShortcutEntity) -> Unit,
    onUpdateSunshineEndpoint: (String, Int) -> Unit,
    onSelectMoonlightFork: (String) -> Unit,
    onAddCustomShortcut: (String, String, String) -> Unit,
    onUpdateCustomShortcut: (AppShortcutEntity, String, String, String) -> Unit = { _, _, _, _ -> },
    onDeleteCustomShortcut: (Long) -> Unit,
    onRefreshEnvironment: () -> Unit,
    onUpdateHomeServerConfig: (url: String, mac: String, broadcast: String, port: Int) -> Unit,
    onWakeHomePc: () -> Unit = {},
    onRefreshHomeServer: () -> Unit,
    onOpenExternalUrl: (String, String) -> Unit,
    onToggleHomeFavorite: (String) -> Unit,
    onSetHomeHideInactive: (Boolean) -> Unit,
    onSetHomePerfExpanded: (Boolean) -> Unit,
    onToggleHomePerfPause: () -> Unit,
    onPingHomePeer: (HomeServerClient.PeerStatus) -> Unit,
    onRefreshHomeNetwork: () -> Unit,
    onRunShellCommand: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    var activeFilter by rememberSaveable { mutableStateOf(HubFilter.ALL) }
    var showMoonlightPicker by remember { mutableStateOf(false) }
    var showSunshineDialog by remember { mutableStateOf(false) }
    var showAddShortcutDialog by remember { mutableStateOf(false) }
    var editingShortcut by remember { mutableStateOf<AppShortcutEntity?>(null) }
    var showHomeServerDialog by remember { mutableStateOf(false) }
    var showQrCard by rememberSaveable { mutableStateOf(false) }
    var qrForWatch by rememberSaveable { mutableStateOf(false) }
    var logsExpanded by rememberSaveable { mutableStateOf(false) }
    var shellInput by remember { mutableStateOf("") }
    var shellExpanded by rememberSaveable { mutableStateOf(false) }

    val activeMoonlightPkg = settings.preferredMoonlightPackage
        .ifBlank { uiState.installedStatus.moonlightPackage }
    val activeMoonlightEntry = uiState.installedStatus.moonlightForks.firstOrNull()
    val isMoonlightInstalled = uiState.installedStatus.moonlightInstalled
    val moonlightDisplayName = if (isMoonlightInstalled && !activeMoonlightEntry?.name.isNullOrBlank()) {
        activeMoonlightEntry!!.name
    } else {
        "Moonlight"
    }

    if (showMoonlightPicker) {
        MoonlightAppPickerDialog(
            installedApps = uiState.installedStatus.installedApps,
            currentSelectedPackage = activeMoonlightPkg,
            onRefreshApps = onRefreshEnvironment,
            onSelectPackage = onSelectMoonlightFork,
            onDismiss = { showMoonlightPicker = false }
        )
    }

    if (showSunshineDialog) {
        ConfigureSunshineDialog(
            initialHost = settings.sunshineHost,
            initialPort = settings.sunshinePort,
            onSave = onUpdateSunshineEndpoint,
            onDismiss = { showSunshineDialog = false }
        )
    }

    if (showAddShortcutDialog) {
        AddHubShortcutDialog(
            onAdd = onAddCustomShortcut,
            onDismiss = { showAddShortcutDialog = false }
        )
    }

    editingShortcut?.let { targetShortcut ->
        EditHubShortcutDialog(
            shortcut = targetShortcut,
            onSave = { title, subtitle, target ->
                onUpdateCustomShortcut(targetShortcut, title, subtitle, target)
            },
            onDismiss = { editingShortcut = null }
        )
    }

    if (showHomeServerDialog) {
        ConfigureHomeServerDialog(
            initialUrl = settings.homeServerUrl,
            initialMac = settings.homePcMacAddress,
            initialBroadcast = settings.homePcBroadcastIp,
            initialWolPort = settings.homePcWolPort,
            onSave = onUpdateHomeServerConfig,
            onDismiss = { showHomeServerDialog = false }
        )
    }

    val builtIn = remember(shortcuts) { shortcuts.filter { it.isBuiltIn } }
    val custom = remember(shortcuts) { shortcuts.filterNot { it.isBuiltIn } }
    val lanUrl = uiState.networkSnapshot.lanIp?.let { "http://$it:$activePort" }
    val watchUrl = uiState.networkSnapshot.lanIp?.let { "http://$it:$activePort/watch" }
    val tailscaleUrl = uiState.networkSnapshot.tailscaleIp?.let { "http://$it:$activePort" }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Unified Hub Header & Quick Filter Bar
        item(key = "hub_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "HUB COMMAND",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Apps, Home PC & Watch",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TelemetryPill(
                            label = if (isRunning) "HUB :$activePort" else "HUB OFF",
                            dotColor = if (isRunning) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                        )
                        IconButton(
                            onClick = {
                                onRefreshEnvironment()
                                if (settings.homeServerUrl.isNotBlank()) onRefreshHomeServer()
                            },
                            modifier = Modifier.testTag("refresh_hub_all_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh Hub", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HubFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("hub_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // 2. Pinned Favorites (shown at top when any service is starred)
        if (settings.homeServerFavorites.isNotEmpty() &&
            (activeFilter == HubFilter.ALL || activeFilter == HubFilter.HOME_SERVER)
        ) {
            item(key = "hub_favorites") {
                HomeServerFavoritesCard(
                    favorites = settings.homeServerFavorites,
                    host = resolvedHomeHost,
                    homeSnapshot = homeServerState.homeSnapshot,
                    onOpenUrl = onOpenExternalUrl,
                    onToggleFavorite = onToggleHomeFavorite
                )
            }
        }

        // 3. Apps & Streaming Shortcuts (Simplified Moonlight + Pick App, Sunshine, Tailscale, Custom)
        if (activeFilter == HubFilter.ALL || activeFilter == HubFilter.APPS) {
            item(key = "hub_apps_section") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Apps & Shortcuts",
                        icon = Icons.Filled.SportsEsports,
                        trailing = {
                            FilledTonalButton(
                                onClick = { showAddShortcutDialog = true },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("add_custom_shortcut_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.action_add_shortcut))
                            }
                        }
                    )

                    builtIn.forEach { item ->
                        when (item.category) {
                            "MOONLIGHT" -> {
                                MachinedCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)) {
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
                                            Icon(Icons.Filled.SportsEsports, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                                            Column {
                                                Text(moonlightDisplayName, style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    text = if (isMoonlightInstalled) activeMoonlightPkg else "PC game & desktop client",
                                                    style = MonoTextStyle,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        TelemetryPill(
                                            label = if (isMoonlightInstalled) "READY" else "GET APP",
                                            dotColor = if (isMoonlightInstalled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                                        )
                                    }

                                    Spacer(Modifier.height(12.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { onLaunchShortcut(item) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("launch_shortcut_${item.slug}")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = if (isMoonlightInstalled) "Launch $moonlightDisplayName" else "Install Moonlight",
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = {
                                                onRefreshEnvironment()
                                                showMoonlightPicker = true
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("edit_moonlight_fork_button")
                                        ) {
                                            Icon(Icons.Filled.Apps, contentDescription = "Pick Moonlight app", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Pick App")
                                        }
                                    }
                                }
                            }

                            "SUNSHINE" -> {
                                val rtt = uiState.probeLatenciesMs[item.id]
                                val probed = uiState.probeLatenciesMs.containsKey(item.id)
                                val probing = item.id in uiState.probingShortcutIds
                                MachinedCard(borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)) {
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
                                            Icon(Icons.Filled.WbSunny, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(22.dp))
                                            Column {
                                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    text = "${settings.sunshineHost}:${settings.sunshinePort}",
                                                    style = MonoTextStyle,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        TelemetryPill(
                                            label = when {
                                                !probed -> "WEB UI"
                                                rtt != null -> "${rtt}ms"
                                                else -> "OFFLINE"
                                            },
                                            dotColor = when {
                                                !probed -> MaterialTheme.colorScheme.primary
                                                rtt != null -> MaterialTheme.colorScheme.secondary
                                                else -> MaterialTheme.colorScheme.error
                                            }
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(
                                            onClick = { onLaunchShortcut(item) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.tertiary,
                                                contentColor = MaterialTheme.colorScheme.onTertiary
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("launch_shortcut_${item.slug}")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Open Web UI", fontWeight = FontWeight.Bold)
                                        }
                                        FilledTonalButton(
                                            onClick = { onProbeHost(item) },
                                            enabled = !probing,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("probe_sunshine_button")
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
                                            onClick = { showSunshineDialog = true },
                                            modifier = Modifier.testTag("edit_sunshine_button")
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit Sunshine host")
                                        }
                                    }
                                }
                            }

                            else -> {
                                MachinedCard(borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)) {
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
                                            Icon(Icons.Filled.VpnLock, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(22.dp))
                                            Column {
                                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    text = uiState.networkSnapshot.tailscaleIp ?: item.subtitle,
                                                    style = if (uiState.networkSnapshot.tailscaleIp != null) MonoTextStyle else MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = { onLaunchShortcut(item) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.secondary,
                                                contentColor = MaterialTheme.colorScheme.onSecondary
                                            ),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("launch_shortcut_${item.slug}")
                                        ) {
                                            Text(
                                                text = if (uiState.installedStatus.tailscaleInstalled) "Open" else "Install",
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Personal Shortcuts
                    if (custom.isNotEmpty()) {
                        custom.forEach { shortcut ->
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
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("launch_custom_${shortcut.id}")
                                        ) {
                                            Text("Open")
                                        }
                                        IconButton(
                                            onClick = { editingShortcut = shortcut },
                                            modifier = Modifier.testTag("edit_custom_${shortcut.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = stringResource(R.string.shortcut_rename_cd),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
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
            }
        }

        // 4. Tailscale Home Server Section
        if (activeFilter == HubFilter.ALL || activeFilter == HubFilter.HOME_SERVER) {
            item(key = "hub_home_server") {
                HomeServerDashboardSection(
                    settings = settings,
                    homeState = homeServerState,
                    resolvedHost = resolvedHomeHost,
                    onConfigureHost = { showHomeServerDialog = true },
                    onRefreshHome = onRefreshHomeServer,
                    onOpenUrl = onOpenExternalUrl,
                    onToggleFavorite = onToggleHomeFavorite,
                    onSetHideInactive = onSetHomeHideInactive,
                    onSetPerformanceExpanded = onSetHomePerfExpanded,
                    onTogglePerformancePause = onToggleHomePerfPause,
                    onPingPeer = onPingHomePeer,
                    onRefreshNetwork = onRefreshHomeNetwork,
                    onAddPortShortcut = onAddCustomShortcut,
                    onWakePc = onWakeHomePc
                )
            }
        }

        // 5. Local Web Hub & ADB Remote Install
        if (activeFilter == HubFilter.ALL || activeFilter == HubFilter.WEB_WATCH) {
            item(key = "hub_local_web_and_watch") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Local Web Hub & Remote",
                        icon = Icons.Filled.Hub
                    )

                    // Local Web Hub Card
                    MachinedCard(
                        borderColor = if (isRunning) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isRunning) "Web Hub Live on :$activePort" else "Local Web Hub Offline",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Browser mouse, media remote, clipboard push, ADB shell & /watch mode.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            TelemetryPill(
                                label = if (isRunning) "$clientCount LIVE" else "OFF",
                                dotColor = if (isRunning) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                            )
                        }

                        if (!lastError.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(lastError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onToggleHub,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isRunning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    contentColor = if (isRunning) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("toggle_web_hub_button")
                            ) {
                                Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isRunning) stringResource(R.string.action_stop_hub)
                                    else stringResource(R.string.action_start_hub),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (isRunning) {
                                OutlinedButton(
                                    onClick = {
                                        val target = lanUrl ?: "http://127.0.0.1:$activePort"
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("open_web_hub_browser_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open Web Hub", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open")
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        HubEndpointRow("LAN", MaterialTheme.colorScheme.primary, lanUrl ?: "Connect Wi-Fi", lanUrl != null, { lanUrl?.let { clipboard.setText(AnnotatedString(it)) } }, "copy_lan_url_button")
                        Spacer(Modifier.height(6.dp))
                        HubEndpointRow("WATCH (/watch)", MaterialTheme.colorScheme.tertiary, watchUrl ?: "Connect Wi-Fi", watchUrl != null, { watchUrl?.let { clipboard.setText(AnnotatedString(it)) } }, "copy_watch_url_button")
                        if (tailscaleUrl != null) {
                            Spacer(Modifier.height(6.dp))
                            HubEndpointRow("TAILSCALE", MaterialTheme.colorScheme.secondary, tailscaleUrl, true, { clipboard.setText(AnnotatedString(tailscaleUrl)) }, "copy_tailscale_url_button")
                        }

                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = settings.webHubPin.ifBlank { "------" },
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp,
                                        letterSpacing = 3.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("web_hub_pin_text")
                                    )
                                }
                                Row {
                                    IconButton(
                                        onClick = { clipboard.setText(AnnotatedString(settings.webHubPin)) },
                                        modifier = Modifier.testTag("copy_pin_button")
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.cd_copy_token), tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(
                                        onClick = onRotatePin,
                                        modifier = Modifier.testTag("rotate_pin_button")
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.cd_rotate_token), tint = MaterialTheme.colorScheme.tertiary)
                                    }
                                    if (lanUrl != null && settings.webHubPin.isNotBlank()) {
                                        IconButton(
                                            onClick = { showQrCard = !showQrCard },
                                            modifier = Modifier.testTag("toggle_qr_card_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.QrCode2,
                                                contentDescription = "Toggle Auto-PIN QR code",
                                                tint = if (showQrCard) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (showQrCard && lanUrl != null && settings.webHubPin.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = !qrForWatch,
                                    onClick = { qrForWatch = false },
                                    label = { Text("Desktop / Phone") },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("qr_target_desktop")
                                )
                                FilterChip(
                                    selected = qrForWatch,
                                    onClick = { qrForWatch = true },
                                    label = { Text("Watch (/watch)") },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("qr_target_watch")
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            val targetBase = if (qrForWatch && watchUrl != null) watchUrl else lanUrl
                            QrCodeCard(
                                payload = "$targetBase?pin=${settings.webHubPin}",
                                caption = if (qrForWatch) "Scan to open /watch unlocked" else "Scan from any browser on LAN"
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val url = lanUrl ?: "http://127.0.0.1:$activePort"
                                    clipboard.setText(AnnotatedString("$url?pin=${settings.webHubPin}"))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("hub_copy_autologin_link_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy Auto-PIN Link")
                            }
                            Text(
                                text = "Clipboard sync ready via /api/clipboard",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // ADB Remote Install Card
                    MachinedCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                        SectionHeader(
                            title = "ADB Remote Install",
                            icon = Icons.Filled.Download,
                            trailing = {
                                TelemetryPill(
                                    label = if (adbState == AdbConnectionState.CONNECTED) "ADB READY" else "CONNECT ADB",
                                    dotColor = if (adbState == AdbConnectionState.CONNECTED) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                                )
                            }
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
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("hub_install_watch_adb_button")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (uiState.isInstallingSelf) "Installing..." else "Install DockLink", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onLaunchSelfOnTarget,
                                enabled = adbState == AdbConnectionState.CONNECTED,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("hub_launch_watch_adb_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Launch")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onPickCustomApkForTarget,
                                enabled = adbState == AdbConnectionState.CONNECTED && !uiState.isInstallingSelf,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("hub_pick_apk_adb_button")
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Push .APK")
                            }
                            FilledTonalButton(
                                onClick = onOpenWearPreview,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("open_wear_preview_button")
                            ) {
                                Icon(Icons.Filled.Watch, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Preview UI")
                            }
                        }
                    }

                    // Collapsible Pure-Kotlin ADB Shell Console
                    MachinedCard {
                        SectionHeader(
                            title = stringResource(R.string.section_adb_console),
                            icon = Icons.Filled.Terminal,
                            trailing = {
                                IconButton(
                                    onClick = { shellExpanded = !shellExpanded },
                                    modifier = Modifier.testTag("toggle_adb_shell_expand_button")
                                ) {
                                    Icon(
                                        imageVector = if (shellExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = if (shellExpanded) "Collapse ADB shell" else "Expand ADB shell"
                                    )
                                }
                            }
                        )

                        AnimatedVisibility(visible = shellExpanded) {
                            Column {
                                Spacer(Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AssistChip(
                                        onClick = { onRunShellCommand("wm size") },
                                        label = { Text("wm size", style = MonoTextStyle) },
                                        modifier = Modifier.testTag("chip_wm_size")
                                    )
                                    AssistChip(
                                        onClick = { onRunShellCommand("dumpsys battery | grep level") },
                                        label = { Text("battery", style = MonoTextStyle) },
                                        modifier = Modifier.testTag("chip_battery")
                                    )
                                    AssistChip(
                                        onClick = { onRunShellCommand("dumpsys display | grep mDisplayId") },
                                        label = { Text("displays", style = MonoTextStyle) },
                                        modifier = Modifier.testTag("chip_displays")
                                    )
                                }

                                Spacer(Modifier.height(8.dp))

                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        uiState.adbShellOutput.takeLast(8).forEach { line ->
                                            Text(
                                                text = line,
                                                style = MonoTextStyle,
                                                color = if (line.startsWith("$")) MaterialTheme.colorScheme.primary
                                                else if (line.startsWith("error:") || line.startsWith("pair error:")) MaterialTheme.colorScheme.error
                                                else if (line.startsWith("Successfully paired")) MaterialTheme.colorScheme.secondary
                                                else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = shellInput,
                                        onValueChange = { shellInput = it },
                                        placeholder = { Text("adb shell command...", style = MonoTextStyle) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("adb_shell_input")
                                    )
                                    Button(
                                        onClick = {
                                            onRunShellCommand(shellInput)
                                            shellInput = ""
                                        },
                                        enabled = shellInput.isNotBlank() && adbState == AdbConnectionState.CONNECTED,
                                        modifier = Modifier.testTag("adb_shell_run_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(R.string.action_send_command))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HubEndpointRow(
    badge: String,
    badgeColor: Color,
    url: String,
    canCopy: Boolean,
    onCopy: () -> Unit,
    testTag: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(badge, style = MaterialTheme.typography.labelSmall, color = badgeColor)
                Text(url, style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (canCopy) {
                IconButton(onClick = onCopy, modifier = Modifier.testTag(testTag)) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.cd_copy_url), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
