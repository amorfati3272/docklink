package com.example.ui

import com.example.core.adb.AdbTcpClient
import com.example.core.link.AudioOutputRoute
import com.example.core.link.DarkModeState
import com.example.core.link.DeviceLinkController
import com.example.core.link.DeviceLinkState
import com.example.core.link.DndMode
import com.example.core.link.ForcedOrientation
import com.example.core.link.LinkCategory
import com.example.core.link.RingerMode
import com.example.core.link.VolumeStreamType
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportRouter
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.data.DockPreferences
import com.example.data.local.TargetDeviceEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * ViewModel delegate owning remote device Link controls (Sound & Media, Display, Power & System)
 * backed by Nearby Connections, Tailscale Mesh, Wi-Fi + mDNS, BT RFCOMM, Wear Data Layer, and Wireless ADB.
 */
class DeviceLinkDelegate(
    private val scope: CoroutineScope,
    private val adbClient: AdbTcpClient,
    val transportRouter: LinkTransportRouter,
    private val preferences: DockPreferences,
    private val displayRecovery: DisplayRecoveryManager,
    private val logEvent: (category: String, message: String) -> Unit,
    private val showBanner: (String) -> Unit
) {
    private val controller = DeviceLinkController(adbClient, transportRouter)

    private val _state = MutableStateFlow(DeviceLinkState())
    val state: StateFlow<DeviceLinkState> = _state.asStateFlow()

    val transportState: StateFlow<LinkTransportState> = transportRouter.state

    private var findDeviceJob: Job? = null
    private var savedRingerBeforeFind: RingerMode? = null
    private var savedNotifVolBeforeFind: Int? = null
    private var savedMediaVolBeforeFind: Int? = null

    fun selectTransport(type: LinkTransportType) {
        transportRouter.selectTransport(type)
        scope.launch(Dispatchers.IO) {
            preferences.setLastLinkTransportId(type.id)
        }
        logEvent("LINK", "Transport mode -> ${type.title}")
    }

    fun cycleTransport(): LinkTransportType {
        val next = transportRouter.cycleTransport()
        scope.launch(Dispatchers.IO) {
            preferences.setLastLinkTransportId(next.id)
        }
        logEvent("LINK", "Cycled Link transport -> ${next.title}")
        return next
    }

    fun setHostServerEnabled(enabled: Boolean) {
        transportRouter.setHostServerEnabled(enabled)
        logEvent("LINK", if (enabled) "Peer listener enabled (mDNS/Nearby/RFCOMM/Wear)" else "Peer listener paused")
    }

    fun updateCachedTargets(
        savedDevices: List<TargetDeviceEntity>,
        extraTailscalePeers: List<Pair<String, String>> = emptyList()
    ) {
        transportRouter.updateCachedTargets(savedDevices, extraTailscalePeers)
    }

    fun scanPeers(
        savedDevices: List<TargetDeviceEntity>,
        extraTailscalePeers: List<Pair<String, String>> = emptyList()
    ) {
        transportRouter.scanForPeers(savedDevices, extraTailscalePeers)
    }

    fun connectPeer(peer: DiscoveredLinkPeer) {
        scope.launch(Dispatchers.IO) {
            transportRouter.connectPeer(peer)
                .onSuccess {
                    logEvent("LINK", "Linked to ${peer.name} via ${peer.transport.title}")
                    showBanner("Linked ${peer.name} (${peer.transport.shortLabel})")
                    refreshCategory(LinkCategory.SOUND_MEDIA, force = true)
                }
                .onFailure { err ->
                    showBanner(err.message ?: "Could not connect to ${peer.name}")
                }
        }
    }

    fun connectManualTailscale(host: String, label: String = "") {
        scope.launch(Dispatchers.IO) {
            transportRouter.connectManualTailscalePeer(host, label)
                .onSuccess {
                    logEvent("LINK", "Tailscale P2P linked to $host")
                    showBanner("Tailscale linked: ${label.ifBlank { host }}")
                    refreshCategory(LinkCategory.SOUND_MEDIA, force = true)
                }
                .onFailure { err ->
                    showBanner(err.message ?: "Tailscale peer $host did not respond on DockLink Link port")
                }
        }
    }

    fun disconnectDirectPeer() {
        transportRouter.disconnectDirectPeersOnly()
        resetOnDisconnect()
    }

    fun onTransportPermissionsUpdated() {
        transportRouter.refreshAvailability()
        if (transportRouter.state.value.hostServerRunning) {
            transportRouter.setHostServerEnabled(true)
        }
    }

    fun refreshCategory(category: LinkCategory, force: Boolean = false) {
        if (!transportRouter.isAnyLinkConnected()) {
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
            }
            _state.update { cur ->
                cur.copy(
                    isRefreshing = false,
                    lastSyncedAtMs = if (result.isSuccess) System.currentTimeMillis() else cur.lastSyncedAtMs,
                    lastError = result.exceptionOrNull()?.message
                )
            }
        }
    }

    fun refreshAll() {
        if (!transportRouter.isAnyLinkConnected()) return
        scope.launch(Dispatchers.IO) {
            _state.update { it.copy(isRefreshing = true, lastError = null) }
            controller.fetchSoundMediaState(_state.value.soundMedia).onSuccess { sm ->
                _state.update { it.copy(soundMedia = sm.copy(isFindingDevice = it.soundMedia.isFindingDevice)) }
            }
            controller.fetchDisplayState(_state.value.display).onSuccess { disp ->
                _state.update { it.copy(display = disp) }
            }
            controller.fetchPowerSystemState(_state.value.powerSystem).onSuccess { pwr ->
                _state.update { it.copy(powerSystem = pwr) }
            }
            _state.update { it.copy(isRefreshing = false, lastSyncedAtMs = System.currentTimeMillis()) }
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
        }
    }

    fun setRingerMode(mode: RingerMode) {
        _state.update { it.copy(soundMedia = it.soundMedia.copy(ringerMode = mode)) }
        scope.launch(Dispatchers.IO) {
            controller.setRingerMode(mode)
                .onSuccess { logEvent("LINK", "Ringer mode -> ${mode.label}") }
                .onFailure { showBanner(it.message ?: "Failed to change ringer mode") }
        }
    }

    fun setDndMode(mode: DndMode) {
        _state.update { it.copy(soundMedia = it.soundMedia.copy(dndMode = mode)) }
        scope.launch(Dispatchers.IO) {
            controller.setDndMode(mode)
                .onSuccess { logEvent("LINK", "Do Not Disturb -> ${mode.label}") }
                .onFailure { showBanner(it.message ?: "Failed to update Do Not Disturb") }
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
        val clamped = targetMs.coerceIn(0L, media.durationMs.coerceAtLeast(targetMs))
        val delta = clamped - media.positionMs
        _state.update { cur ->
            cur.copy(
                soundMedia = cur.soundMedia.copy(
                    activeMedia = cur.soundMedia.activeMedia.copy(positionMs = clamped)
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
        val next = !media.shuffleEnabled
        _state.update { cur ->
            cur.copy(soundMedia = cur.soundMedia.copy(activeMedia = media.copy(shuffleEnabled = next)))
        }
        scope.launch(Dispatchers.IO) {
            controller.toggleShuffle(media.packageName)
            logEvent("LINK", "Media shuffle -> ${if (next) "ON" else "OFF"}")
        }
    }

    fun cycleRepeat() {
        val media = _state.value.soundMedia.activeMedia
        val next = (media.repeatMode + 1) % 3
        _state.update { cur ->
            cur.copy(soundMedia = cur.soundMedia.copy(activeMedia = media.copy(repeatMode = next)))
        }
        scope.launch(Dispatchers.IO) {
            controller.cycleRepeat(media.packageName)
            logEvent("LINK", "Media repeat -> ${when (next) { 1 -> "One"; 2 -> "All"; else -> "Off" }}")
        }
    }

    fun selectMediaApp(packageName: String) {
        scope.launch(Dispatchers.IO) {
            controller.selectMediaApp(packageName)
                .onSuccess {
                    logEvent("LINK", "Switched media app -> $packageName")
                    delay(600L)
                    controller.fetchSoundMediaState(_state.value.soundMedia).onSuccess { sm ->
                        _state.update { it.copy(soundMedia = sm.copy(isFindingDevice = it.soundMedia.isFindingDevice)) }
                    }
                }
                .onFailure { showBanner(it.message ?: "Could not launch media app") }
        }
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

    fun setBrightness(value: Int) {
        val clamped = value.coerceIn(1, 255)
        _state.update { it.copy(display = it.display.copy(brightness = clamped, autoBrightness = false)) }
        scope.launch(Dispatchers.IO) {
            controller.setBrightness(clamped)
        }
    }

    fun setAutoBrightness(enabled: Boolean) {
        _state.update { it.copy(display = it.display.copy(autoBrightness = enabled)) }
        scope.launch(Dispatchers.IO) {
            controller.setAutoBrightness(enabled)
            logEvent("LINK", "Auto-brightness -> ${if (enabled) "ON" else "OFF"}")
        }
    }

    fun setScreenTimeout(timeoutMs: Long) {
        _state.update { it.copy(display = it.display.copy(screenTimeoutMs = timeoutMs)) }
        scope.launch(Dispatchers.IO) {
            controller.setScreenTimeout(timeoutMs)
            logEvent("LINK", "Screen timeout -> ${timeoutMs / 1000}s")
        }
    }

    fun setAutoRotation(enabled: Boolean) {
        _state.update { it.copy(display = it.display.copy(autoRotation = enabled)) }
        scope.launch(Dispatchers.IO) {
            controller.setAutoRotation(enabled)
            logEvent("LINK", "Auto-rotation -> ${if (enabled) "ON" else "OFF"}")
        }
    }

    fun setForcedOrientation(orientation: ForcedOrientation) {
        _state.update {
            it.copy(display = it.display.copy(autoRotation = false, forcedOrientation = orientation))
        }
        scope.launch(Dispatchers.IO) {
            controller.setForcedOrientation(orientation)
            logEvent("LINK", "Forced orientation -> ${orientation.label}")
        }
    }

    fun setDarkMode(mode: DarkModeState) {
        _state.update { it.copy(display = it.display.copy(darkMode = mode)) }
        scope.launch(Dispatchers.IO) {
            controller.setDarkMode(mode)
            logEvent("LINK", "Dark mode -> ${mode.label}")
        }
    }

    fun setNightLight(enabled: Boolean) {
        _state.update { it.copy(display = it.display.copy(nightLightEnabled = enabled)) }
        scope.launch(Dispatchers.IO) {
            controller.setNightLight(enabled)
            logEvent("LINK", "Night light -> ${if (enabled) "ON" else "OFF"}")
        }
    }

    fun setResolution(resolution: String?) {
        scope.launch(Dispatchers.IO) {
            if (!resolution.isNullOrBlank()) {
                displayRecovery.markDisplayDirtyBeforeModification(adbClient.connectedEndpoint.value)
            }
            controller.setResolution(resolution)
                .onSuccess {
                    logEvent("LINK", "Display resolution -> ${resolution ?: "Physical default"}")
                    showBanner(if (resolution != null) "Resolution set to $resolution" else "Resolution reset to default")
                    refreshCategory(LinkCategory.DISPLAY, force = true)
                }
                .onFailure { showBanner(it.message ?: "Could not set resolution") }
        }
    }

    fun setDensity(dpi: Int?) {
        scope.launch(Dispatchers.IO) {
            if (dpi != null) {
                displayRecovery.markDisplayDirtyBeforeModification(adbClient.connectedEndpoint.value)
            }
            controller.setDensity(dpi)
                .onSuccess {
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
            logEvent("LINK", if (wake) "Woke remote display" else "Put remote display to sleep")
        }
    }

    fun setKeepScreenAwake(enabled: Boolean) {
        _state.update { it.copy(display = it.display.copy(keepScreenAwake = enabled)) }
        scope.launch(Dispatchers.IO) {
            controller.setKeepScreenAwake(enabled)
            logEvent("LINK", "Keep screen awake -> ${if (enabled) "ON" else "OFF"}")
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
            logEvent("LINK", "Extra dim -> ${if (enabled) "ON" else "OFF"}")
        }
    }

    fun setAlwaysOnDisplay(enabled: Boolean) {
        _state.update { it.copy(display = it.display.copy(aodEnabled = enabled)) }
        scope.launch(Dispatchers.IO) {
            controller.setAlwaysOnDisplay(enabled)
            logEvent("LINK", "Always-on display -> ${if (enabled) "ON" else "OFF"}")
        }
    }

    // --- Power & System Actions ---

    fun setBatterySaver(enabled: Boolean) {
        _state.update { it.copy(powerSystem = it.powerSystem.copy(batterySaverEnabled = enabled)) }
        scope.launch(Dispatchers.IO) {
            controller.setBatterySaver(enabled)
                .onSuccess { logEvent("LINK", "Battery saver -> ${if (enabled) "ON" else "OFF"}") }
                .onFailure { showBanner(it.message ?: "Could not toggle Battery Saver") }
        }
    }

    fun rebootDevice(mode: String = "") {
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
        if (!transportRouter.isAnyLinkConnected()) return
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
        if (!transportRouter.isAnyLinkConnected()) return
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
        if (!transportRouter.isAnyLinkConnected()) {
            _state.value = DeviceLinkState()
        }
    }

    fun release() {
        findDeviceJob?.cancel()
        findDeviceJob = null
    }
}
