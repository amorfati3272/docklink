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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.DynamicModuleIds
import com.example.core.modules.FeatureModulesState
import com.example.core.tailnet.EmbeddedTailnetConfig
import com.example.core.tailnet.EmbeddedTailnetState
import com.example.data.DockSettings
import com.example.data.local.AppShortcutEntity
import com.example.data.local.SessionLogEntity
import com.example.ui.DockUiState
import com.example.ui.HomeServerUiState
import com.example.ui.components.EmbeddedTailnetCard
import com.example.ui.components.MachinedCard
import com.example.ui.components.QrCodeCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MonoTextStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HubFilter(val labelRes: Int?, val fallbackLabel: String) {
    ALL(null, "All"),
    APPS(null, "Apps"),
    ADDONS(R.string.hub_filter_addons, "Add-ons"),
    HOME_SERVER(null, "Home PC"),
    WEB_HUB(null, "Web Hub")
}

/**
 * Unified Hub menu combining Moonlight (+ Pick App), Ecosystem & Personal Shortcuts,
 * Tailscale Home Server dashboard, and Local Web Hub for browsers/external clients.
 */
@Composable
fun HubScreen(
    uiState: DockUiState,
    settings: DockSettings,
    homeServerState: HomeServerUiState,
    resolvedHomeHost: String,
    isRunning: Boolean,
    activePort: Int,
    clientCount: Int,
    lastError: String?,
    sessionLogs: List<SessionLogEntity>,
    shortcuts: List<AppShortcutEntity>,
    onToggleHub: () -> Unit,
    onRotatePin: () -> Unit,
    onClearLogs: () -> Unit,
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
    onOpenWearPreview: () -> Unit = {},
    featureModulesState: FeatureModulesState = FeatureModulesState(),
    embeddedTailnetState: EmbeddedTailnetState = EmbeddedTailnetState(),
    onInstallFeatureModule: (String) -> Unit = {},
    onUninstallFeatureModule: (String) -> Unit = {},
    onSetMoonlightRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onLaunchInstalledMoonlightApp: () -> Unit = {},
    onSetTailnetRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onUpdateEmbeddedTailnetConfig: (EmbeddedTailnetConfig) -> Unit = {},
    onToggleEmbeddedTailnet: () -> Unit = {},
    onOpenBuiltInBrowser: (url: String, title: String) -> Unit = { _, _ -> },
    onOpenMoonlightInStream: () -> Unit = {},
    onLaunchInstalledTailscaleApp: () -> Unit = {},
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
    var logsExpanded by rememberSaveable { mutableStateOf(false) }

    val activeMoonlightPkg = settings.preferredMoonlightPackage
        .ifBlank { uiState.installedStatus.moonlightPackage }
    val activeMoonlightEntry = uiState.installedStatus.moonlightForks.firstOrNull()
    val isMoonlightInstalled = uiState.installedStatus.moonlightInstalled
    val moonlightDisplayName = if (isMoonlightInstalled) {
        activeMoonlightEntry?.name?.takeIf { it.isNotBlank() } ?: "Moonlight"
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
                            text = "Apps, Add-ons & Web Hub",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TelemetryPill(
                            label = if (isRunning) "HUB :$activePort" else "HUB OFF",
                            dotColor = if (isRunning) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                        )
                        IconButton(
                            onClick = {
                                val defaultUrl = settings.homeServerUrl.trim()
                                    .ifBlank { lanUrl ?: "" }
                                    .ifBlank { "https://login.tailscale.com/admin/machines" }
                                onOpenBuiltInBrowser(defaultUrl, "Built-in Browser")
                            },
                            modifier = Modifier.testTag("hub_header_builtin_browser_button")
                        ) {
                            Icon(
                                Icons.Filled.Language,
                                contentDescription = stringResource(R.string.action_open_builtin_browser),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onOpenWearPreview,
                            modifier = Modifier.testTag("hub_header_wear_preview_button")
                        ) {
                            Icon(
                                Icons.Filled.Watch,
                                contentDescription = "Preview Watch UI",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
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
                        val chipLabel = filter.labelRes?.let { stringResource(it) } ?: filter.fallbackLabel
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(chipLabel, maxLines = 1, softWrap = false) },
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
                                val moonlightModReady = featureModulesState.moonlight.isReady
                                val useEmbeddedMoonlight = settings.moonlightRoutingPreference == ClientRoutingPreference.EMBEDDED ||
                                    (settings.moonlightRoutingPreference == ClientRoutingPreference.AUTO_PREFER_APP && !isMoonlightInstalled)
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
                                                    text = when {
                                                        useEmbeddedMoonlight -> if (moonlightModReady) "Embedded client ready" else "Embedded client • Stream"
                                                        isMoonlightInstalled -> activeMoonlightPkg
                                                        else -> "PC game & desktop client"
                                                    },
                                                    style = MonoTextStyle,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        TelemetryPill(
                                            label = when {
                                                useEmbeddedMoonlight -> if (moonlightModReady) "EMBEDDED" else "STREAM"
                                                isMoonlightInstalled -> "READY"
                                                else -> "GET APP"
                                            },
                                            dotColor = if (isMoonlightInstalled || moonlightModReady) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            }
                                        )
                                    }

                                    Spacer(Modifier.height(12.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                if (useEmbeddedMoonlight) onOpenMoonlightInStream()
                                                else onLaunchShortcut(item)
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("launch_shortcut_${item.slug}")
                                        ) {
                                            Icon(
                                                imageVector = if (useEmbeddedMoonlight) Icons.Filled.PlayArrow else Icons.AutoMirrored.Filled.OpenInNew,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = when {
                                                    useEmbeddedMoonlight -> stringResource(R.string.hub_launch_embedded)
                                                    isMoonlightInstalled -> "Launch"
                                                    else -> stringResource(R.string.action_get_app)
                                                },
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (useEmbeddedMoonlight) {
                                            FilledTonalButton(
                                                onClick = { onLaunchShortcut(item) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("hub_open_moonlight_app_secondary")
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = if (isMoonlightInstalled) stringResource(R.string.hub_open_app_short) else stringResource(R.string.action_get_app),
                                                    maxLines = 1
                                                )
                                            }
                                        } else {
                                            FilledTonalButton(
                                                onClick = onOpenMoonlightInStream,
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("hub_open_moonlight_stream_vplus")
                                            ) {
                                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Stream", maxLines = 1)
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onRefreshEnvironment()
                                                showMoonlightPicker = true
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("edit_moonlight_fork_button")
                                        ) {
                                            Icon(Icons.Filled.Apps, contentDescription = "Pick Moonlight app", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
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
                                val tsInstalled = uiState.installedStatus.tailscaleInstalled
                                val isEmbeddedActive = embeddedTailnetState.isConnected || embeddedTailnetState.isConnecting
                                val useEmbeddedTailnet = settings.tailnetRoutingPreference == ClientRoutingPreference.EMBEDDED ||
                                    (isEmbeddedActive && settings.tailnetRoutingPreference != ClientRoutingPreference.EXTERNAL_APP) ||
                                    (settings.tailnetRoutingPreference == ClientRoutingPreference.AUTO_PREFER_APP && !tsInstalled)
                                val activeTsIp = uiState.networkSnapshot.tailscaleIp
                                    ?: embeddedTailnetState.assignedLabel.takeIf { embeddedTailnetState.isConnected && it.isNotBlank() }
                                    ?: embeddedTailnetState.localProxyRule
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
                                                    text = when {
                                                        activeTsIp != null -> activeTsIp
                                                        useEmbeddedTailnet -> embeddedTailnetState.statusDetail
                                                        tsInstalled -> "Tailscale VPN app installed"
                                                        else -> "VPN & Embedded Tailnet add-on"
                                                    },
                                                    style = MonoTextStyle,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        TelemetryPill(
                                            label = when {
                                                activeTsIp != null -> "ACTIVE"
                                                useEmbeddedTailnet -> "EMBEDDED"
                                                tsInstalled -> "APP"
                                                else -> "ADD-ON"
                                            },
                                            dotColor = if (activeTsIp != null || useEmbeddedTailnet) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            }
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                if (useEmbeddedTailnet) onToggleEmbeddedTailnet()
                                                else if (tsInstalled) onLaunchInstalledTailscaleApp()
                                                else onLaunchShortcut(item)
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (useEmbeddedTailnet && isEmbeddedActive) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.secondary
                                                },
                                                contentColor = if (useEmbeddedTailnet && isEmbeddedActive) {
                                                    MaterialTheme.colorScheme.onError
                                                } else {
                                                    MaterialTheme.colorScheme.onSecondary
                                                }
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("launch_shortcut_${item.slug}")
                                        ) {
                                            Icon(
                                                imageVector = if (useEmbeddedTailnet) Icons.Filled.PowerSettingsNew else Icons.AutoMirrored.Filled.OpenInNew,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = when {
                                                    useEmbeddedTailnet && isEmbeddedActive -> stringResource(R.string.tailnet_disconnect_embedded)
                                                    useEmbeddedTailnet -> stringResource(R.string.tailnet_connect_embedded)
                                                    tsInstalled -> stringResource(R.string.tailnet_open_app)
                                                    else -> stringResource(R.string.action_get_app)
                                                },
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (!useEmbeddedTailnet) {
                                            FilledTonalButton(
                                                onClick = onToggleEmbeddedTailnet,
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("hub_launch_embedded_tailnet_secondary")
                                            ) {
                                                Icon(Icons.Filled.VpnLock, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Embedded", maxLines = 1)
                                            }
                                        } else if (tsInstalled) {
                                            FilledTonalButton(
                                                onClick = onLaunchInstalledTailscaleApp,
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("hub_open_tailscale_app_secondary")
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(stringResource(R.string.hub_open_app_short), maxLines = 1)
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { activeFilter = HubFilter.ADDONS },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("hub_open_addons_from_tailscale")
                                        ) {
                                            Icon(
                                                Icons.Filled.Extension,
                                                contentDescription = stringResource(R.string.hub_filter_addons),
                                                modifier = Modifier.size(16.dp)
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

        // 3b. Dedicated Add-ons Page (Dynamic Feature Modules: Embedded Moonlight & Embedded Tailnet)
        if (activeFilter == HubFilter.ADDONS) {
            item(key = "hub_addons_page") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val readyCount = listOf(featureModulesState.moonlight, featureModulesState.tailnet).count { it.isReady }
                    SectionHeader(
                        title = stringResource(R.string.hub_addons_section_title),
                        icon = Icons.Filled.Extension,
                        trailing = {
                            TelemetryPill(
                                label = "$readyCount/2 READY",
                                dotColor = if (readyCount > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                            )
                        }
                    )

                    // Add-on 1: Embedded Moonlight Client Module
                    val moonlightMod = featureModulesState.moonlight
                    MachinedCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                        imageVector = Icons.Filled.SportsEsports,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column {
                                        Text(
                                            text = stringResource(R.string.module_title_moonlight),
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = moonlightMod.statusDetail,
                                            style = MonoTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                TelemetryPill(
                                    label = when {
                                        moonlightMod.isReady -> "READY"
                                        isMoonlightInstalled -> "APP"
                                        else -> "MODULE"
                                    },
                                    dotColor = if (moonlightMod.isReady || isMoonlightInstalled) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.tertiary
                                    }
                                )
                            }

                            Text(
                                text = stringResource(R.string.hub_addon_moonlight_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ClientRoutingPreference.entries.forEach { pref ->
                                    FilterChip(
                                        selected = settings.moonlightRoutingPreference == pref,
                                        onClick = { onSetMoonlightRoutingPreference(pref) },
                                        label = {
                                            Text(
                                                text = when (pref) {
                                                    ClientRoutingPreference.AUTO_PREFER_APP ->
                                                        if (isMoonlightInstalled) "Auto ($moonlightDisplayName)" else "Auto"
                                                    ClientRoutingPreference.EMBEDDED -> "Embedded"
                                                    ClientRoutingPreference.EXTERNAL_APP -> "External"
                                                },
                                                style = MonoTextStyle,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("hub_addon_moonlight_routing_${pref.id}")
                                    )
                                }
                            }

                            if (moonlightMod.isInstalling) {
                                LinearProgressIndicator(
                                    progress = { moonlightMod.downloadProgress.coerceIn(0.05f, 1f) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!moonlightMod.isReady) {
                                    Button(
                                        onClick = { onInstallFeatureModule(DynamicModuleIds.FEATURE_MOONLIGHT) },
                                        enabled = !moonlightMod.isInstalling,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("hub_addon_install_moonlight")
                                    ) {
                                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.moonlight_install_vplus_module),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    Button(
                                        onClick = onOpenMoonlightInStream,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("hub_addon_open_moonlight_stream")
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.hub_addon_open_in_stream),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onUninstallFeatureModule(DynamicModuleIds.FEATURE_MOONLIGHT) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("hub_addon_remove_moonlight")
                                    ) {
                                        Text(stringResource(R.string.action_remove), maxLines = 1)
                                    }
                                }
                                if (isMoonlightInstalled) {
                                    FilledTonalButton(
                                        onClick = onLaunchInstalledMoonlightApp,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("hub_addon_launch_moonlight_app")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(R.string.moonlight_launch_app_btn), maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    // Add-on 2: Embedded Tailnet Module
                    EmbeddedTailnetCard(
                        tailscaleAppInstalled = uiState.installedStatus.tailscaleInstalled,
                        systemTailscaleIp = uiState.networkSnapshot.tailscaleIp,
                        routingPreference = settings.tailnetRoutingPreference,
                        moduleState = featureModulesState.tailnet,
                        tailnetConfig = settings.embeddedTailnetConfig,
                        tailnetState = embeddedTailnetState,
                        onSetRoutingPreference = onSetTailnetRoutingPreference,
                        onInstallModule = { onInstallFeatureModule(DynamicModuleIds.FEATURE_TAILNET) },
                        onUninstallModule = { onUninstallFeatureModule(DynamicModuleIds.FEATURE_TAILNET) },
                        onToggleEmbeddedConnect = onToggleEmbeddedTailnet,
                        onOpenTailscaleApp = onLaunchInstalledTailscaleApp,
                        onUpdateConfig = onUpdateEmbeddedTailnetConfig,
                        onOpenBuiltInBrowser = {
                            val target = settings.homeServerUrl.trim()
                                .ifBlank { lanUrl ?: "" }
                                .ifBlank { "https://login.tailscale.com/admin/machines" }
                            onOpenBuiltInBrowser(target, "Built-in Browser")
                        }
                    )

                    // Info note: Built-in Browser works for all links without any add-on
                    MachinedCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.hub_addons_browser_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = {
                                    val target = settings.homeServerUrl.trim()
                                        .ifBlank { lanUrl ?: "" }
                                        .ifBlank { "https://login.tailscale.com/admin/machines" }
                                    onOpenBuiltInBrowser(target, "Built-in Browser")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("hub_addons_open_browser_button")
                            ) {
                                Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_open_builtin_browser))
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

        // 5. Local Web Hub
        if (activeFilter == HubFilter.ALL || activeFilter == HubFilter.WEB_HUB) {
            item(key = "hub_local_web_and_watch") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Watch & Local Web Hub",
                        icon = Icons.Filled.Hub
                    )

                    // Wear OS Watch Preview Card (for phone / web emulation testing)
                    MachinedCard(
                        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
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
                                    imageVector = Icons.Filled.Watch,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = "Wear OS Watch Preview",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Test watch quick toggles, Air Mouse, and Link controls directly on screen.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = onOpenWearPreview,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("hub_open_wear_preview_button")
                        ) {
                            Icon(Icons.Filled.Watch, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Preview Watch UI", fontWeight = FontWeight.SemiBold)
                        }
                    }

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
                                    text = "Browser mouse, media remote & clipboard push over LAN or Tailscale.",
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
                                        onOpenBuiltInBrowser(target, "DockLink Web Hub")
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("open_web_hub_browser_button")
                                ) {
                                    Icon(Icons.Filled.Language, contentDescription = "Open Web Hub", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open")
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        HubEndpointRow("LAN", MaterialTheme.colorScheme.primary, lanUrl ?: "Connect Wi-Fi", lanUrl != null, { lanUrl?.let { clipboard.setText(AnnotatedString(it)) } }, "copy_lan_url_button")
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
                            QrCodeCard(
                                payload = "$lanUrl?pin=${settings.webHubPin}",
                                caption = "Scan from any browser on LAN"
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
