package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.components.DockMotion
import com.example.ui.components.DockTileCustomizerDialog
import com.example.ui.components.DockWidgetStoreDialog
import com.example.ui.components.FreeformDeckEditorDialog
import com.example.ui.components.OpenSourceLicensesDialog
import com.example.ui.components.settings.SettingsActivityLogCard
import com.example.ui.components.settings.SettingsAppearanceCard
import com.example.ui.components.settings.SettingsCollapsibleSection
import com.example.ui.components.settings.SettingsDecksCard
import com.example.ui.components.settings.SettingsHardwareDecodersCard
import com.example.ui.components.settings.SettingsMaintenanceCard
import com.example.ui.components.settings.SettingsPowerManagementCard
import com.example.ui.components.settings.SettingsPrivacySecurityCard
import com.example.ui.components.settings.SettingsSessionSafetyCard
import com.example.ui.components.settings.SettingsStreamDefaultsCard
import com.example.ui.components.settings.SettingsTab
import com.example.ui.components.settings.SettingsTransportHeader
import com.example.ui.components.settings.SettingsViewMode

@OptIn(ExperimentalMaterial3Api::class)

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
    onSetBeautifulLoadingBars: (Boolean) -> Unit = {},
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
    var viewMode by rememberSaveable { mutableStateOf(SettingsViewMode.DECKS) }
    var activeTabId by rememberSaveable { mutableStateOf(SettingsTab.APPEARANCE.id) }
    var headerDrawerExpanded by rememberSaveable { mutableStateOf(false) }
    var appearanceExpanded by rememberSaveable { mutableStateOf(false) }
    var decksExpanded by rememberSaveable { mutableStateOf(false) }
    var defaultsExpanded by rememberSaveable { mutableStateOf(false) }
    var powerExpanded by rememberSaveable { mutableStateOf(false) }
    var privacyExpanded by rememberSaveable { mutableStateOf(false) }
    var systemExpanded by rememberSaveable { mutableStateOf(false) }
    val activeTab = remember(activeTabId) {
        SettingsTab.entries.firstOrNull { it.id == activeTabId } ?: SettingsTab.APPEARANCE
    }
    LaunchedEffect(activeTabId, viewMode) {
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

    val appearanceSummary = remember(settings.themeMode, settings.accentPreset, settings.useDynamicColor) {
        buildList {
            add(settings.themeMode.label)
            add(if (settings.useDynamicColor) "Dynamic Color" else settings.accentPreset.label)
        }.joinToString(" · ")
    }
    val activeDeckCount = remember(editingProfile) {
        DockDeckId.entries.count { editingProfile.isDeckVisible(it) } +
            editingProfile.freeformDecks.count { it.isVisible }
    }
    val decksSummary = remember(editingProfileStyle, activeDeckCount) {
        "${editingProfileStyle.label} · $activeDeckCount active decks"
    }
    val defaultsSummary = remember(
        settings.defaultResolutionTierId,
        settings.resolutionLabelStyle,
        settings.defaultMaxFps,
        settings.lowLatencyDecoder
    ) {
        val tier = ResolutionTier.entries.firstOrNull { it.id == settings.defaultResolutionTierId }
            ?: ResolutionTier.P1080
        buildList {
            add(tier.labelFor(settings.resolutionLabelStyle))
            add("${settings.defaultMaxFps}fps")
            if (settings.lowLatencyDecoder) add("Low Latency")
        }.joinToString(" · ")
    }
    val powerSummary = remember(settings.batteryPowerMode, powerBudgetState.summaryLabel, settings.pausePollingInBackground) {
        buildList {
            add(powerBudgetState.summaryLabel.ifBlank { settings.batteryPowerMode.label })
            if (settings.pausePollingInBackground) add("Paused in BG")
        }.joinToString(" · ")
    }
    val privacySummary = remember(settings.shareTelemetryWithPeers, effectiveTrustedPeerCount, effectiveTlsPinCount) {
        val trustCount = effectiveTrustedPeerCount + effectiveTlsPinCount
        buildList {
            add(if (settings.shareTelemetryWithPeers) "Telemetry On" else "Telemetry Off")
            add(if (trustCount == 1) "1 trusted peer" else "$trustCount trusted peers")
        }.joinToString(" · ")
    }
    val systemSummary = remember(logCount, uiState.hardwareDecoders.size) {
        buildList {
            if (uiState.hardwareDecoders.isNotEmpty()) add("${uiState.hardwareDecoders.size} decoders")
            add(if (logCount == 1) "1 log" else "$logCount logs")
            add("Backup")
        }.joinToString(" · ")
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWideSettings = maxWidth >= 780.dp
        val settingsMaxWidth = if (isWideSettings) 1160.dp else 680.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = settingsMaxWidth)
        ) {
            SettingsTransportHeader(
                viewMode = viewMode,
                activeTab = activeTab,
                drawerExpanded = headerDrawerExpanded,
                onDrawerExpandedChange = { headerDrawerExpanded = it },
                onSelectViewMode = { mode -> viewMode = mode },
                onNavigateBack = onNavigateBack,
                onOpenStartupGuide = onOpenStartupGuide,
                onExportBackup = { exportBackupLauncher.launch("docklink-backup.json") }
            )

            if (viewMode == SettingsViewMode.TABS && !isWideSettings) {
                val selectedTabIndex = SettingsTab.entries.indexOf(activeTab).coerceAtLeast(0)
                PrimaryScrollableTabRow(
                    selectedTabIndex = selectedTabIndex,
                    edgePadding = 12.dp,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    SettingsTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Tab(
                            selected = selected,
                            onClick = { activeTabId = tab.id },
                            icon = {
                                Icon(
                                    imageVector = tab.iconVector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            text = {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.testTag("settings_tab_${tab.id}")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (isWideSettings && viewMode == SettingsViewMode.TABS) {
                    Column(
                        modifier = Modifier
                            .width(224.dp)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SettingsTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val accent = tab.accentColor()
                            Surface(
                                onClick = { activeTabId = tab.id },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) accent.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent.copy(alpha = 0.75f)
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("settings_rail_tab_${tab.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (selected) accent.copy(alpha = 0.22f)
                                                else MaterialTheme.colorScheme.surfaceContainerHigh
                                            )
                                    ) {
                                        Icon(
                                            imageVector = tab.iconVector(),
                                            contentDescription = null,
                                            tint = if (selected) accent
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                }

                AnimatedContent(
                    targetState = if (viewMode == SettingsViewMode.DECKS) null else activeTab,
                    transitionSpec = { DockMotion.contentSwitch },
                    label = "settingsDomainContent",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) { currentTab ->
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = if (isWideSettings) 16.dp else 12.dp,
                            vertical = 12.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (currentTab == null || currentTab == SettingsTab.APPEARANCE) {
                            item(key = "settings_card_appearance") {
                                SettingsCollapsibleSection(
                                    title = stringResource(SettingsTab.APPEARANCE.labelRes),
                                    summary = appearanceSummary,
                                    icon = SettingsTab.APPEARANCE.iconVector(),
                                    accentColor = SettingsTab.APPEARANCE.accentColor(),
                                    expanded = appearanceExpanded,
                                    alwaysExpanded = currentTab == SettingsTab.APPEARANCE,
                                    onToggle = { appearanceExpanded = !appearanceExpanded },
                                    testTag = "settings_section_toggle_appearance"
                                ) {
                                    SettingsAppearanceCard(
                                        settings = settings,
                                        onSetThemeMode = onSetThemeMode,
                                        onSetAccentPreset = onSetAccentPreset,
                                        onSetUseDynamicColor = onSetUseDynamicColor,
                                        onSetBeautifulLoadingBars = onSetBeautifulLoadingBars
                                    )
                                }
                            }
                        }

                        if (currentTab == null || currentTab == SettingsTab.DECKS) {
                            item(key = "settings_card_decks") {
                                SettingsCollapsibleSection(
                                    title = stringResource(SettingsTab.DECKS.labelRes),
                                    summary = decksSummary,
                                    icon = SettingsTab.DECKS.iconVector(),
                                    accentColor = SettingsTab.DECKS.accentColor(),
                                    expanded = decksExpanded,
                                    alwaysExpanded = currentTab == SettingsTab.DECKS,
                                    onToggle = { decksExpanded = !decksExpanded },
                                    testTag = "settings_section_toggle_decks"
                                ) {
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
                        }

                        if (currentTab == null || currentTab == SettingsTab.DEFAULTS) {
                            item(key = "settings_card_defaults") {
                                SettingsCollapsibleSection(
                                    title = stringResource(SettingsTab.DEFAULTS.labelRes),
                                    summary = defaultsSummary,
                                    icon = SettingsTab.DEFAULTS.iconVector(),
                                    accentColor = SettingsTab.DEFAULTS.accentColor(),
                                    expanded = defaultsExpanded,
                                    alwaysExpanded = currentTab == SettingsTab.DEFAULTS,
                                    onToggle = { defaultsExpanded = !defaultsExpanded },
                                    testTag = "settings_section_toggle_defaults"
                                ) {
                                    SettingsSessionSafetyCard(
                                        settings = settings,
                                        onSetKeepScreenOn = onSetKeepScreenOn,
                                        onSetAutoReconnectAdb = onSetAutoReconnectAdb,
                                        onSetAutoReconnectHid = onSetAutoReconnectHid
                                    )
                                    SettingsStreamDefaultsCard(
                                        settings = settings,
                                        onSetLowLatencyDecoder = onSetLowLatencyDecoder,
                                        onSetResolutionLabelStyle = onSetResolutionLabelStyle,
                                        onSetDefaultResolutionTier = onSetDefaultResolutionTier,
                                        onSetDefaultMaxFps = onSetDefaultMaxFps
                                    )
                                }
                            }
                        }

                        if (currentTab == null || currentTab == SettingsTab.POWER) {
                            item(key = "settings_card_power") {
                                SettingsCollapsibleSection(
                                    title = stringResource(SettingsTab.POWER.labelRes),
                                    summary = powerSummary,
                                    icon = SettingsTab.POWER.iconVector(),
                                    accentColor = SettingsTab.POWER.accentColor(),
                                    expanded = powerExpanded,
                                    alwaysExpanded = currentTab == SettingsTab.POWER,
                                    onToggle = { powerExpanded = !powerExpanded },
                                    testTag = "settings_section_toggle_power"
                                ) {
                                    SettingsPowerManagementCard(
                                        settings = settings,
                                        powerBudgetState = powerBudgetState,
                                        onSetBatteryPowerMode = onSetBatteryPowerMode,
                                        onSetPowerSubsystemOverrides = onSetPowerSubsystemOverrides,
                                        onResetPowerSubsystemOverrides = onResetPowerSubsystemOverrides,
                                        onSetBackgroundTelemetryIntervalMinutes = onSetBackgroundTelemetryIntervalMinutes,
                                        onSetPausePollingInBackground = onSetPausePollingInBackground,
                                        onOpenPrivacyTab = {
                                            viewMode = SettingsViewMode.TABS
                                            activeTabId = SettingsTab.PRIVACY.id
                                        }
                                    )
                                }
                            }
                        }

                        if (currentTab == null || currentTab == SettingsTab.PRIVACY) {
                            item(key = "settings_card_privacy") {
                                SettingsCollapsibleSection(
                                    title = stringResource(SettingsTab.PRIVACY.labelRes),
                                    summary = privacySummary,
                                    icon = SettingsTab.PRIVACY.iconVector(),
                                    accentColor = SettingsTab.PRIVACY.accentColor(),
                                    expanded = privacyExpanded,
                                    alwaysExpanded = currentTab == SettingsTab.PRIVACY,
                                    onToggle = { privacyExpanded = !privacyExpanded },
                                    testTag = "settings_section_toggle_privacy"
                                ) {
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
                        }

                        if (currentTab == null || currentTab == SettingsTab.SYSTEM) {
                            item(key = "settings_card_system") {
                                SettingsCollapsibleSection(
                                    title = stringResource(SettingsTab.SYSTEM.labelRes),
                                    summary = systemSummary,
                                    icon = SettingsTab.SYSTEM.iconVector(),
                                    accentColor = SettingsTab.SYSTEM.accentColor(),
                                    expanded = systemExpanded,
                                    alwaysExpanded = currentTab == SettingsTab.SYSTEM,
                                    onToggle = { systemExpanded = !systemExpanded },
                                    testTag = "settings_section_toggle_system"
                                ) {
                                    SettingsHardwareDecodersCard(uiState = uiState)
                                    SettingsActivityLogCard(sessionLogs = sessionLogs)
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
        }
    }
}
