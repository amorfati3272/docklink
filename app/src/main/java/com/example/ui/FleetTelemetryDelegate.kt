package com.example.ui

import android.os.Build
import com.example.DockLinkApplication
import com.example.core.adb.AdbTcpClient
import com.example.core.link.DOCKLINK_TELEMETRY_INTERVAL_MS
import com.example.core.link.DockLinkPeerTelemetryPoller
import com.example.core.link.LocalTelemetryCollector
import com.example.core.link.PeerDeviceTelemetry
import com.example.core.link.TelemetryPollTarget
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.DeviceRole
import com.example.core.model.SavedDeviceProfile
import com.example.data.DockPreferences
import com.example.data.DockSettings
import com.example.data.local.TargetDeviceEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Coordinates Fleet Small-Info Telemetry collection, peer HTTP/ADB telemetry polling,
 * peer telemetry permissions, and saving discovered DockLink peers into Unified Device Profiles.
 */
internal class FleetTelemetryDelegate(
    app: DockLinkApplication,
    private val scope: CoroutineScope,
    private val preferences: DockPreferences,
    private val adbClient: AdbTcpClient,
    private val deviceLink: DeviceLinkDelegate,
    private val uiState: MutableStateFlow<DockUiState>,
    private val settingsProvider: () -> DockSettings,
    private val savedDevicesProvider: () -> List<TargetDeviceEntity>,
    private val logEvent: (category: String, message: String) -> Unit,
    private val showBanner: (String) -> Unit
) {
    private val localTelemetryCollector = LocalTelemetryCollector(app)
    private val peerTelemetryPoller = DockLinkPeerTelemetryPoller()

    fun startPeriodicSync() {
        scope.launch(Dispatchers.IO) {
            val cached = PeerDeviceTelemetry.decodeMap(
                settingsProvider().cachedPeerTelemetryRaw
            )
            if (cached.isNotEmpty()) {
                uiState.update { it.copy(peerTelemetryMap = cached) }
            }
            collectAndStoreLocalTelemetry()
            delay(1_200L)
            refreshAllPeerTelemetry(silent = true)
            var lastSyncAtMs = System.currentTimeMillis()
            while (isActive) {
                delay(15_000L)
                val cfg = settingsProvider()
                val intervalMs = cfg.backgroundTelemetryIntervalMinutes.coerceIn(1, 60) * 60_000L
                val now = System.currentTimeMillis()
                if (cfg.backgroundTelemetryEnabled && now - lastSyncAtMs >= intervalMs) {
                    lastSyncAtMs = now
                    collectAndStoreLocalTelemetry()
                    refreshAllPeerTelemetry(silent = true)
                }
            }
        }
    }

    fun setPeerTelemetryPermission(deviceKey: String, allowed: Boolean) {
        val cleanKey = deviceKey.trim()
        if (cleanKey.isBlank()) return
        scope.launch(Dispatchers.IO) {
            val cur = settingsProvider()
            val updatedRevoked = if (allowed) {
                cur.revokedTelemetryPeerIds - cleanKey
            } else {
                cur.revokedTelemetryPeerIds + cleanKey
            }
            preferences.setRevokedTelemetryPeerIds(updatedRevoked)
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
            uiState.update { state ->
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

    fun setPeerClipboardPermission(deviceKey: String, allowed: Boolean) {
        val cleanKey = deviceKey.trim()
        if (cleanKey.isBlank()) return
        scope.launch(Dispatchers.IO) {
            val cur = settingsProvider()
            val profile = cur.savedDeviceProfiles.firstOrNull {
                it.profileId == cleanKey ||
                    it.adbHost.equals(cleanKey, ignoreCase = true) ||
                    it.tailscaleHost.equals(cleanKey, ignoreCase = true)
            }
            if (profile != null) {
                preferences.updateSavedDeviceProfile(profile.profileId) {
                    it.copy(clipboardPermissionGranted = allowed, updatedAtMs = System.currentTimeMillis())
                }
                val label = profile.effectiveDisplayName()
                logEvent(
                    "LINK",
                    if (allowed) "Allowed clipboard copy/paste for $label" else "Revoked clipboard copy/paste for $label"
                )
                showBanner(
                    if (allowed) "Clipboard allowed for $label" else "Clipboard revoked for $label"
                )
            }
        }
    }

    fun isClipboardAllowedForDevice(
        connectedPeer: com.example.core.link.transports.DiscoveredLinkPeer?,
        connectedEndpoint: String?,
        isControllingLocalDevice: Boolean
    ): Boolean {
        if (isControllingLocalDevice) return true
        val profiles = settingsProvider().savedDeviceProfiles
        val matched = when {
            connectedPeer != null -> DeviceProfileMatcher.findForLinkPeer(
                profiles = profiles,
                peerName = connectedPeer.name,
                address = connectedPeer.address,
                transportId = connectedPeer.transport.id
            )
            !connectedEndpoint.isNullOrBlank() -> {
                val host = connectedEndpoint.substringBefore(":").trim()
                val port = connectedEndpoint.substringAfter(":", "5555").toIntOrNull() ?: 5555
                DeviceProfileMatcher.findForAdb(
                    profiles = profiles,
                    host = host,
                    port = port
                )
            }
            else -> null
        }
        return matched?.clipboardPermissionGranted ?: true
    }

    fun maybePromptTelemetryPermission(profile: SavedDeviceProfile) {
        if (profile.telemetryPermissionAsked) return
        uiState.update { state ->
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
        val prompt = uiState.value.pendingTelemetryPermissionPrompt ?: return
        uiState.update { it.copy(pendingTelemetryPermissionPrompt = null) }
        scope.launch(Dispatchers.IO) {
            preferences.updateSavedDeviceProfile(prompt.profileId) {
                it.copy(
                    telemetryPermissionGranted = allowed,
                    telemetryPermissionAsked = true,
                    updatedAtMs = System.currentTimeMillis()
                )
            }
            val cur = settingsProvider()
            val updatedRevoked = if (allowed) {
                cur.revokedTelemetryPeerIds - prompt.profileId
            } else {
                cur.revokedTelemetryPeerIds + prompt.profileId
            }
            preferences.setRevokedTelemetryPeerIds(updatedRevoked)
            uiState.update { state ->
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

    fun isTelemetryRequesterAllowed(requesterId: String, clientIp: String): Boolean {
        val cur = settingsProvider()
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

    fun collectAndStoreLocalTelemetry(): PeerDeviceTelemetry {
        val key = "local_${Build.MODEL.orEmpty().lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_")}"
        val snap = localTelemetryCollector.collect(
            localDeviceKey = key,
            localDisplayName = Build.MODEL.orEmpty().ifBlank { "This Device" }
        )
        uiState.update { it.copy(localDeviceTelemetry = snap) }
        return snap
    }

    fun refreshAllPeerTelemetry(silent: Boolean = false) {
        if (uiState.value.isRefreshingPeerTelemetry) return
        scope.launch(Dispatchers.IO) {
            uiState.update { it.copy(isRefreshingPeerTelemetry = true) }
            try {
                val local = collectAndStoreLocalTelemetry()
                val curSettings = settingsProvider()
                val currentMap = uiState.value.peerTelemetryMap
                val targetsByKey = linkedMapOf<String, TelemetryPollTarget>()
                val pin = curSettings.watchHubPin.ifBlank { curSettings.webHubPin }

                curSettings.savedDeviceProfiles.forEach { profile ->
                    val host = profile.adbHost.ifBlank { profile.tailscaleHost }.trim()
                    if (host.isNotBlank()) {
                        targetsByKey[profile.profileId] = TelemetryPollTarget(
                            deviceKey = profile.profileId,
                            name = profile.effectiveDisplayName(),
                            role = profile.role,
                            host = host,
                            port = profile.webHubPort.coerceIn(1024, 65535),
                            accessPin = pin,
                            fallbackCached = currentMap[profile.profileId] ?: profile.takeIf { it.hasCachedTelemetry }?.let {
                                PeerDeviceTelemetry(
                                    deviceKey = it.profileId,
                                    deviceName = it.effectiveDisplayName(),
                                    deviceModel = it.hardwareModel,
                                    role = it.role,
                                    endpoint = "$host:${it.webHubPort}",
                                    batteryPercent = if (it.role == DeviceRole.TV) -1 else it.lastBatteryPercent,
                                    isCharging = if (it.role == DeviceRole.TV) false else it.lastIsCharging,
                                    batteryTempC = if (it.role == DeviceRole.TV) null else it.lastBatteryTempC,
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

                savedDevicesProvider().forEach { dev ->
                    val host = dev.host.trim()
                    if (host.isNotBlank() && targetsByKey.values.none { it.host.equals(host, ignoreCase = true) }) {
                        val key = "adb_${host}"
                        targetsByKey[key] = TelemetryPollTarget(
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
                        targetsByKey[key] = TelemetryPollTarget(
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

                val activeAdbHost = adbClient.connectedEndpoint.value?.substringBefore(":")?.trim().orEmpty()
                val activeAdbTele = uiState.value.deviceTelemetry
                if (activeAdbHost.isNotBlank() && (activeAdbTele.isTv || activeAdbTele.batteryLevel in 0..100)) {
                    val matchKey = merged.entries.firstOrNull {
                        it.value.ipAddress.equals(activeAdbHost, ignoreCase = true) ||
                            it.value.endpoint.startsWith("$activeAdbHost:")
                    }?.key ?: "adb_$activeAdbHost"
                    val existing = merged[matchKey]
                    if (existing == null || !existing.isOnline) {
                        val isTvAdb = activeAdbTele.isTv || existing?.role == DeviceRole.TV
                        merged[matchKey] = PeerDeviceTelemetry(
                            deviceKey = matchKey,
                            deviceName = existing?.deviceName ?: activeAdbTele.model.ifBlank { activeAdbHost },
                            deviceModel = activeAdbTele.model,
                            role = existing?.role ?: if (isTvAdb) DeviceRole.TV else DeviceRole.infer(name = activeAdbTele.model),
                            endpoint = adbClient.connectedEndpoint.value ?: activeAdbHost,
                            batteryPercent = if (isTvAdb) -1 else activeAdbTele.batteryLevel,
                            isCharging = if (isTvAdb) false else activeAdbTele.isCharging,
                            batteryTempC = if (isTvAdb) null else activeAdbTele.tempC,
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

                uiState.update {
                    it.copy(
                        peerTelemetryMap = merged,
                        lastFleetTelemetryRefreshMs = now
                    )
                }
                preferences.setCachedPeerTelemetryRaw(PeerDeviceTelemetry.encodeMap(merged))

                merged.values.forEach { snap ->
                    val profile = curSettings.savedDeviceProfiles.firstOrNull {
                        it.profileId == snap.deviceKey ||
                            (snap.ipAddress.isNotBlank() && (it.adbHost == snap.ipAddress || it.tailscaleHost == snap.ipAddress))
                    }
                    if (profile != null && snap.updatedAtMs > 0L) {
                        val isTvSnap = profile.role == DeviceRole.TV || snap.role == DeviceRole.TV
                        preferences.updateSavedDeviceProfile(profile.profileId) {
                            it.copy(
                                isDockLinkPeer = it.isDockLinkPeer || snap.source == "http",
                                lastBatteryPercent = if (isTvSnap) -1 else if (snap.batteryPercent in 0..100) snap.batteryPercent else it.lastBatteryPercent,
                                lastIsCharging = if (isTvSnap) false else if (snap.batteryPercent in 0..100) snap.isCharging else it.lastIsCharging,
                                lastBatteryTempC = if (isTvSnap) null else (snap.batteryTempC ?: it.lastBatteryTempC),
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
                uiState.update { it.copy(isRefreshingPeerTelemetry = false) }
            }
        }
    }

    fun saveDockLinkPeerAsProfile(telemetry: PeerDeviceTelemetry) {
        scope.launch(Dispatchers.IO) {
            val host = telemetry.ipAddress.ifBlank { telemetry.endpoint.substringBefore(":") }.trim()
            val port = telemetry.endpoint.substringAfter(":", "").toIntOrNull() ?: settingsProvider().webHubPort
            val existing = DeviceProfileMatcher.findForLinkPeer(
                profiles = settingsProvider().savedDeviceProfiles,
                peerName = telemetry.deviceName,
                address = telemetry.endpoint.ifBlank { host },
                transportId = "wifi_mdns",
                hardwareModel = telemetry.deviceModel
            )
            val profileId = existing?.profileId ?: "dl_${telemetry.deviceKey.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
                val isTvTele = telemetry.role == DeviceRole.TV || existing?.role == DeviceRole.TV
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
                lastBatteryPercent = if (isTvTele) -1 else if (telemetry.batteryPercent in 0..100) telemetry.batteryPercent else (existing?.lastBatteryPercent ?: -1),
                lastIsCharging = if (isTvTele) false else telemetry.isCharging,
                lastBatteryTempC = if (isTvTele) null else (telemetry.batteryTempC ?: existing?.lastBatteryTempC),
                lastNetworkType = telemetry.networkType.ifBlank { existing?.lastNetworkType.orEmpty() },
                lastWifiSpeedMbps = telemetry.wifiSpeedMbps ?: existing?.lastWifiSpeedMbps,
                lastAndroidVersion = telemetry.androidVersion.ifBlank { existing?.lastAndroidVersion.orEmpty() },
                lastTelemetryAtMs = telemetry.updatedAtMs,
                lastSeenAtMs = System.currentTimeMillis(),
                updatedAtMs = System.currentTimeMillis()
            )
            preferences.upsertSavedDeviceProfile(profile)
            showBanner("Saved ${telemetry.deviceName} to Devices")
        }
    }
}
