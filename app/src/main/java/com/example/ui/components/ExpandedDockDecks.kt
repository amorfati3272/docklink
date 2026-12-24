package com.example.ui.components

import android.graphics.BitmapFactory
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.link.DeviceLinkState
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.model.AdbConnectionState
import com.example.core.model.CustomDockMode
import com.example.core.model.DeviceRole
import com.example.core.model.PinnedRemoteApp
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
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.Mic
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Videocam
import com.example.ui.theme.MonoTextStyle
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class ExpandedDockDeck {
    NONE,
    STREAM,
    CONTROL,
    LINK,
    TERMINAL,
    TERMINAL_CONSOLE,
    APPS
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
    val keyToIndex = mutableMapOf<String, Int>()
    val connectedPeer = linkTransportState.connectedPeer
    val isAdbConnected = adbState == AdbConnectionState.CONNECTED && !connectedEndpoint.isNullOrBlank()
    val connectedHost = connectedEndpoint?.substringBefore(':').orEmpty()

    fun normalizeKey(raw: String): String =
        raw.trim().substringBefore(':').lowercase()

    fun registerKeys(index: Int, keys: Iterable<String>) {
        keys.forEach { raw ->
            val k = normalizeKey(raw)
            if (k.isNotBlank() && k != "unknown") {
                keyToIndex[k] = index
            }
        }
    }

    fun findExistingIndex(keys: Iterable<String>): Int? {
        keys.forEach { raw ->
            val k = normalizeKey(raw)
            if (k.isNotBlank() && k != "unknown") {
                keyToIndex[k]?.let { return it }
            }
        }
        return null
    }

    fun addOrMerge(
        candidate: LinkDeckDeviceCandidate,
        keys: Iterable<String>
    ) {
        val existingIdx = findExistingIndex(keys)
        if (existingIdx == null) {
            val newIdx = result.size
            result += candidate
            registerKeys(newIdx, keys)
        } else {
            val existing = result[existingIdx]
            val mergedConnected = existing.isConnected || candidate.isConnected
            result[existingIdx] = existing.copy(
                isConnected = mergedConnected,
                transportBadge = if (mergedConnected) "LIVE" else existing.transportBadge,
                supportsAdbWifi = existing.supportsAdbWifi || candidate.supportsAdbWifi,
                supportsBluetooth = existing.supportsBluetooth || candidate.supportsBluetooth,
                supportsTailscale = existing.supportsTailscale || candidate.supportsTailscale,
                supportsNearby = existing.supportsNearby || candidate.supportsNearby,
                supportsWear = existing.supportsWear || candidate.supportsWear,
                profile = existing.profile ?: candidate.profile,
                discoveredPeer = existing.discoveredPeer ?: candidate.discoveredPeer,
                adbTarget = existing.adbTarget ?: candidate.adbTarget
            )
            registerKeys(existingIdx, keys)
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
        val profileKeys = buildList {
            add(profile.adbHost)
            add(profile.tailscaleHost)
            add(profile.btMacAddress)
            add(profile.wearNodeId)
            add(profile.mdnsServiceName)
            add(profile.nearbyName)
            add(resolvedProfileName)
            add(profile.displayName)
            addAll(profile.legacyEndpointKeys)
            matchingPeer?.let {
                add(it.address)
                add(it.name)
            }
        }
        addOrMerge(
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
            keys = profileKeys
        )
    }

    // 2. Live/discovered Link peers merged into existing candidates or appended if new
    (listOfNotNull(connectedPeer) + linkTransportState.discoveredPeers)
        .distinctBy { it.id }
        .forEach { peer ->
            val inferredRole = DeviceRole.infer(
                name = peer.name,
                isWear = peer.transport == LinkTransportType.WEAR_DATA_LAYER
            )
            addOrMerge(
                candidate = LinkDeckDeviceCandidate(
                    id = "peer:${peer.id}",
                    name = peer.name,
                    subtitle = "${peer.transport.shortLabel} · ${peer.address}",
                    role = inferredRole,
                    isConnected = connectedPeer?.id == peer.id,
                    transportBadge = if (connectedPeer?.id == peer.id) "LIVE" else peer.transport.badgeTag,
                    supportsAdbWifi = peer.transport == LinkTransportType.WIFI_MDNS || peer.transport == LinkTransportType.WIRELESS_ADB,
                    supportsBluetooth = peer.transport == LinkTransportType.BT_RFCOMM,
                    supportsTailscale = peer.address.startsWith("100.") || peer.address.contains(".ts.net", ignoreCase = true) || peer.detail.contains("Tailnet", ignoreCase = true),
                    supportsNearby = peer.transport == LinkTransportType.NEARBY,
                    supportsWear = peer.transport == LinkTransportType.WEAR_DATA_LAYER,
                    discoveredPeer = peer
                ),
                keys = listOf(peer.address, peer.name)
            )
        }

    // 3. Saved ADB targets merged into existing candidates or appended if new
    savedDevices.forEach { target ->
        val inferredRole = DeviceRole.infer(name = target.name)
        val isTargetLive = isAdbConnected && target.host.equals(connectedHost, ignoreCase = true)
        addOrMerge(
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
            keys = listOf(target.host, target.name)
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
    onSelectLocalDevice: (() -> Unit)? = null,
    onScanLinkPeers: () -> Unit = {},
    onStopScanLinkPeers: () -> Unit = {},
    onSelectLinkTransport: (LinkTransportType) -> Unit = {},
    onOpenLink: () -> Unit = {},
    onHideStreamDeck: (() -> Unit)? = null,
    onHideControlDeck: (() -> Unit)? = null,
    onHideLinkDeck: (() -> Unit)? = null,
    onHideTerminalDeck: (() -> Unit)? = null,
    onHideAppsDeck: (() -> Unit)? = null,
    onMoveStreamDeckEarlier: (() -> Unit)? = null,
    onMoveStreamDeckLater: (() -> Unit)? = null,
    onMoveControlDeckEarlier: (() -> Unit)? = null,
    onMoveControlDeckLater: (() -> Unit)? = null,
    onMoveLinkDeckEarlier: (() -> Unit)? = null,
    onMoveLinkDeckLater: (() -> Unit)? = null,
    onMoveTerminalDeckEarlier: (() -> Unit)? = null,
    onMoveTerminalDeckLater: (() -> Unit)? = null,
    pinnedRemoteApps: List<PinnedRemoteApp> = emptyList(),
    onLaunchPinnedApp: (PinnedRemoteApp) -> Unit = {},
    onStreamPinnedApp: (PinnedRemoteApp) -> Unit = {},
    onRenamePinnedApp: (PinnedRemoteApp, String) -> Unit = { _, _ -> },
    onUnpinRemoteApp: (PinnedRemoteApp) -> Unit = {},
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    heroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    customHeroBannerPath: String = "",
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = deck != ExpandedDockDeck.NONE, onBack = onClose)

    val customBackdropBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = heroBannerStyle,
        key2 = customHeroBannerPath
    ) {
        value = if (heroBannerStyle == DeckHeroBannerStyle.CUSTOM_IMAGE && customHeroBannerPath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(customHeroBannerPath)
                    if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
                }.getOrNull()
            }
        } else {
            null
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) {
        val defaultRes = when (deck) {
            ExpandedDockDeck.STREAM -> R.drawable.img_dock_hero_banner_1797562393701
            ExpandedDockDeck.CONTROL -> R.drawable.img_deck_control_bg
            ExpandedDockDeck.LINK -> R.drawable.img_deck_link_bg
            ExpandedDockDeck.TERMINAL,
            ExpandedDockDeck.TERMINAL_CONSOLE -> R.drawable.img_deck_terminal_bg
            ExpandedDockDeck.APPS -> R.drawable.img_deck_apps_bg
            ExpandedDockDeck.NONE -> null
        }
        val backdropRes = when (heroBannerStyle) {
            DeckHeroBannerStyle.STUDIO_LINK -> R.drawable.img_deck_link_bg
            DeckHeroBannerStyle.STUDIO_CONTROL -> R.drawable.img_deck_control_bg
            DeckHeroBannerStyle.STUDIO_STREAM -> R.drawable.img_dock_hero_banner_1797562393701
            DeckHeroBannerStyle.STUDIO_TERMINAL -> R.drawable.img_deck_terminal_bg
            DeckHeroBannerStyle.STUDIO_APPS -> R.drawable.img_deck_apps_bg
            DeckHeroBannerStyle.STUDIO_DEFAULT -> defaultRes
            DeckHeroBannerStyle.CUSTOM_IMAGE -> if (customBackdropBitmap == null) defaultRes else null
            DeckHeroBannerStyle.THEME_GRADIENT,
            DeckHeroBannerStyle.MINIMAL -> null
        }
        val bgColor = MaterialTheme.colorScheme.background
        val accentTint = when (deck) {
            ExpandedDockDeck.CONTROL,
            ExpandedDockDeck.APPS -> MaterialTheme.colorScheme.secondaryContainer
            ExpandedDockDeck.TERMINAL,
            ExpandedDockDeck.TERMINAL_CONSOLE -> MaterialTheme.colorScheme.tertiaryContainer
            else -> MaterialTheme.colorScheme.primaryContainer
        }
        Box(modifier = Modifier.fillMaxSize()) {
            val activeCustomBitmap = customBackdropBitmap
            if (heroBannerStyle == DeckHeroBannerStyle.CUSTOM_IMAGE && activeCustomBitmap != null) {
                Image(
                    bitmap = activeCustomBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.28f,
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
            } else if (backdropRes != null) {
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
                onSelectLocalDevice = onSelectLocalDevice,
                onScanPeers = onScanLinkPeers,
                onStopScan = onStopScanLinkPeers,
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

            ExpandedDockDeck.APPS -> ExpandedAppsDeckView(
                pinnedApps = pinnedRemoteApps,
                connectedEndpoint = connectedEndpoint,
                onLaunchApp = onLaunchPinnedApp,
                onStreamApp = onStreamPinnedApp,
                onRenameApp = onRenamePinnedApp,
                onUnpinApp = onUnpinRemoteApp,
                onHideDeck = onHideAppsDeck?.let { hide ->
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
internal fun ExpandedDeckHeader(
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
            eyebrow = stringResource(R.string.deck_stream_eyebrow),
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
                    if (onHideDeck != null) {
                        AssistChip(
                            onClick = onHideDeck,
                            leadingIcon = {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(stringResource(R.string.expanded_deck_remove), maxLines = 1, softWrap = false) },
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
                        text = stringResource(R.string.expanded_deck_adb_modes),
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
                        text = stringResource(R.string.expanded_deck_remote_modes),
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
                        text = stringResource(R.string.expanded_deck_custom_presets),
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
                        Text(stringResource(R.string.expanded_deck_new_preset))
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
                                        Text(stringResource(R.string.expanded_deck_edit))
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
                    Text(stringResource(R.string.expanded_deck_open_stream), fontWeight = FontWeight.Bold)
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
                                        text = stringResource(R.string.expanded_deck_tap_to_run),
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

@Composable
private fun ExpandedAppsDeckView(
    pinnedApps: List<PinnedRemoteApp>,
    connectedEndpoint: String?,
    onLaunchApp: (PinnedRemoteApp) -> Unit,
    onStreamApp: (PinnedRemoteApp) -> Unit,
    onRenameApp: (PinnedRemoteApp, String) -> Unit,
    onUnpinApp: (PinnedRemoteApp) -> Unit,
    onHideDeck: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("expanded_apps_deck_overlay")
    ) {
        ExpandedDeckHeader(
            eyebrow = stringResource(R.string.deck_apps_eyebrow),
            title = stringResource(R.string.expanded_deck_pinned_apps),
            accent = MaterialTheme.colorScheme.secondary,
            trailing = {
                if (onHideDeck != null) {
                    TextButtonOrHideButton(onHideDeck = onHideDeck)
                }
            },
            onClose = onClose
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PinnedRemoteAppsCard(
                    pinnedApps = pinnedApps,
                    connectedEndpoint = connectedEndpoint,
                    onLaunchApp = onLaunchApp,
                    onStreamApp = onStreamApp,
                    onRenameApp = onRenameApp,
                    onUnpinApp = onUnpinApp
                )
            }
        }
    }
}

@Composable
private fun TextButtonOrHideButton(onHideDeck: () -> Unit) {
    OutlinedButton(
        onClick = onHideDeck,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("expanded_apps_hide_btn")
    ) {
        Text(stringResource(R.string.expanded_deck_hide))
    }
}



