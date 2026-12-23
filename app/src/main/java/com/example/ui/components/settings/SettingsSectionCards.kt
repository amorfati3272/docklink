package com.example.ui.components.settings

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.power.BatteryPowerMode
import com.example.core.power.PowerBudgetState
import com.example.data.DeckHeroBannerStyle
import com.example.data.DockSettings
import com.example.data.TELEMETRY_INTERVAL_MINUTES_PRESETS
import com.example.ui.components.MachinedCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingToggleChip
import com.example.ui.components.SettingToggleChipFlow
import com.example.ui.components.TelemetryPill
import com.example.ui.components.ToggleChipSpec
import com.example.ui.icons.filled.BatterySaver
import com.example.ui.icons.filled.DeleteSweep
import com.example.ui.icons.filled.FolderOpen
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.VpnKey
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Horizontal preview gallery of built-in Deck Hero Banners + Custom Photo picker from phone storage.
 * Uses Android's zero-permission Photo Picker (launched via [onLaunchPhotoPicker]).
 */
@Composable
internal fun DeckHeroBannerPickerSection(
    selectedStyle: DeckHeroBannerStyle,
    customHeroBannerPath: String,
    onSelectStyle: (DeckHeroBannerStyle) -> Unit,
    onLaunchPhotoPicker: () -> Unit,
    onClearCustomPhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val customPreviewBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = customHeroBannerPath
    ) {
        value = if (customHeroBannerPath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(customHeroBannerPath)
                    if (!file.exists()) return@runCatching null
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    var sampleSize = 1
                    while ((bounds.outWidth / sampleSize) > 480 || (bounds.outHeight / sampleSize) > 240) {
                        sampleSize *= 2
                    }
                    BitmapFactory.decodeFile(
                        file.absolutePath,
                        BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    )?.asImageBitmap()
                }.getOrNull()
            }
        } else {
            null
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Deck Hero Banner",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (selectedStyle == DeckHeroBannerStyle.CUSTOM_IMAGE && customHeroBannerPath.isNotBlank()) {
                "Using your custom photo behind Dock deck banners"
            } else {
                selectedStyle.description
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DeckHeroBannerStyle.entries.forEach { style ->
                val selected = selectedStyle == style
                val previewRes = when (style) {
                    DeckHeroBannerStyle.STUDIO_DEFAULT -> R.drawable.img_dock_hero_banner_1797562393701
                    DeckHeroBannerStyle.STUDIO_LINK -> R.drawable.img_deck_link_bg
                    DeckHeroBannerStyle.STUDIO_CONTROL -> R.drawable.img_deck_control_bg
                    DeckHeroBannerStyle.STUDIO_STREAM -> R.drawable.img_dock_hero_banner_1797562393701
                    DeckHeroBannerStyle.STUDIO_TERMINAL -> R.drawable.img_deck_terminal_bg
                    DeckHeroBannerStyle.CUSTOM_IMAGE,
                    DeckHeroBannerStyle.THEME_GRADIENT,
                    DeckHeroBannerStyle.MINIMAL -> null
                }
                Surface(
                    onClick = {
                        if (style == DeckHeroBannerStyle.CUSTOM_IMAGE && customHeroBannerPath.isBlank()) {
                            onLaunchPhotoPicker()
                        } else {
                            onSelectStyle(style)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .width(124.dp)
                        .heightIn(min = 76.dp)
                        .testTag("hero_banner_style_${style.id}")
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                        ) {
                            when {
                                style == DeckHeroBannerStyle.CUSTOM_IMAGE && customPreviewBitmap != null -> Image(
                                    bitmap = customPreviewBitmap!!,
                                    contentDescription = "Custom hero banner photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                style == DeckHeroBannerStyle.CUSTOM_IMAGE -> Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.FolderOpen,
                                        contentDescription = "Pick custom banner photo",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                previewRes != null -> Image(
                                    painter = painterResource(id = previewRes),
                                    contentDescription = style.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                style == DeckHeroBannerStyle.THEME_GRADIENT -> Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    MaterialTheme.colorScheme.primaryContainer,
                                                    MaterialTheme.colorScheme.secondaryContainer,
                                                    MaterialTheme.colorScheme.surfaceContainer
                                                )
                                            )
                                        )
                                )
                                else -> Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.surfaceContainer)
                                )
                            }
                            if (selected) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = style.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onLaunchPhotoPicker,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("settings_pick_hero_banner_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (customHeroBannerPath.isNotBlank()) "Change Banner Photo" else "Pick Photo from Phone",
                    maxLines = 1,
                    softWrap = false
                )
            }
            if (customHeroBannerPath.isNotBlank()) {
                OutlinedButton(
                    onClick = onClearCustomPhoto,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_clear_hero_banner_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Remove custom banner photo",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Remove", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/**
 * Battery & Power Management card — includes Power Mode, Polling budget,
 * DockLink Background Telemetry Sync Interval, and Background Pause switch.
 */
@Composable
internal fun SettingsPowerManagementCard(
    settings: DockSettings,
    powerBudgetState: PowerBudgetState,
    onSetBatteryPowerMode: (BatteryPowerMode) -> Unit,
    onSetBackgroundTelemetryIntervalMinutes: (Int) -> Unit,
    onSetPausePollingInBackground: (Boolean) -> Unit
) {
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
        Spacer(Modifier.height(8.dp))
        Text(
            text = "ADB ${powerBudgetState.adbTelemetryIntervalMs / 1000}s • Net ${powerBudgetState.networkRefreshIntervalMs / 1000}s • Scan ${powerBudgetState.discoveryTimeoutMs / 1000}s • Wear ${powerBudgetState.wearHubPollIntervalMs / 1000}s",
            style = MonoTextStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        Text(
            text = "DockLink Telemetry Sync Interval",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (settings.backgroundTelemetryEnabled) {
                "Refreshes fleet battery & network status every ${settings.backgroundTelemetryIntervalMinutes} min"
            } else {
                "Background telemetry sync is off — enable it under Privacy"
            },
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
            TELEMETRY_INTERVAL_MINUTES_PRESETS.forEach { minutes ->
                FilterChip(
                    selected = settings.backgroundTelemetryIntervalMinutes == minutes,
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
    }
}

/**
 * Privacy & Security card — centralizes DockLink Telemetry sharing/sync switches,
 * Remote Access & Safety permissions, ADB RSA Key Fingerprint, and Trusted Peer reset.
 */
@Composable
internal fun SettingsPrivacySecurityCard(
    settings: DockSettings,
    adbKeyFingerprint: String,
    onSetShareTelemetryWithPeers: (Boolean) -> Unit,
    onSetBackgroundTelemetryEnabled: (Boolean) -> Unit,
    onSetAllowRemoteAdbShell: (Boolean) -> Unit,
    onSetAllowDestructiveLinkOps: (Boolean) -> Unit,
    onClearTrustedLinkPeers: () -> Unit
) {
    MachinedCard(borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)) {
        SectionHeader(
            title = "Privacy & Security",
            icon = Icons.Filled.Security
        )
        Spacer(Modifier.height(10.dp))

        Text(
            text = "DockLink Telemetry",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Control whether this device shares battery/network telemetry with trusted peers or syncs in the background (interval set under Power).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        SettingToggleChipFlow(
            items = listOf(
                ToggleChipSpec(
                    label = "Share Telemetry with Peers",
                    selected = settings.shareTelemetryWithPeers,
                    onToggle = onSetShareTelemetryWithPeers,
                    testTag = "settings_share_telemetry_switch"
                ),
                ToggleChipSpec(
                    label = "Background Sync (${settings.backgroundTelemetryIntervalMinutes}m)",
                    selected = settings.backgroundTelemetryEnabled,
                    onToggle = onSetBackgroundTelemetryEnabled,
                    testTag = "settings_bg_telemetry_switch"
                )
            )
        )

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        Text(
            text = "Remote Access & Safety",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Per-device telemetry & clipboard permissions can also be toggled individually inside Saved Devices.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        SettingToggleChipFlow(
            items = listOf(
                ToggleChipSpec(
                    label = "Remote ADB Shell (Web Hub)",
                    selected = settings.allowRemoteAdbShell,
                    onToggle = onSetAllowRemoteAdbShell,
                    testTag = "settings_allow_remote_adb_shell"
                ),
                ToggleChipSpec(
                    label = "Destructive Link Ops (Reboot/Uninstall)",
                    selected = settings.allowDestructiveLinkOps,
                    onToggle = onSetAllowDestructiveLinkOps,
                    testTag = "settings_allow_destructive_link_ops"
                )
            )
        )

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        Text(
            text = "Device Identity & Trust",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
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
                text = "ADB Key: ${adbKeyFingerprint.ifBlank { "Generating..." }}",
                style = MonoTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onClearTrustedLinkPeers,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("settings_clear_trusted_peers_btn")
        ) {
            Icon(
                imageVector = Icons.Filled.DeleteSweep,
                contentDescription = null,
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text("Clear Trusted Link Peers", maxLines = 1, softWrap = false)
        }
    }
}
