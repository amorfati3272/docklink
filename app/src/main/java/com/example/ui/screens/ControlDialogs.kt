package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.DockLinkApplication
import com.example.R
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.DsuServerStatus
import com.example.core.hid.HidControllerProfile
import com.example.core.hid.HidKeyMap
import com.example.core.model.MediaMacroActionType
import com.example.core.model.MediaRemoteMacro
import com.example.core.model.RemoteMode
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.data.DockSettings
import com.example.data.GamepadGenrePreset
import com.example.data.GamepadGeometryLayout
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.ui.components.GamepadCustomizeDialog
import com.example.ui.components.MediaMacrosCustomizeDialog
import com.example.ui.icons.automirrored.filled.Backspace
import com.example.ui.icons.automirrored.filled.KeyboardReturn
import com.example.ui.icons.filled.ContentPaste

@Composable
internal fun ControlScreenDialogs(
    pendingHidProfileSwitch: HidControllerProfile?,
    onDismissHidProfileSwitch: () -> Unit,
    onConfirmHidProfileSwitch: (HidControllerProfile) -> Unit,
    showGamepadCustomize: Boolean,
    onDismissGamepadCustomize: () -> Unit,
    vnc: Boolean,
    bluetooth: Boolean,
    analog: Boolean,
    moonPad: Boolean,
    dock: DockLinkApplication?,
    hidState: BluetoothHidState,
    settings: DockSettings,
    moonlightVPlusConfig: MoonlightVPlusConfig,
    dsuServerStatus: DsuServerStatus,
    activeControllerProfileName: String?,
    onSetGamepadAppearance: (Float, Float, Boolean) -> Unit,
    onSetGamepadVibrationIntensity: (Float) -> Unit,
    onTestGamepadVibration: (Float) -> Unit,
    onSetGamepadStyle: (GamepadStyle) -> Unit,
    onSetGamepadLayoutConfig: (GamepadLayoutMode, GamepadTouchpadVisibility, Boolean) -> Unit,
    onSetGamepadGyro: (Boolean, Float) -> Unit,
    onSetGamepadGyroTarget: (GamepadGyroTarget) -> Unit,
    onSetGamepadAnalogTriggers: (Boolean) -> Unit,
    onSetGamepadDigitalTriggerButtons: (Boolean) -> Unit,
    onSetGamepadReportIntervalMs: (Int) -> Unit,
    onSetGamepadFreeSticks: (Boolean) -> Unit,
    onSetGamepadAbxyHoldLock: (Boolean) -> Unit,
    onSetGamepadStickClickL3R3: (Boolean) -> Unit,
    onSetGamepadDsuServerEnabled: (Boolean) -> Unit,
    onSetGamepadHidProfile: (HidControllerProfile) -> Unit,
    onPromptHidProfileSwitch: (HidControllerProfile) -> Unit,
    onSetGamepadButtonBoxCount: (Int) -> Unit,
    onSetGamepadShowReadouts: (Boolean) -> Unit,
    onAddGamepadMacro: (String, Int, List<Int>, Boolean) -> Unit,
    onRenameGamepadMacro: (String, String) -> Unit,
    onToggleGamepadMacroTurbo: (String) -> Unit,
    onDeleteGamepadMacro: (String) -> Unit,
    onApplyGamepadGenrePreset: (GamepadGenrePreset) -> Unit,
    onSetGamepadGeometryLayout: (GamepadGeometryLayout) -> Unit = {},
    onSaveGamepadSpecialistSubModes: (Int, Boolean, Boolean) -> Unit = { _, _, _ -> },
    onEnterEditLayoutMode: () -> Unit,
    onResetGamepadCustomization: () -> Unit,
    showMediaMacrosDialog: Boolean,
    onDismissMediaMacrosDialog: () -> Unit,
    onAddMediaMacro: (String, MediaMacroActionType, String) -> Unit,
    onUpdateMediaMacro: (MediaRemoteMacro) -> Unit,
    onDeleteMediaMacro: (String) -> Unit,
    onResetMediaMacros: () -> Unit,
    showMediaQuickKeyboard: Boolean,
    onDismissMediaQuickKeyboard: () -> Unit,
    transport: ControlTransport,
    activeRdMode: RemoteMode,
    onHidText: (String) -> Unit,
    onDispatchRemoteDesktopInput: (RemoteMode, String) -> Unit,
    onAdbText: (String) -> Unit,
    onSendKeyWithStickyMods: (Byte, Int) -> Unit
) {
    pendingHidProfileSwitch?.let { targetProfile ->
        AlertDialog(
            onDismissRequest = onDismissHidProfileSwitch,
            title = { Text("Switch Bluetooth HID Profile?") },
            text = {
                Text(
                    "Switching to ${targetProfile.title} while connected to " +
                        "${hidState.connectedHostName ?: "your host"} will briefly disconnect " +
                        "and re-register the Bluetooth HID service."
                )
            },
            confirmButton = {
                Button(
                    onClick = { onConfirmHidProfileSwitch(targetProfile) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Switch Profile")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissHidProfileSwitch,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showGamepadCustomize && !vnc) {
        GamepadCustomizeDialog(
            bluetoothOptions = bluetooth,
            analogOptions = analog && (!moonPad || moonlightVPlusConfig.controllerSpoof.analogTriggers),
            controller = dock?.bluetoothHidController,
            controllerState = hidState,
            initialScale = settings.gamepadScale,
            initialOpacity = settings.gamepadOpacity,
            initialHaptics = settings.gamepadHapticsEnabled,
            initialVibrationIntensity = settings.gamepadVibrationIntensity,
            initialStyle = settings.gamepadStyle,
            initialLayoutMode = settings.gamepadLayoutMode,
            initialTouchpadVisibility = settings.gamepadTouchpadVisibility,
            initialShowL3R3 = settings.gamepadShowL3R3,
            initialGyroEnabled = settings.gamepadGyroEnabled,
            initialGyroSensitivity = settings.gamepadGyroSensitivity,
            initialGyroTarget = settings.gamepadGyroTarget,
            initialAnalogTriggers = settings.gamepadAnalogTriggersEnabled,
            initialDigitalTriggerButtons = settings.gamepadDigitalTriggerButtonsEnabled,
            initialReportIntervalMs = settings.gamepadReportIntervalMs,
            initialFreeSticks = settings.gamepadFreeSticksEnabled,
            initialAbxyHoldLock = settings.gamepadAbxyHoldLockEnabled,
            initialStickClickL3R3 = settings.gamepadStickClickL3R3Enabled,
            initialDsuServerEnabled = settings.gamepadDsuServerEnabled,
            initialHidProfile = settings.gamepadHidProfile,
            initialButtonBoxCount = settings.gamepadButtonBoxCount,
            initialGeometryLayout = settings.gamepadGeometryLayout,
            initialActivePreset = settings.gamepadActivePreset,
            initialTapDeckLanes = settings.gamepadButtonBoxTapLanes,
            initialWheelThreePedal = settings.gamepadWheelThreePedal,
            initialFlightHotas = settings.gamepadFlightHotas,
            dsuServerStatus = dsuServerStatus,
            initialShowReadouts = settings.gamepadShowReadouts,
            activeDeviceProfileName = activeControllerProfileName,
            macros = settings.gamepadMacros,
            onSaveAppearance = onSetGamepadAppearance,
            onSaveVibrationIntensity = onSetGamepadVibrationIntensity,
            onTestVibration = onTestGamepadVibration,
            onSaveStyle = onSetGamepadStyle,
            onSaveLayoutConfig = onSetGamepadLayoutConfig,
            onSaveGyro = onSetGamepadGyro,
            onSaveGyroTarget = onSetGamepadGyroTarget,
            onSaveAnalogTriggers = onSetGamepadAnalogTriggers,
            onSaveDigitalTriggerButtons = onSetGamepadDigitalTriggerButtons,
            onSaveReportIntervalMs = onSetGamepadReportIntervalMs,
            onSaveFreeSticks = onSetGamepadFreeSticks,
            onSaveAbxyHoldLock = onSetGamepadAbxyHoldLock,
            onSaveStickClickL3R3 = onSetGamepadStickClickL3R3,
            onSaveDsuServerEnabled = onSetGamepadDsuServerEnabled,
            onSaveHidProfile = { nextProfile ->
                if (hidState.connectedHostName != null && nextProfile != settings.gamepadHidProfile) {
                    onPromptHidProfileSwitch(nextProfile)
                } else {
                    onSetGamepadHidProfile(nextProfile)
                }
            },
            onSaveButtonBoxCount = onSetGamepadButtonBoxCount,
            onSaveShowReadouts = onSetGamepadShowReadouts,
            onAddMacro = onAddGamepadMacro,
            onRenameMacro = onRenameGamepadMacro,
            onToggleMacroTurbo = onToggleGamepadMacroTurbo,
            onDeleteMacro = onDeleteGamepadMacro,
            onApplyGenrePreset = onApplyGamepadGenrePreset,
            onSelectGeometryLayout = onSetGamepadGeometryLayout,
            onSaveSpecialistSubModes = onSaveGamepadSpecialistSubModes,
            onEnterEditLayoutMode = onEnterEditLayoutMode,
            onResetAll = onResetGamepadCustomization,
            onDismiss = onDismissGamepadCustomize
        )
    }

    if (showMediaMacrosDialog) {
        MediaMacrosCustomizeDialog(
            macros = settings.mediaMacros,
            isBluetoothHid = transport == ControlTransport.BLUETOOTH_HID || transport == ControlTransport.REMOTE_DESKTOP,
            onAddMacro = onAddMediaMacro,
            onUpdateMacro = { id, label, actionType, payload ->
                onUpdateMediaMacro(MediaRemoteMacro(id = id, label = label, actionType = actionType, payload = payload))
            },
            onDeleteMacro = onDeleteMediaMacro,
            onResetDefaults = onResetMediaMacros,
            onDismiss = onDismissMediaMacrosDialog
        )
    }

    if (showMediaQuickKeyboard) {
        val clipboard = LocalClipboardManager.current
        var quickText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = onDismissMediaQuickKeyboard,
            title = {
                Text(
                    text = stringResource(R.string.media_quick_type_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = quickText,
                        onValueChange = { quickText = it },
                        placeholder = { Text(stringResource(R.string.media_quick_type_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("media_quick_type_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val clip = clipboard.getText()?.text.orEmpty()
                                if (clip.isNotEmpty()) {
                                    when (transport) {
                                        ControlTransport.BLUETOOTH_HID -> onHidText(clip)
                                        ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Text: $clip")
                                        ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> onAdbText(clip)
                                    }
                                    onDismissMediaQuickKeyboard()
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("media_quick_type_paste_btn")
                        ) {
                            Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Paste", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = { onSendKeyWithStickyMods(HidKeyMap.KEY_BACKSPACE, 67) },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(0.8f)
                                .heightIn(min = 48.dp)
                                .testTag("media_quick_type_bksp_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Backspace",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = { onSendKeyWithStickyMods(HidKeyMap.KEY_ENTER, 66) },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(0.8f)
                                .heightIn(min = 48.dp)
                                .testTag("media_quick_type_enter_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardReturn,
                                contentDescription = "Enter",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (quickText.isNotEmpty()) {
                            when (transport) {
                                ControlTransport.BLUETOOTH_HID -> onHidText(quickText)
                                ControlTransport.REMOTE_DESKTOP -> onDispatchRemoteDesktopInput(activeRdMode, "Text: $quickText")
                                ControlTransport.SCRCPY, ControlTransport.SHARE_INPUT, ControlTransport.ALL -> onAdbText(quickText)
                            }
                            quickText = ""
                        }
                        onDismissMediaQuickKeyboard()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("media_quick_type_send_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Send")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissMediaQuickKeyboard,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }
}
