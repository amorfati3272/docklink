package com.example.core.integrations

import com.example.core.link.transports.LinkSecurityPolicy
import com.example.core.network.DockHttpClients
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

/**
 * Real HTTP client for the user's Tailscale Home Server dashboard backend
 * (`/monitor-api`, `/home.json`, `/telemetry.json`, `/network.json`).
 */
class HomeServerClient(
    private val httpClient: OkHttpClient = DockHttpClients.shared
) {

    data class PeerStatus(
        val name: String,
        val os: String,
        val ip: String,
        val online: Boolean?,
        val path: String
    )

    data class AppWidgetSummary(
        val key: String,
        val title: String,
        val headline: String,
        val detail: String,
        val isOk: Boolean
    )

    data class PingResult(
        val timestamp: String,
        val ip: String,
        val result: String
    )

    data class HomeSnapshot(
        val timestamp: String,
        val deviceName: String,
        val uptimeSeconds: Long?,
        val qbitPort: Int?,
        val tailscaleState: String,
        val tailscaleIp: String,
        val tailscaleDetail: String,
        val ports: Map<Int, String>,
        val apps: List<AppWidgetSummary>,
        val peers: List<PeerStatus>,
        val ping: PingResult?
    )

    data class DriveReading(
        val name: String,
        val freeGiB: Double?,
        val totalGiB: Double?,
        val percentUsed: Double?
    )

    data class TempReading(
        val name: String,
        val celsius: Double
    )

    data class TelemetrySnapshot(
        val timestamp: String,
        val computer: String,
        val uptimeSeconds: Long?,
        val cpuPercent: Double?,
        val cpuName: String,
        val gpuPercent: Double?,
        val gpuName: String,
        val gpuTempC: Double?,
        val vramUsedMiB: Double?,
        val vramTotalMiB: Double?,
        val ramPercent: Double?,
        val ramUsedGiB: Double?,
        val ramTotalGiB: Double?,
        val rxMbps: Double?,
        val txMbps: Double?,
        val readMBps: Double?,
        val writeMBps: Double?,
        val batteryPercent: Double?,
        val drives: List<DriveReading>,
        val temperatures: List<TempReading>
    )

    data class NetworkRow(
        val port: Int,
        val app: String,
        val pid: String,
        val address: String,
        val state: String,
        val remote: String,
        val remotePort: String,
        val scope: String
    )

    data class NetworkSnapshotData(
        val timestamp: String,
        val qbitPort: Int?,
        val errors: List<String>,
        val tcp: List<NetworkRow>,
        val udp: List<NetworkRow>,
        val connections: List<NetworkRow>
    )

    sealed interface ConnectionTestResult {
        data class DashboardApiReady(val baseUrl: String, val deviceName: String, val tailscaleIp: String) : ConnectionTestResult
        data class WebUiReachable(val baseUrl: String, val statusCode: Int) : ConnectionTestResult
        data class Unreachable(val baseUrl: String, val reason: String) : ConnectionTestResult
    }

    fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            val candidateHost = trimmed.substringBefore("/").substringBefore("?").substringBefore("#").substringBefore(":")
            val isTsNet = candidateHost.lowercase().endsWith(".ts.net")
            val scheme = when {
                isTsNet -> "https"
                LinkSecurityPolicy.isPrivateOrLocalHost(candidateHost) -> "http"
                else -> "https"
            }
            "$scheme://$trimmed"
        }
        return runCatching {
            val uri = URI(withScheme)
            val rawScheme = uri.scheme?.lowercase().orEmpty()
            val host = uri.host.orEmpty()
            if (rawScheme !in setOf("http", "https") || host.isBlank()) {
                return@runCatching ""
            }
            val effectiveScheme = if (rawScheme == "http" && !LinkSecurityPolicy.isPrivateOrLocalHost(host)) {
                // Upgrade public internet hosts to HTTPS automatically to avoid cleartext exposure
                "https"
            } else {
                rawScheme
            }
            val portPart = if (uri.port in 1..65535) ":${uri.port}" else ""
            val rawPath = uri.rawPath.orEmpty().trimEnd('/')
            val cleanedPath = if (rawPath.isNotEmpty()) {
                val lastSeg = rawPath.substringAfterLast('/')
                if (lastSeg.endsWith(".html", ignoreCase = true) || lastSeg.endsWith(".htm", ignoreCase = true)) {
                    rawPath.substringBeforeLast('/', "").trimEnd('/')
                } else {
                    rawPath
                }
            } else {
                ""
            }
            "$effectiveScheme://$host$portPart$cleanedPath"
        }.getOrDefault("")
    }

    fun extractHost(rawBaseUrl: String): String {
        val normalized = normalizeBaseUrl(rawBaseUrl)
        if (normalized.isBlank()) return ""
        return runCatching { URI(normalized).host.orEmpty() }.getOrDefault("")
    }

    suspend fun testConnection(rawUrl: String): ConnectionTestResult = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(rawUrl)
        if (base.isBlank()) {
            return@withContext ConnectionTestResult.Unreachable("", "Enter a valid http(s) URL, *.ts.net host, or Tailscale IP")
        }
        val snapRes = fetchHomeSnapshot(base)
        if (snapRes.isSuccess) {
            val snap = snapRes.getOrThrow()
            return@withContext ConnectionTestResult.DashboardApiReady(
                baseUrl = base,
                deviceName = snap.deviceName,
                tailscaleIp = snap.tailscaleIp
            )
        }
        // Fallback probe: check if the Web UI itself responds (e.g. static Tailscale Serve page)
        val probeUrl = runCatching {
            val trimmed = rawUrl.trim()
            val candidate = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) trimmed else base
            val uri = URI(candidate)
            if (uri.scheme?.lowercase() in setOf("http", "https") && !uri.host.isNullOrBlank()) candidate else base
        }.getOrDefault(base)

        val webRes = runCatching {
            val req = Request.Builder()
                .url(probeUrl)
                .header("Cache-Control", "no-store")
                .get()
                .build()
            httpClient.newCall(req).execute().use { res -> res.code }
        }
        val code = webRes.getOrNull()
        if (code != null && code in 200..399) {
            ConnectionTestResult.WebUiReachable(baseUrl = base, statusCode = code)
        } else {
            val errMsg = webRes.exceptionOrNull()?.message
                ?: snapRes.exceptionOrNull()?.message
                ?: "Unreachable (check Tailscale VPN connection)"
            ConnectionTestResult.Unreachable(baseUrl = base, reason = errMsg)
        }
    }

    suspend fun fetchHomeSnapshot(rawBaseUrl: String): Result<HomeSnapshot> = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(rawBaseUrl)
        if (base.isBlank()) return@withContext Result.failure(IllegalArgumentException("Enter a Home Server URL or Tailscale IP"))
        runCatching {
            runCatching { postHeartbeat(base, action = "home") }
            val body = httpGet("$base/home.json")
            parseHomeSnapshot(JSONObject(body), extractHost(base))
        }
    }

    suspend fun fetchTelemetry(rawBaseUrl: String): Result<TelemetrySnapshot> = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(rawBaseUrl)
        if (base.isBlank()) return@withContext Result.failure(IllegalArgumentException("Home Server URL not configured"))
        runCatching {
            runCatching { postHeartbeat(base, action = null) }
            val body = httpGet("$base/telemetry.json")
            parseTelemetry(JSONObject(body), extractHost(base))
        }
    }

    suspend fun fetchNetwork(rawBaseUrl: String): Result<NetworkSnapshotData> = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(rawBaseUrl)
        if (base.isBlank()) return@withContext Result.failure(IllegalArgumentException("Home Server URL not configured"))
        runCatching {
            runCatching { postHeartbeat(base, action = "network") }
            val body = httpGet("$base/network.json")
            parseNetwork(JSONObject(body))
        }
    }

    suspend fun requestPeerPing(rawBaseUrl: String, peerIp: String): Result<Unit> = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(rawBaseUrl)
        if (base.isBlank()) return@withContext Result.failure(IllegalArgumentException("Home Server URL not configured"))
        runCatching {
            postHeartbeat(base, action = "ping", peerIp = peerIp.trim())
        }
    }

    private fun postHeartbeat(baseUrl: String, action: String?, peerIp: String? = null) {
        val reqBuilder = Request.Builder()
            .url("$baseUrl/monitor-api")
            .header("X-HomeServer-Monitor", "1")
            .post(ByteArray(0).toRequestBody(null))
        if (!action.isNullOrBlank()) {
            reqBuilder.header("X-HomeServer-Action", action)
        }
        if (!peerIp.isNullOrBlank()) {
            reqBuilder.header("X-HomeServer-Peer", peerIp)
        }
        httpClient.newCall(reqBuilder.build()).execute().use { res ->
            if (res.code != 204 && !res.isSuccessful) {
                throw IllegalStateException("Heartbeat HTTP ${res.code}")
            }
        }
    }

    private fun httpGet(urlString: String): String {
        val req = Request.Builder()
            .url(urlString)
            .header("Cache-Control", "no-store")
            .get()
            .build()
        httpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                throw IllegalStateException("HTTP ${res.code}")
            }
            return res.body?.string().orEmpty()
        }
    }

    private fun parseHomeSnapshot(json: JSONObject, fallbackHost: String): HomeSnapshot {
        val ts = json.optJSONObject("tailscale") ?: JSONObject()
        val portsObj = json.optJSONObject("ports") ?: JSONObject()
        val ports = LinkedHashMap<Int, String>()
        portsObj.keys().forEach { k ->
            val port = k.toIntOrNull()
            if (port != null) {
                ports[port] = portsObj.optString(k, "")
            }
        }

        val peersArr = ts.optJSONArray("peers") ?: JSONArray()
        val peers = buildList {
            for (i in 0 until peersArr.length()) {
                val p = peersArr.optJSONObject(i) ?: continue
                val ip = p.optString("ip", "")
                val online = if (p.has("online") && !p.isNull("online")) p.optBoolean("online") else null
                add(
                    PeerStatus(
                        name = p.optString("name", "").ifBlank { ip },
                        os = p.optString("os", ""),
                        ip = ip,
                        online = online,
                        path = p.optString("path", "")
                    )
                )
            }
        }

        val appsObj = json.optJSONObject("apps") ?: JSONObject()
        val apps = listOf(
            parseAppWidget("qbit", "qBittorrent", appsObj.optJSONObject("qbit")),
            parseAppWidget("jellyfin", "Jellyfin", appsObj.optJSONObject("jellyfin")),
            parseAppWidget("ollama", "Ollama", appsObj.optJSONObject("ollama")),
            parseAppWidget("torbox", "TorBox", appsObj.optJSONObject("torbox"))
        )

        val pingObj = json.optJSONObject("ping")
        val ping = pingObj?.let {
            val ip = it.optString("ip", "")
            val res = it.optString("result", "")
            if (ip.isNotBlank() || res.isNotBlank()) {
                PingResult(
                    timestamp = it.optString("timestamp", ""),
                    ip = ip,
                    result = res
                )
            } else null
        }

        val qbitPort = json.optInt("qbitPort", -1).takeIf { it in 1..65535 }
        return HomeSnapshot(
            timestamp = json.optString("timestamp", ""),
            deviceName = json.optString("device", "").ifBlank { fallbackHost.ifBlank { "Home PC" } },
            uptimeSeconds = json.optDoubleOrNull("uptimeSeconds")?.toLong(),
            qbitPort = qbitPort,
            tailscaleState = ts.optString("state", "Unavailable"),
            tailscaleIp = ts.optString("ip", ""),
            tailscaleDetail = ts.optString("detail", ""),
            ports = ports,
            apps = apps,
            peers = peers,
            ping = ping
        )
    }

    private fun parseAppWidget(key: String, title: String, obj: JSONObject?): AppWidgetSummary {
        if (obj == null) {
            return AppWidgetSummary(key, title, "—", "Unavailable", false)
        }
        val state = obj.optString("state", "Unavailable")
        if (state != "ok") {
            val detail = obj.optString("detail", "")
            return AppWidgetSummary(
                key = key,
                title = title,
                headline = "—",
                detail = listOf(state, detail).filter { it.isNotBlank() }.joinToString(" · "),
                isOk = false
            )
        }
        return when (key) {
            "qbit" -> {
                val downloading = obj.optInt("downloading", 0)
                val down = formatMBps(obj.optDoubleOrNull("downBytes"))
                val up = formatMBps(obj.optDoubleOrNull("upBytes"))
                AppWidgetSummary(key, title, "$downloading active", "↓ $down · ↑ $up", true)
            }
            "jellyfin" -> {
                val streams = obj.optInt("streams", 0)
                val transcoding = obj.optInt("transcoding", 0)
                val paused = obj.optInt("paused", 0)
                AppWidgetSummary(key, title, "$streams playing", "$transcoding transcoding · $paused paused", true)
            }
            "ollama" -> {
                val models = obj.optJSONArray("models") ?: JSONArray()
                val names = buildList {
                    for (i in 0 until models.length()) {
                        val m = models.optJSONObject(i) ?: continue
                        val n = m.optString("name", "Model")
                        val vram = m.optDoubleOrNull("vramBytes")
                        add(
                            if (vram != null) "$n (${"%.1f".format(vram / 1_073_741_824.0)} GiB)"
                            else n
                        )
                    }
                }
                AppWidgetSummary(
                    key = key,
                    title = title,
                    headline = "${models.length()} loaded",
                    detail = if (names.isEmpty()) "No loaded models" else names.joinToString(", "),
                    isOk = true
                )
            }
            else -> {
                val count = obj.optInt("count", 0)
                val limited = obj.optBoolean("limited", false)
                val complete = obj.optInt("complete", 0)
                val incomplete = obj.optInt("incomplete", 0)
                AppWidgetSummary(
                    key = key,
                    title = title,
                    headline = "${if (limited) "Latest " else ""}$count items",
                    detail = "$complete complete · $incomplete active",
                    isOk = true
                )
            }
        }
    }

    private fun parseTelemetry(json: JSONObject, fallbackHost: String): TelemetrySnapshot {
        val g = json.optJSONObject("gpu") ?: JSONObject()
        val m = json.optJSONObject("memory") ?: JSONObject()
        val n = json.optJSONObject("network") ?: JSONObject()
        val io = json.optJSONObject("diskIO") ?: JSONObject()
        val s = json.optJSONObject("details") ?: JSONObject()

        val drivesArr = s.optJSONArray("drives") ?: JSONArray()
        val drives = buildList {
            for (i in 0 until drivesArr.length()) {
                val d = drivesArr.optJSONObject(i) ?: continue
                add(
                    DriveReading(
                        name = d.optString("name", "Drive"),
                        freeGiB = d.optDoubleOrNull("freeGiB"),
                        totalGiB = d.optDoubleOrNull("totalGiB"),
                        percentUsed = d.optDoubleOrNull("percent")
                    )
                )
            }
        }

        val tempsArr = s.optJSONArray("temperatures") ?: JSONArray()
        val temps = buildList {
            for (i in 0 until tempsArr.length()) {
                val t = tempsArr.optJSONObject(i) ?: continue
                val value = t.optDoubleOrNull("value") ?: continue
                add(TempReading(t.optString("name", "Sensor"), value))
            }
        }

        return TelemetrySnapshot(
            timestamp = json.optString("timestamp", ""),
            computer = json.optString("computer", "").ifBlank { fallbackHost.ifBlank { "Home PC" } },
            uptimeSeconds = json.optDoubleOrNull("uptimeSeconds")?.toLong(),
            cpuPercent = json.optDoubleOrNull("cpu"),
            cpuName = s.optString("cpuName", ""),
            gpuPercent = g.optDoubleOrNull("percent"),
            gpuName = g.optString("name", ""),
            gpuTempC = g.optDoubleOrNull("temperature"),
            vramUsedMiB = g.optDoubleOrNull("usedMiB"),
            vramTotalMiB = g.optDoubleOrNull("totalMiB"),
            ramPercent = m.optDoubleOrNull("percent"),
            ramUsedGiB = m.optDoubleOrNull("usedGiB"),
            ramTotalGiB = m.optDoubleOrNull("totalGiB"),
            rxMbps = n.optDoubleOrNull("rxMbps"),
            txMbps = n.optDoubleOrNull("txMbps"),
            readMBps = io.optDoubleOrNull("readMBps"),
            writeMBps = io.optDoubleOrNull("writeMBps"),
            batteryPercent = s.optDoubleOrNull("battery"),
            drives = drives,
            temperatures = temps
        )
    }

    private fun parseNetwork(json: JSONObject): NetworkSnapshotData {
        val errorsArr = json.optJSONArray("errors") ?: JSONArray()
        val errors = buildList {
            for (i in 0 until errorsArr.length()) {
                val msg = errorsArr.optString(i, "")
                if (msg.isNotBlank()) add(msg)
            }
        }
        return NetworkSnapshotData(
            timestamp = json.optString("timestamp", ""),
            qbitPort = json.optInt("qbitPort", -1).takeIf { it in 1..65535 },
            errors = errors,
            tcp = parseNetRows(json.optJSONArray("tcp")),
            udp = parseNetRows(json.optJSONArray("udp")),
            connections = parseNetRows(json.optJSONArray("connections"))
        )
    }

    private fun parseNetRows(arr: JSONArray?): List<NetworkRow> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val r = arr.optJSONObject(i) ?: continue
                val addr = r.optString("address", "")
                add(
                    NetworkRow(
                        port = r.optInt("port", 0),
                        app = r.optString("app", "unknown"),
                        pid = r.opt("pid")?.toString().orEmpty(),
                        address = addr,
                        state = r.optString("state", ""),
                        remote = r.optString("remote", ""),
                        remotePort = r.opt("remotePort")?.toString().orEmpty(),
                        scope = classifyScope(addr)
                    )
                )
            }
        }
    }

    private fun classifyScope(address: String): String {
        val a = address.lowercase()
        if (a == "127.0.0.1" || a == "::1" || a.startsWith("127.")) return "loopback"
        if (a == "0.0.0.0" || a == "::") return "wildcard"
        if (a.startsWith("fd7a:115c:a1e0:")) return "tailnet"
        if (a.startsWith("100.")) {
            val second = a.split('.').getOrNull(1)?.toIntOrNull()
            if (second != null && second in 64..127) return "tailnet"
        }
        return "other"
    }

    private fun formatMBps(bytesPerSec: Double?): String {
        if (bytesPerSec == null || !bytesPerSec.isFinite()) return "—"
        return "${"%.2f".format(bytesPerSec / 1_000_000.0)} MB/s"
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val v = optDouble(key, Double.NaN)
        return if (v.isFinite()) v else null
    }

    companion object {
        private const val TIMEOUT_MS = 6_000

        fun formatUptime(seconds: Long?): String {
            if (seconds == null || seconds < 0L) return "—"
            val days = seconds / 86_400
            val hours = (seconds % 86_400) / 3_600
            val mins = (seconds % 3_600) / 60
            return "${days}d ${hours}h ${mins}m"
        }
    }
}
