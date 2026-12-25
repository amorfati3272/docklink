package com.example.core.model

import com.example.core.hid.HidControllerProfile
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class DeviceRole(
    val id: String,
    val label: String,
    val shortBadge: String
) {
    PHONE("phone", "Phone", "PHONE"),
    TABLET("tablet", "Tablet", "TABLET"),
    TV("tv", "TV / Display", "TV"),
    PC_WINDOWS("pc_windows", "Windows PC", "PC"),
    PC_LINUX_MAC("pc_linux_mac", "Mac / Linux", "PC"),
    WATCH("watch", "Wear Watch", "WATCH"),
    CONSOLE("console", "Handheld / Console", "CONSOLE"),
    OTHER("other", "Other Device", "DEVICE");

    companion object {
        fun fromId(id: String?): DeviceRole =
            entries.firstOrNull { it.id == id } ?: OTHER

        fun infer(
            name: String = "",
            model: String = "",
            isWear: Boolean = false,
            hidProfileId: String? = null,
            isTvFeature: Boolean = false,
            isWatchFeature: Boolean = false,
            isTabletFeature: Boolean = false
        ): DeviceRole {
            if (isWear || isWatchFeature) return WATCH
            if (isTvFeature) return TV
            val combined = "${name.lowercase(Locale.US)} ${model.lowercase(Locale.US)}".trim()
            return when {
                combined.contains("watch") ||
                    combined.contains("wear") ||
                    combined.contains("pixel watch") ||
                    combined.contains("ticwatch") ||
                    Regex("\\bsaat\\b").containsMatchIn(combined) ||
                    Regex("\\bsm-[rl][3789]\\d{2}\\b").containsMatchIn(combined) ||
                    Regex("\\bgw[4-9]\\b").containsMatchIn(combined) -> WATCH
                combined.contains("bravia") || combined.contains("shield") || combined.contains("chromecast") ||
                    combined.contains("android tv") || combined.contains("google tv") ||
                    combined.contains("fire tv") || combined.contains("firetv") ||
                    combined.contains("mibox") || combined.contains("mi box") ||
                    combined.contains("tv box") || combined.contains("tv stick") ||
                    combined.contains("smart tv") || combined.contains("smarttv") ||
                    combined.contains("nexus player") || combined.contains("onn.") ||
                    combined.contains("projector") || combined.contains("vestel") ||
                    Regex("\\baft[a-z0-9]{2,4}\\b").containsMatchIn(combined) ||
                    Regex("\\btv\\b").containsMatchIn(combined) -> TV
                combined.contains("steam deck") || combined.contains("ally") || combined.contains("legion go") ||
                    combined.contains("switch") || combined.contains("retroid") || combined.contains("odin") ||
                    combined.contains("ayn") || combined.contains("console") -> CONSOLE
                isTabletFeature || combined.contains("ipad") || combined.contains("galaxy tab") ||
                    combined.contains("tablet") || combined.contains("pixel tablet") ||
                    combined.contains("pad ") -> TABLET
                combined.contains("macbook") || combined.contains("imac") || combined.contains("mac mini") ||
                    combined.contains("ubuntu") || combined.contains("linux") || combined.contains("arch") -> PC_LINUX_MAC
                combined.contains("windows") || combined.contains("desktop") || combined.contains("laptop") ||
                    combined.contains("thinkpad") || combined.contains("rog") || combined.contains("msi") ||
                    combined.contains("pc") || hidProfileId == HidControllerProfile.WINDOWS_DINPUT.id ||
                    hidProfileId == HidControllerProfile.RACING_WHEEL.id ||
                    hidProfileId == HidControllerProfile.FLIGHT_STICK.id -> PC_WINDOWS
                combined.contains("pixel") || combined.contains("galaxy") || combined.contains("iphone") ||
                    combined.contains("oneplus") || combined.contains("xiaomi") || combined.contains("redmi") ||
                    combined.contains("nothing") || combined.contains("phone") || combined.contains("moto") ||
                    combined.contains("sony") || combined.contains("asus") -> PHONE
                else -> OTHER
            }
        }
    }
}

/**
 * Unified persistent identity + saved Stream / Controller / Link settings for a physical target device.
 * Remembers WHICH physical device is WHICH across Wireless ADB port rotations, LAN <-> Tailscale IP
 * switches, Bluetooth HID MAC addresses, mDNS, Nearby Connections, RFCOMM, and Wear OS nodes.
 */
data class SavedDeviceProfile(
    val profileId: String,
    val displayName: String,
    val hardwareModel: String = "",
    val hardwareId: String = "",
    val role: DeviceRole = DeviceRole.OTHER,
    val adbHost: String = "",
    val adbPort: Int = 5555,
    val scrcpyPort: Int = 27183,
    val adbTargetId: Long = 0L,
    val btMacAddress: String = "",
    val btName: String = "",
    val tailscaleHost: String = "",
    val wearNodeId: String = "",
    val mdnsServiceName: String = "",
    val nearbyName: String = "",
    val legacyEndpointKeys: Set<String> = emptySet(),
    val streamProfile: DeviceStreamProfile? = null,
    val modeStreamProfiles: Map<String, DeviceStreamProfile> = emptyMap(),
    val hiddenModeIds: Set<String> = emptySet(),
    val hasControllerProfile: Boolean = false,
    val hidProfileId: String = HidControllerProfile.WINDOWS_DINPUT.id,
    val gamepadStyleId: String = "xbox",
    val buttonBoxCount: Int = 32,
    val reportIntervalMs: Int = 8,
    val analogTriggersEnabled: Boolean = false,
    val digitalTriggerButtonsEnabled: Boolean = true,
    val gyroEnabled: Boolean = false,
    val gyroTargetId: String = "right_stick",
    val gyroSensitivity: Float = 1.6f,
    val freeSticksEnabled: Boolean = false,
    val abxyHoldLockEnabled: Boolean = false,
    val stickClickL3R3Enabled: Boolean = false,
    val trackpadSensitivity: Float = 1.4f,
    val preferredLinkTransportId: String = "auto",
    val isCustomNamed: Boolean = false,
    val lastSeenAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val isDockLinkPeer: Boolean = false,
    val telemetryPermissionGranted: Boolean = true,
    val telemetryPermissionAsked: Boolean = false,
    val clipboardPermissionGranted: Boolean = true,
    val webHubPort: Int = 8765,
    val lastBatteryPercent: Int = -1,
    val lastIsCharging: Boolean = false,
    val lastBatteryTempC: Float? = null,
    val lastNetworkType: String = "",
    val lastWifiSpeedMbps: Int? = null,
    val lastAndroidVersion: String = "",
    val lastTelemetryAtMs: Long = 0L
) {
    val hasStreamProfile: Boolean
        get() = streamProfile != null || modeStreamProfiles.isNotEmpty()

    val hasCachedTelemetry: Boolean
        get() = lastTelemetryAtMs > 0L || lastBatteryPercent in 0..100 || lastNetworkType.isNotBlank()

    fun effectiveDisplayName(): String =
        if (!isCustomNamed && btName.isNotBlank()) btName else displayName

    fun endpointKeyOrNull(): String? =
        if (adbHost.isNotBlank() && adbPort in 1..65535) "$adbHost:$adbPort" else null

    fun identitySummary(): String = buildList {
        if (hardwareModel.isNotBlank() && !hardwareModel.equals(displayName, ignoreCase = true)) {
            add(hardwareModel)
        }
        if (adbHost.isNotBlank()) add("ADB $adbHost:$adbPort")
        if (btMacAddress.isNotBlank()) add("BT $btMacAddress")
        if (tailscaleHost.isNotBlank() && tailscaleHost != adbHost) add("TS $tailscaleHost")
        if (wearNodeId.isNotBlank()) add("Wear")
        if (mdnsServiceName.isNotBlank()) add("mDNS")
    }.joinToString(" • ").ifBlank { role.label }

    fun settingsSummary(): String = buildList {
        streamProfile?.let { s ->
            val fps = StreamConfig.formatFpsLabel(s.maxFps)
            add("Stream ${s.modeId.uppercase(Locale.US)} ${s.width}x${s.height} $fps")
        }
        if (hasControllerProfile) {
            val hid = HidControllerProfile.fromId(hidProfileId)
            add("Pad ${hid.shortLabel} (${reportIntervalMs}ms)")
        }
        if (preferredLinkTransportId != "auto") {
            add("Link ${preferredLinkTransportId.uppercase(Locale.US)}")
        }
    }.joinToString(" • ").ifBlank { "Identity remembered" }
}

object SavedDeviceProfileCodec {

    fun encodeList(list: List<SavedDeviceProfile>): String {
        val arr = JSONArray()
        list.forEach { p ->
            val obj = JSONObject()
                .put("profileId", p.profileId)
                .put("displayName", p.displayName)
                .put("hardwareModel", p.hardwareModel)
                .put("hardwareId", p.hardwareId)
                .put("role", p.role.id)
                .put("adbHost", p.adbHost)
                .put("adbPort", p.adbPort)
                .put("scrcpyPort", p.scrcpyPort)
                .put("adbTargetId", p.adbTargetId)
                .put("btMacAddress", p.btMacAddress)
                .put("btName", p.btName)
                .put("tailscaleHost", p.tailscaleHost)
                .put("wearNodeId", p.wearNodeId)
                .put("mdnsServiceName", p.mdnsServiceName)
                .put("nearbyName", p.nearbyName)
                .put("legacyEndpoints", JSONArray(p.legacyEndpointKeys.toList()))
                .put("hasControllerProfile", p.hasControllerProfile)
                .put("hidProfileId", p.hidProfileId)
                .put("gamepadStyleId", p.gamepadStyleId)
                .put("buttonBoxCount", p.buttonBoxCount)
                .put("reportIntervalMs", p.reportIntervalMs)
                .put("analogTriggersEnabled", p.analogTriggersEnabled)
                .put("digitalTriggerButtonsEnabled", p.digitalTriggerButtonsEnabled)
                .put("gyroEnabled", p.gyroEnabled)
                .put("gyroTargetId", p.gyroTargetId)
                .put("gyroSensitivity", p.gyroSensitivity.toDouble())
                .put("freeSticksEnabled", p.freeSticksEnabled)
                .put("abxyHoldLockEnabled", p.abxyHoldLockEnabled)
                .put("stickClickL3R3Enabled", p.stickClickL3R3Enabled)
                .put("trackpadSensitivity", p.trackpadSensitivity.toDouble())
                .put("preferredLinkTransportId", p.preferredLinkTransportId)
                .put("isCustomNamed", p.isCustomNamed)
                .put("lastSeenAtMs", p.lastSeenAtMs)
                .put("updatedAtMs", p.updatedAtMs)
                .put("isDockLinkPeer", p.isDockLinkPeer)
                .put("telemetryPermissionGranted", p.telemetryPermissionGranted)
                .put("telemetryPermissionAsked", p.telemetryPermissionAsked)
                .put("clipboardPermissionGranted", p.clipboardPermissionGranted)
                .put("webHubPort", p.webHubPort)
                .put("lastBatteryPercent", p.lastBatteryPercent)
                .put("lastIsCharging", p.lastIsCharging)
                .put("lastNetworkType", p.lastNetworkType)
                .put("lastAndroidVersion", p.lastAndroidVersion)
                .put("lastTelemetryAtMs", p.lastTelemetryAtMs)
            p.lastBatteryTempC?.let { obj.put("lastBatteryTempC", it.toDouble()) }
            p.lastWifiSpeedMbps?.let { obj.put("lastWifiSpeedMbps", it) }
            p.streamProfile?.let { sp ->
                obj.put("streamProfileRaw", DeviceStreamProfileCodec.encodeMap(mapOf("default" to sp)))
            }
            if (p.modeStreamProfiles.isNotEmpty()) {
                obj.put("modeStreamProfilesRaw", DeviceStreamProfileCodec.encodeMap(p.modeStreamProfiles))
            }
            if (p.hiddenModeIds.isNotEmpty()) {
                obj.put("hiddenModeIds", JSONArray(p.hiddenModeIds.toList()))
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeList(raw: String): List<SavedDeviceProfile> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("profileId").trim()
                    val name = obj.optString("displayName").trim()
                    if (id.isBlank() || name.isBlank()) continue
                    val legacyArr = obj.optJSONArray("legacyEndpoints")
                    val legacyKeys = buildSet {
                        if (legacyArr != null) {
                            for (j in 0 until legacyArr.length()) {
                                val k = legacyArr.optString(j).trim()
                                if (k.isNotBlank()) add(k)
                            }
                        }
                    }
                    val streamRaw = obj.optString("streamProfileRaw", "")
                    val streamProfile = DeviceStreamProfileCodec.decodeMap(streamRaw)["default"]
                    val modeRaw = obj.optString("modeStreamProfilesRaw", "")
                    val modeProfiles = DeviceStreamProfileCodec.decodeMap(modeRaw)
                    val hiddenModesArr = obj.optJSONArray("hiddenModeIds")
                    val hiddenModes = buildSet {
                        if (hiddenModesArr != null) {
                            for (j in 0 until hiddenModesArr.length()) {
                                val m = hiddenModesArr.optString(j).trim()
                                if (m.isNotBlank()) add(m)
                            }
                        }
                    }
                    add(
                        SavedDeviceProfile(
                            profileId = id,
                            displayName = name,
                            hardwareModel = obj.optString("hardwareModel", ""),
                            hardwareId = obj.optString("hardwareId", ""),
                            role = DeviceRole.fromId(obj.optString("role")),
                            adbHost = obj.optString("adbHost", ""),
                            adbPort = obj.optInt("adbPort", 5555).coerceIn(1, 65535),
                            scrcpyPort = obj.optInt("scrcpyPort", 27183).coerceIn(1, 65535),
                            adbTargetId = obj.optLong("adbTargetId", 0L),
                            btMacAddress = obj.optString("btMacAddress", "").uppercase(Locale.US),
                            btName = obj.optString("btName", ""),
                            tailscaleHost = obj.optString("tailscaleHost", ""),
                            wearNodeId = obj.optString("wearNodeId", ""),
                            mdnsServiceName = obj.optString("mdnsServiceName", ""),
                            nearbyName = obj.optString("nearbyName", ""),
                            legacyEndpointKeys = legacyKeys,
                            streamProfile = streamProfile,
                            modeStreamProfiles = modeProfiles,
                            hiddenModeIds = hiddenModes,
                            hasControllerProfile = obj.optBoolean("hasControllerProfile", false),
                            hidProfileId = obj.optString("hidProfileId", HidControllerProfile.WINDOWS_DINPUT.id),
                            gamepadStyleId = obj.optString("gamepadStyleId", "xbox"),
                            buttonBoxCount = HidControllerProfile.sanitizeButtonBoxCount(
                                obj.optInt("buttonBoxCount", 32)
                            ),
                            reportIntervalMs = obj.optInt("reportIntervalMs", 8).let {
                                if (it == 4 || it == 8 || it == 16) it else 8
                            },
                            analogTriggersEnabled = obj.optBoolean("analogTriggersEnabled", false),
                            digitalTriggerButtonsEnabled = obj.optBoolean("digitalTriggerButtonsEnabled", true),
                            gyroEnabled = obj.optBoolean("gyroEnabled", false),
                            gyroTargetId = obj.optString("gyroTargetId", "right_stick"),
                            gyroSensitivity = obj.optDouble("gyroSensitivity", 1.6).toFloat().coerceIn(0.5f, 3.5f),
                            freeSticksEnabled = obj.optBoolean("freeSticksEnabled", false),
                            abxyHoldLockEnabled = obj.optBoolean("abxyHoldLockEnabled", false),
                            stickClickL3R3Enabled = obj.optBoolean("stickClickL3R3Enabled", false),
                            trackpadSensitivity = obj.optDouble("trackpadSensitivity", 1.4).toFloat().coerceIn(0.4f, 4.0f),
                            preferredLinkTransportId = obj.optString("preferredLinkTransportId", "auto"),
                            isCustomNamed = obj.optBoolean("isCustomNamed", false),
                            lastSeenAtMs = obj.optLong("lastSeenAtMs", 0L),
                            updatedAtMs = obj.optLong("updatedAtMs", 0L),
                            isDockLinkPeer = obj.optBoolean("isDockLinkPeer", false),
                            telemetryPermissionGranted = obj.optBoolean("telemetryPermissionGranted", true),
                            telemetryPermissionAsked = if (obj.has("telemetryPermissionAsked")) {
                                obj.optBoolean("telemetryPermissionAsked", false)
                            } else {
                                obj.optLong("lastTelemetryAtMs", 0L) > 0L
                            },
                            clipboardPermissionGranted = obj.optBoolean("clipboardPermissionGranted", true),
                            webHubPort = obj.optInt("webHubPort", 8765).coerceIn(1024, 65535),
                            lastBatteryPercent = obj.optInt("lastBatteryPercent", -1).coerceIn(-1, 100),
                            lastIsCharging = obj.optBoolean("lastIsCharging", false),
                            lastBatteryTempC = if (obj.has("lastBatteryTempC") && !obj.isNull("lastBatteryTempC")) {
                                obj.optDouble("lastBatteryTempC", -1.0).toFloat().takeIf { it > 0f && it < 120f }
                            } else null,
                            lastNetworkType = obj.optString("lastNetworkType", ""),
                            lastWifiSpeedMbps = if (obj.has("lastWifiSpeedMbps") && !obj.isNull("lastWifiSpeedMbps")) {
                                obj.optInt("lastWifiSpeedMbps", -1).takeIf { it > 0 }
                            } else null,
                            lastAndroidVersion = obj.optString("lastAndroidVersion", ""),
                            lastTelemetryAtMs = obj.optLong("lastTelemetryAtMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

object DeviceProfileMatcher {

    fun makeAdbProfileId(hardwareId: String, adbTargetId: Long, host: String, port: Int): String = when {
        hardwareId.isNotBlank() -> "adb_${sanitizeIdPart(hardwareId)}"
        adbTargetId > 0L -> "target_$adbTargetId"
        else -> "ep_${sanitizeIdPart("$host:$port")}"
    }

    fun makeBtProfileId(macAddress: String): String =
        "bt_${sanitizeIdPart(macAddress.uppercase(Locale.US))}"

    fun makeLinkProfileId(transportId: String, peerKey: String): String =
        "link_${sanitizeIdPart(transportId)}_${sanitizeIdPart(peerKey)}"

    private fun sanitizeIdPart(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")

    /**
     * Normalizes device names across Bluetooth, Wear OS, Nearby, mDNS, and ADB by stripping
     * DockLink prefixes and 4-char Bluetooth pairing suffixes like "(XFPM)".
     */
    fun normalizeDeviceName(raw: String): String {
        val cleaned = raw.trim()
            .lowercase(Locale.US)
            .replace(Regex("^docklink[-_\\s]+"), "")
            .replace(Regex("\\s*\\([a-z0-9]{3,6}\\)\\s*$"), "")
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
        return cleaned
    }

    private fun profileNormalizedNames(profile: SavedDeviceProfile): Set<String> = buildSet {
        listOf(
            profile.displayName,
            profile.hardwareModel,
            profile.btName,
            profile.nearbyName,
            profile.mdnsServiceName
        ).forEach { raw ->
            val norm = normalizeDeviceName(raw)
            if (norm.length >= 2) add(norm)
        }
    }

    private fun findByNormalizedName(
        profiles: List<SavedDeviceProfile>,
        vararg candidateNames: String
    ): SavedDeviceProfile? {
        val normalizedCandidates = candidateNames
            .map { normalizeDeviceName(it) }
            .filter { it.length >= 2 && it != "android device" && it != "wear node" && it != "wear peer" }
            .toSet()
        if (normalizedCandidates.isEmpty()) return null

        // Exact normalized match first
        profiles.firstOrNull { profile ->
            val names = profileNormalizedNames(profile)
            normalizedCandidates.any { it in names }
        }?.let { return it }

        // Containment match (e.g., "galaxy watch6 classic" inside "samsung galaxy watch6 classic")
        val longCandidates = normalizedCandidates.filter { it.length >= 5 }
        if (longCandidates.isNotEmpty()) {
            val partial = profiles.filter { profile ->
                val names = profileNormalizedNames(profile).filter { it.length >= 5 }
                longCandidates.any { cand -> names.any { n -> n.contains(cand) || cand.contains(n) } }
            }
            if (partial.size == 1) return partial.first()
        }
        return null
    }

    private fun findUnifiedWatchProfile(
        profiles: List<SavedDeviceProfile>,
        name: String = "",
        model: String = "",
        transportId: String = ""
    ): SavedDeviceProfile? {
        val isWatch = transportId == "wear" ||
            DeviceRole.infer(name = name, model = model, isWear = transportId == "wear") == DeviceRole.WATCH
        if (!isWatch) return null
        val watchProfiles = profiles.filter {
            it.role == DeviceRole.WATCH || it.wearNodeId.isNotBlank()
        }
        if (watchProfiles.isEmpty()) return null
        if (watchProfiles.size == 1) return watchProfiles.first()
        return findByNormalizedName(watchProfiles, name, model)
            ?: watchProfiles.firstOrNull { it.wearNodeId.isNotBlank() }
    }

    fun findForAdb(
        profiles: List<SavedDeviceProfile>,
        hardwareId: String = "",
        hardwareModel: String = "",
        host: String = "",
        port: Int = 5555,
        adbTargetId: Long = 0L,
        friendlyName: String = ""
    ): SavedDeviceProfile? {
        val cleanHw = hardwareId.trim()
        val cleanHost = host.trim()
        val epKey = if (cleanHost.isNotBlank() && port in 1..65535) "$cleanHost:$port" else ""
        val cleanModel = hardwareModel.trim()
        val cleanName = friendlyName.trim()

        if (cleanHw.isNotBlank()) {
            profiles.firstOrNull { it.hardwareId.equals(cleanHw, ignoreCase = true) }?.let { return it }
        }
        if (adbTargetId > 0L) {
            profiles.firstOrNull { it.adbTargetId == adbTargetId }?.let { return it }
        }
        if (epKey.isNotBlank()) {
            profiles.firstOrNull {
                epKey in it.legacyEndpointKeys ||
                    (it.adbHost.equals(cleanHost, ignoreCase = true) && it.adbPort == port)
            }?.let { return it }
        }
        if (cleanHost.isNotBlank()) {
            profiles.firstOrNull {
                it.adbHost.equals(cleanHost, ignoreCase = true) ||
                    it.tailscaleHost.equals(cleanHost, ignoreCase = true)
            }?.let { return it }
        }
        if (cleanModel.isNotBlank() && !cleanModel.equals("Android Device", ignoreCase = true)) {
            val modelMatches = profiles.filter { it.hardwareModel.equals(cleanModel, ignoreCase = true) }
            if (modelMatches.size == 1) return modelMatches.first()
        }
        if (cleanName.isNotBlank()) {
            profiles.firstOrNull {
                it.displayName.equals(cleanName, ignoreCase = true) ||
                    it.mdnsServiceName.equals(cleanName, ignoreCase = true) ||
                    it.nearbyName.equals(cleanName, ignoreCase = true) ||
                    it.btName.equals(cleanName, ignoreCase = true)
            }?.let { return it }
        }
        findByNormalizedName(profiles, cleanName, cleanModel)?.let { return it }
        findUnifiedWatchProfile(profiles, name = cleanName, model = cleanModel)?.let { return it }
        return null
    }

    fun findForBluetooth(
        profiles: List<SavedDeviceProfile>,
        macAddress: String,
        btName: String = ""
    ): SavedDeviceProfile? {
        val cleanMac = macAddress.trim().uppercase(Locale.US)
        if (cleanMac.isNotBlank()) {
            profiles.firstOrNull { it.btMacAddress.equals(cleanMac, ignoreCase = true) }?.let { return it }
        }
        val cleanName = btName.trim()
        if (cleanName.isNotBlank() && !cleanName.equals(cleanMac, ignoreCase = true)) {
            profiles.firstOrNull {
                it.btName.equals(cleanName, ignoreCase = true) ||
                    it.displayName.equals(cleanName, ignoreCase = true) ||
                    it.hardwareModel.equals(cleanName, ignoreCase = true) ||
                    it.nearbyName.equals(cleanName, ignoreCase = true) ||
                    it.mdnsServiceName.equals(cleanName, ignoreCase = true)
            }?.let { return it }
            findByNormalizedName(profiles, cleanName)?.let { return it }
            findUnifiedWatchProfile(profiles, name = cleanName)?.let { return it }
        }
        return null
    }

    fun findForLinkPeer(
        profiles: List<SavedDeviceProfile>,
        peerName: String,
        address: String,
        transportId: String,
        hardwareId: String = "",
        hardwareModel: String = ""
    ): SavedDeviceProfile? {
        val cleanHw = hardwareId.trim()
        if (cleanHw.isNotBlank()) {
            profiles.firstOrNull { it.hardwareId.equals(cleanHw, ignoreCase = true) }?.let { return it }
        }
        val cleanAddr = address.trim()
        val hostOnly = cleanAddr.substringBefore(":")
        when (transportId) {
            "wear" -> {
                profiles.firstOrNull { it.wearNodeId == cleanAddr }?.let { return it }
            }
            "rfcomm" -> {
                profiles.firstOrNull { it.btMacAddress.equals(cleanAddr, ignoreCase = true) }?.let { return it }
            }
            "tailscale" -> {
                profiles.firstOrNull {
                    it.tailscaleHost.equals(hostOnly, ignoreCase = true) ||
                        it.adbHost.equals(hostOnly, ignoreCase = true)
                }?.let { return it }
            }
            "wifi_mdns", "adb" -> {
                profiles.firstOrNull {
                    it.adbHost.equals(hostOnly, ignoreCase = true) ||
                        it.tailscaleHost.equals(hostOnly, ignoreCase = true)
                }?.let { return it }
            }
        }
        val cleanName = peerName.trim()
        val cleanModel = hardwareModel.trim()
        if (cleanName.isNotBlank()) {
            profiles.firstOrNull {
                it.nearbyName.equals(cleanName, ignoreCase = true) ||
                    it.mdnsServiceName.equals(cleanName, ignoreCase = true) ||
                    it.btName.equals(cleanName, ignoreCase = true) ||
                    it.displayName.equals(cleanName, ignoreCase = true) ||
                    it.hardwareModel.equals(cleanName, ignoreCase = true)
            }?.let { return it }
        }
        findByNormalizedName(profiles, cleanName, cleanModel)?.let { return it }
        findUnifiedWatchProfile(
            profiles = profiles,
            name = cleanName,
            model = cleanModel,
            transportId = transportId
        )?.let { return it }
        return null
    }

    fun migrateLegacyProfiles(
        existing: List<SavedDeviceProfile>,
        legacyDeviceProfiles: Map<String, DeviceStreamProfile>,
        legacyModeProfiles: Map<String, DeviceStreamProfile>
    ): List<SavedDeviceProfile> {
        if (legacyDeviceProfiles.isEmpty() && legacyModeProfiles.isEmpty()) return existing
        val mutable = existing.toMutableList()
        val allEndpoints = (legacyDeviceProfiles.keys + legacyModeProfiles.keys
            .filter { it.contains('#') }
            .map { it.substringBefore('#') })
            .distinct()

        allEndpoints.forEach { epKey ->
            val host = epKey.substringBefore(":")
            val port = epKey.substringAfter(":", "5555").toIntOrNull() ?: 5555
            val alreadyMapped = mutable.any {
                epKey in it.legacyEndpointKeys || (it.adbHost == host && it.adbPort == port)
            }
            if (!alreadyMapped && host.isNotBlank()) {
                val perMode = legacyModeProfiles
                    .filterKeys { it.startsWith("$epKey#") }
                    .mapKeys { it.key.substringAfter('#') }
                mutable.add(
                    SavedDeviceProfile(
                        profileId = "ep_${sanitizeIdPart(epKey)}",
                        displayName = host,
                        role = DeviceRole.infer(name = host),
                        adbHost = host,
                        adbPort = port,
                        legacyEndpointKeys = setOf(epKey),
                        streamProfile = legacyDeviceProfiles[epKey],
                        modeStreamProfiles = perMode,
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }
        }
        return mutable
    }
}
