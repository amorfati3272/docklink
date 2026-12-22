package com.example.core.wear

import com.example.core.model.RemoteMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class WearHubSnapshot(
    val adbState: String = "DISCONNECTED",
    val targetModel: String = "No Target",
    val targetBatteryPct: Int = -1,
    val activeModeId: String = RemoteMode.VIRTUAL_DISPLAY.id,
    val activeModeTitle: String = RemoteMode.VIRTUAL_DISPLAY.title,
    val isStreaming: Boolean = false,
    val fps: String = "0.0",
    val latencyMs: String = "0.0",
    val dockBatteryPct: Int = -1,
    val tailscaleActive: Boolean = false
)

data class WatchSyncPayload(
    val themeModeId: String = "dark",
    val accentPresetId: String = "duckling",
    val homePcMacConfigured: Boolean = false,
    val shortcuts: List<com.example.data.SyncedWatchShortcut> = emptyList(),
    val skippedShortcutCount: Int = 0
) {
    val isPartial: Boolean get() = skippedShortcutCount > 0
}

/**
 * Lightweight OkHttp client used by the Wear OS Watch Remote UI to monitor and control
 * a remote DockLink Web Hub running on a Phone, Tablet, or Android TV over Wi-Fi or Tailscale.
 */
class WearHubClient(
    private val httpClient: OkHttpClient = com.example.core.network.DockHttpClients.shared
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun baseUrl(host: String, port: Int): String {
        val trimmed = host.trim()
        val explicitHttps = trimmed.startsWith("https://", ignoreCase = true)
        val cleanHost = trimmed.removePrefix("http://").removePrefix("https://").substringBefore("/")
        val safePort = port.coerceIn(1024, 65535)
        val scheme = if (explicitHttps || !com.example.core.link.transports.LinkSecurityPolicy.isPrivateOrLocalHost(cleanHost)) {
            "https"
        } else {
            "http"
        }
        return "$scheme://$cleanHost:$safePort"
    }

    suspend fun fetchStatus(host: String, port: Int, pin: String): Result<WearHubSnapshot> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("${baseUrl(host, port)}/api/status")
                    .header("Authorization", "Bearer ${pin.trim()}")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("Hub HTTP ${res.code} (check PIN)")
                    val body = res.body?.string().orEmpty()
                    val root = JSONObject(body)
                    val dock = root.optJSONObject("dock")
                    val adb = root.optJSONObject("adb")
                    val stream = root.optJSONObject("stream")
                    WearHubSnapshot(
                        adbState = adb?.optString("state", "DISCONNECTED") ?: "DISCONNECTED",
                        targetModel = adb?.optString("model", "Unknown") ?: "Unknown",
                        targetBatteryPct = adb?.optInt("batteryPct", -1) ?: -1,
                        activeModeId = stream?.optString("mode", RemoteMode.VIRTUAL_DISPLAY.id)
                            ?: RemoteMode.VIRTUAL_DISPLAY.id,
                        activeModeTitle = stream?.optString("modeTitle", RemoteMode.VIRTUAL_DISPLAY.title)
                            ?: RemoteMode.VIRTUAL_DISPLAY.title,
                        isStreaming = stream?.optBoolean("active", false) ?: false,
                        fps = stream?.optString("fps", "0.0") ?: "0.0",
                        latencyMs = stream?.optString("latencyMs", "0.0") ?: "0.0",
                        dockBatteryPct = dock?.optInt("batteryPct", -1) ?: -1,
                        tailscaleActive = dock?.optBoolean("tailscaleActive", false) ?: false
                    )
                }
            }
        }

    suspend fun switchMode(host: String, port: Int, pin: String, mode: RemoteMode): Result<Unit> =
        postJson(host, port, pin, "/api/mode", JSONObject().put("mode", mode.id))

    suspend fun toggleStream(host: String, port: Int, pin: String): Result<Unit> =
        postJson(host, port, pin, "/api/stream/toggle", JSONObject())

    suspend fun sendKey(host: String, port: Int, pin: String, keyCode: Int): Result<Unit> =
        postJson(host, port, pin, "/api/input/key", JSONObject().put("keyCode", keyCode))

    suspend fun sendTap(host: String, port: Int, pin: String, x: Float, y: Float): Result<Unit> =
        postJson(host, port, pin, "/api/input/tap", JSONObject().put("x", x.toDouble()).put("y", y.toDouble()))

    suspend fun sendMouse(
        host: String,
        port: Int,
        pin: String,
        dx: Int = 0,
        dy: Int = 0,
        wheel: Int = 0,
        click: Int = 0
    ): Result<Unit> = postJson(
        host,
        port,
        pin,
        "/api/input/mouse",
        JSONObject()
            .put("dx", dx)
            .put("dy", dy)
            .put("wheel", wheel)
            .put("click", click)
    )

    suspend fun launchShortcut(host: String, port: Int, pin: String, shortcutId: String): Result<Unit> =
        postJson(host, port, pin, "/api/shortcut/launch", JSONObject().put("id", shortcutId))

    suspend fun pingDevice(host: String, port: Int, pin: String): Result<Unit> =
        postJson(host, port, pin, "/api/watch/ping", JSONObject())

    suspend fun fetchWatchSync(host: String, port: Int, pin: String): Result<WatchSyncPayload> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("${baseUrl(host, port)}/api/watch/sync")
                    .header("Authorization", "Bearer ${pin.trim()}")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("Hub HTTP ${res.code} (check PIN)")
                    val root = JSONObject(res.body?.string().orEmpty())
                    val arr = root.optJSONArray("shortcuts")
                    var skipped = 0
                    val shortcuts = buildList {
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val obj = arr.optJSONObject(i)
                                if (obj == null) {
                                    skipped++
                                    continue
                                }
                                val slug = obj.optString("slug").trim()
                                val title = obj.optString("title").trim()
                                if (slug.isNotBlank() && title.isNotBlank()) {
                                    add(
                                        com.example.data.SyncedWatchShortcut(
                                            slug = slug,
                                            title = title,
                                            category = obj.optString("category", "APP")
                                        )
                                    )
                                } else {
                                    skipped++
                                }
                            }
                        }
                    }
                    WatchSyncPayload(
                        themeModeId = root.optString("themeMode", "dark"),
                        accentPresetId = root.optString("accentPreset", "duckling"),
                        homePcMacConfigured = root.optBoolean("homePcMacConfigured", false),
                        shortcuts = shortcuts,
                        skippedShortcutCount = skipped
                    )
                }
            }
        }

    private suspend fun postJson(
        host: String,
        port: Int,
        pin: String,
        path: String,
        payload: JSONObject
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl(host, port)}$path")
                .header("Authorization", "Bearer ${pin.trim()}")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) error("Hub HTTP ${res.code}")
            }
        }
    }
}
