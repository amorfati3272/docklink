package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.icons.filled.AutoAwesome
import com.example.ui.icons.filled.Cast
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.DeveloperBoard
import com.example.ui.icons.filled.Dns
import com.example.ui.icons.filled.GraphicEq
import com.example.ui.icons.filled.Headphones
import com.example.ui.icons.filled.Keyboard
import com.example.ui.icons.filled.Mic
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.Movie
import com.example.ui.icons.filled.PlayCircle
import com.example.ui.icons.filled.Public
import com.example.ui.icons.filled.Schedule
import com.example.ui.icons.filled.Sensors
import com.example.ui.icons.filled.Slideshow
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.Tv
import com.example.ui.icons.filled.Videocam
import com.example.ui.icons.filled.VolumeOff
import com.example.ui.icons.filled.VpnLock
import com.example.ui.icons.filled.Watch

enum class DockUseCasePreset(
    val id: String,
    @param:StringRes val titleRes: Int,
    @param:StringRes val subtitleRes: Int,
    @param:StringRes val badgeRes: Int,
    val icon: ImageVector,
    val secondaryIcon: ImageVector? = null
) {
    // 6 everyday defaults (mix of single-feature shortcuts + popular workflows)
    SCREEN_MIRROR(
        id = "screen_mirror",
        titleRes = R.string.use_case_mirror_title,
        subtitleRes = R.string.use_case_mirror_desc,
        badgeRes = R.string.use_case_mirror_badge,
        icon = Icons.Filled.Tv
    ),
    BEDSIDE_TRACKPAD(
        id = "bedside_trackpad",
        titleRes = R.string.use_case_trackpad_title,
        subtitleRes = R.string.use_case_trackpad_desc,
        badgeRes = R.string.use_case_trackpad_badge,
        icon = Icons.Filled.Mouse
    ),
    WIRELESS_KEYBOARD(
        id = "wireless_keyboard",
        titleRes = R.string.use_case_keyboard_title,
        subtitleRes = R.string.use_case_keyboard_desc,
        badgeRes = R.string.use_case_keyboard_badge,
        icon = Icons.Filled.Keyboard
    ),
    WIRELESS_GAMEPAD(
        id = "wireless_gamepad",
        titleRes = R.string.use_case_gamepad_title,
        subtitleRes = R.string.use_case_gamepad_desc,
        badgeRes = R.string.use_case_gamepad_badge,
        icon = Icons.Filled.SportsEsports
    ),
    COUCH_LISTEN(
        id = "couch_listen",
        titleRes = R.string.use_case_couch_listen_title,
        subtitleRes = R.string.use_case_couch_listen_desc,
        badgeRes = R.string.use_case_couch_listen_badge,
        icon = Icons.Filled.Headphones,
        secondaryIcon = Icons.Filled.GraphicEq
    ),
    PC_GAME_HUB(
        id = "pc_game_hub",
        titleRes = R.string.use_case_pc_game_title,
        subtitleRes = R.string.use_case_pc_game_desc,
        badgeRes = R.string.use_case_pc_game_badge,
        icon = Icons.Filled.SportsEsports,
        secondaryIcon = Icons.Filled.Tv
    ),

    // Additional single-feature & multi-feature use cases available in the manager
    MEDIA_REMOTE(
        id = "media_remote",
        titleRes = R.string.use_case_media_remote_title,
        subtitleRes = R.string.use_case_media_remote_desc,
        badgeRes = R.string.use_case_media_remote_badge,
        icon = Icons.Filled.PlayCircle
    ),
    QUICK_SHARE(
        id = "quick_share",
        titleRes = R.string.use_case_quick_share_title,
        subtitleRes = R.string.use_case_quick_share_desc,
        badgeRes = R.string.use_case_quick_share_badge,
        icon = Icons.Filled.Share
    ),
    COUCH_PLAY(
        id = "couch_play",
        titleRes = R.string.use_case_couch_play_title,
        subtitleRes = R.string.use_case_couch_play_desc,
        badgeRes = R.string.use_case_couch_play_badge,
        icon = Icons.Filled.SportsEsports,
        secondaryIcon = Icons.Filled.Headphones
    ),
    ZERO_SETUP_KVM(
        id = "zero_setup_kvm",
        titleRes = R.string.use_case_kvm_title,
        subtitleRes = R.string.use_case_kvm_desc,
        badgeRes = R.string.use_case_kvm_badge,
        icon = Icons.Filled.Tv,
        secondaryIcon = Icons.Filled.Keyboard
    ),
    POCKET_REMOTE(
        id = "pocket_remote",
        titleRes = R.string.use_case_remote_title,
        subtitleRes = R.string.use_case_remote_desc,
        badgeRes = R.string.use_case_remote_badge,
        icon = Icons.Filled.PlayCircle,
        secondaryIcon = Icons.Filled.Headphones
    ),
    SECOND_SCREEN(
        id = "second_screen",
        titleRes = R.string.use_case_second_screen_title,
        subtitleRes = R.string.use_case_second_screen_desc,
        badgeRes = R.string.use_case_second_screen_badge,
        icon = Icons.Filled.DesktopWindows,
        secondaryIcon = Icons.Filled.Keyboard
    ),
    SILENT_TV(
        id = "silent_tv",
        titleRes = R.string.use_case_silent_tv_title,
        subtitleRes = R.string.use_case_silent_tv_desc,
        badgeRes = R.string.use_case_silent_tv_badge,
        icon = Icons.Filled.VolumeOff
    ),
    REMOTE_WEBCAM(
        id = "remote_webcam",
        titleRes = R.string.use_case_webcam_title,
        subtitleRes = R.string.use_case_webcam_desc,
        badgeRes = R.string.use_case_webcam_badge,
        icon = Icons.Filled.Videocam
    ),
    PRESENTER_CLICKER(
        id = "presenter_clicker",
        titleRes = R.string.use_case_presenter_title,
        subtitleRes = R.string.use_case_presenter_desc,
        badgeRes = R.string.use_case_presenter_badge,
        icon = Icons.Filled.Slideshow
    ),
    WIRELESS_MIC(
        id = "wireless_mic",
        titleRes = R.string.use_case_mic_title,
        subtitleRes = R.string.use_case_mic_desc,
        badgeRes = R.string.use_case_mic_badge,
        icon = Icons.Filled.GraphicEq
    ),
    DESKTOP_HUB(
        id = "desktop_hub",
        titleRes = R.string.use_case_desktop_title,
        subtitleRes = R.string.use_case_desktop_desc,
        badgeRes = R.string.use_case_desktop_badge,
        icon = Icons.Filled.DesktopWindows
    ),

    // Multi-engine power workflows combining streaming, networking, audio & input
    MOBILE_DEV_WORKSTATION(
        id = "mobile_dev_workstation",
        titleRes = R.string.use_case_dev_workstation_title,
        subtitleRes = R.string.use_case_dev_workstation_desc,
        badgeRes = R.string.use_case_dev_workstation_badge,
        icon = Icons.Filled.DeveloperBoard,
        secondaryIcon = Icons.Filled.Keyboard
    ),
    REMOTE_PC_COMMAND(
        id = "remote_pc_command",
        titleRes = R.string.use_case_remote_pc_title,
        subtitleRes = R.string.use_case_remote_pc_desc,
        badgeRes = R.string.use_case_remote_pc_badge,
        icon = Icons.Filled.VpnLock,
        secondaryIcon = Icons.Filled.DesktopWindows
    ),
    WEB_BRIDGE_STUDIO(
        id = "web_bridge_studio",
        titleRes = R.string.use_case_web_bridge_title,
        subtitleRes = R.string.use_case_web_bridge_desc,
        badgeRes = R.string.use_case_web_bridge_badge,
        icon = Icons.Filled.Public,
        secondaryIcon = Icons.Filled.Share
    ),
    PRO_STREAM_STUDIO(
        id = "pro_stream_studio",
        titleRes = R.string.use_case_stream_studio_title,
        subtitleRes = R.string.use_case_stream_studio_desc,
        badgeRes = R.string.use_case_stream_studio_badge,
        icon = Icons.Filled.Videocam,
        secondaryIcon = Icons.Filled.Mic
    ),
    AIR_CINEMA_SUITE(
        id = "air_cinema_suite",
        titleRes = R.string.use_case_air_cinema_title,
        subtitleRes = R.string.use_case_air_cinema_desc,
        badgeRes = R.string.use_case_air_cinema_badge,
        icon = Icons.Filled.Sensors,
        secondaryIcon = Icons.Filled.Headphones
    ),
    CAST_RECEIVER_TV(
        id = "cast_receiver_tv",
        titleRes = R.string.use_case_cast_receiver_title,
        subtitleRes = R.string.use_case_cast_receiver_desc,
        badgeRes = R.string.use_case_cast_receiver_badge,
        icon = Icons.Filled.Cast,
        secondaryIcon = Icons.Filled.Tv
    ),
    WEB_CASTER(
        id = "web_caster",
        titleRes = R.string.use_case_web_caster_title,
        subtitleRes = R.string.use_case_web_caster_desc,
        badgeRes = R.string.use_case_web_caster_badge,
        icon = Icons.Filled.Public,
        secondaryIcon = Icons.Filled.Cast
    ),
    AIRPLAY_MEDIA_SPEAKER(
        id = "airplay_media_speaker",
        titleRes = R.string.use_case_airplay_media_title,
        subtitleRes = R.string.use_case_airplay_media_desc,
        badgeRes = R.string.use_case_airplay_media_badge,
        icon = Icons.Filled.Cast,
        secondaryIcon = Icons.Filled.Headphones
    ),
    WIRELESS_PRESENTATION_HUB(
        id = "wireless_presentation_hub",
        titleRes = R.string.use_case_wireless_presenter_title,
        subtitleRes = R.string.use_case_wireless_presenter_desc,
        badgeRes = R.string.use_case_wireless_presenter_badge,
        icon = Icons.Filled.Slideshow,
        secondaryIcon = Icons.Filled.Cast
    ),
    HOME_MEDIA_CASTER(
        id = "home_media_caster",
        titleRes = R.string.use_case_home_media_caster_title,
        subtitleRes = R.string.use_case_home_media_caster_desc,
        badgeRes = R.string.use_case_home_media_caster_badge,
        icon = Icons.Filled.Dns,
        secondaryIcon = Icons.Filled.Cast
    ),
    ADB_TV_PUSH(
        id = "adb_tv_push",
        titleRes = R.string.use_case_adb_tv_push_title,
        subtitleRes = R.string.use_case_adb_tv_push_desc,
        badgeRes = R.string.use_case_adb_tv_push_badge,
        icon = Icons.Filled.Public,
        secondaryIcon = Icons.Filled.Tv
    ),
    DUAL_DEVICE_CINEMA(
        id = "dual_device_cinema",
        titleRes = R.string.use_case_dual_cinema_title,
        subtitleRes = R.string.use_case_dual_cinema_desc,
        badgeRes = R.string.use_case_dual_cinema_badge,
        icon = Icons.Filled.Movie,
        secondaryIcon = Icons.Filled.Headphones
    ),
    WEB_CASTER_REMOTE(
        id = "web_caster_remote",
        titleRes = R.string.use_case_web_caster_remote_title,
        subtitleRes = R.string.use_case_web_caster_remote_desc,
        badgeRes = R.string.use_case_web_caster_remote_badge,
        icon = Icons.Filled.Cast,
        secondaryIcon = Icons.Filled.PlayCircle
    ),
    AMBIENT_CAST_KIOSK(
        id = "ambient_cast_kiosk",
        titleRes = R.string.use_case_ambient_kiosk_title,
        subtitleRes = R.string.use_case_ambient_kiosk_desc,
        badgeRes = R.string.use_case_ambient_kiosk_badge,
        icon = Icons.Filled.Schedule,
        secondaryIcon = Icons.Filled.Cast
    ),
    SECOND_SCREEN_DESK(
        id = "second_screen_desk",
        titleRes = R.string.use_case_second_screen_desk_title,
        subtitleRes = R.string.use_case_second_screen_desk_desc,
        badgeRes = R.string.use_case_second_screen_desk_badge,
        icon = Icons.Filled.DesktopWindows,
        secondaryIcon = Icons.Filled.Keyboard
    ),
    WATCH_WRIST_REMOTE(
        id = "watch_wrist_remote",
        titleRes = R.string.use_case_watch_wrist_remote_title,
        subtitleRes = R.string.use_case_watch_wrist_remote_desc,
        badgeRes = R.string.use_case_watch_wrist_remote_badge,
        icon = Icons.Filled.Watch,
        secondaryIcon = Icons.Filled.PlayCircle
    );

    companion object {
        val DEFAULT_ENABLED_IDS: Set<String> = setOf(
            SCREEN_MIRROR.id,
            CAST_RECEIVER_TV.id,
            WEB_CASTER.id,
            DUAL_DEVICE_CINEMA.id,
            AMBIENT_CAST_KIOSK.id,
            BEDSIDE_TRACKPAD.id,
            WIRELESS_KEYBOARD.id,
            WIRELESS_GAMEPAD.id,
            COUCH_LISTEN.id,
            PC_GAME_HUB.id
        )

        val DEFAULT_DISABLED_IDS: Set<String> = entries
            .map { it.id }
            .filterNot { it in DEFAULT_ENABLED_IDS }
            .toSet()
    }
}

@Composable
internal fun useCaseAccentColor(preset: DockUseCasePreset) = when (preset) {
    DockUseCasePreset.SCREEN_MIRROR -> MaterialTheme.colorScheme.secondary
    DockUseCasePreset.BEDSIDE_TRACKPAD -> MaterialTheme.colorScheme.primary
    DockUseCasePreset.WIRELESS_KEYBOARD -> MaterialTheme.colorScheme.tertiary
    DockUseCasePreset.WIRELESS_GAMEPAD -> MaterialTheme.colorScheme.primary
    DockUseCasePreset.COUCH_LISTEN -> MaterialTheme.colorScheme.tertiary
    DockUseCasePreset.PC_GAME_HUB -> MaterialTheme.colorScheme.primary
    DockUseCasePreset.MEDIA_REMOTE -> MaterialTheme.colorScheme.secondary
    DockUseCasePreset.QUICK_SHARE -> MaterialTheme.colorScheme.tertiary
    DockUseCasePreset.COUCH_PLAY -> MaterialTheme.colorScheme.primary
    DockUseCasePreset.ZERO_SETUP_KVM -> MaterialTheme.colorScheme.secondary
    DockUseCasePreset.POCKET_REMOTE -> MaterialTheme.colorScheme.tertiary
    DockUseCasePreset.SECOND_SCREEN -> MaterialTheme.colorScheme.secondary
    DockUseCasePreset.SILENT_TV -> MaterialTheme.colorScheme.primary
    DockUseCasePreset.REMOTE_WEBCAM -> MaterialTheme.colorScheme.secondary
    DockUseCasePreset.PRESENTER_CLICKER -> MaterialTheme.colorScheme.tertiary
    DockUseCasePreset.WIRELESS_MIC -> MaterialTheme.colorScheme.primary
    DockUseCasePreset.DESKTOP_HUB -> MaterialTheme.colorScheme.tertiary
    DockUseCasePreset.MOBILE_DEV_WORKSTATION -> MaterialTheme.colorScheme.secondary
    DockUseCasePreset.REMOTE_PC_COMMAND -> MaterialTheme.colorScheme.primary
    DockUseCasePreset.WEB_BRIDGE_STUDIO -> MaterialTheme.colorScheme.tertiary
    DockUseCasePreset.PRO_STREAM_STUDIO -> MaterialTheme.colorScheme.secondary
    DockUseCasePreset.AIR_CINEMA_SUITE -> MaterialTheme.colorScheme.primary
    DockUseCasePreset.CAST_RECEIVER_TV -> MaterialTheme.colorScheme.secondary
    DockUseCasePreset.WEB_CASTER -> MaterialTheme.colorScheme.primary
    DockUseCasePreset.AIRPLAY_MEDIA_SPEAKER -> MaterialTheme.colorScheme.tertiary
    DockUseCasePreset.WIRELESS_PRESENTATION_HUB -> MaterialTheme.colorScheme.secondary
    DockUseCasePreset.HOME_MEDIA_CASTER -> MaterialTheme.colorScheme.primary
    DockUseCasePreset.ADB_TV_PUSH -> MaterialTheme.colorScheme.secondary
    DockUseCasePreset.DUAL_DEVICE_CINEMA -> MaterialTheme.colorScheme.tertiary
    DockUseCasePreset.WEB_CASTER_REMOTE -> MaterialTheme.colorScheme.primary
    DockUseCasePreset.AMBIENT_CAST_KIOSK -> MaterialTheme.colorScheme.secondary
    DockUseCasePreset.SECOND_SCREEN_DESK -> MaterialTheme.colorScheme.tertiary
    DockUseCasePreset.WATCH_WRIST_REMOTE -> MaterialTheme.colorScheme.primary
}

@Composable
fun UseCasesDeck(
    activePresetId: String? = null,
    readiness: UseCaseReadiness = UseCaseReadiness(),
    onStepAction: (UseCaseStepAction) -> Unit = {},
    onApplyPreset: (DockUseCasePreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var prefsState by remember { mutableStateOf(loadUseCasesPrefs(context)) }
    var setupDialogPreset by remember { mutableStateOf<DockUseCasePreset?>(null) }
    var showManagerDialog by remember { mutableStateOf(false) }

    fun updatePrefs(next: UseCasesPreferencesState) {
        prefsState = next
        saveUseCasesPrefs(context, next)
    }

    if (showManagerDialog) {
        UseCasesManagerDialog(
            state = prefsState,
            activePresetId = activePresetId,
            readiness = readiness,
            onToggleEnabled = { preset, enabled ->
                val nextDisabled = if (enabled) {
                    prefsState.disabledIds - preset.id
                } else {
                    prefsState.disabledIds + preset.id
                }
                updatePrefs(prefsState.copy(disabledIds = nextDisabled))
            },
            onMoveUp = { preset ->
                val list = prefsState.orderedPresets.toMutableList()
                val idx = list.indexOf(preset)
                if (idx > 0) {
                    val tmp = list[idx - 1]
                    list[idx - 1] = list[idx]
                    list[idx] = tmp
                    updatePrefs(prefsState.copy(orderedPresets = list))
                }
            },
            onMoveDown = { preset ->
                val list = prefsState.orderedPresets.toMutableList()
                val idx = list.indexOf(preset)
                if (idx in 0 until list.lastIndex) {
                    val tmp = list[idx + 1]
                    list[idx + 1] = list[idx]
                    list[idx] = tmp
                    updatePrefs(prefsState.copy(orderedPresets = list))
                }
            },
            onReset = {
                updatePrefs(UseCasesPreferencesState())
            },
            onSelectAll = {
                updatePrefs(prefsState.copy(disabledIds = emptySet()))
            },
            onUnselectAll = {
                updatePrefs(prefsState.copy(disabledIds = prefsState.orderedPresets.map { it.id }.toSet()))
            },
            onOpenSetup = { preset -> setupDialogPreset = preset },
            onApplyPreset = onApplyPreset,
            onDismiss = { showManagerDialog = false }
        )
    }

    setupDialogPreset?.let { preset ->
        UseCaseSetupDialog(
            preset = preset,
            readiness = readiness,
            onDismiss = { setupDialogPreset = null },
            onStepAction = onStepAction,
            onApplyPreset = { onApplyPreset(preset) }
        )
    }

    val visiblePresets = prefsState.enabledOrderedPresets

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("use_cases_deck"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.use_cases_deck_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = false,
                onClick = { showManagerDialog = true },
                label = {
                    Text(
                        text = stringResource(R.string.use_cases_deck_hint),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier.testTag("use_cases_manage_btn")
            )
        }

        if (visiblePresets.isEmpty()) {
            Surface(
                onClick = { showManagerDialog = true },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .heightIn(min = 56.dp)
                    .testTag("use_cases_empty_manage_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.use_cases_empty_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("use_cases_row")
            ) {
                items(visiblePresets, key = { it.id }) { preset ->
                    val isSelected = activePresetId == preset.id
                    val presetReady = isUseCasePresetReady(preset, readiness)
                    val accent = useCaseAccentColor(preset)
                    val chipTint = if (presetReady) accent else MaterialTheme.colorScheme.tertiary
                    val surfaceBrush = Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = if (isSelected) 0.22f else 0.12f),
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    )

                    Surface(
                        onClick = { onApplyPreset(preset) },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .width(236.dp)
                            .heightIn(min = 128.dp)
                            .testTag("use_case_preset_${preset.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(surfaceBrush)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(accent.copy(alpha = 0.20f))
                                ) {
                                    Icon(
                                        imageVector = preset.icon,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                preset.secondaryIcon?.let { extraIcon ->
                                    Icon(
                                        imageVector = extraIcon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = accent.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = stringResource(preset.badgeRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = accent,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(preset.titleRes),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(preset.subtitleRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Start
                            ) {
                                FilterChip(
                                    selected = true,
                                    onClick = { setupDialogPreset = preset },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Info,
                                            contentDescription = stringResource(R.string.use_case_setup_guide_cd),
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(R.string.use_cases_apply_action),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = chipTint.copy(alpha = 0.14f),
                                        selectedLabelColor = chipTint,
                                        selectedLeadingIconColor = chipTint
                                    ),
                                    border = null,
                                    modifier = Modifier.testTag("use_case_setup_btn_${preset.id}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
