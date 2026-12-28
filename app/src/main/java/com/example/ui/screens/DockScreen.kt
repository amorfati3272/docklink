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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.Cast
import androidx.compose.material.icons.filled.Delete
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.Mic
import com.example.ui.icons.filled.Pin
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.icons.filled.Radar
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.icons.filled.Save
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.cast.CastReceiverState
import com.example.core.hid.BondedBtHost
import com.example.core.link.DeviceLinkState
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.link.transports.TransportLinkStatus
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
import com.example.data.DockTileCustomConfig
import com.example.data.DockTileOrientation
import com.example.data.FreeformDeckFeature
import com.example.data.FreeformDockDeck
import com.example.data.LinkQuickToggleOption
import com.example.data.StreamDeckModeScope
import com.example.data.TermuxDeckModeScope
import com.example.data.local.TargetDeviceEntity
import com.example.ui.DockUiState
import com.example.ui.components.AppsDeckBanner
import com.example.ui.components.AppsGridDeckTile
import com.example.ui.components.ControlDeckBanner
import com.example.ui.components.ControlGridDeckTile
import com.example.ui.components.CustomModeEditorDialog
import com.example.ui.components.DockAddWidgetTileCard
import com.example.ui.components.DockAmbientHeader
import com.example.ui.components.DockCastLiveStrip
import com.example.ui.components.DockGridEditRestoreStrip
import com.example.ui.components.DockHeroBanner
import com.example.ui.components.DockTabAmbientBackground
import com.example.ui.components.DockTileCustomizerDialog
import com.example.ui.components.DockWidgetStoreDialog
import com.example.ui.components.EditableDockDeckWrapper
import com.example.ui.components.ExpandedDockDeck
import com.example.ui.components.ExpandedDockDeckOverlay
import com.example.ui.components.FreeformDeckBanner
import com.example.ui.components.FreeformDeckEditorDialog
import com.example.ui.components.FreeformGridDeckTile
import com.example.ui.components.LinkDeckBanner
import com.example.ui.components.LinkDeckDeviceCandidate
import com.example.ui.components.LinkGridDeckTile
import com.example.ui.components.LiveTargetTelemetryCard
import com.example.ui.components.MachinedCard
import com.example.ui.components.SavedDeviceProfilesCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StreamGridDeckTile
import com.example.ui.components.TelemetryPill
import com.example.ui.components.TerminalDeckBanner
import com.example.ui.components.TerminalGridDeckTile
import com.example.ui.components.buildLinkDeckDeviceCandidates
import com.example.ui.components.compactConnectionError
import com.example.ui.components.link.DiscoveredLinkPeerRow
import com.example.ui.components.tvFocusHighlight
import com.example.ui.icons.filled.AutoAwesome
import com.example.ui.icons.filled.FolderOpen
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.delay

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
    useCaseReadiness: com.example.ui.components.UseCaseReadiness = com.example.ui.components.UseCaseReadiness(),
    onUseCaseStepAction: (com.example.ui.components.UseCaseStepAction) -> Unit = {},
    onApplyUseCasePreset: (com.example.ui.components.DockUseCasePreset) -> Unit = {},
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
    showAppsDeck: Boolean = true,
    onSetShowStreamDeck: (Boolean) -> Unit = {},
    onSetShowControlDeck: (Boolean) -> Unit = {},
    onSetShowLinkDeck: (Boolean) -> Unit = {},
    onSetShowTerminalDeck: (Boolean) -> Unit = {},
    onSetShowAppsDeck: (Boolean) -> Unit = {},
    deckOrder: List<DockDeckId> = DockDeckId.DEFAULT_ORDER,
    onMoveDeckOrder: (DockDeckId, Int) -> Unit = { _, _ -> },
    deckLayoutStyle: DockDeckLayoutStyle = DockDeckLayoutStyle.CLASSIC_BANNERS,
    expandedDeckIds: Set<String> = setOf(DockDeckId.LINK.id, DockDeckId.STREAM.id),
    dockTileConfigs: Map<String, DockTileCustomConfig> = emptyMap(),
    onUpdateTileConfig: (DockDeckId, DockTileCustomConfig) -> Unit = { _, _ -> },
    onCycleTileOrientation: (DockDeckId) -> Unit = {},
    freeformDecks: List<FreeformDockDeck> = emptyList(),
    onUpsertFreeformDeck: (FreeformDockDeck) -> Unit = {},
    onDeleteFreeformDeck: (String) -> Unit = {},
    onMoveFreeformDeck: (String, Int) -> Unit = { _, _ -> },
    onSetFreeformDeckVisible: (String, Boolean) -> Unit = { _, _ -> },
    onCycleFreeformDeckOrientation: (String) -> Unit = {},
    onCycleFreeformDeckOption: (String) -> Unit = {},
    onToggleDeckExpanded: (DockDeckId) -> Unit = {},
    onLinkMediaAction: (String) -> Unit = {},
    onLinkToggleMute: () -> Unit = {},
    onLinkSetVolume: (Int) -> Unit = {},
    onLinkSetBrightness: (Int) -> Unit = {},
    onLinkToggleAutoBrightness: () -> Unit = {},
    onLinkToggleQuickSettingById: (String) -> Unit = {},
    onLinkRemoteScreenshot: () -> Unit = {},
    onLinkLockScreen: () -> Unit = {},
    onWakeHomePc: () -> Unit = {},
    onRefreshHomeServer: () -> Unit = {},
    heroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    customHeroBannerPath: String = "",
    heroBannerPathForDeck: (Int) -> String = { customHeroBannerPath },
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
    hidState: com.example.core.hid.BluetoothHidState = com.example.core.hid.BluetoothHidState(),
    onEnableHid: () -> Unit = {},
    onMakeHidDiscoverable: () -> Unit = {},
    onRefreshHidHosts: () -> Unit = {},
    onConnectHidHost: (String) -> Unit = {},
    onDisconnectHidHost: () -> Unit = {},
    onScanHidNearby: () -> Unit = {},
    onStopScanHidNearby: () -> Unit = {},
    onPairDiscoveredHidHost: (String) -> Unit = {},
    onOpenBtSettings: () -> Unit = {},
    discoveredRemoteHosts: Map<String, List<com.example.core.network.DiscoveredRemoteHost>> = emptyMap(),
    scanningRemoteServices: Set<String> = emptySet(),
    onScanAllRemoteHosts: () -> Unit = {},
    onSelectDiscoveredRemoteHost: (com.example.core.network.RemoteDiscoveryService, com.example.core.network.DiscoveredRemoteHost) -> Unit = { _, _ -> },
    scrollToTopNonce: Int = 0,
    onConsumeScrollToTop: () -> Unit = {},
    castReceiverState: CastReceiverState = CastReceiverState(),
    onCastControlAction: (String) -> Unit = {},
    isWifiAudioActive: Boolean = false,
    isWebHubRunning: Boolean = false,
    isBuiltInBrowserOpen: Boolean = false,
    modifier: Modifier = Modifier
) {
    var devicesPanelExpanded by rememberSaveable { mutableStateOf(false) }
    var devicesPanelMode by rememberSaveable { mutableStateOf("add_ip") }
    var connectionFilterName by rememberSaveable { mutableStateOf(com.example.ui.components.ConnectionTypeFilter.ALL.name) }
    val connectionFilter = remember(connectionFilterName) {
        com.example.ui.components.ConnectionTypeFilter.entries.firstOrNull { it.name == connectionFilterName }
            ?: com.example.ui.components.ConnectionTypeFilter.ALL
    }
    var inlineAddName by rememberSaveable { mutableStateOf("") }
    var inlineAddHost by rememberSaveable { mutableStateOf("") }
    var inlineAddAdbPort by rememberSaveable { mutableStateOf("5555") }
    var inlineAddScrcpyPort by rememberSaveable { mutableStateOf("27183") }
    var inlinePairHost by rememberSaveable { mutableStateOf("") }
    var inlinePairPort by rememberSaveable { mutableStateOf("") }
    var inlinePairCode by rememberSaveable { mutableStateOf("") }
    var pendingMdnsSave by remember { mutableStateOf<DiscoveredAdbService?>(null) }
    var renamingDevice by remember { mutableStateOf<TargetDeviceEntity?>(null) }
    var editingDeckCustomMode by remember { mutableStateOf<CustomDockMode?>(null) }
    var showDeckCustomModeDialog by remember { mutableStateOf(false) }
    var customizingBuiltInDeck by remember { mutableStateOf<DockDeckId?>(null) }
    var editingFreeformDeck by remember { mutableStateOf<FreeformDockDeck?>(null) }
    var showFreeformEditorDialog by remember { mutableStateOf(false) }
    var showWidgetStoreDialog by remember { mutableStateOf(false) }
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
    BackHandler(enabled = isEditingDecks && deckLayoutStyle == DockDeckLayoutStyle.COMPACT_GRID && expandedDeck == ExpandedDockDeck.NONE) {
        isEditingDecks = false
    }
    val lazyListState = rememberLazyListState()
    var devicesPanelScrollNonce by remember { mutableStateOf(0) }
    LaunchedEffect(scrollToTopNonce) {
        if (scrollToTopNonce > 0) {
            lazyListState.animateScrollToItem(index = 0, scrollOffset = 0)
            onConsumeScrollToTop()
        }
    }
    LaunchedEffect(devicesPanelScrollNonce) {
        if (devicesPanelScrollNonce == 0) return@LaunchedEffect
        delay(16L)
        val visibleTarget = lazyListState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.key == "dock_devices_section" }
        val targetIndex = visibleTarget?.index
            ?: (lazyListState.layoutInfo.totalItemsCount - 2).coerceAtLeast(0)
        lazyListState.animateScrollToItem(index = targetIndex, scrollOffset = 0)
        if (!devicesPanelExpanded) return@LaunchedEffect
        delay(260L)
        val settledInfo = lazyListState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.key == "dock_devices_section" } ?: return@LaunchedEffect
        val viewportHeight = lazyListState.layoutInfo.viewportEndOffset - lazyListState.layoutInfo.viewportStartOffset
        val viewportEnd = lazyListState.layoutInfo.viewportEndOffset
        val overflowBottom = (settledInfo.offset + settledInfo.size) - viewportEnd
        if (overflowBottom > 0) {
            if (settledInfo.size <= viewportHeight) {
                lazyListState.animateScrollToItem(index = settledInfo.index, scrollOffset = 0)
            } else {
                // Card exceeds viewport height; nudge just enough to show the bottom action buttons
                lazyListState.animateScrollBy(overflowBottom.toFloat())
            }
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
    val hasOtherDeviceConnected = remember(linkDevices, linkTransportState.connectedPeer, adbState, connectedEndpoint) {
        val nonWatchCandidateConnected = linkDevices.any { candidate ->
            candidate.isConnected &&
                candidate.role != DeviceRole.WATCH &&
                candidate.discoveredPeer?.transport != LinkTransportType.WEAR_DATA_LAYER
        }
        val nonWatchPeerConnected = linkTransportState.connectedPeer?.let { cp ->
            cp.transport != LinkTransportType.WEAR_DATA_LAYER &&
                DeviceRole.infer(name = cp.name, isWear = false) != DeviceRole.WATCH
        } == true
        val nonWatchAdbConnected = if (adbState == AdbConnectionState.CONNECTED && !connectedEndpoint.isNullOrBlank()) {
            val host = connectedEndpoint.substringBefore(':').trim().lowercase()
            val isLocalHost = host == "127.0.0.1" || host == "localhost" || host == "::1"
            if (isLocalHost) {
                false
            } else {
                val matched = linkDevices.firstOrNull { candidate ->
                    candidate.profile?.adbHost?.equals(host, ignoreCase = true) == true ||
                        candidate.profile?.tailscaleHost?.equals(host, ignoreCase = true) == true ||
                        candidate.adbTarget?.host?.equals(host, ignoreCase = true) == true
                }
                matched == null || (
                    matched.role != DeviceRole.WATCH &&
                        matched.discoveredPeer?.transport != LinkTransportType.WEAR_DATA_LAYER
                    )
            }
        } else {
            false
        }
        nonWatchCandidateConnected || nonWatchPeerConnected || nonWatchAdbConnected
    }
    val isLinkAutoHiddenForBanner = deckLayoutStyle == DockDeckLayoutStyle.CLASSIC_BANNERS && !hasOtherDeviceConnected
    val isAppsAutoHidden = pinnedRemoteApps.isEmpty()
    val normalizedDeckOrder = remember(deckOrder) { DockDeckId.normalizeOrder(deckOrder) }
    val visibleDecks = remember(
        normalizedDeckOrder,
        showLinkDeck,
        showControlDeck,
        showStreamDeck,
        showTerminalDeck,
        showAppsDeck,
        isLinkAutoHiddenForBanner,
        isAppsAutoHidden
    ) {
        normalizedDeckOrder.filter { deckId ->
            when (deckId) {
                DockDeckId.LINK -> showLinkDeck && !isLinkAutoHiddenForBanner
                DockDeckId.CONTROL -> showControlDeck
                DockDeckId.STREAM -> showStreamDeck
                DockDeckId.TERMINAL -> showTerminalDeck
                DockDeckId.APPS -> showAppsDeck && !isAppsAutoHidden
            }
        }
    }
    val hiddenDecks = remember(normalizedDeckOrder, showLinkDeck, showControlDeck, showStreamDeck, showTerminalDeck, showAppsDeck) {
        normalizedDeckOrder.filterNot { deckId ->
            when (deckId) {
                DockDeckId.LINK -> showLinkDeck
                DockDeckId.CONTROL -> showControlDeck
                DockDeckId.STREAM -> showStreamDeck
                DockDeckId.TERMINAL -> showTerminalDeck
                DockDeckId.APPS -> showAppsDeck
            }
        }
    }
    fun setDeckVisible(deckId: DockDeckId, visible: Boolean) {
        when (deckId) {
            DockDeckId.LINK -> onSetShowLinkDeck(visible)
            DockDeckId.CONTROL -> onSetShowControlDeck(visible)
            DockDeckId.STREAM -> onSetShowStreamDeck(visible)
            DockDeckId.TERMINAL -> onSetShowTerminalDeck(visible)
            DockDeckId.APPS -> onSetShowAppsDeck(visible)
        }
    }
    fun openDeckConfig(deckId: DockDeckId) {
        isEditingDecks = false
        expandedDeckName = when (deckId) {
            DockDeckId.LINK -> ExpandedDockDeck.LINK.name
            DockDeckId.CONTROL -> ExpandedDockDeck.CONTROL.name
            DockDeckId.STREAM -> ExpandedDockDeck.STREAM.name
            DockDeckId.TERMINAL -> ExpandedDockDeck.TERMINAL.name
            DockDeckId.APPS -> ExpandedDockDeck.APPS.name
        }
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
            candidate.profile != null && candidate.profile.adbHost.isNotBlank() -> {
                onConnectDeviceProfile(candidate.profile)
            }
            candidate.adbTarget != null -> onConnectDevice(candidate.adbTarget)
        }
    }
    fun openHeaderDeviceLink(candidate: LinkDeckDeviceCandidate) {
        selectedLinkDeviceId = candidate.id
        val matchingPeer = candidate.discoveredPeer
            ?: linkTransportState.discoveredPeers.firstOrNull { peer ->
                val peerIp = peer.address.substringBefore(':')
                (candidate.profile?.adbHost?.isNotBlank() == true && peerIp.equals(candidate.profile.adbHost, ignoreCase = true)) ||
                    (candidate.profile?.tailscaleHost?.isNotBlank() == true && peerIp.equals(candidate.profile.tailscaleHost, ignoreCase = true)) ||
                    (candidate.adbTarget != null && peerIp.equals(candidate.adbTarget.host, ignoreCase = true)) ||
                    peer.name.equals(candidate.name, ignoreCase = true)
            }
        when {
            matchingPeer != null -> {
                if (linkTransportState.connectedPeer?.id != matchingPeer.id || linkTransportState.isControllingLocalDevice) {
                    onConnectLinkPeer(matchingPeer)
                }
            }
            candidate.profile != null && candidate.profile.adbHost.isNotBlank() -> {
                if (adbState != AdbConnectionState.CONNECTED ||
                    !connectedEndpoint?.substringBefore(':').equals(candidate.profile.adbHost, ignoreCase = true)
                ) {
                    onConnectDeviceProfile(candidate.profile)
                }
            }
            candidate.adbTarget != null -> {
                if (adbState != AdbConnectionState.CONNECTED ||
                    !connectedEndpoint?.substringBefore(':').equals(candidate.adbTarget.host, ignoreCase = true)
                ) {
                    onConnectDevice(candidate.adbTarget)
                }
            }
        }
        onOpenLink()
    }

    fun resolveTileConfig(deckId: DockDeckId): DockTileCustomConfig {
        dockTileConfigs[deckId.id]?.let { return it }
        val fallbackOrientation = if (deckId.id in expandedDeckIds) {
            DockTileOrientation.HORIZONTAL
        } else {
            DockTileOrientation.COMPACT
        }
        return DockTileCustomConfig(orientation = fallbackOrientation)
    }

    fun executeDeviceAction(action: String) {
        when (action) {
            "screenshot" -> onLinkRemoteScreenshot()
            "lock" -> onLinkLockScreen()
            "battery_saver" -> onLinkToggleQuickSettingById(LinkQuickToggleOption.BATTERY_SAVER.id)
            "wake_pc" -> onWakeHomePc()
        }
    }

    fun executeFreeformAction(deck: FreeformDockDeck) {
        when (deck.feature) {
            FreeformDeckFeature.MEDIA_DECK -> when (deck.actionKey) {
                "mute" -> onLinkToggleMute()
                "previous", "next", "play_pause" -> onLinkMediaAction(deck.actionKey)
                else -> onLinkMediaAction("play_pause")
            }
            FreeformDeckFeature.QUICK_TOGGLE -> {
                onLinkToggleQuickSettingById(deck.actionKey)
            }
            FreeformDeckFeature.HARDWARE_MONITOR -> when (deck.actionKey) {
                "open_link" -> onOpenLink()
                "home_status" -> onRefreshHomeServer()
                else -> onRefreshFleetTelemetry()
            }
            FreeformDeckFeature.CONTROL_SHORTCUT -> {
                onOpenControlMode(deck.actionKey.ifBlank { "mouse" })
            }
            FreeformDeckFeature.STREAM_SHORTCUT -> {
                onSelectMode(RemoteMode.fromId(deck.actionKey))
                onOpenAndStartStream()
            }
            FreeformDeckFeature.TERMINAL_ACTION -> {
                activeTerminalContextName = DockTerminalContext.DOCK.name
                expandedDeckName = ExpandedDockDeck.TERMINAL_CONSOLE.name
                if (deck.actionKey != "open_console" && deck.actionKey.isNotBlank()) {
                    onRunTerminalCommandForContext(DockTerminalContext.DOCK, deck.actionKey)
                }
            }
            FreeformDeckFeature.LINK_JUMP -> when (deck.actionKey) {
                "ring" -> onLinkToggleQuickSettingById(LinkQuickToggleOption.FIND_DEVICE.id)
                "screenshot" -> onLinkRemoteScreenshot()
                "lock" -> onLinkLockScreen()
                "battery_saver" -> onLinkToggleQuickSettingById(LinkQuickToggleOption.BATTERY_SAVER.id)
                "wake_pc" -> onWakeHomePc()
                else -> onOpenLink()
            }
            FreeformDeckFeature.CAST_CONTROL -> {
                onCastControlAction(deck.actionKey.ifBlank { "open_stage" })
            }
        }
    }

    val visibleFreeformDecks = remember(freeformDecks) { freeformDecks.filter { it.isVisible } }
    val hiddenFreeformDecks = remember(freeformDecks) { freeformDecks.filterNot { it.isVisible } }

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

    customizingBuiltInDeck?.let { deckId ->
        DockTileCustomizerDialog(
            deckTitle = deckId.label,
            initialConfig = resolveTileConfig(deckId),
            onDismiss = { customizingBuiltInDeck = null },
            onSave = { updated -> onUpdateTileConfig(deckId, updated) },
            onOpenDeckSheet = { openDeckConfig(deckId) }
        )
    }

    if (showFreeformEditorDialog) {
        FreeformDeckEditorDialog(
            initialDeck = editingFreeformDeck,
            onDismiss = {
                showFreeformEditorDialog = false
                editingFreeformDeck = null
            },
            onSave = { saved -> onUpsertFreeformDeck(saved) },
            onDelete = editingFreeformDeck?.let { existing ->
                { onDeleteFreeformDeck(existing.id) }
            }
        )
    }

    if (showWidgetStoreDialog) {
        DockWidgetStoreDialog(
            profileLabel = deckLayoutStyle.label,
            layoutStyle = deckLayoutStyle,
            hiddenDecks = hiddenDecks,
            hiddenFreeformDecks = hiddenFreeformDecks,
            onAddBuiltInDeck = { setDeckVisible(it, true) },
            onRestoreFreeformDeck = { onSetFreeformDeckVisible(it, true) },
            onAddTemplateDeck = { onUpsertFreeformDeck(it) },
            onOpenCustomBuilder = {
                editingFreeformDeck = null
                showFreeformEditorDialog = true
            },
            onDismiss = { showWidgetStoreDialog = false }
        )
    }


    pendingMdnsSave?.let { svc ->
        FriendlyDeviceNameDialog(
            title = stringResource(R.string.dock_save_wireless_target),
            subtitle = "${svc.host}:${svc.port} • ${svc.serviceName}",
            initialName = suggestFriendlyMdnsName(
                service = svc,
                savedProfiles = savedDeviceProfiles,
                bondedBtHosts = bondedBtHosts,
                linkPeers = linkTransportState.discoveredPeers
            ),
            confirmLabel = stringResource(R.string.action_save),
            onDismiss = { pendingMdnsSave = null },
            onConfirm = { name ->
                onImportDiscovered(svc, name)
                pendingMdnsSave = null
            }
        )
    }

    renamingDevice?.let { device ->
        FriendlyDeviceNameDialog(
            title = stringResource(R.string.dock_rename_saved_target),
            subtitle = "${device.host}:${device.adbPort}",
            initialName = device.name,
            confirmLabel = stringResource(R.string.dock_save_name),
            onDismiss = { renamingDevice = null },
            onConfirm = { name ->
                onRenameDevice(device.id, name)
                renamingDevice = null
            }
        )
    }

    val isAnyDockConnected = linkTransportState.isDirectPeerConnected || adbState == AdbConnectionState.CONNECTED

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideDock = maxWidth >= 760.dp
        DockTabAmbientBackground(
            isConnected = isAnyDockConnected,
            heroBannerStyle = heroBannerStyle,
            modifier = Modifier.matchParentSize()
        )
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
        state = lazyListState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("dock_lazy_column"),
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
                linkTransportState.discoveredPeers,
                adbState,
                connectedEndpoint,
                pinnedHeaderDeviceKey
            ) {
                buildDockHeaderDevices(
                    linkDevices = linkDevices,
                    uiState = uiState,
                    linkDeviceState = linkDeviceState,
                    linkTransportState = linkTransportState,
                    adbState = adbState,
                    connectedEndpoint = connectedEndpoint,
                    pinnedHeaderDeviceKey = pinnedHeaderDeviceKey,
                    onOpenHeaderDeviceLink = { openHeaderDeviceLink(it) },
                    onConnectLinkPeer = onConnectLinkPeer,
                    onConnectDirectIp = onConnectDirectIp,
                    onOpenLink = onOpenLink
                )
            }
            val isSearchingAnyDock = isMdnsScanning ||
                linkTransportState.isScanning ||
                linkTransportState.status == TransportLinkStatus.DISCOVERING ||
                hidState.isScanning ||
                scanningRemoteServices.isNotEmpty()
            DockAmbientHeader(
                subtitle = if (adbState == AdbConnectionState.CONNECTED && !connectedEndpoint.isNullOrBlank()) {
                    "ADB · $connectedEndpoint"
                } else {
                    stringResource(R.string.dock_subtitle_default)
                },
                isAdbConnected = adbState == AdbConnectionState.CONNECTED,
                isConnected = isAnyConnected,
                headerDevices = headerDevices,
                pinnedDeviceKey = pinnedHeaderDeviceKey,
                onPinDevice = onPinHeaderDevice,
                localTelemetry = uiState.localDeviceTelemetry,
                onOpenThisDeviceLink = {
                    onSelectLocalDevice()
                    onOpenLink()
                },
                isRefreshingFleetTelemetry = uiState.isRefreshingPeerTelemetry,
                onRefreshFleetTelemetry = onRefreshFleetTelemetry,
                isEditingDecks = isEditingDecks && deckLayoutStyle == DockDeckLayoutStyle.COMPACT_GRID,
                editTitle = stringResource(R.string.dock_edit_grid),
                onDoneEditingDecks = { isEditingDecks = false },
                onOpenSettings = onOpenSettings
            )
        }

        // 0b. Compact "+ Widget Store" & restore strip while editing Touch Grid (never shown in Classic Banners or after Done)
        if (isEditingDecks && deckLayoutStyle == DockDeckLayoutStyle.COMPACT_GRID) {
            item(key = "dock_deck_edit_toolbar") {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    DockGridEditRestoreStrip(
                        hiddenDecks = hiddenDecks,
                        hiddenFreeformDecks = hiddenFreeformDecks,
                        onRestoreDeck = { setDeckVisible(it, true) },
                        onRestoreFreeformDeck = { id -> onSetFreeformDeckVisible(id, true) },
                        onOpenWidgetStore = { showWidgetStoreDialog = true },
                        onAddFreeformDeck = {
                            editingFreeformDeck = null
                            showFreeformEditorDialog = true
                        }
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
            val renderClassicDeck: @Composable (DockDeckId) -> Unit = { deckId ->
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
                        customHeroBannerPath = heroBannerPathForDeck(0),
                        isTv = isTv,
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
                        onExpandDeck = { openDeckConfig(DockDeckId.LINK) },
                        onLongClick = null
                    )

                    DockDeckId.CONTROL -> ControlDeckBanner(
                        activeInputModeId = activeControlInputMode,
                        controlDeckTransportScope = controlDeckTransportScope,
                        onCycleInputMode = onSelectControlInputMode,
                        onOpenControl = onOpenControlMode,
                        heroBannerStyle = heroBannerStyle,
                        customHeroBannerPath = heroBannerPathForDeck(1),
                        isTv = isTv,
                        onExpandDeck = { openDeckConfig(DockDeckId.CONTROL) },
                        onLongClick = null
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
                        customHeroBannerPath = heroBannerPathForDeck(2),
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
                        onExpandDeck = { openDeckConfig(DockDeckId.STREAM) },
                        onLongClick = null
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
                        customHeroBannerPath = heroBannerPathForDeck(3),
                        isTv = isTv,
                        onLongClick = null
                    )

                    DockDeckId.APPS -> AppsDeckBanner(
                        pinnedApps = pinnedRemoteApps,
                        connectedEndpoint = connectedEndpoint,
                        heroBannerStyle = heroBannerStyle,
                        customHeroBannerPath = heroBannerPathForDeck(4),
                        isTv = isTv,
                        onLaunchApp = onLaunchPinnedApp,
                        onExpandDeck = { openDeckConfig(DockDeckId.APPS) },
                        onLongClick = null
                    )
                }
            }

            if (isWideDock) {
                visibleDecks.chunked(2).forEach { pair ->
                    item(key = "dock_deck_row_${pair.joinToString("_") { it.id }}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            pair.forEach { deckId ->
                                Box(modifier = Modifier.weight(1f)) {
                                    renderClassicDeck(deckId)
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                visibleDecks.forEach { deckId ->
                    item(key = "dock_deck_${deckId.id}") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            renderClassicDeck(deckId)
                        }
                    }
                }
            }

            if (isWideDock) {
                visibleFreeformDecks.withIndex().toList().chunked(2).forEach { pair ->
                    item(key = "dock_freeform_row_${pair.joinToString("_") { it.value.id }}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            pair.forEach { (ffIndex, ffDeck) ->
                                Box(modifier = Modifier.weight(1f)) {
                                    FreeformDeckBanner(
                                        deck = ffDeck,
                                        linkDeviceState = linkDeviceState,
                                        adbTelemetry = uiState.deviceTelemetry,
                                        localTelemetry = uiState.localDeviceTelemetry,
                                        streamTelemetry = streamTelemetry,
                                        adbState = adbState,
                                        heroBannerStyle = heroBannerStyle,
                                        customHeroBannerPath = heroBannerPathForDeck(ffIndex % 5),
                                        isTv = isTv,
                                        onExecuteAction = { executeFreeformAction(ffDeck) },
                                        onCycleOption = { onCycleFreeformDeckOption(ffDeck.id) },
                                        onEditDeck = {
                                            editingFreeformDeck = ffDeck
                                            showFreeformEditorDialog = true
                                        },
                                        onLongClick = null,
                                        castReceiverState = castReceiverState
                                    )
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                visibleFreeformDecks.forEachIndexed { ffIndex, ffDeck ->
                    item(key = "dock_freeform_banner_${ffDeck.id}") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            FreeformDeckBanner(
                                deck = ffDeck,
                                linkDeviceState = linkDeviceState,
                                adbTelemetry = uiState.deviceTelemetry,
                                localTelemetry = uiState.localDeviceTelemetry,
                                streamTelemetry = streamTelemetry,
                                adbState = adbState,
                                heroBannerStyle = heroBannerStyle,
                                customHeroBannerPath = heroBannerPathForDeck(ffIndex % 5),
                                isTv = isTv,
                                onExecuteAction = { executeFreeformAction(ffDeck) },
                                onCycleOption = { onCycleFreeformDeckOption(ffDeck.id) },
                                onEditDeck = {
                                    editingFreeformDeck = ffDeck
                                    showFreeformEditorDialog = true
                                },
                                onLongClick = null,
                                castReceiverState = castReceiverState
                            )
                        }
                    }
                }
            }
        } else {
            // Touch Grid layout: Horizontal spans full width; Compact & Vertical tiles pair cleanly 2-up
            val gridEntries = buildList<DockGridEntry> {
                visibleDecks.forEachIndexed { idx, deckId ->
                    add(DockGridEntry.BuiltIn(idx, deckId, resolveTileConfig(deckId)))
                }
                visibleFreeformDecks.forEachIndexed { idx, deck ->
                    add(DockGridEntry.Freeform(idx, deck))
                }
                if (isEditingDecks) {
                    add(DockGridEntry.AddWidget)
                }
            }
            val gridRows = buildList<List<DockGridEntry>> {
                val compactBuffer = mutableListOf<DockGridEntry>()
                gridEntries.forEach { entry ->
                    if (entry.orientation.isFullWidth) {
                        if (compactBuffer.isNotEmpty()) {
                            add(compactBuffer.toList())
                            compactBuffer.clear()
                        }
                        add(listOf(entry))
                    } else {
                        compactBuffer.add(entry)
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
                val rowKey = "dock_grid_row_" + rowEntries.joinToString("_") { it.entryKey }
                item(key = rowKey) {
                    val isPairedRow = rowEntries.size == 2
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .animateContentSize(animationSpec = DockMotion.sizeSpring)
                            .then(if (isPairedRow && !isEditingDecks) Modifier.height(IntrinsicSize.Max) else Modifier),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        rowEntries.forEach { entry ->
                            val tileWeightMod = if (isPairedRow) {
                                Modifier.weight(1f).then(if (!isEditingDecks) Modifier.fillMaxHeight() else Modifier)
                            } else {
                                Modifier.fillMaxWidth()
                            }
                            val tileFillMod = if (isPairedRow && !isEditingDecks) Modifier.fillMaxHeight() else Modifier
                            when (entry) {
                                is DockGridEntry.BuiltIn -> {
                                    val deckId = entry.deckId
                                    val tileConfig = entry.config
                                    EditableDockDeckWrapper(
                                        deckKey = deckId.id,
                                        label = deckId.label,
                                        isEditing = isEditingDecks,
                                        canMoveEarlier = entry.index > 0,
                                        canMoveLater = entry.index < visibleDecks.lastIndex,
                                        orientation = tileConfig.orientation,
                                        onRemove = { setDeckVisible(deckId, false) },
                                        onMoveEarlier = { onMoveDeckOrder(deckId, -1) },
                                        onMoveLater = { onMoveDeckOrder(deckId, 1) },
                                        onCycleOrientation = { onCycleTileOrientation(deckId) },
                                        onConfigure = { customizingBuiltInDeck = deckId },
                                        modifier = tileWeightMod
                                    ) {
                                        when (deckId) {
                                            DockDeckId.LINK -> LinkGridDeckTile(
                                                tileConfig = tileConfig,
                                                linkTransportState = linkTransportState,
                                                linkDeviceState = linkDeviceState,
                                                adbState = adbState,
                                                adbTelemetry = uiState.deviceTelemetry,
                                                localTelemetry = uiState.localDeviceTelemetry,
                                                streamTelemetry = streamTelemetry,
                                                activeDeviceName = activeLinkDevice?.name.orEmpty(),
                                                fallbackBatteryPercent = uiState.deviceTelemetry.batteryLevel.takeIf { it in 0..100 },
                                                fallbackIsCharging = uiState.deviceTelemetry.isCharging,
                                                onOpenLink = { if (!isEditingDecks) onOpenLink() },
                                                onLongClick = { isEditingDecks = true },
                                                onMediaAction = { act -> if (!isEditingDecks) onLinkMediaAction(act) },
                                                onToggleMute = { if (!isEditingDecks) onLinkToggleMute() },
                                                onSetVolume = { v -> if (!isEditingDecks) onLinkSetVolume(v) },
                                                onSetBrightness = { b -> if (!isEditingDecks) onLinkSetBrightness(b) },
                                                onToggleAutoBrightness = { if (!isEditingDecks) onLinkToggleAutoBrightness() },
                                                onToggleQuickSettingById = { id -> if (!isEditingDecks) onLinkToggleQuickSettingById(id) },
                                                onExecuteDeviceAction = { act -> if (!isEditingDecks) executeDeviceAction(act) },
                                                castReceiverState = castReceiverState,
                                                onCastAction = { act -> if (!isEditingDecks) onCastControlAction(act) },
                                                isTv = isTv,
                                                modifier = tileFillMod
                                            )

                                            DockDeckId.CONTROL -> ControlGridDeckTile(
                                                tileConfig = tileConfig,
                                                activeInputModeId = activeControlInputMode,
                                                controlDeckTransportScope = controlDeckTransportScope,
                                                isConnected = adbState == AdbConnectionState.CONNECTED || linkTransportState.isDirectPeerConnected,
                                                linkTransportState = linkTransportState,
                                                linkDeviceState = linkDeviceState,
                                                adbState = adbState,
                                                adbTelemetry = uiState.deviceTelemetry,
                                                localTelemetry = uiState.localDeviceTelemetry,
                                                streamTelemetry = streamTelemetry,
                                                onSelectInputMode = { mode -> if (!isEditingDecks) onSelectControlInputMode(mode) },
                                                onOpenControl = { mode -> if (!isEditingDecks) onOpenControlMode(mode) },
                                                onLongClick = { isEditingDecks = true },
                                                onMediaAction = { act -> if (!isEditingDecks) onLinkMediaAction(act) },
                                                onToggleMute = { if (!isEditingDecks) onLinkToggleMute() },
                                                onSetVolume = { v -> if (!isEditingDecks) onLinkSetVolume(v) },
                                                onSetBrightness = { b -> if (!isEditingDecks) onLinkSetBrightness(b) },
                                                onToggleAutoBrightness = { if (!isEditingDecks) onLinkToggleAutoBrightness() },
                                                onToggleQuickSettingById = { id -> if (!isEditingDecks) onLinkToggleQuickSettingById(id) },
                                                onExecuteDeviceAction = { act -> if (!isEditingDecks) executeDeviceAction(act) },
                                                castReceiverState = castReceiverState,
                                                onCastAction = { act -> if (!isEditingDecks) onCastControlAction(act) },
                                                isTv = isTv,
                                                modifier = tileFillMod
                                            )

                                            DockDeckId.STREAM -> StreamGridDeckTile(
                                                tileConfig = tileConfig,
                                                uiState = uiState,
                                                streamTelemetry = streamTelemetry,
                                                linkTransportState = linkTransportState,
                                                linkDeviceState = linkDeviceState,
                                                adbState = adbState,
                                                localTelemetry = uiState.localDeviceTelemetry,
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
                                                onMediaAction = { act -> if (!isEditingDecks) onLinkMediaAction(act) },
                                                onToggleMute = { if (!isEditingDecks) onLinkToggleMute() },
                                                onSetVolume = { v -> if (!isEditingDecks) onLinkSetVolume(v) },
                                                onSetBrightness = { b -> if (!isEditingDecks) onLinkSetBrightness(b) },
                                                onToggleAutoBrightness = { if (!isEditingDecks) onLinkToggleAutoBrightness() },
                                                onToggleQuickSettingById = { id -> if (!isEditingDecks) onLinkToggleQuickSettingById(id) },
                                                onExecuteDeviceAction = { act -> if (!isEditingDecks) executeDeviceAction(act) },
                                                castReceiverState = castReceiverState,
                                                onCastAction = { act -> if (!isEditingDecks) onCastControlAction(act) },
                                                isTv = isTv,
                                                modifier = tileFillMod
                                            )

                                            DockDeckId.TERMINAL -> TerminalGridDeckTile(
                                                tileConfig = tileConfig,
                                                adbState = adbState,
                                                lastTerminalLine = uiState.adbShellOutput.lastOrNull(),
                                                termuxInstalled = uiState.installedStatus.termuxInstalled,
                                                termuxApps = uiState.installedStatus.termuxApps,
                                                linkTransportState = linkTransportState,
                                                linkDeviceState = linkDeviceState,
                                                adbTelemetry = uiState.deviceTelemetry,
                                                localTelemetry = uiState.localDeviceTelemetry,
                                                streamTelemetry = streamTelemetry,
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
                                                onMediaAction = { act -> if (!isEditingDecks) onLinkMediaAction(act) },
                                                onToggleMute = { if (!isEditingDecks) onLinkToggleMute() },
                                                onSetVolume = { v -> if (!isEditingDecks) onLinkSetVolume(v) },
                                                onSetBrightness = { b -> if (!isEditingDecks) onLinkSetBrightness(b) },
                                                onToggleAutoBrightness = { if (!isEditingDecks) onLinkToggleAutoBrightness() },
                                                onToggleQuickSettingById = { id -> if (!isEditingDecks) onLinkToggleQuickSettingById(id) },
                                                onExecuteDeviceAction = { act -> if (!isEditingDecks) executeDeviceAction(act) },
                                                castReceiverState = castReceiverState,
                                                onCastAction = { act -> if (!isEditingDecks) onCastControlAction(act) },
                                                isTv = isTv,
                                                modifier = tileFillMod
                                            )

                                            DockDeckId.APPS -> AppsGridDeckTile(
                                                tileConfig = tileConfig,
                                                pinnedApps = pinnedRemoteApps,
                                                connectedEndpoint = connectedEndpoint,
                                                linkTransportState = linkTransportState,
                                                linkDeviceState = linkDeviceState,
                                                adbState = adbState,
                                                adbTelemetry = uiState.deviceTelemetry,
                                                localTelemetry = uiState.localDeviceTelemetry,
                                                streamTelemetry = streamTelemetry,
                                                onLaunchApp = { app -> if (!isEditingDecks) onLaunchPinnedApp(app) },
                                                onExpandApps = { if (!isEditingDecks) openDeckConfig(DockDeckId.APPS) },
                                                onLongClick = { isEditingDecks = true },
                                                onMediaAction = { act -> if (!isEditingDecks) onLinkMediaAction(act) },
                                                onToggleMute = { if (!isEditingDecks) onLinkToggleMute() },
                                                onSetVolume = { v -> if (!isEditingDecks) onLinkSetVolume(v) },
                                                onSetBrightness = { b -> if (!isEditingDecks) onLinkSetBrightness(b) },
                                                onToggleAutoBrightness = { if (!isEditingDecks) onLinkToggleAutoBrightness() },
                                                onToggleQuickSettingById = { id -> if (!isEditingDecks) onLinkToggleQuickSettingById(id) },
                                                onExecuteDeviceAction = { act -> if (!isEditingDecks) executeDeviceAction(act) },
                                                castReceiverState = castReceiverState,
                                                onCastAction = { act -> if (!isEditingDecks) onCastControlAction(act) },
                                                isTv = isTv,
                                                modifier = tileFillMod
                                            )
                                        }
                                    }
                                }

                                is DockGridEntry.Freeform -> {
                                    val ffDeck = entry.deck
                                    EditableDockDeckWrapper(
                                        deckKey = "freeform_${ffDeck.id}",
                                        label = ffDeck.title,
                                        isEditing = isEditingDecks,
                                        canMoveEarlier = entry.index > 0,
                                        canMoveLater = entry.index < visibleFreeformDecks.lastIndex,
                                        orientation = ffDeck.orientation,
                                        onRemove = { onSetFreeformDeckVisible(ffDeck.id, false) },
                                        onMoveEarlier = { onMoveFreeformDeck(ffDeck.id, -1) },
                                        onMoveLater = { onMoveFreeformDeck(ffDeck.id, 1) },
                                        onCycleOrientation = { onCycleFreeformDeckOrientation(ffDeck.id) },
                                        onConfigure = {
                                            editingFreeformDeck = ffDeck
                                            showFreeformEditorDialog = true
                                        },
                                        modifier = tileWeightMod
                                    ) {
                                        FreeformGridDeckTile(
                                            deck = ffDeck,
                                            linkTransportState = linkTransportState,
                                            linkDeviceState = linkDeviceState,
                                            adbState = adbState,
                                            adbTelemetry = uiState.deviceTelemetry,
                                            localTelemetry = uiState.localDeviceTelemetry,
                                            streamTelemetry = streamTelemetry,
                                            onExecuteAction = { if (!isEditingDecks) executeFreeformAction(ffDeck) },
                                            onCycleOption = { if (!isEditingDecks) onCycleFreeformDeckOption(ffDeck.id) },
                                            onLongClick = { isEditingDecks = true },
                                            onMediaAction = { act -> if (!isEditingDecks) onLinkMediaAction(act) },
                                            onToggleMute = { if (!isEditingDecks) onLinkToggleMute() },
                                            onSetVolume = { v -> if (!isEditingDecks) onLinkSetVolume(v) },
                                            onSetBrightness = { b -> if (!isEditingDecks) onLinkSetBrightness(b) },
                                            onToggleAutoBrightness = { if (!isEditingDecks) onLinkToggleAutoBrightness() },
                                            onToggleQuickSettingById = { id -> if (!isEditingDecks) onLinkToggleQuickSettingById(id) },
                                            onSelectQuickOptionKey = { key ->
                                                if (!isEditingDecks) {
                                                    val updated = ffDeck.copy(actionKey = key)
                                                    onUpsertFreeformDeck(updated)
                                                    executeFreeformAction(updated)
                                                }
                                            },
                                            onExecuteDeviceAction = { act -> if (!isEditingDecks) executeDeviceAction(act) },
                                            castReceiverState = castReceiverState,
                                            onCastAction = { act -> if (!isEditingDecks) onCastControlAction(act) },
                                            isTv = isTv,
                                            modifier = tileFillMod
                                        )
                                    }
                                }

                                DockGridEntry.AddWidget -> {
                                    DockAddWidgetTileCard(
                                        compactTile = isPairedRow,
                                        onClick = { showWidgetStoreDialog = true },
                                        testTagName = "dock_grid_add_widget_tile",
                                        modifier = tileWeightMod
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (castReceiverState.running || castReceiverState.activeMedia != null) {
            item(key = "dock_cast_live_strip") {
                DockCastLiveStrip(
                    castReceiverState = castReceiverState,
                    onCastAction = onCastControlAction,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        item(key = "dock_use_cases_deck") {
            var lastSelectedUseCasePresetId by rememberSaveable { mutableStateOf<String?>(null) }
            val effectiveActivePresetId = remember(
                lastSelectedUseCasePresetId,
                castReceiverState.running,
                castReceiverState.activeMedia,
                streamTelemetry.isStreaming,
                isWifiAudioActive,
                isWebHubRunning,
                isBuiltInBrowserOpen,
                adbState,
                linkTransportState.isDirectPeerConnected,
                useCaseReadiness.bluetoothHostConnected
            ) {
                val id = lastSelectedUseCasePresetId ?: return@remember null
                val preset = com.example.ui.components.DockUseCasePreset.entries.firstOrNull { it.id == id }
                    ?: return@remember null
                val isActive = when (preset) {
                    com.example.ui.components.DockUseCasePreset.CAST_RECEIVER_TV,
                    com.example.ui.components.DockUseCasePreset.AIRPLAY_MEDIA_SPEAKER,
                    com.example.ui.components.DockUseCasePreset.WIRELESS_PRESENTATION_HUB,
                    com.example.ui.components.DockUseCasePreset.AMBIENT_CAST_KIOSK ->
                        castReceiverState.running || castReceiverState.activeMedia != null
                    com.example.ui.components.DockUseCasePreset.DUAL_DEVICE_CINEMA ->
                        castReceiverState.running || isWifiAudioActive
                    com.example.ui.components.DockUseCasePreset.WEB_CASTER,
                    com.example.ui.components.DockUseCasePreset.HOME_MEDIA_CASTER,
                    com.example.ui.components.DockUseCasePreset.ADB_TV_PUSH ->
                        isBuiltInBrowserOpen || castReceiverState.running
                    com.example.ui.components.DockUseCasePreset.WEB_CASTER_REMOTE ->
                        castReceiverState.running
                    com.example.ui.components.DockUseCasePreset.WEB_BRIDGE_STUDIO ->
                        isWebHubRunning
                    com.example.ui.components.DockUseCasePreset.COUCH_PLAY,
                    com.example.ui.components.DockUseCasePreset.COUCH_LISTEN,
                    com.example.ui.components.DockUseCasePreset.POCKET_REMOTE,
                    com.example.ui.components.DockUseCasePreset.AIR_CINEMA_SUITE,
                    com.example.ui.components.DockUseCasePreset.PRO_STREAM_STUDIO ->
                        isWifiAudioActive || streamTelemetry.isStreaming
                    com.example.ui.components.DockUseCasePreset.SCREEN_MIRROR,
                    com.example.ui.components.DockUseCasePreset.ZERO_SETUP_KVM,
                    com.example.ui.components.DockUseCasePreset.SECOND_SCREEN,
                    com.example.ui.components.DockUseCasePreset.SECOND_SCREEN_DESK,
                    com.example.ui.components.DockUseCasePreset.SILENT_TV,
                    com.example.ui.components.DockUseCasePreset.REMOTE_WEBCAM,
                    com.example.ui.components.DockUseCasePreset.WIRELESS_MIC,
                    com.example.ui.components.DockUseCasePreset.MOBILE_DEV_WORKSTATION,
                    com.example.ui.components.DockUseCasePreset.PC_GAME_HUB,
                    com.example.ui.components.DockUseCasePreset.DESKTOP_HUB,
                    com.example.ui.components.DockUseCasePreset.REMOTE_PC_COMMAND ->
                        streamTelemetry.isStreaming
                    com.example.ui.components.DockUseCasePreset.WIRELESS_KEYBOARD,
                    com.example.ui.components.DockUseCasePreset.WIRELESS_GAMEPAD,
                    com.example.ui.components.DockUseCasePreset.MEDIA_REMOTE,
                    com.example.ui.components.DockUseCasePreset.BEDSIDE_TRACKPAD,
                    com.example.ui.components.DockUseCasePreset.PRESENTER_CLICKER ->
                        adbState == AdbConnectionState.CONNECTED ||
                            linkTransportState.isDirectPeerConnected ||
                            useCaseReadiness.bluetoothHostConnected
                    com.example.ui.components.DockUseCasePreset.WATCH_WRIST_REMOTE ->
                        useCaseReadiness.watchPeerConnected
                    com.example.ui.components.DockUseCasePreset.QUICK_SHARE ->
                        linkTransportState.isDirectPeerConnected || adbState == AdbConnectionState.CONNECTED
                }
                if (isActive) id else null
            }
            com.example.ui.components.UseCasesDeck(
                activePresetId = effectiveActivePresetId,
                readiness = useCaseReadiness,
                onStepAction = onUseCaseStepAction,
                onApplyPreset = { preset ->
                    lastSelectedUseCasePresetId = preset.id
                    onApplyUseCasePreset(preset)
                }
            )
        }

        // 2. Wireless Debugging, Multi-Transport Scanning & Inline Pair / Add IP Deck
        item(key = "dock_devices_section") {
            DockDevicesConnectionCard(
                uiState = uiState,
                savedDevices = savedDevices,
                savedDeviceProfiles = savedDeviceProfiles,
                adbState = adbState,
                connectedEndpoint = connectedEndpoint,
                adbLastError = adbLastError,
                isMdnsScanning = isMdnsScanning,
                discoveredServices = discoveredServices,
                linkTransportState = linkTransportState,
                hidState = hidState,
                discoveredRemoteHosts = discoveredRemoteHosts,
                scanningRemoteServices = scanningRemoteServices,
                devicesPanelExpanded = devicesPanelExpanded,
                devicesPanelMode = devicesPanelMode,
                connectionFilter = connectionFilter,
                connectionFilterName = connectionFilterName,
                inlineAddName = inlineAddName,
                inlineAddHost = inlineAddHost,
                inlineAddAdbPort = inlineAddAdbPort,
                inlineAddScrcpyPort = inlineAddScrcpyPort,
                inlinePairHost = inlinePairHost,
                inlinePairPort = inlinePairPort,
                inlinePairCode = inlinePairCode,
                onSetDevicesPanelExpanded = { devicesPanelExpanded = it },
                onSetDevicesPanelMode = { devicesPanelMode = it },
                onSetConnectionFilterName = { connectionFilterName = it },
                onSetInlineAddName = { inlineAddName = it },
                onSetInlineAddHost = { inlineAddHost = it },
                onSetInlineAddAdbPort = { inlineAddAdbPort = it },
                onSetInlineAddScrcpyPort = { inlineAddScrcpyPort = it },
                onSetInlinePairHost = { inlinePairHost = it },
                onSetInlinePairPort = { inlinePairPort = it },
                onSetInlinePairCode = { inlinePairCode = it },
                onRequestPanelScroll = { devicesPanelScrollNonce += 1 },
                onClearPairingFeedback = onClearPairingFeedback,
                onPairDevice = onPairDevice,
                onAddDevice = onAddDevice,
                onDisconnectAdb = onDisconnectAdb,
                onSearchAllDevices = onSearchAllDevices,
                onStopSearchAllDevices = onStopSearchAllDevices,
                onScanAllRemoteHosts = onScanAllRemoteHosts,
                onSelectDiscoveredRemoteHost = onSelectDiscoveredRemoteHost,
                onConnectLinkPeer = onConnectLinkPeer,
                onSaveDiscoveredPeerAsProfile = onSaveDiscoveredPeerAsProfile,
                onSaveMdnsService = { pendingMdnsSave = it },
                onEnableHid = onEnableHid,
                onMakeHidDiscoverable = onMakeHidDiscoverable,
                onRefreshHidHosts = onRefreshHidHosts,
                onConnectHidHost = onConnectHidHost,
                onDisconnectHidHost = onDisconnectHidHost,
                onScanHidNearby = onScanHidNearby,
                onStopScanHidNearby = onStopScanHidNearby,
                onPairDiscoveredHidHost = onPairDiscoveredHidHost,
                onOpenBtSettings = onOpenBtSettings
            )
        }

        // Unified Saved Devices (Profiles + Telemetry)
        item {
            val dockCardLocalIps = remember(uiState.localDeviceTelemetry?.ipAddress) {
                com.example.ui.LocalDeviceIdentity.resolveLocalIpv4Set(uiState.localDeviceTelemetry?.ipAddress)
            }
            val savedOpenAdbHosts = remember(discoveredServices, savedDevices, savedDeviceProfiles, adbState, connectedEndpoint, dockCardLocalIps) {
                val connectedHost = if (adbState == AdbConnectionState.CONNECTED) {
                    connectedEndpoint?.substringBefore(':')?.trim()?.lowercase().orEmpty()
                } else ""
                val savedHosts = buildSet {
                    savedDevices.forEach { if (it.host.isNotBlank()) add(it.host.lowercase()) }
                    savedDeviceProfiles.forEach {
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
                            host !in dockCardLocalIps
                    }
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
                localTelemetry = uiState.localDeviceTelemetry,
                onSelectLocalDevice = {
                    onSelectLocalDevice()
                    onOpenLink()
                },
                linkTransportState = linkTransportState,
                shareTelemetryEnabled = shareTelemetryEnabled,
                backgroundTelemetryEnabled = backgroundTelemetryEnabled,
                isRefreshingFleetTelemetry = uiState.isRefreshingPeerTelemetry,
                onRefreshFleetTelemetry = onRefreshFleetTelemetry,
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
                onClearSnapshotForKey = onClearSnapshotForKey,
                showDiscoveredPeers = false
            )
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
            onHideAppsDeck = { onSetShowAppsDeck(false) },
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
            pinnedRemoteApps = pinnedRemoteApps,
            onLaunchPinnedApp = onLaunchPinnedApp,
            onStreamPinnedApp = onStreamPinnedApp,
            onRenamePinnedApp = onRenamePinnedApp,
            onUnpinRemoteApp = onUnpinRemoteApp,
            onOpenSettings = onOpenSettings,
            heroBannerStyle = heroBannerStyle,
            customHeroBannerPath = when (expandedDeck) {
                ExpandedDockDeck.LINK -> heroBannerPathForDeck(0)
                ExpandedDockDeck.CONTROL -> heroBannerPathForDeck(1)
                ExpandedDockDeck.STREAM -> heroBannerPathForDeck(2)
                ExpandedDockDeck.TERMINAL, ExpandedDockDeck.TERMINAL_CONSOLE -> heroBannerPathForDeck(3)
                ExpandedDockDeck.APPS -> heroBannerPathForDeck(4)
                ExpandedDockDeck.NONE -> customHeroBannerPath
            },
            onClose = { expandedDeckName = ExpandedDockDeck.NONE.name }
        )
    }
    }
    }
}



