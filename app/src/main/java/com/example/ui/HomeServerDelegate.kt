package com.example.ui

import com.example.core.integrations.HomeServerClient
import com.example.core.integrations.WakeOnLanClient
import com.example.core.power.PowerBudgetManager
import com.example.data.DockPreferences
import com.example.data.DockSettings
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
 * Manages Tailscale Home Server status, performance telemetry polling, peer network pings,
 * and Wake-on-LAN actions.
 */
class HomeServerDelegate(
    private val scope: CoroutineScope,
    private val preferences: DockPreferences,
    private val settingsProvider: () -> DockSettings,
    private val logEvent: (category: String, message: String) -> Unit,
    private val showBanner: (String) -> Unit
) {
    private val homeServerClient = HomeServerClient()
    private val _homeServerState = MutableStateFlow(HomeServerUiState())
    val homeServerState: StateFlow<HomeServerUiState> = _homeServerState.asStateFlow()

    private var homePerfPollJob: Job? = null
    @Volatile private var powerBudgetManager: PowerBudgetManager? = null

    fun setPowerBudgetManager(manager: PowerBudgetManager) {
        powerBudgetManager = manager
    }

    fun resolveHomeServerHost(): String {
        val settings = settingsProvider()
        val fromSetting = homeServerClient.extractHost(settings.homeServerUrl)
        if (fromSetting.isNotBlank()) return fromSetting
        val fromSnap = _homeServerState.value.homeSnapshot?.tailscaleIp.orEmpty().trim()
        if (fromSnap.isNotBlank()) return fromSnap
        return settings.sunshineHost.trim()
    }

    fun updateHomeServerUrl(rawUrl: String) {
        val trimmed = rawUrl.trim()
        val normalized = if (trimmed.isBlank()) "" else homeServerClient.normalizeBaseUrl(trimmed)
        if (trimmed.isNotBlank() && normalized.isBlank()) {
            showBanner("Enter a valid http(s) URL or Tailscale IP")
            return
        }
        scope.launch(Dispatchers.IO) {
            preferences.setHomeServerUrl(normalized)
            _homeServerState.update {
                it.copy(homeError = null, telemetryError = null, networkError = null)
            }
            if (normalized.isNotBlank()) {
                logEvent("HUB", "Home Server set to $normalized")
                refreshHomeServerHome(normalized)
            } else {
                stopHomeServerPerformancePolling()
                _homeServerState.value = HomeServerUiState()
                logEvent("HUB", "Home Server URL cleared")
            }
        }
    }

    fun updateHomeServerConfig(rawUrl: String, mac: String, broadcast: String, wolPort: Int) {
        scope.launch(Dispatchers.IO) {
            preferences.setHomePcWolConfig(mac, broadcast, wolPort)
            val cleanMac = WakeOnLanClient.formatMac(mac)
            if (!cleanMac.isNullOrBlank()) {
                logEvent("HUB", "Saved Wake-on-LAN MAC $cleanMac")
            }
        }
        updateHomeServerUrl(rawUrl)
    }

    fun wakeHomePc() {
        val settings = settingsProvider()
        val mac = settings.homePcMacAddress
        val broadcast = settings.homePcBroadcastIp
        val port = settings.homePcWolPort
        if (mac.isBlank()) {
            showBanner("Add Home PC MAC address in Home Server setup first")
            return
        }
        scope.launch(Dispatchers.IO) {
            WakeOnLanClient.sendMagicPacket(mac, broadcast, port)
                .onSuccess { msg ->
                    logEvent("HUB", msg)
                    showBanner(msg)
                }
                .onFailure { err ->
                    val msg = err.message ?: "Wake-on-LAN failed"
                    logEvent("HUB", msg)
                    showBanner(msg)
                }
        }
    }

    fun refreshHomeServerHome(overrideUrl: String? = null) {
        val baseUrl = (overrideUrl ?: settingsProvider().homeServerUrl).trim()
        if (baseUrl.isBlank()) {
            _homeServerState.update {
                it.copy(isRefreshingHome = false, homeError = "Configure your Tailscale Home Server URL to connect.")
            }
            return
        }
        scope.launch(Dispatchers.IO) {
            _homeServerState.update { it.copy(isRefreshingHome = true, homeError = null) }
            val result = homeServerClient.fetchHomeSnapshot(baseUrl)
            result.fold(
                onSuccess = { snap ->
                    _homeServerState.update {
                        it.copy(
                            isRefreshingHome = false,
                            homeSnapshot = snap,
                            homeError = null,
                            lastHomeUpdatedMs = System.currentTimeMillis(),
                            pingStatusText = snap.ping?.let { p -> "${p.ip} · ${p.result}" } ?: it.pingStatusText
                        )
                    }
                    homeServerClient.fetchTelemetry(baseUrl).onSuccess { tele ->
                        _homeServerState.update { it.copy(telemetry = tele, telemetryError = null) }
                    }
                },
                onFailure = { err ->
                    _homeServerState.update {
                        it.copy(
                            isRefreshingHome = false,
                            homeError = err.message ?: "Home Server unreachable"
                        )
                    }
                }
            )
        }
    }

    fun setHomeServerPerformanceExpanded(expanded: Boolean) {
        if (!expanded) {
            stopHomeServerPerformancePolling()
            return
        }
        val baseUrl = settingsProvider().homeServerUrl.trim()
        if (baseUrl.isBlank()) {
            _homeServerState.update {
                it.copy(telemetryError = "Configure your Home Server URL first.")
            }
            return
        }
        if (homePerfPollJob?.isActive == true) return
        _homeServerState.update {
            it.copy(isPollingPerformance = true, performancePaused = false, telemetryError = null)
        }
        homePerfPollJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                val power = powerBudgetManager?.current()
                val pausedByBg = power?.shouldPausePolling == true
                if (!_homeServerState.value.performancePaused && !pausedByBg) {
                    val url = settingsProvider().homeServerUrl.trim()
                    if (url.isBlank()) break
                    val res = homeServerClient.fetchTelemetry(url)
                    res.fold(
                        onSuccess = { tele ->
                            _homeServerState.update {
                                it.copy(telemetry = tele, telemetryError = null)
                            }
                        },
                        onFailure = { err ->
                            _homeServerState.update {
                                it.copy(telemetryError = err.message ?: "Telemetry unavailable")
                            }
                        }
                    )
                }
                delay(if (pausedByBg) 15_000L else (power?.homePerfPollIntervalMs ?: 8_000L))
            }
        }
    }

    fun toggleHomeServerPerformancePause() {
        _homeServerState.update { it.copy(performancePaused = !it.performancePaused) }
    }

    fun stopHomeServerPerformancePolling() {
        homePerfPollJob?.cancel()
        homePerfPollJob = null
        _homeServerState.update { it.copy(isPollingPerformance = false, performancePaused = false) }
    }

    fun refreshHomeServerNetwork() {
        val baseUrl = settingsProvider().homeServerUrl.trim()
        if (baseUrl.isBlank()) {
            _homeServerState.update {
                it.copy(isLoadingNetwork = false, networkError = "Configure your Home Server URL first.")
            }
            return
        }
        scope.launch(Dispatchers.IO) {
            _homeServerState.update { it.copy(isLoadingNetwork = true, networkError = null) }
            val result = homeServerClient.fetchNetwork(baseUrl)
            result.fold(
                onSuccess = { net ->
                    _homeServerState.update {
                        it.copy(isLoadingNetwork = false, networkSnapshot = net, networkError = null)
                    }
                },
                onFailure = { err ->
                    _homeServerState.update {
                        it.copy(isLoadingNetwork = false, networkError = err.message ?: "Network snapshot unavailable")
                    }
                }
            )
        }
    }

    fun pingHomeServerPeerByIp(peerIp: String, peerName: String = peerIp) {
        pingHomeServerPeer(
            HomeServerClient.PeerStatus(
                name = peerName.ifBlank { peerIp },
                os = "",
                ip = peerIp,
                online = null,
                path = ""
            )
        )
    }

    fun pingHomeServerPeer(peer: HomeServerClient.PeerStatus) {
        val baseUrl = settingsProvider().homeServerUrl.trim()
        if (baseUrl.isBlank() || peer.ip.isBlank()) return
        scope.launch(Dispatchers.IO) {
            _homeServerState.update {
                it.copy(pingingPeerIp = peer.ip, pingStatusText = "Testing ${peer.name}…")
            }
            val result = homeServerClient.requestPeerPing(baseUrl, peer.ip)
            result.fold(
                onSuccess = {
                    _homeServerState.update {
                        it.copy(pingStatusText = "Ping requested for ${peer.name}; refreshing…")
                    }
                    delay(2_200L)
                    refreshHomeServerHome(baseUrl)
                },
                onFailure = { err ->
                    _homeServerState.update {
                        it.copy(pingStatusText = "Ping failed: ${err.message ?: "error"}")
                    }
                }
            )
            _homeServerState.update { it.copy(pingingPeerIp = null) }
        }
    }

    fun toggleHomeServerFavorite(key: String) {
        scope.launch(Dispatchers.IO) {
            preferences.toggleHomeServerFavorite(key)
        }
    }

    fun setHomeServerHideInactive(hide: Boolean) {
        scope.launch(Dispatchers.IO) {
            preferences.setHomeServerHideInactive(hide)
        }
    }
}
