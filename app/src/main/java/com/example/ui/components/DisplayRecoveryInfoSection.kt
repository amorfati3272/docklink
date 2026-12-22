package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.DisplayRecoveryStatus
import com.example.core.model.SavedDeviceProfile
import com.example.core.model.TargetDisplaySnapshot
import com.example.ui.DisplayRecoveryUiState
import com.example.ui.theme.MonoTextStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Display Recovery controls, status indicator, settings toggles, and diagnostics rendered
 * inside the Paired Devices -> Info dialog so all recovery functionality lives in one place.
 */
@Composable
fun DisplayRecoveryInfoSection(
    profile: SavedDeviceProfile,
    recoveryState: DisplayRecoveryUiState,
    isAdbConnected: Boolean,
    connectedEndpoint: String?,
    autoRestoreOnReconnect: Boolean,
    restoreOnIntentionalDisconnect: Boolean,
    restoreOriginalPowerState: Boolean,
    onSetAutoRestoreOnReconnect: (Boolean) -> Unit,
    onSetRestoreOnIntentionalDisconnect: (Boolean) -> Unit,
    onSetRestoreOriginalPowerState: (Boolean) -> Unit,
    onResetTargetDisplay: () -> Unit,
    onForceRestoreTargetDisplay: () -> Unit,
    onResetToDeviceDefaults: () -> Unit,
    onRefreshRecoveryStatus: () -> Unit,
    onClearSnapshotForKey: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var detailsExpanded by remember(profile.profileId) { mutableStateOf(false) }
    var showDefaultsConfirm by remember(profile.profileId) { mutableStateOf(false) }

    val snapshot: TargetDisplaySnapshot? = recoveryState.snapshotForProfile(profile)
    val isThisProfileConnected = isAdbConnected && recoveryState.isProfileConnected(profile, connectedEndpoint)

    val effectiveStatus = when {
        isThisProfileConnected -> recoveryState.status
        snapshot != null && !snapshot.commandSupport.isCoreDisplayRecoverySupported -> DisplayRecoveryStatus.UNSUPPORTED
        snapshot != null && snapshot.lastResult?.status == DisplayRecoveryStatus.RESTORATION_FAILED && snapshot.dirty ->
            DisplayRecoveryStatus.RESTORATION_FAILED
        snapshot != null && snapshot.lastResult?.status == DisplayRecoveryStatus.EXTERNAL_CHANGE_DETECTED && snapshot.dirty ->
            DisplayRecoveryStatus.EXTERNAL_CHANGE_DETECTED
        snapshot != null && snapshot.dirty -> DisplayRecoveryStatus.RESTORATION_PENDING
        else -> DisplayRecoveryStatus.ORIGINAL
    }

    val visual = recoveryVisualSpec(effectiveStatus)
    val isUnsupported = effectiveStatus == DisplayRecoveryStatus.UNSUPPORTED
    val needsForceRestore = effectiveStatus == DisplayRecoveryStatus.EXTERNAL_CHANGE_DETECTED ||
        effectiveStatus == DisplayRecoveryStatus.UNVERIFIED_DEVICE
    val canRunRemoteAction = isThisProfileConnected && !recoveryState.isResetting && !isUnsupported

    if (showDefaultsConfirm) {
        AlertDialog(
            onDismissRequest = { showDefaultsConfirm = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text(stringResource(R.string.recovery_defaults_confirm_title)) },
            text = { Text(stringResource(R.string.recovery_defaults_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDefaultsConfirm = false
                        onResetToDeviceDefaults()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("info_recovery_confirm_defaults_button")
                ) {
                    Text(stringResource(R.string.recovery_defaults_confirm_button))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDefaultsConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Section header + on-demand refresh
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.recovery_section_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (isThisProfileConnected) {
                IconButton(
                    onClick = onRefreshRecoveryStatus,
                    modifier = Modifier.testTag("info_recovery_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.recovery_cd_refresh),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Compact status badge
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = visual.containerColor,
            border = BorderStroke(1.dp, visual.accentColor.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("info_recovery_status_badge")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = visual.icon,
                    contentDescription = visual.label,
                    tint = visual.accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = visual.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = visual.onContainerColor
                    )
                    val subtitle = when {
                        effectiveStatus == DisplayRecoveryStatus.EXTERNAL_CHANGE_DETECTED ->
                            stringResource(R.string.recovery_external_conflict_hint)
                        effectiveStatus == DisplayRecoveryStatus.UNVERIFIED_DEVICE ->
                            stringResource(R.string.recovery_unverified_hint)
                        effectiveStatus == DisplayRecoveryStatus.RESTORATION_PENDING && !isThisProfileConnected ->
                            stringResource(R.string.recovery_offline_queued_hint)
                        snapshot != null -> snapshot.summaryLabel()
                        else -> stringResource(R.string.recovery_no_snapshot)
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = visual.onContainerColor.copy(alpha = 0.9f)
                    )
                }
            }
        }

        // Action buttons
        val primaryLabel = when {
            recoveryState.isResetting -> stringResource(R.string.recovery_action_resetting)
            needsForceRestore -> stringResource(R.string.recovery_action_force_restore)
            effectiveStatus == DisplayRecoveryStatus.RESTORATION_FAILED -> stringResource(R.string.recovery_action_retry)
            else -> stringResource(R.string.recovery_action_reset_target)
        }
        Button(
            onClick = {
                if (needsForceRestore) onForceRestoreTargetDisplay() else onResetTargetDisplay()
            },
            enabled = canRunRemoteAction,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("info_recovery_reset_target_button")
        ) {
            Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(primaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        OutlinedButton(
            onClick = { showDefaultsConfirm = true },
            enabled = canRunRemoteAction,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("info_recovery_device_defaults_button")
        ) {
            Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                stringResource(R.string.recovery_action_device_defaults),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Recovery settings switches
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            RecoverySwitchRow(
                label = stringResource(R.string.recovery_toggle_auto_reconnect),
                checked = autoRestoreOnReconnect,
                onCheckedChange = onSetAutoRestoreOnReconnect,
                testTag = "info_recovery_auto_reconnect_switch"
            )
            RecoverySwitchRow(
                label = stringResource(R.string.recovery_toggle_on_disconnect),
                checked = restoreOnIntentionalDisconnect,
                onCheckedChange = onSetRestoreOnIntentionalDisconnect,
                testTag = "info_recovery_on_disconnect_switch"
            )
            RecoverySwitchRow(
                label = stringResource(R.string.recovery_toggle_power_state),
                checked = restoreOriginalPowerState,
                onCheckedChange = onSetRestoreOriginalPowerState,
                testTag = "info_recovery_power_state_switch"
            )
        }

        // Expandable recovery details & last result
        FilledTonalButton(
            onClick = { detailsExpanded = !detailsExpanded },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("info_recovery_details_toggle_button")
        ) {
            Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (detailsExpanded) {
                    stringResource(R.string.recovery_details_hide)
                } else {
                    stringResource(R.string.recovery_details_show)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        AnimatedVisibility(visible = detailsExpanded) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (snapshot == null) {
                        Text(
                            text = stringResource(R.string.recovery_no_snapshot),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val identity = snapshot.resolvedIdentity()
                        DetailRow("Identity", identity.displayLabel())
                        if (identity.adbSerial.isNotBlank()) {
                            DetailRow("ADB Serial", identity.adbSerial)
                        }
                        if (identity.androidId.isNotBlank()) {
                            DetailRow("Android ID", identity.androidId)
                        }
                        DetailRow("Display ID", snapshot.displayId.toString())
                        DetailRow("Physical Size", snapshot.physicalSize ?: "Unknown")
                        DetailRow(
                            "Saved Size Override",
                            snapshot.overrideSize ?: "None (physical default)"
                        )
                        DetailRow(
                            "Physical Density",
                            snapshot.physicalDensity?.let { "$it DPI" } ?: "Unknown"
                        )
                        DetailRow(
                            "Saved Density Override",
                            snapshot.overrideDensity?.let { "$it DPI" } ?: "None (physical default)"
                        )
                        snapshot.overlayDisplayDevices?.let {
                            DetailRow("Saved Overlay", it)
                        }
                        snapshot.displayPowerOn?.let {
                            DetailRow("Original Power", if (it) "On" else "Off")
                        }
                        if (snapshot.capturedAtMs > 0L) {
                            DetailRow("Captured", formatTimestamp(snapshot.capturedAtMs))
                        }
                        snapshot.lastAppliedState?.let { applied ->
                            DetailRow("Last Applied", applied.summaryLabel())
                        }
                        if (recoveryState.conflictProperties.isNotEmpty() && isThisProfileConnected) {
                            DetailRow(
                                "Conflicts",
                                recoveryState.conflictProperties.joinToString { it.label }
                            )
                        }
                        val unsupported = snapshot.commandSupport.unsupportedReasons
                        if (unsupported.isNotEmpty()) {
                            DetailRow("Unsupported", unsupported.joinToString("; "))
                        }
                        val lastRes = (if (isThisProfileConnected) recoveryState.lastResult else null)
                            ?: snapshot.lastResult
                        if (lastRes != null) {
                            DetailRow(
                                "Last Result",
                                "${lastRes.reason.ifBlank { "Recovery" }}: ${lastRes.summary}"
                            )
                            lastRes.error?.let { err ->
                                DetailRow("Error", err)
                            }
                            if (lastRes.outcomes.isNotEmpty()) {
                                val summary = lastRes.outcomes.joinToString("\n") { oc ->
                                    val mark = if (oc.success) "OK" else "FAIL"
                                    "[$mark] ${oc.property.label}: ${oc.attemptedValue}" +
                                        (oc.actualValue?.let { " -> $it" } ?: "")
                                }
                                DetailRow("Properties", summary)
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        TextButton(
                            onClick = { onClearSnapshotForKey(snapshot.journalKey()) },
                            modifier = Modifier
                                .align(Alignment.End)
                                .heightIn(min = 48.dp)
                                .testTag("info_recovery_clear_snapshot_button")
                        ) {
                            Text(
                                text = stringResource(R.string.recovery_action_clear_snapshot),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecoverySwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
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

private data class RecoveryVisualSpec(
    val label: String,
    val icon: ImageVector,
    val accentColor: Color,
    val containerColor: Color,
    val onContainerColor: Color
)

@Composable
private fun recoveryVisualSpec(status: DisplayRecoveryStatus): RecoveryVisualSpec = when (status) {
    DisplayRecoveryStatus.ORIGINAL -> RecoveryVisualSpec(
        label = stringResource(R.string.recovery_status_original),
        icon = Icons.Filled.CheckCircle,
        accentColor = MaterialTheme.colorScheme.secondary,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        onContainerColor = MaterialTheme.colorScheme.onSecondaryContainer
    )
    DisplayRecoveryStatus.MODIFIED -> RecoveryVisualSpec(
        label = stringResource(R.string.recovery_status_modified),
        icon = Icons.Filled.RestartAlt,
        accentColor = MaterialTheme.colorScheme.primary,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        onContainerColor = MaterialTheme.colorScheme.onPrimaryContainer
    )
    DisplayRecoveryStatus.RESTORATION_PENDING -> RecoveryVisualSpec(
        label = stringResource(R.string.recovery_status_pending),
        icon = Icons.Filled.Sync,
        accentColor = MaterialTheme.colorScheme.tertiary,
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        onContainerColor = MaterialTheme.colorScheme.onTertiaryContainer
    )
    DisplayRecoveryStatus.RESTORATION_FAILED -> RecoveryVisualSpec(
        label = stringResource(R.string.recovery_status_failed),
        icon = Icons.Filled.Warning,
        accentColor = MaterialTheme.colorScheme.error,
        containerColor = MaterialTheme.colorScheme.errorContainer,
        onContainerColor = MaterialTheme.colorScheme.onErrorContainer
    )
    DisplayRecoveryStatus.EXTERNAL_CHANGE_DETECTED -> RecoveryVisualSpec(
        label = stringResource(R.string.recovery_status_external),
        icon = Icons.Filled.Warning,
        accentColor = MaterialTheme.colorScheme.tertiary,
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        onContainerColor = MaterialTheme.colorScheme.onTertiaryContainer
    )
    DisplayRecoveryStatus.UNSUPPORTED -> RecoveryVisualSpec(
        label = stringResource(R.string.recovery_status_unsupported),
        icon = Icons.Filled.Info,
        accentColor = MaterialTheme.colorScheme.outline,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        onContainerColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
    DisplayRecoveryStatus.UNVERIFIED_DEVICE -> RecoveryVisualSpec(
        label = stringResource(R.string.recovery_status_unverified),
        icon = Icons.Filled.Warning,
        accentColor = MaterialTheme.colorScheme.error,
        containerColor = MaterialTheme.colorScheme.errorContainer,
        onContainerColor = MaterialTheme.colorScheme.onErrorContainer
    )
}

private fun formatTimestamp(timestampMs: Long): String =
    runCatching {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(timestampMs))
    }.getOrDefault(timestampMs.toString())
