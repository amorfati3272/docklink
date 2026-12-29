package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.DockLinkApplication
import com.example.PhysicalPads
import com.example.core.adb.ShizukuBridge
import com.example.core.adb.ShizukuStatus
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.ControllerVibrationEngine
import com.example.core.hid.DsuMotionServer
import com.example.core.hid.DsuServerStatus
import com.example.core.hid.HidControllerProfile
import com.example.core.integrations.EcosystemLauncher
import com.example.core.integrations.HomeServerClient
import com.example.core.link.transports.LinkTransportType
import com.example.core.model.AdbConnectionState
import com.example.core.model.AspectRatioOption
import com.example.core.model.CustomDockMode
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.DeviceRole
import com.example.core.model.DeviceStreamProfile
import com.example.core.model.DeviceTelemetry
import com.example.core.model.DiscoveredAdbService
import com.example.core.model.SavedDeviceProfile
import com.example.core.model.HardwareCodecInfo
import com.example.core.model.MediaMacroActionType
import com.example.core.model.MediaRemoteMacro
import com.example.core.model.NetworkSnapshot
import com.example.core.model.PinnedRemoteApp
import com.example.core.model.RemoteMode
import com.example.core.model.ResolutionLabelStyle
import com.example.core.model.ResolutionTier
import com.example.core.model.StreamConfig
import com.example.core.model.StreamModeDefaults
import com.example.core.model.StreamTelemetry
import com.example.core.model.TargetAppEntry
import com.example.core.model.TargetDisplaySnapshot
import com.example.core.model.VideoCodecType
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.DynamicModuleIds
import com.example.core.power.BatteryPowerMode
import com.example.core.power.PowerBudgetState
import com.example.core.modules.FeatureModulesState
import com.example.core.moonlight.MoonlightHostInfo
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.scrcpy.LowLatencyVideoDecoder
import com.example.core.system.DockLinkRuntimeStatus
import com.example.core.system.DockLinkWidgetProvider
import com.example.core.tailnet.EmbeddedTailnetConfig
import com.example.core.tailnet.EmbeddedTailnetState
import com.example.core.wear.WatchSyncPayload
import com.example.core.webhub.DockHubForegroundService
import com.example.data.AppAccentPreset
import com.example.data.AppThemeMode
import com.example.data.DockSettings
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.data.StreamPreset
import com.example.data.TrackpadAccelCurve
import com.example.data.VolumeKeyClickMode
import com.example.data.local.AppShortcutEntity
import com.example.data.local.SessionLogEntity
import com.example.data.local.TargetDeviceEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class DockViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as DockLinkApplication
    private val repository = app.repository
    private val preferences = app.preferences
    private val adbPairingClient = app.adbPairingClient
    private val adbClient = app.adbClient
    private val mdnsDiscovery = app.mdnsDiscovery
    private val scrcpyClient = app.scrcpyClient
    private val networkInspector = app.networkInspector
    private val ecosystemLauncher = app.ecosystemLauncher
    private val bluetoothHidController = app.bluetoothHidController
    private val shizukuBridge = app.shizukuBridge
    private val moonlightHostServer = app.moonlightHostServer
    private val featureModuleManager = app.featureModuleManager
    private val embeddedTailnetManager = app.embeddedTailnetManager
    private val embeddedWireGuardManager = app.embeddedWireGuardManager
    private val moonlightSessionClient = app.moonlightSessionClient
    private val vncSessionClient = app.vncSessionClient
    private val freeRdpSessionClient = app.freeRdpSessionClient
    private val syncthingClient = app.syncthingClient
    private val remoteToolsClient = app.remoteToolsClient
    private val extraRemoteClient = app.extraRemoteClient
    private val steamLinkClient = app.steamLinkClient
    private val powerBudgetManager = app.powerBudgetManager
    private val wifiAudioBridge = app.wifiAudioBridge
    val powerBudgetState: StateFlow<PowerBudgetState> = powerBudgetManager.state
    val moonlightHostState: StateFlow<com.example.core.moonlight.MoonlightHostState> = moonlightHostServer.state
    val wifiAudioState: StateFlow<com.example.core.link.WifiAudioState> = wifiAudioBridge.state
    private val remoteSndcpyAudioReceiver = com.example.core.link.RemoteSndcpyAudioReceiver(
        app = app,
        scope = viewModelScope,
        adbClient = adbClient,
        logEvent = ::logEvent,
        appendShellOutput = ::appendShellOutput,
        showBanner = ::showBanner
    )
    val remoteSndcpyAudioState: StateFlow<com.example.core.link.RemoteSndcpyAudioState> =
        remoteSndcpyAudioReceiver.state
    val castReceiverDelegate = CastReceiverDelegate(
        context = app,
        scope = viewModelScope,
        onBanner = ::showBanner,
        onLog = ::logEvent
    )
    val castReceiverState: StateFlow<com.example.core.cast.CastReceiverState> = castReceiverDelegate.state
    val showCastStageOverlay: StateFlow<Boolean> = castReceiverDelegate.showStageOverlay

    fun castUrlToLinkedAdbDevice(url: String, mimeType: String = "video/*") {
        val clean = url.trim()
        if (clean.isBlank()) return
        val safeUrl = clean.replace("'", "'\\''")
        val safeMime = mimeType.ifBlank { "video/*" }.replace("'", "")
        viewModelScope.launch {
            val res = runRemoteAdbShell(
                "am start -a android.intent.action.VIEW -d '$safeUrl' -t '$safeMime' || am start -a android.intent.action.VIEW -d '$safeUrl'"
            )
            if (res.isSuccess) {
                showBanner("Sent video stream to linked ADB device")
            } else {
                showBanner(res.exceptionOrNull()?.message ?: "No linked ADB device connected")
            }
        }
    }

    private val _uiState = MutableStateFlow(DockUiState())
    val uiState: StateFlow<DockUiState> = _uiState.asStateFlow()

    private val _builtInBrowserSession = MutableStateFlow<BuiltInBrowserSession?>(null)
    val builtInBrowserSession: StateFlow<BuiltInBrowserSession?> = _builtInBrowserSession.asStateFlow()

    private val _embeddedStreamWebSession = MutableStateFlow<EmbeddedStreamWebSession?>(null)
    val embeddedStreamWebSession: StateFlow<EmbeddedStreamWebSession?> = _embeddedStreamWebSession.asStateFlow()

    private val remoteHostDiscovery = com.example.core.network.RemoteHostDiscovery(app)

    private val remoteHostVolumeController = com.example.core.remotedesktop.RemoteHostVolumeController(
        sshRunner = remoteToolsClient::runSshCommandQuiet
    )
    val hostVolumeState: StateFlow<com.example.core.remotedesktop.HostVolumeState> =
        remoteHostVolumeController.state

    @Volatile
    private var userRequestedAdbDisconnect: Boolean = false
    @Volatile
    private var lastConnectedDevice: TargetDeviceEntity? = null
    private var adbReconnectJob: Job? = null
    private var liveTelemetryJob: Job? = null
    private val sessionModeProfiles = ConcurrentHashMap<String, DeviceStreamProfile>()

    private var physicalPads: PhysicalPads? = null
    private var physicalPadsJob: Job? = null
    private var shareInputObserverJob: Job? = null
    private val _shareInputState = MutableStateFlow(ShareInputSessionState())
    val shareInputState: StateFlow<ShareInputSessionState> = _shareInputState.asStateFlow()

    val savedDevices: StateFlow<List<TargetDeviceEntity>> = repository.devices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shortcuts: StateFlow<List<AppShortcutEntity>> = repository.shortcuts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sessionLogs: StateFlow<List<SessionLogEntity>> = repository.logs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<DockSettings> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DockSettings())

    val appearanceSettings: StateFlow<AppearanceSettings> = settings
        .map { s ->
            AppearanceSettings(
                themeMode = s.themeMode,
                accentPreset = s.accentPreset,
                useDynamicColor = s.useDynamicColor,
                beautifulLoadingBars = s.beautifulLoadingBars,
                amoledFullScreen = s.amoledFullScreen,
                keepScreenOn = s.keepScreenOn
            )
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppearanceSettings())

    val adbConnectionState: StateFlow<AdbConnectionState> = adbClient.connectionState
    val connectedEndpoint: StateFlow<String?> = adbClient.connectedEndpoint
    val adbLastError: StateFlow<String?> = adbClient.lastError
    val streamTelemetry: StateFlow<StreamTelemetry> = scrcpyClient.telemetry
    val isMdnsScanning: StateFlow<Boolean> = mdnsDiscovery.isScanning
    val discoveredServices: StateFlow<List<DiscoveredAdbService>> = mdnsDiscovery.discoveredServices
    val shizukuStatus: StateFlow<ShizukuStatus> = shizukuBridge.status

    // --- Focused Delegates ---

    private val displayRecovery: DisplayRecoveryManager = DisplayRecoveryManager(
        scope = viewModelScope,
        adbClient = adbClient,
        preferences = preferences,
        currentSnapshotProvider = { _uiState.value.preConnectDisplaySnapshot },
        onSnapshotUpdated = { snap -> _uiState.update { it.copy(preConnectDisplaySnapshot = snap) } },
        onResettingChanged = { resetting -> _uiState.update { it.copy(isResettingDisplay = resetting) } },
        onTelemetryUpdated = { tele -> _uiState.update { it.copy(deviceTelemetry = tele) } },
        logEvent = ::logEvent,
        appendShellOutput = ::appendShellOutput,
        showBanner = ::showBanner
    )

    private val profileCoordinator: DeviceProfileCoordinator = DeviceProfileCoordinator(
        preferences = preferences,
        repository = repository,
        bondedBtHostsProvider = {
            val hidHosts = bluetoothHidController.state.value.bondedHosts.map { it.name to it.address }
            val rfcommHosts = app.linkTransportRouter.state.value.discoveredPeers
                .filter { it.transport == LinkTransportType.BT_RFCOMM }
                .map { it.name to it.address }
            (hidHosts + rfcommHosts).distinctBy { it.second.uppercase(Locale.US) }
        },
        logEvent = ::logEvent
    )

    private val gamepadHid: GamepadHidDelegate = GamepadHidDelegate(
        scope = viewModelScope,
        bluetoothHidController = bluetoothHidController,
        vibrationEngine = ControllerVibrationEngine(app),
        dsuMotionServer = DsuMotionServer(app),
        preferences = preferences,
        settingsProvider = { settings.value },
        profileCoordinator = profileCoordinator,
        logEvent = ::logEvent,
        showBanner = ::showBanner
    )

    private val homeServer: HomeServerDelegate = HomeServerDelegate(
        scope = viewModelScope,
        preferences = preferences,
        settingsProvider = { settings.value },
        logEvent = ::logEvent,
        showBanner = ::showBanner
    )

    private val remoteInstall: AdbRemoteInstallDelegate = AdbRemoteInstallDelegate(
        app = app,
        scope = viewModelScope,
        adbClient = adbClient,
        shizukuBridge = shizukuBridge,
        isInstallingProvider = { _uiState.value.isInstallingSelf },
        onInstallingChanged = { installing -> _uiState.update { it.copy(isInstallingSelf = installing) } },
        onWearInstallStatusChanged = { status -> _uiState.update { it.copy(wearInstallStatus = status) } },
        onShizukuInstallStatusChanged = { status -> _uiState.update { it.copy(shizukuApkInstallStatus = status) } },
        onLoadingAppsChanged = { loading -> _uiState.update { it.copy(isLoadingApps = loading) } },
        onTargetAppsLoaded = { apps -> _uiState.update { it.copy(targetApps = apps) } },
        logEvent = ::logEvent,
        appendShellOutput = ::appendShellOutput,
        showBanner = ::showBanner,
        onAutoHideSndcpyChanged = { enabled -> scrcpyClient.autoHideSndcpyOnTarget = enabled }
    )

    val deviceLink: DeviceLinkDelegate = DeviceLinkDelegate(
        scope = viewModelScope,
        adbClient = adbClient,
        transportRouter = app.linkTransportRouter,
        preferences = preferences,
        displayRecovery = displayRecovery,
        profileCoordinator = profileCoordinator,
        localShizukuBridge = shizukuBridge,
        logEvent = ::logEvent,
        showBanner = ::showBanner
    )

    private val fleetTelemetry: FleetTelemetryDelegate = FleetTelemetryDelegate(
        app = app,
        scope = viewModelScope,
        preferences = preferences,
        adbClient = adbClient,
        deviceLink = deviceLink,
        uiState = _uiState,
        settingsProvider = { settings.value },
        savedDevicesProvider = { savedDevices.value },
        logEvent = ::logEvent,
        showBanner = ::showBanner
    )

    private val webHubBridge: WebHubBridgeDelegate = WebHubBridgeDelegate(
        app = app,
        scope = viewModelScope,
        preferences = preferences,
        adbClient = adbClient,
        scrcpyClient = scrcpyClient,
        bluetoothHidController = bluetoothHidController,
        uiStateProvider = { _uiState.value },
        settingsProvider = { settings.value },
        shortcutsProvider = { shortcuts.value },
        logsProvider = { sessionLogs.value },
        homeServerStateProvider = { homeServer.homeServerState.value },
        resolvedHomeHostProvider = { homeServer.resolveHomeServerHost() },
        onSelectMode = { mode -> selectRemoteMode(mode) },
        onStartStream = { startStreamSession() },
        onStopStream = { stopStreamSession() },
        onResetDisplay = { resetTargetDisplay() },
        onLaunchShortcutBySlug = { slug -> launchShortcutBySlug(slug) },
        onOpenExternalUrl = { url, label -> openExternalUrl(url, label) },
        onRefreshHomePc = { homeServer.refreshHomeServerHome() },
        onWakeHomePc = { homeServer.wakeHomePc() },
        onPingHomePeer = { ip, name -> homeServer.pingHomeServerPeerByIp(ip, name) },
        localTelemetryJsonProvider = { fleetTelemetry.collectAndStoreLocalTelemetry().toJson() },
        isTelemetryRequesterAllowed = { requesterId, clientIp ->
            fleetTelemetry.isTelemetryRequesterAllowed(requesterId, clientIp)
        },
        logEvent = ::logEvent,
        showBanner = ::showBanner
    )

    private val shortcutsAndMedia: ShortcutsAndMediaDelegate = ShortcutsAndMediaDelegate(
        scope = viewModelScope,
        repository = repository,
        preferences = preferences,
        adbClient = adbClient,
        bluetoothHidController = bluetoothHidController,
        ecosystemLauncher = ecosystemLauncher,
        networkInspector = networkInspector,
        settingsProvider = { settings.value },
        shortcutsProvider = { shortcuts.value },
        installedStatusProvider = { _uiState.value.installedStatus },
        onInstalledStatusUpdated = { installed -> _uiState.update { it.copy(installedStatus = installed) } },
        onProbeStateUpdated = { id, probing, rtt ->
            _uiState.update { state ->
                if (probing) {
                    state.copy(probingShortcutIds = state.probingShortcutIds + id)
                } else {
                    state.copy(
                        probingShortcutIds = state.probingShortcutIds - id,
                        probeLatenciesMs = state.probeLatenciesMs + (id to rtt)
                    )
                }
            }
        },
        resolveHomeServerHost = { homeServer.resolveHomeServerHost() },
        openWebHubInBrowser = { webHubBridge.openWebHubInBrowser() },
        wakeHomePc = { homeServer.wakeHomePc() },
        sendRemoteKey = { keyCode -> sendRemoteKey(keyCode) },
        logEvent = ::logEvent,
        showBanner = ::showBanner
    )

    val deviceLinkState: StateFlow<com.example.core.link.DeviceLinkState> = deviceLink.state
    val linkTransportState: StateFlow<com.example.core.link.transports.LinkTransportState> = deviceLink.transportState
    val pendingNearbyConnection: StateFlow<com.example.core.link.transports.PendingNearbyConnection?> =
        deviceLink.transportRouter.nearby.pendingIncomingConnection
    val homeServerState: StateFlow<HomeServerUiState> = homeServer.homeServerState
    val hidState: StateFlow<BluetoothHidState> = gamepadHid.hidState
    val dsuServerStatus: StateFlow<DsuServerStatus> = gamepadHid.dsuServerStatus
    val isWebHubRunning: StateFlow<Boolean> = webHubBridge.isWebHubRunning
    val webHubActivePort: StateFlow<Int> = webHubBridge.webHubActivePort
    val webHubClientCount: StateFlow<Int> = webHubBridge.webHubClientCount
    val webHubLastError: StateFlow<String?> = webHubBridge.webHubLastError
    val webHubShareCoordinator = webHubBridge.webHubShareCoordinator
    val activeAdbProfileId: StateFlow<String?> = profileCoordinator.activeAdbProfileId
    val activeHidProfileId: StateFlow<String?> = profileCoordinator.activeHidProfileId
    val activeLinkProfileId: StateFlow<String?> = profileCoordinator.activeLinkProfileId
    val featureModulesState: StateFlow<FeatureModulesState> = featureModuleManager.state
    val embeddedTailnetState: StateFlow<EmbeddedTailnetState> = embeddedTailnetManager.state
    val embeddedWireGuardState: StateFlow<com.example.core.wireguard.EmbeddedWireGuardState> = embeddedWireGuardManager.state
    val moonlightSessionState: StateFlow<MoonlightSessionState> = moonlightSessionClient.state
    val vncSessionState: StateFlow<com.example.core.vnc.VncSessionState> = vncSessionClient.state
    val vncFramebuffer: StateFlow<android.graphics.Bitmap?> = vncSessionClient.framebuffer
    val freeRdpSessionState: StateFlow<com.example.core.rdp.FreeRdpSessionState> = freeRdpSessionClient.state
    val freeRdpFramebuffer: StateFlow<android.graphics.Bitmap?> = freeRdpSessionClient.framebuffer
    val syncthingState: StateFlow<com.example.core.syncthing.SyncthingState> = syncthingClient.state
    val remoteToolsState: StateFlow<com.example.core.remotetools.RemoteToolsState> = remoteToolsClient.state
    val extraRemoteState: StateFlow<com.example.core.remotedesktop.ExtraRemoteState> = extraRemoteClient.state
    val steamLinkState: StateFlow<com.example.core.steam.SteamLinkSessionState> = steamLinkClient.state
    private val automationRunner = com.example.core.automation.AutomationRoutineRunner(viewModelScope)
    val automationRunState: StateFlow<com.example.core.automation.AutomationRunState> = automationRunner.state

    private val remoteNetworkTools: RemoteNetworkAndToolsDelegate = RemoteNetworkAndToolsDelegate(
        app = app,
        scope = viewModelScope,
        preferences = preferences,
        settingsProvider = { settings.value },
        adbClient = adbClient,
        shizukuBridge = shizukuBridge,
        deviceLink = deviceLink,
        embeddedTailnetManager = embeddedTailnetManager,
        embeddedWireGuardManager = embeddedWireGuardManager,
        syncthingClient = syncthingClient,
        remoteToolsClient = remoteToolsClient,
        featureModuleManager = featureModuleManager,
        ecosystemLauncher = ecosystemLauncher,
        automationRunner = automationRunner,
        onInstallFeatureModule = { id -> installFeatureModule(id) },
        onSelectRemoteMode = { mode -> selectRemoteMode(mode) },
        onSendHidKeyTap = { usage, mods -> sendHidKeyTapSuspending(usage, mods) },
        logEvent = ::logEvent,
        showBanner = ::showBanner
    )

    private val remoteDesktopClients: RemoteDesktopClientsDelegate = RemoteDesktopClientsDelegate(
        app = app,
        scope = viewModelScope,
        preferences = preferences,
        settingsProvider = { settings.value },
        uiStateProvider = { _uiState.value },
        moonlightSessionClient = moonlightSessionClient,
        vncSessionClient = vncSessionClient,
        freeRdpSessionClient = freeRdpSessionClient,
        extraRemoteClient = extraRemoteClient,
        steamLinkClient = steamLinkClient,
        embeddedTailnetManager = embeddedTailnetManager,
        embeddedWireGuardManager = embeddedWireGuardManager,
        featureModuleManager = featureModuleManager,
        ecosystemLauncher = ecosystemLauncher,
        remoteHostDiscovery = remoteHostDiscovery,
        remoteHostVolumeController = remoteHostVolumeController,
        resolveHomeServerHost = { homeServer.resolveHomeServerHost() },
        onRefreshEnvironment = { refreshEnvironment() },
        onSelectRemoteMode = { mode -> selectRemoteMode(mode) },
        onRemoveStreamMode = { id, isCustom, scopeAll -> removeStreamMode(id, isCustom, scopeAll) },
        onInstallFeatureModule = { id -> installFeatureModule(id) },
        onSetFeatureModuleEnabled = { id, enabled -> setFeatureModuleEnabled(id, enabled) },
        onSetGamepadDsuServerEnabled = { enabled -> gamepadHid.setGamepadDsuServerEnabled(enabled) },
        onOpenBuiltInBrowser = { url, title -> openInBuiltInBrowser(url, title) },
        embeddedStreamWebSessionProvider = { _embeddedStreamWebSession.value },
        onSetEmbeddedStreamWebSession = { session -> _embeddedStreamWebSession.value = session },
        onSyncWidgetRuntimeStatus = { syncWidgetRuntimeStatus() },
        logEvent = ::logEvent,
        showBanner = ::showBanner
    )

    val discoveredRemoteHosts: StateFlow<Map<String, List<com.example.core.network.DiscoveredRemoteHost>>> =
        remoteDesktopClients.discoveredRemoteHosts
    val scanningRemoteServices: StateFlow<Set<String>> =
        remoteDesktopClients.scanningRemoteServices

    private val deskflowAndRemoteInput: DeskflowAndRemoteInputDelegate = DeskflowAndRemoteInputDelegate(
        app = app,
        scope = viewModelScope,
        settingsProvider = { settings.value },
        moonlightSessionClient = moonlightSessionClient,
        freeRdpSessionClient = freeRdpSessionClient,
        vncSessionClient = vncSessionClient,
        extraRemoteClient = extraRemoteClient,
        shizukuBridge = shizukuBridge,
        logEvent = ::logEvent,
        showBanner = ::showBanner
    )

    private val terminalDelegate: DockTerminalDelegate = DockTerminalDelegate(
        app = app,
        scope = viewModelScope,
        preferences = preferences,
        adbClient = adbClient,
        ecosystemLauncher = ecosystemLauncher,
        featureModuleManager = featureModuleManager,
        embeddedTailnetStateProvider = { embeddedTailnetState.value },
        embeddedWireGuardStateProvider = { embeddedWireGuardState.value },
        uiState = _uiState,
        settingsProvider = { settings.value },
        savedDevicesProvider = { savedDevices.value },
        streamTelemetryProvider = { streamTelemetry.value },
        moonlightSessionStateProvider = { moonlightSessionState.value },
        hidStateProvider = { hidState.value },
        linkTransportStateProvider = { linkTransportState.value },
        deviceLinkStateProvider = { deviceLinkState.value },
        deviceLink = deviceLink,
        onResetTargetDisplay = ::resetTargetDisplay,
        onStopStreamSession = ::stopStreamSession,
        onStartStreamSession = ::startStreamSession,
        onSendHidConsumerKey = ::sendHidConsumerKey,
        onSendHidKeyTap = ::sendHidKeyTap,
        onSendHidText = ::sendHidText,
        onSendRemoteKey = ::sendRemoteKey,
        onSendRemoteText = ::sendRemoteText,
        onReleaseAllHidInputs = ::releaseAllHidInputs,
        onSelectRemoteMode = ::selectRemoteMode,
        onUpdateStreamConfig = ::updateStreamConfig,
        onUpdateMoonlightVPlusConfig = ::updateMoonlightVPlusConfig,
        onUpdateSunshineEndpoint = ::updateSunshineEndpoint,
        onUpdateFreeRdpConfig = ::updateFreeRdpConfig,
        onUpdateVncConfig = ::updateVncConfig,
        onUpdateExtraRemoteConfig = ::updateExtraRemoteConfig,
        onLaunchSteamBigPictureEmbedded = ::launchSteamBigPictureEmbedded,
        onProbeOrConnectExtraRemote = ::probeOrConnectExtraRemote,
        onRemoveStreamMode = ::removeStreamMode,
        onSetFeatureModuleEnabled = ::setFeatureModuleEnabled,
        onRestoreHiddenStreamModes = ::restoreHiddenStreamModes,
        onLaunchVncApp = ::launchVncApp,
        onLaunchRdpClient = ::launchRdpClient,
        onLaunchChromeRemoteAppOrBrowser = ::launchChromeRemoteAppOrBrowser,
        onOpenExternalUrl = { url, label -> shortcutsAndMedia.openExternalUrl(url, label) },
        logEvent = ::logEvent,
        showBanner = ::showBanner
    )

    init {
        deviceLink.onProfileConnected = { profile -> fleetTelemetry.maybePromptTelemetryPermission(profile) }
        moonlightSessionClient.motionSnapshotProvider = { gamepadHid.latestMotionSnapshot() }
        deskflowAndRemoteInput.initializeDeskflowListener()
        viewModelScope.launch(Dispatchers.IO) {
            repository.seedBuiltInShortcutsIfNeeded()
            val pin = preferences.ensureAccessPin()
            val savedSettings = preferences.settingsFlow.first()
            webHubBridge.updateAccessToken(pin)
            deviceLink.transportRouter.updateLinkAuthToken(pin)
            deviceLink.transportRouter.securityPolicy.allowDestructiveRemoteCommands = savedSettings.allowDestructiveLinkOps
            app.adbKeyManager.getOrCreateCertificate()
            val fingerprint = app.adbKeyManager.getKeyFingerprintShort()
            val codecs = LowLatencyVideoDecoder.queryHardwareDecoders()
            val installed = ecosystemLauncher.queryInstalledStatus(
                preferredMoonlightPackage = savedSettings.preferredMoonlightPackage,
                preferredVncPackage = savedSettings.vncConfig.preferredAppPackage,
                preferredSyncthingPackage = savedSettings.syncthingConfig.preferredAppPackage
            )
            val net = networkInspector.readSnapshot()
            val journal = displayRecovery.loadJournal()
            val savedSnap = journal.dirtySnapshots().firstOrNull()
                ?: journal.snapshots.values.firstOrNull()
                ?: TargetDisplaySnapshot.deserialize(savedSettings.preConnectDisplaySnapshotRaw)
            val savedTier = ResolutionTier.entries.firstOrNull { it.id == savedSettings.defaultResolutionTierId }
                ?: ResolutionTier.P1080
            val ratioOptions = detectDockDisplayAspectOptions()
            val defaultRatioOption = ratioOptions.firstOrNull { it.isNative } ?: AspectRatioOption.DEFAULT_16_9
            sessionModeProfiles.putAll(savedSettings.modeStreamProfiles)
            val restoredMode = RemoteMode.fromId(savedSettings.lastRemoteModeId)
            val baseConfig = _uiState.value.streamConfig
                .withDisplayGeometry(tier = savedTier, ratioOption = defaultRatioOption)
                .copy(
                    maxFps = savedSettings.defaultMaxFps,
                    scrcpyPort = savedSettings.defaultScrcpyPort,
                    lowLatencyDecoder = savedSettings.lowLatencyDecoder
                )
            val restoredConfig = StreamModeDefaults.resolveConfig(
                mode = restoredMode,
                base = baseConfig,
                modeProfiles = sessionModeProfiles,
                deviceKey = null
            )
            _uiState.update { state ->
                state.copy(
                    adbKeyFingerprint = fingerprint,
                    hardwareDecoders = codecs,
                    installedStatus = installed,
                    networkSnapshot = net,
                    preConnectDisplaySnapshot = savedSnap,
                    aspectRatioOptions = ratioOptions,
                    streamConfig = restoredConfig
                )
            }

            if (savedSettings.autoReconnectAdbOnLaunch && savedSettings.lastConnectedDeviceId > 0L) {
                val devices = repository.devices.first()
                val lastTarget = devices.firstOrNull { it.id == savedSettings.lastConnectedDeviceId }
                if (lastTarget != null && !adbClient.isConnected()) {
                    logEvent("ADB", "Auto-reconnecting to ${lastTarget.name} (${lastTarget.host}:${lastTarget.adbPort})...")
                    connectAdb(lastTarget)
                }
            }

            gamepadHid.initialize(savedSettings)
            val savedDevicesList = repository.devices.first()
            // Ensure all pre-existing ADB targets appear inside unified Saved Devices
            savedDevicesList.forEach { target ->
                runCatching { profileCoordinator.onAdbTargetSaved(target) }
            }
            deviceLink.updateCachedTargets(savedDevicesList)
            deviceLink.transportRouter.agent.isClipboardAllowed = {
                isClipboardAllowedForActiveLinkTarget()
            }
            deviceLink.transportRouter.setHostServerEnabled(savedSettings.linkHostServerEnabled)
            deviceLink.selectTransport(
                com.example.core.link.transports.LinkTransportType.fromId(savedSettings.lastLinkTransportId)
            )
            // Wait for explicit user push-to-search or pull-to-refresh before scanning
        }

        // Observe unexpected ADB drops and retry with exponential backoff
        viewModelScope.launch(Dispatchers.IO) {
            var wasConnected = false
            adbClient.connectionState.collect { state ->
                when (state) {
                    AdbConnectionState.CONNECTED -> {
                        wasConnected = true
                        adbReconnectJob?.cancel()
                        adbReconnectJob = null
                        startLiveTelemetryPolling()
                    }
                    AdbConnectionState.DISCONNECTED -> {
                        stopLiveTelemetryPolling()
                        profileCoordinator.onAdbDisconnected()
                        deviceLink.resetOnDisconnect()
                        if (wasConnected && !userRequestedAdbDisconnect) {
                            val target = lastConnectedDevice
                            if (target != null) {
                                startAdbReconnectBackoff(target)
                            }
                        }
                        wasConnected = false
                    }
                    else -> Unit
                }
            }
        }

        gamepadHid.startObservers()

        // Event-driven Wi-Fi / Ethernet / Tailscale VPN network listener with auto-reconnect trigger
        viewModelScope.launch(Dispatchers.IO) {
            var prevLanIp: String? = null
            var prevTailscaleIp: String? = null
            networkInspector.observeNetworkChanges().collect { snap ->
                val lanRecovered = snap.lanIp != null && snap.lanIp != prevLanIp
                val tsRecovered = snap.tailscaleIp != null && snap.tailscaleIp != prevTailscaleIp
                prevLanIp = snap.lanIp
                prevTailscaleIp = snap.tailscaleIp
                _uiState.update { it.copy(networkSnapshot = snap) }
                deviceLink.onTransportPermissionsUpdated()

                if (lanRecovered || tsRecovered) {
                    val target = lastConnectedDevice
                    if (target != null &&
                        !adbClient.isConnected() &&
                        !userRequestedAdbDisconnect &&
                        settings.value.autoReconnectAdbOnLaunch
                    ) {
                        logEvent("ADB", "Network restored (${snap.activeInterfaceName}) — retrying ${target.host}")
                        startAdbReconnectBackoff(target)
                    }
                }
            }
        }

        homeServer.setPowerBudgetManager(powerBudgetManager)

        // Keep PowerBudgetManager synced with persisted user battery settings
        viewModelScope.launch {
            settings.collect { s ->
                powerBudgetManager.setUserPowerMode(s.batteryPowerMode)
                powerBudgetManager.setPausePollingInBackground(s.pausePollingInBackground)
                powerBudgetManager.setSubsystemOverrides(s.powerSubsystemOverrides)
            }
        }

        // Power-aware network/battery snapshot refresh (pauses in background; event-driven ConnectivityManager handles instant updates)
        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                val power = powerBudgetManager.current()
                delay(power.networkRefreshIntervalMs)
                if (!powerBudgetManager.current().shouldPausePolling) {
                    val snap = networkInspector.readSnapshot()
                    _uiState.update { it.copy(networkSnapshot = snap) }
                }
            }
        }

        // Small-info DockLink telemetry: restore cache, refresh on first open, and poll every 5 minutes
        fleetTelemetry.startPeriodicSync()

        // Unified background session protection: only acquire bounded WakeLock for active streams or active Web Hub clients
        viewModelScope.launch(Dispatchers.IO) {
            var lastServiceSummary: String? = null
            var lastNeedsWakeLock: Boolean? = null
            combine(
                webHubBridge.isWebHubRunning,
                webHubBridge.webHubActivePort,
                webHubBridge.webHubClientCount,
                scrcpyClient.telemetry,
                gamepadHid.hidState,
                moonlightSessionClient.state
            ) { arr ->
                val hubRunning = arr[0] as Boolean
                val hubPort = arr[1] as Int
                val hubClients = arr[2] as Int
                val stream = arr[3] as StreamTelemetry
                val hid = arr[4] as BluetoothHidState
                val moonlight = arr[5] as com.example.core.moonlight.MoonlightSessionState
                val parts = buildList {
                    if (hubRunning) add("Web Hub :$hubPort")
                    if (stream.isStreaming) add("Live ${stream.activeMode.shortLabel}")
                    if (moonlight.isStreaming && moonlight.isBackgroundPlayActive) add("Moonlight BG")
                    val hostName = hid.connectedHostName
                    if (!hostName.isNullOrBlank()) add("BT HID ($hostName)")
                }
                val needsWakeLock = stream.isStreaming ||
                    (moonlight.isStreaming && moonlight.isBackgroundPlayActive) ||
                    (hubRunning && hubClients > 0)
                parts to needsWakeLock
            }.collect { (activeParts, needsWakeLock) ->
                if (activeParts.isNotEmpty()) {
                    val summary = activeParts.joinToString(" • ")
                    if (summary != lastServiceSummary || needsWakeLock != lastNeedsWakeLock) {
                        lastServiceSummary = summary
                        lastNeedsWakeLock = needsWakeLock
                        DockHubForegroundService.startSession(app, summary, needsWakeLock = needsWakeLock)
                    }
                } else if (lastServiceSummary != null) {
                    lastServiceSummary = null
                    lastNeedsWakeLock = null
                    DockHubForegroundService.stop(app)
                }
            }
        }
    }

    fun onAppForegroundChanged(inForeground: Boolean) {
        powerBudgetManager.setAppForeground(inForeground)
        app.linkTransportRouter.onAppForegroundChanged(inForeground)
        if (!inForeground) {
            mdnsDiscovery.stopDiscovery()
        } else {
            refreshEnvironment()
        }
    }

    fun setBatteryPowerMode(mode: BatteryPowerMode) {
        powerBudgetManager.setUserPowerMode(mode)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setBatteryPowerMode(mode)
        }
        showBanner("Power mode: ${mode.label}")
    }

    fun setPausePollingInBackground(enabled: Boolean) {
        powerBudgetManager.setPausePollingInBackground(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setPausePollingInBackground(enabled)
        }
    }

    fun setPowerSubsystemOverrides(overrides: com.example.core.power.PowerSubsystemOverrides) {
        val sanitized = overrides.sanitized()
        powerBudgetManager.setSubsystemOverrides(sanitized)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setPowerSubsystemOverrides(sanitized)
        }
    }

    fun resetPowerSubsystemOverrides() {
        val defaults = com.example.core.power.PowerSubsystemOverrides()
        powerBudgetManager.setSubsystemOverrides(defaults)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setPowerSubsystemOverrides(defaults)
        }
        showBanner("Subsystem polling intervals reset to Automatic")
    }

    // --- Wireless ADB Connection & Reconnect ---

    private suspend fun connectWithDynamicPortRecovery(
        device: TargetDeviceEntity
    ): Pair<TargetDeviceEntity, Result<String>> {
        val initialResult = adbClient.connect(device.host, device.adbPort)
        if (initialResult.isSuccess || userRequestedAdbDisconnect) {
            return device to initialResult
        }

        appendShellOutput("Port ${device.adbPort} unavailable — checking mDNS for updated Wireless Debugging port...")
        val isLoopback = device.host.equals("127.0.0.1", ignoreCase = true) ||
            device.host.equals("localhost", ignoreCase = true)
        val discoveredPort = if (isLoopback) {
            mdnsDiscovery.discoverLocalConnectPort(timeoutMs = 4_000L)
        } else {
            mdnsDiscovery.discoverConnectPortForHost(device.host, timeoutMs = 3_500L)
        }
        if (discoveredPort != null && discoveredPort != device.adbPort) {
            val updated = device.copy(adbPort = discoveredPort)
            val savedId = repository.saveDevice(updated)
            val persisted = if (updated.id == 0L && savedId > 0L) updated.copy(id = savedId) else updated
            lastConnectedDevice = persisted
            _uiState.update { state ->
                if (state.selectedDevice?.host == persisted.host) {
                    state.copy(selectedDevice = persisted)
                } else {
                    state
                }
            }
            logEvent("ADB", "Auto-updated Wireless Debugging port for ${persisted.host}: ${device.adbPort} -> $discoveredPort")
            appendShellOutput("mDNS found rotated port $discoveredPort — reconnecting...")
            val retryResult = adbClient.connect(persisted.host, discoveredPort)
            return persisted to retryResult
        }

        return device to initialResult
    }

    private fun startAdbReconnectBackoff(device: TargetDeviceEntity) {
        if (adbReconnectJob?.isActive == true) return
        adbReconnectJob = viewModelScope.launch(Dispatchers.IO) {
            var activeTarget = device
            val delaysMs = listOf(1_500L, 3_000L, 6_000L)
            for ((idx, waitMs) in delaysMs.withIndex()) {
                if (userRequestedAdbDisconnect || adbClient.isConnected()) return@launch
                appendShellOutput("ADB connection dropped — reconnecting (${idx + 1}/${delaysMs.size})...")
                delay(waitMs)
                if (userRequestedAdbDisconnect || adbClient.isConnected()) return@launch
                val (resolvedTarget, res) = connectWithDynamicPortRecovery(activeTarget)
                activeTarget = resolvedTarget
                if (res.isSuccess) {
                    val endpoint = "${activeTarget.host}:${activeTarget.adbPort}"
                    logEvent("ADB", "Auto-reconnected to $endpoint")
                    appendShellOutput("Reconnected to $endpoint")
                    val telemetry = adbClient.fetchDeviceTelemetry()
                    _uiState.update { it.copy(deviceTelemetry = telemetry) }
                    val curSettings = preferences.settingsFlow.first()
                    displayRecovery.onAdbConnected(endpoint, autoRestore = curSettings.autoRestoreOnReconnect)
                    return@launch
                }
            }
            if (!userRequestedAdbDisconnect && !adbClient.isConnected()) {
                logEvent("ADB", "Auto-reconnect to ${activeTarget.host}:${activeTarget.adbPort} failed after ${delaysMs.size} attempts")
                showBanner("ADB connection lost — tap Connect to retry")
            }
        }
    }

    fun refreshEnvironment() {
        viewModelScope.launch(Dispatchers.IO) {
            val s = settings.value
            val snap = networkInspector.readSnapshot()
            val installed = ecosystemLauncher.queryInstalledStatus(
                preferredMoonlightPackage = s.preferredMoonlightPackage,
                preferredVncPackage = s.vncConfig.preferredAppPackage,
                preferredSyncthingPackage = s.syncthingConfig.preferredAppPackage
            )
            _uiState.update { it.copy(networkSnapshot = snap, installedStatus = installed) }
        }
    }

    fun selectRemoteMode(mode: RemoteMode) {
        val prev = _uiState.value.streamConfig
        if (prev.mode == mode && _uiState.value.activeCustomModeId == null) return

        _embeddedStreamWebSession.value?.let { activeWeb ->
            if (activeWeb.mode != mode) {
                _embeddedStreamWebSession.value = null
            }
        }
        val activeKey = currentActiveDeviceKey()
        val outgoingProfile = DeviceStreamProfile.fromConfig(prev)
        sessionModeProfiles[prev.mode.id] = outgoingProfile
        if (!activeKey.isNullOrBlank()) {
            sessionModeProfiles["$activeKey#${prev.mode.id}"] = outgoingProfile
        }

        val mergedProfiles = settings.value.modeStreamProfiles + sessionModeProfiles
        val nextConfig = StreamModeDefaults.resolveConfig(
            mode = mode,
            base = prev,
            modeProfiles = mergedProfiles,
            deviceKey = activeKey
        )
        _uiState.update { it.copy(streamConfig = nextConfig, activeCustomModeId = null) }
        logEvent("SCRCPY", "Switched to ${mode.title} (${nextConfig.width}x${nextConfig.height} @ ${StreamConfig.formatFpsLabel(nextConfig.maxFps)})")

        val extraProto = mode.toExtraRemoteProtocolOrNull()
        viewModelScope.launch(Dispatchers.IO) {
            preferences.saveModeStreamProfile(prev.mode.id, outgoingProfile, activeKey)
            preferences.setLastRemoteModeId(mode.id)
            if (extraProto != null && settings.value.extraRemoteConfig.protocol != extraProto) {
                preferences.setExtraRemoteConfig(settings.value.extraRemoteConfig.copy(protocol = extraProto))
            }
        }
        if (mode == RemoteMode.GAME_MODE && adbClient.isConnected() && _uiState.value.targetApps.isEmpty()) {
            loadTargetApps()
        }
        syncVideoSurfaceForMode(mode, activeVideoSurface)
    }

    private fun startLiveTelemetryPolling() {
        if (liveTelemetryJob?.isActive == true) return
        liveTelemetryJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive && adbClient.isConnected()) {
                val power = powerBudgetManager.current()
                if (!power.shouldPausePolling) {
                    val snap = adbClient.fetchDeviceTelemetry()
                    if (adbClient.isConnected()) {
                        _uiState.update { it.copy(deviceTelemetry = snap) }
                    }
                }
                delay(if (power.shouldPausePolling) 15_000L else power.adbTelemetryIntervalMs)
            }
        }
    }

    private fun stopLiveTelemetryPolling() {
        liveTelemetryJob?.cancel()
        liveTelemetryJob = null
        _uiState.update { it.copy(deviceTelemetry = DeviceTelemetry()) }
    }

    fun refreshShizukuStatus() {
        shizukuBridge.refreshStatus()
        moonlightHostServer.refreshInputBackend()
    }

    fun requestShizukuPermission() {
        val requested = shizukuBridge.requestPermission()
        val st = shizukuBridge.status.value
        moonlightHostServer.refreshInputBackend()
        when {
            st.isReady -> showBanner("Privileged bridge ready (${st.activeBackendLabel})")
            !st.isInstalled -> showBanner("Use Local ADB (127.0.0.1) below or install external Shizuku")
            !st.isBinderAlive -> showBanner("Start external Shizuku permission service or connect Local ADB below")
            requested -> logEvent("ADB", "Requested external Shizuku runtime permission")
        }
    }

    fun pairEmbeddedLocalAdb(pairingPort: Int, pairingCode: String) {
        viewModelScope.launch {
            val res = shizukuBridge.pairEmbeddedLocalAdb(pairingPort, pairingCode)
            res.fold(
                onSuccess = {
                    logEvent("SHIZUKU", "Paired embedded local ADB on 127.0.0.1:$pairingPort")
                    showBanner("Local ADB paired — now enter the Wireless Debugging connect port")
                },
                onFailure = {
                    showBanner("Failed to pair (ADB)")
                }
            )
        }
    }

    fun connectEmbeddedLocalAdb(connectPort: Int) {
        viewModelScope.launch {
            val res = shizukuBridge.connectEmbeddedLocalAdb(connectPort)
            moonlightHostServer.refreshInputBackend()
            res.fold(
                onSuccess = {
                    logEvent("SHIZUKU", "Embedded local ADB active on 127.0.0.1:$connectPort")
                    showBanner("Local ADB active on 127.0.0.1:$connectPort")
                },
                onFailure = {
                    showBanner("Failed to connect (ADB)")
                }
            )
        }
    }

    fun disconnectEmbeddedLocalAdb() {
        shizukuBridge.disconnectEmbeddedLocalAdb()
        moonlightHostServer.refreshInputBackend()
        showBanner("Local ADB disconnected")
    }

    fun autoConnectEmbeddedLocalAdb() {
        viewModelScope.launch(Dispatchers.IO) {
            shizukuBridge.setEmbeddedAdbBusy(true, error = null)
            showBanner("Scanning for local Wireless Debugging port…")
            val discoveredPort = mdnsDiscovery.discoverLocalConnectPort(timeoutMs = 4_000L)
            val candidatePorts = buildList {
                if (discoveredPort != null && discoveredPort in 1..65535) add(discoveredPort)
                if (5555 !in this) add(5555)
            }
            for (port in candidatePorts) {
                val res = shizukuBridge.connectEmbeddedLocalAdb(port)
                if (res.isSuccess) {
                    moonlightHostServer.refreshInputBackend()
                    logEvent("SHIZUKU", "Auto-connected local ADB on 127.0.0.1:$port")
                    showBanner("Local ADB connected on 127.0.0.1:$port")
                    return@launch
                }
            }
            val msg = "No local Wireless Debugging port found — enable Wireless Debugging (and pair once if new)."
            shizukuBridge.setEmbeddedAdbBusy(false, error = msg)
            showBanner(msg)
        }
    }

    fun selectEmbeddedLocalAdbDevice() {
        val cfg = _uiState.value.streamConfig
        if (cfg.mode != RemoteMode.VIRTUAL_DISPLAY && cfg.mode != RemoteMode.GAME_MODE) {
            selectRemoteMode(RemoteMode.VIRTUAL_DISPLAY)
        }
        viewModelScope.launch(Dispatchers.IO) {
            val existingEp = shizukuBridge.status.value
                .takeIf { it.embeddedAdbConnected }
                ?.embeddedAdbEndpoint
                .orEmpty()
            val resolvedPort = if (existingEp.isNotBlank()) {
                existingEp.substringAfterLast(":").toIntOrNull() ?: 5555
            } else {
                showBanner("Finding local Wireless Debugging port…")
                mdnsDiscovery.discoverLocalConnectPort(timeoutMs = 4_000L) ?: 5555
            }
            connectAdb(
                TargetDeviceEntity(
                    name = "This Device (Local ADB)",
                    host = "127.0.0.1",
                    adbPort = resolvedPort,
                    scrcpyPort = cfg.scrcpyPort
                )
            )
        }
    }

    suspend fun runLocalAdbShell(command: String): Result<String> {
        val res = shizukuBridge.runShell(command)
        if (res.isSuccess) logEvent("LOCAL_ADB", "shell: ${command.take(90)}")
        return res
    }

    suspend fun runRemoteAdbShell(command: String): Result<String> {
        if (!adbClient.isConnected()) {
            return Result.failure(IllegalStateException("Remote ADB is not connected"))
        }
        val res = adbClient.shell(command)
        if (res.isSuccess) logEvent("REMOTE_ADB", "shell: ${command.take(90)}")
        return res
    }

    fun updateMoonlightHostConfig(transform: (com.example.core.moonlight.MoonlightHostConfig) -> com.example.core.moonlight.MoonlightHostConfig) {
        moonlightHostServer.updateConfig(transform)
    }

    fun rotateMoonlightHostPin() {
        val pin = moonlightHostServer.rotatePin()
        showBanner("Moonlight Host PIN rotated: $pin")
    }

    fun submitMoonlightHostPin(pin: String, clientName: String = "") {
        val accepted = moonlightHostServer.submitPairingPin(pin, clientName)
        if (accepted) {
            logEvent("MOONLIGHT_HOST", "Submitted pairing PIN for Moonlight client")
            moonlightHostServer.state.value.pairingFeedback?.let { showBanner(it) }
        } else {
            showBanner("Enter a 4-digit PIN from Moonlight")
        }
    }

    fun cancelMoonlightHostPairing() {
        moonlightHostServer.cancelPendingPairing()
        showBanner("Moonlight Host pairing cancelled")
    }

    fun unpairMoonlightHostClient(uniqueId: String) {
        moonlightHostServer.unpairClient(uniqueId)
        logEvent("MOONLIGHT_HOST", "Unpaired Moonlight client $uniqueId")
        showBanner("Unpaired Moonlight client")
    }

    fun unpairAllMoonlightHostClients() {
        moonlightHostServer.unpairAllClients()
        logEvent("MOONLIGHT_HOST", "Cleared all paired Moonlight clients")
        showBanner("All Moonlight clients unpaired")
    }

    fun startMoonlightHost(resultCode: Int, data: android.content.Intent) {
        com.example.core.moonlight.MoonlightHostForegroundService.start(app, resultCode, data)
        logEvent("MOONLIGHT_HOST", "Starting embedded Sunshine/Moonlight Host")
        showBanner("Moonlight Host starting…")
    }

    fun stopMoonlightHost() {
        com.example.core.moonlight.MoonlightHostForegroundService.stop(app)
        moonlightHostServer.stop()
        logEvent("MOONLIGHT_HOST", "Stopped embedded Sunshine/Moonlight Host")
        showBanner("Moonlight Host stopped")
    }

    fun startWifiAudioReceiver(config: com.example.core.link.WifiAudioConfig) {
        if (remoteSndcpyAudioState.value.isActive || remoteSndcpyAudioState.value.isStarting) {
            remoteSndcpyAudioReceiver.stop(silent = true)
        }
        com.example.core.link.WifiAudioForegroundService.startReceiver(app, config)
        logEvent("WIFI_AUDIO", "Listening on UDP :${config.port}")
        showBanner("Wi-Fi Audio receiver listening on :${config.port}")
    }

    fun startWifiAudioMicSender(config: com.example.core.link.WifiAudioConfig) {
        com.example.core.link.WifiAudioForegroundService.startMicSender(app, config)
        logEvent("WIFI_AUDIO", "Sending microphone → ${config.targetHost}:${config.port}")
    }

    fun startWifiAudioSystemSender(
        resultCode: Int,
        data: android.content.Intent,
        config: com.example.core.link.WifiAudioConfig
    ) {
        com.example.core.link.WifiAudioForegroundService.start(app, resultCode, data, config)
        logEvent("WIFI_AUDIO", "Sending system audio → ${config.targetHost}:${config.port}")
        showBanner("Wi-Fi Audio streaming to ${config.targetHost}:${config.port}")
    }

    fun stopWifiAudio() {
        com.example.core.link.WifiAudioForegroundService.stop(app)
        wifiAudioBridge.stop()
        logEvent("WIFI_AUDIO", "Wi-Fi Audio stopped")
    }

    fun setWifiAudioMuted(muted: Boolean) = wifiAudioBridge.setMuted(muted)

    fun setWifiAudioGain(gainPct: Int) = wifiAudioBridge.setGainPct(gainPct)

    fun setWifiAudioDelay(delayMs: Int) = wifiAudioBridge.setDelayMs(delayMs)

    fun refreshWifiAudioIp() = wifiAudioBridge.refreshLocalIp()

    fun startConnectedDeviceSoundToHere(targetLabelOverride: String = "") {
        if (wifiAudioState.value.isActive || wifiAudioState.value.isStarting) {
            stopWifiAudio()
        }
        val peer = linkTransportState.value.connectedPeer
        val resolvedLabel = targetLabelOverride.trim()
            .ifBlank { peer?.name?.trim().orEmpty() }
            .ifBlank { _uiState.value.selectedDevice?.name?.trim().orEmpty() }
            .ifBlank { adbClient.connectedEndpoint.value?.substringBefore(':').orEmpty() }
            .ifBlank { "Connected device" }

        remoteSndcpyAudioReceiver.start(
            targetLabel = resolvedLabel,
            autoHideWhenIdle = sndcpyRemoteStatus.value.autoHideWhenIdle,
            ensureAdbConnected = {
                if (adbClient.isConnected()) {
                    Result.success(Unit)
                } else {
                    val peerHost = peer?.address?.substringBefore(':')?.trim().orEmpty()
                    val isIpv4OrHost = peerHost.isNotBlank() &&
                        peerHost.contains('.') &&
                        !Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$").matches(peerHost)
                    val devices = savedDevices.value
                    val candidate = when {
                        isIpv4OrHost -> devices.firstOrNull { it.host.equals(peerHost, ignoreCase = true) }
                            ?: TargetDeviceEntity(
                                name = resolvedLabel,
                                host = peerHost,
                                adbPort = 5555,
                                scrcpyPort = 27183
                            )
                        _uiState.value.selectedDevice != null -> _uiState.value.selectedDevice
                        else -> devices.firstOrNull { it.name.equals(resolvedLabel, ignoreCase = true) }
                    }
                    if (candidate == null) {
                        Result.failure(
                            IllegalStateException("Connect Wireless ADB to $resolvedLabel to route its sound here")
                        )
                    } else {
                        userRequestedAdbDisconnect = false
                        val (_, res) = connectWithDynamicPortRecovery(candidate)
                        if (res.isSuccess && adbClient.isConnected()) {
                            Result.success(Unit)
                        } else {
                            Result.failure(
                                IllegalStateException(
                                    "Could not connect Wireless ADB to ${candidate.host} — enable Wireless Debugging on $resolvedLabel or pair in Dock"
                                )
                            )
                        }
                    }
                }
            },
            onRemoteSndcpyInstalled = { _, _ ->
                refreshRemoteSndcpyStatus()
            }
        )
    }

    fun stopConnectedDeviceSoundToHere() {
        remoteSndcpyAudioReceiver.stop()
    }

    fun setRemoteSndcpyMuted(muted: Boolean) = remoteSndcpyAudioReceiver.setMuted(muted)

    fun setRemoteSndcpyGain(gainPct: Int) = remoteSndcpyAudioReceiver.setGainPct(gainPct)

    fun setRemoteSndcpyDelay(delayMs: Int) = remoteSndcpyAudioReceiver.setDelayMs(delayMs)

    fun selectLinkAudioOutput(route: com.example.core.link.AudioOutputRoute) {
        if (remoteSndcpyAudioState.value.isActive || remoteSndcpyAudioState.value.isStarting) {
            remoteSndcpyAudioReceiver.stop(silent = true)
        }
        deviceLink.selectAudioOutput(route)
    }

    private fun currentActiveDeviceKey(): String? =
        adbClient.connectedEndpoint.value
            ?: _uiState.value.selectedDevice?.let { "${it.host}:${it.adbPort}" }

    fun updateStreamConfig(transform: (StreamConfig) -> StreamConfig) {
        val prev = _uiState.value.streamConfig
        val next = transform(prev)
        _uiState.update { it.copy(streamConfig = next) }

        val activeKey = currentActiveDeviceKey()
        val nextProfile = DeviceStreamProfile.fromConfig(next)
        sessionModeProfiles[next.mode.id] = nextProfile
        if (!activeKey.isNullOrBlank()) {
            sessionModeProfiles["$activeKey#${next.mode.id}"] = nextProfile
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (next.isCustomResolution &&
                (!prev.isCustomResolution || next.width != prev.width || next.height != prev.height)
            ) {
                preferences.setLastCustomResolution(next.width, next.height)
            }
            if (next.aspectRatioOption.isCustom && !next.isCustomResolution &&
                (!prev.aspectRatioOption.isCustom ||
                    next.aspectRatioOption.widthRatio != prev.aspectRatioOption.widthRatio ||
                    next.aspectRatioOption.heightRatio != prev.aspectRatioOption.heightRatio)
            ) {
                preferences.setLastCustomRatio(
                    next.aspectRatioOption.widthRatio.toFloat(),
                    next.aspectRatioOption.heightRatio.toFloat()
                )
            }
            preferences.saveModeStreamProfile(next.mode.id, nextProfile, activeKey)
            if (next.mode != prev.mode) {
                preferences.setLastRemoteModeId(next.mode.id)
            }
            if (!activeKey.isNullOrBlank()) {
                preferences.saveDeviceStreamProfile(activeKey, nextProfile)
            }
            profileCoordinator.onStreamConfigChanged(next, activeKey)
        }
    }

    fun applyLiveStreamConfigChange(transform: (StreamConfig) -> StreamConfig) {
        updateStreamConfig(transform)
        if (scrcpyClient.telemetry.value.isStreaming) {
            reconnectStream()
        }
    }

    fun resetActiveDeviceStreamProfile() {
        val key = currentActiveDeviceKey() ?: return
        resetDeviceStreamProfile(key)
    }

    fun resetDeviceStreamProfile(endpointKey: String) {
        val cleanKey = endpointKey.trim()
        if (cleanKey.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            preferences.removeDeviceStreamProfile(cleanKey)
            val host = cleanKey.substringBefore(":")
            val port = cleanKey.substringAfter(":", "5555").toIntOrNull() ?: 5555
            val matchedProfile = DeviceProfileMatcher.findForAdb(
                profiles = preferences.settingsFlow.first().savedDeviceProfiles,
                host = host,
                port = port
            )
            if (matchedProfile != null) {
                profileCoordinator.resetProfileSettings(matchedProfile.profileId)
            }
            val prefix = "$cleanKey#"
            sessionModeProfiles.keys.removeAll { it.startsWith(prefix) }
            if (currentActiveDeviceKey() == cleanKey) {
                val savedSettings = preferences.settingsFlow.first()
                val savedTier = ResolutionTier.entries.firstOrNull { it.id == savedSettings.defaultResolutionTierId }
                    ?: ResolutionTier.P1080
                val defaultRatio = _uiState.value.aspectRatioOptions.firstOrNull { it.isNative }
                    ?: AspectRatioOption.DEFAULT_16_9
                _uiState.update { state ->
                    state.copy(
                        streamConfig = StreamConfig()
                            .withDisplayGeometry(tier = savedTier, ratioOption = defaultRatio)
                            .copy(
                                maxFps = savedSettings.defaultMaxFps,
                                scrcpyPort = state.selectedDevice?.scrcpyPort ?: savedSettings.defaultScrcpyPort,
                                lowLatencyDecoder = savedSettings.lowLatencyDecoder
                            )
                    )
                }
            }
            logEvent("SCRCPY", "Reset saved stream profile for $cleanKey")
            showBanner("Reset stream profile for $cleanKey")
        }
    }

    fun startInputPassthrough() {
        val targetHost = _uiState.value.selectedDevice?.host
            ?: adbClient.connectedEndpoint.value?.substringBefore(":")
            ?: ""
        if (targetHost.isBlank() || !adbClient.isConnected()) {
            showBanner("Connect Wireless ADB target on Dock tab first")
            return
        }
        val cfg = _uiState.value.streamConfig
        scrcpyClient.startInputPassthrough(
            host = targetHost,
            subset = cfg.inputSubset,
            cursorMode = cfg.cursorMode
        ) { msg ->
            logEvent("SCRCPY", msg)
        }
        showBanner("Sharing ${cfg.inputSubset.label} to $targetHost")
    }

    fun toggleMdnsDiscovery() {
        if (mdnsDiscovery.isScanning.value) {
            mdnsDiscovery.stopDiscovery()
            logEvent("ADB", "Stopped mDNS Wireless Debugging scan")
        } else {
            mdnsDiscovery.startDiscovery()
            logEvent("ADB", "Scanning LAN for _adb-tls-pairing & _adb-tls-connect...")
        }
    }

    fun pairWirelessDevice(host: String, pairingPort: Int, pairingCode: String) {
        val cleanHost = host.trim()
        val cleanCode = pairingCode.filter(Char::isDigit)
        if (cleanHost.isBlank() || pairingPort !in 1..65535 || cleanCode.length < 6) {
            _uiState.update { it.copy(pairingStatusMessage = "Enter valid IP, pairing port, and 6-digit code.") }
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(
                    isPairing = true,
                    pairingSucceeded = false,
                    pairingStatusMessage = "Performing TLS 1.3 + SPAKE2 pairing with $cleanHost:$pairingPort..."
                )
            }
            logEvent("ADB", "Pairing with $cleanHost:$pairingPort...")
            appendShellOutput("$ adb pair $cleanHost:$pairingPort ******")

            val result = adbPairingClient.pair(cleanHost, pairingPort, cleanCode)
            result.onSuccess { peerId ->
                logEvent("ADB", "Paired successfully with $cleanHost ($peerId)")
                appendShellOutput("Successfully paired to $cleanHost:$pairingPort [$peerId]")

                val discoveredConnect = discoveredServices.value
                    .firstOrNull { !it.isPairingService && it.host == cleanHost }
                var autoSavedDevice: TargetDeviceEntity? = null
                if (discoveredConnect != null) {
                    val entity = TargetDeviceEntity(
                        name = discoveredConnect.serviceName.ifBlank { "Paired ($cleanHost)" },
                        host = cleanHost,
                        adbPort = discoveredConnect.port.coerceIn(1, 65535),
                        scrcpyPort = _uiState.value.streamConfig.scrcpyPort.coerceIn(1, 65535),
                        preferredMode = _uiState.value.streamConfig.mode.id,
                        isTailscale = networkInspector.isTailscaleAddress(cleanHost)
                    )
                    val savedId = repository.saveDevice(entity)
                    autoSavedDevice = entity.copy(id = savedId)
                    _uiState.update { it.copy(selectedDevice = autoSavedDevice) }
                    logEvent("ADB", "Saved paired device ${autoSavedDevice.name} ($cleanHost:${discoveredConnect.port})")
                }

                _uiState.update {
                    it.copy(
                        isPairing = false,
                        pairingSucceeded = true,
                        pairingStatusMessage = if (discoveredConnect != null) {
                            "Paired! Auto-connecting to port ${discoveredConnect.port}..."
                        } else {
                            "Paired with $cleanHost! Now connect using the main Wireless Debugging port shown on your target device."
                        }
                    )
                }
                showBanner(if (autoSavedDevice != null) "Paired! Auto-connecting..." else "Wireless Debugging paired!")
                if (autoSavedDevice != null) {
                    connectAdb(autoSavedDevice)
                }
            }.onFailure { err ->
                val msg = err.message ?: "Pairing failed"
                logEvent("ADB", "Pairing failed: $msg")
                appendShellOutput("pair error: $msg")
                _uiState.update {
                    it.copy(
                        isPairing = false,
                        pairingSucceeded = false,
                        pairingStatusMessage = msg
                    )
                }
            }
        }
    }

    fun clearPairingFeedback() {
        _uiState.update { it.copy(pairingStatusMessage = null, pairingSucceeded = false) }
    }

    fun addOrUpdateDevice(name: String, host: String, adbPort: Int, scrcpyPort: Int) {
        val cleanHost = host.trim()
        if (cleanHost.isBlank()) return
        val cleanName = name.trim().ifBlank { cleanHost }
        val isTailscale = networkInspector.isTailscaleAddress(cleanHost)
        viewModelScope.launch(Dispatchers.IO) {
            val entity = TargetDeviceEntity(
                name = cleanName,
                host = cleanHost,
                adbPort = adbPort.coerceIn(1, 65535),
                scrcpyPort = scrcpyPort.coerceIn(1, 65535),
                preferredMode = _uiState.value.streamConfig.mode.id,
                isTailscale = isTailscale
            )
            val id = repository.saveDevice(entity)
            val saved = entity.copy(id = id)
            val coordinated = profileCoordinator.onAdbTargetSaved(saved)
            val finalEntity = saved.copy(name = coordinated.displayName)
            _uiState.update { it.copy(selectedDevice = finalEntity) }
            logEvent("ADB", "Saved device ${finalEntity.name} ($cleanHost:$adbPort)")
        }
    }

    fun importDiscoveredService(service: DiscoveredAdbService, friendlyName: String? = null) {
        val chosenName = friendlyName?.trim()?.takeIf { it.isNotBlank() }
            ?: service.serviceName.ifBlank { "Wi-Fi ADB (${service.host})" }
        addOrUpdateDevice(
            name = chosenName,
            host = service.host,
            adbPort = service.port,
            scrcpyPort = _uiState.value.streamConfig.scrcpyPort
        )
    }

    fun renameDevice(id: Long, newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.renameDevice(id, cleanName)
            profileCoordinator.onAdbTargetRenamed(id, cleanName)
            _uiState.update { state ->
                if (state.selectedDevice?.id == id) {
                    state.copy(selectedDevice = state.selectedDevice.copy(name = cleanName))
                } else {
                    state
                }
            }
            logEvent("ADB", "Renamed device #$id to $cleanName")
        }
    }

    fun deleteDevice(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteDevice(id)
            profileCoordinator.onAdbTargetDeleted(id)
            _uiState.update { state ->
                if (state.selectedDevice?.id == id) state.copy(selectedDevice = null) else state
            }
        }
    }

    fun connectSavedDeviceProfile(profile: SavedDeviceProfile) {
        val host = profile.adbHost.trim()
        if (host.isBlank()) {
            showBanner("No ADB address saved for ${profile.displayName}")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val existingDevices = repository.devices.first()
            val matched = existingDevices.firstOrNull { it.id == profile.adbTargetId && profile.adbTargetId > 0L }
                ?: existingDevices.firstOrNull { it.host == host && it.adbPort == profile.adbPort }
            val target = matched ?: run {
                val entity = TargetDeviceEntity(
                    name = profile.displayName,
                    host = host,
                    adbPort = profile.adbPort.coerceIn(1, 65535),
                    scrcpyPort = profile.scrcpyPort.coerceIn(1, 65535),
                    preferredMode = profile.streamProfile?.modeId ?: _uiState.value.streamConfig.mode.id,
                    isTailscale = networkInspector.isTailscaleAddress(host)
                )
                val newId = repository.saveDevice(entity)
                entity.copy(id = newId).also { profileCoordinator.onAdbTargetSaved(it) }
            }
            connectAdb(target)
        }
    }

    fun connectAdb(device: TargetDeviceEntity) {
        userRequestedAdbDisconnect = false
        lastConnectedDevice = device
        adbReconnectJob?.cancel()
        adbReconnectJob = null
        _uiState.update {
            it.copy(
                selectedDevice = device,
                streamConfig = it.streamConfig.copy(scrcpyPort = device.scrcpyPort)
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            logEvent("ADB", "Connecting to ${device.host}:${device.adbPort}...")
            appendShellOutput("$ adb connect ${device.host}:${device.adbPort}")
            val (resolvedDevice, result) = connectWithDynamicPortRecovery(device)
            result.onSuccess { banner ->
                val endpoint = "${resolvedDevice.host}:${resolvedDevice.adbPort}"
                repository.markDeviceConnected(resolvedDevice.id)
                preferences.setLastConnectedDeviceId(resolvedDevice.id)
                logEvent("ADB", "Connected to $endpoint")
                appendShellOutput("connected to $endpoint ($banner)")
                val telemetry = adbClient.fetchDeviceTelemetry()
                _uiState.update { it.copy(deviceTelemetry = telemetry) }
                val summary = telemetry.deviceSummary()
                val scrcpyStatus = if (telemetry.hasScrcpyServer) {
                    "scrcpy-server ready (${telemetry.scrcpyServerPath})"
                } else {
                    "bundled scrcpy-server + sndcpy ready"
                }
                if (summary.isNotBlank()) {
                    logEvent("ADB", "Detected: $summary • $scrcpyStatus")
                    appendShellOutput("device: $summary | $scrcpyStatus")
                }

                val (recognizedProfile, restoredFromIdentity) = profileCoordinator.onAdbDeviceConnected(
                    device = resolvedDevice,
                    telemetry = telemetry,
                    currentConfig = _uiState.value.streamConfig
                )
                fleetTelemetry.maybePromptTelemetryPermission(recognizedProfile)
                recognizedProfile.modeStreamProfiles.forEach { (modeId, prof) ->
                    sessionModeProfiles["$endpoint#$modeId"] = prof
                }

                val currentSettings = preferences.settingsFlow.first()
                val deviceProfile = currentSettings.deviceStreamProfiles[endpoint]
                val effectiveConfig = restoredFromIdentity ?: deviceProfile?.applyTo(_uiState.value.streamConfig)
                if (effectiveConfig != null) {
                    _uiState.update { state ->
                        state.copy(streamConfig = effectiveConfig)
                    }
                    logEvent("SCRCPY", "Applied remembered stream profile for ${recognizedProfile.displayName} ($endpoint)")
                    val detail = summary.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                    showBanner("Connected: ${recognizedProfile.displayName}$detail")
                } else if (summary.isNotBlank()) {
                    showBanner("Connected: $summary")
                }
                if (!bluetoothHidController.isConnected() && recognizedProfile.hasControllerProfile) {
                    gamepadHid.applyControllerProfileToSettings(recognizedProfile)
                }

                startLiveTelemetryPolling()
                displayRecovery.onAdbConnected(endpoint, autoRestore = currentSettings.autoRestoreOnReconnect)

                if (_uiState.value.streamConfig.mode == RemoteMode.GAME_MODE) {
                    loadTargetApps()
                }
            }.onFailure { err ->
                val msg = err.message ?: "Connection failed"
                logEvent("ADB", "Connection failed: $msg")
                appendShellOutput("error: $msg")
            }
        }
    }

    fun disconnectAdb() {
        userRequestedAdbDisconnect = true
        adbReconnectJob?.cancel()
        adbReconnectJob = null
        val disconnectingEndpoint = adbClient.connectedEndpoint.value
        val disconnectingHost = _uiState.value.selectedDevice?.host
        val wasLocalAdb = (disconnectingEndpoint != null &&
            LocalDeviceIdentity.isLocalHost(disconnectingEndpoint, emptySet())) ||
            (disconnectingHost != null &&
                LocalDeviceIdentity.isLocalHost(disconnectingHost, emptySet()))
        lastConnectedDevice = null
        if (_shareInputState.value.target == ShareInputTarget.ADB_UHID && _shareInputState.value.selectedPadId != null) {
            _shareInputState.update { it.copy(selectedPadId = null, isRoutingActive = false) }
            physicalPads?.route(null, null)
        }
        scrcpyClient.stopSession()
        remoteSndcpyAudioReceiver.stop(silent = true)
        viewModelScope.launch(Dispatchers.IO) {
            val shouldRestore = settings.value.restoreOnIntentionalDisconnect &&
                adbClient.isConnected() &&
                (displayRecovery.hasPendingDirtyDisplay(settings.value) || _uiState.value.preConnectDisplaySnapshot != null)

            if (shouldRestore) {
                appendShellOutput("Restoring target screen settings before disconnect...")
                withTimeoutOrNull(8_000L) {
                    displayRecovery.restoreDisplay(
                        reason = "ADB disconnect",
                        refreshTelemetryAfter = false,
                        showUserBanner = true,
                        restorePowerState = settings.value.restoreOriginalPowerState
                    )
                }
            }

            adbClient.disconnect()
            if (wasLocalAdb) {
                shizukuBridge.disconnectEmbeddedLocalAdb()
                moonlightHostServer.refreshInputBackend()
            }
            stopLiveTelemetryPolling()
            displayRecovery.clearSessionDirtyFlag()
            _uiState.update {
                it.copy(
                    selectedDevice = null,
                    deviceTelemetry = DeviceTelemetry(),
                    targetApps = emptyList()
                )
            }
            logEvent("ADB", "Disconnected active ADB session")
            appendShellOutput("disconnected.")
        }
    }

    fun loadTargetApps() = remoteInstall.loadTargetApps()

    fun launchGameApp(appEntry: TargetAppEntry) {
        updateStreamConfig { it.copy(mode = RemoteMode.GAME_MODE, launchAppPackage = appEntry.packageName) }
        viewModelScope.launch(Dispatchers.IO) {
            if (adbClient.isConnected()) {
                adbClient.launchTargetApp(appEntry.packageName)
                    .onSuccess {
                        logEvent("SCRCPY", "Launched ${appEntry.label} (${appEntry.packageName})")
                        showBanner("Launched ${appEntry.label}")
                    }
                    .onFailure { showBanner("Failed to launch ${appEntry.label}") }
            }
        }
    }

    fun togglePinTargetApp(entry: TargetAppEntry) {
        val endpoint = adbClient.connectedEndpoint.value
            ?: _uiState.value.selectedDevice?.let { "${it.host}:${it.adbPort}" }
            ?: run {
                showBanner("Connect a device first to pin apps")
                return
            }
        val host = endpoint.substringBefore(":")
        val port = endpoint.substringAfter(":", "5555").toIntOrNull() ?: 5555
        val devName = savedDevices.value.firstOrNull { it.host == host && it.adbPort == port }?.name
            ?: _uiState.value.selectedDevice?.name
            ?: host
        val pinned = PinnedRemoteApp(
            packageName = entry.packageName,
            label = entry.label,
            deviceName = devName,
            deviceHost = host,
            adbPort = port,
            category = entry.category.name
        )
        viewModelScope.launch(Dispatchers.IO) {
            val wasPinned = settings.value.pinnedRemoteApps.any { it.uniqueKey == pinned.uniqueKey }
            preferences.togglePinnedRemoteApp(pinned)
            showBanner(if (wasPinned) "Unpinned ${entry.label}" else "Pinned ${entry.label} to Dock")
        }
    }

    fun unpinRemoteApp(appEntry: PinnedRemoteApp) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.removePinnedRemoteApp(appEntry.uniqueKey)
            showBanner("Unpinned ${appEntry.label}")
        }
    }

    fun renamePinnedRemoteApp(appEntry: PinnedRemoteApp, newLabel: String) {
        val clean = newLabel.trim().take(32)
        if (clean.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            preferences.renamePinnedRemoteApp(appEntry.uniqueKey, clean)
            logEvent("SHORTCUT", "Renamed pinned app ${appEntry.label} -> $clean")
            showBanner("Renamed to $clean")
        }
    }

    fun launchPinnedRemoteApp(appEntry: PinnedRemoteApp) {
        viewModelScope.launch(Dispatchers.IO) {
            val targetEndpoint = "${appEntry.deviceHost}:${appEntry.adbPort}"
            if (!adbClient.isConnected() || adbClient.connectedEndpoint.value != targetEndpoint) {
                val targetDevice = savedDevices.value.firstOrNull {
                    it.host == appEntry.deviceHost && it.adbPort == appEntry.adbPort
                } ?: TargetDeviceEntity(
                    name = appEntry.deviceName,
                    host = appEntry.deviceHost,
                    adbPort = appEntry.adbPort,
                    scrcpyPort = _uiState.value.streamConfig.scrcpyPort
                )
                val (_, res) = connectWithDynamicPortRecovery(targetDevice)
                if (res.isFailure) {
                    showBanner("Could not connect to ${appEntry.deviceName}")
                    return@launch
                }
            }
            adbClient.launchTargetApp(appEntry.packageName)
                .onSuccess {
                    logEvent("ADB", "Launched pinned app ${appEntry.label} on ${appEntry.deviceName}")
                    showBanner("Launched ${appEntry.label}")
                }
                .onFailure { showBanner("Failed to launch ${appEntry.label}") }
        }
    }

    fun streamPinnedRemoteApp(appEntry: PinnedRemoteApp) {
        updateStreamConfig { it.copy(mode = RemoteMode.GAME_MODE, launchAppPackage = appEntry.packageName) }
        viewModelScope.launch(Dispatchers.IO) {
            val targetEndpoint = "${appEntry.deviceHost}:${appEntry.adbPort}"
            val targetDevice = savedDevices.value.firstOrNull {
                it.host == appEntry.deviceHost && it.adbPort == appEntry.adbPort
            } ?: TargetDeviceEntity(
                name = appEntry.deviceName,
                host = appEntry.deviceHost,
                adbPort = appEntry.adbPort,
                scrcpyPort = _uiState.value.streamConfig.scrcpyPort
            )
            _uiState.update { it.copy(selectedDevice = targetDevice) }
            if (!adbClient.isConnected() || adbClient.connectedEndpoint.value != targetEndpoint) {
                val (_, res) = connectWithDynamicPortRecovery(targetDevice)
                if (res.isFailure) {
                    showBanner("Could not connect to ${appEntry.deviceName}")
                    return@launch
                }
            }
            startStreamSession()
        }
    }

    fun openExternalTermux() = openExternalTermuxPackage(null)

    fun openExternalTermuxPackage(packageName: String?) =
        terminalDelegate.openExternalTermuxPackage(packageName)

    fun clearTerminalOutput(
        context: com.example.core.terminal.DockTerminalContext = com.example.core.terminal.DockTerminalContext.DOCK
    ) = terminalDelegate.clearTerminalOutput(context)

    fun runAdbShellCommand(command: String) = terminalDelegate.runAdbShellCommand(command)

    fun runTerminalCommand(
        context: com.example.core.terminal.DockTerminalContext,
        command: String
    ) = terminalDelegate.runTerminalCommand(context, command)

    fun installSelfOnConnectedTarget() = remoteInstall.installSelfOnConnectedTarget()
    fun downloadAndInstallLatestWearApk() = remoteInstall.downloadAndInstallLatestWearApk()
    fun openWatchPlayStore() = remoteInstall.openWatchPlayStore()
    fun openGitHubReleases() = remoteInstall.openGitHubReleases()
    fun installCustomApkUriOnTarget(uri: Uri) = remoteInstall.installCustomApkUriOnTarget(uri)
    fun installLocalApkUriViaShizuku(uri: Uri) = remoteInstall.installLocalApkUriViaShizuku(uri)
    fun launchSelfOnConnectedTarget() = remoteInstall.launchSelfOnConnectedTarget()

    val sndcpyRemoteStatus: StateFlow<SndcpyRemoteStatus> = remoteInstall.sndcpyStatus
    fun refreshRemoteSndcpyStatus() = remoteInstall.refreshRemoteSndcpyStatus()
    fun downloadAndInstallSndcpyOnTarget() = remoteInstall.downloadAndInstallSndcpyOnTarget()
    fun setSndcpyHiddenOnTarget(hide: Boolean) = remoteInstall.setSndcpyHiddenOnTarget(hide)
    fun setSndcpyAutoHideWhenIdle(enabled: Boolean) = remoteInstall.setSndcpyAutoHideWhenIdle(enabled)
    fun uninstallSndcpyFromTarget() = remoteInstall.uninstallSndcpyFromTarget()
    fun openSndcpyGitHubReleases() = remoteInstall.openSndcpyGitHubReleases()

    // --- Display Recovery ---

    val displayRecoveryState: StateFlow<DisplayRecoveryUiState> = displayRecovery.recoveryState

    fun resetTargetDisplay() = displayRecovery.resetTargetDisplayManual(forceOverwriteExternal = false)
    fun forceRestoreTargetDisplay() = displayRecovery.resetTargetDisplayManual(forceOverwriteExternal = true)
    fun resetTargetDisplayToDefaults() = displayRecovery.resetToDeviceDefaultsManual()
    fun refreshDisplayRecoveryStatus() {
        viewModelScope.launch(Dispatchers.IO) { displayRecovery.refreshRecoveryStatus() }
    }
    fun clearSavedDisplaySnapshot() = displayRecovery.clearSavedDisplaySnapshot()
    fun clearSavedDisplaySnapshotForKey(journalKey: String) = displayRecovery.clearSnapshotForKey(journalKey)

    // --- Scrcpy Stream Session ---

    @Volatile
    private var activeVideoSurface: Surface? = null

    private fun syncVideoSurfaceForMode(mode: RemoteMode, surface: Surface?) {
        when (mode) {
            RemoteMode.MOONLIGHT -> {
                scrcpyClient.attachSurface(null)
                steamLinkClient.attachVideoSurface(null)
                moonlightSessionClient.attachSurface(surface)
            }
            RemoteMode.STEAM_REMOTE -> {
                scrcpyClient.attachSurface(null)
                moonlightSessionClient.attachSurface(null)
                steamLinkClient.attachVideoSurface(surface)
            }
            RemoteMode.VNC, RemoteMode.RDP, RemoteMode.CHROME_REMOTE,
            RemoteMode.RUSTDESK, RemoteMode.XPRA, RemoteMode.SELKIES,
            RemoteMode.NOMACHINE, RemoteMode.DESKFLOW -> {
                scrcpyClient.attachSurface(null)
                moonlightSessionClient.attachSurface(null)
                steamLinkClient.attachVideoSurface(null)
            }
            else -> {
                moonlightSessionClient.attachSurface(null)
                steamLinkClient.attachVideoSurface(null)
                scrcpyClient.attachSurface(surface)
            }
        }
    }

    fun attachVideoSurface(surface: Surface?) {
        activeVideoSurface = surface
        syncVideoSurfaceForMode(_uiState.value.streamConfig.mode, surface)
    }

    fun startStreamSession() {
        val cfg = _uiState.value.streamConfig.copy(
            lowLatencyDecoder = settings.value.lowLatencyDecoder
        )
        if (cfg.mode == RemoteMode.MOONLIGHT) {
            val s = settings.value
            val preferInstalledApp = s.moonlightRoutingPreference == ClientRoutingPreference.EXTERNAL_APP
            if (preferInstalledApp) {
                launchInstalledMoonlightApp()
                return
            }
            if (!featureModuleManager.state.value.moonlight.isReady) {
                installFeatureModule(DynamicModuleIds.FEATURE_MOONLIGHT)
                return
            }
            if (!remoteDesktopClients.isCurrentMoonlightHostPaired() ||
                moonlightSessionClient.state.value.activePairPin != null
            ) {
                remoteDesktopClients.pairOrOpenSunshineHost()
                return
            }
            startMoonlightEmbeddedStream()
            return
        }
        if (cfg.mode == RemoteMode.RDP) {
            val s = settings.value
            val freerdpModule = featureModuleManager.state.value.freerdp
            val preferExternal = s.freeRdpRoutingPreference == ClientRoutingPreference.EXTERNAL_APP
            if (preferExternal) {
                launchRdpClient(remoteDesktopClients.resolveFreeRdpTargetHost())
                return
            }
            if (!freerdpModule.isReady) {
                installFeatureModule(DynamicModuleIds.FEATURE_FREERDP)
                return
            }
            startFreeRdpSession()
            return
        }
        if (cfg.mode == RemoteMode.VNC) {
            val s = settings.value
            val preferExternal = s.vncRoutingPreference == ClientRoutingPreference.EXTERNAL_APP
            if (preferExternal) {
                launchVncApp()
                return
            }
            if (!featureModuleManager.state.value.vnc.isReady) {
                installFeatureModule(DynamicModuleIds.FEATURE_VNC)
                return
            }
            startVncSession()
            return
        }
        if (cfg.mode == RemoteMode.CHROME_REMOTE) {
            if (RemoteMode.CHROME_REMOTE.id in settings.value.extraRemoteConfig.disabledProtocols) {
                showBanner("Chrome RD is disabled — tap Enable Chrome RD")
                return
            }
            if (settings.value.extraRemoteConfig.chromeRemoteRouting == ClientRoutingPreference.EXTERNAL_APP) {
                launchChromeRemoteAppOrBrowser()
            } else {
                openChromeRemoteInBrowser()
            }
            return
        }
        val extraProto = cfg.mode.toExtraRemoteProtocolOrNull()
        if (extraProto != null) {
            val s = settings.value
            val extraCfg = s.extraRemoteConfig
            if (extraCfg.isProtocolDisabled(extraProto)) {
                showBanner("${extraProto.label} is disabled — tap Enable first")
                return
            }
            when (extraProto) {
                com.example.core.remotedesktop.ExtraRemoteProtocol.RUSTDESK,
                com.example.core.remotedesktop.ExtraRemoteProtocol.NOMACHINE -> {
                    val preferApp = extraCfg.routingFor(extraProto) == ClientRoutingPreference.EXTERNAL_APP
                    if (preferApp) openExtraRemoteExternalApp(extraProto) else startExtraRemoteEmbeddedWeb(extraProto)
                }
                com.example.core.remotedesktop.ExtraRemoteProtocol.XPRA,
                com.example.core.remotedesktop.ExtraRemoteProtocol.SELKIES -> {
                    startExtraRemoteEmbeddedWeb(extraProto)
                }
                com.example.core.remotedesktop.ExtraRemoteProtocol.DESKFLOW -> {
                    if (!featureModuleManager.state.value.extraRemote.isReady) {
                        featureModuleManager.setModuleEnabled(DynamicModuleIds.FEATURE_EXTRA_REMOTE, true)
                    }
                    probeOrConnectExtraRemote(extraProto)
                }
                com.example.core.remotedesktop.ExtraRemoteProtocol.STEAM_REMOTE -> {
                    if (extraCfg.routingFor(extraProto) == ClientRoutingPreference.EXTERNAL_APP) {
                        openExtraRemoteExternalApp(extraProto)
                    } else {
                        launchSteamBigPictureEmbedded()
                    }
                }
            }
            return
        }
        val selectedDevice = _uiState.value.selectedDevice
        val localAdbEndpoint = shizukuBridge.status.value
            .takeIf { it.embeddedAdbConnected }
            ?.embeddedAdbEndpoint
            .orEmpty()
        val localAdbHost = localAdbEndpoint.substringBefore(":")
        val targetHost = selectedDevice?.host
            ?: adbClient.connectedEndpoint.value?.substringBefore(":")
            ?: localAdbHost.takeIf { it.isNotBlank() }
            ?: ""
        if (targetHost.isBlank()) {
            showBanner("Select or connect a target device first")
            return
        }
        val modifiesDisplay = cfg.turnScreenOff || cfg.mode != RemoteMode.MIRROR
        viewModelScope.launch(Dispatchers.IO) {
            // Auto-connect Wireless ADB when a saved/selected target (e.g. Android TV) is not connected yet
            if (!adbClient.isConnected()) {
                val candidate = selectedDevice ?: savedDevices.value.firstOrNull {
                    it.host.equals(targetHost, ignoreCase = true)
                } ?: if (localAdbEndpoint.isNotBlank() && targetHost.equals(localAdbHost, ignoreCase = true)) {
                    TargetDeviceEntity(
                        name = "This Device (Local ADB)",
                        host = targetHost,
                        adbPort = localAdbEndpoint.substringAfterLast(":").toIntOrNull() ?: 5555,
                        scrcpyPort = cfg.scrcpyPort
                    )
                } else {
                    TargetDeviceEntity(
                        name = targetHost,
                        host = targetHost,
                        adbPort = 5555,
                        scrcpyPort = cfg.scrcpyPort
                    )
                }
                logEvent("ADB", "Auto-connecting ADB to ${candidate.host}:${candidate.adbPort} before starting ${cfg.mode.shortLabel}...")
                if (!settings.value.beautifulLoadingBars) {
                    showBanner("Connecting ADB to ${candidate.host}:${candidate.adbPort}...")
                }
                val (resolvedDevice, connectRes) = connectWithDynamicPortRecovery(candidate)
                connectRes.onSuccess {
                    val endpoint = "${resolvedDevice.host}:${resolvedDevice.adbPort}"
                    val telemetry = adbClient.fetchDeviceTelemetry()
                    _uiState.update { it.copy(selectedDevice = resolvedDevice, deviceTelemetry = telemetry) }
                    val summary = telemetry.deviceSummary()
                    val scrcpyStatus = if (telemetry.hasScrcpyServer) {
                        "scrcpy-server ready (${telemetry.scrcpyServerPath})"
                    } else {
                        "bundled scrcpy-server + sndcpy ready"
                    }
                    logEvent("ADB", "Auto-connected $endpoint${if (summary.isNotBlank()) " · $summary" else ""} • $scrcpyStatus")
                    runCatching {
                        profileCoordinator.onAdbDeviceConnected(
                            device = resolvedDevice,
                            telemetry = telemetry,
                            currentConfig = _uiState.value.streamConfig
                        )
                    }
                    startLiveTelemetryPolling()
                }.onFailure { err ->
                    logEvent("ADB", "Auto-connect failed (${err.message ?: "unreachable"}); trying direct scrcpy TCP...")
                }
            }
            if (modifiesDisplay) {
                displayRecovery.markDisplayDirtyBeforeModification(adbClient.connectedEndpoint.value)
            }
            scrcpyClient.startSession(
                host = targetHost,
                config = cfg,
                onLog = { msg -> logEvent("SCRCPY", msg) },
                onSessionEnded = {
                    if (settings.value.restoreOnIntentionalDisconnect &&
                        displayRecovery.hasPendingDirtyDisplay(settings.value) &&
                        adbClient.isConnected()
                    ) {
                        viewModelScope.launch(Dispatchers.IO) {
                            displayRecovery.restoreDisplay(
                                reason = "Stream ended",
                                refreshTelemetryAfter = true,
                                showUserBanner = true,
                                restorePowerState = settings.value.restoreOriginalPowerState
                            )
                        }
                    }
                }
            )
        }
    }

    fun stopStreamSession() {
        if (_embeddedStreamWebSession.value != null) {
            stopExtraRemoteEmbeddedWeb()
            return
        }
        if (extraRemoteClient.state.value.isKvmConnected || _uiState.value.streamConfig.mode == RemoteMode.DESKFLOW) {
            disconnectDeskflowKvm()
            syncWidgetRuntimeStatus()
            return
        }
        if (moonlightSessionClient.state.value.isStreaming) {
            stopMoonlightEmbeddedStream(quitRemoteApp = false)
            return
        }
        val rdpState = freeRdpSessionClient.state.value
        if (rdpState.isConnected || rdpState.isConnecting || _uiState.value.streamConfig.mode == RemoteMode.RDP) {
            stopFreeRdpSession()
            syncWidgetRuntimeStatus()
            return
        }
        val vncState = vncSessionClient.state.value
        if (vncState.isConnected || vncState.isConnecting || _uiState.value.streamConfig.mode == RemoteMode.VNC) {
            stopVncSession()
            syncWidgetRuntimeStatus()
            return
        }
        val shouldAutoRestore = settings.value.restoreOnIntentionalDisconnect &&
            displayRecovery.hasPendingDirtyDisplay(settings.value) &&
            adbClient.isConnected()
        scrcpyClient.stopSession()
        logEvent("SCRCPY", "Stream stopped")
        if (shouldAutoRestore) {
            viewModelScope.launch(Dispatchers.IO) {
                displayRecovery.restoreDisplay(
                    reason = "Stream stopped",
                    refreshTelemetryAfter = true,
                    showUserBanner = true,
                    restorePowerState = settings.value.restoreOriginalPowerState
                )
            }
        }
    }

    fun reconnectStream() {
        val mode = _uiState.value.streamConfig.mode
        viewModelScope.launch(Dispatchers.IO) {
            stopStreamSession()
            logEvent(if (mode.isPcRemote) mode.shortLabel.uppercase() else "SCRCPY", "Reconnecting stream...")
            delay(250L)
            startStreamSession()
        }
    }

    fun sendRemoteTouch(action: Int, normX: Float, normY: Float) {
        when (uiState.value.streamConfig.mode) {
            RemoteMode.MOONLIGHT -> {
                if (moonlightSessionClient.state.value.isStreaming) {
                    moonlightSessionClient.sendNormalizedTouch(action, normX, normY)
                }
            }
            RemoteMode.VNC -> {
                if (vncSessionClient.isInputReady()) {
                    vncSessionClient.sendNormalizedTouch(action, normX, normY)
                }
            }
            RemoteMode.RDP -> {
                if (freeRdpSessionClient.isInputReady()) {
                    freeRdpSessionClient.sendNormalizedTouch(action, normX, normY)
                }
            }
            RemoteMode.STEAM_REMOTE, RemoteMode.CHROME_REMOTE,
            RemoteMode.RUSTDESK, RemoteMode.XPRA, RemoteMode.SELKIES,
            RemoteMode.NOMACHINE, RemoteMode.DESKFLOW -> Unit
            else -> scrcpyClient.sendTouchNormalized(action, normX, normY)
        }
    }

    fun sendRemoteMouseButton(buttonBit: Int, pressed: Boolean) {
        when (uiState.value.streamConfig.mode) {
            RemoteMode.MOONLIGHT -> if (moonlightSessionClient.state.value.isStreaming) {
                moonlightSessionClient.sendMouseButton(buttonBit, pressed)
            }
            RemoteMode.VNC -> if (vncSessionClient.isInputReady()) {
                vncSessionClient.setMouseButton(buttonBit, pressed)
            }
            RemoteMode.RDP -> if (freeRdpSessionClient.isInputReady()) {
                freeRdpSessionClient.setMouseButton(buttonBit, pressed)
            }
            else -> scrcpyClient.setVirtualMouseButton(buttonBit, pressed)
        }
    }

    fun sendRemoteWheel(delta: Int) {
        if (delta == 0) return
        when (uiState.value.streamConfig.mode) {
            RemoteMode.MOONLIGHT -> if (moonlightSessionClient.state.value.isStreaming) {
                moonlightSessionClient.sendMouseWheel(delta)
            }
            RemoteMode.VNC -> if (vncSessionClient.isInputReady()) {
                vncSessionClient.sendRelativePointerDelta(0, 0, delta)
            }
            RemoteMode.RDP -> if (freeRdpSessionClient.isInputReady()) {
                freeRdpSessionClient.sendRelativePointerDelta(0, 0, delta)
            }
            else -> {
                val dy = if (delta > 0) 0.16f else -0.16f
                scrcpyClient.sendSwipeNormalized(0.5f, 0.5f, 0.5f, (0.5f + dy).coerceIn(0.05f, 0.95f))
            }
        }
    }

    fun sendRemoteSwipe(x1: Float, y1: Float, x2: Float, y2: Float) {
        if (uiState.value.streamConfig.mode.isPcRemote) {
            sendRemoteTouch(android.view.MotionEvent.ACTION_DOWN, x1, y1)
            sendRemoteTouch(android.view.MotionEvent.ACTION_MOVE, x2, y2)
            sendRemoteTouch(android.view.MotionEvent.ACTION_UP, x2, y2)
            return
        }
        scrcpyClient.sendSwipeNormalized(x1, y1, x2, y2)
    }

    fun sendRemoteKey(keyCode: Int) {
        when (uiState.value.streamConfig.mode) {
            RemoteMode.MOONLIGHT -> {
                if (moonlightSessionClient.state.value.isStreaming) {
                    moonlightSessionClient.sendAdbKey(keyCode)
                    logEvent("MOONLIGHT", "Sent keyevent $keyCode")
                }
            }
            RemoteMode.VNC -> {
                if (vncSessionClient.isInputReady()) {
                    vncSessionClient.sendAdbKey(keyCode)
                    logEvent("VNC", "Sent keyevent $keyCode")
                }
            }
            RemoteMode.RDP -> {
                if (freeRdpSessionClient.isInputReady()) {
                    freeRdpSessionClient.sendAdbKey(keyCode)
                    logEvent("FREERDP", "Sent keyevent $keyCode")
                }
            }
            RemoteMode.STEAM_REMOTE, RemoteMode.CHROME_REMOTE,
            RemoteMode.RUSTDESK, RemoteMode.XPRA, RemoteMode.SELKIES,
            RemoteMode.NOMACHINE, RemoteMode.DESKFLOW -> Unit
            else -> {
                scrcpyClient.sendKeyEvent(keyCode)
                logEvent("SCRCPY", "Sent keyevent $keyCode")
            }
        }
    }

    fun sendRemoteKeyWithMeta(keyCode: Int, metaState: Int) {
        if (metaState == 0) {
            sendRemoteKey(keyCode)
            return
        }
        when (uiState.value.streamConfig.mode) {
            RemoteMode.MOONLIGHT -> if (moonlightSessionClient.state.value.isStreaming) {
                moonlightSessionClient.sendAdbKey(keyCode, modifiers = metaState)
                logEvent("MOONLIGHT", "Sent keyevent $keyCode (meta=$metaState)")
            }
            RemoteMode.VNC -> if (vncSessionClient.isInputReady()) {
                val hidMods = metaStateToHidMods(metaState)
                val usage = androidKeyToSimpleHidUsage(keyCode)
                if (usage != null) vncSessionClient.sendHidKey(usage, hidMods) else vncSessionClient.sendAdbKey(keyCode)
            }
            RemoteMode.RDP -> if (freeRdpSessionClient.isInputReady()) {
                val hidMods = metaStateToHidMods(metaState)
                val usage = androidKeyToSimpleHidUsage(keyCode)
                if (usage != null) freeRdpSessionClient.sendHidKey(usage, hidMods) else freeRdpSessionClient.sendAdbKey(keyCode)
            }
            RemoteMode.STEAM_REMOTE, RemoteMode.CHROME_REMOTE,
            RemoteMode.RUSTDESK, RemoteMode.XPRA, RemoteMode.SELKIES,
            RemoteMode.NOMACHINE, RemoteMode.DESKFLOW -> Unit
            else -> {
                scrcpyClient.sendKeyEventWithMeta(keyCode, metaState)
                logEvent("SCRCPY", "Sent keyevent $keyCode (meta=$metaState)")
            }
        }
    }

    fun sendRemoteHidKey(hidUsage: Byte?, hidMods: Byte, adbKey: Int?) {
        val modsInt = hidMods.toInt() and 0xFF
        val usageInt = hidUsage?.let { it.toInt() and 0xFF }
        when (uiState.value.streamConfig.mode) {
            RemoteMode.VNC -> if (vncSessionClient.isInputReady()) {
                if (usageInt != null) vncSessionClient.sendHidKey(usageInt, modsInt)
                else if (adbKey != null) vncSessionClient.sendAdbKey(adbKey)
            }
            RemoteMode.RDP -> if (freeRdpSessionClient.isInputReady()) {
                if (usageInt != null) freeRdpSessionClient.sendHidKey(usageInt, modsInt)
                else if (adbKey != null) freeRdpSessionClient.sendAdbKey(adbKey)
            }
            RemoteMode.MOONLIGHT -> if (moonlightSessionClient.state.value.isStreaming && adbKey != null) {
                moonlightSessionClient.sendAdbKey(adbKey, modifiers = hidModsToMetaState(modsInt))
            }
            RemoteMode.STEAM_REMOTE, RemoteMode.CHROME_REMOTE,
            RemoteMode.RUSTDESK, RemoteMode.XPRA, RemoteMode.SELKIES,
            RemoteMode.NOMACHINE, RemoteMode.DESKFLOW -> Unit
            else -> if (adbKey != null) {
                val meta = hidModsToMetaState(modsInt)
                if (meta != 0) scrcpyClient.sendKeyEventWithMeta(adbKey, meta)
                else scrcpyClient.sendKeyEvent(adbKey)
            }
        }
    }

    fun sendRemoteMediaAction(name: String, fallbackAdbKey: Int) {
        when (uiState.value.streamConfig.mode) {
            RemoteMode.MOONLIGHT -> if (moonlightSessionClient.state.value.isStreaming) {
                moonlightSessionClient.sendMediaAction(name)
            }
            RemoteMode.VNC -> if (vncSessionClient.isInputReady()) {
                vncSessionClient.sendMediaAction(name)
            }
            RemoteMode.RDP -> if (freeRdpSessionClient.isInputReady()) {
                freeRdpSessionClient.sendMediaAction(name)
            }
            RemoteMode.STEAM_REMOTE, RemoteMode.CHROME_REMOTE,
            RemoteMode.RUSTDESK, RemoteMode.XPRA, RemoteMode.SELKIES,
            RemoteMode.NOMACHINE, RemoteMode.DESKFLOW -> Unit
            else -> scrcpyClient.sendKeyEvent(fallbackAdbKey)
        }
    }

    fun sendRemoteKeyAction(keyCode: Int, pressed: Boolean) {
        when (uiState.value.streamConfig.mode) {
            RemoteMode.MOONLIGHT -> if (moonlightSessionClient.state.value.isStreaming) {
                moonlightSessionClient.sendKeyAction(keyCode, pressed)
            }
            RemoteMode.VNC, RemoteMode.RDP, RemoteMode.STEAM_REMOTE,
            RemoteMode.CHROME_REMOTE, RemoteMode.RUSTDESK, RemoteMode.XPRA,
            RemoteMode.SELKIES, RemoteMode.NOMACHINE, RemoteMode.DESKFLOW -> {
                if (pressed) sendRemoteKey(keyCode)
            }
            else -> scrcpyClient.sendKeyAction(keyCode, pressed)
        }
    }

    fun sendRemoteText(text: String) {
        when (uiState.value.streamConfig.mode) {
            RemoteMode.MOONLIGHT -> if (moonlightSessionClient.state.value.isStreaming) {
                moonlightSessionClient.sendText(text)
                logEvent("MOONLIGHT", "Sent text input")
            }
            RemoteMode.VNC -> if (vncSessionClient.isInputReady()) {
                vncSessionClient.sendText(text)
                logEvent("VNC", "Sent text input")
            }
            RemoteMode.RDP -> if (freeRdpSessionClient.isInputReady()) {
                freeRdpSessionClient.sendText(text)
                logEvent("FREERDP", "Sent text input")
            }
            RemoteMode.STEAM_REMOTE, RemoteMode.CHROME_REMOTE,
            RemoteMode.RUSTDESK, RemoteMode.XPRA, RemoteMode.SELKIES,
            RemoteMode.NOMACHINE, RemoteMode.DESKFLOW -> Unit
            else -> {
                scrcpyClient.sendText(text)
                logEvent("SCRCPY", "Sent text input")
            }
        }
    }

    private fun hidModsToMetaState(hidMods: Int): Int {
        var meta = 0
        if ((hidMods and 0x01) != 0 || (hidMods and 0x10) != 0) meta = meta or android.view.KeyEvent.META_CTRL_ON or android.view.KeyEvent.META_CTRL_LEFT_ON
        if ((hidMods and 0x02) != 0 || (hidMods and 0x20) != 0) meta = meta or android.view.KeyEvent.META_SHIFT_ON or android.view.KeyEvent.META_SHIFT_LEFT_ON
        if ((hidMods and 0x04) != 0 || (hidMods and 0x40) != 0) meta = meta or android.view.KeyEvent.META_ALT_ON or android.view.KeyEvent.META_ALT_LEFT_ON
        if ((hidMods and 0x08) != 0 || (hidMods and 0x80) != 0) meta = meta or android.view.KeyEvent.META_META_ON or android.view.KeyEvent.META_META_LEFT_ON
        return meta
    }

    private fun metaStateToHidMods(metaState: Int): Int {
        var mods = 0
        if ((metaState and android.view.KeyEvent.META_CTRL_ON) != 0) mods = mods or 0x01
        if ((metaState and android.view.KeyEvent.META_SHIFT_ON) != 0) mods = mods or 0x02
        if ((metaState and android.view.KeyEvent.META_ALT_ON) != 0) mods = mods or 0x04
        if ((metaState and android.view.KeyEvent.META_META_ON) != 0) mods = mods or 0x08
        return mods
    }

    private fun androidKeyToSimpleHidUsage(keyCode: Int): Int? = when (keyCode) {
        in android.view.KeyEvent.KEYCODE_A..android.view.KeyEvent.KEYCODE_Z -> 0x04 + (keyCode - android.view.KeyEvent.KEYCODE_A)
        in android.view.KeyEvent.KEYCODE_1..android.view.KeyEvent.KEYCODE_9 -> 0x1E + (keyCode - android.view.KeyEvent.KEYCODE_1)
        android.view.KeyEvent.KEYCODE_0 -> 0x27
        android.view.KeyEvent.KEYCODE_ENTER -> 0x28
        android.view.KeyEvent.KEYCODE_ESCAPE -> 0x29
        android.view.KeyEvent.KEYCODE_DEL -> 0x2A
        android.view.KeyEvent.KEYCODE_TAB -> 0x2B
        android.view.KeyEvent.KEYCODE_SPACE -> 0x2C
        android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> 0x4F
        android.view.KeyEvent.KEYCODE_DPAD_LEFT -> 0x50
        android.view.KeyEvent.KEYCODE_DPAD_DOWN -> 0x51
        android.view.KeyEvent.KEYCODE_DPAD_UP -> 0x52
        else -> null
    }

    fun toggleTargetScreenPower(on: Boolean) {
        if (_uiState.value.streamConfig.mode.isPcRemote) return
        viewModelScope.launch(Dispatchers.IO) {
            if (!on) {
                displayRecovery.markDisplayDirtyBeforeModification(adbClient.connectedEndpoint.value)
            }
            scrcpyClient.setScreenPowerMode(on)
            logEvent("SCRCPY", "Screen power -> ${if (on) "ON" else "OFF"}")
        }
    }

    // --- Bluetooth HID & Gamepad Delegation ---

    fun enableBluetoothHid() = gamepadHid.enableBluetoothHid()
    fun refreshBluetoothHosts() = gamepadHid.refreshBluetoothHosts()
    fun connectBluetoothHost(address: String) = gamepadHid.connectBluetoothHost(address)
    fun disconnectBluetoothHost() = gamepadHid.disconnectBluetoothHost()
    fun sendHidMouseMove(dx: Int, dy: Int, wheel: Int = 0) = gamepadHid.sendHidMouseMove(dx, dy, wheel)
    fun setHidMouseButton(buttonBit: Int, pressed: Boolean) = gamepadHid.setHidMouseButton(buttonBit, pressed)
    fun sendHidMouseClick(buttonBit: Int) = gamepadHid.sendHidMouseClick(buttonBit)
    fun sendHidZoomWheel(wheelSteps: Int) = gamepadHid.sendHidZoomWheel(wheelSteps)
    fun sendHidKeyTap(usage: Byte, modifiers: Byte = 0) = gamepadHid.sendHidKeyTap(usage, modifiers)
    suspend fun sendHidKeyTapSuspending(usage: Byte, modifiers: Byte = 0): Boolean =
        gamepadHid.sendHidKeyTapSuspending(usage, modifiers)
    fun sendHidText(text: String) = gamepadHid.sendHidText(text)
    fun sendHidConsumerKey(usage16: Int) = gamepadHid.sendHidConsumerKey(usage16)

    fun sendHidGamepadReport(
        buttonsMask: Int,
        hat: Int,
        leftX: Int,
        leftY: Int,
        rightX: Int,
        rightY: Int,
        leftTrigger: Int = 0,
        rightTrigger: Int = 0
    ) {
        gamepadHid.sendHidGamepadReport(buttonsMask, hat, leftX, leftY, rightX, rightY, leftTrigger, rightTrigger)
        if (scrcpyClient.isInputPassthroughActive() ||
            (scrcpyClient.telemetry.value.isStreaming &&
                (uiState.value.streamConfig.mode == RemoteMode.GAME_MODE ||
                    uiState.value.streamConfig.mode == RemoteMode.VIRTUAL_DISPLAY))
        ) {
            scrcpyClient.forwardHardwareGamepadReport(
                buttonsMask = buttonsMask,
                hat = hat,
                leftX = leftX,
                leftY = leftY,
                rightX = rightX,
                rightY = rightY,
                leftTrigger = leftTrigger,
                rightTrigger = rightTrigger
            )
        }
    }

    fun sendHidGamepadReport16(
        buttonsMask: Int,
        hat: Int,
        leftX16: Int,
        leftY16: Int,
        rightX16: Int,
        rightY16: Int,
        leftTrigger16: Int = 0,
        rightTrigger16: Int = 0
    ) {
        gamepadHid.sendHidGamepadReport16(
            buttonsMask, hat, leftX16, leftY16, rightX16, rightY16, leftTrigger16, rightTrigger16
        )
        if (scrcpyClient.isInputPassthroughActive() ||
            (scrcpyClient.telemetry.value.isStreaming &&
                (uiState.value.streamConfig.mode == RemoteMode.GAME_MODE ||
                    uiState.value.streamConfig.mode == RemoteMode.VIRTUAL_DISPLAY))
        ) {
            scrcpyClient.forwardHardwareGamepadReport(
                buttonsMask = buttonsMask,
                hat = hat,
                leftX = (leftX16 shr 8).coerceIn(-127, 127),
                leftY = (leftY16 shr 8).coerceIn(-127, 127),
                rightX = (rightX16 shr 8).coerceIn(-127, 127),
                rightY = (rightY16 shr 8).coerceIn(-127, 127),
                leftTrigger = (leftTrigger16 ushr 8).coerceIn(0, 255),
                rightTrigger = (rightTrigger16 ushr 8).coerceIn(0, 255)
            )
        }
    }

    fun updateHidAdvancedAxesOnly(slider16: Int, dial16: Int) =
        gamepadHid.updateHidAdvancedAxesOnly(slider16, dial16)

    fun updateDsuGamepadState(
        buttonsMask: Int,
        hat: Int,
        leftX: Int,
        leftY: Int,
        rightX: Int,
        rightY: Int,
        leftTrigger: Int = 0,
        rightTrigger: Int = 0
    ) = gamepadHid.updateDsuGamepadState(buttonsMask, hat, leftX, leftY, rightX, rightY, leftTrigger, rightTrigger)

    fun sendHidRacingWheelReport(
        buttonsMask: Int,
        hat: Int,
        steering: Int,
        accelerator: Int,
        brake: Int,
        clutch: Int,
        priority: Boolean = false
    ) = gamepadHid.sendHidRacingWheelReport(buttonsMask, hat, steering, accelerator, brake, clutch, priority)

    fun sendHidFlightStickReport(
        buttonsMask: Int,
        hat: Int,
        roll: Int,
        pitch: Int,
        yaw: Int,
        throttle: Int,
        priority: Boolean = false
    ) = gamepadHid.sendHidFlightStickReport(buttonsMask, hat, roll, pitch, yaw, throttle, priority)

    fun sendHidMotionControllerReport(
        buttonsMask: Int,
        hat: Int,
        accelX: Int,
        accelY: Int,
        accelZ: Int,
        gyroPitch: Int,
        gyroYaw: Int,
        gyroRoll: Int,
        priority: Boolean = false
    ) = gamepadHid.sendHidMotionControllerReport(
        buttonsMask, hat, accelX, accelY, accelZ, gyroPitch, gyroYaw, gyroRoll, priority
    )

    fun sendHidButtonBoxReport(pressedButtonIndices: Set<Int>) = gamepadHid.sendHidButtonBoxReport(pressedButtonIndices)
    fun updateHidAdvancedExtras(extraButtons8: Int, slider16: Int, dial16: Int) =
        gamepadHid.updateHidAdvancedExtras(extraButtons8, slider16, dial16)
    fun resetHidGamepad() = gamepadHid.resetHidGamepad()
    fun releaseAllHidInputs() = gamepadHid.releaseAllHidInputs()

    fun setGamepadAppearance(scale: Float, opacity: Float, haptics: Boolean) =
        gamepadHid.setGamepadAppearance(scale, opacity, haptics)
    fun setGamepadVibrationIntensity(intensity: Float) = gamepadHid.setGamepadVibrationIntensity(intensity)
    fun testGamepadVibration(intensity: Float = settings.value.gamepadVibrationIntensity) =
        gamepadHid.testGamepadVibration(intensity)
    fun setGamepadStyle(style: GamepadStyle) = gamepadHid.setGamepadStyle(style)
    fun setGamepadGyro(enabled: Boolean, sensitivity: Float) = gamepadHid.setGamepadGyro(enabled, sensitivity)
    fun setGamepadGyroTarget(target: GamepadGyroTarget) = gamepadHid.setGamepadGyroTarget(target)
    fun setGamepadAnalogTriggers(enabled: Boolean) = gamepadHid.setGamepadAnalogTriggers(enabled)
    fun setGamepadDigitalTriggerButtons(enabled: Boolean) = gamepadHid.setGamepadDigitalTriggerButtons(enabled)
    fun setGamepadReportIntervalMs(intervalMs: Int) = gamepadHid.setGamepadReportIntervalMs(intervalMs)
    fun setGamepadFreeSticks(enabled: Boolean) = gamepadHid.setGamepadFreeSticks(enabled)
    fun setGamepadAbxyHoldLock(enabled: Boolean) = gamepadHid.setGamepadAbxyHoldLock(enabled)
    fun setGamepadStickClickL3R3(enabled: Boolean) = gamepadHid.setGamepadStickClickL3R3(enabled)
    fun setGamepadDsuServerEnabled(enabled: Boolean) = gamepadHid.setGamepadDsuServerEnabled(enabled)
    fun setGamepadHidProfile(profile: HidControllerProfile) = gamepadHid.setGamepadHidProfile(profile)
    fun setGamepadButtonBoxCount(count: Int) = gamepadHid.setGamepadButtonBoxCount(count)
    fun setGamepadButtonBoxLabel(buttonIndex: Int, label: String) = gamepadHid.setGamepadButtonBoxLabel(buttonIndex, label)
    fun setGamepadShowReadouts(show: Boolean) = gamepadHid.setGamepadShowReadouts(show)
    fun setGamepadControlOffsets(offsets: Map<String, com.example.data.GamepadControlOffset>) =
        gamepadHid.setGamepadControlOffsets(offsets)
    fun applyGamepadGenrePreset(preset: com.example.data.GamepadGenrePreset) =
        gamepadHid.applyGamepadGenrePreset(preset)
    fun setGamepadGeometryLayout(layout: com.example.data.GamepadGeometryLayout) =
        gamepadHid.setGamepadGeometryLayout(layout)
    fun setGamepadSpecialistSubModes(tapLanes: Int, wheelThreePedal: Boolean, flightHotas: Boolean) =
        gamepadHid.setGamepadSpecialistSubModes(tapLanes, wheelThreePedal, flightHotas)
    fun setGamepadLayoutConfig(
        layoutMode: GamepadLayoutMode,
        touchpadVisibility: GamepadTouchpadVisibility,
        showL3R3: Boolean
    ) = gamepadHid.setGamepadLayoutConfig(layoutMode, touchpadVisibility, showL3R3)

    fun addGamepadMacro(label: String, mask: Int, adbKeys: List<Int>, turbo: Boolean = false) =
        gamepadHid.addGamepadMacro(label, mask, adbKeys, turbo)
    fun toggleGamepadMacroTurbo(id: String) = gamepadHid.toggleGamepadMacroTurbo(id)
    fun renameGamepadMacro(id: String, newLabel: String) = gamepadHid.renameGamepadMacro(id, newLabel)
    fun deleteGamepadMacro(id: String) = gamepadHid.deleteGamepadMacro(id)
    fun resetGamepadCustomization() = gamepadHid.resetGamepadCustomization()

    // --- Web Hub Delegation ---

    fun toggleWebHub() = webHubBridge.toggleWebHub()
    fun updateWebHubPort(port: Int) = webHubBridge.updateWebHubPort(port)
    fun rotateWebHubPin() = webHubBridge.rotateWebHubPin()
    fun openWebHubInBrowser() = webHubBridge.openWebHubInBrowser()

    fun setAllowRemoteAdbShell(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setAllowRemoteAdbShell(enabled)
            logEvent("SEC", "Remote Web Hub ADB Shell -> ${if (enabled) "ALLOWED" else "BLOCKED"}")
            showBanner(if (enabled) "Remote ADB Shell enabled" else "Remote ADB Shell disabled")
        }
    }

    fun setAllowDestructiveLinkOps(enabled: Boolean) {
        deviceLink.transportRouter.securityPolicy.allowDestructiveRemoteCommands = enabled
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setAllowDestructiveLinkOps(enabled)
            logEvent("SEC", "Remote reboot/wipe commands -> ${if (enabled) "ALLOWED" else "BLOCKED"}")
            showBanner(if (enabled) "Remote destructive Link commands enabled" else "Remote destructive Link commands blocked")
        }
    }

    fun trustedLinkPeerCount(): Int =
        deviceLink.transportRouter.securityPolicy.trustedPeerCount()

    fun trustedTlsPinCount(): Int =
        deviceLink.transportRouter.securityPolicy.tlsPinCount()

    fun clearTrustedLinkPeers() {
        deviceLink.transportRouter.securityPolicy.clearTrustedPeers()
        logEvent("SEC", "Cleared trusted Device Link peers")
        showBanner("Trusted peers cleared")
    }

    fun acceptIncomingNearbyConnection() {
        deviceLink.transportRouter.nearby.acceptIncomingConnection(rememberPeer = true)
        logEvent("LINK", "Approved incoming Nearby peer connection")
    }

    fun rejectIncomingNearbyConnection() {
        deviceLink.transportRouter.nearby.rejectIncomingConnection()
        logEvent("LINK", "Rejected incoming Nearby peer connection")
    }

    // --- Shortcuts, Media Macros & Watch Sync Delegation ---

    fun selectMoonlightFork(packageName: String) = shortcutsAndMedia.selectMoonlightFork(packageName)
    fun launchShortcutBySlug(slug: String) = shortcutsAndMedia.launchShortcutBySlug(slug)
    fun updateSunshineEndpoint(host: String, port: Int) = shortcutsAndMedia.updateSunshineEndpoint(host, port)
    fun addCustomShortcut(title: String, subtitle: String, urlOrPackage: String) =
        shortcutsAndMedia.addCustomShortcut(title, subtitle, urlOrPackage)
    fun updateCustomShortcut(shortcut: AppShortcutEntity, title: String, subtitle: String, urlOrPackage: String) =
        shortcutsAndMedia.updateCustomShortcut(shortcut, title, subtitle, urlOrPackage)
    fun deleteCustomShortcut(id: Long) = shortcutsAndMedia.deleteCustomShortcut(id)
    fun launchShortcut(shortcut: AppShortcutEntity) = shortcutsAndMedia.launchShortcut(shortcut)
    fun openExternalUrl(url: String, label: String = "link") = shortcutsAndMedia.openExternalUrl(url, label)
    fun probeShortcutHost(shortcut: AppShortcutEntity) = shortcutsAndMedia.probeShortcutHost(shortcut)
    fun addMediaMacro(label: String, actionType: MediaMacroActionType, payload: String) =
        shortcutsAndMedia.addMediaMacro(label, actionType, payload)
    fun updateMediaMacro(macro: MediaRemoteMacro) = shortcutsAndMedia.updateMediaMacro(macro)
    fun deleteMediaMacro(id: String) = shortcutsAndMedia.deleteMediaMacro(id)
    fun resetMediaMacros() = shortcutsAndMedia.resetMediaMacros()
    fun executeMediaMacro(macro: MediaRemoteMacro, useBluetoothHid: Boolean) =
        shortcutsAndMedia.executeMediaMacro(macro, useBluetoothHid)
    suspend fun applyWatchSync(payload: WatchSyncPayload): Result<String> = shortcutsAndMedia.applyWatchSync(payload)

    // --- Home Server & Wake-on-LAN Delegation ---

    fun resolveHomeServerHost(): String = homeServer.resolveHomeServerHost()
    fun updateHomeServerUrl(rawUrl: String) = homeServer.updateHomeServerUrl(rawUrl)
    fun updateHomeServerConfig(rawUrl: String, mac: String, broadcast: String, wolPort: Int) =
        homeServer.updateHomeServerConfig(rawUrl, mac, broadcast, wolPort)
    fun wakeHomePc() = homeServer.wakeHomePc()
    fun refreshHomeServerHome(overrideUrl: String? = null) = homeServer.refreshHomeServerHome(overrideUrl)
    fun setHomeServerPerformanceExpanded(expanded: Boolean) = homeServer.setHomeServerPerformanceExpanded(expanded)
    fun toggleHomeServerPerformancePause() = homeServer.toggleHomeServerPerformancePause()
    fun stopHomeServerPerformancePolling() = homeServer.stopHomeServerPerformancePolling()
    fun refreshHomeServerNetwork() = homeServer.refreshHomeServerNetwork()
    fun pingHomeServerPeer(peer: HomeServerClient.PeerStatus) = homeServer.pingHomeServerPeer(peer)
    fun toggleHomeServerFavorite(key: String) = homeServer.toggleHomeServerFavorite(key)
    fun setHomeServerHideInactive(hide: Boolean) = homeServer.setHomeServerHideInactive(hide)

    // --- App Preferences & Presets ---

    fun setLowLatencyDecoder(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setLowLatencyDecoder(enabled)
            updateStreamConfig { it.copy(lowLatencyDecoder = enabled) }
        }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setKeepScreenOn(enabled) }
    }

    fun setAutoRestoreDisplayOnEnd(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setAutoRestoreDisplayOnEnd(enabled)
            logEvent(
                "ADB",
                if (enabled) "Auto-restore pre-connect screen on end enabled"
                else "Auto-restore pre-connect screen on end disabled"
            )
        }
    }

    fun setAutoRestoreOnReconnect(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setAutoRestoreOnReconnect(enabled)
            logEvent("ADB", if (enabled) "Auto-restore on reconnect enabled" else "Auto-restore on reconnect disabled")
        }
    }

    fun setRestoreOnIntentionalDisconnect(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setRestoreOnIntentionalDisconnect(enabled)
            logEvent("ADB", if (enabled) "Restore on disconnect enabled" else "Restore on disconnect disabled")
        }
    }

    fun setRestoreOriginalPowerState(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setRestoreOriginalPowerState(enabled)
            logEvent("ADB", if (enabled) "Restore original power state enabled" else "Restore original power state disabled")
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setThemeMode(mode) }
    }

    fun setAccentPreset(preset: AppAccentPreset) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setAccentPreset(preset) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setUseDynamicColor(enabled) }
    }

    fun setBeautifulLoadingBars(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setBeautifulLoadingBars(enabled) }
    }

    fun setBrowserToolbarAtTop(atTop: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setBrowserToolbarAtTop(atTop) }
    }

    fun setBrowserCustomBookmarksRaw(raw: String) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setBrowserCustomBookmarksRaw(raw) }
    }

    fun setDefaultResolutionTier(tier: ResolutionTier) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setDefaultStreamResolution(tier.id)
            updateStreamConfig { it.withDisplayGeometry(tier = tier) }
        }
    }

    fun setResolutionLabelStyle(style: ResolutionLabelStyle) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setResolutionLabelStyle(style) }
    }

    fun setDefaultMaxFps(fps: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setDefaultMaxFps(fps)
            updateStreamConfig { it.copy(maxFps = fps) }
        }
    }

    fun setDefaultScrcpyPort(port: Int) {
        val safePort = port.coerceIn(1024, 65535)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setDefaultScrcpyPort(safePort)
            updateStreamConfig { it.copy(scrcpyPort = safePort) }
            showBanner("Default scrcpy port set to $safePort")
        }
    }

    fun setAutoReconnectAdbOnLaunch(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setAutoReconnectAdbOnLaunch(enabled) }
    }

    fun setAutoReconnectHidOnResume(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setAutoReconnectHidOnResume(enabled) }
    }

    fun onControlTabVisibilityChanged(inControlTab: Boolean) {
        gamepadHid.onControlTabVisibilityChanged(inControlTab)
    }

    fun setTrackpadSensitivity(value: Float) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setTrackpadSensitivity(value)
            profileCoordinator.saveControllerSettingsToActiveHost(
                settings = preferences.settingsFlow.first(),
                fallbackToAdbDevice = true
            )
        }
    }

    // --- Unified Device Profile Management ---

    fun renameDeviceProfile(profileId: String, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            profileCoordinator.renameProfile(profileId, newName)
            showBanner("Saved name: ${newName.trim()}")
        }
    }

    fun setDeviceProfileRole(profileId: String, role: DeviceRole) {
        viewModelScope.launch(Dispatchers.IO) {
            profileCoordinator.setProfileRole(profileId, role)
        }
    }

    fun saveCurrentSettingsToDeviceProfile(profileId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val curSettings = preferences.settingsFlow.first()
            profileCoordinator.saveCurrentSettingsIntoProfile(
                profileId = profileId,
                streamConfig = _uiState.value.streamConfig,
                settings = curSettings
            )
            val name = curSettings.savedDeviceProfiles.firstOrNull { it.profileId == profileId }?.displayName ?: "device"
            showBanner("Saved current profile to $name")
        }
    }

    fun applySavedDeviceProfileNow(profile: SavedDeviceProfile) {
        viewModelScope.launch(Dispatchers.IO) {
            profile.streamProfile?.let { sp ->
                val updatedCfg = sp.applyTo(_uiState.value.streamConfig)
                _uiState.update { it.copy(streamConfig = updatedCfg) }
            }
            if (profile.hasControllerProfile) {
                gamepadHid.applyControllerProfileToSettings(profile)
            }
            if (profile.preferredLinkTransportId != "auto") {
                deviceLink.selectTransport(
                    com.example.core.link.transports.LinkTransportType.fromId(profile.preferredLinkTransportId)
                )
            }
            showBanner("Applied profile: ${profile.displayName}")
        }
    }

    fun clearSavedDeviceProfileSettings(profileId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            profileCoordinator.resetProfileSettings(profileId)
            showBanner("Cleared saved settings for profile")
        }
    }

    fun deleteSavedDeviceProfile(profileId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            profileCoordinator.deleteProfile(profileId)
            showBanner("Removed device profile")
        }
    }

    fun mergeSavedDeviceProfiles(primaryId: String, secondaryId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            profileCoordinator.mergeProfiles(primaryId, secondaryId)
            showBanner("Merged matching device profiles")
        }
    }

    fun setAirMouseSensitivity(value: Float) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setAirMouseSensitivity(value) }
    }

    fun setShowTrackpadButtons(show: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setShowTrackpadButtons(show) }
    }

    fun setAmoledFullScreen(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setAmoledFullScreen(enabled) }
    }

    fun setShowKeyboardModifiers(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setShowKeyboardModifiers(enabled) }
    }

    fun setVolumeKeyClickMode(mode: VolumeKeyClickMode) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setVolumeKeyClickMode(mode) }
    }

    fun setLastControlInputMode(modeId: String) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setLastControlInputMode(modeId) }
    }

    fun setStreamDeckModeScope(scope: com.example.data.StreamDeckModeScope) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setStreamDeckModeScope(scope) }
    }

    fun setControlDeckTransportScope(scope: com.example.data.ControlDeckTransportScope) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setControlDeckTransportScope(scope) }
    }

    fun setTermuxDeckModeScope(scope: com.example.data.TermuxDeckModeScope) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setTermuxDeckModeScope(scope) }
    }

    fun setSelectedTerminalModeId(modeId: String) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setSelectedTerminalModeId(modeId) }
    }

    private fun updateProfileForStyle(
        forStyle: com.example.data.DockDeckLayoutStyle,
        transform: (com.example.data.DockLayoutProfileConfig) -> com.example.data.DockLayoutProfileConfig
    ) {
        val cur = settings.value
        val updated = transform(cur.profileFor(forStyle))
        viewModelScope.launch(Dispatchers.IO) {
            when (forStyle) {
                com.example.data.DockDeckLayoutStyle.CLASSIC_BANNERS -> {
                    preferences.setShowLinkDeck(updated.showLinkDeck)
                    preferences.setShowControlDeck(updated.showControlDeck)
                    preferences.setShowStreamDeck(updated.showStreamDeck)
                    preferences.setShowTerminalDeck(updated.showTerminalDeck)
                    preferences.setShowAppsDeck(updated.showAppsDeck)
                    preferences.setDockDeckOrder(updated.deckOrder)
                    preferences.setFreeformDockDecks(updated.freeformDecks)
                }
                com.example.data.DockDeckLayoutStyle.COMPACT_GRID -> {
                    preferences.setGridLayoutProfile(updated)
                }
            }
        }
    }

    fun setShowDeck(
        deckId: com.example.data.DockDeckId,
        visible: Boolean,
        forStyle: com.example.data.DockDeckLayoutStyle = settings.value.dockDeckLayoutStyle
    ) {
        updateProfileForStyle(forStyle) { it.withDeckVisible(deckId, visible) }
    }

    fun setShowStreamDeck(
        visible: Boolean,
        forStyle: com.example.data.DockDeckLayoutStyle = settings.value.dockDeckLayoutStyle
    ) {
        setShowDeck(com.example.data.DockDeckId.STREAM, visible, forStyle)
    }

    fun setShowControlDeck(
        visible: Boolean,
        forStyle: com.example.data.DockDeckLayoutStyle = settings.value.dockDeckLayoutStyle
    ) {
        setShowDeck(com.example.data.DockDeckId.CONTROL, visible, forStyle)
    }

    fun setShowLinkDeck(
        visible: Boolean,
        forStyle: com.example.data.DockDeckLayoutStyle = settings.value.dockDeckLayoutStyle
    ) {
        setShowDeck(com.example.data.DockDeckId.LINK, visible, forStyle)
    }

    fun setShowTerminalDeck(
        visible: Boolean,
        forStyle: com.example.data.DockDeckLayoutStyle = settings.value.dockDeckLayoutStyle
    ) {
        setShowDeck(com.example.data.DockDeckId.TERMINAL, visible, forStyle)
    }

    fun setShowAppsDeck(
        visible: Boolean,
        forStyle: com.example.data.DockDeckLayoutStyle = settings.value.dockDeckLayoutStyle
    ) {
        setShowDeck(com.example.data.DockDeckId.APPS, visible, forStyle)
    }

    fun setDockDeckOrder(
        order: List<com.example.data.DockDeckId>,
        forStyle: com.example.data.DockDeckLayoutStyle = settings.value.dockDeckLayoutStyle
    ) {
        val normalized = com.example.data.DockDeckId.normalizeOrder(order)
        updateProfileForStyle(forStyle) { it.copy(deckOrder = normalized) }
    }

    fun moveDockDeck(
        deckId: com.example.data.DockDeckId,
        delta: Int,
        forStyle: com.example.data.DockDeckLayoutStyle = settings.value.dockDeckLayoutStyle
    ) {
        if (delta == 0) return
        val profile = settings.value.profileFor(forStyle)
        val current = com.example.data.DockDeckId.normalizeOrder(profile.deckOrder).toMutableList()
        val idx = current.indexOf(deckId)
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, current.lastIndex)
        if (target == idx) return
        val moved = current.removeAt(idx)
        current.add(target, moved)
        updateProfileForStyle(forStyle) { it.copy(deckOrder = current) }
    }

    fun setDockDeckLayoutStyle(style: com.example.data.DockDeckLayoutStyle) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setDockDeckLayoutStyle(style) }
    }

    fun toggleDockDeckExpanded(deckId: com.example.data.DockDeckId) {
        val current = settings.value.dockExpandedDeckIds
        val updatedExpanded = if (deckId.id in current) current - deckId.id else current + deckId.id
        val currentConfig = resolvedTileConfig(deckId)
        val nextOrientation = if (deckId.id in updatedExpanded) {
            com.example.data.DockTileOrientation.HORIZONTAL
        } else {
            com.example.data.DockTileOrientation.COMPACT
        }
        val updatedMap = settings.value.dockTileConfigs.toMutableMap().apply {
            this[deckId.id] = currentConfig.copy(orientation = nextOrientation)
        }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setDockExpandedDeckIds(updatedExpanded)
            preferences.setDockTileConfigs(updatedMap)
        }
    }

    private fun resolvedTileConfig(deckId: com.example.data.DockDeckId): com.example.data.DockTileCustomConfig {
        val stored = settings.value.dockTileConfigs[deckId.id]
        if (stored != null) return stored
        val fallbackOrientation = if (deckId.id in settings.value.dockExpandedDeckIds) {
            com.example.data.DockTileOrientation.HORIZONTAL
        } else {
            com.example.data.DockTileOrientation.COMPACT
        }
        return com.example.data.DockTileCustomConfig(orientation = fallbackOrientation)
    }

    fun updateDockTileConfig(
        deckId: com.example.data.DockDeckId,
        config: com.example.data.DockTileCustomConfig
    ) {
        val updatedMap = settings.value.dockTileConfigs.toMutableMap().apply {
            this[deckId.id] = config
        }
        val currentExpanded = settings.value.dockExpandedDeckIds
        val updatedExpanded = if (config.orientation.isFullWidth) {
            currentExpanded + deckId.id
        } else {
            currentExpanded - deckId.id
        }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setDockTileConfigs(updatedMap)
            preferences.setDockExpandedDeckIds(updatedExpanded)
        }
    }

    fun cycleDockTileOrientation(deckId: com.example.data.DockDeckId) {
        val current = resolvedTileConfig(deckId)
        updateDockTileConfig(deckId, current.copy(orientation = current.orientation.next()))
    }

    fun upsertFreeformDockDeck(
        deck: com.example.data.FreeformDockDeck,
        forStyle: com.example.data.DockDeckLayoutStyle = settings.value.dockDeckLayoutStyle
    ) {
        updateProfileForStyle(forStyle) { profile ->
            val current = profile.freeformDecks.toMutableList()
            val idx = current.indexOfFirst { it.id == deck.id }
            if (idx >= 0) {
                current[idx] = deck
            } else {
                current.add(deck)
            }
            profile.copy(freeformDecks = current)
        }
    }

    fun deleteFreeformDockDeck(
        deckId: String,
        forStyle: com.example.data.DockDeckLayoutStyle = settings.value.dockDeckLayoutStyle
    ) {
        updateProfileForStyle(forStyle) { profile ->
            profile.copy(freeformDecks = profile.freeformDecks.filterNot { it.id == deckId })
        }
    }

    fun moveFreeformDockDeck(
        deckId: String,
        delta: Int,
        forStyle: com.example.data.DockDeckLayoutStyle = settings.value.dockDeckLayoutStyle
    ) {
        if (delta == 0) return
        updateProfileForStyle(forStyle) { profile ->
            val current = profile.freeformDecks.toMutableList()
            val idx = current.indexOfFirst { it.id == deckId }
            if (idx < 0) return@updateProfileForStyle profile
            val target = (idx + delta).coerceIn(0, current.lastIndex)
            if (target == idx) return@updateProfileForStyle profile
            val moved = current.removeAt(idx)
            current.add(target, moved)
            profile.copy(freeformDecks = current)
        }
    }

    fun setFreeformDockDeckVisible(
        deckId: String,
        visible: Boolean,
        forStyle: com.example.data.DockDeckLayoutStyle = settings.value.dockDeckLayoutStyle
    ) {
        updateProfileForStyle(forStyle) { profile ->
            profile.copy(
                freeformDecks = profile.freeformDecks.map {
                    if (it.id == deckId) it.copy(isVisible = visible) else it
                }
            )
        }
    }

    fun cycleFreeformDeckOrientation(
        deckId: String,
        forStyle: com.example.data.DockDeckLayoutStyle = settings.value.dockDeckLayoutStyle
    ) {
        updateProfileForStyle(forStyle) { profile ->
            profile.copy(
                freeformDecks = profile.freeformDecks.map {
                    if (it.id == deckId) it.copy(orientation = it.orientation.next()) else it
                }
            )
        }
    }

    fun cycleFreeformDeckOption(
        deckId: String,
        forStyle: com.example.data.DockDeckLayoutStyle = settings.value.dockDeckLayoutStyle
    ) {
        updateProfileForStyle(forStyle) { profile ->
            profile.copy(
                freeformDecks = profile.freeformDecks.map { deck ->
                    if (deck.id != deckId) deck else {
                        val opts = deck.resolvedOptions()
                        if (opts.size <= 1) deck else {
                            val curIdx = opts.indexOfFirst { it.key == deck.actionKey }.coerceAtLeast(0)
                            val next = opts[(curIdx + 1) % opts.size]
                            deck.copy(actionKey = next.key)
                        }
                    }
                }
            )
        }
    }

    fun toggleLinkQuickSettingById(toggleId: String) {
        val cur = deviceLinkState.value
        when (com.example.data.LinkQuickToggleOption.fromId(toggleId)) {
            com.example.data.LinkQuickToggleOption.MUTE -> {
                val mediaVol = cur.soundMedia.volumes[com.example.core.link.VolumeStreamType.MEDIA]
                val current = mediaVol?.current ?: 0
                val max = (mediaVol?.max ?: 15).coerceAtLeast(1)
                val target = if (current > 0) 0 else (max / 2).coerceAtLeast(1)
                deviceLink.setVolume(com.example.core.link.VolumeStreamType.MEDIA, target)
            }
            com.example.data.LinkQuickToggleOption.AUTO_BRIGHTNESS -> {
                deviceLink.setAutoBrightness(!cur.display.autoBrightness)
            }
            com.example.data.LinkQuickToggleOption.DARK_MODE -> {
                val next = if (cur.display.darkMode == com.example.core.link.DarkModeState.YES) {
                    com.example.core.link.DarkModeState.NO
                } else {
                    com.example.core.link.DarkModeState.YES
                }
                deviceLink.setDarkMode(next)
            }
            com.example.data.LinkQuickToggleOption.NIGHT_LIGHT -> {
                deviceLink.setNightLight(!cur.display.nightLightEnabled)
            }
            com.example.data.LinkQuickToggleOption.BATTERY_SAVER -> {
                deviceLink.setBatterySaver(!cur.powerSystem.batterySaverEnabled)
            }
            com.example.data.LinkQuickToggleOption.AUTO_ROTATE -> {
                deviceLink.setAutoRotation(!cur.display.autoRotation)
            }
            com.example.data.LinkQuickToggleOption.DND -> {
                val next = if (cur.soundMedia.dndMode == com.example.core.link.DndMode.OFF) {
                    com.example.core.link.DndMode.PRIORITY
                } else {
                    com.example.core.link.DndMode.OFF
                }
                deviceLink.setDndMode(next)
            }
            com.example.data.LinkQuickToggleOption.WIFI -> {
                deviceLink.toggleQuickSetting("wifi", !cur.quickToggles.wifiEnabled)
            }
            com.example.data.LinkQuickToggleOption.BLUETOOTH -> {
                deviceLink.toggleQuickSetting("bt", !cur.quickToggles.bluetoothEnabled)
            }
            com.example.data.LinkQuickToggleOption.FIND_DEVICE -> {
                deviceLink.toggleFindDeviceRinging()
            }
            null -> Unit
        }
    }

    fun setDeckHeroBannerStyle(style: com.example.data.DeckHeroBannerStyle) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setDeckHeroBannerStyle(style) }
    }

    fun setCustomHeroBannerFromUri(uri: android.net.Uri) {
        setCustomHeroBannersFromUris(listOf(uri))
    }

    fun setCustomHeroBannersFromUris(uris: List<android.net.Uri>) {
        val limitedUris = uris.take(5)
        if (limitedUris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<DockLinkApplication>()
            val resolver = app.contentResolver
            val savedPaths = mutableListOf<String>()
            val stamp = System.currentTimeMillis()
            var failures = 0
            limitedUris.forEachIndexed { idx, uri ->
                runCatching {
                    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    resolver.openInputStream(uri)?.use { stream ->
                        android.graphics.BitmapFactory.decodeStream(stream, null, bounds)
                    }
                    val maxDim = 1600
                    var sampleSize = 1
                    while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
                        sampleSize *= 2
                    }
                    val decodeOpts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    val bmp = resolver.openInputStream(uri)?.use { stream ->
                        android.graphics.BitmapFactory.decodeStream(stream, null, decodeOpts)
                    } ?: error("Could not read image ${idx + 1}")
                    val destFile = java.io.File(app.filesDir, "custom_hero_banner_${idx}_${stamp}.jpg")
                    java.io.FileOutputStream(destFile).use { out ->
                        bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out)
                    }
                    bmp.recycle()
                    savedPaths += destFile.absolutePath
                }.onFailure { failures += 1 }
            }
            if (savedPaths.isEmpty()) {
                showBanner("Could not load selected banner photos")
                return@launch
            }
            val oldPaths = settings.value.resolvedCustomHeroBannerPaths().toSet()
            oldPaths.filter { it !in savedPaths }.forEach { oldPath ->
                runCatching { java.io.File(oldPath).delete() }
            }
            preferences.setCustomHeroBannerPaths(savedPaths)
            preferences.setDeckHeroBannerStyle(com.example.data.DeckHeroBannerStyle.CUSTOM_IMAGE)
            val msg = if (failures > 0) {
                "Applied ${savedPaths.size} deck banner photo(s) ($failures skipped)"
            } else {
                "Applied ${savedPaths.size} custom deck banner photo(s)"
            }
            showBanner(msg)
        }
    }

    fun clearCustomHeroBanner() {
        viewModelScope.launch(Dispatchers.IO) {
            settings.value.resolvedCustomHeroBannerPaths().forEach { oldPath ->
                runCatching { java.io.File(oldPath).delete() }
            }
            preferences.setCustomHeroBannerPaths(emptyList())
            if (settings.value.deckHeroBannerStyle == com.example.data.DeckHeroBannerStyle.CUSTOM_IMAGE) {
                preferences.setDeckHeroBannerStyle(com.example.data.DeckHeroBannerStyle.STUDIO_DEFAULT)
            }
            showBanner("Custom deck photos removed")
        }
    }

    fun applyStartupGuideAutomation(
        selectedDevices: Set<String>,
        selectedServices: Set<String>,
        onResult: (String) -> Unit = {}
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setStartupGuideSelections(selectedDevices, selectedServices)
            val desktopDeviceIds = setOf("windows_pc", "linux_pc", "mac_steamos")
            val desktopRemoteServiceIds = setOf(
                "home_pc_wol",
                "moonlight",
                "steam_link",
                "windows_rdp",
                "vnc_desktop",
                "rustdesk_extra"
            )
            val usesDesktop = selectedDevices.any { it in desktopDeviceIds } ||
                selectedServices.any { it in desktopRemoteServiceIds }

            val cur = settings.value
            val pcRemoteModeIds = RemoteMode.entries.filter { it.isPcRemote }.map { it.id }.toSet()

            if (!usesDesktop) {
                preferences.setGloballyHiddenModeIds(cur.globallyHiddenModeIds + pcRemoteModeIds)
                preferences.setStreamDeckModeScope(com.example.data.StreamDeckModeScope.ADB_MODES)
                remoteDesktopClients.updateExtraRemoteConfig { cfg ->
                    cfg.copy(
                        disabledProtocols = cfg.disabledProtocols +
                            com.example.core.remotedesktop.ExtraRemoteProtocol.entries.map { it.id }
                    )
                }
                setModuleEnabledQuietly(DynamicModuleIds.FEATURE_MOONLIGHT, false)
                setModuleEnabledQuietly(DynamicModuleIds.FEATURE_FREERDP, false)
                setModuleEnabledQuietly(DynamicModuleIds.FEATURE_VNC, false)
                setModuleEnabledQuietly(DynamicModuleIds.FEATURE_EXTRA_REMOTE, false)
            } else {
                preferences.setGloballyHiddenModeIds(cur.globallyHiddenModeIds - pcRemoteModeIds)
                preferences.setStreamDeckModeScope(com.example.data.StreamDeckModeScope.ALL)
                val enableMoonlight = "moonlight" in selectedServices ||
                    selectedServices.none { it in desktopRemoteServiceIds }
                val enableRdp = "windows_rdp" in selectedServices
                val enableVnc = "vnc_desktop" in selectedServices
                val enableSteam = "steam_link" in selectedServices
                val enableRustDesk = "rustdesk_extra" in selectedServices
                val enableExtraRemote = enableSteam || enableRustDesk

                setModuleEnabledQuietly(DynamicModuleIds.FEATURE_MOONLIGHT, enableMoonlight)
                setModuleEnabledQuietly(DynamicModuleIds.FEATURE_FREERDP, enableRdp)
                setModuleEnabledQuietly(DynamicModuleIds.FEATURE_VNC, enableVnc)
                setModuleEnabledQuietly(DynamicModuleIds.FEATURE_EXTRA_REMOTE, enableExtraRemote)

                remoteDesktopClients.updateExtraRemoteConfig { cfg ->
                    val nextDisabled = cfg.disabledProtocols.toMutableSet()
                    if (enableSteam) nextDisabled.remove(com.example.core.remotedesktop.ExtraRemoteProtocol.STEAM_REMOTE.id)
                    if (enableRustDesk) nextDisabled.remove(com.example.core.remotedesktop.ExtraRemoteProtocol.RUSTDESK.id)
                    cfg.copy(disabledProtocols = nextDisabled)
                }
            }

            setModuleEnabledQuietly(DynamicModuleIds.FEATURE_TAILNET, "tailscale_wg" in selectedServices)
            setModuleEnabledQuietly(DynamicModuleIds.FEATURE_WIREGUARD, "tailscale_wg" in selectedServices)
            setModuleEnabledQuietly(DynamicModuleIds.FEATURE_SYNCTHING, "syncthing" in selectedServices)
            setModuleEnabledQuietly(
                DynamicModuleIds.FEATURE_REMOTE_TOOLS,
                "terminal_ssh" in selectedServices || usesDesktop
            )

            val summary = if (!usesDesktop) {
                "Configured for mobile & wear workflow — desktop apps & modes disabled (re-enable anytime)"
            } else {
                "Configured ${selectedDevices.size} device profile(s) & ${selectedServices.size} service(s)"
            }
            logEvent("GUIDE", summary)
            showBanner(summary)
            onResult(summary)
        }
    }

    private fun setModuleEnabledQuietly(moduleId: String, enabled: Boolean) {
        if (!enabled) {
            when (moduleId) {
                DynamicModuleIds.FEATURE_TAILNET -> {
                    if (embeddedTailnetManager.state.value.isConnected || embeddedTailnetManager.state.value.isConnecting) {
                        embeddedTailnetManager.disconnect { logEvent("TAILNET", it) }
                    }
                }
                DynamicModuleIds.FEATURE_WIREGUARD -> {
                    if (embeddedWireGuardManager.state.value.isConnected || embeddedWireGuardManager.state.value.isConnecting) {
                        embeddedWireGuardManager.disconnect { logEvent("WIREGUARD", it) }
                    }
                }
                DynamicModuleIds.FEATURE_MOONLIGHT -> {
                    if (moonlightSessionClient.state.value.isStreaming) {
                        moonlightSessionClient.stopStream(quitRemoteApp = false) { logEvent("MOONLIGHT", it) }
                    }
                }
                DynamicModuleIds.FEATURE_VNC -> {
                    if (vncSessionClient.state.value.isConnected || vncSessionClient.state.value.isConnecting) {
                        vncSessionClient.disconnect { logEvent("VNC", it) }
                    }
                }
                DynamicModuleIds.FEATURE_FREERDP -> {
                    if (freeRdpSessionClient.state.value.isConnected || freeRdpSessionClient.state.value.isConnecting) {
                        freeRdpSessionClient.disconnect { logEvent("FREERDP", it) }
                    }
                }
                DynamicModuleIds.FEATURE_EXTRA_REMOTE -> {
                    _embeddedStreamWebSession.value = null
                    if (extraRemoteClient.state.value.isKvmConnected) {
                        extraRemoteClient.disconnectKvm { logEvent("EXTRA_REMOTE", it) }
                    }
                }
            }
        }
        featureModuleManager.setModuleEnabled(moduleId, enabled) { _, message ->
            logEvent("MODULE", message)
        }
    }

    fun setShareTelemetryWithPeers(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setShareTelemetryWithPeers(enabled) }
        logEvent("LINK", if (enabled) "Peer telemetry sharing enabled" else "Peer telemetry sharing paused")
    }

    fun setBackgroundTelemetryEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setBackgroundTelemetryEnabled(enabled) }
        val mins = settings.value.backgroundTelemetryIntervalMinutes
        logEvent("LINK", if (enabled) "${mins}m background telemetry sync enabled" else "Background telemetry sync paused")
    }

    fun setBackgroundTelemetryIntervalMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 60)
        viewModelScope.launch(Dispatchers.IO) { preferences.setBackgroundTelemetryIntervalMinutes(clamped) }
        logEvent("POWER", "Telemetry sync interval set to ${clamped}m")
    }

    fun setPeerTelemetryPermission(deviceKey: String, allowed: Boolean) =
        fleetTelemetry.setPeerTelemetryPermission(deviceKey, allowed)

    fun setPeerClipboardPermission(deviceKey: String, allowed: Boolean) =
        fleetTelemetry.setPeerClipboardPermission(deviceKey, allowed)

    fun isClipboardAllowedForActiveLinkTarget(): Boolean =
        fleetTelemetry.isClipboardAllowedForDevice(
            connectedPeer = linkTransportState.value.connectedPeer,
            connectedEndpoint = adbClient.connectedEndpoint.value,
            isControllingLocalDevice = linkTransportState.value.isControllingLocalDevice
        )

    fun pushLinkClipboard(overrideText: String? = null) {
        val allowed = isClipboardAllowedForActiveLinkTarget()
        val textToSend = overrideText?.takeIf { it.isNotBlank() } ?: run {
            val cm = getApplication<DockLinkApplication>()
                .getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            cm?.primaryClip?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)
                ?.coerceToText(getApplication<DockLinkApplication>())
                ?.toString()
                .orEmpty()
        }
        deviceLink.pushClipboard(textToSend, isAllowed = allowed)
    }

    fun pullLinkClipboard() {
        val allowed = isClipboardAllowedForActiveLinkTarget()
        deviceLink.pullClipboard(isAllowed = allowed) { pulled ->
            viewModelScope.launch(Dispatchers.Main) {
                runCatching {
                    val cm = getApplication<DockLinkApplication>()
                        .getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    cm?.setPrimaryClip(android.content.ClipData.newPlainText("DockLink", pulled))
                }
            }
        }
    }

    fun setPinnedHeaderDeviceKey(deviceKey: String) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setPinnedHeaderDeviceKey(deviceKey)
        }
    }

    fun setLinkLiveAutoSyncEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setLinkLiveAutoSyncEnabled(enabled)
        }
        logEvent("LINK", if (enabled) "Live auto-sync enabled" else "Live auto-sync paused")
    }

    fun resolveTelemetryPermissionPrompt(allowed: Boolean) =
        fleetTelemetry.resolveTelemetryPermissionPrompt(allowed)

    fun refreshAllPeerTelemetry(silent: Boolean = false) =
        fleetTelemetry.refreshAllPeerTelemetry(silent)

    fun saveDockLinkPeerAsProfile(telemetry: com.example.core.link.PeerDeviceTelemetry) =
        fleetTelemetry.saveDockLinkPeerAsProfile(telemetry)

    fun saveDiscoveredLinkPeerAsProfile(peer: com.example.core.link.transports.DiscoveredLinkPeer) {
        viewModelScope.launch(Dispatchers.IO) {
            profileCoordinator.onLinkPeerConnected(peer = peer, remoteHardwareId = "", remoteModel = "")
            showBanner("Saved ${peer.name} to Devices")
        }
    }

    fun setPinchCalibration(thresholdMs2: Float, gyroGate: Float) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setPinchCalibration(thresholdMs2, gyroGate) }
    }

    fun setNaturalScroll(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setNaturalScroll(enabled) }
    }

    fun setTrackpadAccelCurve(curve: TrackpadAccelCurve) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setTrackpadAccelCurve(curve) }
    }

    fun setWearShowClockHeader(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setWearShowClockHeader(enabled) }
    }

    fun setWatchQuickCardCount(count: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setWatchQuickCardCount(count)
        }
    }

    fun setWatchQuickShortcutSlot(slotIndex: Int, shortcut: com.example.core.wear.WatchQuickShortcut) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setWatchQuickShortcutSlot(slotIndex, shortcut)
        }
    }

    fun resetWatchQuickShortcuts() {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.resetWatchQuickShortcuts()
        }
    }

    fun saveWatchHubEndpoint(host: String, port: Int, pin: String) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setWatchHubEndpoint(host, port, pin)
            logEvent("WEAR", "Saved Watch Hub target -> ${host.trim()}:$port")
        }
    }

    fun resetAllSettingsToDefaults() {
        viewModelScope.launch(Dispatchers.IO) {
            settings.value.resolvedCustomHeroBannerPaths().forEach { oldPath ->
                runCatching { java.io.File(oldPath).delete() }
            }
            deviceLink.transportRouter.securityPolicy.allowDestructiveRemoteCommands = false
            com.example.ui.components.ControllerSkinState.update(
                getApplication(),
                com.example.ui.components.ControllerSkin.DOCK
            )
            com.example.ui.components.ControllerSkinState.updateTactilePress(
                getApplication(),
                true
            )
            preferences.resetSettingsToDefaults()
            val defaultRatio = _uiState.value.aspectRatioOptions.firstOrNull { it.isNative }
                ?: AspectRatioOption.DEFAULT_16_9
            updateStreamConfig {
                it.withDisplayGeometry(tier = ResolutionTier.P1080, ratioOption = defaultRatio)
                    .copy(
                        maxFps = 60,
                        scrcpyPort = 27183,
                        lowLatencyDecoder = true,
                        videoCodec = VideoCodecType.AUTO
                    )
            }
            logEvent("SETTINGS", "Restored app settings to defaults")
            showBanner("Settings restored to defaults")
        }
    }

    fun applyStreamPreset(preset: StreamPreset) {
        val mode = RemoteMode.fromId(preset.modeId)
        _uiState.update { state ->
            state.copy(
                streamConfig = state.streamConfig.copy(
                    mode = mode,
                    width = preset.width,
                    height = preset.height,
                    dpi = preset.dpi,
                    maxFps = preset.maxFps,
                    bitrateMbps = preset.bitrateMbps.toFloat()
                )
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setLastRemoteModeId(mode.id)
        }
        syncWidgetRuntimeStatus()
        showBanner("Applied profile: ${preset.label}")
    }

    fun saveCurrentAsStreamPreset(label: String) {
        val cleanLabel = label.trim().take(24)
        if (cleanLabel.isBlank()) return
        val cfg = _uiState.value.streamConfig
        val created = StreamPreset(
            id = "custom_${System.currentTimeMillis()}",
            label = cleanLabel,
            modeId = cfg.mode.id,
            width = cfg.width,
            height = cfg.height,
            dpi = cfg.dpi,
            maxFps = cfg.maxFps,
            bitrateMbps = if (cfg.bitrateMbps <= 0f) 0 else cfg.bitrateMbps.toInt().coerceIn(1, 60),
            isBuiltIn = false
        )
        viewModelScope.launch(Dispatchers.IO) {
            val next = settings.value.customStreamPresets + created
            preferences.setCustomStreamPresets(next)
            showBanner("Saved profile: $cleanLabel")
        }
    }

    fun deleteStreamPreset(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val next = settings.value.customStreamPresets.filterNot { it.id == id }
            preferences.setCustomStreamPresets(next)
            showBanner("Profile removed")
        }
    }

    fun applyCustomDockMode(customMode: CustomDockMode) {
        val nextConfig = customMode.applyTo(_uiState.value.streamConfig)
        _uiState.update {
            it.copy(
                streamConfig = nextConfig,
                activeCustomModeId = customMode.id
            )
        }
        val activeKey = currentActiveDeviceKey()
        val nextProfile = DeviceStreamProfile.fromConfig(nextConfig)
        sessionModeProfiles[nextConfig.mode.id] = nextProfile
        if (!activeKey.isNullOrBlank()) {
            sessionModeProfiles["$activeKey#${nextConfig.mode.id}"] = nextProfile
        }
        logEvent(
            "SCRCPY",
            "Switched to custom mode ${customMode.name} (${nextConfig.width}x${nextConfig.height} @ ${StreamConfig.formatFpsLabel(nextConfig.maxFps)})"
        )
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setLastRemoteModeId(nextConfig.mode.id)
        }
        if (nextConfig.mode == RemoteMode.GAME_MODE && adbClient.isConnected() && _uiState.value.targetApps.isEmpty()) {
            loadTargetApps()
        }
        syncWidgetRuntimeStatus()
        showBanner("Mode: ${customMode.name}")
    }

    fun saveCustomDockMode(mode: CustomDockMode) {
        viewModelScope.launch(Dispatchers.IO) {
            val existing = settings.value.customDockModes
            val updated = if (existing.any { it.id == mode.id }) {
                existing.map { if (it.id == mode.id) mode else it }
            } else {
                existing + mode
            }
            preferences.setCustomDockModes(updated)
            applyCustomDockMode(mode)
        }
    }

    fun deleteCustomDockMode(id: String) {
        removeStreamMode(modeId = id, isCustomMode = true, scopeAllProfiles = true)
    }

    fun removeStreamMode(modeId: String, isCustomMode: Boolean, scopeAllProfiles: Boolean) {
        val cleanId = modeId.trim()
        if (cleanId.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val curSettings = preferences.settingsFlow.first()
            val activeKey = currentActiveDeviceKey()
            val activeProfile = resolveActiveAdbProfile(curSettings, activeKey)

            val currentEffectiveHidden = curSettings.globallyHiddenModeIds + (activeProfile?.hiddenModeIds ?: emptySet())
            val visibleBuiltInCount = RemoteMode.entries.count { it.id !in currentEffectiveHidden }
            val visibleCustomCount = curSettings.customDockModes.count { it.id !in currentEffectiveHidden }
            val totalVisible = visibleBuiltInCount + visibleCustomCount
            if (totalVisible <= 1) {
                showBanner("Keep at least one stream mode visible")
                return@launch
            }

            if (scopeAllProfiles) {
                if (isCustomMode) {
                    val updatedCustoms = curSettings.customDockModes.filterNot { it.id == cleanId }
                    preferences.setCustomDockModes(updatedCustoms)
                    if (cleanId in curSettings.globallyHiddenModeIds) {
                        preferences.setGloballyHiddenModeIds(curSettings.globallyHiddenModeIds - cleanId)
                    }
                    curSettings.savedDeviceProfiles
                        .filter { cleanId in it.hiddenModeIds }
                        .forEach { profile ->
                            preferences.updateSavedDeviceProfile(profile.profileId) {
                                it.copy(hiddenModeIds = it.hiddenModeIds - cleanId)
                            }
                        }
                    showBanner("Removed mode from all profiles")
                } else {
                    val nextGlobal = curSettings.globallyHiddenModeIds + cleanId
                    preferences.setGloballyHiddenModeIds(nextGlobal)
                    val extraProto = RemoteMode.entries.firstOrNull { it.id == cleanId }?.toExtraRemoteProtocolOrNull()
                    if (extraProto != null) {
                        val extraCfg = curSettings.extraRemoteConfig
                        preferences.setExtraRemoteConfig(
                            extraCfg.copy(hiddenProtocols = extraCfg.hiddenProtocols + extraProto.id)
                        )
                    }
                    showBanner("Hidden mode across all profiles")
                }
            } else {
                val targetProfile = ensureProfileForActiveDevice(curSettings, activeKey)
                if (targetProfile == null) {
                    if (isCustomMode) {
                        preferences.setCustomDockModes(curSettings.customDockModes.filterNot { it.id == cleanId })
                    } else {
                        preferences.setGloballyHiddenModeIds(curSettings.globallyHiddenModeIds + cleanId)
                        val extraProto = RemoteMode.entries.firstOrNull { it.id == cleanId }?.toExtraRemoteProtocolOrNull()
                        if (extraProto != null) {
                            val extraCfg = curSettings.extraRemoteConfig
                            preferences.setExtraRemoteConfig(
                                extraCfg.copy(hiddenProtocols = extraCfg.hiddenProtocols + extraProto.id)
                            )
                        }
                    }
                    showBanner("Mode removed")
                } else {
                    preferences.updateSavedDeviceProfile(targetProfile.profileId) { existing ->
                        existing.copy(
                            hiddenModeIds = existing.hiddenModeIds + cleanId,
                            lastSeenAtMs = System.currentTimeMillis()
                        )
                    }
                    showBanner("Removed for ${targetProfile.displayName}")
                }
            }

            val updatedSettings = preferences.settingsFlow.first()
            val refreshedProfile = resolveActiveAdbProfile(updatedSettings, activeKey)
            val effectiveHiddenAfter = updatedSettings.globallyHiddenModeIds + (refreshedProfile?.hiddenModeIds ?: emptySet())
            val state = _uiState.value
            val wasActiveCustom = state.activeCustomModeId == cleanId
            val wasActiveBuiltIn = !isCustomMode && state.activeCustomModeId == null && state.streamConfig.mode.id == cleanId
            if (wasActiveCustom || wasActiveBuiltIn) {
                if (_embeddedStreamWebSession.value?.mode?.id == cleanId) {
                    _embeddedStreamWebSession.value = null
                }
                val nextBuiltIn = RemoteMode.entries.firstOrNull { it.id !in effectiveHiddenAfter }
                val nextCustom = updatedSettings.customDockModes.firstOrNull { it.id !in effectiveHiddenAfter }
                when {
                    nextBuiltIn != null -> {
                        _uiState.update { it.copy(activeCustomModeId = null) }
                        selectRemoteMode(nextBuiltIn)
                    }
                    nextCustom != null -> applyCustomDockMode(nextCustom)
                    else -> _uiState.update { it.copy(activeCustomModeId = null) }
                }
            }
        }
    }

    fun restoreHiddenStreamModes() {
        viewModelScope.launch(Dispatchers.IO) {
            val curSettings = preferences.settingsFlow.first()
            val activeKey = currentActiveDeviceKey()
            val activeProfile = resolveActiveAdbProfile(curSettings, activeKey)
            if (curSettings.globallyHiddenModeIds.isNotEmpty()) {
                preferences.setGloballyHiddenModeIds(emptySet())
            }
            if (curSettings.extraRemoteConfig.hiddenProtocols.isNotEmpty()) {
                preferences.setExtraRemoteConfig(curSettings.extraRemoteConfig.copy(hiddenProtocols = emptySet()))
            }
            if (activeProfile != null && activeProfile.hiddenModeIds.isNotEmpty()) {
                preferences.updateSavedDeviceProfile(activeProfile.profileId) {
                    it.copy(hiddenModeIds = emptySet())
                }
            }
            showBanner("Restored hidden stream modes")
        }
    }

    private fun resolveActiveAdbProfile(
        curSettings: DockSettings,
        activeKey: String?
    ): SavedDeviceProfile? {
        val activeId = profileCoordinator.activeAdbProfileId.value
        if (!activeId.isNullOrBlank()) {
            curSettings.savedDeviceProfiles.firstOrNull { it.profileId == activeId }?.let { return it }
        }
        if (!activeKey.isNullOrBlank()) {
            val host = activeKey.substringBefore(":")
            val port = activeKey.substringAfter(":", "5555").toIntOrNull() ?: 5555
            return DeviceProfileMatcher.findForAdb(
                profiles = curSettings.savedDeviceProfiles,
                host = host,
                port = port,
                adbTargetId = _uiState.value.selectedDevice?.id ?: 0L,
                friendlyName = _uiState.value.selectedDevice?.name.orEmpty()
            )
        }
        return null
    }

    private suspend fun ensureProfileForActiveDevice(
        curSettings: DockSettings,
        activeKey: String?
    ): SavedDeviceProfile? {
        resolveActiveAdbProfile(curSettings, activeKey)?.let { return it }
        val device = _uiState.value.selectedDevice
        val host = device?.host ?: activeKey?.substringBefore(":")?.takeIf { it.isNotBlank() } ?: return null
        val port = device?.adbPort ?: activeKey?.substringAfter(":", "5555")?.toIntOrNull() ?: 5555
        val epKey = "$host:$port"
        val displayName = device?.name?.takeIf { it.isNotBlank() } ?: host
        val profileId = DeviceProfileMatcher.makeAdbProfileId(
            hardwareId = "",
            adbTargetId = device?.id ?: 0L,
            host = host,
            port = port
        )
        val created = SavedDeviceProfile(
            profileId = profileId,
            displayName = displayName,
            role = DeviceRole.infer(name = displayName),
            adbHost = host,
            adbPort = port,
            adbTargetId = device?.id ?: 0L,
            tailscaleHost = if (device?.isTailscale == true) host else "",
            legacyEndpointKeys = setOf(epKey),
            lastSeenAtMs = System.currentTimeMillis(),
            updatedAtMs = System.currentTimeMillis()
        )
        preferences.upsertSavedDeviceProfile(created)
        return created
    }

    fun syncWidgetRuntimeStatus() {
        DockLinkRuntimeStatus.isWebHubRunning = webHubBridge.isWebHubRunning.value
        DockLinkRuntimeStatus.webHubPort = webHubBridge.webHubActivePort.value
        DockLinkRuntimeStatus.isStreaming = scrcpyClient.telemetry.value.isStreaming ||
            moonlightSessionClient.state.value.isStreaming ||
            freeRdpSessionClient.state.value.isConnected ||
            vncSessionClient.state.value.isConnected ||
            _embeddedStreamWebSession.value != null ||
            extraRemoteClient.state.value.isKvmConnected
        DockLinkRuntimeStatus.isHidConnected = gamepadHid.isConnected()
        DockLinkRuntimeStatus.activeModeLabel = _uiState.value.streamConfig.mode.title
        DockLinkWidgetProvider.refreshAll(app)
    }

    // --- Dynamic Feature Modules, Embedded Tailnet, Built-in Browser & Moonlight V+ ---

    fun installFeatureModule(moduleId: String) {
        featureModuleManager.installModule(moduleId) { _, message ->
            logEvent("MODULE", message)
            showBanner(message)
        }
    }

    fun setFeatureModuleEnabled(moduleId: String, enabled: Boolean) {
        if (!enabled) {
            when (moduleId) {
                DynamicModuleIds.FEATURE_TAILNET -> {
                    if (embeddedTailnetManager.state.value.isConnected || embeddedTailnetManager.state.value.isConnecting) {
                        embeddedTailnetManager.disconnect { logEvent("TAILNET", it) }
                    }
                }
                DynamicModuleIds.FEATURE_WIREGUARD -> {
                    if (embeddedWireGuardManager.state.value.isConnected || embeddedWireGuardManager.state.value.isConnecting) {
                        embeddedWireGuardManager.disconnect { logEvent("WIREGUARD", it) }
                    }
                }
                DynamicModuleIds.FEATURE_MOONLIGHT -> {
                    if (moonlightSessionClient.state.value.isStreaming) {
                        moonlightSessionClient.stopStream(quitRemoteApp = false) { logEvent("MOONLIGHT", it) }
                    }
                }
                DynamicModuleIds.FEATURE_VNC -> {
                    if (vncSessionClient.state.value.isConnected || vncSessionClient.state.value.isConnecting) {
                        vncSessionClient.disconnect { logEvent("VNC", it) }
                    }
                }
                DynamicModuleIds.FEATURE_FREERDP -> {
                    if (freeRdpSessionClient.state.value.isConnected || freeRdpSessionClient.state.value.isConnecting) {
                        freeRdpSessionClient.disconnect { logEvent("FREERDP", it) }
                    }
                }
                DynamicModuleIds.FEATURE_EXTRA_REMOTE -> {
                    _embeddedStreamWebSession.value = null
                    if (extraRemoteClient.state.value.isKvmConnected) {
                        extraRemoteClient.disconnectKvm { logEvent("EXTRA_REMOTE", it) }
                    }
                }
            }
        }
        featureModuleManager.setModuleEnabled(moduleId, enabled) { _, message ->
            logEvent("MODULE", message)
            showBanner(message)
        }
    }

    fun setAllFeatureModulesEnabled(enabled: Boolean) {
        if (!enabled) {
            if (embeddedTailnetManager.state.value.isConnected || embeddedTailnetManager.state.value.isConnecting) {
                embeddedTailnetManager.disconnect { logEvent("TAILNET", it) }
            }
            if (embeddedWireGuardManager.state.value.isConnected || embeddedWireGuardManager.state.value.isConnecting) {
                embeddedWireGuardManager.disconnect { logEvent("WIREGUARD", it) }
            }
            if (moonlightSessionClient.state.value.isStreaming) {
                moonlightSessionClient.stopStream(quitRemoteApp = false) { logEvent("MOONLIGHT", it) }
            }
            if (vncSessionClient.state.value.isConnected || vncSessionClient.state.value.isConnecting) {
                vncSessionClient.disconnect { logEvent("VNC", it) }
            }
            if (freeRdpSessionClient.state.value.isConnected || freeRdpSessionClient.state.value.isConnecting) {
                freeRdpSessionClient.disconnect { logEvent("FREERDP", it) }
            }
            _embeddedStreamWebSession.value = null
            if (extraRemoteClient.state.value.isKvmConnected) {
                extraRemoteClient.disconnectKvm { logEvent("EXTRA_REMOTE", it) }
            }
        }
        featureModuleManager.setAllModulesEnabled(enabled) { message ->
            logEvent("MODULE", message)
            showBanner(message)
        }
    }

    fun setTailnetRoutingPreference(pref: ClientRoutingPreference) =
        remoteNetworkTools.setTailnetRoutingPreference(pref)

    fun setMoonlightRoutingPreference(pref: ClientRoutingPreference) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setMoonlightRoutingPreference(pref)
        }
    }

    fun updateEmbeddedTailnetConfig(
        config: EmbeddedTailnetConfig,
        reconnectIfConnected: Boolean = false
    ) = remoteNetworkTools.updateEmbeddedTailnetConfig(config, reconnectIfConnected)

    fun toggleEmbeddedTailnet() = remoteNetworkTools.toggleEmbeddedTailnet()

    fun openInBuiltInBrowser(url: String, title: String = "Built-in Browser") {
        val clean = url.trim()
        if (clean.isBlank()) {
            showBanner("Enter a URL to open in Built-in Browser")
            return
        }
        _builtInBrowserSession.value = BuiltInBrowserSession(
            url = clean,
            title = title.ifBlank { "Built-in Browser" }
        )
    }

    fun closeBuiltInBrowser() {
        _builtInBrowserSession.value = null
    }

    fun openUrlSmart(url: String, label: String = "Web") {
        val clean = url.trim()
        if (clean.isBlank()) return
        val s = settings.value
        val useInApp = embeddedTailnetManager.state.value.isConnected ||
            s.embeddedTailnetConfig.useBuiltInBrowserForTailnet
        if (useInApp) {
            openInBuiltInBrowser(clean, label)
        } else {
            shortcutsAndMedia.openExternalUrl(clean, label)
        }
    }

    fun launchInstalledMoonlightApp() {
        val pkg = settings.value.preferredMoonlightPackage
            .ifBlank { _uiState.value.installedStatus.moonlightPackage }
        val ok = ecosystemLauncher.launchPackageOrFallback(pkg, EcosystemLauncher.URL_MOONLIGHT_STORE)
        if (!ok) showBanner("Could not open Moonlight")
    }

    fun launchInstalledTailscaleApp() = remoteNetworkTools.launchInstalledTailscaleApp()

    fun launchRdpClient(host: String) {
        val target = host.ifBlank { remoteDesktopClients.resolveFreeRdpTargetHost() }
        val preferFreeRdp = settings.value.freeRdpRoutingPreference != ClientRoutingPreference.EXTERNAL_APP
        val ok = ecosystemLauncher.openRdpClient(target, preferFreeRdp = preferFreeRdp)
        if (!ok) showBanner("Install aFreeRDP or Windows App")
    }

    // --- VNC ---
    fun setVncRoutingPreference(pref: ClientRoutingPreference) = remoteDesktopClients.setVncRoutingPreference(pref)
    fun updateVncConfig(transform: (com.example.core.vnc.VncConfig) -> com.example.core.vnc.VncConfig) =
        remoteDesktopClients.updateVncConfig(transform)
    fun selectVncAppPackage(packageName: String) = remoteDesktopClients.selectVncAppPackage(packageName)
    fun probeVncHost() = remoteDesktopClients.probeVncHost()
    fun startVncSession() = remoteDesktopClients.startVncSession()
    fun stopVncSession() = remoteDesktopClients.stopVncSession()
    fun sendVncSpecialAction(action: String) = remoteDesktopClients.sendVncSpecialAction(action)
    fun launchVncApp() = remoteDesktopClients.launchVncApp()

    // --- Windows RD / FreeRDP ---
    fun setFreeRdpRoutingPreference(pref: ClientRoutingPreference) = remoteDesktopClients.setFreeRdpRoutingPreference(pref)
    fun updateFreeRdpConfig(transform: (com.example.core.rdp.FreeRdpConfig) -> com.example.core.rdp.FreeRdpConfig) =
        remoteDesktopClients.updateFreeRdpConfig(transform)
    fun probeFreeRdpHost() = remoteDesktopClients.probeFreeRdpHost()
    fun startFreeRdpSession() = remoteDesktopClients.startFreeRdpSession()
    fun stopFreeRdpSession() = remoteDesktopClients.stopFreeRdpSession()

    // --- WireGuard & Shared VPN Consent ---
    fun setVpnConsentRequester(requester: ((android.content.Intent) -> Unit)?) =
        remoteNetworkTools.setVpnConsentRequester(requester)
    fun onVpnConsentResult(granted: Boolean) = remoteNetworkTools.onVpnConsentResult(granted)
    fun setWireGuardRoutingPreference(pref: ClientRoutingPreference) = remoteNetworkTools.setWireGuardRoutingPreference(pref)
    fun updateEmbeddedWireGuardConfig(
        config: com.example.core.wireguard.EmbeddedWireGuardConfig,
        reconnectIfConnected: Boolean = false
    ) = remoteNetworkTools.updateEmbeddedWireGuardConfig(config, reconnectIfConnected)
    fun toggleEmbeddedWireGuard() = remoteNetworkTools.toggleEmbeddedWireGuard()
    fun launchInstalledWireGuardApp() = remoteNetworkTools.launchInstalledWireGuardApp()

    // --- Syncthing ---
    fun setSyncthingRoutingPreference(pref: ClientRoutingPreference) = remoteNetworkTools.setSyncthingRoutingPreference(pref)
    fun updateSyncthingConfig(transform: (com.example.core.syncthing.SyncthingConfig) -> com.example.core.syncthing.SyncthingConfig) =
        remoteNetworkTools.updateSyncthingConfig(transform)
    fun refreshSyncthing() = remoteNetworkTools.refreshSyncthing()
    fun rescanSyncthing() = remoteNetworkTools.rescanSyncthing()
    fun launchSyncthingApp() = remoteNetworkTools.launchSyncthingApp()

    // --- Self-Hosted Alt IPs ---
    fun updateSelfHostedAltIps(transform: (com.example.core.integrations.SelfHostedAltIpsConfig) -> com.example.core.integrations.SelfHostedAltIpsConfig) =
        remoteNetworkTools.updateSelfHostedAltIps(transform)

    // --- SSH / SFTP / FTP / WebDAV ---
    fun updateRemoteToolsConfig(transform: (com.example.core.remotetools.RemoteToolsConfig) -> com.example.core.remotetools.RemoteToolsConfig) =
        remoteNetworkTools.updateRemoteToolsConfig(transform)
    fun runRemoteToolAction(overrideProtocol: com.example.core.remotetools.RemoteToolProtocol? = null) =
        remoteNetworkTools.runRemoteToolAction(overrideProtocol)
    fun launchExternalSshApp() = remoteNetworkTools.launchExternalSshApp()
    fun executeRemoteSshCommand(command: String) = remoteNetworkTools.executeRemoteSshCommand(command)
    fun navigateRemoteToolsPath(newPath: String) = remoteNetworkTools.navigateRemoteToolsPath(newPath)
    fun uploadRemoteToolsFile(fileName: String, bytes: ByteArray) =
        remoteNetworkTools.uploadRemoteToolsFile(fileName, bytes)
    fun uploadRemoteToolsUri(uri: Uri) = remoteNetworkTools.uploadRemoteToolsUri(uri)
    fun downloadRemoteToolsFile(
        entry: com.example.core.remotetools.RemoteFileEntry,
        onDownloaded: (fileName: String, bytes: ByteArray) -> Unit
    ) = remoteNetworkTools.downloadRemoteToolsFile(entry, onDownloaded)
    fun downloadRemoteToolsToUri(entry: com.example.core.remotetools.RemoteFileEntry, uri: Uri) =
        remoteNetworkTools.downloadRemoteToolsToUri(entry, uri)
    fun trustPendingSshHostKey() = remoteNetworkTools.trustPendingSshHostKey()
    fun createRemoteToolsFolder(folderName: String) = remoteNetworkTools.createRemoteToolsFolder(folderName)
    fun deleteRemoteToolsEntry(entry: com.example.core.remotetools.RemoteFileEntry) =
        remoteNetworkTools.deleteRemoteToolsEntry(entry)

    // --- Automation Routines Engine ---
    fun runAutomationRoutine(routine: com.example.core.automation.AutomationRoutine) =
        remoteNetworkTools.runAutomationRoutine(routine)
    fun cancelAutomationRoutine() = remoteNetworkTools.cancelAutomationRoutine()
    fun addCustomAutomationRoutine(
        name: String,
        description: String,
        steps: List<com.example.core.automation.AutomationStep>
    ) = remoteNetworkTools.addCustomAutomationRoutine(name, description, steps)
    fun deleteCustomAutomationRoutine(routineId: String) = remoteNetworkTools.deleteCustomAutomationRoutine(routineId)

    // --- RustDesk, Xpra, Selkies, NoMachine, Deskflow, Steam Link ---
    fun updateExtraRemoteConfig(transform: (com.example.core.remotedesktop.ExtraRemoteConfig) -> com.example.core.remotedesktop.ExtraRemoteConfig) =
        remoteDesktopClients.updateExtraRemoteConfig(transform)
    fun probeOrConnectExtraRemote(overrideProtocol: com.example.core.remotedesktop.ExtraRemoteProtocol? = null) =
        remoteDesktopClients.probeOrConnectExtraRemote(overrideProtocol)
    fun disconnectDeskflowKvm() = remoteDesktopClients.disconnectDeskflowKvm()
    fun openExtraRemoteWebClient(overrideProtocol: com.example.core.remotedesktop.ExtraRemoteProtocol? = null) =
        remoteDesktopClients.openExtraRemoteWebClient(overrideProtocol)
    fun startExtraRemoteEmbeddedWeb(overrideProtocol: com.example.core.remotedesktop.ExtraRemoteProtocol? = null) =
        remoteDesktopClients.startExtraRemoteEmbeddedWeb(overrideProtocol)
    fun stopExtraRemoteEmbeddedWeb() = remoteDesktopClients.stopExtraRemoteEmbeddedWeb()
    fun openExtraRemoteExternalApp(overrideProtocol: com.example.core.remotedesktop.ExtraRemoteProtocol? = null) =
        remoteDesktopClients.openExtraRemoteExternalApp(overrideProtocol)
    fun launchSteamBigPictureEmbedded() = remoteDesktopClients.launchSteamBigPictureEmbedded()
    fun discoverSteamLinkHosts() = remoteDesktopClients.discoverSteamLinkHosts()
    fun scanRemoteHosts(
        service: com.example.core.network.RemoteDiscoveryService,
        autoSelectIfSingle: Boolean = false
    ) = remoteDesktopClients.scanRemoteHosts(service, autoSelectIfSingle)
    fun selectDiscoveredRemoteHost(
        service: com.example.core.network.RemoteDiscoveryService,
        host: com.example.core.network.DiscoveredRemoteHost
    ) = remoteDesktopClients.selectDiscoveredRemoteHost(service, host)
    fun pairSteamLinkHost(hostOverride: String = "") = remoteDesktopClients.pairSteamLinkHost(hostOverride)
    fun connectSteamLinkClient(hostOverride: String = "", steamAppIdOverride: String = "") =
        remoteDesktopClients.connectSteamLinkClient(hostOverride, steamAppIdOverride)
    fun disconnectSteamLinkClient() = remoteDesktopClients.disconnectSteamLinkClient()
    fun launchMoonlightSteam(steamAppId: String = "") = remoteDesktopClients.launchMoonlightSteam(steamAppId)
    fun saveSteamGameShortcut(appId: String, title: String) =
        remoteDesktopClients.saveSteamGameShortcut(appId, title)
    fun deleteSteamGameShortcut(appId: String) = remoteDesktopClients.deleteSteamGameShortcut(appId)
    fun toggleRemoteAppDisabled(mode: RemoteMode) = remoteDesktopClients.toggleRemoteAppDisabled(mode)
    fun toggleExtraProtocolDisabled(proto: com.example.core.remotedesktop.ExtraRemoteProtocol) =
        remoteDesktopClients.toggleExtraProtocolDisabled(proto)
    fun removeExtraRemoteProtocol(proto: com.example.core.remotedesktop.ExtraRemoteProtocol) =
        remoteDesktopClients.removeExtraRemoteProtocol(proto)
    fun restoreHiddenExtraRemoteProtocols() = remoteDesktopClients.restoreHiddenExtraRemoteProtocols()

    fun openRdpStore() {
        ecosystemLauncher.openSafeUrl(EcosystemLauncher.URL_RDP_STORE)
    }

    fun launchChromeRemoteAppOrBrowser() {
        val openedApp = ecosystemLauncher.openChromeRemoteDesktopAppOnly()
        if (!openedApp) {
            openChromeRemoteInBrowser()
        }
    }

    fun openChromeRemoteInBrowser() {
        openInBuiltInBrowser(EcosystemLauncher.URL_CHROME_REMOTE_WEB, "Chrome Remote Desktop")
    }

    fun openChromeRemoteStore() {
        ecosystemLauncher.openSafeUrl(EcosystemLauncher.URL_CHROME_REMOTE_STORE)
    }

    fun updateMoonlightVPlusConfig(transform: (MoonlightVPlusConfig) -> MoonlightVPlusConfig) =
        remoteDesktopClients.updateMoonlightVPlusConfig(transform)
    fun probeMoonlightHost(host: String) = remoteDesktopClients.probeMoonlightHost(host)
    fun pairMoonlightHost(host: String) = remoteDesktopClients.pairMoonlightHost(host)
    fun openSunshineWebUiInBrowser(host: String = "") = remoteDesktopClients.openSunshineWebUiInBrowser(host)
    fun wakeMoonlightHost(macOverride: String = "") = remoteDesktopClients.wakeMoonlightHost(macOverride)

    fun applyTargetDisplayResolution(width: Int?, height: Int?, dpi: Int?) {
        if (width != null && height != null && width >= 200 && height >= 200) {
            deviceLink.setResolution("${width}x${height}")
            if (dpi != null && dpi in 100..640) {
                deviceLink.setDensity(dpi)
            }
        } else {
            deviceLink.setResolution(null)
            deviceLink.setDensity(null)
        }
    }

    fun startMoonlightEmbeddedStream() = remoteDesktopClients.startMoonlightEmbeddedStream()
    fun stopMoonlightEmbeddedStream(quitRemoteApp: Boolean = false) =
        remoteDesktopClients.stopMoonlightEmbeddedStream(quitRemoteApp)
    fun setMoonlightSyncedBrightness(pct: Int) = remoteDesktopClients.setMoonlightSyncedBrightness(pct)
    fun setRemoteHostVolume(pct: Int) = remoteDesktopClients.setRemoteHostVolume(pct)
    fun toggleRemoteHostMute() = remoteDesktopClients.toggleRemoteHostMute()
    fun refreshRemoteHostVolume() = remoteDesktopClients.refreshRemoteHostVolume()

    fun startScrcpyControlOnly() {
        val host = connectedEndpoint.value?.substringBefore(':')?.trim().orEmpty()
        val port = settings.value.defaultScrcpyPort
        scrcpyClient.startControlOnlySession(host, port) { msg ->
            logEvent("SCRCPY_CTRL", msg)
            showBanner(msg)
        }
    }

    fun sendScrcpyRelativeMouse(dx: Int, dy: Int, wheel: Int = 0) =
        scrcpyClient.sendRelativeMouseDelta(dx, dy, wheel)

    fun setScrcpyMouseButton(buttonBit: Int, pressed: Boolean) =
        scrcpyClient.setVirtualMouseButton(buttonBit, pressed)

    fun sendScrcpyMouseClick(buttonBit: Int) =
        scrcpyClient.sendVirtualMouseClick(buttonBit)

    fun scrcpyExpandNotifications() = scrcpyClient.expandNotificationPanel()
    fun scrcpyRotateDevice() = scrcpyClient.rotateDevice()
    fun scrcpyBackOrWake(pressed: Boolean) = scrcpyClient.sendBackOrScreenOn(pressed)

    fun sendControlScrcpyTouch(action: Int, normX: Float, normY: Float) =
        scrcpyClient.sendTouchNormalized(action, normX, normY)

    fun sendControlScrcpySwipe(x1: Float, y1: Float, x2: Float, y2: Float) =
        scrcpyClient.sendSwipeNormalized(x1, y1, x2, y2)

    fun sendControlScrcpyKey(keyCode: Int) {
        scrcpyClient.sendKeyEvent(keyCode)
        logEvent("SCRCPY", "Sent keyevent $keyCode")
    }

    fun sendControlScrcpyKeyWithMeta(keyCode: Int, metaState: Int) {
        if (metaState == 0) {
            sendControlScrcpyKey(keyCode)
        } else {
            scrcpyClient.sendKeyEventWithMeta(keyCode, metaState)
            logEvent("SCRCPY", "Sent keyevent $keyCode (meta=$metaState)")
        }
    }

    fun sendControlScrcpyKeyAction(keyCode: Int, pressed: Boolean) =
        scrcpyClient.sendKeyAction(keyCode, pressed)

    fun sendControlScrcpyText(text: String) {
        scrcpyClient.sendText(text)
        logEvent("SCRCPY", "Sent text input")
    }

    fun autoReconnectHidIfIdle() {
        bluetoothHidController.autoReconnectLastHostIfIdle()
    }

    fun launchExternalAppFromTerminal(rawTarget: String): Result<String> =
        terminalDelegate.launchExternalAppFromTerminal(rawTarget)

    fun dispatchGameStreamInput(summary: String) =
        deskflowAndRemoteInput.dispatchGameStreamInput(summary)

    fun dispatchRemoteDesktopInput(mode: RemoteMode, summary: String) =
        deskflowAndRemoteInput.dispatchRemoteDesktopInput(mode, summary)

    fun pushLocalClipboardToDeskflow() =
        deskflowAndRemoteInput.pushLocalClipboardToDeskflow()

    fun clearLogs() {
        viewModelScope.launch(Dispatchers.IO) { repository.clearLogs() }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    private fun detectDockDisplayAspectOptions(): List<AspectRatioOption> {
        val (w, h) = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val wm = app.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                val bounds = wm?.maximumWindowMetrics?.bounds
                if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                    bounds.width() to bounds.height()
                } else {
                    val dm = app.resources.displayMetrics
                    dm.widthPixels to dm.heightPixels
                }
            } else {
                val dm = app.resources.displayMetrics
                dm.widthPixels to dm.heightPixels
            }
        }.getOrElse {
            val dm = app.resources.displayMetrics
            dm.widthPixels to dm.heightPixels
        }
        return AspectRatioOption.buildOptionsForDevice(w, h)
    }

    fun showBanner(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    private fun appendShellOutput(line: String) {
        _uiState.update { state ->
            val updated = (state.adbShellOutput + line).takeLast(40)
            state.copy(adbShellOutput = updated)
        }
    }

    private fun logEvent(category: String, message: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.addLog(category, message)
        }
    }

    // --- Independent Share Input Session Management ---

    fun attachPhysicalPads(pads: PhysicalPads?) {
        if (physicalPads === pads && physicalPadsJob?.isActive == true) return
        physicalPadsJob?.cancel()
        physicalPads = pads
        if (pads != null) {
            physicalPadsJob = viewModelScope.launch {
                pads.deviceFlow.collect { list ->
                    _shareInputState.update { it.copy(availablePads = list) }
                    refreshShareInputRouting()
                }
            }
            if (shareInputObserverJob?.isActive != true) {
                shareInputObserverJob = viewModelScope.launch {
                    combine(
                        adbClient.connectionState,
                        gamepadHid.hidState,
                        moonlightSessionClient.state,
                        scrcpyClient.telemetry
                    ) { _, _, _, _ -> Unit }.collect {
                        refreshShareInputRouting()
                    }
                }
            }
            refreshShareInputRouting()
        }
    }

    fun detachPhysicalPads(pads: PhysicalPads?) {
        if (physicalPads === pads) {
            physicalPadsJob?.cancel()
            physicalPadsJob = null
            physicalPads = null
        }
    }

    fun selectShareInputTarget(target: ShareInputTarget) {
        _shareInputState.update { it.copy(target = target) }
        refreshShareInputRouting()
    }

    fun toggleShareInputPad(deviceId: Int) {
        _shareInputState.update { cur ->
            val nextId = if (cur.selectedPadId == deviceId) null else deviceId
            cur.copy(selectedPadId = nextId)
        }
        refreshShareInputRouting()
    }

    fun stopShareInputSession() {
        _shareInputState.update { it.copy(selectedPadId = null, isRoutingActive = false) }
        physicalPads?.route(null, null)
        if (scrcpyClient.isInputPassthroughActive()) {
            scrcpyClient.stopSession()
        }
    }

    private fun refreshShareInputRouting() {
        val pads = physicalPads
        val state = _shareInputState.value
        val availableIds = pads?.devices?.map { it.first } ?: state.availablePads.map { it.first }
        var selectedPadId = state.selectedPadId
        if (selectedPadId != null && availableIds.isNotEmpty() && selectedPadId !in availableIds) {
            selectedPadId = null
        } else if (selectedPadId != null && pads != null && availableIds.isEmpty()) {
            selectedPadId = null
        }
        val targetReady = when (state.target) {
            ShareInputTarget.BLUETOOTH_HID -> bluetoothHidController.state.value.connectedHostAddress != null
            ShareInputTarget.MOONLIGHT -> moonlightSessionClient.state.value.enetConnected
            ShareInputTarget.ADB_UHID -> adbClient.isConnected() &&
                scrcpyClient.telemetry.value.isStreaming &&
                scrcpyClient.telemetry.value.transportLabel.startsWith("UHID") &&
                scrcpyClient.gamepadReady()
        }
        val active = pads != null && selectedPadId != null && targetReady
        if (active) {
            val activeTarget = state.target
            pads?.route(selectedPadId) { p ->
                val lx8 = ((p.lx.coerceIn(-32767, 32767) / 32767f) * 127f).toInt().coerceIn(-127, 127)
                val ly8 = ((p.ly.coerceIn(-32767, 32767) / 32767f) * 127f).toInt().coerceIn(-127, 127)
                val rx8 = ((p.rx.coerceIn(-32767, 32767) / 32767f) * 127f).toInt().coerceIn(-127, 127)
                val ry8 = ((p.ry.coerceIn(-32767, 32767) / 32767f) * 127f).toInt().coerceIn(-127, 127)
                val lt8 = ((p.lt.coerceIn(0, 65535) / 65535f) * 255f).toInt().coerceIn(0, 255)
                val rt8 = ((p.rt.coerceIn(0, 65535) / 65535f) * 255f).toInt().coerceIn(0, 255)
                gamepadHid.updateDsuGamepadState(p.buttons, p.hat, lx8, ly8, rx8, ry8, lt8, rt8)
                when (activeTarget) {
                    ShareInputTarget.BLUETOOTH_HID -> {
                        if (bluetoothHidController.state.value.connectedHostAddress != null) {
                            p.emit(bluetoothHidController::sendGamepadReport16)
                        }
                    }
                    ShareInputTarget.MOONLIGHT -> {
                        if (moonlightSessionClient.state.value.enetConnected) {
                            moonlightSessionClient.sendPad(p)
                        }
                    }
                    ShareInputTarget.ADB_UHID -> {
                        scrcpyClient.forwardHardwareGamepadReport(p.buttons, p.hat, lx8, ly8, rx8, ry8, lt8, rt8)
                    }
                }
            }
        } else {
            pads?.route(null, null)
        }
        _shareInputState.update {
            it.copy(
                selectedPadId = selectedPadId,
                availablePads = pads?.devices ?: it.availablePads,
                isRoutingActive = active
            )
        }
    }

    // --- Profile Backup & Migration (Secrets Redacted) ---

    fun exportProfileBackupJson(): String = com.example.data.ProfileBackupCodec.encode(settings.value)

    fun exportProfileBackupToUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val json = com.example.data.ProfileBackupCodec.encode(settings.value)
                app.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open backup destination")
            }.onSuccess {
                logEvent("BACKUP", "Exported DockLink profile & layout backup (credentials redacted)")
                showBanner("Backup exported (PINs & private keys excluded)")
            }.onFailure { err ->
                val msg = err.message ?: "Export failed"
                logEvent("BACKUP", "Backup export failed: $msg")
                showBanner("Backup export failed: $msg")
            }
        }
    }

    fun importProfileBackupFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val raw = app.contentResolver.openInputStream(uri)?.use { input ->
                    input.readBytes().toString(Charsets.UTF_8)
                } ?: error("Unable to read backup file")
                val payload = com.example.data.ProfileBackupCodec.decode(raw).getOrThrow()
                preferences.importProfileBackup(payload)
                payload
            }.onSuccess { payload ->
                logEvent(
                    "BACKUP",
                    "Restored backup v${payload.schemaVersion}: ${payload.savedDeviceProfiles.size} profiles, " +
                        "${payload.customDockModes.size} modes, ${payload.freeformDockDecks.size} freeform decks"
                )
                showBanner(
                    "Restored ${payload.savedDeviceProfiles.size} profiles & ${payload.customDockModes.size} custom modes"
                )
            }.onFailure { err ->
                val msg = err.message ?: "Invalid backup file"
                logEvent("BACKUP", "Backup restore failed: $msg")
                showBanner("Restore failed: $msg")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        physicalPadsJob?.cancel()
        shareInputObserverJob?.cancel()
        physicalPads?.route(null, null)
        physicalPads = null
        stopLiveTelemetryPolling()
        homeServer.stopHomeServerPerformancePolling()
        deviceLink.release()
        gamepadHid.release()
        mdnsDiscovery.stopDiscovery()
        scrcpyClient.attachSurface(null)
        moonlightSessionClient.attachSurface(null)
        scrcpyClient.stopSession()
        remoteSndcpyAudioReceiver.release()
        shizukuBridge.release()
        moonlightSessionClient.release()
        vncSessionClient.release()
        freeRdpSessionClient.release()
        embeddedTailnetManager.release()
        embeddedWireGuardManager.release()
        syncthingClient.release()
        remoteToolsClient.release()
        automationRunner.cancel()
        extraRemoteClient.release()
        steamLinkClient.stopSession()
        castReceiverDelegate.release()
        webHubBridge.shutdown()
        DockHubForegroundService.stop(app)
    }
}
