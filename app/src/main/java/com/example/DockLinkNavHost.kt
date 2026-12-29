package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.view.MotionEvent
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.core.hid.BluetoothHidState
import com.example.core.link.DeviceLinkState
import com.example.core.link.VolumeStreamType
import com.example.core.link.WifiAudioConfig
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.model.AdbConnectionState
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.DiscoveredAdbService
import com.example.core.model.RemoteMode
import com.example.core.model.StreamTelemetry
import com.example.core.modules.DynamicModuleIds
import com.example.core.moonlight.MoonlightBrightnessSyncMode
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.power.PowerBudgetState
import com.example.core.rdp.FreeRdpSessionState
import com.example.core.remotedesktop.ExtraRemoteProtocol
import com.example.core.remotedesktop.ExtraRemoteState
import com.example.core.steam.SteamLinkSessionState
import com.example.core.tailnet.EmbeddedTailnetState
import com.example.core.terminal.DockTerminalContext
import com.example.core.vnc.VncSessionState
import com.example.core.wireguard.EmbeddedWireGuardState
import com.example.data.DockSettings
import com.example.data.local.AppShortcutEntity
import com.example.data.local.SessionLogEntity
import com.example.data.local.TargetDeviceEntity
import com.example.ui.DockUiState
import com.example.ui.DockViewModel
import com.example.ui.EmbeddedStreamWebSession
import com.example.ui.HomeServerUiState
import com.example.ui.components.DockMotion
import com.example.ui.components.REMOTE_DESKTOP_SOLUTIONS
import com.example.ui.components.isRemoteDesktopModeEnabled
import com.example.ui.icons.filled.Dashboard
import com.example.ui.icons.filled.Hub
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.LiveTv
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.outlined.Dashboard
import com.example.ui.icons.outlined.Hub
import com.example.ui.icons.outlined.Link
import com.example.ui.icons.outlined.LiveTv
import com.example.ui.icons.outlined.TouchApp
import com.example.ui.screens.ControlScreen
import com.example.ui.screens.DockScreen
import com.example.ui.screens.HubScreen
import com.example.ui.screens.LinkScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StreamScreen

internal const val ROUTE_SETTINGS = "settings"

internal enum class DockDestination(
    val route: String,
    val labelRes: Int?,
    val fixedLabel: String?,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DOCK("dock", null, "Dock", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    LINK("link", null, "Link", Icons.Filled.Link, Icons.Outlined.Link),
    CONTROL("control", R.string.nav_control, null, Icons.Filled.TouchApp, Icons.Outlined.TouchApp),
    STREAM("stream", R.string.nav_stream, null, Icons.Filled.LiveTv, Icons.Outlined.LiveTv),
    WEB_HUB("web_hub", R.string.nav_web_hub, null, Icons.Filled.Hub, Icons.Outlined.Hub);

    @androidx.compose.runtime.Composable
    fun labelText(): String = fixedLabel ?: androidx.compose.ui.res.stringResource(labelRes!!)
}

internal fun computeEffectiveStreamTelemetry(
    mode: RemoteMode,
    streamTelemetry: StreamTelemetry,
    moonlightSessionState: MoonlightSessionState,
    vncSessionState: VncSessionState,
    freeRdpSessionState: FreeRdpSessionState,
    extraRemoteState: ExtraRemoteState,
    steamLinkState: SteamLinkSessionState,
    embeddedStreamWebSession: EmbeddedStreamWebSession?,
    settings: DockSettings
): StreamTelemetry = when (mode) {
    RemoteMode.MOONLIGHT -> {
        val activeStreaming = moonlightSessionState.isStreaming
        val hostLabel = moonlightSessionState.hostInfo?.host?.takeIf { it.isNotBlank() }
        streamTelemetry.copy(
            isStreaming = activeStreaming,
            activeMode = RemoteMode.MOONLIGHT,
            transportLabel = when {
                activeStreaming && moonlightSessionState.isBackgroundPlayActive -> "Moonlight • BG"
                activeStreaming -> hostLabel?.let { "Moonlight • $it" } ?: "Moonlight"
                moonlightSessionState.isConnected -> hostLabel?.let { "Moonlight • $it (Ctrl)" } ?: "Moonlight • Ctrl"
                moonlightSessionState.isConnecting -> hostLabel?.let { "Moonlight • $it…" } ?: "Moonlight…"
                else -> "Moonlight"
            },
            fps = if (activeStreaming) moonlightSessionState.fps else 0f,
            decodeLatencyMs = if (activeStreaming) moonlightSessionState.decodeMs else 0f,
            bitrateMbps = if (activeStreaming) moonlightSessionState.effectiveBitrateMbps else 0f,
            statusDetail = moonlightSessionState.statusMessage.ifBlank { "Ready to stream from Sunshine / Apollo" }
        )
    }
    RemoteMode.RDP -> {
        val activeHost = settings.freeRdpConfig.resolveEndpoint(
            fallbackLan = settings.sunshineHost,
            fallbackTailnet = settings.moonlightVPlusConfig.tailnetHost,
            fallbackWg = settings.wireguardConfig.peerIp
        ).trim()
        val rdpErr = freeRdpSessionState.error
        streamTelemetry.copy(
            isStreaming = freeRdpSessionState.isConnected,
            activeMode = RemoteMode.RDP,
            transportLabel = if (freeRdpSessionState.isConnected) {
                "RDP • ${freeRdpSessionState.negotiatedProtocol.ifBlank { "Live" }}"
            } else {
                "Windows RD"
            },
            fps = freeRdpSessionState.measuredFps,
            videoWidth = freeRdpSessionState.framebufferWidth,
            videoHeight = freeRdpSessionState.framebufferHeight,
            decodeLatencyMs = freeRdpSessionState.latencyMs?.toFloat() ?: streamTelemetry.decodeLatencyMs,
            statusDetail = when {
                !rdpErr.isNullOrBlank() -> rdpErr
                freeRdpSessionState.isConnected -> freeRdpSessionState.statusDetail
                freeRdpSessionState.isConnecting -> freeRdpSessionState.statusDetail
                activeHost.isNotBlank() -> "Ready for Built-in RDP ($activeHost:${settings.freeRdpConfig.port})"
                else -> "Set a LAN, Tailnet, or WireGuard host below"
            }
        )
    }
    RemoteMode.VNC -> {
        val activeHost = settings.vncConfig.resolveEndpoint(
            fallbackLan = settings.sunshineHost,
            fallbackTailnet = settings.moonlightVPlusConfig.tailnetHost,
            fallbackWg = settings.wireguardConfig.peerIp
        ).trim()
        val vncErr = vncSessionState.error
        streamTelemetry.copy(
            isStreaming = vncSessionState.isConnected,
            activeMode = RemoteMode.VNC,
            transportLabel = if (vncSessionState.isConnected) "VNC • ${vncSessionState.rfbVersion}" else "VNC",
            fps = vncSessionState.measuredFps,
            videoWidth = vncSessionState.framebufferWidth,
            videoHeight = vncSessionState.framebufferHeight,
            decodeLatencyMs = vncSessionState.latencyMs?.toFloat() ?: streamTelemetry.decodeLatencyMs,
            statusDetail = when {
                !vncErr.isNullOrBlank() -> vncErr
                vncSessionState.isConnected -> vncSessionState.statusDetail
                activeHost.isNotBlank() -> "Ready for RFB / VNC App ($activeHost:${settings.vncConfig.port})"
                else -> "Set a LAN, Tailnet, or WireGuard host below"
            }
        )
    }
    RemoteMode.CHROME_REMOTE -> {
        val chromeDisabled = RemoteMode.CHROME_REMOTE.id in settings.extraRemoteConfig.disabledProtocols
        streamTelemetry.copy(
            isStreaming = false,
            activeMode = RemoteMode.CHROME_REMOTE,
            transportLabel = if (chromeDisabled) "Chrome RD · Off" else "Chrome RD",
            statusDetail = if (chromeDisabled) {
                "Chrome Remote Desktop is disabled"
            } else {
                "Launch Chrome Remote Desktop app or open in browser"
            }
        )
    }
    RemoteMode.STEAM_REMOTE -> {
        val isDisabled = settings.extraRemoteConfig.isProtocolDisabled(ExtraRemoteProtocol.STEAM_REMOTE)
        val streamingLive = !isDisabled && steamLinkState.isStreaming
        val connectedOrStreaming = !isDisabled && (steamLinkState.isStreaming || steamLinkState.isConnected)
        val wgIp = settings.wireguardConfig.peerIp.ifBlank { settings.selfHostedAltIps.wireguardIp }
        val endpoint = settings.extraRemoteConfig.buildEndpointSummary(
            protocolOverride = ExtraRemoteProtocol.STEAM_REMOTE,
            fallbackLan = settings.sunshineHost,
            fallbackTailnet = settings.moonlightVPlusConfig.tailnetHost,
            fallbackWg = wgIp
        )
        streamTelemetry.copy(
            isStreaming = streamingLive,
            activeMode = RemoteMode.STEAM_REMOTE,
            transportLabel = when {
                isDisabled -> "Steam Link · Off"
                streamingLive -> "Steam Link • ${steamLinkState.activeHostName.ifBlank { steamLinkState.activeHost }}"
                connectedOrStreaming -> "Steam Link • ${steamLinkState.activeHostName.ifBlank { steamLinkState.activeHost }} (Ctrl)"
                steamLinkState.activePairPin != null -> "Steam Link • PIN ${steamLinkState.activePairPin}"
                else -> "Steam Link"
            },
            fps = if (streamingLive) steamLinkState.fps else 0f,
            decodeLatencyMs = if (connectedOrStreaming) steamLinkState.rttMs.toFloat() else 0f,
            bitrateMbps = if (streamingLive) steamLinkState.estimatedBitrateMbps else 0f,
            statusDetail = when {
                isDisabled -> "Steam Link is disabled"
                !steamLinkState.error.isNullOrBlank() -> steamLinkState.error.orEmpty()
                connectedOrStreaming -> steamLinkState.statusMessage.ifBlank { endpoint }
                steamLinkState.statusMessage.isNotBlank() -> steamLinkState.statusMessage
                else -> endpoint
            }
        )
    }
    else -> {
        val extraProto = mode.toExtraRemoteProtocolOrNull()
        if (extraProto != null) {
            val isDisabled = settings.extraRemoteConfig.isProtocolDisabled(extraProto)
            val webLive = !isDisabled && embeddedStreamWebSession?.mode == mode
            val kvmLive = !isDisabled && extraProto == ExtraRemoteProtocol.DESKFLOW && extraRemoteState.isKvmConnected
            val wgIp = settings.wireguardConfig.peerIp.ifBlank { settings.selfHostedAltIps.wireguardIp }
            val endpoint = settings.extraRemoteConfig.buildEndpointSummary(
                protocolOverride = extraProto,
                fallbackLan = settings.sunshineHost,
                fallbackTailnet = settings.moonlightVPlusConfig.tailnetHost,
                fallbackWg = wgIp
            )
            val matchesState = extraRemoteState.activeProtocol == extraProto
            val measuredLatency = extraRemoteState.latencyMs
            streamTelemetry.copy(
                isStreaming = webLive || kvmLive,
                activeMode = mode,
                transportLabel = when {
                    isDisabled -> "${extraProto.label} · Off"
                    webLive -> "${extraProto.label} • Web"
                    kvmLive -> "Deskflow • KVM"
                    else -> extraProto.label
                },
                decodeLatencyMs = if (matchesState && measuredLatency != null) {
                    measuredLatency.toFloat()
                } else {
                    streamTelemetry.decodeLatencyMs
                },
                statusDetail = when {
                    isDisabled -> "${extraProto.label} is disabled"
                    webLive -> "Inline WebView streaming ($endpoint)"
                    kvmLive -> extraRemoteState.statusDetail
                    matchesState && !extraRemoteState.error.isNullOrBlank() -> extraRemoteState.error.orEmpty()
                    matchesState && extraRemoteState.statusDetail.isNotBlank() && extraRemoteState.statusDetail != "Ready" ->
                        extraRemoteState.statusDetail
                    else -> endpoint
                }
            )
        } else {
            streamTelemetry
        }
    }
}

@Composable
internal fun DockLinkNavHost(
    navController: NavHostController,
    viewModel: DockViewModel,
    physicalPads: PhysicalPads?,
    uiState: DockUiState,
    settings: DockSettings,
    savedDevices: List<TargetDeviceEntity>,
    shortcuts: List<AppShortcutEntity>,
    sessionLogs: List<SessionLogEntity>,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    adbLastError: String?,
    streamTelemetry: StreamTelemetry,
    isMdnsScanning: Boolean,
    discoveredServices: List<DiscoveredAdbService>,
    isWebHubRunning: Boolean,
    webHubActivePort: Int,
    webHubClientCount: Int,
    webHubLastError: String?,
    hidState: BluetoothHidState,
    homeServerState: HomeServerUiState,
    deviceLinkState: DeviceLinkState,
    linkTransportState: LinkTransportState,
    embeddedTailnetState: EmbeddedTailnetState,
    embeddedWireGuardState: EmbeddedWireGuardState,
    powerBudgetState: PowerBudgetState,
    isTv: Boolean,
    pendingControlMode: String?,
    onConsumePendingControlMode: () -> Unit,
    onSetPendingControlMode: (String?) -> Unit,
    pendingAutoStartStream: Boolean,
    onConsumePendingAutoStartStream: () -> Unit,
    onSetPendingAutoStartStream: (Boolean) -> Unit,
    openDockTerminalNonce: Int,
    pendingDockTerminalCommand: String?,
    onConsumePendingDockTerminalCommand: () -> Unit,
    onOpenTerminalInDock: (String) -> Unit,
    dockScrollToTopNonce: Int = 0,
    onConsumeDockScrollToTop: () -> Unit = {},
    isControlFullScreen: Boolean,
    onControlFullScreenChanged: (Boolean) -> Unit,
    isStreamFullScreen: Boolean,
    onStreamFullScreenChanged: (Boolean) -> Unit,
    onFullScreenLandscapeChanged: (fullScreen: Boolean, landscape: Boolean) -> Unit,
    onVolumeMouseHandlerChanged: (((keyCode: Int, isDown: Boolean) -> Boolean)?) -> Unit,
    onEnterPipMode: () -> Boolean,
    onClientBrightnessOverride: (Float?) -> Unit,
    apkPickerLauncher: ActivityResultLauncher<Array<String>>,
    shizukuApkPickerLauncher: ActivityResultLauncher<Array<String>>,
    notifPermissionLauncher: ActivityResultLauncher<String>,
    linkPermissionLauncher: ActivityResultLauncher<Array<String>>,
    moonlightHostProjectionLauncher: ActivityResultLauncher<Intent>,
    onRequestStartWifiAudioSend: (WifiAudioConfig) -> Unit = {},
    onRequestEnableBluetoothHid: () -> Unit,
    onRequestBluetoothDiscoverable: () -> Unit,
    onNavigateTo: (String) -> Unit,
    onOpenWearPreview: () -> Unit,
    onOpenStartupGuide: () -> Unit
) {
    val context = LocalContext.current
    val dockApp = context.applicationContext as? DockLinkApplication

    val displayRecoveryState by viewModel.displayRecoveryState.collectAsStateWithLifecycle()
    val dsuServerStatus by viewModel.dsuServerStatus.collectAsStateWithLifecycle()
    val shizukuStatus by viewModel.shizukuStatus.collectAsStateWithLifecycle()
    val activeAdbProfileId by viewModel.activeAdbProfileId.collectAsStateWithLifecycle()
    val activeHidProfileId by viewModel.activeHidProfileId.collectAsStateWithLifecycle()
    val activeLinkProfileId by viewModel.activeLinkProfileId.collectAsStateWithLifecycle()
    val featureModulesState by viewModel.featureModulesState.collectAsStateWithLifecycle()
    val moonlightSessionState by viewModel.moonlightSessionState.collectAsStateWithLifecycle()
    val moonlightHostState by viewModel.moonlightHostState.collectAsStateWithLifecycle()
    val castReceiverState by viewModel.castReceiverState.collectAsStateWithLifecycle()
    val wifiAudioState by viewModel.wifiAudioState.collectAsStateWithLifecycle()
    val remoteSndcpyAudioState by viewModel.remoteSndcpyAudioState.collectAsStateWithLifecycle()
    val builtInBrowserSession by viewModel.builtInBrowserSession.collectAsStateWithLifecycle()
    val sndcpyRemoteStatus by viewModel.sndcpyRemoteStatus.collectAsStateWithLifecycle()
    val hostVolumeState by viewModel.hostVolumeState.collectAsStateWithLifecycle()
    val vncSessionState by viewModel.vncSessionState.collectAsStateWithLifecycle()
    val vncFramebuffer by viewModel.vncFramebuffer.collectAsStateWithLifecycle()
    val freeRdpSessionState by viewModel.freeRdpSessionState.collectAsStateWithLifecycle()
    val freeRdpFramebuffer by viewModel.freeRdpFramebuffer.collectAsStateWithLifecycle()
    val syncthingState by viewModel.syncthingState.collectAsStateWithLifecycle()
    val remoteToolsState by viewModel.remoteToolsState.collectAsStateWithLifecycle()
    val automationRunState by viewModel.automationRunState.collectAsStateWithLifecycle()
    val extraRemoteState by viewModel.extraRemoteState.collectAsStateWithLifecycle()
    val steamLinkState by viewModel.steamLinkState.collectAsStateWithLifecycle()
    val discoveredRemoteHosts by viewModel.discoveredRemoteHosts.collectAsStateWithLifecycle()
    val scanningRemoteServices by viewModel.scanningRemoteServices.collectAsStateWithLifecycle()
    val embeddedStreamWebSession by viewModel.embeddedStreamWebSession.collectAsStateWithLifecycle()
    val shareInputState by viewModel.shareInputState.collectAsStateWithLifecycle()

    val effectiveStreamTelemetry = remember(
        uiState.streamConfig.mode,
        streamTelemetry,
        moonlightSessionState,
        vncSessionState,
        freeRdpSessionState,
        extraRemoteState,
        steamLinkState,
        embeddedStreamWebSession,
        settings.sunshineHost,
        settings.moonlightVPlusConfig,
        settings.vncConfig,
        settings.freeRdpConfig,
        settings.extraRemoteConfig,
        settings.wireguardConfig.peerIp,
        settings.selfHostedAltIps.wireguardIp
    ) {
        computeEffectiveStreamTelemetry(
            mode = uiState.streamConfig.mode,
            streamTelemetry = streamTelemetry,
            moonlightSessionState = moonlightSessionState,
            vncSessionState = vncSessionState,
            freeRdpSessionState = freeRdpSessionState,
            extraRemoteState = extraRemoteState,
            steamLinkState = steamLinkState,
            embeddedStreamWebSession = embeddedStreamWebSession,
            settings = settings
        )
    }

    val activeProfileIds = remember(activeAdbProfileId, activeHidProfileId, activeLinkProfileId) {
        setOfNotNull(activeAdbProfileId, activeHidProfileId, activeLinkProfileId)
    }

    val activeDeviceKey = connectedEndpoint ?: uiState.selectedDevice?.let { "${it.host}:${it.adbPort}" }
    val matchedActiveAdbProfile = remember(activeDeviceKey, activeAdbProfileId, settings.savedDeviceProfiles) {
        if (!activeAdbProfileId.isNullOrBlank()) {
            settings.savedDeviceProfiles.firstOrNull { it.profileId == activeAdbProfileId }
        } else if (activeDeviceKey != null) {
            val host = activeDeviceKey.substringBefore(":")
            val port = activeDeviceKey.substringAfter(":", "5555").toIntOrNull() ?: 5555
            DeviceProfileMatcher.findForAdb(settings.savedDeviceProfiles, host = host, port = port)
        } else {
            null
        }
    }
    val activeDeviceName = remember(activeDeviceKey, matchedActiveAdbProfile, savedDevices, uiState.selectedDevice) {
        if (activeDeviceKey != null) {
            val host = activeDeviceKey.substringBefore(":")
            val port = activeDeviceKey.substringAfter(":", "5555").toIntOrNull() ?: 5555
            matchedActiveAdbProfile?.displayName
                ?: savedDevices.firstOrNull { it.host == host && it.adbPort == port }?.name
                ?: uiState.selectedDevice?.name
                ?: host
        } else {
            null
        }
    }
    val hasSavedDeviceProfile = (activeDeviceKey != null && activeDeviceKey in settings.deviceStreamProfiles) ||
        (matchedActiveAdbProfile?.streamProfile != null) ||
        (matchedActiveAdbProfile?.hiddenModeIds?.isNotEmpty() == true)
    val enabledRemoteDesktopModes = remember(featureModulesState, settings.extraRemoteConfig.disabledProtocols) {
        REMOTE_DESKTOP_SOLUTIONS.filter {
            isRemoteDesktopModeEnabled(it, featureModulesState, settings.extraRemoteConfig)
        }
    }
    val disabledRemoteModeIds = remember(featureModulesState, settings.extraRemoteConfig.disabledProtocols) {
        REMOTE_DESKTOP_SOLUTIONS
            .filterNot { isRemoteDesktopModeEnabled(it, featureModulesState, settings.extraRemoteConfig) }
            .map { it.id }
            .toSet()
    }
    val effectiveHiddenModeIds = remember(settings.globallyHiddenModeIds, matchedActiveAdbProfile, disabledRemoteModeIds) {
        settings.globallyHiddenModeIds + (matchedActiveAdbProfile?.hiddenModeIds ?: emptySet()) + disabledRemoteModeIds
    }
    val pinnedPackagesForActiveDevice = remember(settings.pinnedRemoteApps, activeDeviceKey) {
        if (activeDeviceKey == null) emptySet()
        else settings.pinnedRemoteApps
            .filter { "${it.deviceHost}:${it.adbPort}" == activeDeviceKey }
            .map { it.packageName }
            .toSet()
    }

    val activeDockProfile = remember(settings) {
        settings.profileFor(settings.dockDeckLayoutStyle)
    }

    NavHost(
        navController = navController,
        startDestination = DockDestination.DOCK.route,
        enterTransition = { DockMotion.navEnter },
        exitTransition = { DockMotion.navExit },
        popEnterTransition = { DockMotion.navPopEnter },
        popExitTransition = { DockMotion.navPopExit }
    ) {
        composable(DockDestination.DOCK.route) {
            DockScreen(
                uiState = uiState,
                savedDevices = savedDevices,
                adbState = adbState,
                connectedEndpoint = connectedEndpoint,
                adbLastError = adbLastError,
                streamTelemetry = streamTelemetry,
                isMdnsScanning = isMdnsScanning,
                discoveredServices = discoveredServices,
                isTv = isTv,
                dirtyDisplaySession = settings.dirtyDisplaySession,
                pinnedRemoteApps = settings.pinnedRemoteApps,
                savedProfileKeys = settings.deviceStreamProfiles.keys,
                savedDeviceProfiles = settings.savedDeviceProfiles,
                activeProfileIds = activeProfileIds,
                activeControlInputMode = settings.lastControlInputMode,
                customDockModes = settings.customDockModes.filterNot { it.id in effectiveHiddenModeIds },
                onApplyCustomDockMode = viewModel::applyCustomDockMode,
                onSaveCustomDockMode = viewModel::saveCustomDockMode,
                onDeleteCustomDockMode = viewModel::deleteCustomDockMode,
                onApplyDeviceProfile = viewModel::applySavedDeviceProfileNow,
                onConnectDeviceProfile = viewModel::connectSavedDeviceProfile,
                onSaveCurrentToProfile = viewModel::saveCurrentSettingsToDeviceProfile,
                onRenameDeviceProfile = viewModel::renameDeviceProfile,
                onSetDeviceProfileRole = viewModel::setDeviceProfileRole,
                onResetSavedDeviceProfile = viewModel::clearSavedDeviceProfileSettings,
                onDeleteSavedDeviceProfile = viewModel::deleteSavedDeviceProfile,
                onMergeDeviceProfiles = viewModel::mergeSavedDeviceProfiles,
                onSelectControlInputMode = viewModel::setLastControlInputMode,
                onSelectMode = viewModel::selectRemoteMode,
                onOpenStream = { onNavigateTo(DockDestination.STREAM.route) },
                onOpenAndStartStream = {
                    onSetPendingAutoStartStream(true)
                    onNavigateTo(DockDestination.STREAM.route)
                },
                onOpenControlMode = { mode ->
                    viewModel.setLastControlInputMode(mode)
                    onSetPendingControlMode(mode)
                    onNavigateTo(DockDestination.CONTROL.route)
                },
                useCaseReadiness = com.example.ui.components.UseCaseReadiness(
                    adbConnected = adbState == AdbConnectionState.CONNECTED,
                    adbEndpoint = connectedEndpoint,
                    bluetoothHostConnected = hidState.connectedHostName != null,
                    bluetoothHostName = hidState.connectedHostName,
                    wifiAudioRunning = wifiAudioState.isActive,
                    sunshineHost = settings.sunshineHost,
                    moonlightConnected = moonlightSessionState.enetConnected,
                    webHubRunning = isWebHubRunning,
                    webHubPort = webHubActivePort,
                    tailnetOrVpnReady = embeddedTailnetState.isConnected ||
                        embeddedWireGuardState.isConnected ||
                        settings.moonlightVPlusConfig.tailnetHost.isNotBlank() ||
                        settings.wireguardConfig.peerIp.isNotBlank(),
                    rdpHost = settings.freeRdpConfig.resolveEndpoint(
                        fallbackLan = settings.sunshineHost,
                        fallbackTailnet = settings.moonlightVPlusConfig.tailnetHost,
                        fallbackWg = settings.wireguardConfig.peerIp
                    ).trim(),
                    castReceiverRunning = castReceiverState.running,
                    castReceiverEndpoint = castReceiverState.webCasterUrl ?: castReceiverState.lanIp.takeIf { it.isNotBlank() },
                    homeServerConfigured = settings.homeServerUrl.isNotBlank() || settings.sunshineHost.isNotBlank(),
                    watchPeerConnected = linkTransportState.connectedPeer?.transport == LinkTransportType.WEAR_DATA_LAYER ||
                        linkTransportState.discoveredPeers.any { it.transport == LinkTransportType.WEAR_DATA_LAYER }
                ),
                onUseCaseStepAction = { action ->
                    when (action) {
                        com.example.ui.components.UseCaseStepAction.OPEN_LINK ->
                            onNavigateTo(DockDestination.LINK.route)
                        com.example.ui.components.UseCaseStepAction.OPEN_HUB ->
                            onNavigateTo(DockDestination.WEB_HUB.route)
                        com.example.ui.components.UseCaseStepAction.OPEN_CONTROL ->
                            onNavigateTo(DockDestination.CONTROL.route)
                    }
                },
                onApplyUseCasePreset = { preset ->
                    when (preset) {
                        com.example.ui.components.DockUseCasePreset.SCREEN_MIRROR -> {
                            viewModel.updateStreamConfig {
                                it.copy(
                                    mode = RemoteMode.MIRROR,
                                    enableAudioWithVideo = true
                                )
                            }
                            onSetPendingAutoStartStream(true)
                            onNavigateTo(DockDestination.STREAM.route)
                        }
                        com.example.ui.components.DockUseCasePreset.WIRELESS_KEYBOARD -> {
                            viewModel.setLastControlInputMode("keyboard")
                            onSetPendingControlMode("keyboard")
                            onNavigateTo(DockDestination.CONTROL.route)
                        }
                        com.example.ui.components.DockUseCasePreset.WIRELESS_GAMEPAD -> {
                            viewModel.setLastControlInputMode("gamepad")
                            onSetPendingControlMode("gamepad")
                            onNavigateTo(DockDestination.CONTROL.route)
                        }
                        com.example.ui.components.DockUseCasePreset.MEDIA_REMOTE -> {
                            viewModel.setLastControlInputMode("media")
                            onSetPendingControlMode("media")
                            onNavigateTo(DockDestination.CONTROL.route)
                        }
                        com.example.ui.components.DockUseCasePreset.QUICK_SHARE -> {
                            onNavigateTo(DockDestination.LINK.route)
                        }
                        com.example.ui.components.DockUseCasePreset.COUCH_PLAY -> {
                            viewModel.startWifiAudioReceiver(
                                com.example.core.link.WifiAudioConfig(
                                    role = com.example.core.link.WifiAudioRole.RECEIVE,
                                    delayMs = 20,
                                    lowLatency = true
                                )
                            )
                            viewModel.setLastControlInputMode("gamepad")
                            onSetPendingControlMode("gamepad")
                            onNavigateTo(DockDestination.CONTROL.route)
                        }
                        com.example.ui.components.DockUseCasePreset.ZERO_SETUP_KVM -> {
                            viewModel.updateStreamConfig {
                                it.copy(
                                    mode = RemoteMode.MIRROR,
                                    enableAudioWithVideo = true,
                                    inputSubset = com.example.core.model.InputSubset.ALL,
                                    cursorMode = com.example.core.model.CursorMode.ANDROID_UHID
                                )
                            }
                            onSetPendingAutoStartStream(true)
                            onNavigateTo(DockDestination.STREAM.route)
                        }
                        com.example.ui.components.DockUseCasePreset.POCKET_REMOTE -> {
                            viewModel.startWifiAudioReceiver(
                                com.example.core.link.WifiAudioConfig(
                                    role = com.example.core.link.WifiAudioRole.RECEIVE,
                                    delayMs = 60,
                                    lowLatency = false
                                )
                            )
                            viewModel.setLastControlInputMode("media")
                            onSetPendingControlMode("media")
                            onNavigateTo(DockDestination.CONTROL.route)
                        }
                        com.example.ui.components.DockUseCasePreset.SECOND_SCREEN -> {
                            viewModel.updateStreamConfig {
                                it.copy(
                                    mode = RemoteMode.VIRTUAL_DISPLAY,
                                    width = 1920,
                                    height = 1080,
                                    maxFps = 60,
                                    enableAudioWithVideo = true
                                )
                            }
                            onSetPendingAutoStartStream(true)
                            onNavigateTo(DockDestination.STREAM.route)
                        }
                        com.example.ui.components.DockUseCasePreset.COUCH_LISTEN -> {
                            if (adbState == AdbConnectionState.CONNECTED) {
                                viewModel.updateStreamConfig {
                                    it.copy(
                                        mode = RemoteMode.MIC_AUDIO,
                                        audioSource = com.example.core.model.AudioSourceType.OUTPUT,
                                        enableAudioWithVideo = true
                                    )
                                }
                                onSetPendingAutoStartStream(true)
                            } else {
                                viewModel.startWifiAudioReceiver(
                                    com.example.core.link.WifiAudioConfig(
                                        role = com.example.core.link.WifiAudioRole.RECEIVE,
                                        delayMs = 40,
                                        lowLatency = true
                                    )
                                )
                                viewModel.selectRemoteMode(RemoteMode.MIC_AUDIO)
                            }
                            onNavigateTo(DockDestination.STREAM.route)
                        }
                        com.example.ui.components.DockUseCasePreset.SILENT_TV -> {
                            viewModel.updateStreamConfig {
                                it.copy(
                                    mode = RemoteMode.MIC_AUDIO,
                                    audioSource = com.example.core.model.AudioSourceType.OUTPUT,
                                    enableAudioWithVideo = true
                                )
                            }
                            onSetPendingAutoStartStream(true)
                            onNavigateTo(DockDestination.STREAM.route)
                        }
                        com.example.ui.components.DockUseCasePreset.REMOTE_WEBCAM -> {
                            viewModel.updateStreamConfig {
                                it.copy(
                                    mode = RemoteMode.REMOTE_CAM,
                                    enableAudioWithVideo = true
                                )
                            }
                            onSetPendingAutoStartStream(true)
                            onNavigateTo(DockDestination.STREAM.route)
                        }
                        com.example.ui.components.DockUseCasePreset.PRESENTER_CLICKER -> {
                            viewModel.setLastControlInputMode("media")
                            onSetPendingControlMode("media")
                            onNavigateTo(DockDestination.CONTROL.route)
                        }
                        com.example.ui.components.DockUseCasePreset.BEDSIDE_TRACKPAD -> {
                            viewModel.setLastControlInputMode("mouse")
                            onSetPendingControlMode("mouse")
                            onNavigateTo(DockDestination.CONTROL.route)
                        }
                        com.example.ui.components.DockUseCasePreset.WIRELESS_MIC -> {
                            viewModel.updateStreamConfig {
                                it.copy(
                                    mode = RemoteMode.MIC_AUDIO,
                                    audioSource = com.example.core.model.AudioSourceType.MIC,
                                    enableAudioWithVideo = true
                                )
                            }
                            onSetPendingAutoStartStream(true)
                            onNavigateTo(DockDestination.STREAM.route)
                        }
                        com.example.ui.components.DockUseCasePreset.DESKTOP_HUB -> {
                            viewModel.selectRemoteMode(RemoteMode.RDP)
                            onNavigateTo(DockDestination.STREAM.route)
                        }
                        com.example.ui.components.DockUseCasePreset.PC_GAME_HUB -> {
                            viewModel.selectRemoteMode(RemoteMode.MOONLIGHT)
                            viewModel.startWifiAudioReceiver(
                                com.example.core.link.WifiAudioConfig(
                                    role = com.example.core.link.WifiAudioRole.RECEIVE,
                                    delayMs = 20,
                                    lowLatency = true
                                )
                            )
                            onNavigateTo(DockDestination.STREAM.route)
                        }
                        com.example.ui.components.DockUseCasePreset.MOBILE_DEV_WORKSTATION -> {
                            viewModel.updateStreamConfig {
                                it.copy(
                                    mode = RemoteMode.VIRTUAL_DISPLAY,
                                    width = 1920,
                                    height = 1080,
                                    maxFps = 60,
                                    enableAudioWithVideo = true,
                                    inputSubset = com.example.core.model.InputSubset.ALL,
                                    cursorMode = com.example.core.model.CursorMode.ANDROID_UHID
                                )
                            }
                            onSetPendingAutoStartStream(true)
                            onNavigateTo(DockDestination.STREAM.route)
                        }
                        com.example.ui.components.DockUseCasePreset.REMOTE_PC_COMMAND -> {
                            viewModel.selectRemoteMode(RemoteMode.RDP)
                            onNavigateTo(DockDestination.STREAM.route)
                        }
                        com.example.ui.components.DockUseCasePreset.WEB_BRIDGE_STUDIO -> {
                            if (!isWebHubRunning) {
                                viewModel.toggleWebHub()
                            }
                            onNavigateTo(DockDestination.WEB_HUB.route)
                        }
                        com.example.ui.components.DockUseCasePreset.PRO_STREAM_STUDIO -> {
                            val resolvedAudioTarget = listOfNotNull(
                                linkTransportState.connectedPeer?.address?.substringBefore(':'),
                                connectedEndpoint?.substringBefore(':'),
                                uiState.selectedDevice?.host,
                                settings.sunshineHost,
                                savedDevices.firstOrNull()?.host
                            ).map { it.trim() }
                                .firstOrNull { host ->
                                    host.isNotBlank() &&
                                        host != "127.0.0.1" &&
                                        !host.equals("localhost", ignoreCase = true) &&
                                        host != "::1"
                                }
                            if (resolvedAudioTarget != null) {
                                viewModel.startWifiAudioMicSender(
                                    com.example.core.link.WifiAudioConfig(
                                        role = com.example.core.link.WifiAudioRole.SEND,
                                        targetHost = resolvedAudioTarget,
                                        source = com.example.core.link.WifiAudioSource.MICROPHONE,
                                        delayMs = 20,
                                        lowLatency = true
                                    )
                                )
                            } else {
                                viewModel.showBanner("Connect or select a target device for Wi-Fi Mic; starting Remote Camera")
                            }
                            viewModel.updateStreamConfig {
                                it.copy(
                                    mode = RemoteMode.REMOTE_CAM,
                                    enableAudioWithVideo = true
                                )
                            }
                            onSetPendingAutoStartStream(true)
                            onNavigateTo(DockDestination.STREAM.route)
                        }
                        com.example.ui.components.DockUseCasePreset.AIR_CINEMA_SUITE -> {
                            viewModel.startWifiAudioReceiver(
                                com.example.core.link.WifiAudioConfig(
                                    role = com.example.core.link.WifiAudioRole.RECEIVE,
                                    delayMs = 35,
                                    lowLatency = true
                                )
                            )
                            viewModel.setLastControlInputMode("air_mouse")
                            onSetPendingControlMode("air_mouse")
                            onNavigateTo(DockDestination.CONTROL.route)
                        }
                        com.example.ui.components.DockUseCasePreset.CAST_RECEIVER_TV -> {
                            val nextCfg = castReceiverState.config.copy(
                                enableAirPlay = true,
                                enableGoogleCast = true,
                                enableDlna = true,
                                autoOpenIncomingMedia = true
                            )
                            viewModel.castReceiverDelegate.start(overrideConfig = nextCfg, openStage = true)
                        }
                        com.example.ui.components.DockUseCasePreset.WEB_CASTER -> {
                            viewModel.openInBuiltInBrowser(
                                url = "https://duckduckgo.com",
                                title = "Web Caster"
                            )
                        }
                        com.example.ui.components.DockUseCasePreset.AIRPLAY_MEDIA_SPEAKER -> {
                            val nextCfg = castReceiverState.config.copy(
                                enableAirPlay = true,
                                enableDlna = true,
                                autoOpenIncomingMedia = true
                            )
                            viewModel.castReceiverDelegate.start(overrideConfig = nextCfg, openStage = true)
                        }
                        com.example.ui.components.DockUseCasePreset.WIRELESS_PRESENTATION_HUB -> {
                            val nextCfg = castReceiverState.config.copy(
                                enableAirPlay = true,
                                enableGoogleCast = true,
                                enableDlna = true,
                                autoOpenIncomingMedia = true
                            )
                            viewModel.castReceiverDelegate.start(overrideConfig = nextCfg, openStage = true)
                        }
                        com.example.ui.components.DockUseCasePreset.HOME_MEDIA_CASTER -> {
                            val serverHost = settings.sunshineHost.trim()
                                .ifBlank { settings.moonlightVPlusConfig.tailnetHost.trim() }
                            val targetUrl = when {
                                settings.homeServerUrl.isNotBlank() -> settings.homeServerUrl.trim()
                                serverHost.isNotBlank() -> "http://$serverHost:8096"
                                else -> "https://duckduckgo.com"
                            }
                            viewModel.openInBuiltInBrowser(
                                url = targetUrl,
                                title = if (settings.homeServerUrl.isNotBlank() || serverHost.isNotBlank()) {
                                    "Home Media Caster"
                                } else {
                                    "Web Caster"
                                }
                            )
                        }
                        com.example.ui.components.DockUseCasePreset.ADB_TV_PUSH -> {
                            viewModel.openInBuiltInBrowser(
                                url = "https://duckduckgo.com",
                                title = "Web Caster · TV Push"
                            )
                            if (adbState != AdbConnectionState.CONNECTED) {
                                viewModel.showBanner("Web Caster open — connect ADB TV in Link or pick a Cast target")
                            }
                        }
                        com.example.ui.components.DockUseCasePreset.DUAL_DEVICE_CINEMA -> {
                            val nextCfg = castReceiverState.config.copy(
                                enableAirPlay = true,
                                enableGoogleCast = true,
                                enableDlna = true,
                                autoOpenIncomingMedia = true
                            )
                            viewModel.castReceiverDelegate.start(overrideConfig = nextCfg, openStage = true)
                            viewModel.startWifiAudioReceiver(
                                com.example.core.link.WifiAudioConfig(
                                    role = com.example.core.link.WifiAudioRole.RECEIVE,
                                    delayMs = 35,
                                    lowLatency = true
                                )
                            )
                        }
                        com.example.ui.components.DockUseCasePreset.WEB_CASTER_REMOTE -> {
                            val nextCfg = castReceiverState.config.copy(
                                enableAirPlay = true,
                                enableGoogleCast = true,
                                enableDlna = true,
                                autoOpenIncomingMedia = true
                            )
                            if (!castReceiverState.running) {
                                viewModel.castReceiverDelegate.start(overrideConfig = nextCfg, openStage = false)
                            }
                            viewModel.setLastControlInputMode("media")
                            onSetPendingControlMode("media")
                            onNavigateTo(DockDestination.CONTROL.route)
                        }
                        com.example.ui.components.DockUseCasePreset.AMBIENT_CAST_KIOSK -> {
                            val nextCfg = castReceiverState.config.copy(
                                enableAirPlay = true,
                                enableGoogleCast = true,
                                enableDlna = true,
                                autoOpenIncomingMedia = true
                            )
                            viewModel.castReceiverDelegate.start(overrideConfig = nextCfg, openStage = true)
                        }
                        com.example.ui.components.DockUseCasePreset.SECOND_SCREEN_DESK -> {
                            viewModel.updateStreamConfig {
                                it.copy(
                                    mode = RemoteMode.VIRTUAL_DISPLAY,
                                    width = 1920,
                                    height = 1080,
                                    maxFps = 60,
                                    enableAudioWithVideo = true,
                                    vdDesktopMode = true,
                                    inputSubset = com.example.core.model.InputSubset.ALL,
                                    cursorMode = com.example.core.model.CursorMode.ANDROID_UHID
                                )
                            }
                            onSetPendingAutoStartStream(true)
                            onNavigateTo(DockDestination.STREAM.route)
                        }
                        com.example.ui.components.DockUseCasePreset.WATCH_WRIST_REMOTE -> {
                            val watchPeer = linkTransportState.discoveredPeers.firstOrNull {
                                it.transport == LinkTransportType.WEAR_DATA_LAYER
                            }
                            if (watchPeer != null && linkTransportState.connectedPeer?.id != watchPeer.id) {
                                viewModel.deviceLink.connectPeer(watchPeer)
                            } else if (watchPeer == null) {
                                viewModel.showBanner("Open Link and scan to pair your Wear OS watch")
                            }
                            onNavigateTo(DockDestination.LINK.route)
                        }
                    }
                },
                onToggleMdnsScan = viewModel::toggleMdnsDiscovery,
                onAddDevice = viewModel::addOrUpdateDevice,
                onPairDevice = viewModel::pairWirelessDevice,
                onClearPairingFeedback = viewModel::clearPairingFeedback,
                onImportDiscovered = viewModel::importDiscoveredService,
                onRenameDevice = viewModel::renameDevice,
                onConnectDevice = viewModel::connectAdb,
                onDisconnectAdb = viewModel::disconnectAdb,
                onDeleteDevice = viewModel::deleteDevice,
                onResetDeviceProfile = viewModel::resetDeviceStreamProfile,
                onLaunchPinnedApp = viewModel::launchPinnedRemoteApp,
                onStreamPinnedApp = { app ->
                    viewModel.streamPinnedRemoteApp(app)
                    onNavigateTo(DockDestination.STREAM.route)
                },
                onRenamePinnedApp = viewModel::renamePinnedRemoteApp,
                onUnpinRemoteApp = viewModel::unpinRemoteApp,
                onResetTargetDisplay = viewModel::resetTargetDisplay,
                displayRecoveryState = displayRecoveryState,
                autoRestoreOnReconnect = settings.autoRestoreOnReconnect,
                restoreOnIntentionalDisconnect = settings.restoreOnIntentionalDisconnect,
                restoreOriginalPowerState = settings.restoreOriginalPowerState,
                onSetAutoRestoreOnReconnect = viewModel::setAutoRestoreOnReconnect,
                onSetRestoreOnIntentionalDisconnect = viewModel::setRestoreOnIntentionalDisconnect,
                onSetRestoreOriginalPowerState = viewModel::setRestoreOriginalPowerState,
                onForceRestoreTargetDisplay = viewModel::forceRestoreTargetDisplay,
                onResetToDeviceDefaults = viewModel::resetTargetDisplayToDefaults,
                onRefreshRecoveryStatus = viewModel::refreshDisplayRecoveryStatus,
                onClearSnapshotForKey = viewModel::clearSavedDisplaySnapshotForKey,
                onOpenSettings = {
                    navController.navigate(ROUTE_SETTINGS) {
                        launchSingleTop = true
                    }
                },
                hiddenModeIds = effectiveHiddenModeIds,
                openTerminalNonce = openDockTerminalNonce,
                pendingTerminalCommand = pendingDockTerminalCommand,
                onConsumePendingTerminalCommand = onConsumePendingDockTerminalCommand,
                onRunTerminalCommand = { cmd -> viewModel.runTerminalCommand(DockTerminalContext.DOCK, cmd) },
                onRunTerminalCommandForContext = viewModel::runTerminalCommand,
                onPickApkForAdb = {
                    apkPickerLauncher.launch(
                        arrayOf("application/vnd.android.package-archive", "application/octet-stream")
                    )
                },
                onOpenTermux = viewModel::openExternalTermux,
                onOpenTermuxPackage = viewModel::openExternalTermuxPackage,
                streamDeckModeScope = settings.streamDeckModeScope,
                onSelectStreamDeckModeScope = viewModel::setStreamDeckModeScope,
                controlDeckTransportScope = settings.controlDeckTransportScope,
                onSelectControlDeckTransportScope = viewModel::setControlDeckTransportScope,
                termuxDeckModeScope = settings.termuxDeckModeScope,
                onSelectTermuxDeckModeScope = viewModel::setTermuxDeckModeScope,
                selectedTerminalModeId = settings.selectedTerminalModeId,
                onSelectTerminalMode = viewModel::setSelectedTerminalModeId,
                linkTransportState = linkTransportState,
                linkDeviceState = deviceLinkState,
                bondedBtHosts = hidState.bondedHosts,
                onCycleLinkTransport = {
                    val tsPeers = homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
                    viewModel.deviceLink.cycleTransport()
                    viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
                },
                onSelectLinkTransport = { mode ->
                    val tsPeers = homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
                    viewModel.deviceLink.selectTransport(mode)
                    viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
                },
                onConnectLinkPeer = viewModel.deviceLink::connectPeer,
                onSelectLocalDevice = viewModel.deviceLink::selectLocalDevice,
                onConnectDirectIp = viewModel.deviceLink::connectManualTailscale,
                onScanLinkPeers = {
                    val tsPeers = homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
                    viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
                },
                onStopScanLinkPeers = viewModel.deviceLink::stopScan,
                onSearchAllDevices = {
                    val tsPeers = homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
                    viewModel.deviceLink.scanPeers(
                        savedDevices = savedDevices,
                        extraTailscalePeers = tsPeers,
                        scanAllTransports = true
                    )
                    if (!isMdnsScanning) {
                        viewModel.toggleMdnsDiscovery()
                    }
                },
                onStopSearchAllDevices = {
                    viewModel.deviceLink.stopScan()
                    if (isMdnsScanning) {
                        viewModel.toggleMdnsDiscovery()
                    }
                },
                hidState = hidState,
                onEnableHid = onRequestEnableBluetoothHid,
                onMakeHidDiscoverable = onRequestBluetoothDiscoverable,
                onRefreshHidHosts = viewModel::refreshBluetoothHosts,
                onConnectHidHost = viewModel::connectBluetoothHost,
                onDisconnectHidHost = viewModel::disconnectBluetoothHost,
                onScanHidNearby = {
                    dockApp?.bluetoothHidController?.startDiscoveryScan()
                },
                onStopScanHidNearby = {
                    dockApp?.bluetoothHidController?.stopDiscoveryScan()
                },
                onPairDiscoveredHidHost = { addr ->
                    dockApp?.bluetoothHidController?.pairAndConnectHost(addr)
                },
                onOpenBtSettings = { viewModel.launchExternalAppFromTerminal("bt") },
                discoveredRemoteHosts = discoveredRemoteHosts,
                scanningRemoteServices = scanningRemoteServices,
                onScanAllRemoteHosts = {
                    listOf(
                        com.example.core.network.RemoteDiscoveryService.MOONLIGHT,
                        com.example.core.network.RemoteDiscoveryService.RDP,
                        com.example.core.network.RemoteDiscoveryService.VNC,
                        com.example.core.network.RemoteDiscoveryService.STEAM,
                        com.example.core.network.RemoteDiscoveryService.RUSTDESK,
                        com.example.core.network.RemoteDiscoveryService.NOMACHINE
                    ).forEach { svc ->
                        viewModel.scanRemoteHosts(svc, autoSelectIfSingle = false)
                    }
                },
                onSelectDiscoveredRemoteHost = { svc, host ->
                    viewModel.selectDiscoveredRemoteHost(svc, host)
                    onNavigateTo(DockDestination.STREAM.route)
                },
                onOpenLink = { onNavigateTo(DockDestination.LINK.route) },
                scrollToTopNonce = dockScrollToTopNonce,
                onConsumeScrollToTop = onConsumeDockScrollToTop,
                showStreamDeck = activeDockProfile.showStreamDeck,
                showControlDeck = activeDockProfile.showControlDeck,
                showLinkDeck = activeDockProfile.showLinkDeck,
                showTerminalDeck = activeDockProfile.showTerminalDeck,
                showAppsDeck = activeDockProfile.showAppsDeck,
                onSetShowStreamDeck = viewModel::setShowStreamDeck,
                onSetShowControlDeck = viewModel::setShowControlDeck,
                onSetShowLinkDeck = viewModel::setShowLinkDeck,
                onSetShowTerminalDeck = viewModel::setShowTerminalDeck,
                onSetShowAppsDeck = viewModel::setShowAppsDeck,
                deckOrder = activeDockProfile.deckOrder,
                onMoveDeckOrder = viewModel::moveDockDeck,
                deckLayoutStyle = settings.dockDeckLayoutStyle,
                expandedDeckIds = settings.dockExpandedDeckIds,
                dockTileConfigs = settings.dockTileConfigs,
                onUpdateTileConfig = viewModel::updateDockTileConfig,
                onCycleTileOrientation = viewModel::cycleDockTileOrientation,
                freeformDecks = activeDockProfile.freeformDecks,
                onUpsertFreeformDeck = viewModel::upsertFreeformDockDeck,
                onDeleteFreeformDeck = viewModel::deleteFreeformDockDeck,
                onMoveFreeformDeck = viewModel::moveFreeformDockDeck,
                onSetFreeformDeckVisible = viewModel::setFreeformDockDeckVisible,
                onCycleFreeformDeckOrientation = viewModel::cycleFreeformDeckOrientation,
                onCycleFreeformDeckOption = viewModel::cycleFreeformDeckOption,
                onToggleDeckExpanded = viewModel::toggleDockDeckExpanded,
                onLinkMediaAction = viewModel.deviceLink::sendMediaAction,
                onLinkToggleMute = {
                    val mediaVol = deviceLinkState.soundMedia.volumes[VolumeStreamType.MEDIA]
                    val current = mediaVol?.current ?: 0
                    val max = (mediaVol?.max ?: 15).coerceAtLeast(1)
                    val target = if (current > 0) 0 else (max / 2).coerceAtLeast(1)
                    viewModel.deviceLink.setVolume(VolumeStreamType.MEDIA, target)
                },
                onLinkSetVolume = { target ->
                    viewModel.deviceLink.setVolume(VolumeStreamType.MEDIA, target)
                },
                onLinkSetBrightness = viewModel.deviceLink::setBrightness,
                onLinkToggleAutoBrightness = {
                    viewModel.deviceLink.setAutoBrightness(!deviceLinkState.display.autoBrightness)
                },
                onLinkToggleQuickSettingById = viewModel::toggleLinkQuickSettingById,
                onLinkRemoteScreenshot = viewModel.deviceLink::takeRemoteScreenshot,
                onLinkLockScreen = viewModel.deviceLink::lockRemoteScreen,
                onWakeHomePc = viewModel::wakeHomePc,
                onRefreshHomeServer = { viewModel.refreshHomeServerHome() },
                heroBannerStyle = settings.deckHeroBannerStyle,
                customHeroBannerPath = settings.heroBannerPathForDeck(0),
                heroBannerPathForDeck = settings::heroBannerPathForDeck,
                pinnedHeaderDeviceKey = settings.pinnedHeaderDeviceKey,
                onPinHeaderDevice = viewModel::setPinnedHeaderDeviceKey,
                shareTelemetryEnabled = settings.shareTelemetryWithPeers,
                backgroundTelemetryEnabled = settings.backgroundTelemetryEnabled,
                onSetShareTelemetryEnabled = viewModel::setShareTelemetryWithPeers,
                onSetBackgroundTelemetryEnabled = viewModel::setBackgroundTelemetryEnabled,
                onRefreshFleetTelemetry = { viewModel.refreshAllPeerTelemetry(silent = false) },
                onTogglePeerTelemetryPermission = viewModel::setPeerTelemetryPermission,
                onTogglePeerClipboardPermission = viewModel::setPeerClipboardPermission,
                onSavePeerAsProfile = viewModel::saveDockLinkPeerAsProfile,
                onSaveDiscoveredPeerAsProfile = viewModel::saveDiscoveredLinkPeerAsProfile,
                castReceiverState = castReceiverState,
                onCastControlAction = { action ->
                    when (action) {
                        "open_stage" -> viewModel.castReceiverDelegate.openStage(autoStartIfStopped = true)
                        "web_caster" -> viewModel.openInBuiltInBrowser(
                            url = "https://duckduckgo.com",
                            title = "Web Caster"
                        )
                        "toggle_receiver" -> viewModel.castReceiverDelegate.toggle()
                        "play_pause" -> viewModel.castReceiverDelegate.togglePlayPause()
                        "stop_cast" -> viewModel.castReceiverDelegate.stopActiveMedia()
                    }
                },
                isWifiAudioActive = wifiAudioState.isActive || remoteSndcpyAudioState.isActive,
                isWebHubRunning = isWebHubRunning,
                isBuiltInBrowserOpen = builtInBrowserSession != null
            )
        }

        composable(DockDestination.LINK.route) {
            val tsPeers = remember(homeServerState.homeSnapshot) {
                homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
            }
            LaunchedEffect(savedDevices, tsPeers) {
                viewModel.deviceLink.updateCachedTargets(savedDevices, tsPeers)
            }
            val linkLocalIps = remember(uiState.localDeviceTelemetry?.ipAddress) {
                com.example.ui.LocalDeviceIdentity.resolveLocalIpv4Set(uiState.localDeviceTelemetry?.ipAddress)
            }
            val linkOpenAdbHosts = remember(discoveredServices, savedDevices, settings.savedDeviceProfiles, adbState, connectedEndpoint, linkLocalIps) {
                val connectedHost = if (adbState == AdbConnectionState.CONNECTED) {
                    connectedEndpoint?.substringBefore(':')?.trim()?.lowercase().orEmpty()
                } else ""
                val savedHosts = buildSet {
                    savedDevices.forEach { if (it.host.isNotBlank()) add(it.host.lowercase()) }
                    settings.savedDeviceProfiles.forEach {
                        if (it.adbHost.isNotBlank()) add(it.adbHost.lowercase())
                        if (it.tailscaleHost.isNotBlank()) add(it.tailscaleHost.lowercase())
                    }
                }
                discoveredServices
                    .filter { svc ->
                        val host = svc.host.lowercase()
                        !svc.isPairingService &&
                            host in savedHosts &&
                            host != connectedHost &&
                            host !in linkLocalIps
                    }
                    .map { it.host.lowercase() }
                    .toSet()
            }
            val latestScreenshot by viewModel.deviceLink.latestScreenshot.collectAsStateWithLifecycle()
            LinkScreen(
                state = deviceLinkState,
                transportState = linkTransportState,
                adbState = adbState,
                connectedEndpoint = connectedEndpoint,
                activeDeviceName = activeDeviceName,
                savedDevices = savedDevices,
                savedDeviceProfiles = settings.savedDeviceProfiles,
                openAdbHosts = linkOpenAdbHosts,
                onAutoConnect = { viewModel.deviceLink.triggerAutoConnectIfIdle(savedDevices, tsPeers) },
                onCycleTransport = {
                    viewModel.deviceLink.cycleTransport()
                    viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
                },
                onSelectTransport = { mode ->
                    viewModel.deviceLink.selectTransport(mode)
                    viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
                },
                onScanPeers = { viewModel.deviceLink.scanPeers(savedDevices, tsPeers) },
                onStopScan = viewModel.deviceLink::stopScan,
                onConnectPeer = viewModel.deviceLink::connectPeer,
                onConnectDevice = viewModel::connectAdb,
                onSelectLocalDevice = {
                    viewModel.stopConnectedDeviceSoundToHere()
                    viewModel.deviceLink.selectLocalDevice()
                },
                onDisconnectLink = {
                    viewModel.stopConnectedDeviceSoundToHere()
                    if (linkTransportState.isControllingLocalDevice || linkTransportState.isDirectPeerConnected) {
                        viewModel.deviceLink.disconnectDirectPeer()
                    } else {
                        viewModel.disconnectAdb()
                    }
                },
                onSwitchToWatch = viewModel.deviceLink::switchActiveLinkToWatch,
                onOpenSettings = {
                    navController.navigate(ROUTE_SETTINGS) {
                        launchSingleTop = true
                    }
                },
                onOpenHubAdmin = {
                    navController.navigate(DockDestination.WEB_HUB.route) {
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                autoConnectLinkEnabled = settings.autoConnectLinkPeer,
                onSetAutoConnectLink = viewModel.deviceLink::setAutoConnectEnabled,
                liveAutoSyncEnabled = settings.linkLiveAutoSyncEnabled,
                onSetLiveAutoSyncEnabled = viewModel::setLinkLiveAutoSyncEnabled,
                onToggleLinkHostServer = viewModel.deviceLink::setHostServerEnabled,
                onRequestLinkPermissions = {
                    val perms = (viewModel.deviceLink.transportRouter.requiredNearbyPermissions() +
                        viewModel.deviceLink.transportRouter.requiredBluetoothPermissions()).distinct()
                    if (perms.isNotEmpty()) {
                        linkPermissionLauncher.launch(perms.toTypedArray())
                    } else {
                        viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
                    }
                },
                onConnectManualTailscale = viewModel.deviceLink::connectManualTailscale,
                onOpenWearPreview = onOpenWearPreview,
                allowDestructiveLinkOps = settings.allowDestructiveLinkOps,
                onSetAllowDestructiveLinkOps = viewModel::setAllowDestructiveLinkOps,
                onClearTrustedLinkPeers = viewModel::clearTrustedLinkPeers,
                configuredWireGuardIp = settings.wireguardConfig.peerIp.ifBlank { settings.selfHostedAltIps.wireguardIp },
                onRefreshCategory = viewModel.deviceLink::refreshCategory,
                onSyncAll = viewModel.deviceLink::refreshAll,
                onCycleDevice = {
                    viewModel.deviceLink.cycleDevice(savedDevices, viewModel::connectAdb)
                },
                onSetVolume = viewModel.deviceLink::setVolume,
                onSetRingerMode = viewModel.deviceLink::setRingerMode,
                onSetDndMode = viewModel.deviceLink::setDndMode,
                onMediaAction = viewModel.deviceLink::sendMediaAction,
                onSeekMedia = viewModel.deviceLink::seekMediaTo,
                onToggleShuffle = viewModel.deviceLink::toggleShuffle,
                onCycleRepeat = viewModel.deviceLink::cycleRepeat,
                onSelectMediaApp = viewModel.deviceLink::selectMediaApp,
                pinnedMediaApps = settings.pinnedMediaApps,
                onTogglePinMediaApp = viewModel.deviceLink::togglePinMediaApp,
                onStartSleepTimer = viewModel.deviceLink::startSleepTimer,
                onCancelSleepTimer = viewModel.deviceLink::cancelSleepTimer,
                isPrivilegedShellActive = remember(
                    shizukuStatus.isReady,
                    adbState,
                    linkTransportState.isControllingLocalDevice,
                    linkTransportState.connectedPeer,
                    deviceLinkState.targetPrivilegedShell
                ) {
                    viewModel.deviceLink.hasPrivilegedShell()
                },
                onSetAppVolume = viewModel.deviceLink::setAppVolume,
                onToggleAppMute = viewModel.deviceLink::toggleAppMute,
                onSelectAudioOutput = viewModel::selectLinkAudioOutput,
                onOpenAudioOutputSwitcher = viewModel.deviceLink::openAudioOutputSwitcher,
                onToggleFindDevice = viewModel.deviceLink::toggleFindDeviceRinging,
                remoteSndcpyAudioState = remoteSndcpyAudioState,
                onStartConnectedDeviceSound = {
                    viewModel.startConnectedDeviceSoundToHere(activeDeviceName.orEmpty())
                },
                onStopConnectedDeviceSound = viewModel::stopConnectedDeviceSoundToHere,
                onSetRemoteSndcpyMuted = viewModel::setRemoteSndcpyMuted,
                onSetRemoteSndcpyGain = viewModel::setRemoteSndcpyGain,
                onSetRemoteSndcpyDelay = viewModel::setRemoteSndcpyDelay,
                onSetBrightness = viewModel.deviceLink::setBrightness,
                onSetAutoBrightness = viewModel.deviceLink::setAutoBrightness,
                onSetScreenTimeout = viewModel.deviceLink::setScreenTimeout,
                onSetAutoRotation = viewModel.deviceLink::setAutoRotation,
                onSetForcedOrientation = viewModel.deviceLink::setForcedOrientation,
                onSetDarkMode = viewModel.deviceLink::setDarkMode,
                onSetNightLight = viewModel.deviceLink::setNightLight,
                onSetResolution = viewModel.deviceLink::setResolution,
                onSetDensity = viewModel.deviceLink::setDensity,
                onSetRefreshRate = viewModel.deviceLink::setRefreshRate,
                onSetScreenAwake = viewModel.deviceLink::setScreenAwake,
                onSetKeepScreenAwake = viewModel.deviceLink::setKeepScreenAwake,
                onSetExtraDim = viewModel.deviceLink::setExtraDim,
                onSetAlwaysOnDisplay = viewModel.deviceLink::setAlwaysOnDisplay,
                onSetBatterySaver = viewModel.deviceLink::setBatterySaver,
                onReboot = viewModel.deviceLink::rebootDevice,
                onShutdown = viewModel.deviceLink::shutdownDevice,
                onLoadManagedApps = viewModel.deviceLink::loadManagedApps,
                onLaunchApp = viewModel.deviceLink::launchApp,
                onForceStopApp = viewModel.deviceLink::forceStopApp,
                onClearAppData = viewModel.deviceLink::clearAppData,
                onToggleAppEnabled = viewModel.deviceLink::toggleAppEnabled,
                onUninstallApp = viewModel.deviceLink::uninstallApp,
                onLoadRunningServices = viewModel.deviceLink::loadRunningServices,
                isInstallingSelf = uiState.isInstallingSelf,
                wearInstallStatus = uiState.wearInstallStatus,
                shizukuStatus = shizukuStatus,
                shizukuApkInstallStatus = uiState.shizukuApkInstallStatus,
                onInstallSelfToTarget = viewModel::installSelfOnConnectedTarget,
                onDownloadAndInstallWearApk = viewModel::downloadAndInstallLatestWearApk,
                onOpenWatchPlayStore = viewModel::openWatchPlayStore,
                onOpenGitHubReleases = viewModel::openGitHubReleases,
                onLaunchSelfOnTarget = viewModel::launchSelfOnConnectedTarget,
                onPickCustomApkForTarget = {
                    apkPickerLauncher.launch(
                        arrayOf("application/vnd.android.package-archive", "application/octet-stream")
                    )
                },
                onPickApkForLocalDevice = {
                    shizukuApkPickerLauncher.launch(
                        arrayOf("application/vnd.android.package-archive", "application/octet-stream")
                    )
                },
                onRunLocalAdbShell = viewModel::runLocalAdbShell,
                onRunRemoteAdbShell = viewModel::runRemoteAdbShell,
                onRefreshShizukuStatus = viewModel::refreshShizukuStatus,
                clipboardAllowedForTarget = remember(
                    settings.savedDeviceProfiles,
                    linkTransportState.connectedPeer,
                    connectedEndpoint,
                    linkTransportState.isControllingLocalDevice
                ) {
                    viewModel.isClipboardAllowedForActiveLinkTarget()
                },
                onToggleQuickSetting = { key, enabled -> viewModel.deviceLink.toggleQuickSetting(key, enabled) },
                onPushClipboard = { viewModel.pushLinkClipboard() },
                onPullClipboard = viewModel::pullLinkClipboard,
                onOpenUrlOnTarget = { url -> viewModel.deviceLink.openUrlOnTarget(url) },
                onOpenUrlOnTargetWithResult = { url, onSuccess ->
                    viewModel.deviceLink.openUrlOnTarget(url, onSuccess)
                },
                onTakeRemoteScreenshot = viewModel.deviceLink::takeRemoteScreenshot,
                latestScreenshot = latestScreenshot,
                onDismissScreenshot = viewModel.deviceLink::dismissScreenshotPreview,
                onSaveScreenshot = { viewModel.deviceLink.saveLatestScreenshot(context) },
                onShareScreenshot = { viewModel.deviceLink.shareLatestScreenshot(context) },
                onLockRemoteScreen = viewModel.deviceLink::lockRemoteScreen,
                canModifyLocalSettings = viewModel.deviceLink::canModifyLocalSettings,
                onOpenWriteSettings = viewModel.deviceLink::openWriteSettingsPermission
            )
        }

        composable(ROUTE_SETTINGS) {
            SettingsScreen(
                uiState = uiState,
                settings = settings,
                logCount = sessionLogs.size,
                sessionLogs = sessionLogs,
                onSetThemeMode = viewModel::setThemeMode,
                onSetAccentPreset = viewModel::setAccentPreset,
                onSetUseDynamicColor = viewModel::setUseDynamicColor,
                onSetBeautifulLoadingBars = viewModel::setBeautifulLoadingBars,
                onSetKeepScreenOn = viewModel::setKeepScreenOn,
                onSetAutoReconnectAdb = viewModel::setAutoReconnectAdbOnLaunch,
                onSetAutoReconnectHid = viewModel::setAutoReconnectHidOnResume,
                onSetLowLatencyDecoder = viewModel::setLowLatencyDecoder,
                onSetDefaultResolutionTier = viewModel::setDefaultResolutionTier,
                onSetResolutionLabelStyle = viewModel::setResolutionLabelStyle,
                onSetDefaultMaxFps = viewModel::setDefaultMaxFps,
                onClearLogs = viewModel::clearLogs,
                onResetAllSettings = viewModel::resetAllSettingsToDefaults,
                onSetAllowRemoteAdbShell = viewModel::setAllowRemoteAdbShell,
                onSetAllowDestructiveLinkOps = viewModel::setAllowDestructiveLinkOps,
                onClearTrustedLinkPeers = viewModel::clearTrustedLinkPeers,
                trustedPeerCount = viewModel.trustedLinkPeerCount(),
                trustedTlsPinCount = viewModel.trustedTlsPinCount(),
                powerBudgetState = powerBudgetState,
                onSetBatteryPowerMode = viewModel::setBatteryPowerMode,
                onSetPowerSubsystemOverrides = viewModel::setPowerSubsystemOverrides,
                onResetPowerSubsystemOverrides = viewModel::resetPowerSubsystemOverrides,
                onSetPausePollingInBackground = viewModel::setPausePollingInBackground,
                onSetShowStreamDeck = { style, visible -> viewModel.setShowStreamDeck(visible, style) },
                onSetShowControlDeck = { style, visible -> viewModel.setShowControlDeck(visible, style) },
                onSetShowLinkDeck = { style, visible -> viewModel.setShowLinkDeck(visible, style) },
                onSetShowTerminalDeck = { style, visible -> viewModel.setShowTerminalDeck(visible, style) },
                onSetShowAppsDeck = { style, visible -> viewModel.setShowAppsDeck(visible, style) },
                onMoveDeckOrder = { style, deckId, delta -> viewModel.moveDockDeck(deckId, delta, style) },
                onSetDeckLayoutStyle = viewModel::setDockDeckLayoutStyle,
                onUpdateTileConfig = viewModel::updateDockTileConfig,
                onCycleTileOrientation = viewModel::cycleDockTileOrientation,
                onUpsertFreeformDeck = { style, deck -> viewModel.upsertFreeformDockDeck(deck, style) },
                onDeleteFreeformDeck = { style, id -> viewModel.deleteFreeformDockDeck(id, style) },
                onMoveFreeformDeck = { style, id, delta -> viewModel.moveFreeformDockDeck(id, delta, style) },
                onSetFreeformDeckVisible = { style, id, visible -> viewModel.setFreeformDockDeckVisible(id, visible, style) },
                onSetDeckHeroBannerStyle = viewModel::setDeckHeroBannerStyle,
                onPickCustomHeroBanners = viewModel::setCustomHeroBannersFromUris,
                onClearCustomHeroBanner = viewModel::clearCustomHeroBanner,
                onSetShareTelemetryWithPeers = viewModel::setShareTelemetryWithPeers,
                onSetBackgroundTelemetryEnabled = viewModel::setBackgroundTelemetryEnabled,
                onSetBackgroundTelemetryIntervalMinutes = viewModel::setBackgroundTelemetryIntervalMinutes,
                onOpenStartupGuide = onOpenStartupGuide,
                onOpenExternalUrl = viewModel::openInBuiltInBrowser,
                onExportBackup = viewModel::exportProfileBackupToUri,
                onImportBackup = viewModel::importProfileBackupFromUri,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(DockDestination.CONTROL.route) {
            DisposableEffect(Unit) {
                viewModel.onControlTabVisibilityChanged(true)
                onDispose {
                    viewModel.onControlTabVisibilityChanged(false)
                }
            }
            ControlScreen(
                physicalPads = physicalPads,
                shareInputState = shareInputState,
                settings = settings,
                hidState = hidState,
                adbState = adbState,
                connectedEndpoint = connectedEndpoint,
                streamConfig = uiState.streamConfig,
                streamTelemetry = streamTelemetry,
                dsuServerStatus = dsuServerStatus,
                moonlightSessionState = moonlightSessionState,
                moonlightVPlusConfig = settings.moonlightVPlusConfig,
                vncSessionState = vncSessionState,
                freeRdpSessionState = freeRdpSessionState,
                deskflowConnected = extraRemoteState.isKvmConnected,
                deskflowStatusDetail = extraRemoteState.statusDetail,
                sunshineHost = settings.sunshineHost,
                enabledRemoteDesktopModes = enabledRemoteDesktopModes,
                openSharePaneInitially = false,
                initialControlMode = pendingControlMode,
                isFullScreen = isControlFullScreen,
                terminalLines = uiState.terminalOutputByContext[DockTerminalContext.CONTROL].orEmpty(),
                termuxInstalled = uiState.installedStatus.termuxInstalled,
                callbacks = com.example.ui.screens.ControlScreenCallbacks(
                    onUpdateStreamConfig = viewModel::updateStreamConfig,
                    onStartInputPassthrough = viewModel::startInputPassthrough,
                    onStopInputPassthrough = viewModel::stopStreamSession,
                    onSelectShareInputTarget = viewModel::selectShareInputTarget,
                    onToggleShareInputPad = viewModel::toggleShareInputPad,
                    onStopShareInputSession = viewModel::stopShareInputSession,
                    onEnableHid = onRequestEnableBluetoothHid,
                    onMakeDiscoverable = onRequestBluetoothDiscoverable,
                    onRefreshHosts = viewModel::refreshBluetoothHosts,
                    onConnectHost = viewModel::connectBluetoothHost,
                    onDisconnectHost = viewModel::disconnectBluetoothHost,
                    onOpenConnectionHub = { onNavigateTo(DockDestination.DOCK.route) },
                    onReleaseAllHidInputs = viewModel::releaseAllHidInputs,
                    onSetTrackpadSensitivity = viewModel::setTrackpadSensitivity,
                    onSetAirMouseSensitivity = viewModel::setAirMouseSensitivity,
                    onSetNaturalScroll = viewModel::setNaturalScroll,
                    onSetShowTrackpadButtons = viewModel::setShowTrackpadButtons,
                    onSetAmoledFullScreen = viewModel::setAmoledFullScreen,
                    onSetPinchCalibration = viewModel::setPinchCalibration,
                    onHidMouseMove = viewModel::sendHidMouseMove,
                    onSetHidMouseButton = viewModel::setHidMouseButton,
                    onHidMouseClick = viewModel::sendHidMouseClick,
                    onHidZoomWheel = viewModel::sendHidZoomWheel,
                    onHidKeyTap = viewModel::sendHidKeyTap,
                    onHidText = viewModel::sendHidText,
                    onHidConsumerKey = viewModel::sendHidConsumerKey,
                    onHidGamepadReport = viewModel::sendHidGamepadReport,
                    onHidGamepadReport16 = viewModel::sendHidGamepadReport16,
                    onHidWheelReport = viewModel::sendHidRacingWheelReport,
                    onHidFlightReport = viewModel::sendHidFlightStickReport,
                    onHidMotionReport = viewModel::sendHidMotionControllerReport,
                    onHidButtonBoxReport = viewModel::sendHidButtonBoxReport,
                    onHidAdvancedExtras = viewModel::updateHidAdvancedExtras,
                    onHidAdvancedGyroAxes = viewModel::updateHidAdvancedAxesOnly,
                    onUpdateDsuGamepadState = viewModel::updateDsuGamepadState,
                    onResetHidGamepad = viewModel::resetHidGamepad,
                    onAdbTap = { x, y ->
                        viewModel.sendControlScrcpyTouch(MotionEvent.ACTION_DOWN, x, y)
                        viewModel.sendControlScrcpyTouch(MotionEvent.ACTION_UP, x, y)
                    },
                    onAdbSwipe = viewModel::sendControlScrcpySwipe,
                    onAdbKey = viewModel::sendControlScrcpyKey,
                    onAdbKeyWithMeta = viewModel::sendControlScrcpyKeyWithMeta,
                    onAdbKeyAction = viewModel::sendControlScrcpyKeyAction,
                    onAdbText = viewModel::sendControlScrcpyText,
                    onSetGamepadAppearance = viewModel::setGamepadAppearance,
                    onSetGamepadVibrationIntensity = viewModel::setGamepadVibrationIntensity,
                    onTestGamepadVibration = viewModel::testGamepadVibration,
                    onSetGamepadStyle = viewModel::setGamepadStyle,
                    onSetGamepadGyro = viewModel::setGamepadGyro,
                    onSetGamepadGyroTarget = viewModel::setGamepadGyroTarget,
                    onSetGamepadAnalogTriggers = viewModel::setGamepadAnalogTriggers,
                    onSetGamepadDigitalTriggerButtons = viewModel::setGamepadDigitalTriggerButtons,
                    onSetGamepadReportIntervalMs = viewModel::setGamepadReportIntervalMs,
                    onSetGamepadFreeSticks = viewModel::setGamepadFreeSticks,
                    onSetGamepadAbxyHoldLock = viewModel::setGamepadAbxyHoldLock,
                    onSetGamepadStickClickL3R3 = viewModel::setGamepadStickClickL3R3,
                    onSetGamepadDsuServerEnabled = viewModel::setGamepadDsuServerEnabled,
                    onSetGamepadHidProfile = viewModel::setGamepadHidProfile,
                    onSetGamepadButtonBoxCount = viewModel::setGamepadButtonBoxCount,
                    onSetGamepadButtonBoxLabel = viewModel::setGamepadButtonBoxLabel,
                    onSetGamepadShowReadouts = viewModel::setGamepadShowReadouts,
                    onSetGamepadControlOffsets = viewModel::setGamepadControlOffsets,
                    onApplyGamepadGenrePreset = viewModel::applyGamepadGenrePreset,
                    onSetGamepadGeometryLayout = viewModel::setGamepadGeometryLayout,
                    onSaveGamepadSpecialistSubModes = viewModel::setGamepadSpecialistSubModes,
                    onSetGamepadLayoutConfig = viewModel::setGamepadLayoutConfig,
                    onAddGamepadMacro = viewModel::addGamepadMacro,
                    onRenameGamepadMacro = viewModel::renameGamepadMacro,
                    onToggleGamepadMacroTurbo = viewModel::toggleGamepadMacroTurbo,
                    onDeleteGamepadMacro = viewModel::deleteGamepadMacro,
                    onUpdateMoonlightVPlusConfig = viewModel::updateMoonlightVPlusConfig,
                    onDispatchGameStreamInput = viewModel::dispatchGameStreamInput,
                    onDispatchRemoteDesktopInput = viewModel::dispatchRemoteDesktopInput,
                    onOpenRemoteDesktopTab = { onNavigateTo(DockDestination.STREAM.route) },
                    onResetGamepadCustomization = viewModel::resetGamepadCustomization,
                    onConnectScrcpyControl = viewModel::startScrcpyControlOnly,
                    onScrcpyMouseMove = viewModel::sendScrcpyRelativeMouse,
                    onSetScrcpyMouseButton = viewModel::setScrcpyMouseButton,
                    onScrcpyMouseClick = viewModel::sendScrcpyMouseClick,
                    onScrcpyExpandNotifs = viewModel::scrcpyExpandNotifications,
                    onScrcpyRotate = viewModel::scrcpyRotateDevice,
                    onScrcpyBackOrWake = viewModel::scrcpyBackOrWake,
                    onAutoReconnectHid = viewModel::autoReconnectHidIfIdle,
                    onExecuteMediaMacro = viewModel::executeMediaMacro,
                    onAddMediaMacro = viewModel::addMediaMacro,
                    onUpdateMediaMacro = viewModel::updateMediaMacro,
                    onDeleteMediaMacro = viewModel::deleteMediaMacro,
                    onResetMediaMacros = viewModel::resetMediaMacros,
                    onSetShowKeyboardModifiers = viewModel::setShowKeyboardModifiers,
                    onSetVolumeKeyClickMode = viewModel::setVolumeKeyClickMode,
                    onSetTrackpadAccelCurve = viewModel::setTrackpadAccelCurve,
                    onConsumedInitialControlMode = onConsumePendingControlMode,
                    onVolumeMouseHandlerChanged = onVolumeMouseHandlerChanged,
                    onFullScreenChanged = { fullScreen, landscape ->
                        onControlFullScreenChanged(fullScreen)
                        onFullScreenLandscapeChanged(fullScreen, landscape)
                    },
                    onRunTerminalCommand = { cmd -> viewModel.runTerminalCommand(DockTerminalContext.CONTROL, cmd) },
                    onOpenTermux = viewModel::openExternalTermux
                )
            )
        }

        composable(DockDestination.STREAM.route) {
            StreamScreen(
                onMoonlightPad = { pad ->
                    dockApp?.moonlightSessionClient?.sendPad(pad)
                },
                onScrcpyGamepad = { buttonsMask, hat, lx, ly, rx, ry, lt, rt ->
                    dockApp?.scrcpyClient?.forwardHardwareGamepadReport(
                        buttonsMask = buttonsMask,
                        hat = hat,
                        leftX = lx,
                        leftY = ly,
                        rightX = rx,
                        rightY = ry,
                        leftTrigger = lt,
                        rightTrigger = rt
                    )
                },
                uiState = uiState,
                streamTelemetry = effectiveStreamTelemetry,
                vncFramebuffer = vncFramebuffer,
                freeRdpFramebuffer = freeRdpFramebuffer,
                connectedEndpoint = connectedEndpoint,
                embeddedLocalAdbEndpoint = if (shizukuStatus.embeddedAdbConnected) shizukuStatus.embeddedAdbEndpoint else "",
                savedDevices = savedDevices,
                onSelectDevice = viewModel::connectAdb,
                onSelectLocalAdbDevice = viewModel::selectEmbeddedLocalAdbDevice,
                onDisconnectAdb = viewModel::disconnectAdb,
                resolutionLabelStyle = settings.resolutionLabelStyle,
                activeDeviceName = activeDeviceName,
                hasSavedDeviceProfile = hasSavedDeviceProfile,
                lastCustomWidth = settings.lastCustomWidth,
                lastCustomHeight = settings.lastCustomHeight,
                lastCustomRatioW = settings.lastCustomRatioW,
                lastCustomRatioH = settings.lastCustomRatioH,
                pinnedPackages = pinnedPackagesForActiveDevice,
                onAttachSurface = viewModel::attachVideoSurface,
                onStartStream = viewModel::startStreamSession,
                onStopStream = viewModel::stopStreamSession,
                onReconnectStream = viewModel::reconnectStream,
                onSelectMode = viewModel::selectRemoteMode,
                customDockModes = settings.customDockModes,
                hiddenModeIds = effectiveHiddenModeIds,
                onApplyCustomDockMode = viewModel::applyCustomDockMode,
                onSaveCustomDockMode = viewModel::saveCustomDockMode,
                onDeleteCustomDockMode = viewModel::deleteCustomDockMode,
                onRemoveMode = viewModel::removeStreamMode,
                onRestoreHiddenModes = viewModel::restoreHiddenStreamModes,
                onUpdateConfig = viewModel::updateStreamConfig,
                onApplyLiveConfigChange = viewModel::applyLiveStreamConfigChange,
                onResetDeviceProfile = viewModel::resetActiveDeviceStreamProfile,
                onLoadTargetApps = viewModel::loadTargetApps,
                onLaunchGameApp = viewModel::launchGameApp,
                onTogglePinApp = viewModel::togglePinTargetApp,
                onSendTouch = viewModel::sendRemoteTouch,
                onSendSwipe = viewModel::sendRemoteSwipe,
                onSendKey = viewModel::sendRemoteKey,
                onSendKeyAction = viewModel::sendRemoteKeyAction,
                onSendHidKey = viewModel::sendRemoteHidKey,
                onSendMediaAction = viewModel::sendRemoteMediaAction,
                onSendMouseButton = viewModel::sendRemoteMouseButton,
                onSendRelativeMouse = viewModel::sendScrcpyRelativeMouse,
                onSendMouseClick = viewModel::sendScrcpyMouseClick,
                onSendWheel = viewModel::sendRemoteWheel,
                onSendText = viewModel::sendRemoteText,
                onTogglePower = viewModel::toggleTargetScreenPower,
                showKeyboardModifiers = settings.showKeyboardModifiers,
                onSetShowKeyboardModifiers = viewModel::setShowKeyboardModifiers,
                trackpadSensitivity = settings.trackpadSensitivity,
                gamepadScale = settings.gamepadScale,
                gamepadOpacity = settings.gamepadOpacity,
                gamepadHapticsEnabled = settings.gamepadHapticsEnabled,
                gamepadVibrationIntensity = settings.gamepadVibrationIntensity,
                gamepadStyle = settings.gamepadStyle,
                gamepadLayoutMode = settings.gamepadLayoutMode,
                gamepadTouchpadVisibility = settings.gamepadTouchpadVisibility,
                gamepadShowL3R3 = settings.gamepadShowL3R3,
                gamepadGyroEnabled = settings.gamepadGyroEnabled,
                gamepadGyroSensitivity = settings.gamepadGyroSensitivity,
                gamepadGyroTarget = settings.gamepadGyroTarget,
                gamepadAnalogTriggersEnabled = settings.gamepadAnalogTriggersEnabled,
                gamepadDigitalTriggerButtonsEnabled = settings.gamepadDigitalTriggerButtonsEnabled,
                gamepadReportIntervalMs = settings.gamepadReportIntervalMs,
                gamepadFreeSticksEnabled = settings.gamepadFreeSticksEnabled,
                gamepadAbxyHoldLockEnabled = settings.gamepadAbxyHoldLockEnabled,
                gamepadStickClickL3R3Enabled = settings.gamepadStickClickL3R3Enabled,
                gamepadDsuServerEnabled = settings.gamepadDsuServerEnabled,
                gamepadHidProfile = settings.gamepadHidProfile,
                gamepadGeometryLayout = settings.gamepadGeometryLayout,
                gamepadButtonBoxCount = settings.gamepadButtonBoxCount,
                gamepadButtonBoxTapLanes = settings.gamepadButtonBoxTapLanes,
                gamepadWheelThreePedal = settings.gamepadWheelThreePedal,
                gamepadFlightHotas = settings.gamepadFlightHotas,
                gamepadButtonBoxLabels = settings.gamepadButtonBoxLabels,
                dsuServerStatus = dsuServerStatus,
                onUpdateDsuGamepadState = viewModel::updateDsuGamepadState,
                gamepadShowReadouts = settings.gamepadShowReadouts,
                gamepadControlOffsets = settings.gamepadControlOffsets,
                gamepadMacros = settings.gamepadMacros,
                onSetGamepadAppearance = viewModel::setGamepadAppearance,
                onSetGamepadVibrationIntensity = viewModel::setGamepadVibrationIntensity,
                onTestGamepadVibration = viewModel::testGamepadVibration,
                onSetGamepadStyle = viewModel::setGamepadStyle,
                onSetGamepadLayoutConfig = viewModel::setGamepadLayoutConfig,
                onSetGamepadGyro = viewModel::setGamepadGyro,
                onSetGamepadGyroTarget = viewModel::setGamepadGyroTarget,
                onSetGamepadAnalogTriggers = viewModel::setGamepadAnalogTriggers,
                onSetGamepadDigitalTriggerButtons = viewModel::setGamepadDigitalTriggerButtons,
                onSetGamepadReportIntervalMs = viewModel::setGamepadReportIntervalMs,
                onSetGamepadFreeSticks = viewModel::setGamepadFreeSticks,
                onSetGamepadAbxyHoldLock = viewModel::setGamepadAbxyHoldLock,
                onSetGamepadStickClickL3R3 = viewModel::setGamepadStickClickL3R3,
                onSetGamepadDsuServerEnabled = viewModel::setGamepadDsuServerEnabled,
                onSetGamepadHidProfile = viewModel::setGamepadHidProfile,
                onSetGamepadButtonBoxCount = viewModel::setGamepadButtonBoxCount,
                onSetGamepadButtonBoxLabel = viewModel::setGamepadButtonBoxLabel,
                onSetGamepadShowReadouts = viewModel::setGamepadShowReadouts,
                onSetGamepadControlOffsets = viewModel::setGamepadControlOffsets,
                onApplyGamepadGenrePreset = viewModel::applyGamepadGenrePreset,
                onSetGamepadGeometryLayout = viewModel::setGamepadGeometryLayout,
                onSaveGamepadSpecialistSubModes = viewModel::setGamepadSpecialistSubModes,
                onAddGamepadMacro = viewModel::addGamepadMacro,
                onRenameGamepadMacro = viewModel::renameGamepadMacro,
                onToggleGamepadMacroTurbo = viewModel::toggleGamepadMacroTurbo,
                onDeleteGamepadMacro = viewModel::deleteGamepadMacro,
                onResetGamepadCustomization = viewModel::resetGamepadCustomization,
                isFullScreen = isStreamFullScreen,
                onFullScreenChanged = { fullScreen, landscape ->
                    onStreamFullScreenChanged(fullScreen)
                    onFullScreenLandscapeChanged(fullScreen, landscape)
                },
                autoStartOnOpen = pendingAutoStartStream,
                onConsumedAutoStart = onConsumePendingAutoStartStream,
                sunshineHost = settings.sunshineHost,
                sunshinePort = settings.sunshinePort,
                moonlightRoutingPreference = settings.moonlightRoutingPreference,
                moonlightModuleState = featureModulesState.moonlight,
                moonlightVPlusConfig = settings.moonlightVPlusConfig,
                moonlightSessionState = moonlightSessionState,
                onSetMoonlightRoutingPreference = viewModel::setMoonlightRoutingPreference,
                onInstallMoonlightModule = { viewModel.installFeatureModule(DynamicModuleIds.FEATURE_MOONLIGHT) },
                onLaunchInstalledMoonlightApp = viewModel::launchInstalledMoonlightApp,
                onUpdateSunshineHost = { h -> viewModel.updateSunshineEndpoint(h, settings.sunshinePort) },
                onProbeMoonlightHost = viewModel::probeMoonlightHost,
                onPairMoonlightHost = viewModel::pairMoonlightHost,
                onOpenSunshineWebUi = { viewModel.openSunshineWebUiInBrowser() },
                onUpdateMoonlightVPlusConfig = viewModel::updateMoonlightVPlusConfig,
                onStartMoonlightEmbeddedStream = viewModel::startMoonlightEmbeddedStream,
                onStopMoonlightEmbeddedStream = viewModel::stopMoonlightEmbeddedStream,
                onEnterPipMode = {
                    val ok = onEnterPipMode()
                    if (!ok) viewModel.showBanner("Picture-in-Picture unavailable on this device")
                },
                onSetSyncedBrightness = viewModel::setMoonlightSyncedBrightness,
                hostVolumeState = hostVolumeState,
                onSetRemoteHostVolume = viewModel::setRemoteHostVolume,
                onToggleRemoteHostMute = viewModel::toggleRemoteHostMute,
                onRefreshRemoteHostVolume = viewModel::refreshRemoteHostVolume,
                onLaunchRdpClient = viewModel::launchRdpClient,
                onOpenRdpStore = viewModel::openRdpStore,
                onLaunchChromeRemote = viewModel::launchChromeRemoteAppOrBrowser,
                onOpenChromeRemoteInBrowser = viewModel::openChromeRemoteInBrowser,
                onOpenChromeRemoteStore = viewModel::openChromeRemoteStore,
                onApplyTargetResolution = viewModel::applyTargetDisplayResolution,
                onWakeMoonlightHost = viewModel::wakeMoonlightHost,
                vncRoutingPreference = settings.vncRoutingPreference,
                vncModuleState = featureModulesState.vnc,
                vncConfig = settings.vncConfig,
                vncSessionState = vncSessionState,
                onSetVncRoutingPreference = viewModel::setVncRoutingPreference,
                onUpdateVncConfig = viewModel::updateVncConfig,
                onSelectVncApp = viewModel::selectVncAppPackage,
                onEnableVncModule = { viewModel.setFeatureModuleEnabled(DynamicModuleIds.FEATURE_VNC, true) },
                onProbeVncHost = viewModel::probeVncHost,
                onConnectVncEmbedded = viewModel::startVncSession,
                onDisconnectVncEmbedded = viewModel::stopVncSession,
                onOpenVncApp = viewModel::launchVncApp,
                onVncSpecialAction = viewModel::sendVncSpecialAction,
                freeRdpRoutingPreference = settings.freeRdpRoutingPreference,
                freeRdpModuleState = featureModulesState.freerdp,
                freeRdpConfig = settings.freeRdpConfig,
                freeRdpSessionState = freeRdpSessionState,
                onSetFreeRdpRoutingPreference = viewModel::setFreeRdpRoutingPreference,
                onUpdateFreeRdpConfig = viewModel::updateFreeRdpConfig,
                onEnableFreeRdpModule = { viewModel.setFeatureModuleEnabled(DynamicModuleIds.FEATURE_FREERDP, true) },
                onProbeFreeRdpHost = viewModel::probeFreeRdpHost,
                onConnectFreeRdpEmbedded = viewModel::startFreeRdpSession,
                onDisconnectFreeRdpEmbedded = viewModel::stopFreeRdpSession,
                extraRemoteModuleState = featureModulesState.extraRemote,
                extraRemoteConfig = settings.extraRemoteConfig,
                extraRemoteState = extraRemoteState,
                embeddedStreamWebUrl = embeddedStreamWebSession?.takeIf { it.mode == uiState.streamConfig.mode }?.url,
                embeddedStreamWebLabel = embeddedStreamWebSession?.takeIf { it.mode == uiState.streamConfig.mode }?.label.orEmpty(),
                tailnetState = embeddedTailnetState,
                wireguardState = embeddedWireGuardState,
                onEnableExtraRemoteModule = { viewModel.setFeatureModuleEnabled(DynamicModuleIds.FEATURE_EXTRA_REMOTE, true) },
                onUpdateExtraRemoteConfig = viewModel::updateExtraRemoteConfig,
                onProbeOrConnectExtraRemote = viewModel::probeOrConnectExtraRemote,
                onDisconnectDeskflow = viewModel::disconnectDeskflowKvm,
                onEmbedExtraWebClient = viewModel::startExtraRemoteEmbeddedWeb,
                onStopEmbeddedWeb = viewModel::stopExtraRemoteEmbeddedWeb,
                onOpenExtraFullBrowser = viewModel::openExtraRemoteWebClient,
                onOpenExtraExternalApp = viewModel::openExtraRemoteExternalApp,
                onEmbedSteamBigPicture = viewModel::launchSteamBigPictureEmbedded,
                onToggleRemoteAppDisabled = viewModel::toggleRemoteAppDisabled,
                steamLinkState = steamLinkState,
                onDiscoverSteamHosts = viewModel::discoverSteamLinkHosts,
                onPairSteamHost = viewModel::pairSteamLinkHost,
                onConnectSteamClient = viewModel::connectSteamLinkClient,
                onDisconnectSteamClient = viewModel::disconnectSteamLinkClient,
                onLaunchMoonlightSteam = { appId -> viewModel.launchMoonlightSteam(steamAppId = appId) },
                onSaveSteamGame = viewModel::saveSteamGameShortcut,
                onDeleteSteamGame = viewModel::deleteSteamGameShortcut,
                fallbackWireGuardIp = settings.wireguardConfig.peerIp.ifBlank { settings.selfHostedAltIps.wireguardIp },
                discoveredRemoteHosts = discoveredRemoteHosts,
                scanningRemoteServices = scanningRemoteServices,
                onScanRemoteHosts = { svc -> viewModel.scanRemoteHosts(svc, autoSelectIfSingle = false) },
                onSelectDiscoveredRemoteHost = viewModel::selectDiscoveredRemoteHost,
                adbState = adbState,
                streamTerminalLines = uiState.terminalOutputByContext[DockTerminalContext.STREAM].orEmpty(),
                onRunStreamTerminalCommand = { cmd -> viewModel.runTerminalCommand(DockTerminalContext.STREAM, cmd) },
                onOpenTerminalInDock = { cmd ->
                    onOpenTerminalInDock(cmd)
                    onNavigateTo(DockDestination.DOCK.route)
                },
                onOpenTermux = viewModel::openExternalTermux,
                onNotify = viewModel::showBanner
            )
            val activeBrightMode = settings.moonlightVPlusConfig.brightnessSyncMode
            val syncedPct = moonlightSessionState.hostBrightnessPct
                ?: settings.moonlightVPlusConfig.syncedBrightnessPct
            DisposableEffect(activeBrightMode, syncedPct) {
                if (activeBrightMode != MoonlightBrightnessSyncMode.OFF) {
                    onClientBrightnessOverride((syncedPct / 100f).coerceIn(0.02f, 1f))
                } else {
                    onClientBrightnessOverride(null)
                }
                onDispose {
                    onClientBrightnessOverride(null)
                }
            }
        }

        composable(DockDestination.WEB_HUB.route) {
            HubScreen(
                uiState = uiState,
                settings = settings,
                homeServerState = homeServerState,
                resolvedHomeHost = remember(settings.homeServerUrl, homeServerState.homeSnapshot, settings.sunshineHost) {
                    viewModel.resolveHomeServerHost()
                },
                isRunning = isWebHubRunning,
                activePort = webHubActivePort,
                clientCount = webHubClientCount,
                lastError = webHubLastError,
                shortcuts = shortcuts,
                onToggleHub = {
                    if (!isWebHubRunning && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.toggleWebHub()
                    }
                },
                onRotatePin = viewModel::rotateWebHubPin,
                onLaunchShortcut = viewModel::launchShortcut,
                onProbeHost = viewModel::probeShortcutHost,
                onUpdateSunshineEndpoint = viewModel::updateSunshineEndpoint,
                onSelectMoonlightFork = viewModel::selectMoonlightFork,
                onAddCustomShortcut = viewModel::addCustomShortcut,
                onUpdateCustomShortcut = viewModel::updateCustomShortcut,
                onDeleteCustomShortcut = viewModel::deleteCustomShortcut,
                onRefreshEnvironment = viewModel::refreshEnvironment,
                onUpdateHomeServerConfig = viewModel::updateHomeServerConfig,
                onWakeHomePc = viewModel::wakeHomePc,
                onRefreshHomeServer = { viewModel.refreshHomeServerHome() },
                onOpenExternalUrl = viewModel::openUrlSmart,
                onToggleHomeFavorite = viewModel::toggleHomeServerFavorite,
                onSetHomeHideInactive = viewModel::setHomeServerHideInactive,
                onSetHomePerfExpanded = viewModel::setHomeServerPerformanceExpanded,
                onToggleHomePerfPause = viewModel::toggleHomeServerPerformancePause,
                onPingHomePeer = viewModel::pingHomeServerPeer,
                onRefreshHomeNetwork = viewModel::refreshHomeServerNetwork,
                onOpenWearPreview = onOpenWearPreview,
                featureModulesState = featureModulesState,
                embeddedTailnetState = embeddedTailnetState,
                moonlightSessionState = moonlightSessionState,
                onInstallFeatureModule = viewModel::installFeatureModule,
                onSetFeatureModuleEnabled = viewModel::setFeatureModuleEnabled,
                onSetMoonlightRoutingPreference = viewModel::setMoonlightRoutingPreference,
                onUpdateMoonlightVPlusConfig = viewModel::updateMoonlightVPlusConfig,
                onSetMoonlightSyncedBrightness = viewModel::setMoonlightSyncedBrightness,
                onProbeMoonlightHost = viewModel::probeMoonlightHost,
                onWakeMoonlightHost = viewModel::wakeMoonlightHost,
                onSetTailnetRoutingPreference = viewModel::setTailnetRoutingPreference,
                onUpdateEmbeddedTailnetConfig = viewModel::updateEmbeddedTailnetConfig,
                onToggleEmbeddedTailnet = viewModel::toggleEmbeddedTailnet,
                onOpenBuiltInBrowser = viewModel::openInBuiltInBrowser,
                onOpenMoonlightInStream = {
                    viewModel.selectRemoteMode(RemoteMode.MOONLIGHT)
                    onNavigateTo(DockDestination.STREAM.route)
                },
                onOpenRdpInStream = {
                    viewModel.selectRemoteMode(RemoteMode.RDP)
                    onNavigateTo(DockDestination.STREAM.route)
                },
                onOpenVncInStream = {
                    viewModel.selectRemoteMode(RemoteMode.VNC)
                    onNavigateTo(DockDestination.STREAM.route)
                },
                onLaunchInstalledTailscaleApp = viewModel::launchInstalledTailscaleApp,
                onSetAllFeatureModulesEnabled = viewModel::setAllFeatureModulesEnabled,
                embeddedWireGuardState = embeddedWireGuardState,
                syncthingState = syncthingState,
                remoteToolsState = remoteToolsState,
                onSetVncRoutingPreference = viewModel::setVncRoutingPreference,
                onUpdateVncConfig = viewModel::updateVncConfig,
                onOpenVncApp = viewModel::launchVncApp,
                onSetFreeRdpRoutingPreference = viewModel::setFreeRdpRoutingPreference,
                onUpdateFreeRdpConfig = viewModel::updateFreeRdpConfig,
                onOpenRdpApp = viewModel::launchRdpClient,
                onSetWireGuardRoutingPreference = viewModel::setWireGuardRoutingPreference,
                onUpdateEmbeddedWireGuardConfig = viewModel::updateEmbeddedWireGuardConfig,
                onToggleEmbeddedWireGuard = viewModel::toggleEmbeddedWireGuard,
                onLaunchInstalledWireGuardApp = viewModel::launchInstalledWireGuardApp,
                onSetSyncthingRoutingPreference = viewModel::setSyncthingRoutingPreference,
                onUpdateSyncthingConfig = viewModel::updateSyncthingConfig,
                onRefreshSyncthing = viewModel::refreshSyncthing,
                onRescanSyncthing = viewModel::rescanSyncthing,
                onLaunchSyncthingApp = viewModel::launchSyncthingApp,
                onUpdateSelfHostedAltIps = viewModel::updateSelfHostedAltIps,
                onUpdateRemoteToolsConfig = viewModel::updateRemoteToolsConfig,
                onRunRemoteToolAction = viewModel::runRemoteToolAction,
                onExecuteRemoteSshCommand = viewModel::executeRemoteSshCommand,
                onNavigateRemoteToolsPath = viewModel::navigateRemoteToolsPath,
                onUploadRemoteToolsFile = viewModel::uploadRemoteToolsFile,
                onUploadRemoteToolsUri = viewModel::uploadRemoteToolsUri,
                onDownloadRemoteToolsFile = viewModel::downloadRemoteToolsFile,
                onDownloadRemoteToolsToUri = viewModel::downloadRemoteToolsToUri,
                onTrustPendingSshHostKey = viewModel::trustPendingSshHostKey,
                onCreateRemoteToolsFolder = viewModel::createRemoteToolsFolder,
                onDeleteRemoteToolsEntry = viewModel::deleteRemoteToolsEntry,
                onLaunchExternalSshApp = viewModel::launchExternalSshApp,
                automationRunState = automationRunState,
                onRunAutomationRoutine = viewModel::runAutomationRoutine,
                onCancelAutomationRoutine = viewModel::cancelAutomationRoutine,
                onAddAutomationRoutine = viewModel::addCustomAutomationRoutine,
                onDeleteAutomationRoutine = viewModel::deleteCustomAutomationRoutine,
                extraRemoteState = extraRemoteState,
                onUpdateExtraRemoteConfig = viewModel::updateExtraRemoteConfig,
                onProbeOrConnectExtraRemote = viewModel::probeOrConnectExtraRemote,
                onDisconnectDeskflowKvm = viewModel::disconnectDeskflowKvm,
                onOpenExtraRemoteWebClient = viewModel::openExtraRemoteWebClient,
                onOpenExtraRemoteExternalApp = viewModel::openExtraRemoteExternalApp,
                onOpenExtraRemoteInStream = { proto ->
                    viewModel.selectRemoteMode(RemoteMode.fromExtraRemoteProtocol(proto))
                    onNavigateTo(DockDestination.STREAM.route)
                },
                onToggleExtraProtocolDisabled = viewModel::toggleExtraProtocolDisabled,
                onToggleRemoteAppDisabled = viewModel::toggleRemoteAppDisabled,
                onRemoveExtraRemoteProtocol = viewModel::removeExtraRemoteProtocol,
                onRestoreHiddenExtraRemoteProtocols = viewModel::restoreHiddenExtraRemoteProtocols,
                hiddenStreamModesCount = (
                    settings.globallyHiddenModeIds +
                        settings.extraRemoteConfig.hiddenProtocols +
                        (matchedActiveAdbProfile?.hiddenModeIds ?: emptySet())
                    ).size,
                onRestoreHiddenStreamModes = viewModel::restoreHiddenStreamModes,
                onEmbedSteamBigPicture = {
                    viewModel.launchSteamBigPictureEmbedded()
                    onNavigateTo(DockDestination.STREAM.route)
                },
                steamLinkState = steamLinkState,
                onDiscoverSteamHosts = viewModel::discoverSteamLinkHosts,
                onPairSteamHost = viewModel::pairSteamLinkHost,
                onConnectSteamClient = { host, appId ->
                    viewModel.selectRemoteMode(RemoteMode.STEAM_REMOTE)
                    viewModel.connectSteamLinkClient(host, appId)
                    onNavigateTo(DockDestination.STREAM.route)
                },
                onDisconnectSteamClient = viewModel::disconnectSteamLinkClient,
                onLaunchMoonlightSteam = { appId ->
                    viewModel.launchMoonlightSteam(steamAppId = appId)
                    onNavigateTo(DockDestination.STREAM.route)
                },
                onSaveSteamGame = viewModel::saveSteamGameShortcut,
                onDeleteSteamGame = viewModel::deleteSteamGameShortcut,
                onOpenChromeRemoteAppOrBrowser = viewModel::launchChromeRemoteAppOrBrowser,
                onOpenChromeRemoteInBrowser = viewModel::openChromeRemoteInBrowser,
                onOpenChromeRemoteStore = viewModel::openChromeRemoteStore,
                adbState = adbState,
                connectedEndpoint = connectedEndpoint,
                shizukuStatus = shizukuStatus,
                shizukuApkInstallStatus = uiState.shizukuApkInstallStatus,
                isInstallingShizukuApk = uiState.isInstallingSelf,
                isStreamConnected = streamTelemetry.isStreaming,
                onRunAdbShellCommand = viewModel::runAdbShellCommand,
                onOpenTermux = viewModel::openExternalTermux,
                onPickApkForAdb = { apkPickerLauncher.launch(arrayOf("application/vnd.android.package-archive", "*/*")) },
                onPickApkForShizuku = { shizukuApkPickerLauncher.launch(arrayOf("application/vnd.android.package-archive", "*/*")) },
                onRequestShizukuPermission = viewModel::requestShizukuPermission,
                onRefreshShizukuStatus = viewModel::refreshShizukuStatus,
                onPairEmbeddedLocalAdb = viewModel::pairEmbeddedLocalAdb,
                onConnectEmbeddedLocalAdb = viewModel::connectEmbeddedLocalAdb,
                onAutoConnectEmbeddedLocalAdb = viewModel::autoConnectEmbeddedLocalAdb,
                onDisconnectEmbeddedLocalAdb = viewModel::disconnectEmbeddedLocalAdb,
                onRunLocalAdbShell = viewModel::runLocalAdbShell,
                onRunRemoteAdbShell = viewModel::runRemoteAdbShell,
                moonlightHostState = moonlightHostState,
                onStartMoonlightHost = {
                    val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE)
                        as? MediaProjectionManager
                    if (mpm != null) {
                        moonlightHostProjectionLauncher.launch(mpm.createScreenCaptureIntent())
                    } else {
                        viewModel.showBanner("MediaProjection unavailable on this device")
                    }
                },
                onStopMoonlightHost = viewModel::stopMoonlightHost,
                onRotateMoonlightHostPin = viewModel::rotateMoonlightHostPin,
                onSubmitMoonlightHostPin = viewModel::submitMoonlightHostPin,
                onCancelMoonlightHostPairing = viewModel::cancelMoonlightHostPairing,
                onUnpairMoonlightHostClient = viewModel::unpairMoonlightHostClient,
                onUnpairAllMoonlightHostClients = viewModel::unpairAllMoonlightHostClients,
                onUpdateMoonlightHostConfig = viewModel::updateMoonlightHostConfig,
                castReceiverState = castReceiverState,
                onStartCastReceiver = { viewModel.castReceiverDelegate.start() },
                onStopCastReceiver = viewModel.castReceiverDelegate::stop,
                onOpenCastReceiverStage = { viewModel.castReceiverDelegate.openStage(autoStartIfStopped = true) },
                onCastManualUrl = { url, title ->
                    viewModel.castReceiverDelegate.castManualUrl(url = url, title = title, openStage = true)
                },
                onUpdateCastReceiverConfig = viewModel.castReceiverDelegate::updateConfig,
                wifiAudioState = wifiAudioState,
                suggestedWifiAudioPeerIp = remember(
                    linkTransportState.connectedPeer?.address,
                    linkTransportState.connectedPeer?.transport,
                    adbState,
                    connectedEndpoint
                ) {
                    val mdnsHost = if (linkTransportState.connectedPeer?.transport == LinkTransportType.WIFI_MDNS) {
                        linkTransportState.connectedPeer?.address?.trim().orEmpty()
                    } else ""
                    val candidate = when {
                        mdnsHost.isNotBlank() -> mdnsHost
                        adbState == AdbConnectionState.CONNECTED && !connectedEndpoint.isNullOrBlank() ->
                            connectedEndpoint.substringBefore(':').trim()
                        else -> ""
                    }
                    val looksLikeMac = Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$").matches(candidate)
                    val hostPart = if (candidate.count { it == ':' } == 1) candidate.substringBefore(':') else candidate
                    if (looksLikeMac || hostPart.isBlank() || (!hostPart.contains('.') && !hostPart.contains(':'))) ""
                    else hostPart
                },
                onStartWifiAudioReceiver = viewModel::startWifiAudioReceiver,
                onStartWifiAudioSender = onRequestStartWifiAudioSend,
                onStopWifiAudio = viewModel::stopWifiAudio,
                onSetWifiAudioMuted = viewModel::setWifiAudioMuted,
                onSetWifiAudioGain = viewModel::setWifiAudioGain,
                onSetWifiAudioDelay = viewModel::setWifiAudioDelay,
                onRefreshWifiAudioIp = viewModel::refreshWifiAudioIp,
                sndcpyRemoteStatus = sndcpyRemoteStatus,
                onRefreshSndcpyStatus = viewModel::refreshRemoteSndcpyStatus,
                onDownloadAndInstallSndcpy = viewModel::downloadAndInstallSndcpyOnTarget,
                onOpenSndcpyGitHub = viewModel::openSndcpyGitHubReleases,
                onToggleSndcpyHiddenOnTv = viewModel::setSndcpyHiddenOnTarget,
                onToggleSndcpyAutoHide = viewModel::setSndcpyAutoHideWhenIdle,
                onUninstallSndcpyFromTv = viewModel::uninstallSndcpyFromTarget,
                onSendClipboardToTarget = viewModel::sendRemoteText,
                onUpdateWebHubPort = viewModel::updateWebHubPort,
                onSetAllowRemoteAdbShell = viewModel::setAllowRemoteAdbShell,
                webHubShareCoordinator = viewModel.webHubShareCoordinator,
                onOpenSettings = {
                    navController.navigate(ROUTE_SETTINGS) {
                        launchSingleTop = true
                    }
                },
                onOpenStartupGuide = onOpenStartupGuide,
                onNotify = viewModel::showBanner
            )
        }
    }
}
