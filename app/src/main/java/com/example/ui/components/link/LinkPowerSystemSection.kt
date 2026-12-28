package com.example.ui.components.link

import android.os.Build
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import com.example.ui.icons.filled.Apps
import com.example.ui.icons.filled.BatteryChargingFull
import com.example.ui.icons.filled.BatterySaver
import com.example.ui.icons.filled.BatteryStd
import com.example.ui.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.filled.DeleteOutline
import com.example.ui.icons.filled.DeveloperBoard
import com.example.ui.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import com.example.ui.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import com.example.ui.icons.filled.StopCircle
import com.example.ui.icons.filled.Storage
import com.example.ui.icons.filled.Thermostat
import com.example.ui.icons.filled.ToggleOff
import com.example.ui.icons.filled.ToggleOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.adb.ShizukuStatus
import com.example.core.link.ManagedAppInfo
import com.example.core.link.PowerSystemState
import com.example.core.link.RunningServiceInfo
import com.example.core.link.ThermalThrottleStatus
import com.example.core.model.AdbConnectionState
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingToggleChip
import com.example.ui.components.TelemetryPill
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Security
import com.example.ui.theme.MonoTextStyle

@Composable
fun LinkPowerSystemSection(
    state: PowerSystemState,
    adbState: AdbConnectionState = AdbConnectionState.DISCONNECTED,
    isControllingLocalDevice: Boolean = false,
    shizukuStatus: ShizukuStatus = ShizukuStatus(),
    shizukuApkInstallStatus: String? = null,
    isInstallingSelf: Boolean = false,
    wearInstallStatus: String? = null,
    onSetBatterySaver: (Boolean) -> Unit,
    onReboot: (String) -> Unit,
    onShutdown: () -> Unit,
    onLoadManagedApps: (Boolean) -> Unit,
    onLaunchApp: (String) -> Unit,
    onForceStopApp: (String) -> Unit,
    onClearAppData: (String) -> Unit,
    onToggleAppEnabled: (String, Boolean) -> Unit,
    onUninstallApp: (String) -> Unit,
    onLoadRunningServices: () -> Unit,
    onInstallSelfToTarget: () -> Unit = {},
    onDownloadAndInstallWearApk: () -> Unit = {},
    onOpenWatchPlayStore: () -> Unit = {},
    onOpenGitHubReleases: () -> Unit = {},
    onLaunchSelfOnTarget: () -> Unit = {},
    onPickCustomApkForTarget: () -> Unit = {},
    onPickApkForLocalDevice: () -> Unit = {},
    onRunLocalAdbShell: suspend (String) -> Result<String> = {
        Result.failure(IllegalStateException("Local ADB bridge unavailable"))
    },
    onRunRemoteAdbShell: suspend (String) -> Result<String> = {
        Result.failure(IllegalStateException("Remote ADB is not connected"))
    },
    isPrivilegedShellActive: Boolean = false,
    onRefreshShizukuStatus: () -> Unit = {},
    onOpenHubAdmin: () -> Unit = {},
    connectedEndpoint: String? = null,
    isWatchTarget: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showRebootDialog by remember { mutableStateOf(false) }
    var showShutdownDialog by remember { mutableStateOf(false) }
    var pendingForceStopApp by remember { mutableStateOf<ManagedAppInfo?>(null) }
    var pendingToggleDisableApp by remember { mutableStateOf<ManagedAppInfo?>(null) }
    var pendingClearApp by remember { mutableStateOf<ManagedAppInfo?>(null) }
    var pendingUninstallApp by remember { mutableStateOf<ManagedAppInfo?>(null) }

    if (showRebootDialog) {
        AlertDialog(
            onDismissRequest = { showRebootDialog = false },
            title = { Text(stringResource(R.string.link_reboot_confirm_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.link_reboot_confirm_desc))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                showRebootDialog = false
                                onReboot("recovery")
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Recovery") }
                        OutlinedButton(
                            onClick = {
                                showRebootDialog = false
                                onReboot("bootloader")
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Bootloader") }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRebootDialog = false
                        onReboot("")
                    }
                ) { Text(stringResource(R.string.link_reboot)) }
            },
            dismissButton = {
                TextButton(onClick = { showRebootDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showShutdownDialog) {
        AlertDialog(
            onDismissRequest = { showShutdownDialog = false },
            title = { Text(stringResource(R.string.link_shutdown_confirm_title)) },
            text = { Text(stringResource(R.string.link_shutdown_confirm_desc)) },
            confirmButton = {
                Button(
                    onClick = {
                        showShutdownDialog = false
                        onShutdown()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) { Text(stringResource(R.string.link_shutdown)) }
            },
            dismissButton = {
                TextButton(onClick = { showShutdownDialog = false }) { Text("Cancel") }
            }
        )
    }

    pendingClearApp?.let { app ->
        AlertDialog(
            onDismissRequest = { pendingClearApp = null },
            title = { Text("Clear App Data?") },
            text = { Text("This clears all cache and local app data for ${app.label} (${app.packageName}).") },
            confirmButton = {
                Button(onClick = {
                    val pkg = app.packageName
                    pendingClearApp = null
                    onClearAppData(pkg)
                }) { Text("Clear Data") }
            },
            dismissButton = {
                TextButton(onClick = { pendingClearApp = null }) { Text("Cancel") }
            }
        )
    }

    pendingForceStopApp?.let { app ->
        AlertDialog(
            onDismissRequest = { pendingForceStopApp = null },
            title = { Text("Force stop ${app.label}?") },
            text = { Text("Stops ${app.packageName} immediately. Unsaved work in that app may be lost.") },
            confirmButton = {
                Button(onClick = {
                    val pkg = app.packageName
                    pendingForceStopApp = null
                    onForceStopApp(pkg)
                }) { Text("Force Stop") }
            },
            dismissButton = {
                TextButton(onClick = { pendingForceStopApp = null }) { Text("Cancel") }
            }
        )
    }

    pendingToggleDisableApp?.let { app ->
        val disabling = !app.isDisabled
        AlertDialog(
            onDismissRequest = { pendingToggleDisableApp = null },
            title = { Text(if (disabling) "Disable ${app.label}?" else "Enable ${app.label}?") },
            text = {
                Text(
                    if (app.isSystem && disabling) {
                        "Warning: ${app.packageName} is a system package. Disabling it can break device features or UI."
                    } else if (disabling) {
                        "Disables ${app.packageName} for the current user until you re-enable it."
                    } else {
                        "Re-enables ${app.packageName} for the current user."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val pkg = app.packageName
                        val wasDisabled = app.isDisabled
                        pendingToggleDisableApp = null
                        onToggleAppEnabled(pkg, wasDisabled)
                    },
                    colors = if (app.isSystem && disabling) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    } else ButtonDefaults.buttonColors()
                ) { Text(if (disabling) "Disable" else "Enable") }
            },
            dismissButton = {
                TextButton(onClick = { pendingToggleDisableApp = null }) { Text("Cancel") }
            }
        )
    }

    pendingUninstallApp?.let { app ->
        AlertDialog(
            onDismissRequest = { pendingUninstallApp = null },
            title = { Text("Uninstall ${app.label}?") },
            text = { Text("Uninstall ${app.packageName} from the remote device?") },
            confirmButton = {
                Button(
                    onClick = {
                        val pkg = app.packageName
                        pendingUninstallApp = null
                        onUninstallApp(pkg)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) { Text("Uninstall") }
            },
            dismissButton = {
                TextButton(onClick = { pendingUninstallApp = null }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Battery / Power Hero Card
        val isNoBatteryPower = state.batteryPercent < 0 && state.chargingSource.equals("AC Power", ignoreCase = true)
        val batterySummary = if (isNoBatteryPower) {
            "AC Power"
        } else {
            "${if (state.batteryPercent >= 0) "${state.batteryPercent}%" else "--%"} • ${state.estimatedBatteryDuration}"
        }
        CollapsibleLinkCard(
            title = if (isNoBatteryPower) "Power" else stringResource(R.string.link_battery_section),
            icon = if (isNoBatteryPower) Icons.Filled.PowerSettingsNew else if (state.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
            testTag = "link_card_battery",
            initiallyExpanded = !isNoBatteryPower,
            collapsedSummary = batterySummary,
            borderColor = if (state.isCharging) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant,
            trailing = {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (state.isCharging) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = state.chargingSource,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isCharging) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        ) {
            if (isNoBatteryPower) {
                Text(
                    text = "AC powered · No battery",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (state.batteryPercent >= 0) "${state.batteryPercent}%" else "--%",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        color = when {
                            state.batteryPercent in 0..15 -> MaterialTheme.colorScheme.error
                            state.isCharging -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.primary
                        }
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = state.estimatedBatteryDuration,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = state.batteryTempC?.let { "Battery %.1f°C".format(it) } ?: "Temp --°C",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (state.batteryPercent.coerceIn(0, 100)) / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = when {
                        state.batteryPercent in 0..15 -> MaterialTheme.colorScheme.error
                        state.isCharging -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.primary
                    }
                )

                Spacer(Modifier.height(10.dp))
                SettingToggleChip(
                    label = stringResource(R.string.link_battery_saver),
                    selected = state.batterySaverEnabled,
                    onToggle = onSetBatterySaver,
                    icon = Icons.Filled.BatterySaver,
                    testTag = "link_battery_saver_switch"
                )
            }
        }

        // 2. Storage, RAM, Thermals & Uptime
        val storageFraction = if (state.storageTotalBytes > 0L) {
            (state.storageUsedBytes.toFloat() / state.storageTotalBytes.toFloat()).coerceIn(0f, 1f)
        } else 0f
        val ramFraction = if (state.ramTotalBytes > 0L) {
            (state.ramUsedBytes.toFloat() / state.ramTotalBytes.toFloat()).coerceIn(0f, 1f)
        } else 0f
        val healthSummary = buildList {
            if (state.storageTotalBytes > 0L) add("Storage ${(storageFraction * 100).toInt()}%")
            if (state.ramTotalBytes > 0L) add("RAM ${(ramFraction * 100).toInt()}%")
            state.cpuTempC?.let { add("%.0f°C".format(it)) }
        }.joinToString(" • ")
        CollapsibleLinkCard(
            title = stringResource(R.string.link_hardware_health),
            icon = Icons.Filled.DeveloperBoard,
            testTag = "link_card_hardware_health",
            initiallyExpanded = true,
            collapsedSummary = healthSummary.ifBlank { state.thermalStatus.label }
        ) {
            // Storage Bar
            MetricProgressBar(
                icon = Icons.Filled.Storage,
                label = stringResource(R.string.link_storage_label),
                valueText = if (state.storageTotalBytes > 0L) {
                    "${formatGb(state.storageUsedBytes)} / ${formatGb(state.storageTotalBytes)} (${(storageFraction * 100).toInt()}%)"
                } else "Unavailable",
                progress = storageFraction
            )

            Spacer(Modifier.height(12.dp))

            // RAM Bar
            MetricProgressBar(
                icon = Icons.Filled.Memory,
                label = stringResource(R.string.link_ram_label),
                valueText = if (state.ramTotalBytes > 0L) {
                    "${formatGb(state.ramUsedBytes)} / ${formatGb(state.ramTotalBytes)} (${(ramFraction * 100).toInt()}%)"
                } else "Unavailable",
                progress = ramFraction
            )

            Spacer(Modifier.height(14.dp))

            // CPU Temp, Thermal Throttling & Uptime tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryMiniTile(
                    icon = Icons.Filled.Thermostat,
                    label = stringResource(R.string.link_cpu_temp),
                    value = state.cpuTempC?.let { "%.1f°C".format(it) } ?: "N/A",
                    modifier = Modifier.weight(1f)
                )
                val thermalHighlight = state.thermalStatus.level >= ThermalThrottleStatus.MODERATE.level
                TelemetryMiniTile(
                    icon = Icons.Filled.DeveloperBoard,
                    label = stringResource(R.string.link_thermal_status),
                    value = state.thermalStatus.label,
                    isWarning = thermalHighlight,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMiniTile(
                    icon = Icons.Filled.Schedule,
                    label = stringResource(R.string.link_uptime),
                    value = formatUptime(state.uptimeSeconds),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Power Controls (Reboot & Shutdown)
        CollapsibleLinkCard(
            title = stringResource(R.string.link_power_actions),
            icon = Icons.Filled.PowerSettingsNew,
            testTag = "link_card_power_actions",
            initiallyExpanded = true,
            collapsedSummary = "Reboot • Shutdown"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = { showRebootDialog = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("link_reboot_btn")
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.link_reboot),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = { showShutdownDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("link_shutdown_btn")
                ) {
                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.link_shutdown),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 4. Application Management
        ApplicationManagementCard(
            apps = state.managedApps,
            isLoading = state.isLoadingApps,
            onLoadApps = onLoadManagedApps,
            onLaunch = onLaunchApp,
            onRequestForceStop = { pendingForceStopApp = it },
            onRequestClearData = { pendingClearApp = it },
            onRequestToggleEnabled = { pendingToggleDisableApp = it },
            onRequestUninstall = { pendingUninstallApp = it }
        )

        // 5. Running Services
        RunningServicesCard(
            services = state.runningServices,
            isLoading = state.isLoadingServices,
            isPrivilegedShellActive = isPrivilegedShellActive,
            onLoadServices = onLoadRunningServices,
            onForceStopPackage = onForceStopApp
        )

        // 6. Target DockLink Install (hidden when viewing This Device without remote ADB)
        if (!isControllingLocalDevice || adbState == AdbConnectionState.CONNECTED) {
            LinkAdbRemoteInstallCard(
                adbState = adbState,
                isInstallingSelf = isInstallingSelf,
                wearInstallStatus = wearInstallStatus,
                showWearOptions = isWatchTarget,
                onInstallSelfToTarget = onInstallSelfToTarget,
                onDownloadAndInstallWearApk = onDownloadAndInstallWearApk,
                onOpenWatchPlayStore = onOpenWatchPlayStore,
                onOpenGitHubReleases = onOpenGitHubReleases,
                onLaunchSelfOnTarget = onLaunchSelfOnTarget,
                onPickCustomApkForTarget = onPickCustomApkForTarget
            )
        }

        // 6b. Compact Local ADB / Shizuku status strip (full setup & APK install live in Hub -> Admin)
        if (isControllingLocalDevice) {
            val bridgeStateColor = when {
                shizukuStatus.isReady -> MaterialTheme.colorScheme.secondary
                shizukuStatus.isBinderAlive || shizukuStatus.embeddedAdbBusy -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.outline
            }
            MachinedCard(
                borderColor = if (shizukuStatus.isReady) {
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                modifier = Modifier.testTag("link_card_local_adb_bridge")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = null,
                            tint = if (shizukuStatus.isReady) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.section_embedded_shizuku),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.link_local_adb_managed_in_hub_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    TelemetryPill(
                        label = shizukuStatus.activeBackendLabel,
                        dotColor = bridgeStateColor
                    )
                    IconButton(
                        onClick = onRefreshShizukuStatus,
                        modifier = Modifier.testTag("link_shizuku_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.action_refresh),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = onOpenHubAdmin,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("link_manage_shizuku_in_hub_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.link_manage_in_hub), fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }

        // 7. ADB Experimental 20-Tool Toolbox (works with Local ADB on This Device or Remote ADB)
        val experimentalReady = if (isControllingLocalDevice) {
            shizukuStatus.isReady
        } else {
            adbState == AdbConnectionState.CONNECTED
        }
        val experimentalShell = if (isControllingLocalDevice) onRunLocalAdbShell else onRunRemoteAdbShell
        val experimentalPickApk = if (isControllingLocalDevice) onPickApkForLocalDevice else onPickCustomApkForTarget
        val experimentalInstallStatus = if (isControllingLocalDevice) {
            shizukuApkInstallStatus ?: wearInstallStatus
        } else {
            wearInstallStatus
        }
        val experimentalSubtitle = if (isControllingLocalDevice) {
            if (shizukuStatus.isReady) {
                "${stringResource(R.string.local_adb_experimental_this_device_subtitle)} • ${shizukuStatus.activeBackendLabel}"
            } else {
                stringResource(R.string.local_adb_experimental_this_device_subtitle)
            }
        } else {
            connectedEndpoint?.takeIf { it.isNotBlank() && adbState == AdbConnectionState.CONNECTED }
                ?.let { "${stringResource(R.string.remote_adb_experimental_subtitle)} • $it" }
                ?: stringResource(R.string.remote_adb_experimental_subtitle)
        }
        val experimentalBadge = if (isControllingLocalDevice) {
            when {
                shizukuStatus.isExternalShizukuReady -> "Shizuku"
                shizukuStatus.embeddedAdbConnected -> "Local ${shizukuStatus.embeddedAdbEndpoint}"
                else -> stringResource(R.string.this_device_label)
            }
        } else {
            connectedEndpoint?.takeIf { it.isNotBlank() && adbState == AdbConnectionState.CONNECTED }
                ?.let { "Remote $it" }
                ?: stringResource(R.string.remote_adb_badge)
        }
        val experimentalNotReadyHint = if (isControllingLocalDevice) {
            stringResource(R.string.local_adb_connect_first_hint)
        } else {
            stringResource(R.string.remote_adb_connect_first_hint)
        }

        MachinedCard(
            borderColor = if (experimentalReady) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ) {
            com.example.ui.components.hub.LocalAdbExperimentalToolboxSection(
                isReady = experimentalReady,
                isInstallingApk = isInstallingSelf,
                installStatus = experimentalInstallStatus,
                onPickApkToInstallViaShizuku = experimentalPickApk,
                onRunLocalAdbShell = experimentalShell,
                titleOverride = stringResource(R.string.remote_adb_experimental_title),
                subtitleOverride = experimentalSubtitle,
                targetBadgeOverride = experimentalBadge,
                notReadyHintOverride = experimentalNotReadyHint,
                testTagPrefix = if (isControllingLocalDevice) "link_local_adb" else "link_remote_adb"
            )
        }
    }
}

@Composable
private fun MetricProgressBar(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    valueText: String,
    progress: Float
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = valueText,
                style = MonoTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
        )
    }
}

@Composable
private fun TelemetryMiniTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    isWarning: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (isWarning) MaterialTheme.colorScheme.errorContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = value,
                style = MonoTextStyle,
                fontWeight = FontWeight.SemiBold,
                color = if (isWarning) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ApplicationManagementCard(
    apps: List<ManagedAppInfo>,
    isLoading: Boolean,
    onLoadApps: (Boolean) -> Unit,
    onLaunch: (String) -> Unit,
    onRequestForceStop: (ManagedAppInfo) -> Unit,
    onRequestClearData: (ManagedAppInfo) -> Unit,
    onRequestToggleEnabled: (ManagedAppInfo) -> Unit,
    onRequestUninstall: (ManagedAppInfo) -> Unit
) {
    val selfPackage = androidx.compose.ui.platform.LocalContext.current.packageName
    var includeSystem by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showAll by remember { mutableStateOf(false) }

    val filtered = remember(apps, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) apps
        else apps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    CollapsibleLinkCard(
        title = stringResource(R.string.link_app_management),
        icon = Icons.Filled.Apps,
        testTag = "link_card_app_management",
        initiallyExpanded = false,
        collapsedSummary = if (apps.isNotEmpty()) "${apps.size} loaded" else "Tap to manage apps",
        trailing = {
            IconButton(
                onClick = { onLoadApps(includeSystem) },
                modifier = Modifier.testTag("link_load_apps_btn")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.cd_link_refresh_apps))
                }
            }
        }
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !includeSystem,
                    onClick = {
                        includeSystem = false
                        onLoadApps(false)
                    },
                    label = { Text("User Apps", maxLines = 1, softWrap = false) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = includeSystem,
                    onClick = {
                        includeSystem = true
                        onLoadApps(true)
                    },
                    label = { Text("All Packages", maxLines = 1, softWrap = false) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            if (apps.isNotEmpty()) {
                Text(
                    text = "${filtered.size}",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        if (apps.isEmpty() && !isLoading) {
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(
                onClick = { onLoadApps(includeSystem) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.link_load_installed_apps))
            }
        } else if (apps.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.link_search_apps_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.testTag("link_apps_search_clear_btn")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear app search")
                        }
                    }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            val shown = if (showAll) filtered else filtered.take(8)
            shown.forEachIndexed { idx, app ->
                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (app.isDisabled) "${app.label} (Disabled)" else app.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = app.packageName,
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onLaunch(app.packageName) }) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Launch ${app.label}")
                        }
                        if (app.packageName == selfPackage) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .padding(horizontal = 6.dp)
                                    .testTag("link_app_self_badge")
                            ) {
                                Text(
                                    text = "This App",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            IconButton(onClick = { onRequestForceStop(app) }) {
                                Icon(Icons.Filled.StopCircle, contentDescription = "Force stop ${app.label}")
                            }
                            IconButton(onClick = { onRequestToggleEnabled(app) }) {
                                Icon(
                                    imageVector = if (app.isDisabled) Icons.Filled.ToggleOff else Icons.Filled.ToggleOn,
                                    contentDescription = if (app.isDisabled) "Enable ${app.label}" else "Disable ${app.label}",
                                    tint = if (app.isDisabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { onRequestClearData(app) }) {
                                Icon(Icons.Filled.CleaningServices, contentDescription = "Clear data for ${app.label}")
                            }
                            IconButton(onClick = { onRequestUninstall(app) }) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Uninstall ${app.label}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
            if (filtered.size > 8) {
                TextButton(
                    onClick = { showAll = !showAll },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(if (showAll) "Show Fewer" else "Show All (${filtered.size})")
                }
            }
        }
    }
}

@Composable
private fun RunningServicesCard(
    services: List<RunningServiceInfo>,
    isLoading: Boolean,
    isPrivilegedShellActive: Boolean = false,
    onLoadServices: () -> Unit,
    onForceStopPackage: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var showAll by remember { mutableStateOf(false) }
    var pendingForceStopPkg by remember { mutableStateOf<String?>(null) }

    pendingForceStopPkg?.let { pkg ->
        AlertDialog(
            onDismissRequest = { pendingForceStopPkg = null },
            title = { Text("Force Stop App?") },
            text = { Text("Force-stopping $pkg will immediately terminate its running services and background tasks.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingForceStopPkg = null
                        onForceStopPackage(pkg)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("link_confirm_force_stop_service_btn")
                ) {
                    Text("Force Stop")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingForceStopPkg = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    val filtered = remember(services, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) services
        else services.filter {
            it.packageName.lowercase().contains(q) || it.serviceClass.lowercase().contains(q)
        }
    }

    CollapsibleLinkCard(
        title = stringResource(R.string.link_running_services),
        icon = Icons.Filled.Memory,
        testTag = "link_card_running_services",
        initiallyExpanded = false,
        collapsedSummary = if (services.isNotEmpty()) "${services.size} running" else "Tap to inspect services",
        trailing = {
            IconButton(
                onClick = onLoadServices,
                modifier = Modifier.testTag("link_load_services_btn")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.cd_link_refresh_services))
                }
            }
        }
    ) {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !isPrivilegedShellActive) {
            Text(
                text = "Android 8+ limits service inspection to this app unless Local ADB or Shizuku is active.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        if (services.isEmpty() && !isLoading) {
            FilledTonalButton(
                onClick = onLoadServices,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.link_load_running_services))
            }
        } else if (services.isNotEmpty()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.link_search_services_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            val selfPackage = LocalContext.current.packageName
            val shown = if (showAll) filtered else filtered.take(8)
            shown.forEachIndexed { idx, svc ->
                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = svc.serviceClass,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (svc.isForeground) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "FG",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = buildString {
                                append(svc.packageName)
                                svc.pid?.let { append(" • PID $it") }
                            },
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (svc.packageName == selfPackage) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.testTag("link_service_self_badge")
                        ) {
                            Text(
                                text = "This App",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    } else {
                        IconButton(onClick = { pendingForceStopPkg = svc.packageName }) {
                            Icon(
                                Icons.Filled.StopCircle,
                                contentDescription = "Force stop ${svc.packageName}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
            if (filtered.size > 8) {
                TextButton(
                    onClick = { showAll = !showAll },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(if (showAll) "Show Fewer" else "Show All (${filtered.size})")
                }
            }
        }
    }
}

private fun formatGb(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 10.0) "%.1f GB".format(gb) else "%.2f GB".format(gb)
}

private fun formatUptime(seconds: Long): String {
    if (seconds <= 0L) return "--"
    val days = seconds / 86_400L
    val hours = (seconds % 86_400L) / 3_600L
    val mins = (seconds % 3_600L) / 60L
    return when {
        days > 0L -> "${days}d ${hours}h"
        hours > 0L -> "${hours}h ${mins}m"
        else -> "${mins}m"
    }
}
