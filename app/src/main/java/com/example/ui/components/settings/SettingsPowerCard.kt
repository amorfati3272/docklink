package com.example.ui.components.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.power.BatteryPowerMode
import com.example.core.power.PowerBudgetState
import com.example.core.power.PowerSubsystemOverrides
import com.example.data.DockSettings
import com.example.data.TELEMETRY_INTERVAL_MINUTES_PRESETS
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingToggleChip
import com.example.ui.components.TelemetryPill
import com.example.ui.icons.filled.BatterySaver
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import androidx.compose.material3.TextButton
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.theme.MonoTextStyle
import java.util.Locale

/**
 * Detailed Battery & Power Management card:
 * - Power profile selector + live computed intervals summary
 * - Per-subsystem interval overrides (0 = Auto or custom seconds for ADB, Network, Home PC, Scan, Wear, Moonlight ABR)
 * - DockLink Fleet Telemetry sync interval & Pause Polling in Background
 */
@Composable
internal fun SettingsPowerManagementCard(
    settings: DockSettings,
    powerBudgetState: PowerBudgetState,
    onSetBatteryPowerMode: (BatteryPowerMode) -> Unit,
    onSetPowerSubsystemOverrides: (PowerSubsystemOverrides) -> Unit,
    onResetPowerSubsystemOverrides: () -> Unit,
    onSetBackgroundTelemetryIntervalMinutes: (Int) -> Unit,
    onSetPausePollingInBackground: (Boolean) -> Unit,
    onOpenPrivacyTab: () -> Unit = {}
) {
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }
    val overrides = settings.powerSubsystemOverrides

    MachinedCard(borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)) {
        SectionHeader(
            title = stringResource(R.string.settings_battery_title),
            icon = Icons.Filled.BatterySaver,
            trailing = {
                TelemetryPill(
                    label = powerBudgetState.summaryLabel,
                    dotColor = if (powerBudgetState.isLowPowerEffective) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.settings_battery_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BatteryPowerMode.entries.forEach { mode ->
                val labelRes = when (mode) {
                    BatteryPowerMode.ECO_SAVER -> R.string.battery_mode_eco
                    BatteryPowerMode.BALANCED -> R.string.battery_mode_balanced
                    BatteryPowerMode.PERFORMANCE -> R.string.battery_mode_performance
                }
                FilterChip(
                    selected = settings.batteryPowerMode == mode,
                    onClick = { onSetBatteryPowerMode(mode) },
                    label = { Text(stringResource(labelRes), maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_battery_mode_${mode.id}")
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        val modeTradeoff = when {
            powerBudgetState.isSystemPowerSave ->
                "Android Battery Saver is active — radios and telemetry automatically throttled."
            settings.batteryPowerMode == BatteryPowerMode.ECO_SAVER ->
                "Longest runtime: slower ADB/Home PC polls, compact 15s discovery window, gentle ABR."
            settings.batteryPowerMode == BatteryPowerMode.PERFORMANCE ->
                "Fastest response: rapid 5s ADB & 4s Home PC updates, 1.5s Moonlight ABR probing."
            else ->
                "Adaptive default: quick in foreground, throttled when unplugged below 20%."
        }
        Text(
            text = modeTradeoff,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))

        // Live computed telemetry intervals readout
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                fun fmtMs(ms: Long): String = if (ms < 1000L) {
                    String.format(Locale.US, "%.1fs", ms / 1000f)
                } else {
                    "${ms / 1000L}s"
                }
                Text(
                    text = "ADB ${fmtMs(powerBudgetState.adbTelemetryIntervalMs)} · Net ${fmtMs(powerBudgetState.networkRefreshIntervalMs)} · Home PC ${fmtMs(powerBudgetState.homePerfPollIntervalMs)}",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Scan ${fmtMs(powerBudgetState.discoveryTimeoutMs)} · Wear Hub ${fmtMs(powerBudgetState.wearHubPollIntervalMs)} · ABR ${String.format(Locale.US, "%.1fs", powerBudgetState.moonlightAbrIntervalMs / 1000f)}",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Collapsible fine-grained per-subsystem interval adjustments
        Surface(
            onClick = { advancedExpanded = !advancedExpanded },
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("settings_power_tuning_toggle")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (overrides.hasCustomOverrides) {
                            "Subsystem Intervals (Custom Overrides Active)"
                        } else {
                            "Subsystem Intervals (Auto by Power Mode)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Fine-tune ADB, Network, Home PC, Scan, Wear Hub & Moonlight ABR",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (advancedExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (advancedExpanded) "Collapse subsystem intervals" else "Expand subsystem intervals",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        AnimatedVisibility(visible = advancedExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SubsystemIntervalSelectorRow(
                    title = "ADB Telemetry Poll",
                    selectedSec = overrides.adbTelemetrySec,
                    presets = listOf(0, 3, 5, 10, 20, 30, 60),
                    tagPrefix = "adb",
                    onSelect = { sec -> onSetPowerSubsystemOverrides(overrides.copy(adbTelemetrySec = sec)) }
                )
                SubsystemIntervalSelectorRow(
                    title = "Network Snapshot Refresh",
                    selectedSec = overrides.networkRefreshSec,
                    presets = listOf(0, 15, 30, 45, 90, 180),
                    tagPrefix = "net",
                    onSelect = { sec -> onSetPowerSubsystemOverrides(overrides.copy(networkRefreshSec = sec)) }
                )
                SubsystemIntervalSelectorRow(
                    title = "Home PC Perf Poll",
                    selectedSec = overrides.homePerfPollSec,
                    presets = listOf(0, 3, 5, 8, 15, 30),
                    tagPrefix = "home",
                    onSelect = { sec -> onSetPowerSubsystemOverrides(overrides.copy(homePerfPollSec = sec)) }
                )
                SubsystemIntervalSelectorRow(
                    title = "Discovery Scan Window",
                    selectedSec = overrides.discoveryTimeoutSec,
                    presets = listOf(0, 10, 15, 22, 35, 60),
                    tagPrefix = "scan",
                    onSelect = { sec -> onSetPowerSubsystemOverrides(overrides.copy(discoveryTimeoutSec = sec)) }
                )
                SubsystemIntervalSelectorRow(
                    title = "Wear OS Hub Poll",
                    selectedSec = overrides.wearHubPollSec,
                    presets = listOf(0, 5, 10, 20, 30, 60),
                    tagPrefix = "wear",
                    onSelect = { sec -> onSetPowerSubsystemOverrides(overrides.copy(wearHubPollSec = sec)) }
                )
                SubsystemIntervalSelectorRow(
                    title = "Moonlight Adaptive Bitrate Probe",
                    selectedSec = overrides.moonlightAbrSec,
                    presets = listOf(0, 1, 2, 4, 8, 15),
                    tagPrefix = "abr",
                    onSelect = { sec -> onSetPowerSubsystemOverrides(overrides.copy(moonlightAbrSec = sec)) }
                )
                if (overrides.hasCustomOverrides) {
                    OutlinedButton(
                        onClick = onResetPowerSubsystemOverrides,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_power_reset_auto_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Reset All Subsystems to Auto", maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        Text(
            text = "DockLink Telemetry Sync Interval",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        if (!settings.backgroundTelemetryEnabled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Background telemetry sync is paused.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onOpenPrivacyTab,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_power_open_privacy_btn")
                ) {
                    Text("Open Privacy", maxLines = 1, softWrap = false)
                }
            }
        } else {
            Text(
                text = "Refreshes fleet battery & network status every ${settings.backgroundTelemetryIntervalMinutes} min",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TELEMETRY_INTERVAL_MINUTES_PRESETS.forEach { minutes ->
                FilterChip(
                    selected = settings.backgroundTelemetryIntervalMinutes == minutes,
                    enabled = settings.backgroundTelemetryEnabled,
                    onClick = { onSetBackgroundTelemetryIntervalMinutes(minutes) },
                    label = { Text("${minutes}m", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_telemetry_interval_${minutes}m")
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(8.dp))

        SettingToggleChip(
            label = stringResource(R.string.battery_pause_background_title),
            selected = settings.pausePollingInBackground,
            onToggle = onSetPausePollingInBackground,
            testTag = "settings_pause_polling_bg_switch"
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Stops active ADB, network, and Home PC background loops whenever DockLink leaves the screen.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SubsystemIntervalSelectorRow(
    title: String,
    selectedSec: Int,
    presets: List<Int>,
    tagPrefix: String,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { sec ->
                FilterChip(
                    selected = selectedSec == sec,
                    onClick = { onSelect(sec) },
                    label = {
                        Text(
                            text = if (sec == 0) "Auto" else "${sec}s",
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_power_${tagPrefix}_${sec}")
                )
            }
        }
    }
}
