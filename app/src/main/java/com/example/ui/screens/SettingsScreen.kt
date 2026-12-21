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
import com.example.ui.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Check
import com.example.ui.icons.filled.DeleteSweep
import com.example.ui.icons.filled.DisplaySettings
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.example.ui.icons.filled.Memory
import com.example.ui.icons.filled.MonitorHeart
import com.example.ui.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.icons.filled.Router
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.VpnKey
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.data.ControlDeckTransportScope
import com.example.data.DeckHeroBannerStyle
import com.example.data.DockDeckId
import com.example.data.DockSettings
import com.example.data.StreamDeckModeScope
import com.example.data.TermuxDeckModeScope
import com.example.data.TrackpadAccelCurve
import com.example.data.VolumeKeyClickMode
import com.example.data.local.SessionLogEntity
import com.example.ui.DockUiState
import com.example.ui.components.MachinedCard
import com.example.ui.components.OpenSourceLicensesDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingToggleChip
import com.example.ui.components.SettingToggleChipFlow
import com.example.ui.components.ShizukuStatusCard
import com.example.ui.components.TelemetryPill
import com.example.ui.components.ToggleChipSpec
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
    onSetStreamDeckModeScope: (StreamDeckModeScope) -> Unit = {},
    onSetControlDeckTransportScope: (ControlDeckTransportScope) -> Unit = {},
    onSetTermuxDeckModeScope: (TermuxDeckModeScope) -> Unit = {},
    onSetShowStreamDeck: (Boolean) -> Unit = {},
    onSetShowControlDeck: (Boolean) -> Unit = {},
    onSetShowLinkDeck: (Boolean) -> Unit = {},
    onSetShowTerminalDeck: (Boolean) -> Unit = {},
    onMoveDeckOrder: (DockDeckId, Int) -> Unit = { _, _ -> },
    onSetDeckHeroBannerStyle: (DeckHeroBannerStyle) -> Unit = {},
    onSetShareTelemetryWithPeers: (Boolean) -> Unit = {},
    onSetBackgroundTelemetryEnabled: (Boolean) -> Unit = {},
    onOpenExternalUrl: (url: String, title: String) -> Unit = { _, _ -> },
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTabId by rememberSaveable { mutableStateOf(SettingsTab.ALL.id) }
    val activeTab = remember(activeTabId) {
        SettingsTab.entries.firstOrNull { it.id == activeTabId } ?: SettingsTab.ALL
    }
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
                            text = "Appearance, decks, streaming defaults & network",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Category Tabs Row
            item(key = "settings_tabs_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTabId = tab.id },
                            label = { Text(tab.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("settings_tab_${tab.id}")
                        )
                    }
                }
            }

            // 1. Appearance & Theme
            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.DECKS) item {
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
                                modifier = Modifier.testTag("theme_mode_chip_${mode.id}")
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
                        Spacer(Modifier.height(10.dp))
                        SettingToggleChip(
                            label = "Material You Dynamic Color",
                            selected = settings.useDynamicColor,
                            onToggle = onSetUseDynamicColor,
                            testTag = "settings_dynamic_color_switch"
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = "Deck Hero Banner",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = settings.deckHeroBannerStyle.description,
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
                            val selected = settings.deckHeroBannerStyle == style
                            val previewRes = when (style) {
                                DeckHeroBannerStyle.STUDIO_DEFAULT -> com.example.R.drawable.img_dock_hero_banner_1797562393701
                                DeckHeroBannerStyle.STUDIO_LINK -> com.example.R.drawable.img_deck_link_bg
                                DeckHeroBannerStyle.STUDIO_CONTROL -> com.example.R.drawable.img_deck_control_bg
                                DeckHeroBannerStyle.STUDIO_STREAM -> com.example.R.drawable.img_dock_hero_banner_1797562393701
                                DeckHeroBannerStyle.STUDIO_TERMINAL -> com.example.R.drawable.img_deck_terminal_bg
                                DeckHeroBannerStyle.THEME_GRADIENT,
                                DeckHeroBannerStyle.MINIMAL -> null
                            }
                            Surface(
                                onClick = { onSetDeckHeroBannerStyle(style) },
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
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
                                            .height(40.dp)
                                    ) {
                                        when {
                                            previewRes != null -> androidx.compose.foundation.Image(
                                                painter = androidx.compose.ui.res.painterResource(id = previewRes),
                                                contentDescription = style.label,
                                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            style == DeckHeroBannerStyle.THEME_GRADIENT -> Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        androidx.compose.ui.graphics.Brush.linearGradient(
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

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "DockLink Telemetry",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    SettingToggleChipFlow(
                        items = listOf(
                            ToggleChipSpec(
                                label = "Share with Peers",
                                selected = settings.shareTelemetryWithPeers,
                                onToggle = onSetShareTelemetryWithPeers,
                                testTag = "settings_share_telemetry_switch"
                            ),
                            ToggleChipSpec(
                                label = "5m Background Battery",
                                selected = settings.backgroundTelemetryEnabled,
                                onToggle = onSetBackgroundTelemetryEnabled,
                                testTag = "settings_bg_telemetry_switch"
                            )
                        )
                    )
                }
            }

            // 1b. Dock Decks & Mode Switches (Visible Decks & Order, Stream, Control & Termux Modes)
            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.DECKS) item {
                MachinedCard {
                    SectionHeader(
                        title = "Dock Decks & Mode Switches",
                        icon = Icons.Filled.Tune
                    )
                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "Visible Dock Decks & Order",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Toggle visibility or reorder how decks appear on Dock",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    val orderedDecks = remember(settings.dockDeckOrder) {
                        DockDeckId.normalizeOrder(settings.dockDeckOrder)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        orderedDecks.forEachIndexed { idx, deckId ->
                            val isShown = when (deckId) {
                                DockDeckId.LINK -> settings.showLinkDeck
                                DockDeckId.CONTROL -> settings.showControlDeck
                                DockDeckId.STREAM -> settings.showStreamDeck
                                DockDeckId.TERMINAL -> settings.showTerminalDeck
                            }
                            val onToggle: (Boolean) -> Unit = when (deckId) {
                                DockDeckId.LINK -> onSetShowLinkDeck
                                DockDeckId.CONTROL -> onSetShowControlDeck
                                DockDeckId.STREAM -> onSetShowStreamDeck
                                DockDeckId.TERMINAL -> onSetShowTerminalDeck
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                SettingToggleChip(
                                    label = deckId.label,
                                    selected = isShown,
                                    onToggle = onToggle,
                                    testTag = "settings_show_${deckId.id}_deck_chip"
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onMoveDeckOrder(deckId, -1) },
                                        enabled = idx > 0,
                                        modifier = Modifier.testTag("settings_move_deck_up_${deckId.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.KeyboardArrowUp,
                                            contentDescription = "Move ${deckId.label} up",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onMoveDeckOrder(deckId, 1) },
                                        enabled = idx < orderedDecks.lastIndex,
                                        modifier = Modifier.testTag("settings_move_deck_down_${deckId.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.KeyboardArrowDown,
                                            contentDescription = "Move ${deckId.label} down",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "Stream Deck Mode Switch",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Choose whether Stream Deck cycles All modes, ADB modes, or Remote Desktop modes",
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
                        StreamDeckModeScope.entries.forEach { scope ->
                            FilterChip(
                                selected = settings.streamDeckModeScope == scope,
                                onClick = { onSetStreamDeckModeScope(scope) },
                                label = { Text(scope.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("settings_stream_deck_scope_${scope.id}")
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "Control Deck Mode Switch",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Switch Control Deck transport between All Modes, ADB Control, BT Control, and Remote Desktop Control (RS)",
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
                        ControlDeckTransportScope.entries.forEach { scope ->
                            FilterChip(
                                selected = settings.controlDeckTransportScope == scope,
                                onClick = { onSetControlDeckTransportScope(scope) },
                                label = { Text(scope.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("settings_control_deck_scope_${scope.id}")
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "Termux & Terminal Deck Switch",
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
                        TermuxDeckModeScope.entries.forEach { scope ->
                            FilterChip(
                                selected = settings.termuxDeckModeScope == scope,
                                onClick = { onSetTermuxDeckModeScope(scope) },
                                label = { Text(scope.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("settings_termux_deck_scope_${scope.id}")
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    val detectedLabel = if (uiState.installedStatus.termuxApps.isNotEmpty()) {
                        "Detected: " + uiState.installedStatus.termuxApps.joinToString(", ") { it.appName }
                    } else if (uiState.installedStatus.termuxInstalled) {
                        "Detected: Termux"
                    } else {
                        "No external Termux installed — external option opens Get Termux"
                    }
                    Text(
                        text = detectedLabel,
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 2. Display & Session Safety
            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.STREAM) item {
                MachinedCard {
                    SectionHeader(
                        title = "Display & Session Safety",
                        icon = Icons.Filled.DisplaySettings
                    )
                    Spacer(Modifier.height(8.dp))
                    SettingToggleChipFlow(
                        items = listOf(
                            ToggleChipSpec(
                                label = "Reset Screen on Disconnect",
                                selected = settings.autoRestoreDisplayOnEnd,
                                onToggle = onSetAutoRestoreDisplayOnEnd,
                                testTag = "settings_auto_restore_switch"
                            ),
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
                    val safetyCaption = buildList {
                        uiState.preConnectDisplaySnapshot?.let { add("Snapshot: ${it.summaryLabel()}") }
                        if (settings.lastHidHostAddress.isNotBlank()) add("HID: ${settings.lastHidHostAddress}")
                    }.joinToString(" · ")
                    if (safetyCaption.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = safetyCaption,
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (adbState == AdbConnectionState.CONNECTED || uiState.preConnectDisplaySnapshot != null) {
                        Spacer(Modifier.height(10.dp))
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
            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.STREAM) item {
                MachinedCard {
                    SectionHeader(
                        title = "Streaming & Decoder Defaults",
                        icon = Icons.Filled.Tune
                    )
                    Spacer(Modifier.height(8.dp))

                    SettingToggleChipFlow(
                        items = listOf(
                            ToggleChipSpec(
                                label = "HW Low-Latency Decode",
                                selected = settings.lowLatencyDecoder,
                                onToggle = onSetLowLatencyDecoder,
                                testTag = "settings_low_latency_switch"
                            ),
                            ToggleChipSpec(
                                label = "Keyboard OS/Ctrl/Alt Bar",
                                selected = settings.showKeyboardModifiers,
                                onToggle = onSetShowKeyboardModifiers,
                                testTag = "settings_show_keyboard_mods_switch"
                            ),
                            ToggleChipSpec(
                                label = "Wear Clock Glance",
                                selected = settings.wearShowClockHeader,
                                onToggle = onSetWearShowClockHeader,
                                testTag = "settings_wear_clock_switch"
                            )
                        )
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
                                modifier = Modifier.testTag("settings_vol_click_${mode.id}")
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
                                modifier = Modifier.testTag("settings_accel_${curve.id}")
                            )
                        }
                    }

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
                                modifier = Modifier.testTag("settings_res_label_style_${style.id}")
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
                                modifier = Modifier.testTag("settings_default_res_${tier.id}")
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
                                modifier = Modifier.testTag("settings_default_fps_$fps")
                            )
                        }
                    }
                }
            }

            // 4. Network, Ports & Security
            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.NETWORK) item {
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

                    SettingToggleChipFlow(
                        items = listOf(
                            ToggleChipSpec(
                                label = "Remote ADB Shell (Web Hub)",
                                selected = settings.allowRemoteAdbShell,
                                onToggle = onSetAllowRemoteAdbShell,
                                testTag = "settings_allow_remote_adb_shell"
                            ),
                            ToggleChipSpec(
                                label = "Remote Reboot & App Wipe",
                                selected = settings.allowDestructiveLinkOps,
                                onToggle = onSetAllowDestructiveLinkOps,
                                testTag = "settings_allow_destructive_link",
                                destructive = true
                            )
                        )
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
            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.NETWORK) item {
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
            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.NETWORK) item {
                ShizukuStatusCard(
                    status = shizukuStatus,
                    onRequestPermission = onRequestShizukuPermission,
                    onRefresh = onRefreshShizukuStatus
                )
            }

            // 4c. Battery & Power Management (Phone + Wear OS)
            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.SYSTEM) item {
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
                                modifier = Modifier.testTag("settings_battery_mode_${mode.id}")
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "ADB ${powerBudgetState.adbTelemetryIntervalMs / 1000}s • Net ${powerBudgetState.networkRefreshIntervalMs / 1000}s • Scan timeout ${powerBudgetState.discoveryTimeoutMs / 1000}s • Wear Hub ${powerBudgetState.wearHubPollIntervalMs / 1000}s",
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    SettingToggleChip(
                        label = stringResource(R.string.battery_pause_background_title),
                        selected = settings.pausePollingInBackground,
                        onToggle = onSetPausePollingInBackground,
                        testTag = "settings_pause_polling_bg_switch"
                    )
                }
            }

            // 5. Collapsible Hardware Decoders Diagnostics
            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.SYSTEM) item {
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
            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.SYSTEM) item {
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
            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.SYSTEM) item {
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

private enum class SettingsTab(val id: String, val label: String) {
    ALL("all", "All"),
    DECKS("decks", "Decks"),
    STREAM("stream", "Stream & Control"),
    NETWORK("network", "Link & Network"),
    SYSTEM("system", "System & Logs")
}

