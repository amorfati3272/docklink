package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.DsuServerStatus
import com.example.core.hid.HidControllerProfile
import com.example.core.model.GamepadComboMacro
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.ui.theme.MonoTextStyle

private data class MacroButtonOption(
    val label: String,
    val hidBit: Int,
    val adbKey: Int
)

private val MACRO_BUTTON_OPTIONS = listOf(
    MacroButtonOption("A", BluetoothHidController.GAMEPAD_BTN_A, 96),
    MacroButtonOption("B", BluetoothHidController.GAMEPAD_BTN_B, 97),
    MacroButtonOption("X", BluetoothHidController.GAMEPAD_BTN_X, 99),
    MacroButtonOption("Y", BluetoothHidController.GAMEPAD_BTN_Y, 100),
    MacroButtonOption("L1", BluetoothHidController.GAMEPAD_BTN_L1, 102),
    MacroButtonOption("R1", BluetoothHidController.GAMEPAD_BTN_R1, 103),
    MacroButtonOption("L2", BluetoothHidController.GAMEPAD_BTN_L2, 104),
    MacroButtonOption("R2", BluetoothHidController.GAMEPAD_BTN_R2, 105),
    MacroButtonOption("L3", BluetoothHidController.GAMEPAD_BTN_L3, 106),
    MacroButtonOption("R3", BluetoothHidController.GAMEPAD_BTN_R3, 107),
    MacroButtonOption("SEL", BluetoothHidController.GAMEPAD_BTN_SELECT, 109),
    MacroButtonOption("STA", BluetoothHidController.GAMEPAD_BTN_START, 108)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GamepadCustomizeDialog(
    initialScale: Float,
    initialOpacity: Float,
    initialHaptics: Boolean,
    initialVibrationIntensity: Float = 0.75f,
    initialStyle: GamepadStyle = GamepadStyle.XBOX,
    initialLayoutMode: GamepadLayoutMode = GamepadLayoutMode.AUTO,
    initialTouchpadVisibility: GamepadTouchpadVisibility = GamepadTouchpadVisibility.AUTO,
    initialShowL3R3: Boolean = true,
    initialGyroEnabled: Boolean = false,
    initialGyroSensitivity: Float = 1.6f,
    initialGyroTarget: GamepadGyroTarget = GamepadGyroTarget.RIGHT_STICK,
    initialAnalogTriggers: Boolean = false,
    initialDigitalTriggerButtons: Boolean = true,
    initialReportIntervalMs: Int = 8,
    initialFreeSticks: Boolean = false,
    initialAbxyHoldLock: Boolean = false,
    initialStickClickL3R3: Boolean = false,
    initialDsuServerEnabled: Boolean = false,
    initialHidProfile: HidControllerProfile = HidControllerProfile.WINDOWS_DINPUT,
    initialButtonBoxCount: Int = 32,
    dsuServerStatus: DsuServerStatus = DsuServerStatus(),
    initialShowReadouts: Boolean = true,
    activeDeviceProfileName: String? = null,
    macros: List<GamepadComboMacro>,
    onSaveAppearance: (scale: Float, opacity: Float, haptics: Boolean) -> Unit,
    onSaveVibrationIntensity: (Float) -> Unit = {},
    onTestVibration: (Float) -> Unit = {},
    onSaveStyle: (GamepadStyle) -> Unit = {},
    onSaveLayoutConfig: (GamepadLayoutMode, GamepadTouchpadVisibility, Boolean) -> Unit = { _, _, _ -> },
    onSaveGyro: (enabled: Boolean, sensitivity: Float) -> Unit = { _, _ -> },
    onSaveGyroTarget: (GamepadGyroTarget) -> Unit = {},
    onSaveAnalogTriggers: (Boolean) -> Unit = {},
    onSaveDigitalTriggerButtons: (Boolean) -> Unit = {},
    onSaveReportIntervalMs: (Int) -> Unit = {},
    onSaveFreeSticks: (Boolean) -> Unit = {},
    onSaveAbxyHoldLock: (Boolean) -> Unit = {},
    onSaveStickClickL3R3: (Boolean) -> Unit = {},
    onSaveDsuServerEnabled: (Boolean) -> Unit = {},
    onSaveHidProfile: (HidControllerProfile) -> Unit = {},
    onSaveButtonBoxCount: (Int) -> Unit = {},
    onSaveShowReadouts: (Boolean) -> Unit = {},
    onAddMacro: (label: String, mask: Int, adbKeys: List<Int>, turbo: Boolean) -> Unit,
    onToggleMacroTurbo: (String) -> Unit = {},
    onRenameMacro: (id: String, newLabel: String) -> Unit = { _, _ -> },
    onDeleteMacro: (String) -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var scale by remember(initialScale) { mutableFloatStateOf(initialScale) }
    var opacity by remember(initialOpacity) { mutableFloatStateOf(initialOpacity) }
    var haptics by remember(initialHaptics) { mutableStateOf(initialHaptics) }
    var vibrationIntensity by remember(initialVibrationIntensity) { mutableFloatStateOf(initialVibrationIntensity) }
    var selectedStyle by remember(initialStyle) { mutableStateOf(initialStyle) }
    var layoutMode by remember(initialLayoutMode) { mutableStateOf(initialLayoutMode) }
    var touchpadVisibility by remember(initialTouchpadVisibility) { mutableStateOf(initialTouchpadVisibility) }
    var showL3R3 by remember(initialShowL3R3) { mutableStateOf(initialShowL3R3) }
    var gyroEnabled by remember(initialGyroEnabled) { mutableStateOf(initialGyroEnabled) }
    var gyroSensitivity by remember(initialGyroSensitivity) { mutableFloatStateOf(initialGyroSensitivity) }
    var gyroTarget by remember(initialGyroTarget) { mutableStateOf(initialGyroTarget) }
    var analogTriggers by remember(initialAnalogTriggers) { mutableStateOf(initialAnalogTriggers) }
    var digitalTriggerButtons by remember(initialDigitalTriggerButtons) { mutableStateOf(initialDigitalTriggerButtons) }
    var reportIntervalMs by remember(initialReportIntervalMs) { mutableIntStateOf(initialReportIntervalMs) }
    var freeSticks by remember(initialFreeSticks) { mutableStateOf(initialFreeSticks) }
    var abxyHoldLock by remember(initialAbxyHoldLock) { mutableStateOf(initialAbxyHoldLock) }
    var stickClickL3R3 by remember(initialStickClickL3R3) { mutableStateOf(initialStickClickL3R3) }
    var dsuServerEnabled by remember(initialDsuServerEnabled) { mutableStateOf(initialDsuServerEnabled) }
    var selectedHidProfile by remember(initialHidProfile) { mutableStateOf(initialHidProfile) }
    var buttonBoxCount by remember(initialButtonBoxCount) { mutableIntStateOf(initialButtonBoxCount) }
    var copiedEndpoint by remember { mutableStateOf(false) }
    var showReadouts by remember(initialShowReadouts) { mutableStateOf(initialShowReadouts) }
    var macroLabel by remember { mutableStateOf("") }
    var macroMask by remember { mutableIntStateOf(0) }
    var macroTurbo by remember { mutableStateOf(false) }
    var renamingMacro by remember { mutableStateOf<GamepadComboMacro?>(null) }

    renamingMacro?.let { targetMacro ->
        var draftName by remember(targetMacro.id) { mutableStateOf(targetMacro.label) }
        AlertDialog(
            onDismissRequest = { renamingMacro = null },
            title = { Text(stringResource(R.string.media_macros_edit_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = targetMacro.buttonLabels(),
                        style = MonoTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it.take(16) },
                        label = { Text(stringResource(R.string.gamepad_macro_label_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rename_gamepad_macro_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = draftName.trim()
                        if (clean.isNotBlank()) {
                            onRenameMacro(targetMacro.id, clean)
                            renamingMacro = null
                        }
                    },
                    enabled = draftName.trim().isNotBlank(),
                    modifier = Modifier.testTag("confirm_rename_gamepad_macro_btn")
                ) {
                    Text(stringResource(R.string.shortcut_save_changes))
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingMacro = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.gamepad_customize_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!activeDeviceProfileName.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.profiles_auto_saving_for, activeDeviceProfileName),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // HID Controller Profiles (replaces Ergonomic Presets)
                Text(
                    text = stringResource(R.string.gamepad_hid_profiles_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HidControllerProfile.entries.forEach { profile ->
                        val isSelected = selectedHidProfile == profile
                        Surface(
                            onClick = {
                                selectedHidProfile = profile
                                if (profile == HidControllerProfile.ADVANCED_GAMEPAD) {
                                    analogTriggers = true
                                }
                            },
                            shape = MaterialTheme.shapes.medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("gamepad_hid_profile_${profile.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = profile.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    Text(
                                        text = profile.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                if (isSelected) {
                                    Text(
                                        text = "ACTIVE",
                                        style = MonoTextStyle,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
                if (selectedHidProfile == HidControllerProfile.BUTTON_BOX) {
                    Text(
                        text = stringResource(R.string.gamepad_button_box_count_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HidControllerProfile.ALLOWED_BUTTON_BOX_COUNTS.forEach { count ->
                            FilterChip(
                                selected = buttonBoxCount == count,
                                onClick = { buttonBoxCount = count },
                                label = {
                                    Text(
                                        text = stringResource(R.string.gamepad_button_box_count_label, count),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("gamepad_button_box_count_$count")
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.gamepad_hid_profiles_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = stringResource(R.string.gamepad_layout_style_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GamepadStyle.entries.forEach { style ->
                        FilterChip(
                            selected = selectedStyle == style,
                            onClick = { selectedStyle = style },
                            label = { Text(style.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("gamepad_style_${style.id}")
                        )
                    }
                }
                Text(
                    text = "${selectedStyle.topLabel}/${selectedStyle.leftLabel}/${selectedStyle.rightLabel}/${selectedStyle.bottomLabel}  •  ${selectedStyle.l2Label}/${selectedStyle.l1Label}  ${selectedStyle.r1Label}/${selectedStyle.r2Label}  •  ${selectedStyle.selectLabel}/${selectedStyle.startLabel}",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Configure Layout section (physical stick/D-pad arrangement, touchpad bar, L3/R3)
                Text(
                    text = stringResource(R.string.gamepad_config_layout_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GamepadLayoutMode.entries.forEach { mode ->
                        FilterChip(
                            selected = layoutMode == mode,
                            onClick = { layoutMode = mode },
                            label = { Text(mode.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("gamepad_layout_mode_${mode.id}")
                        )
                    }
                }
                Text(
                    text = layoutMode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = stringResource(R.string.gamepad_touchpad_vis_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GamepadTouchpadVisibility.entries.forEach { vis ->
                        FilterChip(
                            selected = touchpadVisibility == vis,
                            onClick = { touchpadVisibility = vis },
                            label = { Text(vis.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("gamepad_touchpad_vis_${vis.id}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.gamepad_show_l3r3_title),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = stringResource(R.string.gamepad_show_l3r3_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = showL3R3,
                        onCheckedChange = { showL3R3 = it },
                        modifier = Modifier.testTag("gamepad_show_l3r3_switch")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.gamepad_gyro_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.gamepad_gyro_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = gyroEnabled,
                        onCheckedChange = { gyroEnabled = it },
                        modifier = Modifier.testTag("gamepad_gyro_switch")
                    )
                }
                Text(
                    text = stringResource(R.string.gamepad_gyro_sensitivity_label, "%.1f".format(gyroSensitivity)),
                    style = MonoTextStyle,
                    color = if (gyroEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = gyroSensitivity,
                    onValueChange = { gyroSensitivity = it },
                    valueRange = 0.5f..3.5f,
                    enabled = gyroEnabled,
                    modifier = Modifier.testTag("gamepad_gyro_sensitivity_slider")
                )

                // Independent Gyro Output Target (Right Stick vs Advanced Slider/Dial Axes)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.gamepad_gyro_target_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = gyroTarget == GamepadGyroTarget.RIGHT_STICK,
                            onClick = { gyroTarget = GamepadGyroTarget.RIGHT_STICK },
                            label = { Text(stringResource(R.string.gamepad_gyro_target_right_stick), maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("gamepad_gyro_target_right_stick")
                        )
                        FilterChip(
                            selected = gyroTarget == GamepadGyroTarget.ADVANCED_AXES,
                            onClick = { gyroTarget = GamepadGyroTarget.ADVANCED_AXES },
                            label = { Text(stringResource(R.string.gamepad_gyro_target_advanced_axes), maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("gamepad_gyro_target_advanced_axes")
                        )
                    }
                    if (gyroTarget == GamepadGyroTarget.ADVANCED_AXES) {
                        Text(
                            text = stringResource(R.string.gamepad_gyro_target_advanced_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Analog Trigger Sliders (UI & analog axis control)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                R.string.gamepad_analog_triggers_title,
                                selectedStyle.l2Label,
                                selectedStyle.r2Label
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(
                                R.string.gamepad_analog_triggers_desc,
                                selectedStyle.l2Label,
                                selectedStyle.r2Label
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = analogTriggers,
                        onCheckedChange = { analogTriggers = it },
                        modifier = Modifier.testTag("gamepad_analog_triggers_switch")
                    )
                }

                // Separate Digital Trigger Buttons Configuration
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                R.string.gamepad_digital_triggers_title,
                                selectedStyle.l2Label,
                                selectedStyle.r2Label
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.gamepad_digital_triggers_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = digitalTriggerButtons,
                        onCheckedChange = { digitalTriggerButtons = it },
                        modifier = Modifier.testTag("gamepad_digital_triggers_switch")
                    )
                }

                if (analogTriggers) {
                    Text(
                        text = stringResource(R.string.gamepad_bt_trigger_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Configurable HID Transmission Interval (4 / 8 / 16 ms)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.gamepad_report_interval_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.gamepad_report_interval_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            4 to R.string.gamepad_report_interval_4ms,
                            8 to R.string.gamepad_report_interval_8ms,
                            16 to R.string.gamepad_report_interval_16ms
                        ).forEach { (ms, labelRes) ->
                            FilterChip(
                                selected = reportIntervalMs == ms,
                                onClick = { reportIntervalMs = ms },
                                label = { Text(stringResource(labelRes), maxLines = 1, softWrap = false) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("gamepad_report_interval_${ms}ms")
                            )
                        }
                    }
                }

                // Real 6-Axis IMU over Wi-Fi UDP (Cemuhook / DSU v1001)
                Surface(
                    color = if (dsuServerStatus.isRunning) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(
                        1.dp,
                        if (dsuServerStatus.isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Sensors,
                                    contentDescription = null,
                                    tint = if (dsuServerStatus.isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.gamepad_dsu_server_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = stringResource(R.string.gamepad_dsu_server_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = dsuServerEnabled,
                                onCheckedChange = { enabled ->
                                    dsuServerEnabled = enabled
                                    onSaveDsuServerEnabled(enabled)
                                },
                                modifier = Modifier.testTag("gamepad_dsu_server_switch")
                            )
                        }
                        val endpointText = "${dsuServerStatus.localIp.ifBlank { "127.0.0.1" }}:${dsuServerStatus.port}"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    !dsuServerStatus.hasGyroscope && !dsuServerStatus.hasAccelerometer ->
                                        stringResource(R.string.gamepad_dsu_no_imu)
                                    dsuServerStatus.isRunning ->
                                        stringResource(
                                            R.string.gamepad_dsu_status_running,
                                            dsuServerStatus.localIp.ifBlank { "127.0.0.1" },
                                            dsuServerStatus.port,
                                            dsuServerStatus.connectedClients
                                        )
                                    else -> stringResource(R.string.gamepad_dsu_status_stopped)
                                },
                                style = MonoTextStyle,
                                color = if (dsuServerStatus.isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            if (dsuServerStatus.isRunning) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(endpointText))
                                        copiedEndpoint = true
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("gamepad_dsu_copy_ip_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = stringResource(R.string.gamepad_dsu_copy_ip),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (copiedEndpoint) "Copied" else stringResource(R.string.gamepad_dsu_copy_ip),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.gamepad_stick_mode_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(
                            if (freeSticks) R.string.gamepad_stick_mode_free_desc else R.string.gamepad_stick_mode_fixed_desc
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !freeSticks,
                            onClick = { freeSticks = false },
                            label = { Text(stringResource(R.string.gamepad_stick_fixed), maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("gamepad_stick_mode_fixed")
                        )
                        FilterChip(
                            selected = freeSticks,
                            onClick = { freeSticks = true },
                            label = { Text(stringResource(R.string.gamepad_stick_free), maxLines = 1, softWrap = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("gamepad_stick_mode_free")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.gamepad_abxy_lock_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.gamepad_abxy_lock_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = abxyHoldLock,
                        onCheckedChange = { abxyHoldLock = it },
                        modifier = Modifier.testTag("gamepad_abxy_hold_lock_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.gamepad_stick_click_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.gamepad_stick_click_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = stickClickL3R3,
                        onCheckedChange = { stickClickL3R3 = it },
                        modifier = Modifier.testTag("gamepad_stick_click_l3r3_switch")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = stringResource(R.string.gamepad_scale_label, (scale * 100).toInt()),
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.primary
                )
                Slider(
                    value = scale,
                    onValueChange = { scale = it },
                    valueRange = 0.8f..1.25f,
                    modifier = Modifier.testTag("gamepad_scale_slider")
                )

                Text(
                    text = stringResource(R.string.gamepad_opacity_label, (opacity * 100).toInt()),
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.primary
                )
                Slider(
                    value = opacity,
                    onValueChange = { opacity = it },
                    valueRange = 0.4f..1.0f,
                    modifier = Modifier.testTag("gamepad_opacity_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.gamepad_vibration_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            stringResource(R.string.gamepad_vibration_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = haptics,
                        onCheckedChange = { haptics = it },
                        modifier = Modifier.testTag("gamepad_haptics_switch")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.gamepad_vibration_intensity_label, (vibrationIntensity * 100).toInt()),
                        style = MonoTextStyle,
                        color = if (haptics) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { onTestVibration(vibrationIntensity) },
                        enabled = haptics,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("gamepad_vibration_test_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Vibration,
                            contentDescription = stringResource(R.string.gamepad_vibration_test),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.gamepad_vibration_test), maxLines = 1, softWrap = false)
                    }
                }
                Slider(
                    value = vibrationIntensity,
                    onValueChange = { vibrationIntensity = it },
                    valueRange = 0.2f..1.0f,
                    enabled = haptics,
                    modifier = Modifier.testTag("gamepad_vibration_intensity_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.gamepad_hide_readouts_title), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            stringResource(R.string.gamepad_hide_readouts_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = !showReadouts,
                        onCheckedChange = { showReadouts = !it },
                        modifier = Modifier.testTag("gamepad_hide_readouts_switch")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = stringResource(R.string.gamepad_macros_title, macros.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (macros.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        macros.forEach { macro ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(macro.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                            if (macro.turbo) {
                                                Text(
                                                    text = stringResource(R.string.gamepad_macro_turbo_badge),
                                                    style = MonoTextStyle,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.tertiary
                                                )
                                            }
                                        }
                                        Text(macro.buttonLabels(), style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { onToggleMacroTurbo(macro.id) },
                                            modifier = Modifier.testTag("toggle_turbo_macro_${macro.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Bolt,
                                                contentDescription = "Toggle turbo for ${macro.label}",
                                                tint = if (macro.turbo) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { renamingMacro = macro },
                                            modifier = Modifier.testTag("rename_macro_${macro.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "Rename macro ${macro.label}",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteMacro(macro.id) },
                                            modifier = Modifier.testTag("delete_macro_${macro.id}")
                                        ) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete macro ${macro.label}", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.gamepad_macros_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.gamepad_add_macro_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = macroLabel,
                    onValueChange = { macroLabel = it.take(14) },
                    label = { Text(stringResource(R.string.gamepad_macro_label_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_macro_label_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MACRO_BUTTON_OPTIONS.forEach { opt ->
                        val selected = (macroMask and opt.hidBit) != 0
                        FilterChip(
                            selected = selected,
                            onClick = {
                                macroMask = if (selected) macroMask and opt.hidBit.inv() else macroMask or opt.hidBit
                            },
                            label = { Text(opt.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("macro_pick_${opt.label.lowercase()}")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.gamepad_macro_turbo_title), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            stringResource(R.string.gamepad_macro_turbo_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = macroTurbo,
                        onCheckedChange = { macroTurbo = it },
                        modifier = Modifier.testTag("new_macro_turbo_switch")
                    )
                }
                Button(
                    onClick = {
                        val keys = MACRO_BUTTON_OPTIONS.filter { (macroMask and it.hidBit) != 0 }.map { it.adbKey }
                        val resolvedLabel = macroLabel.trim().ifBlank {
                            MACRO_BUTTON_OPTIONS.filter { (macroMask and it.hidBit) != 0 }.joinToString("+") { it.label }
                        }
                        if (macroMask != 0 && resolvedLabel.isNotBlank()) {
                            onAddMacro(resolvedLabel, macroMask, keys, macroTurbo)
                            macroLabel = ""
                            macroMask = 0
                            macroTurbo = false
                        }
                    },
                    enabled = macroMask != 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("add_macro_confirm_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" ${stringResource(R.string.gamepad_save_macro_button)}")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveAppearance(scale, opacity, haptics)
                    onSaveVibrationIntensity(vibrationIntensity)
                    onSaveStyle(selectedStyle)
                    onSaveLayoutConfig(layoutMode, touchpadVisibility, showL3R3)
                    onSaveGyro(gyroEnabled, gyroSensitivity)
                    onSaveGyroTarget(gyroTarget)
                    onSaveAnalogTriggers(analogTriggers)
                    onSaveDigitalTriggerButtons(digitalTriggerButtons)
                    onSaveReportIntervalMs(reportIntervalMs)
                    onSaveFreeSticks(freeSticks)
                    onSaveAbxyHoldLock(abxyHoldLock)
                    onSaveStickClickL3R3(stickClickL3R3)
                    onSaveDsuServerEnabled(dsuServerEnabled)
                    onSaveButtonBoxCount(buttonBoxCount)
                    onSaveHidProfile(selectedHidProfile)
                    onSaveShowReadouts(showReadouts)
                    onDismiss()
                },
                modifier = Modifier.testTag("gamepad_customize_save_button")
            ) {
                Text(stringResource(R.string.gamepad_save_layout_button))
            }
        },
        dismissButton = {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                TextButton(
                    onClick = {
                        onResetAll()
                        scale = 1.0f
                        opacity = 1.0f
                        haptics = true
                        vibrationIntensity = 0.75f
                        selectedStyle = GamepadStyle.XBOX
                        layoutMode = GamepadLayoutMode.AUTO
                        touchpadVisibility = GamepadTouchpadVisibility.AUTO
                        showL3R3 = true
                        gyroEnabled = false
                        gyroSensitivity = 1.6f
                        gyroTarget = GamepadGyroTarget.RIGHT_STICK
                        analogTriggers = false
                        digitalTriggerButtons = true
                        reportIntervalMs = 8
                        freeSticks = false
                        abxyHoldLock = false
                        stickClickL3R3 = false
                        dsuServerEnabled = false
                        selectedHidProfile = HidControllerProfile.WINDOWS_DINPUT
                        buttonBoxCount = 32
                        showReadouts = true
                    },
                    modifier = Modifier.testTag("gamepad_customize_reset_button")
                ) {
                    Text(stringResource(R.string.action_reset))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    )
}
