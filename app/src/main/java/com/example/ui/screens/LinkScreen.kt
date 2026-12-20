package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.link.AudioOutputRoute
import com.example.core.link.DarkModeState
import com.example.core.link.DeviceLinkState
import com.example.core.link.DndMode
import com.example.core.link.ForcedOrientation
import com.example.core.link.LinkCategory
import com.example.core.link.RingerMode
import com.example.core.link.VolumeStreamType
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.model.AdbConnectionState
import com.example.data.local.TargetDeviceEntity
import com.example.ui.components.MachinedCard
import com.example.ui.components.link.LinkDisplaySection
import com.example.ui.components.link.LinkPowerSystemSection
import com.example.ui.components.link.LinkSoundMediaSection
import com.example.ui.components.link.LinkTransportHeaderCard

@Composable
fun LinkScreen(
    state: DeviceLinkState,
    transportState: LinkTransportState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    activeDeviceName: String?,
    savedDevices: List<TargetDeviceEntity>,
    onCycleTransport: () -> Unit,
    onSelectTransport: (LinkTransportType) -> Unit,
    onScanPeers: () -> Unit,
    onRequestTransportPermissions: () -> Unit,
    onToggleHostServer: (Boolean) -> Unit,
    onConnectPeer: (DiscoveredLinkPeer) -> Unit,
    onConnectManualTailscale: (String, String) -> Unit,
    onConnectDevice: (TargetDeviceEntity) -> Unit,
    onDisconnectLink: () -> Unit,
    onOpenDockTab: () -> Unit,
    onRefreshCategory: (LinkCategory, Boolean) -> Unit,
    // Sound & Media
    onSetVolume: (VolumeStreamType, Int) -> Unit,
    onSetRingerMode: (RingerMode) -> Unit,
    onSetDndMode: (DndMode) -> Unit,
    onMediaAction: (String) -> Unit,
    onSeekMedia: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectMediaApp: (String) -> Unit,
    onSelectAudioOutput: (AudioOutputRoute) -> Unit,
    onOpenAudioOutputSwitcher: () -> Unit,
    onToggleFindDevice: () -> Unit,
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
    modifier: Modifier = Modifier
) {
    var selectedCategoryId by rememberSaveable { mutableStateOf(LinkCategory.SOUND_MEDIA.id) }
    val selectedCategory = LinkCategory.entries.firstOrNull { it.id == selectedCategoryId } ?: LinkCategory.SOUND_MEDIA
    val isConnected = transportState.isDirectPeerConnected || adbState == AdbConnectionState.CONNECTED

    LaunchedEffect(isConnected, transportState.connectedPeer?.id, connectedEndpoint, selectedCategory) {
        if (isConnected) {
            onRefreshCategory(selectedCategory, true)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Multi-Transport Header with Tap-to-Change Transport Box
            item {
                LinkTransportHeaderCard(
                    transportState = transportState,
                    adbState = adbState,
                    connectedEndpoint = connectedEndpoint,
                    activeDeviceName = activeDeviceName,
                    isRefreshing = state.isRefreshing,
                    savedDevices = savedDevices,
                    onCycleTransport = onCycleTransport,
                    onSelectTransport = onSelectTransport,
                    onScanPeers = onScanPeers,
                    onRequestTransportPermissions = onRequestTransportPermissions,
                    onToggleHostServer = onToggleHostServer,
                    onConnectPeer = onConnectPeer,
                    onConnectManualTailscale = onConnectManualTailscale,
                    onConnectAdbDevice = onConnectDevice,
                    onDisconnectLink = onDisconnectLink,
                    onRefresh = { onRefreshCategory(selectedCategory, true) }
                )
            }

            if (!isConnected) {
                item {
                    DisconnectedLinkCard(
                        hasPeersOrSaved = savedDevices.isNotEmpty() || transportState.discoveredPeers.isNotEmpty(),
                        onScanPeers = onScanPeers,
                        onOpenDockTab = onOpenDockTab
                    )
                }
            } else {
                // 3-Segment Category Switcher
                item {
                    LinkCategorySelector(
                        selected = selectedCategory,
                        onSelect = { selectedCategoryId = it.id }
                    )
                }

                // Active Category Controls
                item {
                    AnimatedContent(
                        targetState = selectedCategory,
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
                                onSelectAudioOutput = onSelectAudioOutput,
                                onOpenAudioOutputSwitcher = onOpenAudioOutputSwitcher,
                                onToggleFindDevice = onToggleFindDevice
                            )

                            LinkCategory.DISPLAY -> LinkDisplaySection(
                                state = state.display,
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
                                onSetBatterySaver = onSetBatterySaver,
                                onReboot = onReboot,
                                onShutdown = onShutdown,
                                onLoadManagedApps = onLoadManagedApps,
                                onLaunchApp = onLaunchApp,
                                onForceStopApp = onForceStopApp,
                                onClearAppData = onClearAppData,
                                onToggleAppEnabled = onToggleAppEnabled,
                                onUninstallApp = onUninstallApp,
                                onLoadRunningServices = onLoadRunningServices
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun LinkCategorySelector(
    selected: LinkCategory,
    onSelect: (LinkCategory) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            LinkCategory.entries.forEach { cat ->
                val isSelected = selected == cat
                val icon: ImageVector = when (cat) {
                    LinkCategory.SOUND_MEDIA -> Icons.Filled.GraphicEq
                    LinkCategory.DISPLAY -> Icons.Filled.DisplaySettings
                    LinkCategory.POWER_SYSTEM -> Icons.Filled.Bolt
                }
                val shortLabel = when (cat) {
                    LinkCategory.SOUND_MEDIA -> stringResource(R.string.link_cat_sound)
                    LinkCategory.DISPLAY -> stringResource(R.string.link_cat_display)
                    LinkCategory.POWER_SYSTEM -> stringResource(R.string.link_cat_power)
                }
                Surface(
                    onClick = { onSelect(cat) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("link_category_${cat.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DisconnectedLinkCard(
    hasPeersOrSaved: Boolean,
    onScanPeers: () -> Unit,
    onOpenDockTab: () -> Unit
) {
    MachinedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Link,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = stringResource(R.string.link_disconnected_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (hasPeersOrSaved) stringResource(R.string.link_disconnected_select_hint)
                else stringResource(R.string.link_disconnected_pair_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onScanPeers,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("link_empty_scan_btn")
                ) {
                    Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.link_scan_peers))
                }
                OutlinedButton(
                    onClick = onOpenDockTab,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("link_open_dock_btn")
                ) {
                    Text(stringResource(R.string.link_open_dock_button))
                }
            }
        }
    }
}
