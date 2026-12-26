package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.ResolutionLabelStyle
import com.example.core.model.ResolutionTier
import com.example.core.power.BatteryPowerMode
import com.example.core.power.PowerBudgetState
import com.example.core.power.PowerSubsystemOverrides
import com.example.data.AppAccentPreset
import com.example.data.AppThemeMode
import com.example.data.DeckHeroBannerStyle
import com.example.data.DockDeckId
import com.example.data.DockDeckLayoutStyle
import com.example.data.DockSettings
import com.example.data.DockTileCustomConfig
import com.example.data.DockTileOrientation
import com.example.data.FreeformDockDeck
import com.example.data.local.SessionLogEntity
import com.example.ui.DockUiState
import com.example.ui.components.DockTileCustomizerDialog
import com.example.ui.components.DockWidgetStoreDialog
import com.example.ui.components.FreeformDeckEditorDialog
import com.example.ui.components.OpenSourceLicensesDialog
import com.example.ui.components.settings.SettingsActivityLogCard
import com.example.ui.components.settings.SettingsAppearanceCard
import com.example.ui.components.settings.SettingsDecksCard
import com.example.ui.components.settings.SettingsHardwareDecodersCard
import com.example.ui.components.settings.SettingsMaintenanceCard
import com.example.ui.components.settings.SettingsPowerManagementCard
import com.example.ui.components.settings.SettingsPrivacySecurityCard
import com.example.ui.components.settings.SettingsSessionSafetyCard
import com.example.ui.components.settings.SettingsStreamDefaultsCard

@Composable
fun SettingsScreen(
    uiState: DockUiState,
    settings: DockSettings,
    logCount: Int,
    sessionLogs: List<SessionLogEntity> = emptyList(),
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetAccentPreset: (AppAccentPreset) -> Unit,
    onSetUseDynamicColor: (Boolean) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetAutoReconnectAdb: (Boolean) -> Unit,
    onSetAutoReconnectHid: (Boolean) -> Unit,
    onSetLowLatencyDecoder: (Boolean) -> Unit,
    onSetDefaultResolutionTier: (ResolutionTier) -> Unit,
    onSetResolutionLabelStyle: (ResolutionLabelStyle) -> Unit,
    onSetDefaultMaxFps: (Int) -> Unit,
    onClearLogs: () -> Unit,
    onResetAllSettings: () -> Unit,
    onSetAllowRemoteAdbShell: (Boolean) -> Unit = {},
    onSetAllowDestructiveLinkOps: (Boolean) -> Unit = {},
    onClearTrustedLinkPeers: () -> Unit = {},
    trustedPeerCount: Int = 0,
    trustedTlsPinCount: Int = 0,
    powerBudgetState: PowerBudgetState = PowerBudgetState(),
    onSetBatteryPowerMode: (BatteryPowerMode) -> Unit = {},
    onSetPowerSubsystemOverrides: (PowerSubsystemOverrides) -> Unit = {},
    onResetPowerSubsystemOverrides: () -> Unit = {},
    onSetPausePollingInBackground: (Boolean) -> Unit = {},
    onSetShowStreamDeck: (DockDeckLayoutStyle, Boolean) -> Unit = { _, _ -> },
    onSetShowControlDeck: (DockDeckLayoutStyle, Boolean) -> Unit = { _, _ -> },
    onSetShowLinkDeck: (DockDeckLayoutStyle, Boolean) -> Unit = { _, _ -> },
    onSetShowTerminalDeck: (DockDeckLayoutStyle, Boolean) -> Unit = { _, _ -> },
    onSetShowAppsDeck: (DockDeckLayoutStyle, Boolean) -> Unit = { _, _ -> },
    onMoveDeckOrder: (DockDeckLayoutStyle, DockDeckId, Int) -> Unit = { _, _, _ -> },
    onSetDeckLayoutStyle: (DockDeckLayoutStyle) -> Unit = {},
    onUpdateTileConfig: (DockDeckId, DockTileCustomConfig) -> Unit = { _, _ -> },
    onCycleTileOrientation: (DockDeckId) -> Unit = {},
    onUpsertFreeformDeck: (DockDeckLayoutStyle, FreeformDockDeck) -> Unit = { _, _ -> },
    onDeleteFreeformDeck: (DockDeckLayoutStyle, String) -> Unit = { _, _ -> },
    onMoveFreeformDeck: (DockDeckLayoutStyle, String, Int) -> Unit = { _, _, _ -> },
    onSetFreeformDeckVisible: (DockDeckLayoutStyle, String, Boolean) -> Unit = { _, _, _ -> },
    onSetDeckHeroBannerStyle: (DeckHeroBannerStyle) -> Unit = {},
    onPickCustomHeroBanners: (List<Uri>) -> Unit = {},
    onClearCustomHeroBanner: () -> Unit = {},
    onSetShareTelemetryWithPeers: (Boolean) -> Unit = {},
    onSetBackgroundTelemetryEnabled: (Boolean) -> Unit = {},
    onSetBackgroundTelemetryIntervalMinutes: (Int) -> Unit = {},
    onOpenStartupGuide: () -> Unit = {},
    onOpenExternalUrl: (url: String, title: String) -> Unit = { _, _ -> },
    onExportBackup: (Uri) -> Unit = {},
    onImportBackup: (Uri) -> Unit = {},
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportBackup(uri)
    }
    // Zero-permission Android Multi-Photo Picker for up to 5 Deck Hero Banner photos
    val heroBannerMultiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onPickCustomHeroBanners(uris)
        }
    }

    val listState = rememberLazyListState()
    var activeTabId by rememberSaveable { mutableStateOf(SettingsTab.ALL.id) }
    val activeTab = remember(activeTabId) {
        SettingsTab.entries.firstOrNull { it.id == activeTabId } ?: SettingsTab.ALL
    }
    LaunchedEffect(activeTabId) {
        listState.scrollToItem(0)
    }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showClearLogsConfirm by remember { mutableStateOf(false) }
    var showClearPeersConfirm by remember { mutableStateOf(false) }
    var showRestoreBackupConfirm by remember { mutableStateOf(false) }
    var showEnableRemoteAdbConfirm by remember { mutableStateOf(false) }
    var showEnableDestructiveOpsConfirm by remember { mutableStateOf(false) }
    var pendingDeleteFreeform by remember { mutableStateOf<Pair<DockDeckLayoutStyle, FreeformDockDeck>?>(null) }
    var trustVersion by remember { mutableIntStateOf(0) }
    val effectiveTrustedPeerCount = remember(trustedPeerCount, trustVersion) { trustedPeerCount }
    val effectiveTlsPinCount = remember(trustedTlsPinCount, trustVersion) { trustedTlsPinCount }
    var showLicensesDialog by remember { mutableStateOf(false) }
    var customizingDeck by remember { mutableStateOf<DockDeckId?>(null) }
    var editingProfileStyleName by rememberSaveable { mutableStateOf(settings.dockDeckLayoutStyle.name) }
    LaunchedEffect(settings.dockDeckLayoutStyle) {
        editingProfileStyleName = settings.dockDeckLayoutStyle.name
    }
    val editingProfileStyle = remember(editingProfileStyleName) {
        DockDeckLayoutStyle.entries.firstOrNull { it.name == editingProfileStyleName } ?: settings.dockDeckLayoutStyle
    }
    val editingProfile = remember(settings, editingProfileStyle) {
        settings.profileFor(editingProfileStyle)
    }
    var editingFreeform by remember { mutableStateOf<FreeformDockDeck?>(null) }
    var showFreeformDialog by remember { mutableStateOf(false) }
    var showStoreDialog by remember { mutableStateOf(false) }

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
            onDelete = editingFreeform?.let { _ ->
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
                Text("This restores theme, controller skin, accent color, deck layout, banner photos, stream defaults, power modes, and privacy/safety toggles to factory defaults. Your saved ADB devices and shortcuts will be kept.")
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

    if (showClearLogsConfirm) {
        AlertDialog(
            onDismissRequest = { showClearLogsConfirm = false },
            title = { Text("Clear Activity Logs?") },
            text = { Text("This permanently removes all $logCount logged event(s) from this device.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearLogs()
                        showClearLogsConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_clear_logs_button")
                ) {
                    Text("Clear Logs", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearLogsConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showClearPeersConfirm) {
        AlertDialog(
            onDismissRequest = { showClearPeersConfirm = false },
            title = { Text("Clear Trusted Peers?") },
            text = { Text("Removes all saved trusted Link peers and pinned TLS certificates. Previously paired devices will need to be approved again.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearTrustedLinkPeers()
                        trustVersion += 1
                        showClearPeersConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_clear_peers_button")
                ) {
                    Text("Clear Peers", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearPeersConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showRestoreBackupConfirm) {
        AlertDialog(
            onDismissRequest = { showRestoreBackupConfirm = false },
            title = { Text("Restore Backup File?") },
            text = { Text("Choosing a backup JSON overwrites your saved device profiles, custom modes, deck layouts, and macros. Pairing PINs and private keys are never included.") },
            confirmButton = {
                Button(
                    onClick = {
                        showRestoreBackupConfirm = false
                        importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                    modifier = Modifier.testTag("confirm_restore_backup_button")
                ) {
                    Text("Choose File", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreBackupConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showEnableRemoteAdbConfirm) {
        AlertDialog(
            onDismissRequest = { showEnableRemoteAdbConfirm = false },
            title = { Text("Allow Remote ADB Shell?") },
            text = { Text("Authenticated browser/PIN clients on your Web Hub will be able to run arbitrary ADB shell commands on connected devices.") },
            confirmButton = {
                Button(
                    onClick = {
                        onSetAllowRemoteAdbShell(true)
                        showEnableRemoteAdbConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_enable_remote_adb_button")
                ) {
                    Text("Enable", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEnableRemoteAdbConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showEnableDestructiveOpsConfirm) {
        AlertDialog(
            onDismissRequest = { showEnableDestructiveOpsConfirm = false },
            title = { Text("Allow Destructive Link Ops?") },
            text = { Text("This unlocks remote reboot, power-off, bootloader, and app uninstall actions across Link and Hub.") },
            confirmButton = {
                Button(
                    onClick = {
                        onSetAllowDestructiveLinkOps(true)
                        showEnableDestructiveOpsConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_enable_destructive_ops_button")
                ) {
                    Text("Enable", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEnableDestructiveOpsConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    pendingDeleteFreeform?.let { (profileStyle, deck) ->
        AlertDialog(
            onDismissRequest = { pendingDeleteFreeform = null },
            title = { Text("Delete \"${deck.title}\"?") },
            text = { Text("This removes the freeform widget from your ${profileStyle.label} profile.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteFreeformDeck(profileStyle, deck.id)
                        pendingDeleteFreeform = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_freeform_button")
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteFreeform = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                            text = "Theme, Dock decks, stream defaults, power, privacy & system",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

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

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {

            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.APPEARANCE) {
                item(key = "settings_card_appearance") {
                    SettingsAppearanceCard(
                        settings = settings,
                        onSetThemeMode = onSetThemeMode,
                        onSetAccentPreset = onSetAccentPreset,
                        onSetUseDynamicColor = onSetUseDynamicColor
                    )
                }
            }

            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.DECKS) {
                item(key = "settings_card_decks") {
                    SettingsDecksCard(
                        settings = settings,
                        editingProfileStyle = editingProfileStyle,
                        editingProfile = editingProfile,
                        onSelectEditingProfileStyle = { editingProfileStyleName = it.name },
                        onSetDeckLayoutStyle = onSetDeckLayoutStyle,
                        onSetDeckHeroBannerStyle = onSetDeckHeroBannerStyle,
                        onLaunchMultiPhotoPicker = {
                            heroBannerMultiPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onClearCustomHeroBanner = onClearCustomHeroBanner,
                        onSetShowLinkDeck = onSetShowLinkDeck,
                        onSetShowControlDeck = onSetShowControlDeck,
                        onSetShowStreamDeck = onSetShowStreamDeck,
                        onSetShowTerminalDeck = onSetShowTerminalDeck,
                        onSetShowAppsDeck = onSetShowAppsDeck,
                        onCycleTileOrientation = onCycleTileOrientation,
                        onCustomizeTile = { customizingDeck = it },
                        onMoveDeckOrder = onMoveDeckOrder,
                        onOpenWidgetStore = { showStoreDialog = true },
                        onOpenNewFreeform = {
                            editingFreeform = null
                            showFreeformDialog = true
                        },
                        onEditFreeform = { ff ->
                            editingFreeform = ff
                            showFreeformDialog = true
                        },
                        onSetFreeformDeckVisible = onSetFreeformDeckVisible,
                        onMoveFreeformDeck = onMoveFreeformDeck,
                        onDeleteFreeformDeck = { style, id ->
                            val target = editingProfile.freeformDecks.firstOrNull { it.id == id }
                            if (target != null) pendingDeleteFreeform = style to target
                        }
                    )
                }
            }

            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.DEFAULTS) {
                item(key = "settings_card_session") {
                    SettingsSessionSafetyCard(
                        settings = settings,
                        onSetKeepScreenOn = onSetKeepScreenOn,
                        onSetAutoReconnectAdb = onSetAutoReconnectAdb,
                        onSetAutoReconnectHid = onSetAutoReconnectHid
                    )
                }

                item(key = "settings_card_stream_defaults") {
                    SettingsStreamDefaultsCard(
                        settings = settings,
                        onSetLowLatencyDecoder = onSetLowLatencyDecoder,
                        onSetResolutionLabelStyle = onSetResolutionLabelStyle,
                        onSetDefaultResolutionTier = onSetDefaultResolutionTier,
                        onSetDefaultMaxFps = onSetDefaultMaxFps
                    )
                }
            }

            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.POWER) {
                item(key = "settings_card_power") {
                    SettingsPowerManagementCard(
                        settings = settings,
                        powerBudgetState = powerBudgetState,
                        onSetBatteryPowerMode = onSetBatteryPowerMode,
                        onSetPowerSubsystemOverrides = onSetPowerSubsystemOverrides,
                        onResetPowerSubsystemOverrides = onResetPowerSubsystemOverrides,
                        onSetBackgroundTelemetryIntervalMinutes = onSetBackgroundTelemetryIntervalMinutes,
                        onSetPausePollingInBackground = onSetPausePollingInBackground,
                        onOpenPrivacyTab = { activeTabId = SettingsTab.PRIVACY.id }
                    )
                }
            }

            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.PRIVACY) {
                item(key = "settings_card_privacy") {
                    SettingsPrivacySecurityCard(
                        settings = settings,
                        adbKeyFingerprint = uiState.adbKeyFingerprint,
                        trustedPeerCount = effectiveTrustedPeerCount,
                        tlsPinCount = effectiveTlsPinCount,
                        onSetShareTelemetryWithPeers = onSetShareTelemetryWithPeers,
                        onSetBackgroundTelemetryEnabled = onSetBackgroundTelemetryEnabled,
                        onSetAllowRemoteAdbShell = { enabled ->
                            if (enabled) showEnableRemoteAdbConfirm = true
                            else onSetAllowRemoteAdbShell(false)
                        },
                        onSetAllowDestructiveLinkOps = { enabled ->
                            if (enabled) showEnableDestructiveOpsConfirm = true
                            else onSetAllowDestructiveLinkOps(false)
                        },
                        onClearTrustedLinkPeers = { showClearPeersConfirm = true }
                    )
                }
            }

            if (activeTab == SettingsTab.ALL || activeTab == SettingsTab.SYSTEM) {
                item(key = "settings_card_decoders") {
                    SettingsHardwareDecodersCard(uiState = uiState)
                }

                item(key = "settings_card_logs") {
                    SettingsActivityLogCard(sessionLogs = sessionLogs)
                }

                item(key = "settings_card_about") {
                    SettingsMaintenanceCard(
                        logCount = logCount,
                        onClearLogs = { showClearLogsConfirm = true },
                        onRequestReset = { showResetConfirm = true },
                        onExportBackup = { exportBackupLauncher.launch("docklink-backup.json") },
                        onImportBackup = { showRestoreBackupConfirm = true },
                        onOpenStartupGuide = onOpenStartupGuide,
                        onOpenLicenses = { showLicensesDialog = true }
                    )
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
    DEFAULTS("defaults", "Stream Defaults"),
    POWER("power", "Power"),
    PRIVACY("privacy", "Privacy"),
    SYSTEM("system", "System & Backup")
}
