package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.adb.ShizukuStatus
import com.example.core.link.transports.DiscoveredLinkPeer
import com.example.core.link.transports.LinkTransportState
import com.example.core.link.transports.LinkTransportType
import com.example.core.model.AdbConnectionState
import com.example.core.model.ResolutionLabelStyle
import com.example.core.model.ResolutionTier
import com.example.core.model.SavedDeviceProfile
import com.example.core.power.BatteryPowerMode
import com.example.core.power.PowerBudgetState
import com.example.data.AppAccentPreset
import com.example.data.AppThemeMode
import com.example.data.DockSettings
import com.example.data.TrackpadAccelCurve
import com.example.data.VolumeKeyClickMode
import com.example.data.local.SessionLogEntity
import com.example.ui.DockUiState
import com.example.ui.components.MachinedCard
import com.example.ui.components.OpenSourceLicensesDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShizukuStatusCard
import com.example.ui.components.TelemetryPill
import com.example.ui.components.link.LinkSettingsCard
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.accentPreviewColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: DockUiState,
    settings: DockSettings,
    adbState: AdbConnectionState,
    logCount: Int,
    sessionLogs: List<SessionLogEntity> = emptyList(),
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetAccentPreset: (AppAccentPreset) -> Unit,
    onSetUseDynamicColor: (Boolean) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetAutoRestoreDisplayOnEnd: (Boolean) -> Unit,
    onSetAutoReconnectAdb: (Boolean) -> Unit,
    onSetAutoReconnectHid: (Boolean) -> Unit,
    onSetLowLatencyDecoder: (Boolean) -> Unit,
    onSetDefaultResolutionTier: (ResolutionTier) -> Unit,
    onSetResolutionLabelStyle: (ResolutionLabelStyle) -> Unit,
    onSetDefaultMaxFps: (Int) -> Unit,
    onUpdateWebHubPort: (Int) -> Unit,
    onUpdateDefaultScrcpyPort: (Int) -> Unit,
    onRotateWebHubPin: () -> Unit,
    onResetTargetDisplay: () -> Unit,
    onClearDisplaySnapshot: () -> Unit,
    onClearLogs: () -> Unit,
    onResetAllSettings: () -> Unit,
    onSetShowKeyboardModifiers: (Boolean) -> Unit = {},
    onSetVolumeKeyClickMode: (VolumeKeyClickMode) -> Unit = {},
    onSetTrackpadAccelCurve: (TrackpadAccelCurve) -> Unit = {},
    onSetWearShowClockHeader: (Boolean) -> Unit = {},
    shizukuStatus: ShizukuStatus = ShizukuStatus(),
    onRequestShizukuPermission: () -> Unit = {},
    onRefreshShizukuStatus: () -> Unit = {},
    linkTransportState: LinkTransportState = LinkTransportState(),
    savedDeviceProfiles: List<SavedDeviceProfile> = emptyList(),
    onSetAutoConnectLink: (Boolean) -> Unit = {},
    onToggleLinkHostServer: (Boolean) -> Unit = {},
    onSelectLinkTransport: (LinkTransportType) -> Unit = {},
    onScanLinkPeers: () -> Unit = {},
    onStopScanLinkPeers: () -> Unit = {},
    onRequestLinkPermissions: () -> Unit = {},
    onConnectManualTailscale: (String, String) -> Unit = { _, _ -> },
    onConnectLinkPeer: (DiscoveredLinkPeer) -> Unit = {},
    onDisconnectLinkPeer: () -> Unit = {},
    onOpenWearPreview: () -> Unit = {},
    onSetAllowRemoteAdbShell: (Boolean) -> Unit = {},
    onSetAllowDestructiveLinkOps: (Boolean) -> Unit = {},
    onClearTrustedLinkPeers: () -> Unit = {},
    powerBudgetState: PowerBudgetState = PowerBudgetState(),
    onSetBatteryPowerMode: (BatteryPowerMode) -> Unit = {},
    onSetPausePollingInBackground: (Boolean) -> Unit = {},
    onOpenExternalUrl: (url: String, title: String) -> Unit = { _, _ -> },
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var webHubPortDraft by remember(settings.webHubPort) { mutableStateOf(settings.webHubPort.toString()) }
    var scrcpyPortDraft by remember(settings.defaultScrcpyPort) { mutableStateOf(settings.defaultScrcpyPort.toString()) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }
    var decodersExpanded by remember { mutableStateOf(false) }
    var logsExpanded by remember { mutableStateOf(false) }
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    if (showLicensesDialog) {
        OpenSourceLicensesDialog(
            onOpenUrl = { url, title ->
                showLicensesDialog = false
                onOpenExternalUrl(url, title)
            },
            onDismiss = { showLicensesDialog = false }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset App Settings?") },
            text = {
                Text("This restores theme, accent color, stream defaults, ports, and display safety switches to factory defaults. Your saved ADB devices and shortcuts will be kept.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetAllSettings()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_reset_settings_button")
                ) {
                    Text("Reset Defaults", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header with Back Button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Dock"
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Appearance, display safety, streaming defaults & network ports",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 1. Appearance & Theme
            item {
                MachinedCard {
                    SectionHeader(
                        title = "Appearance & Theme",
                        icon = Icons.Filled.Palette
                    )
                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "Theme Mode",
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
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("theme_mode_chip_${mode.id}")
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = "Accent Color",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppAccentPreset.entries.forEach { preset ->
                            val swatch = accentPreviewColor(preset)
                            val selected = !settings.useDynamicColor && settings.accentPreset == preset
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .clickable {
                                        if (settings.useDynamicColor) onSetUseDynamicColor(false)
                                        onSetAccentPreset(preset)
                                    }
                                    .testTag("accent_swatch_${preset.id}")
                            ) {
                                if (selected) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.32f),
                                        border = BorderStroke(2.dp, Color.White),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "${preset.label} accent selected",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(10.dp))
                        SettingsSwitchRow(
                            title = "Material You Dynamic Color",
                            subtitle = "Match wallpaper colors (AMOLED Black keeps true black background)",
                            checked = settings.useDynamicColor,
                            onCheckedChange = onSetUseDynamicColor,
                            testTag = "settings_dynamic_color_switch"
                        )
                    }
                }
            }

            // 2. Display & Session Safety
            item {
                MachinedCard {
                    SectionHeader(
                        title = "Display & Session Safety",
                        icon = Icons.Filled.DisplaySettings
                    )
                    Spacer(Modifier.height(10.dp))

                    SettingsSwitchRow(
                        title = "Reset Screen on Disconnect",
                        subtitle = uiState.preConnectDisplaySnapshot?.let {
                            "Auto-restores pre-connect (${it.summaryLabel()}) when stream or ADB ends"
                        } ?: "Auto-restores pre-connect size, DPI & virtual display when session ends",
                        checked = settings.autoRestoreDisplayOnEnd,
                        onCheckedChange = onSetAutoRestoreDisplayOnEnd,
                        testTag = "settings_auto_restore_switch"
                    )

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))

                    SettingsSwitchRow(
                        title = "Keep Dock Display Awake",
                        subtitle = "Prevent this device from sleeping while DockLink is open",
                        checked = settings.keepScreenOn,
                        onCheckedChange = onSetKeepScreenOn,
                        testTag = "settings_keep_awake_switch"
                    )

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))

                    SettingsSwitchRow(
                        title = "Auto-Reconnect Last ADB Target",
                        subtitle = "Reconnect automatically on app launch and recover from Wi-Fi drops",
                        checked = settings.autoReconnectAdbOnLaunch,
                        onCheckedChange = onSetAutoReconnectAdb,
                        testTag = "settings_auto_reconnect_adb_switch"
                    )

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))

                    SettingsSwitchRow(
                        title = "Auto-Reconnect Last Bluetooth HID Host",
                        subtitle = if (settings.lastHidHostAddress.isNotBlank()) {
                            "Reconnects to ${settings.lastHidHostAddress} only when opening the Control tab"
                        } else {
                            "Reconnects to your last paired Bluetooth HID PC/TV only when opening the Control tab"
                        },
                        checked = settings.autoReconnectHidOnResume,
                        onCheckedChange = onSetAutoReconnectHid,
                        testTag = "settings_auto_reconnect_hid_switch"
                    )

                    if (adbState == AdbConnectionState.CONNECTED || uiState.preConnectDisplaySnapshot != null) {
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onResetTargetDisplay,
                                enabled = adbState == AdbConnectionState.CONNECTED && !uiState.isResettingDisplay,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_reset_target_display_button")
                            ) {
                                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reset Target Now")
                            }
                            if (uiState.preConnectDisplaySnapshot != null) {
                                OutlinedButton(
                                    onClick = onClearDisplaySnapshot,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_clear_snapshot_button")
                                ) {
                                    Text("Clear Snapshot")
                                }
                            }
                        }
                    }
                }
            }

            // 3. Streaming & Decoder Defaults
            item {
                MachinedCard {
                    SectionHeader(
                        title = "Streaming & Decoder Defaults",
                        icon = Icons.Filled.Tune
                    )
                    Spacer(Modifier.height(10.dp))

                    SettingsSwitchRow(
                        title = "Hardware Low-Latency Decode",
                        subtitle = "Enable MediaCodec KEY_LOW_LATENCY & realtime priority by default",
                        checked = settings.lowLatencyDecoder,
                        onCheckedChange = onSetLowLatencyDecoder,
                        testTag = "settings_low_latency_switch"
                    )

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))

                    SettingsSwitchRow(
                        title = "Show OS / Ctrl / Shift / Alt Keys",
                        subtitle = "Show modifier keys and desktop combos on the remote keyboard",
                        checked = settings.showKeyboardModifiers,
                        onCheckedChange = onSetShowKeyboardModifiers,
                        testTag = "settings_show_keyboard_mods_switch"
                    )

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "Volume Button Mouse Clicks",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Use hardware volume keys for clicks on Trackpad & Air Mouse",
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
                        VolumeKeyClickMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.volumeKeyClickMode == mode,
                                onClick = { onSetVolumeKeyClickMode(mode) },
                                label = { Text(mode.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_vol_click_${mode.id}")
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Runs in-app while Trackpad or Air Mouse is open (no Accessibility Service used). Held clicks auto-release when leaving the screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "Trackpad Acceleration Curve",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TrackpadAccelCurve.entries.forEach { curve ->
                            FilterChip(
                                selected = settings.trackpadAccelCurve == curve,
                                onClick = { onSetTrackpadAccelCurve(curve) },
                                label = { Text(curve.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_accel_${curve.id}")
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))
                    SettingsSwitchRow(
                        title = "Wear Clock Glance Header",
                        subtitle = "Show a compact watch-style time & battery pill at the top of Wear Remote",
                        checked = settings.wearShowClockHeader,
                        onCheckedChange = onSetWearShowClockHeader,
                        testTag = "settings_wear_clock_switch"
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
                                label = { Text(style.label) },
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
                        com.example.core.model.StreamConfig.FPS_PRESETS.forEach { fps ->
                            FilterChip(
                                selected = settings.defaultMaxFps == fps,
                                onClick = { onSetDefaultMaxFps(fps) },
                                label = {
                                    Text(
                                        com.example.core.model.StreamConfig.formatFpsLabel(fps),
                                        style = MonoTextStyle
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_default_fps_$fps")
                            )
                        }
                    }
                }
            }

            // 4. Network, Ports & Security
            item {
                MachinedCard {
                    SectionHeader(
                        title = "Network, Ports & Security",
                        icon = Icons.Filled.Router
                    )
                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = webHubPortDraft,
                            onValueChange = { webHubPortDraft = it.filter(Char::isDigit).take(5) },
                            label = { Text("Web Hub Port") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_webhub_port_input")
                        )
                        OutlinedButton(
                            onClick = { onUpdateWebHubPort(webHubPortDraft.toIntOrNull() ?: 8765) },
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .testTag("settings_webhub_port_apply")
                        ) {
                            Text("Save")
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = scrcpyPortDraft,
                            onValueChange = { scrcpyPortDraft = it.filter(Char::isDigit).take(5) },
                            label = { Text("Default scrcpy Port") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_scrcpy_port_input")
                        )
                        OutlinedButton(
                            onClick = { onUpdateDefaultScrcpyPort(scrcpyPortDraft.toIntOrNull() ?: 27183) },
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .testTag("settings_scrcpy_port_apply")
                        ) {
                            Text("Save")
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Web Hub Access PIN", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = settings.webHubPin.ifBlank { "------" },
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedButton(
                            onClick = onRotateWebHubPin,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("settings_rotate_pin_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Rotate PIN")
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VpnKey,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "ADB Key Fingerprint: ${uiState.adbKeyFingerprint.ifBlank { "Generating..." }}",
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(8.dp))

                    SettingsSwitchRow(
                        title = "Allow Remote ADB Shell",
                        subtitle = "Allow Web Hub clients with your PIN to execute ADB shell commands",
                        checked = settings.allowRemoteAdbShell,
                        onCheckedChange = onSetAllowRemoteAdbShell,
                        testTag = "settings_allow_remote_adb_shell"
                    )
                    SettingsSwitchRow(
                        title = "Allow Remote Reboot & App Wipe",
                        subtitle = "Allow trusted Link peers to reboot, shut down, clear data, or uninstall apps",
                        checked = settings.allowDestructiveLinkOps,
                        onCheckedChange = onSetAllowDestructiveLinkOps,
                        testTag = "settings_allow_destructive_link"
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onClearTrustedLinkPeers,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_clear_trusted_peers")
                    ) {
                        Text("Reset Trusted Link Peers")
                    }
                }
            }

            // 4a. Device Link Transport & Auto-Connect Settings
            item {
                LinkSettingsCard(
                    autoConnectEnabled = settings.autoConnectLinkPeer,
                    transportState = linkTransportState,
                    savedDeviceProfiles = savedDeviceProfiles,
                    onSetAutoConnect = onSetAutoConnectLink,
                    onToggleHostServer = onToggleLinkHostServer,
                    onSelectTransport = onSelectLinkTransport,
                    onScanPeers = onScanLinkPeers,
                    onStopScanPeers = onStopScanLinkPeers,
                    onRequestPermissions = onRequestLinkPermissions,
                    onConnectManualTailscale = onConnectManualTailscale,
                    onConnectPeer = onConnectLinkPeer,
                    onDisconnectPeer = onDisconnectLinkPeer,
                    onOpenWearPreview = onOpenWearPreview
                )
            }

            // 4b. Shizuku Local Privileged Bridge
            item {
                ShizukuStatusCard(
                    status = shizukuStatus,
                    onRequestPermission = onRequestShizukuPermission,
                    onRefresh = onRefreshShizukuStatus
                )
            }

            // 4c. Battery & Power Management (Phone + Wear OS)
            item {
                MachinedCard(borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)) {
                    SectionHeader(
                        title = stringResource(R.string.settings_battery_title),
                        icon = Icons.Filled.BatterySaver,
                        trailing = {
                            TelemetryPill(
                                label = powerBudgetState.summaryLabel,
                                dotColor = if (powerBudgetState.isLowPowerEffective) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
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
                                label = { Text(stringResource(labelRes)) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_battery_mode_${mode.id}")
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "ADB ${powerBudgetState.adbTelemetryIntervalMs / 1000}s • Net ${powerBudgetState.networkRefreshIntervalMs / 1000}s • Scan timeout ${powerBudgetState.discoveryTimeoutMs / 1000}s • Wear Hub ${powerBudgetState.wearHubPollIntervalMs / 1000}s",
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    SettingsSwitchRow(
                        title = stringResource(R.string.battery_pause_background_title),
                        subtitle = stringResource(R.string.battery_pause_background_subtitle),
                        checked = settings.pausePollingInBackground,
                        onCheckedChange = onSetPausePollingInBackground,
                        testTag = "settings_pause_polling_bg_switch"
                    )
                }
            }

            // 5. Collapsible Hardware Decoders Diagnostics
            item {
                MachinedCard {
                    SectionHeader(
                        title = "Hardware Decoders (${uiState.hardwareDecoders.size})",
                        icon = Icons.Filled.Memory,
                        trailing = {
                            IconButton(
                                onClick = { decodersExpanded = !decodersExpanded },
                                modifier = Modifier.testTag("settings_toggle_decoders_button")
                            ) {
                                Icon(
                                    imageVector = if (decodersExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = if (decodersExpanded) "Collapse hardware decoders" else "Expand hardware decoders"
                                )
                            }
                        }
                    )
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

            // 5b. Collapsible Activity Log (moved from Hub)
            item {
                MachinedCard {
                    SectionHeader(
                        title = "Activity Log (${sessionLogs.size})",
                        icon = Icons.Filled.MonitorHeart,
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (logsExpanded && sessionLogs.isNotEmpty()) {
                                    IconButton(
                                        onClick = onClearLogs,
                                        modifier = Modifier.testTag("settings_inline_clear_logs_button")
                                    ) {
                                        Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear logs")
                                    }
                                }
                                IconButton(
                                    onClick = { logsExpanded = !logsExpanded },
                                    modifier = Modifier.testTag("toggle_logs_expand_button")
                                ) {
                                    Icon(
                                        imageVector = if (logsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = if (logsExpanded) "Collapse logs" else "Expand logs"
                                    )
                                }
                            }
                        }
                    )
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
                                    Text("No events logged yet.", style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    sessionLogs.take(20).forEach { log ->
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

            // 6. Maintenance & About
            item {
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
                            Text("Clear Logs ($logCount)")
                        }
                        OutlinedButton(
                            onClick = { showResetConfirm = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_reset_defaults_button")
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(6.dp))
                            Text("Reset Defaults", color = MaterialTheme.colorScheme.error)
                        }
                    }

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
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showLicensesDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_open_licenses_button")
                    ) {
                        Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_licenses_button), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
