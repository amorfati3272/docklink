package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.filled.DeveloperBoard
import com.example.ui.icons.filled.DisplaySettings
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.GraphicEq
import com.example.ui.icons.filled.Radar
import androidx.compose.material.icons.filled.Share
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.adb.ShizukuStatus
import com.example.core.link.AudioOutputRoute
import com.example.core.link.DarkModeState
import com.example.core.link.DeviceLinkState
import com.example.core.link.DndMode
import com.example.core.link.ForcedOrientation
import com.example.core.link.LinkCategory
import com.example.core.link.LinkScreenshotPreview
import com.example.core.link.RingerMode
import com.example.core.link.VolumeStreamType
import com.example.core.link.WifiAudioConfig
import com.example.core.link.WifiAudioState
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.link.transports.TransportLinkStatus
import com.example.core.model.AdbConnectionState
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.DeviceRole
import com.example.core.model.SavedDeviceProfile
import com.example.data.local.TargetDeviceEntity
import com.example.ui.components.DockMotion
import com.example.ui.components.LocalIsAndroidTv
import com.example.ui.components.MachinedCard
import com.example.ui.components.link.LinkDisplaySection
import com.example.ui.components.link.LinkPowerSystemSection
import com.example.ui.components.link.LinkQuickToolsSection
import com.example.ui.components.link.LinkSoundMediaSection
import com.example.ui.components.link.LinkTransportHeaderCard
import com.example.ui.SndcpyRemoteStatus
import com.example.ui.components.link.WifiAudioCard
import androidx.compose.material3.CircularProgressIndicator
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkScreen(
    state: DeviceLinkState,
    transportState: LinkTransportState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    activeDeviceName: String?,
    savedDevices: List<TargetDeviceEntity>,
    savedDeviceProfiles: List<SavedDeviceProfile> = emptyList(),
    openAdbHosts: Set<String> = emptySet(),
    onAutoConnect: () -> Unit = {},
    onCycleTransport: () -> Unit = {},
    onSelectTransport: (LinkTransportType) -> Unit = {},
    onScanPeers: () -> Unit = {},
    onStopScan: () -> Unit = {},
    onConnectPeer: (DiscoveredLinkPeer) -> Unit,
    onConnectDevice: (TargetDeviceEntity) -> Unit,
    onSelectLocalDevice: () -> Unit = {},
    onDisconnectLink: () -> Unit,
    onSwitchToWatch: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    autoConnectLinkEnabled: Boolean = true,
    onSetAutoConnectLink: (Boolean) -> Unit = {},
    liveAutoSyncEnabled: Boolean = true,
    onSetLiveAutoSyncEnabled: (Boolean) -> Unit = {},
    onToggleLinkHostServer: (Boolean) -> Unit = {},
    onRequestLinkPermissions: () -> Unit = {},
    onConnectManualTailscale: (String, String) -> Unit = { _, _ -> },
    onOpenWearPreview: () -> Unit = {},
    allowDestructiveLinkOps: Boolean = false,
    onSetAllowDestructiveLinkOps: (Boolean) -> Unit = {},
    onClearTrustedLinkPeers: () -> Unit = {},
    configuredWireGuardIp: String = "",
    onRefreshCategory: (LinkCategory, Boolean) -> Unit,
    onSyncAll: () -> Unit = { onRefreshCategory(LinkCategory.QUICK_TOOLS, true) },
    onCycleDevice: () -> Unit = onCycleTransport,
    // Sound & Media
    onSetVolume: (VolumeStreamType, Int) -> Unit,
    onSetRingerMode: (RingerMode) -> Unit,
    onSetDndMode: (DndMode) -> Unit,
    onMediaAction: (String) -> Unit,
    onSeekMedia: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectMediaApp: (String) -> Unit,
    pinnedMediaApps: List<Pair<String, String>> = emptyList(),
    onTogglePinMediaApp: (String, String) -> Unit = { _, _ -> },
    onStartSleepTimer: (Int) -> Unit = {},
    onCancelSleepTimer: () -> Unit = {},
    isPrivilegedShellActive: Boolean = false,
    onSetAppVolume: (String, Int) -> Unit = { _, _ -> },
    onToggleAppMute: (String, Boolean) -> Unit = { _, _ -> },
    onSelectAudioOutput: (AudioOutputRoute) -> Unit,
    onOpenAudioOutputSwitcher: () -> Unit,
    onToggleFindDevice: () -> Unit,
    wifiAudioState: WifiAudioState = WifiAudioState(),
    onStartWifiAudioReceiver: (WifiAudioConfig) -> Unit = {},
    onStartWifiAudioSender: (WifiAudioConfig) -> Unit = {},
    onStopWifiAudio: () -> Unit = {},
    onSetWifiAudioMuted: (Boolean) -> Unit = {},
    onSetWifiAudioGain: (Int) -> Unit = {},
    onSetWifiAudioDelay: (Int) -> Unit = {},
    onRefreshWifiAudioIp: () -> Unit = {},
    sndcpyRemoteStatus: SndcpyRemoteStatus = SndcpyRemoteStatus(),
    onRefreshSndcpyStatus: () -> Unit = {},
    onDownloadAndInstallSndcpy: () -> Unit = {},
    onOpenSndcpyGitHub: () -> Unit = {},
    onToggleSndcpyHiddenOnTv: (Boolean) -> Unit = {},
    onToggleSndcpyAutoHide: (Boolean) -> Unit = {},
    onUninstallSndcpyFromTv: () -> Unit = {},
    // Display
    onSetBrightness: (Int) -> Unit,
    onSetAutoBrightness: (Boolean) -> Unit,
    onSetScreenTimeout: (Long) -> Unit,
    onSetAutoRotation: (Boolean) -> Unit,
    onSetForcedOrientation: (ForcedOrientation) -> Unit,
    onSetDarkMode: (DarkModeState) -> Unit,
    onSetNightLight: (Boolean) -> Unit,
    onSetResolution: (String?) -> Unit,
    onSetDensity: (Int?) -> Unit,
    onSetRefreshRate: (Int?) -> Unit,
    onSetScreenAwake: (Boolean) -> Unit,
    onSetKeepScreenAwake: (Boolean) -> Unit,
    onSetExtraDim: (Boolean, Int?) -> Unit,
    onSetAlwaysOnDisplay: (Boolean) -> Unit,
    // Power & System
    onSetBatterySaver: (Boolean) -> Unit,
    onReboot: (String) -> Unit,
    onShutdown: () -> Unit,
    onLoadManagedApps: (Boolean) -> Unit,
    onLaunchApp: (String) -> Unit,
    onForceStopApp: (String) -> Unit,
    onClearAppData: (String) -> Unit,
    onToggleAppEnabled: (String, Boolean) -> Unit,
    onUninstallApp: (String) -> Unit,
    onLoadRunningServices: () -> Unit,
    isInstallingSelf: Boolean = false,
    wearInstallStatus: String? = null,
    shizukuStatus: ShizukuStatus = ShizukuStatus(),
    shizukuApkInstallStatus: String? = null,
    onInstallSelfToTarget: () -> Unit = {},
    onDownloadAndInstallWearApk: () -> Unit = {},
    onOpenWatchPlayStore: () -> Unit = {},
    onOpenGitHubReleases: () -> Unit = {},
    onLaunchSelfOnTarget: () -> Unit = {},
    onPickCustomApkForTarget: () -> Unit = {},
    onPickApkForLocalDevice: () -> Unit = {},
    onRunLocalAdbShell: suspend (String) -> Result<String> = {
        Result.failure(IllegalStateException("Local ADB bridge unavailable"))
    },
    onRunRemoteAdbShell: suspend (String) -> Result<String> = {
        Result.failure(IllegalStateException("Remote ADB is not connected"))
    },
    onRequestShizukuPermission: () -> Unit = {},
    onRefreshShizukuStatus: () -> Unit = {},
    onPairEmbeddedLocalAdb: (Int, String) -> Unit = { _, _ -> },
    onConnectEmbeddedLocalAdb: (Int) -> Unit = {},
    onDisconnectEmbeddedLocalAdb: () -> Unit = {},
    // Quick Toggles & Clipboard / Quick Actions
    clipboardAllowedForTarget: Boolean = true,
    onToggleQuickSetting: (String, Boolean) -> Unit = { _, _ -> },
    onPushClipboard: () -> Unit = {},
    onPullClipboard: () -> Unit = {},
    onOpenUrlOnTarget: (String) -> Unit = {},
    onTakeRemoteScreenshot: () -> Unit = {},
    latestScreenshot: LinkScreenshotPreview? = null,
    onDismissScreenshot: () -> Unit = {},
    onSaveScreenshot: () -> Unit = {},
    onShareScreenshot: () -> Unit = {},
    onLockRemoteScreen: () -> Unit = {},
    canModifyLocalSettings: () -> Boolean = { true },
    onOpenWriteSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedCategoryId by rememberSaveable { mutableStateOf(LinkCategory.QUICK_TOOLS.id) }
    var connectionExpanded by rememberSaveable { mutableStateOf(false) }
    var showLinkSettings by rememberSaveable { mutableStateOf(false) }
    var resumeTick by remember { mutableIntStateOf(0) }
    var isResumed by remember { mutableStateOf(true) }
    var dismissedAdbHosts by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val selectedCategory = LinkCategory.entries.firstOrNull { it.id == selectedCategoryId } ?: LinkCategory.QUICK_TOOLS
    val isConnected = transportState.isControllingLocalDevice ||
        transportState.isDirectPeerConnected ||
        adbState == AdbConnectionState.CONNECTED
    val suggestedWifiAudioPeerIp = remember(
        transportState.connectedPeer?.address,
        transportState.connectedPeer?.transport,
        adbState,
        connectedEndpoint
    ) {
        val mdnsHost = if (transportState.connectedPeer?.transport == LinkTransportType.WIFI_MDNS) {
            transportState.connectedPeer?.address?.trim().orEmpty()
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
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isResumed = true
                resumeTick++
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                isResumed = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val showWriteSettingsHint = remember(
        transportState.isControllingLocalDevice,
        resumeTick,
        adbState
    ) {
        transportState.isControllingLocalDevice && !canModifyLocalSettings()
    }

    LaunchedEffect(Unit) {
        if (!isConnected) {
            onAutoConnect()
        }
    }

    LaunchedEffect(
        isConnected,
        transportState.isControllingLocalDevice,
        transportState.connectedPeer?.id,
        connectedEndpoint,
        selectedCategory,
        resumeTick
    ) {
        if (isConnected) {
            onRefreshCategory(selectedCategory, true)
        }
        if (transportState.isControllingLocalDevice) {
            onRefreshShizukuStatus()
        }
    }

    LaunchedEffect(
        isResumed,
        isConnected,
        transportState.isControllingLocalDevice,
        transportState.connectedPeer?.id,
        connectedEndpoint,
        selectedCategory,
        liveAutoSyncEnabled,
        resumeTick
    ) {
        if (!isResumed || !isConnected || transportState.isControllingLocalDevice || !liveAutoSyncEnabled) {
            return@LaunchedEffect
        }
        val pollIntervalMs = if (selectedCategory == LinkCategory.QUICK_TOOLS) 8_000L else 5_000L
        while (isActive) {
            delay(pollIntervalMs)
            if (!state.isRefreshing) {
                onRefreshCategory(selectedCategory, false)
            }
        }
    }

    val isTv = LocalIsAndroidTv.current
    val activePeerProfile = remember(
        transportState.connectedPeer,
        connectedEndpoint,
        adbState,
        savedDeviceProfiles
    ) {
        val peer = transportState.connectedPeer
        when {
            peer != null -> DeviceProfileMatcher.findForLinkPeer(
                profiles = savedDeviceProfiles,
                peerName = peer.name,
                address = peer.address,
                transportId = peer.transport.id
            )
            adbState == AdbConnectionState.CONNECTED && !connectedEndpoint.isNullOrBlank() -> {
                val host = connectedEndpoint.substringBefore(":")
                val port = connectedEndpoint.substringAfter(":", "5555").toIntOrNull() ?: 5555
                DeviceProfileMatcher.findForAdb(
                    profiles = savedDeviceProfiles,
                    host = host,
                    port = port
                )
            }
            else -> null
        }
    }
    val isWatchTarget = remember(transportState, activePeerProfile) {
        !transportState.isControllingLocalDevice && (
            transportState.connectedPeer?.transport == LinkTransportType.WEAR_DATA_LAYER ||
                activePeerProfile?.role == DeviceRole.WATCH
            )
    }
    val isTvTarget = remember(transportState, activePeerProfile, isTv) {
        if (transportState.isControllingLocalDevice) isTv
        else activePeerProfile?.role == DeviceRole.TV
    }
    val showSndcpyHelper = !transportState.isControllingLocalDevice &&
        transportState.connectedPeer?.transport != LinkTransportType.WEAR_DATA_LAYER

    latestScreenshot?.let { preview ->
        ScreenshotPreviewDialog(
            preview = preview,
            onSave = onSaveScreenshot,
            onShare = onShareScreenshot,
            onDismiss = onDismissScreenshot
        )
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 760.dp
        val isPhoneLandscape = !isTv && maxWidth > maxHeight && maxHeight < 520.dp
        val linkMaxWidth = if (isWide) 1080.dp else 680.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = linkMaxWidth)
        ) {
            // 1. PINNED TOP BAR (Control-matched chrome: Connection Pill + Transport Toggle + Category Tiles)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Transparent)
                    .padding(
                        horizontal = if (isWide) 16.dp else 12.dp,
                        vertical = if (isPhoneLandscape) 4.dp else 8.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(if (isPhoneLandscape) 4.dp else 8.dp)
            ) {
                LinkTransportHeaderCard(
                    transportState = transportState,
                    adbState = adbState,
                    connectedEndpoint = connectedEndpoint,
                    activeDeviceName = activeDeviceName,
                    isRefreshing = state.isRefreshing,
                    savedDevices = savedDevices,
                    savedDeviceProfiles = savedDeviceProfiles,
                    drawerExpanded = connectionExpanded,
                    onDrawerExpandedChange = { expanded ->
                        connectionExpanded = expanded
                        if (!expanded) showLinkSettings = false
                    },
                    settingsExpanded = showLinkSettings,
                    onSettingsExpandedChange = { showLinkSettings = it },
                    autoConnectEnabled = autoConnectLinkEnabled,
                    onSetAutoConnect = onSetAutoConnectLink,
                    onToggleHostServer = onToggleLinkHostServer,
                    onRequestLinkPermissions = onRequestLinkPermissions,
                    onConnectManualTailscale = onConnectManualTailscale,
                    onOpenWearPreview = if (isTv) ({}) else onOpenWearPreview,
                    allowDestructiveLinkOps = allowDestructiveLinkOps,
                    onSetAllowDestructiveLinkOps = onSetAllowDestructiveLinkOps,
                    onClearTrustedLinkPeers = onClearTrustedLinkPeers,
                    configuredWireGuardIp = configuredWireGuardIp,
                    onCycleTransport = onCycleTransport,
                    onSelectTransport = onSelectTransport,
                    onScanPeers = onScanPeers,
                    onStopScan = onStopScan,
                    onConnectPeer = onConnectPeer,
                    onConnectAdbDevice = onConnectDevice,
                    onSelectLocalDevice = onSelectLocalDevice,
                    onDisconnectLink = onDisconnectLink,
                    onSwitchToWatch = onSwitchToWatch,
                    onRefresh = { onRefreshCategory(selectedCategory, true) },
                    onSyncAll = onSyncAll,
                    lastSyncedAtMs = state.lastSyncedAtMs,
                    onCycleDevice = onCycleDevice,
                    liveAutoSyncEnabled = liveAutoSyncEnabled,
                    onSetLiveAutoSyncEnabled = onSetLiveAutoSyncEnabled,
                    onOpenSettings = onOpenSettings
                )

                val connectedAdbHost = if (adbState == AdbConnectionState.CONNECTED) {
                    connectedEndpoint?.substringBefore(':')?.trim()?.lowercase().orEmpty()
                } else ""
                val unacknowledgedOpenAdbHosts = (if (connectedAdbHost.isNotBlank()) {
                    openAdbHosts.filterNot { it.equals(connectedAdbHost, ignoreCase = true) }
                } else openAdbHosts).filterNot { host ->
                    dismissedAdbHosts.any { it.equals(host, ignoreCase = true) }
                }
                if (unacknowledgedOpenAdbHosts.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("link_adb_still_open_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = stringResource(R.string.cd_adb_still_open),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(R.string.adb_still_open),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            androidx.compose.material3.IconButton(
                                onClick = {
                                    dismissedAdbHosts = (dismissedAdbHosts + unacknowledgedOpenAdbHosts).distinct()
                                },
                                modifier = Modifier.testTag("link_adb_still_open_dismiss_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Dismiss ADB warning",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (isConnected && !isWide) {
                    LinkCategorySelector(
                        selected = selectedCategory,
                        onSelect = {
                            selectedCategoryId = it.id
                            connectionExpanded = false
                        }
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 2. SCROLLABLE STAGE (List-Detail rail on tablets/TV/wide landscape when connected)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (isConnected && isWide) {
                    LinkCategoryVerticalRail(
                        selected = selectedCategory,
                        onSelect = {
                            selectedCategoryId = it.id
                            connectionExpanded = false
                        }
                    )
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(horizontal = if (isWide) 16.dp else 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!isConnected) {
                        val isScanning = transportState.isScanning || transportState.status == TransportLinkStatus.DISCOVERING
                        if (isWide) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        AutoConnectingLinkCard(
                                            isScanning = isScanning,
                                            peers = transportState.discoveredPeers,
                                            savedDevices = savedDevices,
                                            savedDeviceProfiles = savedDeviceProfiles,
                                            onScanPeers = onScanPeers,
                                            onStopScan = onStopScan,
                                            onConnectPeer = onConnectPeer,
                                            onConnectDevice = onConnectDevice,
                                            onSelectLocalDevice = onSelectLocalDevice,
                                            onOpenSettings = {
                                                connectionExpanded = true
                                                showLinkSettings = true
                                            }
                                        )
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        WifiAudioCard(
                                            state = wifiAudioState,
                                            suggestedPeerIp = suggestedWifiAudioPeerIp,
                                            initiallyExpanded = wifiAudioState.isActive || wifiAudioState.isStarting,
                                            onStartReceiver = onStartWifiAudioReceiver,
                                            onStartSender = onStartWifiAudioSender,
                                            onStop = onStopWifiAudio,
                                            onSetMuted = onSetWifiAudioMuted,
                                            onSetGainPct = onSetWifiAudioGain,
                                            onSetDelayMs = onSetWifiAudioDelay,
                                            onRefreshIp = onRefreshWifiAudioIp,
                                            isAdbConnected = adbState == AdbConnectionState.CONNECTED,
                                            sndcpyRemoteStatus = sndcpyRemoteStatus,
                                            onRefreshSndcpyStatus = onRefreshSndcpyStatus,
                                            onDownloadAndInstallSndcpy = onDownloadAndInstallSndcpy,
                                            onOpenSndcpyGitHub = onOpenSndcpyGitHub,
                                            onPickSndcpyApk = onPickCustomApkForTarget,
                                            onToggleSndcpyHiddenOnTv = onToggleSndcpyHiddenOnTv,
                                            onToggleSndcpyAutoHide = onToggleSndcpyAutoHide,
                                            onUninstallSndcpyFromTv = onUninstallSndcpyFromTv,
                                            showSndcpySection = showSndcpyHelper
                                        )
                                    }
                                }
                            }
                        } else {
                            item {
                                AutoConnectingLinkCard(
                                    isScanning = isScanning,
                                    peers = transportState.discoveredPeers,
                                    savedDevices = savedDevices,
                                    savedDeviceProfiles = savedDeviceProfiles,
                                    onScanPeers = onScanPeers,
                                    onStopScan = onStopScan,
                                    onConnectPeer = onConnectPeer,
                                    onConnectDevice = onConnectDevice,
                                    onSelectLocalDevice = onSelectLocalDevice,
                                    onOpenSettings = {
                                        connectionExpanded = true
                                        showLinkSettings = true
                                    }
                                )
                            }
                            item {
                                WifiAudioCard(
                                    state = wifiAudioState,
                                    suggestedPeerIp = suggestedWifiAudioPeerIp,
                                    initiallyExpanded = wifiAudioState.isActive || wifiAudioState.isStarting,
                                    onStartReceiver = onStartWifiAudioReceiver,
                                    onStartSender = onStartWifiAudioSender,
                                    onStop = onStopWifiAudio,
                                    onSetMuted = onSetWifiAudioMuted,
                                    onSetGainPct = onSetWifiAudioGain,
                                    onSetDelayMs = onSetWifiAudioDelay,
                                    onRefreshIp = onRefreshWifiAudioIp,
                                    isAdbConnected = adbState == AdbConnectionState.CONNECTED,
                                    sndcpyRemoteStatus = sndcpyRemoteStatus,
                                    onRefreshSndcpyStatus = onRefreshSndcpyStatus,
                                    onDownloadAndInstallSndcpy = onDownloadAndInstallSndcpy,
                                    onOpenSndcpyGitHub = onOpenSndcpyGitHub,
                                    onPickSndcpyApk = onPickCustomApkForTarget,
                                    onToggleSndcpyHiddenOnTv = onToggleSndcpyHiddenOnTv,
                                    onToggleSndcpyAutoHide = onToggleSndcpyAutoHide,
                                    onUninstallSndcpyFromTv = onUninstallSndcpyFromTv,
                                    showSndcpySection = showSndcpyHelper
                                )
                            }
                        }
                    } else {
                    item {
                        AnimatedContent(
                            targetState = selectedCategory,
                            transitionSpec = { DockMotion.contentSwitch },
                            label = "linkCategoryContent"
                        ) { category ->
                            when (category) {
                                LinkCategory.SOUND_MEDIA -> LinkSoundMediaSection(
                                    state = state.soundMedia,
                                    onSetVolume = onSetVolume,
                                    onSetRingerMode = onSetRingerMode,
                                    onSetDndMode = onSetDndMode,
                                    onMediaAction = onMediaAction,
                                    onSeekMedia = onSeekMedia,
                                    onToggleShuffle = onToggleShuffle,
                                    onCycleRepeat = onCycleRepeat,
                                    onSelectMediaApp = onSelectMediaApp,
                                    pinnedMediaApps = pinnedMediaApps,
                                    onTogglePinMediaApp = onTogglePinMediaApp,
                                    onStartSleepTimer = onStartSleepTimer,
                                    onCancelSleepTimer = onCancelSleepTimer,
                                    isPrivilegedShellActive = isPrivilegedShellActive,
                                    onSetAppVolume = onSetAppVolume,
                                    onToggleAppMute = onToggleAppMute,
                                    onSelectAudioOutput = onSelectAudioOutput,
                                    onOpenAudioOutputSwitcher = onOpenAudioOutputSwitcher,
                                    onToggleFindDevice = onToggleFindDevice,
                                    wifiAudioState = wifiAudioState,
                                    wifiAudioPeerIp = suggestedWifiAudioPeerIp,
                                    onStartWifiAudioReceiver = onStartWifiAudioReceiver,
                                    onStartWifiAudioSender = onStartWifiAudioSender,
                                    onStopWifiAudio = onStopWifiAudio,
                                    onSetWifiAudioMuted = onSetWifiAudioMuted,
                                    onSetWifiAudioGain = onSetWifiAudioGain,
                                    onSetWifiAudioDelay = onSetWifiAudioDelay,
                                    onRefreshWifiAudioIp = onRefreshWifiAudioIp,
                                    isAdbConnected = adbState == AdbConnectionState.CONNECTED,
                                    sndcpyRemoteStatus = sndcpyRemoteStatus,
                                    onRefreshSndcpyStatus = onRefreshSndcpyStatus,
                                    onDownloadAndInstallSndcpy = onDownloadAndInstallSndcpy,
                                    onOpenSndcpyGitHub = onOpenSndcpyGitHub,
                                    onPickSndcpyApk = onPickCustomApkForTarget,
                                    onToggleSndcpyHiddenOnTv = onToggleSndcpyHiddenOnTv,
                                    onToggleSndcpyAutoHide = onToggleSndcpyAutoHide,
                                    onUninstallSndcpyFromTv = onUninstallSndcpyFromTv,
                                    showSndcpySection = showSndcpyHelper
                                )

                                LinkCategory.DISPLAY -> LinkDisplaySection(
                                    state = state.display,
                                    showWriteSettingsHint = showWriteSettingsHint,
                                    onOpenWriteSettings = onOpenWriteSettings,
                                    isWatchTarget = isWatchTarget,
                                    isTvTarget = isTvTarget,
                                    onSetBrightness = onSetBrightness,
                                    onSetAutoBrightness = onSetAutoBrightness,
                                    onSetScreenTimeout = onSetScreenTimeout,
                                    onSetAutoRotation = onSetAutoRotation,
                                    onSetForcedOrientation = onSetForcedOrientation,
                                    onSetDarkMode = onSetDarkMode,
                                    onSetNightLight = onSetNightLight,
                                    onSetResolution = onSetResolution,
                                    onSetDensity = onSetDensity,
                                    onSetRefreshRate = onSetRefreshRate,
                                    onSetScreenAwake = onSetScreenAwake,
                                    onSetKeepScreenAwake = onSetKeepScreenAwake,
                                    onSetExtraDim = onSetExtraDim,
                                    onSetAlwaysOnDisplay = onSetAlwaysOnDisplay
                                )

                                LinkCategory.POWER_SYSTEM -> LinkPowerSystemSection(
                                    state = state.powerSystem,
                                    adbState = adbState,
                                    isControllingLocalDevice = transportState.isControllingLocalDevice,
                                    shizukuStatus = shizukuStatus,
                                    shizukuApkInstallStatus = shizukuApkInstallStatus,
                                    isInstallingSelf = isInstallingSelf,
                                    wearInstallStatus = wearInstallStatus,
                                    onSetBatterySaver = onSetBatterySaver,
                                    onReboot = onReboot,
                                    onShutdown = onShutdown,
                                    onLoadManagedApps = onLoadManagedApps,
                                    onLaunchApp = onLaunchApp,
                                    onForceStopApp = onForceStopApp,
                                    onClearAppData = onClearAppData,
                                    onToggleAppEnabled = onToggleAppEnabled,
                                    onUninstallApp = onUninstallApp,
                                    onLoadRunningServices = onLoadRunningServices,
                                    onInstallSelfToTarget = onInstallSelfToTarget,
                                    onDownloadAndInstallWearApk = onDownloadAndInstallWearApk,
                                    onOpenWatchPlayStore = onOpenWatchPlayStore,
                                    onOpenGitHubReleases = onOpenGitHubReleases,
                                    onLaunchSelfOnTarget = onLaunchSelfOnTarget,
                                    onPickCustomApkForTarget = onPickCustomApkForTarget,
                                    onPickApkForLocalDevice = onPickApkForLocalDevice,
                                    onRunLocalAdbShell = onRunLocalAdbShell,
                                    onRunRemoteAdbShell = onRunRemoteAdbShell,
                                    onRequestShizukuPermission = onRequestShizukuPermission,
                                    onRefreshShizukuStatus = onRefreshShizukuStatus,
                                    onPairEmbeddedLocalAdb = onPairEmbeddedLocalAdb,
                                    onConnectEmbeddedLocalAdb = onConnectEmbeddedLocalAdb,
                                    onDisconnectEmbeddedLocalAdb = onDisconnectEmbeddedLocalAdb,
                                    connectedEndpoint = connectedEndpoint,
                                    isWatchTarget = isWatchTarget
                                )

                                LinkCategory.QUICK_TOOLS -> LinkQuickToolsSection(
                                    quickToggles = state.quickToggles,
                                    soundMedia = state.soundMedia,
                                    display = state.display,
                                    showWriteSettingsHint = showWriteSettingsHint,
                                    onOpenWriteSettings = onOpenWriteSettings,
                                    onToggleQuickSetting = onToggleQuickSetting,
                                    onMediaAction = onMediaAction,
                                    onSeekMedia = onSeekMedia,
                                    onToggleShuffle = onToggleShuffle,
                                    onCycleRepeat = onCycleRepeat,
                                    onSelectMediaApp = onSelectMediaApp,
                                    pinnedMediaApps = pinnedMediaApps,
                                    onTogglePinMediaApp = onTogglePinMediaApp,
                                    onSetBrightness = onSetBrightness,
                                    onSetAutoBrightness = onSetAutoBrightness,
                                    onSetKeepScreenAwake = onSetKeepScreenAwake,
                                    onTakeRemoteScreenshot = onTakeRemoteScreenshot,
                                    onLockRemoteScreen = onLockRemoteScreen,
                                    isPrivilegedShellActive = isPrivilegedShellActive,
                                    isControllingLocalDevice = transportState.isControllingLocalDevice,
                                    targetDeviceName = activePeerProfile?.displayName
                                        ?: transportState.connectedPeer?.name
                                        ?: activeDeviceName,
                                    targetSdkInt = state.targetSdkInt,
                                    isTvTarget = isTvTarget,
                                    isWatchTarget = isWatchTarget,
                                    clipboardAllowedForTarget = clipboardAllowedForTarget,
                                    lastClipboardPreview = state.lastClipboardPreview,
                                    onPushClipboard = onPushClipboard,
                                    onPullClipboard = onPullClipboard,
                                    onOpenUrlOnTarget = onOpenUrlOnTarget
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun LinkCategoryVerticalRail(
    selected: LinkCategory,
    onSelect: (LinkCategory) -> Unit
) {
    Column(
        modifier = Modifier
            .width(196.dp)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LinkCategory.entries.forEach { cat ->
            val isSelected = selected == cat
            val icon: ImageVector = when (cat) {
                LinkCategory.QUICK_TOOLS -> Icons.Filled.ToggleOn
                LinkCategory.SOUND_MEDIA -> Icons.Filled.GraphicEq
                LinkCategory.DISPLAY -> Icons.Filled.DisplaySettings
                LinkCategory.POWER_SYSTEM -> Icons.Filled.DeveloperBoard
            }
            val label = when (cat) {
                LinkCategory.QUICK_TOOLS -> stringResource(R.string.link_cat_quick)
                LinkCategory.SOUND_MEDIA -> stringResource(R.string.link_cat_sound)
                LinkCategory.DISPLAY -> stringResource(R.string.link_cat_display)
                LinkCategory.POWER_SYSTEM -> stringResource(R.string.link_cat_power)
            }
            Surface(
                onClick = { onSelect(cat) },
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("link_rail_category_${cat.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun LinkCategorySelector(
    selected: LinkCategory,
    onSelect: (LinkCategory) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LinkCategory.entries.forEach { cat ->
            val isSelected = selected == cat
            val icon: ImageVector = when (cat) {
                LinkCategory.QUICK_TOOLS -> Icons.Filled.ToggleOn
                LinkCategory.SOUND_MEDIA -> Icons.Filled.GraphicEq
                LinkCategory.DISPLAY -> Icons.Filled.DisplaySettings
                LinkCategory.POWER_SYSTEM -> Icons.Filled.DeveloperBoard
            }
            val shortLabel = when (cat) {
                LinkCategory.QUICK_TOOLS -> stringResource(R.string.link_cat_quick)
                LinkCategory.SOUND_MEDIA -> stringResource(R.string.link_cat_sound)
                LinkCategory.DISPLAY -> stringResource(R.string.link_cat_display)
                LinkCategory.POWER_SYSTEM -> stringResource(R.string.link_cat_power)
            }
            Surface(
                onClick = { onSelect(cat) },
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("link_category_${cat.id}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoConnectingLinkCard(
    isScanning: Boolean,
    peers: List<DiscoveredLinkPeer>,
    savedDevices: List<TargetDeviceEntity>,
    savedDeviceProfiles: List<SavedDeviceProfile>,
    onScanPeers: () -> Unit,
    onStopScan: () -> Unit,
    onConnectPeer: (DiscoveredLinkPeer) -> Unit,
    onConnectDevice: (TargetDeviceEntity) -> Unit,
    onSelectLocalDevice: () -> Unit = {},
    onOpenSettings: () -> Unit
) {
    MachinedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isScanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(32.dp),
                    strokeWidth = 2.5.dp
                )
                Text(
                    text = stringResource(R.string.link_auto_connecting),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                androidx.compose.material3.LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth(0.68f)
                        .clip(RoundedCornerShape(99.dp))
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Radar,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = stringResource(R.string.link_scan_stopped),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (peers.isEmpty() && savedDevices.isEmpty()) {
                    Text(
                        text = "Tap This Device for local settings, or Scan to discover nearby devices.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onSelectLocalDevice,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("link_auto_this_device_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.this_device_label),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = android.os.Build.MODEL.orEmpty().ifBlank { "Sound, Display & Power settings" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "LOCAL",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (peers.isNotEmpty() || savedDevices.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.link_tap_to_switch_device),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    peers.forEach { peer ->
                        val profile = DeviceProfileMatcher.findForLinkPeer(
                            profiles = savedDeviceProfiles,
                            peerName = peer.name,
                            address = peer.address,
                            transportId = peer.transport.id
                        )
                        Surface(
                            onClick = { onConnectPeer(peer) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("link_auto_peer_${peer.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = profile?.displayName ?: peer.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = listOfNotNull(profile?.role?.shortBadge, peer.transport.shortLabel).joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    savedDevices.forEach { dev ->
                        val profile = DeviceProfileMatcher.findForAdb(
                            profiles = savedDeviceProfiles,
                            host = dev.host,
                            port = dev.adbPort,
                            adbTargetId = dev.id,
                            friendlyName = dev.name
                        )
                        Surface(
                            onClick = { onConnectDevice(dev) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("link_auto_adb_${dev.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = profile?.displayName ?: dev.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = listOfNotNull(profile?.role?.shortBadge, "ADB").joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isScanning) {
                    Button(
                        onClick = onStopScan,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("link_stop_scan_btn")
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.link_stop_scan),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Button(
                        onClick = onScanPeers,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("link_start_scan_btn")
                    ) {
                        Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.link_start_scan),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = onOpenSettings,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("link_open_settings_card_btn")
                ) {
                    Text(
                        text = stringResource(R.string.link_open_settings),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreenshotPreviewDialog(
    preview: LinkScreenshotPreview,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val bitmap = remember(preview) {
        runCatching {
            BitmapFactory.decodeByteArray(preview.bytes, 0, preview.bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Remote Screenshot",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("link_screenshot_preview_dialog"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Captured screenshot preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 340.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Screenshot captured (${preview.bytes.size / 1024} KB). Preview unavailable in this format, but Save & Share work.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                Text(
                    text = "${preview.fileName} • ${(preview.bytes.size / 1024).coerceAtLeast(1)} KB",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        confirmButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onShare,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("screenshot_preview_share_btn")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = onSave,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("screenshot_preview_save_btn")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save", maxLines = 1, softWrap = false)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("screenshot_preview_close_btn")
            ) {
                Text("Close")
            }
        }
    )
}
