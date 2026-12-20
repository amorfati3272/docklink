package com.example.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.DockLinkApplication
import com.example.core.adb.ShizukuBridge
import com.example.core.adb.ShizukuStatus
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.ControllerVibrationEngine
import com.example.core.hid.DsuMotionServer
import com.example.core.hid.DsuServerStatus
import com.example.core.hid.HidControllerProfile
import com.example.core.integrations.EcosystemLauncher
import com.example.core.integrations.HomeServerClient
import com.example.core.integrations.WakeOnLanClient
import com.example.core.model.AdbConnectionState
import com.example.core.model.AspectRatioOption
import com.example.core.model.AudioCodecType
import com.example.core.model.CameraFacing
import com.example.core.model.CursorMode
import com.example.core.model.DeviceStreamProfile
import com.example.core.model.DeviceTelemetry
import com.example.core.model.DiscoveredAdbService
import com.example.core.model.GamepadComboMacro
import com.example.core.model.HardwareCodecInfo
import com.example.core.model.InputSubset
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
import com.example.core.scrcpy.LowLatencyVideoDecoder
import com.example.core.system.DockLinkRuntimeStatus
import com.example.core.system.DockLinkWidgetProvider
import com.example.core.wear.WatchSyncPayload
import com.example.core.webhub.DockHubForegroundService
import com.example.core.webhub.WebHubServer
import com.example.data.AppAccentPreset
import com.example.data.AppThemeMode
import com.example.data.DockSettings
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadTouchpadVisibility
import com.example.data.StreamPreset
import com.example.data.TrackpadAccelCurve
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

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
    val adbShellOutput: List<String> = listOf("DockLink ADB (TCP + TLS 1.3 Wireless Debugging) ready."),
    val isPairing: Boolean = false,
    val pairingStatusMessage: String? = null,
    val pairingSucceeded: Boolean = false,
    val targetApps: List<TargetAppEntry> = emptyList(),
    val isLoadingApps: Boolean = false,
    val probeLatenciesMs: Map<Long, Long?> = emptyMap(),
    val probingShortcutIds: Set<Long> = emptySet(),
    val isInstallingSelf: Boolean = false,
    val preConnectDisplaySnapshot: TargetDisplaySnapshot? = null,
    val isResettingDisplay: Boolean = false,
    val statusBanner: String? = null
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
    private val vibrationEngine = ControllerVibrationEngine(app)
    private val dsuMotionServer = DsuMotionServer(app)
    private val homeServerClient = HomeServerClient()
    private val shizukuBridge = ShizukuBridge(app)

    private val _uiState = MutableStateFlow(DockUiState())
    val uiState: StateFlow<DockUiState> = _uiState.asStateFlow()

    private val _homeServerState = MutableStateFlow(HomeServerUiState())
    val homeServerState: StateFlow<HomeServerUiState> = _homeServerState.asStateFlow()

    @Volatile
    private var displayModifiedInCurrentSession: Boolean = false
    @Volatile
    private var userRequestedAdbDisconnect: Boolean = false
    @Volatile
    private var lastConnectedDevice: TargetDeviceEntity? = null
    @Volatile
    private var pendingHidAutoConnectAddress: String? = null
    private var adbReconnectJob: Job? = null
    private var homePerfPollJob: Job? = null
    private var liveTelemetryJob: Job? = null

    val savedDevices: StateFlow<List<TargetDeviceEntity>> = repository.devices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shortcuts: StateFlow<List<AppShortcutEntity>> = repository.shortcuts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sessionLogs: StateFlow<List<SessionLogEntity>> = repository.logs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<DockSettings> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DockSettings())

    val adbConnectionState: StateFlow<AdbConnectionState> = adbClient.connectionState
    val connectedEndpoint: StateFlow<String?> = adbClient.connectedEndpoint
    val adbLastError: StateFlow<String?> = adbClient.lastError
    val streamTelemetry: StateFlow<StreamTelemetry> = scrcpyClient.telemetry
    val isMdnsScanning: StateFlow<Boolean> = mdnsDiscovery.isScanning
    val discoveredServices: StateFlow<List<DiscoveredAdbService>> = mdnsDiscovery.discoveredServices
    val hidState: StateFlow<BluetoothHidState> = bluetoothHidController.state
    val dsuServerStatus: StateFlow<DsuServerStatus> = dsuMotionServer.status
    val shizukuStatus: StateFlow<ShizukuStatus> = shizukuBridge.status

    private val webHubServer = WebHubServer(
        statusProvider = {
            WebHubServer.HubStatusSnapshot(
                network = _uiState.value.networkSnapshot,
                adbState = adbClient.connectionState.value,
                connectedEndpoint = adbClient.connectedEndpoint.value,
                deviceTelemetry = _uiState.value.deviceTelemetry,
                streamTelemetry = scrcpyClient.telemetry.value,
                activeMode = _uiState.value.streamConfig.mode,
                recentLogs = sessionLogs.value.take(12).map { "[${it.category}] ${it.message}" },
                themeModeId = settings.value.themeMode.id,
                accentPresetId = settings.value.accentPreset.id,
                homePcMacConfigured = settings.value.homePcMacAddress.isNotBlank(),
                customShortcuts = shortcuts.value
                    .filter { it.slug !in setOf("moonlight", "sunshine", "tailscale", "web_hub", "wake_pc") }
                    .map {
                        WebHubServer.ShortcutSummary(
                            slug = it.slug,
                            title = it.title,
                            category = it.category
                        )
                    }
            )
        },
        actionHandler = object : WebHubServer.HubActionHandler {
            override fun onRemoteTap(normX: Float, normY: Float) {
                scrcpyClient.sendTouchNormalized(android.view.MotionEvent.ACTION_DOWN, normX, normY)
                scrcpyClient.sendTouchNormalized(android.view.MotionEvent.ACTION_UP, normX, normY)
                logEvent("HUB", "Remote tap (${"%.2f".format(normX)}, ${"%.2f".format(normY)})")
            }

            override fun onRemoteSwipe(x1: Float, y1: Float, x2: Float, y2: Float) {
                scrcpyClient.sendSwipeNormalized(x1, y1, x2, y2)
                logEvent("HUB", "Remote swipe injected")
            }

            override fun onRemoteMouse(dx: Int, dy: Int, wheel: Int, clickButton: Int) {
                if (bluetoothHidController.isConnected()) {
                    if (dx != 0 || dy != 0 || wheel != 0) {
                        bluetoothHidController.sendMouseReport(dx, dy, wheel)
                    }
                    if (clickButton != 0) {
                        bluetoothHidController.sendMouseClick(clickButton)
                    }
                } else {
                    when {
                        clickButton == BluetoothHidController.MOUSE_LEFT -> {
                            scrcpyClient.sendTouchNormalized(android.view.MotionEvent.ACTION_DOWN, 0.5f, 0.5f)
                            scrcpyClient.sendTouchNormalized(android.view.MotionEvent.ACTION_UP, 0.5f, 0.5f)
                        }
                        clickButton == BluetoothHidController.MOUSE_RIGHT -> {
                            scrcpyClient.sendKeyEvent(4) // Android Back
                        }
                        wheel > 0 -> scrcpyClient.sendSwipeNormalized(0.5f, 0.35f, 0.5f, 0.65f)
                        wheel < 0 -> scrcpyClient.sendSwipeNormalized(0.5f, 0.65f, 0.5f, 0.35f)
                        dx != 0 || dy != 0 -> {
                            val endX = (0.5f + dx * 0.004f).coerceIn(0.05f, 0.95f)
                            val endY = (0.5f + dy * 0.004f).coerceIn(0.05f, 0.95f)
                            scrcpyClient.sendSwipeNormalized(0.5f, 0.5f, endX, endY)
                        }
                    }
                }
            }

            override fun onRemoteKey(keyCode: Int) {
                scrcpyClient.sendKeyEvent(keyCode)
                logEvent("HUB", "Remote keyevent $keyCode")
            }

            override fun onRemoteMedia(consumerCode: Int, adbKeyCode: Int) {
                if (bluetoothHidController.isConnected() && consumerCode != 0) {
                    bluetoothHidController.sendConsumerKey(consumerCode)
                    logEvent("HUB", "HID media key sent (0x${consumerCode.toString(16)})")
                } else {
                    scrcpyClient.sendKeyEvent(adbKeyCode)
                    logEvent("HUB", "ADB media keyevent $adbKeyCode")
                }
            }

            override fun onRemoteText(text: String) {
                if (bluetoothHidController.isConnected()) {
                    bluetoothHidController.sendText(text)
                    logEvent("HUB", "HID keyboard text sent (${text.length} chars)")
                } else {
                    scrcpyClient.sendText(text)
                    logEvent("HUB", "ADB keyboard text sent (${text.length} chars)")
                }
            }

            override fun onSelectMode(mode: RemoteMode) {
                selectRemoteMode(mode)
                logEvent("HUB", "Mode switched to ${mode.title} via Web Hub")
            }

            override fun onToggleStream() {
                if (scrcpyClient.telemetry.value.isStreaming) {
                    stopStreamSession()
                } else {
                    startStreamSession()
                }
            }

            override fun onResetDisplay() {
                resetTargetDisplay()
            }

            override suspend fun onRunAdbShell(command: String): String {
                if (!adbClient.isConnected()) return "ADB not connected. Connect a target on the Dock tab first."
                val res = adbClient.shell(command, 8_000L)
                return res.fold(
                    onSuccess = { out ->
                        logEvent("HUB", "Remote shell: $command")
                        out.ifBlank { "(ok)" }
                    },
                    onFailure = { err ->
                        "Error: ${err.message ?: "command failed"}"
                    }
                )
            }

            override fun onLaunchShortcut(shortcutId: String) {
                viewModelScope.launch {
                    launchShortcutBySlug(shortcutId)
                }
            }

            override fun onWebClientEvent(message: String) {
                logEvent("HUB", message)
            }

            override fun getClipboardText(): String {
                val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    ?: return ""
                val clip = cm.primaryClip ?: return ""
                if (clip.itemCount <= 0) return ""
                return clip.getItemAt(0)?.coerceToText(app)?.toString().orEmpty().take(4000)
            }

            override fun onSetClipboardText(text: String) {
                val clean = text.take(4000)
                if (clean.isBlank()) return
                val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    ?: return
                val main = android.os.Handler(android.os.Looper.getMainLooper())
                main.post {
                    runCatching {
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("DockLink Sync", clean))
                    }
                }
                logEvent("HUB", "Clipboard updated from Web Hub (${clean.length} chars)")
                showBanner("Clipboard synced from Web Hub")
            }

            override fun onPingDevice() {
                runCatching {
                    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val vm = app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
                        vm?.defaultVibrator
                    } else {
                        @Suppress("DEPRECATION")
                        app.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator?.vibrate(
                            android.os.VibrationEffect.createWaveform(
                                longArrayOf(0, 180, 100, 180, 100, 260),
                                -1
                            )
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator?.vibrate(400L)
                    }
                }
                logEvent("WATCH", "Find Phone ping received from Watch/Hub")
                showBanner("Ping received from Watch Remote!")
            }
        }
    )

    val isWebHubRunning: StateFlow<Boolean> = webHubServer.isRunning
    val webHubActivePort: StateFlow<Int> = webHubServer.activePort
    val webHubClientCount: StateFlow<Int> = webHubServer.activeClientCount
    val webHubLastError: StateFlow<String?> = webHubServer.lastError

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.seedBuiltInShortcutsIfNeeded()
            val pin = preferences.ensureAccessPin()
            val savedSettings = preferences.settingsFlow.first()
            webHubServer.updateAccessToken(pin)
            // Ensure both RSA keypair and X.509 TLS certificate are ready before pairing
            app.adbKeyManager.getOrCreateCertificate()
            val fingerprint = app.adbKeyManager.getKeyFingerprintShort()
            val codecs = LowLatencyVideoDecoder.queryHardwareDecoders()
            val installed = ecosystemLauncher.queryInstalledStatus(savedSettings.preferredMoonlightPackage)
            val net = networkInspector.readSnapshot()
            val savedSnap = TargetDisplaySnapshot.deserialize(savedSettings.preConnectDisplaySnapshotRaw)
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

            // Optional auto-reconnect to last Wireless ADB target on app launch
            if (savedSettings.autoReconnectAdbOnLaunch && savedSettings.lastConnectedDeviceId > 0L) {
                val devices = repository.devices.first()
                val lastTarget = devices.firstOrNull { it.id == savedSettings.lastConnectedDeviceId }
                if (lastTarget != null && !adbClient.isConnected()) {
                    logEvent("ADB", "Auto-reconnecting to ${lastTarget.name} (${lastTarget.host}:${lastTarget.adbPort})...")
                    connectAdb(lastTarget)
                }
            }

            bluetoothHidController.setControllerProfile(
                savedSettings.gamepadHidProfile,
                savedSettings.gamepadButtonBoxCount
            )
            vibrationEngine.enabled = savedSettings.gamepadHapticsEnabled
            vibrationEngine.intensity = savedSettings.gamepadVibrationIntensity
            bluetoothHidController.onHostRumble = { strong, weak ->
                vibrationEngine.playHostRumble(strong, weak)
            }

            // Optional auto-reconnect to last Bluetooth HID host on app launch (only if permission already granted)
            if (savedSettings.autoReconnectHidOnResume &&
                savedSettings.lastHidHostAddress.isNotBlank() &&
                bluetoothHidController.hasConnectPermission()
            ) {
                pendingHidAutoConnectAddress = savedSettings.lastHidHostAddress
                bluetoothHidController.registerHidProfile()
            }

            if (savedSettings.gamepadDsuServerEnabled) {
                dsuMotionServer.start()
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

        // Persist last connected Bluetooth HID host and fulfill pending auto-reconnect once registered
        viewModelScope.launch(Dispatchers.IO) {
            var lastSavedAddr: String? = null
            bluetoothHidController.state.collect { hid ->
                val connectedAddr = hid.connectedHostAddress
                if (!connectedAddr.isNullOrBlank()) {
                    pendingHidAutoConnectAddress = null
                    if (connectedAddr != lastSavedAddr) {
                        lastSavedAddr = connectedAddr
                        preferences.setLastHidHostAddress(connectedAddr)
                    }
                } else if (hid.isRegistered) {
                    val pending = pendingHidAutoConnectAddress
                    if (!pending.isNullOrBlank()) {
                        pendingHidAutoConnectAddress = null
                        logEvent("HID", "Auto-reconnecting BT HID host $pending...")
                        bluetoothHidController.connectHost(pending)
                    }
                }
            }
        }

        // Monitor live Bluetooth adapter ON/OFF and pairing bond transitions
        bluetoothHidController.startMonitoring {
            viewModelScope.launch(Dispatchers.IO) {
                val cur = settings.value
                if (cur.autoReconnectHidOnResume &&
                    cur.lastHidHostAddress.isNotBlank() &&
                    bluetoothHidController.hasConnectPermission()
                ) {
                    pendingHidAutoConnectAddress = cur.lastHidHostAddress
                    bluetoothHidController.registerHidProfile()
                }
            }
        }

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

        // Periodic lightweight battery/thermal telemetry refresh
        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(15_000L)
                val snap = networkInspector.readSnapshot()
                _uiState.update { it.copy(networkSnapshot = snap) }
            }
        }

        // Unified background session protection: keep foreground service + partial wake lock alive
        // whenever Web Hub, live video/audio stream, or Bluetooth HID is active.
        viewModelScope.launch(Dispatchers.IO) {
            var lastServiceSummary: String? = null
            combine(
                webHubServer.isRunning,
                webHubServer.activePort,
                scrcpyClient.telemetry,
                bluetoothHidController.state
            ) { hubRunning, hubPort, stream, hid ->
                buildList {
                    if (hubRunning) add("Web Hub :$hubPort")
                    if (stream.isStreaming) add("Live ${stream.activeMode.shortLabel}")
                    val hostName = hid.connectedHostName
                    if (!hostName.isNullOrBlank()) add("BT HID ($hostName)")
                }
            }.collect { activeParts ->
                if (activeParts.isNotEmpty()) {
                    val summary = activeParts.joinToString(" • ")
                    if (summary != lastServiceSummary) {
                        lastServiceSummary = summary
                        DockHubForegroundService.startSession(app, summary)
                    }
                } else if (lastServiceSummary != null) {
                    lastServiceSummary = null
                    DockHubForegroundService.stop(app)
                }
            }
        }
    }

    /**
     * Attempts Wireless ADB connect on the saved port; if refused, queries live LAN mDNS
     * (_adb-tls-connect._tcp / _adb._tcp) to recover Android 11+ rotating Wireless Debugging ports
     * automatically and updates the saved target device record.
     */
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
                    logEvent("ADB", "Auto-reconnected to ${activeTarget.host}:${activeTarget.adbPort}")
                    appendShellOutput("Reconnected to ${activeTarget.host}:${activeTarget.adbPort}")
                    val telemetry = adbClient.fetchDeviceTelemetry()
                    _uiState.update { it.copy(deviceTelemetry = telemetry) }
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
            val snap = networkInspector.readSnapshot()
            val installed = ecosystemLauncher.queryInstalledStatus(settings.value.preferredMoonlightPackage)
            _uiState.update {
                it.copy(networkSnapshot = snap, installedStatus = installed)
            }
        }
    }

    private val sessionModeProfiles = java.util.concurrent.ConcurrentHashMap<String, DeviceStreamProfile>()

    fun selectRemoteMode(mode: RemoteMode) {
        val prev = _uiState.value.streamConfig
        if (prev.mode == mode) return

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
        _uiState.update { it.copy(streamConfig = nextConfig) }
        logEvent("SCRCPY", "Switched to ${mode.title} (${nextConfig.width}x${nextConfig.height} @ ${nextConfig.maxFps}fps)")

        viewModelScope.launch(Dispatchers.IO) {
            preferences.saveModeStreamProfile(prev.mode.id, outgoingProfile, activeKey)
            preferences.setLastRemoteModeId(mode.id)
        }
        if (mode == RemoteMode.GAME_MODE && adbClient.isConnected() && _uiState.value.targetApps.isEmpty()) {
            loadTargetApps()
        }
    }

    private fun startLiveTelemetryPolling() {
        if (liveTelemetryJob?.isActive == true) return
        liveTelemetryJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive && adbClient.isConnected()) {
                val snap = adbClient.fetchDeviceTelemetry()
                if (adbClient.isConnected()) {
                    _uiState.update { it.copy(deviceTelemetry = snap) }
                }
                delay(4_000L)
            }
        }
    }

    private fun stopLiveTelemetryPolling() {
        liveTelemetryJob?.cancel()
        liveTelemetryJob = null
        // Ephemeral only: clear live telemetry immediately when disconnected.
        _uiState.update { it.copy(deviceTelemetry = DeviceTelemetry()) }
    }

    fun refreshShizukuStatus() {
        shizukuBridge.refreshStatus()
    }

    fun requestShizukuPermission() {
        val requested = shizukuBridge.requestPermission()
        val st = shizukuBridge.status.value
        when {
            st.isReady -> showBanner("Shizuku bridge ready (${st.versionLabel})")
            !st.isInstalled -> showBanner("Install Shizuku app first to enable local privileged bridge")
            !st.isBinderAlive -> showBanner("Start Shizuku service first, then retry permission")
            requested -> logEvent("SHIZUKU", "Requested Shizuku runtime permission")
        }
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

    /**
     * Dock 0.2.0 One-Shot Alternate Presets (Shift+<Key> equivalents).
     */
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

    /**
     * Pairs with an Android 11+ Wireless Debugging target using IP + Pairing Port + 6-Digit Code.
     */
    fun pairWirelessDevice(host: String, pairingPort: Int, pairingCode: String) {
        val cleanHost = host.trim()
        val cleanCode = pairingCode.filter(Char::isDigit)
        if (cleanHost.isBlank() || pairingPort !in 1..65535 || cleanCode.length < 6) {
            _uiState.update {
                it.copy(pairingStatusMessage = "Enter valid IP, pairing port, and 6-digit code.")
            }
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

                // If mDNS already discovered the main Wireless Debugging connect port on the same host, save and auto-connect!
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
                showBanner(
                    if (autoSavedDevice != null) "Paired! Auto-connecting..." else "Wireless Debugging paired!"
                )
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
        _uiState.update {
            it.copy(pairingStatusMessage = null, pairingSucceeded = false)
        }
    }

    fun addOrUpdateDevice(
        name: String,
        host: String,
        adbPort: Int,
        scrcpyPort: Int
    ) {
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
            _uiState.update { it.copy(selectedDevice = saved) }
            logEvent("ADB", "Saved device $cleanName ($cleanHost:$adbPort)")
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
            _uiState.update { state ->
                if (state.selectedDevice?.id == id) state.copy(selectedDevice = null) else state
            }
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

                // Apply per-device saved stream profile if present
                val currentSettings = preferences.settingsFlow.first()
                val deviceProfile = currentSettings.deviceStreamProfiles[endpoint]
                if (deviceProfile != null) {
                    _uiState.update { state ->
                        state.copy(streamConfig = deviceProfile.applyTo(state.streamConfig))
                    }
                    logEvent("SCRCPY", "Applied saved stream profile for $endpoint")
                }

                startLiveTelemetryPolling()

                // Capture pre-connection display settings unless a dirty session snapshot for this
                // exact target is still awaiting restore (prevents overwriting original settings).
                val existingSnap = TargetDisplaySnapshot.deserialize(currentSettings.preConnectDisplaySnapshotRaw)
                if (currentSettings.dirtyDisplaySession && existingSnap?.endpoint == endpoint) {
                    _uiState.update { it.copy(preConnectDisplaySnapshot = existingSnap) }
                    appendShellOutput("Kept saved pre-connect display snapshot (${existingSnap.summaryLabel()})")
                } else {
                    adbClient.captureDisplaySnapshot(endpoint).onSuccess { snap ->
                        _uiState.update { it.copy(preConnectDisplaySnapshot = snap) }
                        preferences.setPreConnectDisplaySnapshot(snap.serialize())
                        logEvent("ADB", "Saved pre-connect screen settings (${snap.summaryLabel()})")
                        appendShellOutput("Saved pre-connect display: ${snap.summaryLabel()}")
                    }
                }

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
            val shouldRestore = settings.value.autoRestoreDisplayOnEnd &&
                adbClient.isConnected() &&
                (displayModifiedInCurrentSession || settings.value.dirtyDisplaySession || _uiState.value.preConnectDisplaySnapshot != null)

            if (shouldRestore) {
                appendShellOutput("Restoring target screen settings before disconnect...")
                withTimeoutOrNull(4_500L) {
                    restoreDisplayToPreConnectInternal(
                        reason = "ADB disconnect",
                        refreshTelemetryAfter = false,
                        showUserBanner = true
                    )
                }
            }

            adbClient.disconnect()
            stopLiveTelemetryPolling()
            displayModifiedInCurrentSession = false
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

    fun loadTargetApps() {
        if (!adbClient.isConnected()) {
            showBanner("Connect Wireless ADB first to load target apps")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoadingApps = true) }
            val result = adbClient.listTargetApps()
            result.onSuccess { apps ->
                _uiState.update { it.copy(targetApps = apps, isLoadingApps = false) }
                logEvent("ADB", "Loaded ${apps.size} apps for Game Mode picker")
            }.onFailure { err ->
                _uiState.update { it.copy(isLoadingApps = false) }
                showBanner(err.message ?: "Unable to query apps")
            }
        }
    }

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

    fun runAdbShellCommand(command: String) {
        val trimmed = command.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            appendShellOutput("$ adb shell $trimmed")
            val result = adbClient.shell(trimmed)
            result.onSuccess { out ->
                appendShellOutput(out.ifBlank { "(ok)" })
                logEvent("ADB", "shell: $trimmed")
            }.onFailure { err ->
                appendShellOutput("error: ${err.message ?: "failed"}")
            }
        }
    }

    /**
     * Installs DockLink directly from this phone onto the connected Wireless ADB target
     * (e.g., Wear OS watch or Android TV) and launches it automatically.
     */
    fun installSelfOnConnectedTarget() {
        if (!adbClient.isConnected()) {
            showBanner("Pair & connect a target device via Wireless ADB first")
            return
        }
        if (_uiState.value.isInstallingSelf) return

        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isInstallingSelf = true) }
            val targetAbis = adbClient.getTargetAbis()
            val abiLabel = targetAbis.joinToString(", ").ifBlank { "unknown" }
            appendShellOutput("Target CPU ABIs: $abiLabel")

            val freshAppInfo = runCatching {
                app.packageManager.getApplicationInfo(app.packageName, 0)
            }.getOrDefault(app.applicationInfo)

            val baseApk = listOfNotNull(
                freshAppInfo.publicSourceDir,
                freshAppInfo.sourceDir,
                app.applicationInfo.publicSourceDir,
                app.applicationInfo.sourceDir
            )
                .map { java.io.File(it) }
                .firstOrNull { it.exists() && it.isFile && it.canRead() && it.length() > 0L }

            if (baseApk == null) {
                val msg = "Could not locate readable base.apk for DockLink on this device."
                appendShellOutput("error: $msg")
                showBanner(msg)
                _uiState.update { it.copy(isInstallingSelf = false) }
                return@launch
            }

            val splitApks = (
                freshAppInfo.splitPublicSourceDirs.orEmpty().toList() +
                    freshAppInfo.splitSourceDirs.orEmpty().toList() +
                    app.applicationInfo.splitPublicSourceDirs.orEmpty().toList() +
                    app.applicationInfo.splitSourceDirs.orEmpty().toList()
                )
                .distinct()
                .map { java.io.File(it) }
                .filter { it.exists() && it.isFile && it.canRead() && it.length() > 0L && it.absolutePath != baseApk.absolutePath }

            val allApks = listOf(baseApk) + splitApks
            appendShellOutput("APK files (${allApks.size}): ${allApks.joinToString { "${it.name} (${it.length() / 1024} KB)" }}")
            logEvent("ADB", "Installing DockLink (${allApks.size} APK file(s)) to target ($abiLabel)...")

            val result = adbClient.installApks(allApks) { progress ->
                appendShellOutput(progress)
            }

            result.onSuccess { out ->
                appendShellOutput("Installed DockLink: $out")
                logEvent("ADB", "DockLink installed on target successfully")
                showBanner("DockLink installed! Launching on target...")
                kotlinx.coroutines.delay(1_000L)
                launchSelfInternal()
            }.onFailure { err ->
                val raw = err.message ?: "APK install failed"
                val hint = when {
                    raw.contains("MISSING_SPLIT", ignoreCase = true) ->
                        "This phone's DockLink build is a split App Bundle (${allApks.size} file(s)). Android rejected it because a required split is missing for target ($abiLabel). Use 'Push .APK' with a single standalone/universal APK instead."
                    raw.contains("NO_MATCHING_ABIS", ignoreCase = true) || raw.contains("ABI", ignoreCase = true) ->
                        "CPU mismatch: this phone's split APK does not include native libraries for target ($abiLabel). Use 'Push .APK' with a matching or universal APK."
                    raw.contains("UPDATE_INCOMPATIBLE", ignoreCase = true) ->
                        "A copy of DockLink signed with a different key is already installed on the target. Uninstall it on the target first, then retry."
                    else -> raw
                }
                appendShellOutput("error: $raw")
                if (hint != raw) appendShellOutput("tip: $hint")
                logEvent("ADB", "ADB remote install failed: $raw")
                showBanner(hint)
            }
            _uiState.update { it.copy(isInstallingSelf = false) }
        }
    }

    /**
     * Streams any user-selected standalone `.apk` (such as a lightweight Wear OS APK)
     * from Android's zero-permission system file picker straight onto the connected ADB Watch/TV.
     */
    fun installCustomApkUriOnTarget(uri: android.net.Uri) {
        if (!adbClient.isConnected()) {
            showBanner("Pair & connect your Watch or TV via Wireless ADB first")
            return
        }
        if (_uiState.value.isInstallingSelf) return

        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isInstallingSelf = true) }
            val tempApk = java.io.File(app.cacheDir, "adb_push_${System.currentTimeMillis()}.apk")
            try {
                appendShellOutput("Staging selected APK for Wireless ADB push...")
                app.contentResolver.openInputStream(uri)?.use { input ->
                    tempApk.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("Could not read selected APK file")

                val parsedPkg = runCatching {
                    @Suppress("DEPRECATION")
                    app.packageManager.getPackageArchiveInfo(tempApk.absolutePath, 0)?.packageName
                }.getOrNull()

                val sizeKb = (tempApk.length() / 1024L).coerceAtLeast(1L)
                appendShellOutput("$ adb install selected.apk ($sizeKb KB${parsedPkg?.let { ", $it" }.orEmpty()})")
                logEvent("ADB", "Pushing custom APK ($sizeKb KB) to target...")

                val result = adbClient.installApks(listOf(tempApk)) { progress ->
                    appendShellOutput(progress)
                }

                result.onSuccess { out ->
                    appendShellOutput("Installed APK: $out")
                    logEvent("ADB", "Custom APK installed on target: ${parsedPkg ?: "unknown"}")
                    showBanner("APK installed on target!")
                    if (!parsedPkg.isNullOrBlank()) {
                        kotlinx.coroutines.delay(1_000L)
                        adbClient.verifyAndLaunchPackage(parsedPkg)
                            .onSuccess { appendShellOutput("Launched $parsedPkg on target") }
                            .onFailure { appendShellOutput("Installed $parsedPkg (open from watch launcher)") }
                    }
                }.onFailure { err ->
                    val msg = err.message ?: "APK push failed"
                    appendShellOutput("error: $msg")
                    logEvent("ADB", "Custom APK install failed: $msg")
                    showBanner(msg)
                }
            } catch (e: Exception) {
                val msg = e.message ?: "Failed to stage selected APK"
                appendShellOutput("error: $msg")
                showBanner(msg)
            } finally {
                runCatching { tempApk.delete() }
                _uiState.update { it.copy(isInstallingSelf = false) }
            }
        }
    }

    /**
     * Launches DockLink directly on the connected ADB Watch/TV even if hidden from the watch launcher.
     */
    fun launchSelfOnConnectedTarget() {
        if (!adbClient.isConnected()) {
            showBanner("Connect Wireless ADB to your Watch or TV first")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            launchSelfInternal()
        }
    }

    private suspend fun launchSelfInternal() {
        val pkg = app.packageName
        appendShellOutput("$ adb shell am start -n $pkg/com.example.MainActivity")
        adbClient.verifyAndLaunchPackage(pkg, "com.example.MainActivity")
            .onSuccess { out ->
                appendShellOutput(out.ifBlank { "Launched DockLink on target" })
                showBanner("Launched DockLink on target")
            }
            .onFailure { err ->
                appendShellOutput("error: ${err.message ?: "launch failed"}")
                showBanner(err.message ?: "DockLink not found on target yet")
            }
    }

    /**
     * Restores the connected target's screen settings (size, density, overlay display, rotation)
     * back to the snapshot captured before the connection, or stock defaults if no snapshot exists.
     */
    fun resetTargetDisplay() {
        if (!adbClient.isConnected()) {
            showBanner("Connect Wireless ADB first to reset target display")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            restoreDisplayToPreConnectInternal(
                reason = "Manual reset",
                refreshTelemetryAfter = true,
                showUserBanner = true
            )
        }
    }

    private suspend fun restoreDisplayToPreConnectInternal(
        reason: String,
        refreshTelemetryAfter: Boolean,
        showUserBanner: Boolean
    ) {
        if (!adbClient.isConnected()) return
        val endpoint = adbClient.connectedEndpoint.value
        val activeSnapshot = _uiState.value.preConnectDisplaySnapshot
            ?.takeIf { endpoint == null || it.endpoint == endpoint }

        _uiState.update { it.copy(isResettingDisplay = true) }
        try {
            val res = adbClient.restoreDisplaySnapshot(activeSnapshot)
            res.onSuccess {
                displayModifiedInCurrentSession = false
                preferences.setDirtyDisplaySession(false)
                val summary = activeSnapshot?.summaryLabel()
                val msg = if (summary != null) {
                    "Screen restored to pre-connect ($summary)"
                } else {
                    "Target screen reset to defaults"
                }
                logEvent("ADB", "$reason: $msg")
                appendShellOutput("$reason -> $msg")
                if (showUserBanner) {
                    showBanner(msg)
                }
                if (refreshTelemetryAfter && adbClient.isConnected()) {
                    val telemetry = adbClient.fetchDeviceTelemetry()
                    _uiState.update { it.copy(deviceTelemetry = telemetry) }
                }
            }.onFailure { err ->
                val msg = err.message ?: "Unable to reset target display"
                appendShellOutput("reset error: $msg")
                if (showUserBanner) {
                    showBanner("Reset failed: $msg")
                }
            }
        } finally {
            _uiState.update { it.copy(isResettingDisplay = false) }
        }
    }

    fun attachVideoSurface(surface: Surface?) {
        scrcpyClient.attachSurface(surface)
    }

    fun startStreamSession() {
        val targetHost = _uiState.value.selectedDevice?.host
            ?: adbClient.connectedEndpoint.value?.substringBefore(":")
            ?: ""
        if (targetHost.isBlank()) {
            showBanner("Select or connect a target device first")
            return
        }
        val cfg = _uiState.value.streamConfig.copy(
            lowLatencyDecoder = settings.value.lowLatencyDecoder
        )
        val modifiesDisplay = cfg.turnScreenOff
        if (modifiesDisplay) {
            displayModifiedInCurrentSession = true
            viewModelScope.launch(Dispatchers.IO) { preferences.setDirtyDisplaySession(true) }
        }
        scrcpyClient.startSession(
            host = targetHost,
            config = cfg,
            onLog = { msg -> logEvent("SCRCPY", msg) },
            onSessionEnded = {
                if (settings.value.autoRestoreDisplayOnEnd &&
                    displayModifiedInCurrentSession &&
                    adbClient.isConnected()
                ) {
                    viewModelScope.launch(Dispatchers.IO) {
                        restoreDisplayToPreConnectInternal(
                            reason = "Stream ended",
                            refreshTelemetryAfter = true,
                            showUserBanner = true
                        )
                    }
                }
            }
        )
    }

    fun stopStreamSession() {
        val shouldAutoRestore = settings.value.autoRestoreDisplayOnEnd &&
            (displayModifiedInCurrentSession || settings.value.dirtyDisplaySession) &&
            adbClient.isConnected()
        scrcpyClient.stopSession()
        logEvent("SCRCPY", "Stream stopped")
        if (shouldAutoRestore) {
            viewModelScope.launch(Dispatchers.IO) {
                restoreDisplayToPreConnectInternal(
                    reason = "Stream stopped",
                    refreshTelemetryAfter = true,
                    showUserBanner = true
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
        scrcpyClient.sendTouchNormalized(action, normX, normY)
    }

    fun sendRemoteSwipe(x1: Float, y1: Float, x2: Float, y2: Float) {
        scrcpyClient.sendSwipeNormalized(x1, y1, x2, y2)
    }

    fun sendRemoteKey(keyCode: Int) {
        scrcpyClient.sendKeyEvent(keyCode)
        logEvent("SCRCPY", "Sent keyevent $keyCode")
    }

    fun sendRemoteKeyAction(keyCode: Int, pressed: Boolean) {
        scrcpyClient.sendKeyAction(keyCode, pressed)
    }

    fun sendRemoteText(text: String) {
        scrcpyClient.sendText(text)
        logEvent("SCRCPY", "Sent text input")
    }

    // --- Bluetooth HID (Bluke & WearMouse) Controls ---

    fun enableBluetoothHid() {
        val result = bluetoothHidController.registerHidProfile()
        result.onSuccess {
            logEvent("HID", "Bluetooth HID profile requested")
        }.onFailure { err ->
            showBanner(err.message ?: "Bluetooth HID unavailable")
        }
    }

    fun refreshBluetoothHosts() {
        bluetoothHidController.refreshBondedHosts()
    }

    fun connectBluetoothHost(address: String) {
        bluetoothHidController.connectHost(address)
        logEvent("HID", "Connecting BT HID host $address")
    }

    fun disconnectBluetoothHost() {
        bluetoothHidController.disconnectHost()
        logEvent("HID", "Disconnected BT HID host")
    }

    fun sendHidMouseMove(dx: Int, dy: Int, wheel: Int = 0) {
        bluetoothHidController.sendMouseReport(dx, dy, wheel)
    }

    fun setHidMouseButton(buttonBit: Int, pressed: Boolean) {
        bluetoothHidController.setMouseButton(buttonBit, pressed)
    }

    fun sendHidMouseClick(buttonBit: Int) {
        bluetoothHidController.sendMouseClick(buttonBit)
    }

    fun sendHidKeyTap(usage: Byte, modifiers: Byte = 0) {
        bluetoothHidController.sendKeyTap(usage, modifiers)
    }

    fun sendHidText(text: String) {
        if (text.isBlank()) return
        bluetoothHidController.sendText(text)
        logEvent("HID", "Sent HID text (${text.length} chars)")
    }

    fun sendHidConsumerKey(usage16: Int) {
        bluetoothHidController.sendConsumerKey(usage16)
    }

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
        bluetoothHidController.sendGamepadReport(
            buttonsMask = buttonsMask,
            hat = hat,
            leftX = leftX,
            leftY = leftY,
            rightX = rightX,
            rightY = rightY,
            leftTrigger = leftTrigger,
            rightTrigger = rightTrigger
        )
        dsuMotionServer.updateGamepadState(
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

    fun updateDsuGamepadState(
        buttonsMask: Int,
        hat: Int,
        leftX: Int,
        leftY: Int,
        rightX: Int,
        rightY: Int,
        leftTrigger: Int = 0,
        rightTrigger: Int = 0
    ) {
        dsuMotionServer.updateGamepadState(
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

    fun sendHidRacingWheelReport(
        buttonsMask: Int,
        hat: Int,
        steering: Int,
        accelerator: Int,
        brake: Int,
        clutch: Int,
        priority: Boolean = false
    ) {
        bluetoothHidController.sendRacingWheelReport(
            buttonsMask = buttonsMask,
            hat = hat,
            steering = steering,
            accelerator = accelerator,
            brake = brake,
            clutch = clutch,
            priority = priority
        )
        dsuMotionServer.updateGamepadState(
            buttonsMask = buttonsMask,
            hat = hat,
            leftX = ((steering / 32767f) * 127f).toInt().coerceIn(-127, 127),
            leftY = 0,
            rightX = 0,
            rightY = 0,
            leftTrigger = ((brake / 65535f) * 255f).toInt().coerceIn(0, 255),
            rightTrigger = ((accelerator / 65535f) * 255f).toInt().coerceIn(0, 255)
        )
    }

    fun sendHidFlightStickReport(
        buttonsMask: Int,
        hat: Int,
        roll: Int,
        pitch: Int,
        yaw: Int,
        throttle: Int,
        priority: Boolean = false
    ) {
        bluetoothHidController.sendFlightStickReport(
            buttonsMask = buttonsMask,
            hat = hat,
            roll = roll,
            pitch = pitch,
            yaw = yaw,
            throttle = throttle,
            priority = priority
        )
        dsuMotionServer.updateGamepadState(
            buttonsMask = buttonsMask,
            hat = hat,
            leftX = ((roll / 32767f) * 127f).toInt().coerceIn(-127, 127),
            leftY = ((pitch / 32767f) * 127f).toInt().coerceIn(-127, 127),
            rightX = ((yaw / 32767f) * 127f).toInt().coerceIn(-127, 127),
            rightY = 0,
            leftTrigger = 0,
            rightTrigger = ((throttle / 65535f) * 255f).toInt().coerceIn(0, 255)
        )
    }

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
    ) {
        bluetoothHidController.sendMotionControllerReport(
            buttonsMask = buttonsMask,
            hat = hat,
            accelX = accelX,
            accelY = accelY,
            accelZ = accelZ,
            gyroPitch = gyroPitch,
            gyroYaw = gyroYaw,
            gyroRoll = gyroRoll,
            priority = priority
        )
    }

    fun sendHidButtonBoxReport(pressedButtonIndices: Set<Int>) {
        bluetoothHidController.sendButtonBoxReport(pressedButtonIndices)
    }

    fun updateHidAdvancedExtras(extraButtons8: Int, slider16: Int, dial16: Int) {
        bluetoothHidController.updateAdvancedExtras(extraButtons8, slider16, dial16)
    }

    fun resetHidGamepad() {
        bluetoothHidController.resetGamepad()
        dsuMotionServer.resetGamepadState()
    }

    fun releaseAllHidInputs() {
        bluetoothHidController.releaseAllInputs()
    }

    fun toggleTargetScreenPower(on: Boolean) {
        scrcpyClient.setScreenPowerMode(on)
        logEvent("SCRCPY", "Screen power -> ${if (on) "ON" else "OFF"}")
    }

    fun toggleWebHub() {
        if (webHubServer.isRunning.value) {
            webHubServer.stop()
            logEvent("HUB", "Web Hub stopped")
        } else {
            viewModelScope.launch(Dispatchers.IO) {
                val pin = preferences.ensureAccessPin()
                val port = settings.value.webHubPort
                val res = webHubServer.start(port, pin)
                res.onSuccess { bound ->
                    logEvent("HUB", "Web Hub listening on port $bound")
                }.onFailure { err ->
                    logEvent("HUB", "Failed to start Web Hub: ${err.message}")
                    showBanner(err.message ?: "Could not bind port $port")
                }
            }
        }
    }

    fun updateWebHubPort(port: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setWebHubPort(port)
            if (webHubServer.isRunning.value) {
                val pin = preferences.ensureAccessPin()
                webHubServer.start(port, pin).onSuccess { bound ->
                    logEvent("HUB", "Web Hub rebound to port $bound")
                }
            }
        }
    }

    fun rotateWebHubPin() {
        viewModelScope.launch(Dispatchers.IO) {
            val fresh = preferences.rotateAccessPin()
            webHubServer.updateAccessToken(fresh)
            logEvent("HUB", "Rotated Web Hub Access PIN")
            showBanner("New Access PIN generated")
        }
    }

    fun setLowLatencyDecoder(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setLowLatencyDecoder(enabled)
            updateStreamConfig { it.copy(lowLatencyDecoder = enabled) }
        }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setKeepScreenOn(enabled)
        }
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

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setThemeMode(mode)
        }
    }

    fun setAccentPreset(preset: AppAccentPreset) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setAccentPreset(preset)
        }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setUseDynamicColor(enabled)
        }
    }

    fun setDefaultResolutionTier(tier: ResolutionTier) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setDefaultStreamResolution(tier.id)
            updateStreamConfig { it.withDisplayGeometry(tier = tier) }
        }
    }

    fun setResolutionLabelStyle(style: ResolutionLabelStyle) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setResolutionLabelStyle(style)
        }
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

    fun clearSavedDisplaySnapshot() {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setPreConnectDisplaySnapshot("")
            preferences.setDirtyDisplaySession(false)
            _uiState.update { it.copy(preConnectDisplaySnapshot = null) }
            showBanner("Cleared saved screen snapshot")
        }
    }

    fun setAutoReconnectAdbOnLaunch(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setAutoReconnectAdbOnLaunch(enabled)
        }
    }

    fun setAutoReconnectHidOnResume(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setAutoReconnectHidOnResume(enabled)
        }
    }

    fun setTrackpadSensitivity(value: Float) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setTrackpadSensitivity(value)
        }
    }

    fun setAirMouseSensitivity(value: Float) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setAirMouseSensitivity(value)
        }
    }

    fun setShowTrackpadButtons(show: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setShowTrackpadButtons(show)
        }
    }

    fun setAmoledFullScreen(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setAmoledFullScreen(enabled)
        }
    }

    fun setShowKeyboardModifiers(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setShowKeyboardModifiers(enabled)
        }
    }

    fun setVolumeKeyClickMode(mode: com.example.data.VolumeKeyClickMode) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setVolumeKeyClickMode(mode)
        }
    }

    fun setLastControlInputMode(modeId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setLastControlInputMode(modeId)
        }
    }

    fun setPinchCalibration(thresholdMs2: Float, gyroGate: Float) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setPinchCalibration(thresholdMs2, gyroGate)
        }
    }

    fun setGamepadAppearance(scale: Float, opacity: Float, haptics: Boolean) {
        vibrationEngine.enabled = haptics
        if (!haptics) vibrationEngine.stop()
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setGamepadAppearance(scale, opacity, haptics)
        }
    }

    fun setGamepadVibrationIntensity(intensity: Float) {
        vibrationEngine.intensity = intensity.coerceIn(0.2f, 1.0f)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setGamepadVibrationIntensity(intensity)
        }
    }

    fun testGamepadVibration(intensity: Float = settings.value.gamepadVibrationIntensity) {
        vibrationEngine.intensity = intensity.coerceIn(0.2f, 1.0f)
        vibrationEngine.playTestPattern()
    }

    fun setGamepadStyle(style: com.example.data.GamepadStyle) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setGamepadStyle(style)
        }
    }

    fun setGamepadGyro(enabled: Boolean, sensitivity: Float) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setGamepadGyro(enabled, sensitivity)
        }
    }

    fun setGamepadAnalogTriggers(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setGamepadAnalogTriggers(enabled)
        }
    }

    fun setGamepadFreeSticks(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setGamepadFreeSticks(enabled)
        }
    }

    fun setGamepadAbxyHoldLock(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setGamepadAbxyHoldLock(enabled)
        }
    }

    fun setGamepadStickClickL3R3(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setGamepadStickClickL3R3(enabled)
        }
    }

    fun setGamepadDsuServerEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setGamepadDsuServerEnabled(enabled)
            if (enabled) {
                val res = dsuMotionServer.start()
                res.onSuccess { port ->
                    val ip = dsuMotionServer.status.value.localIp
                    logEvent("HID", "DSU 6-Axis UDP server started on $ip:$port")
                    showBanner("6-Axis DSU server live on $ip:$port")
                }.onFailure { err ->
                    logEvent("HID", "DSU server failed: ${err.message}")
                    showBanner(err.message ?: "Could not start DSU UDP server")
                }
            } else {
                dsuMotionServer.stop()
                logEvent("HID", "DSU 6-Axis UDP server stopped")
            }
        }
    }

    fun setGamepadHidProfile(profile: HidControllerProfile) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setGamepadHidProfile(profile)
            val count = settings.value.gamepadButtonBoxCount
            bluetoothHidController.setControllerProfile(profile, count)
            logEvent("HID", "Controller profile -> ${profile.title}")
            showBanner("HID Profile: ${profile.title}")
        }
    }

    fun setGamepadButtonBoxCount(count: Int) {
        val clean = HidControllerProfile.sanitizeButtonBoxCount(count)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setGamepadButtonBoxCount(clean)
            bluetoothHidController.setControllerProfile(settings.value.gamepadHidProfile, clean)
            logEvent("HID", "Button Box size -> $clean buttons")
        }
    }

    fun setGamepadButtonBoxLabel(buttonIndex: Int, label: String) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setGamepadButtonBoxLabel(buttonIndex, label)
        }
    }

    fun setGamepadShowReadouts(show: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setGamepadShowReadouts(show)
        }
    }

    fun setGamepadLayoutConfig(
        layoutMode: GamepadLayoutMode,
        touchpadVisibility: GamepadTouchpadVisibility,
        showL3R3: Boolean
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setGamepadLayoutConfig(layoutMode, touchpadVisibility, showL3R3)
        }
    }

    fun setNaturalScroll(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setNaturalScroll(enabled)
        }
    }

    fun addGamepadMacro(label: String, mask: Int, adbKeys: List<Int>, turbo: Boolean = false) {
        val cleanLabel = label.trim().take(16)
        if (cleanLabel.isBlank() || mask == 0) return
        viewModelScope.launch(Dispatchers.IO) {
            val next = settings.value.gamepadMacros + GamepadComboMacro(
                id = "macro_${System.currentTimeMillis()}",
                label = cleanLabel,
                buttonMask = mask,
                adbKeyCodes = adbKeys,
                turbo = turbo
            )
            preferences.setGamepadMacros(next)
            showBanner(if (turbo) "Saved turbo macro $cleanLabel" else "Saved macro $cleanLabel")
        }
    }

    fun toggleGamepadMacroTurbo(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val next = settings.value.gamepadMacros.map { existing ->
                if (existing.id == id) existing.copy(turbo = !existing.turbo) else existing
            }
            preferences.setGamepadMacros(next)
        }
    }

    fun renameGamepadMacro(id: String, newLabel: String) {
        val cleanLabel = newLabel.trim().take(16)
        if (cleanLabel.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val next = settings.value.gamepadMacros.map { existing ->
                if (existing.id == id) existing.copy(label = cleanLabel) else existing
            }
            preferences.setGamepadMacros(next)
            showBanner("Renamed macro to $cleanLabel")
        }
    }

    fun deleteGamepadMacro(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val next = settings.value.gamepadMacros.filterNot { it.id == id }
            preferences.setGamepadMacros(next)
        }
    }

    fun resetGamepadCustomization() {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.resetGamepadCustomization()
            bluetoothHidController.setControllerProfile(HidControllerProfile.WINDOWS_DINPUT, 32)
            vibrationEngine.enabled = true
            vibrationEngine.intensity = 0.75f
            dsuMotionServer.stop()
            showBanner("Gamepad layout & macros reset")
        }
    }

    fun addMediaMacro(label: String, actionType: MediaMacroActionType, payload: String) {
        val cleanLabel = label.trim().take(18)
        val cleanPayload = payload.trim().take(180)
        if (cleanLabel.isBlank() || cleanPayload.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val next = settings.value.mediaMacros + MediaRemoteMacro(
                id = "media_${System.currentTimeMillis()}",
                label = cleanLabel,
                actionType = actionType,
                payload = cleanPayload
            )
            preferences.setMediaMacros(next)
            showBanner("Saved media macro $cleanLabel")
        }
    }

    fun updateMediaMacro(macro: MediaRemoteMacro) {
        val cleanLabel = macro.label.trim().take(18)
        val cleanPayload = macro.payload.trim().take(180)
        if (cleanLabel.isBlank() || cleanPayload.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val next = settings.value.mediaMacros.map { existing ->
                if (existing.id == macro.id) {
                    existing.copy(label = cleanLabel, actionType = macro.actionType, payload = cleanPayload)
                } else {
                    existing
                }
            }
            preferences.setMediaMacros(next)
            showBanner("Updated $cleanLabel")
        }
    }

    fun deleteMediaMacro(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val next = settings.value.mediaMacros.filterNot { it.id == id }
            preferences.setMediaMacros(next)
        }
    }

    fun resetMediaMacros() {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.resetMediaMacros()
            showBanner("Media macros restored to defaults")
        }
    }

    fun executeMediaMacro(macro: MediaRemoteMacro, useBluetoothHid: Boolean) {
        when (macro.actionType) {
            MediaMacroActionType.MEDIA_KEY -> {
                val keyId = macro.payload.trim().uppercase()
                when (keyId) {
                    "CAPTIONS" -> {
                        if (useBluetoothHid) bluetoothHidController.sendKeyTap(0x06.toByte(), 0.toByte())
                        else sendRemoteKey(175)
                    }
                    "REWIND" -> {
                        if (useBluetoothHid) bluetoothHidController.sendConsumerKey(0x00B4)
                        else sendRemoteKey(89)
                    }
                    "FAST_FORWARD" -> {
                        if (useBluetoothHid) bluetoothHidController.sendConsumerKey(0x00B3)
                        else sendRemoteKey(90)
                    }
                    "STOP" -> {
                        if (useBluetoothHid) bluetoothHidController.sendConsumerKey(0x00B7)
                        else sendRemoteKey(86)
                    }
                    "TV_INPUT" -> {
                        if (useBluetoothHid) bluetoothHidController.sendConsumerKey(0x00B8)
                        else sendRemoteKey(178)
                    }
                    "MENU" -> {
                        if (useBluetoothHid) bluetoothHidController.sendConsumerKey(0x0040)
                        else sendRemoteKey(82)
                    }
                    "SEARCH" -> {
                        if (useBluetoothHid) bluetoothHidController.sendConsumerKey(0x0221)
                        else sendRemoteKey(84)
                    }
                    "FULLSCREEN" -> {
                        if (useBluetoothHid) bluetoothHidController.sendKeyTap(0x09.toByte(), 0.toByte())
                        else sendRemoteKey(141)
                    }
                    "POWER" -> {
                        if (useBluetoothHid) bluetoothHidController.sendConsumerKey(0x0030)
                        else sendRemoteKey(26)
                    }
                    else -> {
                        val numericKey = keyId.toIntOrNull()
                        if (numericKey != null && !useBluetoothHid) {
                            sendRemoteKey(numericKey)
                        }
                    }
                }
                logEvent("MEDIA", "Triggered ${macro.label} ($keyId)")
            }
            MediaMacroActionType.LAUNCH_APP -> {
                val pkgRegex = Regex("^[a-zA-Z0-9._]+$")
                val candidates = macro.payload.split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() && pkgRegex.matches(it) }
                if (candidates.isEmpty()) {
                    showBanner("Invalid package ID for ${macro.label}")
                    return
                }
                if (!adbClient.isConnected()) {
                    showBanner("Connect Wireless ADB to launch ${macro.label} on TV/target")
                    return
                }
                viewModelScope.launch(Dispatchers.IO) {
                    val launchChain = candidates.joinToString(" || ") { pkg ->
                        "monkey -p $pkg -c android.intent.category.LEANBACK_LAUNCHER 1 || monkey -p $pkg -c android.intent.category.LAUNCHER 1"
                    }
                    adbClient.shell(launchChain)
                        .onSuccess {
                            logEvent("MEDIA", "Launched ${macro.label} (${candidates.first()})")
                            showBanner("Opening ${macro.label}")
                        }
                        .onFailure {
                            showBanner("Could not launch ${macro.label}")
                        }
                }
            }
            MediaMacroActionType.OPEN_URL -> {
                val url = macro.payload.trim()
                val hasUnsafeChars = url.any { it in listOf('\'', '"', ';', '|', '&', '`', '$', '\n', '\r', ' ') }
                val validScheme = url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
                if (!validScheme || hasUnsafeChars) {
                    showBanner("Enter a valid http(s) URL for ${macro.label}")
                    return
                }
                if (adbClient.isConnected()) {
                    viewModelScope.launch(Dispatchers.IO) {
                        adbClient.shell("am start -a android.intent.action.VIEW -d '$url'")
                            .onSuccess {
                                logEvent("MEDIA", "Opened URL macro ${macro.label}")
                                showBanner("Opening ${macro.label}")
                            }
                            .onFailure {
                                showBanner("Could not open ${macro.label}")
                            }
                    }
                } else {
                    showBanner("Connect Wireless ADB to open ${macro.label} on target")
                }
            }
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

    fun selectMoonlightFork(packageName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setPreferredMoonlightPackage(packageName)
            val installed = ecosystemLauncher.queryInstalledStatus(packageName)
            _uiState.update { it.copy(installedStatus = installed) }
            logEvent("SHORTCUT", "Preferred Moonlight client -> ${packageName.ifBlank { "Auto" }}")
            showBanner("Moonlight fork updated")
        }
    }

    fun saveWatchHubEndpoint(host: String, port: Int, pin: String) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setWatchHubEndpoint(host, port, pin)
            logEvent("WEAR", "Saved Watch Hub target -> ${host.trim()}:$port")
        }
    }

    fun openWebHubInBrowser() {
        val currentSettings = settings.value
        val remoteHost = currentSettings.watchHubHost.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .substringBefore("/")
        if (remoteHost.isNotBlank()) {
            val url = "http://$remoteHost:${currentSettings.watchHubPort.coerceIn(1024, 65535)}"
            openExternalUrl(url, "Web Hub")
            logEvent("SHORTCUT", "Opened remote Web Hub in browser: $url")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val boundPort = if (webHubServer.isRunning.value) {
                webHubServer.activePort.value
            } else {
                val pin = preferences.ensureAccessPin()
                val port = currentSettings.webHubPort
                webHubServer.start(port, pin).getOrElse { port }
            }
            val host = _uiState.value.networkSnapshot.lanIp?.takeIf { it.isNotBlank() }
                ?: _uiState.value.networkSnapshot.tailscaleIp?.takeIf { it.isNotBlank() }
                ?: "127.0.0.1"
            val url = "http://$host:$boundPort"
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                openExternalUrl(url, "Web Hub")
            }
            logEvent("SHORTCUT", "Opened Web Hub in browser: $url")
        }
    }

    fun launchShortcutBySlug(slug: String) {
        when (slug) {
            "web_hub" -> {
                openWebHubInBrowser()
                return
            }
            "wake_pc" -> {
                wakeHomePc()
                return
            }
        }
        val match = shortcuts.value.firstOrNull { it.slug == slug } ?: return
        launchShortcut(match)
    }

    fun updateSunshineEndpoint(host: String, port: Int) {
        val cleanHost = host.trim()
        if (cleanHost.isBlank()) return
        val safePort = port.coerceIn(1, 65535)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setSunshineEndpoint(cleanHost, safePort)
            val existing = shortcuts.value.firstOrNull { it.slug == "sunshine" }
            if (existing != null) {
                repository.updateShortcut(
                    existing.copy(
                        launchUrl = "https://$cleanHost:$safePort",
                        probeHost = cleanHost,
                        probePort = safePort,
                        subtitle = "Host $cleanHost:$safePort"
                    )
                )
            }
            logEvent("SHORTCUT", "Updated Sunshine host -> $cleanHost:$safePort")
            showBanner("Sunshine endpoint saved")
        }
    }

    fun addCustomShortcut(title: String, subtitle: String, urlOrPackage: String) {
        val cleanTitle = title.trim()
        val target = urlOrPackage.trim()
        if (cleanTitle.isBlank() || target.isBlank()) return
        val isUrl = target.startsWith("http://") || target.startsWith("https://")
        viewModelScope.launch(Dispatchers.IO) {
            repository.addShortcut(
                AppShortcutEntity(
                    slug = "custom_${System.currentTimeMillis()}",
                    title = cleanTitle,
                    subtitle = subtitle.trim().ifBlank { target },
                    category = "CUSTOM",
                    packageName = if (!isUrl) target else "",
                    launchUrl = if (isUrl) target else "",
                    isBuiltIn = false
                )
            )
            logEvent("SHORTCUT", "Added custom shortcut: $cleanTitle")
        }
    }

    fun updateCustomShortcut(shortcut: AppShortcutEntity, title: String, subtitle: String, urlOrPackage: String) {
        val cleanTitle = title.trim()
        val target = urlOrPackage.trim()
        if (cleanTitle.isBlank() || target.isBlank()) return
        val isUrl = target.startsWith("http://") || target.startsWith("https://")
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateShortcut(
                shortcut.copy(
                    title = cleanTitle,
                    subtitle = subtitle.trim().ifBlank { target },
                    packageName = if (!isUrl) target else "",
                    launchUrl = if (isUrl) target else ""
                )
            )
            logEvent("SHORTCUT", "Updated custom shortcut: $cleanTitle")
            showBanner("Saved $cleanTitle")
        }
    }

    fun deleteCustomShortcut(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteCustomShortcut(id)
        }
    }

    fun launchShortcut(shortcut: AppShortcutEntity) {
        val launched = when {
            shortcut.category == "MOONLIGHT" -> {
                val pkg = settings.value.preferredMoonlightPackage
                    .ifBlank { _uiState.value.installedStatus.moonlightPackage }
                ecosystemLauncher.launchPackageOrFallback(pkg, EcosystemLauncher.URL_MOONLIGHT_STORE)
            }
            shortcut.category == "TAILSCALE" -> {
                ecosystemLauncher.launchPackageOrFallback(
                    EcosystemLauncher.PKG_TAILSCALE,
                    EcosystemLauncher.URL_TAILSCALE_STORE
                )
            }
            shortcut.packageName.isNotBlank() -> {
                ecosystemLauncher.launchPackageOrFallback(
                    shortcut.packageName,
                    shortcut.launchUrl.ifBlank { "https://play.google.com/store/apps/details?id=${shortcut.packageName}" }
                )
            }
            else -> {
                val dynamicHost = resolveHomeServerHost()
                val resolvedUrl = if (dynamicHost.isNotBlank()) {
                    shortcut.launchUrl.replace("{host}", dynamicHost)
                } else {
                    shortcut.launchUrl
                }
                ecosystemLauncher.openSafeUrl(resolvedUrl)
            }
        }
        logEvent("SHORTCUT", if (launched) "Launched ${shortcut.title}" else "Unable to open ${shortcut.title}")
        if (!launched) showBanner("Could not open ${shortcut.title}")
    }

    fun openExternalUrl(url: String, label: String = "link") {
        val opened = ecosystemLauncher.openSafeUrl(url)
        if (!opened) showBanner("Unable to open $label")
    }

    fun resolveHomeServerHost(): String {
        val fromSetting = homeServerClient.extractHost(settings.value.homeServerUrl)
        if (fromSetting.isNotBlank()) return fromSetting
        val fromSnap = _homeServerState.value.homeSnapshot?.tailscaleIp.orEmpty().trim()
        if (fromSnap.isNotBlank()) return fromSnap
        return settings.value.sunshineHost.trim()
    }

    fun updateHomeServerUrl(rawUrl: String) {
        val trimmed = rawUrl.trim()
        val normalized = if (trimmed.isBlank()) "" else homeServerClient.normalizeBaseUrl(trimmed)
        if (trimmed.isNotBlank() && normalized.isBlank()) {
            showBanner("Enter a valid http(s) URL or Tailscale IP")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setHomeServerUrl(normalized)
            _homeServerState.update {
                it.copy(homeError = null, telemetryError = null, networkError = null)
            }
            if (normalized.isNotBlank()) {
                logEvent("HUB", "Home Server set to $normalized")
                refreshHomeServerHome(normalized)
            } else {
                stopHomeServerPerformancePolling()
                _homeServerState.value = HomeServerUiState()
                logEvent("HUB", "Home Server URL cleared")
            }
        }
    }

    fun updateHomeServerConfig(rawUrl: String, mac: String, broadcast: String, wolPort: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setHomePcWolConfig(mac, broadcast, wolPort)
            val cleanMac = WakeOnLanClient.formatMac(mac)
            if (!cleanMac.isNullOrBlank()) {
                logEvent("HUB", "Saved Wake-on-LAN MAC $cleanMac")
            }
        }
        updateHomeServerUrl(rawUrl)
    }

    fun wakeHomePc() {
        val mac = settings.value.homePcMacAddress
        val broadcast = settings.value.homePcBroadcastIp
        val port = settings.value.homePcWolPort
        if (mac.isBlank()) {
            showBanner("Add Home PC MAC address in Home Server setup first")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            WakeOnLanClient.sendMagicPacket(mac, broadcast, port)
                .onSuccess { msg ->
                    logEvent("HUB", msg)
                    showBanner(msg)
                }
                .onFailure { err ->
                    val msg = err.message ?: "Wake-on-LAN failed"
                    logEvent("HUB", msg)
                    showBanner(msg)
                }
        }
    }

    fun refreshHomeServerHome(overrideUrl: String? = null) {
        val baseUrl = (overrideUrl ?: settings.value.homeServerUrl).trim()
        if (baseUrl.isBlank()) {
            _homeServerState.update {
                it.copy(isRefreshingHome = false, homeError = "Configure your Tailscale Home Server URL to connect.")
            }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _homeServerState.update { it.copy(isRefreshingHome = true, homeError = null) }
            val result = homeServerClient.fetchHomeSnapshot(baseUrl)
            result.fold(
                onSuccess = { snap ->
                    _homeServerState.update {
                        it.copy(
                            isRefreshingHome = false,
                            homeSnapshot = snap,
                            homeError = null,
                            lastHomeUpdatedMs = System.currentTimeMillis(),
                            pingStatusText = snap.ping?.let { p -> "${p.ip} · ${p.result}" } ?: it.pingStatusText
                        )
                    }
                },
                onFailure = { err ->
                    _homeServerState.update {
                        it.copy(
                            isRefreshingHome = false,
                            homeError = err.message ?: "Home Server unreachable"
                        )
                    }
                }
            )
        }
    }

    fun setHomeServerPerformanceExpanded(expanded: Boolean) {
        if (!expanded) {
            stopHomeServerPerformancePolling()
            return
        }
        val baseUrl = settings.value.homeServerUrl.trim()
        if (baseUrl.isBlank()) {
            _homeServerState.update {
                it.copy(telemetryError = "Configure your Home Server URL first.")
            }
            return
        }
        if (homePerfPollJob?.isActive == true) return
        _homeServerState.update {
            it.copy(isPollingPerformance = true, performancePaused = false, telemetryError = null)
        }
        homePerfPollJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                if (!_homeServerState.value.performancePaused) {
                    val url = settings.value.homeServerUrl.trim()
                    if (url.isBlank()) break
                    val res = homeServerClient.fetchTelemetry(url)
                    res.fold(
                        onSuccess = { tele ->
                            _homeServerState.update {
                                it.copy(telemetry = tele, telemetryError = null)
                            }
                        },
                        onFailure = { err ->
                            _homeServerState.update {
                                it.copy(telemetryError = err.message ?: "Telemetry unavailable")
                            }
                        }
                    )
                }
                delay(5_000L)
            }
        }
    }

    fun toggleHomeServerPerformancePause() {
        _homeServerState.update { it.copy(performancePaused = !it.performancePaused) }
    }

    fun stopHomeServerPerformancePolling() {
        homePerfPollJob?.cancel()
        homePerfPollJob = null
        _homeServerState.update { it.copy(isPollingPerformance = false, performancePaused = false) }
    }

    fun refreshHomeServerNetwork() {
        val baseUrl = settings.value.homeServerUrl.trim()
        if (baseUrl.isBlank()) {
            _homeServerState.update {
                it.copy(isLoadingNetwork = false, networkError = "Configure your Home Server URL first.")
            }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _homeServerState.update { it.copy(isLoadingNetwork = true, networkError = null) }
            val result = homeServerClient.fetchNetwork(baseUrl)
            result.fold(
                onSuccess = { net ->
                    _homeServerState.update {
                        it.copy(isLoadingNetwork = false, networkSnapshot = net, networkError = null)
                    }
                },
                onFailure = { err ->
                    _homeServerState.update {
                        it.copy(isLoadingNetwork = false, networkError = err.message ?: "Network snapshot unavailable")
                    }
                }
            )
        }
    }

    fun pingHomeServerPeer(peer: HomeServerClient.PeerStatus) {
        val baseUrl = settings.value.homeServerUrl.trim()
        if (baseUrl.isBlank() || peer.ip.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            _homeServerState.update {
                it.copy(pingingPeerIp = peer.ip, pingStatusText = "Testing ${peer.name}…")
            }
            val result = homeServerClient.requestPeerPing(baseUrl, peer.ip)
            result.fold(
                onSuccess = {
                    _homeServerState.update {
                        it.copy(pingStatusText = "Ping requested for ${peer.name}; refreshing…")
                    }
                    delay(2_200L)
                    refreshHomeServerHome(baseUrl)
                },
                onFailure = { err ->
                    _homeServerState.update {
                        it.copy(pingStatusText = "Ping failed: ${err.message ?: "error"}")
                    }
                }
            )
            _homeServerState.update { it.copy(pingingPeerIp = null) }
        }
    }

    fun toggleHomeServerFavorite(key: String) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.toggleHomeServerFavorite(key)
        }
    }

    fun setHomeServerHideInactive(hide: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setHomeServerHideInactive(hide)
        }
    }

    fun probeShortcutHost(shortcut: AppShortcutEntity) {
        val host = shortcut.probeHost.ifBlank { return }
        val port = shortcut.probePort.takeIf { it > 0 } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(probingShortcutIds = it.probingShortcutIds + shortcut.id) }
            val rtt = networkInspector.probeTcpPort(host, port)
            _uiState.update {
                it.copy(
                    probingShortcutIds = it.probingShortcutIds - shortcut.id,
                    probeLatenciesMs = it.probeLatenciesMs + (shortcut.id to rtt)
                )
            }
            logEvent(
                "SHORTCUT",
                if (rtt != null) "${shortcut.title} ($host:$port) reachable in ${rtt}ms"
                else "${shortcut.title} ($host:$port) unreachable"
            )
        }
    }

    fun sendHidZoomWheel(wheelSteps: Int) {
        bluetoothHidController.sendZoomWheel(wheelSteps)
    }

    fun setTrackpadAccelCurve(curve: TrackpadAccelCurve) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setTrackpadAccelCurve(curve)
        }
    }

    fun setWearShowClockHeader(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setWearShowClockHeader(enabled)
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

    fun applyWatchSync(payload: WatchSyncPayload) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.setThemeMode(AppThemeMode.fromId(payload.themeModeId))
            preferences.setAccentPreset(AppAccentPreset.fromId(payload.accentPresetId))
            preferences.setSyncedWatchShortcuts(payload.shortcuts)
            logEvent("WATCH", "Synced theme & ${payload.shortcuts.size} custom shortcuts from Hub")
        }
    }

    fun syncWidgetRuntimeStatus() {
        DockLinkRuntimeStatus.isWebHubRunning = webHubServer.isRunning.value
        DockLinkRuntimeStatus.webHubPort = webHubServer.activePort.value
        DockLinkRuntimeStatus.isStreaming = scrcpyClient.telemetry.value.isStreaming
        DockLinkRuntimeStatus.isHidConnected = bluetoothHidController.isConnected()
        DockLinkRuntimeStatus.activeModeLabel = _uiState.value.streamConfig.mode.title
        DockLinkWidgetProvider.refreshAll(app)
    }

    fun clearLogs() {
        viewModelScope.launch(Dispatchers.IO) { repository.clearLogs() }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    private fun showBanner(message: String) {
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
        stopHomeServerPerformancePolling()
        bluetoothHidController.onHostRumble = null
        bluetoothHidController.stopMonitoring()
        vibrationEngine.stop()
        dsuMotionServer.stop()
        mdnsDiscovery.stopDiscovery()
        scrcpyClient.stopSession()
        shizukuBridge.release()
        if (webHubServer.isRunning.value) {
            webHubServer.stop()
        }
        DockHubForegroundService.stop(app)
    }
}
