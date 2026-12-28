package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.TargetAppEntry
import com.example.ui.icons.filled.Apps
import com.example.ui.icons.filled.Fullscreen
import com.example.ui.icons.filled.PhoneAndroid
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.theme.MonoTextStyle

/**
 * Fixed-height single horizontal strip for Virtual Display / Local ADB Dock mode.
 * Keeping this row at a constant 48.dp prevents vertical layout jump when toggling
 * single-app mode, fullscreen, landscape, or gamepad controls.
 */
@Composable
internal fun VirtualDisplaySteadyRow(
    isLocalAdb: Boolean,
    singleAppMode: Boolean,
    desktopMode: Boolean = false,
    selectedAppLabel: String,
    isLandscapeActive: Boolean,
    isGamepadActive: Boolean,
    isStreaming: Boolean,
    onSelectPlainDisplay: () -> Unit = {},
    onToggleDesktopMode: () -> Unit = {},
    onOpenAppPicker: () -> Unit,
    onToggleSingleAppMode: () -> Unit,
    onEnterFullScreen: () -> Unit,
    onToggleLandscape: () -> Unit,
    onOpenGamepad: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPlainDisplay = !singleAppMode && !desktopMode && selectedAppLabel.isBlank()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isLocalAdb) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                modifier = Modifier.testTag("vd_local_adb_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhoneAndroid,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.dock_local_adb_badge),
                        style = MonoTextStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        FilterChip(
            selected = isPlainDisplay,
            onClick = onSelectPlainDisplay,
            leadingIcon = if (isPlainDisplay) {
                {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else {
                null
            },
            label = {
                Text(
                    text = stringResource(R.string.dock_vd_new_display_chip),
                    maxLines = 1,
                    softWrap = false
                )
            },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("vd_plain_display_chip")
        )

        FilterChip(
            selected = desktopMode,
            onClick = onToggleDesktopMode,
            leadingIcon = if (desktopMode) {
                {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else {
                null
            },
            label = {
                Text(
                    text = stringResource(R.string.dock_vd_desktop_chip),
                    maxLines = 1,
                    softWrap = false
                )
            },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("vd_desktop_chip")
        )

        FilterChip(
            selected = singleAppMode,
            onClick = onToggleSingleAppMode,
            leadingIcon = if (singleAppMode) {
                {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else {
                null
            },
            label = {
                Text(
                    text = stringResource(R.string.dock_single_app_chip),
                    maxLines = 1,
                    softWrap = false
                )
            },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("vd_single_app_chip")
        )

        FilterChip(
            selected = selectedAppLabel.isNotBlank(),
            onClick = onOpenAppPicker,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Apps,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = {
                Text(
                    text = selectedAppLabel.ifBlank { stringResource(R.string.dock_pick_app_chip) },
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("vd_pick_app_chip")
        )

        FilterChip(
            selected = isGamepadActive,
            onClick = onOpenGamepad,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.SportsEsports,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = {
                Text(
                    text = stringResource(R.string.dock_action_gamepad),
                    maxLines = 1,
                    softWrap = false
                )
            },
            colors = if (isStreaming && isGamepadActive) {
                FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            } else {
                FilterChipDefaults.filterChipColors()
            },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("vd_gamepad_chip")
        )

        FilterChip(
            selected = isLandscapeActive,
            onClick = onToggleLandscape,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.ScreenRotation,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = {
                Text(
                    text = stringResource(
                        if (isLandscapeActive) R.string.dock_action_portrait else R.string.dock_action_landscape
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("vd_landscape_chip")
        )

        FilterChip(
            selected = false,
            onClick = onEnterFullScreen,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Fullscreen,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = {
                Text(
                    text = stringResource(R.string.dock_action_fullscreen),
                    maxLines = 1,
                    softWrap = false
                )
            },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("vd_fullscreen_chip")
        )
    }
}

/**
 * Dialog for picking a single app to run inside the --new-display viewport.
 * Uses ADB-discovered [targetApps] first and, on Local ADB, falls back to standard
 * ACTION_MAIN/CATEGORY_LAUNCHER queries (no QUERY_ALL_PACKAGES permission needed).
 */
@Composable
internal fun VirtualDisplaySingleAppDialog(
    isLocalAdb: Boolean,
    targetApps: List<TargetAppEntry>,
    isLoadingApps: Boolean,
    selectedPackage: String,
    onRefreshApps: () -> Unit,
    onSelectApp: (packageName: String, label: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }

    val localLauncherApps = remember(isLocalAdb, context) {
        if (!isLocalAdb) return@remember emptyList()
        runCatching {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, 0)
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == context.packageName) return@mapNotNull null
                    val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                    TargetAppEntry(
                        packageName = pkg,
                        label = label,
                        category = TargetAppEntry.Category.OTHER
                    )
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        }.getOrDefault(emptyList())
    }

    val allApps = remember(targetApps, localLauncherApps) {
        if (targetApps.isNotEmpty()) targetApps else localLauncherApps
    }

    val filteredApps = remember(allApps, query) {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) allApps
        else allApps.filter {
            it.label.lowercase().contains(needle) || it.packageName.lowercase().contains(needle)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Apps,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.dock_single_app_dialog_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.dock_single_app_dialog_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(stringResource(R.string.dock_single_app_search_hint)) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        } else {
                            null
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vd_app_picker_search")
                    )
                    IconButton(
                        onClick = onRefreshApps,
                        modifier = Modifier.testTag("vd_app_picker_refresh")
                    ) {
                        if (isLoadingApps) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.dock_single_app_refresh)
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item(key = "__none__") {
                        val selected = selectedPackage.isBlank()
                        Surface(
                            onClick = {
                                onSelectApp("", "")
                                onDismiss()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("vd_app_picker_none")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.dock_single_app_none_option),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (filteredApps.isEmpty() && !isLoadingApps) {
                        item(key = "__empty__") {
                            Text(
                                text = stringResource(R.string.dock_single_app_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)
                            )
                        }
                    }

                    items(filteredApps, key = { it.packageName }) { app ->
                        val selected = app.packageName == selectedPackage
                        Surface(
                            onClick = {
                                onSelectApp(app.packageName, app.label)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("vd_app_picker_item_${app.packageName}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (selected) {
                                    Spacer(Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("vd_app_picker_close")
            ) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
