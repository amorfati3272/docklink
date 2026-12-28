package com.example

import android.view.MotionEvent
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.core.hid.BluetoothHidState
import com.example.core.link.DeviceLinkState
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.PendingNearbyConnection
import com.example.core.model.AdbConnectionState
import com.example.core.model.StreamTelemetry
import com.example.core.power.PowerBudgetState
import com.example.core.tailnet.EmbeddedTailnetState
import com.example.core.wireguard.EmbeddedWireGuardState
import com.example.data.DockSettings
import com.example.data.local.TargetDeviceEntity
import com.example.ui.BuiltInBrowserSession
import com.example.ui.DockUiState
import com.example.ui.DockViewModel
import com.example.ui.HomeServerUiState
import com.example.ui.PendingTelemetryPermissionPrompt
import com.example.ui.components.BrowserBookmark
import com.example.ui.components.BuiltInWebBrowserOverlay
import com.example.ui.icons.filled.Security
import com.example.ui.wear.WearRemoteScreen

@Composable
internal fun PendingNearbyConnectionDialog(
    pendingNearbyConnection: PendingNearbyConnection?,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    pendingNearbyConnection?.let { pending ->
        AlertDialog(
            onDismissRequest = onReject,
            icon = {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text(stringResource(R.string.link_incoming_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.link_incoming_body,
                        pending.endpointName,
                        pending.authDigits
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = onAccept,
                    modifier = Modifier.testTag("nearby_accept_button")
                ) {
                    Text(stringResource(R.string.link_incoming_accept))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onReject,
                    modifier = Modifier.testTag("nearby_reject_button")
                ) {
                    Text(stringResource(R.string.link_incoming_reject))
                }
            }
        )
    }
}

@Composable
internal fun PendingTelemetryPermissionDialog(
    prompt: PendingTelemetryPermissionPrompt?,
    onResolve: (Boolean) -> Unit
) {
    prompt?.let { item ->
        AlertDialog(
            onDismissRequest = { onResolve(false) },
            title = { Text("Share Telemetry with ${item.displayName}?") },
            text = {
                Text(
                    "Allow DockLink to collect and share small status telemetry " +
                        "(battery, Wi-Fi, temperature, and RAM) for ${item.displayName}. " +
                        "You can change this anytime in Devices."
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { onResolve(false) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("telemetry_prompt_deny")
                ) {
                    Text("Don't allow")
                }
            },
            confirmButton = {
                Button(
                    onClick = { onResolve(true) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("telemetry_prompt_allow")
                ) {
                    Text("Allow")
                }
            }
        )
    }
}

@Composable
internal fun WearRemoteHost(
    viewModel: DockViewModel,
    uiState: DockUiState,
    settings: DockSettings,
    adbState: AdbConnectionState,
    streamTelemetry: StreamTelemetry,
    hidState: BluetoothHidState,
    deviceLinkState: DeviceLinkState,
    linkTransportState: LinkTransportState,
    homeServerState: HomeServerUiState,
    savedDevices: List<TargetDeviceEntity>,
    powerBudgetState: PowerBudgetState,
    isPreviewMode: Boolean,
    initialMouseSurface: String? = null,
    onEnableHid: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onExitPreview: () -> Unit = {}
) {
    WearRemoteScreen(
        uiState = uiState,
        settings = settings,
        adbState = adbState,
        streamTelemetry = streamTelemetry,
        hidState = hidState,
        isPreviewMode = isPreviewMode,
        onEnableHid = onEnableHid,
        onMakeDiscoverable = onMakeDiscoverable,
        onConnectHidHost = viewModel::connectBluetoothHost,
        onDisconnectHid = viewModel::disconnectBluetoothHost,
        onHidMouseMove = viewModel::sendHidMouseMove,
        onSetHidMouseButton = viewModel::setHidMouseButton,
        onHidMouseClick = viewModel::sendHidMouseClick,
        onHidConsumerKey = viewModel::sendHidConsumerKey,
        onHidKeyTap = viewModel::sendHidKeyTap,
        initialMouseSurface = initialMouseSurface,
        onSelectLocalMode = viewModel::selectRemoteMode,
        onStartLocalStream = viewModel::startStreamSession,
        onStopLocalStream = viewModel::stopStreamSession,
        onSendLocalKey = viewModel::sendRemoteKey,
        onSendLocalTap = { x, y ->
            viewModel.sendRemoteTouch(MotionEvent.ACTION_DOWN, x, y)
            viewModel.sendRemoteTouch(MotionEvent.ACTION_UP, x, y)
        },
        onLaunchLocalShortcut = viewModel::launchShortcutBySlug,
        onSaveWatchHubEndpoint = viewModel::saveWatchHubEndpoint,
        onApplyWatchSync = viewModel::applyWatchSync,
        onExitPreview = onExitPreview,
        deviceLinkState = deviceLinkState,
        linkTransportState = linkTransportState,
        onAutoConnectLink = {
            val tsPeers = homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
            viewModel.deviceLink.triggerAutoConnectIfIdle(savedDevices, tsPeers)
        },
        onConnectLinkPeer = viewModel.deviceLink::connectPeer,
        onRefreshAllLink = viewModel.deviceLink::refreshAll,
        onSetLinkVolume = viewModel.deviceLink::setVolume,
        onSetLinkRingerMode = viewModel.deviceLink::setRingerMode,
        onSetLinkDndMode = viewModel.deviceLink::setDndMode,
        onLinkMediaAction = viewModel.deviceLink::sendMediaAction,
        onToggleLinkFindDevice = viewModel.deviceLink::toggleFindDeviceRinging,
        onSetLinkBrightness = viewModel.deviceLink::setBrightness,
        onSetLinkAutoBrightness = viewModel.deviceLink::setAutoBrightness,
        onSetLinkDarkMode = viewModel.deviceLink::setDarkMode,
        onSetLinkNightLight = viewModel.deviceLink::setNightLight,
        onSetLinkAutoRotation = viewModel.deviceLink::setAutoRotation,
        onSetLinkExtraDim = { enabled -> viewModel.deviceLink.setExtraDim(enabled, null) },
        onSetLinkKeepScreenAwake = viewModel.deviceLink::setKeepScreenAwake,
        onSetLinkScreenAwake = viewModel.deviceLink::setScreenAwake,
        onSetLinkAod = viewModel.deviceLink::setAlwaysOnDisplay,
        onSetLinkBatterySaver = viewModel.deviceLink::setBatterySaver,
        onSetAutoConnectLink = viewModel.deviceLink::setAutoConnectEnabled,
        onToggleLinkHostServer = viewModel.deviceLink::setHostServerEnabled,
        onSelectLinkTransport = { type ->
            val tsPeers = homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
            viewModel.deviceLink.selectTransport(type)
            viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
        },
        onScanLinkPeers = {
            val tsPeers = homeServerState.homeSnapshot?.peers.orEmpty().map { it.ip to it.name }
            viewModel.deviceLink.scanPeers(savedDevices, tsPeers)
        },
        onStopScanLinkPeers = viewModel.deviceLink::stopScan,
        onDisconnectLinkPeer = viewModel.deviceLink::disconnectDirectPeer,
        onSetWearShowClockHeader = viewModel::setWearShowClockHeader,
        onSetAutoReconnectHid = viewModel::setAutoReconnectHidOnResume,
        onSetKeepScreenOn = viewModel::setKeepScreenOn,
        onSetThemeMode = viewModel::setThemeMode,
        onRefreshWatchQuickStatus = viewModel.deviceLink::refreshWatchQuickStatus,
        onToggleQuickSetting = viewModel.deviceLink::toggleQuickSetting,
        onSetWatchQuickCardCount = viewModel::setWatchQuickCardCount,
        onSetWatchQuickShortcutSlot = viewModel::setWatchQuickShortcutSlot,
        onResetWatchQuickShortcuts = viewModel::resetWatchQuickShortcuts,
        powerBudgetState = powerBudgetState,
        onSetBatteryPowerMode = viewModel::setBatteryPowerMode
    )
}

@Composable
internal fun BuiltInBrowserOverlayHost(
    session: BuiltInBrowserSession?,
    settings: DockSettings,
    isWebHubRunning: Boolean,
    webHubActivePort: Int,
    lanIp: String?,
    systemTailscaleActive: Boolean,
    systemWireGuardActive: Boolean,
    embeddedTailnetState: EmbeddedTailnetState,
    embeddedWireGuardState: EmbeddedWireGuardState,
    adbDeviceConnected: Boolean = false,
    adbDeviceLabel: String? = null,
    onCastToLocalStage: (url: String, title: String, mimeType: String, referer: String?) -> Unit = { _, _, _, _ -> },
    onCastToAdbDevice: (url: String, mimeType: String) -> Unit = { _, _ -> },
    onNotify: (String) -> Unit = {},
    onSetToolbarAtTop: (Boolean) -> Unit = {},
    onSaveCustomBookmarksRaw: (String) -> Unit = {},
    resolveHomeServerHost: () -> String,
    onClose: () -> Unit
) {
    session?.let { activeSession ->
        val browserBookmarks = remember(
            settings.homeServerUrl,
            settings.sunshineHost,
            settings.sunshinePort,
            isWebHubRunning,
            webHubActivePort,
            lanIp
        ) {
            buildList {
                if (settings.homeServerUrl.isNotBlank()) {
                    add(BrowserBookmark("Home PC", settings.homeServerUrl))
                }
                val host = settings.sunshineHost.trim().ifBlank { resolveHomeServerHost() }
                if (host.isNotBlank()) {
                    add(BrowserBookmark("Sunshine UI", "https://$host:${settings.sunshinePort}"))
                    add(BrowserBookmark("Jellyfin", "http://$host:8096"))
                }
                if (isWebHubRunning) {
                    val hubHost = lanIp ?: "127.0.0.1"
                    add(BrowserBookmark("Web Hub", "http://$hubHost:$webHubActivePort"))
                }
                add(BrowserBookmark("YouTube", "https://www.youtube.com"))
                add(BrowserBookmark("Tailscale Admin", "https://login.tailscale.com/admin/machines"))
            }
        }
        BuiltInWebBrowserOverlay(
            initialUrl = activeSession.url,
            initialTitle = activeSession.title,
            tailnetState = embeddedTailnetState,
            systemTailscaleActive = systemTailscaleActive,
            wireguardState = embeddedWireGuardState,
            systemWireGuardActive = systemWireGuardActive,
            bookmarks = browserBookmarks,
            customBookmarksRaw = settings.browserCustomBookmarksRaw,
            toolbarAtTop = settings.browserToolbarAtTop,
            onSetToolbarAtTop = onSetToolbarAtTop,
            onSaveCustomBookmarksRaw = onSaveCustomBookmarksRaw,
            adbDeviceConnected = adbDeviceConnected,
            adbDeviceLabel = adbDeviceLabel,
            onCastToLocalStage = onCastToLocalStage,
            onCastToAdbDevice = onCastToAdbDevice,
            onNotify = onNotify,
            onClose = onClose
        )
    }
}
