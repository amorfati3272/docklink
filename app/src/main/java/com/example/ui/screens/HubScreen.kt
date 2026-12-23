package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import com.example.ui.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.adb.ShizukuStatus
import com.example.core.integrations.HomeServerClient
import com.example.core.integrations.SelfHostedAltIpsConfig
import com.example.core.model.AdbConnectionState
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.DynamicModuleIds
import com.example.core.modules.FeatureModulesState
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.rdp.FreeRdpConfig
import com.example.core.remotedesktop.ExtraRemoteConfig
import com.example.core.remotedesktop.ExtraRemoteProtocol
import com.example.core.remotedesktop.ExtraRemoteState
import com.example.core.automation.AutomationRoutine
import com.example.core.automation.AutomationRunState
import com.example.core.automation.AutomationStep
import com.example.core.remotetools.RemoteFileEntry
import com.example.core.remotetools.RemoteToolProtocol
import com.example.core.remotetools.RemoteToolsConfig
import com.example.core.remotetools.RemoteToolsState
import com.example.core.steam.SteamLinkSessionState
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
import com.example.ui.components.ChipGroupSeparator
import com.example.ui.components.DockMotion
import com.example.ui.components.EmbeddedTailnetCard
import com.example.ui.components.EmbeddedWireGuardCard
import com.example.ui.components.HubAutomationRoutinesCard
import com.example.ui.components.HubClipboardShareCard
import com.example.ui.components.HubFileTransferCard
import com.example.ui.components.HubRemoteToolsCard
import com.example.ui.components.HubSelfHostedShortcutsCard
import com.example.ui.components.HubSettingsToggleButton
import com.example.ui.components.HubSyncthingCard
import com.example.ui.components.HubWakeOnLanCard
import com.example.ui.components.MachinedCard
import com.example.ui.components.OpenSourceLicensesDialog
import com.example.ui.components.QrCodeCard
import com.example.ui.components.REMOTE_DESKTOP_SOLUTIONS
import com.example.ui.components.RemoteDesktopSolutionsSection
import com.example.ui.components.isRemoteDesktopModeEnabled
import com.example.ui.components.shortRemoteSolutionLabel
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingToggleChip
import com.example.ui.components.MoonlightHostServerCard
import com.example.ui.components.ShizukuStatusCard
import com.example.ui.components.TelemetryPill
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Apps
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.Dns
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.FolderOpen
import com.example.ui.icons.filled.Gavel
import com.example.ui.icons.filled.Hub
import com.example.ui.icons.filled.Lan
import com.example.ui.icons.filled.Language
import com.example.ui.icons.filled.Monitor
import com.example.ui.icons.filled.NetworkPing
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.QrCode2
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Terminal
import com.example.ui.icons.filled.Watch
import com.example.ui.icons.filled.WbSunny
import com.example.ui.components.hub.HubDomainFilter
import com.example.ui.components.hub.HubTransportHeader
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MonoTextStyle

/**
 * Unified Hub screen organized into 6 functional domains in priority order:
 * 1. Remote Desktop (Moonlight, Embedded Host, Sunshine, Windows RD, VNC, Steam, etc.)
 * 2. Networking (Tailscale, WireGuard, Wake-on-LAN)
 * 3. Web Hub & Share (Unified Web Hub Bridge + inline server settings, Clipboard)
 * 4. Files & Transfer (Syncthing, SFTP/FTP/WebDAV, File & APK Transfer)
 * 5. Services (Favorites, Self-Hosted Presets, Home Server Dashboard, Custom Shortcuts)
 * 6. Admin & Routines (SSH Remote Shell, Shizuku / Local ADB Bridge, Automation Routines)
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
    onOpenRdpInStream: () -> Unit = {},
    onOpenVncInStream: () -> Unit = {},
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
    onUpdateSelfHostedAltIps: ((SelfHostedAltIpsConfig) -> SelfHostedAltIpsConfig) -> Unit = {},
    onUpdateRemoteToolsConfig: ((RemoteToolsConfig) -> RemoteToolsConfig) -> Unit = {},
    onRunRemoteToolAction: (RemoteToolProtocol?) -> Unit = {},
    onExecuteRemoteSshCommand: (String) -> Unit = {},
    onNavigateRemoteToolsPath: (String) -> Unit = {},
    onUploadRemoteToolsFile: (fileName: String, bytes: ByteArray) -> Unit = { _, _ -> },
    onUploadRemoteToolsUri: (android.net.Uri) -> Unit = {},
    onDownloadRemoteToolsFile: (entry: RemoteFileEntry, onDownloaded: (String, ByteArray) -> Unit) -> Unit = { _, _ -> },
    onDownloadRemoteToolsToUri: (entry: RemoteFileEntry, uri: android.net.Uri) -> Unit = { _, _ -> },
    onTrustPendingSshHostKey: () -> Unit = {},
    onCreateRemoteToolsFolder: (String) -> Unit = {},
    onDeleteRemoteToolsEntry: (RemoteFileEntry) -> Unit = {},
    onLaunchExternalSshApp: () -> Unit = {},
    automationRunState: AutomationRunState = AutomationRunState(),
    onRunAutomationRoutine: (AutomationRoutine) -> Unit = {},
    onCancelAutomationRoutine: () -> Unit = {},
    onAddAutomationRoutine: (name: String, description: String, steps: List<AutomationStep>) -> Unit = { _, _, _ -> },
    onDeleteAutomationRoutine: (String) -> Unit = {},
    extraRemoteState: ExtraRemoteState = ExtraRemoteState(),
    onUpdateExtraRemoteConfig: ((ExtraRemoteConfig) -> ExtraRemoteConfig) -> Unit = {},
    onProbeOrConnectExtraRemote: (ExtraRemoteProtocol) -> Unit = {},
    onDisconnectDeskflowKvm: () -> Unit = {},
    onOpenExtraRemoteWebClient: (ExtraRemoteProtocol) -> Unit = {},
    onOpenExtraRemoteExternalApp: (ExtraRemoteProtocol) -> Unit = {},
    onOpenExtraRemoteInStream: (ExtraRemoteProtocol) -> Unit = {},
    onToggleExtraProtocolDisabled: (ExtraRemoteProtocol) -> Unit = {},
    onToggleRemoteAppDisabled: (com.example.core.model.RemoteMode) -> Unit = {},
    onRemoveExtraRemoteProtocol: (ExtraRemoteProtocol) -> Unit = {},
    onRestoreHiddenExtraRemoteProtocols: () -> Unit = {},
    hiddenStreamModesCount: Int = 0,
    onRestoreHiddenStreamModes: () -> Unit = {},
    onEmbedSteamBigPicture: () -> Unit = onOpenMoonlightInStream,
    steamLinkState: SteamLinkSessionState = SteamLinkSessionState(),
    onDiscoverSteamHosts: () -> Unit = {},
    onPairSteamHost: (String) -> Unit = {},
    onConnectSteamClient: (String, String) -> Unit = { _, _ -> },
    onDisconnectSteamClient: () -> Unit = {},
    onLaunchMoonlightSteam: (String) -> Unit = {},
    onSaveSteamGame: (String, String) -> Unit = { _, _ -> },
    onDeleteSteamGame: (String) -> Unit = {},
    onOpenChromeRemoteAppOrBrowser: () -> Unit = {
        onOpenBuiltInBrowser("https://remotedesktop.google.com/access", "Chrome Remote Desktop")
    },
    onOpenChromeRemoteInBrowser: () -> Unit = {
        onOpenBuiltInBrowser("https://remotedesktop.google.com/access", "Chrome Remote Desktop")
    },
    onOpenChromeRemoteStore: () -> Unit = {
        onOpenExternalUrl("https://play.google.com/store/apps/details?id=com.google.chromeremotedesktop", "Chrome Remote Desktop")
    },
    adbState: AdbConnectionState = AdbConnectionState.DISCONNECTED,
    connectedEndpoint: String? = null,
    shizukuStatus: ShizukuStatus = ShizukuStatus(),
    shizukuApkInstallStatus: String? = null,
    isInstallingShizukuApk: Boolean = false,
    isStreamConnected: Boolean = false,
    onRunAdbShellCommand: (String) -> Unit = {},
    onOpenTermux: () -> Unit = {},
    onPickApkForAdb: () -> Unit = {},
    onPickApkForShizuku: () -> Unit = {},
    onRequestShizukuPermission: () -> Unit = {},
    onRefreshShizukuStatus: () -> Unit = {},
    onPairEmbeddedLocalAdb: (Int, String) -> Unit = { _, _ -> },
    onConnectEmbeddedLocalAdb: (Int) -> Unit = {},
    onDisconnectEmbeddedLocalAdb: () -> Unit = {},
    moonlightHostState: com.example.core.moonlight.MoonlightHostState = com.example.core.moonlight.MoonlightHostState(),
    onStartMoonlightHost: () -> Unit = {},
    onStopMoonlightHost: () -> Unit = {},
    onRotateMoonlightHostPin: () -> Unit = {},
    onSubmitMoonlightHostPin: (String, String) -> Unit = { _, _ -> },
    onCancelMoonlightHostPairing: () -> Unit = {},
    onUnpairMoonlightHostClient: (String) -> Unit = {},
    onUnpairAllMoonlightHostClients: () -> Unit = {},
    onUpdateMoonlightHostConfig: ((com.example.core.moonlight.MoonlightHostConfig) -> com.example.core.moonlight.MoonlightHostConfig) -> Unit = {},
    onSendClipboardToTarget: (String) -> Unit = {},
    onUpdateWebHubPort: (Int) -> Unit = {},
    onSetAllowRemoteAdbShell: (Boolean) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenStartupGuide: () -> Unit = {},
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current

    var activeFilter by rememberSaveable { mutableStateOf(HubDomainFilter.ALL) }
    var headerDrawerExpanded by rememberSaveable { mutableStateOf(false) }
    var networkingExpanded by rememberSaveable { mutableStateOf(false) }
    var remoteDesktopExpanded by rememberSaveable { mutableStateOf(false) }
    var filesExpanded by rememberSaveable { mutableStateOf(false) }
    var servicesExpanded by rememberSaveable { mutableStateOf(false) }
    var adminExpanded by rememberSaveable { mutableStateOf(false) }
    var sharingExpanded by rememberSaveable { mutableStateOf(false) }
    var showWebHubDetails by rememberSaveable { mutableStateOf(false) }
    var webHubPortDraft by remember(settings.webHubPort) { mutableStateOf(settings.webHubPort.toString()) }
    var moonlightSettingsExpanded by rememberSaveable { mutableStateOf(false) }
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
    val moonlightShortcut = remember(builtIn) { builtIn.firstOrNull { it.category == "MOONLIGHT" } }
    val sunshineShortcut = remember(builtIn) { builtIn.firstOrNull { it.category == "SUNSHINE" } }
    val custom = remember(shortcuts) { shortcuts.filterNot { it.isBuiltIn } }

    val lanUrl = uiState.networkSnapshot.lanIp?.let { "http://$it:$activePort" }
    val tailscaleUrl = uiState.networkSnapshot.tailscaleIp?.let { "http://$it:$activePort" }
    val defaultBrowserUrl = settings.homeServerUrl.trim()
        .ifBlank { lanUrl ?: "" }
        .ifBlank { "https://login.tailscale.com/admin/machines" }

    val fallbackLan = settings.sunshineHost
    val fallbackTn = settings.moonlightVPlusConfig.tailnetHost
    val fallbackWg = settings.wireguardConfig.peerIp.ifBlank { settings.selfHostedAltIps.wireguardIp }

    val readyCount = featureModulesState.readyCount()
    val totalCount = featureModulesState.totalCount()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // 1. PINNED TOP BAR (Control / Link / Stream-matched chrome with domain cycle tile)
            HubTransportHeader(
                activeFilter = activeFilter,
                drawerExpanded = headerDrawerExpanded,
                onDrawerExpandedChange = { headerDrawerExpanded = it },
                readyCount = readyCount,
                totalCount = totalCount,
                isWebHubRunning = isRunning,
                activePort = activePort,
                hiddenStreamModesCount = hiddenStreamModesCount,
                onSelectFilter = { activeFilter = it },
                onCycleFilter = {
                    val entries = HubDomainFilter.entries
                    activeFilter = entries[(entries.indexOf(activeFilter) + 1) % entries.size]
                },
                onOpenBuiltInBrowser = { onOpenBuiltInBrowser(defaultBrowserUrl, "Built-in Browser") },
                onRefreshHub = {
                    onRefreshEnvironment()
                    if (settings.homeServerUrl.isNotBlank()) onRefreshHomeServer()
                },
                onToggleAllEngines = { onSetAllFeatureModulesEnabled(readyCount < totalCount) },
                onToggleWebHub = onToggleHub,
                onRestoreHiddenStreamModes = onRestoreHiddenStreamModes,
                onOpenSettings = onOpenSettings
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 2. SCROLLABLE STAGE
            AnimatedContent(
                targetState = activeFilter,
                transitionSpec = { DockMotion.contentSwitch },
                label = "hubDomainContent",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { currentFilter ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
        // 1. REMOTE DESKTOP: Shared solution strip + enabled-only config cards, Embedded Host & Sunshine
        if (currentFilter == HubDomainFilter.ALL || currentFilter == HubDomainFilter.REMOTE_DESKTOP) {
            item(key = "hub_section_remote_desktop") {
                val enabledRdModes = REMOTE_DESKTOP_SOLUTIONS.filter {
                    isRemoteDesktopModeEnabled(it, featureModulesState, settings.extraRemoteConfig)
                }
                val rdSummary = if (enabledRdModes.isEmpty()) "All solutions off"
                else enabledRdModes.joinToString(" · ") { shortRemoteSolutionLabel(it) }
                HubCollapsibleSection(
                    title = "Remote Desktop",
                    summary = rdSummary,
                    icon = Icons.Filled.Monitor,
                    expanded = remoteDesktopExpanded,
                    alwaysExpanded = currentFilter == HubDomainFilter.REMOTE_DESKTOP,
                    onToggle = { remoteDesktopExpanded = !remoteDesktopExpanded },
                    testTag = "hub_section_toggle_remote_desktop"
                ) {
                    val moonlightMod = featureModulesState.moonlight
                    val useEmbeddedMoonlight = settings.moonlightRoutingPreference != ClientRoutingPreference.EXTERNAL_APP

                    RemoteDesktopSolutionsSection(
                        featureModulesState = featureModulesState,
                        sunshineHost = settings.sunshineHost,
                        sunshinePort = settings.sunshinePort,
                        moonlightVPlusConfig = settings.moonlightVPlusConfig,
                        moonlightSessionState = moonlightSessionState,
                        freeRdpRoutingPreference = settings.freeRdpRoutingPreference,
                        freeRdpConfig = settings.freeRdpConfig,
                        vncRoutingPreference = settings.vncRoutingPreference,
                        vncConfig = settings.vncConfig,
                        extraRemoteConfig = settings.extraRemoteConfig,
                        extraRemoteState = extraRemoteState,
                        rustdeskInstalled = uiState.installedStatus.rustdeskInstalled,
                        nomachineInstalled = uiState.installedStatus.nomachineInstalled,
                        steamLinkInstalled = uiState.installedStatus.steamLinkInstalled,
                        fallbackLanIp = fallbackLan,
                        fallbackTailnetIp = fallbackTn,
                        fallbackWireGuardIp = fallbackWg,
                        onToggleSolution = onToggleRemoteAppDisabled,
                        onSetFeatureModuleEnabled = onSetFeatureModuleEnabled,
                        onUpdateSunshineHost = { h -> onUpdateSunshineEndpoint(h, settings.sunshinePort) },
                        onUpdateMoonlightVPlusConfig = onUpdateMoonlightVPlusConfig,
                        onSetMoonlightSyncedBrightness = onSetMoonlightSyncedBrightness,
                        onProbeMoonlightHost = onProbeMoonlightHost,
                        onWakeMoonlightHost = onWakeMoonlightHost,
                        onSetFreeRdpRoutingPreference = onSetFreeRdpRoutingPreference,
                        onUpdateFreeRdpConfig = onUpdateFreeRdpConfig,
                        onOpenRdpApp = onOpenRdpApp,
                        onOpenRdpInStream = onOpenRdpInStream,
                        onSetVncRoutingPreference = onSetVncRoutingPreference,
                        onUpdateVncConfig = onUpdateVncConfig,
                        onOpenVncApp = onOpenVncApp,
                        onOpenVncInStream = onOpenVncInStream,
                        onUpdateExtraRemoteConfig = onUpdateExtraRemoteConfig,
                        onProbeOrConnectExtraRemote = onProbeOrConnectExtraRemote,
                        onDisconnectDeskflowKvm = onDisconnectDeskflowKvm,
                        onOpenExtraRemoteWebClient = onOpenExtraRemoteWebClient,
                        onOpenExtraRemoteExternalApp = onOpenExtraRemoteExternalApp,
                        onOpenExtraRemoteInStream = onOpenExtraRemoteInStream,
                        onEmbedSteamBigPicture = onEmbedSteamBigPicture,
                        steamLinkState = steamLinkState,
                        onDiscoverSteamHosts = onDiscoverSteamHosts,
                        onPairSteamHost = onPairSteamHost,
                        onConnectSteamClient = onConnectSteamClient,
                        onDisconnectSteamClient = onDisconnectSteamClient,
                        onLaunchMoonlightSteam = onLaunchMoonlightSteam,
                        onSaveSteamGame = onSaveSteamGame,
                        onDeleteSteamGame = onDeleteSteamGame,
                        onOpenChromeRemoteAppOrBrowser = onOpenChromeRemoteAppOrBrowser,
                        onOpenChromeRemoteInBrowser = onOpenChromeRemoteInBrowser,
                        onOpenChromeRemoteStore = onOpenChromeRemoteStore,
                        onNotify = onNotify,
                        moonlightHeaderSlot = { inlineSettings ->
                            MachinedCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)) {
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
                                                Icons.Filled.SportsEsports,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Column {
                                                Text(moonlightDisplayName, style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    text = when {
                                                        moonlightMod.isReady && useEmbeddedMoonlight -> moonlightMod.statusDetail
                                                        isMoonlightInstalled -> activeMoonlightPkg
                                                        else -> stringResource(R.string.hub_addon_moonlight_subtitle)
                                                    },
                                                    style = MonoTextStyle,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (moonlightMod.isReady) {
                                            OutlinedButton(
                                                onClick = { onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_MOONLIGHT, false) },
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("hub_addon_remove_moonlight")
                                            ) {
                                                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Remove")
                                            }
                                        } else {
                                            Button(
                                                onClick = { onInstallFeatureModule(DynamicModuleIds.FEATURE_MOONLIGHT) },
                                                enabled = !moonlightMod.isInstalling,
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("hub_addon_install_moonlight")
                                            ) {
                                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Enable")
                                            }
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
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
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
                                            Spacer(Modifier.width(6.dp))
                                            Text("Pick App", maxLines = 1, softWrap = false)
                                        }
                                        HubSettingsToggleButton(
                                            expanded = moonlightSettingsExpanded,
                                            onClick = { moonlightSettingsExpanded = !moonlightSettingsExpanded },
                                            testTag = "hub_moonlight_settings_expand_btn"
                                        )
                                    }
                                    AnimatedVisibility(
                                        visible = moonlightSettingsExpanded,
                                        enter = DockMotion.panelEnter,
                                        exit = DockMotion.panelExit
                                    ) {
                                        inlineSettings()
                                    }
                                }
                            }

                            // Embedded Sunshine-compatible Moonlight Host (Android Screen -> Moonlight clients)
                            MoonlightHostServerCard(
                                state = moonlightHostState,
                                onStartHost = onStartMoonlightHost,
                                onStopHost = onStopMoonlightHost,
                                onRotatePin = onRotateMoonlightHostPin,
                                onSubmitPin = onSubmitMoonlightHostPin,
                                onCancelPairing = onCancelMoonlightHostPairing,
                                onUnpairClient = onUnpairMoonlightHostClient,
                                onUnpairAllClients = onUnpairAllMoonlightHostClients,
                                onUpdateConfig = onUpdateMoonlightHostConfig
                            )

                            // Sunshine Host Web UI & Ping Card
                            if (sunshineShortcut != null) {
                                val rtt = uiState.probeLatenciesMs[sunshineShortcut.id]
                                val probed = uiState.probeLatenciesMs.containsKey(sunshineShortcut.id)
                                val probing = sunshineShortcut.id in uiState.probingShortcutIds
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
                                                Text(sunshineShortcut.title, style = MaterialTheme.typography.titleMedium)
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
                                            onClick = { onLaunchShortcut(sunshineShortcut) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.tertiary,
                                                contentColor = MaterialTheme.colorScheme.onTertiary
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("launch_shortcut_${sunshineShortcut.slug}")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Open Web UI", fontWeight = FontWeight.Bold)
                                        }
                                        FilledTonalButton(
                                            onClick = { onProbeHost(sunshineShortcut) },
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
                        }
                    )
                }
            }
        }

        // 2. NETWORKING: Tailscale, WireGuard, Wake-on-LAN
        if (currentFilter == HubDomainFilter.ALL || currentFilter == HubDomainFilter.NETWORKING) {
            item(key = "hub_section_networking") {
                HubCollapsibleSection(
                    title = "Networking",
                    summary = "Tailscale · WireGuard · Wake-on-LAN",
                    icon = Icons.Filled.Lan,
                    expanded = networkingExpanded,
                    alwaysExpanded = currentFilter == HubDomainFilter.NETWORKING,
                    onToggle = { networkingExpanded = !networkingExpanded },
                    testTag = "hub_section_toggle_networking"
                ) {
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

                    HubWakeOnLanCard(
                        homePcMac = settings.homePcMacAddress,
                        homePcBroadcastIp = settings.homePcBroadcastIp,
                        homePcWolPort = settings.homePcWolPort,
                        moonlightHostMac = settings.moonlightVPlusConfig.hostMacAddress,
                        savedHosts = settings.moonlightVPlusConfig.savedHosts,
                        onWakeHomePc = onWakeHomePc,
                        onWakeMac = onWakeMoonlightHost,
                        onConfigureHomeServer = { showHomeServerDialog = true }
                    )
                }
            }
        }

        // 3. WEB HUB & SHARE: Unified Web Hub Bridge (+ inline server settings) & Clipboard
        if (currentFilter == HubDomainFilter.ALL || currentFilter == HubDomainFilter.SHARING) {
            item(key = "hub_section_sharing") {
                val homeSnap = homeServerState.homeSnapshot
                val pcOnline = homeSnap != null && homeServerState.homeError == null
                val bridgeDetailsVisible = isRunning || showWebHubDetails
                HubCollapsibleSection(
                    title = "Web Hub & Share",
                    summary = if (isRunning) "Web Hub live :$activePort · Clipboard" else "Web Hub server · QR · Clipboard",
                    icon = Icons.Filled.Hub,
                    expanded = sharingExpanded,
                    alwaysExpanded = currentFilter == HubDomainFilter.SHARING,
                    onToggle = { sharingExpanded = !sharingExpanded },
                    testTag = "hub_section_toggle_sharing",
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
                ) {
                    MachinedCard(
                        borderColor = when {
                            isRunning && pcOnline -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                            isRunning -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            else -> MaterialTheme.colorScheme.outlineVariant
                        },
                        modifier = Modifier.animateContentSize(animationSpec = DockMotion.sizeSpring)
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
                                    text = if (isRunning) {
                                        "$clientCount connected · LAN & Tailscale browser bridge"
                                    } else {
                                        "Browser mouse, stream modes & Wake-on-LAN bridge"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!isRunning) {
                                IconButton(
                                    onClick = { showWebHubDetails = !showWebHubDetails },
                                    modifier = Modifier.testTag("hub_webhub_details_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (showWebHubDetails) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = if (showWebHubDetails) "Hide Web Hub settings and PIN" else "Show Web Hub settings and PIN",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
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

                        AnimatedVisibility(
                            visible = bridgeDetailsVisible,
                            enter = DockMotion.panelEnter,
                            exit = DockMotion.panelExit
                        ) {
                            Column {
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
                                OutlinedButton(
                                    onClick = {
                                        val url = lanUrl ?: "http://127.0.0.1:$activePort"
                                        clipboard.setText(AnnotatedString("$url?pin=${settings.webHubPin}"))
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("hub_copy_autologin_link_button")
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy Auto-PIN Link", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }

                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(Modifier.height(10.dp))

                                Text(
                                    text = "Web Hub Server Settings",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = webHubPortDraft,
                                        onValueChange = { webHubPortDraft = it.filter(Char::isDigit).take(5) },
                                        label = { Text("Port") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("hub_inline_webhub_port_input")
                                    )
                                    OutlinedButton(
                                        onClick = { onUpdateWebHubPort(webHubPortDraft.toIntOrNull() ?: 8765) },
                                        modifier = Modifier
                                            .heightIn(min = 50.dp)
                                            .testTag("hub_inline_webhub_port_save")
                                    ) {
                                        Text("Save")
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                SettingToggleChip(
                                    label = "Allow Remote ADB Shell",
                                    selected = settings.allowRemoteAdbShell,
                                    onToggle = onSetAllowRemoteAdbShell,
                                    testTag = "hub_inline_allow_remote_adb_shell"
                                )
                            }
                        }
                    }

                    HubClipboardShareCard(
                        isWebHubRunning = isRunning,
                        isStreamConnected = isStreamConnected,
                        onSendTextToTarget = onSendClipboardToTarget,
                        onNotify = onNotify
                    )
                }
            }
        }

        // 4. FILES & TRANSFER: Syncthing, SFTP, FTP, WebDAV & APK/File Transfer
        if (currentFilter == HubDomainFilter.ALL || currentFilter == HubDomainFilter.FILES) {
            item(key = "hub_section_files") {
                HubCollapsibleSection(
                    title = "Files & Transfer",
                    summary = "Syncthing · SFTP/FTP/WebDAV · APK Push",
                    icon = Icons.Filled.FolderOpen,
                    expanded = filesExpanded,
                    alwaysExpanded = currentFilter == HubDomainFilter.FILES,
                    onToggle = { filesExpanded = !filesExpanded },
                    testTag = "hub_section_toggle_files"
                ) {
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

                    HubRemoteToolsCard(
                        moduleState = featureModulesState.remoteTools,
                        config = settings.remoteToolsConfig,
                        state = remoteToolsState,
                        fallbackLanIp = fallbackLan,
                        fallbackTailnetIp = fallbackTn,
                        fallbackWireGuardIp = fallbackWg,
                        onSetModuleEnabled = { enabled -> onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_REMOTE_TOOLS, enabled) },
                        onUpdateConfig = onUpdateRemoteToolsConfig,
                        onRunAction = { onRunRemoteToolAction(null) },
                        onOpenExternalSshApp = onLaunchExternalSshApp,
                        onExecuteSshCommand = onExecuteRemoteSshCommand,
                        onNavigatePath = onNavigateRemoteToolsPath,
                        onUploadFile = onUploadRemoteToolsFile,
                        onUploadFileUri = onUploadRemoteToolsUri,
                        onDownloadFile = onDownloadRemoteToolsFile,
                        onDownloadFileToUri = onDownloadRemoteToolsToUri,
                        onTrustPendingHostKey = onTrustPendingSshHostKey,
                        onCreateFolder = onCreateRemoteToolsFolder,
                        onDeleteEntry = onDeleteRemoteToolsEntry,
                        onNotify = onNotify,
                        title = "SFTP / FTP / WebDAV",
                        allowedProtocols = listOf(
                            RemoteToolProtocol.SFTP,
                            RemoteToolProtocol.FTP,
                            RemoteToolProtocol.WEBDAV
                        ),
                        showExternalAppButton = false,
                        onRunProtocolAction = { proto -> onRunRemoteToolAction(proto) },
                        testTagPrefix = "hub_files_remote_tools"
                    )

                    HubFileTransferCard(
                        adbConnected = adbState == AdbConnectionState.CONNECTED,
                        onPickApkForAdb = onPickApkForAdb,
                        onOpenFilesCategory = { activeFilter = HubDomainFilter.FILES },
                        onNotify = onNotify
                    )
                }
            }
        }

        // 4. SERVICES: Jellyfin, Immich, Home Assistant, Self-Hosted Presets & Custom Shortcuts
        if (currentFilter == HubDomainFilter.ALL || currentFilter == HubDomainFilter.SERVICES) {
            item(key = "hub_section_services") {
                HubCollapsibleSection(
                    title = "Services",
                    summary = if (custom.isNotEmpty()) "${custom.size} custom · Self-hosted · Home server" else "Self-hosted · Home server · Shortcuts",
                    icon = Icons.Filled.Dns,
                    expanded = servicesExpanded,
                    alwaysExpanded = currentFilter == HubDomainFilter.SERVICES,
                    onToggle = { servicesExpanded = !servicesExpanded },
                    testTag = "hub_section_toggle_services",
                    trailing = if (currentFilter == HubDomainFilter.SERVICES || servicesExpanded) {
                        {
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
                    } else null
                ) {

                    if (settings.homeServerFavorites.isNotEmpty()) {
                        HomeServerFavoritesCard(
                            favorites = settings.homeServerFavorites,
                            host = resolvedHomeHost,
                            homeSnapshot = homeServerState.homeSnapshot,
                            onOpenUrl = onOpenExternalUrl,
                            onToggleFavorite = onToggleHomeFavorite
                        )
                    }

                    val hiddenSelfHostedPresets = remember(featureModulesState, settings.extraRemoteConfig.disabledProtocols) {
                        buildSet {
                            if (!isRemoteDesktopModeEnabled(com.example.core.model.RemoteMode.MOONLIGHT, featureModulesState, settings.extraRemoteConfig)) {
                                add("sunshine")
                            }
                            if (!isRemoteDesktopModeEnabled(com.example.core.model.RemoteMode.XPRA, featureModulesState, settings.extraRemoteConfig)) {
                                add("xpra")
                            }
                            if (!isRemoteDesktopModeEnabled(com.example.core.model.RemoteMode.SELKIES, featureModulesState, settings.extraRemoteConfig)) {
                                add("selkies")
                            }
                            if (!isRemoteDesktopModeEnabled(com.example.core.model.RemoteMode.NOMACHINE, featureModulesState, settings.extraRemoteConfig)) {
                                add("nomachine_web")
                            }
                        }
                    }
                    HubSelfHostedShortcutsCard(
                        altIps = settings.selfHostedAltIps,
                        fallbackLanIp = settings.sunshineHost,
                        fallbackTailnetIp = settings.moonlightVPlusConfig.tailnetHost,
                        fallbackWireGuardIp = settings.wireguardConfig.peerIp,
                        onUpdateAltIps = onUpdateSelfHostedAltIps,
                        onOpenUrl = { url, title -> onOpenBuiltInBrowser(url, title) },
                        onPinShortcut = { name, url -> onAddCustomShortcut(name, url, "") },
                        hiddenPresetIds = hiddenSelfHostedPresets,
                        onNotify = onNotify
                    )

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

                    // Personal Custom Shortcuts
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

        // 6. ADMIN & ROUTINES: SSH, Shizuku & Automation Routines
        if (currentFilter == HubDomainFilter.ALL || currentFilter == HubDomainFilter.ADMINISTRATION) {
            item(key = "hub_section_administration") {
                HubCollapsibleSection(
                    title = "Admin & Routines",
                    summary = "SSH · Shizuku · Routines",
                    icon = Icons.Filled.Terminal,
                    expanded = adminExpanded,
                    alwaysExpanded = currentFilter == HubDomainFilter.ADMINISTRATION,
                    onToggle = { adminExpanded = !adminExpanded },
                    testTag = "hub_section_toggle_administration"
                ) {

                    // SSH Remote Shell + Command Execution + External SSH Launcher
                    HubRemoteToolsCard(
                        moduleState = featureModulesState.remoteTools,
                        config = settings.remoteToolsConfig,
                        state = remoteToolsState,
                        fallbackLanIp = fallbackLan,
                        fallbackTailnetIp = fallbackTn,
                        fallbackWireGuardIp = fallbackWg,
                        onSetModuleEnabled = { enabled -> onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_REMOTE_TOOLS, enabled) },
                        onUpdateConfig = onUpdateRemoteToolsConfig,
                        onRunAction = { onRunRemoteToolAction(RemoteToolProtocol.SSH) },
                        onOpenExternalSshApp = onLaunchExternalSshApp,
                        onExecuteSshCommand = onExecuteRemoteSshCommand,
                        onTrustPendingHostKey = onTrustPendingSshHostKey,
                        onNotify = onNotify,
                        title = "SSH Remote Shell",
                        allowedProtocols = listOf(RemoteToolProtocol.SSH),
                        showExternalAppButton = true,
                        onRunProtocolAction = { proto -> onRunRemoteToolAction(proto) },
                        testTagPrefix = "hub_admin_ssh"
                    )

                    // Local Shizuku & Embedded Wireless ADB Privileged Bridge
                    ShizukuStatusCard(
                        status = shizukuStatus,
                        onRequestPermission = onRequestShizukuPermission,
                        onRefresh = onRefreshShizukuStatus,
                        onPairEmbeddedLocalAdb = onPairEmbeddedLocalAdb,
                        onConnectEmbeddedLocalAdb = onConnectEmbeddedLocalAdb,
                        onDisconnectEmbeddedLocalAdb = onDisconnectEmbeddedLocalAdb,
                        installStatus = shizukuApkInstallStatus,
                        isInstallingApk = isInstallingShizukuApk,
                        onPickApkToInstallViaShizuku = onPickApkForShizuku
                    )

                    // Multi-Step Automation Macros & Routines
                    HubAutomationRoutinesCard(
                        routines = settings.automationRoutines,
                        runState = automationRunState,
                        onRunRoutine = onRunAutomationRoutine,
                        onCancelRoutine = onCancelAutomationRoutine,
                        onAddRoutine = onAddAutomationRoutine,
                        onDeleteRoutine = onDeleteAutomationRoutine
                    )
                }
            }
        }
                }
            }
        }
    }
}

@Composable
private fun HubCollapsibleSection(
    title: String,
    summary: String,
    icon: ImageVector,
    expanded: Boolean,
    alwaysExpanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = DockMotion.sizeSpring)
    ) {
        if (alwaysExpanded) {
            SectionHeader(
                title = title,
                icon = icon,
                trailing = trailing
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        } else {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onToggle)
                    .testTag(testTag)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title.uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (trailing != null) {
                            trailing()
                        }
                        Icon(
                            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = DockMotion.panelEnter,
                exit = DockMotion.panelExit
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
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
