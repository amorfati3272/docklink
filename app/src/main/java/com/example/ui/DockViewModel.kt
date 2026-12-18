package com.example.ui

import android.app.Application
import android.view.Surface
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.DockLinkApplication
import com.example.core.integrations.EcosystemLauncher
import com.example.core.model.AdbConnectionState
import com.example.core.model.AudioCodecType
import com.example.core.model.CameraFacing
import com.example.core.model.DeviceTelemetry
import com.example.core.model.DiscoveredAdbService
import com.example.core.model.HardwareCodecInfo
import com.example.core.model.NetworkSnapshot
import com.example.core.model.RemoteMode
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class DockUiState(
    val streamConfig: StreamConfig = StreamConfig(),
    val selectedDevice: TargetDeviceEntity? = null,
    val deviceTelemetry: DeviceTelemetry = DeviceTelemetry(),
    val networkSnapshot: NetworkSnapshot = NetworkSnapshot(),
    val hardwareDecoders: List<HardwareCodecInfo> = emptyList(),
    val installedStatus: EcosystemLauncher.InstalledStatus = EcosystemLauncher.InstalledStatus(
        moonlightInstalled = false,
        moonlightPackage = EcosystemLauncher.PKG_MOONLIGHT,
        tailscaleInstalled = false,
        termuxInstalled = false
    ),
    val adbKeyFingerprint: String = "",
    val adbShellOutput: List<String> = listOf("DockLink pure-Kotlin ADB ready. Connect a Wi-Fi ADB target to run shell commands."),
    val probeLatenciesMs: Map<Long, Long?> = emptyMap(),
    val probingShortcutIds: Set<Long> = emptySet(),
    val statusBanner: String? = null
)

class DockViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as DockLinkApplication
    private val repository = app.repository
    private val preferences = app.preferences
    private val adbClient = app.adbClient
    private val mdnsDiscovery = app.mdnsDiscovery
    private val scrcpyClient = app.scrcpyClient
    private val networkInspector = app.networkInspector
    private val ecosystemLauncher = app.ecosystemLauncher

    private val _uiState = MutableStateFlow(DockUiState())
    val uiState: StateFlow<DockUiState> = _uiState.asStateFlow()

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

            override fun onRemoteKey(keyCode: Int) {
                scrcpyClient.sendKeyEvent(keyCode)
                logEvent("HUB", "Remote keyevent $keyCode")
            }

            override fun onRemoteText(text: String) {
                scrcpyClient.sendText(text)
                logEvent("HUB", "Remote keyboard text sent (${text.length} chars)")
            }

            override fun onSelectMode(mode: RemoteMode) {
                selectRemoteMode(mode)
                logEvent("HUB", "Mode switched to ${mode.title} via Web Hub")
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
            webHubServer.updateAccessToken(pin)
            val fingerprint = app.adbKeyManager.getKeyFingerprintShort()
            val codecs = LowLatencyVideoDecoder.queryHardwareDecoders()
            val installed = ecosystemLauncher.queryInstalledStatus()
            val net = networkInspector.readSnapshot()
            _uiState.update {
                it.copy(
                    adbKeyFingerprint = fingerprint,
                    hardwareDecoders = codecs,
                    installedStatus = installed,
                    networkSnapshot = net
                )
            }
        }

        // Poll network/Tailscale/battery snapshot every 4 seconds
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
            val installed = ecosystemLauncher.queryInstalledStatus()
            _uiState.update {
                it.copy(networkSnapshot = snap, installedStatus = installed)
            }
        }
    }

    fun selectRemoteMode(mode: RemoteMode) {
        _uiState.update { it.copy(streamConfig = it.streamConfig.copy(mode = mode)) }
        logEvent("SCRCPY", "Selected mode: ${mode.title}")
    }

    fun updateStreamConfig(transform: (StreamConfig) -> StreamConfig) {
        _uiState.update { it.copy(streamConfig = transform(it.streamConfig)) }
    }

    fun setVideoCodec(codec: VideoCodecType) = updateStreamConfig { it.copy(videoCodec = codec) }
    fun setAudioCodec(codec: AudioCodecType) = updateStreamConfig { it.copy(audioCodec = codec) }
    fun setCameraFacing(facing: CameraFacing) = updateStreamConfig { it.copy(cameraFacing = facing) }

    fun toggleMdnsDiscovery() {
        if (mdnsDiscovery.isScanning.value) {
            mdnsDiscovery.stopDiscovery()
            logEvent("ADB", "Stopped mDNS Wireless Debugging scan")
        } else {
            mdnsDiscovery.startDiscovery()
            logEvent("ADB", "Scanning LAN for _adb-tls-connect & _adb._tcp services...")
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

    fun selectDevice(device: TargetDeviceEntity) {
        _uiState.update {
            it.copy(
                selectedDevice = device,
                streamConfig = it.streamConfig.copy(scrcpyPort = device.scrcpyPort)
            )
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
                repository.markDeviceConnected(device.id)
                logEvent("ADB", "Authenticated with ${device.host}:${device.adbPort}")
                appendShellOutput("connected to ${device.host}:${device.adbPort} ($banner)")
                val telemetry = adbClient.fetchDeviceTelemetry()
                _uiState.update { it.copy(deviceTelemetry = telemetry) }
            }.onFailure { err ->
                val msg = err.message ?: "Connection failed"
                logEvent("ADB", "Connection failed: $msg")
                appendShellOutput("error: $msg")
            }
        }
    }

    fun disconnectAdb() {
        scrcpyClient.stopSession()
        adbClient.disconnect()
        _uiState.update { it.copy(deviceTelemetry = DeviceTelemetry()) }
        logEvent("ADB", "Disconnected active ADB session")
        appendShellOutput("disconnected.")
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

    fun resetVirtualDisplay() {
        viewModelScope.launch(Dispatchers.IO) {
            val res = adbClient.clearVirtualDisplay()
            res.onSuccess {
                logEvent("ADB", "Cleared target virtual overlay display")
                showBanner("Target virtual display cleared")
            }.onFailure {
                showBanner("Connect ADB first to clear virtual display")
            }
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
        scrcpyClient.startSession(targetHost, cfg) { msg ->
            logEvent("SCRCPY", msg)
        }
    }

    fun stopStreamSession() {
        scrcpyClient.stopSession()
        logEvent("SCRCPY", "Stream stopped")
    }

    fun sendRemoteTouch(action: Int, normX: Float, normY: Float) {
        scrcpyClient.sendTouchNormalized(action, normX, normY)
    }

    fun sendRemoteKey(keyCode: Int) {
        scrcpyClient.sendKeyEvent(keyCode)
        logEvent("SCRCPY", "Sent keyevent $keyCode")
    }

    fun sendRemoteText(text: String) {
        scrcpyClient.sendText(text)
        logEvent("SCRCPY", "Sent text input")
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
                val pkg = _uiState.value.installedStatus.moonlightPackage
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
