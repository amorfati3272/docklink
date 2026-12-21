package com.example.core.syncthing

import com.example.core.network.DockHttpClients
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

enum class SyncthingRoute(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    LAN("lan", "LAN"),
    TAILNET("tailnet", "Tailnet"),
    WIREGUARD("wireguard", "WireGuard");

    fun resolveHost(lan: String, tailnet: String, wg: String): String = when (this) {
        LAN -> lan.trim().ifBlank { tailnet.trim().ifBlank { wg.trim() } }
        TAILNET -> tailnet.trim().ifBlank { wg.trim().ifBlank { lan.trim() } }
        WIREGUARD -> wg.trim().ifBlank { tailnet.trim().ifBlank { lan.trim() } }
        AUTO -> lan.trim().ifBlank { tailnet.trim().ifBlank { wg.trim() } }
    }

    companion object {
        fun fromId(id: String?): SyncthingRoute = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

data class SyncthingConfig(
    val route: SyncthingRoute = SyncthingRoute.AUTO,
    val lanHost: String = "",
    val tailnetHost: String = "",
    val wireguardHost: String = "",
    val port: Int = 8384,
    val useHttps: Boolean = false,
    val apiKey: String = "",
    val preferredAppPackage: String = ""
) {
    fun buildBaseUrl(fallbackLan: String = "", fallbackTailnet: String = "", fallbackWg: String = ""): String {
        val h = route.resolveHost(
            lan = lanHost.ifBlank { fallbackLan },
            tailnet = tailnetHost.ifBlank { fallbackTailnet },
            wg = wireguardHost.ifBlank { fallbackWg }
        ).ifBlank { "192.168.1.100" }
        val cleanHost = h.removePrefix("http://").removePrefix("https://").substringBefore('/').substringBefore(':')
        val scheme = if (useHttps) "https" else "http"
        return "$scheme://$cleanHost:${port.coerceIn(1, 65535)}"
    }
}

data class SyncthingFolderSummary(
    val id: String,
    val label: String,
    val path: String
)

data class SyncthingState(
    val isRefreshing: Boolean = false,
    val isOnline: Boolean = false,
    val myIdShort: String = "",
    val connectedPeers: Int = 0,
    val totalPeers: Int = 0,
    val folders: List<SyncthingFolderSummary> = emptyList(),
    val uptimeSec: Long? = null,
    val latencyMs: Long? = null,
    val lastUrl: String = "",
    val statusDetail: String = "Not checked",
    val error: String? = null
)

/**
 * Real Syncthing REST API client (`/rest/system/ping`, `/rest/system/status`,
 * `/rest/system/connections`, `/rest/config/folders`, `/rest/db/scan`).
 */
class SyncthingClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(SyncthingState())
    val state: StateFlow<SyncthingState> = _state.asStateFlow()

    private var refreshJob: Job? = null
    private var rescanJob: Job? = null
    private val refreshGen = AtomicLong(0L)

    fun refresh(
        config: SyncthingConfig,
        fallbackLan: String = "",
        fallbackTailnet: String = "",
        fallbackWg: String = "",
        onLog: (String) -> Unit = {}
    ) {
        val baseUrl = config.buildBaseUrl(fallbackLan, fallbackTailnet, fallbackWg)
        refreshJob?.cancel()
        val gen = refreshGen.incrementAndGet()
        _state.update { it.copy(isRefreshing = true, lastUrl = baseUrl, error = null) }

        refreshJob = scope.launch {
            try {
                val start = System.currentTimeMillis()
                val pingRes = runCatching {
                    val req = Request.Builder()
                        .url("$baseUrl/rest/system/ping")
                        .apply { if (config.apiKey.isNotBlank()) header("X-API-Key", config.apiKey.trim()) }
                        .get()
                        .build()
                    DockHttpClients.shared.newCall(req).execute().use { res -> res.isSuccessful }
                }
                if (pingRes.exceptionOrNull() is CancellationException) throw pingRes.exceptionOrNull()!!
                val pingOk = pingRes.getOrDefault(false)
                if (gen != refreshGen.get()) return@launch

                val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)

                if (!pingOk && config.apiKey.isBlank()) {
                    val uiCodeRes = runCatching {
                        val req = Request.Builder().url(baseUrl).get().build()
                        DockHttpClients.shared.newCall(req).execute().use { it.code }
                    }
                    if (uiCodeRes.exceptionOrNull() is CancellationException) throw uiCodeRes.exceptionOrNull()!!
                    if (gen != refreshGen.get()) return@launch
                    val uiCode = uiCodeRes.getOrDefault(0)
                    if (uiCode in 200..499) {
                        _state.value = SyncthingState(
                            isRefreshing = false,
                            isOnline = true,
                            latencyMs = latency,
                            lastUrl = baseUrl,
                            statusDetail = "Web UI reachable (HTTP $uiCode) · add API key for live stats",
                            error = null
                        )
                        onLog("Syncthing reachable at $baseUrl (HTTP $uiCode)")
                    } else {
                        _state.value = SyncthingState(
                            isRefreshing = false,
                            isOnline = false,
                            lastUrl = baseUrl,
                            statusDetail = "Unreachable",
                            error = "Cannot reach Syncthing at $baseUrl"
                        )
                    }
                    return@launch
                }

                if (config.apiKey.isBlank()) {
                    _state.value = SyncthingState(
                        isRefreshing = false,
                        isOnline = true,
                        latencyMs = latency,
                        lastUrl = baseUrl,
                        statusDetail = "Online (${latency}ms) · API key optional for folder list"
                    )
                    return@launch
                }

                val apiRes = runCatching {
                    val statusJson = getJsonObject("$baseUrl/rest/system/status", config.apiKey)
                    val myId = statusJson.optString("myID", "").take(7)
                    val uptime = if (statusJson.has("uptime")) statusJson.optLong("uptime") else null

                    val connJson = runCatching {
                        getJsonObject("$baseUrl/rest/system/connections", config.apiKey)
                    }.getOrNull()
                    val connections = connJson?.optJSONObject("connections")
                    var totalPeers = 0
                    var connectedPeers = 0
                    if (connections != null) {
                        val keys = connections.keys()
                        while (keys.hasNext()) {
                            totalPeers++
                            if (connections.optJSONObject(keys.next())?.optBoolean("connected") == true) {
                                connectedPeers++
                            }
                        }
                    }

                    val folders = runCatching {
                        val arr = getJsonArray("$baseUrl/rest/config/folders", config.apiKey)
                        buildList {
                            for (i in 0 until arr.length()) {
                                val o = arr.optJSONObject(i) ?: continue
                                add(
                                    SyncthingFolderSummary(
                                        id = o.optString("id"),
                                        label = o.optString("label").ifBlank { o.optString("id") },
                                        path = o.optString("path")
                                    )
                                )
                            }
                        }
                    }.getOrDefault(emptyList())

                    SyncthingState(
                        isRefreshing = false,
                        isOnline = true,
                        myIdShort = myId,
                        connectedPeers = connectedPeers,
                        totalPeers = totalPeers,
                        folders = folders,
                        uptimeSec = uptime,
                        latencyMs = latency,
                        lastUrl = baseUrl,
                        statusDetail = "Online · $connectedPeers/$totalPeers peers · ${folders.size} folders · ${latency}ms"
                    )
                }
                val failure = apiRes.exceptionOrNull()
                if (failure is CancellationException) throw failure
                if (gen != refreshGen.get()) return@launch
                apiRes.onSuccess { next ->
                    _state.value = next
                    onLog("Syncthing synced: ${next.statusDetail}")
                }.onFailure { err ->
                    _state.value = SyncthingState(
                        isRefreshing = false,
                        isOnline = false,
                        lastUrl = baseUrl,
                        statusDetail = "Auth or API error",
                        error = err.message ?: "Failed to query Syncthing API"
                    )
                }
            } catch (ce: CancellationException) {
                if (gen == refreshGen.get()) {
                    _state.update { it.copy(isRefreshing = false) }
                }
                throw ce
            }
        }
    }

    fun triggerRescanAll(
        config: SyncthingConfig,
        fallbackLan: String = "",
        fallbackTailnet: String = "",
        fallbackWg: String = "",
        onLog: (String) -> Unit = {}
    ) {
        if (config.apiKey.isBlank()) {
            _state.update { it.copy(error = "Add Syncthing API key to trigger rescan") }
            return
        }
        val baseUrl = config.buildBaseUrl(fallbackLan, fallbackTailnet, fallbackWg)
        rescanJob?.cancel()
        rescanJob = scope.launch {
            val res = runCatching {
                val req = Request.Builder()
                    .url("$baseUrl/rest/db/scan")
                    .header("X-API-Key", config.apiKey.trim())
                    .post("".toRequestBody(null))
                    .build()
                DockHttpClients.shared.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) error("HTTP ${res.code}")
                }
            }
            val failure = res.exceptionOrNull()
            if (failure is CancellationException) throw failure
            res.onSuccess {
                _state.update { it.copy(statusDetail = "Rescan requested on all folders", error = null) }
                onLog("Syncthing rescan triggered at $baseUrl")
            }.onFailure { err ->
                _state.update { it.copy(error = "Rescan failed: ${err.message}") }
            }
        }
    }

    fun release() {
        refreshGen.incrementAndGet()
        refreshJob?.cancel()
        refreshJob = null
        rescanJob?.cancel()
        rescanJob = null
        scope.cancel()
    }

    private fun getJsonObject(url: String, apiKey: String): JSONObject {
        val req = Request.Builder()
            .url(url)
            .header("X-API-Key", apiKey.trim())
            .get()
            .build()
        DockHttpClients.shared.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("HTTP ${res.code}")
            return JSONObject(res.body?.string().orEmpty())
        }
    }

    private fun getJsonArray(url: String, apiKey: String): JSONArray {
        val req = Request.Builder()
            .url(url)
            .header("X-API-Key", apiKey.trim())
            .get()
            .build()
        DockHttpClients.shared.newCall(req).execute().use { res ->
            if (!res.isSuccessful) error("HTTP ${res.code}")
            return JSONArray(res.body?.string().orEmpty())
        }
    }
}
