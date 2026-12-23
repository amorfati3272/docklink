package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import com.example.ui.components.DockMotion
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import com.example.ui.icons.filled.Cast
import androidx.compose.material.icons.filled.Delete
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.Mic
import com.example.ui.icons.filled.Pin
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.icons.filled.Radar
import com.example.ui.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.Videocam
import com.example.ui.icons.filled.VpnKey
import com.example.ui.icons.filled.Wifi
import com.example.ui.icons.filled.Gamepad
import com.example.ui.icons.filled.Keyboard
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import com.example.ui.components.DockHeaderDeviceItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.example.ui.components.SmoothPullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BondedBtHost
import com.example.core.link.DeviceLinkState
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.model.AdbConnectionState
import com.example.core.model.CustomDockMode
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.DeviceRole
import com.example.core.model.DiscoveredAdbService
import com.example.core.model.PinnedRemoteApp
import com.example.core.model.RemoteMode
import com.example.core.model.SavedDeviceProfile
import com.example.core.model.StreamTelemetry
import com.example.core.terminal.DockTerminalContext
import com.example.data.ControlDeckTransportScope
import com.example.data.DeckHeroBannerStyle
import com.example.data.DockDeckId
import com.example.data.DockDeckLayoutStyle
import com.example.data.StreamDeckModeScope
import com.example.data.TermuxDeckModeScope
import com.example.data.local.TargetDeviceEntity
import com.example.ui.DockUiState
import com.example.ui.components.AddDeviceDialog
import com.example.ui.components.ControlDeckBanner
import com.example.ui.components.ControlGridDeckTile
import com.example.ui.components.CustomModeEditorDialog
import com.example.ui.components.DockAmbientHeader
import com.example.ui.components.DockGridEditRestoreStrip
import com.example.ui.components.DockHeroBanner
import com.example.ui.components.EditableDockDeckWrapper
import com.example.ui.components.ExpandedDockDeck
import com.example.ui.components.ExpandedDockDeckOverlay
import com.example.ui.components.LinkDeckBanner
import com.example.ui.components.LinkDeckDeviceCandidate
import com.example.ui.components.LinkGridDeckTile
import com.example.ui.components.LiveTargetTelemetryCard
import com.example.ui.components.MachinedCard
import com.example.ui.components.PairWirelessAdbDialog
import com.example.ui.components.PinnedRemoteAppsCard
import com.example.ui.components.SavedDeviceProfilesCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StreamGridDeckTile
import com.example.ui.components.TelemetryPill
import com.example.ui.components.TerminalDeckBanner
import com.example.ui.components.TerminalGridDeckTile
import com.example.ui.components.buildLinkDeckDeviceCandidates
import com.example.ui.components.compactConnectionError
import com.example.ui.components.tvFocusHighlight
import com.example.ui.icons.filled.FolderOpen
import com.example.ui.theme.MonoTextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DockScreen(
    uiState: DockUiState,
    savedDevices: List<TargetDeviceEntity>,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    adbLastError: String?,
    streamTelemetry: StreamTelemetry,
    isMdnsScanning: Boolean,
    discoveredServices: List<DiscoveredAdbService>,
    dirtyDisplaySession: Boolean,
    pinnedRemoteApps: List<PinnedRemoteApp> = emptyList(),
    savedProfileKeys: Set<String> = emptySet(),
    savedDeviceProfiles: List<SavedDeviceProfile> = emptyList(),
    activeProfileIds: Set<String> = emptySet(),
    isTv: Boolean = false,
    activeControlInputMode: String = "mouse",
    customDockModes: List<CustomDockMode> = emptyList(),
    onApplyCustomDockMode: (CustomDockMode) -> Unit = {},
    onSaveCustomDockMode: (CustomDockMode) -> Unit = {},
    onDeleteCustomDockMode: (String) -> Unit = {},
    onApplyDeviceProfile: (SavedDeviceProfile) -> Unit = {},
    onConnectDeviceProfile: (SavedDeviceProfile) -> Unit = {},
    onSaveCurrentToProfile: (String) -> Unit = {},
    onRenameDeviceProfile: (String, String) -> Unit = { _, _ -> },
    onSetDeviceProfileRole: (String, DeviceRole) -> Unit = { _, _ -> },
    onResetSavedDeviceProfile: (String) -> Unit = {},
    onDeleteSavedDeviceProfile: (String) -> Unit = {},
    onMergeDeviceProfiles: (String, String) -> Unit = { _, _ -> },
    onSelectControlInputMode: (String) -> Unit = {},
    onSelectMode: (RemoteMode) -> Unit,
    onOpenStream: () -> Unit,
    onOpenAndStartStream: () -> Unit = onOpenStream,
    onOpenControlMode: (String) -> Unit = {},
    onToggleMdnsScan: () -> Unit,
    onPairDevice: (String, Int, String) -> Unit,
    onClearPairingFeedback: () -> Unit,
    onAddDevice: (String, String, Int, Int) -> Unit,
    onImportDiscovered: (DiscoveredAdbService, String?) -> Unit,
    onRenameDevice: (Long, String) -> Unit = { _, _ -> },
    onConnectDevice: (TargetDeviceEntity) -> Unit,
    onDisconnectAdb: () -> Unit,
    onDeleteDevice: (Long) -> Unit,
    onResetDeviceProfile: (String) -> Unit = {},
    onLaunchPinnedApp: (PinnedRemoteApp) -> Unit = {},
    onStreamPinnedApp: (PinnedRemoteApp) -> Unit = {},
    onRenamePinnedApp: (PinnedRemoteApp, String) -> Unit = { _, _ -> },
    onUnpinRemoteApp: (PinnedRemoteApp) -> Unit = {},
    onResetTargetDisplay: () -> Unit,
    onOpenSettings: () -> Unit,
    hiddenModeIds: Set<String> = emptySet(),
    openTerminalNonce: Int = 0,
    pendingTerminalCommand: String? = null,
    onConsumePendingTerminalCommand: () -> Unit = {},
    onRunTerminalCommand: (String) -> Unit = {},
    onRunTerminalCommandForContext: (DockTerminalContext, String) -> Unit = { _, cmd -> onRunTerminalCommand(cmd) },
    onOpenTermux: () -> Unit = {},
    onOpenTermuxPackage: (String?) -> Unit = { onOpenTermux() },
    onPickApkForAdb: () -> Unit = {},
    streamDeckModeScope: StreamDeckModeScope = StreamDeckModeScope.ALL,
    onSelectStreamDeckModeScope: (StreamDeckModeScope) -> Unit = {},
    controlDeckTransportScope: ControlDeckTransportScope = ControlDeckTransportScope.ALL,
    onSelectControlDeckTransportScope: (ControlDeckTransportScope) -> Unit = {},
    termuxDeckModeScope: TermuxDeckModeScope = TermuxDeckModeScope.ALL,
    onSelectTermuxDeckModeScope: (TermuxDeckModeScope) -> Unit = {},
    selectedTerminalModeId: String = "embedded",
    onSelectTerminalMode: (String) -> Unit = {},
    linkTransportState: LinkTransportState = LinkTransportState(),
    linkDeviceState: DeviceLinkState = DeviceLinkState(),
    bondedBtHosts: List<BondedBtHost> = emptyList(),
    onCycleLinkTransport: () -> Unit = {},
    onSelectLinkTransport: (LinkTransportType) -> Unit = {},
    onConnectLinkPeer: (DiscoveredLinkPeer) -> Unit = {},
    onSelectLocalDevice: () -> Unit = {},
    onConnectDirectIp: (String, String) -> Unit = { _, _ -> },
    onScanLinkPeers: () -> Unit = {},
    onStopScanLinkPeers: () -> Unit = {},
    onSearchAllDevices: () -> Unit = {
        onScanLinkPeers()
        if (!isMdnsScanning) onToggleMdnsScan()
    },
    onStopSearchAllDevices: () -> Unit = {
        onStopScanLinkPeers()
        if (isMdnsScanning) onToggleMdnsScan()
    },
    onOpenLink: () -> Unit = {},
    showStreamDeck: Boolean = true,
    showControlDeck: Boolean = true,
    showLinkDeck: Boolean = true,
    showTerminalDeck: Boolean = true,
    onSetShowStreamDeck: (Boolean) -> Unit = {},
    onSetShowControlDeck: (Boolean) -> Unit = {},
    onSetShowLinkDeck: (Boolean) -> Unit = {},
    onSetShowTerminalDeck: (Boolean) -> Unit = {},
    deckOrder: List<DockDeckId> = DockDeckId.DEFAULT_ORDER,
    onMoveDeckOrder: (DockDeckId, Int) -> Unit = { _, _ -> },
    deckLayoutStyle: DockDeckLayoutStyle = DockDeckLayoutStyle.CLASSIC_BANNERS,
    expandedDeckIds: Set<String> = setOf(DockDeckId.LINK.id, DockDeckId.STREAM.id),
    onToggleDeckExpanded: (DockDeckId) -> Unit = {},
    onLinkMediaAction: (String) -> Unit = {},
    onLinkToggleMute: () -> Unit = {},
    onLinkSetVolume: (Int) -> Unit = {},
    onLinkSetBrightness: (Int) -> Unit = {},
    onLinkToggleAutoBrightness: () -> Unit = {},
    heroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    customHeroBannerPath: String = "",
    pinnedHeaderDeviceKey: String = "",
    onPinHeaderDevice: (String) -> Unit = {},
    shareTelemetryEnabled: Boolean = true,
    backgroundTelemetryEnabled: Boolean = true,
    onSetShareTelemetryEnabled: (Boolean) -> Unit = {},
    onSetBackgroundTelemetryEnabled: (Boolean) -> Unit = {},
    onRefreshFleetTelemetry: () -> Unit = {},
    onTogglePeerTelemetryPermission: (String, Boolean) -> Unit = { _, _ -> },
    onTogglePeerClipboardPermission: (String, Boolean) -> Unit = { _, _ -> },
    onSavePeerAsProfile: (com.example.core.link.PeerDeviceTelemetry) -> Unit = {},
    onSaveDiscoveredPeerAsProfile: (DiscoveredLinkPeer) -> Unit = {},
    displayRecoveryState: com.example.ui.DisplayRecoveryUiState = com.example.ui.DisplayRecoveryUiState(),
    autoRestoreOnReconnect: Boolean = true,
    restoreOnIntentionalDisconnect: Boolean = true,
    restoreOriginalPowerState: Boolean = false,
    onSetAutoRestoreOnReconnect: (Boolean) -> Unit = {},
    onSetRestoreOnIntentionalDisconnect: (Boolean) -> Unit = {},
    onSetRestoreOriginalPowerState: (Boolean) -> Unit = {},
    onForceRestoreTargetDisplay: () -> Unit = {},
    onResetToDeviceDefaults: () -> Unit = {},
    onRefreshRecoveryStatus: () -> Unit = {},
    onClearSnapshotForKey: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showPairDialog by remember { mutableStateOf(false) }
    var pairPrefillHost by remember { mutableStateOf("") }
    var pairPrefillPort by remember { mutableStateOf("") }
    var pendingMdnsSave by remember { mutableStateOf<DiscoveredAdbService?>(null) }
    var renamingDevice by remember { mutableStateOf<TargetDeviceEntity?>(null) }
    var editingDeckCustomMode by remember { mutableStateOf<CustomDockMode?>(null) }
    var showDeckCustomModeDialog by remember { mutableStateOf(false) }
    var expandedDeckName by rememberSaveable { mutableStateOf(ExpandedDockDeck.NONE.name) }
    val expandedDeck = remember(expandedDeckName) {
        ExpandedDockDeck.entries.firstOrNull { it.name == expandedDeckName } ?: ExpandedDockDeck.NONE
    }
    var activeTerminalContextName by rememberSaveable { mutableStateOf(DockTerminalContext.DOCK.name) }
    val activeTerminalContext = remember(activeTerminalContextName) {
        DockTerminalContext.entries.firstOrNull { it.name == activeTerminalContextName } ?: DockTerminalContext.DOCK
    }
    var selectedLinkDeviceId by rememberSaveable { mutableStateOf<String?>(null) }
    var isEditingDecks by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(deckLayoutStyle) {
        if (deckLayoutStyle != DockDeckLayoutStyle.COMPACT_GRID && isEditingDecks) {
            isEditingDecks = false
        }
    }
    BackHandler(enabled = isEditingDecks && expandedDeck == ExpandedDockDeck.NONE) {
        isEditingDecks = false
    }
    val normalizedDeckOrder = remember(deckOrder) { DockDeckId.normalizeOrder(deckOrder) }
    val visibleDecks = remember(normalizedDeckOrder, showLinkDeck, showControlDeck, showStreamDeck, showTerminalDeck) {
        normalizedDeckOrder.filter { deckId ->
            when (deckId) {
                DockDeckId.LINK -> showLinkDeck
                DockDeckId.CONTROL -> showControlDeck
                DockDeckId.STREAM -> showStreamDeck
                DockDeckId.TERMINAL -> showTerminalDeck
            }
        }
    }
    val hiddenDecks = remember(normalizedDeckOrder, showLinkDeck, showControlDeck, showStreamDeck, showTerminalDeck) {
        normalizedDeckOrder.filterNot { deckId ->
            when (deckId) {
                DockDeckId.LINK -> showLinkDeck
                DockDeckId.CONTROL -> showControlDeck
                DockDeckId.STREAM -> showStreamDeck
                DockDeckId.TERMINAL -> showTerminalDeck
            }
        }
    }
    fun setDeckVisible(deckId: DockDeckId, visible: Boolean) {
        when (deckId) {
            DockDeckId.LINK -> onSetShowLinkDeck(visible)
            DockDeckId.CONTROL -> onSetShowControlDeck(visible)
            DockDeckId.STREAM -> onSetShowStreamDeck(visible)
            DockDeckId.TERMINAL -> onSetShowTerminalDeck(visible)
        }
    }
    fun openDeckConfig(deckId: DockDeckId) {
        isEditingDecks = false
        expandedDeckName = when (deckId) {
            DockDeckId.LINK -> ExpandedDockDeck.LINK.name
            DockDeckId.CONTROL -> ExpandedDockDeck.CONTROL.name
            DockDeckId.STREAM -> ExpandedDockDeck.STREAM.name
            DockDeckId.TERMINAL -> ExpandedDockDeck.TERMINAL.name
        }
    }
    val linkDevices = remember(linkTransportState, adbState, connectedEndpoint, savedDeviceProfiles, savedDevices) {
        buildLinkDeckDeviceCandidates(
            linkTransportState = linkTransportState,
            adbState = adbState,
            connectedEndpoint = connectedEndpoint,
            savedDeviceProfiles = savedDeviceProfiles,
            savedDevices = savedDevices
        )
    }
    val activeLinkDevice = remember(linkDevices, selectedLinkDeviceId) {
        linkDevices.firstOrNull { it.id == selectedLinkDeviceId }
            ?: linkDevices.firstOrNull { it.isConnected }
            ?: linkDevices.firstOrNull()
    }
    fun activateLinkDevice(candidate: LinkDeckDeviceCandidate) {
        selectedLinkDeviceId = candidate.id
        when {
            candidate.discoveredPeer != null -> onConnectLinkPeer(candidate.discoveredPeer)
            candidate.profile != null -> {
                onApplyDeviceProfile(candidate.profile)
                if (candidate.profile.adbHost.isNotBlank()) {
                    onConnectDeviceProfile(candidate.profile)
                }
            }
            candidate.adbTarget != null -> onConnectDevice(candidate.adbTarget)
        }
    }

    LaunchedEffect(openTerminalNonce) {
        if (openTerminalNonce > 0) {
            expandedDeckName = ExpandedDockDeck.TERMINAL_CONSOLE.name
        }
    }

    if (showDeckCustomModeDialog) {
        CustomModeEditorDialog(
            initialMode = editingDeckCustomMode,
            currentConfig = uiState.streamConfig,
            onDismiss = {
                showDeckCustomModeDialog = false
                editingDeckCustomMode = null
            },
            onSave = { mode -> onSaveCustomDockMode(mode) },
            onDelete = if (editingDeckCustomMode != null) { id -> onDeleteCustomDockMode(id) } else null
        )
    }

    if (showAddDialog) {
        AddDeviceDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, host, adbPort, scrcpyPort ->
                onAddDevice(name, host, adbPort, scrcpyPort)
                showAddDialog = false
            }
        )
    }

    if (showPairDialog) {
        PairWirelessAdbDialog(
            initialHost = pairPrefillHost,
            initialPort = pairPrefillPort,
            isPairing = uiState.isPairing,
            statusMessage = uiState.pairingStatusMessage,
            pairingSucceeded = uiState.pairingSucceeded,
            onDismiss = {
                showPairDialog = false
                onClearPairingFeedback()
            },
            onPair = onPairDevice
        )
    }

    pendingMdnsSave?.let { svc ->
        FriendlyDeviceNameDialog(
            title = "Save Wireless Target",
            subtitle = "${svc.host}:${svc.port} • ${svc.serviceName}",
            initialName = suggestFriendlyMdnsName(
                service = svc,
                savedProfiles = savedDeviceProfiles,
                bondedBtHosts = bondedBtHosts,
                linkPeers = linkTransportState.discoveredPeers
            ),
            confirmLabel = "Save",
            onDismiss = { pendingMdnsSave = null },
            onConfirm = { name ->
                onImportDiscovered(svc, name)
                pendingMdnsSave = null
            }
        )
    }

    renamingDevice?.let { device ->
        FriendlyDeviceNameDialog(
            title = "Rename Saved Target",
            subtitle = "${device.host}:${device.adbPort}",
            initialName = device.name,
            confirmLabel = "Save Name",
            onDismiss = { renamingDevice = null },
            onConfirm = { name ->
                onRenameDevice(device.id, name)
                renamingDevice = null
            }
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
    SmoothPullToRefreshBox(
        isRefreshing = uiState.isRefreshingPeerTelemetry,
        enabled = expandedDeck == ExpandedDockDeck.NONE && !isEditingDecks,
        onRefresh = {
            onRefreshFleetTelemetry()
            onSearchAllDevices()
        },
        modifier = Modifier
            .fillMaxSize()
            .testTag("dock_devices_pull_refresh")
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 0. Borderless full-bleed DockLink ambient background header with Settings
        item(key = "dock_top_header") {
            val isAnyConnected = linkTransportState.isDirectPeerConnected || adbState == AdbConnectionState.CONNECTED
            val headerDevices = remember(
                linkDevices,
                uiState.peerTelemetryMap,
                uiState.deviceTelemetry,
                linkDeviceState,
                linkTransportState.connectedPeer,
                adbState,
                connectedEndpoint
            ) {
                val matchedTeleKeys = mutableSetOf<String>()
                val representedHosts = mutableSetOf<String>()
                val representedNames = mutableSetOf<String>()
                val items = linkDevices.map { candidate ->
                    val prof = candidate.profile
                    representedNames += candidate.name.trim().lowercase()
                    prof?.adbHost?.takeIf { it.isNotBlank() }?.let { representedHosts += it.trim().lowercase() }
                    prof?.tailscaleHost?.takeIf { it.isNotBlank() }?.let { representedHosts += it.trim().lowercase() }
                    candidate.adbTarget?.host?.takeIf { it.isNotBlank() }?.let { representedHosts += it.trim().lowercase() }
                    candidate.discoveredPeer?.address?.takeIf { it.isNotBlank() }?.let { representedHosts += it.trim().substringBefore(':').lowercase() }
                    val matchingTeleEntries = uiState.peerTelemetryMap.entries.filter { (k, t) ->
                        (prof != null && k == prof.profileId) ||
                            (prof != null && prof.adbHost.isNotBlank() && t.ipAddress.equals(prof.adbHost, ignoreCase = true)) ||
                            (prof != null && prof.tailscaleHost.isNotBlank() && t.ipAddress.equals(prof.tailscaleHost, ignoreCase = true)) ||
                            (candidate.adbTarget != null && t.ipAddress.equals(candidate.adbTarget.host, ignoreCase = true)) ||
                            (candidate.discoveredPeer != null && t.ipAddress.equals(candidate.discoveredPeer.address.substringBefore(':'), ignoreCase = true)) ||
                            t.deviceName.equals(candidate.name, ignoreCase = true)
                    }
                    matchingTeleEntries.forEach { (k, t) ->
                        matchedTeleKeys += k
                        t.ipAddress.takeIf { it.isNotBlank() }?.let { representedHosts += it.trim().lowercase() }
                        t.deviceName.takeIf { it.isNotBlank() }?.let { representedNames += it.trim().lowercase() }
                    }
                    val tele = matchingTeleEntries
                        .map { it.value }
                        .sortedWith(compareByDescending<com.example.core.link.PeerDeviceTelemetry> { it.isOnline }.thenByDescending { it.updatedAtMs })
                        .firstOrNull()
                    val isPeerLiveActive = candidate.discoveredPeer != null &&
                        linkTransportState.connectedPeer?.id == candidate.discoveredPeer.id
                    val isAdbLiveActive = adbState == AdbConnectionState.CONNECTED && !connectedEndpoint.isNullOrBlank() &&
                        ((prof?.adbHost?.isNotBlank() == true && connectedEndpoint.substringBefore(':') == prof.adbHost) ||
                            (candidate.adbTarget != null && connectedEndpoint.substringBefore(':') == candidate.adbTarget.host))
                    val isLiveActive = isPeerLiveActive || isAdbLiveActive
                    val batPct = when {
                        isPeerLiveActive && linkDeviceState.powerSystem.batteryPercent in 0..100 -> linkDeviceState.powerSystem.batteryPercent
                        isAdbLiveActive && uiState.deviceTelemetry.batteryLevel in 0..100 -> uiState.deviceTelemetry.batteryLevel
                        tele != null && tele.batteryPercent in 0..100 -> tele.batteryPercent
                        prof != null && prof.lastBatteryPercent in 0..100 -> prof.lastBatteryPercent
                        else -> null
                    }
                    val charging = when {
                        isPeerLiveActive && linkDeviceState.powerSystem.batteryPercent in 0..100 -> linkDeviceState.powerSystem.isCharging
                        isAdbLiveActive && uiState.deviceTelemetry.batteryLevel in 0..100 -> uiState.deviceTelemetry.isCharging
                        tele != null && tele.batteryPercent in 0..100 -> tele.isCharging
                        prof != null -> prof.lastIsCharging
                        else -> false
                    }
                    val androidVer = when {
                        isAdbLiveActive && uiState.deviceTelemetry.androidVersion.isNotBlank() && uiState.deviceTelemetry.androidVersion != "-" ->
                            uiState.deviceTelemetry.androidVersion
                        tele?.androidVersion?.isNotBlank() == true -> tele.androidVersion
                        prof?.lastAndroidVersion?.isNotBlank() == true -> prof.lastAndroidVersion
                        else -> null
                    }
                    val res = when {
                        isPeerLiveActive -> linkDeviceState.display.effectiveResolution
                            .takeIf { it.isNotBlank() && it != "Unknown" }
                        isAdbLiveActive -> uiState.deviceTelemetry.resolution
                            .takeIf { it.isNotBlank() && it != "-" }
                        else -> null
                    }
                    val tempC = when {
                        isPeerLiveActive && linkDeviceState.powerSystem.batteryTempC != null -> linkDeviceState.powerSystem.batteryTempC
                        isAdbLiveActive && uiState.deviceTelemetry.tempC != null -> uiState.deviceTelemetry.tempC
                        tele?.batteryTempC != null -> tele.batteryTempC
                        prof?.lastBatteryTempC != null -> prof.lastBatteryTempC
                        else -> null
                    }
                    val netLabel = tele?.networkLabel()?.takeIf { it.isNotBlank() && it != "Offline" }
                        ?: prof?.let { p ->
                            buildString {
                                if (p.lastNetworkType.isNotBlank()) append(p.lastNetworkType)
                                p.lastWifiSpeedMbps?.takeIf { it > 0 }?.let {
                                    if (isNotEmpty()) append(' ')
                                    append("${it}M")
                                }
                            }.takeIf { it.isNotBlank() }
                        }
                    val connectedPeer = linkTransportState.connectedPeer
                    val sub = buildList {
                        when {
                            isPeerLiveActive && connectedPeer != null ->
                                add("${connectedPeer.transport.shortLabel} · ${connectedPeer.address}")
                            isAdbLiveActive && !connectedEndpoint.isNullOrBlank() ->
                                add("ADB · $connectedEndpoint")
                            candidate.subtitle.isNotBlank() -> add(candidate.subtitle)
                        }
                        if (isAdbLiveActive) {
                            uiState.deviceTelemetry.model.takeIf {
                                it.isNotBlank() && !it.equals("Unknown", ignoreCase = true) &&
                                    !it.equals(candidate.name, ignoreCase = true) &&
                                    none { s -> s.contains(it, ignoreCase = true) }
                            }?.let { add(it) }
                        }
                    }.joinToString(" · ")
                    DockHeaderDeviceItem(
                        key = candidate.id,
                        displayName = candidate.name,
                        role = candidate.role,
                        subtitle = sub,
                        isOnline = isLiveActive || (tele?.isOnline == true),
                        isActiveConnected = isLiveActive,
                        batteryPercent = batPct,
                        isCharging = charging,
                        androidVersion = androidVer,
                        resolution = res,
                        tempC = tempC,
                        networkLabel = netLabel,
                        ramUsedPercent = tele?.ramUsedPercent,
                        freeStorageGb = tele?.freeStorageGb,
                        updatedAtMs = maxOf(tele?.updatedAtMs ?: 0L, prof?.lastTelemetryAtMs ?: 0L),
                        error = tele?.error?.takeIf { !isLiveActive && it.isNotBlank() },
                        onConnect = { activateLinkDevice(candidate) }
                    )
                }
                val seenExtraHosts = representedHosts.toMutableSet()
                val seenExtraNames = representedNames.toMutableSet()
                val extraPeers = uiState.peerTelemetryMap.entries
                    .filterNot { it.key in matchedTeleKeys }
                    .sortedWith(compareByDescending<Map.Entry<String, com.example.core.link.PeerDeviceTelemetry>> { it.value.isOnline }.thenByDescending { it.value.updatedAtMs })
                    .mapNotNull { (k, tele) ->
                        val normIp = tele.ipAddress.trim().lowercase()
                        val normName = tele.deviceName.trim().lowercase()
                        if ((normIp.isNotBlank() && normIp in seenExtraHosts) ||
                            (normName.isNotBlank() && normName in seenExtraNames)
                        ) {
                            return@mapNotNull null
                        }
                        if (normIp.isNotBlank()) seenExtraHosts += normIp
                        if (normName.isNotBlank()) seenExtraNames += normName
                        DockHeaderDeviceItem(
                            key = "tele:$k",
                            displayName = tele.deviceName.ifBlank { tele.ipAddress },
                            role = DeviceRole.infer(name = tele.deviceName),
                            subtitle = listOfNotNull(
                                "Link",
                                tele.ipAddress.takeIf { it.isNotBlank() }
                            ).joinToString(" · "),
                            isOnline = tele.isOnline,
                            isActiveConnected = false,
                            batteryPercent = tele.batteryPercent.takeIf { it in 0..100 },
                            isCharging = tele.isCharging,
                            androidVersion = tele.androidVersion.takeIf { it.isNotBlank() },
                            tempC = tele.batteryTempC,
                            networkLabel = tele.networkLabel().takeIf { it.isNotBlank() && it != "Offline" },
                            ramUsedPercent = tele.ramUsedPercent,
                            freeStorageGb = tele.freeStorageGb,
                            updatedAtMs = tele.updatedAtMs,
                            error = tele.error?.takeIf { it.isNotBlank() }
                        )
                    }
                (items + extraPeers).sortedWith(
                    compareByDescending<DockHeaderDeviceItem> { pinnedHeaderDeviceKey.isNotBlank() && it.key == pinnedHeaderDeviceKey }
                        .thenByDescending { it.isActiveConnected }
                        .thenByDescending { it.isOnline }
                        .thenByDescending { it.role == DeviceRole.WATCH }
                )
            }
            DockAmbientHeader(
                subtitle = if (adbState == AdbConnectionState.CONNECTED && !connectedEndpoint.isNullOrBlank()) {
                    "ADB · $connectedEndpoint"
                } else {
                    "Wireless Dock & Remote"
                },
                isAdbConnected = adbState == AdbConnectionState.CONNECTED,
                isConnected = isAnyConnected,
                headerDevices = headerDevices,
                pinnedDeviceKey = pinnedHeaderDeviceKey,
                onPinDevice = onPinHeaderDevice,
                localTelemetry = uiState.localDeviceTelemetry,
                isRefreshingFleetTelemetry = uiState.isRefreshingPeerTelemetry,
                onRefreshFleetTelemetry = onRefreshFleetTelemetry,
                isEditingDecks = isEditingDecks && deckLayoutStyle == DockDeckLayoutStyle.COMPACT_GRID,
                onDoneEditingDecks = { isEditingDecks = false },
                onOpenSettings = onOpenSettings
            )
        }

        // 0b. Compact "+ Add" chip strip while editing Touch Grid (Done lives in the collapsed top header)
        if (isEditingDecks && deckLayoutStyle == DockDeckLayoutStyle.COMPACT_GRID && hiddenDecks.isNotEmpty()) {
            item(key = "dock_deck_edit_toolbar") {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    DockGridEditRestoreStrip(
                        hiddenDecks = hiddenDecks,
                        onRestoreDeck = { setDeckVisible(it, true) }
                    )
                }
            }
        }

        // 1..4 User-ordered Dock Decks (Classic Banners OR configurable Touch Grid)
        val scopedCustomModes = when (streamDeckModeScope) {
            StreamDeckModeScope.ALL -> customDockModes
            StreamDeckModeScope.ADB_MODES -> customDockModes.filter { !RemoteMode.fromId(it.baseModeId).isPcRemote }
            StreamDeckModeScope.REMOTE_DESKTOP -> customDockModes.filter { RemoteMode.fromId(it.baseModeId).isPcRemote }
        }
        val pinnedDeckModes = scopedCustomModes.filter { it.pinToDockDeck }
        val visibleStreamModes = run {
            val base = RemoteMode.entries.filterNot { it.id in hiddenModeIds }
            val scoped = when (streamDeckModeScope) {
                StreamDeckModeScope.ALL -> base
                StreamDeckModeScope.ADB_MODES -> base.filter { !it.isPcRemote }
                StreamDeckModeScope.REMOTE_DESKTOP -> base.filter { it.isPcRemote }
            }
            scoped.ifEmpty { base.ifEmpty { RemoteMode.entries } }
        }

        if (deckLayoutStyle == DockDeckLayoutStyle.CLASSIC_BANNERS) {
            visibleDecks.forEach { deckId ->
                item(key = "dock_deck_${deckId.id}") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        when (deckId) {
                            DockDeckId.LINK -> LinkDeckBanner(
                                linkTransportState = linkTransportState,
                                adbState = adbState,
                                connectedEndpoint = connectedEndpoint,
                                activeDeviceName = activeLinkDevice?.name.orEmpty(),
                                activeDeviceRole = activeLinkDevice?.role ?: DeviceRole.OTHER,
                                activeDeviceSubtitle = activeLinkDevice?.subtitle.orEmpty(),
                                deviceCount = linkDevices.size,
                                heroBannerStyle = heroBannerStyle,
                                customHeroBannerPath = customHeroBannerPath,
                                onCycleTransport = {
                                    if (linkDevices.size > 1) {
                                        val curIdx = linkDevices.indexOfFirst { it.id == activeLinkDevice?.id }.coerceAtLeast(0)
                                        val next = linkDevices[(curIdx + 1) % linkDevices.size]
                                        activateLinkDevice(next)
                                    } else {
                                        onCycleLinkTransport()
                                    }
                                },
                                onOpenLink = onOpenLink,
                                onExpandDeck = { openDeckConfig(DockDeckId.LINK) }
                            )

                            DockDeckId.CONTROL -> ControlDeckBanner(
                                activeInputModeId = activeControlInputMode,
                                controlDeckTransportScope = controlDeckTransportScope,
                                onCycleInputMode = onSelectControlInputMode,
                                onOpenControl = onOpenControlMode,
                                heroBannerStyle = heroBannerStyle,
                                customHeroBannerPath = customHeroBannerPath,
                                onExpandDeck = { openDeckConfig(DockDeckId.CONTROL) }
                            )

                            DockDeckId.STREAM -> DockHeroBanner(
                                uiState = uiState,
                                adbState = adbState,
                                connectedEndpoint = connectedEndpoint,
                                isTv = isTv,
                                streamTelemetry = streamTelemetry,
                                pinnedCustomModes = pinnedDeckModes,
                                allCustomModes = scopedCustomModes,
                                streamDeckModeScope = streamDeckModeScope,
                                heroBannerStyle = heroBannerStyle,
                                customHeroBannerPath = customHeroBannerPath,
                                onCycleMode = {
                                    val mIdx = visibleStreamModes.indexOf(uiState.streamConfig.mode)
                                    val next = visibleStreamModes[(if (mIdx < 0) 0 else mIdx + 1) % visibleStreamModes.size]
                                    onSelectMode(next)
                                },
                                onSelectCustomMode = onApplyCustomDockMode,
                                onEditCustomMode = { mode ->
                                    editingDeckCustomMode = mode
                                    showDeckCustomModeDialog = true
                                },
                                onLaunchStream = {
                                    if (uiState.activeCustomModeId == null && uiState.streamConfig.mode !in visibleStreamModes) {
                                        onSelectMode(visibleStreamModes.first())
                                    }
                                    onOpenAndStartStream()
                                },
                                onOpenSettings = onOpenSettings,
                                onExpandDeck = { openDeckConfig(DockDeckId.STREAM) }
                            )

                            DockDeckId.TERMINAL -> TerminalDeckBanner(
                                adbState = adbState,
                                connectedEndpoint = connectedEndpoint,
                                lastTerminalLine = uiState.adbShellOutput.lastOrNull(),
                                termuxInstalled = uiState.installedStatus.termuxInstalled,
                                termuxApps = uiState.installedStatus.termuxApps,
                                selectedTerminalModeId = selectedTerminalModeId,
                                termuxDeckModeScope = termuxDeckModeScope,
                                onSelectTerminalMode = onSelectTerminalMode,
                                onExpandTerminal = { openDeckConfig(DockDeckId.TERMINAL) },
                                onLaunchEmbeddedTerminal = {
                                    activeTerminalContextName = DockTerminalContext.DOCK.name
                                    expandedDeckName = ExpandedDockDeck.TERMINAL_CONSOLE.name
                                },
                                onOpenTermux = onOpenTermux,
                                onOpenTermuxPackage = onOpenTermuxPackage,
                                heroBannerStyle = heroBannerStyle,
                                customHeroBannerPath = customHeroBannerPath
                            )
                        }
                    }
                }
            }
        } else {
            // Touch Grid layout: expanded decks span full width; consecutive compact decks pair 2-up
            val gridRows = buildList<List<Pair<Int, DockDeckId>>> {
                val compactBuffer = mutableListOf<Pair<Int, DockDeckId>>()
                visibleDecks.forEachIndexed { idx, deckId ->
                    if (deckId.id in expandedDeckIds) {
                        if (compactBuffer.isNotEmpty()) {
                            add(compactBuffer.toList())
                            compactBuffer.clear()
                        }
                        add(listOf(idx to deckId))
                    } else {
                        compactBuffer.add(idx to deckId)
                        if (compactBuffer.size == 2) {
                            add(compactBuffer.toList())
                            compactBuffer.clear()
                        }
                    }
                }
                if (compactBuffer.isNotEmpty()) {
                    add(compactBuffer.toList())
                }
            }

            gridRows.forEach { rowEntries ->
                val rowKey = "dock_grid_row_" + rowEntries.joinToString("_") { it.second.id }
                item(key = rowKey) {
                    val isPairedRow = rowEntries.size == 2
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .then(if (isPairedRow && !isEditingDecks) Modifier.height(IntrinsicSize.Max) else Modifier),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        rowEntries.forEach { (idx, deckId) ->
                            val isExpandedTile = deckId.id in expandedDeckIds
                            val tileWeightMod = if (isPairedRow) {
                                Modifier.weight(1f).then(if (!isEditingDecks) Modifier.fillMaxHeight() else Modifier)
                            } else {
                                Modifier.fillMaxWidth()
                            }
                            EditableDockDeckWrapper(
                                deckId = deckId,
                                isEditing = isEditingDecks,
                                jiggleSeed = idx,
                                canMoveEarlier = idx > 0,
                                canMoveLater = idx < visibleDecks.lastIndex,
                                supportsResize = true,
                                isExpandedTile = isExpandedTile,
                                onRemove = { setDeckVisible(deckId, false) },
                                onMoveEarlier = { onMoveDeckOrder(deckId, -1) },
                                onMoveLater = { onMoveDeckOrder(deckId, 1) },
                                onToggleExpand = { onToggleDeckExpanded(deckId) },
                                onConfigure = { openDeckConfig(deckId) },
                                modifier = tileWeightMod
                            ) {
                                val tileFillMod = if (isPairedRow && !isEditingDecks) Modifier.fillMaxHeight() else Modifier
                                when (deckId) {
                                    DockDeckId.LINK -> LinkGridDeckTile(
                                        isExpandedTile = isExpandedTile,
                                        linkTransportState = linkTransportState,
                                        linkDeviceState = linkDeviceState,
                                        adbState = adbState,
                                        activeDeviceName = activeLinkDevice?.name.orEmpty(),
                                        fallbackBatteryPercent = uiState.deviceTelemetry.batteryLevel.takeIf { it in 0..100 },
                                        fallbackIsCharging = uiState.deviceTelemetry.isCharging,
                                        onOpenLink = { if (!isEditingDecks) onOpenLink() },
                                        onLongClick = { isEditingDecks = true },
                                        onOpenDeckOptions = { openDeckConfig(DockDeckId.LINK) },
                                        onMediaAction = { act -> if (!isEditingDecks) onLinkMediaAction(act) },
                                        onToggleMute = { if (!isEditingDecks) onLinkToggleMute() },
                                        onSetVolume = { v -> if (!isEditingDecks) onLinkSetVolume(v) },
                                        onSetBrightness = { b -> if (!isEditingDecks) onLinkSetBrightness(b) },
                                        onToggleAutoBrightness = { if (!isEditingDecks) onLinkToggleAutoBrightness() },
                                        modifier = tileFillMod
                                    )

                                    DockDeckId.CONTROL -> ControlGridDeckTile(
                                        isExpandedTile = isExpandedTile,
                                        activeInputModeId = activeControlInputMode,
                                        controlDeckTransportScope = controlDeckTransportScope,
                                        isConnected = adbState == AdbConnectionState.CONNECTED || linkTransportState.isDirectPeerConnected,
                                        onSelectInputMode = { mode -> if (!isEditingDecks) onSelectControlInputMode(mode) },
                                        onOpenControl = { mode -> if (!isEditingDecks) onOpenControlMode(mode) },
                                        onLongClick = { isEditingDecks = true },
                                        onOpenDeckOptions = { openDeckConfig(DockDeckId.CONTROL) },
                                        modifier = tileFillMod
                                    )

                                    DockDeckId.STREAM -> StreamGridDeckTile(
                                        isExpandedTile = isExpandedTile,
                                        uiState = uiState,
                                        streamTelemetry = streamTelemetry,
                                        visibleModes = visibleStreamModes,
                                        pinnedCustomModes = pinnedDeckModes,
                                        streamDeckModeScope = streamDeckModeScope,
                                        onSelectMode = { m -> if (!isEditingDecks) onSelectMode(m) },
                                        onSelectCustomMode = { cm -> if (!isEditingDecks) onApplyCustomDockMode(cm) },
                                        onLaunchStream = {
                                            if (isEditingDecks) return@StreamGridDeckTile
                                            if (uiState.activeCustomModeId == null && uiState.streamConfig.mode !in visibleStreamModes) {
                                                onSelectMode(visibleStreamModes.first())
                                            }
                                            onOpenAndStartStream()
                                        },
                                        onLongClick = { isEditingDecks = true },
                                        onOpenDeckOptions = { openDeckConfig(DockDeckId.STREAM) },
                                        modifier = tileFillMod
                                    )

                                    DockDeckId.TERMINAL -> TerminalGridDeckTile(
                                        isExpandedTile = isExpandedTile,
                                        adbState = adbState,
                                        lastTerminalLine = uiState.adbShellOutput.lastOrNull(),
                                        termuxInstalled = uiState.installedStatus.termuxInstalled,
                                        termuxApps = uiState.installedStatus.termuxApps,
                                        selectedTerminalModeId = selectedTerminalModeId,
                                        termuxDeckModeScope = termuxDeckModeScope,
                                        onSelectTerminalMode = { id -> if (!isEditingDecks) onSelectTerminalMode(id) },
                                        onLaunchEmbeddedTerminal = {
                                            if (isEditingDecks) return@TerminalGridDeckTile
                                            activeTerminalContextName = DockTerminalContext.DOCK.name
                                            expandedDeckName = ExpandedDockDeck.TERMINAL_CONSOLE.name
                                        },
                                        onRunQuickCommand = { cmd ->
                                            if (isEditingDecks) return@TerminalGridDeckTile
                                            activeTerminalContextName = DockTerminalContext.DOCK.name
                                            expandedDeckName = ExpandedDockDeck.TERMINAL_CONSOLE.name
                                            onRunTerminalCommandForContext(DockTerminalContext.DOCK, cmd)
                                        },
                                        onOpenTermuxPackage = { pkg -> if (!isEditingDecks) onOpenTermuxPackage(pkg) },
                                        onLongClick = { isEditingDecks = true },
                                        onOpenDeckOptions = { openDeckConfig(DockDeckId.TERMINAL) },
                                        modifier = tileFillMod
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 1e. Compact 1-tap restore strip when any Dock deck has been removed (hidden while Edit Toolbar is visible)
        if (!isEditingDecks && hiddenDecks.isNotEmpty()) {
            item(key = "hidden_decks_restore_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    hiddenDecks.forEach { deckId ->
                        AssistChip(
                            onClick = { setDeckVisible(deckId, true) },
                            leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(deckId.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("restore_${deckId.id}_deck_chip")
                        )
                    }
                }
            }
        }

        // 2. Pinned Favorite Remote Apps (one-tap Launch or Stream across devices)
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            PinnedRemoteAppsCard(
                pinnedApps = pinnedRemoteApps,
                connectedEndpoint = connectedEndpoint,
                onLaunchApp = onLaunchPinnedApp,
                onStreamApp = onStreamPinnedApp,
                onRenameApp = onRenamePinnedApp,
                onUnpinApp = onUnpinRemoteApp
            )
            }
        }

        // 3. Wireless Debugging Pairing & ADB Target Manager
        item {
            MachinedCard(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .animateContentSize(animationSpec = DockMotion.sizeSpring)
            ) {
                val (adbLabel, adbDot) = when (adbState) {
                    AdbConnectionState.CONNECTED -> "ADB ONLINE" to MaterialTheme.colorScheme.secondary
                    AdbConnectionState.CONNECTING -> "TLS / HANDSHAKE" to MaterialTheme.colorScheme.tertiary
                    AdbConnectionState.AWAITING_AUTHORIZATION -> "APPROVE" to MaterialTheme.colorScheme.tertiary
                    AdbConnectionState.ERROR -> "ERROR" to MaterialTheme.colorScheme.error
                    AdbConnectionState.DISCONNECTED -> "OFFLINE" to MaterialTheme.colorScheme.outline
                }
                SectionHeader(
                    title = stringResource(R.string.section_wireless_devices),
                    icon = Icons.Filled.DeveloperMode,
                    trailing = {
                        TelemetryPill(label = adbLabel, dotColor = adbDot)
                    }
                )

                Spacer(Modifier.height(10.dp))

                // Compact single-row Wireless Debugging actions: Pair, Scan, Add IP
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            pairPrefillHost = uiState.selectedDevice?.host ?: ""
                            pairPrefillPort = ""
                            showPairDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pair_with_code_button")
                    ) {
                        Icon(Icons.Filled.Pin, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Pair",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = onToggleMdnsScan,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        colors = if (isMdnsScanning) {
                            ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        } else {
                            ButtonDefaults.filledTonalButtonColors()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("quick_scan_mdns_button")
                    ) {
                        Icon(
                            imageVector = if (isMdnsScanning) Icons.Filled.Stop else Icons.Filled.Radar,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isMdnsScanning) "Stop" else "Scan",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { showAddDialog = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("quick_add_device_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Add IP",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // RSA Key Fingerprint Strip (full card width so it never crowds the status pill)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VpnKey,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "RSA ${uiState.adbKeyFingerprint.ifBlank { "Generating..." }}",
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                AnimatedVisibility(
                    visible = adbState == AdbConnectionState.AWAITING_AUTHORIZATION,
                    enter = DockMotion.rowEnter,
                    exit = DockMotion.rowExit
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text(
                            text = "Check target Android device screen and tap 'Allow' on the Debugging RSA authorization prompt.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = !adbLastError.isNullOrBlank() && adbState == AdbConnectionState.ERROR,
                    enter = DockMotion.rowEnter,
                    exit = DockMotion.rowExit
                ) {
                    Text(
                        text = compactConnectionError(adbLastError.orEmpty(), "ADB"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                // Ephemeral Live Target Telemetry while connected (never stored/collected)
                AnimatedVisibility(
                    visible = adbState == AdbConnectionState.CONNECTED,
                    enter = DockMotion.panelEnter,
                    exit = DockMotion.panelExit
                ) {
                    Column(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiveTargetTelemetryCard(
                            telemetry = uiState.deviceTelemetry,
                            endpointLabel = connectedEndpoint.orEmpty()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onPickApkForAdb,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("dock_adb_push_apk_button")
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Push APK", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onDisconnectAdb,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("disconnect_adb_button")
                            ) {
                                Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.action_disconnect),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                val savedAdbHosts = remember(savedDevices, savedDeviceProfiles) {
                    buildSet {
                        savedDevices.forEach { if (it.host.isNotBlank()) add(it.host.lowercase()) }
                        savedDeviceProfiles.forEach {
                            if (it.adbHost.isNotBlank()) add(it.adbHost.lowercase())
                            if (it.tailscaleHost.isNotBlank()) add(it.tailscaleHost.lowercase())
                        }
                    }
                }
                val newDiscoveredServices = remember(discoveredServices, savedAdbHosts) {
                    discoveredServices.filter { svc ->
                        svc.isPairingService || svc.host.lowercase() !in savedAdbHosts
                    }
                }
                // Live mDNS Wireless Debugging Discoveries (excludes already-saved connect endpoints)
                AnimatedVisibility(
                    visible = isMdnsScanning || newDiscoveredServices.isNotEmpty(),
                    enter = DockMotion.panelEnter,
                    exit = DockMotion.panelExit
                ) {
                    Column(
                        modifier = Modifier.padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isMdnsScanning || newDiscoveredServices.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Wifi,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isMdnsScanning) "Scanning mDNS (_adb-tls-pairing / _adb-tls-connect)..." else "Discovered Wireless Debugging Targets",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (newDiscoveredServices.isEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (isMdnsScanning) {
                                        androidx.compose.material3.LinearProgressIndicator(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(99.dp))
                                        )
                                    }
                                    Text(
                                        text = "Open Developer Options -> Wireless debugging on your target phone. Tap 'Pair device with pairing code' to advertise a pairing port.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                newDiscoveredServices.forEach { svc ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = MaterialTheme.shapes.small,
                                        border = BorderStroke(
                                            1.dp,
                                            if (svc.isPairingService) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
                                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = svc.serviceName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${svc.host}:${svc.port}",
                                                    style = MonoTextStyle,
                                                    color = if (svc.isPairingService) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (svc.isPairingService) "Pairing Port" else "Connect Port",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                            if (svc.isPairingService) {
                                                Button(
                                                    onClick = {
                                                        pairPrefillHost = svc.host
                                                        pairPrefillPort = svc.port.toString()
                                                        showPairDialog = true
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = MaterialTheme.colorScheme.tertiary,
                                                        contentColor = MaterialTheme.colorScheme.onTertiary
                                                    ),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("pair_mdns_${svc.port}")
                                                ) {
                                                    Text("Pair", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                                }
                                            } else {
                                                FilledTonalButton(
                                                    onClick = { pendingMdnsSave = svc },
                                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("import_mdns_${svc.port}")
                                                ) {
                                                    Text("Save", maxLines = 1, softWrap = false)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Unified Devices (ADB Targets + BT HID + Link peers + Telemetry in one card)
        item {
            val savedOpenAdbHosts = remember(discoveredServices, savedDevices, savedDeviceProfiles) {
                val savedHosts = buildSet {
                    savedDevices.forEach { if (it.host.isNotBlank()) add(it.host.lowercase()) }
                    savedDeviceProfiles.forEach {
                        if (it.adbHost.isNotBlank()) add(it.adbHost.lowercase())
                        if (it.tailscaleHost.isNotBlank()) add(it.tailscaleHost.lowercase())
                    }
                }
                discoveredServices
                    .filter { !it.isPairingService && it.host.lowercase() in savedHosts }
                    .map { it.host.lowercase() }
                    .toSet()
            }
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            SavedDeviceProfilesCard(
                profiles = savedDeviceProfiles,
                activeProfileIds = activeProfileIds,
                connectedEndpoint = connectedEndpoint,
                isAdbConnected = adbState == AdbConnectionState.CONNECTED,
                onConnectAdb = onConnectDeviceProfile,
                onApplyProfile = onApplyDeviceProfile,
                onSaveCurrentToProfile = onSaveCurrentToProfile,
                onRenameProfile = onRenameDeviceProfile,
                onSetRole = onSetDeviceProfileRole,
                onResetSettings = onResetSavedDeviceProfile,
                onDeleteProfile = onDeleteSavedDeviceProfile,
                onMergeProfiles = onMergeDeviceProfiles,
                peerTelemetryByKey = uiState.peerTelemetryMap,
                linkTransportState = linkTransportState,
                shareTelemetryEnabled = shareTelemetryEnabled,
                backgroundTelemetryEnabled = backgroundTelemetryEnabled,
                isRefreshingFleetTelemetry = uiState.isRefreshingPeerTelemetry,
                onRefreshFleetTelemetry = onRefreshFleetTelemetry,
                onSetShareTelemetryEnabled = onSetShareTelemetryEnabled,
                onSetBackgroundTelemetryEnabled = onSetBackgroundTelemetryEnabled,
                onScanLinkPeers = onScanLinkPeers,
                onStopLinkScan = onStopScanLinkPeers,
                isMdnsScanning = isMdnsScanning,
                onToggleMdnsScan = onToggleMdnsScan,
                onSearchAllDevices = onSearchAllDevices,
                onStopSearchAllDevices = onStopSearchAllDevices,
                onOpenPairAdb = {
                    pairPrefillHost = uiState.selectedDevice?.host ?: ""
                    pairPrefillPort = ""
                    showPairDialog = true
                },
                onOpenAddIp = { showAddDialog = true },
                onConnectDirectIp = onConnectDirectIp,
                onConnectLinkPeer = onConnectLinkPeer,
                onSavePeerAsProfile = onSavePeerAsProfile,
                onSaveDiscoveredPeerAsProfile = onSaveDiscoveredPeerAsProfile,
                onToggleTelemetryPermission = onTogglePeerTelemetryPermission,
                onToggleClipboardPermission = onTogglePeerClipboardPermission,
                openAdbHosts = savedOpenAdbHosts,
                displayRecoveryState = displayRecoveryState,
                autoRestoreOnReconnect = autoRestoreOnReconnect,
                restoreOnIntentionalDisconnect = restoreOnIntentionalDisconnect,
                restoreOriginalPowerState = restoreOriginalPowerState,
                onSetAutoRestoreOnReconnect = onSetAutoRestoreOnReconnect,
                onSetRestoreOnIntentionalDisconnect = onSetRestoreOnIntentionalDisconnect,
                onSetRestoreOriginalPowerState = onSetRestoreOriginalPowerState,
                onResetTargetDisplay = onResetTargetDisplay,
                onForceRestoreTargetDisplay = onForceRestoreTargetDisplay,
                onResetToDeviceDefaults = onResetToDeviceDefaults,
                onRefreshRecoveryStatus = onRefreshRecoveryStatus,
                onClearSnapshotForKey = onClearSnapshotForKey
            )
            }
        }
    }
    }

    AnimatedVisibility(
        visible = expandedDeck != ExpandedDockDeck.NONE,
        enter = DockMotion.panelEnter,
        exit = DockMotion.panelExit,
        modifier = Modifier.fillMaxSize()
    ) {
        ExpandedDockDeckOverlay(
            deck = expandedDeck,
            uiState = uiState,
            adbState = adbState,
            connectedEndpoint = connectedEndpoint,
            hiddenModeIds = hiddenModeIds,
            allCustomModes = customDockModes,
            activeControlInputMode = activeControlInputMode,
            prefillTerminalCommand = pendingTerminalCommand,
            onConsumePrefillTerminalCommand = onConsumePendingTerminalCommand,
            onSelectMode = onSelectMode,
            onSelectCustomMode = onApplyCustomDockMode,
            onEditCustomMode = { mode ->
                editingDeckCustomMode = mode
                showDeckCustomModeDialog = true
            },
            onCreateCustomMode = {
                editingDeckCustomMode = null
                showDeckCustomModeDialog = true
            },
            onLaunchStream = onOpenAndStartStream,
            onSelectControlMode = onSelectControlInputMode,
            onOpenControlMode = onOpenControlMode,
            onRunTerminalCommand = onRunTerminalCommand,
            onRunTerminalCommandForContext = onRunTerminalCommandForContext,
            onOpenTermux = onOpenTermux,
            onOpenTermuxPackage = onOpenTermuxPackage,
            onPickApkForTarget = onPickApkForAdb,
            streamDeckModeScope = streamDeckModeScope,
            onSelectStreamDeckModeScope = onSelectStreamDeckModeScope,
            controlDeckTransportScope = controlDeckTransportScope,
            onSelectControlDeckTransportScope = onSelectControlDeckTransportScope,
            termuxDeckModeScope = termuxDeckModeScope,
            onSelectTermuxDeckModeScope = onSelectTermuxDeckModeScope,
            selectedTerminalModeId = selectedTerminalModeId,
            onSelectTerminalMode = onSelectTerminalMode,
            activeTerminalContext = activeTerminalContext,
            onSelectTerminalContext = { ctx -> activeTerminalContextName = ctx.name },
            onLaunchEmbeddedTerminal = { expandedDeckName = ExpandedDockDeck.TERMINAL_CONSOLE.name },
            linkTransportState = linkTransportState,
            linkDeviceState = linkDeviceState,
            linkDevices = linkDevices,
            selectedLinkDeviceId = activeLinkDevice?.id,
            onSelectLinkDevice = { activateLinkDevice(it) },
            onSelectLocalDevice = onSelectLocalDevice,
            onScanLinkPeers = onScanLinkPeers,
            onStopScanLinkPeers = onStopScanLinkPeers,
            onSelectLinkTransport = onSelectLinkTransport,
            onOpenLink = onOpenLink,
            onHideStreamDeck = { onSetShowStreamDeck(false) },
            onHideControlDeck = { onSetShowControlDeck(false) },
            onHideLinkDeck = { onSetShowLinkDeck(false) },
            onHideTerminalDeck = { onSetShowTerminalDeck(false) },
            onMoveStreamDeckEarlier = if (normalizedDeckOrder.indexOf(DockDeckId.STREAM) > 0) {
                { onMoveDeckOrder(DockDeckId.STREAM, -1) }
            } else null,
            onMoveStreamDeckLater = if (normalizedDeckOrder.indexOf(DockDeckId.STREAM) < normalizedDeckOrder.lastIndex) {
                { onMoveDeckOrder(DockDeckId.STREAM, 1) }
            } else null,
            onMoveControlDeckEarlier = if (normalizedDeckOrder.indexOf(DockDeckId.CONTROL) > 0) {
                { onMoveDeckOrder(DockDeckId.CONTROL, -1) }
            } else null,
            onMoveControlDeckLater = if (normalizedDeckOrder.indexOf(DockDeckId.CONTROL) < normalizedDeckOrder.lastIndex) {
                { onMoveDeckOrder(DockDeckId.CONTROL, 1) }
            } else null,
            onMoveLinkDeckEarlier = if (normalizedDeckOrder.indexOf(DockDeckId.LINK) > 0) {
                { onMoveDeckOrder(DockDeckId.LINK, -1) }
            } else null,
            onMoveLinkDeckLater = if (normalizedDeckOrder.indexOf(DockDeckId.LINK) < normalizedDeckOrder.lastIndex) {
                { onMoveDeckOrder(DockDeckId.LINK, 1) }
            } else null,
            onMoveTerminalDeckEarlier = if (normalizedDeckOrder.indexOf(DockDeckId.TERMINAL) > 0) {
                { onMoveDeckOrder(DockDeckId.TERMINAL, -1) }
            } else null,
            onMoveTerminalDeckLater = if (normalizedDeckOrder.indexOf(DockDeckId.TERMINAL) < normalizedDeckOrder.lastIndex) {
                { onMoveDeckOrder(DockDeckId.TERMINAL, 1) }
            } else null,
            onOpenSettings = onOpenSettings,
            heroBannerStyle = heroBannerStyle,
            customHeroBannerPath = customHeroBannerPath,
            onClose = { expandedDeckName = ExpandedDockDeck.NONE.name }
        )
    }
    }
}

@Composable
private fun SavedDeviceRow(
    device: TargetDeviceEntity,
    isConnected: Boolean,
    hasSavedProfile: Boolean,
    roleBadge: String? = null,
    onConnect: () -> Unit,
    onRename: () -> Unit,
    onResetProfile: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            if (isConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (device.isTailscale) {
                        Text(
                            text = "TAILSCALE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (hasSavedProfile) {
                        Text(
                            text = "PROFILE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Text(
                    text = "${device.host}:${device.adbPort} • scrcpy:${device.scrcpyPort}",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilledTonalButton(
                    onClick = onConnect,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("connect_device_${device.id}")
                ) {
                    Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isConnected) "Reconnect" else stringResource(R.string.action_connect),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onRename,
                    modifier = Modifier.testTag("rename_device_${device.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Rename device",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (hasSavedProfile) {
                    IconButton(
                        onClick = onResetProfile,
                        modifier = Modifier.testTag("reset_profile_device_${device.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = stringResource(R.string.action_reset_device_profile),
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_device_${device.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.cd_delete_device),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

private fun suggestFriendlyMdnsName(
    service: DiscoveredAdbService,
    savedProfiles: List<SavedDeviceProfile> = emptyList(),
    bondedBtHosts: List<BondedBtHost> = emptyList(),
    linkPeers: List<DiscoveredLinkPeer> = emptyList()
): String {
    val raw = service.serviceName.trim()
    val cleaned = raw
        .substringBefore("._adb-tls-")
        .removePrefix("adb-")
        .trim()

    // 1. Check matching saved profile Bluetooth name first
    val matchedProfile = DeviceProfileMatcher.findForAdb(
        profiles = savedProfiles,
        host = service.host,
        port = service.port,
        friendlyName = cleaned
    )
    if (matchedProfile != null && matchedProfile.btName.isNotBlank()) {
        return matchedProfile.btName
    }

    // 2. Check paired Bluetooth hosts & RFCOMM peers by normalized name
    val btCandidates = (bondedBtHosts.map { it.name to it.address } +
        linkPeers.filter { it.transport == LinkTransportType.BT_RFCOMM }.map { it.name to it.address })
        .filter { (name, addr) -> name.isNotBlank() && !name.equals(addr, ignoreCase = true) }
    val normCleaned = DeviceProfileMatcher.normalizeDeviceName(cleaned)
    if (normCleaned.length >= 2) {
        btCandidates.firstOrNull { (btName, _) ->
            val normBt = DeviceProfileMatcher.normalizeDeviceName(btName)
            normBt == normCleaned ||
                (normBt.length >= 4 && normCleaned.length >= 4 && (normBt.contains(normCleaned) || normCleaned.contains(normBt)))
        }?.let { return it.first }
    }

    return if (cleaned.isNotBlank() && cleaned != raw) cleaned else raw.ifBlank { "Wi-Fi ADB" }
}

@Composable
private fun FriendlyDeviceNameDialog(
    title: String,
    subtitle: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var nameInput by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = subtitle,
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Friendly name") },
                    placeholder = { Text("e.g. Living Room TV, Galaxy Watch") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("friendly_device_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(nameInput.trim().ifBlank { initialName }) },
                modifier = Modifier.testTag("friendly_device_name_save_btn")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

