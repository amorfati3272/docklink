package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import com.example.ui.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.AspectRatioOption
import androidx.compose.runtime.LaunchedEffect
import com.example.core.model.AudioCodecType
import com.example.core.model.AudioSourceType
import com.example.core.model.CameraFacing
import com.example.core.model.CustomDockMode
import com.example.core.model.DisplayOrientation
import com.example.core.model.RemoteMode
import com.example.core.model.ResolutionLabelStyle
import com.example.core.model.ResolutionTier
import com.example.core.model.StreamConfig
import com.example.core.model.VideoCodecType
import com.example.core.modules.ClientRoutingPreference
import com.example.core.modules.ModuleInstallState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.example.core.moonlight.MOONLIGHT_STEAM_VIRTUAL_APP_ID
import com.example.core.moonlight.MoonlightHostRoute
import com.example.core.moonlight.MoonlightPreferredCodec
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.rdp.FreeRdpConfig
import com.example.core.rdp.FreeRdpSessionState
import com.example.core.remotedesktop.ExtraRemoteConfig
import com.example.core.remotedesktop.ExtraRemoteProtocol
import com.example.core.remotedesktop.HostVolumeState
import com.example.core.remotedesktop.RemoteHostOs
import com.example.core.steam.SteamLinkSessionState
import com.example.core.terminal.DockCommandBuilder
import com.example.core.vnc.VncConfig
import com.example.core.vnc.VncSessionState
import com.example.ui.components.ChipGroupSeparator
import com.example.ui.components.DockMotion
import com.example.ui.components.ExtraRemoteDisplaySettingsSection
import com.example.ui.components.FreeRdpDisplaySettingsSection
import com.example.ui.components.MachinedCard
import com.example.ui.components.MoonlightDisplaySettingsSection
import com.example.ui.components.RemoteHostVolumeStrip
import com.example.ui.components.PipelineInlineFieldEditor
import com.example.ui.components.SectionHeader
import com.example.ui.components.StreamTransportFamily
import com.example.ui.components.VncDisplaySettingsSection
import com.example.ui.components.resolveCustomModeIcon
import com.example.ui.icons.automirrored.filled.OpenInNew
import com.example.ui.icons.filled.Bookmark
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.HdrOn
import com.example.ui.icons.filled.Key
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.icons.filled.RotateRight
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.Speed
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.StayCurrentLandscape
import com.example.ui.icons.filled.StayCurrentPortrait
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.Terminal
import com.example.ui.icons.filled.Tune
import com.example.ui.theme.MonoTextStyle
import kotlin.math.roundToInt


@Composable
internal fun StreamTuningCard(
    config: StreamConfig,
    activeCustomModeId: String?,
    customDockModes: List<CustomDockMode>,
    hiddenModeIds: Set<String>,
    aspectRatioOptions: List<AspectRatioOption>,
    resolutionLabelStyle: ResolutionLabelStyle,
    activeDeviceName: String?,
    hasSavedDeviceProfile: Boolean,
    lastCustomWidth: Int,
    lastCustomHeight: Int,
    lastCustomRatioW: Float,
    lastCustomRatioH: Float,
    serial: String,
    autoRotateCamera: Boolean,
    manualRotationOffsetDeg: Int,
    onToggleAutoRotateCamera: () -> Unit,
    onRotateCamera90: () -> Unit,
    onSelectMode: (RemoteMode) -> Unit,
    onApplyCustomDockMode: (CustomDockMode) -> Unit,
    onSaveCustomDockMode: (CustomDockMode) -> Unit,
    onDeleteCustomDockMode: (String) -> Unit,
    onRemoveMode: (modeId: String, isCustomMode: Boolean, scopeAllProfiles: Boolean) -> Unit,
    onRestoreHiddenModes: () -> Unit,
    onUpdateConfig: ((StreamConfig) -> StreamConfig) -> Unit,
    onResetDeviceProfile: () -> Unit,
    onApplyTargetResolution: (width: Int?, height: Int?, dpi: Int?) -> Unit = { _, _, _ -> },
    sunshineHost: String = "",
    fallbackWireGuardIp: String = "",
    moonlightAppInstalled: Boolean = false,
    moonlightRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    moonlightModuleState: ModuleInstallState = ModuleInstallState("feature_moonlight"),
    moonlightVPlusConfig: MoonlightVPlusConfig = MoonlightVPlusConfig(),
    moonlightSessionState: MoonlightSessionState = MoonlightSessionState(),
    onProbeMoonlightHost: (String) -> Unit = {},
    onSetMoonlightRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onUpdateMoonlightVPlusConfig: ((MoonlightVPlusConfig) -> MoonlightVPlusConfig) -> Unit = {},
    onSetSyncedBrightness: (Int) -> Unit = {},
    onWakeMoonlightHost: (String) -> Unit = {},
    vncInstalled: Boolean = false,
    vncRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    vncModuleState: ModuleInstallState = ModuleInstallState("feature_vnc"),
    vncConfig: VncConfig = VncConfig(),
    vncSessionState: VncSessionState = VncSessionState(),
    onSetVncRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onUpdateVncConfig: ((VncConfig) -> VncConfig) -> Unit = {},
    onVncSpecialAction: (String) -> Unit = {},
    rdpInstalled: Boolean = false,
    freeRdpRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    freeRdpModuleState: ModuleInstallState = ModuleInstallState("feature_freerdp"),
    freeRdpConfig: FreeRdpConfig = FreeRdpConfig(),
    freeRdpSessionState: FreeRdpSessionState = FreeRdpSessionState(),
    onSetFreeRdpRoutingPreference: (ClientRoutingPreference) -> Unit = {},
    onUpdateFreeRdpConfig: ((FreeRdpConfig) -> FreeRdpConfig) -> Unit = {},
    extraRemoteConfig: ExtraRemoteConfig = ExtraRemoteConfig(),
    onUpdateExtraRemoteConfig: ((ExtraRemoteConfig) -> ExtraRemoteConfig) -> Unit = {},
    steamLinkState: SteamLinkSessionState = SteamLinkSessionState(),
    onDiscoverSteamHosts: () -> Unit = {},
    onPairSteamHost: (String) -> Unit = {},
    onConnectSteamClient: (String, String) -> Unit = { _, _ -> },
    onDisconnectSteamClient: () -> Unit = {},
    onLaunchMoonlightSteam: (String) -> Unit = {},
    onSaveSteamGame: (String, String) -> Unit = { _, _ -> },
    onDeleteSteamGame: (String) -> Unit = {},
    termuxInstalled: Boolean = false,
    onOpenTerminalInDock: (String) -> Unit = {},
    onOpenTermux: () -> Unit = {},
    hostVolumeState: HostVolumeState = HostVolumeState(),
    onSetRemoteHostVolume: (Int) -> Unit = {},
    onToggleRemoteHostMute: () -> Unit = {},
    onRefreshRemoteHostVolume: () -> Unit = {},
    transportFamily: StreamTransportFamily = if (config.mode.isPcRemote) {
        StreamTransportFamily.REMOTE_DESKTOP
    } else {
        StreamTransportFamily.SCRCPY
    }
) {
    val clipboard = LocalClipboardManager.current
    val cmd = remember(
        config,
        serial,
        sunshineHost,
        fallbackWireGuardIp,
        moonlightVPlusConfig,
        freeRdpConfig,
        vncConfig,
        extraRemoteConfig
    ) {
        DockCommandBuilder.buildModeCommand(
            config = config,
            serial = serial,
            sunshineHost = sunshineHost,
            fallbackLan = sunshineHost,
            fallbackWg = fallbackWireGuardIp,
            moonlightVPlusConfig = moonlightVPlusConfig,
            freeRdpConfig = freeRdpConfig,
            vncConfig = vncConfig,
            extraRemoteConfig = extraRemoteConfig
        )
    }
    var showCustomDisplayPanel by remember { mutableStateOf(false) }
    var showScrcpyCommand by remember { mutableStateOf(true) }
    var showMoonlightAppIdPanel by rememberSaveable { mutableStateOf(false) }
    var showSteamLinkAppIdPanel by rememberSaveable { mutableStateOf(false) }
    var moonlightAppIdDraft by rememberSaveable { mutableStateOf("") }
    var steamLinkAppIdDraft by rememberSaveable { mutableStateOf("") }
    var pendingRemoveMode by remember { mutableStateOf<PendingModeRemoval?>(null) }

    // Inline chip-based Custom Mode creator state (no popup dialog!)
    var isCreatingCustomMode by remember { mutableStateOf(false) }
    var editingCustomMode by remember { mutableStateOf<CustomDockMode?>(null) }
    var configSnapshotBeforeCreate by remember { mutableStateOf<StreamConfig?>(null) }
    var customNameDraft by remember { mutableStateOf("") }
    var customUseEmoji by remember { mutableStateOf(false) }
    var customIconKey by remember { mutableStateOf("star") }
    var customEmoji by remember { mutableStateOf("🎮") }
    var customPinToDockDeck by remember { mutableStateOf(true) }

    fun beginInlineCustomMode(existing: CustomDockMode? = null) {
        configSnapshotBeforeCreate = config
        editingCustomMode = existing
        customNameDraft = existing?.name ?: ""
        customUseEmoji = existing?.usesEmoji == true
        customIconKey = existing?.iconKey?.ifBlank { "star" } ?: "star"
        customEmoji = existing?.emoji?.ifBlank { "🎮" } ?: "🎮"
        customPinToDockDeck = existing?.pinToDockDeck ?: true
        isCreatingCustomMode = true
    }

    fun cancelInlineCustomMode() {
        configSnapshotBeforeCreate?.let { snapshot ->
            onUpdateConfig { snapshot }
        }
        configSnapshotBeforeCreate = null
        editingCustomMode = null
        isCreatingCustomMode = false
    }

    fun commitInlineCustomMode() {
        val fallbackName = if (config.mode == RemoteMode.MIC_AUDIO) {
            "Audio ${customDockModes.size + 1}"
        } else {
            val resPart = if (config.isCustomResolution) "${config.width}×${config.height}" else config.resolutionTier.label
            "${config.mode.shortLabel} $resPart"
        }
        val cleanName = customNameDraft.trim().take(24).ifBlank { fallbackName }
        val saved = CustomDockMode(
            id = editingCustomMode?.id ?: "cmode_${System.currentTimeMillis()}",
            name = cleanName,
            iconKey = customIconKey,
            emoji = if (customUseEmoji) customEmoji.trim().take(4) else "",
            baseModeId = config.mode.id,
            resolutionTierId = config.resolutionTier.id,
            width = config.width,
            height = config.height,
            isCustomResolution = config.isCustomResolution,
            dpi = config.dpi,
            maxFps = config.maxFps,
            bitrateMbps = config.bitrateMbps,
            pinToDockDeck = customPinToDockDeck
        )
        onSaveCustomDockMode(saved)
        configSnapshotBeforeCreate = null
        editingCustomMode = null
        isCreatingCustomMode = false
    }

    MachinedCard(
        modifier = Modifier.animateContentSize(animationSpec = DockMotion.sizeSpring)
    ) {
        val isSteamLinkMode = config.mode == RemoteMode.STEAM_REMOTE
        val isMoonlightMode = config.mode == RemoteMode.MOONLIGHT
        val isExternalPcMode = when {
            isMoonlightMode -> moonlightRoutingPreference == ClientRoutingPreference.EXTERNAL_APP
            isSteamLinkMode -> extraRemoteConfig.routingFor(ExtraRemoteProtocol.STEAM_REMOTE) == ClientRoutingPreference.EXTERNAL_APP
            config.mode == RemoteMode.RDP -> freeRdpRoutingPreference == ClientRoutingPreference.EXTERNAL_APP
            config.mode == RemoteMode.VNC -> vncRoutingPreference == ClientRoutingPreference.EXTERNAL_APP
            config.mode == RemoteMode.CHROME_REMOTE -> extraRemoteConfig.chromeRemoteRouting == ClientRoutingPreference.EXTERNAL_APP
            config.mode.isExtraRemote -> {
                val proto = config.mode.toExtraRemoteProtocolOrNull()
                if (proto != null) {
                    val hasEmbedded = proto.hasWebClient || proto == ExtraRemoteProtocol.STEAM_REMOTE
                    when {
                        !hasEmbedded && proto.hasExternalApp -> true
                        hasEmbedded && !proto.hasExternalApp -> false
                        !hasEmbedded && !proto.hasExternalApp -> true
                        else -> extraRemoteConfig.routingFor(proto) == ClientRoutingPreference.EXTERNAL_APP
                    }
                } else {
                    true
                }
            }
            else -> false
        }
        val supportsEmbeddedDisplayChips = !isExternalPcMode && (
            !config.mode.isPcRemote ||
                config.mode == RemoteMode.MOONLIGHT ||
                config.mode == RemoteMode.STEAM_REMOTE
            )
        val isAudioMode = config.mode == RemoteMode.MIC_AUDIO
        val tuneBadgeLabel = "${config.width}×${config.height}"
        SectionHeader(
            title = stringResource(R.string.section_hardware_pipeline),
            icon = Icons.Filled.Tune,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedVisibility(
                        visible = !config.mode.isPcRemote && (hasSavedDeviceProfile || !activeDeviceName.isNullOrBlank()),
                        enter = DockMotion.chipEnter,
                        exit = DockMotion.chipExit
                    ) {
                        TextButton(
                            onClick = onResetDeviceProfile,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.testTag("reset_active_device_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RestartAlt,
                                contentDescription = stringResource(R.string.action_reset_device_profile),
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Reset",
                                color = MaterialTheme.colorScheme.tertiary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = supportsEmbeddedDisplayChips && !isAudioMode,
                        enter = DockMotion.chipEnter,
                        exit = DockMotion.chipExit
                    ) {
                        Surface(
                            color = if (showCustomDisplayPanel || config.isCustomResolution || config.aspectRatioOption.isCustom) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            } else {
                                Color.Transparent
                            },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(
                                1.dp,
                                if (showCustomDisplayPanel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    showCustomDisplayPanel = !showCustomDisplayPanel
                                }
                                .testTag("resolution_readout_quick_edit")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = tuneBadgeLabel,
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = stringResource(R.string.custom_panel_title_tune),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        )
        AnimatedVisibility(
            visible = !config.mode.isPcRemote && !activeDeviceName.isNullOrBlank(),
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Text(
                text = if (hasSavedDeviceProfile) {
                    stringResource(R.string.stream_saved_profile_active, activeDeviceName.orEmpty())
                } else {
                    stringResource(R.string.stream_changes_autosave, activeDeviceName.orEmpty())
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        AnimatedVisibility(
            visible = showCustomDisplayPanel && supportsEmbeddedDisplayChips && !isAudioMode,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            Column {
                Spacer(Modifier.height(6.dp))
                QuickCustomDisplayPanel(
                    config = config,
                    onApplyCustomResolution = { w, h, alignStep ->
                        onUpdateConfig { it.withCustomResolution(w, h, alignStep) }
                    },
                    onApplyCustomRatio = { wPart, hPart, alignStep ->
                        onUpdateConfig { it.withCustomAspectRatio(wPart, hPart, alignStep) }
                    },
                    onSetDpi = { dpi ->
                        onUpdateConfig { it.copy(dpi = dpi) }
                    },
                    onSetMaxFps = { fps ->
                        onUpdateConfig { it.copy(maxFps = fps) }
                    },
                    onSetBitrate = { mbps ->
                        onUpdateConfig { it.copy(bitrateMbps = mbps) }
                    },
                    onSetVideoCodec = { codec ->
                        onUpdateConfig { it.copy(videoCodec = codec) }
                    },
                    onSetAudioCodec = { codec ->
                        onUpdateConfig { it.copy(audioCodec = codec) }
                    },
                    onSetCursorMode = { cursor ->
                        onUpdateConfig { it.copy(cursorMode = cursor) }
                    },
                    onSetScrcpyPort = { port ->
                        onUpdateConfig { it.copy(scrcpyPort = port) }
                    },
                    onApplyTargetDeviceResolution = { w, h, dpi ->
                        onApplyTargetResolution(w, h, dpi)
                    },
                    onResetTargetDeviceResolution = {
                        onApplyTargetResolution(null, null, null)
                    },
                    onResetToStandard = {
                        onUpdateConfig {
                            it.withDisplayGeometry(
                                ratioOption = AspectRatioOption.DEFAULT_16_9
                            ).copy(maxFps = 60, dpi = 0, bitrateMbps = 0f, scrcpyPort = 27183)
                        }
                    },
                    onUpdateConfig = onUpdateConfig,
                    moonlightVPlusConfig = moonlightVPlusConfig,
                    onUpdateMoonlightVPlusConfig = onUpdateMoonlightVPlusConfig,
                    onClose = { showCustomDisplayPanel = false }
                )
                Spacer(Modifier.height(4.dp))
            }
        }
        Spacer(Modifier.height(4.dp))

        pendingRemoveMode?.let { pending ->
            AlertDialog(
                onDismissRequest = { pendingRemoveMode = null },
                title = {
                    Text(text = stringResource(R.string.remove_mode_dialog_title, pending.label))
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (!activeDeviceName.isNullOrBlank()) {
                                stringResource(R.string.remove_mode_dialog_body_with_profile, activeDeviceName)
                            } else {
                                stringResource(R.string.remove_mode_dialog_body_global_only)
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!activeDeviceName.isNullOrBlank()) {
                                FilledTonalButton(
                                    onClick = {
                                        onRemoveMode(pending.modeId, pending.isCustomMode, false)
                                        pendingRemoveMode = null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("remove_mode_this_profile_btn")
                                ) {
                                    Text(
                                        text = stringResource(R.string.remove_mode_this_profile, activeDeviceName),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    onRemoveMode(pending.modeId, pending.isCustomMode, true)
                                    pendingRemoveMode = null
                                },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("remove_mode_all_profiles_btn")
                            ) {
                                Text(
                                    text = stringResource(R.string.remove_mode_all_profiles),
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(
                        onClick = { pendingRemoveMode = null },
                        modifier = Modifier.testTag("remove_mode_cancel_btn")
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        }

        // Remote Mode selector rows separated by active transport family (scrcpy, Remote Desktop, or All):
        val showScrcpyModes = transportFamily != StreamTransportFamily.REMOTE_DESKTOP || isCreatingCustomMode
        val showRdModes = transportFamily != StreamTransportFamily.SCRCPY || isCreatingCustomMode
        val visibleBuiltInModes = remember(isCreatingCustomMode, hiddenModeIds) {
            val base = if (isCreatingCustomMode) RemoteMode.entries
            else RemoteMode.entries.filterNot { it.id in hiddenModeIds }
            base.filterNot { it.isPcRemote }
        }
        val visiblePcRemoteModes = remember(isCreatingCustomMode, hiddenModeIds, extraRemoteConfig.hiddenProtocols) {
            val base = if (isCreatingCustomMode) RemoteMode.entries
            else RemoteMode.entries.filterNot { mode ->
                mode.id in hiddenModeIds ||
                    mode.toExtraRemoteProtocolOrNull()?.let { extraRemoteConfig.isProtocolHidden(it) } == true
            }
            base.filter { it.isPcRemote }
        }
        val visibleCustomModes = remember(customDockModes, hiddenModeIds) {
            customDockModes.filterNot { it.id in hiddenModeIds }
        }
        // Mode chip stack: tight 8dp visual rhythm (keeps 48dp touch targets via -8dp layout overlap)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
        if (showScrcpyModes) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            visibleBuiltInModes.forEach { mode ->
                val modeTitleRes = when (mode) {
                    RemoteMode.VIRTUAL_DISPLAY -> R.string.stream_mode_short_dock
                    RemoteMode.MIRROR -> R.string.stream_mode_short_mirror
                    RemoteMode.MIC_AUDIO -> R.string.stream_mode_short_audio
                    RemoteMode.REMOTE_CAM -> R.string.stream_mode_short_cam
                    RemoteMode.GAME_MODE -> R.string.stream_mode_short_game
                    RemoteMode.MOONLIGHT -> R.string.stream_mode_short_moonlight
                    RemoteMode.RDP -> R.string.stream_mode_short_rdp
                    RemoteMode.VNC -> R.string.stream_mode_short_vnc
                    RemoteMode.CHROME_REMOTE -> R.string.stream_mode_short_chrome_rd
                    RemoteMode.RUSTDESK -> R.string.stream_mode_short_rustdesk
                    RemoteMode.XPRA -> R.string.stream_mode_short_xpra
                    RemoteMode.SELKIES -> R.string.stream_mode_short_selkies
                    RemoteMode.NOMACHINE -> R.string.stream_mode_short_nomachine
                    RemoteMode.DESKFLOW -> R.string.stream_mode_short_deskflow
                    RemoteMode.STEAM_REMOTE -> R.string.stream_mode_short_steam_link
                }
                val modeLabel = stringResource(modeTitleRes)
                StreamModeChip(
                    selected = (isCreatingCustomMode || activeCustomModeId == null) && config.mode == mode,
                    label = modeLabel,
                    onClick = { onSelectMode(mode) },
                    onLongClick = {
                        if (!isCreatingCustomMode) {
                            pendingRemoveMode = PendingModeRemoval(
                                modeId = mode.id,
                                label = modeLabel,
                                isCustomMode = false
                            )
                        }
                    },
                    modifier = Modifier.testTag("stream_mode_${mode.id}")
                )
            }

            if (isCreatingCustomMode) {
                // Inline Done & Cancel chips right in the Modes row while creating/editing
                FilterChip(
                    selected = true,
                    onClick = ::commitInlineCustomMode,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.action_done),
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("stream_mode_custom_done")
                )
                FilterChip(
                    selected = false,
                    onClick = ::cancelInlineCustomMode,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            style = MonoTextStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("stream_mode_custom_cancel")
                )
                editingCustomMode?.let { target ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            onDeleteCustomDockMode(target.id)
                            configSnapshotBeforeCreate = null
                            editingCustomMode = null
                            isCreatingCustomMode = false
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.action_delete),
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("stream_mode_custom_delete")
                    )
                }
            } else {
                // Icon-only "+" chip right next to Audio (no "Custom" text clutter)
                FilterChip(
                    selected = false,
                    onClick = { beginInlineCustomMode(null) },
                    label = {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.cd_add_custom_mode),
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("stream_mode_add_custom")
                )

                // User-created custom modes (long-press also prompts This profile / All profiles removal)
                visibleCustomModes.forEach { customMode ->
                    val isSelected = activeCustomModeId == customMode.id
                    StreamModeChip(
                        selected = isSelected,
                        label = customMode.name,
                        onClick = {
                            if (isSelected) {
                                beginInlineCustomMode(customMode)
                            } else {
                                onApplyCustomDockMode(customMode)
                            }
                        },
                        onLongClick = {
                            pendingRemoveMode = PendingModeRemoval(
                                modeId = customMode.id,
                                label = customMode.name,
                                isCustomMode = true
                            )
                        },
                        leadingContent = {
                            if (customMode.usesEmoji) {
                                Text(text = customMode.emoji, style = MaterialTheme.typography.labelLarge)
                            } else {
                                Icon(
                                    imageVector = resolveCustomModeIcon(customMode.iconKey),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        trailingContent = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = stringResource(R.string.cd_edit_custom_mode, customMode.name),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        } else null,
                        modifier = Modifier.testTag("stream_custom_mode_${customMode.id}")
                    )
                }
            }
        }
        }

        // Row 2 (Remote Desktop modes): PC / Remote options (Moonlight, Windows RD, VNC, Chrome RD, RustDesk, Xpra, Selkies, NoMachine, Deskflow, Steam Link)
        if (showRdModes && visiblePcRemoteModes.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                visiblePcRemoteModes.forEachIndexed { index, mode ->
                    val modeTitleRes = when (mode) {
                        RemoteMode.MOONLIGHT -> R.string.stream_mode_short_moonlight
                        RemoteMode.RDP -> R.string.stream_mode_short_rdp
                        RemoteMode.VNC -> R.string.stream_mode_short_vnc
                        RemoteMode.CHROME_REMOTE -> R.string.stream_mode_short_chrome_rd
                        RemoteMode.RUSTDESK -> R.string.stream_mode_short_rustdesk
                        RemoteMode.XPRA -> R.string.stream_mode_short_xpra
                        RemoteMode.SELKIES -> R.string.stream_mode_short_selkies
                        RemoteMode.NOMACHINE -> R.string.stream_mode_short_nomachine
                        RemoteMode.DESKFLOW -> R.string.stream_mode_short_deskflow
                        RemoteMode.STEAM_REMOTE -> R.string.stream_mode_short_steam_link
                        else -> R.string.stream_mode_short_moonlight
                    }
                    val baseLabel = stringResource(modeTitleRes)
                    val extraProto = mode.toExtraRemoteProtocolOrNull()
                    val isDisabled = when {
                        extraProto != null -> extraRemoteConfig.isProtocolDisabled(extraProto)
                        mode == RemoteMode.CHROME_REMOTE -> RemoteMode.CHROME_REMOTE.id in extraRemoteConfig.disabledProtocols
                        else -> false
                    }
                    val hasEmbedded = when {
                        mode == RemoteMode.MOONLIGHT -> true
                        mode == RemoteMode.RDP -> true
                        mode == RemoteMode.VNC -> true
                        mode == RemoteMode.CHROME_REMOTE -> true
                        mode == RemoteMode.STEAM_REMOTE -> true
                        extraProto != null -> extraProto.hasWebClient
                        else -> false
                    }
                    val hasExternal = when {
                        mode == RemoteMode.MOONLIGHT -> true
                        mode == RemoteMode.RDP -> true
                        mode == RemoteMode.VNC -> true
                        mode == RemoteMode.CHROME_REMOTE -> true
                        mode == RemoteMode.STEAM_REMOTE -> true
                        extraProto != null -> extraProto.hasExternalApp
                        else -> false
                    }
                    val hasBoth = hasEmbedded && hasExternal
                    val selectedRouting = when (mode) {
                        RemoteMode.MOONLIGHT -> moonlightRoutingPreference
                        RemoteMode.RDP -> freeRdpRoutingPreference
                        RemoteMode.VNC -> vncRoutingPreference
                        RemoteMode.CHROME_REMOTE -> extraRemoteConfig.chromeRemoteRouting
                        else -> extraProto?.let { extraRemoteConfig.routingFor(it) } ?: extraRemoteConfig.routingPreference
                    }
                    val onSelectRouting: (ClientRoutingPreference) -> Unit = when (mode) {
                        RemoteMode.MOONLIGHT -> onSetMoonlightRoutingPreference
                        RemoteMode.RDP -> onSetFreeRdpRoutingPreference
                        RemoteMode.VNC -> onSetVncRoutingPreference
                        RemoteMode.CHROME_REMOTE -> { pref ->
                            onUpdateExtraRemoteConfig { it.copy(chromeRemoteRouting = pref) }
                        }
                        else -> { pref ->
                            onUpdateExtraRemoteConfig { cfg ->
                                if (extraProto != null) cfg.withRoutingFor(extraProto, pref)
                                else cfg.copy(routingPreference = pref)
                            }
                        }
                    }
                    val chipSelected = (isCreatingCustomMode || activeCustomModeId == null) && config.mode == mode
                    val showRoutingIcon = chipSelected && !isCreatingCustomMode && hasBoth && !isDisabled
                    val isExternalSelected = selectedRouting == ClientRoutingPreference.EXTERNAL_APP
                    val chipLabel = if (isDisabled) "$baseLabel · Off" else baseLabel
                    StreamModeChip(
                        selected = chipSelected,
                        label = chipLabel,
                        trailingContent = if (showRoutingIcon) {
                            {
                                Icon(
                                    imageVector = if (isExternalSelected) {
                                        Icons.AutoMirrored.Filled.OpenInNew
                                    } else {
                                        Icons.Filled.PlayArrow
                                    },
                                    contentDescription = if (isExternalSelected) {
                                        "External app mode"
                                    } else {
                                        "Built-in mode"
                                    },
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        } else null,
                        onClick = {
                            if (chipSelected && !isCreatingCustomMode && hasBoth) {
                                val next = if (isExternalSelected) {
                                    ClientRoutingPreference.EMBEDDED
                                } else {
                                    ClientRoutingPreference.EXTERNAL_APP
                                }
                                onSelectRouting(next)
                            } else {
                                onSelectMode(mode)
                            }
                        },
                        onLongClick = {
                            if (!isCreatingCustomMode) {
                                pendingRemoveMode = PendingModeRemoval(
                                    modeId = mode.id,
                                    label = baseLabel,
                                    isCustomMode = false
                                )
                            }
                        },
                        modifier = Modifier.testTag("stream_mode_${mode.id}")
                    )
                }
            }
        }

        // Row 3 (directly under Moonlight): Sunshine / Apollo host apps + built-in Steam & SteamID launcher
        AnimatedVisibility(
            visible = config.mode == RemoteMode.MOONLIGHT && !isExternalPcMode,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            val activeSaved = moonlightVPlusConfig.activeSavedHost()
            val activeProbeHost = moonlightVPlusConfig.hostRoute.resolveEndpoint(
                lanHost = sunshineHost.ifBlank { activeSaved?.lanHost.orEmpty() },
                tailnetHost = moonlightVPlusConfig.tailnetHost.ifBlank { activeSaved?.tailnetHost.orEmpty() },
                wireguardHost = moonlightVPlusConfig.wireguardHost.ifBlank { activeSaved?.wireguardHost.orEmpty() }.ifBlank { fallbackWireGuardIp }
            )
            val steamAppFromHost = remember(moonlightSessionState.apps) {
                moonlightSessionState.apps.firstOrNull {
                    it.title.contains("steam", ignoreCase = true)
                }
            }
            val isSteamSelected = moonlightVPlusConfig.isSteamSelected()
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(animationSpec = DockMotion.sizeSpring)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (moonlightSessionState.apps.isNotEmpty()) {
                        moonlightSessionState.apps.forEach { app ->
                            val selected = moonlightVPlusConfig.selectedAppId == app.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onUpdateMoonlightVPlusConfig {
                                        it.copy(selectedAppId = app.id, selectedAppTitle = app.title)
                                    }
                                },
                                label = {
                                    Text(
                                        text = app.title,
                                        style = MonoTextStyle,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("stream_sunshine_app_${app.id}")
                            )
                        }
                    } else {
                        FilterChip(
                            selected = !isSteamSelected,
                            onClick = {
                                onUpdateMoonlightVPlusConfig {
                                    it.copy(selectedAppId = 0, selectedAppTitle = "Desktop")
                                }
                            },
                            label = {
                                Text(
                                    text = if (!isSteamSelected) moonlightVPlusConfig.selectedAppTitle.ifBlank { "Desktop" } else "Desktop",
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("stream_sunshine_app_default")
                        )
                    }
                    if (steamAppFromHost == null) {
                        val isRegularSteamSelected = isSteamSelected && !showMoonlightAppIdPanel
                        FilterChip(
                            selected = isRegularSteamSelected,
                            onClick = {
                                showMoonlightAppIdPanel = false
                                onUpdateMoonlightVPlusConfig {
                                    it.copy(
                                        selectedAppId = MOONLIGHT_STEAM_VIRTUAL_APP_ID,
                                        selectedAppTitle = "Steam",
                                        steamAppId = ""
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = "Steam",
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("stream_moonlight_steam_chip")
                        )
                        FilterChip(
                            selected = showMoonlightAppIdPanel,
                            onClick = {
                                showMoonlightAppIdPanel = !showMoonlightAppIdPanel
                                if (showMoonlightAppIdPanel) {
                                    moonlightAppIdDraft = moonlightVPlusConfig.steamAppId
                                }
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "AppID",
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("stream_moonlight_appid_chip")
                        )
                    }
                    ChipGroupSeparator()
                    FilterChip(
                        selected = false,
                        enabled = !moonlightSessionState.isQueryingHost && activeProbeHost.isNotBlank(),
                        onClick = { onProbeMoonlightHost(activeProbeHost) },
                        label = {
                            Text(
                                text = if (moonlightSessionState.isQueryingHost) "Loading…"
                                else if (moonlightSessionState.apps.isEmpty()) "Load Apps"
                                else "Refresh Apps",
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("stream_sunshine_load_apps_btn")
                    )
                }

                AnimatedVisibility(
                    visible = showMoonlightAppIdPanel,
                    enter = DockMotion.rowEnter,
                    exit = DockMotion.rowExit
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        PipelineInlineFieldEditor(
                            visible = true,
                            value = moonlightAppIdDraft,
                            onValueChange = { raw -> moonlightAppIdDraft = raw },
                            label = "AppID or .exe path",
                            placeholder = "730 or C:\\Games\\app.exe",
                            onDone = {
                                val cleanEntry = moonlightAppIdDraft.trim().trim('"')
                                if (cleanEntry.isNotBlank()) {
                                    onSaveSteamGame(cleanEntry, "")
                                }
                                moonlightAppIdDraft = ""
                            },
                            testTag = "stream_moonlight_steamid_input",
                            doneButtonTestTag = "stream_moonlight_save_steamid_btn"
                        )
                        if (moonlightVPlusConfig.savedSteamGames.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                moonlightVPlusConfig.savedSteamGames.forEach { game ->
                                    FilterChip(
                                        selected = moonlightAppIdDraft.trim() == game.appId,
                                        onClick = { moonlightAppIdDraft = game.appId },
                                        label = {
                                            Text(
                                                text = game.displayLabel(),
                                                style = MonoTextStyle,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        trailingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .clickable { onDeleteSteamGame(game.appId) },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "Remove ${game.displayLabel()}",
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        },
                                        modifier = Modifier.testTag("stream_moonlight_saved_steam_${game.appId}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Inline built-in Steam Link Client controls (LAN discovery, PIN pairing, Steam + AppID launcher)
        AnimatedVisibility(
            visible = isSteamLinkMode,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            val activeSteamLinkId = extraRemoteConfig.steamAppId.ifBlank { moonlightVPlusConfig.steamAppId }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(
                    1.dp,
                    if (steamLinkState.isStreaming) MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .testTag("stream_steam_link_client_panel")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !showSteamLinkAppIdPanel,
                            onClick = {
                                showSteamLinkAppIdPanel = false
                                onUpdateExtraRemoteConfig { it.copy(steamAppId = "") }
                                onUpdateMoonlightVPlusConfig { it.copy(steamAppId = "") }
                            },
                            label = {
                                Text(
                                    text = "Steam",
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("stream_steamlink_steam_chip")
                        )
                        FilterChip(
                            selected = showSteamLinkAppIdPanel,
                            onClick = {
                                showSteamLinkAppIdPanel = !showSteamLinkAppIdPanel
                                if (showSteamLinkAppIdPanel) {
                                    steamLinkAppIdDraft = activeSteamLinkId
                                }
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "AppID",
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("stream_steamlink_appid_chip")
                        )
                        ChipGroupSeparator()
                        FilterChip(
                            selected = steamLinkState.isDiscovering,
                            onClick = onDiscoverSteamHosts,
                            leadingIcon = {
                                if (steamLinkState.isDiscovering) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                }
                            },
                            label = {
                                Text(
                                    text = if (steamLinkState.isDiscovering) "Scanning…" else "Scan LAN",
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("stream_steamlink_scan_btn")
                        )
                        FilterChip(
                            selected = steamLinkState.isPairing || steamLinkState.activePairPin != null,
                            onClick = { onPairSteamHost("") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (steamLinkState.isPairing) Icons.Filled.Close else Icons.Filled.Key,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = steamLinkState.activePairPin?.let {
                                        if (steamLinkState.isPairing) "PIN $it · Cancel" else "PIN $it"
                                    } ?: "Pair PIN",
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("stream_steamlink_pair_btn")
                        )
                        if (steamLinkState.isStreaming || steamLinkState.isConnected) {
                            FilterChip(
                                selected = true,
                                onClick = onDisconnectSteamClient,
                                leadingIcon = {
                                    Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = { Text("Disconnect", style = MonoTextStyle, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("stream_steamlink_disconnect_chip")
                            )
                        }
                    }

                    steamLinkState.activePairPin?.let { pin ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("stream_steamlink_pin_banner")
                        ) {
                            Text(
                                text = "Steam Link PIN: $pin  •  Enter on host PC in Steam → Remote Play",
                                style = MonoTextStyle,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    if (steamLinkState.discoveredHosts.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            steamLinkState.discoveredHosts.forEach { host ->
                                val selected = extraRemoteConfig.lanHost.equals(host.host, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        onUpdateExtraRemoteConfig { it.copy(lanHost = host.host, steamPort = host.port) }
                                    },
                                    label = {
                                        Text(
                                            text = "${host.hostname} (${host.host} · ${host.rttMs}ms)",
                                            style = MonoTextStyle,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier.testTag("stream_steamlink_host_${host.host}")
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showSteamLinkAppIdPanel,
                        enter = DockMotion.rowEnter,
                        exit = DockMotion.rowExit
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            PipelineInlineFieldEditor(
                                visible = true,
                                value = steamLinkAppIdDraft,
                                onValueChange = { raw -> steamLinkAppIdDraft = raw },
                                label = "AppID or .exe path",
                                placeholder = "730 or C:\\Games\\app.exe",
                                onDone = {
                                    val cleanEntry = steamLinkAppIdDraft.trim().trim('"')
                                    if (cleanEntry.isNotBlank()) {
                                        onSaveSteamGame(cleanEntry, "")
                                    }
                                    steamLinkAppIdDraft = ""
                                },
                                testTag = "stream_steamlink_appid_input",
                                doneButtonTestTag = "stream_steamlink_save_steamid_btn"
                            )
                            if (moonlightVPlusConfig.savedSteamGames.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    moonlightVPlusConfig.savedSteamGames.forEach { game ->
                                        FilterChip(
                                            selected = steamLinkAppIdDraft.trim() == game.appId,
                                            onClick = { steamLinkAppIdDraft = game.appId },
                                            label = {
                                                Text(
                                                    text = game.displayLabel(),
                                                    style = MonoTextStyle,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            },
                                            trailingIcon = {
                                                Box(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clickable { onDeleteSteamGame(game.appId) },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Close,
                                                        contentDescription = "Remove ${game.displayLabel()}",
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            },
                                            modifier = Modifier.testTag("stream_steamlink_saved_steam_${game.appId}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Inline VNC chip settings directly under PC Remote mode chips
        AnimatedVisibility(
            visible = config.mode == RemoteMode.VNC && !isExternalPcMode,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            VncDisplaySettingsSection(
                routingPreference = vncRoutingPreference,
                moduleState = vncModuleState,
                vncConfig = vncConfig,
                onUpdateConfig = onUpdateVncConfig,
                onSpecialAction = onVncSpecialAction
            )
        }

        // Inline Windows RD (FreeRDP) chip settings directly under PC Remote mode chips
        AnimatedVisibility(
            visible = config.mode == RemoteMode.RDP && !isExternalPcMode,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            FreeRdpDisplaySettingsSection(
                routingPreference = freeRdpRoutingPreference,
                moduleState = freeRdpModuleState,
                rdpConfig = freeRdpConfig,
                onUpdateConfig = onUpdateFreeRdpConfig
            )
        }

        // Inline Extra Remote (RustDesk, Xpra, Selkies, NoMachine, Deskflow) chip settings
        // Steam Link docks its display/streaming chips directly below the unified Display chips below.
        val activeExtraProto = config.mode.toExtraRemoteProtocolOrNull()
        AnimatedVisibility(
            visible = activeExtraProto != null && !isSteamLinkMode && (activeExtraProto == ExtraRemoteProtocol.DESKFLOW || !isExternalPcMode),
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            if (activeExtraProto != null && !isSteamLinkMode && (activeExtraProto == ExtraRemoteProtocol.DESKFLOW || !isExternalPcMode)) {
                ExtraRemoteDisplaySettingsSection(
                    protocol = activeExtraProto,
                    config = extraRemoteConfig,
                    onUpdateConfig = onUpdateExtraRemoteConfig
                )
            }
        }
        } // end mode chip stack

        // Inline chip-based custom mode metadata strip (no popup!)
        AnimatedVisibility(
            visible = isCreatingCustomMode,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Row 1: Compact name field with live badge preview + Dock Deck pin chip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customNameDraft,
                        onValueChange = { customNameDraft = it.take(24) },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.custom_mode_name_placeholder),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            if (customUseEmoji) {
                                Text(text = customEmoji.ifBlank { "🎮" }, style = MaterialTheme.typography.titleMedium)
                            } else {
                                Icon(
                                    imageVector = resolveCustomModeIcon(customIconKey),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_mode_name_input")
                    )
                    FilterChip(
                        selected = customPinToDockDeck,
                        onClick = { customPinToDockDeck = !customPinToDockDeck },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Bookmark,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.custom_mode_pin_deck_chip),
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("custom_mode_pin_deck_chip")
                    )
                }

                // Row 2: Scrollable chip strip for Badge Type (Icon / Emoji) + Curated Icon/Emoji choices
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !customUseEmoji,
                        onClick = { customUseEmoji = false },
                        label = { Text(stringResource(R.string.custom_mode_badge_icon), style = MonoTextStyle) },
                        modifier = Modifier.testTag("custom_mode_badge_type_icon")
                    )
                    FilterChip(
                        selected = customUseEmoji,
                        onClick = { customUseEmoji = true },
                        label = { Text(stringResource(R.string.custom_mode_badge_emoji), style = MonoTextStyle) },
                        modifier = Modifier.testTag("custom_mode_badge_type_emoji")
                    )
                    ChipGroupSeparator()
                    if (!customUseEmoji) {
                        CustomDockMode.CURATED_ICON_KEYS.forEach { (key, label) ->
                            FilterChip(
                                selected = customIconKey == key,
                                onClick = { customIconKey = key },
                                label = {
                                    Icon(
                                        imageVector = resolveCustomModeIcon(key),
                                        contentDescription = label,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("custom_mode_icon_$key")
                            )
                        }
                    } else {
                        CustomDockMode.CURATED_EMOJIS.forEachIndexed { idx, emoji ->
                            FilterChip(
                                selected = customEmoji == emoji,
                                onClick = { customEmoji = emoji },
                                label = { Text(text = emoji, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("custom_mode_emoji_$idx")
                            )
                        }
                    }
                }
            }
        }
        // Tuning Rows (hidden for external launchers and RD modes without embedded StreamConfig display control)
        AnimatedVisibility(
            visible = supportsEmbeddedDisplayChips,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {

        if (isAudioMode) {
            var audioPortInput by remember { mutableStateOf(config.scrcpyPort.toString()) }
            LaunchedEffect(config.scrcpyPort) {
                audioPortInput = config.scrcpyPort.toString()
            }
            val parsedAudioPort = audioPortInput.trim().toIntOrNull()
            val validAudioPort = parsedAudioPort != null && parsedAudioPort in 1024..65535

            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AudioSourceType.entries.forEach { src ->
                    FilterChip(
                        selected = config.audioSource == src,
                        onClick = { onUpdateConfig { it.copy(audioSource = src) } },
                        label = { Text(src.label, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("audio_source_chip_${src.id}")
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = config.audioSource.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.custom_audio_codec_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AudioCodecType.entries.forEach { codec ->
                    val shortName = when (codec) {
                        AudioCodecType.OPUS -> "Opus"
                        AudioCodecType.AAC -> "AAC"
                        AudioCodecType.RAW_PCM -> "Raw PCM"
                    }
                    FilterChip(
                        selected = config.audioCodec == codec,
                        onClick = { onUpdateConfig { it.copy(audioCodec = codec) } },
                        label = {
                            Text(
                                text = shortName,
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("audio_codec_chip_${codec.id}")
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.audio_delay_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StreamConfig.AUDIO_BUFFER_PRESETS_MS.forEach { ms ->
                    FilterChip(
                        selected = config.audioBufferMs == ms,
                        onClick = { onUpdateConfig { it.copy(audioBufferMs = ms) } },
                        label = {
                            Text(
                                text = stringResource(R.string.audio_delay_ms_fmt, ms),
                                style = MonoTextStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier.testTag("scrcpy_audio_delay_chip_$ms")
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = config.turnScreenOff,
                    onClick = { onUpdateConfig { it.copy(turnScreenOff = !it.turnScreenOff) } },
                    label = {
                        Text(
                            text = stringResource(R.string.stream_screen_off_chip),
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier.testTag("tuning_scrcpy_screen_off")
                )
                FilterChip(
                    selected = config.stayAwake,
                    onClick = { onUpdateConfig { it.copy(stayAwake = !it.stayAwake) } },
                    label = {
                        Text(
                            text = "Stay Awake",
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tuning_scrcpy_stay_awake")
                )
                FilterChip(
                    selected = config.audioDup,
                    onClick = { onUpdateConfig { it.copy(audioDup = !it.audioDup) } },
                    label = {
                        Text(
                            text = stringResource(R.string.scrcpy_audio_dup_chip),
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tuning_scrcpy_audio_dup_audio")
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = audioPortInput,
                    onValueChange = { raw -> audioPortInput = raw.filter { it.isDigit() }.take(5) },
                    label = { Text(stringResource(R.string.custom_scrcpy_port_label)) },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    isError = !validAudioPort,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (validAudioPort && parsedAudioPort != null) {
                                onUpdateConfig { it.copy(scrcpyPort = parsedAudioPort) }
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_scrcpy_port_input")
                )
                Button(
                    onClick = {
                        if (validAudioPort && parsedAudioPort != null) {
                            onUpdateConfig { it.copy(scrcpyPort = parsedAudioPort) }
                        }
                    },
                    enabled = validAudioPort,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("apply_custom_tuning_button")
                ) {
                    Text(stringResource(R.string.action_set), maxLines = 1, softWrap = false)
                }
            }
        } else {
            // Display geometry chip stack (tight 8dp visual rhythm)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
            // Base Resolution Tiers (labeled according to Settings: 480p-2160p, SD-UHD, or 1K-4K)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ResolutionTier.entries.forEach { tier ->
                    FilterChip(
                        selected = !config.isCustomResolution && config.resolutionTier == tier,
                        onClick = { onUpdateConfig { it.withDisplayGeometry(tier = tier) } },
                        label = { Text(tier.labelFor(resolutionLabelStyle), style = MonoTextStyle) },
                        modifier = Modifier.testTag("resolution_chip_${tier.id}")
                    )
                }
            }

            // Aspect Ratio & Orientation
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                aspectRatioOptions.forEach { ratioOpt ->
                    FilterChip(
                        selected = config.aspectRatioOption.id == ratioOpt.id,
                        onClick = { onUpdateConfig { it.withDisplayGeometry(ratioOption = ratioOpt) } },
                        label = { Text(ratioOpt.label, style = MonoTextStyle) },
                        modifier = Modifier.testTag("aspect_ratio_chip_${ratioOpt.id}")
                    )
                }
                ChipGroupSeparator()
                DisplayOrientation.entries.forEach { orient ->
                    FilterChip(
                        selected = config.orientation == orient,
                        onClick = { onUpdateConfig { it.withOrientation(orient) } },
                        leadingIcon = {
                            Icon(
                                imageVector = if (orient == DisplayOrientation.HORIZONTAL) {
                                    Icons.Filled.StayCurrentLandscape
                                } else {
                                    Icons.Filled.StayCurrentPortrait
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                stringResource(
                                    if (orient == DisplayOrientation.HORIZONTAL) R.string.custom_orient_landscape
                                    else R.string.custom_orient_portrait
                                )
                            )
                        },
                        modifier = Modifier.testTag("orientation_chip_${orient.id}")
                    )
                }
            }
            }
        }

        AnimatedVisibility(
            visible = !isAudioMode,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
            val showMoonlightEmbeddedOptions = isMoonlightMode &&
                (moonlightModuleState.isReady || moonlightRoutingPreference == ClientRoutingPreference.EMBEDDED)
            val activeVideoCodec = if (isMoonlightMode && moonlightVPlusConfig.preferredCodec != MoonlightPreferredCodec.AUTO) {
                when (moonlightVPlusConfig.preferredCodec) {
                    MoonlightPreferredCodec.H264 -> VideoCodecType.H264
                    MoonlightPreferredCodec.HEVC -> VideoCodecType.HEVC
                    MoonlightPreferredCodec.AV1 -> VideoCodecType.AV1
                    MoonlightPreferredCodec.AUTO -> config.videoCodec
                }
            } else {
                config.videoCodec
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // FPS Presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StreamConfig.FPS_PRESETS.forEach { fps ->
                        val fpsLabel = if (fps == 0) {
                            stringResource(R.string.custom_fps_auto)
                        } else {
                            StreamConfig.formatFpsLabel(fps)
                        }
                        FilterChip(
                            selected = config.maxFps == fps,
                            onClick = { onUpdateConfig { it.copy(maxFps = fps) } },
                            label = { Text(fpsLabel, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("fps_preset_$fps")
                        )
                    }
                }

                // Bitrate Presets (+ Adaptive Bitrate merged here for Moonlight)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val bitrateStops = if (isMoonlightMode || isSteamLinkMode) {
                        listOf(0f, 8f, 12f, 20f, 40f, 64f, 100f)
                    } else {
                        listOf(0f, 4f, 8f, 12f, 20f, 32f)
                    }
                    bitrateStops.forEach { mbps ->
                        val selected = if (mbps == 0f) {
                            config.bitrateMbps <= 0f
                        } else {
                            kotlin.math.abs(config.bitrateMbps - mbps) < 0.25f
                        }
                        val label = if (mbps == 0f) {
                            stringResource(R.string.custom_bitrate_auto)
                        } else {
                            "${mbps.roundToInt()}M"
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateConfig { it.copy(bitrateMbps = mbps) } },
                            label = { Text(label, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("bitrate_preset_${mbps.roundToInt()}")
                        )
                    }
                    if (showMoonlightEmbeddedOptions) {
                        ChipGroupSeparator()
                        FilterChip(
                            selected = moonlightVPlusConfig.adaptiveBitrate,
                            onClick = { onUpdateMoonlightVPlusConfig { it.copy(adaptiveBitrate = !it.adaptiveBitrate) } },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Speed,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.moonlight_feat_adaptive_bitrate),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_vplus_abr")
                        )
                    }
                }

                // Unified Video Codec (+ YUV 4:4:4 + HDR 10-bit merged here for Moonlight)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VideoCodecType.entries.forEach { codec ->
                            val shortName = when (codec) {
                            VideoCodecType.AUTO -> stringResource(R.string.custom_bitrate_auto)
                            VideoCodecType.H264 -> "H.264"
                            VideoCodecType.HEVC -> if (isMoonlightMode || isSteamLinkMode) "HEVC" else "H.265"
                            VideoCodecType.AV1 -> "AV1"
                        }
                        FilterChip(
                            selected = activeVideoCodec == codec,
                            onClick = {
                                onUpdateConfig { it.copy(videoCodec = codec) }
                                if (isMoonlightMode) {
                                    val mapped = when (codec) {
                                        VideoCodecType.AUTO -> MoonlightPreferredCodec.AUTO
                                        VideoCodecType.H264 -> MoonlightPreferredCodec.H264
                                        VideoCodecType.HEVC -> MoonlightPreferredCodec.HEVC
                                        VideoCodecType.AV1 -> MoonlightPreferredCodec.AV1
                                    }
                                    onUpdateMoonlightVPlusConfig { it.copy(preferredCodec = mapped) }
                                } else if (isSteamLinkMode) {
                                    when (codec) {
                                        VideoCodecType.H264 -> onUpdateExtraRemoteConfig { it.copy(steamHevc = false) }
                                        VideoCodecType.HEVC -> onUpdateExtraRemoteConfig { it.copy(steamHevc = true) }
                                        else -> Unit
                                    }
                                }
                            },
                            label = { Text(shortName, style = MonoTextStyle, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("video_codec_chip_${codec.id}")
                        )
                    }
                    if (showMoonlightEmbeddedOptions) {
                        ChipGroupSeparator()
                        FilterChip(
                            selected = moonlightVPlusConfig.chroma444,
                            onClick = { onUpdateMoonlightVPlusConfig { it.copy(chroma444 = !it.chroma444) } },
                            label = {
                                Text(
                                    text = stringResource(R.string.moonlight_feat_chroma444),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_chroma_444")
                        )
                        FilterChip(
                            selected = moonlightVPlusConfig.hdrEnabled,
                            onClick = { onUpdateMoonlightVPlusConfig { it.copy(hdrEnabled = !it.hdrEnabled) } },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.HdrOn,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(R.string.moonlight_feat_hdr),
                                    style = MonoTextStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("moonlight_vplus_hdr")
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isMoonlightMode && !isExternalPcMode,
                enter = DockMotion.panelEnter,
                exit = DockMotion.panelExit
            ) {
                MoonlightDisplaySettingsSection(
                    routingPreference = moonlightRoutingPreference,
                    moduleState = moonlightModuleState,
                    vPlusConfig = moonlightVPlusConfig,
                    sessionState = moonlightSessionState,
                    onUpdateVPlusConfig = onUpdateMoonlightVPlusConfig,
                    onSetSyncedBrightness = onSetSyncedBrightness,
                    onWakeHost = onWakeMoonlightHost
                )
            }

            AnimatedVisibility(
                visible = isSteamLinkMode && !isExternalPcMode,
                enter = DockMotion.panelEnter,
                exit = DockMotion.panelExit
            ) {
                ExtraRemoteDisplaySettingsSection(
                    protocol = ExtraRemoteProtocol.STEAM_REMOTE,
                    config = extraRemoteConfig,
                    onUpdateConfig = onUpdateExtraRemoteConfig
                )
            }
            }
        }
            }
        }

        AnimatedVisibility(
            visible = config.mode.isPcRemote && !isExternalPcMode && config.mode != RemoteMode.CHROME_REMOTE,
            enter = DockMotion.panelEnter,
            exit = DockMotion.panelExit
        ) {
            RemoteHostVolumeStrip(
                state = hostVolumeState,
                onSetVolume = onSetRemoteHostVolume,
                onToggleMute = onToggleRemoteHostMute,
                onRefresh = onRefreshRemoteHostVolume
            )
        }

        AnimatedVisibility(
            visible = config.mode == RemoteMode.REMOTE_CAM,
            enter = DockMotion.rowEnter,
            exit = DockMotion.rowExit
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CameraFacing.entries.forEach { facing ->
                    FilterChip(
                        selected = config.cameraFacing == facing,
                        onClick = { onUpdateConfig { it.copy(cameraFacing = facing) } },
                        label = { Text(facing.label) },
                        modifier = Modifier.testTag("camera_facing_${facing.id}")
                    )
                }
            }
        }

        val isOpeningExternalApp = isExternalPcMode && config.mode != RemoteMode.DESKFLOW
        val externalTerminalCmd = when (config.mode) {
            RemoteMode.MOONLIGHT -> "open moonlight"
            RemoteMode.RDP -> "open rdp"
            RemoteMode.VNC -> "open vnc"
            RemoteMode.CHROME_REMOTE -> "open crd"
            RemoteMode.STEAM_REMOTE -> "open steam"
            RemoteMode.RUSTDESK -> "open rustdesk"
            RemoteMode.NOMACHINE -> "open nomachine"
            else -> "open ${config.mode.id}"
        }
        val displayCmd = if (isOpeningExternalApp) {
            externalTerminalCmd
        } else {
            cmd
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedVisibility(
                    visible = !config.mode.isPcRemote,
                    enter = DockMotion.chipEnter,
                    exit = DockMotion.chipExit
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !config.turnScreenOff,
                            onClick = { onUpdateConfig { cfg -> cfg.copy(turnScreenOff = false) } },
                            label = { Text(stringResource(R.string.stream_keep_screen_on)) },
                            modifier = Modifier.testTag("target_screen_keep_on_chip")
                        )
                        FilterChip(
                            selected = config.turnScreenOff,
                            onClick = { onUpdateConfig { cfg -> cfg.copy(turnScreenOff = true) } },
                            label = { Text(stringResource(R.string.stream_turn_screen_off)) },
                            modifier = Modifier.testTag("turn_target_screen_off_chip")
                        )
                        if (config.mode == RemoteMode.VIRTUAL_DISPLAY || config.mode == RemoteMode.GAME_MODE) {
                            FilterChip(
                                selected = config.vdDesktopMode,
                                onClick = { onUpdateConfig { cfg -> cfg.copy(vdDesktopMode = !cfg.vdDesktopMode) } },
                                label = { Text(stringResource(R.string.scrcpy_vd_desktop_mode_chip), maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("scrcpy_vd_desktop_mode_chip")
                            )
                        }
                        FilterChip(
                            selected = config.audioDup,
                            onClick = { onUpdateConfig { cfg -> cfg.copy(audioDup = !cfg.audioDup) } },
                            label = { Text(stringResource(R.string.scrcpy_audio_dup_chip), maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("scrcpy_audio_dup_chip")
                        )
                        FilterChip(
                            selected = config.showTouches,
                            onClick = { onUpdateConfig { cfg -> cfg.copy(showTouches = !cfg.showTouches) } },
                            label = { Text(stringResource(R.string.scrcpy_show_touches_chip), maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("scrcpy_show_touches_chip")
                        )
                        if (config.mode != RemoteMode.MIC_AUDIO && config.mode != RemoteMode.REMOTE_CAM) {
                            FilterChip(
                                selected = config.captureOrientationLock,
                                onClick = { onUpdateConfig { cfg -> cfg.copy(captureOrientationLock = !cfg.captureOrientationLock) } },
                                label = { Text(stringResource(R.string.scrcpy_lock_orientation_chip), maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("scrcpy_lock_orientation_chip")
                            )
                        }
                        ChipGroupSeparator()
                    }
                }
                FilterChip(
                    selected = showScrcpyCommand,
                    onClick = { showScrcpyCommand = !showScrcpyCommand },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Terminal,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            stringResource(
                                if (showScrcpyCommand) R.string.stream_hide_command else R.string.stream_show_command
                            )
                        )
                    },
                    modifier = Modifier.testTag("toggle_scrcpy_cmd_chip")
                )
                FilterChip(
                    selected = false,
                    onClick = { onOpenTerminalInDock(displayCmd) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Terminal,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(stringResource(R.string.stream_toggle_terminal)) },
                    modifier = Modifier.testTag("open_dock_terminal_chip")
                )
            }

            AnimatedVisibility(
                visible = showScrcpyCommand,
                enter = DockMotion.rowEnter,
                exit = DockMotion.rowExit
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = displayCmd,
                            style = MonoTextStyle,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { clipboard.setText(AnnotatedString(displayCmd)) },
                            modifier = Modifier.testTag("copy_scrcpy_cmd_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy stream command",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

