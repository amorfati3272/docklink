package com.example.ui.components.hub

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.DockMotion
import com.example.ui.icons.automirrored.filled.NavigateNext
import com.example.ui.icons.filled.Bolt
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore

/**
 * Shizuku-Next inspired "Experimental Features" 20-tool toolbox that runs over either:
 * - Local ADB / Shizuku (Hub -> Administration -> Local ADB), OR
 * - Remote ADB (Link -> Power & System -> Remote ADB Toolbox, or via target switcher in Hub).
 */
@Composable
fun LocalAdbExperimentalToolboxSection(
    isReady: Boolean,
    isInstallingApk: Boolean,
    installStatus: String?,
    onPickApkToInstallViaShizuku: () -> Unit,
    onRunLocalAdbShell: LocalAdbShellExecutor,
    modifier: Modifier = Modifier,
    // Optional dual-target support (so Hub Local ADB can also toggle straight to connected Remote ADB)
    isRemoteAdbReady: Boolean = false,
    remoteEndpointLabel: String? = null,
    onRunRemoteAdbShell: LocalAdbShellExecutor? = null,
    onPickApkForRemoteAdb: (() -> Unit)? = null,
    // Optional overrides when embedded directly in Remote ADB (Link screen)
    titleOverride: String? = null,
    subtitleOverride: String? = null,
    targetBadgeOverride: String? = null,
    notReadyHintOverride: String? = null,
    testTagPrefix: String = "local_adb"
) {
    var expanded by rememberSaveable(testTagPrefix) { mutableStateOf(false) }
    var searchQuery by rememberSaveable(testTagPrefix) { mutableStateOf("") }
    var useRemoteTarget by rememberSaveable(testTagPrefix) { mutableStateOf(false) }
    var activeTool by remember { mutableStateOf<LocalAdbToolId?>(null) }
    var initialPackage by remember { mutableStateOf("") }

    val supportsTargetSwitch = onRunRemoteAdbShell != null
    val effectiveRemote = supportsTargetSwitch && useRemoteTarget
    val effectiveReady = if (effectiveRemote) isRemoteAdbReady else isReady
    val effectiveShell: LocalAdbShellExecutor = if (effectiveRemote && onRunRemoteAdbShell != null) {
        onRunRemoteAdbShell
    } else {
        onRunLocalAdbShell
    }
    val effectivePickApk: () -> Unit = if (effectiveRemote && onPickApkForRemoteAdb != null) {
        onPickApkForRemoteAdb
    } else {
        onPickApkToInstallViaShizuku
    }
    val effectiveTargetBadge = targetBadgeOverride ?: if (effectiveRemote) {
        remoteEndpointLabel?.takeIf { it.isNotBlank() }?.let { "Remote $it" } ?: stringResource(R.string.remote_adb_badge)
    } else {
        stringResource(R.string.local_adb_badge)
    }
    val effectiveNotReadyHint = notReadyHintOverride ?: if (effectiveRemote) {
        stringResource(R.string.remote_adb_connect_first_hint)
    } else {
        stringResource(R.string.local_adb_connect_first_hint)
    }

    val allTools = remember { LocalAdbToolId.entries }

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                1.dp,
                if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable { expanded = !expanded }
                .testTag("${testTagPrefix}_experimental_toggle")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleOverride ?: stringResource(R.string.local_adb_experimental_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitleOverride ?: stringResource(R.string.local_adb_experimental_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${allTools.size}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse tools" else "Expand tools",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (supportsTargetSwitch) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !useRemoteTarget,
                            onClick = { useRemoteTarget = false },
                            label = {
                                Text(
                                    text = stringResource(R.string.local_adb_target_chip),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("${testTagPrefix}_target_local")
                        )
                        FilterChip(
                            selected = useRemoteTarget,
                            onClick = { useRemoteTarget = true },
                            label = {
                                Text(
                                    text = if (isRemoteAdbReady && !remoteEndpointLabel.isNullOrBlank()) {
                                        "${stringResource(R.string.remote_adb_target_chip)} • $remoteEndpointLabel"
                                    } else {
                                        stringResource(R.string.remote_adb_target_chip)
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("${testTagPrefix}_target_remote")
                        )
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text(stringResource(R.string.local_adb_experimental_search_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${testTagPrefix}_experimental_search")
                )

                val query = searchQuery.trim().lowercase()
                allTools.forEach { tool ->
                    val title = stringResource(tool.titleRes)
                    val subtitle = stringResource(tool.subtitleRes)
                    if (query.isEmpty() || title.lowercase().contains(query) || subtitle.lowercase().contains(query)) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable {
                                    initialPackage = ""
                                    activeTool = tool
                                }
                                .testTag("${testTagPrefix}_tool_row_${tool.testTagId}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = tool.icon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.NavigateNext,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
            }
        }
    }

    activeTool?.let { selected ->
        LocalAdbToolDetailDialog(
            tool = selected,
            initialPackage = initialPackage,
            isReady = effectiveReady,
            isInstallingApk = isInstallingApk,
            installStatus = installStatus,
            onPickApkToInstallViaShizuku = effectivePickApk,
            onRunShell = effectiveShell,
            onSwitchTool = { targetTool, pkg ->
                initialPackage = pkg
                activeTool = targetTool
            },
            onDismiss = { activeTool = null },
            targetBadge = effectiveTargetBadge,
            notReadyHint = effectiveNotReadyHint
        )
    }
}
