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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.model.ResolutionLabelStyle
import com.example.core.model.ResolutionTier
import com.example.core.model.StreamConfig
import com.example.data.DockSettings
import com.example.data.local.SessionLogEntity
import com.example.ui.DockUiState
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingToggleChip
import com.example.ui.components.SettingToggleChipFlow
import com.example.ui.components.TelemetryPill
import com.example.ui.components.ToggleChipSpec
import com.example.ui.icons.filled.DeleteSweep
import com.example.ui.icons.filled.DisplaySettings
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Gavel
import com.example.ui.icons.filled.Memory
import com.example.ui.icons.filled.MonitorHeart
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.icons.filled.Tune
import com.example.ui.theme.MonoTextStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun SettingsSessionSafetyCard(
    settings: DockSettings,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetAutoReconnectAdb: (Boolean) -> Unit,
    onSetAutoReconnectHid: (Boolean) -> Unit
) {
    MachinedCard {
        SectionHeader(
            title = stringResource(R.string.settings_session_safety_title),
            icon = Icons.Filled.DisplaySettings
        )
        Spacer(Modifier.height(8.dp))
        SettingToggleChipFlow(
            items = listOf(
                ToggleChipSpec(
                    label = "Keep Dock Awake",
                    selected = settings.keepScreenOn,
                    onToggle = onSetKeepScreenOn,
                    testTag = "settings_keep_awake_switch"
                ),
                ToggleChipSpec(
                    label = "Auto-Reconnect ADB",
                    selected = settings.autoReconnectAdbOnLaunch,
                    onToggle = onSetAutoReconnectAdb,
                    testTag = "settings_auto_reconnect_adb_switch"
                ),
                ToggleChipSpec(
                    label = "Auto-Reconnect BT HID",
                    selected = settings.autoReconnectHidOnResume,
                    onToggle = onSetAutoReconnectHid,
                    testTag = "settings_auto_reconnect_hid_switch"
                )
            )
        )
        if (settings.lastHidHostAddress.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Last BT HID Host: ${settings.lastHidHostAddress}",
                style = MonoTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun SettingsStreamDefaultsCard(
    settings: DockSettings,
    onSetLowLatencyDecoder: (Boolean) -> Unit,
    onSetResolutionLabelStyle: (ResolutionLabelStyle) -> Unit,
    onSetDefaultResolutionTier: (ResolutionTier) -> Unit,
    onSetDefaultMaxFps: (Int) -> Unit
) {
    MachinedCard {
        SectionHeader(
            title = "Streaming & Display Defaults",
            icon = Icons.Filled.Tune
        )
        Spacer(Modifier.height(8.dp))

        SettingToggleChip(
            label = "HW Low-Latency Decode",
            selected = settings.lowLatencyDecoder,
            onToggle = onSetLowLatencyDecoder,
            testTag = "settings_low_latency_switch"
        )

        Spacer(Modifier.height(12.dp))
        Text(
            text = "Resolution Label Style",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = settings.resolutionLabelStyle.summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ResolutionLabelStyle.entries.forEach { style ->
                FilterChip(
                    selected = settings.resolutionLabelStyle == style,
                    onClick = { onSetResolutionLabelStyle(style) },
                    label = { Text(style.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_res_label_style_${style.id}")
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "Default Resolution",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ResolutionTier.entries.forEach { tier ->
                FilterChip(
                    selected = settings.defaultResolutionTierId == tier.id,
                    onClick = { onSetDefaultResolutionTier(tier) },
                    label = { Text(tier.labelFor(settings.resolutionLabelStyle), style = MonoTextStyle) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_default_res_${tier.id}")
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = "Default Max Frame Rate",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StreamConfig.FPS_PRESETS.forEach { fps ->
                FilterChip(
                    selected = settings.defaultMaxFps == fps,
                    onClick = { onSetDefaultMaxFps(fps) },
                    label = { Text(StreamConfig.formatFpsLabel(fps), style = MonoTextStyle) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_default_fps_$fps")
                )
            }
        }
    }
}

@Composable
internal fun SettingsHardwareDecodersCard(uiState: DockUiState) {
    var decodersExpanded by rememberSaveable { mutableStateOf(false) }

    MachinedCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { decodersExpanded = !decodersExpanded }
                .testTag("settings_toggle_decoders_button"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionHeader(
                title = "Hardware Decoders (${uiState.hardwareDecoders.size})",
                icon = Icons.Filled.Memory,
                modifier = Modifier.weight(1f),
                trailing = {
                    Icon(
                        imageVector = if (decodersExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (decodersExpanded) "Collapse hardware decoders" else "Expand hardware decoders"
                    )
                }
            )
        }
        AnimatedVisibility(visible = decodersExpanded) {
            Column(
                modifier = Modifier.padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (uiState.hardwareDecoders.isEmpty()) {
                    Text(
                        text = "Inspecting MediaCodec hardware decoders...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    uiState.hardwareDecoders.forEach { info ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(info.mimeType.uppercase(), style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = info.codecName,
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TelemetryPill(
                                label = when {
                                    info.supportsLowLatency -> "HW LOW-LAT"
                                    info.isHardwareAccelerated -> "HW ACCEL"
                                    else -> "SW FALLBACK"
                                },
                                dotColor = when {
                                    info.supportsLowLatency -> MaterialTheme.colorScheme.secondary
                                    info.isHardwareAccelerated -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.tertiary
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsActivityLogCard(sessionLogs: List<SessionLogEntity>) {
    var logsExpanded by rememberSaveable { mutableStateOf(false) }
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    val context = LocalContext.current

    MachinedCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { logsExpanded = !logsExpanded }
                .testTag("toggle_logs_expand_button"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionHeader(
                title = "Activity Log (${sessionLogs.size})",
                icon = Icons.Filled.MonitorHeart,
                modifier = Modifier.weight(1f),
                trailing = {
                    Icon(
                        imageVector = if (logsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (logsExpanded) "Collapse logs" else "Expand logs"
                    )
                }
            )
        }
        AnimatedVisibility(visible = logsExpanded) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (sessionLogs.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MonitorHeart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "No events logged yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val visibleLogs = sessionLogs.take(20)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (sessionLogs.size > 20) {
                                    "Showing latest 20 of ${sessionLogs.size} events"
                                } else {
                                    "${sessionLogs.size} event(s)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = {
                                    val text = sessionLogs.take(50).joinToString("\n") { log ->
                                        "${timeFormatter.format(Date(log.timestampMs))} [${log.category}] ${log.message}"
                                    }
                                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    cm.setPrimaryClip(android.content.ClipData.newPlainText("DockLink Activity Log", text))
                                    android.widget.Toast.makeText(context, "Copied latest logs", android.widget.Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_copy_logs_btn")
                            ) {
                                Text("Copy", maxLines = 1, softWrap = false)
                            }
                        }
                        visibleLogs.forEach { log ->
                            val ts = timeFormatter.format(Date(log.timestampMs))
                            val catColor = when (log.category) {
                                "ADB" -> MaterialTheme.colorScheme.primary
                                "SCRCPY" -> MaterialTheme.colorScheme.secondary
                                "HUB" -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(ts, style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("[${log.category}]", style = MonoTextStyle, color = catColor)
                                Text(log.message, style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsMaintenanceCard(
    logCount: Int,
    onClearLogs: () -> Unit,
    onRequestReset: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenStartupGuide: () -> Unit,
    onOpenLicenses: () -> Unit
) {
    MachinedCard {
        SectionHeader(
            title = "Maintenance & About",
            icon = Icons.Filled.Info
        )
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onClearLogs,
                enabled = logCount > 0,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("settings_clear_logs_button")
            ) {
                Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Clear Logs ($logCount)",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onRequestReset,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("settings_reset_defaults_button")
            ) {
                Icon(
                    Icons.Filled.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Reset Defaults",
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onExportBackup,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("settings_export_backup_button")
            ) {
                Text("Export Backup", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onImportBackup,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("settings_import_backup_button")
            ) {
                Text("Restore Backup", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Backups save layouts, profiles & macros. Pairing PINs and private keys are excluded for safety.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        Text(
            text = "DockLink v${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Local-first Wireless ADB, scrcpy control deck, Moonlight client, Embedded Tailnet, Bluetooth HID & Wear OS companion. All preferences and keys stay on-device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Credits: Built on open-source projects including scrcpy, Moonlight/GameStream, Tailscale, WireGuard, FreeRDP, Syncthing, Shizuku, and Wear OS.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenStartupGuide,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("settings_open_guide_button")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Startup Guide", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onOpenLicenses,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("settings_open_licenses_button")
            ) {
                Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.settings_licenses_button),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
