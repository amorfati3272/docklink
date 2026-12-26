package com.example.core.link

import android.app.ActivityManager
import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import com.example.core.model.DeviceRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

const val DOCKLINK_TELEMETRY_INTERVAL_MS: Long = 5L * 60L * 1000L

/**
 * Lightweight telemetry snapshot collected locally (every 5 min + on app open / peer request)
 * or gathered concurrently from other DockLink devices over LAN / Tailscale / ADB.
 */
data class PeerDeviceTelemetry(
    val deviceKey: String,
    val deviceName: String,
    val deviceModel: String = "",
    val role: DeviceRole = DeviceRole.OTHER,
    val endpoint: String = "",
    val batteryPercent: Int = -1,
    val isCharging: Boolean = false,
    val batteryTempC: Float? = null,
    val networkType: String = "",
    val wifiSsid: String = "",
    val wifiSpeedMbps: Int? = null,
    val wifiSignalLevel: Int? = null,
    val ipAddress: String = "",
    val androidVersion: String = "",
    val ramUsedPercent: Int? = null,
    val freeStorageGb: Float? = null,
    val permissionAllowed: Boolean = true,
    val isOnline: Boolean = false,
    val source: String = "cached",
    val error: String? = null,
    val updatedAtMs: Long = 0L
) {
    fun batteryLabel(): String = if (batteryPercent in 0..100) {
        if (isCharging) "$batteryPercent%+" else "$batteryPercent%"
    } else {
        "—"
    }

    fun networkLabel(): String = buildString {
        if (networkType.isNotBlank()) append(networkType)
        if (wifiSpeedMbps != null && wifiSpeedMbps > 0) {
            if (isNotEmpty()) append(' ')
            append("${wifiSpeedMbps}M")
        }
        if (isEmpty() && ipAddress.isNotBlank()) append(ipAddress)
    }.ifBlank { if (isOnline) "Connected" else "Offline" }

    fun compactSummary(): String = buildList {
        if (batteryPercent in 0..100) add("Bat ${batteryLabel()}")
        if (networkType.isNotBlank() || wifiSpeedMbps != null) add(networkLabel())
        batteryTempC?.takeIf { it > 0f }?.let { add("${it.toInt()}°C") }
        androidVersion.takeIf { it.isNotBlank() && it != "-" }?.let { add("A$it") }
        ramUsedPercent?.takeIf { it in 0..100 }?.let { add("RAM $it%") }
    }.joinToString(" · ").ifBlank { error ?: if (isOnline) "Online" else "No telemetry yet" }

    fun toJson(): JSONObject = JSONObject().apply {
        put("deviceKey", deviceKey)
        put("deviceName", deviceName)
        put("deviceModel", deviceModel)
        put("role", role.id)
        put("endpoint", endpoint)
        put("batteryPercent", batteryPercent)
        put("isCharging", isCharging)
        if (batteryTempC != null) put("batteryTempC", batteryTempC.toDouble())
        put("networkType", networkType)
        put("wifiSsid", wifiSsid)
        if (wifiSpeedMbps != null) put("wifiSpeedMbps", wifiSpeedMbps)
        if (wifiSignalLevel != null) put("wifiSignalLevel", wifiSignalLevel)
        put("ipAddress", ipAddress)
        put("androidVersion", androidVersion)
        if (ramUsedPercent != null) put("ramUsedPercent", ramUsedPercent)
        if (freeStorageGb != null) put("freeStorageGb", freeStorageGb.toDouble())
        put("permissionAllowed", permissionAllowed)
        put("isOnline", isOnline)
        put("source", source)
        if (!error.isNullOrBlank()) put("error", error)
        put("updatedAtMs", updatedAtMs)
    }

    companion object {
        fun fromJson(obj: JSONObject, fallbackKey: String = "", fallbackName: String = ""): PeerDeviceTelemetry? {
            val key = obj.optString("deviceKey", fallbackKey).trim()
            val name = obj.optString("deviceName", fallbackName).trim()
            if (key.isBlank() && name.isBlank()) return null
            val tempRaw = if (obj.has("batteryTempC") && !obj.isNull("batteryTempC")) {
                obj.optDouble("batteryTempC", -1.0).toFloat().takeIf { it > 0f && it < 120f }
            } else null
            val speedRaw = if (obj.has("wifiSpeedMbps") && !obj.isNull("wifiSpeedMbps")) {
                obj.optInt("wifiSpeedMbps", -1).takeIf { it > 0 }
            } else null
            val signalRaw = if (obj.has("wifiSignalLevel") && !obj.isNull("wifiSignalLevel")) {
                obj.optInt("wifiSignalLevel", -1).takeIf { it in 0..4 }
            } else null
            val ramRaw = if (obj.has("ramUsedPercent") && !obj.isNull("ramUsedPercent")) {
                obj.optInt("ramUsedPercent", -1).takeIf { it in 0..100 }
            } else null
            val storageRaw = if (obj.has("freeStorageGb") && !obj.isNull("freeStorageGb")) {
                obj.optDouble("freeStorageGb", -1.0).toFloat().takeIf { it >= 0f }
            } else null
            val roleId = obj.optString("role", "")
            val model = obj.optString("deviceModel", "")
            val inferredRole = if (roleId.isNotBlank()) {
                DeviceRole.fromId(roleId)
            } else {
                DeviceRole.infer(name = name, model = model)
            }
            return PeerDeviceTelemetry(
                deviceKey = key.ifBlank { name.lowercase(Locale.US) },
                deviceName = name.ifBlank { key },
                deviceModel = model,
                role = inferredRole,
                endpoint = obj.optString("endpoint", ""),
                batteryPercent = obj.optInt("batteryPercent", -1).coerceIn(-1, 100),
                isCharging = obj.optBoolean("isCharging", false),
                batteryTempC = tempRaw,
                networkType = obj.optString("networkType", ""),
                wifiSsid = obj.optString("wifiSsid", ""),
                wifiSpeedMbps = speedRaw,
                wifiSignalLevel = signalRaw,
                ipAddress = obj.optString("ipAddress", ""),
                androidVersion = obj.optString("androidVersion", ""),
                ramUsedPercent = ramRaw,
                freeStorageGb = storageRaw,
                permissionAllowed = obj.optBoolean("permissionAllowed", true),
                isOnline = obj.optBoolean("isOnline", false),
                source = obj.optString("source", "cached"),
                error = obj.optString("error", "").takeIf { it.isNotBlank() },
                updatedAtMs = obj.optLong("updatedAtMs", 0L)
            )
        }

        fun encodeMap(map: Map<String, PeerDeviceTelemetry>): String {
            val arr = JSONArray()
            map.values.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun decodeMap(raw: String): Map<String, PeerDeviceTelemetry> {
            if (raw.isBlank()) return emptyMap()
            return runCatching {
                val arr = JSONArray(raw)
                buildMap {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val parsed = fromJson(obj) ?: continue
                        put(parsed.deviceKey, parsed.copy(source = "cached", isOnline = false))
                    }
                }
            }.getOrDefault(emptyMap())
        }

        fun formatAge(updatedAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
            if (updatedAtMs <= 0L) return "never"
            val diffSec = ((nowMs - updatedAtMs).coerceAtLeast(0L)) / 1000L
            return when {
                diffSec < 15L -> "now"
                diffSec < 60L -> "${diffSec}s ago"
                diffSec < 3600L -> "${diffSec / 60L}m ago"
                diffSec < 86400L -> "${diffSec / 3600L}h ago"
                else -> "${diffSec / 86400L}d ago"
            }
        }
    }
}

data class TelemetryPollTarget(
    val deviceKey: String,
    val name: String,
    val role: DeviceRole,
    val host: String,
    val port: Int = 8765,
    val accessPin: String = "",
    val fallbackCached: PeerDeviceTelemetry? = null
)

/**
 * Collects compact local device telemetry using zero-extra-permission Android APIs.
 * Safe to run every 5 minutes, on first app open, and on demand when permitted peers ask.
 */
class LocalTelemetryCollector(private val context: Context) {

    fun collect(localDeviceKey: String = "local", localDisplayName: String = Build.MODEL.orEmpty()): PeerDeviceTelemetry {
        val now = System.currentTimeMillis()
        val localRole = inferLocalRole(context)
        val isTv = localRole == DeviceRole.TV
        val batteryIntent = if (!isTv) {
            runCatching {
                context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            }.getOrNull()
        } else null
        val bm = if (!isTv) context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager else null
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (isTv) {
            -1
        } else when {
            level >= 0 && scale > 0 -> ((level * 100f) / scale).toInt().coerceIn(0, 100)
            bm != null -> bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).takeIf { it in 0..100 } ?: -1
            else -> -1
        }
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = !isTv && (
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL ||
                (bm?.isCharging == true)
            )
        val tempTenths = if (!isTv) batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1 else -1
        val tempC = if (!isTv && tempTenths > 0) (tempTenths / 10f) else null

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeCaps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val networkType = when {
            activeCaps == null -> "Offline"
            activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) -> "Bluetooth"
            else -> "Online"
        }

        var wifiSpeed: Int? = null
        var wifiSignal: Int? = null
        var wifiSsid = ""
        if (networkType == "Wi-Fi") {
            runCatching {
                val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                @Suppress("DEPRECATION")
                val info = wm?.connectionInfo
                if (info != null) {
                    if (info.linkSpeed > 0) wifiSpeed = info.linkSpeed
                    val rssi = info.rssi
                    if (rssi != -127) {
                        wifiSignal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            wm.calculateSignalLevel(rssi).coerceIn(0, 4)
                        } else {
                            @Suppress("DEPRECATION")
                            WifiManager.calculateSignalLevel(rssi, 5).coerceIn(0, 4)
                        }
                    }
                    val rawSsid = info.ssid?.trim('"').orEmpty()
                    if (rawSsid.isNotBlank() && !rawSsid.equals("<unknown ssid>", ignoreCase = true)) {
                        wifiSsid = rawSsid
                    }
                }
            }
        }

        val localIp = resolveLocalIpv4()
        val ramPct = runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            if (am != null) {
                val mem = ActivityManager.MemoryInfo()
                am.getMemoryInfo(mem)
                if (mem.totalMem > 0L) {
                    (((mem.totalMem - mem.availMem).toDouble() / mem.totalMem.toDouble()) * 100.0)
                        .toInt()
                        .coerceIn(0, 100)
                } else null
            } else null
        }.getOrNull()

        val freeGb = runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            (stat.availableBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)).toFloat()
        }.getOrNull()

        val model = listOf(Build.MANUFACTURER.orEmpty(), Build.MODEL.orEmpty())
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .trim()

        return PeerDeviceTelemetry(
            deviceKey = localDeviceKey,
            deviceName = localDisplayName.ifBlank { model.ifBlank { "This Device" } },
            deviceModel = model,
            role = localRole,
            endpoint = localIp.ifBlank { "Local" },
            batteryPercent = batteryPct,
            isCharging = isCharging,
            batteryTempC = tempC,
            networkType = networkType,
            wifiSsid = wifiSsid,
            wifiSpeedMbps = wifiSpeed,
            wifiSignalLevel = wifiSignal,
            ipAddress = localIp,
            androidVersion = Build.VERSION.RELEASE.orEmpty(),
            ramUsedPercent = ramPct,
            freeStorageGb = freeGb,
            permissionAllowed = true,
            isOnline = true,
            source = "local",
            updatedAtMs = now
        )
    }

    private fun inferLocalRole(context: Context): DeviceRole {
        val pm = context.packageManager
        val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        return when {
            pm.hasSystemFeature("android.hardware.type.watch") -> DeviceRole.WATCH
            uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
                pm.hasSystemFeature("android.software.leanback") ||
                pm.hasSystemFeature("android.hardware.type.television") -> DeviceRole.TV
            context.resources.configuration.smallestScreenWidthDp >= 600 -> DeviceRole.TABLET
            else -> DeviceRole.PHONE
        }
    }

    private fun resolveLocalIpv4(): String = runCatching {
        val ifaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching ""
        var fallback = ""
        while (ifaces.hasMoreElements()) {
            val iface = ifaces.nextElement()
            if (!iface.isUp || iface.isLoopback) continue
            val addrs = iface.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress) {
                    val host = addr.hostAddress.orEmpty()
                    if (iface.name.startsWith("wlan") || iface.name.startsWith("eth")) return host
                    if (fallback.isBlank()) fallback = host
                }
            }
        }
        fallback
    }.getOrDefault("")
}

/**
 * Concurrently queries multiple known DockLink devices for lightweight battery / Wi-Fi /
 * device telemetry so one slow or offline device never blocks the rest of the fleet.
 */
class DockLinkPeerTelemetryPoller {

    suspend fun pollAllConcurrently(
        targets: List<TelemetryPollTarget>,
        requesterId: String,
        requesterName: String,
        perPeerTimeoutMs: Long = 2_800L
    ): List<PeerDeviceTelemetry> = coroutineScope {
        if (targets.isEmpty()) return@coroutineScope emptyList()
        targets.distinctBy { it.deviceKey }.map { target ->
            async(Dispatchers.IO) {
                withTimeoutOrNull(perPeerTimeoutMs) {
                    pollSinglePeer(target, requesterId, requesterName)
                } ?: fallbackOffline(target, "Timed out")
            }
        }.awaitAll()
    }

    private suspend fun pollSinglePeer(
        target: TelemetryPollTarget,
        requesterId: String,
        requesterName: String
    ): PeerDeviceTelemetry = withContext(Dispatchers.IO) {
        val host = target.host.trim()
        if (host.isBlank()) {
            return@withContext fallbackOffline(target, "No IP address")
        }
        val port = target.port.coerceIn(1, 65535)
        val encodedReqId = URLEncoder.encode(requesterId, "UTF-8")
        val encodedReqName = URLEncoder.encode(requesterName.take(48), "UTF-8")
        val url = URL("http://$host:$port/api/telemetry?requesterId=$encodedReqId&requesterName=$encodedReqName")

        var conn: HttpURLConnection? = null
        try {
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 2_000
                readTimeout = 2_200
                useCaches = false
                setRequestProperty("Accept", "application/json")
                if (target.accessPin.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer ${target.accessPin}")
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use(BufferedReader::readText) }.orEmpty()

            when (code) {
                in 200..299 -> {
                    val json = JSONObject(body)
                    val parsed = PeerDeviceTelemetry.fromJson(
                        obj = json,
                        fallbackKey = target.deviceKey,
                        fallbackName = target.name
                    )
                    parsed?.copy(
                        deviceKey = target.deviceKey,
                        deviceName = target.name.ifBlank { parsed.deviceName },
                        role = if (target.role != DeviceRole.OTHER) target.role else parsed.role,
                        endpoint = "$host:$port",
                        ipAddress = parsed.ipAddress.ifBlank { host },
                        permissionAllowed = true,
                        isOnline = true,
                        source = "http",
                        error = null,
                        updatedAtMs = if (parsed.updatedAtMs > 0L) parsed.updatedAtMs else System.currentTimeMillis()
                    ) ?: fallbackOffline(target, "Invalid telemetry payload")
                }
                403 -> fallbackOffline(target, "Permission revoked by peer", permissionAllowed = false)
                401 -> fallbackOffline(target, "Access PIN required")
                else -> fallbackOffline(target, "HTTP $code")
            }
        } catch (_: Exception) {
            fallbackOffline(target, "Failed to connect")
        } finally {
            conn?.disconnect()
        }
    }

    private fun fallbackOffline(
        target: TelemetryPollTarget,
        reason: String,
        permissionAllowed: Boolean = true
    ): PeerDeviceTelemetry {
        val cached = target.fallbackCached
        return if (cached != null && permissionAllowed) {
            cached.copy(
                deviceKey = target.deviceKey,
                deviceName = target.name.ifBlank { cached.deviceName },
                role = if (target.role != DeviceRole.OTHER) target.role else cached.role,
                endpoint = if (target.host.isNotBlank()) "${target.host}:${target.port}" else cached.endpoint,
                isOnline = false,
                source = "cached",
                permissionAllowed = true,
                error = reason
            )
        } else {
            PeerDeviceTelemetry(
                deviceKey = target.deviceKey,
                deviceName = target.name,
                role = target.role,
                endpoint = if (target.host.isNotBlank()) "${target.host}:${target.port}" else "",
                permissionAllowed = permissionAllowed,
                isOnline = false,
                source = if (!permissionAllowed) "revoked" else "offline",
                error = reason,
                updatedAtMs = cached?.updatedAtMs ?: 0L
            )
        }
    }
}
