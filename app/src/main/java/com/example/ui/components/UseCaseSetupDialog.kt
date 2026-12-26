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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R

data class UseCaseReadiness(
    val adbConnected: Boolean = false,
    val adbEndpoint: String? = null,
    val bluetoothHostConnected: Boolean = false,
    val bluetoothHostName: String? = null,
    val wifiAudioRunning: Boolean = false,
    val sunshineHost: String = "",
    val moonlightConnected: Boolean = false,
    val webHubRunning: Boolean = false,
    val webHubPort: Int = 8088,
    val tailnetOrVpnReady: Boolean = false,
    val rdpHost: String = "",
    val castReceiverRunning: Boolean = false,
    val castReceiverEndpoint: String? = null,
    val homeServerConfigured: Boolean = false,
    val watchPeerConnected: Boolean = false
)

enum class UseCaseStepAction {
    OPEN_LINK,
    OPEN_HUB,
    OPEN_CONTROL
}

data class UseCaseChecklistStep(
    @param:StringRes val titleRes: Int,
    @param:StringRes val detailRes: Int,
    val isReady: Boolean,
    val isRequired: Boolean = true,
    @param:StringRes val actionLabelRes: Int? = null,
    val actionTarget: UseCaseStepAction? = null
)

fun isUseCasePresetReady(
    preset: DockUseCasePreset,
    readiness: UseCaseReadiness
): Boolean = when (preset) {
    DockUseCasePreset.SCREEN_MIRROR ->
        readiness.adbConnected
    DockUseCasePreset.WIRELESS_KEYBOARD,
    DockUseCasePreset.WIRELESS_GAMEPAD,
    DockUseCasePreset.MEDIA_REMOTE ->
        readiness.bluetoothHostConnected || readiness.adbConnected
    DockUseCasePreset.QUICK_SHARE ->
        true
    DockUseCasePreset.COUCH_PLAY ->
        readiness.bluetoothHostConnected || readiness.adbConnected
    DockUseCasePreset.ZERO_SETUP_KVM ->
        readiness.adbConnected
    DockUseCasePreset.POCKET_REMOTE ->
        readiness.adbConnected || readiness.bluetoothHostConnected
    DockUseCasePreset.SECOND_SCREEN ->
        readiness.adbConnected
    DockUseCasePreset.COUCH_LISTEN ->
        readiness.wifiAudioRunning || readiness.adbConnected
    DockUseCasePreset.SILENT_TV ->
        readiness.adbConnected
    DockUseCasePreset.REMOTE_WEBCAM ->
        readiness.adbConnected
    DockUseCasePreset.PRESENTER_CLICKER ->
        readiness.bluetoothHostConnected || readiness.adbConnected
    DockUseCasePreset.BEDSIDE_TRACKPAD ->
        readiness.bluetoothHostConnected || readiness.adbConnected
    DockUseCasePreset.WIRELESS_MIC ->
        readiness.adbConnected
    DockUseCasePreset.DESKTOP_HUB ->
        readiness.sunshineHost.isNotBlank() || readiness.adbConnected
    DockUseCasePreset.PC_GAME_HUB ->
        readiness.moonlightConnected || readiness.sunshineHost.isNotBlank()
    DockUseCasePreset.MOBILE_DEV_WORKSTATION ->
        readiness.adbConnected
    DockUseCasePreset.REMOTE_PC_COMMAND ->
        readiness.tailnetOrVpnReady && (readiness.rdpHost.isNotBlank() || readiness.sunshineHost.isNotBlank())
    DockUseCasePreset.WEB_BRIDGE_STUDIO ->
        readiness.webHubRunning
    DockUseCasePreset.PRO_STREAM_STUDIO ->
        readiness.adbConnected
    DockUseCasePreset.AIR_CINEMA_SUITE ->
        readiness.bluetoothHostConnected || readiness.adbConnected
    DockUseCasePreset.CAST_RECEIVER_TV,
    DockUseCasePreset.AIRPLAY_MEDIA_SPEAKER,
    DockUseCasePreset.WIRELESS_PRESENTATION_HUB,
    DockUseCasePreset.DUAL_DEVICE_CINEMA,
    DockUseCasePreset.AMBIENT_CAST_KIOSK,
    DockUseCasePreset.WEB_CASTER_REMOTE ->
        readiness.castReceiverRunning
    DockUseCasePreset.WEB_CASTER,
    DockUseCasePreset.HOME_MEDIA_CASTER ->
        true
    DockUseCasePreset.ADB_TV_PUSH ->
        readiness.adbConnected || readiness.castReceiverRunning
    DockUseCasePreset.SECOND_SCREEN_DESK ->
        readiness.adbConnected
    DockUseCasePreset.WATCH_WRIST_REMOTE ->
        readiness.watchPeerConnected
}

fun buildUseCaseChecklist(
    preset: DockUseCasePreset,
    readiness: UseCaseReadiness
): List<UseCaseChecklistStep> = when (preset) {
    DockUseCasePreset.SCREEN_MIRROR -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_tv_adb_title,
            detailRes = R.string.use_case_setup_tv_adb_desc,
            isReady = readiness.adbConnected,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_link,
            actionTarget = UseCaseStepAction.OPEN_LINK
        )
    )

    DockUseCasePreset.WIRELESS_KEYBOARD,
    DockUseCasePreset.WIRELESS_GAMEPAD,
    DockUseCasePreset.MEDIA_REMOTE -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_bt_or_adb_title,
            detailRes = R.string.use_case_setup_bt_or_adb_desc,
            isReady = readiness.bluetoothHostConnected || readiness.adbConnected,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_control,
            actionTarget = UseCaseStepAction.OPEN_CONTROL
        )
    )

    DockUseCasePreset.QUICK_SHARE -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_quick_share_title,
            detailRes = R.string.use_case_setup_quick_share_desc,
            isReady = true,
            isRequired = false,
            actionLabelRes = R.string.use_case_setup_open_link,
            actionTarget = UseCaseStepAction.OPEN_LINK
        )
    )

    DockUseCasePreset.COUCH_PLAY -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_bt_or_adb_title,
            detailRes = R.string.use_case_setup_bt_or_adb_desc,
            isReady = readiness.bluetoothHostConnected || readiness.adbConnected,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_control,
            actionTarget = UseCaseStepAction.OPEN_CONTROL
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_wifi_audio_title,
            detailRes = R.string.use_case_setup_wifi_audio_desc,
            isReady = readiness.wifiAudioRunning,
            isRequired = false
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_headphones_title,
            detailRes = R.string.use_case_setup_headphones_desc,
            isReady = true,
            isRequired = false
        )
    )

    DockUseCasePreset.ZERO_SETUP_KVM -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_tv_adb_title,
            detailRes = R.string.use_case_setup_tv_adb_desc,
            isReady = readiness.adbConnected,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_link,
            actionTarget = UseCaseStepAction.OPEN_LINK
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_scrcpy_ready_title,
            detailRes = R.string.use_case_setup_scrcpy_ready_desc,
            isReady = readiness.adbConnected,
            isRequired = false
        )
    )

    DockUseCasePreset.POCKET_REMOTE -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_tv_adb_title,
            detailRes = R.string.use_case_setup_tv_adb_desc,
            isReady = readiness.adbConnected || readiness.bluetoothHostConnected,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_link,
            actionTarget = UseCaseStepAction.OPEN_LINK
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_wifi_audio_title,
            detailRes = R.string.use_case_setup_wifi_audio_desc,
            isReady = readiness.wifiAudioRunning,
            isRequired = false
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_headphones_title,
            detailRes = R.string.use_case_setup_headphones_desc,
            isReady = true,
            isRequired = false
        )
    )

    DockUseCasePreset.SECOND_SCREEN -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_tablet_adb_title,
            detailRes = R.string.use_case_setup_tablet_adb_desc,
            isReady = readiness.adbConnected,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_link,
            actionTarget = UseCaseStepAction.OPEN_LINK
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_scrcpy_ready_title,
            detailRes = R.string.use_case_setup_scrcpy_ready_desc,
            isReady = readiness.adbConnected,
            isRequired = false
        )
    )

    DockUseCasePreset.COUCH_LISTEN -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_listen_wifi_title,
            detailRes = R.string.use_case_setup_listen_wifi_desc,
            isReady = readiness.wifiAudioRunning,
            isRequired = false,
            actionLabelRes = R.string.use_case_setup_open_link,
            actionTarget = UseCaseStepAction.OPEN_LINK
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_listen_adb_title,
            detailRes = R.string.use_case_setup_listen_adb_desc,
            isReady = readiness.adbConnected,
            isRequired = false,
            actionLabelRes = R.string.use_case_setup_open_link,
            actionTarget = UseCaseStepAction.OPEN_LINK
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_headphones_title,
            detailRes = R.string.use_case_setup_headphones_desc,
            isReady = true,
            isRequired = false
        )
    )

    DockUseCasePreset.SILENT_TV -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_listen_adb_title,
            detailRes = R.string.use_case_setup_listen_adb_desc,
            isReady = readiness.adbConnected,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_link,
            actionTarget = UseCaseStepAction.OPEN_LINK
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_headphones_title,
            detailRes = R.string.use_case_setup_headphones_desc,
            isReady = true,
            isRequired = false
        )
    )

    DockUseCasePreset.REMOTE_WEBCAM -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_webcam_adb_title,
            detailRes = R.string.use_case_setup_webcam_adb_desc,
            isReady = readiness.adbConnected,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_link,
            actionTarget = UseCaseStepAction.OPEN_LINK
        )
    )

    DockUseCasePreset.PRESENTER_CLICKER -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_presenter_bt_title,
            detailRes = R.string.use_case_setup_presenter_bt_desc,
            isReady = readiness.bluetoothHostConnected || readiness.adbConnected,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_control,
            actionTarget = UseCaseStepAction.OPEN_CONTROL
        )
    )

    DockUseCasePreset.BEDSIDE_TRACKPAD -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_bt_or_adb_title,
            detailRes = R.string.use_case_setup_bt_or_adb_desc,
            isReady = readiness.bluetoothHostConnected || readiness.adbConnected,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_control,
            actionTarget = UseCaseStepAction.OPEN_CONTROL
        )
    )

    DockUseCasePreset.WIRELESS_MIC -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_mic_adb_title,
            detailRes = R.string.use_case_setup_mic_adb_desc,
            isReady = readiness.adbConnected,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_link,
            actionTarget = UseCaseStepAction.OPEN_LINK
        )
    )

    DockUseCasePreset.DESKTOP_HUB -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_desktop_title,
            detailRes = R.string.use_case_setup_desktop_desc,
            isReady = readiness.sunshineHost.isNotBlank() || readiness.adbConnected,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_hub,
            actionTarget = UseCaseStepAction.OPEN_HUB
        )
    )

    DockUseCasePreset.PC_GAME_HUB -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_sunshine_title,
            detailRes = R.string.use_case_setup_sunshine_desc,
            isReady = readiness.moonlightConnected || readiness.sunshineHost.isNotBlank(),
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_hub,
            actionTarget = UseCaseStepAction.OPEN_HUB
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_network_title,
            detailRes = R.string.use_case_setup_network_desc,
            isReady = readiness.moonlightConnected || readiness.sunshineHost.isNotBlank(),
            isRequired = false,
            actionLabelRes = R.string.use_case_setup_open_hub,
            actionTarget = UseCaseStepAction.OPEN_HUB
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_wifi_audio_title,
            detailRes = R.string.use_case_setup_wifi_audio_desc,
            isReady = readiness.wifiAudioRunning,
            isRequired = false
        )
    )

    DockUseCasePreset.MOBILE_DEV_WORKSTATION -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_tablet_adb_title,
            detailRes = R.string.use_case_setup_tablet_adb_desc,
            isReady = readiness.adbConnected,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_link,
            actionTarget = UseCaseStepAction.OPEN_LINK
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_dev_uhid_title,
            detailRes = R.string.use_case_setup_dev_uhid_desc,
            isReady = readiness.adbConnected,
            isRequired = false
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_bt_or_adb_title,
            detailRes = R.string.use_case_setup_bt_or_adb_desc,
            isReady = readiness.bluetoothHostConnected || readiness.adbConnected,
            isRequired = false,
            actionLabelRes = R.string.use_case_setup_open_control,
            actionTarget = UseCaseStepAction.OPEN_CONTROL
        )
    )

    DockUseCasePreset.REMOTE_PC_COMMAND -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_vpn_mesh_title,
            detailRes = R.string.use_case_setup_vpn_mesh_desc,
            isReady = readiness.tailnetOrVpnReady,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_hub,
            actionTarget = UseCaseStepAction.OPEN_HUB
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_desktop_title,
            detailRes = R.string.use_case_setup_desktop_desc,
            isReady = readiness.rdpHost.isNotBlank() || readiness.sunshineHost.isNotBlank(),
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_hub,
            actionTarget = UseCaseStepAction.OPEN_HUB
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_wol_ready_title,
            detailRes = R.string.use_case_setup_wol_ready_desc,
            isReady = true,
            isRequired = false,
            actionLabelRes = R.string.use_case_setup_open_hub,
            actionTarget = UseCaseStepAction.OPEN_HUB
        )
    )

    DockUseCasePreset.WEB_BRIDGE_STUDIO -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_webhub_server_title,
            detailRes = R.string.use_case_setup_webhub_server_desc,
            isReady = readiness.webHubRunning,
            isRequired = false,
            actionLabelRes = R.string.use_case_setup_open_hub,
            actionTarget = UseCaseStepAction.OPEN_HUB
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_network_title,
            detailRes = R.string.use_case_setup_network_desc,
            isReady = true,
            isRequired = false
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_quick_share_title,
            detailRes = R.string.use_case_setup_quick_share_desc,
            isReady = true,
            isRequired = false,
            actionLabelRes = R.string.use_case_setup_open_link,
            actionTarget = UseCaseStepAction.OPEN_LINK
        )
    )

    DockUseCasePreset.PRO_STREAM_STUDIO -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_webcam_adb_title,
            detailRes = R.string.use_case_setup_webcam_adb_desc,
            isReady = readiness.adbConnected,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_link,
            actionTarget = UseCaseStepAction.OPEN_LINK
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_studio_mic_title,
            detailRes = R.string.use_case_setup_studio_mic_desc,
            isReady = readiness.wifiAudioRunning,
            isRequired = false,
            actionLabelRes = R.string.use_case_setup_open_link,
            actionTarget = UseCaseStepAction.OPEN_LINK
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_scrcpy_ready_title,
            detailRes = R.string.use_case_setup_scrcpy_ready_desc,
            isReady = readiness.adbConnected,
            isRequired = false
        )
    )

    DockUseCasePreset.AIR_CINEMA_SUITE -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_air_mouse_title,
            detailRes = R.string.use_case_setup_air_mouse_desc,
            isReady = readiness.bluetoothHostConnected || readiness.adbConnected,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_control,
            actionTarget = UseCaseStepAction.OPEN_CONTROL
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_wifi_audio_title,
            detailRes = R.string.use_case_setup_wifi_audio_desc,
            isReady = readiness.wifiAudioRunning,
            isRequired = false
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_headphones_title,
            detailRes = R.string.use_case_setup_headphones_desc,
            isReady = true,
            isRequired = false
        )
    )

    DockUseCasePreset.CAST_RECEIVER_TV,
    DockUseCasePreset.AIRPLAY_MEDIA_SPEAKER,
    DockUseCasePreset.WIRELESS_PRESENTATION_HUB -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_cast_receiver_title,
            detailRes = R.string.use_case_setup_cast_receiver_desc,
            isReady = readiness.castReceiverRunning,
            isRequired = false,
            actionLabelRes = R.string.use_case_setup_open_hub,
            actionTarget = UseCaseStepAction.OPEN_HUB
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_cast_wifi_title,
            detailRes = R.string.use_case_setup_cast_wifi_desc,
            isReady = true,
            isRequired = false
        )
    )

    DockUseCasePreset.WEB_CASTER -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_web_caster_title,
            detailRes = R.string.use_case_setup_web_caster_desc,
            isReady = true,
            isRequired = false
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_cast_wifi_title,
            detailRes = R.string.use_case_setup_cast_wifi_desc,
            isReady = true,
            isRequired = false
        )
    )

    DockUseCasePreset.HOME_MEDIA_CASTER -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_home_server_title,
            detailRes = R.string.use_case_setup_home_server_desc,
            isReady = readiness.homeServerConfigured || readiness.sunshineHost.isNotBlank(),
            isRequired = false,
            actionLabelRes = R.string.use_case_setup_open_hub,
            actionTarget = UseCaseStepAction.OPEN_HUB
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_web_caster_title,
            detailRes = R.string.use_case_setup_web_caster_desc,
            isReady = true,
            isRequired = false
        )
    )

    DockUseCasePreset.ADB_TV_PUSH -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_adb_tv_title,
            detailRes = R.string.use_case_setup_adb_tv_desc,
            isReady = readiness.adbConnected,
            isRequired = false,
            actionLabelRes = R.string.use_case_setup_open_link,
            actionTarget = UseCaseStepAction.OPEN_LINK
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_web_caster_title,
            detailRes = R.string.use_case_setup_web_caster_desc,
            isReady = true,
            isRequired = false
        )
    )

    DockUseCasePreset.DUAL_DEVICE_CINEMA -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_cast_receiver_title,
            detailRes = R.string.use_case_setup_cast_receiver_desc,
            isReady = readiness.castReceiverRunning,
            isRequired = false,
            actionLabelRes = R.string.use_case_setup_open_hub,
            actionTarget = UseCaseStepAction.OPEN_HUB
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_wifi_audio_title,
            detailRes = R.string.use_case_setup_wifi_audio_desc,
            isReady = readiness.wifiAudioRunning,
            isRequired = false
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_headphones_title,
            detailRes = R.string.use_case_setup_headphones_desc,
            isReady = true,
            isRequired = false
        )
    )

    DockUseCasePreset.WEB_CASTER_REMOTE -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_cast_receiver_title,
            detailRes = R.string.use_case_setup_cast_receiver_desc,
            isReady = readiness.castReceiverRunning,
            isRequired = false,
            actionLabelRes = R.string.use_case_setup_open_hub,
            actionTarget = UseCaseStepAction.OPEN_HUB
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_bt_or_adb_title,
            detailRes = R.string.use_case_setup_bt_or_adb_desc,
            isReady = readiness.bluetoothHostConnected || readiness.adbConnected,
            isRequired = false,
            actionLabelRes = R.string.use_case_setup_open_control,
            actionTarget = UseCaseStepAction.OPEN_CONTROL
        )
    )

    DockUseCasePreset.AMBIENT_CAST_KIOSK -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_ambient_kiosk_title,
            detailRes = R.string.use_case_setup_ambient_kiosk_desc,
            isReady = readiness.castReceiverRunning,
            isRequired = false,
            actionLabelRes = R.string.use_case_setup_open_hub,
            actionTarget = UseCaseStepAction.OPEN_HUB
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_cast_wifi_title,
            detailRes = R.string.use_case_setup_cast_wifi_desc,
            isReady = true,
            isRequired = false
        )
    )

    DockUseCasePreset.SECOND_SCREEN_DESK -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_tablet_adb_title,
            detailRes = R.string.use_case_setup_tablet_adb_desc,
            isReady = readiness.adbConnected,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_link,
            actionTarget = UseCaseStepAction.OPEN_LINK
        ),
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_dev_uhid_title,
            detailRes = R.string.use_case_setup_dev_uhid_desc,
            isReady = readiness.adbConnected,
            isRequired = false
        )
    )

    DockUseCasePreset.WATCH_WRIST_REMOTE -> listOf(
        UseCaseChecklistStep(
            titleRes = R.string.use_case_setup_watch_wear_title,
            detailRes = R.string.use_case_setup_watch_wear_desc,
            isReady = readiness.watchPeerConnected,
            isRequired = true,
            actionLabelRes = R.string.use_case_setup_open_link,
            actionTarget = UseCaseStepAction.OPEN_LINK
        )
    )
}

@Composable
fun UseCaseSetupDialog(
    preset: DockUseCasePreset,
    readiness: UseCaseReadiness,
    onDismiss: () -> Unit,
    onStepAction: (UseCaseStepAction) -> Unit,
    onApplyPreset: () -> Unit
) {
    val isReady = isUseCasePresetReady(preset, readiness)
    val steps = buildUseCaseChecklist(preset, readiness)
    val statusColor = if (isReady) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.tertiary
    }
    val connectedSummary = when (preset) {
        DockUseCasePreset.PC_GAME_HUB -> readiness.sunshineHost.takeIf { it.isNotBlank() }
        DockUseCasePreset.COUCH_PLAY,
        DockUseCasePreset.POCKET_REMOTE,
        DockUseCasePreset.WIRELESS_KEYBOARD,
        DockUseCasePreset.WIRELESS_GAMEPAD,
        DockUseCasePreset.MEDIA_REMOTE ->
            readiness.bluetoothHostName?.takeIf { it.isNotBlank() }
                ?: readiness.adbEndpoint?.takeIf { readiness.adbConnected && it.isNotBlank() }
        DockUseCasePreset.COUCH_LISTEN ->
            if (readiness.wifiAudioRunning) "Wi-Fi Audio"
            else readiness.adbEndpoint?.takeIf { readiness.adbConnected && it.isNotBlank() }
        DockUseCasePreset.PRESENTER_CLICKER,
        DockUseCasePreset.BEDSIDE_TRACKPAD ->
            readiness.bluetoothHostName?.takeIf { it.isNotBlank() }
                ?: readiness.adbEndpoint?.takeIf { readiness.adbConnected && it.isNotBlank() }
        DockUseCasePreset.DESKTOP_HUB ->
            readiness.sunshineHost.takeIf { it.isNotBlank() }
                ?: readiness.adbEndpoint?.takeIf { readiness.adbConnected && it.isNotBlank() }
        DockUseCasePreset.SCREEN_MIRROR,
        DockUseCasePreset.ZERO_SETUP_KVM,
        DockUseCasePreset.SECOND_SCREEN,
        DockUseCasePreset.SECOND_SCREEN_DESK,
        DockUseCasePreset.SILENT_TV,
        DockUseCasePreset.REMOTE_WEBCAM,
        DockUseCasePreset.WIRELESS_MIC ->
            readiness.adbEndpoint?.takeIf { readiness.adbConnected && it.isNotBlank() }
        DockUseCasePreset.QUICK_SHARE ->
            readiness.adbEndpoint?.takeIf { readiness.adbConnected && it.isNotBlank() }
        DockUseCasePreset.MOBILE_DEV_WORKSTATION,
        DockUseCasePreset.PRO_STREAM_STUDIO ->
            readiness.adbEndpoint?.takeIf { readiness.adbConnected && it.isNotBlank() }
        DockUseCasePreset.REMOTE_PC_COMMAND ->
            readiness.rdpHost.takeIf { it.isNotBlank() }
                ?: readiness.sunshineHost.takeIf { it.isNotBlank() }
        DockUseCasePreset.WEB_BRIDGE_STUDIO ->
            if (readiness.webHubRunning) "Web Hub :${readiness.webHubPort}" else null
        DockUseCasePreset.AIR_CINEMA_SUITE ->
            readiness.bluetoothHostName?.takeIf { it.isNotBlank() }
                ?: readiness.adbEndpoint?.takeIf { readiness.adbConnected && it.isNotBlank() }
        DockUseCasePreset.CAST_RECEIVER_TV,
        DockUseCasePreset.AIRPLAY_MEDIA_SPEAKER,
        DockUseCasePreset.WIRELESS_PRESENTATION_HUB,
        DockUseCasePreset.AMBIENT_CAST_KIOSK,
        DockUseCasePreset.DUAL_DEVICE_CINEMA,
        DockUseCasePreset.WEB_CASTER_REMOTE ->
            readiness.castReceiverEndpoint?.takeIf { readiness.castReceiverRunning && it.isNotBlank() }
        DockUseCasePreset.WEB_CASTER,
        DockUseCasePreset.ADB_TV_PUSH ->
            readiness.castReceiverEndpoint?.takeIf { readiness.castReceiverRunning && it.isNotBlank() }
                ?: readiness.adbEndpoint?.takeIf { readiness.adbConnected && it.isNotBlank() }
        DockUseCasePreset.HOME_MEDIA_CASTER ->
            readiness.sunshineHost.takeIf { it.isNotBlank() }
                ?: readiness.castReceiverEndpoint?.takeIf { readiness.castReceiverRunning && it.isNotBlank() }
        DockUseCasePreset.WATCH_WRIST_REMOTE ->
            if (readiness.watchPeerConnected) "Wear OS Watch" else null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .testTag("use_case_setup_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                    ) {
                        Icon(
                            imageVector = preset.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(preset.titleRes),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Text(
                                text = stringResource(
                                    if (isReady) R.string.use_case_setup_ready
                                    else R.string.use_case_setup_needed
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = statusColor,
                                maxLines = 1
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("use_case_setup_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_close)
                        )
                    }
                }

                if (connectedSummary != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.use_case_setup_status_connected, connectedSummary),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Text(
                    text = stringResource(preset.subtitleRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    steps.forEachIndexed { idx, step ->
                        val stepColor = when {
                            step.isReady -> MaterialTheme.colorScheme.secondary
                            step.isRequired -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                if (!step.isReady && step.isRequired) {
                                    stepColor.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("use_case_step_${preset.id}_$idx")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = when {
                                            step.isReady -> Icons.Filled.CheckCircle
                                            step.isRequired -> Icons.Filled.Warning
                                            else -> Icons.Filled.Info
                                        },
                                        contentDescription = null,
                                        tint = stepColor,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(step.titleRes),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = stringResource(step.detailRes),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (step.actionLabelRes != null && step.actionTarget != null && !step.isReady) {
                                    FilledTonalButton(
                                        onClick = {
                                            onDismiss()
                                            onStepAction(step.actionTarget)
                                        },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .align(Alignment.End)
                                            .heightIn(min = 48.dp)
                                            .testTag("use_case_step_action_${preset.id}_$idx")
                                    ) {
                                        Text(
                                            text = stringResource(step.actionLabelRes),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Spacer(Modifier.size(4.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("use_case_setup_cancel_btn")
                    ) {
                        Text(
                            text = stringResource(R.string.action_close),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Button(
                        onClick = {
                            onDismiss()
                            onApplyPreset()
                        },
                        modifier = Modifier
                            .weight(1.25f)
                            .heightIn(min = 48.dp)
                            .testTag("use_case_setup_apply_btn")
                    ) {
                        Text(
                            text = stringResource(
                                if (isReady) R.string.use_case_setup_start_now
                                else R.string.use_case_setup_apply_anyway
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
