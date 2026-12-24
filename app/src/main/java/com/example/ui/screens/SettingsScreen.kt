package com.example.ui.screens

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.model.AdbConnectionState
import com.example.core.model.ResolutionLabelStyle
import com.example.core.model.ResolutionTier
import com.example.core.model.StreamConfig
import com.example.core.power.BatteryPowerMode
import com.example.core.power.PowerBudgetState
import com.example.data.AppAccentPreset
import com.example.data.AppThemeMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Add
import com.example.data.ControlDeckTransportScope
import com.example.data.DeckHeroBannerStyle
import com.example.data.DockDeckId
import com.example.data.DockDeckLayoutStyle
import com.example.data.DockSettings
import com.example.data.DockTileCustomConfig
import com.example.data.DockTileOrientation
import com.example.data.FreeformDockDeck
import com.example.data.StreamDeckModeScope
import com.example.data.TermuxDeckModeScope
import com.example.data.TrackpadAccelCurve
import com.example.data.VolumeKeyClickMode
import com.example.data.local.SessionLogEntity
import com.example.ui.DockUiState
import com.example.ui.components.DockTileCustomizerDialog
import com.example.ui.components.DockWidgetStoreDialog
import com.example.ui.components.FreeformDeckEditorDialog
import com.example.ui.components.MachinedCard
import com.example.ui.components.OpenSourceLicensesDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingToggleChip
import com.example.ui.components.SettingToggleChipFlow
import com.example.ui.components.TelemetryPill
import com.example.ui.components.ToggleChipSpec
import com.example.ui.components.settings.DeckHeroBannerPickerSection
import com.example.ui.components.settings.SettingsPowerManagementCard
import com.example.ui.components.settings.SettingsPrivacySecurityCard
import com.example.ui.icons.filled.AspectRatio
import com.example.ui.icons.filled.AutoAwesome
import com.example.ui.icons.filled.DeleteSweep
import com.example.ui.icons.filled.DisplaySettings
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Fullscreen
import com.example.ui.icons.filled.Gavel
import com.example.ui.icons.filled.GridView
import com.example.ui.icons.filled.Memory
import com.example.ui.icons.filled.MonitorHeart
import com.example.ui.icons.filled.Palette
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.icons.filled.Router
import com.example.ui.icons.filled.SwapVert
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.ViewCarousel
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
    onSetAllowRemoteAdbShell: (Boolean) -> Unit = {},
    onSetAllowDestructiveLinkOps: (Boolean) -> Unit = {},
    onClearTrustedLinkPeers: () -> Unit = {},
    powerBudgetState: PowerBudgetState = PowerBudgetState(),
    onSetBatteryPowerMode: (BatteryPowerMode) -> Unit = {},
    onSetPausePollingInBackground: (Boolean) -> Unit = {},
    onSetStreamDeckModeScope: (StreamDeckModeScope) -> Unit = {},
    onSetControlDeckTransportScope: (ControlDeckTransportScope) -> Unit = {},
    onSetTermuxDeckModeScope: (TermuxDeckModeScope) -> Unit = {},
    onSetShowStreamDeck: (DockDeckLayoutStyle, Boolean) -> Unit = { _, _ -> },
    onSetShowControlDeck: (DockDeckLayoutStyle, Boolean) -> Unit = { _, _ -> },
    onSetShowLinkDeck: (DockDeckLayoutStyle, Boolean) -> Unit = { _, _ -> },
    onSetShowTerminalDeck: (DockDeckLayoutStyle, Boolean) -> Unit = { _, _ -> },
    onSetShowAppsDeck: (DockDeckLayoutStyle, Boolean) -> Unit = { _, _ -> },
    onMoveDeckOrder: (DockDeckLayoutStyle, DockDeckId, Int) -> Unit = { _, _, _ -> },
    onSetDeckLayoutStyle: (DockDeckLayoutStyle) -> Unit = {},
    onToggleDeckExpanded: (DockDeckId) -> Unit = {},
    onUpdateTileConfig: (DockDeckId, DockTileCustomConfig) -> Unit = { _, _ -> },
    onCycleTileOrientation: (DockDeckId) -> Unit = {},
    onUpsertFreeformDeck: (DockDeckLayoutStyle, FreeformDockDeck) -> Unit = { _, _ -> },
    onDeleteFreeformDeck: (DockDeckLayoutStyle, String) -> Unit = { _, _ -> },
    onMoveFreeformDeck: (DockDeckLayoutStyle, String, Int) -> Unit = { _, _, _ -> },
    onSetFreeformDeckVisible: (DockDeckLayoutStyle, String, Boolean) -> Unit = { _, _, _ -> },
    onSetDeckHeroBannerStyle: (DeckHeroBannerStyle) -> Unit = {},
    onPickCustomHeroBanner: (Uri) -> Unit = {},
    onClearCustomHeroBanner: () -> Unit = {},
    onSetShareTelemetryWithPeers: (Boolean) -> Unit = {},
    onSetBackgroundTelemetryEnabled: (Boolean) -> Unit = {},
    onSetBackgroundTelemetryIntervalMinutes: (Int) -> Unit = {},
    onOpenStartupGuide: () -> Unit = {},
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
    var customizingDeck by remember { mutableStateOf<DockDeckId?>(null) }
    var editingProfileStyleName by rememberSaveable { mutableStateOf(settings.dockDeckLayoutStyle.name) }
    val editingProfileStyle = remember(editingProfileStyleName) {
        DockDeckLayoutStyle.entries.firstOrNull { it.name == editingProfileStyleName } ?: settings.dockDeckLayoutStyle
    }
    val editingProfile = remember(settings, editingProfileStyle) {
        settings.profileFor(editingProfileStyle)
    }
    var editingFreeform by remember { mutableStateOf<FreeformDockDeck?>(null) }
    var showFreeformDialog by remember { mutableStateOf(false) }
    var showStoreDialog by remember { mutableStateOf(false) }
    var decodersExpanded by remember { mutableStateOf(false) }
    var logsExpanded by remember { mutableStateOf(false) }
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    customizingDeck?.let { deckId ->
        val cfg = settings.dockTileConfigs[deckId.id] ?: DockTileCustomConfig(
            orientation = if (deckId.id in settings.dockExpandedDeckIds) {
                DockTileOrientation.HORIZONTAL
            } else {
                DockTileOrientation.COMPACT
            }
        )
        DockTileCustomizerDialog(
            deckTitle = deckId.label,
            initialConfig = cfg,
            onDismiss = { customizingDeck = null },
            onSave = { updated -> onUpdateTileConfig(deckId, updated) }
        )
    }

    if (showFreeformDialog) {
        FreeformDeckEditorDialog(
            initialDeck = editingFreeform,
            onDismiss = {
                showFreeformDialog = false
                editingFreeform = null
            },
            onSave = { saved -> onUpsertFreeformDeck(editingProfileStyle, saved) },
            onDelete = editingFreeform?.let { existing ->
                { id -> onDeleteFreeformDeck(editingProfileStyle, id) }
            }
        )
    }

    if (showStoreDialog) {
        val profileHiddenBuiltIns = DockDeckId.normalizeOrder(editingProfile.deckOrder).filterNot {
            editingProfile.isDeckVisible(it)
        }
        val profileHiddenFreeforms = editingProfile.freeformDecks.filterNot { it.isVisible }
        DockWidgetStoreDialog(
            profileLabel = editingProfileStyle.label,
            layoutStyle = editingProfileStyle,
            hiddenDecks = profileHiddenBuiltIns,
            hiddenFreeformDecks = profileHiddenFreeforms,
            onAddBuiltInDeck = { deckId ->
                when (deckId) {
                    DockDeckId.LINK -> onSetShowLinkDeck(editingProfileStyle, true)
                    DockDeckId.CONTROL -> onSetShowControlDeck(editingProfileStyle, true)
                    DockDeckId.STREAM -> onSetShowStreamDeck(editingProfileStyle, true)
                    DockDeckId.TERMINAL -> onSetShowTerminalDeck(editingProfileStyle, true)
                    DockDeckId.APPS -> onSetShowAppsDeck(editingProfileStyle, true)
                }
            },
            onRestoreFreeformDeck = { id -> onSetFreeformDeckVisible(editingProfileStyle, id, true) },
            onAddTemplateDeck = { deck -> onUpsertFreeformDeck(editingProfileStyle, deck) },
            onOpenCustomBuilder = {
                editingFreeform = null
                showFreeformDialog = true
            },
            onDismiss = { showStoreDialog = false }
        )
    }

    // Zero-permission Android Photo Picker for custom Deck Hero Banner
    val heroBannerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickCustomHeroBanner(uri)
        }
    }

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
                Text("This restores theme, accent color, deck layout, stream defaults, ports, and power settings to factory defaults. Your saved ADB devices and shortcuts will be kept.")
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
            item(key = "settings_header") {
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
                            text = "Theme, Dock decks, stream defaults, power, privacy & Hub",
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
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("settings_tab_${tab.id}")
                        )
                    }
                }
            }

            // 1. APPEARANCE & THEME
            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.APPEARANCE) {
                item(key = "settings_card_appearance") {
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
                                    label = { Text(mode.label, maxLines = 1, softWrap = false) },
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
                            Spacer(Modifier.height(10.dp))
                            SettingToggleChip(
                                label = "Material You Dynamic Color",
                                selected = settings.useDynamicColor,
                                onToggle = onSetUseDynamicColor,
                                testTag = "settings_dynamic_color_switch"
                            )
                        }
                    }
                }
            }

            // 2. DOCK DECKS & BANNERS
            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.DECKS) {
                item(key = "settings_card_decks") {
                    MachinedCard {
                        SectionHeader(
                            title = "Dock Decks & Banners",
                            icon = Icons.Filled.Tune
                        )
                        Spacer(Modifier.height(8.dp))

                        // Dock Layout Style (exclusively configured in Settings)
                        Text(
                            text = "Dock Deck Layout",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = settings.dockDeckLayoutStyle.description,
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
                            DockDeckLayoutStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = settings.dockDeckLayoutStyle == style,
                                    onClick = {
                                        editingProfileStyleName = style.name
                                        onSetDeckLayoutStyle(style)
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (style == DockDeckLayoutStyle.CLASSIC_BANNERS) {
                                                Icons.Filled.ViewCarousel
                                            } else {
                                                Icons.Filled.GridView
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(style.label, maxLines = 1, softWrap = false) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_dock_layout_${style.id}")
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(10.dp))

                        // Deck Hero Banner + Zero-Permission Phone Photo Picker
                        DeckHeroBannerPickerSection(
                            selectedStyle = settings.deckHeroBannerStyle,
                            customHeroBannerPath = settings.customHeroBannerPath,
                            onSelectStyle = onSetDeckHeroBannerStyle,
                            onLaunchPhotoPicker = {
                                heroBannerPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onClearCustomPhoto = onClearCustomHeroBanner
                        )

                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(10.dp))

                        // Separate Profile Selector (Classic Banners vs Touch Grid)
                        Text(
                            text = "Customize Profile Decks (${editingProfileStyle.label})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Classic Banners and Touch Grid each store separate visibility, ordering, and widgets.",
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
                            DockDeckLayoutStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = editingProfileStyle == style,
                                    onClick = { editingProfileStyleName = style.name },
                                    label = { Text("${style.label} Profile", maxLines = 1, softWrap = false) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_profile_scope_${style.id}")
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Visible Dock Decks & Order for selected profile
                        Text(
                            text = "Visible Dock Decks & Order",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (editingProfileStyle == DockDeckLayoutStyle.COMPACT_GRID) {
                                "Long-press a grid tile on Dock or adjust your Touch Grid profile below."
                            } else {
                                "Long-press a banner on Dock or adjust your Classic Banners profile below."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        val orderedDecks = remember(editingProfile.deckOrder) {
                            DockDeckId.normalizeOrder(editingProfile.deckOrder)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            orderedDecks.forEachIndexed { idx, deckId ->
                                val isShown = editingProfile.isDeckVisible(deckId)
                                val onToggle: (Boolean) -> Unit = when (deckId) {
                                    DockDeckId.LINK -> { v -> onSetShowLinkDeck(editingProfileStyle, v) }
                                    DockDeckId.CONTROL -> { v -> onSetShowControlDeck(editingProfileStyle, v) }
                                    DockDeckId.STREAM -> { v -> onSetShowStreamDeck(editingProfileStyle, v) }
                                    DockDeckId.TERMINAL -> { v -> onSetShowTerminalDeck(editingProfileStyle, v) }
                                    DockDeckId.APPS -> { v -> onSetShowAppsDeck(editingProfileStyle, v) }
                                }
                                val tileConfig = settings.dockTileConfigs[deckId.id] ?: DockTileCustomConfig(
                                    orientation = if (deckId.id in settings.dockExpandedDeckIds) {
                                        DockTileOrientation.HORIZONTAL
                                    } else {
                                        DockTileOrientation.COMPACT
                                    }
                                )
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
                                        if (editingProfileStyle == DockDeckLayoutStyle.COMPACT_GRID) {
                                            IconButton(
                                                onClick = { onCycleTileOrientation(deckId) },
                                                enabled = isShown,
                                                modifier = Modifier.testTag("settings_expand_deck_${deckId.id}")
                                            ) {
                                                Icon(
                                                    imageVector = when (tileConfig.orientation) {
                                                        DockTileOrientation.COMPACT -> Icons.Filled.GridView
                                                        DockTileOrientation.HORIZONTAL -> Icons.Filled.ViewCarousel
                                                        DockTileOrientation.VERTICAL -> Icons.Filled.SwapVert
                                                    },
                                                    contentDescription = "Cycle ${deckId.label} layout (${tileConfig.orientation.label})",
                                                    tint = if (tileConfig.orientation != DockTileOrientation.COMPACT) {
                                                        MaterialTheme.colorScheme.secondary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { customizingDeck = deckId },
                                                enabled = isShown,
                                                modifier = Modifier.testTag("settings_customize_tile_${deckId.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Edit,
                                                    contentDescription = "Customize ${deckId.label} One UI widget",
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { onMoveDeckOrder(editingProfileStyle, deckId, -1) },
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
                                            onClick = { onMoveDeckOrder(editingProfileStyle, deckId, 1) },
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Widgets & Freeform (${editingProfile.freeformDecks.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Open Widget Store or create custom banners & One UI grid tiles for ${editingProfileStyle.label}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilledTonalButton(
                                    onClick = { showStoreDialog = true },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_open_widget_store_btn")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Store", maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(
                                    onClick = {
                                        editingFreeform = null
                                        showFreeformDialog = true
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_add_freeform_deck_btn")
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("New", maxLines = 1, softWrap = false)
                                }
                            }
                        }

                        if (editingProfile.freeformDecks.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                editingProfile.freeformDecks.forEachIndexed { idx, ffDeck ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = ffDeck.title + if (!ffDeck.isVisible) " (Hidden)" else "",
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${ffDeck.feature.label} · ${ffDeck.orientation.label}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (!ffDeck.isVisible) {
                                                TextButton(
                                                    onClick = { onSetFreeformDeckVisible(editingProfileStyle, ffDeck.id, true) },
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    Text("Show")
                                                }
                                            }
                                            IconButton(
                                                onClick = { onMoveFreeformDeck(editingProfileStyle, ffDeck.id, -1) },
                                                enabled = idx > 0
                                            ) {
                                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Move ${ffDeck.title} up", modifier = Modifier.size(20.dp))
                                            }
                                            IconButton(
                                                onClick = { onMoveFreeformDeck(editingProfileStyle, ffDeck.id, 1) },
                                                enabled = idx < editingProfile.freeformDecks.lastIndex
                                            ) {
                                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Move ${ffDeck.title} down", modifier = Modifier.size(20.dp))
                                            }
                                            IconButton(
                                                onClick = {
                                                    editingFreeform = ffDeck
                                                    showFreeformDialog = true
                                                }
                                            ) {
                                                Icon(Icons.Filled.Edit, contentDescription = "Edit ${ffDeck.title}", modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(
                                                onClick = { onDeleteFreeformDeck(editingProfileStyle, ffDeck.id) }
                                            ) {
                                                Icon(Icons.Filled.Delete, contentDescription = "Delete ${ffDeck.title}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                            }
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
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_stream_deck_scope_${scope.id}")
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
                            text = "Switch Control Deck transport between All Modes, ADB Control, BT Control, and Remote Desktop Control",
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
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_control_deck_scope_${scope.id}")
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
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_termux_deck_scope_${scope.id}")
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
            }

            // 3. STREAM & INPUT DEFAULTS
            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.DEFAULTS) {
                item(key = "settings_card_session") {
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

                item(key = "settings_card_stream_defaults") {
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
                                    label = {
                                        Text(
                                            StreamConfig.formatFpsLabel(fps),
                                            style = MonoTextStyle
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_default_fps_$fps")
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                    }
                }

                item(key = "settings_card_control_input") {
                    MachinedCard {
                        SectionHeader(
                            title = "Control & Wear Input",
                            icon = Icons.Filled.TouchApp
                        )
                        Spacer(Modifier.height(8.dp))

                        SettingToggleChipFlow(
                            items = listOf(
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

                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = "Volume Button Mouse Clicks",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Use hardware volume keys for clicks on Trackpad & Air Mouse (in-app only, no Accessibility Service)",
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

                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = "Trackpad Acceleration Curve",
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
                    }
                }
            }

            // 4. BATTERY & POWER MANAGEMENT (including Telemetry Sync Interval)
            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.POWER) {
                item(key = "settings_card_power") {
                    SettingsPowerManagementCard(
                        settings = settings,
                        powerBudgetState = powerBudgetState,
                        onSetBatteryPowerMode = onSetBatteryPowerMode,
                        onSetBackgroundTelemetryIntervalMinutes = onSetBackgroundTelemetryIntervalMinutes,
                        onSetPausePollingInBackground = onSetPausePollingInBackground
                    )
                }
            }

            // 5. PRIVACY & SECURITY (DockLink Telemetry, Remote Access & Trust)
            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.PRIVACY) {
                item(key = "settings_card_privacy") {
                    SettingsPrivacySecurityCard(
                        settings = settings,
                        adbKeyFingerprint = uiState.adbKeyFingerprint,
                        onSetShareTelemetryWithPeers = onSetShareTelemetryWithPeers,
                        onSetBackgroundTelemetryEnabled = onSetBackgroundTelemetryEnabled,
                        onSetAllowRemoteAdbShell = onSetAllowRemoteAdbShell,
                        onSetAllowDestructiveLinkOps = onSetAllowDestructiveLinkOps,
                        onClearTrustedLinkPeers = onClearTrustedLinkPeers
                    )
                }
            }

            // 6. HUB SERVER, DIAGNOSTICS & ABOUT
            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.SYSTEM) {
                item(key = "settings_card_webhub") {
                    MachinedCard {
                        SectionHeader(
                            title = "Web Hub Server",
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
                                    .testTag("settings_rotate_webhub_pin_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Rotate PIN", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                item(key = "settings_card_decoders") {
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

                item(key = "settings_card_logs") {
                    MachinedCard {
                        SectionHeader(
                            title = "Activity Log (${sessionLogs.size})",
                            icon = Icons.Filled.MonitorHeart,
                            trailing = {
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

                item(key = "settings_card_about") {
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
                                Text("Clear Logs ($logCount)", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = { showResetConfirm = true },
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
                                Text("Reset Defaults", color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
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
                                Text("Startup Guide", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = { showLicensesDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_open_licenses_button")
                            ) {
                                Icon(Icons.Filled.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.settings_licenses_button), maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class SettingsTab(val id: String, val label: String) {
    ALL("all", "All"),
    APPEARANCE("appearance", "Appearance"),
    DECKS("decks", "Dock Decks"),
    DEFAULTS("defaults", "Stream & Input"),
    POWER("power", "Power"),
    PRIVACY("privacy", "Privacy"),
    SYSTEM("system", "Hub & System")
}
