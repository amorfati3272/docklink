package com.example.ui

import android.app.Application
import android.view.Surface
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.DockLinkApplication
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.BluetoothHidState
import com.example.core.integrations.EcosystemLauncher
import com.example.core.model.AdbConnectionState
import com.example.core.model.AudioCodecType
import com.example.core.model.CameraFacing
import com.example.core.model.CursorMode
import com.example.core.model.DeviceTelemetry
import com.example.core.model.DiscoveredAdbService
import com.example.core.model.HardwareCodecInfo
import com.example.core.model.InputSubset
import com.example.core.model.NetworkSnapshot
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.model.TargetAppEntry
import com.example.core.model.TargetDisplaySnapshot
import com.example.core.model.VideoCodecType
import com.example.core.scrcpy.LowLatencyVideoDecoder
import com.example.core.webhub.DockHubForegroundService
import com.example.core.webhub.WebHubServer
import com.example.data.DockSettings
import com.example.data.local.AppShortcutEntity
import com.example.data.local.SessionLogEntity
import com.example.data.local.TargetDeviceEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class DockUiState(
    val streamConfig: StreamConfig = StreamConfig(),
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

    private val _uiState = MutableStateFlow(DockUiState())
    val uiState: StateFlow<DockUiState> = _uiState.asStateFlow()

    @Volatile
    private var displayModifiedInCurrentSession: Boolean = false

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

    private val webHubServer = WebHubServer(
        statusProvider = {
            WebHubServer.HubStatusSnapshot(
                network = _uiState.value.networkSnapshot,
                adbState = adbClient.connectionState.value,
                connectedEndpoint = adbClient.connectedEndpoint.value,
                deviceTelemetry = _uiState.value.deviceTelemetry,
                streamTelemetry = scrcpyClient.telemetry.value,
                activeMode = _uiState.value.streamConfig.mode,
                recentLogs = sessionLogs.value.take(12).map { "[${it.category}] ${it.message}" }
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
                    val match = shortcuts.value.firstOrNull { it.slug == shortcutId }
                    if (match != null) launchShortcut(match)
                }
            }

            override fun onWebClientEvent(message: String) {
                logEvent("HUB", message)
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
            _uiState.update {
                it.copy(
                    adbKeyFingerprint = fingerprint,
                    hardwareDecoders = codecs,
                    installedStatus = installed,
                    networkSnapshot = net,
                    preConnectDisplaySnapshot = savedSnap
                )
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                val snap = networkInspector.readSnapshot()
                _uiState.update { it.copy(networkSnapshot = snap) }
                delay(4_000L)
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

    fun selectRemoteMode(mode: RemoteMode) {
        _uiState.update { it.copy(streamConfig = it.streamConfig.copy(mode = mode)) }
        logEvent("SCRCPY", "Selected mode: ${mode.title}")
        if (mode == RemoteMode.GAME_MODE && adbClient.isConnected() && _uiState.value.targetApps.isEmpty()) {
            loadTargetApps()
        }
    }

    fun updateStreamConfig(transform: (StreamConfig) -> StreamConfig) {
        _uiState.update { it.copy(streamConfig = transform(it.streamConfig)) }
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

                // If mDNS already discovered the main Wireless Debugging connect port on the same host, save it!
                val discoveredConnect = discoveredServices.value
                    .firstOrNull { !it.isPairingService && it.host == cleanHost }
                if (discoveredConnect != null) {
                    addOrUpdateDevice(
                        name = discoveredConnect.serviceName.ifBlank { "Paired ($cleanHost)" },
                        host = cleanHost,
                        adbPort = discoveredConnect.port,
                        scrcpyPort = _uiState.value.streamConfig.scrcpyPort
                    )
                }

                _uiState.update {
                    it.copy(
                        isPairing = false,
                        pairingSucceeded = true,
                        pairingStatusMessage = if (discoveredConnect != null) {
                            "Paired! Auto-saved connect port ${discoveredConnect.port}. Ready to connect."
                        } else {
                            "Paired with $cleanHost! Now connect using the main Wireless Debugging port shown on your target device."
                        }
                    )
                }
                showBanner("Wireless Debugging paired!")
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

    fun importDiscoveredService(service: DiscoveredAdbService) {
        addOrUpdateDevice(
            name = service.serviceName.ifBlank { "Wi-Fi ADB (${service.host})" },
            host = service.host,
            adbPort = service.port,
            scrcpyPort = _uiState.value.streamConfig.scrcpyPort
        )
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
        _uiState.update {
            it.copy(
                selectedDevice = device,
                streamConfig = it.streamConfig.copy(scrcpyPort = device.scrcpyPort)
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            logEvent("ADB", "Connecting to ${device.host}:${device.adbPort}...")
            appendShellOutput("$ adb connect ${device.host}:${device.adbPort}")
            val result = adbClient.connect(device.host, device.adbPort)
            result.onSuccess { banner ->
                val endpoint = "${device.host}:${device.adbPort}"
                repository.markDeviceConnected(device.id)
                logEvent("ADB", "Connected to $endpoint")
                appendShellOutput("connected to $endpoint ($banner)")
                val telemetry = adbClient.fetchDeviceTelemetry()
                _uiState.update { it.copy(deviceTelemetry = telemetry) }

                // Capture pre-connection display settings unless a dirty session snapshot for this
                // exact target is still awaiting restore (prevents overwriting original settings).
                val currentSettings = preferences.settingsFlow.first()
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
            showBanner("Pair & connect your Watch or TV via Wireless ADB first")
            return
        }
        if (_uiState.value.isInstallingSelf) return

        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isInstallingSelf = true) }
            val targetAbi = adbClient.getTargetAbi()
            if (targetAbi.isNotBlank()) {
                appendShellOutput("Target CPU ABI: $targetAbi")
            }

            val appInfo = app.applicationInfo
            val baseApk = java.io.File(appInfo.publicSourceDir ?: appInfo.sourceDir)
            val splitApks = (appInfo.splitPublicSourceDirs ?: appInfo.splitSourceDirs)
                .orEmpty()
                .map { java.io.File(it) }
            val allApks = listOf(baseApk) + splitApks

            appendShellOutput("$ adb install-multiple DockLink (${allApks.size} file(s))")
            logEvent("ADB", "Installing DockLink (${allApks.size} APK file(s)) to target ($targetAbi)...")

            var result = adbClient.installApks(allApks) { progress ->
                appendShellOutput(progress)
            }

            // If split APK ABI/density mismatch on a Watch/TV, retry with base.apk alone
            if (result.isFailure && splitApks.isNotEmpty()) {
                val errMsg = result.exceptionOrNull()?.message.orEmpty()
                if (errMsg.contains("ABI", ignoreCase = true) ||
                    errMsg.contains("SPLIT", ignoreCase = true) ||
                    errMsg.contains("INVALID", ignoreCase = true)
                ) {
                    appendShellOutput("Split mismatch on $targetAbi; retrying base APK...")
                    result = adbClient.installApks(listOf(baseApk)) { progress ->
                        appendShellOutput(progress)
                    }
                }
            }

            result.onSuccess { out ->
                appendShellOutput("Installed DockLink: $out")
                logEvent("ADB", "DockLink installed on target successfully")
                showBanner("DockLink installed! Launching on target...")
                kotlinx.coroutines.delay(1_000L)
                launchSelfInternal()
            }.onFailure { err ->
                val raw = err.message ?: "APK install failed"
                val hint = if (raw.contains("ABI", ignoreCase = true) || raw.contains("MISSING_SPLIT", ignoreCase = true)) {
                    "$raw — Tip: Play Store phone splits may not match watch CPU ($targetAbi). Use 'Push .APK (ADB)' with a standalone APK or open Web Hub /watch."
                } else {
                    raw
                }
                appendShellOutput("error: $hint")
                logEvent("ADB", "Self-install failed: $raw")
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
        val modifiesDisplay = cfg.mode == RemoteMode.VIRTUAL_DISPLAY ||
            cfg.mode == RemoteMode.GAME_MODE ||
            (cfg.mode == RemoteMode.MIRROR && cfg.turnScreenOff)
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

    fun toggleTargetScreenPower(on: Boolean) {
        scrcpyClient.setScreenPowerMode(on)
        logEvent("SCRCPY", "Screen power -> ${if (on) "ON" else "OFF"}")
    }

    fun toggleWebHub() {
        if (webHubServer.isRunning.value) {
            webHubServer.stop()
            DockHubForegroundService.stop(app)
            logEvent("HUB", "Web Hub stopped")
        } else {
            viewModelScope.launch(Dispatchers.IO) {
                val pin = preferences.ensureAccessPin()
                val port = settings.value.webHubPort
                val res = webHubServer.start(port, pin)
                res.onSuccess { bound ->
                    DockHubForegroundService.start(app, bound)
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
                    DockHubForegroundService.start(app, bound)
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

    fun launchShortcutBySlug(slug: String) {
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
                ecosystemLauncher.openSafeUrl(shortcut.launchUrl)
            }
        }
        logEvent("SHORTCUT", if (launched) "Launched ${shortcut.title}" else "Unable to open ${shortcut.title}")
        if (!launched) showBanner("Could not open ${shortcut.title}")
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
        mdnsDiscovery.stopDiscovery()
        scrcpyClient.stopSession()
        if (webHubServer.isRunning.value) {
            webHubServer.stop()
            DockHubForegroundService.stop(app)
        }
    }
}
