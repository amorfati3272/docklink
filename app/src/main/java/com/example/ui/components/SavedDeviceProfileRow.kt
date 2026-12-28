package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.link.PeerDeviceTelemetry
import com.example.core.model.SavedDeviceProfile
import com.example.ui.components.link.FleetMetricChip
import com.example.ui.icons.filled.BatteryChargingFull
import com.example.ui.icons.filled.BatteryStd
import com.example.ui.icons.filled.ContentPaste
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.Link
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.icons.filled.Save
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.Thermostat
import com.example.ui.icons.filled.Wifi
import com.example.ui.theme.MonoTextStyle

internal data class SuggestedDeviceMerge(
    val primary: SavedDeviceProfile,
    val secondary: SavedDeviceProfile,
    val reason: String
) {
    val pairKey: String
        get() = listOf(primary.profileId, secondary.profileId).sorted().joinToString("::")
}

internal fun detectSuggestedDeviceMerges(
    profiles: List<SavedDeviceProfile>,
    activeProfileIds: Set<String>
): List<SuggestedDeviceMerge> {
    if (profiles.size < 2) return emptyList()
    val suggestions = mutableListOf<SuggestedDeviceMerge>()
    val seenPairs = mutableSetOf<String>()

    fun normalizeToken(raw: String): String =
        raw.trim().lowercase().replace(Regex("[^a-z0-9]"), "")

    fun profileNames(p: SavedDeviceProfile): Set<String> = buildSet {
        listOf(p.effectiveDisplayName(), p.displayName, p.hardwareModel, p.btName, p.nearbyName, p.mdnsServiceName)
            .map(::normalizeToken)
            .filter { it.length >= 3 }
            .forEach { add(it) }
    }

    fun profileHosts(p: SavedDeviceProfile): Set<String> = buildSet {
        listOf(p.adbHost, p.tailscaleHost)
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .forEach { add(it) }
    }

    for (i in profiles.indices) {
        for (j in i + 1 until profiles.size) {
            val a = profiles[i]
            val b = profiles[j]
            val key = listOf(a.profileId, b.profileId).sorted().joinToString("::")
            if (key in seenPairs) continue

            val hostsA = profileHosts(a)
            val hostsB = profileHosts(b)
            val namesA = profileNames(a)
            val namesB = profileNames(b)
            val bothActive = a.profileId in activeProfileIds && b.profileId in activeProfileIds
            val complementaryTransports =
                (a.adbHost.isNotBlank() && b.adbHost.isBlank() && (b.btMacAddress.isNotBlank() || b.isDockLinkPeer)) ||
                    (b.adbHost.isNotBlank() && a.adbHost.isBlank() && (a.btMacAddress.isNotBlank() || a.isDockLinkPeer))

            val reason: String? = when {
                a.hardwareId.isNotBlank() && a.hardwareId.equals(b.hardwareId, ignoreCase = true) ->
                    "Same hardware ID"
                a.btMacAddress.isNotBlank() && a.btMacAddress.equals(b.btMacAddress, ignoreCase = true) ->
                    "Same Bluetooth MAC"
                a.wearNodeId.isNotBlank() && a.wearNodeId == b.wearNodeId ->
                    "Same Wear node"
                hostsA.any { it in hostsB } ->
                    "Same IP address"
                a.hardwareModel.isNotBlank() && a.hardwareModel.equals(b.hardwareModel, ignoreCase = true) ->
                    "Same device model"
                namesA.any { na -> namesB.any { nb -> na == nb || (na.length >= 5 && nb.length >= 5 && (na.contains(nb) || nb.contains(na))) } } ->
                    "Matching device name"
                bothActive && complementaryTransports ->
                    "Both connected across different transports"
                else -> null
            }

            if (reason != null) {
                seenPairs += key
                val primary = if (a.adbHost.isNotBlank() || a.lastSeenAtMs >= b.lastSeenAtMs) a else b
                val secondary = if (primary === a) b else a
                suggestions += SuggestedDeviceMerge(
                    primary = primary,
                    secondary = secondary,
                    reason = reason
                )
            }
        }
    }
    return suggestions
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SavedDeviceProfileItemRow(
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
    onToggleTelemetryPermission: ((Boolean) -> Unit)? = null,
    onToggleClipboardPermission: ((Boolean) -> Unit)? = null
) {
    var detailsExpanded by rememberSaveable(profile.profileId) { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (detailsExpanded) 0f else -180f,
        animationSpec = tween(durationMillis = 180),
        label = "profile_row_chevron_${profile.profileId}"
    )

    val isTvProfile = profile.role == com.example.core.model.DeviceRole.TV
    val batPct = if (isTvProfile) null else {
        liveTelemetry?.batteryPercent?.takeIf { it in 0..100 }
            ?: profile.lastBatteryPercent.takeIf { it in 0..100 }
    }
    val charging = if (isTvProfile) false else if (liveTelemetry != null && liveTelemetry.batteryPercent in 0..100) {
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
    val tempC = if (isTvProfile) null else (liveTelemetry?.batteryTempC ?: profile.lastBatteryTempC)
    val teleAgeMs = maxOf(liveTelemetry?.updatedAtMs ?: 0L, profile.lastTelemetryAtMs)
    val permAllowed = (liveTelemetry?.permissionAllowed ?: true) && profile.telemetryPermissionGranted
    val isLiveOnline = isActive || isLinkConnected || isAdbEndpointActive || liveTelemetry != null
    val compactMeta = remember(profile, batPct, charging, netLabel) {
        buildList {
            profile.adbHost.takeIf { it.isNotBlank() }?.let { add(it) }
                ?: profile.hardwareModel.takeIf {
                    it.isNotBlank() && !it.equals(profile.effectiveDisplayName(), ignoreCase = true)
                }?.let { add(it) }
                ?: add(profile.role.label)
            batPct?.let { add(if (charging) "$it%+" else "$it%") }
            netLabel?.let { add(it) }
        }.joinToString(" · ")
    }
    val primaryQuickConnect: (() -> Unit)? = onConnectAdb ?: onConnectLink.takeIf { !isLinkConnected }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isActive || isLinkConnected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = if (isActive || isLinkConnected) 1.5.dp else 1.dp,
            color = if (isActive || isLinkConnected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .clickable { detailsExpanded = !detailsExpanded }
                    .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp)
                    .testTag("toggle_device_profile_${profile.profileId}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isActive || isLinkConnected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                    ) {
                        Box(
                            modifier = Modifier.size(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = profile.role.iconVector(),
                                contentDescription = profile.role.label,
                                tint = if (isActive || isLinkConnected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (isLiveOnline) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(10.dp)
                                .background(
                                    color = if (isActive || isLinkConnected || isAdbEndpointActive) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    shape = CircleShape
                                )
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = profile.effectiveDisplayName(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isActive || isLinkConnected) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = if (isActive) "ACTIVE" else "LINK",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    val showOpenWarning = isAdbStillOpen && !isAdbEndpointActive
                    if (showOpenWarning) {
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
                if (primaryQuickConnect != null) {
                    IconButton(
                        onClick = primaryQuickConnect,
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
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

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

                    Text(
                        text = profile.settingsSummary(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Primary Actions Row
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

                    // Secondary Labeled Management & Permissions Chips
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ProfileActionChip(
                            label = stringResource(R.string.saved_devices_action_info),
                            icon = Icons.Filled.Info,
                            tint = MaterialTheme.colorScheme.primary,
                            contentDescriptionText = "Info and addresses for ${profile.displayName}",
                            onClick = onShowInfo,
                            modifier = Modifier.testTag("info_device_profile_${profile.profileId}")
                        )
                        ProfileActionChip(
                            label = stringResource(R.string.saved_devices_action_edit),
                            icon = Icons.Filled.Edit,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            contentDescriptionText = "Edit ${profile.displayName}",
                            onClick = onEdit,
                            modifier = Modifier.testTag("edit_device_profile_${profile.profileId}")
                        )
                        if (onToggleTelemetryPermission != null) {
                            ProfileActionChip(
                                label = stringResource(
                                    if (permAllowed) R.string.saved_devices_action_telemetry_on
                                    else R.string.saved_devices_action_telemetry_off
                                ),
                                icon = if (permAllowed) Icons.Filled.Security else Icons.Filled.Close,
                                tint = if (permAllowed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                contentDescriptionText = if (permAllowed) {
                                    "Telemetry allowed for ${profile.displayName} — tap to revoke"
                                } else {
                                    "Telemetry revoked for ${profile.displayName} — tap to allow"
                                },
                                onClick = { onToggleTelemetryPermission(!permAllowed) },
                                modifier = Modifier.testTag("profile_telemetry_perm_${profile.profileId}")
                            )
                        }
                        if (onToggleClipboardPermission != null) {
                            val clipAllowed = profile.clipboardPermissionGranted
                            ProfileActionChip(
                                label = stringResource(
                                    if (clipAllowed) R.string.saved_devices_action_clipboard_on
                                    else R.string.saved_devices_action_clipboard_off
                                ),
                                icon = Icons.Filled.ContentPaste,
                                tint = if (clipAllowed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                contentDescriptionText = if (clipAllowed) {
                                    "Clipboard copy & paste allowed for ${profile.displayName} — tap to revoke"
                                } else {
                                    "Clipboard copy & paste revoked for ${profile.displayName} — tap to allow"
                                },
                                onClick = { onToggleClipboardPermission(!clipAllowed) },
                                modifier = Modifier.testTag("profile_clipboard_perm_${profile.profileId}")
                            )
                        }
                        if (profile.hasStreamProfile || profile.hasControllerProfile) {
                            ProfileActionChip(
                                label = stringResource(R.string.saved_devices_action_reset),
                                icon = Icons.Filled.RestartAlt,
                                tint = MaterialTheme.colorScheme.tertiary,
                                contentDescriptionText = "Clear settings for ${profile.displayName}",
                                onClick = onReset,
                                modifier = Modifier.testTag("reset_device_profile_${profile.profileId}")
                            )
                        }
                        ProfileActionChip(
                            label = stringResource(R.string.saved_devices_action_delete),
                            icon = Icons.Filled.Delete,
                            tint = MaterialTheme.colorScheme.error,
                            contentDescriptionText = "Delete ${profile.displayName}",
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_device_profile_${profile.profileId}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileActionChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    contentDescriptionText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
            labelColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = modifier.semantics {
            contentDescription = contentDescriptionText
        }
    )
}
