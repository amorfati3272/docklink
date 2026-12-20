package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import com.example.core.model.DeviceRole
import com.example.core.model.SavedDeviceProfile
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
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    var editingProfile by remember { mutableStateOf<SavedDeviceProfile?>(null) }

    editingProfile?.let { target ->
        var draftName by remember(target.profileId) { mutableStateOf(target.displayName) }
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
                                    Text(other.displayName, maxLines = 1)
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

    MachinedCard(modifier = modifier) {
        SectionHeader(
            title = "${stringResource(R.string.section_device_profiles)} (${profiles.size})",
            icon = Icons.Filled.BookmarkAdded,
            trailing = {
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
                        contentDescription = if (expanded) "Collapse device profiles" else "Expand device profiles",
                        modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }
                    )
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
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (profiles.isEmpty()) {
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
                        SavedDeviceProfileItemRow(
                            profile = profile,
                            isActive = isActive || isAdbEndpointActive,
                            isAdbEndpointActive = isAdbEndpointActive,
                            onConnectAdb = onConnectAdb?.takeIf { profile.adbHost.isNotBlank() }?.let { cb ->
                                { cb(profile) }
                            },
                            onApply = { onApplyProfile(profile) },
                            onSaveCurrent = { onSaveCurrentToProfile(profile.profileId) },
                            onEdit = { editingProfile = profile },
                            onReset = { onResetSettings(profile.profileId) },
                            onDelete = { onDeleteProfile(profile.profileId) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedDeviceProfileItemRow(
    profile: SavedDeviceProfile,
    isActive: Boolean,
    isAdbEndpointActive: Boolean = false,
    onConnectAdb: (() -> Unit)? = null,
    onApply: () -> Unit,
    onSaveCurrent: () -> Unit,
    onEdit: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit
) {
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = profile.role.iconVector(),
                    contentDescription = profile.role.label,
                    tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            Text(
                                text = profile.role.shortBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        if (isActive) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    Text(
                        text = profile.identitySummary(),
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Summary text on left + 48dp management icon buttons on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = profile.settingsSummary(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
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

            // Full-width primary action row (1-tap Connect ADB when available, plus Apply & Save)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onConnectAdb != null) {
                    FilledTonalButton(
                        onClick = onConnectAdb,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.1f)
                            .heightIn(min = 48.dp)
                            .testTag("connect_device_profile_${profile.profileId}")
                    ) {
                        Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isAdbEndpointActive) "Reconnect" else stringResource(R.string.action_connect),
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
