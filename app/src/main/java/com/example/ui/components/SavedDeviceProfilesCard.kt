package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.filled.BookmarkAdded
import com.example.ui.icons.filled.Computer
import androidx.compose.material.icons.filled.Delete
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.Link
import androidx.compose.ui.graphics.graphicsLayer
import com.example.ui.icons.filled.MergeType
import com.example.ui.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.icons.filled.Save
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.TabletAndroid
import com.example.ui.icons.filled.Tv
import com.example.ui.icons.filled.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.core.link.PeerDeviceTelemetry
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.TransportLinkStatus
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.DeviceRole
import com.example.core.model.SavedDeviceProfile
import com.example.ui.DisplayRecoveryUiState
import com.example.ui.components.link.DevicesFleetControlsRow
import com.example.ui.components.link.DiscoveredLinkPeerRow
import com.example.ui.components.link.FleetDeviceTelemetryRow
import com.example.ui.components.link.FleetMetricChip
import com.example.ui.icons.filled.BatteryChargingFull
import com.example.ui.icons.filled.BatteryStd
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.Thermostat
import com.example.ui.icons.filled.Wifi
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.foundation.verticalScroll
import com.example.ui.theme.MonoTextStyle

fun DeviceRole.iconVector(): ImageVector = when (this) {
    DeviceRole.PHONE -> Icons.Filled.PhoneAndroid
    DeviceRole.TABLET -> Icons.Filled.TabletAndroid
    DeviceRole.TV -> Icons.Filled.Tv
    DeviceRole.PC_WINDOWS -> Icons.Filled.DesktopWindows
    DeviceRole.PC_LINUX_MAC -> Icons.Filled.Computer
    DeviceRole.WATCH -> Icons.Filled.Watch
    DeviceRole.CONSOLE -> Icons.Filled.SportsEsports
    DeviceRole.OTHER -> Icons.Filled.Devices
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SavedDeviceProfilesCard(
    profiles: List<SavedDeviceProfile>,
    activeProfileIds: Set<String>,
    connectedEndpoint: String? = null,
    isAdbConnected: Boolean = false,
    onConnectAdb: ((SavedDeviceProfile) -> Unit)? = null,
    onApplyProfile: (SavedDeviceProfile) -> Unit,
    onSaveCurrentToProfile: (String) -> Unit,
    onRenameProfile: (String, String) -> Unit,
    onSetRole: (String, DeviceRole) -> Unit,
    onResetSettings: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onMergeProfiles: (primaryId: String, secondaryId: String) -> Unit,
    peerTelemetryByKey: Map<String, PeerDeviceTelemetry> = emptyMap(),
    localTelemetry: PeerDeviceTelemetry? = null,
    linkTransportState: LinkTransportState = LinkTransportState(),
    shareTelemetryEnabled: Boolean = true,
    backgroundTelemetryEnabled: Boolean = true,
    isRefreshingFleetTelemetry: Boolean = false,
    onRefreshFleetTelemetry: (() -> Unit)? = null,
    onSetShareTelemetryEnabled: ((Boolean) -> Unit)? = null,
    onSetBackgroundTelemetryEnabled: ((Boolean) -> Unit)? = null,
    onScanLinkPeers: (() -> Unit)? = null,
    onStopLinkScan: (() -> Unit)? = null,
    onConnectLinkPeer: ((DiscoveredLinkPeer) -> Unit)? = null,
    onSavePeerAsProfile: ((PeerDeviceTelemetry) -> Unit)? = null,
    onSaveDiscoveredPeerAsProfile: ((DiscoveredLinkPeer) -> Unit)? = null,
    onToggleTelemetryPermission: ((String, Boolean) -> Unit)? = null,
    openAdbHosts: Set<String> = emptySet(),
    displayRecoveryState: DisplayRecoveryUiState = DisplayRecoveryUiState(),
    autoRestoreOnReconnect: Boolean = true,
    restoreOnIntentionalDisconnect: Boolean = true,
    restoreOriginalPowerState: Boolean = false,
    onSetAutoRestoreOnReconnect: (Boolean) -> Unit = {},
    onSetRestoreOnIntentionalDisconnect: (Boolean) -> Unit = {},
    onSetRestoreOriginalPowerState: (Boolean) -> Unit = {},
    onResetTargetDisplay: () -> Unit = {},
    onForceRestoreTargetDisplay: () -> Unit = {},
    onResetToDeviceDefaults: () -> Unit = {},
    onRefreshRecoveryStatus: () -> Unit = {},
    onClearSnapshotForKey: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    var editingProfile by remember { mutableStateOf<SavedDeviceProfile?>(null) }
    var infoProfile by remember { mutableStateOf<SavedDeviceProfile?>(null) }

    infoProfile?.let { target ->
        val teleSnap = peerTelemetryByKey[target.profileId]
            ?: peerTelemetryByKey.values.firstOrNull {
                target.adbHost.isNotBlank() && it.ipAddress.equals(target.adbHost, ignoreCase = true)
            }
        val rows = buildList {
            add("Name" to target.effectiveDisplayName())
            add("Device Type" to target.role.label)
            target.hardwareModel.takeIf { it.isNotBlank() }?.let { add("Hardware Model" to it) }
            target.hardwareId.takeIf { it.isNotBlank() }?.let { add("Hardware ID" to it) }
            target.btName.takeIf { it.isNotBlank() }?.let { add("Bluetooth Name" to it) }
            target.btMacAddress.takeIf { it.isNotBlank() }?.let { add("Bluetooth MAC" to it) }
            target.adbHost.takeIf { it.isNotBlank() }?.let {
                add("ADB Address" to "$it:${target.adbPort}")
                add("scrcpy Port" to target.scrcpyPort.toString())
            }
            target.tailscaleHost.takeIf { it.isNotBlank() }?.let { add("Tailscale IP" to it) }
            target.wearNodeId.takeIf { it.isNotBlank() }?.let { add("Wear Node ID" to it) }
            target.mdnsServiceName.takeIf { it.isNotBlank() }?.let { add("mDNS Service" to it) }
            target.nearbyName.takeIf { it.isNotBlank() }?.let { add("Nearby Name" to it) }
            if (target.isDockLinkPeer) {
                add("WebHub Port" to target.webHubPort.toString())
            }
            val permAllowed = (teleSnap?.permissionAllowed ?: true) && target.telemetryPermissionGranted
            add("Telemetry" to if (permAllowed) "Allowed" else "Revoked")
            val teleAge = maxOf(teleSnap?.updatedAtMs ?: 0L, target.lastTelemetryAtMs)
            if (teleAge > 0L) {
                add("Last Telemetry" to PeerDeviceTelemetry.formatAge(teleAge))
            }
            if (target.lastSeenAtMs > 0L) {
                add("Last Seen" to PeerDeviceTelemetry.formatAge(target.lastSeenAtMs))
            }
            if (target.legacyEndpointKeys.isNotEmpty()) {
                add("Known Endpoints" to target.legacyEndpointKeys.joinToString(", "))
            }
        }
        AlertDialog(
            onDismissRequest = { infoProfile = null },
            icon = {
                Icon(
                    imageVector = target.role.iconVector(),
                    contentDescription = target.role.label,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text(target.effectiveDisplayName()) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rows.forEach { (label, value) ->
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = value,
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    DisplayRecoveryInfoSection(
                        profile = target,
                        recoveryState = displayRecoveryState,
                        isAdbConnected = isAdbConnected,
                        connectedEndpoint = connectedEndpoint,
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
            },
            confirmButton = {
                TextButton(
                    onClick = { infoProfile = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Close")
                }
            }
        )
    }

    editingProfile?.let { target ->
        var draftName by remember(target.profileId) { mutableStateOf(target.effectiveDisplayName()) }
        var draftRole by remember(target.profileId) { mutableStateOf(target.role) }
        val mergeCandidates = remember(profiles, target.profileId) {
            profiles.filter { it.profileId != target.profileId }
        }

        AlertDialog(
            onDismissRequest = { editingProfile = null },
            title = { Text(stringResource(R.string.profiles_edit_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = target.identitySummary(),
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it.take(32) },
                        label = { Text("Device Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_device_profile_name_input")
                    )
                    Text(
                        text = "Device Type",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DeviceRole.entries.forEach { role ->
                            FilterChip(
                                selected = draftRole == role,
                                onClick = { draftRole = role },
                                leadingIcon = {
                                    Icon(
                                        imageVector = role.iconVector(),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(role.shortBadge, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_role_chip_${role.id}")
                            )
                        }
                    }

                    if (mergeCandidates.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = stringResource(R.string.profiles_merge_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            mergeCandidates.forEach { other ->
                                OutlinedButton(
                                    onClick = {
                                        val clean = draftName.trim()
                                        if (clean.isNotBlank() && clean != target.displayName) {
                                            onRenameProfile(target.profileId, clean)
                                        }
                                        if (draftRole != target.role) {
                                            onSetRole(target.profileId, draftRole)
                                        }
                                        onMergeProfiles(target.profileId, other.profileId)
                                        editingProfile = null
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("merge_profile_${other.profileId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MergeType,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(other.effectiveDisplayName(), maxLines = 1)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = draftName.trim()
                        if (clean.isNotBlank() && clean != target.displayName) {
                            onRenameProfile(target.profileId, clean)
                        }
                        if (draftRole != target.role) {
                            onSetRole(target.profileId, draftRole)
                        }
                        editingProfile = null
                    },
                    enabled = draftName.trim().isNotBlank(),
                    modifier = Modifier.testTag("confirm_edit_device_profile_btn")
                ) {
                    Text(stringResource(R.string.shortcut_save_changes))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingProfile = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    val allLinkPeers = remember(linkTransportState.connectedPeer, linkTransportState.discoveredPeers) {
        (listOfNotNull(linkTransportState.connectedPeer) + linkTransportState.discoveredPeers)
            .distinctBy { it.id }
    }
    val unsavedTelemetryPeers = remember(peerTelemetryByKey, profiles) {
        peerTelemetryByKey.values.filter { tele ->
            val cleanIp = tele.ipAddress.trim()
            val cleanName = tele.deviceName.trim()
            profiles.none { p ->
                p.profileId == tele.deviceKey ||
                    (cleanIp.isNotBlank() && (
                        p.adbHost.equals(cleanIp, ignoreCase = true) ||
                            p.tailscaleHost.equals(cleanIp, ignoreCase = true)
                        )) ||
                    (cleanName.isNotBlank() && (
                        p.displayName.equals(cleanName, ignoreCase = true) ||
                            p.btName.equals(cleanName, ignoreCase = true) ||
                            p.mdnsServiceName.equals(cleanName, ignoreCase = true) ||
                            p.nearbyName.equals(cleanName, ignoreCase = true)
                        ))
            }
        }.sortedWith(
            compareByDescending<PeerDeviceTelemetry> { it.isOnline }
                .thenByDescending { it.updatedAtMs }
        )
    }
    val unsavedDiscoveredPeers = remember(allLinkPeers, profiles, unsavedTelemetryPeers) {
        allLinkPeers.filter { peer ->
            val matchedSaved = DeviceProfileMatcher.findForLinkPeer(
                profiles = profiles,
                peerName = peer.name,
                address = peer.address,
                transportId = peer.transport.id
            ) != null
            val cleanAddr = peer.address.substringBefore(":").trim()
            val matchedTele = unsavedTelemetryPeers.any { tele ->
                (cleanAddr.isNotBlank() && tele.ipAddress.equals(cleanAddr, ignoreCase = true)) ||
                    tele.deviceName.equals(peer.name, ignoreCase = true)
            }
            !matchedSaved && !matchedTele
        }
    }
    val totalDeviceCount = profiles.size + unsavedTelemetryPeers.size + unsavedDiscoveredPeers.size
    val liveDeviceCount = remember(profiles, unsavedTelemetryPeers, unsavedDiscoveredPeers, activeProfileIds, linkTransportState.connectedPeer, isAdbConnected, connectedEndpoint, peerTelemetryByKey) {
        val profileLiveCount = profiles.count { profile ->
            val isActive = profile.profileId in activeProfileIds
            val isAdbEndpointActive = isAdbConnected && profile.adbHost.isNotBlank() && (
                connectedEndpoint == "${profile.adbHost}:${profile.adbPort}" ||
                    connectedEndpoint?.substringBefore(":") == profile.adbHost
                )
            val teleOnline = peerTelemetryByKey[profile.profileId]?.isOnline == true ||
                peerTelemetryByKey.values.any {
                    profile.adbHost.isNotBlank() && it.ipAddress.equals(profile.adbHost, ignoreCase = true) && it.isOnline
                }
            val linkPeerOnline = linkTransportState.connectedPeer?.let { cp ->
                DeviceProfileMatcher.findForLinkPeer(
                    profiles = listOf(profile),
                    peerName = cp.name,
                    address = cp.address,
                    transportId = cp.transport.id
                ) != null
            } == true
            isActive || isAdbEndpointActive || teleOnline || linkPeerOnline
        }
        profileLiveCount + unsavedTelemetryPeers.count { it.isOnline } +
            unsavedDiscoveredPeers.count { linkTransportState.connectedPeer?.id == it.id }
    }

    MachinedCard(modifier = modifier) {
        SectionHeader(
            title = "${stringResource(R.string.section_device_profiles)} ($totalDeviceCount)",
            icon = Icons.Filled.Devices,
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (totalDeviceCount > 0 || localTelemetry != null) {
                        TelemetryPill(
                            label = if (totalDeviceCount == 0) "LOCAL" else "$liveDeviceCount/$totalDeviceCount LIVE",
                            dotColor = if (liveDeviceCount > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                        )
                    }
                    val chevronRotation by animateFloatAsState(
                        targetValue = if (expanded) 0f else -180f,
                        animationSpec = tween(durationMillis = 200),
                        label = "saved_devices_chevron"
                    )
                    IconButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.testTag("toggle_device_profiles_card")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ExpandLess,
                            contentDescription = if (expanded) "Collapse devices" else "Expand devices",
                            modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }
                        )
                    }
                }
            }
        )

        AnimatedVisibility(
            visible = expanded,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onRefreshFleetTelemetry != null ||
                    onSetShareTelemetryEnabled != null ||
                    onSetBackgroundTelemetryEnabled != null ||
                    onScanLinkPeers != null
                ) {
                    val isScanningLink = linkTransportState.isScanning ||
                        linkTransportState.status == TransportLinkStatus.DISCOVERING
                    DevicesFleetControlsRow(
                        isRefreshing = isRefreshingFleetTelemetry,
                        isScanningLink = isScanningLink,
                        shareTelemetryEnabled = shareTelemetryEnabled,
                        backgroundTelemetryEnabled = backgroundTelemetryEnabled,
                        onRefreshAll = onRefreshFleetTelemetry ?: {},
                        onScanLinkPeers = onScanLinkPeers,
                        onStopLinkScan = onStopLinkScan,
                        onSetShareEnabled = onSetShareTelemetryEnabled ?: {},
                        onSetBackgroundEnabled = onSetBackgroundTelemetryEnabled ?: {}
                    )
                }

                if (localTelemetry != null) {
                    FleetDeviceTelemetryRow(
                        telemetry = localTelemetry,
                        isLocal = true,
                        isSavedProfile = true,
                        onTogglePermission = null,
                        onSaveProfile = null
                    )
                }

                if (totalDeviceCount == 0) {
                    Text(
                        text = stringResource(R.string.profiles_empty_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    profiles.forEach { profile ->
                        val isActive = profile.profileId in activeProfileIds
                        val isAdbEndpointActive = isAdbConnected && profile.adbHost.isNotBlank() && (
                            connectedEndpoint == "${profile.adbHost}:${profile.adbPort}" ||
                                connectedEndpoint?.substringBefore(":") == profile.adbHost
                            )
                        val liveSnap = peerTelemetryByKey[profile.profileId]
                            ?: peerTelemetryByKey.values.firstOrNull {
                                profile.adbHost.isNotBlank() && it.ipAddress.equals(profile.adbHost, ignoreCase = true)
                            }
                        val matchedLinkPeer = allLinkPeers.firstOrNull { peer ->
                            DeviceProfileMatcher.findForLinkPeer(
                                profiles = listOf(profile),
                                peerName = peer.name,
                                address = peer.address,
                                transportId = peer.transport.id
                            ) != null
                        }
                        val isLinkPeerActive = matchedLinkPeer != null &&
                            linkTransportState.connectedPeer?.id == matchedLinkPeer.id
                        val hasOpenAdbWarning = profile.adbHost.isNotBlank() &&
                            profile.adbHost.lowercase() in openAdbHosts
                        SavedDeviceProfileItemRow(
                            profile = profile,
                            isActive = isActive || isAdbEndpointActive || isLinkPeerActive,
                            isAdbEndpointActive = isAdbEndpointActive,
                            isAdbStillOpen = hasOpenAdbWarning,
                            liveTelemetry = liveSnap,
                            onConnectAdb = onConnectAdb?.takeIf { profile.adbHost.isNotBlank() }?.let { cb ->
                                { cb(profile) }
                            },
                            onConnectLink = if (matchedLinkPeer != null && onConnectLinkPeer != null) {
                                { onConnectLinkPeer(matchedLinkPeer) }
                            } else null,
                            isLinkConnected = isLinkPeerActive,
                            onApply = { onApplyProfile(profile) },
                            onSaveCurrent = { onSaveCurrentToProfile(profile.profileId) },
                            onShowInfo = { infoProfile = profile },
                            onEdit = { editingProfile = profile },
                            onReset = { onResetSettings(profile.profileId) },
                            onDelete = { onDeleteProfile(profile.profileId) },
                            onToggleTelemetryPermission = onToggleTelemetryPermission?.let { cb ->
                                { allowed -> cb(profile.profileId, allowed) }
                            }
                        )
                    }

                    unsavedTelemetryPeers.forEach { tele ->
                        val matchingPeer = allLinkPeers.firstOrNull { peer ->
                            val cleanAddr = peer.address.substringBefore(":").trim()
                            (cleanAddr.isNotBlank() && tele.ipAddress.equals(cleanAddr, ignoreCase = true)) ||
                                peer.name.equals(tele.deviceName, ignoreCase = true)
                        }
                        FleetDeviceTelemetryRow(
                            telemetry = tele,
                            isLocal = false,
                            isSavedProfile = false,
                            onTogglePermission = onToggleTelemetryPermission?.let { cb ->
                                { allowed -> cb(tele.deviceKey, allowed) }
                            },
                            onSaveProfile = onSavePeerAsProfile?.let { cb -> { cb(tele) } },
                            onConnectPeer = if (matchingPeer != null && onConnectLinkPeer != null) {
                                { onConnectLinkPeer(matchingPeer) }
                            } else null,
                            isPeerConnected = matchingPeer != null && linkTransportState.connectedPeer?.id == matchingPeer.id
                        )
                    }

                    unsavedDiscoveredPeers.forEach { peer ->
                        DiscoveredLinkPeerRow(
                            peer = peer,
                            isConnected = linkTransportState.connectedPeer?.id == peer.id,
                            onConnect = { onConnectLinkPeer?.invoke(peer) },
                            onSaveProfile = onSaveDiscoveredPeerAsProfile?.let { cb -> { cb(peer) } }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedDeviceProfileItemRow(
    profile: SavedDeviceProfile,
    isActive: Boolean,
    isAdbEndpointActive: Boolean = false,
    isAdbStillOpen: Boolean = false,
    liveTelemetry: PeerDeviceTelemetry? = null,
    onConnectAdb: (() -> Unit)? = null,
    onConnectLink: (() -> Unit)? = null,
    isLinkConnected: Boolean = false,
    onApply: () -> Unit,
    onSaveCurrent: () -> Unit,
    onShowInfo: () -> Unit,
    onEdit: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit,
    onToggleTelemetryPermission: ((Boolean) -> Unit)? = null
) {
    var detailsExpanded by rememberSaveable(profile.profileId) { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (detailsExpanded) 0f else -180f,
        animationSpec = tween(durationMillis = 180),
        label = "profile_row_chevron_${profile.profileId}"
    )

    // Cached / live DockLink telemetry values
    val batPct = liveTelemetry?.batteryPercent?.takeIf { it in 0..100 }
        ?: profile.lastBatteryPercent.takeIf { it in 0..100 }
    val charging = if (liveTelemetry != null && liveTelemetry.batteryPercent in 0..100) {
        liveTelemetry.isCharging
    } else profile.lastIsCharging
    val netLabel = liveTelemetry?.networkLabel()?.takeIf { it.isNotBlank() && it != "Offline" }
        ?: buildString {
            if (profile.lastNetworkType.isNotBlank()) append(profile.lastNetworkType)
            profile.lastWifiSpeedMbps?.takeIf { it > 0 }?.let {
                if (isNotEmpty()) append(' ')
                append("${it}M")
            }
        }.takeIf { it.isNotBlank() }
    val tempC = liveTelemetry?.batteryTempC ?: profile.lastBatteryTempC
    val teleAgeMs = maxOf(liveTelemetry?.updatedAtMs ?: 0L, profile.lastTelemetryAtMs)
    val permAllowed = (liveTelemetry?.permissionAllowed ?: true) && profile.telemetryPermissionGranted
    val compactMeta = remember(profile, batPct, charging, netLabel) {
        buildList {
            profile.adbHost.takeIf { it.isNotBlank() }?.let { add(it) }
                ?: profile.identitySummary().takeIf { it.isNotBlank() }?.let { add(it) }
            batPct?.let { add(if (charging) "$it%+" else "$it%") }
            netLabel?.let { add(it) }
        }.joinToString(" · ")
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Compact single-header row (tap to expand details & management actions)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { detailsExpanded = !detailsExpanded }
                    .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp)
                    .testTag("toggle_device_profile_${profile.profileId}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = profile.role.iconVector(),
                    contentDescription = profile.role.label,
                    tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = profile.effectiveDisplayName(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isActive) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        if (isAdbStillOpen) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Warning,
                                        contentDescription = stringResource(R.string.cd_adb_still_open),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.adb_still_open),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    if (compactMeta.isNotBlank()) {
                        Text(
                            text = compactMeta,
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (onConnectAdb != null) {
                    IconButton(
                        onClick = onConnectAdb,
                        modifier = Modifier.testTag("connect_device_profile_${profile.profileId}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Link,
                            contentDescription = if (isAdbEndpointActive) {
                                "Reconnect ${profile.effectiveDisplayName()}"
                            } else {
                                "Connect ${profile.effectiveDisplayName()}"
                            },
                            tint = if (isAdbEndpointActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { detailsExpanded = !detailsExpanded },
                    modifier = Modifier.testTag("expand_device_profile_${profile.profileId}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ExpandLess,
                        contentDescription = if (detailsExpanded) "Collapse ${profile.effectiveDisplayName()}" else "Expand ${profile.effectiveDisplayName()}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { rotationZ = chevronRotation }
                    )
                }
            }

            AnimatedVisibility(
                visible = detailsExpanded,
                enter = DockMotion.rowEnter,
                exit = DockMotion.rowExit
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    Text(
                        text = profile.identitySummary(),
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (batPct != null || netLabel != null || tempC != null || profile.isDockLinkPeer) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (profile.isDockLinkPeer) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                ) {
                                    Text(
                                        text = "LINK",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            batPct?.let { pct ->
                                FleetMetricChip(
                                    icon = if (charging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                                    label = if (charging) "$pct%+" else "$pct%",
                                    tint = if (charging) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                )
                            }
                            netLabel?.let { net ->
                                FleetMetricChip(
                                    icon = Icons.Filled.Wifi,
                                    label = net,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            tempC?.takeIf { it > 0f }?.let { t ->
                                FleetMetricChip(
                                    icon = Icons.Filled.Thermostat,
                                    label = "${t.toInt()}°C",
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            if (teleAgeMs > 0L) {
                                Text(
                                    text = PeerDeviceTelemetry.formatAge(teleAgeMs),
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        Text(
                            text = profile.settingsSummary(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (onToggleTelemetryPermission != null) {
                            IconButton(
                                onClick = { onToggleTelemetryPermission(!permAllowed) },
                                modifier = Modifier.testTag("profile_telemetry_perm_${profile.profileId}")
                            ) {
                                Icon(
                                    imageVector = if (permAllowed) Icons.Filled.Security else Icons.Filled.Close,
                                    contentDescription = if (permAllowed) {
                                        "Telemetry allowed for ${profile.displayName} — tap to revoke"
                                    } else {
                                        "Telemetry revoked for ${profile.displayName} — tap to allow"
                                    },
                                    tint = if (permAllowed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onShowInfo,
                            modifier = Modifier.testTag("info_device_profile_${profile.profileId}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = "Info and addresses for ${profile.displayName}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("edit_device_profile_${profile.profileId}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit ${profile.displayName}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (profile.hasStreamProfile || profile.hasControllerProfile) {
                            IconButton(
                                onClick = onReset,
                                modifier = Modifier.testTag("reset_device_profile_${profile.profileId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RestartAlt,
                                    contentDescription = "Clear settings for ${profile.displayName}",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_device_profile_${profile.profileId}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete ${profile.displayName}",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onConnectLink != null && !isLinkConnected) {
                            FilledTonalButton(
                                onClick = onConnectLink,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("connect_link_profile_${profile.profileId}")
                            ) {
                                Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Link",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = onApply,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("apply_device_profile_${profile.profileId}")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.profiles_apply),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onSaveCurrent,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_to_device_profile_${profile.profileId}")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.profiles_save_current),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
