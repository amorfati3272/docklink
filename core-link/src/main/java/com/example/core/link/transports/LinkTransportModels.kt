package com.example.core.link.transports

import com.example.core.link.AppAudioState
import com.example.core.link.AudioOutputRoute
import com.example.core.link.DarkModeState
import com.example.core.link.DisplayControlState
import com.example.core.link.DndMode
import com.example.core.link.ForcedOrientation
import com.example.core.link.ManagedAppInfo
import com.example.core.link.MediaSessionInfo
import com.example.core.link.PowerSystemState
import com.example.core.link.QuickTogglesState
import com.example.core.link.RingerMode
import com.example.core.link.RunningServiceInfo
import com.example.core.link.SoundMediaState
import com.example.core.link.ThermalThrottleStatus
import com.example.core.link.VolumeStreamState
import com.example.core.link.VolumeStreamType
import org.json.JSONArray
import org.json.JSONObject

const val LINK_TCP_PORT = 38765
const val LINK_MDNS_SERVICE_TYPE = "_docklink-link._tcp."
const val NEARBY_SERVICE_ID = "com.example.docklink.link"
val DOCKLINK_RFCOMM_UUID: java.util.UUID =
    java.util.UUID.fromString("8d2c6a90-4b3e-4d5a-9c84-5b6e2f1a9042")

enum class LinkTransportType(
    val id: String,
    val shortLabel: String,
    val badgeTag: String,
    val title: String,
    val subtitle: String
) {
    AUTO(
        id = "auto",
        shortLabel = "Auto",
        badgeTag = "AUTO",
        title = "Auto Best Link",
        subtitle = "Automatically picks Nearby, Wi-Fi mDNS (LAN/VPN), RFCOMM, Wear, or ADB"
    ),
    NEARBY(
        id = "nearby",
        shortLabel = "Nearby",
        badgeTag = "NEARBY",
        title = "Nearby Connections",
        subtitle = "Zero-IP automatic nearby peer discovery (Wi-Fi Direct / BLE)"
    ),
    WIFI_MDNS(
        id = "wifi_mdns",
        shortLabel = "Wi-Fi",
        badgeTag = "mDNS",
        title = "Wi-Fi + mDNS (TLS)",
        subtitle = "Encrypted TLS RPC over LAN, Tailscale, or WireGuard (no Play Services needed)"
    ),
    BT_RFCOMM(
        id = "rfcomm",
        shortLabel = "BT",
        badgeTag = "RFCOMM",
        title = "Bluetooth RFCOMM",
        subtitle = "Completely offline peer-to-peer Bluetooth Classic fallback"
    ),
    WEAR_DATA_LAYER(
        id = "wear",
        shortLabel = "Wear",
        badgeTag = "WEAR",
        title = "Wear OS Data Layer",
        subtitle = "Two-way paired watch ↔ phone sync via Play Services Wearable API"
    ),
    WIRELESS_ADB(
        id = "adb",
        shortLabel = "ADB",
        badgeTag = "ADB",
        title = "Wireless ADB",
        subtitle = "Full shell-level remote control over Wireless Debugging"
    );

    companion object {
        fun fromId(id: String?): LinkTransportType = when (id) {
            "docklink", "tailscale" -> WIFI_MDNS
            else -> entries.firstOrNull { it.id == id } ?: AUTO
        }

        val cycleOrder: List<LinkTransportType> = listOf(
            AUTO,
            NEARBY,
            WIFI_MDNS,
            BT_RFCOMM,
            WIRELESS_ADB
        )
    }
}

enum class TransportLinkStatus {
    IDLE,
    DISCOVERING,
    CONNECTING,
    CONNECTED,
    UNAVAILABLE,
    PERMISSION_REQUIRED,
    ERROR
}

data class DiscoveredLinkPeer(
    val id: String,
    val name: String,
    val transport: LinkTransportType,
    val address: String,
    val detail: String,
    val isPlayServicesFree: Boolean = false,
    val rttMs: Long? = null
)

data class TransportAvailability(
    val playServicesAvailable: Boolean = false,
    val nearbyPermissionsGranted: Boolean = false,
    val bluetoothPermissionsGranted: Boolean = false,
    val localNetworkPermissionGranted: Boolean = true,
    val bluetoothEnabled: Boolean = false,
    val tailscaleActive: Boolean = false,
    val localTailscaleIp: String? = null,
    val localLanIp: String? = null
)

data class LinkTransportState(
    val selectedTransport: LinkTransportType = LinkTransportType.AUTO,
    val activeTransport: LinkTransportType = LinkTransportType.WIRELESS_ADB,
    val status: TransportLinkStatus = TransportLinkStatus.IDLE,
    val connectedPeer: DiscoveredLinkPeer? = null,
    val isControllingLocalDevice: Boolean = false,
    val isWatchConnected: Boolean = false,
    val connectedWatchPeer: DiscoveredLinkPeer? = null,
    val hostServerRunning: Boolean = false,
    val tlsEnabled: Boolean = false,
    val isScanning: Boolean = false,
    val discoveredPeers: List<DiscoveredLinkPeer> = emptyList(),
    val availability: TransportAvailability = TransportAvailability(),
    val statusDetail: String = "Select a transport or tap to cycle",
    val lastError: String? = null
) {
    val isDirectPeerConnected: Boolean
        get() = connectedPeer != null && activeTransport != LinkTransportType.WIRELESS_ADB
}

data class LinkRpcRequest(
    val id: String,
    val op: String,
    val args: JSONObject = JSONObject()
) {
    fun toJsonString(): String = JSONObject()
        .put("id", id)
        .put("op", op)
        .put("args", args)
        .toString()

    companion object {
        fun fromJsonString(raw: String): LinkRpcRequest? = runCatching {
            val obj = JSONObject(raw)
            val id = obj.optString("id").trim()
            val op = obj.optString("op").trim()
            if (id.isBlank() || op.isBlank()) return null
            LinkRpcRequest(
                id = id,
                op = op,
                args = obj.optJSONObject("args") ?: JSONObject()
            )
        }.getOrNull()
    }
}

data class LinkRpcResponse(
    val id: String,
    val ok: Boolean,
    val data: JSONObject = JSONObject(),
    val error: String = ""
) {
    fun toJsonString(): String = JSONObject()
        .put("id", id)
        .put("ok", ok)
        .put("data", data)
        .put("error", error)
        .toString()

    companion object {
        fun fromJsonString(raw: String): LinkRpcResponse? = runCatching {
            val obj = JSONObject(raw)
            val id = obj.optString("id").trim()
            if (id.isBlank()) return null
            LinkRpcResponse(
                id = id,
                ok = obj.optBoolean("ok", false),
                data = obj.optJSONObject("data") ?: JSONObject(),
                error = obj.optString("error", "")
            )
        }.getOrNull()
    }
}

object LinkRpcCodec {
    fun encodeSoundMedia(state: SoundMediaState): JSONObject {
        val vols = JSONArray()
        state.volumes.values.forEach { v ->
            vols.put(
                JSONObject()
                    .put("id", v.type.streamId)
                    .put("cur", v.current)
                    .put("min", v.min)
                    .put("max", v.max)
            )
        }
        val media = JSONObject()
            .put("pkg", state.activeMedia.packageName)
            .put("app", state.activeMedia.appLabel)
            .put("title", state.activeMedia.title)
            .put("artist", state.activeMedia.artist)
            .put("album", state.activeMedia.album)
            .put("artUri", state.activeMedia.artworkUri.orEmpty())
            .put("playing", state.activeMedia.isPlaying)
            .put("pos", state.activeMedia.positionMs)
            .put("dur", state.activeMedia.durationMs)
            .put("speed", state.activeMedia.playbackSpeed.toDouble())
            .put("capturedAtElapsedMs", state.activeMedia.capturedAtElapsedMs)
            .put("shuffle", state.activeMedia.shuffleEnabled)
            .put("repeat", state.activeMedia.repeatMode)

        val apps = JSONArray()
        state.availableMediaApps.forEach { (pkg, label) ->
            apps.put(JSONObject().put("pkg", pkg).put("label", label))
        }

        val routes = JSONArray()
        state.audioOutputs.forEach { r ->
            routes.put(
                JSONObject()
                    .put("id", r.id)
                    .put("label", r.label)
                    .put("type", r.type)
                    .put("active", r.isActive)
            )
        }

        val appVols = JSONArray()
        state.appVolumes.forEach { a ->
            appVols.put(
                JSONObject()
                    .put("pkg", a.packageName)
                    .put("label", a.label)
                    .put("vol", a.volumePercent)
                    .put("muted", a.isMuted)
                    .put("playing", a.isPlaying)
                    .put("fine", a.supportsFineVolume)
            )
        }

        return JSONObject()
            .put("volumes", vols)
            .put("ringer", state.ringerMode.value)
            .put("zen", state.dndMode.zenValue)
            .put("media", media)
            .put("mediaApps", apps)
            .put("outputs", routes)
            .put("canSwitchOutput", state.audioOutputSwitchingSupported)
            .put("appVolumes", appVols)
            .put("perAppVolumeSupported", state.perAppVolumeSupported)
    }

    fun decodeSoundMedia(obj: JSONObject, fallback: SoundMediaState): SoundMediaState {
        val volMap = fallback.volumes.toMutableMap()
        val vols = obj.optJSONArray("volumes")
        if (vols != null) {
            for (i in 0 until vols.length()) {
                val item = vols.optJSONObject(i) ?: continue
                val id = item.optInt("id", -1)
                val type = VolumeStreamType.entries.firstOrNull { it.streamId == id } ?: continue
                val min = item.optInt("min", 0)
                val max = item.optInt("max", 15).coerceAtLeast(1)
                val cur = item.optInt("cur", 0).coerceIn(min, max)
                volMap[type] = VolumeStreamState(type = type, current = cur, min = min, max = max)
            }
        }
        val m = obj.optJSONObject("media")
        val media = if (m != null) {
            val dur = m.optLong("dur", 0L)
            val pos = m.optLong("pos", 0L)
            val playing = m.optBoolean("playing", false)
            val hasTimeline = m.optLong("capturedAtElapsedMs", -1L).let { it > 0L } || dur > 0L || pos > 0L
            MediaSessionInfo(
                packageName = m.optString("pkg"),
                appLabel = m.optString("app"),
                title = m.optString("title"),
                artist = m.optString("artist"),
                album = m.optString("album"),
                artworkUri = m.optString("artUri").takeIf { it.isNotBlank() },
                isPlaying = playing,
                positionMs = pos,
                durationMs = dur,
                playbackSpeed = m.optDouble("speed", 1.0).toFloat(),
                capturedAtElapsedMs = if (playing && hasTimeline) android.os.SystemClock.elapsedRealtime() else 0L,
                shuffleEnabled = m.optBoolean("shuffle", false),
                repeatMode = m.optInt("repeat", 0)
            )
        } else {
            fallback.activeMedia
        }

        val appList = buildList {
            val arr = obj.optJSONArray("mediaApps")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val pkg = item.optString("pkg")
                    if (pkg.isNotBlank()) add(pkg to item.optString("label", pkg))
                }
            }
        }

        val outputs = buildList {
            val arr = obj.optJSONArray("outputs")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    add(
                        AudioOutputRoute(
                            id = item.optString("id"),
                            label = item.optString("label"),
                            type = item.optString("type", "SPEAKER"),
                            isActive = item.optBoolean("active", false)
                        )
                    )
                }
            }
        }

        val appVolList = buildList {
            val arr = obj.optJSONArray("appVolumes")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val pkg = item.optString("pkg")
                    if (pkg.isNotBlank()) {
                        add(
                            AppAudioState(
                                packageName = pkg,
                                label = item.optString("label", pkg.substringAfterLast('.')),
                                volumePercent = item.optInt("vol", 100).coerceIn(0, 100),
                                isMuted = item.optBoolean("muted", false),
                                isPlaying = item.optBoolean("playing", false),
                                supportsFineVolume = item.optBoolean("fine", false)
                            )
                        )
                    }
                }
            }
        }

        return fallback.copy(
            volumes = volMap,
            ringerMode = RingerMode.fromInt(obj.optInt("ringer", fallback.ringerMode.value)),
            dndMode = DndMode.fromZenInt(obj.optInt("zen", fallback.dndMode.zenValue)),
            activeMedia = media,
            availableMediaApps = appList.ifEmpty { fallback.availableMediaApps },
            audioOutputs = outputs,
            audioOutputSwitchingSupported = obj.optBoolean("canSwitchOutput", outputs.isNotEmpty()),
            appVolumes = appVolList,
            perAppVolumeSupported = obj.optBoolean("perAppVolumeSupported", appVolList.isNotEmpty())
        )
    }

    fun encodeDisplay(state: DisplayControlState): JSONObject {
        val rates = JSONArray()
        state.supportedRefreshRatesHz.forEach { rates.put(it) }
        return JSONObject()
            .put("brightness", state.brightness)
            .put("autoBrightness", state.autoBrightness)
            .put("timeoutMs", state.screenTimeoutMs)
            .put("autoRotation", state.autoRotation)
            .put("orientation", state.forcedOrientation.rotationValue)
            .put("darkMode", state.darkMode.cmdArg)
            .put("nightLight", state.nightLightEnabled)
            .put("physRes", state.physicalResolution)
            .put("overRes", state.overrideResolution ?: "")
            .put("physDens", state.physicalDensity)
            .put("overDens", state.overrideDensity ?: 0)
            .put("activeHz", state.activeRefreshRateHz.toDouble())
            .put("peakHz", state.peakRefreshRateHz.toDouble())
            .put("rates", rates)
            .put("awake", state.isScreenAwake)
            .put("keepAwake", state.keepScreenAwake)
            .put("extraDim", state.extraDimEnabled)
            .put("extraDimLvl", state.extraDimIntensity)
            .put("aodSup", state.aodSupported)
            .put("aod", state.aodEnabled)
    }

    fun decodeDisplay(obj: JSONObject, fallback: DisplayControlState): DisplayControlState {
        val rates = buildList {
            val arr = obj.optJSONArray("rates")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val v = arr.optInt(i, 0)
                    if (v in 24..240) add(v)
                }
            }
        }
        val darkStr = obj.optString("darkMode", fallback.darkMode.cmdArg)
        val darkMode = DarkModeState.entries.firstOrNull { it.cmdArg == darkStr } ?: fallback.darkMode
        val overRes = obj.optString("overRes", "").takeIf { it.isNotBlank() }
        val overDens = obj.optInt("overDens", 0).takeIf { it > 0 }
        return DisplayControlState(
            brightness = obj.optInt("brightness", fallback.brightness).coerceIn(0, 255),
            autoBrightness = obj.optBoolean("autoBrightness", fallback.autoBrightness),
            screenTimeoutMs = obj.optLong("timeoutMs", fallback.screenTimeoutMs).coerceAtLeast(10_000L),
            autoRotation = obj.optBoolean("autoRotation", fallback.autoRotation),
            forcedOrientation = ForcedOrientation.fromInt(obj.optInt("orientation", fallback.forcedOrientation.rotationValue)),
            darkMode = darkMode,
            nightLightEnabled = obj.optBoolean("nightLight", fallback.nightLightEnabled),
            physicalResolution = obj.optString("physRes", fallback.physicalResolution),
            overrideResolution = overRes,
            physicalDensity = obj.optInt("physDens", fallback.physicalDensity),
            overrideDensity = overDens,
            activeRefreshRateHz = obj.optDouble("activeHz", fallback.activeRefreshRateHz.toDouble()).toFloat(),
            peakRefreshRateHz = obj.optDouble("peakHz", fallback.peakRefreshRateHz.toDouble()).toFloat(),
            supportedRefreshRatesHz = rates.ifEmpty { listOf(60) },
            isScreenAwake = obj.optBoolean("awake", fallback.isScreenAwake),
            keepScreenAwake = obj.optBoolean("keepAwake", fallback.keepScreenAwake),
            extraDimEnabled = obj.optBoolean("extraDim", fallback.extraDimEnabled),
            extraDimIntensity = obj.optInt("extraDimLvl", fallback.extraDimIntensity).coerceIn(0, 100),
            aodSupported = obj.optBoolean("aodSup", fallback.aodSupported),
            aodEnabled = obj.optBoolean("aod", fallback.aodEnabled)
        )
    }

    fun encodePowerSystem(state: PowerSystemState): JSONObject = JSONObject()
        .put("battPct", state.batteryPercent)
        .put("charging", state.isCharging)
        .put("source", state.chargingSource)
        .put("battTemp", state.batteryTempC?.toDouble() ?: -999.0)
        .put("estDur", state.estimatedBatteryDuration)
        .put("saver", state.batterySaverEnabled)
        .put("storUsed", state.storageUsedBytes)
        .put("storTot", state.storageTotalBytes)
        .put("ramUsed", state.ramUsedBytes)
        .put("ramTot", state.ramTotalBytes)
        .put("cpuTemp", state.cpuTempC?.toDouble() ?: -999.0)
        .put("thermal", state.thermalStatus.level)
        .put("uptime", state.uptimeSeconds)

    fun decodePowerSystem(obj: JSONObject, fallback: PowerSystemState): PowerSystemState {
        val battTemp = obj.optDouble("battTemp", -999.0).let { if (it < -100) null else it.toFloat() }
        val cpuTemp = obj.optDouble("cpuTemp", -999.0).let { if (it < -100) null else it.toFloat() }
        return fallback.copy(
            batteryPercent = obj.optInt("battPct", fallback.batteryPercent),
            isCharging = obj.optBoolean("charging", fallback.isCharging),
            chargingSource = obj.optString("source", fallback.chargingSource),
            batteryTempC = battTemp,
            estimatedBatteryDuration = obj.optString("estDur", fallback.estimatedBatteryDuration),
            batterySaverEnabled = obj.optBoolean("saver", fallback.batterySaverEnabled),
            storageUsedBytes = obj.optLong("storUsed", fallback.storageUsedBytes),
            storageTotalBytes = obj.optLong("storTot", fallback.storageTotalBytes),
            ramUsedBytes = obj.optLong("ramUsed", fallback.ramUsedBytes),
            ramTotalBytes = obj.optLong("ramTot", fallback.ramTotalBytes),
            cpuTempC = cpuTemp,
            thermalStatus = ThermalThrottleStatus.fromLevel(obj.optInt("thermal", fallback.thermalStatus.level)),
            uptimeSeconds = obj.optLong("uptime", fallback.uptimeSeconds)
        )
    }

    fun encodeManagedApps(apps: List<ManagedAppInfo>): JSONArray {
        val arr = JSONArray()
        apps.forEach { a ->
            arr.put(
                JSONObject()
                    .put("pkg", a.packageName)
                    .put("label", a.label)
                    .put("sys", a.isSystem)
                    .put("dis", a.isDisabled)
            )
        }
        return arr
    }

    fun decodeManagedApps(arr: JSONArray): List<ManagedAppInfo> = buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val pkg = obj.optString("pkg")
            if (pkg.isBlank()) continue
            add(
                ManagedAppInfo(
                    packageName = pkg,
                    label = obj.optString("label", pkg),
                    isSystem = obj.optBoolean("sys", false),
                    isDisabled = obj.optBoolean("dis", false)
                )
            )
        }
    }

    fun encodeRunningServices(services: List<RunningServiceInfo>): JSONArray {
        val arr = JSONArray()
        services.forEach { s ->
            arr.put(
                JSONObject()
                    .put("pkg", s.packageName)
                    .put("cls", s.serviceClass)
                    .put("proc", s.processName)
                    .put("pid", s.pid ?: -1)
                    .put("fg", s.isForeground)
            )
        }
        return arr
    }

    fun decodeRunningServices(arr: JSONArray): List<RunningServiceInfo> = buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val pkg = obj.optString("pkg")
            val cls = obj.optString("cls")
            if (pkg.isBlank() || cls.isBlank()) continue
            val pid = obj.optInt("pid", -1).takeIf { it > 0 }
            add(
                RunningServiceInfo(
                    packageName = pkg,
                    serviceClass = cls,
                    processName = obj.optString("proc", pkg),
                    pid = pid,
                    isForeground = obj.optBoolean("fg", false)
                )
            )
        }
    }

    fun encodeQuickToggles(state: QuickTogglesState): JSONObject = JSONObject()
        .put("wifi", state.wifiEnabled)
        .put("bt", state.bluetoothEnabled)
        .put("mobileData", state.mobileDataEnabled)
        .put("flashlight", state.flashlightEnabled)
        .put("tether", state.tetherEnabled)
        .put("wifiSsid", state.wifiSsid)
        .put("localIp", state.localIp)

    fun decodeQuickToggles(obj: JSONObject, fallback: QuickTogglesState): QuickTogglesState =
        fallback.copy(
            wifiEnabled = obj.optBoolean("wifi", fallback.wifiEnabled),
            bluetoothEnabled = obj.optBoolean("bt", fallback.bluetoothEnabled),
            mobileDataEnabled = obj.optBoolean("mobileData", fallback.mobileDataEnabled),
            flashlightEnabled = obj.optBoolean("flashlight", fallback.flashlightEnabled),
            tetherEnabled = obj.optBoolean("tether", fallback.tetherEnabled),
            wifiSsid = obj.optString("wifiSsid", fallback.wifiSsid),
            localIp = obj.optString("localIp", fallback.localIp)
        )
}
