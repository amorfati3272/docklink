package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import com.example.ui.components.DockMotion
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
import com.example.ui.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import com.example.ui.icons.filled.Apps
import com.example.ui.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import com.example.ui.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.filled.Extension
import com.example.ui.icons.filled.Hub
import com.example.ui.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import com.example.ui.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.VpnLock
import com.example.ui.icons.filled.Watch
import com.example.ui.icons.filled.WbSunny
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
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.rdp.FreeRdpConfig
import com.example.core.remotetools.RemoteToolsConfig
import com.example.core.remotetools.RemoteToolsState
import com.example.core.syncthing.SyncthingConfig
import com.example.core.syncthing.SyncthingState
import com.example.core.tailnet.EmbeddedTailnetConfig
import com.example.core.tailnet.EmbeddedTailnetState
import com.example.core.vnc.VncConfig
import com.example.core.wireguard.EmbeddedWireGuardConfig
import com.example.core.wireguard.EmbeddedWireGuardState
import com.example.data.DockSettings
import com.example.data.local.AppShortcutEntity
import com.example.data.local.SessionLogEntity
import com.example.ui.DockUiState
import com.example.ui.HomeServerUiState
import com.example.ui.components.EmbeddedTailnetCard
import com.example.ui.components.EmbeddedWireGuardCard
import com.example.ui.components.HubMoonlightSettingsCard
import com.example.ui.components.HubRemoteToolsCard
import com.example.ui.components.HubSelfHostedShortcutsCard
import com.example.ui.components.HubSyncthingCard
import com.example.ui.components.HubVncSettingsCard
import com.example.ui.components.HubWindowsRdpSettingsCard
import com.example.ui.components.MachinedCard
import com.example.ui.components.QrCodeCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MonoTextStyle

private enum class HubFilter(val labelRes: Int?, val fallbackLabel: String) {
    ALL(null, "All"),
    HOME_WEB(null, "Home PC & Web"),
    APPS(null, "Apps"),
    ADDONS(R.string.hub_filter_addons, "Add-ons")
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
    moonlightSessionState: MoonlightSessionState = MoonlightSessionState(),
    onInstallFeatureModule: (String) -> Unit = {},
    onSetFeatureModuleEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onLaunchInstalledMoonlightApp: () -> Unit = {},
    onSetMoonlightRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onUpdateMoonlightVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit = {},
    onSetMoonlightSyncedBrightness: (Int) -> Unit = {},
    onProbeMoonlightHost: (String) -> Unit = {},
    onWakeMoonlightHost: (String) -> Unit = {},
    onSetTailnetRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onUpdateEmbeddedTailnetConfig: (EmbeddedTailnetConfig, Boolean) -> Unit = { _, _ -> },
    onToggleEmbeddedTailnet: () -> Unit = {},
    onOpenBuiltInBrowser: (url: String, title: String) -> Unit = { _, _ -> },
    onOpenMoonlightInStream: () -> Unit = {},
    onLaunchInstalledTailscaleApp: () -> Unit = {},
    onSetAllFeatureModulesEnabled: (Boolean) -> Unit = {},
    embeddedWireGuardState: EmbeddedWireGuardState = EmbeddedWireGuardState(),
    syncthingState: SyncthingState = SyncthingState(),
    remoteToolsState: RemoteToolsState = RemoteToolsState(),
    onSetVncRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onUpdateVncConfig: ((VncConfig) -> VncConfig) -> Unit = {},
    onOpenVncApp: () -> Unit = {},
    onSetFreeRdpRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onUpdateFreeRdpConfig: ((FreeRdpConfig) -> FreeRdpConfig) -> Unit = {},
    onOpenRdpApp: (String) -> Unit = {},
    onSetWireGuardRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onUpdateEmbeddedWireGuardConfig: (EmbeddedWireGuardConfig, Boolean) -> Unit = { _, _ -> },
    onToggleEmbeddedWireGuard: () -> Unit = {},
    onLaunchInstalledWireGuardApp: () -> Unit = {},
    onSetSyncthingRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onUpdateSyncthingConfig: ((SyncthingConfig) -> SyncthingConfig) -> Unit = {},
    onRefreshSyncthing: () -> Unit = {},
    onRescanSyncthing: () -> Unit = {},
    onLaunchSyncthingApp: () -> Unit = {},
    onUpdateSelfHostedAltIps: ((com.example.core.integrations.SelfHostedAltIpsConfig) -> com.example.core.integrations.SelfHostedAltIpsConfig) -> Unit = {},
    onUpdateRemoteToolsConfig: ((RemoteToolsConfig) -> RemoteToolsConfig) -> Unit = {},
    onRunRemoteToolAction: () -> Unit = {},
    onLaunchExternalSshApp: () -> Unit = {},
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current

    var activeFilter by rememberSaveable { mutableStateOf(HubFilter.ALL) }
    var showMoonlightPicker by remember { mutableStateOf(false) }
    var showSunshineDialog by remember { mutableStateOf(false) }
    var showAddShortcutDialog by remember { mutableStateOf(false) }
    var editingShortcut by remember { mutableStateOf<AppShortcutEntity?>(null) }
    var showHomeServerDialog by remember { mutableStateOf(false) }
    var showQrCard by rememberSaveable { mutableStateOf(false) }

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
    val defaultBrowserUrl = settings.homeServerUrl.trim()
        .ifBlank { lanUrl ?: "" }
        .ifBlank { "https://login.tailscale.com/admin/machines" }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Unified Hub Header & Quick Filter Bar
        item(key = "hub_header") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "HUB COMMAND",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Hub",
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TelemetryPill(
                            label = if (isRunning) "HUB :$activePort" else "HUB OFF",
                            dotColor = if (isRunning) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                        )
                        IconButton(
                            onClick = { onOpenBuiltInBrowser(defaultBrowserUrl, "Built-in Browser") },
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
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
            (activeFilter == HubFilter.ALL || activeFilter == HubFilter.HOME_WEB)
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

                                    Spacer(Modifier.height(8.dp))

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
                                    Spacer(Modifier.height(8.dp))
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
                                    Spacer(Modifier.height(8.dp))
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
                    // Self-Hosted Presets with Default Ports & LAN/Tailnet/WireGuard Alt IPs
                    HubSelfHostedShortcutsCard(
                        altIps = settings.selfHostedAltIps,
                        fallbackLanIp = settings.sunshineHost,
                        fallbackTailnetIp = settings.moonlightVPlusConfig.tailnetHost,
                        fallbackWireGuardIp = settings.wireguardConfig.peerIp,
                        onUpdateAltIps = onUpdateSelfHostedAltIps,
                        onOpenUrl = { url, title -> onOpenBuiltInBrowser(url, title) },
                        onPinShortcut = { name, url -> onAddCustomShortcut(name, url, "") },
                        onNotify = onNotify
                    )
                }
            }
        }

        // 3b. Dedicated Add-ons Page (All 7 disable-able embedded engines & remote tools)
        if (activeFilter == HubFilter.ADDONS) {
            item(key = "hub_addons_page") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val readyCount = featureModulesState.readyCount()
                    val totalCount = featureModulesState.totalCount()
                    val fallbackLan = settings.sunshineHost
                    val fallbackTn = settings.moonlightVPlusConfig.tailnetHost
                    val fallbackWg = settings.wireguardConfig.peerIp.ifBlank { settings.selfHostedAltIps.wireguardIp }

                    SectionHeader(
                        title = stringResource(R.string.hub_addons_section_title),
                        icon = Icons.Filled.Extension,
                        trailing = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalButton(
                                    onClick = { onSetAllFeatureModulesEnabled(readyCount < totalCount) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("hub_addons_toggle_all_btn")
                                ) {
                                    Text(
                                        if (readyCount > 0) "Disable All" else "Enable All",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                TelemetryPill(
                                    label = "$readyCount/$totalCount READY",
                                    dotColor = if (readyCount > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                )
                            }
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
                                    else -> "DISABLED"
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

                        // Routing preference row: Auto / Embedded / External (synced with Stream tab)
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
                                                    if (isMoonlightInstalled) "Auto (App)" else "Auto"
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
                                    onClick = { onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_MOONLIGHT, false) },
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("hub_addon_remove_moonlight")
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Remove", maxLines = 1)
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

                // Add-on 2: Embedded Tailnet Module + Inline Tailnet Settings
                EmbeddedTailnetCard(
                    tailscaleAppInstalled = uiState.installedStatus.tailscaleInstalled,
                    systemTailscaleIp = uiState.networkSnapshot.tailscaleIp,
                    routingPreference = settings.tailnetRoutingPreference,
                    moduleState = featureModulesState.tailnet,
                    tailnetConfig = settings.embeddedTailnetConfig,
                    tailnetState = embeddedTailnetState,
                    onSetRoutingPreference = onSetTailnetRoutingPreference,
                    onInstallModule = { onInstallFeatureModule(DynamicModuleIds.FEATURE_TAILNET) },
                    onSetModuleEnabled = { enabled -> onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_TAILNET, enabled) },
                    onToggleEmbeddedConnect = onToggleEmbeddedTailnet,
                    onOpenTailscaleApp = onLaunchInstalledTailscaleApp,
                    onUpdateConfig = onUpdateEmbeddedTailnetConfig,
                    onOpenBuiltInBrowser = { onOpenBuiltInBrowser(defaultBrowserUrl, "Built-in Browser") }
                )

                // Non-chip Moonlight settings: ABR range sliders, controller spoof, continuous deadzone & DDC/CI brightness sliders, fork toggles & hosts/WoL
                HubMoonlightSettingsCard(
                    sunshineHost = settings.sunshineHost,
                    vPlusConfig = settings.moonlightVPlusConfig,
                    sessionState = moonlightSessionState,
                    onUpdateSunshineHost = { h -> onUpdateSunshineEndpoint(h, settings.sunshinePort) },
                    onUpdateVPlusConfig = onUpdateMoonlightVPlusConfig,
                    onSetSyncedBrightness = onSetMoonlightSyncedBrightness,
                    onProbeHost = onProbeMoonlightHost,
                    onWakeHost = onWakeMoonlightHost
                )

                // Add-on 3: Embedded VNC (RFB + External VNC Apps)
                HubVncSettingsCard(
                    moduleState = featureModulesState.vnc,
                    routingPreference = settings.vncRoutingPreference,
                    vncConfig = settings.vncConfig,
                    onSetRoutingPreference = onSetVncRoutingPreference,
                    onSetModuleEnabled = { enabled -> onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_VNC, enabled) },
                    onUpdateConfig = onUpdateVncConfig,
                    onOpenVncApp = onOpenVncApp
                )

                // Add-on 4: Windows RD (Embedded FreeRDP + External RDP Apps)
                HubWindowsRdpSettingsCard(
                    moduleState = featureModulesState.freerdp,
                    routingPreference = settings.freeRdpRoutingPreference,
                    rdpConfig = settings.freeRdpConfig,
                    onSetRoutingPreference = onSetFreeRdpRoutingPreference,
                    onSetModuleEnabled = { enabled -> onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_FREERDP, enabled) },
                    onUpdateConfig = onUpdateFreeRdpConfig,
                    onOpenRdpApp = {
                        onOpenRdpApp(settings.freeRdpConfig.resolveEndpoint(fallbackLan, fallbackTn, fallbackWg))
                    }
                )

                // Add-on 5: WireGuard (Embedded Userspace Bridge + External WireGuard App)
                EmbeddedWireGuardCard(
                    wireguardAppInstalled = uiState.installedStatus.wireguardInstalled,
                    routingPreference = settings.wireguardRoutingPreference,
                    moduleState = featureModulesState.wireguard,
                    config = settings.wireguardConfig,
                    state = embeddedWireGuardState,
                    onSetRoutingPreference = onSetWireGuardRoutingPreference,
                    onSetModuleEnabled = { enabled -> onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_WIREGUARD, enabled) },
                    onToggleConnect = onToggleEmbeddedWireGuard,
                    onOpenWireGuardApp = onLaunchInstalledWireGuardApp,
                    onUpdateConfig = onUpdateEmbeddedWireGuardConfig,
                    onNotify = onNotify
                )

                // Add-on 6: Syncthing (Live REST API + Web UI + External App)
                HubSyncthingCard(
                    syncthingInstalled = uiState.installedStatus.syncthingInstalled,
                    routingPreference = settings.syncthingRoutingPreference,
                    moduleState = featureModulesState.syncthing,
                    config = settings.syncthingConfig,
                    state = syncthingState,
                    fallbackLanIp = fallbackLan,
                    fallbackTailnetIp = fallbackTn,
                    fallbackWireGuardIp = fallbackWg,
                    onSetRoutingPreference = onSetSyncthingRoutingPreference,
                    onSetModuleEnabled = { enabled -> onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_SYNCTHING, enabled) },
                    onUpdateConfig = onUpdateSyncthingConfig,
                    onRefresh = onRefreshSyncthing,
                    onRescanAll = onRescanSyncthing,
                    onOpenWebUi = { url -> onOpenBuiltInBrowser(url, "Syncthing Web UI") },
                    onOpenSyncthingApp = onLaunchSyncthingApp
                )

                // Add-on 7: SSH / SFTP / FTP / WebDAV
                HubRemoteToolsCard(
                    moduleState = featureModulesState.remoteTools,
                    config = settings.remoteToolsConfig,
                    state = remoteToolsState,
                    fallbackLanIp = fallbackLan,
                    fallbackTailnetIp = fallbackTn,
                    fallbackWireGuardIp = fallbackWg,
                    onSetModuleEnabled = { enabled -> onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_REMOTE_TOOLS, enabled) },
                    onUpdateConfig = onUpdateRemoteToolsConfig,
                    onRunAction = onRunRemoteToolAction,
                    onOpenExternalSshApp = onLaunchExternalSshApp,
                    onNotify = onNotify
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
                                onClick = { onOpenBuiltInBrowser(defaultBrowserUrl, "Built-in Browser") },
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

        // 4. Unified Web Hub + Home PC Command Center
        if (activeFilter == HubFilter.ALL || activeFilter == HubFilter.HOME_WEB) {
            item(key = "hub_unified_web_command") {
                val homeSnap = homeServerState.homeSnapshot
                val pcOnline = homeSnap != null && homeServerState.homeError == null
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Home PC & Web Hub",
                        icon = Icons.Filled.Hub,
                        trailing = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TelemetryPill(
                                    label = when {
                                        pcOnline -> "PC LIVE"
                                        settings.homeServerUrl.isNotBlank() -> "PC SET"
                                        else -> "PC OFF"
                                    },
                                    dotColor = when {
                                        pcOnline -> MaterialTheme.colorScheme.secondary
                                        settings.homeServerUrl.isNotBlank() -> MaterialTheme.colorScheme.tertiary
                                        else -> MaterialTheme.colorScheme.outline
                                    }
                                )
                                TelemetryPill(
                                    label = if (isRunning) "$clientCount WEB" else "OFF",
                                    dotColor = if (isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    )

                    MachinedCard(
                        borderColor = when {
                            isRunning && pcOnline -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                            isRunning -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isRunning) "Unified Web Hub Live · :$activePort" else "Unified Web Hub Bridge",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (settings.homeServerUrl.isNotBlank()) {
                                        "Browser mouse, stream modes, clipboard & live Home PC telemetry/services over LAN or Tailscale."
                                    } else {
                                        "Browser mouse, stream modes, clipboard & Wake-on-LAN synced with Home PC over LAN or Tailscale."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!lastError.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(lastError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }

                        Spacer(Modifier.height(10.dp))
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
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            if (isRunning) {
                                FilledTonalButton(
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
                                    Text("Open Web", maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = onOpenWearPreview,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("hub_open_wear_preview_button")
                            ) {
                                Icon(Icons.Filled.Watch, contentDescription = "Preview Watch UI", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Watch", maxLines = 1)
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        HubEndpointRow(
                            badge = "LAN HUB",
                            badgeColor = MaterialTheme.colorScheme.primary,
                            url = lanUrl ?: "Connect Wi-Fi to expose LAN Hub",
                            canCopy = lanUrl != null,
                            onCopy = { lanUrl?.let { clipboard.setText(AnnotatedString(it)) } },
                            testTag = "copy_lan_url_button"
                        )
                        if (tailscaleUrl != null) {
                            Spacer(Modifier.height(6.dp))
                            HubEndpointRow(
                                badge = "TAILSCALE HUB",
                                badgeColor = MaterialTheme.colorScheme.secondary,
                                url = tailscaleUrl,
                                canCopy = true,
                                onCopy = { clipboard.setText(AnnotatedString(tailscaleUrl)) },
                                testTag = "copy_tailscale_url_button"
                            )
                        }
                        if (settings.homeServerUrl.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            HubEndpointRow(
                                badge = if (pcOnline) "HOME PC SYNCED (${homeSnap?.deviceName ?: resolvedHomeHost})" else "HOME PC LINK",
                                badgeColor = if (pcOnline) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                                url = settings.homeServerUrl,
                                canCopy = true,
                                onCopy = { clipboard.setText(AnnotatedString(settings.homeServerUrl)) },
                                testTag = "copy_hub_home_url_button"
                            )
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
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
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

                        AnimatedVisibility(
                            visible = showQrCard && lanUrl != null && settings.webHubPin.isNotBlank(),
                            enter = DockMotion.panelEnter,
                            exit = DockMotion.panelExit
                        ) {
                            Column {
                                Spacer(Modifier.height(8.dp))
                                if (lanUrl != null) {
                                    QrCodeCard(
                                        payload = "$lanUrl?pin=${settings.webHubPin}",
                                        caption = "Scan from any browser on LAN"
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                Text("Copy Auto-PIN Link", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (settings.homePcMacAddress.isNotBlank()) {
                                FilledTonalButton(
                                    onClick = onWakeHomePc,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("webhub_quick_wake_pc_button")
                                ) {
                                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Wake PC", maxLines = 1)
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Shared API: /api/home/* (Telemetry, Wake, Ping) · /api/clipboard · /api/shell",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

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
