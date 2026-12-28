package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BondedBtHost
import com.example.core.link.DeviceLinkState
import com.example.core.link.PeerDeviceTelemetry
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.model.AdbConnectionState
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.DeviceRole
import com.example.core.model.DiscoveredAdbService
import com.example.core.model.SavedDeviceProfile
import com.example.data.DockDeckId
import com.example.data.DockTileCustomConfig
import com.example.data.DockTileOrientation
import com.example.data.FreeformDockDeck
import com.example.data.local.TargetDeviceEntity
import com.example.ui.DockUiState
import com.example.ui.LocalDeviceIdentity
import com.example.ui.components.DockHeaderDeviceItem
import com.example.ui.components.LinkDeckDeviceCandidate
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.theme.MonoTextStyle

internal sealed interface DockGridEntry {
    val entryKey: String
    val orientation: DockTileOrientation

    data class BuiltIn(
        val index: Int,
        val deckId: DockDeckId,
        val config: DockTileCustomConfig
    ) : DockGridEntry {
        override val entryKey: String get() = "b_${deckId.id}"
        override val orientation: DockTileOrientation get() = config.orientation
    }

    data class Freeform(
        val index: Int,
        val deck: FreeformDockDeck
    ) : DockGridEntry {
        override val entryKey: String get() = "f_${deck.id}"
        override val orientation: DockTileOrientation get() = deck.orientation
    }

    data object AddWidget : DockGridEntry {
        override val entryKey: String get() = "add_widget"
        override val orientation: DockTileOrientation get() = DockTileOrientation.COMPACT
    }
}

internal fun buildDockHeaderDevices(
    linkDevices: List<LinkDeckDeviceCandidate>,
    uiState: DockUiState,
    linkDeviceState: DeviceLinkState,
    linkTransportState: LinkTransportState,
    adbState: AdbConnectionState,
    connectedEndpoint: String?,
    pinnedHeaderDeviceKey: String,
    onOpenHeaderDeviceLink: (LinkDeckDeviceCandidate) -> Unit,
    onConnectLinkPeer: (DiscoveredLinkPeer) -> Unit,
    onConnectDirectIp: (String, String) -> Unit,
    onOpenLink: () -> Unit
): List<DockHeaderDeviceItem> {
    val matchedTeleKeys = mutableSetOf<String>()
    val representedHosts = mutableSetOf<String>()
    val representedNames = mutableSetOf<String>()
    val dockLocalIps = LocalDeviceIdentity.resolveLocalIpv4Set(uiState.localDeviceTelemetry?.ipAddress)

    val items = linkDevices.mapNotNull { candidate ->
        val prof = candidate.profile
        val candidateHost = prof?.adbHost?.ifBlank { candidate.adbTarget?.host.orEmpty() }
            ?: candidate.adbTarget?.host.orEmpty()
        if (LocalDeviceIdentity.isLocalHost(candidateHost, dockLocalIps)) {
            return@mapNotNull null
        }
        val matchingTeleEntries = uiState.peerTelemetryMap.entries.filter { (k, t) ->
            (prof != null && k == prof.profileId) ||
                (prof != null && prof.adbHost.isNotBlank() && t.ipAddress.equals(prof.adbHost, ignoreCase = true)) ||
                (prof != null && prof.tailscaleHost.isNotBlank() && t.ipAddress.equals(prof.tailscaleHost, ignoreCase = true)) ||
                (candidate.adbTarget != null && t.ipAddress.equals(candidate.adbTarget.host, ignoreCase = true)) ||
                (candidate.discoveredPeer != null && t.ipAddress.equals(candidate.discoveredPeer.address.substringBefore(':'), ignoreCase = true)) ||
                t.deviceName.equals(candidate.name, ignoreCase = true)
        }
        val tele = matchingTeleEntries
            .map { it.value }
            .sortedWith(compareByDescending<PeerDeviceTelemetry> { it.isOnline }.thenByDescending { it.updatedAtMs })
            .firstOrNull()
        val isPeerLiveActive = candidate.discoveredPeer != null &&
            linkTransportState.connectedPeer?.id == candidate.discoveredPeer.id
        val isAdbLiveActive = adbState == AdbConnectionState.CONNECTED && !connectedEndpoint.isNullOrBlank() &&
            ((prof?.adbHost?.isNotBlank() == true && connectedEndpoint.substringBefore(':') == prof.adbHost) ||
                (candidate.adbTarget != null && connectedEndpoint.substringBefore(':') == candidate.adbTarget.host))
        val isLiveActive = isPeerLiveActive || isAdbLiveActive
        val isConnectedOrOnline = isLiveActive || (tele?.isOnline == true)
        if (!isConnectedOrOnline) {
            return@mapNotNull null
        }
        representedNames += candidate.name.trim().lowercase()
        prof?.adbHost?.takeIf { it.isNotBlank() }?.let { representedHosts += it.trim().lowercase() }
        prof?.tailscaleHost?.takeIf { it.isNotBlank() }?.let { representedHosts += it.trim().lowercase() }
        candidate.adbTarget?.host?.takeIf { it.isNotBlank() }?.let { representedHosts += it.trim().lowercase() }
        candidate.discoveredPeer?.address?.takeIf { it.isNotBlank() }?.let { representedHosts += it.trim().substringBefore(':').lowercase() }
        matchingTeleEntries.forEach { (k, t) ->
            matchedTeleKeys += k
            t.ipAddress.takeIf { it.isNotBlank() }?.let { representedHosts += it.trim().lowercase() }
            t.deviceName.takeIf { it.isNotBlank() }?.let { representedNames += it.trim().lowercase() }
        }
        val isTvEntry = prof?.role == DeviceRole.TV ||
            tele?.role == DeviceRole.TV ||
            (isAdbLiveActive && uiState.deviceTelemetry.isTv)
        val batPct = if (isTvEntry) null else when {
            isPeerLiveActive && linkDeviceState.powerSystem.batteryPercent in 0..100 -> linkDeviceState.powerSystem.batteryPercent
            isAdbLiveActive && uiState.deviceTelemetry.batteryLevel in 0..100 -> uiState.deviceTelemetry.batteryLevel
            tele != null && tele.batteryPercent in 0..100 -> tele.batteryPercent
            prof != null && prof.lastBatteryPercent in 0..100 -> prof.lastBatteryPercent
            else -> null
        }
        val charging = if (isTvEntry) false else when {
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
        val tempC = if (isTvEntry) null else when {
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
            isOnline = isConnectedOrOnline,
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
            error = null,
            onConnect = { onOpenHeaderDeviceLink(candidate) }
        )
    }

    val seenExtraHosts = representedHosts.toMutableSet()
    val seenExtraNames = representedNames.toMutableSet()
    val extraPeers = uiState.peerTelemetryMap.entries
        .filterNot { it.key in matchedTeleKeys }
        .filter { it.value.isOnline }
        .sortedByDescending { it.value.updatedAtMs }
        .mapNotNull { (k, tele) ->
            if (LocalDeviceIdentity.isLocalTelemetry(tele, dockLocalIps)) {
                return@mapNotNull null
            }
            val normIp = tele.ipAddress.trim().lowercase()
            val normName = tele.deviceName.trim().lowercase()
            if ((normIp.isNotBlank() && normIp in seenExtraHosts) ||
                (normName.isNotBlank() && normName in seenExtraNames)
            ) {
                return@mapNotNull null
            }
            if (normIp.isNotBlank()) seenExtraHosts += normIp
            if (normName.isNotBlank()) seenExtraNames += normName
            val matchingDiscoveredPeer = linkTransportState.discoveredPeers.firstOrNull { peer ->
                val peerIp = peer.address.substringBefore(':')
                (normIp.isNotBlank() && peerIp.equals(normIp, ignoreCase = true)) ||
                    (normName.isNotBlank() && peer.name.equals(tele.deviceName, ignoreCase = true))
            }
            val isTvTele = tele.role == DeviceRole.TV
            DockHeaderDeviceItem(
                key = "tele:$k",
                displayName = tele.deviceName.ifBlank { tele.ipAddress },
                role = if (isTvTele) DeviceRole.TV else DeviceRole.infer(name = tele.deviceName),
                subtitle = listOfNotNull(
                    "Link",
                    tele.ipAddress.takeIf { it.isNotBlank() }
                ).joinToString(" · "),
                isOnline = true,
                isActiveConnected = matchingDiscoveredPeer != null &&
                    linkTransportState.connectedPeer?.id == matchingDiscoveredPeer.id,
                batteryPercent = if (isTvTele) null else tele.batteryPercent.takeIf { it in 0..100 },
                isCharging = if (isTvTele) false else tele.isCharging,
                androidVersion = tele.androidVersion.takeIf { it.isNotBlank() },
                tempC = if (isTvTele) null else tele.batteryTempC,
                networkLabel = tele.networkLabel().takeIf { it.isNotBlank() && it != "Offline" },
                ramUsedPercent = tele.ramUsedPercent,
                freeStorageGb = tele.freeStorageGb,
                updatedAtMs = tele.updatedAtMs,
                error = null,
                onConnect = {
                    if (matchingDiscoveredPeer != null &&
                        linkTransportState.connectedPeer?.id != matchingDiscoveredPeer.id
                    ) {
                        onConnectLinkPeer(matchingDiscoveredPeer)
                    } else if (tele.ipAddress.isNotBlank() && linkTransportState.connectedPeer == null) {
                        onConnectDirectIp(tele.ipAddress, tele.deviceName)
                    }
                    onOpenLink()
                }
            )
        }

    return (items + extraPeers).sortedWith(
        compareByDescending<DockHeaderDeviceItem> { pinnedHeaderDeviceKey.isNotBlank() && it.key == pinnedHeaderDeviceKey }
            .thenByDescending { it.isActiveConnected }
            .thenByDescending { it.isOnline }
            .thenByDescending { it.role == DeviceRole.WATCH }
    )
}

@Composable
internal fun SavedDeviceRow(
    device: TargetDeviceEntity,
    isConnected: Boolean,
    hasSavedProfile: Boolean,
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
                            text = stringResource(R.string.dock_badge_tailscale),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (hasSavedProfile) {
                        Text(
                            text = stringResource(R.string.dock_badge_profile),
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
                        text = stringResource(if (isConnected) R.string.action_reconnect else R.string.action_connect),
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
                        contentDescription = stringResource(R.string.dock_rename_device_cd),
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

internal fun suggestFriendlyMdnsName(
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

    val matchedProfile = DeviceProfileMatcher.findForAdb(
        profiles = savedProfiles,
        host = service.host,
        port = service.port,
        friendlyName = cleaned
    )
    if (matchedProfile != null && matchedProfile.btName.isNotBlank()) {
        return matchedProfile.btName
    }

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
internal fun FriendlyDeviceNameDialog(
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
                    label = { Text(stringResource(R.string.conn_friendly_name_label)) },
                    placeholder = { Text(stringResource(R.string.conn_friendly_name_hint)) },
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
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
