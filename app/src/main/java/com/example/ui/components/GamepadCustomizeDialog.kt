package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.DsuServerStatus
import com.example.core.hid.HidControllerProfile
import com.example.core.model.GamepadComboMacro
import com.example.data.GamepadGenrePreset
import com.example.data.GamepadGeometryLayout
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadLayoutFamily
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.ui.icons.filled.Bolt
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.Sensors
import com.example.ui.icons.filled.Vibration
import com.example.ui.theme.MonoTextStyle

private enum class GamepadTuneSection(val id: String, val label: String) {
    LAYOUT("layout", "Layout"),
    MACROS("macros", "Macros")
}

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

private fun HidControllerProfile.isSpecialistStageProfile(): Boolean =
    this == HidControllerProfile.RACING_WHEEL ||
        this == HidControllerProfile.FLIGHT_STICK ||
        this == HidControllerProfile.MOTION_CONTROLLER ||
        this == HidControllerProfile.BUTTON_BOX

private fun HidControllerProfile.isLayoutTierHidProfile(): Boolean =
    isSpecialistStageProfile() || this == HidControllerProfile.ADVANCED_GAMEPAD

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GamepadCustomizeDialog(
    bluetoothOptions: Boolean = true,
    analogOptions: Boolean = true,
    controller: com.example.core.hid.BluetoothHidController? = null,
    controllerState: com.example.core.hid.BluetoothHidState? = null,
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
    initialGeometryLayout: GamepadGeometryLayout = GamepadGeometryLayout.STANDARD,
    initialActivePreset: GamepadGenrePreset = GamepadGenrePreset.BALANCED,
    initialTapDeckLanes: Int = 0,
    initialWheelThreePedal: Boolean = true,
    initialFlightHotas: Boolean = true,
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
    onApplyGenrePreset: (GamepadGenrePreset) -> Unit = {},
    onSelectGeometryLayout: (GamepadGeometryLayout) -> Unit = {},
    onSaveSpecialistSubModes: (tapLanes: Int, wheelThreePedal: Boolean, flightHotas: Boolean) -> Unit = { _, _, _ -> },
    onEnterEditLayoutMode: () -> Unit = {},
    onResetAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val resetContext = androidx.compose.ui.platform.LocalContext.current
    var tune by remember(controllerState?.tuning) { mutableStateOf(controllerState?.tuning ?: com.example.core.hid.PadTuning()) }
    var activeSection by remember { mutableStateOf(GamepadTuneSection.LAYOUT) }
    var scale by remember(initialScale) { mutableFloatStateOf(initialScale) }
    var opacity by remember(initialOpacity) { mutableFloatStateOf(initialOpacity) }
    var haptics by remember(initialHaptics) { mutableStateOf(initialHaptics) }
    var vibrationIntensity by remember(initialVibrationIntensity) { mutableFloatStateOf(initialVibrationIntensity) }
    var showL3R3 by remember(initialShowL3R3) { mutableStateOf(initialShowL3R3) }
    var effectiveLayoutMode by remember(initialLayoutMode) { mutableStateOf(initialLayoutMode) }
    var effectiveTouchpadVisibility by remember(initialTouchpadVisibility) { mutableStateOf(initialTouchpadVisibility) }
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
    var baseHostMapping by remember(initialHidProfile) {
        mutableStateOf(
            if (initialHidProfile == HidControllerProfile.ANDROID_GAMEPAD) {
                HidControllerProfile.ANDROID_GAMEPAD
            } else {
                HidControllerProfile.WINDOWS_DINPUT
            }
        )
    }
    var selectedGeometry by remember(initialGeometryLayout) { mutableStateOf(initialGeometryLayout) }
    var activePreset by remember(initialActivePreset) { mutableStateOf(initialActivePreset) }
    var buttonBoxCount by remember(initialButtonBoxCount) { mutableIntStateOf(initialButtonBoxCount) }
    var tapDeckLanes by remember(initialTapDeckLanes) { mutableIntStateOf(initialTapDeckLanes) }
    var wheelThreePedal by remember(initialWheelThreePedal) { mutableStateOf(initialWheelThreePedal) }
    var flightHotas by remember(initialFlightHotas) { mutableStateOf(initialFlightHotas) }
    var activeFamily by remember(initialHidProfile, initialGeometryLayout) {
        mutableStateOf(
            when (initialHidProfile) {
                HidControllerProfile.BUTTON_BOX -> GamepadLayoutFamily.BUTTON_BOX
                HidControllerProfile.RACING_WHEEL -> GamepadLayoutFamily.RACING_WHEEL
                HidControllerProfile.FLIGHT_STICK -> GamepadLayoutFamily.FLIGHT_STICK
                HidControllerProfile.MOTION_CONTROLLER -> GamepadLayoutFamily.MOTION
                HidControllerProfile.ADVANCED_GAMEPAD -> GamepadLayoutFamily.STANDARD
                else -> initialGeometryLayout.family
            }
        )
    }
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.gamepad_customize_title),
                    style = MaterialTheme.typography.titleLarge
                )
                if (!activeDeviceProfileName.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.profiles_auto_saving_for, activeDeviceProfileName),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                // Compact 2-tab switcher: merged Layout (Layout + Input + Look) and separate Macros
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        GamepadTuneSection.entries.forEach { section ->
                            val selected = activeSection == section
                            Surface(
                                onClick = { activeSection = section },
                                shape = RoundedCornerShape(9.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("gamepad_tune_tab_${section.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                    Text(
                                        text = if (section == GamepadTuneSection.MACROS && macros.isNotEmpty()) {
                                            "${section.label} (${macros.size})"
                                        } else {
                                            section.label
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (activeSection) {
                    GamepadTuneSection.LAYOUT -> {
                        // 1. Layouts — Family chips -> contextual sub-options (matching Button Box pattern)
                        Text(
                            text = stringResource(R.string.gamepad_layouts_section_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        val isHidLayoutActive = bluetoothOptions && selectedHidProfile.isLayoutTierHidProfile()
                        val families = remember(bluetoothOptions) {
                            GamepadLayoutFamily.entries.filter { bluetoothOptions || !it.requiresBluetoothHid }
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            families.forEach { family ->
                                val isSelected = activeFamily == family
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        activeFamily = family
                                        when (family) {
                                            GamepadLayoutFamily.BUTTON_BOX -> selectedHidProfile = HidControllerProfile.BUTTON_BOX
                                            GamepadLayoutFamily.RACING_WHEEL -> selectedHidProfile = HidControllerProfile.RACING_WHEEL
                                            GamepadLayoutFamily.FLIGHT_STICK -> selectedHidProfile = HidControllerProfile.FLIGHT_STICK
                                            GamepadLayoutFamily.MOTION -> selectedHidProfile = HidControllerProfile.MOTION_CONTROLLER
                                            else -> {
                                                if (selectedHidProfile.isSpecialistStageProfile()) {
                                                    selectedHidProfile = baseHostMapping
                                                }
                                                val familyOptions = GamepadGeometryLayout.forFamily(family)
                                                if (selectedGeometry !in familyOptions) {
                                                    val first = familyOptions.first()
                                                    selectedGeometry = first
                                                    if (first == GamepadGeometryLayout.STEAM_DECK) {
                                                        effectiveLayoutMode = GamepadLayoutMode.ASYMMETRIC
                                                        effectiveTouchpadVisibility = GamepadTouchpadVisibility.ALWAYS
                                                        analogTriggers = true
                                                    }
                                                    onSelectGeometryLayout(first)
                                                }
                                            }
                                        }
                                    },
                                    label = { Text(family.label, maxLines = 1, softWrap = false) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("gamepad_layout_family_${family.id}")
                                )
                            }
                        }

                        // Sub-options row for the selected family
                        when (activeFamily) {
                            GamepadLayoutFamily.STANDARD,
                            GamepadLayoutFamily.RETRO,
                            GamepadLayoutFamily.ARCADE,
                            GamepadLayoutFamily.ACCESSIBILITY -> {
                                val variants = GamepadGeometryLayout.forFamily(activeFamily)
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    variants.forEach { layout ->
                                        val selected = !isHidLayoutActive && selectedGeometry == layout
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                selectedGeometry = layout
                                                if (selectedHidProfile.isLayoutTierHidProfile()) {
                                                    selectedHidProfile = baseHostMapping
                                                }
                                                if (layout == GamepadGeometryLayout.STEAM_DECK) {
                                                    effectiveLayoutMode = GamepadLayoutMode.ASYMMETRIC
                                                    effectiveTouchpadVisibility = GamepadTouchpadVisibility.ALWAYS
                                                    analogTriggers = true
                                                }
                                                onSelectGeometryLayout(layout)
                                            },
                                            label = { Text(layout.shortLabel, maxLines = 1, softWrap = false) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("gamepad_layout_${layout.id}")
                                        )
                                    }
                                    if (activeFamily == GamepadLayoutFamily.STANDARD && bluetoothOptions) {
                                        FilterChip(
                                            selected = selectedHidProfile == HidControllerProfile.ADVANCED_GAMEPAD,
                                            onClick = {
                                                selectedHidProfile = HidControllerProfile.ADVANCED_GAMEPAD
                                                analogTriggers = true
                                            },
                                            label = { Text("Advanced", maxLines = 1, softWrap = false) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("gamepad_hid_profile_${HidControllerProfile.ADVANCED_GAMEPAD.id}")
                                        )
                                    }
                                }
                            }
                            GamepadLayoutFamily.BUTTON_BOX -> {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf(4, 6).forEach { lanes ->
                                        FilterChip(
                                            selected = tapDeckLanes == lanes,
                                            onClick = {
                                                tapDeckLanes = lanes
                                                onSaveSpecialistSubModes(lanes, wheelThreePedal, flightHotas)
                                            },
                                            label = { Text("Tap $lanes", maxLines = 1, softWrap = false) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("gamepad_tap_deck_$lanes")
                                        )
                                    }
                                    HidControllerProfile.ALLOWED_BUTTON_BOX_COUNTS.forEach { count ->
                                        FilterChip(
                                            selected = tapDeckLanes == 0 && buttonBoxCount == count,
                                            onClick = {
                                                tapDeckLanes = 0
                                                buttonBoxCount = count
                                                onSaveSpecialistSubModes(0, wheelThreePedal, flightHotas)
                                            },
                                            label = { Text("$count", maxLines = 1, softWrap = false) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("gamepad_button_box_count_$count")
                                        )
                                    }
                                }
                            }
                            GamepadLayoutFamily.RACING_WHEEL -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = !wheelThreePedal,
                                        onClick = {
                                            wheelThreePedal = false
                                            onSaveSpecialistSubModes(tapDeckLanes, false, flightHotas)
                                        },
                                        label = { Text("2-Pedal", maxLines = 1, softWrap = false) },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("gamepad_wheel_2pedal")
                                    )
                                    FilterChip(
                                        selected = wheelThreePedal,
                                        onClick = {
                                            wheelThreePedal = true
                                            onSaveSpecialistSubModes(tapDeckLanes, true, flightHotas)
                                        },
                                        label = { Text("3-Pedal + Shifter", maxLines = 1, softWrap = false) },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("gamepad_wheel_3pedal")
                                    )
                                }
                            }
                            GamepadLayoutFamily.FLIGHT_STICK -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = !flightHotas,
                                        onClick = {
                                            flightHotas = false
                                            onSaveSpecialistSubModes(tapDeckLanes, wheelThreePedal, false)
                                        },
                                        label = { Text("Stick", maxLines = 1, softWrap = false) },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("gamepad_flight_stick_only")
                                    )
                                    FilterChip(
                                        selected = flightHotas,
                                        onClick = {
                                            flightHotas = true
                                            onSaveSpecialistSubModes(tapDeckLanes, wheelThreePedal, true)
                                        },
                                        label = { Text("HOTAS", maxLines = 1, softWrap = false) },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("gamepad_flight_hotas")
                                    )
                                }
                            }
                            GamepadLayoutFamily.MOTION -> Unit
                        }

                        Text(
                            text = when {
                                activeFamily == GamepadLayoutFamily.BUTTON_BOX && tapDeckLanes > 0 ->
                                    "Full-height $tapDeckLanes-lane rhythm tap deck over Bluetooth HID Button Box reports."
                                isHidLayoutActive -> selectedHidProfile.description
                                else -> selectedGeometry.summary
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isHidLayoutActive) {
                            Text(
                                text = stringResource(R.string.gamepad_hid_profiles_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!selectedHidProfile.isSpecialistStageProfile()) {
                            OutlinedButton(
                                onClick = {
                                    onEnterEditLayoutMode()
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("gamepad_enter_edit_layout_btn")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.gamepad_edit_layout_btn),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // 2. Profiles — minor ergonomic tweaks (scale, opacity, sticks, triggers, gyro & offsets)
                        Text(
                            text = stringResource(R.string.gamepad_profiles_section_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            GamepadGenrePreset.entries.forEach { preset ->
                                val isSelected = activePreset == preset
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        activePreset = preset
                                        scale = preset.scale
                                        opacity = preset.opacity
                                        freeSticks = preset.freeSticks
                                        abxyHoldLock = preset.abxyHoldLock
                                        stickClickL3R3 = preset.stickClickL3R3
                                        analogTriggers = preset.analogTriggers
                                        gyroEnabled = preset.gyroEnabled
                                        gyroSensitivity = preset.gyroSensitivity
                                        gyroTarget = preset.gyroTarget
                                        showReadouts = preset.showReadouts
                                        preset.preferredLayoutMode?.let { effectiveLayoutMode = it }
                                        preset.preferredTouchpadVisibility?.let { effectiveTouchpadVisibility = it }
                                        onApplyGenrePreset(preset)
                                    },
                                    label = { Text(preset.label, maxLines = 1, softWrap = false) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("gamepad_preset_${preset.id}")
                                )
                            }
                        }
                        Text(
                            text = activePreset.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Stick mode & button toggles
                        Text(
                            text = stringResource(R.string.gamepad_stick_mode_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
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
                        Text(
                            text = stringResource(
                                if (freeSticks) R.string.gamepad_stick_mode_free_desc else R.string.gamepad_stick_mode_fixed_desc
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        SettingToggleChipFlow(
                            items = listOf(
                                ToggleChipSpec(
                                    label = stringResource(R.string.gamepad_show_l3r3_title),
                                    selected = showL3R3,
                                    onToggle = { showL3R3 = it },
                                    testTag = "gamepad_show_l3r3_switch"
                                ),
                                ToggleChipSpec(
                                    label = stringResource(R.string.gamepad_abxy_lock_title),
                                    selected = abxyHoldLock,
                                    onToggle = { abxyHoldLock = it },
                                    testTag = "gamepad_abxy_hold_lock_switch"
                                ),
                                ToggleChipSpec(
                                    label = stringResource(R.string.gamepad_stick_click_title),
                                    selected = stickClickL3R3,
                                    onToggle = { stickClickL3R3 = it },
                                    testTag = "gamepad_stick_click_l3r3_switch"
                                )
                            )
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Controller Skin selector (Dock stays clean M3 default, Real enables console hardware visuals)
                        val skinContext = androidx.compose.ui.platform.LocalContext.current
                        val activeSkin = ControllerSkinState.current(skinContext)
                        val tactilePressEnabled = ControllerSkinState.tactilePressEnabled(skinContext)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Controller Skin",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ControllerSkin.entries.forEach { skin ->
                                    val swatchModifier = Modifier
                                        .size(10.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .let { base ->
                                            when (skin) {
                                                ControllerSkin.DOCK -> base.background(MaterialTheme.colorScheme.primary)
                                                ControllerSkin.REAL -> base.background(
                                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                                        listOf(
                                                            androidx.compose.ui.graphics.Color(0xFF10C45C),
                                                            androidx.compose.ui.graphics.Color(0xFF4C8BFF),
                                                            androidx.compose.ui.graphics.Color(0xFFFF4538)
                                                        )
                                                    )
                                                )
                                                else -> base.background(skin.resolvedKeycapTheme.accentFace)
                                            }
                                        }
                                    FilterChip(
                                        selected = activeSkin == skin,
                                        onClick = { ControllerSkinState.update(skinContext, skin) },
                                        leadingIcon = { Box(modifier = swatchModifier) },
                                        label = {
                                            Text(
                                                text = skin.label,
                                                maxLines = 1
                                            )
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("gamepad_skin_${skin.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        // Merged Look controls (Scale, Opacity, Vibration, Readouts)
                        val scalePresets = listOf(0.8f, 0.9f, 1.0f, 1.1f, 1.25f)
                        SettingOptionChipStrip(
                            title = stringResource(R.string.gamepad_scale_label, (scale * 100).toInt()),
                            options = scalePresets,
                            selected = scalePresets.minByOrNull { kotlin.math.abs(it - scale) } ?: 1.0f,
                            labelOf = { "${(it * 100).toInt()}%" },
                            onSelect = { scale = it },
                            testTagPrefix = "gamepad_scale"
                        )

                        val opacityPresets = listOf(0.4f, 0.6f, 0.8f, 0.9f, 1.0f)
                        SettingOptionChipStrip(
                            title = stringResource(R.string.gamepad_opacity_label, (opacity * 100).toInt()),
                            options = opacityPresets,
                            selected = opacityPresets.minByOrNull { kotlin.math.abs(it - opacity) } ?: 1.0f,
                            labelOf = { "${(it * 100).toInt()}%" },
                            onSelect = { opacity = it },
                            testTagPrefix = "gamepad_opacity"
                        )

                        SettingToggleChipFlow(
                            items = listOf(
                                ToggleChipSpec(
                                    label = stringResource(R.string.gamepad_vibration_title),
                                    selected = haptics,
                                    onToggle = { haptics = it },
                                    testTag = "gamepad_haptics_switch",
                                    icon = Icons.Filled.Vibration
                                ),
                                ToggleChipSpec(
                                    label = "Tactile press",
                                    selected = tactilePressEnabled,
                                    onToggle = { ControllerSkinState.updateTactilePress(skinContext, it) },
                                    testTag = "gamepad_tactile_press_switch"
                                ),
                                ToggleChipSpec(
                                    label = stringResource(R.string.gamepad_hide_readouts_title),
                                    selected = !showReadouts,
                                    onToggle = { showReadouts = !it },
                                    testTag = "gamepad_hide_readouts_switch"
                                )
                            )
                        )
                        if (haptics) {
                            val vibPresets = listOf(0.25f, 0.5f, 0.75f, 1.0f)
                            SettingOptionChipStrip(
                                title = stringResource(R.string.gamepad_vibration_intensity_label, (vibrationIntensity * 100).toInt()),
                                options = vibPresets,
                                selected = vibPresets.minByOrNull { kotlin.math.abs(it - vibrationIntensity) } ?: 0.75f,
                                labelOf = { "${(it * 100).toInt()}%" },
                                onSelect = {
                                    vibrationIntensity = it
                                    onTestVibration(it)
                                },
                                testTagPrefix = "gamepad_vib"
                            )
                        }

                        // Merged Input controls (Calibration, Triggers, Polling, Gyro, DSU)
                        if (bluetoothOptions && controller != null && controllerState != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = stringResource(R.string.gamepad_hid_metrics, controllerState.reportHz, controllerState.failedReports),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (analogOptions) {
                                Text(stringResource(R.string.gamepad_calib_dead_zone, tune.dead), style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = tune.dead.toFloat(),
                                    onValueChange = { tune = tune.copy(dead = it.toInt()) },
                                    valueRange = 0f..40f,
                                    modifier = Modifier.testTag("gamepad_calib_dead")
                                )
                                Text(stringResource(R.string.gamepad_calib_anti_dead_zone, tune.anti), style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = tune.anti.toFloat(),
                                    onValueChange = { tune = tune.copy(anti = it.toInt()) },
                                    valueRange = 0f..40f,
                                    modifier = Modifier.testTag("gamepad_calib_anti")
                                )
                                Text(stringResource(R.string.gamepad_calib_response_curve, "%.2f".format(tune.curve / 100f)), style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = tune.curve.toFloat(),
                                    onValueChange = { tune = tune.copy(curve = it.toInt()) },
                                    valueRange = 50f..200f,
                                    modifier = Modifier.testTag("gamepad_calib_curve")
                                )
                                Text(stringResource(R.string.gamepad_calib_stick_limit, tune.limit), style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = tune.limit.toFloat(),
                                    onValueChange = { tune = tune.copy(limit = it.toInt()) },
                                    valueRange = 50f..100f,
                                    modifier = Modifier.testTag("gamepad_calib_limit")
                                )
                                Text(stringResource(R.string.gamepad_calib_trigger_limit, tune.trigger), style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = tune.trigger.toFloat(),
                                    onValueChange = { tune = tune.copy(trigger = it.toInt()) },
                                    valueRange = 50f..100f,
                                    modifier = Modifier.testTag("gamepad_calib_trigger")
                                )
                                TextButton(
                                    onClick = { tune = com.example.core.hid.PadTuning() },
                                    modifier = Modifier.testTag("gamepad_calib_reset")
                                ) {
                                    Text(stringResource(R.string.gamepad_calib_reset))
                                }
                            }
                        }

                        if (analogOptions && initialStyle != GamepadStyle.NINTENDO) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingToggleChipFlow(
                                items = listOf(
                                    ToggleChipSpec(
                                        label = stringResource(R.string.gamepad_analog_triggers_title, initialStyle.l2Label, initialStyle.r2Label),
                                        selected = analogTriggers,
                                        onToggle = { analogTriggers = it },
                                        testTag = "gamepad_analog_triggers_switch"
                                    ),
                                    ToggleChipSpec(
                                        label = stringResource(R.string.gamepad_digital_triggers_title, initialStyle.l2Label, initialStyle.r2Label),
                                        selected = digitalTriggerButtons,
                                        onToggle = { digitalTriggerButtons = it },
                                        testTag = "gamepad_digital_triggers_switch"
                                    )
                                )
                            )
                            if (analogTriggers && bluetoothOptions) {
                                Text(
                                    text = stringResource(R.string.gamepad_bt_trigger_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (bluetoothOptions) {
                            if (!selectedHidProfile.isLayoutTierHidProfile()) {
                                Text(
                                    text = stringResource(R.string.gamepad_host_mapping_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        HidControllerProfile.WINDOWS_DINPUT,
                                        HidControllerProfile.ANDROID_GAMEPAD
                                    ).forEach { mapping ->
                                        FilterChip(
                                            selected = baseHostMapping == mapping,
                                            onClick = {
                                                baseHostMapping = mapping
                                                selectedHidProfile = mapping
                                            },
                                            label = { Text(mapping.shortLabel, maxLines = 1, softWrap = false) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("gamepad_hid_profile_${mapping.id}")
                                        )
                                    }
                                }
                                Text(
                                    text = baseHostMapping.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = stringResource(R.string.gamepad_report_interval_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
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

                        if (analogOptions) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingToggleChip(
                                label = stringResource(R.string.gamepad_gyro_title),
                                selected = gyroEnabled,
                                onToggle = { gyroEnabled = it },
                                testTag = "gamepad_gyro_switch"
                            )
                            if (gyroEnabled) {
                                val gyroPresets = listOf(0.8f, 1.2f, 1.6f, 2.2f, 3.0f)
                                SettingOptionChipStrip(
                                    title = stringResource(R.string.gamepad_gyro_sensitivity_label, "%.1f".format(gyroSensitivity)),
                                    options = gyroPresets,
                                    selected = gyroPresets.minByOrNull { kotlin.math.abs(it - gyroSensitivity) } ?: 1.6f,
                                    labelOf = { "${"%.1f".format(it)}x" },
                                    onSelect = { gyroSensitivity = it },
                                    testTagPrefix = "gamepad_gyro_sens"
                                )
                            }
                            if (bluetoothOptions && selectedHidProfile == HidControllerProfile.ADVANCED_GAMEPAD) {
                                Text(
                                    text = stringResource(R.string.gamepad_gyro_target_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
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
                                verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                    SettingToggleChip(
                                        label = if (dsuServerEnabled) "On" else "Off",
                                        selected = dsuServerEnabled,
                                        onToggle = { enabled ->
                                            dsuServerEnabled = enabled
                                            onSaveDsuServerEnabled(enabled)
                                        },
                                        testTag = "gamepad_dsu_server_switch"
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
                                Text(
                                    text = if (dsuServerStatus.isRunning) {
                                        stringResource(
                                            R.string.gamepad_dsu_status_active,
                                            dsuServerStatus.packetsSent,
                                            dsuServerStatus.packetsAcknowledged,
                                            dsuServerStatus.packetsFailed
                                        )
                                    } else {
                                        stringResource(R.string.gamepad_dsu_status_idle)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    GamepadTuneSection.MACROS -> {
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

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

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
                            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                        SettingToggleChip(
                            label = stringResource(R.string.gamepad_macro_turbo_title),
                            selected = macroTurbo,
                            onToggle = { macroTurbo = it },
                            icon = Icons.Filled.Bolt,
                            testTag = "new_macro_turbo_switch"
                        )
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
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.gamepad_save_macro_button))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveAppearance(scale, opacity, haptics)
                    onSaveVibrationIntensity(vibrationIntensity)
                    onSaveLayoutConfig(effectiveLayoutMode, effectiveTouchpadVisibility, showL3R3)
                    if (analogOptions) {
                        onSaveGyro(gyroEnabled, gyroSensitivity)
                        if (bluetoothOptions) {
                            onSaveGyroTarget(
                                if (selectedHidProfile == HidControllerProfile.ADVANCED_GAMEPAD) gyroTarget else GamepadGyroTarget.RIGHT_STICK
                            )
                        }
                        onSaveAnalogTriggers(analogTriggers)
                        onSaveDigitalTriggerButtons(digitalTriggerButtons)
                    }
                    if (bluetoothOptions) onSaveReportIntervalMs(reportIntervalMs)
                    onSaveFreeSticks(freeSticks)
                    onSaveAbxyHoldLock(abxyHoldLock)
                    onSaveStickClickL3R3(stickClickL3R3)
                    onSaveDsuServerEnabled(dsuServerEnabled)
                    if (bluetoothOptions) {
                        controller?.tune(tune)
                        onSaveButtonBoxCount(buttonBoxCount)
                        onSaveHidProfile(selectedHidProfile)
                    }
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
                        val json = org.json.JSONObject().apply {
                            put("scale", scale.toDouble())
                            put("opacity", opacity.toDouble())
                            put("haptics", haptics)
                            put("vibration", vibrationIntensity.toDouble())
                            put("showL3R3", showL3R3)
                            put("geometry", selectedGeometry.name)
                            put("buttonBoxCount", buttonBoxCount)
                        }
                        clipboard.setText(AnnotatedString(json.toString(2)))
                    },
                    modifier = Modifier.testTag("gamepad_export_layout_btn")
                ) {
                    Text("Export")
                }
                TextButton(
                    onClick = {
                        val raw = clipboard.getText()?.text.orEmpty()
                        runCatching {
                            val json = org.json.JSONObject(raw)
                            if (json.has("scale")) scale = json.getDouble("scale").toFloat().coerceIn(0.7f, 1.35f)
                            if (json.has("opacity")) opacity = json.getDouble("opacity").toFloat().coerceIn(0.35f, 1.0f)
                            if (json.has("haptics")) haptics = json.getBoolean("haptics")
                            if (json.has("vibration")) vibrationIntensity = json.getDouble("vibration").toFloat().coerceIn(0f, 1f)
                            if (json.has("showL3R3")) showL3R3 = json.getBoolean("showL3R3")
                            if (json.has("geometry")) {
                                GamepadGeometryLayout.entries.firstOrNull { it.name == json.getString("geometry") }?.let {
                                    selectedGeometry = it
                                    onSelectGeometryLayout(it)
                                }
                            }
                            if (json.has("buttonBoxCount")) buttonBoxCount = json.getInt("buttonBoxCount")
                        }
                    },
                    modifier = Modifier.testTag("gamepad_import_layout_btn")
                ) {
                    Text("Import")
                }
                TextButton(
                    onClick = {
                        ControllerSkinState.update(resetContext, ControllerSkin.DOCK)
                        ControllerSkinState.updateTactilePress(resetContext, true)
                        onResetAll()
                        scale = 1.0f
                        opacity = 1.0f
                        haptics = true
                        vibrationIntensity = 0.75f
                        showL3R3 = true
                        effectiveLayoutMode = GamepadLayoutMode.AUTO
                        effectiveTouchpadVisibility = GamepadTouchpadVisibility.AUTO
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
                        baseHostMapping = HidControllerProfile.WINDOWS_DINPUT
                        selectedGeometry = GamepadGeometryLayout.STANDARD
                        activeFamily = GamepadLayoutFamily.STANDARD
                        activePreset = GamepadGenrePreset.BALANCED
                        buttonBoxCount = 32
                        tapDeckLanes = 0
                        wheelThreePedal = true
                        flightHotas = true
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
