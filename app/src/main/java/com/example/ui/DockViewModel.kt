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
import com.example.core.adb.ShizukuBridge
import com.example.core.adb.ShizukuStatus
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.ControllerVibrationEngine
import com.example.core.hid.DsuMotionServer
import com.example.core.hid.DsuServerStatus
import com.example.core.hid.HidControllerProfile
import com.example.core.integrations.EcosystemLauncher
import com.example.core.integrations.HomeServerClient
import com.example.core.integrations.WakeOnLanClient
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

data class DockUiState(
    val streamConfig: StreamConfig = StreamConfig(),
    val aspectRatioOptions: List<AspectRatioOption> = listOf(AspectRatioOption.DEFAULT_16_9),
    val selectedDevice: TargetDeviceEntity? = null,
    val deviceTelemetry: DeviceTelemetry = DeviceTelemetry(),
    val networkSnapshot: NetworkSnapshot = NetworkSnapshot(),
    val hardwareDecoders: List<HardwareCodecInfo> = emptyList(),
    val installedStatus: EcosystemLauncher.InstalledStatus = EcosystemLauncher.InstalledStatus(
        moonlightInstalled = false,
        moonlightPackage = EcosystemLauncher.PKG_MOONLIGHT,
        moonlightForks = emptyList(),
        tailscaleInstalled = false,
        termuxInstalled = false
    ),
    val adbKeyFingerprint: String = "",
    val adbShellOutput: List<String> = listOf(
        "Dock Terminal ready (devices · pkg packages · Wireless ADB). Type 'help' or 'devices'."
    ),
    val terminalOutputByContext: Map<com.example.core.terminal.DockTerminalContext, List<String>> = mapOf(
        com.example.core.terminal.DockTerminalContext.DOCK to listOf(
            "Dock Terminal ready (devices · pkg packages · Wireless ADB). Type 'help' or 'devices'."
        ),
        com.example.core.terminal.DockTerminalContext.STREAM to listOf(
            "Stream Terminal ready (stream start|stop|fps|res|codec · scrcpy · moonlight). Type 'help'."
        ),
        com.example.core.terminal.DockTerminalContext.CONTROL to listOf(
            "Control Terminal ready (hid status · key home|back|play · type <text>). Type 'help'."
        ),
        com.example.core.terminal.DockTerminalContext.LINK to listOf(
            "Link Terminal ready (link status · vol <0-15> · bright <0-100> · find · ADB). Type 'help'."
        )
    ),
    val isPairing: Boolean = false,
    val pairingStatusMessage: String? = null,
    val pairingSucceeded: Boolean = false,
    val targetApps: List<TargetAppEntry> = emptyList(),
    val isLoadingApps: Boolean = false,
    val probeLatenciesMs: Map<Long, Long?> = emptyMap(),
    val probingShortcutIds: Set<Long> = emptySet(),
    val isInstallingSelf: Boolean = false,
    val wearInstallStatus: String? = null,
    val preConnectDisplaySnapshot: TargetDisplaySnapshot? = null,
    val isResettingDisplay: Boolean = false,
    val activeCustomModeId: String? = null,
    val statusBanner: String? = null,
    val localDeviceTelemetry: com.example.core.link.PeerDeviceTelemetry? = null,
    val peerTelemetryMap: Map<String, com.example.core.link.PeerDeviceTelemetry> = emptyMap(),
    val isRefreshingPeerTelemetry: Boolean = false,
    val lastFleetTelemetryRefreshMs: Long = 0L,
    val pendingTelemetryPermissionPrompt: PendingTelemetryPermissionPrompt? = null
)

data class PendingTelemetryPermissionPrompt(
    val profileId: String,
    val displayName: String,
    val host: String = ""
)

data class AppearanceSettings(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val accentPreset: AppAccentPreset = AppAccentPreset.DUCKLING,
    val useDynamicColor: Boolean = false,
    val amoledFullScreen: Boolean = false,
    val keepScreenOn: Boolean = true
)

data class HomeServerUiState(
    val isRefreshingHome: Boolean = false,
    val homeSnapshot: HomeServerClient.HomeSnapshot? = null,
    val homeError: String? = null,
    val lastHomeUpdatedMs: Long = 0L,
    val isPollingPerformance: Boolean = false,
    val performancePaused: Boolean = false,
    val telemetry: HomeServerClient.TelemetrySnapshot? = null,
    val telemetryError: String? = null,
    val isLoadingNetwork: Boolean = false,
    val networkSnapshot: HomeServerClient.NetworkSnapshotData? = null,
    val networkError: String? = null,
    val pingingPeerIp: String? = null,
    val pingStatusText: String? = null
)

data class BuiltInBrowserSession(
    val url: String,
    val title: String = "Built-in Browser"
)

data class EmbeddedStreamWebSession(
    val mode: RemoteMode,
    val url: String,
    val label: String
)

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
    val powerBudgetState: StateFlow<PowerBudgetState> = powerBudgetManager.state
    val moonlightHostState: StateFlow<com.example.core.moonlight.MoonlightHostState> = moonlightHostServer.state

    private val _uiState = MutableStateFlow(DockUiState())
    val uiState: StateFlow<DockUiState> = _uiState.asStateFlow()

    private val _builtInBrowserSession = MutableStateFlow<BuiltInBrowserSession?>(null)
    val builtInBrowserSession: StateFlow<BuiltInBrowserSession?> = _builtInBrowserSession.asStateFlow()

    private val _embeddedStreamWebSession = MutableStateFlow<EmbeddedStreamWebSession?>(null)
    val embeddedStreamWebSession: StateFlow<EmbeddedStreamWebSession?> = _embeddedStreamWebSession.asStateFlow()

    private val remoteHostDiscovery = com.example.core.network.RemoteHostDiscovery(app)
    private val _discoveredRemoteHosts = MutableStateFlow<Map<String, List<com.example.core.network.DiscoveredRemoteHost>>>(emptyMap())
    val discoveredRemoteHosts: StateFlow<Map<String, List<com.example.core.network.DiscoveredRemoteHost>>> =
        _discoveredRemoteHosts.asStateFlow()
    private val _scanningRemoteServices = MutableStateFlow<Set<String>>(emptySet())
    val scanningRemoteServices: StateFlow<Set<String>> = _scanningRemoteServices.asStateFlow()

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

    private val localTelemetryCollector = com.example.core.link.LocalTelemetryCollector(app)
    private val peerTelemetryPoller = com.example.core.link.DockLinkPeerTelemetryPoller()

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
        localTelemetryJsonProvider = { collectAndStoreLocalTelemetry().toJson() },
        isTelemetryRequesterAllowed = { requesterId, clientIp -> isTelemetryRequesterAllowed(requesterId, clientIp) },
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

    private val remoteInstall: AdbRemoteInstallDelegate = AdbRemoteInstallDelegate(
        app = app,
        scope = viewModelScope,
        adbClient = adbClient,
        isInstallingProvider = { _uiState.value.isInstallingSelf },
        onInstallingChanged = { installing -> _uiState.update { it.copy(isInstallingSelf = installing) } },
        onWearInstallStatusChanged = { status -> _uiState.update { it.copy(wearInstallStatus = status) } },
        onLoadingAppsChanged = { loading -> _uiState.update { it.copy(isLoadingApps = loading) } },
        onTargetAppsLoaded = { apps -> _uiState.update { it.copy(targetApps = apps) } },
        logEvent = ::logEvent,
        appendShellOutput = ::appendShellOutput,
        showBanner = ::showBanner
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
    val syncthingState: StateFlow<com.example.core.syncthing.SyncthingState> = syncthingClient.state
    val remoteToolsState: StateFlow<com.example.core.remotetools.RemoteToolsState> = remoteToolsClient.state
    val extraRemoteState: StateFlow<com.example.core.remotedesktop.ExtraRemoteState> = extraRemoteClient.state
    val steamLinkState: StateFlow<com.example.core.steam.SteamLinkSessionState> = steamLinkClient.state
    private val automationRunner = com.example.core.automation.AutomationRoutineRunner(viewModelScope)
    val automationRunState: StateFlow<com.example.core.automation.AutomationRunState> = automationRunner.state

    @Volatile private var deskflowCursorX: Int = 540
    @Volatile private var deskflowCursorY: Int = 960
    @Volatile private var deskflowPrimaryDown: Boolean = false
    @Volatile private var lastDeskflowClipboardText: String = ""

    init {
        deviceLink.onProfileConnected = { profile -> maybePromptTelemetryPermission(profile) }
        moonlightSessionClient.motionSnapshotProvider = { gamepadHid.latestMotionSnapshot() }
        val dm = app.resources.displayMetrics
        extraRemoteClient.deskflowScreenWidth = dm.widthPixels.coerceAtLeast(320)
        extraRemoteClient.deskflowScreenHeight = dm.heightPixels.coerceAtLeast(320)
        deskflowCursorX = extraRemoteClient.deskflowScreenWidth / 2
        deskflowCursorY = extraRemoteClient.deskflowScreenHeight / 2
        extraRemoteClient.onDeskflowInput = { event ->
            handleIncomingDeskflowEvent(event)
        }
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
            deviceLink.transportRouter.setHostServerEnabled(savedSettings.linkHostServerEnabled)
            deviceLink.selectTransport(
                com.example.core.link.transports.LinkTransportType.fromId(savedSettings.lastLinkTransportId)
            )
            if (savedSettings.autoConnectLinkPeer) {
                deviceLink.scanPeers(savedDevicesList)
            }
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
        viewModelScope.launch(Dispatchers.IO) {
            val cached = com.example.core.link.PeerDeviceTelemetry.decodeMap(
                settings.value.cachedPeerTelemetryRaw
            )
            if (cached.isNotEmpty()) {
                _uiState.update { it.copy(peerTelemetryMap = cached) }
            }
            collectAndStoreLocalTelemetry()
            delay(1_200L)
            refreshAllPeerTelemetry(silent = true)
            while (isActive) {
                delay(com.example.core.link.DOCKLINK_TELEMETRY_INTERVAL_MS)
                if (settings.value.backgroundTelemetryEnabled) {
                    collectAndStoreLocalTelemetry()
                    refreshAllPeerTelemetry(silent = true)
                }
            }
        }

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

    // --- Wireless ADB Connection & Reconnect ---

    private suspend fun connectWithDynamicPortRecovery(
        device: TargetDeviceEntity
    ): Pair<TargetDeviceEntity, Result<String>> {
        val initialResult = adbClient.connect(device.host, device.adbPort)
        if (initialResult.isSuccess || userRequestedAdbDisconnect) {
            return device to initialResult
        }

        appendShellOutput("Port ${device.adbPort} unavailable — checking mDNS for updated Wireless Debugging port...")
        val discoveredPort = mdnsDiscovery.discoverConnectPortForHost(device.host, timeoutMs = 3_500L)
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
            !st.isInstalled -> showBanner("Use Embedded Local ADB (127.0.0.1) below or install Shizuku")
            !st.isBinderAlive -> showBanner("Start Shizuku service or connect Embedded Local ADB below")
            requested -> logEvent("SHIZUKU", "Requested Shizuku runtime permission")
        }
    }

    fun pairEmbeddedLocalAdb(pairingPort: Int, pairingCode: String) {
        viewModelScope.launch {
            val res = shizukuBridge.pairEmbeddedLocalAdb(pairingPort, pairingCode)
            res.fold(
                onSuccess = {
                    logEvent("SHIZUKU", "Paired embedded local ADB on 127.0.0.1:$pairingPort")
                    showBanner("Embedded Local ADB paired — now enter the Wireless Debugging connect port")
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
                    showBanner("Embedded Shizuku (Local ADB) active on 127.0.0.1:$connectPort")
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
        showBanner("Embedded Local ADB disconnected")
    }

    fun updateMoonlightHostConfig(transform: (com.example.core.moonlight.MoonlightHostConfig) -> com.example.core.moonlight.MoonlightHostConfig) {
        moonlightHostServer.updateConfig(transform)
    }

    fun rotateMoonlightHostPin() {
        val pin = moonlightHostServer.rotatePin()
        showBanner("Moonlight Host PIN rotated: $pin")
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

                val (recognizedProfile, restoredFromIdentity) = profileCoordinator.onAdbDeviceConnected(
                    device = resolvedDevice,
                    telemetry = telemetry,
                    currentConfig = _uiState.value.streamConfig
                )
                maybePromptTelemetryPermission(recognizedProfile)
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
                    showBanner("Loaded profile for ${recognizedProfile.displayName}")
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
        scrcpyClient.stopSession()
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
            stopLiveTelemetryPolling()
            displayRecovery.clearSessionDirtyFlag()
            _uiState.update {
                it.copy(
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

    fun openExternalTermux() {
        openExternalTermuxPackage(null)
    }

    fun openExternalTermuxPackage(packageName: String?) {
        val opened = ecosystemLauncher.openTermux(packageName)
        if (!opened) showBanner("Install Termux from F-Droid or GitHub")
    }

    fun clearTerminalOutput(
        context: com.example.core.terminal.DockTerminalContext = com.example.core.terminal.DockTerminalContext.DOCK
    ) {
        _uiState.update { state ->
            val updatedMap = state.terminalOutputByContext + (context to emptyList())
            state.copy(
                adbShellOutput = if (context == com.example.core.terminal.DockTerminalContext.DOCK) emptyList() else state.adbShellOutput,
                terminalOutputByContext = updatedMap
            )
        }
    }

    private fun appendTerminalLine(
        context: com.example.core.terminal.DockTerminalContext,
        line: String
    ) {
        _uiState.update { state ->
            val cur = state.terminalOutputByContext[context].orEmpty()
            val next = (cur + line).takeLast(60)
            val updatedMap = state.terminalOutputByContext + (context to next)
            state.copy(
                adbShellOutput = if (context == com.example.core.terminal.DockTerminalContext.DOCK) next else state.adbShellOutput,
                terminalOutputByContext = updatedMap
            )
        }
    }

    fun runAdbShellCommand(command: String) =
        runTerminalCommand(com.example.core.terminal.DockTerminalContext.DOCK, command)

    fun runTerminalCommand(
        context: com.example.core.terminal.DockTerminalContext,
        command: String
    ) {
        val trimmed = command.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val bridge = object : com.example.core.terminal.DockTerminalBridge {
                override val context: com.example.core.terminal.DockTerminalContext = context
                override val activeMode: RemoteMode
                    get() = _uiState.value.streamConfig.mode
                override val streamConfig: StreamConfig
                    get() = _uiState.value.streamConfig
                override val adbConnectedEndpoint: String?
                    get() = adbClient.connectedEndpoint.value
                override val termuxInstalled: Boolean
                    get() = _uiState.value.installedStatus.termuxInstalled
                override val hiddenModeIds: Set<String>
                    get() = settings.value.globallyHiddenModeIds +
                        settings.value.extraRemoteConfig.hiddenProtocols.map { protoId ->
                            RemoteMode.fromExtraRemoteProtocol(
                                com.example.core.remotedesktop.ExtraRemoteProtocol.fromId(protoId)
                            ).id
                        }
                override val disabledModeIds: Set<String>
                    get() = buildSet {
                        val fm = featureModuleManager.state.value
                        if (!fm.moonlight.isReady) add(RemoteMode.MOONLIGHT.id)
                        if (!fm.freerdp.isReady) add(RemoteMode.RDP.id)
                        if (!fm.vnc.isReady) add(RemoteMode.VNC.id)
                        val extraDisabled = settings.value.extraRemoteConfig.disabledProtocols
                        if (RemoteMode.CHROME_REMOTE.id in extraDisabled) add(RemoteMode.CHROME_REMOTE.id)
                        com.example.core.remotedesktop.ExtraRemoteProtocol.entries.forEach { proto ->
                            if (proto.id in extraDisabled) add(RemoteMode.fromExtraRemoteProtocol(proto).id)
                        }
                    }
                override val activeNetworkSummary: String
                    get() = when {
                        embeddedTailnetState.value.isConnected -> "Tailnet (${embeddedTailnetState.value.assignedLabel.ifBlank { "online" }})"
                        embeddedWireGuardState.value.isConnected -> "WireGuard (${embeddedWireGuardState.value.assignedTunnelIp.ifBlank { "online" }})"
                        else -> "LAN / Direct"
                    }

                // Dock context
                override val savedDevicesSummary: List<String>
                    get() = savedDevices.value.map { "${it.name} (${it.host}:${it.adbPort})" }
                override fun resetTargetDisplay() = this@DockViewModel.resetTargetDisplay()

                // Stream context
                override val isStreaming: Boolean
                    get() = streamTelemetry.value.isStreaming || moonlightSessionState.value.isStreaming
                override val streamTransportLabel: String
                    get() = streamTelemetry.value.transportLabel
                override fun stopActiveStream() = stopStreamSession()

                // Control context
                override val controlTransportSummary: String
                    get() = when {
                        moonlightSessionState.value.isStreaming -> "Remote Desktop (LIVE)"
                        hidState.value.connectedHostName != null -> "Bluetooth HID (${hidState.value.connectedHostName})"
                        adbClient.connectedEndpoint.value != null -> "Wireless ADB (${adbClient.connectedEndpoint.value})"
                        hidState.value.isRegistered -> "Bluetooth HID (Ready)"
                        else -> "Standby"
                    }
                override val hidHostSummary: String
                    get() = hidState.value.connectedHostName
                        ?: if (hidState.value.isRegistered) "Registered (awaiting host)" else "Not registered"
                override fun sendControlKey(keyCode: Int) {
                    if (hidState.value.connectedHostName != null) {
                        val consumer = when (keyCode) {
                            3 -> com.example.core.hid.BluetoothHidController.CONSUMER_HOME
                            4 -> com.example.core.hid.BluetoothHidController.CONSUMER_BACK
                            else -> null
                        }
                        if (consumer != null) {
                            sendHidConsumerKey(consumer)
                        } else {
                            val hidUsage: Byte? = when (keyCode) {
                                66 -> 0x28.toByte() // Enter
                                67 -> 0x2A.toByte() // Backspace
                                111 -> 0x29.toByte() // Escape
                                19 -> 0x52.toByte() // Up
                                20 -> 0x51.toByte() // Down
                                21 -> 0x50.toByte() // Left
                                22 -> 0x4F.toByte() // Right
                                else -> null
                            }
                            if (hidUsage != null) {
                                sendHidKeyTap(hidUsage, 0)
                            } else {
                                sendRemoteKey(keyCode)
                            }
                        }
                    } else {
                        sendRemoteKey(keyCode)
                    }
                }
                override fun sendControlText(text: String) {
                    if (hidState.value.connectedHostName != null) {
                        sendHidText(text)
                    } else {
                        sendRemoteText(text)
                    }
                }
                override fun sendControlMediaAction(action: String) {
                    if (hidState.value.connectedHostName != null) {
                        val usage = when (action) {
                            "play_pause" -> com.example.core.hid.BluetoothHidController.CONSUMER_PLAY_PAUSE
                            "next" -> com.example.core.hid.BluetoothHidController.CONSUMER_NEXT_TRACK
                            "prev" -> com.example.core.hid.BluetoothHidController.CONSUMER_PREV_TRACK
                            "vol_up" -> com.example.core.hid.BluetoothHidController.CONSUMER_VOL_UP
                            "vol_down" -> com.example.core.hid.BluetoothHidController.CONSUMER_VOL_DOWN
                            "mute" -> com.example.core.hid.BluetoothHidController.CONSUMER_MUTE
                            else -> com.example.core.hid.BluetoothHidController.CONSUMER_PLAY_PAUSE
                        }
                        sendHidConsumerKey(usage)
                    } else {
                        val adbKey = when (action) {
                            "play_pause" -> 85
                            "next" -> 87
                            "prev" -> 88
                            "vol_up" -> 24
                            "vol_down" -> 25
                            "mute" -> 164
                            else -> 85
                        }
                        sendRemoteKey(adbKey)
                    }
                }
                override fun releaseAllControlInputs() = releaseAllHidInputs()

                // Link context
                override val linkPeerSummary: String
                    get() = linkTransportState.value.connectedPeer?.let { "${it.name} (${it.transport.shortLabel})" }
                        ?: adbClient.connectedEndpoint.value?.let { "Wireless ADB ($it)" }
                        ?: "offline"
                override val linkBatterySummary: String
                    get() = deviceLinkState.value.powerSystem.let { p ->
                        if (p.batteryPercent >= 0) "${p.batteryPercent}% (${p.chargingSource})" else "unknown"
                    }
                override val linkVolumeSummary: String
                    get() = deviceLinkState.value.soundMedia.volumes[com.example.core.link.VolumeStreamType.MEDIA]?.let {
                        "${it.current}/${it.max}"
                    } ?: "unknown"
                override val linkBrightnessSummary: String
                    get() = "${(deviceLinkState.value.display.brightness * 100 / 255).coerceIn(0, 100)}%"
                override fun linkSetVolume(level: Int) =
                    deviceLink.setVolume(com.example.core.link.VolumeStreamType.MEDIA, level)
                override fun linkSetBrightness(pct: Int) =
                    deviceLink.setBrightness((pct * 255 / 100).coerceIn(0, 255))
                override fun linkMediaAction(action: String) = deviceLink.sendMediaAction(action)
                override fun linkToggleFindDevice() = deviceLink.toggleFindDeviceRinging()
                override fun linkRefreshAll() {
                    com.example.core.link.LinkCategory.entries.forEach { cat ->
                        deviceLink.refreshCategory(cat, true)
                    }
                }

                override fun appendLine(line: String) = appendTerminalLine(context, line)
                override fun clearOutput() = clearTerminalOutput(context)

                override fun selectMode(mode: RemoteMode) = selectRemoteMode(mode)
                override fun updateStreamConfig(transform: (StreamConfig) -> StreamConfig) =
                    this@DockViewModel.updateStreamConfig(transform)
                override fun updateMoonlightConfig(transform: (MoonlightVPlusConfig) -> MoonlightVPlusConfig) =
                    updateMoonlightVPlusConfig(transform)
                override fun updateSunshineHost(host: String) =
                    updateSunshineEndpoint(host, settings.value.sunshinePort)
                override fun updateFreeRdpConfig(transform: (com.example.core.rdp.FreeRdpConfig) -> com.example.core.rdp.FreeRdpConfig) =
                    this@DockViewModel.updateFreeRdpConfig(transform)
                override fun updateVncConfig(transform: (com.example.core.vnc.VncConfig) -> com.example.core.vnc.VncConfig) =
                    this@DockViewModel.updateVncConfig(transform)
                override fun updateExtraRemoteConfig(transform: (com.example.core.remotedesktop.ExtraRemoteConfig) -> com.example.core.remotedesktop.ExtraRemoteConfig) =
                    this@DockViewModel.updateExtraRemoteConfig(transform)

                override fun startActiveStream() = startStreamSession()
                override fun launchSteamEmbedded() = launchSteamBigPictureEmbedded()
                override fun probeExtraRemote(protocol: com.example.core.remotedesktop.ExtraRemoteProtocol) =
                    probeOrConnectExtraRemote(protocol)
                override fun openExternalTermux(): Boolean = ecosystemLauncher.openTermux()
                override fun openExternalApp(target: String): Result<String> =
                    launchExternalAppFromTerminal(target)

                override fun installModePackage(mode: RemoteMode) {
                    viewModelScope.launch(Dispatchers.IO) {
                        val cur = preferences.settingsFlow.first()
                        if (mode.id in cur.globallyHiddenModeIds) {
                            preferences.setGloballyHiddenModeIds(cur.globallyHiddenModeIds - mode.id)
                        }
                        val extraProto = mode.toExtraRemoteProtocolOrNull()
                        val extraCfg = cur.extraRemoteConfig
                        val nextHidden = if (extraProto != null) extraCfg.hiddenProtocols - extraProto.id else extraCfg.hiddenProtocols
                        val nextDisabled = extraCfg.disabledProtocols - mode.id - (extraProto?.id ?: "")
                        if (nextHidden != extraCfg.hiddenProtocols || nextDisabled != extraCfg.disabledProtocols) {
                            preferences.setExtraRemoteConfig(
                                extraCfg.copy(hiddenProtocols = nextHidden, disabledProtocols = nextDisabled)
                            )
                        }
                    }
                    when (mode) {
                        RemoteMode.MOONLIGHT -> setFeatureModuleEnabled(DynamicModuleIds.FEATURE_MOONLIGHT, true)
                        RemoteMode.RDP -> setFeatureModuleEnabled(DynamicModuleIds.FEATURE_FREERDP, true)
                        RemoteMode.VNC -> setFeatureModuleEnabled(DynamicModuleIds.FEATURE_VNC, true)
                        else -> Unit
                    }
                }

                override fun removeModePackage(mode: RemoteMode) {
                    removeStreamMode(modeId = mode.id, isCustomMode = false, scopeAllProfiles = true)
                }

                override fun setModePackageDisabled(mode: RemoteMode, disabled: Boolean) {
                    when (mode) {
                        RemoteMode.MOONLIGHT -> setFeatureModuleEnabled(DynamicModuleIds.FEATURE_MOONLIGHT, !disabled)
                        RemoteMode.RDP -> setFeatureModuleEnabled(DynamicModuleIds.FEATURE_FREERDP, !disabled)
                        RemoteMode.VNC -> setFeatureModuleEnabled(DynamicModuleIds.FEATURE_VNC, !disabled)
                        RemoteMode.CHROME_REMOTE -> {
                            viewModelScope.launch(Dispatchers.IO) {
                                val cur = preferences.settingsFlow.first().extraRemoteConfig
                                val next = if (disabled) cur.disabledProtocols + mode.id else cur.disabledProtocols - mode.id
                                preferences.setExtraRemoteConfig(cur.copy(disabledProtocols = next))
                            }
                        }
                        else -> {
                            val proto = mode.toExtraRemoteProtocolOrNull() ?: return
                            viewModelScope.launch(Dispatchers.IO) {
                                val cur = preferences.settingsFlow.first().extraRemoteConfig
                                val next = if (disabled) cur.disabledProtocols + proto.id else cur.disabledProtocols - proto.id
                                preferences.setExtraRemoteConfig(cur.copy(disabledProtocols = next))
                            }
                        }
                    }
                }

                override fun restoreAllModePackages() {
                    restoreHiddenStreamModes()
                    viewModelScope.launch(Dispatchers.IO) {
                        val cur = preferences.settingsFlow.first().extraRemoteConfig
                        if (cur.disabledProtocols.isNotEmpty() || cur.hiddenProtocols.isNotEmpty()) {
                            preferences.setExtraRemoteConfig(
                                cur.copy(disabledProtocols = emptySet(), hiddenProtocols = emptySet())
                            )
                        }
                    }
                    setFeatureModuleEnabled(DynamicModuleIds.FEATURE_MOONLIGHT, true)
                    setFeatureModuleEnabled(DynamicModuleIds.FEATURE_FREERDP, true)
                    setFeatureModuleEnabled(DynamicModuleIds.FEATURE_VNC, true)
                }

                override suspend fun runAdbShell(command: String): Result<String> {
                    val result = adbClient.shell(command)
                    if (result.isSuccess) logEvent("ADB", "shell: $command")
                    return result
                }
            }
            com.example.core.terminal.DockTerminalInterpreter.execute(trimmed, bridge)
        }
    }

    fun installSelfOnConnectedTarget() = remoteInstall.installSelfOnConnectedTarget()
    fun downloadAndInstallLatestWearApk() = remoteInstall.downloadAndInstallLatestWearApk()
    fun openWatchPlayStore() = remoteInstall.openWatchPlayStore()
    fun openGitHubReleases() = remoteInstall.openGitHubReleases()
    fun installCustomApkUriOnTarget(uri: Uri) = remoteInstall.installCustomApkUriOnTarget(uri)
    fun launchSelfOnConnectedTarget() = remoteInstall.launchSelfOnConnectedTarget()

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

    fun attachVideoSurface(surface: Surface?) {
        scrcpyClient.attachSurface(surface)
        moonlightSessionClient.attachSurface(surface)
        steamLinkClient.attachVideoSurface(surface)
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
            startMoonlightEmbeddedStream()
            return
        }
        if (cfg.mode == RemoteMode.RDP) {
            val s = settings.value
            val preferExternal = s.freeRdpRoutingPreference == ClientRoutingPreference.EXTERNAL_APP
            if (preferExternal) {
                launchRdpClient(resolveFreeRdpTargetHost())
                return
            }
            if (!featureModuleManager.state.value.freerdp.isReady) {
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
                    val preferApp = extraCfg.routingPreference == ClientRoutingPreference.EXTERNAL_APP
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
                    if (extraCfg.routingPreference == ClientRoutingPreference.EXTERNAL_APP) {
                        openExtraRemoteExternalApp(extraProto)
                    } else {
                        launchSteamBigPictureEmbedded()
                    }
                }
            }
            return
        }
        val targetHost = _uiState.value.selectedDevice?.host
            ?: adbClient.connectedEndpoint.value?.substringBefore(":")
            ?: ""
        if (targetHost.isBlank()) {
            showBanner("Select or connect a target device first")
            return
        }
        val modifiesDisplay = cfg.turnScreenOff || cfg.mode != RemoteMode.MIRROR
        viewModelScope.launch(Dispatchers.IO) {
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
        viewModelScope.launch(Dispatchers.IO) {
            scrcpyClient.stopSession()
            logEvent("SCRCPY", "Reconnecting stream...")
            delay(250L)
            startStreamSession()
        }
    }

    fun sendRemoteTouch(action: Int, normX: Float, normY: Float) {
        if (uiState.value.streamConfig.mode == RemoteMode.VNC && vncSessionClient.isInputReady()) {
            vncSessionClient.sendNormalizedTouch(action, normX, normY)
            return
        }
        scrcpyClient.sendTouchNormalized(action, normX, normY)
    }

    fun sendRemoteSwipe(x1: Float, y1: Float, x2: Float, y2: Float) =
        scrcpyClient.sendSwipeNormalized(x1, y1, x2, y2)

    fun sendRemoteKey(keyCode: Int) {
        if (moonlightSessionClient.state.value.isStreaming && uiState.value.streamConfig.mode == RemoteMode.MOONLIGHT) {
            val spoof = settings.value.moonlightVPlusConfig.controllerSpoof
            val includeGyro = settings.value.moonlightVPlusConfig.gyroAimEnabled || settings.value.gamepadDsuServerEnabled
            moonlightSessionClient.dispatchGameStreamInput(
                summary = "keyevent $keyCode",
                spoofType = spoof,
                includeGyro = includeGyro
            )
            logEvent("MOONLIGHT", "Sent keyevent $keyCode")
            return
        }
        if (uiState.value.streamConfig.mode == RemoteMode.VNC && vncSessionClient.isInputReady()) {
            vncSessionClient.sendAdbKey(keyCode)
            logEvent("VNC", "Sent keyevent $keyCode")
            return
        }
        scrcpyClient.sendKeyEvent(keyCode)
        logEvent("SCRCPY", "Sent keyevent $keyCode")
    }

    fun sendRemoteKeyAction(keyCode: Int, pressed: Boolean) =
        scrcpyClient.sendKeyAction(keyCode, pressed)

    fun sendRemoteText(text: String) {
        if (uiState.value.streamConfig.mode == RemoteMode.VNC && vncSessionClient.isInputReady()) {
            vncSessionClient.sendText(text)
            logEvent("VNC", "Sent text input")
            return
        }
        scrcpyClient.sendText(text)
        logEvent("SCRCPY", "Sent text input")
    }

    fun toggleTargetScreenPower(on: Boolean) {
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
            (scrcpyClient.telemetry.value.isStreaming && uiState.value.streamConfig.mode == RemoteMode.GAME_MODE)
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
            (scrcpyClient.telemetry.value.isStreaming && uiState.value.streamConfig.mode == RemoteMode.GAME_MODE)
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
    fun applyWatchSync(payload: WatchSyncPayload) = shortcutsAndMedia.applyWatchSync(payload)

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

    fun setShowStreamDeck(visible: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setShowStreamDeck(visible) }
    }

    fun setShowControlDeck(visible: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setShowControlDeck(visible) }
    }

    fun setShowLinkDeck(visible: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setShowLinkDeck(visible) }
    }

    fun setShowTerminalDeck(visible: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setShowTerminalDeck(visible) }
    }

    fun setDockDeckOrder(order: List<com.example.data.DockDeckId>) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setDockDeckOrder(order) }
    }

    fun moveDockDeck(deckId: com.example.data.DockDeckId, delta: Int) {
        if (delta == 0) return
        val current = com.example.data.DockDeckId.normalizeOrder(settings.value.dockDeckOrder).toMutableList()
        val idx = current.indexOf(deckId)
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, current.lastIndex)
        if (target == idx) return
        val moved = current.removeAt(idx)
        current.add(target, moved)
        viewModelScope.launch(Dispatchers.IO) { preferences.setDockDeckOrder(current) }
    }

    fun setDeckHeroBannerStyle(style: com.example.data.DeckHeroBannerStyle) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setDeckHeroBannerStyle(style) }
    }

    fun setShareTelemetryWithPeers(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setShareTelemetryWithPeers(enabled) }
        logEvent("LINK", if (enabled) "Peer telemetry sharing enabled" else "Peer telemetry sharing paused")
    }

    fun setBackgroundTelemetryEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { preferences.setBackgroundTelemetryEnabled(enabled) }
        logEvent("LINK", if (enabled) "5-min background battery/Wi-Fi collector enabled" else "Background telemetry collector paused")
    }

    fun setPeerTelemetryPermission(deviceKey: String, allowed: Boolean) {
        val cleanKey = deviceKey.trim()
        if (cleanKey.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val cur = settings.value
            val updatedRevoked = if (allowed) {
                cur.revokedTelemetryPeerIds - cleanKey
            } else {
                cur.revokedTelemetryPeerIds + cleanKey
            }
            preferences.setRevokedTelemetryPeerIds(updatedRevoked)
            // Keep matching SavedDeviceProfile permission flag synced
            val profile = cur.savedDeviceProfiles.firstOrNull {
                it.profileId == cleanKey ||
                    it.adbHost.equals(cleanKey, ignoreCase = true) ||
                    it.tailscaleHost.equals(cleanKey, ignoreCase = true)
            }
            if (profile != null) {
                preferences.updateSavedDeviceProfile(profile.profileId) {
                    it.copy(telemetryPermissionGranted = allowed, updatedAtMs = System.currentTimeMillis())
                }
            }
            _uiState.update { state ->
                val existing = state.peerTelemetryMap[cleanKey] ?: return@update state
                state.copy(
                    peerTelemetryMap = state.peerTelemetryMap + (cleanKey to existing.copy(permissionAllowed = allowed))
                )
            }
            logEvent(
                "LINK",
                if (allowed) "Restored telemetry permission for $cleanKey" else "Revoked telemetry permission for $cleanKey"
            )
        }
    }

    fun setPinnedHeaderDeviceKey(deviceKey: String) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setPinnedHeaderDeviceKey(deviceKey)
        }
    }

    private fun maybePromptTelemetryPermission(profile: com.example.core.model.SavedDeviceProfile) {
        if (profile.telemetryPermissionAsked) return
        _uiState.update { state ->
            if (state.pendingTelemetryPermissionPrompt != null) state
            else state.copy(
                pendingTelemetryPermissionPrompt = PendingTelemetryPermissionPrompt(
                    profileId = profile.profileId,
                    displayName = profile.effectiveDisplayName().ifBlank { "New Device" },
                    host = profile.adbHost.ifBlank { profile.tailscaleHost }
                )
            )
        }
    }

    fun resolveTelemetryPermissionPrompt(allowed: Boolean) {
        val prompt = _uiState.value.pendingTelemetryPermissionPrompt ?: return
        _uiState.update { it.copy(pendingTelemetryPermissionPrompt = null) }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateSavedDeviceProfile(prompt.profileId) {
                it.copy(
                    telemetryPermissionGranted = allowed,
                    telemetryPermissionAsked = true,
                    updatedAtMs = System.currentTimeMillis()
                )
            }
            val cur = settings.value
            val updatedRevoked = if (allowed) {
                cur.revokedTelemetryPeerIds - prompt.profileId
            } else {
                cur.revokedTelemetryPeerIds + prompt.profileId
            }
            preferences.setRevokedTelemetryPeerIds(updatedRevoked)
            _uiState.update { state ->
                val existing = state.peerTelemetryMap[prompt.profileId] ?: return@update state
                state.copy(
                    peerTelemetryMap = state.peerTelemetryMap + (prompt.profileId to existing.copy(permissionAllowed = allowed))
                )
            }
            logEvent(
                "LINK",
                if (allowed) "Allowed telemetry for ${prompt.displayName}" else "Declined telemetry for ${prompt.displayName}"
            )
        }
    }

    private fun isTelemetryRequesterAllowed(requesterId: String, clientIp: String): Boolean {
        val cur = settings.value
        if (!cur.shareTelemetryWithPeers) return false
        val revoked = cur.revokedTelemetryPeerIds
        if (requesterId.isNotBlank() && requesterId in revoked) return false
        if (clientIp.isNotBlank() && clientIp in revoked) return false
        val matchingProfile = cur.savedDeviceProfiles.firstOrNull {
            (requesterId.isNotBlank() && it.profileId == requesterId) ||
                (clientIp.isNotBlank() && (it.adbHost == clientIp || it.tailscaleHost == clientIp))
        }
        return matchingProfile?.telemetryPermissionGranted ?: true
    }

    private fun collectAndStoreLocalTelemetry(): com.example.core.link.PeerDeviceTelemetry {
        val key = "local_${android.os.Build.MODEL.orEmpty().lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")}"
        val snap = localTelemetryCollector.collect(
            localDeviceKey = key,
            localDisplayName = android.os.Build.MODEL.orEmpty().ifBlank { "This Device" }
        )
        _uiState.update { it.copy(localDeviceTelemetry = snap) }
        return snap
    }

    fun refreshAllPeerTelemetry(silent: Boolean = false) {
        if (_uiState.value.isRefreshingPeerTelemetry) return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isRefreshingPeerTelemetry = true) }
            try {
                val local = collectAndStoreLocalTelemetry()
                val curSettings = settings.value
                val currentMap = _uiState.value.peerTelemetryMap
                val targetsByKey = linkedMapOf<String, com.example.core.link.TelemetryPollTarget>()
                val pin = curSettings.watchHubPin.ifBlank { curSettings.webHubPin }

                curSettings.savedDeviceProfiles.forEach { profile ->
                    val host = profile.adbHost.ifBlank { profile.tailscaleHost }.trim()
                    if (host.isNotBlank()) {
                        targetsByKey[profile.profileId] = com.example.core.link.TelemetryPollTarget(
                            deviceKey = profile.profileId,
                            name = profile.effectiveDisplayName(),
                            role = profile.role,
                            host = host,
                            port = profile.webHubPort.coerceIn(1024, 65535),
                            accessPin = pin,
                            fallbackCached = currentMap[profile.profileId] ?: profile.takeIf { it.hasCachedTelemetry }?.let {
                                com.example.core.link.PeerDeviceTelemetry(
                                    deviceKey = it.profileId,
                                    deviceName = it.effectiveDisplayName(),
                                    deviceModel = it.hardwareModel,
                                    role = it.role,
                                    endpoint = "$host:${it.webHubPort}",
                                    batteryPercent = it.lastBatteryPercent,
                                    isCharging = it.lastIsCharging,
                                    batteryTempC = it.lastBatteryTempC,
                                    networkType = it.lastNetworkType,
                                    wifiSpeedMbps = it.lastWifiSpeedMbps,
                                    ipAddress = host,
                                    androidVersion = it.lastAndroidVersion,
                                    permissionAllowed = it.telemetryPermissionGranted,
                                    isOnline = false,
                                    source = "cached",
                                    updatedAtMs = it.lastTelemetryAtMs
                                )
                            }
                        )
                    }
                }

                savedDevices.value.forEach { dev ->
                    val host = dev.host.trim()
                    if (host.isNotBlank() && targetsByKey.values.none { it.host.equals(host, ignoreCase = true) }) {
                        val key = "adb_${host}"
                        targetsByKey[key] = com.example.core.link.TelemetryPollTarget(
                            deviceKey = key,
                            name = dev.name,
                            role = DeviceRole.infer(name = dev.name),
                            host = host,
                            port = curSettings.webHubPort.coerceIn(1024, 65535),
                            accessPin = pin,
                            fallbackCached = currentMap[key]
                        )
                    }
                }

                deviceLink.transportState.value.discoveredPeers.forEach { peer ->
                    val host = peer.address.substringBefore(":").trim()
                    val looksLikeIp = host.count { it == '.' } == 3
                    if (looksLikeIp && targetsByKey.values.none { it.host.equals(host, ignoreCase = true) }) {
                        val port = peer.address.substringAfter(":", "").toIntOrNull()
                            ?.takeIf { it in 1024..65535 }
                            ?: curSettings.webHubPort.coerceIn(1024, 65535)
                        val key = "peer_${peer.id}"
                        targetsByKey[key] = com.example.core.link.TelemetryPollTarget(
                            deviceKey = key,
                            name = peer.name,
                            role = DeviceRole.infer(name = peer.name, model = peer.detail),
                            host = host,
                            port = port,
                            accessPin = pin,
                            fallbackCached = currentMap[key]
                        )
                    }
                }

                val results = peerTelemetryPoller.pollAllConcurrently(
                    targets = targetsByKey.values.toList(),
                    requesterId = local.deviceKey,
                    requesterName = local.deviceName
                )
                val now = System.currentTimeMillis()
                val revoked = curSettings.revokedTelemetryPeerIds
                val merged = currentMap.toMutableMap()
                results.forEach { snap ->
                    val allowedLocally = snap.deviceKey !in revoked &&
                        (snap.ipAddress.isBlank() || snap.ipAddress !in revoked)
                    merged[snap.deviceKey] = snap.copy(
                        permissionAllowed = snap.permissionAllowed && allowedLocally
                    )
                }

                // Also mirror active ADB target telemetry into its matching entry when HTTP wasn't live
                val activeAdbHost = adbClient.connectedEndpoint.value?.substringBefore(":")?.trim().orEmpty()
                val activeAdbTele = _uiState.value.deviceTelemetry
                if (activeAdbHost.isNotBlank() && activeAdbTele.batteryLevel in 0..100) {
                    val matchKey = merged.entries.firstOrNull {
                        it.value.ipAddress.equals(activeAdbHost, ignoreCase = true) ||
                            it.value.endpoint.startsWith("$activeAdbHost:")
                    }?.key ?: "adb_$activeAdbHost"
                    val existing = merged[matchKey]
                    if (existing == null || !existing.isOnline) {
                        merged[matchKey] = com.example.core.link.PeerDeviceTelemetry(
                            deviceKey = matchKey,
                            deviceName = existing?.deviceName ?: activeAdbTele.model.ifBlank { activeAdbHost },
                            deviceModel = activeAdbTele.model,
                            role = existing?.role ?: DeviceRole.infer(name = activeAdbTele.model),
                            endpoint = adbClient.connectedEndpoint.value ?: activeAdbHost,
                            batteryPercent = activeAdbTele.batteryLevel,
                            isCharging = activeAdbTele.isCharging,
                            batteryTempC = activeAdbTele.tempC,
                            networkType = existing?.networkType?.ifBlank { "Wi-Fi (ADB)" } ?: "Wi-Fi (ADB)",
                            ipAddress = activeAdbHost,
                            androidVersion = activeAdbTele.androidVersion,
                            permissionAllowed = existing?.permissionAllowed ?: true,
                            isOnline = true,
                            source = "adb",
                            updatedAtMs = now
                        )
                    }
                }

                _uiState.update {
                    it.copy(
                        peerTelemetryMap = merged,
                        lastFleetTelemetryRefreshMs = now
                    )
                }
                preferences.setCachedPeerTelemetryRaw(
                    com.example.core.link.PeerDeviceTelemetry.encodeMap(merged)
                )

                // Persist fresh snapshots back onto matching SavedDeviceProfiles
                merged.values.forEach { snap ->
                    val profile = curSettings.savedDeviceProfiles.firstOrNull {
                        it.profileId == snap.deviceKey ||
                            (snap.ipAddress.isNotBlank() && (it.adbHost == snap.ipAddress || it.tailscaleHost == snap.ipAddress))
                    }
                    if (profile != null && snap.updatedAtMs > 0L) {
                        preferences.updateSavedDeviceProfile(profile.profileId) {
                            it.copy(
                                isDockLinkPeer = it.isDockLinkPeer || snap.source == "http",
                                lastBatteryPercent = if (snap.batteryPercent in 0..100) snap.batteryPercent else it.lastBatteryPercent,
                                lastIsCharging = if (snap.batteryPercent in 0..100) snap.isCharging else it.lastIsCharging,
                                lastBatteryTempC = snap.batteryTempC ?: it.lastBatteryTempC,
                                lastNetworkType = snap.networkType.ifBlank { it.lastNetworkType },
                                lastWifiSpeedMbps = snap.wifiSpeedMbps ?: it.lastWifiSpeedMbps,
                                lastAndroidVersion = snap.androidVersion.ifBlank { it.lastAndroidVersion },
                                lastTelemetryAtMs = maxOf(it.lastTelemetryAtMs, snap.updatedAtMs)
                            )
                        }
                    }
                }

                if (!silent) {
                    val onlineCount = merged.values.count { it.isOnline }
                    showBanner("Refreshed ${merged.size} DockLink device(s) · $onlineCount online")
                }
            } finally {
                _uiState.update { it.copy(isRefreshingPeerTelemetry = false) }
            }
        }
    }

    fun saveDockLinkPeerAsProfile(telemetry: com.example.core.link.PeerDeviceTelemetry) {
        viewModelScope.launch(Dispatchers.IO) {
            val host = telemetry.ipAddress.ifBlank { telemetry.endpoint.substringBefore(":") }.trim()
            val port = telemetry.endpoint.substringAfter(":", "").toIntOrNull() ?: settings.value.webHubPort
            val existing = DeviceProfileMatcher.findForLinkPeer(
                profiles = settings.value.savedDeviceProfiles,
                peerName = telemetry.deviceName,
                address = telemetry.endpoint.ifBlank { host },
                transportId = "wifi_mdns",
                hardwareModel = telemetry.deviceModel
            )
            val profileId = existing?.profileId ?: "dl_${telemetry.deviceKey.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
            val profile = (existing ?: SavedDeviceProfile(
                profileId = profileId,
                displayName = telemetry.deviceName,
                hardwareModel = telemetry.deviceModel,
                role = telemetry.role,
                adbHost = host,
                webHubPort = port.coerceIn(1024, 65535)
            )).copy(
                isDockLinkPeer = true,
                adbHost = existing?.adbHost?.ifBlank { host } ?: host,
                webHubPort = port.coerceIn(1024, 65535),
                telemetryPermissionGranted = telemetry.permissionAllowed,
                lastBatteryPercent = if (telemetry.batteryPercent in 0..100) telemetry.batteryPercent else (existing?.lastBatteryPercent ?: -1),
                lastIsCharging = telemetry.isCharging,
                lastBatteryTempC = telemetry.batteryTempC ?: existing?.lastBatteryTempC,
                lastNetworkType = telemetry.networkType.ifBlank { existing?.lastNetworkType.orEmpty() },
                lastWifiSpeedMbps = telemetry.wifiSpeedMbps ?: existing?.lastWifiSpeedMbps,
                lastAndroidVersion = telemetry.androidVersion.ifBlank { existing?.lastAndroidVersion.orEmpty() },
                lastTelemetryAtMs = telemetry.updatedAtMs,
                lastSeenAtMs = System.currentTimeMillis(),
                updatedAtMs = System.currentTimeMillis()
            )
            preferences.upsertSavedDeviceProfile(profile)
            showBanner("Saved ${telemetry.deviceName} to Saved Devices")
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

    fun setTailnetRoutingPreference(pref: ClientRoutingPreference) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setTailnetRoutingPreference(pref)
            if (pref == ClientRoutingPreference.EXTERNAL_APP && embeddedTailnetManager.state.value.isConnected) {
                embeddedTailnetManager.disconnect { logEvent("TAILNET", it) }
            }
        }
    }

    fun setMoonlightRoutingPreference(pref: ClientRoutingPreference) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setMoonlightRoutingPreference(pref)
        }
    }

    fun updateEmbeddedTailnetConfig(
        config: EmbeddedTailnetConfig,
        reconnectIfConnected: Boolean = false
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setEmbeddedTailnetConfig(config)
            if (reconnectIfConnected &&
                (embeddedTailnetManager.state.value.isConnected || embeddedTailnetManager.state.value.isConnecting)
            ) {
                embeddedTailnetManager.connect(config) { msg -> logEvent("TAILNET", msg) }
                showBanner("Tailnet settings applied & reconnecting")
            } else {
                showBanner("Tailnet settings saved")
            }
        }
    }

    fun toggleEmbeddedTailnet() {
        if (embeddedTailnetManager.state.value.isConnected || embeddedTailnetManager.state.value.isConnecting) {
            embeddedTailnetManager.disconnect { logEvent("TAILNET", it) }
            showBanner("Embedded Tailnet disconnected")
        } else {
            if (!featureModuleManager.state.value.tailnet.isReady) {
                installFeatureModule(DynamicModuleIds.FEATURE_TAILNET)
            }
            embeddedTailnetManager.connect(settings.value.embeddedTailnetConfig) { msg ->
                logEvent("TAILNET", msg)
            }
            viewModelScope.launch(Dispatchers.IO) {
                if (settings.value.tailnetRoutingPreference == ClientRoutingPreference.EXTERNAL_APP) {
                    preferences.setTailnetRoutingPreference(ClientRoutingPreference.EMBEDDED)
                }
            }
        }
    }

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

    fun launchInstalledTailscaleApp() {
        val ok = ecosystemLauncher.launchPackageOrFallback(
            EcosystemLauncher.PKG_TAILSCALE,
            EcosystemLauncher.URL_TAILSCALE_STORE
        )
        if (!ok) showBanner("Could not open Tailscale")
    }

    fun launchRdpClient(host: String) {
        val target = host.ifBlank { resolveFreeRdpTargetHost() }
        val preferFreeRdp = settings.value.freeRdpRoutingPreference != ClientRoutingPreference.EXTERNAL_APP
        val ok = ecosystemLauncher.openRdpClient(target, preferFreeRdp = preferFreeRdp)
        if (!ok) showBanner("Install aFreeRDP or Windows App")
    }

    // --- VNC ---
    fun setVncRoutingPreference(pref: ClientRoutingPreference) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setVncRoutingPreference(pref)
            if (pref == ClientRoutingPreference.EXTERNAL_APP && vncSessionClient.state.value.isConnected) {
                vncSessionClient.disconnect { logEvent("VNC", it) }
            }
        }
    }

    fun updateVncConfig(transform: (com.example.core.vnc.VncConfig) -> com.example.core.vnc.VncConfig) {
        val next = transform(settings.value.vncConfig)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setVncConfig(next)
        }
    }

    fun selectVncAppPackage(packageName: String) {
        updateVncConfig { it.copy(preferredAppPackage = packageName.trim()) }
        refreshEnvironment()
    }

    private fun resolveFallbackHostIps(s: DockSettings = settings.value): Triple<String, String, String> {
        val lanIp = s.sunshineHost.ifBlank { s.selfHostedAltIps.lanIp }
        val tnIp = s.moonlightVPlusConfig.tailnetHost.ifBlank { s.selfHostedAltIps.tailnetIp }
        val wgIp = s.wireguardConfig.peerIp.ifBlank { s.selfHostedAltIps.wireguardIp }
        return Triple(lanIp, tnIp, wgIp)
    }

    private fun resolveVncTargetHost(): String {
        val s = settings.value
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        return s.vncConfig.resolveEndpoint(fallbackLan = lanIp, fallbackTailnet = tnIp, fallbackWg = wgIp)
    }

    fun probeVncHost() {
        val cfg = settings.value.vncConfig
        val host = resolveVncTargetHost()
        vncSessionClient.probeHost(host, cfg.port, cfg.hostRoute.label) { msg ->
            logEvent("VNC", msg)
            showBanner(msg)
        }
    }

    fun startVncSession() {
        if (!featureModuleManager.state.value.vnc.isReady) {
            showBanner("Enable Embedded VNC in Hub → Add-ons first")
            return
        }
        val cfg = settings.value.vncConfig
        val host = resolveVncTargetHost()
        if (host.isBlank()) {
            showBanner("Searching for VNC hosts on LAN…")
            scanRemoteHosts(com.example.core.network.RemoteDiscoveryService.VNC, autoSelectIfSingle = true)
            return
        }
        vncSessionClient.connect(host, cfg, cfg.hostRoute.label) { msg ->
            logEvent("VNC", msg)
        }
    }

    fun stopVncSession() {
        vncSessionClient.disconnect { msg -> logEvent("VNC", msg) }
    }

    fun sendVncSpecialAction(action: String) {
        vncSessionClient.sendSpecialAction(action) { msg ->
            logEvent("VNC", msg)
            showBanner("VNC: $action")
        }
    }

    fun launchVncApp() {
        val cfg = settings.value.vncConfig
        val host = resolveVncTargetHost()
        val ok = ecosystemLauncher.openVncClient(
            host = host,
            port = cfg.port,
            preferredPackage = cfg.preferredAppPackage
        )
        if (!ok) showBanner("Install AVNC, bVNC, or MultiVNC")
    }

    // --- Windows RD / FreeRDP ---
    fun setFreeRdpRoutingPreference(pref: ClientRoutingPreference) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setFreeRdpRoutingPreference(pref)
            if (pref == ClientRoutingPreference.EXTERNAL_APP && freeRdpSessionClient.state.value.isConnected) {
                freeRdpSessionClient.disconnect { logEvent("FREERDP", it) }
            }
        }
    }

    fun updateFreeRdpConfig(transform: (com.example.core.rdp.FreeRdpConfig) -> com.example.core.rdp.FreeRdpConfig) {
        val next = transform(settings.value.freeRdpConfig)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setFreeRdpConfig(next)
        }
    }

    private fun resolveFreeRdpTargetHost(): String {
        val s = settings.value
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        return s.freeRdpConfig.resolveEndpoint(fallbackLan = lanIp, fallbackTailnet = tnIp, fallbackWg = wgIp)
    }

    fun probeFreeRdpHost() {
        val cfg = settings.value.freeRdpConfig
        val host = resolveFreeRdpTargetHost()
        freeRdpSessionClient.probeHost(host, cfg, cfg.hostRoute.label) { msg ->
            logEvent("FREERDP", msg)
            showBanner(msg)
        }
    }

    fun startFreeRdpSession() {
        if (!featureModuleManager.state.value.freerdp.isReady) {
            showBanner("Enable Embedded FreeRDP in Hub → Add-ons first")
            return
        }
        val cfg = settings.value.freeRdpConfig
        val host = resolveFreeRdpTargetHost()
        if (host.isBlank()) {
            showBanner("Searching for RDP hosts on LAN…")
            scanRemoteHosts(com.example.core.network.RemoteDiscoveryService.RDP, autoSelectIfSingle = true)
            return
        }
        freeRdpSessionClient.connect(host, cfg, cfg.hostRoute.label) { msg ->
            logEvent("FREERDP", msg)
        }
    }

    fun stopFreeRdpSession() {
        freeRdpSessionClient.disconnect { msg -> logEvent("FREERDP", msg) }
    }

    // --- WireGuard ---
    fun setWireGuardRoutingPreference(pref: ClientRoutingPreference) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setWireGuardRoutingPreference(pref)
            if (pref == ClientRoutingPreference.EXTERNAL_APP && embeddedWireGuardManager.state.value.isConnected) {
                embeddedWireGuardManager.disconnect { logEvent("WIREGUARD", it) }
            }
        }
    }

    fun updateEmbeddedWireGuardConfig(
        config: com.example.core.wireguard.EmbeddedWireGuardConfig,
        reconnectIfConnected: Boolean = false
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setWireGuardConfig(config)
            if (reconnectIfConnected &&
                (embeddedWireGuardManager.state.value.isConnected || embeddedWireGuardManager.state.value.isConnecting)
            ) {
                embeddedWireGuardManager.connect(config) { msg -> logEvent("WIREGUARD", msg) }
                showBanner("WireGuard settings applied & reconnecting")
            } else {
                showBanner("WireGuard settings saved")
            }
        }
    }

    fun toggleEmbeddedWireGuard() {
        if (embeddedWireGuardManager.state.value.isConnected || embeddedWireGuardManager.state.value.isConnecting) {
            embeddedWireGuardManager.disconnect { logEvent("WIREGUARD", it) }
            showBanner("Embedded WireGuard disconnected")
        } else {
            if (!featureModuleManager.state.value.wireguard.isReady) {
                installFeatureModule(DynamicModuleIds.FEATURE_WIREGUARD)
            }
            embeddedWireGuardManager.connect(settings.value.wireguardConfig) { msg ->
                logEvent("WIREGUARD", msg)
            }
            viewModelScope.launch(Dispatchers.IO) {
                if (settings.value.wireguardRoutingPreference == ClientRoutingPreference.EXTERNAL_APP) {
                    preferences.setWireGuardRoutingPreference(ClientRoutingPreference.EMBEDDED)
                }
            }
        }
    }

    fun launchInstalledWireGuardApp() {
        val ok = ecosystemLauncher.openWireGuardApp()
        if (!ok) showBanner("Could not open WireGuard")
    }

    // --- Syncthing ---
    fun setSyncthingRoutingPreference(pref: ClientRoutingPreference) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setSyncthingRoutingPreference(pref)
        }
    }

    fun updateSyncthingConfig(transform: (com.example.core.syncthing.SyncthingConfig) -> com.example.core.syncthing.SyncthingConfig) {
        val next = transform(settings.value.syncthingConfig)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setSyncthingConfig(next)
        }
    }

    fun refreshSyncthing() {
        val s = settings.value
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        syncthingClient.refresh(s.syncthingConfig, lanIp, tnIp, wgIp) { msg ->
            logEvent("SYNCTHING", msg)
        }
    }

    fun rescanSyncthing() {
        val s = settings.value
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        syncthingClient.triggerRescanAll(s.syncthingConfig, lanIp, tnIp, wgIp) { msg ->
            logEvent("SYNCTHING", msg)
            showBanner(msg)
        }
    }

    fun launchSyncthingApp() {
        val ok = ecosystemLauncher.openSyncthingApp(settings.value.syncthingConfig.preferredAppPackage)
        if (!ok) showBanner("Install Syncthing-Fork")
    }

    // --- Self-Hosted Alt IPs ---
    fun updateSelfHostedAltIps(transform: (com.example.core.integrations.SelfHostedAltIpsConfig) -> com.example.core.integrations.SelfHostedAltIpsConfig) {
        val next = transform(settings.value.selfHostedAltIps)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setSelfHostedAltIps(next)
        }
    }

    // --- SSH / SFTP / FTP / WebDAV ---
    fun updateRemoteToolsConfig(transform: (com.example.core.remotetools.RemoteToolsConfig) -> com.example.core.remotetools.RemoteToolsConfig) {
        val next = transform(settings.value.remoteToolsConfig)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setRemoteToolsConfig(next)
        }
    }

    fun runRemoteToolAction(overrideProtocol: com.example.core.remotetools.RemoteToolProtocol? = null) {
        if (!featureModuleManager.state.value.remoteTools.isReady) {
            showBanner("Enable SSH / SFTP / FTP / WebDAV add-on first")
            return
        }
        val s = settings.value
        val activeCfg = if (overrideProtocol != null && s.remoteToolsConfig.protocol != overrideProtocol) {
            val updated = s.remoteToolsConfig.copy(protocol = overrideProtocol, port = overrideProtocol.defaultPort)
            viewModelScope.launch(Dispatchers.IO) { preferences.setRemoteToolsConfig(updated) }
            updated
        } else {
            s.remoteToolsConfig
        }
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        remoteToolsClient.connectOrList(activeCfg, lanIp, tnIp, wgIp) { msg ->
            logEvent("REMOTE_TOOLS", msg)
        }
    }

    fun launchExternalSshApp() {
        val s = settings.value
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        val host = s.remoteToolsConfig.resolveHost(lanIp, tnIp, wgIp)
        val ok = ecosystemLauncher.openSshClient(host, s.remoteToolsConfig.port, s.remoteToolsConfig.username)
        if (!ok) showBanner("Install ConnectBot or Termux")
    }

    fun executeRemoteSshCommand(command: String) {
        val s = settings.value
        val activeCfg = s.remoteToolsConfig.copy(
            protocol = com.example.core.remotetools.RemoteToolProtocol.SSH,
            port = if (s.remoteToolsConfig.protocol == com.example.core.remotetools.RemoteToolProtocol.SSH) s.remoteToolsConfig.port else 22
        )
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        remoteToolsClient.executeSshCommand(activeCfg, command, lanIp, tnIp, wgIp) { msg ->
            logEvent("REMOTE_TOOLS", msg)
        }
    }

    fun navigateRemoteToolsPath(newPath: String) {
        val s = settings.value
        val updated = s.remoteToolsConfig.copy(remotePath = newPath.ifBlank { "/" })
        viewModelScope.launch(Dispatchers.IO) { preferences.setRemoteToolsConfig(updated) }
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        remoteToolsClient.connectOrList(updated, lanIp, tnIp, wgIp) { msg ->
            logEvent("REMOTE_TOOLS", msg)
        }
    }

    fun uploadRemoteToolsFile(fileName: String, bytes: ByteArray) {
        val s = settings.value
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        remoteToolsClient.uploadFile(s.remoteToolsConfig, fileName, bytes, lanIp, tnIp, wgIp) { msg ->
            logEvent("REMOTE_TOOLS", msg)
            showBanner(msg)
        }
    }

    fun uploadRemoteToolsUri(uri: Uri) {
        val s = settings.value
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        val cr = app.contentResolver
        var fileName = "upload.bin"
        var fileSize = -1L
        runCatching {
            cr.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (nameIdx >= 0) fileName = c.getString(nameIdx) ?: fileName
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) fileSize = c.getLong(sizeIdx)
                }
            }
        }
        remoteToolsClient.uploadFileStream(
            config = s.remoteToolsConfig,
            fileName = fileName,
            contentLength = fileSize,
            openInputStream = { cr.openInputStream(uri) },
            fallbackLan = lanIp,
            fallbackTailnet = tnIp,
            fallbackWg = wgIp
        ) { msg ->
            logEvent("REMOTE_TOOLS", msg)
            showBanner(msg)
        }
    }

    fun downloadRemoteToolsFile(
        entry: com.example.core.remotetools.RemoteFileEntry,
        onDownloaded: (fileName: String, bytes: ByteArray) -> Unit
    ) {
        val s = settings.value
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        remoteToolsClient.downloadFile(
            config = s.remoteToolsConfig,
            entry = entry,
            fallbackLan = lanIp,
            fallbackTailnet = tnIp,
            fallbackWg = wgIp,
            onDownloaded = onDownloaded
        ) { msg ->
            logEvent("REMOTE_TOOLS", msg)
            showBanner(msg)
        }
    }

    fun downloadRemoteToolsToUri(entry: com.example.core.remotetools.RemoteFileEntry, uri: Uri) {
        val s = settings.value
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        val cr = app.contentResolver
        remoteToolsClient.downloadFileStream(
            config = s.remoteToolsConfig,
            entry = entry,
            openOutputStream = { cr.openOutputStream(uri) },
            fallbackLan = lanIp,
            fallbackTailnet = tnIp,
            fallbackWg = wgIp
        ) { msg ->
            logEvent("REMOTE_TOOLS", msg)
            showBanner(msg)
        }
    }

    fun trustPendingSshHostKey() {
        remoteToolsClient.trustPendingHostKey { msg ->
            logEvent("REMOTE_TOOLS", msg)
            showBanner(msg)
        }
    }

    fun createRemoteToolsFolder(folderName: String) {
        val s = settings.value
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        remoteToolsClient.createDirectory(s.remoteToolsConfig, folderName, lanIp, tnIp, wgIp) { msg ->
            logEvent("REMOTE_TOOLS", msg)
            showBanner(msg)
        }
    }

    fun deleteRemoteToolsEntry(entry: com.example.core.remotetools.RemoteFileEntry) {
        val s = settings.value
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        remoteToolsClient.deleteEntry(s.remoteToolsConfig, entry, lanIp, tnIp, wgIp) { msg ->
            logEvent("REMOTE_TOOLS", msg)
            showBanner(msg)
        }
    }

    // --- Automation Routines Engine ---

    fun runAutomationRoutine(routine: com.example.core.automation.AutomationRoutine) {
        automationRunner.runRoutine(
            routine = routine,
            executor = { step -> executeAutomationStep(step) },
            onComplete = { _, summary ->
                logEvent("AUTOMATION", summary)
                showBanner(summary)
            }
        )
    }

    fun cancelAutomationRoutine() {
        automationRunner.cancel()
        showBanner("Automation routine cancelled")
    }

    fun addCustomAutomationRoutine(
        name: String,
        description: String,
        steps: List<com.example.core.automation.AutomationStep>
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank() || steps.isEmpty()) return
        val routine = com.example.core.automation.AutomationRoutine(
            id = "custom_${System.currentTimeMillis()}",
            name = cleanName,
            description = description.trim(),
            steps = steps,
            isBuiltIn = false
        )
        viewModelScope.launch(Dispatchers.IO) {
            val current = settings.value.automationRoutines.filterNot { it.isBuiltIn }
            preferences.setCustomAutomationRoutines(current + routine)
            logEvent("AUTOMATION", "Saved routine '$cleanName' (${steps.size} steps)")
            showBanner("Saved routine '$cleanName'")
        }
    }

    fun deleteCustomAutomationRoutine(routineId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val updated = settings.value.automationRoutines
                .filterNot { it.isBuiltIn || it.id == routineId }
            preferences.setCustomAutomationRoutines(updated)
            showBanner("Deleted custom routine")
        }
    }

    private suspend fun executeAutomationStep(step: com.example.core.automation.AutomationStep): Result<String> {
        return when (step.type) {
            com.example.core.automation.AutomationStepType.WAKE_ON_LAN -> {
                val mac = step.arg1.trim().ifBlank { settings.value.homePcMacAddress }
                val bcast = step.arg2.trim().ifBlank { settings.value.homePcBroadcastIp }
                if (mac.isBlank()) {
                    Result.failure(IllegalStateException("Configure Home PC MAC in Settings or routine step"))
                } else {
                    WakeOnLanClient.sendMagicPacket(mac, bcast, settings.value.homePcWolPort)
                        .map { "Sent Wake-on-LAN to $mac" }
                }
            }
            com.example.core.automation.AutomationStepType.SHELL_COMMAND -> {
                val cmd = step.arg1.trim()
                if (cmd.isBlank()) Result.failure(IllegalArgumentException("Empty shell command"))
                else if (adbClient.isConnected()) adbClient.shell(cmd, 8_000L)
                else if (shizukuBridge.refreshStatus().isReady) shizukuBridge.runShell(cmd)
                else Result.failure(IllegalStateException("Connect Wireless ADB or activate Shizuku / Embedded Local ADB"))
            }
            com.example.core.automation.AutomationStepType.LAUNCH_APP -> {
                val pkg = step.arg1.trim()
                if (pkg.isBlank()) Result.failure(IllegalArgumentException("Package name required"))
                else {
                    deviceLink.launchApp(pkg)
                    Result.success("Launched $pkg")
                }
            }
            com.example.core.automation.AutomationStepType.SET_VOLUME -> {
                val vol = step.arg1.trim().toIntOrNull()?.coerceIn(0, 15) ?: 8
                deviceLink.setVolume(com.example.core.link.VolumeStreamType.MEDIA, vol)
                Result.success("Media volume -> $vol")
            }
            com.example.core.automation.AutomationStepType.SET_DARK_MODE -> {
                val mode = when (step.arg1.trim().lowercase(Locale.US)) {
                    "yes", "on", "dark", "true" -> com.example.core.link.DarkModeState.YES
                    "no", "off", "light", "false" -> com.example.core.link.DarkModeState.NO
                    else -> com.example.core.link.DarkModeState.AUTO
                }
                deviceLink.setDarkMode(mode)
                Result.success("Dark mode -> ${mode.label}")
            }
            com.example.core.automation.AutomationStepType.SET_DND -> {
                val dnd = when (step.arg1.trim().lowercase(Locale.US)) {
                    "priority" -> com.example.core.link.DndMode.PRIORITY
                    "alarms" -> com.example.core.link.DndMode.ALARMS
                    "silence", "none" -> com.example.core.link.DndMode.SILENCE
                    else -> com.example.core.link.DndMode.OFF
                }
                deviceLink.setDndMode(dnd)
                Result.success("DND -> ${dnd.label}")
            }
            com.example.core.automation.AutomationStepType.QUICK_TOGGLE -> {
                val key = step.arg1.trim().lowercase(Locale.US)
                val enable = step.arg2.trim().lowercase(Locale.US) !in setOf("off", "false", "0")
                deviceLink.toggleQuickSetting(key, enable)
                Result.success("Toggle $key -> ${if (enable) "ON" else "OFF"}")
            }
            com.example.core.automation.AutomationStepType.HID_KEY_COMBO -> {
                val usage = step.arg1.trim().toIntOrNull()?.toByte() ?: 0x28.toByte()
                val mods = step.arg2.trim().toIntOrNull()?.toByte() ?: 0.toByte()
                sendHidKeyTap(usage, mods)
                Result.success("Sent HID key usage=$usage mod=$mods")
            }
            com.example.core.automation.AutomationStepType.START_REMOTE_MODE -> {
                val mode = RemoteMode.fromId(step.arg1.trim())
                selectRemoteMode(mode)
                Result.success("Selected mode ${mode.title}")
            }
            com.example.core.automation.AutomationStepType.DELAY_MS -> Result.success("Waited")
        }
    }

    // --- RustDesk, Xpra, Selkies, NoMachine, Deskflow, Steam Link ---
    fun updateExtraRemoteConfig(transform: (com.example.core.remotedesktop.ExtraRemoteConfig) -> com.example.core.remotedesktop.ExtraRemoteConfig) {
        val next = transform(settings.value.extraRemoteConfig)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setExtraRemoteConfig(next)
        }
    }

    fun probeOrConnectExtraRemote(overrideProtocol: com.example.core.remotedesktop.ExtraRemoteProtocol? = null) {
        val s = settings.value
        val activeCfg = if (overrideProtocol != null && s.extraRemoteConfig.protocol != overrideProtocol) {
            val updated = s.extraRemoteConfig.copy(protocol = overrideProtocol)
            viewModelScope.launch(Dispatchers.IO) { preferences.setExtraRemoteConfig(updated) }
            updated
        } else {
            s.extraRemoteConfig
        }
        if (activeCfg.isProtocolDisabled(activeCfg.protocol)) {
            showBanner("${activeCfg.protocol.label} is disabled — tap Enable first")
            return
        }
        if (!featureModuleManager.state.value.extraRemote.isReady) {
            showBanner("Enable Extra Remote Protocols add-on first")
            return
        }
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        extraRemoteClient.probeOrConnect(activeCfg, lanIp, tnIp, wgIp) { msg ->
            logEvent("EXTRA_REMOTE", msg)
        }
    }

    fun disconnectDeskflowKvm() {
        extraRemoteClient.disconnectKvm { logEvent("EXTRA_REMOTE", it) }
    }

    fun openExtraRemoteWebClient(overrideProtocol: com.example.core.remotedesktop.ExtraRemoteProtocol? = null) {
        val s = settings.value
        val proto = overrideProtocol ?: s.extraRemoteConfig.protocol
        if (s.extraRemoteConfig.isProtocolDisabled(proto)) {
            showBanner("${proto.label} is disabled — tap Enable first")
            return
        }
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        val url = s.extraRemoteConfig.buildWebClientUrl(proto, lanIp, tnIp, wgIp)
        if (url.isNullOrBlank()) {
            showBanner("Enter a host IP/hostname for ${proto.label} first")
            return
        }
        openInBuiltInBrowser(url, "${proto.label} Web")
    }

    fun startExtraRemoteEmbeddedWeb(overrideProtocol: com.example.core.remotedesktop.ExtraRemoteProtocol? = null) {
        val s = settings.value
        val proto = overrideProtocol ?: s.extraRemoteConfig.protocol
        if (s.extraRemoteConfig.isProtocolDisabled(proto)) {
            showBanner("${proto.label} is disabled — tap Enable first")
            return
        }
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        val url = s.extraRemoteConfig.buildWebClientUrl(proto, lanIp, tnIp, wgIp)
        if (url.isNullOrBlank()) {
            val discService = when (proto) {
                com.example.core.remotedesktop.ExtraRemoteProtocol.XPRA -> com.example.core.network.RemoteDiscoveryService.XPRA
                com.example.core.remotedesktop.ExtraRemoteProtocol.SELKIES -> com.example.core.network.RemoteDiscoveryService.SELKIES
                com.example.core.remotedesktop.ExtraRemoteProtocol.RUSTDESK -> com.example.core.network.RemoteDiscoveryService.RUSTDESK
                com.example.core.remotedesktop.ExtraRemoteProtocol.NOMACHINE -> com.example.core.network.RemoteDiscoveryService.NOMACHINE
                com.example.core.remotedesktop.ExtraRemoteProtocol.DESKFLOW -> com.example.core.network.RemoteDiscoveryService.DESKFLOW
                com.example.core.remotedesktop.ExtraRemoteProtocol.STEAM_REMOTE -> com.example.core.network.RemoteDiscoveryService.STEAM
            }
            showBanner("Searching for ${proto.label} hosts on LAN…")
            scanRemoteHosts(discService, autoSelectIfSingle = true)
            return
        }
        val mode = RemoteMode.fromExtraRemoteProtocol(proto)
        if (_uiState.value.streamConfig.mode != mode) {
            selectRemoteMode(mode)
        }
        _embeddedStreamWebSession.value = EmbeddedStreamWebSession(
            mode = mode,
            url = url,
            label = "${proto.label} Web"
        )
        logEvent("EXTRA_REMOTE", "Embedded ${proto.label} WebView started: $url")
        syncWidgetRuntimeStatus()
    }

    fun stopExtraRemoteEmbeddedWeb() {
        val current = _embeddedStreamWebSession.value ?: return
        _embeddedStreamWebSession.value = null
        logEvent("EXTRA_REMOTE", "Stopped embedded ${current.label}")
        syncWidgetRuntimeStatus()
    }

    fun openExtraRemoteExternalApp(overrideProtocol: com.example.core.remotedesktop.ExtraRemoteProtocol? = null) {
        val s = settings.value
        val proto = overrideProtocol ?: s.extraRemoteConfig.protocol
        if (s.extraRemoteConfig.isProtocolDisabled(proto)) {
            showBanner("${proto.label} is disabled — tap Enable first")
            return
        }
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        when (proto) {
            com.example.core.remotedesktop.ExtraRemoteProtocol.RUSTDESK -> {
                val target = s.extraRemoteConfig.rustdeskId.trim()
                    .ifBlank { s.extraRemoteConfig.resolveHost(lanIp, tnIp, wgIp) }
                ecosystemLauncher.openRustDesk(target)
            }
            com.example.core.remotedesktop.ExtraRemoteProtocol.NOMACHINE -> {
                ecosystemLauncher.openNoMachine()
            }
            com.example.core.remotedesktop.ExtraRemoteProtocol.STEAM_REMOTE -> {
                ecosystemLauncher.openSteamLink()
            }
            else -> openExtraRemoteWebClient(proto)
        }
    }

    fun launchSteamBigPictureEmbedded() {
        val s = settings.value
        val extra = s.extraRemoteConfig
        if (extra.isProtocolDisabled(com.example.core.remotedesktop.ExtraRemoteProtocol.STEAM_REMOTE)) {
            showBanner("Steam Link is disabled — tap Enable first")
            return
        }
        val mappedPacing = when (extra.steamQuality) {
            com.example.core.remotedesktop.SteamStreamQuality.FAST -> com.example.core.moonlight.MoonlightFramePacingMode.ULTRA_LOW_LATENCY
            com.example.core.remotedesktop.SteamStreamQuality.BALANCED -> com.example.core.moonlight.MoonlightFramePacingMode.BALANCED
            com.example.core.remotedesktop.SteamStreamQuality.BEAUTIFUL -> com.example.core.moonlight.MoonlightFramePacingMode.SMOOTHEST
        }
        val mappedAudio = when (extra.steamAudioChannels) {
            com.example.core.remotedesktop.SteamAudioChannels.STEREO -> com.example.core.moonlight.MoonlightAudioChannels.STEREO
            com.example.core.remotedesktop.SteamAudioChannels.SURROUND_51 -> com.example.core.moonlight.MoonlightAudioChannels.SURROUND_5_1
        }
        val mappedCodec = when (_uiState.value.streamConfig.videoCodec) {
            com.example.core.model.VideoCodecType.H264 -> com.example.core.moonlight.MoonlightPreferredCodec.H264
            com.example.core.model.VideoCodecType.HEVC -> com.example.core.moonlight.MoonlightPreferredCodec.HEVC
            com.example.core.model.VideoCodecType.AV1 -> com.example.core.moonlight.MoonlightPreferredCodec.AV1
            com.example.core.model.VideoCodecType.AUTO -> if (extra.steamHevc) {
                com.example.core.moonlight.MoonlightPreferredCodec.HEVC
            } else {
                com.example.core.moonlight.MoonlightPreferredCodec.H264
            }
        }
        selectRemoteMode(RemoteMode.MOONLIGHT)
        updateMoonlightVPlusConfig { cfg ->
            cfg.copy(
                selectedAppTitle = if (extra.steamStartDesktop) "Desktop" else "Steam Big Picture",
                preferredCodec = mappedCodec,
                framePacing = mappedPacing,
                lowLatencyDecode = extra.steamLowLatencyNetwork && extra.steamHardwareDecode,
                virtualDisplayOnHost = extra.steamMatchDisplayResolution,
                showStatsOverlay = extra.steamPerformanceOverlay,
                playAudioOnHost = extra.steamHostAudio,
                audioChannels = mappedAudio,
                micPassthrough = extra.steamMicPassthrough
            )
        }
        if (featureModuleManager.state.value.moonlight.isReady) {
            startMoonlightEmbeddedStream()
        } else {
            installFeatureModule(DynamicModuleIds.FEATURE_MOONLIGHT)
        }
    }

    fun discoverSteamLinkHosts() {
        val s = settings.value
        val extra = s.extraRemoteConfig
        val knownHosts = listOf(
            extra.lanHost,
            extra.tailnetHost,
            extra.wireguardHost,
            s.sunshineHost,
            s.moonlightVPlusConfig.tailnetHost,
            s.moonlightVPlusConfig.wireguardHost,
            s.wireguardConfig.peerIp,
            s.selfHostedAltIps.wireguardIp
        ).map { it.trim() }.filter { it.isNotBlank() }.distinct()
        steamLinkClient.discoverHosts(
            knownHosts = knownHosts,
            port = extra.steamPort.coerceIn(1, 65535),
            onLog = { logEvent("STEAM_LINK", it) }
        )
        scanRemoteHosts(com.example.core.network.RemoteDiscoveryService.STEAM, autoSelectIfSingle = false)
    }

    fun scanRemoteHosts(
        service: com.example.core.network.RemoteDiscoveryService,
        autoSelectIfSingle: Boolean = false
    ) {
        if (service.id in _scanningRemoteServices.value) return
        _scanningRemoteServices.update { it + service.id }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val s = settings.value
                val discovered = if (service == com.example.core.network.RemoteDiscoveryService.MOONLIGHT) {
                    val hosts = moonlightSessionClient.discoverHostsOnLan()
                    hosts.map { info ->
                        com.example.core.network.DiscoveredRemoteHost(
                            serviceId = service.id,
                            hostAddress = info.host,
                            port = info.httpPort,
                            displayName = info.hostName.ifBlank { info.host },
                            source = if (info.isPaired) "Paired" else "mDNS"
                        )
                    }
                } else {
                    val extraPorts = when (service) {
                        com.example.core.network.RemoteDiscoveryService.VNC -> listOf(s.vncConfig.port)
                        com.example.core.network.RemoteDiscoveryService.RDP -> listOf(s.freeRdpConfig.port)
                        com.example.core.network.RemoteDiscoveryService.STEAM -> listOf(s.extraRemoteConfig.steamPort)
                        com.example.core.network.RemoteDiscoveryService.XPRA -> listOf(s.extraRemoteConfig.xpraPort)
                        com.example.core.network.RemoteDiscoveryService.SELKIES -> listOf(s.extraRemoteConfig.selkiesPort)
                        com.example.core.network.RemoteDiscoveryService.RUSTDESK -> listOf(s.extraRemoteConfig.rustdeskPort)
                        com.example.core.network.RemoteDiscoveryService.NOMACHINE -> listOf(s.extraRemoteConfig.nomachinePort, s.extraRemoteConfig.nomachineWebPort)
                        com.example.core.network.RemoteDiscoveryService.DESKFLOW -> listOf(s.extraRemoteConfig.deskflowPort)
                        com.example.core.network.RemoteDiscoveryService.MOONLIGHT -> emptyList()
                    }
                    remoteHostDiscovery.discover(service = service, extraPorts = extraPorts)
                }
                _discoveredRemoteHosts.update { cur -> cur + (service.id to discovered) }
                when {
                    discovered.isEmpty() -> {
                        showBanner("No ${service.label} hosts found on LAN")
                        logEvent("DISCOVERY", "No ${service.label} hosts found on LAN")
                    }
                    autoSelectIfSingle && discovered.size == 1 -> {
                        selectDiscoveredRemoteHost(service, discovered.first())
                    }
                    else -> {
                        showBanner("Found ${discovered.size} ${service.label} host(s) — tap one to select")
                        logEvent("DISCOVERY", "Found ${discovered.size} ${service.label} host(s)")
                    }
                }
            } finally {
                _scanningRemoteServices.update { it - service.id }
            }
        }
    }

    fun selectDiscoveredRemoteHost(
        service: com.example.core.network.RemoteDiscoveryService,
        host: com.example.core.network.DiscoveredRemoteHost
    ) {
        val cleanIp = host.hostAddress.trim()
        if (cleanIp.isBlank()) return
        val s = settings.value
        viewModelScope.launch(Dispatchers.IO) {
            when (service) {
                com.example.core.network.RemoteDiscoveryService.MOONLIGHT -> {
                    preferences.setSunshineEndpoint(cleanIp, s.sunshinePort)
                    val cur = s.moonlightVPlusConfig
                    val existing = cur.activeSavedHost()
                    if (existing != null) {
                        val updated = cur.savedHosts.map {
                            if (it.id == existing.id) {
                                it.copy(
                                    lanHost = cleanIp,
                                    hostName = host.displayName.ifBlank { it.hostName }
                                )
                            } else {
                                it
                            }
                        }
                        preferences.setMoonlightVPlusConfig(cur.copy(hostRoute = com.example.core.moonlight.MoonlightHostRoute.LAN, savedHosts = updated))
                    } else {
                        preferences.setMoonlightVPlusConfig(cur.copy(hostRoute = com.example.core.moonlight.MoonlightHostRoute.LAN))
                    }
                    probeMoonlightHost(cleanIp)
                }
                com.example.core.network.RemoteDiscoveryService.VNC -> {
                    preferences.setVncConfig(
                        s.vncConfig.copy(
                            lanHost = cleanIp,
                            port = host.port.takeIf { it in 1..65535 } ?: s.vncConfig.port,
                            hostRoute = com.example.core.vnc.VncHostRoute.LAN
                        )
                    )
                    probeVncHost()
                }
                com.example.core.network.RemoteDiscoveryService.RDP -> {
                    preferences.setFreeRdpConfig(
                        s.freeRdpConfig.copy(
                            lanHost = cleanIp,
                            port = host.port.takeIf { it in 1..65535 } ?: s.freeRdpConfig.port,
                            hostRoute = com.example.core.rdp.RdpHostRoute.LAN
                        )
                    )
                    probeFreeRdpHost()
                }
                com.example.core.network.RemoteDiscoveryService.STEAM -> {
                    preferences.setExtraRemoteConfig(
                        s.extraRemoteConfig.copy(
                            lanHost = cleanIp,
                            steamPort = host.port.takeIf { it in 1..65535 } ?: s.extraRemoteConfig.steamPort,
                            route = com.example.core.remotedesktop.ExtraRemoteRoute.LAN
                        )
                    )
                    probeOrConnectExtraRemote(com.example.core.remotedesktop.ExtraRemoteProtocol.STEAM_REMOTE)
                }
                com.example.core.network.RemoteDiscoveryService.XPRA -> {
                    preferences.setExtraRemoteConfig(
                        s.extraRemoteConfig.copy(
                            lanHost = cleanIp,
                            xpraPort = host.port.takeIf { it in 1..65535 } ?: s.extraRemoteConfig.xpraPort,
                            route = com.example.core.remotedesktop.ExtraRemoteRoute.LAN
                        )
                    )
                    probeOrConnectExtraRemote(com.example.core.remotedesktop.ExtraRemoteProtocol.XPRA)
                }
                com.example.core.network.RemoteDiscoveryService.SELKIES -> {
                    preferences.setExtraRemoteConfig(
                        s.extraRemoteConfig.copy(
                            lanHost = cleanIp,
                            selkiesPort = host.port.takeIf { it in 1..65535 } ?: s.extraRemoteConfig.selkiesPort,
                            route = com.example.core.remotedesktop.ExtraRemoteRoute.LAN
                        )
                    )
                    probeOrConnectExtraRemote(com.example.core.remotedesktop.ExtraRemoteProtocol.SELKIES)
                }
                com.example.core.network.RemoteDiscoveryService.RUSTDESK -> {
                    preferences.setExtraRemoteConfig(
                        s.extraRemoteConfig.copy(
                            lanHost = cleanIp,
                            rustdeskPort = host.port.takeIf { it in 1..65535 } ?: s.extraRemoteConfig.rustdeskPort,
                            route = com.example.core.remotedesktop.ExtraRemoteRoute.LAN
                        )
                    )
                    probeOrConnectExtraRemote(com.example.core.remotedesktop.ExtraRemoteProtocol.RUSTDESK)
                }
                com.example.core.network.RemoteDiscoveryService.NOMACHINE -> {
                    preferences.setExtraRemoteConfig(
                        s.extraRemoteConfig.copy(
                            lanHost = cleanIp,
                            nomachinePort = host.port.takeIf { it in 1..65535 } ?: s.extraRemoteConfig.nomachinePort,
                            route = com.example.core.remotedesktop.ExtraRemoteRoute.LAN
                        )
                    )
                    probeOrConnectExtraRemote(com.example.core.remotedesktop.ExtraRemoteProtocol.NOMACHINE)
                }
                com.example.core.network.RemoteDiscoveryService.DESKFLOW -> {
                    preferences.setExtraRemoteConfig(
                        s.extraRemoteConfig.copy(
                            lanHost = cleanIp,
                            deskflowPort = host.port.takeIf { it in 1..65535 } ?: s.extraRemoteConfig.deskflowPort,
                            route = com.example.core.remotedesktop.ExtraRemoteRoute.LAN
                        )
                    )
                }
            }
            showBanner("Selected ${host.chipLabel()}")
        }
    }

    fun pairSteamLinkHost(hostOverride: String = "") {
        val s = settings.value
        val extra = s.extraRemoteConfig
        val host = hostOverride.trim().ifBlank {
            extra.resolveHost(
                fallbackLan = s.sunshineHost,
                fallbackTailnet = s.moonlightVPlusConfig.tailnetHost,
                fallbackWg = s.wireguardConfig.peerIp.ifBlank { s.selfHostedAltIps.wireguardIp }
            )
        }
        if (host.isBlank()) {
            showBanner("Scan LAN or enter a Steam PC host IP first")
            return
        }
        steamLinkClient.requestPairing(
            rawHost = host,
            port = extra.steamPort.coerceIn(1, 65535),
            onLog = { logEvent("STEAM_LINK", it) }
        )
    }

    fun connectSteamLinkClient(hostOverride: String = "", steamAppIdOverride: String = "") {
        val s = settings.value
        val extra = s.extraRemoteConfig
        val host = hostOverride.trim().ifBlank {
            extra.resolveHost(
                fallbackLan = s.sunshineHost,
                fallbackTailnet = s.moonlightVPlusConfig.tailnetHost,
                fallbackWg = s.wireguardConfig.peerIp.ifBlank { s.selfHostedAltIps.wireguardIp }
            )
        }
        if (host.isBlank()) {
            showBanner("Scan LAN or enter a Steam PC host IP first")
            return
        }
        if (hostOverride.isNotBlank() && extra.lanHost != host) {
            updateExtraRemoteConfig { it.copy(lanHost = host) }
        }
        val cleanAppId = steamAppIdOverride.filter { it.isDigit() }
        if (cleanAppId != extra.steamAppId && steamAppIdOverride.isNotBlank()) {
            updateExtraRemoteConfig { it.copy(steamAppId = cleanAppId) }
        }
        steamLinkClient.startSession(
            rawHost = host,
            config = extra,
            steamAppIdOverride = cleanAppId,
            onLog = { logEvent("STEAM_LINK", it) }
        )
    }

    fun disconnectSteamLinkClient() {
        steamLinkClient.stopSession { logEvent("STEAM_LINK", it) }
    }

    fun launchMoonlightSteam(steamAppId: String = "") {
        val cleanId = steamAppId.filter { it.isDigit() }
        val hostSteamApp = moonlightSessionState.value.apps.firstOrNull {
            it.title.contains("steam", ignoreCase = true)
        }
        selectRemoteMode(RemoteMode.MOONLIGHT)
        updateMoonlightVPlusConfig { cfg ->
            val effectiveId = cleanId.ifBlank { if (cfg.steamAutoLaunchAppId) cfg.steamAppId.filter { it.isDigit() } else "" }
            val nextTitle = when {
                effectiveId.isNotBlank() -> "Steam #$effectiveId"
                hostSteamApp != null -> hostSteamApp.title.ifBlank { "Steam" }
                else -> "Steam"
            }
            cfg.copy(
                selectedAppId = hostSteamApp?.id ?: com.example.core.moonlight.MOONLIGHT_STEAM_VIRTUAL_APP_ID,
                selectedAppTitle = nextTitle,
                steamAppId = if (cleanId.isNotBlank()) cleanId else cfg.steamAppId
            )
        }
        if (featureModuleManager.state.value.moonlight.isReady) {
            startMoonlightEmbeddedStream()
        } else {
            installFeatureModule(DynamicModuleIds.FEATURE_MOONLIGHT)
        }
    }

    fun saveSteamGameShortcut(appId: String, title: String) {
        val cleanId = appId.trim().trim('"')
        if (cleanId.isBlank()) return
        val cleanTitle = title.trim()
        val shortcut = com.example.core.steam.SteamGameShortcut(appId = cleanId, title = cleanTitle)
        updateMoonlightVPlusConfig { cfg ->
            val next = cfg.savedSteamGames
                .filterNot { it.appId == cleanId } +
                shortcut
            cfg.copy(
                savedSteamGames = next.sortedBy { it.displayLabel().lowercase() }
            )
        }
        showBanner("Saved ${shortcut.displayLabel()}")
    }

    fun deleteSteamGameShortcut(appId: String) {
        val cleanId = appId.trim().trim('"')
        updateMoonlightVPlusConfig { cfg ->
            cfg.copy(savedSteamGames = cfg.savedSteamGames.filterNot { it.appId == cleanId })
        }
    }

    fun toggleRemoteAppDisabled(mode: RemoteMode) {
        when (mode) {
            RemoteMode.MOONLIGHT -> setFeatureModuleEnabled(
                DynamicModuleIds.FEATURE_MOONLIGHT,
                !featureModuleManager.state.value.moonlight.isReady
            )
            RemoteMode.RDP -> setFeatureModuleEnabled(
                DynamicModuleIds.FEATURE_FREERDP,
                !featureModuleManager.state.value.freerdp.isReady
            )
            RemoteMode.VNC -> setFeatureModuleEnabled(
                DynamicModuleIds.FEATURE_VNC,
                !featureModuleManager.state.value.vnc.isReady
            )
            RemoteMode.CHROME_REMOTE -> toggleRemoteProtocolIdDisabled(RemoteMode.CHROME_REMOTE.id, "Chrome RD")
            else -> {
                val proto = mode.toExtraRemoteProtocolOrNull() ?: return
                toggleExtraProtocolDisabled(proto)
            }
        }
    }

    fun toggleExtraProtocolDisabled(proto: com.example.core.remotedesktop.ExtraRemoteProtocol) {
        val isDisabling = !settings.value.extraRemoteConfig.isProtocolDisabled(proto)
        if (isDisabling) {
            val mode = RemoteMode.fromExtraRemoteProtocol(proto)
            if (_embeddedStreamWebSession.value?.mode == mode) {
                stopExtraRemoteEmbeddedWeb()
            }
            if (proto == com.example.core.remotedesktop.ExtraRemoteProtocol.DESKFLOW && extraRemoteClient.state.value.isKvmConnected) {
                disconnectDeskflowKvm()
            }
        }
        toggleRemoteProtocolIdDisabled(proto.id, proto.label)
    }

    private fun toggleRemoteProtocolIdDisabled(id: String, label: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val cur = preferences.settingsFlow.first().extraRemoteConfig
            val wasDisabled = id in cur.disabledProtocols
            val nextSet = if (wasDisabled) cur.disabledProtocols - id else cur.disabledProtocols + id
            preferences.setExtraRemoteConfig(cur.copy(disabledProtocols = nextSet))
            showBanner(if (wasDisabled) "$label enabled" else "$label disabled")
            logEvent("EXTRA_REMOTE", if (wasDisabled) "$label enabled" else "$label disabled")
        }
    }

    fun removeExtraRemoteProtocol(proto: com.example.core.remotedesktop.ExtraRemoteProtocol) {
        removeStreamMode(
            modeId = RemoteMode.fromExtraRemoteProtocol(proto).id,
            isCustomMode = false,
            scopeAllProfiles = true
        )
    }

    fun restoreHiddenExtraRemoteProtocols() {
        viewModelScope.launch(Dispatchers.IO) {
            val curSettings = preferences.settingsFlow.first()
            val extraModeIds = com.example.core.remotedesktop.ExtraRemoteProtocol.entries
                .map { RemoteMode.fromExtraRemoteProtocol(it).id }
                .toSet()
            preferences.setGloballyHiddenModeIds(curSettings.globallyHiddenModeIds - extraModeIds)
            preferences.setExtraRemoteConfig(curSettings.extraRemoteConfig.copy(hiddenProtocols = emptySet()))
            showBanner("Restored remote desktop protocols")
        }
    }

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

    fun updateMoonlightVPlusConfig(transform: (MoonlightVPlusConfig) -> MoonlightVPlusConfig) {
        val prev = settings.value.moonlightVPlusConfig
        val next = transform(prev)
        val switchedHost = next.activeHostId != prev.activeHostId && next.activeHostId.isNotBlank()
        val switchedProfile = if (switchedHost) {
            next.savedHosts.firstOrNull { it.id == next.activeHostId }
        } else null
        val turnedOnGyro = next.gyroAimEnabled && !prev.gyroAimEnabled
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setMoonlightVPlusConfig(next)
            if (turnedOnGyro && !settings.value.gamepadDsuServerEnabled) {
                gamepadHid.setGamepadDsuServerEnabled(true)
            }
            if (switchedProfile != null) {
                preferences.setSunshineEndpoint(switchedProfile.lanHost.trim(), settings.value.sunshinePort)
                moonlightSessionClient.clearHostSessionForSwitch()
                val s = settings.value
                val wgFallback = s.wireguardConfig.peerIp.ifBlank { s.selfHostedAltIps.wireguardIp }
                val target = next.hostRoute.resolveEndpoint(
                    lanHost = switchedProfile.lanHost,
                    tailnetHost = switchedProfile.tailnetHost,
                    wireguardHost = switchedProfile.wireguardHost.ifBlank { wgFallback },
                    preferTailnetOnAuto = embeddedTailnetManager.state.value.isConnected,
                    preferWireGuardOnAuto = embeddedWireGuardManager.state.value.isConnected
                )
                if (target.isNotBlank()) {
                    val res = moonlightSessionClient.probeHostWithRecovery(
                        rawHost = target,
                        expectedUniqueId = switchedProfile.uniqueId,
                        expectedMac = switchedProfile.macAddress,
                        expectedHostName = switchedProfile.hostName,
                        onIpUpdated = { newIp, info -> syncSavedHostMetadata(newIp, info) }
                    )
                    res.getOrNull()?.let { syncSavedHostMetadata(it.host, it) }
                }
            }
        }
    }

    private suspend fun syncSavedHostMetadata(endpoint: String, info: MoonlightHostInfo) {
        val clean = endpoint.trim().ifBlank { info.host.trim() }
        if (clean.isBlank()) return
        val cleanMac = WakeOnLanClient.formatMac(info.macAddress).orEmpty()
        val s = settings.value
        val cur = s.moonlightVPlusConfig
        val idxByIdentity = cur.savedHosts.indexOfFirst { it.matchesIdentity(info) }
        val idx = if (idxByIdentity >= 0) idxByIdentity else cur.savedHosts.indexOfFirst { it.matchesEndpoint(clean) }
        val isTailnetEndpoint = clean.startsWith("100.") || clean.endsWith(".ts.net", ignoreCase = true)
        val isKnownWireGuard = idx >= 0 && clean.equals(cur.savedHosts[idx].wireguardHost.trim(), ignoreCase = true)
        val isKnownTailnet = idx >= 0 && clean.equals(cur.savedHosts[idx].tailnetHost.trim(), ignoreCase = true)
        val shouldUpdateLan = !isTailnetEndpoint && !isKnownWireGuard && !isKnownTailnet

        val activeMatches = idx >= 0 && (cur.savedHosts[idx].id == cur.activeHostId || cur.activeHostId.isBlank())
        val nextHostMac = if (cleanMac.isNotBlank() && (activeMatches || cur.hostMacAddress.isBlank())) {
            cleanMac
        } else {
            cur.hostMacAddress
        }
        if (idx >= 0) {
            val existing = cur.savedHosts[idx]
            val updatedProfile = existing.copy(
                lanHost = if (shouldUpdateLan && clean.isNotBlank()) clean else existing.lanHost,
                externalHost = info.externalIp.trim().ifBlank { existing.externalHost },
                ipv6Host = info.ipv6Address.trim().ifBlank { existing.ipv6Host },
                isPaired = info.isPaired,
                macAddress = cleanMac.ifBlank { existing.macAddress },
                uniqueId = info.uniqueId.trim().ifBlank { existing.uniqueId },
                hostName = info.hostName.trim().ifBlank { existing.hostName }
            )
            if (updatedProfile != existing || nextHostMac != cur.hostMacAddress) {
                val updated = cur.savedHosts.toMutableList().apply { this[idx] = updatedProfile }
                preferences.setMoonlightVPlusConfig(
                    cur.copy(
                        savedHosts = updated,
                        hostMacAddress = nextHostMac
                    )
                )
            }
            if (activeMatches && shouldUpdateLan && clean.isNotBlank() && clean != s.sunshineHost) {
                preferences.setSunshineEndpoint(clean, s.sunshinePort)
                logEvent("MOONLIGHT", "Updated host ${updatedProfile.displayLabel()} IP → $clean")
            }
        } else if (nextHostMac != cur.hostMacAddress) {
            preferences.setMoonlightVPlusConfig(cur.copy(hostMacAddress = nextHostMac))
        }
    }

    private suspend fun syncSavedHostPairedState(
        endpoint: String,
        paired: Boolean,
        macAddress: String = ""
    ) {
        val clean = endpoint.trim()
        if (clean.isBlank()) return
        val cleanMac = WakeOnLanClient.formatMac(macAddress).orEmpty()
        val cur = settings.value.moonlightVPlusConfig
        val idx = cur.savedHosts.indexOfFirst { it.matchesEndpoint(clean) }
        val activeMatches = idx >= 0 && cur.savedHosts[idx].id == cur.activeHostId
        val nextHostMac = if (cleanMac.isNotBlank() && (activeMatches || cur.hostMacAddress.isBlank())) {
            cleanMac
        } else {
            cur.hostMacAddress
        }
        val hostsChanged = idx >= 0 && (
            cur.savedHosts[idx].isPaired != paired ||
                (cleanMac.isNotBlank() && cur.savedHosts[idx].macAddress != cleanMac)
            )
        if (hostsChanged || nextHostMac != cur.hostMacAddress) {
            val updated = if (hostsChanged) {
                cur.savedHosts.toMutableList().apply {
                    val existing = this[idx]
                    this[idx] = existing.copy(
                        isPaired = paired,
                        macAddress = cleanMac.ifBlank { existing.macAddress }
                    )
                }
            } else {
                cur.savedHosts
            }
            preferences.setMoonlightVPlusConfig(
                cur.copy(
                    savedHosts = updated,
                    hostMacAddress = nextHostMac
                )
            )
        }
    }

    private fun resolveEffectivePcHost(lanHostOverride: String = ""): Pair<String, String> {
        val s = settings.value
        val vPlus = s.moonlightVPlusConfig
        val lan = lanHostOverride.trim()
            .ifBlank { s.sunshineHost.trim() }
            .ifBlank { homeServer.resolveHomeServerHost().trim() }
        val tailnet = vPlus.tailnetHost.trim()
        val wg = vPlus.wireguardHost.trim()
            .ifBlank { s.wireguardConfig.peerIp.trim() }
            .ifBlank { s.selfHostedAltIps.wireguardIp.trim() }
        val tailnetActive = embeddedTailnetManager.state.value.isConnected
        val wgActive = embeddedWireGuardManager.state.value.isConnected
        return when (vPlus.hostRoute) {
            com.example.core.moonlight.MoonlightHostRoute.TAILNET -> when {
                tailnet.isNotBlank() -> tailnet to "TAILNET"
                wg.isNotBlank() -> wg to "WIREGUARD"
                else -> lan to "LAN"
            }
            com.example.core.moonlight.MoonlightHostRoute.WIREGUARD -> when {
                wg.isNotBlank() -> wg to "WIREGUARD"
                tailnet.isNotBlank() -> tailnet to "TAILNET"
                else -> lan to "LAN"
            }
            com.example.core.moonlight.MoonlightHostRoute.LAN -> when {
                lan.isNotBlank() -> lan to "LAN"
                tailnet.isNotBlank() -> tailnet to "TAILNET"
                else -> wg to "WIREGUARD"
            }
            com.example.core.moonlight.MoonlightHostRoute.AUTO_DUAL -> when {
                tailnetActive && tailnet.isNotBlank() -> tailnet to "TAILNET"
                wgActive && wg.isNotBlank() -> wg to "WIREGUARD"
                lan.isNotBlank() -> lan to "LAN"
                tailnet.isNotBlank() -> tailnet to "TAILNET"
                wg.isNotBlank() -> wg to "WIREGUARD"
                else -> "" to ""
            }
        }
    }

    fun probeMoonlightHost(host: String) {
        val s = settings.value
        val vPlus = s.moonlightVPlusConfig
        val clean = host.trim()
        val (primary, _) = resolveEffectivePcHost(clean)
        val lan = clean.ifBlank { s.sunshineHost.trim() }.ifBlank { homeServer.resolveHomeServerHost().trim() }
        val tailnet = vPlus.tailnetHost.trim()
        val wg = vPlus.wireguardHost.trim()
            .ifBlank { s.wireguardConfig.peerIp.trim() }
            .ifBlank { s.selfHostedAltIps.wireguardIp.trim() }
        val fallbacks = listOf(lan, tailnet, wg)
            .filter { it.isNotBlank() && !it.equals(primary, ignoreCase = true) }
            .distinct()
        if (primary.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            if (clean.isNotBlank() &&
                !clean.equals(tailnet, ignoreCase = true) &&
                !clean.equals(wg, ignoreCase = true) &&
                clean != s.sunshineHost
            ) {
                preferences.setSunshineEndpoint(clean, s.sunshinePort)
            }
            val activeHost = vPlus.activeSavedHost()
            val expectedUid = activeHost?.uniqueId.orEmpty()
            val expectedMac = activeHost?.macAddress?.ifBlank { vPlus.hostMacAddress } ?: vPlus.hostMacAddress
            val expectedName = activeHost?.hostName.orEmpty()
            val allowMdns = vPlus.hostRoute == com.example.core.moonlight.MoonlightHostRoute.AUTO_DUAL ||
                vPlus.hostRoute == com.example.core.moonlight.MoonlightHostRoute.LAN
            val firstInfo = moonlightSessionClient.probeHostWithRecovery(
                rawHost = primary,
                expectedUniqueId = expectedUid,
                expectedMac = expectedMac,
                expectedHostName = expectedName,
                allowMdns = allowMdns && fallbacks.isEmpty(),
                onIpUpdated = { newIp, info -> syncSavedHostMetadata(newIp, info) }
            ).getOrNull()
            if (firstInfo != null) {
                syncSavedHostMetadata(firstInfo.host, firstInfo)
            } else if (vPlus.hostRoute == com.example.core.moonlight.MoonlightHostRoute.AUTO_DUAL) {
                var matchedFb = false
                for (fb in fallbacks) {
                    val fbInfo = moonlightSessionClient.probeHost(fb).getOrNull()
                    if (fbInfo != null) {
                        syncSavedHostMetadata(fb, fbInfo)
                        matchedFb = true
                        break
                    }
                }
                if (!matchedFb && allowMdns) {
                    val recovered = moonlightSessionClient.rediscoverHostByIdentity(
                        expectedUniqueId = expectedUid,
                        expectedMac = expectedMac,
                        expectedHostName = expectedName
                    )
                    if (recovered != null) {
                        syncSavedHostMetadata(recovered.host, recovered)
                        moonlightSessionClient.probeHost(recovered.host)
                    }
                }
            }
        }
    }

    fun pairMoonlightHost(host: String) {
        val s = settings.value
        val vPlus = s.moonlightVPlusConfig
        val clean = host.trim()
        val (target, _) = resolveEffectivePcHost(clean)
        if (target.isBlank()) return
        val wgFallback = vPlus.wireguardHost.trim()
            .ifBlank { s.wireguardConfig.peerIp.trim() }
            .ifBlank { s.selfHostedAltIps.wireguardIp.trim() }
        val activeHost = vPlus.activeSavedHost()
        viewModelScope.launch(Dispatchers.IO) {
            if (clean.isNotBlank() &&
                !clean.equals(vPlus.tailnetHost.trim(), ignoreCase = true) &&
                !clean.equals(wgFallback, ignoreCase = true) &&
                clean != s.sunshineHost
            ) {
                preferences.setSunshineEndpoint(clean, s.sunshinePort)
            }
            val res = moonlightSessionClient.startPairing(
                rawHost = target,
                expectedUniqueId = activeHost?.uniqueId.orEmpty(),
                expectedMac = activeHost?.macAddress?.ifBlank { vPlus.hostMacAddress } ?: vPlus.hostMacAddress,
                expectedHostName = activeHost?.hostName.orEmpty(),
                onIpUpdated = { newIp, info -> syncSavedHostMetadata(newIp, info) }
            )
            res.onSuccess {
                val info = moonlightSessionState.value.hostInfo
                if (info != null) {
                    syncSavedHostMetadata(info.host, info.copy(isPaired = true))
                } else {
                    syncSavedHostPairedState(target, true)
                }
            }
            res.onFailure { showBanner(it.message ?: "Pairing failed") }
        }
    }

    fun wakeMoonlightHost(macOverride: String = "") {
        val vPlus = settings.value.moonlightVPlusConfig
        val resolvedMac = macOverride.trim()
            .ifBlank { vPlus.hostMacAddress.trim() }
            .ifBlank { vPlus.activeSavedHost()?.macAddress?.trim().orEmpty() }
            .ifBlank { moonlightSessionState.value.hostInfo?.macAddress?.trim().orEmpty() }
        if (resolvedMac.isBlank()) {
            showBanner("Enter a PC MAC address (or Ping once on LAN) to send Wake-on-LAN")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            WakeOnLanClient.sendMagicPacket(macAddress = resolvedMac)
                .onSuccess { msg ->
                    logEvent("MOONLIGHT", msg)
                    showBanner(msg)
                }
                .onFailure { err ->
                    showBanner(err.message ?: "Wake-on-LAN failed")
                }
        }
    }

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

    fun startMoonlightEmbeddedStream() {
        val s = settings.value
        val vPlus = s.moonlightVPlusConfig
        val (primary, routeLabel) = resolveEffectivePcHost()
        if (primary.isBlank()) {
            showBanner("Searching for Moonlight hosts on LAN…")
            scanRemoteHosts(com.example.core.network.RemoteDiscoveryService.MOONLIGHT, autoSelectIfSingle = true)
            return
        }
        val wolMac = vPlus.hostMacAddress.trim()
            .ifBlank { vPlus.activeSavedHost()?.macAddress?.trim().orEmpty() }
            .ifBlank { moonlightSessionState.value.hostInfo?.macAddress?.trim().orEmpty() }
        if (vPlus.wolEnabled && wolMac.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                WakeOnLanClient.sendMagicPacket(macAddress = wolMac)
            }
        }
        val lan = s.sunshineHost.trim().ifBlank { homeServer.resolveHomeServerHost().trim() }
        val tailnet = vPlus.tailnetHost.trim()
        val wg = vPlus.wireguardHost.trim()
            .ifBlank { s.wireguardConfig.peerIp.trim() }
            .ifBlank { s.selfHostedAltIps.wireguardIp.trim() }
        val fallbackCandidates = if (vPlus.hostRoute == com.example.core.moonlight.MoonlightHostRoute.AUTO_DUAL) {
            listOf(lan to "LAN", tailnet to "TAILNET", wg to "WIREGUARD")
                .filter { (h, _) -> h.isNotBlank() && !h.equals(primary, ignoreCase = true) }
        } else {
            emptyList()
        }
        if (vPlus.backgroundPlay) {
            runCatching {
                DockHubForegroundService.startSession(
                    app,
                    "Moonlight Background Play",
                    needsWakeLock = true
                )
            }
        }
        val activeSavedHost = vPlus.activeSavedHost()
        moonlightSessionClient.startStream(
            rawHost = primary,
            streamConfig = _uiState.value.streamConfig,
            vPlusConfig = vPlus,
            fallbackHost = fallbackCandidates.firstOrNull()?.first.orEmpty(),
            routeLabel = routeLabel,
            fallbackCandidates = fallbackCandidates,
            expectedUniqueId = activeSavedHost?.uniqueId.orEmpty(),
            expectedMac = wolMac,
            expectedHostName = activeSavedHost?.hostName.orEmpty(),
            onHostIpResolved = { resolvedIp, info ->
                viewModelScope.launch(Dispatchers.IO) {
                    syncSavedHostMetadata(resolvedIp, info)
                }
            },
            onLog = { logEvent("MOONLIGHT", it) }
        )
    }

    fun stopMoonlightEmbeddedStream(quitRemoteApp: Boolean = false) {
        moonlightSessionClient.stopStream(quitRemoteApp = quitRemoteApp) {
            logEvent("MOONLIGHT", it)
        }
    }

    fun setMoonlightSyncedBrightness(pct: Int) {
        val clamped = pct.coerceIn(1, 100)
        val s = settings.value
        val (host, _) = resolveEffectivePcHost()
        val pushToHost = s.moonlightVPlusConfig.brightnessSyncMode ==
            com.example.core.moonlight.MoonlightBrightnessSyncMode.TWO_WAY
        updateMoonlightVPlusConfig { it.copy(syncedBrightnessPct = clamped) }
        moonlightSessionClient.setManualSyncedBrightness(host = host, pct = clamped, pushToHost = pushToHost)
    }

    private fun resolveActiveRemoteVolumeHost(): String {
        val s = settings.value
        val mode = _uiState.value.streamConfig.mode
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        return when (mode) {
            RemoteMode.MOONLIGHT -> resolveEffectivePcHost().first
            RemoteMode.VNC -> resolveVncTargetHost()
            RemoteMode.RDP -> resolveFreeRdpTargetHost()
            RemoteMode.STEAM_REMOTE,
            RemoteMode.RUSTDESK,
            RemoteMode.XPRA,
            RemoteMode.SELKIES,
            RemoteMode.NOMACHINE,
            RemoteMode.DESKFLOW -> {
                s.extraRemoteConfig.resolveHost(
                    fallbackLan = lanIp,
                    fallbackTailnet = tnIp,
                    fallbackWg = wgIp
                )
            }
            else -> resolveEffectivePcHost().first
        }.trim()
    }

    private fun maybeDispatchMoonlightMediaKey(action: String): Boolean {
        val mode = _uiState.value.streamConfig.mode
        if (mode != RemoteMode.MOONLIGHT || !moonlightSessionClient.state.value.isStreaming) {
            return false
        }
        moonlightSessionClient.dispatchGameStreamInput(
            summary = action,
            spoofType = settings.value.moonlightVPlusConfig.controllerSpoof
        )
        return true
    }

    fun setRemoteHostVolume(pct: Int) {
        val host = resolveActiveRemoteVolumeHost()
        val sshCfg = settings.value.remoteToolsConfig
        viewModelScope.launch(Dispatchers.IO) {
            remoteHostVolumeController.setVolume(
                host = host,
                pct = pct,
                sshConfig = sshCfg,
                onMediaKeyFallback = ::maybeDispatchMoonlightMediaKey
            )
            logEvent("VOLUME", "Set remote host volume → ${pct.coerceIn(0, 100)}% ($host)")
        }
    }

    fun toggleRemoteHostMute() {
        val host = resolveActiveRemoteVolumeHost()
        val sshCfg = settings.value.remoteToolsConfig
        viewModelScope.launch(Dispatchers.IO) {
            remoteHostVolumeController.toggleMute(
                host = host,
                sshConfig = sshCfg,
                onMediaKeyFallback = ::maybeDispatchMoonlightMediaKey
            )
            logEvent("VOLUME", "Toggled remote host mute ($host)")
        }
    }

    fun refreshRemoteHostVolume() {
        val host = resolveActiveRemoteVolumeHost()
        val sshCfg = settings.value.remoteToolsConfig
        viewModelScope.launch(Dispatchers.IO) {
            remoteHostVolumeController.refreshVolume(host = host, sshConfig = sshCfg)
        }
    }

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

    fun autoReconnectHidIfIdle() {
        bluetoothHidController.autoReconnectLastHostIfIdle()
    }

    fun launchExternalAppFromTerminal(rawTarget: String): Result<String> {
        val clean = rawTarget.trim()
        if (clean.isBlank()) return Result.failure(IllegalArgumentException("Enter an app name, package, or URL"))
        val key = clean.lowercase()
        val pm = app.packageManager

        fun startIntent(intent: android.content.Intent, label: String): Result<String> =
            runCatching {
                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                app.startActivity(intent)
                "Opened $label"
            }

        return when (key) {
            "bt", "bluetooth" -> startIntent(android.content.Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS), "Bluetooth Settings")
            "wifi", "wi-fi" -> startIntent(android.content.Intent(android.provider.Settings.ACTION_WIFI_SETTINGS), "Wi-Fi Settings")
            "settings" -> startIntent(android.content.Intent(android.provider.Settings.ACTION_SETTINGS), "System Settings")
            "termux" -> if (ecosystemLauncher.openTermux()) Result.success("Opened Termux") else Result.failure(IllegalStateException("Termux is not installed"))
            "moonlight", "ml" -> {
                val pkg = settings.value.preferredMoonlightPackage.ifBlank { _uiState.value.installedStatus.moonlightPackage }
                if (ecosystemLauncher.launchPackageOrFallback(pkg, EcosystemLauncher.URL_MOONLIGHT_STORE)) Result.success("Opened Moonlight")
                else Result.failure(IllegalStateException("Could not open Moonlight"))
            }
            "tailscale", "ts" -> if (ecosystemLauncher.launchPackageOrFallback(EcosystemLauncher.PKG_TAILSCALE, EcosystemLauncher.URL_TAILSCALE_STORE)) Result.success("Opened Tailscale") else Result.failure(IllegalStateException("Could not open Tailscale"))
            "wireguard", "wg" -> if (ecosystemLauncher.launchPackageOrFallback("com.wireguard.android", "https://play.google.com/store/apps/details?id=com.wireguard.android")) Result.success("Opened WireGuard") else Result.failure(IllegalStateException("Could not open WireGuard"))
            "steam", "steamlink", "steam-link" -> if (ecosystemLauncher.launchPackageOrFallback("com.valvesoftware.steamlink", "https://play.google.com/store/apps/details?id=com.valvesoftware.steamlink")) Result.success("Opened Steam Link") else Result.failure(IllegalStateException("Could not open Steam Link"))
            "syncthing" -> if (ecosystemLauncher.launchPackageOrFallback("com.nutomic.syncthingandroid", "https://play.google.com/store/apps/details?id=com.nutomic.syncthingandroid")) Result.success("Opened Syncthing") else Result.failure(IllegalStateException("Could not open Syncthing"))
            "rustdesk" -> if (ecosystemLauncher.launchPackageOrFallback("com.carriez.flutter_hbb", "https://github.com/rustdesk/rustdesk/releases")) Result.success("Opened RustDesk") else Result.failure(IllegalStateException("Could not open RustDesk"))
            "nomachine", "nx" -> if (ecosystemLauncher.launchPackageOrFallback("com.nomachine.nxplayer", "https://play.google.com/store/apps/details?id=com.nomachine.nxplayer")) Result.success("Opened NoMachine") else Result.failure(IllegalStateException("Could not open NoMachine"))
            "vnc" -> {
                launchVncApp()
                Result.success("Opened VNC client")
            }
            "rdp", "freerdp" -> {
                launchRdpClient("")
                Result.success("Opened RDP client")
            }
            "crd", "chrome-rd" -> {
                launchChromeRemoteAppOrBrowser()
                Result.success("Opened Chrome Remote Desktop")
            }
            else -> {
                if (clean.contains("://")) {
                    shortcutsAndMedia.openExternalUrl(clean, clean)
                    Result.success("Opened URI $clean")
                } else {
                    val launchIntent = pm.getLaunchIntentForPackage(clean)
                    if (launchIntent != null) {
                        startIntent(launchIntent, clean)
                    } else {
                        Result.failure(IllegalStateException("App or alias '$clean' not found"))
                    }
                }
            }
        }
    }

    fun dispatchGameStreamInput(summary: String) {
        val cfg = settings.value.moonlightVPlusConfig
        val includeGyro = cfg.gyroAimEnabled || settings.value.gamepadDsuServerEnabled
        moonlightSessionClient.dispatchGameStreamInput(
            summary = summary,
            spoofType = cfg.controllerSpoof,
            includeGyro = includeGyro
        )
    }

    fun dispatchRemoteDesktopInput(mode: RemoteMode, summary: String) {
        when (mode) {
            RemoteMode.MOONLIGHT -> dispatchGameStreamInput(summary)
            RemoteMode.RDP -> {
                freeRdpSessionClient.sendInputEvent(summary) { logEvent("RD_CONTROL", it) }
            }
            RemoteMode.VNC -> {
                val handled = when {
                    summary.startsWith("Text: ") -> vncSessionClient.sendText(summary.removePrefix("Text: "))
                    summary == "Mouse left click" -> vncSessionClient.setMouseButton(0x01, true) && vncSessionClient.setMouseButton(0x01, false)
                    summary == "Mouse right click" -> vncSessionClient.setMouseButton(0x02, true) && vncSessionClient.setMouseButton(0x02, false)
                    summary == "Mouse middle click" -> vncSessionClient.setMouseButton(0x04, true) && vncSessionClient.setMouseButton(0x04, false)
                    summary == "Mouse left down" -> vncSessionClient.setMouseButton(0x01, true)
                    summary == "Mouse left up" -> vncSessionClient.setMouseButton(0x01, false)
                    summary == "Mouse right down" -> vncSessionClient.setMouseButton(0x02, true)
                    summary == "Mouse right up" -> vncSessionClient.setMouseButton(0x02, false)
                    summary == "Mouse middle down" -> vncSessionClient.setMouseButton(0x04, true)
                    summary == "Mouse middle up" -> vncSessionClient.setMouseButton(0x04, false)
                    summary.startsWith("Mouse (") -> {
                        val m = Regex("""Mouse \((-?\d+),(-?\d+)\)(?:\s+wheel=(-?\d+))?""").find(summary)
                        if (m != null) {
                            val dx = m.groupValues[1].toIntOrNull() ?: 0
                            val dy = m.groupValues[2].toIntOrNull() ?: 0
                            val wheel = m.groupValues[3].toIntOrNull() ?: 0
                            vncSessionClient.sendRelativePointerDelta(dx, dy, wheel)
                        } else false
                    }
                    summary.startsWith("Mouse wheel ") -> {
                        val w = summary.removePrefix("Mouse wheel ").trim().toIntOrNull() ?: 0
                        vncSessionClient.sendRelativePointerDelta(0, 0, w)
                    }
                    summary.startsWith("Mouse zoom wheel=") -> {
                        val w = summary.removePrefix("Mouse zoom wheel=").trim().toIntOrNull() ?: 0
                        vncSessionClient.sendRelativePointerDelta(0, 0, w)
                    }
                    summary.startsWith("Key usage=") -> {
                        val m = Regex("""Key usage=(\d+)\s+mod=(\d+)""").find(summary)
                        if (m != null) {
                            val usage = m.groupValues[1].toIntOrNull() ?: 0
                            val mods = m.groupValues[2].toIntOrNull() ?: 0
                            vncSessionClient.sendHidKey(usage, mods)
                        } else false
                    }
                    summary.startsWith("Key adb=") -> {
                        val code = summary.removePrefix("Key adb=").trim().toIntOrNull()
                        if (code != null) vncSessionClient.sendAdbKey(code) else false
                    }
                    summary.startsWith("Media ") -> {
                        vncSessionClient.sendMediaAction(summary.removePrefix("Media ").trim())
                    }
                    summary.startsWith("Special ") -> {
                        val action = summary.removePrefix("Special ").trim()
                        if (vncSessionClient.isInputReady()) {
                            vncSessionClient.sendSpecialAction(action) { logEvent("RD_CONTROL", it) }
                            true
                        } else false
                    }
                    else -> false
                }
                if (!handled && !vncSessionClient.isInputReady()) {
                    logEvent("RD_CONTROL", "VNC RFB input inactive (connect with None or VNC Auth password) → $summary")
                }
            }
            RemoteMode.DESKFLOW -> {
                if (!extraRemoteClient.state.value.isKvmConnected) {
                    logEvent("RD_CONTROL", "Deskflow KVM not connected — skipped $summary")
                    return
                }
                val handled = when {
                    summary.startsWith("Text: ") -> {
                        val txt = summary.removePrefix("Text: ")
                        var sentAny = extraRemoteClient.sendDeskflowClipboard(txt)
                        for (ch in txt) {
                            val keyId = when (ch) {
                                '\n' -> 0xEF0D
                                '\t' -> 0xEF09
                                '\b' -> 0xEF08
                                else -> if (ch.code in 0x20..0x7E) ch.code else continue
                            }
                            extraRemoteClient.sendDeskflowKey(keyId = keyId, pressed = true)
                            extraRemoteClient.sendDeskflowKey(keyId = keyId, pressed = false)
                            sentAny = true
                        }
                        sentAny
                    }
                    summary == "Mouse left click" ->
                        extraRemoteClient.sendDeskflowMouseButton(1, true) && extraRemoteClient.sendDeskflowMouseButton(1, false)
                    summary == "Mouse right click" ->
                        extraRemoteClient.sendDeskflowMouseButton(3, true) && extraRemoteClient.sendDeskflowMouseButton(3, false)
                    summary == "Mouse middle click" ->
                        extraRemoteClient.sendDeskflowMouseButton(2, true) && extraRemoteClient.sendDeskflowMouseButton(2, false)
                    summary == "Mouse left down" -> extraRemoteClient.sendDeskflowMouseButton(1, true)
                    summary == "Mouse left up" -> extraRemoteClient.sendDeskflowMouseButton(1, false)
                    summary == "Mouse right down" -> extraRemoteClient.sendDeskflowMouseButton(3, true)
                    summary == "Mouse right up" -> extraRemoteClient.sendDeskflowMouseButton(3, false)
                    summary == "Mouse middle down" -> extraRemoteClient.sendDeskflowMouseButton(2, true)
                    summary == "Mouse middle up" -> extraRemoteClient.sendDeskflowMouseButton(2, false)
                    summary.startsWith("Mouse (") -> {
                        val m = Regex("""Mouse \((-?\d+),(-?\d+)\)(?:\s+wheel=(-?\d+))?""").find(summary)
                        if (m != null) {
                            val dx = m.groupValues[1].toIntOrNull() ?: 0
                            val dy = m.groupValues[2].toIntOrNull() ?: 0
                            val wheel = m.groupValues[3].toIntOrNull() ?: 0
                            var ok = if (dx != 0 || dy != 0) extraRemoteClient.sendDeskflowMouseRelMove(dx, dy) else true
                            if (wheel != 0) ok = extraRemoteClient.sendDeskflowMouseWheel(0, wheel * 120) && ok
                            ok
                        } else false
                    }
                    summary.startsWith("Mouse wheel ") -> {
                        val w = summary.removePrefix("Mouse wheel ").trim().toIntOrNull() ?: 0
                        extraRemoteClient.sendDeskflowMouseWheel(0, w * 120)
                    }
                    summary.startsWith("Key adb=") -> {
                        val code = summary.removePrefix("Key adb=").trim().toIntOrNull() ?: 0
                        val deskflowKey = androidKeyToDeskflowKeyId(code)
                        if (deskflowKey != null) {
                            extraRemoteClient.sendDeskflowKey(deskflowKey, pressed = true)
                            extraRemoteClient.sendDeskflowKey(deskflowKey, pressed = false)
                        } else false
                    }
                    else -> false
                }
                if (!handled) {
                    logEvent("RD_CONTROL", "Deskflow KVM unhandled command → $summary")
                }
            }
            RemoteMode.CHROME_REMOTE, RemoteMode.STEAM_REMOTE -> {
                logEvent("RD_CONTROL", "${mode.title} has no public third-party input socket — skipped.")
            }
            else -> {
                logEvent("RD_CONTROL", "${mode.title} → $summary")
            }
        }
    }

    private fun handleIncomingDeskflowEvent(event: com.example.core.remotedesktop.DeskflowInputEvent) {
        val w = extraRemoteClient.deskflowScreenWidth.coerceAtLeast(1)
        val h = extraRemoteClient.deskflowScreenHeight.coerceAtLeast(1)
        when (event) {
            is com.example.core.remotedesktop.DeskflowInputEvent.ScreenEnter -> {
                deskflowCursorX = event.x.coerceIn(0, w - 1)
                deskflowCursorY = event.y.coerceIn(0, h - 1)
                logEvent("DESKFLOW", "Cursor entered screen at (${deskflowCursorX}, ${deskflowCursorY})")
            }
            is com.example.core.remotedesktop.DeskflowInputEvent.ScreenLeave -> {
                if (deskflowPrimaryDown) {
                    deskflowPrimaryDown = false
                    viewModelScope.launch(Dispatchers.IO) {
                        shizukuBridge.injectMotionEvent("UP", deskflowCursorX, deskflowCursorY)
                    }
                }
            }
            is com.example.core.remotedesktop.DeskflowInputEvent.MouseMove -> {
                deskflowCursorX = event.x.coerceIn(0, w - 1)
                deskflowCursorY = event.y.coerceIn(0, h - 1)
                if (deskflowPrimaryDown) {
                    viewModelScope.launch(Dispatchers.IO) {
                        shizukuBridge.injectMotionEvent("MOVE", deskflowCursorX, deskflowCursorY)
                    }
                }
            }
            is com.example.core.remotedesktop.DeskflowInputEvent.MouseRelMove -> {
                deskflowCursorX = (deskflowCursorX + event.dx).coerceIn(0, w - 1)
                deskflowCursorY = (deskflowCursorY + event.dy).coerceIn(0, h - 1)
                if (deskflowPrimaryDown) {
                    viewModelScope.launch(Dispatchers.IO) {
                        shizukuBridge.injectMotionEvent("MOVE", deskflowCursorX, deskflowCursorY)
                    }
                }
            }
            is com.example.core.remotedesktop.DeskflowInputEvent.MouseButton -> {
                viewModelScope.launch(Dispatchers.IO) {
                    when (event.buttonId) {
                        1 -> {
                            deskflowPrimaryDown = event.pressed
                            shizukuBridge.injectMotionEvent(
                                if (event.pressed) "DOWN" else "UP",
                                deskflowCursorX,
                                deskflowCursorY
                            )
                        }
                        3 -> if (event.pressed) shizukuBridge.injectKeyEvent(android.view.KeyEvent.KEYCODE_BACK)
                        2 -> if (event.pressed) shizukuBridge.injectKeyEvent(android.view.KeyEvent.KEYCODE_HOME)
                    }
                }
            }
            is com.example.core.remotedesktop.DeskflowInputEvent.MouseWheel -> {
                val dy = if (event.yDelta > 0) 240 else if (event.yDelta < 0) -240 else 0
                if (dy != 0) {
                    viewModelScope.launch(Dispatchers.IO) {
                        val targetY = (deskflowCursorY + dy).coerceIn(0, h - 1)
                        shizukuBridge.injectSwipe(deskflowCursorX, deskflowCursorY, deskflowCursorX, targetY, 90)
                    }
                }
            }
            is com.example.core.remotedesktop.DeskflowInputEvent.KeyEvent -> {
                if (!event.pressed) return
                viewModelScope.launch(Dispatchers.IO) {
                    when (event.keyId) {
                        0xEF08 -> shizukuBridge.injectKeyEvent(android.view.KeyEvent.KEYCODE_DEL)
                        0xEF09 -> shizukuBridge.injectKeyEvent(android.view.KeyEvent.KEYCODE_TAB)
                        0xEF0D -> shizukuBridge.injectKeyEvent(android.view.KeyEvent.KEYCODE_ENTER)
                        0xEF1B -> shizukuBridge.injectKeyEvent(android.view.KeyEvent.KEYCODE_BACK)
                        0xEF51 -> shizukuBridge.injectKeyEvent(android.view.KeyEvent.KEYCODE_DPAD_LEFT)
                        0xEF52 -> shizukuBridge.injectKeyEvent(android.view.KeyEvent.KEYCODE_DPAD_UP)
                        0xEF53 -> shizukuBridge.injectKeyEvent(android.view.KeyEvent.KEYCODE_DPAD_RIGHT)
                        0xEF54 -> shizukuBridge.injectKeyEvent(android.view.KeyEvent.KEYCODE_DPAD_DOWN)
                        0xEFFF -> shizukuBridge.injectKeyEvent(android.view.KeyEvent.KEYCODE_FORWARD_DEL)
                        in 0x20..0x7E -> shizukuBridge.injectText(event.keyId.toChar().toString())
                    }
                }
            }
            is com.example.core.remotedesktop.DeskflowInputEvent.ClipboardText -> {
                val incoming = event.text
                if (incoming.isNotEmpty() && incoming != lastDeskflowClipboardText) {
                    lastDeskflowClipboardText = incoming
                    val applied = runCatching {
                        val cm = app.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("Deskflow", incoming))
                        cm != null
                    }.getOrDefault(false)
                    if (applied) {
                        logEvent("DESKFLOW", "Applied remote clipboard (${incoming.length} chars)")
                        showBanner("Deskflow clipboard synced (${incoming.length} chars)")
                    } else {
                        logEvent("DESKFLOW", "Received clipboard (${incoming.length} chars), ClipboardManager unavailable")
                    }
                }
            }
        }
    }

    fun pushLocalClipboardToDeskflow() {
        val text = runCatching {
            val cm = app.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            cm?.primaryClip?.getItemAt(0)?.coerceToText(app)?.toString().orEmpty()
        }.getOrDefault("")
        if (text.isBlank()) {
            showBanner("Local clipboard is empty")
            return
        }
        lastDeskflowClipboardText = text
        extraRemoteClient.sendDeskflowClipboard(text)
        logEvent("DESKFLOW", "Sent local clipboard (${text.length} chars)")
        showBanner("Sent clipboard to Deskflow (${text.length} chars)")
    }

    private fun androidKeyToDeskflowKeyId(code: Int): Int? = when (code) {
        android.view.KeyEvent.KEYCODE_DEL -> 0xEF08
        android.view.KeyEvent.KEYCODE_TAB -> 0xEF09
        android.view.KeyEvent.KEYCODE_ENTER -> 0xEF0D
        android.view.KeyEvent.KEYCODE_ESCAPE, android.view.KeyEvent.KEYCODE_BACK -> 0xEF1B
        android.view.KeyEvent.KEYCODE_DPAD_LEFT -> 0xEF51
        android.view.KeyEvent.KEYCODE_DPAD_UP -> 0xEF52
        android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> 0xEF53
        android.view.KeyEvent.KEYCODE_DPAD_DOWN -> 0xEF54
        android.view.KeyEvent.KEYCODE_SPACE -> 0x0020
        android.view.KeyEvent.KEYCODE_FORWARD_DEL -> 0xEFFF
        else -> null
    }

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

    override fun onCleared() {
        super.onCleared()
        stopLiveTelemetryPolling()
        homeServer.stopHomeServerPerformancePolling()
        deviceLink.release()
        gamepadHid.release()
        mdnsDiscovery.stopDiscovery()
        scrcpyClient.attachSurface(null)
        moonlightSessionClient.attachSurface(null)
        scrcpyClient.stopSession()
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
        webHubBridge.shutdown()
        DockHubForegroundService.stop(app)
    }
}
