package com.example.ui

import com.example.core.hid.HidControllerProfile
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportType
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.DeviceRole
import com.example.core.model.DeviceStreamProfile
import com.example.core.model.DeviceTelemetry
import com.example.core.model.SavedDeviceProfile
import com.example.core.model.StreamConfig
import com.example.data.DockPreferences
import com.example.data.DockRepository
import com.example.data.DockSettings
import com.example.data.local.TargetDeviceEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.util.Locale

/**
 * Coordinates physical device recognition and automatic per-device profile persistence across
 * Wireless ADB, Scrcpy Streaming, Bluetooth HID Controller hosts, and DeviceLink P2P peers.
 */
class DeviceProfileCoordinator(
    private val preferences: DockPreferences,
    private val repository: DockRepository,
    private val bondedBtHostsProvider: () -> List<Pair<String, String>> = { emptyList() },
    private val logEvent: (category: String, message: String) -> Unit
) {
    private val _activeAdbProfileId = MutableStateFlow<String?>(null)
    val activeAdbProfileId: StateFlow<String?> = _activeAdbProfileId.asStateFlow()

    private val _activeHidProfileId = MutableStateFlow<String?>(null)
    val activeHidProfileId: StateFlow<String?> = _activeHidProfileId.asStateFlow()

    private val _activeLinkProfileId = MutableStateFlow<String?>(null)
    val activeLinkProfileId: StateFlow<String?> = _activeLinkProfileId.asStateFlow()

    private fun resolveMatchedBtHost(vararg hints: String): Pair<String, String>? {
        val bonded = bondedBtHostsProvider().filter { (btName, mac) ->
            btName.isNotBlank() && !btName.equals(mac, ignoreCase = true)
        }
        if (bonded.isEmpty()) return null
        val normalizedHints = hints
            .map { DeviceProfileMatcher.normalizeDeviceName(it) }
            .filter { it.length >= 2 && it != "android device" && it != "wi fi adb" }
            .distinct()
        if (normalizedHints.isEmpty()) return null

        bonded.firstOrNull { (btName, _) ->
            val normBt = DeviceProfileMatcher.normalizeDeviceName(btName)
            normBt.isNotBlank() && normalizedHints.any { it == normBt }
        }?.let { return it }

        val longHints = normalizedHints.filter { it.length >= 4 }
        if (longHints.isNotEmpty()) {
            val matches = bonded.filter { (btName, _) ->
                val normBt = DeviceProfileMatcher.normalizeDeviceName(btName)
                normBt.length >= 4 && longHints.any { hint -> normBt.contains(hint) || hint.contains(normBt) }
            }
            if (matches.size == 1) return matches.first()
        }
        return null
    }

    suspend fun onAdbDeviceConnected(
        device: TargetDeviceEntity,
        telemetry: DeviceTelemetry,
        currentConfig: StreamConfig
    ): Pair<SavedDeviceProfile, StreamConfig?> {
        val currentSettings = preferences.settingsFlow.first()
        val profiles = currentSettings.savedDeviceProfiles
        val fullModel = listOf(telemetry.manufacturer, telemetry.model)
            .filter { it.isNotBlank() && !it.equals("Unknown", ignoreCase = true) }
            .joinToString(" ")
            .trim()
        val cleanModel = if (fullModel.equals("Android Device", ignoreCase = true)) "" else fullModel
        val epKey = "${device.host}:${device.adbPort}"
        val now = System.currentTimeMillis()

        val matched = DeviceProfileMatcher.findForAdb(
            profiles = profiles,
            hardwareId = telemetry.hardwareId,
            hardwareModel = cleanModel,
            host = device.host,
            port = device.adbPort,
            adbTargetId = device.id,
            friendlyName = device.name
        )

        val stableId = matched?.profileId ?: DeviceProfileMatcher.makeAdbProfileId(
            hardwareId = telemetry.hardwareId,
            adbTargetId = device.id,
            host = device.host,
            port = device.adbPort
        )
        val btMatch = resolveMatchedBtHost(
            matched?.btName.orEmpty(),
            device.name,
            cleanModel
        )
        val resolvedBtName = matched?.btName?.takeIf { it.isNotBlank() }
            ?: btMatch?.first.orEmpty()
        val resolvedBtMac = matched?.btMacAddress?.takeIf { it.isNotBlank() }
            ?: btMatch?.second.orEmpty()

        val resolvedName = when {
            matched?.isCustomNamed == true && matched.displayName.isNotBlank() ->
                matched.displayName
            resolvedBtName.isNotBlank() ->
                resolvedBtName
            matched != null && matched.displayName.isNotBlank() && matched.displayName != device.host ->
                matched.displayName
            device.name.isNotBlank() && device.name != device.host ->
                device.name
            cleanModel.isNotBlank() -> cleanModel
            else -> device.name.ifBlank { device.host }
        }
        val inferredRole = DeviceRole.infer(
            name = resolvedName,
            model = cleanModel,
            isWear = telemetry.isWatch,
            isTvFeature = telemetry.isTv,
            isWatchFeature = telemetry.isWatch,
            isTabletFeature = telemetry.isTablet
        )
        val resolvedRole = if (matched != null && matched.role != DeviceRole.OTHER) {
            matched.role
        } else {
            inferredRole
        }

        // Preserve any legacy per-endpoint profile from before unified SavedDeviceProfile existed
        val legacyStream = currentSettings.deviceStreamProfiles[epKey]
        val legacyModes = currentSettings.modeStreamProfiles
            .filterKeys { it.startsWith("$epKey#") }
            .mapKeys { it.key.substringAfter('#') }

        val updated = (matched ?: SavedDeviceProfile(
            profileId = stableId,
            displayName = resolvedName
        )).copy(
            displayName = resolvedName,
            hardwareModel = cleanModel.ifBlank { matched?.hardwareModel.orEmpty() },
            hardwareId = telemetry.hardwareId.ifBlank { matched?.hardwareId.orEmpty() },
            role = resolvedRole,
            adbHost = device.host,
            adbPort = device.adbPort,
            scrcpyPort = device.scrcpyPort,
            adbTargetId = if (device.id > 0L) device.id else (matched?.adbTargetId ?: 0L),
            btMacAddress = resolvedBtMac,
            btName = resolvedBtName,
            tailscaleHost = if (device.isTailscale) device.host else (matched?.tailscaleHost.orEmpty()),
            legacyEndpointKeys = (matched?.legacyEndpointKeys ?: emptySet()) + epKey,
            streamProfile = matched?.streamProfile ?: legacyStream,
            modeStreamProfiles = legacyModes + (matched?.modeStreamProfiles ?: emptyMap()),
            lastSeenAtMs = now
        )

        preferences.upsertSavedDeviceProfile(updated)
        if (device.id > 0L && resolvedName.isNotBlank() && resolvedName != device.name && matched?.isCustomNamed != true) {
            runCatching { repository.renameDevice(device.id, resolvedName) }
        }
        _activeAdbProfileId.value = updated.profileId

        // Keep legacy device stream profile synced to the new endpoint key if IP/port rotated
        val savedStream = updated.streamProfile
        if (savedStream != null && currentSettings.deviceStreamProfiles[epKey] == null) {
            preferences.saveDeviceStreamProfile(epKey, savedStream)
        }
        val restoredConfig = savedStream?.applyTo(currentConfig)
        logEvent(
            "PROFILE",
            if (matched != null) {
                "Recognized ${updated.displayName} (${updated.role.shortBadge})"
            } else {
                "Created device profile for ${updated.displayName} (${updated.role.shortBadge})"
            }
        )
        return updated to restoredConfig
    }

    suspend fun onStreamConfigChanged(
        config: StreamConfig,
        endpointKey: String?
    ) {
        val profileId = _activeAdbProfileId.value ?: return
        val snapshot = DeviceStreamProfile.fromConfig(config)
        preferences.updateSavedDeviceProfile(profileId) { existing ->
            val nextLegacy = if (!endpointKey.isNullOrBlank()) {
                existing.legacyEndpointKeys + endpointKey
            } else {
                existing.legacyEndpointKeys
            }
            existing.copy(
                streamProfile = snapshot,
                modeStreamProfiles = existing.modeStreamProfiles + (config.mode.id to snapshot),
                legacyEndpointKeys = nextLegacy,
                lastSeenAtMs = System.currentTimeMillis()
            )
        }
    }

    fun onAdbDisconnected() {
        _activeAdbProfileId.value = null
    }

    /**
     * Immediately mirrors a saved/imported Room ADB target into the unified Saved Devices list
     * so users see and can connect every ADB target directly from Saved Devices.
     */
    suspend fun onAdbTargetSaved(device: TargetDeviceEntity): SavedDeviceProfile {
        val currentSettings = preferences.settingsFlow.first()
        val profiles = currentSettings.savedDeviceProfiles
        val epKey = "${device.host}:${device.adbPort}"
        val matched = DeviceProfileMatcher.findForAdb(
            profiles = profiles,
            host = device.host,
            port = device.adbPort,
            adbTargetId = device.id,
            friendlyName = device.name
        )
        val stableId = matched?.profileId ?: DeviceProfileMatcher.makeAdbProfileId(
            hardwareId = "",
            adbTargetId = device.id,
            host = device.host,
            port = device.adbPort
        )
        val btMatch = resolveMatchedBtHost(
            matched?.btName.orEmpty(),
            device.name,
            matched?.hardwareModel.orEmpty()
        )
        val resolvedBtName = matched?.btName?.takeIf { it.isNotBlank() }
            ?: btMatch?.first.orEmpty()
        val resolvedBtMac = matched?.btMacAddress?.takeIf { it.isNotBlank() }
            ?: btMatch?.second.orEmpty()
        val rawDeviceName = device.name.trim()
        val isGenericOrIpName = rawDeviceName.isBlank() ||
            rawDeviceName == device.host ||
            rawDeviceName.startsWith("adb-", ignoreCase = true) ||
            rawDeviceName.equals("Wi-Fi ADB", ignoreCase = true)
        val resolvedName = when {
            matched?.isCustomNamed == true && matched.displayName.isNotBlank() -> matched.displayName
            resolvedBtName.isNotBlank() && (matched?.isCustomNamed != true) -> resolvedBtName
            rawDeviceName.isNotBlank() && !isGenericOrIpName -> rawDeviceName
            matched != null && matched.displayName.isNotBlank() -> matched.displayName
            else -> rawDeviceName.ifBlank { device.host }
        }
        val inferredRole = DeviceRole.infer(
            name = resolvedName,
            model = matched?.hardwareModel.orEmpty(),
            isWear = false
        )
        val resolvedRole = if (matched != null && matched.role != DeviceRole.OTHER) {
            matched.role
        } else {
            inferredRole
        }
        val updated = (matched ?: SavedDeviceProfile(
            profileId = stableId,
            displayName = resolvedName
        )).copy(
            displayName = resolvedName,
            role = resolvedRole,
            adbHost = device.host,
            adbPort = device.adbPort,
            scrcpyPort = device.scrcpyPort,
            adbTargetId = if (device.id > 0L) device.id else (matched?.adbTargetId ?: 0L),
            btMacAddress = resolvedBtMac,
            btName = resolvedBtName,
            tailscaleHost = if (device.isTailscale) device.host else (matched?.tailscaleHost.orEmpty()),
            legacyEndpointKeys = (matched?.legacyEndpointKeys ?: emptySet()) + epKey,
            lastSeenAtMs = maxOf(matched?.lastSeenAtMs ?: 0L, System.currentTimeMillis())
        )
        preferences.upsertSavedDeviceProfile(updated)
        if (device.id > 0L && resolvedName != device.name && matched?.isCustomNamed != true) {
            runCatching { repository.renameDevice(device.id, resolvedName) }
        }
        return updated
    }

    suspend fun onAdbTargetRenamed(adbTargetId: Long, newName: String) {
        val clean = newName.trim().take(32)
        if (clean.isBlank() || adbTargetId <= 0L) return
        val matched = preferences.settingsFlow.first().savedDeviceProfiles
            .firstOrNull { it.adbTargetId == adbTargetId } ?: return
        preferences.updateSavedDeviceProfile(matched.profileId) {
            it.copy(displayName = clean, isCustomNamed = true)
        }
    }

    suspend fun onAdbTargetDeleted(adbTargetId: Long) {
        if (adbTargetId <= 0L) return
        val matched = preferences.settingsFlow.first().savedDeviceProfiles
            .firstOrNull { it.adbTargetId == adbTargetId } ?: return
        val hasOtherIdentity = matched.btMacAddress.isNotBlank() ||
            matched.wearNodeId.isNotBlank() ||
            matched.hardwareId.isNotBlank() ||
            matched.hasStreamProfile ||
            matched.hasControllerProfile
        if (hasOtherIdentity) {
            preferences.updateSavedDeviceProfile(matched.profileId) { it.copy(adbTargetId = 0L) }
        } else {
            deleteProfile(matched.profileId)
        }
    }

    suspend fun onBtHidConnected(
        macAddress: String,
        hostName: String,
        currentSettings: DockSettings
    ): Pair<SavedDeviceProfile, Boolean> {
        val cleanMac = macAddress.trim().uppercase(Locale.US)
        val cleanName = hostName.trim().ifBlank { cleanMac }
        val matched = DeviceProfileMatcher.findForBluetooth(
            profiles = currentSettings.savedDeviceProfiles,
            macAddress = cleanMac,
            btName = cleanName
        )
        val now = System.currentTimeMillis()
        val profileId = matched?.profileId ?: DeviceProfileMatcher.makeBtProfileId(cleanMac)
        val hasRealBtName = cleanName.isNotBlank() && !cleanName.equals(cleanMac, ignoreCase = true)
        val resolvedName = when {
            matched?.isCustomNamed == true && matched.displayName.isNotBlank() -> matched.displayName
            hasRealBtName -> cleanName
            matched?.displayName?.isNotBlank() == true -> matched.displayName
            else -> cleanName
        }
        val role = if (matched != null && matched.role != DeviceRole.OTHER) {
            matched.role
        } else {
            DeviceRole.infer(
                name = cleanName,
                hidProfileId = matched?.hidProfileId ?: currentSettings.gamepadHidProfile.id
            )
        }

        val shouldRestore = matched?.hasControllerProfile == true
        val updated = if (matched != null) {
            matched.copy(
                displayName = resolvedName,
                btMacAddress = cleanMac.ifBlank { matched.btMacAddress },
                btName = if (hasRealBtName) cleanName else matched.btName,
                role = role,
                hasControllerProfile = matched.hasControllerProfile || true,
                hidProfileId = if (matched.hasControllerProfile) matched.hidProfileId else currentSettings.gamepadHidProfile.id,
                gamepadStyleId = if (matched.hasControllerProfile) matched.gamepadStyleId else currentSettings.gamepadStyle.id,
                buttonBoxCount = if (matched.hasControllerProfile) matched.buttonBoxCount else currentSettings.gamepadButtonBoxCount,
                reportIntervalMs = if (matched.hasControllerProfile) matched.reportIntervalMs else currentSettings.gamepadReportIntervalMs,
                analogTriggersEnabled = if (matched.hasControllerProfile) matched.analogTriggersEnabled else currentSettings.gamepadAnalogTriggersEnabled,
                digitalTriggerButtonsEnabled = if (matched.hasControllerProfile) matched.digitalTriggerButtonsEnabled else currentSettings.gamepadDigitalTriggerButtonsEnabled,
                gyroEnabled = if (matched.hasControllerProfile) matched.gyroEnabled else currentSettings.gamepadGyroEnabled,
                gyroTargetId = if (matched.hasControllerProfile) matched.gyroTargetId else currentSettings.gamepadGyroTarget.id,
                gyroSensitivity = if (matched.hasControllerProfile) matched.gyroSensitivity else currentSettings.gamepadGyroSensitivity,
                freeSticksEnabled = if (matched.hasControllerProfile) matched.freeSticksEnabled else currentSettings.gamepadFreeSticksEnabled,
                abxyHoldLockEnabled = if (matched.hasControllerProfile) matched.abxyHoldLockEnabled else currentSettings.gamepadAbxyHoldLockEnabled,
                stickClickL3R3Enabled = if (matched.hasControllerProfile) matched.stickClickL3R3Enabled else currentSettings.gamepadStickClickL3R3Enabled,
                trackpadSensitivity = if (matched.hasControllerProfile) matched.trackpadSensitivity else currentSettings.trackpadSensitivity,
                lastSeenAtMs = now
            )
        } else {
            SavedDeviceProfile(
                profileId = profileId,
                displayName = resolvedName,
                role = role,
                btMacAddress = cleanMac,
                btName = cleanName,
                hasControllerProfile = true,
                hidProfileId = currentSettings.gamepadHidProfile.id,
                gamepadStyleId = currentSettings.gamepadStyle.id,
                buttonBoxCount = currentSettings.gamepadButtonBoxCount,
                reportIntervalMs = currentSettings.gamepadReportIntervalMs,
                analogTriggersEnabled = currentSettings.gamepadAnalogTriggersEnabled,
                digitalTriggerButtonsEnabled = currentSettings.gamepadDigitalTriggerButtonsEnabled,
                gyroEnabled = currentSettings.gamepadGyroEnabled,
                gyroTargetId = currentSettings.gamepadGyroTarget.id,
                gyroSensitivity = currentSettings.gamepadGyroSensitivity,
                freeSticksEnabled = currentSettings.gamepadFreeSticksEnabled,
                abxyHoldLockEnabled = currentSettings.gamepadAbxyHoldLockEnabled,
                stickClickL3R3Enabled = currentSettings.gamepadStickClickL3R3Enabled,
                trackpadSensitivity = currentSettings.trackpadSensitivity,
                lastSeenAtMs = now
            )
        }

        preferences.upsertSavedDeviceProfile(updated)
        if (matched != null && matched.adbTargetId > 0L && hasRealBtName && !matched.isCustomNamed) {
            runCatching { repository.renameDevice(matched.adbTargetId, resolvedName) }
        }
        _activeHidProfileId.value = updated.profileId
        val hidLabel = HidControllerProfile.fromId(updated.hidProfileId).shortLabel
        logEvent(
            "PROFILE",
            if (shouldRestore) {
                "Loaded BT profile for ${updated.displayName} ($hidLabel)"
            } else {
                "Remembered new BT host ${updated.displayName} ($cleanMac)"
            }
        )
        return updated to shouldRestore
    }

    fun onBtHidDisconnected() {
        _activeHidProfileId.value = null
    }

    suspend fun saveControllerSettingsToActiveHost(
        settings: DockSettings,
        fallbackToAdbDevice: Boolean = false
    ) {
        val targetId = (_activeHidProfileId.value
            ?: if (fallbackToAdbDevice) _activeAdbProfileId.value else null)
            ?: return
        preferences.updateSavedDeviceProfile(targetId) { existing ->
            existing.copy(
                hasControllerProfile = true,
                hidProfileId = settings.gamepadHidProfile.id,
                gamepadStyleId = settings.gamepadStyle.id,
                buttonBoxCount = settings.gamepadButtonBoxCount,
                reportIntervalMs = settings.gamepadReportIntervalMs,
                analogTriggersEnabled = settings.gamepadAnalogTriggersEnabled,
                digitalTriggerButtonsEnabled = settings.gamepadDigitalTriggerButtonsEnabled,
                gyroEnabled = settings.gamepadGyroEnabled,
                gyroTargetId = settings.gamepadGyroTarget.id,
                gyroSensitivity = settings.gamepadGyroSensitivity,
                freeSticksEnabled = settings.gamepadFreeSticksEnabled,
                abxyHoldLockEnabled = settings.gamepadAbxyHoldLockEnabled,
                stickClickL3R3Enabled = settings.gamepadStickClickL3R3Enabled,
                trackpadSensitivity = settings.trackpadSensitivity,
                lastSeenAtMs = System.currentTimeMillis()
            )
        }
    }

    suspend fun onLinkPeerConnected(
        peer: DiscoveredLinkPeer,
        remoteHardwareId: String = "",
        remoteModel: String = "",
        setAsActiveLinkProfile: Boolean = true
    ): SavedDeviceProfile {
        val currentSettings = preferences.settingsFlow.first()
        val matched = DeviceProfileMatcher.findForLinkPeer(
            profiles = currentSettings.savedDeviceProfiles,
            peerName = peer.name,
            address = peer.address,
            transportId = peer.transport.id,
            hardwareId = remoteHardwareId,
            hardwareModel = remoteModel
        )
        val isWearTransport = peer.transport == LinkTransportType.WEAR_DATA_LAYER
        val hostPart = peer.address.substringBefore(":").trim()
        val btMatch = resolveMatchedBtHost(
            matched?.btName.orEmpty(),
            peer.name,
            remoteModel
        )
        val resolvedBtName = when {
            peer.transport == LinkTransportType.BT_RFCOMM && peer.name.isNotBlank() -> peer.name
            isWearTransport && peer.name.isNotBlank() && matched?.btName.isNullOrBlank() -> peer.name
            !matched?.btName.isNullOrBlank() -> matched?.btName.orEmpty()
            btMatch != null -> btMatch.first
            else -> ""
        }
        val resolvedName = when {
            matched?.isCustomNamed == true && matched.displayName.isNotBlank() -> matched.displayName
            resolvedBtName.isNotBlank() -> resolvedBtName
            matched?.displayName?.isNotBlank() == true -> matched.displayName
            else -> peer.name.ifBlank { remoteModel.ifBlank { hostPart.ifBlank { "Linked Device" } } }
        }
        val profileId = matched?.profileId ?: DeviceProfileMatcher.makeLinkProfileId(
            transportId = peer.transport.id,
            peerKey = remoteHardwareId.ifBlank { hostPart.ifBlank { resolvedName } }
        )
        val inferredRole = DeviceRole.infer(
            name = resolvedBtName.ifBlank { peer.name.ifBlank { resolvedName } },
            model = remoteModel,
            isWear = isWearTransport
        )
        val role = when {
            isWearTransport -> DeviceRole.WATCH
            matched != null && matched.role != DeviceRole.OTHER -> matched.role
            else -> inferredRole
        }
        val resolvedModel = when {
            remoteModel.isNotBlank() -> remoteModel
            !matched?.hardwareModel.isNullOrBlank() -> matched?.hardwareModel.orEmpty()
            isWearTransport && peer.name.isNotBlank() -> peer.name
            else -> ""
        }
        val now = System.currentTimeMillis()
        val updated = (matched ?: SavedDeviceProfile(
            profileId = profileId,
            displayName = resolvedName
        )).copy(
            displayName = resolvedName,
            hardwareModel = resolvedModel,
            hardwareId = remoteHardwareId.ifBlank { matched?.hardwareId.orEmpty() },
            role = role,
            tailscaleHost = if (
                peer.transport == LinkTransportType.WIFI_MDNS &&
                (hostPart.endsWith(".ts.net", ignoreCase = true) || hostPart.startsWith("100."))
            ) hostPart else (matched?.tailscaleHost.orEmpty()),
            btMacAddress = when {
                peer.transport == LinkTransportType.BT_RFCOMM -> peer.address.uppercase(Locale.US)
                !matched?.btMacAddress.isNullOrBlank() -> matched?.btMacAddress.orEmpty()
                btMatch != null -> btMatch.second.uppercase(Locale.US)
                else -> ""
            },
            btName = resolvedBtName,
            mdnsServiceName = if (peer.transport == LinkTransportType.WIFI_MDNS) peer.name else (matched?.mdnsServiceName.orEmpty()),
            nearbyName = if (peer.transport == LinkTransportType.NEARBY) peer.name else (matched?.nearbyName.orEmpty()),
            wearNodeId = if (isWearTransport) peer.address else (matched?.wearNodeId.orEmpty()),
            adbHost = if (peer.transport == LinkTransportType.WIFI_MDNS && matched?.adbHost.isNullOrBlank()) hostPart else (matched?.adbHost.orEmpty()),
            preferredLinkTransportId = if (setAsActiveLinkProfile) peer.transport.id else (matched?.preferredLinkTransportId ?: peer.transport.id),
            lastSeenAtMs = now
        )
        preferences.upsertSavedDeviceProfile(updated)
        if (matched != null && matched.adbTargetId > 0L && resolvedBtName.isNotBlank() && !matched.isCustomNamed) {
            runCatching { repository.renameDevice(matched.adbTargetId, resolvedName) }
        }
        if (setAsActiveLinkProfile) {
            _activeLinkProfileId.value = updated.profileId
        }
        logEvent("PROFILE", "Remembered Link peer ${updated.displayName} via ${peer.transport.shortLabel}")
        return updated
    }

    fun onLinkDisconnected() {
        _activeLinkProfileId.value = null
    }

    suspend fun renameProfile(profileId: String, newName: String) {
        val clean = newName.trim().take(32)
        if (clean.isBlank()) return
        val current = preferences.settingsFlow.first().savedDeviceProfiles.firstOrNull { it.profileId == profileId }
        preferences.updateSavedDeviceProfile(profileId) {
            it.copy(displayName = clean, isCustomNamed = true)
        }
        if (current != null && current.adbTargetId > 0L) {
            repository.renameDevice(current.adbTargetId, clean)
        }
        logEvent("PROFILE", "Renamed profile to $clean")
    }

    suspend fun setProfileRole(profileId: String, role: DeviceRole) {
        preferences.updateSavedDeviceProfile(profileId) { it.copy(role = role) }
    }

    suspend fun saveCurrentSettingsIntoProfile(
        profileId: String,
        streamConfig: StreamConfig,
        settings: DockSettings
    ) {
        val streamSnapshot = DeviceStreamProfile.fromConfig(streamConfig)
        preferences.updateSavedDeviceProfile(profileId) { existing ->
            existing.copy(
                streamProfile = streamSnapshot,
                modeStreamProfiles = existing.modeStreamProfiles + (streamConfig.mode.id to streamSnapshot),
                hasControllerProfile = true,
                hidProfileId = settings.gamepadHidProfile.id,
                gamepadStyleId = settings.gamepadStyle.id,
                buttonBoxCount = settings.gamepadButtonBoxCount,
                reportIntervalMs = settings.gamepadReportIntervalMs,
                analogTriggersEnabled = settings.gamepadAnalogTriggersEnabled,
                digitalTriggerButtonsEnabled = settings.gamepadDigitalTriggerButtonsEnabled,
                gyroEnabled = settings.gamepadGyroEnabled,
                gyroTargetId = settings.gamepadGyroTarget.id,
                gyroSensitivity = settings.gamepadGyroSensitivity,
                freeSticksEnabled = settings.gamepadFreeSticksEnabled,
                abxyHoldLockEnabled = settings.gamepadAbxyHoldLockEnabled,
                stickClickL3R3Enabled = settings.gamepadStickClickL3R3Enabled,
                trackpadSensitivity = settings.trackpadSensitivity,
                lastSeenAtMs = System.currentTimeMillis()
            )
        }
        logEvent("PROFILE", "Saved active stream & controller settings into profile")
    }

    suspend fun resetProfileSettings(profileId: String) {
        preferences.resetSavedDeviceProfileSettings(profileId)
        logEvent("PROFILE", "Cleared saved stream & controller settings for profile $profileId")
    }

    suspend fun deleteProfile(profileId: String) {
        val existing = preferences.settingsFlow.first().savedDeviceProfiles
            .firstOrNull { it.profileId == profileId }
        if (existing != null && existing.adbTargetId > 0L) {
            runCatching { repository.deleteDevice(existing.adbTargetId) }
        }
        if (_activeAdbProfileId.value == profileId) _activeAdbProfileId.value = null
        if (_activeHidProfileId.value == profileId) _activeHidProfileId.value = null
        if (_activeLinkProfileId.value == profileId) _activeLinkProfileId.value = null
        preferences.deleteSavedDeviceProfile(profileId)
        logEvent("PROFILE", "Removed saved device profile")
    }

    suspend fun mergeProfiles(primaryId: String, secondaryId: String) {
        preferences.mergeSavedDeviceProfiles(primaryId, secondaryId)
        if (_activeAdbProfileId.value == secondaryId) _activeAdbProfileId.value = primaryId
        if (_activeHidProfileId.value == secondaryId) _activeHidProfileId.value = primaryId
        if (_activeLinkProfileId.value == secondaryId) _activeLinkProfileId.value = primaryId
        logEvent("PROFILE", "Merged device identities")
    }
}
