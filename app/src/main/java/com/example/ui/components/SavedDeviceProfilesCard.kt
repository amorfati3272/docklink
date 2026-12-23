package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.example.ui.icons.filled.Computer
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.Devices
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.MergeType
import com.example.ui.icons.filled.PhoneAndroid
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.TabletAndroid
import com.example.ui.icons.filled.Tv
import com.example.ui.icons.filled.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.graphicsLayer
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

private data class QuickDeviceSwitchItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val isActive: Boolean,
    val isOnline: Boolean,
    val onSelect: () -> Unit
)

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
    isMdnsScanning: Boolean = false,
    onToggleMdnsScan: (() -> Unit)? = null,
    onSearchAllDevices: (() -> Unit)? = null,
    onStopSearchAllDevices: (() -> Unit)? = null,
    onOpenPairAdb: (() -> Unit)? = null,
    onOpenAddIp: (() -> Unit)? = null,
    onConnectDirectIp: ((String, String) -> Unit)? = null,
    onConnectLinkPeer: ((DiscoveredLinkPeer) -> Unit)? = null,
    onSavePeerAsProfile: ((PeerDeviceTelemetry) -> Unit)? = null,
    onSaveDiscoveredPeerAsProfile: ((DiscoveredLinkPeer) -> Unit)? = null,
    onToggleTelemetryPermission: ((String, Boolean) -> Unit)? = null,
    onToggleClipboardPermission: ((String, Boolean) -> Unit)? = null,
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
    var showMergeDialog by remember { mutableStateOf(false) }
    var dismissedMergePairs by remember { mutableStateOf<Set<String>>(emptySet()) }
    var directIpVisible by rememberSaveable { mutableStateOf(false) }
    var directIpDraft by rememberSaveable { mutableStateOf("") }

    val suggestedMerges = remember(profiles, activeProfileIds, dismissedMergePairs) {
        detectSuggestedDeviceMerges(profiles, activeProfileIds)
            .filterNot { it.pairKey in dismissedMergePairs }
    }

    if (showMergeDialog && profiles.size >= 2) {
        var primaryId by remember(profiles) { mutableStateOf(profiles.first().profileId) }
        var secondaryId by remember(profiles) {
            mutableStateOf(profiles.firstOrNull { it.profileId != primaryId }?.profileId ?: "")
        }
        val primaryProfile = profiles.firstOrNull { it.profileId == primaryId } ?: profiles.first()
        val secondaryCandidates = profiles.filter { it.profileId != primaryProfile.profileId }
        val secondaryProfile = secondaryCandidates.firstOrNull { it.profileId == secondaryId }
            ?: secondaryCandidates.firstOrNull()

        AlertDialog(
            onDismissRequest = { showMergeDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.MergeType,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Merge Connected Devices") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Combine two profiles from the same physical device (e.g. Wireless ADB + Bluetooth HID + Link) into one unified device entry.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Keep Primary Device",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        profiles.forEach { p ->
                            FilterChip(
                                selected = p.profileId == primaryProfile.profileId,
                                onClick = {
                                    primaryId = p.profileId
                                    if (secondaryId == p.profileId) {
                                        secondaryId = profiles.firstOrNull { it.profileId != p.profileId }?.profileId ?: ""
                                    }
                                },
                                leadingIcon = {
                                    Icon(p.role.iconVector(), contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(p.effectiveDisplayName(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("merge_primary_chip_${p.profileId}")
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Merge Into Primary",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        secondaryCandidates.forEach { other ->
                            FilterChip(
                                selected = other.profileId == secondaryProfile?.profileId,
                                onClick = { secondaryId = other.profileId },
                                leadingIcon = {
                                    Icon(other.role.iconVector(), contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(other.effectiveDisplayName(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("merge_secondary_chip_${other.profileId}")
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (secondaryProfile != null) {
                            onMergeProfiles(primaryProfile.profileId, secondaryProfile.profileId)
                            showMergeDialog = false
                        }
                    },
                    enabled = secondaryProfile != null,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_merge_devices_dialog_btn")
                ) {
                    Icon(Icons.Filled.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Merge")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showMergeDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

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
            add("Clipboard Copy/Paste" to if (target.clipboardPermissionGranted) "Allowed" else "Revoked")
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
                    if (totalDeviceCount > 0) {
                        TelemetryPill(
                            label = "$liveDeviceCount/$totalDeviceCount LIVE",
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

        // Quick Device Switcher Strip (Saved & Online Devices — never shows This Device)
        if (profiles.isNotEmpty() || unsavedDiscoveredPeers.isNotEmpty()) {
            val switcherItems = remember(
                profiles,
                unsavedDiscoveredPeers,
                activeProfileIds,
                connectedEndpoint,
                isAdbConnected,
                linkTransportState.connectedPeer,
                peerTelemetryByKey,
                allLinkPeers
            ) {
                val savedEntries = profiles.map { profile ->
                    val isActiveProf = profile.profileId in activeProfileIds
                    val isAdbActive = isAdbConnected && profile.adbHost.isNotBlank() && (
                        connectedEndpoint == "${profile.adbHost}:${profile.adbPort}" ||
                            connectedEndpoint?.substringBefore(":") == profile.adbHost
                        )
                    val matchedPeer = allLinkPeers.firstOrNull { peer ->
                        DeviceProfileMatcher.findForLinkPeer(
                            profiles = listOf(profile),
                            peerName = peer.name,
                            address = peer.address,
                            transportId = peer.transport.id
                        ) != null
                    }
                    val isPeerActive = matchedPeer != null && linkTransportState.connectedPeer?.id == matchedPeer.id
                    val teleOnline = peerTelemetryByKey[profile.profileId]?.isOnline == true ||
                        peerTelemetryByKey.values.any {
                            profile.adbHost.isNotBlank() && it.ipAddress.equals(profile.adbHost, ignoreCase = true) && it.isOnline
                        }
                    QuickDeviceSwitchItem(
                        id = "prof_${profile.profileId}",
                        label = profile.effectiveDisplayName(),
                        icon = profile.role.iconVector(),
                        isActive = isActiveProf || isAdbActive || isPeerActive,
                        isOnline = isActiveProf || isAdbActive || isPeerActive || teleOnline || matchedPeer != null,
                        onSelect = {
                            onApplyProfile(profile)
                            when {
                                matchedPeer != null && onConnectLinkPeer != null -> onConnectLinkPeer(matchedPeer)
                                profile.adbHost.isNotBlank() && onConnectAdb != null -> onConnectAdb(profile)
                            }
                        }
                    )
                }
                val peerEntries = unsavedDiscoveredPeers.map { peer ->
                    val isPeerActive = linkTransportState.connectedPeer?.id == peer.id
                    QuickDeviceSwitchItem(
                        id = "peer_${peer.id}",
                        label = peer.name.ifBlank { peer.address },
                        icon = DeviceRole.infer(name = peer.name).iconVector(),
                        isActive = isPeerActive,
                        isOnline = true,
                        onSelect = { onConnectLinkPeer?.invoke(peer) }
                    )
                }
                (savedEntries + peerEntries).sortedWith(
                    compareByDescending<QuickDeviceSwitchItem> { it.isActive }
                        .thenByDescending { it.isOnline }
                )
            }
            if (switcherItems.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    switcherItems.forEach { item ->
                        Surface(
                            onClick = item.onSelect,
                            shape = RoundedCornerShape(14.dp),
                            color = if (item.isActive) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = when {
                                    item.isActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                    item.isOnline -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("saved_devices_quick_switch_${item.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = when {
                                        item.isActive -> MaterialTheme.colorScheme.primary
                                        item.isOnline -> MaterialTheme.colorScheme.secondary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (item.isActive) FontWeight.Bold else FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 132.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .background(
                                            color = when {
                                                item.isActive -> MaterialTheme.colorScheme.primary
                                                item.isOnline -> MaterialTheme.colorScheme.secondary
                                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                            },
                                            shape = CircleShape
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }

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
                    onSearchAllDevices != null ||
                    onScanLinkPeers != null ||
                    onToggleMdnsScan != null ||
                    onConnectDirectIp != null
                ) {
                    val isScanningLink = linkTransportState.isScanning ||
                        linkTransportState.status == TransportLinkStatus.DISCOVERING
                    DevicesFleetControlsRow(
                        isRefreshing = isRefreshingFleetTelemetry,
                        isScanningLink = isScanningLink,
                        isMdnsScanning = isMdnsScanning,
                        directIpVisible = directIpVisible,
                        canMergeProfiles = profiles.size >= 2,
                        shareTelemetryEnabled = shareTelemetryEnabled,
                        backgroundTelemetryEnabled = backgroundTelemetryEnabled,
                        onRefreshAll = onRefreshFleetTelemetry ?: {},
                        onSearchAllDevices = onSearchAllDevices,
                        onStopSearchAllDevices = onStopSearchAllDevices,
                        onScanLinkPeers = onScanLinkPeers,
                        onStopLinkScan = onStopLinkScan,
                        onToggleMdnsScan = onToggleMdnsScan,
                        onOpenPairAdb = onOpenPairAdb,
                        onOpenAddIp = onOpenAddIp,
                        onToggleDirectIp = onConnectDirectIp?.let { { directIpVisible = !directIpVisible } },
                        onOpenMergeDialog = { showMergeDialog = true },
                        onSetShareEnabled = onSetShareTelemetryEnabled ?: {},
                        onSetBackgroundEnabled = onSetBackgroundTelemetryEnabled ?: {}
                    )
                }

                if (onConnectDirectIp != null) {
                    PipelineInlineFieldEditor(
                        visible = directIpVisible,
                        value = directIpDraft,
                        onValueChange = { directIpDraft = it.trim() },
                        label = "Direct Link IP (LAN, Tailscale 100.x, or WireGuard)",
                        placeholder = "100.x.y.z / 192.168.1.x / 10.x.x.x",
                        onDone = {
                            if (directIpDraft.isNotBlank()) {
                                onConnectDirectIp(directIpDraft, "")
                                directIpVisible = false
                            }
                        },
                        testTag = "devices_direct_ip_input",
                        doneButtonTestTag = "devices_direct_ip_connect_btn"
                    )
                }

                // Suggested Merge banner for duplicate or multi-transport connected devices
                suggestedMerges.firstOrNull()?.let { suggestion ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("devices_suggested_merge_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MergeType,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Suggested Device Merge",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        text = "${suggestion.primary.effectiveDisplayName()} + ${suggestion.secondary.effectiveDisplayName()} · ${suggestion.reason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        onMergeProfiles(suggestion.primary.profileId, suggestion.secondary.profileId)
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("devices_suggested_merge_confirm_btn")
                                ) {
                                    Icon(Icons.Filled.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Merge Devices", maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(
                                    onClick = {
                                        dismissedMergePairs = dismissedMergePairs + suggestion.pairKey
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("devices_suggested_merge_dismiss_btn")
                                ) {
                                    Text("Dismiss", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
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
                            },
                            onToggleClipboardPermission = onToggleClipboardPermission?.let { cb ->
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

