package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.example.core.integrations.EcosystemLauncher
import com.example.core.integrations.WakeOnLanClient
import com.example.core.model.RemoteMode
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.DynamicModuleIds
import com.example.core.modules.FeatureModuleManager
import com.example.core.moonlight.MOONLIGHT_STEAM_VIRTUAL_APP_ID
import com.example.core.moonlight.MoonlightBrightnessSyncMode
import com.example.core.moonlight.MoonlightFramePacingMode
import com.example.core.moonlight.MoonlightHostInfo
import com.example.core.moonlight.MoonlightHostRoute
import com.example.core.moonlight.MoonlightAudioChannels
import com.example.core.moonlight.MoonlightPreferredCodec
import com.example.core.moonlight.MoonlightSessionClient
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.network.DiscoveredRemoteHost
import com.example.core.network.RemoteDiscoveryService
import com.example.core.network.RemoteHostDiscovery
import com.example.core.rdp.FreeRdpConfig
import com.example.core.rdp.FreeRdpSessionClient
import com.example.core.rdp.RdpHostRoute
import com.example.core.remotedesktop.ExtraRemoteClient
import com.example.core.remotedesktop.ExtraRemoteConfig
import com.example.core.remotedesktop.ExtraRemoteProtocol
import com.example.core.remotedesktop.ExtraRemoteRoute
import com.example.core.remotedesktop.RemoteHostVolumeController
import com.example.core.remotedesktop.SteamAudioChannels
import com.example.core.remotedesktop.SteamStreamQuality
import com.example.core.steam.SteamGameShortcut
import com.example.core.steam.SteamLinkClient
import com.example.core.tailnet.EmbeddedTailnetManager
import com.example.core.vnc.VncConfig
import com.example.core.vnc.VncHostRoute
import com.example.core.vnc.VncSessionClient
import com.example.core.webhub.DockHubForegroundService
import com.example.core.wireguard.EmbeddedWireGuardManager
import com.example.data.DockPreferences
import com.example.data.DockSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates Moonlight, VNC, FreeRDP, Extra Remote Protocols, Steam Link, LAN host discovery,
 * and Remote Host Volume controls on behalf of DockViewModel.
 */
internal class RemoteDesktopClientsDelegate(
    private val app: Application,
    private val scope: CoroutineScope,
    private val preferences: DockPreferences,
    private val settingsProvider: () -> DockSettings,
    private val uiStateProvider: () -> DockUiState,
    private val moonlightSessionClient: MoonlightSessionClient,
    private val vncSessionClient: VncSessionClient,
    private val freeRdpSessionClient: FreeRdpSessionClient,
    private val extraRemoteClient: ExtraRemoteClient,
    private val steamLinkClient: SteamLinkClient,
    private val embeddedTailnetManager: EmbeddedTailnetManager,
    private val embeddedWireGuardManager: EmbeddedWireGuardManager,
    private val featureModuleManager: FeatureModuleManager,
    private val ecosystemLauncher: EcosystemLauncher,
    private val remoteHostDiscovery: RemoteHostDiscovery,
    private val remoteHostVolumeController: RemoteHostVolumeController,
    private val resolveHomeServerHost: () -> String,
    private val onRefreshEnvironment: () -> Unit,
    private val onSelectRemoteMode: (RemoteMode) -> Unit,
    private val onRemoveStreamMode: (modeId: String, isCustomMode: Boolean, scopeAllProfiles: Boolean) -> Unit,
    private val onInstallFeatureModule: (String) -> Unit,
    private val onSetFeatureModuleEnabled: (String, Boolean) -> Unit,
    private val onSetGamepadDsuServerEnabled: (Boolean) -> Unit,
    private val onOpenBuiltInBrowser: (url: String, title: String) -> Unit,
    private val embeddedStreamWebSessionProvider: () -> EmbeddedStreamWebSession?,
    private val onSetEmbeddedStreamWebSession: (EmbeddedStreamWebSession?) -> Unit,
    private val onSyncWidgetRuntimeStatus: () -> Unit,
    private val logEvent: (category: String, message: String) -> Unit,
    private val showBanner: (String) -> Unit
) {
    private val _discoveredRemoteHosts = MutableStateFlow<Map<String, List<DiscoveredRemoteHost>>>(emptyMap())
    val discoveredRemoteHosts: StateFlow<Map<String, List<DiscoveredRemoteHost>>> =
        _discoveredRemoteHosts.asStateFlow()

    private val _scanningRemoteServices = MutableStateFlow<Set<String>>(emptySet())
    val scanningRemoteServices: StateFlow<Set<String>> = _scanningRemoteServices.asStateFlow()

    // --- VNC ---
    fun setVncRoutingPreference(pref: ClientRoutingPreference) {
        scope.launch(Dispatchers.IO) {
            preferences.setVncRoutingPreference(pref)
            if (pref == ClientRoutingPreference.EXTERNAL_APP && vncSessionClient.state.value.isConnected) {
                vncSessionClient.disconnect { logEvent("VNC", it) }
            }
        }
    }

    fun updateVncConfig(transform: (VncConfig) -> VncConfig) {
        val next = transform(settingsProvider().vncConfig)
        scope.launch(Dispatchers.IO) {
            preferences.setVncConfig(next)
        }
    }

    fun selectVncAppPackage(packageName: String) {
        updateVncConfig { it.copy(preferredAppPackage = packageName.trim()) }
        onRefreshEnvironment()
    }

    private fun resolveVncTargetHost(): String {
        val s = settingsProvider()
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        return s.vncConfig.resolveEndpoint(fallbackLan = lanIp, fallbackTailnet = tnIp, fallbackWg = wgIp)
    }

    fun probeVncHost() {
        val cfg = settingsProvider().vncConfig
        val host = resolveVncTargetHost()
        vncSessionClient.probeHost(host, cfg.port, cfg.hostRoute.label) { msg ->
            logEvent("VNC", msg)
            showBanner(msg)
        }
    }

    fun startVncSession() {
        if (!featureModuleManager.state.value.vnc.isReady) {
            showBanner("Enable Embedded VNC in Hub → Add-ons first")
            return
        }
        val cfg = settingsProvider().vncConfig
        val host = resolveVncTargetHost()
        if (host.isBlank()) {
            showBanner("Searching for VNC hosts on LAN…")
            scanRemoteHosts(RemoteDiscoveryService.VNC, autoSelectIfSingle = true)
            return
        }
        vncSessionClient.connect(host, cfg, cfg.hostRoute.label) { msg ->
            logEvent("VNC", msg)
        }
    }

    fun stopVncSession() {
        vncSessionClient.disconnect { msg -> logEvent("VNC", msg) }
    }

    fun sendVncSpecialAction(action: String) {
        vncSessionClient.sendSpecialAction(action) { msg ->
            logEvent("VNC", msg)
            showBanner("VNC: $action")
        }
    }

    fun launchVncApp() {
        val cfg = settingsProvider().vncConfig
        val host = resolveVncTargetHost()
        val ok = ecosystemLauncher.openVncClient(
            host = host,
            port = cfg.port,
            preferredPackage = cfg.preferredAppPackage
        )
        if (!ok) showBanner("Install AVNC, bVNC, or MultiVNC")
    }

    // --- Windows RD / FreeRDP ---
    fun setFreeRdpRoutingPreference(pref: ClientRoutingPreference) {
        scope.launch(Dispatchers.IO) {
            preferences.setFreeRdpRoutingPreference(pref)
            if (pref == ClientRoutingPreference.EXTERNAL_APP && freeRdpSessionClient.state.value.isConnected) {
                freeRdpSessionClient.disconnect { logEvent("FREERDP", it) }
            }
        }
    }

    fun updateFreeRdpConfig(transform: (FreeRdpConfig) -> FreeRdpConfig) {
        val next = transform(settingsProvider().freeRdpConfig)
        scope.launch(Dispatchers.IO) {
            preferences.setFreeRdpConfig(next)
        }
    }

    fun resolveFreeRdpTargetHost(): String {
        val s = settingsProvider()
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        return s.freeRdpConfig.resolveEndpoint(fallbackLan = lanIp, fallbackTailnet = tnIp, fallbackWg = wgIp)
    }

    fun probeFreeRdpHost() {
        val cfg = settingsProvider().freeRdpConfig
        val host = resolveFreeRdpTargetHost()
        freeRdpSessionClient.probeHost(host, cfg, cfg.hostRoute.label) { msg ->
            logEvent("FREERDP", msg)
            showBanner(msg)
        }
    }

    fun startFreeRdpSession() {
        val freerdpModule = featureModuleManager.state.value.freerdp
        if (!freerdpModule.isReady) {
            showBanner("Enable Embedded FreeRDP in Hub → Add-ons first")
            return
        }
        val cfg = settingsProvider().freeRdpConfig
        val host = resolveFreeRdpTargetHost()
        if (host.isBlank()) {
            showBanner("Searching for RDP hosts on LAN…")
            scanRemoteHosts(RemoteDiscoveryService.RDP, autoSelectIfSingle = true)
            return
        }
        if (settingsProvider().freeRdpRoutingPreference == ClientRoutingPreference.EXTERNAL_APP) {
            val preferFreeRdp = ecosystemLauncher.isPackageInstalled(EcosystemLauncher.PKG_AFREERDP)
            if (ecosystemLauncher.openRdpClient(host, preferFreeRdp = preferFreeRdp)) {
                logEvent("FREERDP", "Routed $host to external RDP client")
                return
            }
        }
        freeRdpSessionClient.connect(host, cfg, cfg.hostRoute.label) { msg ->
            logEvent("FREERDP", msg)
        }
    }

    fun stopFreeRdpSession() {
        freeRdpSessionClient.disconnect { msg -> logEvent("FREERDP", msg) }
    }

    // --- RustDesk, Xpra, Selkies, NoMachine, Deskflow, Steam Link ---
    fun updateExtraRemoteConfig(transform: (ExtraRemoteConfig) -> ExtraRemoteConfig) {
        val next = transform(settingsProvider().extraRemoteConfig)
        scope.launch(Dispatchers.IO) {
            preferences.setExtraRemoteConfig(next)
        }
    }

    fun probeOrConnectExtraRemote(overrideProtocol: ExtraRemoteProtocol? = null) {
        val s = settingsProvider()
        val activeCfg = if (overrideProtocol != null && s.extraRemoteConfig.protocol != overrideProtocol) {
            val updated = s.extraRemoteConfig.copy(protocol = overrideProtocol)
            scope.launch(Dispatchers.IO) { preferences.setExtraRemoteConfig(updated) }
            updated
        } else {
            s.extraRemoteConfig
        }
        if (activeCfg.isProtocolDisabled(activeCfg.protocol)) {
            showBanner("${activeCfg.protocol.label} is disabled — tap Enable first")
            return
        }
        if (!featureModuleManager.state.value.extraRemote.isReady) {
            showBanner("Enable Extra Remote Protocols add-on first")
            return
        }
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        extraRemoteClient.probeOrConnect(activeCfg, lanIp, tnIp, wgIp) { msg ->
            logEvent("EXTRA_REMOTE", msg)
        }
    }

    fun disconnectDeskflowKvm() {
        extraRemoteClient.disconnectKvm { logEvent("EXTRA_REMOTE", it) }
    }

    fun openExtraRemoteWebClient(overrideProtocol: ExtraRemoteProtocol? = null) {
        val s = settingsProvider()
        val proto = overrideProtocol ?: s.extraRemoteConfig.protocol
        if (s.extraRemoteConfig.isProtocolDisabled(proto)) {
            showBanner("${proto.label} is disabled — tap Enable first")
            return
        }
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        val url = s.extraRemoteConfig.buildWebClientUrl(proto, lanIp, tnIp, wgIp)
        if (url.isNullOrBlank()) {
            showBanner("Enter a host IP/hostname for ${proto.label} first")
            return
        }
        onOpenBuiltInBrowser(url, "${proto.label} Web")
    }

    fun startExtraRemoteEmbeddedWeb(overrideProtocol: ExtraRemoteProtocol? = null) {
        val s = settingsProvider()
        val proto = overrideProtocol ?: s.extraRemoteConfig.protocol
        if (s.extraRemoteConfig.isProtocolDisabled(proto)) {
            showBanner("${proto.label} is disabled — tap Enable first")
            return
        }
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        val url = s.extraRemoteConfig.buildWebClientUrl(proto, lanIp, tnIp, wgIp)
        if (url.isNullOrBlank()) {
            val discService = when (proto) {
                ExtraRemoteProtocol.XPRA -> RemoteDiscoveryService.XPRA
                ExtraRemoteProtocol.SELKIES -> RemoteDiscoveryService.SELKIES
                ExtraRemoteProtocol.RUSTDESK -> RemoteDiscoveryService.RUSTDESK
                ExtraRemoteProtocol.NOMACHINE -> RemoteDiscoveryService.NOMACHINE
                ExtraRemoteProtocol.DESKFLOW -> RemoteDiscoveryService.DESKFLOW
                ExtraRemoteProtocol.STEAM_REMOTE -> RemoteDiscoveryService.STEAM
            }
            showBanner("Searching for ${proto.label} hosts on LAN…")
            scanRemoteHosts(discService, autoSelectIfSingle = true)
            return
        }
        val mode = RemoteMode.fromExtraRemoteProtocol(proto)
        if (uiStateProvider().streamConfig.mode != mode) {
            onSelectRemoteMode(mode)
        }
        onSetEmbeddedStreamWebSession(
            EmbeddedStreamWebSession(
                mode = mode,
                url = url,
                label = "${proto.label} Web"
            )
        )
        logEvent("EXTRA_REMOTE", "Embedded ${proto.label} WebView started: $url")
        onSyncWidgetRuntimeStatus()
    }

    fun stopExtraRemoteEmbeddedWeb() {
        val current = embeddedStreamWebSessionProvider() ?: return
        onSetEmbeddedStreamWebSession(null)
        logEvent("EXTRA_REMOTE", "Stopped embedded ${current.label}")
        onSyncWidgetRuntimeStatus()
    }

    fun openExtraRemoteExternalApp(overrideProtocol: ExtraRemoteProtocol? = null) {
        val s = settingsProvider()
        val proto = overrideProtocol ?: s.extraRemoteConfig.protocol
        if (s.extraRemoteConfig.isProtocolDisabled(proto)) {
            showBanner("${proto.label} is disabled — tap Enable first")
            return
        }
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        when (proto) {
            ExtraRemoteProtocol.RUSTDESK -> {
                val target = s.extraRemoteConfig.rustdeskId.trim()
                    .ifBlank { s.extraRemoteConfig.resolveHost(lanIp, tnIp, wgIp) }
                ecosystemLauncher.openRustDesk(target)
            }
            ExtraRemoteProtocol.NOMACHINE -> ecosystemLauncher.openNoMachine()
            ExtraRemoteProtocol.STEAM_REMOTE -> ecosystemLauncher.openSteamLink()
            else -> openExtraRemoteWebClient(proto)
        }
    }

    fun launchSteamBigPictureEmbedded() {
        val s = settingsProvider()
        val extra = s.extraRemoteConfig
        if (extra.isProtocolDisabled(ExtraRemoteProtocol.STEAM_REMOTE)) {
            showBanner("Steam Link is disabled — tap Enable first")
            return
        }
        val mappedPacing = when (extra.steamQuality) {
            SteamStreamQuality.FAST -> MoonlightFramePacingMode.ULTRA_LOW_LATENCY
            SteamStreamQuality.BALANCED -> MoonlightFramePacingMode.BALANCED
            SteamStreamQuality.BEAUTIFUL -> MoonlightFramePacingMode.SMOOTHEST
        }
        val mappedAudio = when (extra.steamAudioChannels) {
            SteamAudioChannels.STEREO -> MoonlightAudioChannels.STEREO
            SteamAudioChannels.SURROUND_51 -> MoonlightAudioChannels.SURROUND_5_1
        }
        val mappedCodec = when (uiStateProvider().streamConfig.videoCodec) {
            com.example.core.model.VideoCodecType.H264 -> MoonlightPreferredCodec.H264
            com.example.core.model.VideoCodecType.HEVC -> MoonlightPreferredCodec.HEVC
            com.example.core.model.VideoCodecType.AV1 -> MoonlightPreferredCodec.AV1
            com.example.core.model.VideoCodecType.AUTO -> if (extra.steamHevc) {
                MoonlightPreferredCodec.HEVC
            } else {
                MoonlightPreferredCodec.H264
            }
        }
        onSelectRemoteMode(RemoteMode.MOONLIGHT)
        updateMoonlightVPlusConfig { cfg ->
            cfg.copy(
                selectedAppTitle = if (extra.steamStartDesktop) "Desktop" else "Steam Big Picture",
                preferredCodec = mappedCodec,
                framePacing = mappedPacing,
                lowLatencyDecode = extra.steamLowLatencyNetwork && extra.steamHardwareDecode,
                virtualDisplayOnHost = extra.steamMatchDisplayResolution,
                showStatsOverlay = extra.steamPerformanceOverlay,
                playAudioOnHost = extra.steamHostAudio,
                audioChannels = mappedAudio,
                micPassthrough = extra.steamMicPassthrough
            )
        }
        if (featureModuleManager.state.value.moonlight.isReady) {
            startMoonlightEmbeddedStream()
        } else {
            onInstallFeatureModule(DynamicModuleIds.FEATURE_MOONLIGHT)
        }
    }

    fun discoverSteamLinkHosts() {
        val s = settingsProvider()
        val extra = s.extraRemoteConfig
        val knownHosts = listOf(
            extra.lanHost,
            extra.tailnetHost,
            extra.wireguardHost,
            s.sunshineHost,
            s.moonlightVPlusConfig.tailnetHost,
            s.moonlightVPlusConfig.wireguardHost,
            s.wireguardConfig.peerIp,
            s.selfHostedAltIps.wireguardIp
        ).map { it.trim() }.filter { it.isNotBlank() }.distinct()
        steamLinkClient.discoverHosts(
            knownHosts = knownHosts,
            port = extra.steamPort.coerceIn(1, 65535),
            onLog = { logEvent("STEAM_LINK", it) }
        )
        scanRemoteHosts(RemoteDiscoveryService.STEAM, autoSelectIfSingle = false)
    }

    fun scanRemoteHosts(
        service: RemoteDiscoveryService,
        autoSelectIfSingle: Boolean = false
    ) {
        if (service.id in _scanningRemoteServices.value) return
        if (!remoteHostDiscovery.hasLocalNetworkPermission()) {
            showBanner("Android 17 requires Local Network permission — open Link > Permissions to scan LAN")
            logEvent("DISCOVERY", "Blocked ${service.label} LAN scan: ACCESS_LOCAL_NETWORK not granted")
            return
        }
        _scanningRemoteServices.update { it + service.id }
        scope.launch(Dispatchers.IO) {
            try {
                val s = settingsProvider()
                val discovered = if (service == RemoteDiscoveryService.MOONLIGHT) {
                    val hosts = moonlightSessionClient.discoverHostsOnLan()
                    hosts.map { info ->
                        DiscoveredRemoteHost(
                            serviceId = service.id,
                            hostAddress = info.host,
                            port = info.httpPort,
                            displayName = info.hostName.ifBlank { info.host },
                            source = if (info.isPaired) "Paired" else "mDNS"
                        )
                    }
                } else {
                    val extraPorts = when (service) {
                        RemoteDiscoveryService.VNC -> listOf(s.vncConfig.port)
                        RemoteDiscoveryService.RDP -> listOf(s.freeRdpConfig.port)
                        RemoteDiscoveryService.STEAM -> listOf(s.extraRemoteConfig.steamPort)
                        RemoteDiscoveryService.XPRA -> listOf(s.extraRemoteConfig.xpraPort)
                        RemoteDiscoveryService.SELKIES -> listOf(s.extraRemoteConfig.selkiesPort)
                        RemoteDiscoveryService.RUSTDESK -> listOf(s.extraRemoteConfig.rustdeskPort)
                        RemoteDiscoveryService.NOMACHINE -> listOf(s.extraRemoteConfig.nomachinePort, s.extraRemoteConfig.nomachineWebPort)
                        RemoteDiscoveryService.DESKFLOW -> listOf(s.extraRemoteConfig.deskflowPort)
                        RemoteDiscoveryService.MOONLIGHT -> emptyList()
                    }
                    remoteHostDiscovery.discover(service = service, extraPorts = extraPorts)
                }
                _discoveredRemoteHosts.update { cur -> cur + (service.id to discovered) }
                when {
                    discovered.isEmpty() -> {
                        showBanner("No ${service.label} hosts found on LAN")
                        logEvent("DISCOVERY", "No ${service.label} hosts found on LAN")
                    }
                    autoSelectIfSingle && discovered.size == 1 -> {
                        selectDiscoveredRemoteHost(service, discovered.first())
                    }
                    else -> {
                        showBanner("Found ${discovered.size} ${service.label} host(s) — tap one to select")
                        logEvent("DISCOVERY", "Found ${discovered.size} ${service.label} host(s)")
                    }
                }
            } finally {
                _scanningRemoteServices.update { it - service.id }
            }
        }
    }

    fun selectDiscoveredRemoteHost(
        service: RemoteDiscoveryService,
        host: DiscoveredRemoteHost
    ) {
        val cleanIp = host.hostAddress.trim()
        if (cleanIp.isBlank()) return
        val s = settingsProvider()
        scope.launch(Dispatchers.IO) {
            when (service) {
                RemoteDiscoveryService.MOONLIGHT -> {
                    preferences.setSunshineEndpoint(cleanIp, s.sunshinePort)
                    val cur = s.moonlightVPlusConfig
                    val existing = cur.activeSavedHost()
                    if (existing != null) {
                        val updated = cur.savedHosts.map {
                            if (it.id == existing.id) {
                                it.copy(
                                    lanHost = cleanIp,
                                    hostName = host.displayName.ifBlank { it.hostName }
                                )
                            } else {
                                it
                            }
                        }
                        preferences.setMoonlightVPlusConfig(cur.copy(hostRoute = MoonlightHostRoute.AUTO_DUAL, savedHosts = updated))
                    } else {
                        preferences.setMoonlightVPlusConfig(cur.copy(hostRoute = MoonlightHostRoute.AUTO_DUAL))
                    }
                    probeMoonlightHost(cleanIp)
                }
                RemoteDiscoveryService.VNC -> {
                    preferences.setVncConfig(
                        s.vncConfig.copy(
                            lanHost = cleanIp,
                            port = host.port.takeIf { it in 1..65535 } ?: s.vncConfig.port,
                            hostRoute = VncHostRoute.LAN
                        )
                    )
                    probeVncHost()
                }
                RemoteDiscoveryService.RDP -> {
                    preferences.setFreeRdpConfig(
                        s.freeRdpConfig.copy(
                            lanHost = cleanIp,
                            port = host.port.takeIf { it in 1..65535 } ?: s.freeRdpConfig.port,
                            hostRoute = RdpHostRoute.LAN
                        )
                    )
                    probeFreeRdpHost()
                }
                RemoteDiscoveryService.STEAM -> {
                    preferences.setExtraRemoteConfig(
                        s.extraRemoteConfig.copy(
                            lanHost = cleanIp,
                            steamPort = host.port.takeIf { it in 1..65535 } ?: s.extraRemoteConfig.steamPort,
                            route = ExtraRemoteRoute.LAN
                        )
                    )
                    probeOrConnectExtraRemote(ExtraRemoteProtocol.STEAM_REMOTE)
                }
                RemoteDiscoveryService.XPRA -> {
                    preferences.setExtraRemoteConfig(
                        s.extraRemoteConfig.copy(
                            lanHost = cleanIp,
                            xpraPort = host.port.takeIf { it in 1..65535 } ?: s.extraRemoteConfig.xpraPort,
                            route = ExtraRemoteRoute.LAN
                        )
                    )
                    probeOrConnectExtraRemote(ExtraRemoteProtocol.XPRA)
                }
                RemoteDiscoveryService.SELKIES -> {
                    preferences.setExtraRemoteConfig(
                        s.extraRemoteConfig.copy(
                            lanHost = cleanIp,
                            selkiesPort = host.port.takeIf { it in 1..65535 } ?: s.extraRemoteConfig.selkiesPort,
                            route = ExtraRemoteRoute.LAN
                        )
                    )
                    probeOrConnectExtraRemote(ExtraRemoteProtocol.SELKIES)
                }
                RemoteDiscoveryService.RUSTDESK -> {
                    preferences.setExtraRemoteConfig(
                        s.extraRemoteConfig.copy(
                            lanHost = cleanIp,
                            rustdeskPort = host.port.takeIf { it in 1..65535 } ?: s.extraRemoteConfig.rustdeskPort,
                            route = ExtraRemoteRoute.LAN
                        )
                    )
                    probeOrConnectExtraRemote(ExtraRemoteProtocol.RUSTDESK)
                }
                RemoteDiscoveryService.NOMACHINE -> {
                    preferences.setExtraRemoteConfig(
                        s.extraRemoteConfig.copy(
                            lanHost = cleanIp,
                            nomachinePort = host.port.takeIf { it in 1..65535 } ?: s.extraRemoteConfig.nomachinePort,
                            route = ExtraRemoteRoute.LAN
                        )
                    )
                    probeOrConnectExtraRemote(ExtraRemoteProtocol.NOMACHINE)
                }
                RemoteDiscoveryService.DESKFLOW -> {
                    preferences.setExtraRemoteConfig(
                        s.extraRemoteConfig.copy(
                            lanHost = cleanIp,
                            deskflowPort = host.port.takeIf { it in 1..65535 } ?: s.extraRemoteConfig.deskflowPort,
                            route = ExtraRemoteRoute.LAN
                        )
                    )
                }
            }
            showBanner("Selected ${host.chipLabel()}")
        }
    }

    fun pairSteamLinkHost(hostOverride: String = "") {
        if (steamLinkClient.state.value.isPairing) {
            steamLinkClient.cancelPairing { logEvent("STEAM_LINK", it) }
            showBanner("Steam Link pairing cancelled")
            return
        }
        val s = settingsProvider()
        val extra = s.extraRemoteConfig
        val host = hostOverride.trim().ifBlank {
            extra.resolveHost(
                fallbackLan = s.sunshineHost,
                fallbackTailnet = s.moonlightVPlusConfig.tailnetHost,
                fallbackWg = s.wireguardConfig.peerIp.ifBlank { s.selfHostedAltIps.wireguardIp }
            ).ifBlank {
                steamLinkClient.state.value.discoveredHosts.firstOrNull()?.host.orEmpty()
            }
        }
        if (host.isBlank()) {
            showBanner("Scanning LAN for Steam Remote Play hosts… enter host IP if needed")
            discoverSteamLinkHosts()
            return
        }
        steamLinkClient.requestPairing(
            rawHost = host,
            port = extra.steamPort.coerceIn(1, 65535),
            onLog = { logEvent("STEAM_LINK", it) }
        )
    }

    fun connectSteamLinkClient(hostOverride: String = "", steamAppIdOverride: String = "") {
        val s = settingsProvider()
        val extra = s.extraRemoteConfig
        val host = hostOverride.trim().ifBlank {
            extra.resolveHost(
                fallbackLan = s.sunshineHost,
                fallbackTailnet = s.moonlightVPlusConfig.tailnetHost,
                fallbackWg = s.wireguardConfig.peerIp.ifBlank { s.selfHostedAltIps.wireguardIp }
            )
        }
        if (host.isBlank()) {
            showBanner("Scan LAN or enter a Steam PC host IP first")
            return
        }
        if (hostOverride.isNotBlank() && extra.lanHost != host) {
            updateExtraRemoteConfig { it.copy(lanHost = host) }
        }
        val cleanAppId = steamAppIdOverride.filter { it.isDigit() }
        if (cleanAppId != extra.steamAppId && steamAppIdOverride.isNotBlank()) {
            updateExtraRemoteConfig { it.copy(steamAppId = cleanAppId) }
        }
        steamLinkClient.startSession(
            rawHost = host,
            config = extra,
            steamAppIdOverride = cleanAppId,
            onLog = { logEvent("STEAM_LINK", it) }
        )
    }

    fun disconnectSteamLinkClient() {
        steamLinkClient.stopSession { logEvent("STEAM_LINK", it) }
    }

    fun launchMoonlightSteam(steamAppId: String = "") {
        val cleanId = steamAppId.filter { it.isDigit() }
        val hostSteamApp = moonlightSessionClient.state.value.apps.firstOrNull {
            it.title.contains("steam", ignoreCase = true)
        }
        onSelectRemoteMode(RemoteMode.MOONLIGHT)
        updateMoonlightVPlusConfig { cfg ->
            val effectiveId = cleanId.ifBlank { if (cfg.steamAutoLaunchAppId) cfg.steamAppId.filter { it.isDigit() } else "" }
            val nextTitle = when {
                effectiveId.isNotBlank() -> "Steam #$effectiveId"
                hostSteamApp != null -> hostSteamApp.title.ifBlank { "Steam" }
                else -> "Steam"
            }
            cfg.copy(
                selectedAppId = hostSteamApp?.id ?: MOONLIGHT_STEAM_VIRTUAL_APP_ID,
                selectedAppTitle = nextTitle,
                steamAppId = if (cleanId.isNotBlank()) cleanId else cfg.steamAppId
            )
        }
        if (featureModuleManager.state.value.moonlight.isReady) {
            startMoonlightEmbeddedStream()
        } else {
            onInstallFeatureModule(DynamicModuleIds.FEATURE_MOONLIGHT)
        }
    }

    fun saveSteamGameShortcut(appId: String, title: String) {
        val cleanId = appId.trim().trim('"')
        if (cleanId.isBlank()) return
        val cleanTitle = title.trim()
        val shortcut = SteamGameShortcut(appId = cleanId, title = cleanTitle)
        updateMoonlightVPlusConfig { cfg ->
            val next = cfg.savedSteamGames
                .filterNot { it.appId == cleanId } +
                shortcut
            cfg.copy(
                savedSteamGames = next.sortedBy { it.displayLabel().lowercase() }
            )
        }
        showBanner("Saved ${shortcut.displayLabel()}")
    }

    fun deleteSteamGameShortcut(appId: String) {
        val cleanId = appId.trim().trim('"')
        updateMoonlightVPlusConfig { cfg ->
            cfg.copy(savedSteamGames = cfg.savedSteamGames.filterNot { it.appId == cleanId })
        }
    }

    fun toggleRemoteAppDisabled(mode: RemoteMode) {
        when (mode) {
            RemoteMode.MOONLIGHT -> onSetFeatureModuleEnabled(
                DynamicModuleIds.FEATURE_MOONLIGHT,
                !featureModuleManager.state.value.moonlight.isReady
            )
            RemoteMode.RDP -> onSetFeatureModuleEnabled(
                DynamicModuleIds.FEATURE_FREERDP,
                !featureModuleManager.state.value.freerdp.isReady
            )
            RemoteMode.VNC -> onSetFeatureModuleEnabled(
                DynamicModuleIds.FEATURE_VNC,
                !featureModuleManager.state.value.vnc.isReady
            )
            RemoteMode.CHROME_REMOTE -> toggleRemoteProtocolIdDisabled(RemoteMode.CHROME_REMOTE.id, "Chrome RD")
            else -> {
                val proto = mode.toExtraRemoteProtocolOrNull() ?: return
                toggleExtraProtocolDisabled(proto)
            }
        }
    }

    fun toggleExtraProtocolDisabled(proto: ExtraRemoteProtocol) {
        val isDisabling = !settingsProvider().extraRemoteConfig.isProtocolDisabled(proto)
        if (isDisabling) {
            val mode = RemoteMode.fromExtraRemoteProtocol(proto)
            if (embeddedStreamWebSessionProvider()?.mode == mode) {
                stopExtraRemoteEmbeddedWeb()
            }
            if (proto == ExtraRemoteProtocol.DESKFLOW && extraRemoteClient.state.value.isKvmConnected) {
                disconnectDeskflowKvm()
            }
        }
        toggleRemoteProtocolIdDisabled(proto.id, proto.label)
    }

    private fun toggleRemoteProtocolIdDisabled(id: String, label: String) {
        scope.launch(Dispatchers.IO) {
            val cur = preferences.settingsFlow.first().extraRemoteConfig
            val wasDisabled = id in cur.disabledProtocols
            val nextSet = if (wasDisabled) cur.disabledProtocols - id else cur.disabledProtocols + id
            preferences.setExtraRemoteConfig(cur.copy(disabledProtocols = nextSet))
            showBanner(if (wasDisabled) "$label enabled" else "$label disabled")
            logEvent("EXTRA_REMOTE", if (wasDisabled) "$label enabled" else "$label disabled")
        }
    }

    fun removeExtraRemoteProtocol(proto: ExtraRemoteProtocol) {
        onRemoveStreamMode(RemoteMode.fromExtraRemoteProtocol(proto).id, false, true)
    }

    fun restoreHiddenExtraRemoteProtocols() {
        scope.launch(Dispatchers.IO) {
            val curSettings = preferences.settingsFlow.first()
            val extraModeIds = ExtraRemoteProtocol.entries
                .map { RemoteMode.fromExtraRemoteProtocol(it).id }
                .toSet()
            preferences.setGloballyHiddenModeIds(curSettings.globallyHiddenModeIds - extraModeIds)
            preferences.setExtraRemoteConfig(curSettings.extraRemoteConfig.copy(hiddenProtocols = emptySet()))
            showBanner("Restored remote desktop protocols")
        }
    }

    // --- Moonlight ---
    fun updateMoonlightVPlusConfig(transform: (MoonlightVPlusConfig) -> MoonlightVPlusConfig) {
        val prev = settingsProvider().moonlightVPlusConfig
        val next = transform(prev)
        val switchedHost = next.activeHostId != prev.activeHostId && next.activeHostId.isNotBlank()
        val switchedProfile = if (switchedHost) {
            next.savedHosts.firstOrNull { it.id == next.activeHostId }
        } else null
        val turnedOnGyro = next.gyroAimEnabled && !prev.gyroAimEnabled
        scope.launch(Dispatchers.IO) {
            preferences.setMoonlightVPlusConfig(next)
            if (turnedOnGyro && !settingsProvider().gamepadDsuServerEnabled) {
                onSetGamepadDsuServerEnabled(true)
            }
            if (switchedProfile != null) {
                preferences.setSunshineEndpoint(switchedProfile.lanHost.trim(), settingsProvider().sunshinePort)
                moonlightSessionClient.clearHostSessionForSwitch()
                val s = settingsProvider()
                val wgFallback = s.wireguardConfig.peerIp.ifBlank { s.selfHostedAltIps.wireguardIp }
                val target = next.hostRoute.resolveEndpoint(
                    lanHost = switchedProfile.lanHost,
                    tailnetHost = switchedProfile.tailnetHost,
                    wireguardHost = switchedProfile.wireguardHost.ifBlank { wgFallback },
                    preferTailnetOnAuto = embeddedTailnetManager.state.value.isConnected,
                    preferWireGuardOnAuto = embeddedWireGuardManager.state.value.isConnected
                )
                if (target.isNotBlank()) {
                    val res = moonlightSessionClient.probeHostWithRecovery(
                        rawHost = target,
                        expectedUniqueId = switchedProfile.uniqueId,
                        expectedMac = switchedProfile.macAddress,
                        expectedHostName = switchedProfile.hostName,
                        onIpUpdated = { newIp, info -> syncSavedHostMetadata(newIp, info) }
                    )
                    res.getOrNull()?.let { syncSavedHostMetadata(it.host, it) }
                }
            }
        }
    }

    private suspend fun syncSavedHostMetadata(endpoint: String, info: MoonlightHostInfo) {
        val clean = endpoint.trim().ifBlank { info.host.trim() }
        if (clean.isBlank()) return
        val cleanMac = WakeOnLanClient.formatMac(info.macAddress).orEmpty()
        val s = settingsProvider()
        val cur = s.moonlightVPlusConfig
        val idxByIdentity = cur.savedHosts.indexOfFirst { it.matchesIdentity(info) }
        val idx = if (idxByIdentity >= 0) idxByIdentity else cur.savedHosts.indexOfFirst { it.matchesEndpoint(clean) }
        val isTailnetEndpoint = clean.startsWith("100.") || clean.endsWith(".ts.net", ignoreCase = true)
        val isKnownWireGuard = idx >= 0 && clean.equals(cur.savedHosts[idx].wireguardHost.trim(), ignoreCase = true)
        val isKnownTailnet = idx >= 0 && clean.equals(cur.savedHosts[idx].tailnetHost.trim(), ignoreCase = true)
        val shouldUpdateLan = !isTailnetEndpoint && !isKnownWireGuard && !isKnownTailnet

        val activeMatches = idx >= 0 && (cur.savedHosts[idx].id == cur.activeHostId || cur.activeHostId.isBlank())
        val nextHostMac = if (cleanMac.isNotBlank() && (activeMatches || cur.hostMacAddress.isBlank())) {
            cleanMac
        } else {
            cur.hostMacAddress
        }
        if (idx >= 0) {
            val existing = cur.savedHosts[idx]
            val updatedProfile = existing.copy(
                lanHost = if (shouldUpdateLan && clean.isNotBlank()) clean else existing.lanHost,
                externalHost = info.externalIp.trim().ifBlank { existing.externalHost },
                ipv6Host = info.ipv6Address.trim().ifBlank { existing.ipv6Host },
                isPaired = info.isPaired,
                macAddress = cleanMac.ifBlank { existing.macAddress },
                uniqueId = info.uniqueId.trim().ifBlank { existing.uniqueId },
                hostName = info.hostName.trim().ifBlank { existing.hostName }
            )
            if (updatedProfile != existing || nextHostMac != cur.hostMacAddress) {
                val updated = cur.savedHosts.toMutableList().apply { this[idx] = updatedProfile }
                preferences.setMoonlightVPlusConfig(
                    cur.copy(
                        savedHosts = updated,
                        hostMacAddress = nextHostMac
                    )
                )
            }
            if (activeMatches && shouldUpdateLan && clean.isNotBlank() && clean != s.sunshineHost) {
                preferences.setSunshineEndpoint(clean, s.sunshinePort)
                logEvent("MOONLIGHT", "Updated host ${updatedProfile.displayLabel()} IP → $clean")
            }
        } else if (nextHostMac != cur.hostMacAddress) {
            preferences.setMoonlightVPlusConfig(cur.copy(hostMacAddress = nextHostMac))
        }
    }

    private suspend fun syncSavedHostPairedState(
        endpoint: String,
        paired: Boolean,
        macAddress: String = ""
    ) {
        val clean = endpoint.trim()
        if (clean.isBlank()) return
        val cleanMac = WakeOnLanClient.formatMac(macAddress).orEmpty()
        val cur = settingsProvider().moonlightVPlusConfig
        val idx = cur.savedHosts.indexOfFirst { it.matchesEndpoint(clean) }
        val activeMatches = idx >= 0 && cur.savedHosts[idx].id == cur.activeHostId
        val nextHostMac = if (cleanMac.isNotBlank() && (activeMatches || cur.hostMacAddress.isBlank())) {
            cleanMac
        } else {
            cur.hostMacAddress
        }
        val hostsChanged = idx >= 0 && (
            cur.savedHosts[idx].isPaired != paired ||
                (cleanMac.isNotBlank() && cur.savedHosts[idx].macAddress != cleanMac)
            )
        if (hostsChanged || nextHostMac != cur.hostMacAddress) {
            val updated = if (hostsChanged) {
                cur.savedHosts.toMutableList().apply {
                    val existing = this[idx]
                    this[idx] = existing.copy(
                        isPaired = paired,
                        macAddress = cleanMac.ifBlank { existing.macAddress }
                    )
                }
            } else {
                cur.savedHosts
            }
            preferences.setMoonlightVPlusConfig(
                cur.copy(
                    savedHosts = updated,
                    hostMacAddress = nextHostMac
                )
            )
        }
    }

    private fun resolveEffectivePcHost(lanHostOverride: String = ""): Pair<String, String> {
        val s = settingsProvider()
        val vPlus = s.moonlightVPlusConfig
        val lan = lanHostOverride.trim()
            .ifBlank { s.sunshineHost.trim() }
            .ifBlank { resolveHomeServerHost().trim() }
        val tailnet = vPlus.tailnetHost.trim()
        val wg = vPlus.wireguardHost.trim()
            .ifBlank { s.wireguardConfig.peerIp.trim() }
            .ifBlank { s.selfHostedAltIps.wireguardIp.trim() }
        val tailnetActive = embeddedTailnetManager.state.value.isConnected
        val wgActive = embeddedWireGuardManager.state.value.isConnected
        return when (vPlus.hostRoute) {
            MoonlightHostRoute.TAILNET -> when {
                tailnet.isNotBlank() -> tailnet to "TAILNET"
                wg.isNotBlank() -> wg to "WIREGUARD"
                else -> lan to "LAN"
            }
            MoonlightHostRoute.WIREGUARD -> when {
                wg.isNotBlank() -> wg to "WIREGUARD"
                tailnet.isNotBlank() -> tailnet to "TAILNET"
                else -> lan to "LAN"
            }
            MoonlightHostRoute.LAN -> when {
                lan.isNotBlank() -> lan to "LAN"
                tailnet.isNotBlank() -> tailnet to "TAILNET"
                else -> wg to "WIREGUARD"
            }
            MoonlightHostRoute.AUTO_DUAL -> when {
                tailnetActive && tailnet.isNotBlank() -> tailnet to "TAILNET"
                wgActive && wg.isNotBlank() -> wg to "WIREGUARD"
                lan.isNotBlank() -> lan to "LAN"
                tailnet.isNotBlank() -> tailnet to "TAILNET"
                wg.isNotBlank() -> wg to "WIREGUARD"
                else -> "" to ""
            }
        }
    }

    fun probeMoonlightHost(host: String) {
        val s = settingsProvider()
        val vPlus = s.moonlightVPlusConfig
        val clean = host.trim()
        val (primary, _) = resolveEffectivePcHost(clean)
        val lan = clean.ifBlank { s.sunshineHost.trim() }.ifBlank { resolveHomeServerHost().trim() }
        val tailnet = vPlus.tailnetHost.trim()
        val wg = vPlus.wireguardHost.trim()
            .ifBlank { s.wireguardConfig.peerIp.trim() }
            .ifBlank { s.selfHostedAltIps.wireguardIp.trim() }
        val fallbacks = listOf(lan, tailnet, wg)
            .filter { it.isNotBlank() && !it.equals(primary, ignoreCase = true) }
            .distinct()
        if (primary.isBlank()) return
        scope.launch(Dispatchers.IO) {
            if (clean.isNotBlank() &&
                !clean.equals(tailnet, ignoreCase = true) &&
                !clean.equals(wg, ignoreCase = true) &&
                clean != s.sunshineHost
            ) {
                preferences.setSunshineEndpoint(clean, s.sunshinePort)
            }
            val activeHost = vPlus.activeSavedHost()
            val expectedUid = activeHost?.uniqueId.orEmpty()
            val expectedMac = activeHost?.macAddress?.ifBlank { vPlus.hostMacAddress } ?: vPlus.hostMacAddress
            val expectedName = activeHost?.hostName.orEmpty()
            val allowMdns = vPlus.hostRoute == MoonlightHostRoute.AUTO_DUAL ||
                vPlus.hostRoute == MoonlightHostRoute.LAN
            val firstInfo = moonlightSessionClient.probeHostWithRecovery(
                rawHost = primary,
                expectedUniqueId = expectedUid,
                expectedMac = expectedMac,
                expectedHostName = expectedName,
                allowMdns = allowMdns && fallbacks.isEmpty(),
                onIpUpdated = { newIp, info -> syncSavedHostMetadata(newIp, info) }
            ).getOrNull()
            if (firstInfo != null) {
                syncSavedHostMetadata(firstInfo.host, firstInfo)
            } else if (vPlus.hostRoute == MoonlightHostRoute.AUTO_DUAL) {
                var matchedFb = false
                for (fb in fallbacks) {
                    val fbInfo = moonlightSessionClient.probeHost(fb).getOrNull()
                    if (fbInfo != null) {
                        syncSavedHostMetadata(fb, fbInfo)
                        matchedFb = true
                        break
                    }
                }
                if (!matchedFb && allowMdns) {
                    val recovered = moonlightSessionClient.rediscoverHostByIdentity(
                        expectedUniqueId = expectedUid,
                        expectedMac = expectedMac,
                        expectedHostName = expectedName
                    )
                    if (recovered != null) {
                        syncSavedHostMetadata(recovered.host, recovered)
                        moonlightSessionClient.probeHost(recovered.host)
                    }
                }
            }
        }
    }

    private fun copyTextToClipboard(label: String, value: String) {
        scope.launch(Dispatchers.Main) {
            runCatching {
                val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText(label, value))
            }
        }
    }

    fun openSunshineWebUiInBrowser(hostOverride: String = "") {
        val s = settingsProvider()
        val (resolved, _) = resolveEffectivePcHost(hostOverride)
        val target = resolved.ifBlank { hostOverride.trim() }
            .ifBlank { s.sunshineHost.trim() }
            .ifBlank { resolveHomeServerHost().trim() }
        if (target.isBlank()) {
            showBanner("Enter or scan a Sunshine / Apollo host first")
            return
        }
        onOpenBuiltInBrowser("https://$target:${s.sunshinePort}", "Sunshine Web UI")
    }

    fun isCurrentMoonlightHostPaired(): Boolean {
        val s = settingsProvider()
        val vPlus = s.moonlightVPlusConfig
        val activeSavedHost = vPlus.activeSavedHost()
        val resolvedLan = s.sunshineHost.ifBlank { activeSavedHost?.lanHost.orEmpty() }
        val resolvedTailnet = vPlus.tailnetHost.ifBlank { activeSavedHost?.tailnetHost.orEmpty() }
        val resolvedWg = vPlus.wireguardHost.ifBlank { activeSavedHost?.wireguardHost.orEmpty() }
            .ifBlank { s.wireguardConfig.peerIp.trim() }
            .ifBlank { s.selfHostedAltIps.wireguardIp.trim() }
        val info = moonlightSessionClient.state.value.hostInfo
        val probeMatchesHost = info != null && (
            info.host.equals(resolvedLan.trim(), ignoreCase = true) ||
                info.host.equals(resolvedTailnet.trim(), ignoreCase = true) ||
                (resolvedWg.isNotBlank() && info.host.equals(resolvedWg.trim(), ignoreCase = true)) ||
                activeSavedHost?.matchesIdentity(info) == true
            )
        return (info?.isPaired == true && probeMatchesHost) ||
            (activeSavedHost?.isPaired == true && !(probeMatchesHost && info?.isPaired == false))
    }

    fun pairOrOpenSunshineHost() {
        val session = moonlightSessionClient.state.value
        val activePin = session.activePairPin
        val (target, _) = resolveEffectivePcHost()
        if (activePin != null) {
            copyTextToClipboard("Sunshine PIN", activePin)
            showBanner("PIN $activePin copied — paste in Sunshine host")
            openSunshineWebUiInBrowser(target)
            return
        }
        if (target.isBlank()) {
            showBanner("Searching for Sunshine / Apollo hosts on LAN…")
            scanRemoteHosts(RemoteDiscoveryService.MOONLIGHT, autoSelectIfSingle = true)
            return
        }
        pairMoonlightHost(
            host = target,
            copyPinAndOpenBrowser = true,
            cancelIfAlreadyPairing = false
        )
    }

    fun pairMoonlightHost(
        host: String,
        copyPinAndOpenBrowser: Boolean = true,
        cancelIfAlreadyPairing: Boolean = true
    ) {
        val s = settingsProvider()
        val vPlus = s.moonlightVPlusConfig
        val clean = host.trim()
        // GameStream pairing/serverinfo uses HTTP port 47989 (s.sunshinePort is the HTTPS Web UI port 47990).
        val httpPort = 47989
        val (target, _) = resolveEffectivePcHost(clean)
        if (moonlightSessionClient.state.value.isPairing) {
            if (cancelIfAlreadyPairing) {
                moonlightSessionClient.cancelPairing(rawHost = target.ifBlank { clean }, httpPort = httpPort)
            } else {
                val activePin = moonlightSessionClient.state.value.activePairPin
                if (activePin != null) {
                    copyTextToClipboard("Sunshine PIN", activePin)
                    showBanner("PIN $activePin copied — paste in Sunshine host")
                }
                if (copyPinAndOpenBrowser) {
                    openSunshineWebUiInBrowser(target.ifBlank { clean })
                }
            }
            return
        }
        if (target.isBlank()) return
        val wgFallback = vPlus.wireguardHost.trim()
            .ifBlank { s.wireguardConfig.peerIp.trim() }
            .ifBlank { s.selfHostedAltIps.wireguardIp.trim() }
        val activeHost = vPlus.activeSavedHost()
        scope.launch(Dispatchers.IO) {
            if (clean.isNotBlank() &&
                !clean.equals(vPlus.tailnetHost.trim(), ignoreCase = true) &&
                !clean.equals(wgFallback, ignoreCase = true) &&
                clean != s.sunshineHost
            ) {
                preferences.setSunshineEndpoint(clean, s.sunshinePort)
            }
            val res = moonlightSessionClient.startPairing(
                rawHost = target,
                httpPort = httpPort,
                expectedUniqueId = activeHost?.uniqueId.orEmpty(),
                expectedMac = activeHost?.macAddress?.ifBlank { vPlus.hostMacAddress } ?: vPlus.hostMacAddress,
                expectedHostName = activeHost?.hostName.orEmpty(),
                onIpUpdated = { newIp, info -> syncSavedHostMetadata(newIp, info) },
                onPinGenerated = { pin, resolvedHost, _ ->
                    if (copyPinAndOpenBrowser) {
                        copyTextToClipboard("Sunshine PIN", pin)
                        scope.launch(Dispatchers.Main) {
                            showBanner("PIN $pin copied — opening Sunshine Web UI")
                            onOpenBuiltInBrowser(
                                "https://$resolvedHost:${settingsProvider().sunshinePort}",
                                "Sunshine Web UI"
                            )
                        }
                    }
                }
            )
            res.onSuccess { pin ->
                if (pin.isNotBlank()) {
                    val info = moonlightSessionClient.state.value.hostInfo
                    if (info != null) {
                        syncSavedHostMetadata(info.host, info.copy(isPaired = true))
                    } else {
                        syncSavedHostPairedState(target, true)
                    }
                }
            }
            res.onFailure { showBanner(it.message ?: "Pairing failed") }
        }
    }

    fun wakeMoonlightHost(macOverride: String = "") {
        val vPlus = settingsProvider().moonlightVPlusConfig
        val resolvedMac = macOverride.trim()
            .ifBlank { vPlus.hostMacAddress.trim() }
            .ifBlank { vPlus.activeSavedHost()?.macAddress?.trim().orEmpty() }
            .ifBlank { moonlightSessionClient.state.value.hostInfo?.macAddress?.trim().orEmpty() }
        if (resolvedMac.isBlank()) {
            showBanner("Enter a PC MAC address (or Ping once on LAN) to send Wake-on-LAN")
            return
        }
        scope.launch(Dispatchers.IO) {
            WakeOnLanClient.sendMagicPacket(macAddress = resolvedMac)
                .onSuccess { msg ->
                    logEvent("MOONLIGHT", msg)
                    showBanner(msg)
                }
                .onFailure { err ->
                    showBanner(err.message ?: "Wake-on-LAN failed")
                }
        }
    }

    fun startMoonlightEmbeddedStream() {
        val s = settingsProvider()
        val vPlus = s.moonlightVPlusConfig
        val (primary, routeLabel) = resolveEffectivePcHost()
        if (primary.isBlank()) {
            showBanner("Searching for Moonlight hosts on LAN…")
            scanRemoteHosts(RemoteDiscoveryService.MOONLIGHT, autoSelectIfSingle = true)
            return
        }
        val wolMac = vPlus.hostMacAddress.trim()
            .ifBlank { vPlus.activeSavedHost()?.macAddress?.trim().orEmpty() }
            .ifBlank { moonlightSessionClient.state.value.hostInfo?.macAddress?.trim().orEmpty() }
        if (vPlus.wolEnabled && wolMac.isNotBlank()) {
            scope.launch(Dispatchers.IO) {
                WakeOnLanClient.sendMagicPacket(macAddress = wolMac)
            }
        }
        val lan = s.sunshineHost.trim().ifBlank { resolveHomeServerHost().trim() }
        val tailnet = vPlus.tailnetHost.trim()
        val wg = vPlus.wireguardHost.trim()
            .ifBlank { s.wireguardConfig.peerIp.trim() }
            .ifBlank { s.selfHostedAltIps.wireguardIp.trim() }
        val fallbackCandidates = if (vPlus.hostRoute == MoonlightHostRoute.AUTO_DUAL) {
            listOf(lan to "LAN", tailnet to "TAILNET", wg to "WIREGUARD")
                .filter { (h, _) -> h.isNotBlank() && !h.equals(primary, ignoreCase = true) }
        } else {
            emptyList()
        }
        if (vPlus.backgroundPlay) {
            runCatching {
                DockHubForegroundService.startSession(
                    app,
                    "Moonlight Background Play",
                    needsWakeLock = true
                )
            }
        }
        val activeSavedHost = vPlus.activeSavedHost()
        moonlightSessionClient.startStream(
            rawHost = primary,
            streamConfig = uiStateProvider().streamConfig,
            vPlusConfig = vPlus,
            fallbackHost = fallbackCandidates.firstOrNull()?.first.orEmpty(),
            routeLabel = routeLabel,
            fallbackCandidates = fallbackCandidates,
            expectedUniqueId = activeSavedHost?.uniqueId.orEmpty(),
            expectedMac = wolMac,
            expectedHostName = activeSavedHost?.hostName.orEmpty(),
            onHostIpResolved = { resolvedIp, info ->
                scope.launch(Dispatchers.IO) {
                    syncSavedHostMetadata(resolvedIp, info)
                }
            },
            onLog = { logEvent("MOONLIGHT", it) }
        )
    }

    fun stopMoonlightEmbeddedStream(quitRemoteApp: Boolean = false) {
        moonlightSessionClient.stopStream(quitRemoteApp = quitRemoteApp) {
            logEvent("MOONLIGHT", it)
        }
    }

    fun setMoonlightSyncedBrightness(pct: Int) {
        val clamped = pct.coerceIn(1, 100)
        val s = settingsProvider()
        val (host, _) = resolveEffectivePcHost()
        val pushToHost = s.moonlightVPlusConfig.brightnessSyncMode == MoonlightBrightnessSyncMode.TWO_WAY
        updateMoonlightVPlusConfig { it.copy(syncedBrightnessPct = clamped) }
        moonlightSessionClient.setManualSyncedBrightness(host = host, pct = clamped, pushToHost = pushToHost)
    }

    private fun resolveActiveRemoteVolumeHost(): String {
        val s = settingsProvider()
        val mode = uiStateProvider().streamConfig.mode
        val (lanIp, tnIp, wgIp) = resolveFallbackHostIps(s)
        return when (mode) {
            RemoteMode.MOONLIGHT -> resolveEffectivePcHost().first
            RemoteMode.VNC -> resolveVncTargetHost()
            RemoteMode.RDP -> resolveFreeRdpTargetHost()
            RemoteMode.STEAM_REMOTE,
            RemoteMode.RUSTDESK,
            RemoteMode.XPRA,
            RemoteMode.SELKIES,
            RemoteMode.NOMACHINE,
            RemoteMode.DESKFLOW -> {
                s.extraRemoteConfig.resolveHost(
                    fallbackLan = lanIp,
                    fallbackTailnet = tnIp,
                    fallbackWg = wgIp
                )
            }
            else -> resolveEffectivePcHost().first
        }.trim()
    }

    private fun maybeDispatchMoonlightMediaKey(action: String): Boolean {
        val mode = uiStateProvider().streamConfig.mode
        if (mode != RemoteMode.MOONLIGHT || !moonlightSessionClient.state.value.isStreaming) {
            return false
        }
        moonlightSessionClient.dispatchGameStreamInput(
            summary = action,
            spoofType = settingsProvider().moonlightVPlusConfig.controllerSpoof
        )
        return true
    }

    fun setRemoteHostVolume(pct: Int) {
        val host = resolveActiveRemoteVolumeHost()
        val sshCfg = settingsProvider().remoteToolsConfig
        scope.launch(Dispatchers.IO) {
            remoteHostVolumeController.setVolume(
                host = host,
                pct = pct,
                sshConfig = sshCfg,
                onMediaKeyFallback = ::maybeDispatchMoonlightMediaKey
            )
            logEvent("VOLUME", "Set remote host volume → ${pct.coerceIn(0, 100)}% ($host)")
        }
    }

    fun toggleRemoteHostMute() {
        val host = resolveActiveRemoteVolumeHost()
        val sshCfg = settingsProvider().remoteToolsConfig
        scope.launch(Dispatchers.IO) {
            remoteHostVolumeController.toggleMute(
                host = host,
                sshConfig = sshCfg,
                onMediaKeyFallback = ::maybeDispatchMoonlightMediaKey
            )
            logEvent("VOLUME", "Toggled remote host mute ($host)")
        }
    }

    fun refreshRemoteHostVolume() {
        val host = resolveActiveRemoteVolumeHost()
        val sshCfg = settingsProvider().remoteToolsConfig
        scope.launch(Dispatchers.IO) {
            remoteHostVolumeController.refreshVolume(host = host, sshConfig = sshCfg)
        }
    }
}
