package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.ControllerVibrationEngine
import com.example.core.hid.HidControllerProfile
import com.example.ui.theme.MonoTextStyle
import kotlin.math.roundToInt

// ─────────────────────────────────────────────────────────────────────────────
// BUTTON BOX STAGE (32–128 Customizable Buttons with Banks, Latch & Rename)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun ButtonBoxStage(
    totalButtons: Int,
    customLabels: Map<Int, String>,
    hapticsEnabled: Boolean,
    onRenameButton: (buttonIndex: Int, newLabel: String) -> Unit,
    onSendButtonBoxReport: (Set<Int>) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibIntensity by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    val latestSend by rememberUpdatedState(onSendButtonBoxReport)
    val latestReset by rememberUpdatedState(onReset)

    val safeTotal = HidControllerProfile.sanitizeButtonBoxCount(totalButtons)
    val bankCount = (safeTotal / 16).coerceAtLeast(2)
    var activeBank by remember(safeTotal) { mutableIntStateOf(0) }
    if (activeBank >= bankCount) activeBank = 0

    var noteLabels by remember { mutableStateOf(false) }
    var latchMode by remember { mutableStateOf(false) }
    var editMode by remember { mutableStateOf(false) }
    var pressedSet by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var editingButtonIndex by remember { mutableStateOf<Int?>(null) }

    DisposableEffect(Unit) {
        onDispose { latestReset() }
    }

    fun updatePressed(next: Set<Int>) {
        if (next != pressedSet) {
            pressedSet = next
            latestSend(next)
        }
    }

    editingButtonIndex?.let { btnIdx ->
        var draft by remember(btnIdx) { mutableStateOf(customLabels[btnIdx] ?: "") }
        AlertDialog(
            onDismissRequest = { editingButtonIndex = null },
            title = { Text(stringResource(R.string.gamepad_button_box_rename_title, btnIdx)) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(12) },
                    label = { Text(stringResource(R.string.gamepad_button_box_rename_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("button_box_rename_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameButton(btnIdx, draft)
                        editingButtonIndex = null
                    },
                    modifier = Modifier.testTag("button_box_rename_save")
                ) {
                    Text(stringResource(R.string.shortcut_save_changes))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingButtonIndex = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Controls strip: Latch / Edit / Release All + Bank Switcher (fitted rows, no sliding)
        TextButton(
            onClick = { noteLabels = !noteLabels },
            modifier = Modifier.testTag("pad_labels")
        ) {
            Text(stringResource(if (noteLabels) R.string.button_box_note_labels else R.string.button_box_button_labels))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = { latchMode = !latchMode },
                shape = RoundedCornerShape(10.dp),
                color = if (latchMode) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, if (latchMode) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("button_box_latch_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                    Text(
                        text = stringResource(R.string.gamepad_button_box_latch_mode),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
            Surface(
                onClick = { editMode = !editMode },
                shape = RoundedCornerShape(10.dp),
                color = if (editMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, if (editMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("button_box_edit_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Text(
                        text = stringResource(R.string.gamepad_button_box_edit_mode),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
            Surface(
                onClick = { updatePressed(emptySet()) },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .weight(1.1f)
                    .heightIn(min = 48.dp)
                    .testTag("button_box_release_all")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                    Text(
                        text = stringResource(R.string.gamepad_button_box_clear_all),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val columns = if (maxWidth >= 720.dp) 8 else 4
            val banks = (0 until bankCount).toList()
            val bankRows = if (banks.size <= columns) listOf(banks) else banks.chunked(4)
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Bank selector strip (up to 8 banks for 128 buttons — split cleanly into 1 or 2 fitted rows)
                bankRows.forEach { rowBanks ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowBanks.forEach { bankIdx ->
                            val selected = activeBank == bankIdx
                            val startNum = bankIdx * 16 + 1
                            val endNum = startNum + 15
                            Surface(
                                onClick = { activeBank = bankIdx },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("button_box_bank_${bankIdx + 1}")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                    Text(
                                        text = "$startNum–$endNum",
                                        style = MonoTextStyle,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Tactile Button Grid (16 buttons per bank: 4×4 compact or 2×8 on >= 720.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (row in 0 until (16 / columns)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (col in 0 until columns) {
                                val btnIdx = activeBank * 16 + row * columns + col + 1
                                val isActive = btnIdx in pressedSet
                                val note = btnIdx - 1
                                val label = customLabels[btnIdx] ?: if (noteLabels) {
                                    NOTE_NAMES[note % 12] + (note / 12 - 1)
                                } else {
                                    "B$btnIdx"
                                }
                                val accent = when (col) {
                                    0 -> MaterialTheme.colorScheme.primary
                                    1 -> MaterialTheme.colorScheme.secondary
                                    2 -> MaterialTheme.colorScheme.tertiary
                                    else -> MaterialTheme.colorScheme.primary
                                }
                                if (editMode || latchMode) {
                                    Surface(
                                        onClick = {
                                            if (hapticsEnabled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = latchMode)
                                            }
                                            if (editMode) {
                                                editingButtonIndex = btnIdx
                                            } else {
                                                val next = if (isActive) pressedSet - btnIdx else pressedSet + btnIdx
                                                updatePressed(next)
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isActive) accent.copy(alpha = surfaceActiveFillAlpha(0.28f)) else surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh),
                                        border = BorderStroke(
                                            if (isActive || editMode) 1.5.dp else 1.dp,
                                            if (isActive) accent else if (editMode) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else surfaceIdleBorder(MaterialTheme.colorScheme.outlineVariant)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .heightIn(min = 48.dp)
                                            .testTag("button_box_btn_$btnIdx")
                                    ) {
                                        ButtonBoxCellContent(btnIdx = btnIdx, label = label, active = isActive, accent = accent, editMode = editMode)
                                    }
                                } else {
                                    // Momentary holdable pushbutton
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isActive) accent.copy(alpha = surfaceActiveFillAlpha(0.28f)) else surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh),
                                        border = BorderStroke(
                                            if (isActive) 1.5.dp else 1.dp,
                                            if (isActive) accent else surfaceIdleBorder(MaterialTheme.colorScheme.outlineVariant)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .heightIn(min = 48.dp)
                                            .testTag("button_box_btn_$btnIdx")
                                            .pointerInput(btnIdx) {
                                                awaitEachGesture {
                                                    val down = awaitFirstDown(requireUnconsumed = false)
                                                    down.consume()
                                                    if (hapticsEnabled) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = false)
                                                    }
                                                    updatePressed(pressedSet + btnIdx)
                                                    while (true) {
                                                        val ev = awaitPointerEvent()
                                                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                                        if (!ch.pressed) {
                                                            ch.consume()
                                                            break
                                                        }
                                                        ch.consume()
                                                    }
                                                    updatePressed(pressedSet - btnIdx)
                                                }
                                            }
                                    ) {
                                        ButtonBoxCellContent(btnIdx = btnIdx, label = label, active = isActive, accent = accent, editMode = false)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ButtonBoxCellContent(
    btnIdx: Int,
    label: String,
    active: Boolean,
    accent: Color,
    editMode: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "#$btnIdx",
                style = MonoTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (active) accent else MaterialTheme.colorScheme.outlineVariant)
            )
        }
        Text(
            text = if (editMode) "✎ $label" else label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (active) accent else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// ADVANCED GAMEPAD EXTRA AXES & BUTTONS STRIP (16-bit Slider + Dial + M1-M4)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun AdvancedGamepadExtrasStrip(
    hapticsEnabled: Boolean,
    resetNonce: Int = 0,
    onUpdateAdvancedExtras: (extraButtons8: Int, slider16: Int, dial16: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestUpdate by rememberUpdatedState(onUpdateAdvancedExtras)
    var sliderNorm by remember { mutableFloatStateOf(0f) }
    var dialNorm by remember { mutableFloatStateOf(0f) }
    var extraMask by remember { mutableIntStateOf(0) }

    fun emit() {
        latestUpdate(
            extraMask,
            (sliderNorm.coerceIn(0f, 1f) * 65535f).roundToInt(),
            (dialNorm.coerceIn(0f, 1f) * 65535f).roundToInt()
        )
    }

    LaunchedEffect(resetNonce) {
        if (resetNonce > 0) {
            sliderNorm = 0f
            dialNorm = 0f
            extraMask = 0
            latestUpdate(0, 0, 0)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            latestUpdate(0, 0, 0)
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalAnalogAxisBar(
            label = stringResource(R.string.gamepad_adv_slider),
            value = sliderNorm,
            accent = MaterialTheme.colorScheme.primary,
            onValueChanged = { v ->
                sliderNorm = v
                emit()
            },
            modifier = Modifier
                .weight(1.25f)
                .height(48.dp)
                .testTag("adv_gamepad_slider")
        )
        HorizontalAnalogAxisBar(
            label = stringResource(R.string.gamepad_adv_dial),
            value = dialNorm,
            accent = MaterialTheme.colorScheme.tertiary,
            onValueChanged = { v ->
                dialNorm = v
                emit()
            },
            modifier = Modifier
                .weight(1.25f)
                .height(48.dp)
                .testTag("adv_gamepad_dial")
        )
        listOf("M1" to 0, "M2" to 1, "M3" to 2, "M4" to 3).forEach { (lbl, bitIdx) ->
            val bit = 1 shl bitIdx
            SpecHoldButton(
                label = lbl,
                pressed = (extraMask and bit) != 0,
                accent = MaterialTheme.colorScheme.secondary,
                hapticsEnabled = hapticsEnabled,
                onPressChanged = { p ->
                    val next = if (p) extraMask or bit else extraMask and bit.inv()
                    if (next != extraMask) {
                        extraMask = next
                        emit()
                    }
                },
                modifier = Modifier
                    .weight(0.55f)
                    .height(48.dp)
                    .testTag("adv_gamepad_btn_${lbl.lowercase()}")
            )
        }
    }
}

@Composable
private fun HorizontalAnalogAxisBar(
    label: String,
    value: Float,
    accent: Color,
    onValueChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnValue by rememberUpdatedState(onValueChanged)
    val bg = surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh)
    val outline = surfaceIdleBorder(MaterialTheme.colorScheme.outlineVariant)

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, if (value > 0.02f) accent else outline),
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                fun frac(x: Float): Float = (x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                latestOnValue(frac(down.position.x))
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) {
                        ch.consume()
                        break
                    }
                    ch.consume()
                    latestOnValue(frac(ch.position.x))
                }
            }
        }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width * value.coerceIn(0f, 1f)
                if (w > 0f) {
                    drawRoundRect(
                        color = accent.copy(alpha = 0.32f),
                        size = Size(w, size.height),
                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                    )
                }
            }
            Text(
                text = "$label ${(value * 100f).roundToInt()}%",
                style = MonoTextStyle,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun SpecHoldButton(
    label: String,
    pressed: Boolean,
    accent: Color,
    hapticsEnabled: Boolean,
    onPressChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibIntensity by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    val latestOnPress by rememberUpdatedState(onPressChanged)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (pressed) accent.copy(alpha = surfaceActiveFillAlpha(0.30f)) else surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(if (pressed) 1.5.dp else 1.dp, if (pressed) accent else surfaceIdleBorder(MaterialTheme.colorScheme.outlineVariant)),
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = false)
                }
                latestOnPress(true)
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) {
                        ch.consume()
                        break
                    }
                    ch.consume()
                }
                latestOnPress(false)
            }
        }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (pressed) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private val NOTE_NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
