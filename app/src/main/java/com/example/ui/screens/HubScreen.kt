package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import com.example.core.webhub.WebHubShareCoordinator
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
import com.example.ui.components.HubFileTransferCard
import com.example.ui.components.HubRemoteDesktopSolutionHeader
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
import com.example.core.link.WifiAudioConfig
import com.example.core.link.WifiAudioState
import com.example.ui.SndcpyRemoteStatus
import com.example.ui.components.CastReceiverCard
import com.example.ui.components.MoonlightHostServerCard
import com.example.ui.components.hub.WebHubSharingCard
import com.example.ui.components.link.WifiAudioCard
import com.example.ui.components.ShizukuStatusCard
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
import com.example.ui.components.hub.HubToysCard
import com.example.ui.components.hub.HubTransportHeader
import com.example.ui.components.hub.HubViewMode
import com.example.ui.icons.filled.Cast
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MonoTextStyle

/**
 * Unified Hub screen organized into 6 functional domains:
 * 1. Shortcuts & Services (Unified Web Hub Bridge, Favorites, Self-Hosted Shortcuts, Custom Shortcuts, Home Server Dashboard)
 * 2. Remote Desktop (Moonlight, Embedded Host, Cast Receiver, Sunshine, Windows RD, VNC, Steam, etc.)
 * 3. Networking (Tailscale, WireGuard, Wake-on-LAN)
 * 4. Files & Transfer (Syncthing, SFTP/FTP/WebDAV, File & APK Transfer)
 * 5. Toys & Quick Panel (Dice Roller, Coin Flip, Magic 8-Ball, Random Draw, Tally, Quick Panel Tiles)
 * 6. Admin & Routines (SSH Remote Shell, Local ADB / Shizuku Bridge, Automation Routines)
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    shortcuts: List<AppShortcutEntity>,
    onToggleHub: () -> Unit,
    onRotatePin: () -> Unit,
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
    onAutoConnectEmbeddedLocalAdb: () -> Unit = {},
    onDisconnectEmbeddedLocalAdb: () -> Unit = {},
    onRunLocalAdbShell: suspend (String) -> Result<String> = {
        Result.failure(IllegalStateException("Local ADB bridge unavailable"))
    },
    onRunRemoteAdbShell: suspend (String) -> Result<String> = {
        Result.failure(IllegalStateException("Remote ADB is not connected"))
    },
    moonlightHostState: com.example.core.moonlight.MoonlightHostState = com.example.core.moonlight.MoonlightHostState(),
    onStartMoonlightHost: () -> Unit = {},
    onStopMoonlightHost: () -> Unit = {},
    onRotateMoonlightHostPin: () -> Unit = {},
    onSubmitMoonlightHostPin: (String, String) -> Unit = { _, _ -> },
    onCancelMoonlightHostPairing: () -> Unit = {},
    onUnpairMoonlightHostClient: (String) -> Unit = {},
    onUnpairAllMoonlightHostClients: () -> Unit = {},
    onUpdateMoonlightHostConfig: ((com.example.core.moonlight.MoonlightHostConfig) -> com.example.core.moonlight.MoonlightHostConfig) -> Unit = {},
    castReceiverState: com.example.core.cast.CastReceiverState = com.example.core.cast.CastReceiverState(),
    onStartCastReceiver: () -> Unit = {},
    onStopCastReceiver: () -> Unit = {},
    onOpenCastReceiverStage: () -> Unit = {},
    onCastManualUrl: (String, String?) -> Unit = { _, _ -> },
    onUpdateCastReceiverConfig: ((com.example.core.cast.CastReceiverConfig) -> com.example.core.cast.CastReceiverConfig) -> Unit = {},
    wifiAudioState: WifiAudioState = WifiAudioState(),
    suggestedWifiAudioPeerIp: String = "",
    onStartWifiAudioReceiver: (WifiAudioConfig) -> Unit = {},
    onStartWifiAudioSender: (WifiAudioConfig) -> Unit = {},
    onStopWifiAudio: () -> Unit = {},
    onSetWifiAudioMuted: (Boolean) -> Unit = {},
    onSetWifiAudioGain: (Int) -> Unit = {},
    onSetWifiAudioDelay: (Int) -> Unit = {},
    onRefreshWifiAudioIp: () -> Unit = {},
    sndcpyRemoteStatus: SndcpyRemoteStatus = SndcpyRemoteStatus(),
    onRefreshSndcpyStatus: () -> Unit = {},
    onDownloadAndInstallSndcpy: () -> Unit = {},
    onOpenSndcpyGitHub: () -> Unit = {},
    onToggleSndcpyHiddenOnTv: (Boolean) -> Unit = {},
    onToggleSndcpyAutoHide: (Boolean) -> Unit = {},
    onUninstallSndcpyFromTv: () -> Unit = {},
    onSendClipboardToTarget: (String) -> Unit = {},
    onUpdateWebHubPort: (Int) -> Unit = {},
    onSetAllowRemoteAdbShell: (Boolean) -> Unit = {},
    webHubShareCoordinator: WebHubShareCoordinator? = null,
    onOpenSettings: () -> Unit = {},
    onOpenStartupGuide: () -> Unit = {},
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hubContext = LocalContext.current
    val copyToClipboard: (String, String) -> Unit = remember(hubContext, onNotify) {
        { text, label ->
            if (text.isBlank()) {
                onNotify("Nothing to copy")
            } else {
                val cm = hubContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("DockLink", text))
                onNotify("Copied $label")
            }
        }
    }

    var viewMode by rememberSaveable { mutableStateOf(HubViewMode.DECKS) }
    var activeTab by rememberSaveable { mutableStateOf(HubDomainFilter.SERVICES) }
    var headerDrawerExpanded by rememberSaveable { mutableStateOf(false) }
    var hostingBridgesExpanded by rememberSaveable { mutableStateOf(false) }
    var networkingExpanded by rememberSaveable { mutableStateOf(false) }
    var remoteDesktopExpanded by rememberSaveable { mutableStateOf(false) }
    var filesExpanded by rememberSaveable { mutableStateOf(false) }
    var servicesExpanded by rememberSaveable { mutableStateOf(false) }
    var adminExpanded by rememberSaveable { mutableStateOf(false) }
    var toysExpanded by rememberSaveable { mutableStateOf(false) }
    var showWebHubDetails by rememberSaveable { mutableStateOf(false) }
    var webHubPortDraft by remember(settings.webHubPort) { mutableStateOf(settings.webHubPort.toString()) }
    var webHubPortError by remember { mutableStateOf(false) }
    var moonlightSettingsExpanded by rememberSaveable { mutableStateOf(false) }
    var showMoonlightPicker by rememberSaveable { mutableStateOf(false) }
    var showSunshineDialog by rememberSaveable { mutableStateOf(false) }
    var showAddShortcutDialog by rememberSaveable { mutableStateOf(false) }
    var editingShortcutId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showHomeServerDialog by rememberSaveable { mutableStateOf(false) }
    var showQrCard by rememberSaveable { mutableStateOf(false) }

    val activeMoonlightPkg = settings.preferredMoonlightPackage
        .ifBlank { uiState.installedStatus.moonlightPackage }
    val activeMoonlightEntry = uiState.installedStatus.moonlightForks
        .firstOrNull { it.packageName == activeMoonlightPkg }
        ?: uiState.installedStatus.moonlightForks.firstOrNull()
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

    val builtIn = remember(shortcuts) { shortcuts.filter { it.isBuiltIn } }
    val sunshineShortcut = remember(builtIn) { builtIn.firstOrNull { it.category == "SUNSHINE" } }
    val custom = remember(shortcuts) { shortcuts.filterNot { it.isBuiltIn } }
    val editingShortcut = remember(editingShortcutId, custom) {
        editingShortcutId?.let { id -> custom.firstOrNull { it.id == id } }
    }

    editingShortcut?.let { targetShortcut ->
        EditHubShortcutDialog(
            shortcut = targetShortcut,
            onSave = { title, subtitle, target ->
                onUpdateCustomShortcut(targetShortcut, title, subtitle, target)
            },
            onDismiss = { editingShortcutId = null }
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

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWideHub = maxWidth >= 780.dp
        val hubMaxWidth = if (isWideHub) 1160.dp else 680.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = hubMaxWidth)
        ) {
            // 1. PINNED TOP BAR (Control / Link / Stream-matched chrome with Decks/Tabs switcher)
            val tabEntries = HubDomainFilter.tabEntries
            val resolvedActiveTab = if (activeTab in tabEntries) activeTab else HubDomainFilter.SERVICES
            HubTransportHeader(
                viewMode = viewMode,
                activeTab = resolvedActiveTab,
                drawerExpanded = headerDrawerExpanded,
                onDrawerExpandedChange = { headerDrawerExpanded = it },
                readyCount = readyCount,
                totalCount = totalCount,
                isWebHubRunning = isRunning,
                activePort = activePort,
                hiddenStreamModesCount = hiddenStreamModesCount,
                onSelectViewMode = { mode -> viewMode = mode },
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

            if (viewMode == HubViewMode.TABS && !isWideHub) {
                val selectedTabIndex = tabEntries.indexOf(resolvedActiveTab).coerceAtLeast(0)
                PrimaryScrollableTabRow(
                    selectedTabIndex = selectedTabIndex,
                    edgePadding = 12.dp,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    tabEntries.forEach { domain ->
                        val selected = resolvedActiveTab == domain
                        Tab(
                            selected = selected,
                            onClick = { activeTab = domain },
                            icon = {
                                Icon(
                                    imageVector = domain.iconVector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = {
                                Text(
                                    text = stringResource(domain.labelRes),
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag("hub_tab_${domain.shortCode.lowercase()}")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

            // 2. SCROLLABLE STAGE (Side tab rail on tablets/TV when Tabs mode is active)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (isWideHub && viewMode == HubViewMode.TABS) {
                    Column(
                        modifier = Modifier
                            .width(224.dp)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tabEntries.forEach { domain ->
                            val selected = resolvedActiveTab == domain
                            val accent = domain.accentColor()
                            Surface(
                                onClick = { activeTab = domain },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) accent.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent.copy(alpha = 0.75f)
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("hub_rail_domain_${domain.shortCode.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (selected) accent.copy(alpha = 0.22f)
                                                else MaterialTheme.colorScheme.surfaceContainerHigh
                                            )
                                    ) {
                                        Icon(
                                            imageVector = domain.iconVector(),
                                            contentDescription = null,
                                            tint = if (selected) accent
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    Text(
                                        text = stringResource(domain.labelRes),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                }

                AnimatedContent(
                    targetState = if (viewMode == HubViewMode.DECKS) HubDomainFilter.ALL else resolvedActiveTab,
                    transitionSpec = { DockMotion.contentSwitch },
                    label = "hubDomainContent",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) { currentFilter ->
                    val homeSnap = homeServerState.homeSnapshot
                    val pcOnline = homeSnap != null && homeServerState.homeError == null
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = if (isWideHub) 16.dp else 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
        // 1. SHORTCUTS & SERVICES: Unified Web Hub Bridge (+ Tailscale), Favorites, Self-Hosted Shortcuts, Custom Shortcuts & Home Server Dashboard
        if (currentFilter == HubDomainFilter.ALL || currentFilter == HubDomainFilter.SERVICES) {
            item(key = "hub_section_services") {
                val bridgeDetailsVisible = isRunning || showWebHubDetails
                HubCollapsibleSection(
                    title = stringResource(R.string.hub_domain_services),
                    summary = when {
                        isRunning -> stringResource(R.string.hub_services_summary_running, activePort)
                        custom.isNotEmpty() -> stringResource(R.string.hub_services_summary_custom, custom.size)
                        else -> stringResource(R.string.hub_services_summary_default)
                    },
                    icon = Icons.Filled.Dns,
                    accentColor = HubDomainFilter.SERVICES.accentColor(),
                    expanded = servicesExpanded,
                    alwaysExpanded = currentFilter == HubDomainFilter.SERVICES,
                    onToggle = { servicesExpanded = !servicesExpanded },
                    testTag = "hub_section_toggle_services"
                ) {
                    // Unified Web Hub Bridge (first) with Tailscale inside it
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
                                    text = if (isRunning) stringResource(R.string.hub_webhub_title_live, activePort) else stringResource(R.string.hub_webhub_title_idle),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isRunning) {
                                        stringResource(R.string.hub_webhub_desc_live, clientCount)
                                    } else {
                                        stringResource(R.string.hub_webhub_desc_idle)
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
                                    Text(stringResource(R.string.hub_webhub_open_web), maxLines = 1)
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
                                Text(stringResource(R.string.hub_webhub_watch), maxLines = 1)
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
                                    onCopy = { lanUrl?.let { copyToClipboard(it, "LAN URL") } },
                                    testTag = "copy_lan_url_button"
                                )
                                if (tailscaleUrl != null) {
                                    Spacer(Modifier.height(6.dp))
                                    HubEndpointRow(
                                        badge = "TAILSCALE HUB",
                                        badgeColor = MaterialTheme.colorScheme.secondary,
                                        url = tailscaleUrl,
                                        canCopy = true,
                                        onCopy = { copyToClipboard(tailscaleUrl, "Tailscale URL") },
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
                                        onCopy = { copyToClipboard(settings.homeServerUrl, "Home PC URL") },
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
                                                onClick = { copyToClipboard(settings.webHubPin, "PIN") },
                                                enabled = settings.webHubPin.isNotBlank(),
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
                                        val url = lanUrl ?: tailscaleUrl
                                        if (url == null || settings.webHubPin.isBlank()) {
                                            onNotify("Start Web Hub on LAN/Tailscale with a PIN first")
                                        } else {
                                            copyToClipboard("$url?pin=${settings.webHubPin}", "Auto-PIN link")
                                        }
                                    },
                                    enabled = (lanUrl != null || tailscaleUrl != null) && settings.webHubPin.isNotBlank(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("hub_copy_autologin_link_button")
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.hub_webhub_copy_autopin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }

                                if (webHubShareCoordinator != null && isRunning) {
                                    Spacer(Modifier.height(10.dp))
                                    WebHubSharingCard(
                                        coordinator = webHubShareCoordinator,
                                        isServerRunning = isRunning
                                    )
                                }

                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(Modifier.height(10.dp))

                                Text(
                                    text = stringResource(R.string.hub_webhub_settings_title),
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
                                        onValueChange = {
                                            webHubPortDraft = it.filter(Char::isDigit).take(5)
                                            webHubPortError = false
                                        },
                                        label = { Text(stringResource(R.string.hub_webhub_port)) },
                                        isError = webHubPortError,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("hub_inline_webhub_port_input")
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val parsed = webHubPortDraft.toIntOrNull()
                                            if (parsed == null || parsed !in 1024..65535) {
                                                webHubPortError = true
                                                onNotify("Enter a valid port (1024–65535)")
                                            } else {
                                                webHubPortError = false
                                                onUpdateWebHubPort(parsed)
                                                onNotify("Web Hub port saved ($parsed)")
                                            }
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 50.dp)
                                            .testTag("hub_inline_webhub_port_save")
                                    ) {
                                        Text(stringResource(R.string.action_save))
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                SettingToggleChip(
                                    label = stringResource(R.string.hub_webhub_allow_remote_adb),
                                    selected = settings.allowRemoteAdbShell,
                                    onToggle = onSetAllowRemoteAdbShell,
                                    testTag = "hub_inline_allow_remote_adb_shell"
                                )
                            }
                        }
                    }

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
                        fallbackWireGuardIp = fallbackWg,
                        onUpdateAltIps = onUpdateSelfHostedAltIps,
                        onOpenUrl = { url, title -> onOpenBuiltInBrowser(url, title) },
                        onPinShortcut = { name, url -> onAddCustomShortcut(name, url, "") },
                        onAddShortcut = { showAddShortcutDialog = true },
                        hiddenPresetIds = hiddenSelfHostedPresets,
                        onNotify = onNotify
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
                                            onClick = { editingShortcutId = shortcut.id },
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

        // 2a. HOSTING & BRIDGES: Moonlight Host, Cast Receiver & Wi-Fi Audio Bridge
        if (currentFilter == HubDomainFilter.ALL || currentFilter == HubDomainFilter.HOSTING_BRIDGES) {
            item(key = "hub_section_hosting_bridges") {
                val hostingLiveCount = listOf(
                    moonlightHostState.isRunning,
                    castReceiverState.running,
                    wifiAudioState.isActive || wifiAudioState.isStarting
                ).count { it }
                HubCollapsibleSection(
                    title = stringResource(R.string.hub_domain_hosting_bridges),
                    summary = if (hostingLiveCount > 0) {
                        stringResource(R.string.hub_hosting_active_fmt, hostingLiveCount)
                    } else {
                        stringResource(R.string.hub_hosting_subtitle)
                    },
                    icon = Icons.Filled.Cast,
                    accentColor = HubDomainFilter.HOSTING_BRIDGES.accentColor(),
                    expanded = hostingBridgesExpanded,
                    alwaysExpanded = currentFilter == HubDomainFilter.HOSTING_BRIDGES,
                    onToggle = { hostingBridgesExpanded = !hostingBridgesExpanded },
                    testTag = "hub_section_toggle_hosting_bridges"
                ) {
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

                    // Multi-Protocol Cast Receiver (AirPlay, Chromecast/DIAL, DLNA/UPnP, Web Caster)
                    CastReceiverCard(
                        state = castReceiverState,
                        onStartReceiver = onStartCastReceiver,
                        onStopReceiver = onStopCastReceiver,
                        onOpenStage = onOpenCastReceiverStage,
                        onCastManualUrl = onCastManualUrl,
                        onUpdateConfig = onUpdateCastReceiverConfig,
                        onOpenWebCaster = {
                            onOpenBuiltInBrowser(defaultBrowserUrl, "Web Caster")
                        },
                        onNotify = onNotify
                    )

                    // Wi-Fi Audio Bridge (Speaker / Sender) & Advanced TV sndcpy Manager
                    WifiAudioCard(
                        state = wifiAudioState,
                        suggestedPeerIp = suggestedWifiAudioPeerIp,
                        initiallyExpanded = wifiAudioState.isActive || wifiAudioState.isStarting,
                        onStartReceiver = onStartWifiAudioReceiver,
                        onStartSender = onStartWifiAudioSender,
                        onStop = onStopWifiAudio,
                        onSetMuted = onSetWifiAudioMuted,
                        onSetGainPct = onSetWifiAudioGain,
                        onSetDelayMs = onSetWifiAudioDelay,
                        onRefreshIp = onRefreshWifiAudioIp,
                        isAdbConnected = adbState == AdbConnectionState.CONNECTED,
                        sndcpyRemoteStatus = sndcpyRemoteStatus,
                        onRefreshSndcpyStatus = onRefreshSndcpyStatus,
                        onDownloadAndInstallSndcpy = onDownloadAndInstallSndcpy,
                        onOpenSndcpyGitHub = onOpenSndcpyGitHub,
                        onPickSndcpyApk = onPickApkForAdb,
                        onToggleSndcpyHiddenOnTv = onToggleSndcpyHiddenOnTv,
                        onToggleSndcpyAutoHide = onToggleSndcpyAutoHide,
                        onUninstallSndcpyFromTv = onUninstallSndcpyFromTv,
                        showSndcpySection = true
                    )
                }
            }
        }

        // 2b. REMOTE PROTOCOLS: Shared solution strip + client setup cards (live sessions launch in Stream)
        if (currentFilter == HubDomainFilter.ALL || currentFilter == HubDomainFilter.REMOTE_DESKTOP) {
            item(key = "hub_section_remote_desktop") {
                val enabledRdModes = REMOTE_DESKTOP_SOLUTIONS.filter {
                    isRemoteDesktopModeEnabled(it, featureModulesState, settings.extraRemoteConfig)
                }
                val rdSummary = if (enabledRdModes.isEmpty()) stringResource(R.string.hub_rd_all_off)
                else enabledRdModes.joinToString(" · ") { shortRemoteSolutionLabel(it) }
                HubCollapsibleSection(
                    title = stringResource(R.string.hub_domain_remote_protocols),
                    summary = rdSummary,
                    icon = Icons.Filled.Monitor,
                    accentColor = HubDomainFilter.REMOTE_DESKTOP.accentColor(),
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
                        setupOnlyMode = true,
                        moonlightHeaderSlot = { inlineSettings ->
                            MachinedCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HubRemoteDesktopSolutionHeader(
                                        icon = Icons.Filled.SportsEsports,
                                        title = moonlightDisplayName,
                                        subtitle = when {
                                            moonlightMod.isReady && useEmbeddedMoonlight -> moonlightMod.statusDetail
                                            isMoonlightInstalled -> activeMoonlightPkg
                                            else -> stringResource(R.string.hub_addon_moonlight_subtitle)
                                        }
                                    )

                                    if (moonlightMod.isInstalling) {
                                        com.example.ui.components.common.DockLinearProgressBar(
                                            progress = { moonlightMod.downloadProgress.coerceIn(0.05f, 1f) },
                                            nodeCount = 5,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (moonlightMod.isReady) {
                                            OutlinedButton(
                                                onClick = { onSetFeatureModuleEnabled(DynamicModuleIds.FEATURE_MOONLIGHT, false) },
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("hub_addon_remove_moonlight")
                                            ) {
                                                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Remove", maxLines = 1)
                                            }
                                        } else {
                                            Button(
                                                onClick = { onInstallFeatureModule(DynamicModuleIds.FEATURE_MOONLIGHT) },
                                                enabled = !moonlightMod.isInstalling,
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("hub_addon_install_moonlight")
                                            ) {
                                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Enable", maxLines = 1)
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onRefreshEnvironment()
                                                showMoonlightPicker = true
                                            },
                                            modifier = Modifier
                                                .weight(1f)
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
                                                    text = buildString {
                                                        append("${settings.sunshineHost}:${settings.sunshinePort}")
                                                        if (probed) {
                                                            append(" · ")
                                                            append(if (rtt != null) "${rtt}ms" else "Offline")
                                                        }
                                                    },
                                                    style = MonoTextStyle,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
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

        // 3. NETWORKING: Tailscale, WireGuard & Wake-on-LAN
        if (currentFilter == HubDomainFilter.ALL || currentFilter == HubDomainFilter.NETWORKING) {
            item(key = "hub_section_networking") {
                HubCollapsibleSection(
                    title = stringResource(R.string.hub_domain_networking),
                    summary = stringResource(R.string.hub_networking_summary),
                    icon = Icons.Filled.Lan,
                    accentColor = HubDomainFilter.NETWORKING.accentColor(),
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
                        onOpenBuiltInBrowser = { onOpenBuiltInBrowser(defaultBrowserUrl, "Built-in Browser") },
                        onOpenAuthUrl = { authUrl -> onOpenBuiltInBrowser(authUrl, "Tailnet Login") }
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

        // 4. FILES & TRANSFER: Syncthing, SFTP, FTP, WebDAV & APK/File Transfer
        if (currentFilter == HubDomainFilter.ALL || currentFilter == HubDomainFilter.FILES) {
            item(key = "hub_section_files") {
                HubCollapsibleSection(
                    title = stringResource(R.string.hub_domain_files),
                    summary = stringResource(R.string.hub_files_summary),
                    icon = Icons.Filled.FolderOpen,
                    accentColor = HubDomainFilter.FILES.accentColor(),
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
                        onNotify = onNotify
                    )
                }
            }
        }

        // 5. TOYS & QUICK PANEL TILES: Dice Roller, Coin Flip, Random Picker, Tally & 1-tap Add to Quick Panel
        if (currentFilter == HubDomainFilter.ALL || currentFilter == HubDomainFilter.TOYS) {
            item(key = "hub_section_toys") {
                HubCollapsibleSection(
                    title = stringResource(R.string.hub_domain_toys),
                    summary = stringResource(R.string.hub_toys_summary),
                    icon = Icons.Filled.SportsEsports,
                    accentColor = HubDomainFilter.TOYS.accentColor(),
                    expanded = toysExpanded,
                    alwaysExpanded = currentFilter == HubDomainFilter.TOYS,
                    onToggle = { toysExpanded = !toysExpanded },
                    testTag = "hub_section_toys_toggle"
                ) {
                    HubToysCard(onNotify = onNotify)
                }
            }
        }

        // 6. ADMIN & ROUTINES (bottom): SSH, Local ADB & Automation Routines
        if (currentFilter == HubDomainFilter.ALL || currentFilter == HubDomainFilter.ADMINISTRATION) {
            item(key = "hub_section_administration") {
                HubCollapsibleSection(
                    title = stringResource(R.string.hub_domain_admin),
                    summary = stringResource(R.string.hub_admin_summary),
                    icon = Icons.Filled.Terminal,
                    accentColor = HubDomainFilter.ADMINISTRATION.accentColor(),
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
                        onAutoConnectEmbeddedLocalAdb = onAutoConnectEmbeddedLocalAdb,
                        onDisconnectEmbeddedLocalAdb = onDisconnectEmbeddedLocalAdb,
                        installStatus = shizukuApkInstallStatus,
                        isInstallingApk = isInstallingShizukuApk,
                        onPickApkToInstallViaShizuku = onPickApkForShizuku,
                        onRunLocalAdbShell = onRunLocalAdbShell,
                        isRemoteAdbReady = adbState == AdbConnectionState.CONNECTED,
                        remoteEndpointLabel = connectedEndpoint,
                        onRunRemoteAdbShell = onRunRemoteAdbShell,
                        onPickApkForRemoteAdb = null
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
}

@Composable
private fun HubCollapsibleSection(
    title: String,
    summary: String,
    icon: ImageVector,
    accentColor: Color,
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
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (expanded) accentColor.copy(alpha = 0.42f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                ),
                tonalElevation = if (expanded) 1.dp else 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 82.dp)
                            .background(
                                if (expanded) accentColor.copy(alpha = 0.08f)
                                else Color.Transparent
                            )
                            .clickable(onClick = onToggle)
                            .testTag(testTag)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accentColor.copy(alpha = if (expanded) 0.2f else 0.12f))
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = title.uppercase(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = summary,
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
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
                                tint = if (expanded) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = expanded,
                        enter = DockMotion.panelEnter,
                        exit = DockMotion.panelExit
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(color = accentColor.copy(alpha = 0.18f))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                content = content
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
