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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.hid.BluetoothHidController
import com.example.core.model.GamepadComboMacro
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan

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
    macros: List<GamepadComboMacro>,
    onSaveAppearance: (scale: Float, opacity: Float, haptics: Boolean) -> Unit,
    onAddMacro: (label: String, mask: Int, adbKeys: List<Int>) -> Unit,
    onDeleteMacro: (String) -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit
) {
    var scale by remember(initialScale) { mutableFloatStateOf(initialScale) }
    var opacity by remember(initialOpacity) { mutableFloatStateOf(initialOpacity) }
    var haptics by remember(initialHaptics) { mutableStateOf(initialHaptics) }
    var macroLabel by remember { mutableStateOf("") }
    var macroMask by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customize Controller & Macros", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Control Scale: ${(scale * 100).toInt()}%",
                    style = MonoTextStyle,
                    color = SignalCyan
                )
                Slider(
                    value = scale,
                    onValueChange = { scale = it },
                    valueRange = 0.8f..1.25f,
                    modifier = Modifier.testTag("gamepad_scale_slider")
                )

                Text(
                    text = "Opacity: ${(opacity * 100).toInt()}%",
                    style = MonoTextStyle,
                    color = SignalCyan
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
                        Text("Haptic Feedback", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Vibrate subtly when pressing pad buttons",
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = "Saved Combo Macros (${macros.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (macros.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        macros.forEach { macro ->
                            Surface(
                                color = ObsidianBg,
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
                                        Text(macro.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text(macro.buttonLabels(), style = MonoTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

                Spacer(Modifier.height(2.dp))
                Text("Add New Combo Macro", style = MaterialTheme.typography.labelLarge, color = SignalCyan)
                OutlinedTextField(
                    value = macroLabel,
                    onValueChange = { macroLabel = it.take(14) },
                    label = { Text("Macro label (e.g. Dodge)") },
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
                Button(
                    onClick = {
                        val keys = MACRO_BUTTON_OPTIONS.filter { (macroMask and it.hidBit) != 0 }.map { it.adbKey }
                        val resolvedLabel = macroLabel.trim().ifBlank {
                            MACRO_BUTTON_OPTIONS.filter { (macroMask and it.hidBit) != 0 }.joinToString("+") { it.label }
                        }
                        if (macroMask != 0 && resolvedLabel.isNotBlank()) {
                            onAddMacro(resolvedLabel, macroMask, keys)
                            macroLabel = ""
                            macroMask = 0
                        }
                    },
                    enabled = macroMask != 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("add_macro_confirm_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Save Combo Macro")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveAppearance(scale, opacity, haptics)
                    onDismiss()
                },
                modifier = Modifier.testTag("gamepad_customize_save_button")
            ) {
                Text("Save Layout")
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
                    },
                    modifier = Modifier.testTag("gamepad_customize_reset_button")
                ) {
                    Text("Reset")
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
