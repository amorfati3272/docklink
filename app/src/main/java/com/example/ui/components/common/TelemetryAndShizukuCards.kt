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
import com.example.ui.icons.filled.BatteryChargingFull
import com.example.ui.icons.filled.BatteryStd
import com.example.ui.icons.filled.FolderOpen
import com.example.ui.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.Speed
import com.example.ui.icons.filled.Thermostat
import com.example.ui.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.adb.ShizukuStatus
import com.example.core.model.DeviceTelemetry
import com.example.ui.theme.MonoTextStyle

/**
 * Ephemeral live target telemetry card. Shown only while connected and cleared on disconnect —
 * values are never collected or persisted to disk.
 */
@Composable
fun LiveTargetTelemetryCard(
    telemetry: DeviceTelemetry,
    endpointLabel: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.section_live_telemetry),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Live only • not saved",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!telemetry.isTv) {
                    val battLabel = if (telemetry.batteryLevel >= 0) "${telemetry.batteryLevel}%" else "--"
                    TelemetryMetricTile(
                        icon = if (telemetry.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                        label = if (telemetry.isCharging) "CHG" else "BAT",
                        value = battLabel,
                        accent = when {
                            telemetry.batteryLevel in 0..19 -> MaterialTheme.colorScheme.error
                            telemetry.isCharging -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                TelemetryMetricTile(
                    icon = Icons.Filled.Thermostat,
                    label = "TEMP",
                    value = telemetry.tempC?.let { "${"%.1f".format(it)}°C" } ?: "--",
                    accent = when {
                        (telemetry.tempC ?: 0f) >= 43f -> MaterialTheme.colorScheme.error
                        (telemetry.tempC ?: 0f) >= 38f -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.weight(1f)
                )
                TelemetryMetricTile(
                    icon = Icons.Filled.Speed,
                    label = "CPU",
                    value = telemetry.cpuUsagePct?.let { "$it%" } ?: "--",
                    accent = when {
                        (telemetry.cpuUsagePct ?: 0) >= 85 -> MaterialTheme.colorScheme.error
                        (telemetry.cpuUsagePct ?: 0) >= 60 -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.secondary
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val ramUsed = telemetry.ramUsedMb
                val ramTotal = telemetry.ramTotalMb
                val ramPct = if (ramUsed != null && ramTotal != null && ramTotal > 0) {
                    (ramUsed.toFloat() / ramTotal.toFloat()).coerceIn(0f, 1f)
                } else null

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1.6f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                Text("RAM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = if (ramUsed != null && ramTotal != null) {
                                    "${"%.1f".format(ramUsed / 1024f)} / ${"%.1f".format(ramTotal / 1024f)} GB"
                                } else "--",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (ramPct != null) {
                            LinearProgressIndicator(
                                progress = { ramPct },
                                color = when {
                                    ramPct >= 0.9f -> MaterialTheme.colorScheme.error
                                    ramPct >= 0.75f -> MaterialTheme.colorScheme.tertiary
                                    else -> MaterialTheme.colorScheme.primary
                                },
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                            )
                        }
                    }
                }

                TelemetryMetricTile(
                    icon = Icons.Filled.Timer,
                    label = "UP",
                    value = telemetry.uptimeLabel,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(0.9f)
                )
            }

            if (endpointLabel.isNotBlank()) {
                Text(
                    text = "Endpoint: $endpointLabel • ${telemetry.androidVersion} • ${telemetry.resolution}",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TelemetryMetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = value,
                style = MonoTextStyle,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ShizukuStatusCard(
    status: ShizukuStatus,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onPairEmbeddedLocalAdb: (pairingPort: Int, pairingCode: String) -> Unit = { _, _ -> },
    onConnectEmbeddedLocalAdb: (connectPort: Int) -> Unit = {},
    onAutoConnectEmbeddedLocalAdb: (() -> Unit)? = null,
    onDisconnectEmbeddedLocalAdb: () -> Unit = {},
    installStatus: String? = null,
    isInstallingApk: Boolean = false,
    onPickApkToInstallViaShizuku: () -> Unit = {},
    onRunLocalAdbShell: suspend (String) -> Result<String> = {
        Result.failure(IllegalStateException("Local ADB bridge unavailable"))
    },
    isRemoteAdbReady: Boolean = false,
    remoteEndpointLabel: String? = null,
    onRunRemoteAdbShell: (suspend (String) -> Result<String>)? = null,
    onPickApkForRemoteAdb: (() -> Unit)? = null,
    showExperimentalToolbox: Boolean = true,
    modifier: Modifier = Modifier
) {
    var connectPortText by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf("5555")
    }
    var showPairingFields by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(false)
    }
    var pairingPortText by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf("")
    }
    var pairingCodeText by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf("")
    }

    val stateLabel = when {
        status.isExternalShizukuReady -> "SHIZUKU ${status.versionLabel}"
        status.embeddedAdbConnected -> "LOCAL ADB"
        status.isBinderAlive -> "GRANT NEEDED"
        status.embeddedAdbBusy -> "WORKING…"
        else -> "INACTIVE"
    }
    val stateColor = when {
        status.isReady -> MaterialTheme.colorScheme.secondary
        status.isBinderAlive || status.embeddedAdbBusy -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outline
    }

    MachinedCard(
        modifier = modifier,
        borderColor = if (status.isReady) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
    ) {
        SectionHeader(
            title = stringResource(R.string.section_embedded_shizuku),
            icon = Icons.Filled.Security,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TelemetryPill(label = stateLabel, dotColor = stateColor)
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("shizuku_refresh_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh privileged bridge status", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = when {
                status.isExternalShizukuReady -> "External Shizuku binder active (UID ${status.uid}). Local shell & Moonlight Host input injection ready."
                status.embeddedAdbConnected -> "Local ADB active on ${status.embeddedAdbEndpoint} (UID 2000). Local shell & Moonlight Host input injection ready without external Shizuku."
                status.isBinderAlive -> "External Shizuku is running — grant permission below, or connect DockLink's Local ADB."
                else -> "Local ADB bridge via on-device Wireless Debugging (127.0.0.1). Pair once in Developer Options, then connect the Wireless Debugging port."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        status.lastError?.takeIf { it.isNotBlank() }?.let { errText ->
            Spacer(Modifier.height(6.dp))
            Text(
                text = errText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(Modifier.height(10.dp))

        if (status.embeddedAdbConnected) {
            DockCompactOutlinedButton(
                onClick = onDisconnectEmbeddedLocalAdb,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("embedded_shizuku_disconnect_button")
            ) {
                Text("Disconnect Local ADB (${status.embeddedAdbEndpoint})", fontWeight = FontWeight.Bold)
            }
        } else {
            if (onAutoConnectEmbeddedLocalAdb != null) {
                DockCompactPrimaryButton(
                    onClick = onAutoConnectEmbeddedLocalAdb,
                    enabled = !status.embeddedAdbBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("embedded_shizuku_auto_connect_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (status.embeddedAdbBusy) "Finding Port…" else "Auto-Connect Local ADB",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.material3.OutlinedTextField(
                    value = connectPortText,
                    onValueChange = { connectPortText = it.filter(Char::isDigit).take(5) },
                    label = { Text("127.0.0.1 Port") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("embedded_shizuku_port_input")
                )
                DockCompactOutlinedButton(
                    onClick = {
                        val port = connectPortText.toIntOrNull() ?: 5555
                        onConnectEmbeddedLocalAdb(port)
                    },
                    enabled = !status.embeddedAdbBusy,
                    modifier = Modifier.testTag("embedded_shizuku_connect_button")
                ) {
                    Text(if (status.embeddedAdbBusy) "…" else "Connect", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(6.dp))
            androidx.compose.material3.TextButton(
                onClick = { showPairingFields = !showPairingFields },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("embedded_shizuku_toggle_pair_button")
            ) {
                Text(if (showPairingFields) "Hide Local Pairing" else "First Time? Pair Local Wireless Debugging")
            }

            if (showPairingFields) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    androidx.compose.material3.OutlinedTextField(
                        value = pairingPortText,
                        onValueChange = { pairingPortText = it.filter(Char::isDigit).take(5) },
                        label = { Text("Pair Port") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("embedded_shizuku_pair_port_input")
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = pairingCodeText,
                        onValueChange = { pairingCodeText = it.filter(Char::isDigit).take(6) },
                        label = { Text("6-Digit Code") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("embedded_shizuku_pair_code_input")
                    )
                }
                Spacer(Modifier.height(8.dp))
                DockCompactOutlinedButton(
                    onClick = {
                        val pPort = pairingPortText.toIntOrNull() ?: 0
                        onPairEmbeddedLocalAdb(pPort, pairingCodeText)
                    },
                    enabled = !status.embeddedAdbBusy && pairingPortText.isNotBlank() && pairingCodeText.length == 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("embedded_shizuku_pair_submit_button")
                ) {
                    Text("Pair 127.0.0.1 Wireless Debugging", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (status.isBinderAlive && !status.isPermissionGranted) {
            Spacer(Modifier.height(10.dp))
            DockCompactPrimaryButton(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shizuku_grant_permission_button")
            ) {
                Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Grant External Shizuku Permission", fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(10.dp))
        DockCompactOutlinedButton(
            onClick = onPickApkToInstallViaShizuku,
            enabled = status.isReady && !isInstallingApk,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("shizuku_install_apk_play_tag_button")
        ) {
            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(
                    if (isInstallingApk) R.string.action_shizuku_installing_apk
                    else R.string.action_shizuku_install_apk_play_tag
                ),
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.shizuku_install_apk_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        AnimatedVisibility(
            visible = !installStatus.isNullOrBlank(),
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                Text(
                    text = installStatus.orEmpty(),
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("shizuku_install_apk_status")
                )
            }
        }

        if (showExperimentalToolbox) {
            Spacer(Modifier.height(12.dp))
            com.example.ui.components.hub.LocalAdbExperimentalToolboxSection(
                isReady = status.isReady,
                isInstallingApk = isInstallingApk,
                installStatus = installStatus,
                onPickApkToInstallViaShizuku = onPickApkToInstallViaShizuku,
                onRunLocalAdbShell = onRunLocalAdbShell,
                isRemoteAdbReady = isRemoteAdbReady,
                remoteEndpointLabel = remoteEndpointLabel,
                onRunRemoteAdbShell = onRunRemoteAdbShell,
                onPickApkForRemoteAdb = onPickApkForRemoteAdb,
                testTagPrefix = "hub_local_adb"
            )
        }
    }
}
