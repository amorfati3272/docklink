package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.integrations.EcosystemLauncher
import com.example.core.link.DeviceLinkState
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.model.AdbConnectionState
import com.example.core.model.CustomDockMode
import com.example.core.model.DeviceRole
import com.example.core.model.DeviceTelemetry
import com.example.core.model.RemoteMode
import com.example.core.model.SavedDeviceProfile
import com.example.core.model.StreamConfig
import com.example.core.terminal.DockTerminalContext
import com.example.data.ControlDeckTransportScope
import com.example.data.DeckHeroBannerStyle
import com.example.data.StreamDeckModeScope
import com.example.data.TermuxDeckModeScope
import com.example.data.local.TargetDeviceEntity
import com.example.ui.DockUiState
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.Keyboard
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.Mic
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.PlayCircle
import com.example.ui.icons.filled.Radar
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Terminal
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Usb
import com.example.ui.icons.filled.Videocam
import com.example.ui.theme.MonoTextStyle

enum class ExpandedDockDeck {
    NONE,
    STREAM,
    CONTROL,
    LINK,
    TERMINAL,
    TERMINAL_CONSOLE
}

data class LinkDeckDeviceCandidate(
    val id: String,
    val name: String,
    val subtitle: String,
    val role: DeviceRole,
    val isConnected: Boolean = false,
    val transportBadge: String = "",
    val supportsAdbWifi: Boolean = false,
    val supportsBluetooth: Boolean = false,
    val supportsTailscale: Boolean = false,
    val supportsNearby: Boolean = false,
    val supportsWear: Boolean = false,
    val profile: SavedDeviceProfile? = null,
    val discoveredPeer: DiscoveredLinkPeer? = null,
    val adbTarget: TargetDeviceEntity? = null
)

fun buildLinkDeckDeviceCandidates(
    linkTransportState: LinkTransportState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    savedDeviceProfiles: List<SavedDeviceProfile>,
    savedDevices: List<TargetDeviceEntity>
): List<LinkDeckDeviceCandidate> {
    val result = mutableListOf<LinkDeckDeviceCandidate>()
    val seenKeys = mutableSetOf<String>()
    val connectedPeer = linkTransportState.connectedPeer
    val isAdbConnected = adbState == AdbConnectionState.CONNECTED && !connectedEndpoint.isNullOrBlank()
    val connectedHost = connectedEndpoint?.substringBefore(':').orEmpty()

    fun addUnique(candidate: LinkDeckDeviceCandidate, dedupeKey: String) {
        if (seenKeys.add(dedupeKey.lowercase())) {
            result += candidate
        }
    }

    // 1. Saved device profiles (carry persisted DeviceRole: Phone, Tablet, PC, TV, Watch, Console)
    savedDeviceProfiles.forEach { profile ->
        val resolvedProfileName = profile.effectiveDisplayName()
        val matchingPeer = (listOfNotNull(connectedPeer) + linkTransportState.discoveredPeers).firstOrNull { peer ->
            (profile.adbHost.isNotBlank() && peer.address.equals(profile.adbHost, ignoreCase = true)) ||
                (profile.tailscaleHost.isNotBlank() && peer.address.equals(profile.tailscaleHost, ignoreCase = true)) ||
                (profile.btMacAddress.isNotBlank() && peer.address.equals(profile.btMacAddress, ignoreCase = true)) ||
                (profile.wearNodeId.isNotBlank() && peer.address.equals(profile.wearNodeId, ignoreCase = true)) ||
                peer.name.equals(resolvedProfileName, ignoreCase = true) ||
                peer.name.equals(profile.displayName, ignoreCase = true)
        }
        val isProfileConnected = (connectedPeer != null && matchingPeer?.id == connectedPeer.id) ||
            (isAdbConnected && (
                (profile.adbHost.isNotBlank() && profile.adbHost.equals(connectedHost, ignoreCase = true)) ||
                    (profile.tailscaleHost.isNotBlank() && profile.tailscaleHost.equals(connectedHost, ignoreCase = true))
                ))
        val badge = when {
            isProfileConnected -> "LIVE"
            matchingPeer != null -> matchingPeer.transport.badgeTag
            profile.adbHost.isNotBlank() -> "ADB"
            profile.tailscaleHost.isNotBlank() -> "TS"
            profile.btMacAddress.isNotBlank() -> "BT"
            profile.wearNodeId.isNotBlank() -> "WEAR"
            else -> profile.role.shortBadge
        }
        val key = profile.adbHost.ifBlank { profile.tailscaleHost.ifBlank { profile.btMacAddress.ifBlank { resolvedProfileName } } }
        addUnique(
            candidate = LinkDeckDeviceCandidate(
                id = "profile:${profile.profileId}",
                name = resolvedProfileName,
                subtitle = profile.identitySummary(),
                role = profile.role,
                isConnected = isProfileConnected,
                transportBadge = badge,
                supportsAdbWifi = profile.adbHost.isNotBlank() || profile.mdnsServiceName.isNotBlank(),
                supportsBluetooth = profile.btMacAddress.isNotBlank(),
                supportsTailscale = profile.tailscaleHost.isNotBlank(),
                supportsNearby = profile.nearbyName.isNotBlank() || matchingPeer?.transport == LinkTransportType.NEARBY,
                supportsWear = profile.wearNodeId.isNotBlank() || profile.role == DeviceRole.WATCH,
                profile = profile,
                discoveredPeer = matchingPeer
            ),
            dedupeKey = key
        )
    }

    // 2. Live/discovered Link peers not already represented by a saved profile
    (listOfNotNull(connectedPeer) + linkTransportState.discoveredPeers)
        .distinctBy { it.id }
        .forEach { peer ->
            val inferredRole = DeviceRole.infer(
                name = peer.name,
                isWear = peer.transport == LinkTransportType.WEAR_DATA_LAYER
            )
            val key = peer.address.ifBlank { peer.name }
            addUnique(
                candidate = LinkDeckDeviceCandidate(
                    id = "peer:${peer.id}",
                    name = peer.name,
                    subtitle = "${peer.transport.shortLabel} · ${peer.address}",
                    role = inferredRole,
                    isConnected = connectedPeer?.id == peer.id,
                    transportBadge = if (connectedPeer?.id == peer.id) "LIVE" else peer.transport.badgeTag,
                    supportsAdbWifi = peer.transport == LinkTransportType.WIFI_MDNS || peer.transport == LinkTransportType.WIRELESS_ADB,
                    supportsBluetooth = peer.transport == LinkTransportType.BT_RFCOMM,
                    supportsTailscale = peer.transport == LinkTransportType.TAILSCALE,
                    supportsNearby = peer.transport == LinkTransportType.NEARBY,
                    supportsWear = peer.transport == LinkTransportType.WEAR_DATA_LAYER,
                    discoveredPeer = peer
                ),
                dedupeKey = key
            )
        }

    // 3. Saved ADB targets not yet in savedDeviceProfiles
    savedDevices.forEach { target ->
        val inferredRole = DeviceRole.infer(name = target.name)
        val isTargetLive = isAdbConnected && target.host.equals(connectedHost, ignoreCase = true)
        addUnique(
            candidate = LinkDeckDeviceCandidate(
                id = "adb:${target.id}",
                name = target.name,
                subtitle = "ADB ${target.host}:${target.adbPort}",
                role = inferredRole,
                isConnected = isTargetLive,
                transportBadge = if (isTargetLive) "LIVE" else "ADB",
                supportsAdbWifi = true,
                supportsTailscale = target.host.startsWith("100."),
                adbTarget = target
            ),
            dedupeKey = target.host.ifBlank { target.name }
        )
    }

    return result.sortedWith(compareByDescending<LinkDeckDeviceCandidate> { it.isConnected })
}

internal fun iconForRemoteMode(mode: RemoteMode): ImageVector = when {
    mode == RemoteMode.GAME_MODE ||
        mode == RemoteMode.MOONLIGHT ||
        mode == RemoteMode.STEAM_REMOTE -> Icons.Filled.SportsEsports
    mode == RemoteMode.VIRTUAL_DISPLAY || mode.isPcRemote -> Icons.Filled.DesktopWindows
    mode == RemoteMode.MIRROR -> Icons.Filled.Cast
    mode == RemoteMode.REMOTE_CAM -> Icons.Filled.Videocam
    else -> Icons.Filled.Mic
}

/**
 * Full-screen expanded Dock Deck overlay that makes Stream Deck, Control Deck,
 * and Terminal Deck spacious, scannable, and immediately actionable.
 */
@Composable
fun ExpandedDockDeckOverlay(
    deck: ExpandedDockDeck,
    uiState: DockUiState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    hiddenModeIds: Set<String>,
    allCustomModes: List<CustomDockMode>,
    activeControlInputMode: String,
    prefillTerminalCommand: String?,
    onConsumePrefillTerminalCommand: () -> Unit,
    onSelectMode: (RemoteMode) -> Unit,
    onSelectCustomMode: (CustomDockMode) -> Unit,
    onEditCustomMode: (CustomDockMode) -> Unit,
    onCreateCustomMode: () -> Unit,
    onLaunchStream: () -> Unit,
    onSelectControlMode: (String) -> Unit,
    onOpenControlMode: (String) -> Unit,
    onRunTerminalCommand: (String) -> Unit,
    onRunTerminalCommandForContext: (DockTerminalContext, String) -> Unit = { _, cmd -> onRunTerminalCommand(cmd) },
    onOpenTermux: () -> Unit,
    onOpenTermuxPackage: (String?) -> Unit = { onOpenTermux() },
    onPickApkForTarget: (() -> Unit)? = null,
    streamDeckModeScope: StreamDeckModeScope = StreamDeckModeScope.ALL,
    onSelectStreamDeckModeScope: (StreamDeckModeScope) -> Unit = {},
    controlDeckTransportScope: ControlDeckTransportScope = ControlDeckTransportScope.ALL,
    onSelectControlDeckTransportScope: (ControlDeckTransportScope) -> Unit = {},
    termuxDeckModeScope: TermuxDeckModeScope = TermuxDeckModeScope.ALL,
    onSelectTermuxDeckModeScope: (TermuxDeckModeScope) -> Unit = {},
    selectedTerminalModeId: String = "embedded",
    onSelectTerminalMode: (String) -> Unit = {},
    activeTerminalContext: DockTerminalContext = DockTerminalContext.DOCK,
    onSelectTerminalContext: (DockTerminalContext) -> Unit = {},
    onLaunchEmbeddedTerminal: () -> Unit = {},
    linkTransportState: LinkTransportState = LinkTransportState(),
    linkDeviceState: DeviceLinkState = DeviceLinkState(),
    linkDevices: List<LinkDeckDeviceCandidate> = emptyList(),
    selectedLinkDeviceId: String? = null,
    onSelectLinkDevice: (LinkDeckDeviceCandidate) -> Unit = {},
    onScanLinkPeers: () -> Unit = {},
    onSelectLinkTransport: (LinkTransportType) -> Unit = {},
    onOpenLink: () -> Unit = {},
    onHideStreamDeck: (() -> Unit)? = null,
    onHideControlDeck: (() -> Unit)? = null,
    onHideLinkDeck: (() -> Unit)? = null,
    onHideTerminalDeck: (() -> Unit)? = null,
    onMoveStreamDeckEarlier: (() -> Unit)? = null,
    onMoveStreamDeckLater: (() -> Unit)? = null,
    onMoveControlDeckEarlier: (() -> Unit)? = null,
    onMoveControlDeckLater: (() -> Unit)? = null,
    onMoveLinkDeckEarlier: (() -> Unit)? = null,
    onMoveLinkDeckLater: (() -> Unit)? = null,
    onMoveTerminalDeckEarlier: (() -> Unit)? = null,
    onMoveTerminalDeckLater: (() -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    heroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = deck != ExpandedDockDeck.NONE, onBack = onClose)

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) {
        val backdropRes = when (heroBannerStyle) {
            DeckHeroBannerStyle.STUDIO_LINK -> R.drawable.img_deck_link_bg
            DeckHeroBannerStyle.STUDIO_CONTROL -> R.drawable.img_deck_control_bg
            DeckHeroBannerStyle.STUDIO_STREAM -> R.drawable.img_dock_hero_banner_1797562393701
            DeckHeroBannerStyle.STUDIO_TERMINAL -> R.drawable.img_deck_terminal_bg
            DeckHeroBannerStyle.STUDIO_DEFAULT -> when (deck) {
                ExpandedDockDeck.STREAM -> R.drawable.img_dock_hero_banner_1797562393701
                ExpandedDockDeck.CONTROL -> R.drawable.img_deck_control_bg
                ExpandedDockDeck.LINK -> R.drawable.img_deck_link_bg
                ExpandedDockDeck.TERMINAL,
                ExpandedDockDeck.TERMINAL_CONSOLE -> R.drawable.img_deck_terminal_bg
                ExpandedDockDeck.NONE -> null
            }
            DeckHeroBannerStyle.THEME_GRADIENT,
            DeckHeroBannerStyle.MINIMAL -> null
        }
        val bgColor = MaterialTheme.colorScheme.background
        val accentTint = when (deck) {
            ExpandedDockDeck.CONTROL -> MaterialTheme.colorScheme.secondaryContainer
            ExpandedDockDeck.TERMINAL,
            ExpandedDockDeck.TERMINAL_CONSOLE -> MaterialTheme.colorScheme.tertiaryContainer
            else -> MaterialTheme.colorScheme.primaryContainer
        }
        Box(modifier = Modifier.fillMaxSize()) {
            if (backdropRes != null) {
                Image(
                    painter = painterResource(id = backdropRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.24f,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    bgColor.copy(alpha = 0.52f),
                                    bgColor.copy(alpha = 0.88f),
                                    bgColor
                                )
                            )
                        )
                )
            } else if (heroBannerStyle == DeckHeroBannerStyle.THEME_GRADIENT) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    accentTint.copy(alpha = 0.42f),
                                    bgColor.copy(alpha = 0.94f),
                                    bgColor
                                )
                            )
                        )
                )
            }
            when (deck) {
            ExpandedDockDeck.STREAM -> ExpandedStreamDeckView(
                uiState = uiState,
                hiddenModeIds = hiddenModeIds,
                allCustomModes = allCustomModes,
                streamDeckModeScope = streamDeckModeScope,
                onSelectStreamDeckModeScope = onSelectStreamDeckModeScope,
                onSelectMode = onSelectMode,
                onSelectCustomMode = onSelectCustomMode,
                onEditCustomMode = onEditCustomMode,
                onCreateCustomMode = onCreateCustomMode,
                onLaunchStream = {
                    onClose()
                    onLaunchStream()
                },
                onOpenSettings = {
                    onClose()
                    onOpenSettings()
                },
                onMoveEarlier = onMoveStreamDeckEarlier,
                onMoveLater = onMoveStreamDeckLater,
                onHideDeck = onHideStreamDeck?.let { hide ->
                    {
                        onClose()
                        hide()
                    }
                },
                onClose = onClose
            )

            ExpandedDockDeck.CONTROL -> ExpandedControlDeckView(
                activeControlInputMode = activeControlInputMode,
                adbState = adbState,
                connectedEndpoint = connectedEndpoint,
                controlDeckTransportScope = controlDeckTransportScope,
                onSelectControlDeckTransportScope = onSelectControlDeckTransportScope,
                onSelectControlMode = onSelectControlMode,
                onOpenControlMode = { modeId ->
                    onClose()
                    onOpenControlMode(modeId)
                },
                onMoveEarlier = onMoveControlDeckEarlier,
                onMoveLater = onMoveControlDeckLater,
                onHideDeck = onHideControlDeck?.let { hide ->
                    {
                        onClose()
                        hide()
                    }
                },
                onClose = onClose
            )

            ExpandedDockDeck.LINK -> ExpandedLinkDeckView(
                linkTransportState = linkTransportState,
                linkDeviceState = linkDeviceState,
                deviceTelemetry = uiState.deviceTelemetry,
                adbState = adbState,
                connectedEndpoint = connectedEndpoint,
                linkDevices = linkDevices,
                selectedLinkDeviceId = selectedLinkDeviceId,
                onSelectDevice = onSelectLinkDevice,
                onScanPeers = onScanLinkPeers,
                onSelectTransport = onSelectLinkTransport,
                onOpenLink = {
                    onClose()
                    onOpenLink()
                },
                onMoveEarlier = onMoveLinkDeckEarlier,
                onMoveLater = onMoveLinkDeckLater,
                onHideDeck = onHideLinkDeck?.let { hide ->
                    {
                        onClose()
                        hide()
                    }
                },
                onClose = onClose
            )

            ExpandedDockDeck.TERMINAL -> ExpandedTerminalDeckView(
                adbState = adbState,
                connectedEndpoint = connectedEndpoint,
                activeTerminalContext = activeTerminalContext,
                onSelectTerminalContext = onSelectTerminalContext,
                onLaunchContextTerminal = { ctx ->
                    onSelectTerminalContext(ctx)
                    onLaunchEmbeddedTerminal()
                },
                onMoveEarlier = onMoveTerminalDeckEarlier,
                onMoveLater = onMoveTerminalDeckLater,
                onHideDeck = onHideTerminalDeck?.let { hide ->
                    {
                        onClose()
                        hide()
                    }
                },
                onClose = onClose
            )

            ExpandedDockDeck.TERMINAL_CONSOLE -> DockTerminalOverlay(
                terminalContext = activeTerminalContext,
                adbState = adbState,
                connectedEndpoint = connectedEndpoint,
                statusSubtitle = if (adbState == AdbConnectionState.CONNECTED && !connectedEndpoint.isNullOrBlank()) {
                    "${activeTerminalContext.title} · $connectedEndpoint"
                } else {
                    activeTerminalContext.title
                },
                terminalLines = uiState.terminalOutputByContext[activeTerminalContext] ?: uiState.adbShellOutput,
                termuxInstalled = uiState.installedStatus.termuxInstalled,
                prefillCommand = prefillTerminalCommand,
                onConsumePrefill = onConsumePrefillTerminalCommand,
                onRunCommand = { cmd -> onRunTerminalCommandForContext(activeTerminalContext, cmd) },
                onOpenTermux = onOpenTermux,
                onPickApkForTarget = onPickApkForTarget,
                onHideDeck = onHideTerminalDeck?.let { hide ->
                    {
                        onClose()
                        hide()
                    }
                },
                onClose = onClose
            )

            ExpandedDockDeck.NONE -> Unit
        }
        }
    }
}

@Composable
private fun ExpandedDeckHeader(
    eyebrow: String,
    title: String,
    accent: Color,
    trailing: @Composable () -> Unit = {},
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            trailing()
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("expanded_deck_close_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close expanded deck"
                )
            }
        }
    }
}

@Composable
private fun ExpandedStreamDeckView(
    uiState: DockUiState,
    hiddenModeIds: Set<String>,
    allCustomModes: List<CustomDockMode>,
    streamDeckModeScope: StreamDeckModeScope,
    onSelectStreamDeckModeScope: (StreamDeckModeScope) -> Unit,
    onSelectMode: (RemoteMode) -> Unit,
    onSelectCustomMode: (CustomDockMode) -> Unit,
    onEditCustomMode: (CustomDockMode) -> Unit,
    onCreateCustomMode: () -> Unit,
    onLaunchStream: () -> Unit,
    onOpenSettings: () -> Unit,
    onMoveEarlier: (() -> Unit)? = null,
    onMoveLater: (() -> Unit)? = null,
    onHideDeck: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    val visibleModes = remember(hiddenModeIds) {
        RemoteMode.entries.filterNot { it.id in hiddenModeIds }
    }
    val androidModes = remember(visibleModes, streamDeckModeScope) {
        if (streamDeckModeScope == StreamDeckModeScope.REMOTE_DESKTOP) emptyList()
        else visibleModes.filter { !it.isPcRemote }
    }
    val pcModes = remember(visibleModes, streamDeckModeScope) {
        if (streamDeckModeScope == StreamDeckModeScope.ADB_MODES) emptyList()
        else visibleModes.filter { it.isPcRemote }
    }
    val scopedCustomModes = remember(allCustomModes, streamDeckModeScope) {
        when (streamDeckModeScope) {
            StreamDeckModeScope.ALL -> allCustomModes
            StreamDeckModeScope.ADB_MODES -> allCustomModes.filter { !RemoteMode.fromId(it.baseModeId).isPcRemote }
            StreamDeckModeScope.REMOTE_DESKTOP -> allCustomModes.filter { RemoteMode.fromId(it.baseModeId).isPcRemote }
        }
    }
    val activeMode = uiState.streamConfig.mode
    val activeCustom = remember(uiState.activeCustomModeId, scopedCustomModes) {
        uiState.activeCustomModeId?.let { id -> scopedCustomModes.firstOrNull { it.id == id } }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ExpandedDeckHeader(
            eyebrow = "STREAM DECK",
            title = activeCustom?.name ?: activeMode.title,
            accent = MaterialTheme.colorScheme.primary,
            trailing = {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("expanded_stream_settings_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.nav_settings)
                    )
                }
            },
            onClose = onClose
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StreamDeckModeScope.entries.forEach { scope ->
                        FilterChip(
                            selected = streamDeckModeScope == scope,
                            onClick = { onSelectStreamDeckModeScope(scope) },
                            label = { Text(scope.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_stream_scope_${scope.id}")
                        )
                    }
                    if (onMoveEarlier != null) {
                        AssistChip(
                            onClick = onMoveEarlier,
                            leadingIcon = {
                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Move Up", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_stream_move_up_btn")
                        )
                    }
                    if (onMoveLater != null) {
                        AssistChip(
                            onClick = onMoveLater,
                            leadingIcon = {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Move Down", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_stream_move_down_btn")
                        )
                    }
                    if (onHideDeck != null) {
                        AssistChip(
                            onClick = onHideDeck,
                            leadingIcon = {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Remove Deck", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_stream_hide_deck_btn")
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TelemetryPill(
                        label = "${uiState.streamConfig.width}×${uiState.streamConfig.height}",
                        dotColor = MaterialTheme.colorScheme.primary
                    )
                    TelemetryPill(
                        label = StreamConfig.formatFpsLabel(uiState.streamConfig.maxFps),
                        dotColor = MaterialTheme.colorScheme.secondary
                    )
                    TelemetryPill(
                        label = StreamConfig.formatBitrateLabel(uiState.streamConfig.bitrateMbps),
                        dotColor = MaterialTheme.colorScheme.tertiary
                    )
                    TelemetryPill(
                        label = uiState.streamConfig.videoCodec.label,
                        dotColor = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (androidModes.isNotEmpty()) {
                item {
                    Text(
                        text = "ADB MODES",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                item {
                    ModeTileGrid(
                        modes = androidModes,
                        selectedMode = if (activeCustom == null) activeMode else null,
                        onSelectMode = onSelectMode,
                        onQuickLaunch = { mode ->
                            onSelectMode(mode)
                            onLaunchStream()
                        }
                    )
                }
            }

            if (pcModes.isNotEmpty()) {
                item {
                    Text(
                        text = "REMOTE DESKTOP MODES",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                item {
                    ModeTileGrid(
                        modes = pcModes,
                        selectedMode = if (activeCustom == null) activeMode else null,
                        onSelectMode = onSelectMode,
                        onQuickLaunch = { mode ->
                            onSelectMode(mode)
                            onLaunchStream()
                        }
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CUSTOM PRESETS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    OutlinedButton(
                        onClick = onCreateCustomMode,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("expanded_stream_new_custom_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Preset")
                    }
                }
            }

            if (scopedCustomModes.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        scopedCustomModes.forEach { custom ->
                            val selected = uiState.activeCustomModeId == custom.id
                            Surface(
                                onClick = { onSelectCustomMode(custom) },
                                shape = MaterialTheme.shapes.medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .testTag("expanded_custom_mode_${custom.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (custom.usesEmoji) {
                                        Text(custom.emoji, style = MaterialTheme.typography.titleMedium)
                                    } else {
                                        Icon(
                                            imageVector = resolveCustomModeIcon(custom.iconKey),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(custom.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(custom.summaryLabel(), style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    FilledTonalButton(
                                        onClick = { onEditCustomMode(custom) },
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Edit")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sticky Launch Footer
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeCustom?.name ?: activeMode.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeCustom?.summaryLabel() ?: activeMode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onLaunchStream,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("expanded_stream_launch_btn")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Open Stream", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ModeTileGrid(
    modes: List<RemoteMode>,
    selectedMode: RemoteMode?,
    onSelectMode: (RemoteMode) -> Unit,
    onQuickLaunch: (RemoteMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        modes.chunked(2).forEach { rowModes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowModes.forEach { mode ->
                    val selected = mode == selectedMode
                    Surface(
                        onClick = {
                            if (selected) onQuickLaunch(mode) else onSelectMode(mode)
                        },
                        shape = MaterialTheme.shapes.large,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 84.dp)
                            .testTag("expanded_mode_tile_${mode.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = iconForRemoteMode(mode),
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                if (selected) {
                                    Text(
                                        text = "TAP TO RUN",
                                        style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = mode.shortLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = mode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (rowModes.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private data class ExpandedControlTile(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val icon: ImageVector
)

private val CONTROL_DECK_TILES = listOf(
    ExpandedControlTile("mouse", "Mouse & Air Pointer", "Multi-touch trackpad, pinch zoom, scroll & tilt air mouse", "BT / ADB / RS", Icons.Filled.Mouse),
    ExpandedControlTile("gamepad", "Virtual Controller", "Xbox / PlayStation / Switch gamepad, gyro aim & combo macros", "BT / RS / DSU", Icons.Filled.SportsEsports),
    ExpandedControlTile("keyboard", "Wireless Keyboard", "Live typing, OS modifier bar & clipboard paste deck", "BT / ADB / RS", Icons.Filled.Keyboard),
    ExpandedControlTile("media", "Media & TV D-Pad", "Play/pause, volume, track skip & Android TV D-pad", "HID / ADB / RS", Icons.Filled.PlayCircle),
    ExpandedControlTile("passthrough", "Share Connected Input", "Forward physical USB or Bluetooth mouse/keyboard/gamepad via UHID", "ADB UHID", Icons.Filled.Usb)
)

@Composable
private fun ExpandedControlDeckView(
    activeControlInputMode: String,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    controlDeckTransportScope: ControlDeckTransportScope,
    onSelectControlDeckTransportScope: (ControlDeckTransportScope) -> Unit,
    onSelectControlMode: (String) -> Unit,
    onOpenControlMode: (String) -> Unit,
    onMoveEarlier: (() -> Unit)? = null,
    onMoveLater: (() -> Unit)? = null,
    onHideDeck: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    val visibleTiles = remember(controlDeckTransportScope) {
        when (controlDeckTransportScope) {
            ControlDeckTransportScope.ALL -> CONTROL_DECK_TILES
            ControlDeckTransportScope.ADB_CONTROL -> CONTROL_DECK_TILES.filter { it.id != "gamepad" }
            ControlDeckTransportScope.BT_CONTROL -> CONTROL_DECK_TILES.filter { it.id != "passthrough" }
            ControlDeckTransportScope.MOONLIGHT_CONTROL -> CONTROL_DECK_TILES.filter { it.id != "passthrough" }
        }
    }

    val normalizedActive = remember(activeControlInputMode, visibleTiles) {
        val base = when (activeControlInputMode) {
            "trackpad", "air_mouse" -> "mouse"
            else -> activeControlInputMode
        }
        if (visibleTiles.any { it.id == base }) base else visibleTiles.firstOrNull()?.id.orEmpty()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ExpandedDeckHeader(
            eyebrow = "CONTROL DECK",
            title = "Choose Input Surface",
            accent = MaterialTheme.colorScheme.secondary,
            trailing = {
                TelemetryPill(
                    label = controlDeckTransportScope.shortBadge,
                    dotColor = MaterialTheme.colorScheme.secondary
                )
            },
            onClose = onClose
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ControlDeckTransportScope.entries.forEach { scope ->
                        FilterChip(
                            selected = controlDeckTransportScope == scope,
                            onClick = { onSelectControlDeckTransportScope(scope) },
                            label = { Text(scope.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_control_scope_${scope.id}")
                        )
                    }
                    if (onMoveEarlier != null) {
                        AssistChip(
                            onClick = onMoveEarlier,
                            leadingIcon = {
                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Move Up", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_control_move_up_btn")
                        )
                    }
                    if (onMoveLater != null) {
                        AssistChip(
                            onClick = onMoveLater,
                            leadingIcon = {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Move Down", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_control_move_down_btn")
                        )
                    }
                    if (onHideDeck != null) {
                        AssistChip(
                            onClick = onHideDeck,
                            leadingIcon = {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Remove Deck", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_control_hide_deck_btn")
                        )
                    }
                }
            }
            if ((controlDeckTransportScope == ControlDeckTransportScope.ALL || controlDeckTransportScope == ControlDeckTransportScope.ADB_CONTROL) &&
                !connectedEndpoint.isNullOrBlank()
            ) {
                item {
                    Text(
                        text = "Active Wireless ADB target: $connectedEndpoint",
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            visibleTiles.forEach { tile ->
                item(key = tile.id) {
                    val selected = tile.id == normalizedActive
                    Surface(
                        onClick = {
                            onSelectControlMode(tile.id)
                            onOpenControlMode(tile.id)
                        },
                        shape = MaterialTheme.shapes.large,
                        color = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 84.dp)
                            .testTag("expanded_control_tile_${tile.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = tile.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = tile.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tile.badge,
                                        style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Text(
                                    text = tile.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.TouchApp,
                                contentDescription = "Open ${tile.title}",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandedLinkDeckView(
    linkTransportState: LinkTransportState,
    linkDeviceState: DeviceLinkState,
    deviceTelemetry: DeviceTelemetry,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    linkDevices: List<LinkDeckDeviceCandidate>,
    selectedLinkDeviceId: String?,
    onSelectDevice: (LinkDeckDeviceCandidate) -> Unit,
    onScanPeers: () -> Unit,
    onSelectTransport: (LinkTransportType) -> Unit,
    onOpenLink: () -> Unit,
    onMoveEarlier: (() -> Unit)? = null,
    onMoveLater: (() -> Unit)? = null,
    onHideDeck: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    var scopeFilter by rememberSaveable { mutableStateOf("all") }
    val isConnected = linkTransportState.isDirectPeerConnected || adbState == AdbConnectionState.CONNECTED
    val activeDevice = remember(linkDevices, selectedLinkDeviceId) {
        linkDevices.firstOrNull { it.id == selectedLinkDeviceId }
            ?: linkDevices.firstOrNull { it.isConnected }
            ?: linkDevices.firstOrNull()
    }
    val filteredDevices = remember(linkDevices, scopeFilter) {
        when (scopeFilter) {
            "all", LinkTransportType.AUTO.id -> linkDevices
            LinkTransportType.DOCKLINK.id -> linkDevices.filter { it.profile?.isDockLinkPeer == true || it.isConnected }
            LinkTransportType.WIFI_MDNS.id, LinkTransportType.WIRELESS_ADB.id -> linkDevices.filter { it.supportsAdbWifi || it.isConnected }
            LinkTransportType.BT_RFCOMM.id -> linkDevices.filter { it.supportsBluetooth || it.isConnected }
            LinkTransportType.TAILSCALE.id -> linkDevices.filter { it.supportsTailscale || it.isConnected }
            LinkTransportType.NEARBY.id -> linkDevices.filter { it.supportsNearby || it.isConnected }
            LinkTransportType.WEAR_DATA_LAYER.id -> linkDevices.filter { it.supportsWear || it.role == DeviceRole.WATCH }
            else -> linkDevices
        }
    }
    val headerTitle = activeDevice?.name
        ?: linkTransportState.connectedPeer?.name
        ?: connectedEndpoint?.takeIf { adbState == AdbConnectionState.CONNECTED }
        ?: "Link Devices"

    Column(modifier = Modifier.fillMaxSize()) {
        ExpandedDeckHeader(
            eyebrow = "LINK DECK",
            title = headerTitle,
            accent = MaterialTheme.colorScheme.primary,
            trailing = {
                TelemetryPill(
                    label = if (isConnected) "LINK LIVE" else linkTransportState.selectedTransport.badgeTag,
                    dotColor = if (isConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                )
            },
            onClose = onClose
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top chip toggles (All Modes + Link Transports + Scan + Remove Deck) at native chip size
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = scopeFilter == "all",
                        onClick = { scopeFilter = "all" },
                        label = { Text("All Modes", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("expanded_link_scope_all")
                    )
                    LinkTransportType.cycleOrder.forEach { transport ->
                        FilterChip(
                            selected = scopeFilter == transport.id,
                            onClick = {
                                scopeFilter = transport.id
                                onSelectTransport(transport)
                            },
                            label = { Text(transport.shortLabel, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_link_transport_chip_${transport.id}")
                        )
                    }
                    AssistChip(
                        onClick = onScanPeers,
                        leadingIcon = {
                            Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(
                                text = if (linkTransportState.isScanning) "Scanning..." else "Scan",
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("expanded_link_scan_btn")
                    )
                    if (onMoveEarlier != null) {
                        AssistChip(
                            onClick = onMoveEarlier,
                            leadingIcon = {
                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Move Up", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_link_move_up_btn")
                        )
                    }
                    if (onMoveLater != null) {
                        AssistChip(
                            onClick = onMoveLater,
                            leadingIcon = {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Move Down", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_link_move_down_btn")
                        )
                    }
                    if (onHideDeck != null) {
                        AssistChip(
                            onClick = onHideDeck,
                            leadingIcon = {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Remove Deck", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_link_hide_deck_btn")
                        )
                    }
                }
            }

            if (isConnected) {
                item {
                    val connectedBattery = linkDeviceState.powerSystem.batteryPercent.takeIf { it >= 0 }
                        ?: deviceTelemetry.batteryLevel.takeIf { it >= 0 }
                    val connectedRes = linkDeviceState.display.effectiveResolution
                        .takeIf { it.isNotBlank() && it != "Unknown" }
                        ?: deviceTelemetry.resolution.takeIf { it.isNotBlank() && it != "-" }
                    val transportLine = when {
                        linkTransportState.connectedPeer != null ->
                            "${linkTransportState.connectedPeer.transport.title} · ${linkTransportState.connectedPeer.address}"
                        adbState == AdbConnectionState.CONNECTED && !connectedEndpoint.isNullOrBlank() ->
                            "Wireless ADB · $connectedEndpoint"
                        else -> linkTransportState.selectedTransport.title
                    }
                    val detailLine = buildList {
                        activeDevice?.role?.label?.let { add(it) }
                        deviceTelemetry.model.takeIf { it.isNotBlank() && !it.equals("Unknown", true) }?.let { add(it) }
                        connectedBattery?.let { add("Battery $it%") }
                        deviceTelemetry.androidVersion.takeIf { it.isNotBlank() && it != "-" }?.let { add("Android $it") }
                        connectedRes?.let { add(it) }
                    }.joinToString(" · ")
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expanded_link_connected_info_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "CONNECTED DEVICE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = headerTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = transportLine,
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (detailLine.isNotBlank()) {
                                Text(
                                    text = detailLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "LINKED & DISCOVERED DEVICES",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (filteredDevices.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "No matching devices yet",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Tap Scan above or pair a Wireless ADB target on Dock to switch phones, tablets, PCs, TVs, and watches here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                filteredDevices.forEach { device ->
                    item(key = device.id) {
                        val selected = activeDevice?.id == device.id
                        Surface(
                            onClick = { onSelectDevice(device) },
                            shape = MaterialTheme.shapes.large,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            border = BorderStroke(
                                width = if (selected || device.isConnected) 1.5.dp else 1.dp,
                                color = when {
                                    device.isConnected -> MaterialTheme.colorScheme.secondary
                                    selected -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 76.dp)
                                .testTag("expanded_link_device_${device.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (device.isConnected) {
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = device.role.iconVector(),
                                            contentDescription = device.role.label,
                                            tint = if (device.isConnected) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = device.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Text(
                                            text = device.transportBadge.ifBlank { device.role.shortBadge },
                                            style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                            color = if (device.isConnected) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            }
                                        )
                                    }
                                    Text(
                                        text = "${device.role.label} · ${device.subtitle}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = (activeDevice?.role ?: DeviceRole.OTHER).iconVector(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeDevice?.name ?: linkTransportState.selectedTransport.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isConnected) "Connected · ${linkTransportState.selectedTransport.shortLabel}" else "Open Link tab to control target device",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onOpenLink,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("expanded_link_open_btn")
                ) {
                    Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Open Link", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private data class ExpandedTerminalContextOption(
    val context: DockTerminalContext,
    val title: String,
    val subtitle: String,
    val badge: String,
    val icon: ImageVector
)

@Composable
private fun ExpandedTerminalDeckView(
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    activeTerminalContext: DockTerminalContext,
    onSelectTerminalContext: (DockTerminalContext) -> Unit,
    onLaunchContextTerminal: (DockTerminalContext) -> Unit,
    onMoveEarlier: (() -> Unit)? = null,
    onMoveLater: (() -> Unit)? = null,
    onHideDeck: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    val isAdbLive = adbState == AdbConnectionState.CONNECTED
    var scopeContextFilter by rememberSaveable { mutableStateOf<String>("all") }

    val allOptions = remember(isAdbLive, connectedEndpoint) {
        listOf(
            ExpandedTerminalContextOption(
                context = DockTerminalContext.DOCK,
                title = "Terminal",
                subtitle = if (isAdbLive && !connectedEndpoint.isNullOrBlank()) {
                    "Dock, packages & live wireless ADB shell ($connectedEndpoint)"
                } else {
                    "Dock, mode packages & wireless ADB shell"
                },
                badge = if (isAdbLive) "ADB LIVE" else "DOCK",
                icon = Icons.Filled.Terminal
            ),
            ExpandedTerminalContextOption(
                context = DockTerminalContext.LINK,
                title = "Link Terminal",
                subtitle = "Device Link status, remote audio, display & target diagnostics",
                badge = "LINK",
                icon = Icons.Filled.Link
            ),
            ExpandedTerminalContextOption(
                context = DockTerminalContext.CONTROL,
                title = "Control Terminal",
                subtitle = "BT HID controller status, media keys & remote input commands",
                badge = "CONTROL",
                icon = Icons.Filled.SportsEsports
            ),
            ExpandedTerminalContextOption(
                context = DockTerminalContext.STREAM,
                title = "Stream Terminal",
                subtitle = "Stream pipeline, codecs, frame rate & remote desktop CLI",
                badge = "STREAM",
                icon = Icons.Filled.Cast
            )
        )
    }

    val visibleOptions = remember(allOptions, scopeContextFilter) {
        if (scopeContextFilter == "all") {
            allOptions
        } else {
            allOptions.filter { it.context.id == scopeContextFilter }.ifEmpty { allOptions }
        }
    }

    val activeOption = remember(visibleOptions, allOptions, activeTerminalContext) {
        visibleOptions.firstOrNull { it.context == activeTerminalContext }
            ?: allOptions.firstOrNull { it.context == activeTerminalContext }
            ?: visibleOptions.first()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ExpandedDeckHeader(
            eyebrow = "TERMINAL DECK",
            title = activeOption.title,
            accent = MaterialTheme.colorScheme.tertiary,
            trailing = {
                TelemetryPill(
                    label = activeOption.badge,
                    dotColor = if (isAdbLive && activeOption.context == DockTerminalContext.DOCK) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.tertiary
                    }
                )
            },
            onClose = onClose
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = scopeContextFilter == "all",
                        onClick = { scopeContextFilter = "all" },
                        label = { Text("All Modes", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("expanded_terminal_scope_all")
                    )
                    allOptions.forEach { opt ->
                        FilterChip(
                            selected = scopeContextFilter == opt.context.id,
                            onClick = {
                                scopeContextFilter = opt.context.id
                                onSelectTerminalContext(opt.context)
                            },
                            label = { Text(opt.title, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_terminal_scope_${opt.context.id}")
                        )
                    }
                    if (onMoveEarlier != null) {
                        AssistChip(
                            onClick = onMoveEarlier,
                            leadingIcon = {
                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Move Up", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_terminal_move_up_btn")
                        )
                    }
                    if (onMoveLater != null) {
                        AssistChip(
                            onClick = onMoveLater,
                            leadingIcon = {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Move Down", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_terminal_move_down_btn")
                        )
                    }
                    if (onHideDeck != null) {
                        AssistChip(
                            onClick = onHideDeck,
                            leadingIcon = {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Remove Deck", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("expanded_terminal_hide_deck_btn")
                        )
                    }
                }
            }

            item {
                Text(
                    text = "CHOOSE TERMINAL",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            visibleOptions.forEach { option ->
                item(key = option.context.id) {
                    val selected = option.context == activeOption.context
                    Surface(
                        onClick = {
                            if (selected) {
                                onLaunchContextTerminal(option.context)
                            } else {
                                onSelectTerminalContext(option.context)
                            }
                        },
                        shape = MaterialTheme.shapes.large,
                        color = if (selected) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 82.dp)
                            .testTag("expanded_terminal_context_${option.context.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = option.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = option.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Text(
                                        text = if (selected) "TAP TO OPEN" else option.badge,
                                        style = MonoTextStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                        color = MaterialTheme.colorScheme.tertiary,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeOption.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeOption.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = { onLaunchContextTerminal(activeOption.context) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("expanded_terminal_open_btn")
                ) {
                    Icon(
                        imageVector = activeOption.icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Open ${activeOption.title}", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}


