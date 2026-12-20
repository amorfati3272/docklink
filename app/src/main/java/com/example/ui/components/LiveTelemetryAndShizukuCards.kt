package com.example.ui.components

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
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

            // RAM & Uptime row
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
    modifier: Modifier = Modifier
) {
    val stateLabel = when {
        status.isReady -> "ACTIVE ${status.versionLabel}"
        status.isBinderAlive -> "GRANT NEEDED"
        status.isInstalled -> "STOPPED"
        else -> "NOT INSTALLED"
    }
    val stateColor = when {
        status.isReady -> MaterialTheme.colorScheme.secondary
        status.isBinderAlive -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outline
    }

    MachinedCard(
        modifier = modifier,
        borderColor = if (status.isReady) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
    ) {
        SectionHeader(
            title = stringResource(R.string.section_shizuku_bridge),
            icon = Icons.Filled.Security,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TelemetryPill(label = stateLabel, dotColor = stateColor)
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("shizuku_refresh_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh Shizuku status", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = when {
                status.isReady -> "Local Shizuku binder authorized (UID ${status.uid}). DockLink can run local shell tasks without looping back over TCP ADB."
                status.isBinderAlive -> "Shizuku service is running. Grant permission so DockLink can use the local privileged bridge."
                status.isInstalled -> "Shizuku is installed but not running. Start Shizuku via Wireless Debugging to enable local bridge mode."
                else -> "Optional: Install Shizuku to allow DockLink local privileged shell control without pairing back to this device."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (status.isBinderAlive && !status.isPermissionGranted) {
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("shizuku_grant_permission_button")
            ) {
                Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Grant Shizuku Permission", fontWeight = FontWeight.Bold)
            }
        }
    }
}
