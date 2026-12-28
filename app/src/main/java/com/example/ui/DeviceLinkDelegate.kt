package com.example.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.core.adb.AdbTcpClient
import com.example.core.link.AudioOutputRoute
import com.example.core.link.DarkModeState
import com.example.core.link.DeviceLinkController
import com.example.core.link.DeviceLinkState
import com.example.core.link.DndMode
import com.example.core.link.ForcedOrientation
import com.example.core.link.LinkCategory
import com.example.core.link.LinkScreenshotPreview
import com.example.core.link.RingerMode
import com.example.core.link.VolumeStreamType
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportRouter
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.link.transports.TransportLinkStatus
import com.example.core.model.DeviceProfileMatcher
import com.example.data.DockPreferences
import com.example.data.local.TargetDeviceEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.File

/**
 * ViewModel delegate owning remote device Link controls (Sound & Media, Display, Power & System)
 * backed by Nearby Connections, Tailscale Mesh, Wi-Fi + mDNS, BT RFCOMM, and Wireless ADB.
 */
class DeviceLinkDelegate(
    private val scope: CoroutineScope,
    private val adbClient: AdbTcpClient,
    val transportRouter: LinkTransportRouter,
    private val preferences: DockPreferences,
    private val displayRecovery: DisplayRecoveryManager,
    private val profileCoordinator: DeviceProfileCoordinator? = null,
    private val localShizukuBridge: com.example.core.adb.ShizukuBridge? = null,
    private val logEvent: (category: String, message: String) -> Unit,
    private val showBanner: (String) -> Unit
) {
    private val controller = DeviceLinkController(adbClient, transportRouter, localShizukuBridge)

    private fun hasControlBackend(): Boolean =
        transportRouter.isAnyLinkConnected() || (localShizukuBridge?.status?.value?.isReady == true)

    private val _state = MutableStateFlow(DeviceLinkState())
    val state: StateFlow<DeviceLinkState> = _state.asStateFlow()

    private val _latestScreenshot = MutableStateFlow<LinkScreenshotPreview?>(null)
    val latestScreenshot: StateFlow<LinkScreenshotPreview?> = _latestScreenshot.asStateFlow()

    val transportState: StateFlow<LinkTransportState> = transportRouter.state

    private var findDeviceJob: Job? = null
    private var sleepTimerJob: Job? = null
    private val localSyncMutex = Mutex()
    private var savedRingerBeforeFind: RingerMode? = null
    private var savedNotifVolBeforeFind: Int? = null
    private var savedMediaVolBeforeFind: Int? = null

    @Volatile
    private var userManuallyDisconnected: Boolean = false

    @Volatile
    private var userStoppedScan: Boolean = false

    var onProfileConnected: ((com.example.core.model.SavedDeviceProfile) -> Unit)? = null

    @Volatile
    private var isAutoConnecting: Boolean = false

    private val failedAutoConnectPeerIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    init {
        scope.launch(Dispatchers.IO) {
            transportRouter.state.collect { tState ->
                if (!userManuallyDisconnected &&
                    !userStoppedScan &&
                    !isAutoConnecting &&
                    !transportRouter.isAnyLinkConnected() &&
                    tState.status != TransportLinkStatus.CONNECTING &&
                    tState.discoveredPeers.isNotEmpty()
                ) {
                    val curSettings = preferences.settingsFlow.first()
                    if (curSettings.autoConnectLinkPeer) {
                        val candidate = pickBestAutoConnectPeer(
                            peers = tState.discoveredPeers,
                            selectedTransport = tState.selectedTransport,
                            lastLinkedPeerKey = curSettings.lastLinkedPeerKey,
                            savedProfiles = curSettings.savedDeviceProfiles
                        )
                        if (candidate != null) {
                            autoConnectPeerInternal(candidate)
                        }
                    }
                }
            }
        }
        scope.launch(Dispatchers.IO) {
            var lastRecordedWatchNodeId: String? = null
            transportRouter.wearDataLayer.connectedNodeId.collect { nodeId ->
                if (!nodeId.isNullOrBlank() && nodeId != lastRecordedWatchNodeId) {
                    lastRecordedWatchNodeId = nodeId
                    val watchName = transportRouter.wearDataLayer.connectedNodeName.value ?: "Wear Watch"
                    val watchPeer = DiscoveredLinkPeer(
                        id = "wear:$nodeId",
                        name = watchName,
                        transport = LinkTransportType.WEAR_DATA_LAYER,
                        address = nodeId,
                        detail = "Wear OS Data Layer",
                        isPlayServicesFree = false
                    )
                    profileCoordinator?.onLinkPeerConnected(
                        peer = watchPeer,
                        remoteModel = watchName,
                        setAsActiveLinkProfile = transportRouter.state.value.connectedPeer?.id == watchPeer.id
                    )
                } else if (nodeId.isNullOrBlank()) {
                    lastRecordedWatchNodeId = null
                }
            }
        }
        scope.launch(Dispatchers.IO) {
            var lastSeenRevision = transportRouter.agent.localStateRevision.value
            transportRouter.agent.localStateRevision.collect { rev ->
                if (rev != lastSeenRevision) {
                    lastSeenRevision = rev
                    if (transportRouter.state.value.isControllingLocalDevice) {
                        delay(180L)
                        syncLocalStateQuietly()
                    }
                }
            }
        }
    }

    private suspend fun syncLocalStateQuietly() {
        if (!transportRouter.state.value.isControllingLocalDevice) return
        if (!localSyncMutex.tryLock()) return
        try {
            controller.fetchQuickTogglesState(_state.value.quickToggles).onSuccess { qt ->
                _state.update { it.copy(quickToggles = qt) }
            }
            controller.fetchSoundMediaState(_state.value.soundMedia).onSuccess { sm ->
                _state.update {
                    it.copy(
                        soundMedia = sm.copy(
                            isFindingDevice = it.soundMedia.isFindingDevice,
                            sleepTimerEndEpochMs = it.soundMedia.sleepTimerEndEpochMs
                        )
                    )
                }
            }
            controller.fetchDisplayState(_state.value.display).onSuccess { disp ->
                _state.update { it.copy(display = disp) }
            }
            controller.fetchPowerSystemState(_state.value.powerSystem).onSuccess { pwr ->
                _state.update { it.copy(powerSystem = pwr) }
            }
            _state.update {
                it.copy(
                    targetPrivilegedShell = controller.hasPrivilegedShell(),
                    targetSdkInt = Build.VERSION.SDK_INT
                )
            }
        } finally {
            localSyncMutex.unlock()
        }
    }

    fun hasPrivilegedShell(): Boolean {
        val tState = transportRouter.state.value
        if (tState.isControllingLocalDevice) {
            return controller.hasPrivilegedShell()
        }
        if (transportRouter.isUsingDirectPeerTransport()) {
            return _state.value.targetPrivilegedShell || controller.targetPrivilegedShell
        }
        return adbClient.isConnected()
    }

    fun canModifyLocalSettings(): Boolean = transportRouter.agent.canModifySystemSettings()

    fun openWriteSettingsPermission() {
        if (!transportRouter.agent.openWriteSettingsPermission()) {
            showBanner("Open Android Settings → Apps → Special access → Modify system settings")
        }
    }

    private fun pickBestAutoConnectPeer(
        peers: List<DiscoveredLinkPeer>,
        selectedTransport: LinkTransportType,
        lastLinkedPeerKey: String,
        savedProfiles: List<com.example.core.model.SavedDeviceProfile>
    ): DiscoveredLinkPeer? {
        val eligible = when (selectedTransport) {
            LinkTransportType.AUTO -> peers
            LinkTransportType.WIRELESS_ADB -> emptyList()
            else -> peers.filter { it.transport == selectedTransport }
        }.filterNot { it.id in failedAutoConnectPeerIds }
        if (eligible.isEmpty()) return null

        if (lastLinkedPeerKey.isNotBlank()) {
            eligible.firstOrNull {
                it.id == lastLinkedPeerKey || it.address == lastLinkedPeerKey
            }?.let { return it }
        }

        val rememberedPeer = eligible.firstOrNull { peer ->
            DeviceProfileMatcher.findForLinkPeer(
                profiles = savedProfiles,
                peerName = peer.name,
                address = peer.address,
                transportId = peer.transport.id
            ) != null
        }
        if (rememberedPeer != null) return rememberedPeer

        val priority = listOf(
            LinkTransportType.NEARBY,
            LinkTransportType.WEAR_DATA_LAYER,
            LinkTransportType.WIFI_MDNS,
            LinkTransportType.BT_RFCOMM
        )
        priority.forEach { t ->
            eligible.firstOrNull { it.transport == t }?.let { return it }
        }
        return eligible.firstOrNull()
    }

    private fun autoConnectPeerInternal(peer: DiscoveredLinkPeer) {
        if (isAutoConnecting || transportRouter.isAnyLinkConnected()) return
        isAutoConnecting = true
        scope.launch(Dispatchers.IO) {
            try {
                transportRouter.connectPeer(peer)
                    .onSuccess {
                        failedAutoConnectPeerIds.remove(peer.id)
                        rememberConnectedLinkPeer(peer)
                        preferences.setLastLinkedPeerKey(peer.id)
                        logEvent("LINK", "Auto-linked to ${peer.name} via ${peer.transport.shortLabel}")
                        refreshWatchQuickStatus()
                        refreshCategory(LinkCategory.QUICK_TOOLS, force = true)
                    }
                    .onFailure {
                        failedAutoConnectPeerIds.add(peer.id)
                    }
            } finally {
                isAutoConnecting = false
            }
        }
    }

    fun selectTransport(type: LinkTransportType) {
        userManuallyDisconnected = false
        userStoppedScan = false
        failedAutoConnectPeerIds.clear()
        transportRouter.selectTransport(type)
        scope.launch(Dispatchers.IO) {
            preferences.setLastLinkTransportId(type.id)
        }
        logEvent("LINK", "Transport mode -> ${type.title}")
    }

    fun cycleTransport(): LinkTransportType {
        userManuallyDisconnected = false
        userStoppedScan = false
        failedAutoConnectPeerIds.clear()
        val next = transportRouter.cycleTransport()
        scope.launch(Dispatchers.IO) {
            preferences.setLastLinkTransportId(next.id)
        }
        logEvent("LINK", "Cycled Link transport -> ${next.title}")
        return next
    }

    fun setHostServerEnabled(enabled: Boolean) {
        transportRouter.setHostServerEnabled(enabled)
        scope.launch(Dispatchers.IO) {
            preferences.setLinkHostServerEnabled(enabled)
        }
        logEvent("LINK", if (enabled) "Peer listener enabled (mDNS/Nearby/RFCOMM)" else "Peer listener paused")
    }

    fun setAutoConnectEnabled(enabled: Boolean) {
        if (enabled) {
            userManuallyDisconnected = false
            userStoppedScan = false
        }
        scope.launch(Dispatchers.IO) {
            preferences.setAutoConnectLinkPeer(enabled)
        }
        logEvent("LINK", "Auto-connect Link -> ${if (enabled) "ON" else "OFF"}")
    }

    fun updateCachedTargets(
        savedDevices: List<TargetDeviceEntity>,
        extraTailscalePeers: List<Pair<String, String>> = emptyList()
    ) {
        transportRouter.updateCachedTargets(savedDevices, extraTailscalePeers)
    }

    fun scanPeers(
        savedDevices: List<TargetDeviceEntity>,
        extraTailscalePeers: List<Pair<String, String>> = emptyList(),
        allowAutoConnect: Boolean = true,
        scanAllTransports: Boolean = false
    ) {
        userStoppedScan = false
        if (allowAutoConnect) userManuallyDisconnected = false
        transportRouter.scanForPeers(
            savedDevices = savedDevices,
            extraTailscalePeers = extraTailscalePeers,
            scanAllTransports = scanAllTransports
        )
    }

    fun stopScan() {
        userStoppedScan = true
        transportRouter.stopDiscovery()
        logEvent("LINK", "Stopped searching for Link devices")
        showBanner("Stopped searching for devices")
    }

    fun triggerAutoConnectIfIdle(
        savedDevices: List<TargetDeviceEntity>,
        extraTailscalePeers: List<Pair<String, String>> = emptyList()
    ) {
        if (userManuallyDisconnected || userStoppedScan || transportRouter.isAnyLinkConnected() || isAutoConnecting) return
        scope.launch(Dispatchers.IO) {
            val curSettings = preferences.settingsFlow.first()
            if (!curSettings.autoConnectLinkPeer) return@launch
            val existingPeers = transportRouter.state.value.discoveredPeers
            val immediate = pickBestAutoConnectPeer(
                peers = existingPeers,
                selectedTransport = transportRouter.state.value.selectedTransport,
                lastLinkedPeerKey = curSettings.lastLinkedPeerKey,
                savedProfiles = curSettings.savedDeviceProfiles
            )
            if (immediate != null) {
                autoConnectPeerInternal(immediate)
            } else {
                transportRouter.scanForPeers(savedDevices, extraTailscalePeers)
            }
        }
    }

    private suspend fun rememberConnectedLinkPeer(peer: DiscoveredLinkPeer) {
        val pingData = transportRouter.sendRpc("ping", timeoutMs = 3_000L).getOrNull()?.data
        val remotePeerId = pingData?.optString("peerId", "").orEmpty()
        val remoteModel = pingData?.optString("model", "").orEmpty()
            .ifBlank { pingData?.optString("device", "").orEmpty() }
        val savedProfile = profileCoordinator?.onLinkPeerConnected(
            peer = peer,
            remoteHardwareId = remotePeerId,
            remoteModel = remoteModel
        )
        if (savedProfile != null) {
            onProfileConnected?.invoke(savedProfile)
        }
    }

    fun connectPeer(peer: DiscoveredLinkPeer) {
        userManuallyDisconnected = false
        scope.launch(Dispatchers.IO) {
            transportRouter.connectPeer(peer)
                .onSuccess {
                    controller.resetTargetMetadata()
                    _state.update { it.copy(targetPrivilegedShell = false, targetSdkInt = 0) }
                    rememberConnectedLinkPeer(peer)
                    preferences.setLastLinkedPeerKey(peer.id)
                    logEvent("LINK", "Linked to ${peer.name} via ${peer.transport.title}")
                    showBanner("Linked ${peer.name} (${peer.transport.shortLabel})")
                    refreshWatchQuickStatus()
                    refreshCategory(LinkCategory.QUICK_TOOLS, force = true)
                }
                .onFailure { err ->
                    showBanner(err.message ?: "Could not connect to ${peer.name}")
                }
        }
    }

    fun connectManualTailscale(host: String, label: String = "") {
        userManuallyDisconnected = false
        scope.launch(Dispatchers.IO) {
            transportRouter.connectManualTailscalePeer(host, label)
                .onSuccess {
                    controller.resetTargetMetadata()
                    _state.update { it.copy(targetPrivilegedShell = false, targetSdkInt = 0) }
                    val peer = transportRouter.state.value.connectedPeer ?: DiscoveredLinkPeer(
                        id = "wifi:${host.trim()}",
                        name = label.ifBlank { host.trim() },
                        transport = LinkTransportType.WIFI_MDNS,
                        address = host.trim(),
                        detail = "Direct TLS • ${host.trim()}",
                        isPlayServicesFree = true
                    )
                    rememberConnectedLinkPeer(peer)
                    preferences.setLastLinkedPeerKey(peer.id)
                    logEvent("LINK", "Direct TLS linked to $host")
                    showBanner("Linked (TLS): ${label.ifBlank { host }}")
                    refreshCategory(LinkCategory.QUICK_TOOLS, force = true)
                }
                .onFailure { err ->
                    showBanner(err.message ?: "Peer $host did not respond on DockLink Link port")
                }
        }
    }

    fun switchActiveLinkToWatch() {
        userManuallyDisconnected = false
        scope.launch(Dispatchers.IO) {
            transportRouter.switchActiveLinkToWatch()
                .onSuccess {
                    controller.resetTargetMetadata()
                    _state.update { it.copy(targetPrivilegedShell = false, targetSdkInt = 0) }
                    val peer = transportRouter.state.value.connectedWatchPeer
                    if (peer != null) {
                        rememberConnectedLinkPeer(peer)
                    }
                    refreshWatchQuickStatus()
                    refreshCategory(LinkCategory.QUICK_TOOLS, force = true)
                }
                .onFailure { err ->
                    showBanner(err.message ?: "Paired watch is not reachable")
                }
        }
    }

    fun selectLocalDevice() {
        userManuallyDisconnected = true
        controller.resetTargetMetadata()
        transportRouter.connectLocalDevice()
        _state.update {
            it.copy(
                targetPrivilegedShell = controller.hasPrivilegedShell(),
                targetSdkInt = Build.VERSION.SDK_INT
            )
        }
        logEvent("LINK", "Switched Link to This Device (local settings)")
        showBanner("Controlling This Device")
        refreshCategory(LinkCategory.QUICK_TOOLS, force = true)
    }

    fun cycleDevice(savedDevices: List<TargetDeviceEntity>, onConnectAdb: (TargetDeviceEntity) -> Unit) {
        val tState = transportRouter.state.value
        val candidates = buildList<Pair<String, () -> Unit>> {
            add("local" to { selectLocalDevice() })
            tState.discoveredPeers.distinctBy { it.id }.forEach { peer ->
                add("peer:${peer.id}" to { connectPeer(peer) })
            }
            savedDevices.distinctBy { "${it.host}:${it.adbPort}" }.forEach { dev ->
                add("adb:${dev.host}:${dev.adbPort}" to { onConnectAdb(dev) })
            }
        }
        if (candidates.size <= 1) {
            selectLocalDevice()
            showBanner("No other devices found — staying on This Device")
            return
        }
        val connectedPeer = tState.connectedPeer
        val activeKey = when {
            tState.isControllingLocalDevice -> "local"
            connectedPeer != null -> "peer:${connectedPeer.id}"
            adbClient.connectedEndpoint.value != null -> "adb:${adbClient.connectedEndpoint.value}"
            else -> ""
        }
        val curIdx = candidates.indexOfFirst { it.first == activeKey }
        val next = candidates[(curIdx + 1) % candidates.size]
        next.second.invoke()
    }

    fun disconnectDirectPeer() {
        userManuallyDisconnected = true
        transportRouter.disconnectDirectPeersOnly(includeWear = false)
        profileCoordinator?.onLinkDisconnected()
        resetOnDisconnect()
    }

    fun onTransportPermissionsUpdated() {
        transportRouter.refreshAvailability()
        if (transportRouter.state.value.hostServerRunning) {
            transportRouter.setHostServerEnabled(true)
        }
    }

    fun refreshCategory(category: LinkCategory, force: Boolean = false) {
        if (!hasControlBackend()) {
            _state.update { it.copy(isRefreshing = false, lastError = null) }
            return
        }
        if (_state.value.isRefreshing && !force) return

        scope.launch(Dispatchers.IO) {
            _state.update { it.copy(isRefreshing = true, lastError = null) }
            val result: Result<Unit> = when (category) {
                LinkCategory.SOUND_MEDIA -> controller.fetchSoundMediaState(_state.value.soundMedia).map { updated ->
                    _state.update { it.copy(soundMedia = updated.copy(isFindingDevice = it.soundMedia.isFindingDevice)) }
                }
                LinkCategory.DISPLAY -> controller.fetchDisplayState(_state.value.display).map { updated ->
                    _state.update { it.copy(display = updated) }
                }
                LinkCategory.POWER_SYSTEM -> controller.fetchPowerSystemState(_state.value.powerSystem).map { updated ->
                    _state.update { it.copy(powerSystem = updated) }
                }
                LinkCategory.QUICK_TOOLS -> {
                    val qtRes = controller.fetchQuickTogglesState(_state.value.quickToggles).onSuccess { updated ->
                        _state.update { it.copy(quickToggles = updated) }
                    }
                    val smRes = controller.fetchSoundMediaState(_state.value.soundMedia).onSuccess { updated ->
                        _state.update { it.copy(soundMedia = updated.copy(isFindingDevice = it.soundMedia.isFindingDevice)) }
                    }
                    val dispRes = controller.fetchDisplayState(_state.value.display).onSuccess { updated ->
                        _state.update { it.copy(display = updated) }
                    }
                    if (qtRes.isSuccess || smRes.isSuccess || dispRes.isSuccess) {
                        Result.success(Unit)
                    } else {
                        Result.failure(qtRes.exceptionOrNull() ?: IllegalStateException("Sync failed"))
                    }
                }
            }
            _state.update { cur ->
                val errorMsg = result.exceptionOrNull()?.message
                val resolvedPriv = controller.hasPrivilegedShell()
                val resolvedSdk = if (transportRouter.state.value.isControllingLocalDevice) {
                    Build.VERSION.SDK_INT
                } else {
                    controller.targetSdkInt
                }
                cur.copy(
                    isRefreshing = false,
                    lastSyncedAtMs = if (result.isSuccess) System.currentTimeMillis() else cur.lastSyncedAtMs,
                    isPartialSync = if (result.isSuccess) cur.isPartialSync else false,
                    syncSummary = if (result.isSuccess && cur.isPartialSync) cur.syncSummary else if (result.isSuccess) "Synced" else (errorMsg ?: "Sync failed"),
                    lastError = if (result.isSuccess && cur.isPartialSync) cur.lastError else errorMsg,
                    targetPrivilegedShell = resolvedPriv,
                    targetSdkInt = resolvedSdk
                )
            }
        }
    }

    fun refreshAll() {
        if (!hasControlBackend()) return
        scope.launch(Dispatchers.IO) {
            _state.update { it.copy(isRefreshing = true, lastError = null, isPartialSync = false) }
            val results = mutableListOf<Pair<String, Result<*>>>()
            val smRes = controller.fetchSoundMediaState(_state.value.soundMedia).onSuccess { sm ->
                _state.update { it.copy(soundMedia = sm.copy(isFindingDevice = it.soundMedia.isFindingDevice)) }
            }
            results += "Sound" to smRes

            val dispRes = controller.fetchDisplayState(_state.value.display).onSuccess { disp ->
                _state.update { it.copy(display = disp) }
            }
            results += "Display" to dispRes

            val pwrRes = controller.fetchPowerSystemState(_state.value.powerSystem).onSuccess { pwr ->
                _state.update { it.copy(powerSystem = pwr) }
            }
            results += "Power" to pwrRes

            val qtRes = controller.fetchQuickTogglesState(_state.value.quickToggles).onSuccess { qt ->
                _state.update { it.copy(quickToggles = qt) }
            }
            results += "Toggles" to qtRes

            val summary = summarizeSyncOutcomes(results)
            _state.update { cur ->
                val resolvedPriv = controller.hasPrivilegedShell()
                val resolvedSdk = if (transportRouter.state.value.isControllingLocalDevice) {
                    Build.VERSION.SDK_INT
                } else {
                    controller.targetSdkInt
                }
                cur.copy(
                    isRefreshing = false,
                    lastSyncedAtMs = if (summary.allSucceeded) System.currentTimeMillis() else cur.lastSyncedAtMs,
                    isPartialSync = summary.isPartial,
                    syncSummary = summary.summaryText,
                    lastError = summary.errorText,
                    targetPrivilegedShell = resolvedPriv,
                    targetSdkInt = resolvedSdk
                )
            }
        }
    }

    fun refreshWatchQuickStatus() {
        if (!hasControlBackend()) return
        scope.launch(Dispatchers.IO) {
            val results = mutableListOf<Pair<String, Result<*>>>()
            val pwrRes = controller.fetchPowerSystemState(_state.value.powerSystem).onSuccess { pwr ->
                _state.update { it.copy(powerSystem = pwr) }
            }
            results += "Power" to pwrRes

            val qtRes = controller.fetchQuickTogglesState(_state.value.quickToggles).onSuccess { qt ->
                _state.update { it.copy(quickToggles = qt) }
            }
            results += "Toggles" to qtRes

            val smRes = controller.fetchSoundMediaState(_state.value.soundMedia).onSuccess { sm ->
                _state.update { it.copy(soundMedia = sm.copy(isFindingDevice = it.soundMedia.isFindingDevice)) }
            }
            results += "Sound" to smRes

            val summary = summarizeSyncOutcomes(results)
            _state.update { cur ->
                cur.copy(
                    lastSyncedAtMs = if (summary.allSucceeded) System.currentTimeMillis() else cur.lastSyncedAtMs,
                    isPartialSync = summary.isPartial,
                    syncSummary = summary.summaryText,
                    lastError = summary.errorText
                )
            }
        }
    }

    fun toggleQuickSetting(key: String, enabled: Boolean, onResultFeedback: (String) -> Unit = {}) {
        if (!hasControlBackend()) {
            onResultFeedback("Connect phone in Link first")
            return
        }
        scope.launch(Dispatchers.IO) {
            toggleQuickSettingSuspending(key, enabled)
                .onSuccess { message ->
                    onResultFeedback(message)
                    if (message.contains("blocks", ignoreCase = true) ||
                        message.contains("opened", ignoreCase = true) ||
                        message.contains("requires", ignoreCase = true) ||
                        message.contains("SSID:", ignoreCase = true) ||
                        message.contains("Pass:", ignoreCase = true)
                    ) {
                        showBanner(message)
                    }
                }
                .onFailure { err ->
                    val msg = err.message ?: "Toggle failed"
                    showBanner(msg)
                    onResultFeedback(msg)
                }
        }
    }

    suspend fun toggleQuickSettingSuspending(key: String, enabled: Boolean): Result<String> {
        if (!hasControlBackend()) {
            return Result.failure(IllegalStateException("Connect Link peer or local ADB first"))
        }
        val previous = _state.value.quickToggles
        return controller.setQuickToggle(key, enabled, previous = previous).map { (updated, message) ->
            _state.update { it.copy(quickToggles = updated) }
            logEvent("LINK", "Quick toggle $key -> $message")
            message
        }
    }

    // --- Clipboard & Quick Actions ---

    fun pushClipboard(text: String, isAllowed: Boolean) {
        if (!hasControlBackend()) {
            showBanner("Connect a device in Link first")
            return
        }
        if (!isAllowed) {
            showBanner("Clipboard permission is revoked for this device in Devices")
            return
        }
        if (text.isBlank()) {
            showBanner("Local clipboard is empty")
            return
        }
        scope.launch(Dispatchers.IO) {
            controller.pushClipboard(text)
                .onSuccess { msg ->
                    _state.update { it.copy(lastClipboardPreview = text.take(240)) }
                    logEvent("LINK", "Pushed clipboard (${text.length} chars)")
                    showBanner(msg)
                }
                .onFailure { err ->
                    val msg = err.message ?: "Failed to push clipboard"
                    logEvent("LINK", "Clipboard push failed: $msg")
                    showBanner(msg)
                }
        }
    }

    fun pullClipboard(isAllowed: Boolean, onPulled: (String) -> Unit) {
        if (!hasControlBackend()) {
            showBanner("Connect a device in Link first")
            return
        }
        if (!isAllowed) {
            showBanner("Clipboard permission is revoked for this device in Devices")
            return
        }
        scope.launch(Dispatchers.IO) {
            controller.pullClipboardDetailed()
                .onSuccess { (pulled, blockedHint) ->
                    if (pulled.isBlank()) {
                        showBanner(
                            if (blockedHint) {
                                "Target clipboard blocked in background on Android 10+ (open DockLink on target or enable Shizuku)"
                            } else {
                                "Remote clipboard is empty"
                            }
                        )
                    } else {
                        _state.update { it.copy(lastClipboardPreview = pulled.take(240)) }
                        onPulled(pulled)
                        logEvent("LINK", "Pulled clipboard (${pulled.length} chars)")
                        showBanner("Copied from target device")
                    }
                }
                .onFailure { err ->
                    val msg = err.message ?: "Failed to pull clipboard"
                    logEvent("LINK", "Clipboard pull failed: $msg")
                    showBanner(msg)
                }
        }
    }

    fun openUrlOnTarget(rawUrl: String, onSuccess: () -> Unit = {}) {
        if (!hasControlBackend()) {
            showBanner("Connect a device in Link first")
            return
        }
        val clean = rawUrl.trim()
        if (clean.isBlank()) {
            showBanner("Enter a URL first")
            return
        }
        scope.launch(Dispatchers.IO) {
            controller.openUrlOnTarget(clean)
                .onSuccess { msg ->
                    logEvent("LINK", msg)
                    showBanner(msg)
                    withContext(Dispatchers.Main) {
                        onSuccess()
                    }
                }
                .onFailure { err ->
                    showBanner(err.message ?: "Failed to open URL on target")
                }
        }
    }

    fun takeRemoteScreenshot() {
        if (!hasControlBackend()) {
            showBanner("Connect a device in Link first")
            return
        }
        scope.launch(Dispatchers.IO) {
            controller.takeRemoteScreenshot()
                .onSuccess { res ->
                    _latestScreenshot.value = res.preview
                    logEvent("LINK", res.message)
                    showBanner(res.message)
                }
                .onFailure { err ->
                    showBanner(err.message ?: "Failed to trigger screenshot")
                }
        }
    }

    fun dismissScreenshotPreview() {
        _latestScreenshot.value = null
    }

    fun saveLatestScreenshot(context: Context) {
        val preview = _latestScreenshot.value ?: return
        val appCtx = context.applicationContext
        scope.launch(Dispatchers.IO) {
            runCatching {
                val isPng = preview.bytes.size >= 4 &&
                    preview.bytes[0] == 0x89.toByte() &&
                    preview.bytes[1] == 0x50.toByte()
                val mime = if (isPng) "image/png" else "image/jpeg"
                val outName = if (!isPng && preview.fileName.endsWith(".png", ignoreCase = true)) {
                    preview.fileName.dropLast(4) + ".jpg"
                } else {
                    preview.fileName
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, outName)
                        put(MediaStore.Images.Media.MIME_TYPE, mime)
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/DockLink")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = appCtx.contentResolver
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("MediaStore rejected image insert")
                    resolver.openOutputStream(uri)?.use { out ->
                        out.write(preview.bytes)
                    } ?: error("Unable to open image output stream")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } else {
                    val dir = File(appCtx.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "DockLink").apply {
                        mkdirs()
                    }
                    val outFile = File(dir, outName)
                    outFile.writeBytes(preview.bytes)
                    MediaScannerConnection.scanFile(appCtx, arrayOf(outFile.absolutePath), arrayOf(mime), null)
                }
                outName
            }.onSuccess { savedName ->
                logEvent("LINK", "Saved screenshot preview -> Pictures/DockLink/$savedName")
                showBanner("Saved $savedName to Pictures/DockLink")
            }.onFailure { err ->
                showBanner(err.message ?: "Failed to save screenshot")
            }
        }
    }

    fun shareLatestScreenshot(context: Context) {
        val preview = _latestScreenshot.value ?: return
        val appCtx = context.applicationContext
        scope.launch(Dispatchers.IO) {
            runCatching {
                val isPng = preview.bytes.size >= 4 &&
                    preview.bytes[0] == 0x89.toByte() &&
                    preview.bytes[1] == 0x50.toByte()
                val mime = if (isPng) "image/png" else "image/jpeg"
                val outName = if (!isPng && preview.fileName.endsWith(".png", ignoreCase = true)) {
                    preview.fileName.dropLast(4) + ".jpg"
                } else {
                    preview.fileName
                }
                val cacheDir = File(appCtx.cacheDir, "screenshots").apply { mkdirs() }
                val file = File(cacheDir, outName)
                file.writeBytes(preview.bytes)
                val uri = FileProvider.getUriForFile(appCtx, "${appCtx.packageName}.fileprovider", file)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                Intent.createChooser(shareIntent, "Share Screenshot").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }.onSuccess { chooser ->
                withContext(Dispatchers.Main) {
                    runCatching { context.startActivity(chooser) }
                        .onFailure { appCtx.startActivity(chooser) }
                }
            }.onFailure { err ->
                showBanner(err.message ?: "Unable to share screenshot")
            }
        }
    }

    fun lockRemoteScreen() {
        if (!hasControlBackend()) {
            showBanner("Connect a device in Link first")
            return
        }
        scope.launch(Dispatchers.IO) {
            controller.lockRemoteScreen()
                .onSuccess { msg ->
                    logEvent("LINK", msg)
                    showBanner(msg)
                }
                .onFailure { err ->
                    showBanner(err.message ?: "Failed to lock target screen")
                }
        }
    }

    // --- Sound & Media Actions ---

    fun setVolume(stream: VolumeStreamType, value: Int) {
        val currentMap = _state.value.soundMedia.volumes
        val streamState = currentMap[stream] ?: return
        val clamped = value.coerceIn(streamState.min, streamState.max)
        _state.update { cur ->
            val updated = cur.soundMedia.volumes.toMutableMap()
            updated[stream] = streamState.copy(current = clamped)
            cur.copy(soundMedia = cur.soundMedia.copy(volumes = updated))
        }
        scope.launch(Dispatchers.IO) {
            controller.setVolume(stream, clamped, streamState.max)
                .onFailure { err ->
                    showBanner(err.message ?: "Could not update ${stream.label} volume")
                }
            controller.fetchSoundMediaState(_state.value.soundMedia).onSuccess { sm ->
                _state.update { it.copy(soundMedia = sm.copy(isFindingDevice = it.soundMedia.isFindingDevice)) }
            }
        }
    }

    suspend fun setVolumeSuspending(stream: VolumeStreamType, value: Int): Result<String> {
        if (!hasControlBackend()) {
            return Result.failure(IllegalStateException("Connect Link peer or local ADB first"))
        }
        val streamState = _state.value.soundMedia.volumes[stream]
        val minVal = streamState?.min ?: 0
        val maxVal = streamState?.max ?: 15
        val clamped = value.coerceIn(minVal, maxVal)
        return controller.setVolume(stream, clamped, maxVal).map {
            _state.update { cur ->
                val curStream = cur.soundMedia.volumes[stream]
                if (curStream == null) cur else {
                    val updated = cur.soundMedia.volumes.toMutableMap()
                    updated[stream] = curStream.copy(current = clamped)
                    cur.copy(soundMedia = cur.soundMedia.copy(volumes = updated))
                }
            }
            "${stream.label} volume -> $clamped"
        }
    }

    fun setRingerMode(mode: RingerMode) {
        _state.update { it.copy(soundMedia = it.soundMedia.copy(ringerMode = mode)) }
        scope.launch(Dispatchers.IO) {
            controller.setRingerMode(mode)
                .onSuccess { logEvent("LINK", "Ringer mode -> ${mode.label}") }
                .onFailure { showBanner(it.message ?: "Failed to change ringer mode") }
            controller.fetchSoundMediaState(_state.value.soundMedia).onSuccess { sm ->
                _state.update { it.copy(soundMedia = sm.copy(isFindingDevice = it.soundMedia.isFindingDevice)) }
            }
        }
    }

    fun setDndMode(mode: DndMode) {
        _state.update { it.copy(soundMedia = it.soundMedia.copy(dndMode = mode)) }
        scope.launch(Dispatchers.IO) {
            controller.setDndMode(mode)
                .onSuccess { logEvent("LINK", "Do Not Disturb -> ${mode.label}") }
                .onFailure { showBanner(it.message ?: "Failed to update Do Not Disturb") }
            controller.fetchSoundMediaState(_state.value.soundMedia).onSuccess { sm ->
                _state.update { it.copy(soundMedia = sm.copy(isFindingDevice = it.soundMedia.isFindingDevice)) }
            }
        }
    }

    suspend fun setDndModeSuspending(mode: DndMode): Result<String> {
        if (!hasControlBackend()) {
            return Result.failure(IllegalStateException("Connect Link peer or local ADB first"))
        }
        return controller.setDndMode(mode).map {
            _state.update { it.copy(soundMedia = it.soundMedia.copy(dndMode = mode)) }
            logEvent("LINK", "Do Not Disturb -> ${mode.label}")
            "DND -> ${mode.label}"
        }
    }

    fun sendMediaAction(action: String) {
        scope.launch(Dispatchers.IO) {
            controller.sendMediaAction(action)
                .onSuccess {
                    delay(350L)
                    controller.fetchSoundMediaState(_state.value.soundMedia).onSuccess { sm ->
                        _state.update { it.copy(soundMedia = sm.copy(isFindingDevice = it.soundMedia.isFindingDevice)) }
                    }
                }
                .onFailure { showBanner(it.message ?: "Media command failed") }
        }
    }

    fun seekMediaTo(targetMs: Long) {
        val media = _state.value.soundMedia.activeMedia
        val maxDuration = media.durationMs.coerceAtLeast(targetMs)
        val clamped = targetMs.coerceIn(0L, maxDuration)
        val delta = clamped - media.positionMs
        val absDelta = kotlin.math.abs(delta)
        val appliedPosition = if (transportRouter.state.value.isDirectPeerConnected || absDelta < 1_000L) {
            clamped
        } else {
            val steps = (absDelta / 10_000L).toInt().coerceIn(1, 6)
            val quantizedDelta = (if (delta >= 0L) 1L else -1L) * steps * 10_000L
            (media.positionMs + quantizedDelta).coerceIn(0L, maxDuration)
        }
        _state.update { cur ->
            cur.copy(
                soundMedia = cur.soundMedia.copy(
                    activeMedia = cur.soundMedia.activeMedia.copy(positionMs = appliedPosition)
                )
            )
        }
        scope.launch(Dispatchers.IO) {
            controller.seekMediaRelative(delta)
            delay(400L)
            controller.fetchSoundMediaState(_state.value.soundMedia).onSuccess { sm ->
                _state.update { it.copy(soundMedia = sm.copy(isFindingDevice = it.soundMedia.isFindingDevice)) }
            }
        }
    }

    fun toggleShuffle() {
        val media = _state.value.soundMedia.activeMedia
        scope.launch(Dispatchers.IO) {
            controller.toggleShuffle(media.packageName)
            logEvent("LINK", "Sent shuffle broadcast to ${media.packageName.ifBlank { "active player" }}")
            showBanner("Sent shuffle command (supported players only)")
        }
    }

    fun cycleRepeat() {
        val media = _state.value.soundMedia.activeMedia
        scope.launch(Dispatchers.IO) {
            controller.cycleRepeat(media.packageName)
            logEvent("LINK", "Sent repeat broadcast to ${media.packageName.ifBlank { "active player" }}")
            showBanner("Sent repeat command (supported players only)")
        }
    }

    fun selectMediaApp(packageName: String) {
        scope.launch(Dispatchers.IO) {
            controller.selectMediaApp(packageName)
                .onSuccess {
                    logEvent("LINK", "Switched media app -> $packageName")
                    delay(600L)
                    controller.fetchSoundMediaState(_state.value.soundMedia).onSuccess { sm ->
                        _state.update {
                            it.copy(
                                soundMedia = sm.copy(
                                    isFindingDevice = it.soundMedia.isFindingDevice,
                                    sleepTimerEndEpochMs = it.soundMedia.sleepTimerEndEpochMs
                                )
                            )
                        }
                    }
                }
                .onFailure { showBanner(it.message ?: "Could not launch media app") }
        }
    }

    fun togglePinMediaApp(packageName: String, label: String) {
        scope.launch(Dispatchers.IO) {
            preferences.togglePinnedMediaApp(packageName, label)
            showBanner("Updated pinned media apps")
        }
    }

    fun startSleepTimer(minutes: Int) {
        val safeMins = minutes.coerceIn(1, 240)
        sleepTimerJob?.cancel()
        val endAt = System.currentTimeMillis() + safeMins * 60_000L
        _state.update { it.copy(soundMedia = it.soundMedia.copy(sleepTimerEndEpochMs = endAt)) }
        logEvent("LINK", "Media sleep timer started (${safeMins}m)")
        showBanner("Sleep timer set for ${safeMins}m")
        sleepTimerJob = scope.launch(Dispatchers.IO) {
            delay(safeMins * 60_000L)
            _state.update { it.copy(soundMedia = it.soundMedia.copy(sleepTimerEndEpochMs = 0L)) }
            controller.sendMediaAction("pause")
            logEvent("LINK", "Sleep timer ended — paused media")
            showBanner("Sleep timer ended — paused media")
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _state.update { it.copy(soundMedia = it.soundMedia.copy(sleepTimerEndEpochMs = 0L)) }
        logEvent("LINK", "Media sleep timer cancelled")
        showBanner("Sleep timer cancelled")
    }

    fun setAppVolume(packageName: String, volumePercent: Int) {
        val clamped = volumePercent.coerceIn(0, 100)
        val prevApps = _state.value.soundMedia.appVolumes
        _state.update { cur ->
            cur.copy(
                soundMedia = cur.soundMedia.copy(
                    appVolumes = cur.soundMedia.appVolumes.map { a ->
                        if (a.packageName == packageName) a.copy(volumePercent = clamped, isMuted = clamped == 0) else a
                    }
                )
            )
        }
        scope.launch(Dispatchers.IO) {
            controller.setAppVolume(packageName, clamped, muted = clamped == 0)
                .onSuccess { (applied, msg) ->
                    _state.update { cur ->
                        cur.copy(
                            soundMedia = cur.soundMedia.copy(
                                appVolumes = cur.soundMedia.appVolumes.map { a ->
                                    if (a.packageName == packageName) a.copy(volumePercent = applied, isMuted = applied == 0) else a
                                }
                            )
                        )
                    }
                    if (msg.contains("restrict", ignoreCase = true) || msg.contains("requires", ignoreCase = true)) {
                        showBanner(msg)
                    }
                }
                .onFailure { err ->
                    _state.update { cur ->
                        cur.copy(soundMedia = cur.soundMedia.copy(appVolumes = prevApps))
                    }
                    showBanner(err.message ?: "Could not adjust app volume")
                }
        }
    }

    fun toggleAppMute(packageName: String, muted: Boolean) {
        setAppVolume(packageName, if (muted) 0 else 100)
    }

    fun selectAudioOutput(route: AudioOutputRoute) {
        scope.launch(Dispatchers.IO) {
            controller.setAudioOutputRoute(route)
                .onSuccess {
                    logEvent("LINK", "Audio output -> ${route.label}")
                    delay(350L)
                    controller.fetchSoundMediaState(_state.value.soundMedia).onSuccess { sm ->
                        _state.update { it.copy(soundMedia = sm.copy(isFindingDevice = it.soundMedia.isFindingDevice)) }
                    }
                }
                .onFailure { showBanner(it.message ?: "Audio route switch failed") }
        }
    }

    fun openAudioOutputSwitcher() {
        scope.launch(Dispatchers.IO) {
            controller.openAudioOutputSwitcher()
                .onSuccess { showBanner("Opened Audio Output Switcher on device") }
                .onFailure { showBanner(it.message ?: "Audio switcher unavailable") }
        }
    }

    fun toggleFindDeviceRinging() {
        if (_state.value.soundMedia.isFindingDevice) {
            stopFindDeviceRinging()
            return
        }
        if (!transportRouter.isAnyLinkConnected()) {
            showBanner("Connect a device first to ring it")
            return
        }
        val sm = _state.value.soundMedia
        savedRingerBeforeFind = sm.ringerMode
        savedNotifVolBeforeFind = sm.volumes[VolumeStreamType.NOTIFICATION]?.current
        savedMediaVolBeforeFind = sm.volumes[VolumeStreamType.MEDIA]?.current
        val notifMax = sm.volumes[VolumeStreamType.NOTIFICATION]?.max ?: 15
        val mediaMax = sm.volumes[VolumeStreamType.MEDIA]?.max ?: 15

        _state.update { it.copy(soundMedia = it.soundMedia.copy(isFindingDevice = true)) }
        logEvent("LINK", "Find Device audible ringing started")
        showBanner("Ringing remote device…")

        findDeviceJob?.cancel()
        findDeviceJob = scope.launch(Dispatchers.IO) {
            var pulses = 0
            while (isActive && transportRouter.isAnyLinkConnected() && pulses < 15) {
                controller.triggerFindDevicePulse(notifMax, mediaMax)
                pulses++
                delay(1_800L)
            }
            stopFindDeviceRinging()
        }
    }

    fun stopFindDeviceRinging() {
        findDeviceJob?.cancel()
        findDeviceJob = null
        val wasFinding = _state.value.soundMedia.isFindingDevice
        _state.update { it.copy(soundMedia = it.soundMedia.copy(isFindingDevice = false)) }
        if (!wasFinding) return

        val prevRinger = savedRingerBeforeFind
        val prevNotif = savedNotifVolBeforeFind
        val prevMedia = savedMediaVolBeforeFind
        savedRingerBeforeFind = null
        savedNotifVolBeforeFind = null
        savedMediaVolBeforeFind = null

        scope.launch(Dispatchers.IO) {
            if (transportRouter.isAnyLinkConnected()) {
                controller.stopFindDeviceAlert()
                if (prevNotif != null) {
                    val maxN = _state.value.soundMedia.volumes[VolumeStreamType.NOTIFICATION]?.max ?: 15
                    controller.setVolume(VolumeStreamType.NOTIFICATION, prevNotif, maxN)
                }
                if (prevMedia != null) {
                    val maxM = _state.value.soundMedia.volumes[VolumeStreamType.MEDIA]?.max ?: 15
                    controller.setVolume(VolumeStreamType.MEDIA, prevMedia, maxM)
                }
                if (prevRinger != null) {
                    controller.setRingerMode(prevRinger)
                }
            }
            logEvent("LINK", "Find Device ringing stopped")
        }
    }

    // --- Display Actions ---

    private suspend fun verifyDisplayState() {
        controller.fetchDisplayState(_state.value.display).onSuccess { updated ->
            _state.update { it.copy(display = updated) }
        }
    }

    fun setBrightness(value: Int) {
        val clamped = value.coerceIn(1, 255)
        _state.update { it.copy(display = it.display.copy(brightness = clamped, autoBrightness = false)) }
        scope.launch(Dispatchers.IO) {
            controller.setBrightness(clamped)
                .onFailure { err -> showBanner(err.message ?: "Could not change brightness") }
            verifyDisplayState()
        }
    }

    fun setAutoBrightness(enabled: Boolean) {
        _state.update { it.copy(display = it.display.copy(autoBrightness = enabled)) }
        scope.launch(Dispatchers.IO) {
            controller.setAutoBrightness(enabled)
                .onSuccess { logEvent("LINK", "Auto-brightness -> ${if (enabled) "ON" else "OFF"}") }
                .onFailure { err -> showBanner(err.message ?: "Could not toggle auto-brightness") }
            verifyDisplayState()
        }
    }

    fun setScreenTimeout(timeoutMs: Long) {
        _state.update { it.copy(display = it.display.copy(screenTimeoutMs = timeoutMs)) }
        scope.launch(Dispatchers.IO) {
            controller.setScreenTimeout(timeoutMs)
                .onSuccess { logEvent("LINK", "Screen timeout -> ${timeoutMs / 1000}s") }
                .onFailure { err -> showBanner(err.message ?: "Could not change screen timeout") }
            verifyDisplayState()
        }
    }

    fun setAutoRotation(enabled: Boolean) {
        _state.update { it.copy(display = it.display.copy(autoRotation = enabled)) }
        scope.launch(Dispatchers.IO) {
            controller.setAutoRotation(enabled)
                .onSuccess { logEvent("LINK", "Auto-rotation -> ${if (enabled) "ON" else "OFF"}") }
                .onFailure { err -> showBanner(err.message ?: "Could not toggle auto-rotation") }
            verifyDisplayState()
        }
    }

    fun setForcedOrientation(orientation: ForcedOrientation) {
        _state.update {
            it.copy(display = it.display.copy(autoRotation = false, forcedOrientation = orientation))
        }
        scope.launch(Dispatchers.IO) {
            controller.setForcedOrientation(orientation)
                .onSuccess { logEvent("LINK", "Forced orientation -> ${orientation.label}") }
                .onFailure { err -> showBanner(err.message ?: "Could not change orientation") }
            verifyDisplayState()
        }
    }

    fun setDarkMode(mode: DarkModeState) {
        _state.update { it.copy(display = it.display.copy(darkMode = mode)) }
        scope.launch(Dispatchers.IO) {
            controller.setDarkMode(mode)
                .onSuccess { logEvent("LINK", "Dark mode -> ${mode.label}") }
                .onFailure { err -> showBanner(err.message ?: "Dark mode requires Local ADB or Wireless ADB") }
            verifyDisplayState()
        }
    }

    suspend fun setDarkModeSuspending(mode: DarkModeState): Result<String> {
        if (!hasControlBackend()) {
            return Result.failure(IllegalStateException("Connect Link peer or local ADB first"))
        }
        return controller.setDarkMode(mode).map {
            _state.update { it.copy(display = it.display.copy(darkMode = mode)) }
            logEvent("LINK", "Dark mode -> ${mode.label}")
            "Dark mode -> ${mode.label}"
        }
    }

    fun setNightLight(enabled: Boolean) {
        _state.update { it.copy(display = it.display.copy(nightLightEnabled = enabled)) }
        scope.launch(Dispatchers.IO) {
            controller.setNightLight(enabled)
                .onSuccess { logEvent("LINK", "Night light -> ${if (enabled) "ON" else "OFF"}") }
                .onFailure { err -> showBanner(err.message ?: "Night light requires Local ADB or Wireless ADB") }
            verifyDisplayState()
        }
    }

    private fun resolveDisplayRecoveryEndpoint(): String? =
        adbClient.connectedEndpoint.value
            ?: transportRouter.state.value.connectedPeer?.id
            ?: if (transportRouter.state.value.isControllingLocalDevice) "local" else null

    fun setResolution(resolution: String?) {
        scope.launch(Dispatchers.IO) {
            val endpoint = resolveDisplayRecoveryEndpoint()
            displayRecovery.markDisplayDirtyBeforeModification(endpoint)
            controller.setResolution(resolution)
                .onSuccess {
                    displayRecovery.recordAppliedDisplayState(
                        endpoint = endpoint,
                        overrideSize = resolution?.takeIf { it.isNotBlank() }
                    )
                    logEvent("LINK", "Display resolution -> ${resolution ?: "Physical default"}")
                    showBanner(if (resolution != null) "Resolution set to $resolution" else "Resolution reset to default")
                    refreshCategory(LinkCategory.DISPLAY, force = true)
                }
                .onFailure { showBanner(it.message ?: "Could not set resolution") }
        }
    }

    fun setDensity(dpi: Int?) {
        scope.launch(Dispatchers.IO) {
            val endpoint = resolveDisplayRecoveryEndpoint()
            displayRecovery.markDisplayDirtyBeforeModification(endpoint)
            controller.setDensity(dpi)
                .onSuccess {
                    displayRecovery.recordAppliedDisplayState(
                        endpoint = endpoint,
                        overrideDensity = dpi
                    )
                    logEvent("LINK", "Display density -> ${dpi?.let { "$it dpi" } ?: "Physical default"}")
                    showBanner(if (dpi != null) "Density set to $dpi dpi" else "Density reset to default")
                    refreshCategory(LinkCategory.DISPLAY, force = true)
                }
                .onFailure { showBanner(it.message ?: "Could not set density") }
        }
    }

    fun setRefreshRate(hz: Int?) {
        _state.update {
            it.copy(display = it.display.copy(peakRefreshRateHz = hz?.toFloat() ?: 0f))
        }
        scope.launch(Dispatchers.IO) {
            controller.setRefreshRate(hz)
                .onSuccess {
                    logEvent("LINK", "Refresh rate -> ${hz?.let { "${it}Hz" } ?: "Auto"}")
                    delay(300L)
                    refreshCategory(LinkCategory.DISPLAY, force = true)
                }
                .onFailure { showBanner(it.message ?: "Could not set refresh rate") }
        }
    }

    fun setScreenAwake(wake: Boolean) {
        _state.update { it.copy(display = it.display.copy(isScreenAwake = wake)) }
        scope.launch(Dispatchers.IO) {
            controller.setScreenAwake(wake)
                .onSuccess { logEvent("LINK", if (wake) "Woke remote display" else "Put remote display to sleep") }
                .onFailure { err -> showBanner(err.message ?: "Wake/Sleep requires Local ADB or Wireless ADB") }
            verifyDisplayState()
        }
    }

    fun setKeepScreenAwake(enabled: Boolean) {
        _state.update { it.copy(display = it.display.copy(keepScreenAwake = enabled)) }
        scope.launch(Dispatchers.IO) {
            controller.setKeepScreenAwake(enabled)
                .onSuccess { logEvent("LINK", "Keep screen awake -> ${if (enabled) "ON" else "OFF"}") }
                .onFailure { err -> showBanner(err.message ?: "Keep awake requires Local ADB or Wireless ADB") }
            verifyDisplayState()
        }
    }

    fun setExtraDim(enabled: Boolean, intensity: Int? = null) {
        _state.update { cur ->
            cur.copy(
                display = cur.display.copy(
                    extraDimEnabled = enabled,
                    extraDimIntensity = intensity ?: cur.display.extraDimIntensity
                )
            )
        }
        scope.launch(Dispatchers.IO) {
            controller.setExtraDim(enabled, intensity)
                .onSuccess { logEvent("LINK", "Extra dim -> ${if (enabled) "ON" else "OFF"}") }
                .onFailure { err -> showBanner(err.message ?: "Extra dim requires Local ADB or Wireless ADB") }
            verifyDisplayState()
        }
    }

    fun setAlwaysOnDisplay(enabled: Boolean) {
        _state.update { it.copy(display = it.display.copy(aodEnabled = enabled)) }
        scope.launch(Dispatchers.IO) {
            controller.setAlwaysOnDisplay(enabled)
                .onSuccess { logEvent("LINK", "Always-on display -> ${if (enabled) "ON" else "OFF"}") }
                .onFailure { err -> showBanner(err.message ?: "AOD requires Local ADB or Wireless ADB") }
            verifyDisplayState()
        }
    }

    // --- Power & System Actions ---

    fun setBatterySaver(enabled: Boolean) {
        _state.update { it.copy(powerSystem = it.powerSystem.copy(batterySaverEnabled = enabled)) }
        scope.launch(Dispatchers.IO) {
            controller.setBatterySaver(enabled)
                .onSuccess { logEvent("LINK", "Battery saver -> ${if (enabled) "ON" else "OFF"}") }
                .onFailure { showBanner(it.message ?: "Could not toggle Battery Saver") }
            controller.fetchPowerSystemState(_state.value.powerSystem).onSuccess { pwr ->
                _state.update { it.copy(powerSystem = pwr) }
            }
        }
    }

    private fun requireDestructiveOpsAllowed(actionLabel: String): Boolean {
        if (transportRouter.securityPolicy.allowDestructiveRemoteCommands) return true
        showBanner("Enable Reboot/Wipe in Link Settings or Privacy to $actionLabel")
        return false
    }

    fun rebootDevice(mode: String = "") {
        if (!requireDestructiveOpsAllowed("reboot devices")) return
        scope.launch(Dispatchers.IO) {
            controller.rebootDevice(mode)
                .onSuccess {
                    val label = if (mode.isBlank()) "Rebooting device..." else "Rebooting to $mode..."
                    logEvent("LINK", label)
                    showBanner(label)
                }
                .onFailure { showBanner(it.message ?: "Reboot command failed") }
        }
    }

    fun shutdownDevice() {
        if (!requireDestructiveOpsAllowed("shut down devices")) return
        scope.launch(Dispatchers.IO) {
            controller.shutdownDevice()
                .onSuccess {
                    logEvent("LINK", "Shutting down remote device")
                    showBanner("Shutdown command sent")
                }
                .onFailure { showBanner(it.message ?: "Shutdown command failed") }
        }
    }

    fun loadManagedApps(includeSystem: Boolean = false) {
        if (!hasControlBackend()) return
        scope.launch(Dispatchers.IO) {
            _state.update { it.copy(powerSystem = it.powerSystem.copy(isLoadingApps = true)) }
            controller.fetchManagedApps(includeSystem)
                .onSuccess { apps ->
                    _state.update {
                        it.copy(powerSystem = it.powerSystem.copy(managedApps = apps, isLoadingApps = false))
                    }
                }
                .onFailure { err ->
                    _state.update { it.copy(powerSystem = it.powerSystem.copy(isLoadingApps = false)) }
                    showBanner(err.message ?: "Unable to list installed apps")
                }
        }
    }

    fun launchApp(packageName: String) {
        scope.launch(Dispatchers.IO) {
            controller.launchPackage(packageName)
                .onSuccess { showBanner("Launched $packageName") }
                .onFailure { showBanner(it.message ?: "Could not launch app") }
        }
    }

    suspend fun launchAppSuspending(packageName: String): Result<String> {
        if (!hasControlBackend()) {
            return Result.failure(IllegalStateException("Connect Link peer or local ADB first"))
        }
        return controller.launchPackage(packageName).map { "Launched $packageName" }
    }

    fun forceStopApp(packageName: String) {
        scope.launch(Dispatchers.IO) {
            controller.forceStopPackage(packageName)
                .onSuccess {
                    logEvent("LINK", "Force stopped $packageName")
                    showBanner("Force stopped $packageName")
                    loadRunningServices()
                }
                .onFailure { showBanner(it.message ?: "Force stop failed") }
        }
    }

    fun clearAppData(packageName: String) {
        if (!requireDestructiveOpsAllowed("clear app data")) return
        scope.launch(Dispatchers.IO) {
            controller.clearAppData(packageName)
                .onSuccess {
                    logEvent("LINK", "Cleared app data: $packageName")
                    showBanner("Cleared data for $packageName")
                }
                .onFailure { showBanner(it.message ?: "Clear data failed") }
        }
    }

    fun toggleAppEnabled(packageName: String, currentlyDisabled: Boolean) {
        scope.launch(Dispatchers.IO) {
            val enable = currentlyDisabled
            controller.setAppEnabled(packageName, enable)
                .onSuccess {
                    logEvent("LINK", "${if (enable) "Enabled" else "Disabled"} $packageName")
                    showBanner("${if (enable) "Enabled" else "Disabled"} $packageName")
                    _state.update { cur ->
                        cur.copy(
                            powerSystem = cur.powerSystem.copy(
                                managedApps = cur.powerSystem.managedApps.map { app ->
                                    if (app.packageName == packageName) app.copy(isDisabled = !enable) else app
                                }
                            )
                        )
                    }
                }
                .onFailure { showBanner(it.message ?: "Could not change app state") }
        }
    }

    fun uninstallApp(packageName: String) {
        if (!requireDestructiveOpsAllowed("uninstall apps")) return
        scope.launch(Dispatchers.IO) {
            controller.uninstallPackage(packageName)
                .onSuccess { out ->
                    if (out.contains("Success", ignoreCase = true) || out.isBlank()) {
                        logEvent("LINK", "Uninstalled $packageName")
                        showBanner("Uninstalled $packageName")
                        _state.update { cur ->
                            cur.copy(
                                powerSystem = cur.powerSystem.copy(
                                    managedApps = cur.powerSystem.managedApps.filterNot { it.packageName == packageName }
                                )
                            )
                        }
                    } else {
                        showBanner(out)
                    }
                }
                .onFailure { showBanner(it.message ?: "Uninstall failed") }
        }
    }

    fun loadRunningServices() {
        if (!hasControlBackend()) return
        scope.launch(Dispatchers.IO) {
            _state.update { it.copy(powerSystem = it.powerSystem.copy(isLoadingServices = true)) }
            controller.fetchRunningServices()
                .onSuccess { services ->
                    _state.update {
                        it.copy(powerSystem = it.powerSystem.copy(runningServices = services, isLoadingServices = false))
                    }
                }
                .onFailure { err ->
                    _state.update { it.copy(powerSystem = it.powerSystem.copy(isLoadingServices = false)) }
                    showBanner(err.message ?: "Unable to query running services")
                }
        }
    }

    fun resetOnDisconnect() {
        stopFindDeviceRinging()
        controller.resetTargetMetadata()
        _latestScreenshot.value = null
        if (!hasControlBackend()) {
            _state.value = DeviceLinkState()
        } else {
            _state.update {
                it.copy(
                    targetPrivilegedShell = controller.hasPrivilegedShell(),
                    targetSdkInt = if (transportRouter.state.value.isControllingLocalDevice) Build.VERSION.SDK_INT else 0
                )
            }
        }
    }

    fun release() {
        findDeviceJob?.cancel()
        findDeviceJob = null
        sleepTimerJob?.cancel()
        sleepTimerJob = null
    }
}

internal data class SyncOutcomeSummary(
    val allSucceeded: Boolean,
    val isPartial: Boolean,
    val summaryText: String,
    val errorText: String?
)

internal fun summarizeSyncOutcomes(results: List<Pair<String, Result<*>>>): SyncOutcomeSummary {
    if (results.isEmpty()) {
        return SyncOutcomeSummary(
            allSucceeded = false,
            isPartial = false,
            summaryText = "Sync failed",
            errorText = "No sync targets"
        )
    }
    val okCount = results.count { it.second.isSuccess }
    val failed = results.filter { it.second.isFailure }
    return when {
        okCount == results.size -> SyncOutcomeSummary(
            allSucceeded = true,
            isPartial = false,
            summaryText = "Synced ($okCount/${results.size})",
            errorText = null
        )
        okCount > 0 -> {
            val failedNames = failed.joinToString(", ") { it.first }
            val msg = "Partial sync ($okCount/${results.size}): $failedNames failed"
            SyncOutcomeSummary(
                allSucceeded = false,
                isPartial = true,
                summaryText = msg,
                errorText = msg
            )
        }
        else -> {
            val err = failed.firstNotNullOfOrNull { it.second.exceptionOrNull()?.message } ?: "Sync failed"
            SyncOutcomeSummary(
                allSucceeded = false,
                isPartial = false,
                summaryText = "Sync failed",
                errorText = err
            )
        }
    }
}
