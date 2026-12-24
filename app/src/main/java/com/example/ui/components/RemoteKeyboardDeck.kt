package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.filled.ContentPaste
import com.example.ui.icons.filled.Keyboard
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.HidKeyMap
import com.example.ui.theme.MonoTextStyle

private const val LIVE_SENTINEL = "\u200B"

/**
 * Reusable live remote keyboard deck.
 * - Live Typing mode sends each typed keystroke and Backspace immediately instead of acting only as a text box.
 * - Paste / Batch toggle allows sending a full snippet or clipboard text at once.
 * - Optional OS / Ctrl / Shift / Alt modifier row controlled by Settings (and quick-toggleable right here).
 */
@Composable
fun RemoteKeyboardDeck(
    isBluetoothHid: Boolean,
    showModifiers: Boolean,
    onToggleShowModifiers: (Boolean) -> Unit,
    onSendText: (String) -> Unit,
    onSendKey: (hidUsage: Byte?, hidMods: Byte, adbKeyCode: Int?) -> Unit,
    onClearAllStickyMods: (() -> Unit)? = null,
    autoFocus: Boolean = false,
    stageMode: Boolean = false,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val liveFocusRequester = remember { FocusRequester() }
    var liveInput by remember {
        mutableStateOf(TextFieldValue(LIVE_SENTINEL, TextRange(LIVE_SENTINEL.length)))
    }
    var batchMode by remember { mutableStateOf(false) }
    var batchDraft by remember { mutableStateOf("") }
    var showFnKeys by remember { mutableStateOf(false) }
    var showNumpad by remember { mutableStateOf(false) }
    var capsOn by remember { mutableStateOf(false) }
    var numOn by remember { mutableStateOf(true) }
    var scrOn by remember { mutableStateOf(false) }
    var clipboardSentBanner by remember { mutableStateOf(false) }

    LaunchedEffect(clipboardSentBanner) {
        if (clipboardSentBanner) {
            delay(1400L)
            clipboardSentBanner = false
        }
    }

    LaunchedEffect(autoFocus, batchMode) {
        if (autoFocus && !batchMode) {
            delay(80L)
            runCatching { liveFocusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    var ctrlHeld by remember { mutableStateOf(false) }
    var altHeld by remember { mutableStateOf(false) }
    var shiftHeld by remember { mutableStateOf(false) }
    var metaHeld by remember { mutableStateOf(false) }

    fun currentHidMods(): Byte {
        var mask = 0
        if (ctrlHeld) mask = mask or BluetoothHidController.MOD_CTRL.toInt()
        if (altHeld) mask = mask or BluetoothHidController.MOD_ALT.toInt()
        if (shiftHeld) mask = mask or BluetoothHidController.MOD_SHIFT.toInt()
        if (metaHeld) mask = mask or BluetoothHidController.MOD_META.toInt()
        return mask.toByte()
    }

    fun consumeStickyMods() {
        ctrlHeld = false
        altHeld = false
        shiftHeld = false
        metaHeld = false
        onClearAllStickyMods?.invoke()
    }

    fun fireKey(hidUsage: Byte?, adbKeyCode: Int?) {
        val mods = currentHidMods()
        if (!isBluetoothHid && mods.toInt() != 0) {
            // Best-effort modifier key press for ADB hosts
            if (ctrlHeld) onSendKey(null, 0, 113) // KEYCODE_CTRL_LEFT
            if (altHeld) onSendKey(null, 0, 57) // KEYCODE_ALT_LEFT
            if (shiftHeld) onSendKey(null, 0, 59) // KEYCODE_SHIFT_LEFT
            if (metaHeld) onSendKey(null, 0, 117) // KEYCODE_META_LEFT
        }
        onSendKey(hidUsage, mods, adbKeyCode)
        consumeStickyMods()
    }

    val liveLabel = stringResource(R.string.keyboard_live_chip)
    val pasteLabel = stringResource(R.string.keyboard_paste_chip)
    val keyboardTitle = stringResource(R.string.control_pane_keyboard)
    val livePlaceholder = stringResource(R.string.keyboard_live_placeholder)
    val batchPlaceholder = stringResource(R.string.keyboard_batch_placeholder)

    val renderInputs: @Composable () -> Unit = {
        AnimatedVisibility(visible = showModifiers) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DeckModifierChip("Ctrl", ctrlHeld, { ctrlHeld = !ctrlHeld }, Modifier.weight(1f), "mod_ctrl")
                    DeckModifierChip("Alt", altHeld, { altHeld = !altHeld }, Modifier.weight(1f), "mod_alt")
                    DeckModifierChip("Shift", shiftHeld, { shiftHeld = !shiftHeld }, Modifier.weight(1f), "mod_shift")
                    DeckModifierChip("OS", metaHeld, { metaHeld = !metaHeld }, Modifier.weight(1f), "mod_meta")
                }

                val ctrl = BluetoothHidController.MOD_CTRL
                val alt = BluetoothHidController.MOD_ALT
                val meta = BluetoothHidController.MOD_META
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DeckComboChip("Copy", Modifier.weight(1f)) {
                        if (isBluetoothHid) onSendKey(0x06, ctrl, null) else onSendKey(null, 0, 278)
                    }
                    DeckComboChip("Paste", Modifier.weight(1f)) {
                        if (isBluetoothHid) onSendKey(0x19, ctrl, null) else onSendKey(null, 0, 279)
                    }
                    DeckComboChip("Cut", Modifier.weight(1f)) {
                        if (isBluetoothHid) onSendKey(0x1B, ctrl, null) else onSendKey(null, 0, 277)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DeckComboChip("Undo", Modifier.weight(1f)) {
                        if (isBluetoothHid) onSendKey(0x1D, ctrl, null) else onSendKey(null, 0, 113)
                    }
                    DeckComboChip("Alt+Tab", Modifier.weight(1f)) {
                        if (isBluetoothHid) onSendKey(HidKeyMap.KEY_TAB, alt, null) else onSendKey(null, 0, 187)
                    }
                    DeckComboChip("OS+D", Modifier.weight(1f)) {
                        if (isBluetoothHid) onSendKey(0x07, meta, null) else onSendKey(null, 0, 3)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val ctrlAlt = (ctrl.toInt() or alt.toInt()).toByte()
                    val ctrlShift = (ctrl.toInt() or BluetoothHidController.MOD_SHIFT.toInt()).toByte()
                    DeckComboChip("Ctrl+Alt+Del", Modifier.weight(1f)) {
                        if (isBluetoothHid) onSendKey(HidKeyMap.KEY_DELETE, ctrlAlt, null)
                        else onSendKey(HidKeyMap.KEY_DELETE, ctrlAlt, 112)
                    }
                    DeckComboChip("TaskMgr", Modifier.weight(1f)) {
                        if (isBluetoothHid) onSendKey(HidKeyMap.KEY_ESC, ctrlShift, null)
                        else onSendKey(HidKeyMap.KEY_ESC, ctrlShift, 111)
                    }
                }
            }
        }

        // Live Lock-LED indicator strip (CAPS / NUM / SCR) + Numpad quick toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    Triple("CAPS", capsOn) { capsOn = !capsOn; onSendKey(0x39.toByte(), 0, 115) },
                    Triple("NUM", numOn) { numOn = !numOn; onSendKey(0x53.toByte(), 0, 143) },
                    Triple("SCR", scrOn) { scrOn = !scrOn; onSendKey(0x47.toByte(), 0, 116) }
                ).forEach { (label, active, onClick) ->
                    Surface(
                        onClick = onClick,
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("live_kbd_led_${label.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(
                                        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                        shape = androidx.compose.foundation.shape.CircleShape
                                    )
                            )
                            Text(label, style = MonoTextStyle, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
            FilterChip(
                selected = showNumpad,
                onClick = { showNumpad = !showNumpad },
                label = { Text("Numpad", style = MonoTextStyle, maxLines = 1) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("live_kbd_numpad_toggle")
            )
        }

        if (showNumpad) {
            TouchpadNumpadOverlay(
                onSendKey = { hidUsage, adbKey -> fireKey(hidUsage, adbKey) },
                onClose = { showNumpad = false },
                modifier = Modifier.fillMaxWidth().height(260.dp)
            )
        }

        if (!batchMode) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = liveInput,
                    onValueChange = { next ->
                        val raw = next.text
                        when {
                            raw.isEmpty() -> {
                                fireKey(HidKeyMap.KEY_BACKSPACE, 67)
                            }
                            raw == LIVE_SENTINEL -> Unit
                            raw.startsWith(LIVE_SENTINEL) -> {
                                val typed = raw.removePrefix(LIVE_SENTINEL)
                                if (typed.isNotEmpty()) {
                                    if (currentHidMods().toInt() != 0 && typed.length == 1 && isBluetoothHid) {
                                        val ch = typed[0].lowercaseChar()
                                        val usage = if (ch in 'a'..'z') (0x04 + (ch - 'a')).toByte() else null
                                        if (usage != null) {
                                            fireKey(usage, null)
                                        } else {
                                            onSendText(typed)
                                            consumeStickyMods()
                                        }
                                    } else {
                                        onSendText(typed)
                                        consumeStickyMods()
                                    }
                                }
                            }
                            raw.endsWith(LIVE_SENTINEL) -> {
                                val typed = raw.removeSuffix(LIVE_SENTINEL)
                                if (typed.isNotEmpty()) {
                                    onSendText(typed)
                                    consumeStickyMods()
                                }
                            }
                            else -> {
                                val cleaned = raw.replace(LIVE_SENTINEL, "")
                                if (cleaned.isNotEmpty()) {
                                    onSendText(cleaned)
                                    consumeStickyMods()
                                }
                            }
                        }
                        liveInput = TextFieldValue(LIVE_SENTINEL, TextRange(LIVE_SENTINEL.length))
                    },
                    placeholder = {
                        Text(
                            if (clipboardSentBanner) stringResource(R.string.keyboard_clipboard_sent)
                            else livePlaceholder
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = { fireKey(HidKeyMap.KEY_ENTER, 66) }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(liveFocusRequester)
                        .testTag("control_keyboard_input")
                )
                OutlinedButton(
                    onClick = {
                        val clip = clipboard.getText()?.text.orEmpty()
                        if (clip.isNotEmpty()) {
                            onSendText(clip)
                            clipboardSentBanner = true
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("control_keyboard_quick_clipboard_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentPaste,
                        contentDescription = stringResource(R.string.keyboard_send_clipboard_cd),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = batchDraft,
                    onValueChange = { batchDraft = it },
                    placeholder = { Text(batchPlaceholder) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("control_keyboard_batch_input")
                )
                OutlinedButton(
                    onClick = {
                        val clip = clipboard.getText()?.text.orEmpty()
                        if (clip.isNotEmpty()) batchDraft = clip
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("control_keyboard_paste_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Button(
                    onClick = {
                        if (batchDraft.isNotEmpty()) {
                            onSendText(batchDraft)
                            batchDraft = ""
                        }
                    },
                    enabled = batchDraft.isNotEmpty(),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("control_keyboard_send_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                }
            }
        }
    }

    if (stageMode) {
        val stageAccent = MaterialTheme.colorScheme.primary
        val stageCenterColor = MaterialTheme.colorScheme.surfaceContainerHigh
        val stageEdgeColor = MaterialTheme.colorScheme.surfaceContainerLow
        val dotGridColor = MaterialTheme.colorScheme.outlineVariant
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Pinned Top Toolbar (fitted full-width row, no horizontal sliding)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { batchMode = false },
                    shape = RoundedCornerShape(10.dp),
                    color = if (!batchMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (!batchMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("keyboard_mode_live_chip")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
                        Text(
                            text = liveLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (!batchMode) FontWeight.Bold else FontWeight.Medium,
                            color = if (!batchMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Surface(
                    onClick = { batchMode = true },
                    shape = RoundedCornerShape(10.dp),
                    color = if (batchMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (batchMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("keyboard_mode_batch_chip")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
                        Text(
                            text = pasteLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (batchMode) FontWeight.Bold else FontWeight.Medium,
                            color = if (batchMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Surface(
                    onClick = { onToggleShowModifiers(!showModifiers) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (showModifiers) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (showModifiers) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("keyboard_toggle_mods_chip")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
                        Text(
                            text = stringResource(R.string.keyboard_mods_chip),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (showModifiers) FontWeight.Bold else FontWeight.Medium,
                            color = if (showModifiers) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Surface(
                    onClick = { showFnKeys = !showFnKeys },
                    shape = RoundedCornerShape(10.dp),
                    color = if (showFnKeys) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (showFnKeys) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(0.85f)
                        .heightIn(min = 48.dp)
                        .testTag("keyboard_toggle_fn_chip")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
                        Text(
                            text = stringResource(R.string.keyboard_fn_chip),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (showFnKeys) FontWeight.Bold else FontWeight.Medium,
                            color = if (showFnKeys) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // 2. Main Center Stage (matches Trackpad / Air Mouse surface frame)
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.5.dp, stageAccent.copy(alpha = 0.55f)),
                color = stageEdgeColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.radialGradient(colors = listOf(stageCenterColor, stageEdgeColor)))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val step = 36.dp.toPx()
                        val dotColor = dotGridColor.copy(alpha = 0.55f)
                        var x = step
                        while (x < size.width) {
                            var y = step
                            while (y < size.height) {
                                drawCircle(color = dotColor, radius = 1.5.dp.toPx(), center = Offset(x, y))
                                y += step
                            }
                            x += step
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        renderInputs()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DeckKeyButton("Esc", Modifier.weight(1f), "key_esc") { fireKey(HidKeyMap.KEY_ESC, 111) }
                            DeckKeyButton("Tab", Modifier.weight(1f), "key_tab") { fireKey(HidKeyMap.KEY_TAB, 61) }
                            DeckKeyButton("F11", Modifier.weight(1f), "key_f11") { fireKey(HidKeyMap.KEY_F11, 141) }
                        }

                        AnimatedVisibility(visible = showFnKeys) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DeckKeyButton("PrtSc", Modifier.weight(1f), "key_prtsc") { fireKey(0x46.toByte(), 120) }
                                    DeckKeyButton("Search", Modifier.weight(1f), "key_search") {
                                        if (isBluetoothHid) onSendKey(0x2C.toByte(), BluetoothHidController.MOD_META, null)
                                        else onSendKey(null, 0, 84)
                                    }
                                    DeckKeyButton("Switch", Modifier.weight(1f), "key_switch") {
                                        if (isBluetoothHid) onSendKey(HidKeyMap.KEY_TAB, BluetoothHidController.MOD_ALT, null)
                                        else onSendKey(null, 0, 187)
                                    }
                                    DeckKeyButton("Ins", Modifier.weight(1f), "key_ins") { fireKey(0x49.toByte(), 124) }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DeckKeyButton("F1", Modifier.weight(1f), "key_f1") { fireKey(0x3A.toByte(), 131) }
                                    DeckKeyButton("F2", Modifier.weight(1f), "key_f2") { fireKey(0x3B.toByte(), 132) }
                                    DeckKeyButton("F3", Modifier.weight(1f), "key_f3") { fireKey(0x3C.toByte(), 133) }
                                    DeckKeyButton("F4", Modifier.weight(1f), "key_f4") { fireKey(0x3D.toByte(), 134) }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DeckKeyButton("F5", Modifier.weight(1f), "key_f5") { fireKey(0x3E.toByte(), 135) }
                                    DeckKeyButton("F6", Modifier.weight(1f), "key_f6") { fireKey(0x3F.toByte(), 136) }
                                    DeckKeyButton("F7", Modifier.weight(1f), "key_f7") { fireKey(0x40.toByte(), 137) }
                                    DeckKeyButton("F8", Modifier.weight(1f), "key_f8") { fireKey(0x41.toByte(), 138) }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DeckKeyButton("F9", Modifier.weight(1f), "key_f9") { fireKey(0x42.toByte(), 139) }
                                    DeckKeyButton("F10", Modifier.weight(1f), "key_f10") { fireKey(0x43.toByte(), 140) }
                                    DeckKeyButton("F11", Modifier.weight(1f), "key_f11_grid") { fireKey(HidKeyMap.KEY_F11, 141) }
                                    DeckKeyButton("F12", Modifier.weight(1f), "key_f12") { fireKey(0x45.toByte(), 142) }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DeckKeyButton("←", Modifier.weight(1f), "key_left") { fireKey(HidKeyMap.KEY_LEFT, 21) }
                            DeckKeyButton("↑", Modifier.weight(1f), "key_up") { fireKey(HidKeyMap.KEY_UP, 19) }
                            DeckKeyButton("↓", Modifier.weight(1f), "key_down") { fireKey(HidKeyMap.KEY_DOWN, 20) }
                            DeckKeyButton("→", Modifier.weight(1f), "key_right") { fireKey(HidKeyMap.KEY_RIGHT, 22) }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DeckKeyButton("Del", Modifier.weight(1f), "key_del") { fireKey(HidKeyMap.KEY_DELETE, 112) }
                            DeckKeyButton("Home", Modifier.weight(1f), "key_home") { fireKey(0x4A.toByte(), 122) }
                            DeckKeyButton("End", Modifier.weight(1f), "key_end") { fireKey(0x4D.toByte(), 123) }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DeckKeyButton("PgUp", Modifier.weight(1f), "key_pgup") { fireKey(HidKeyMap.KEY_PAGE_UP, 92) }
                            DeckKeyButton("PgDn", Modifier.weight(1f), "key_pgdn") { fireKey(HidKeyMap.KEY_PAGE_DOWN, 93) }
                        }
                    }
                }
            }

            // 3. Pinned Bottom Action Pill Row (matches Mouse left/middle/right row height & radius)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { fireKey(HidKeyMap.KEY_BACKSPACE, 67) },
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("key_bksp")
                ) {
                    Text("Bksp", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = { fireKey(HidKeyMap.KEY_SPACE, 62) },
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 52.dp)
                        .testTag("key_space")
                ) {
                    Text("Space", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = { fireKey(HidKeyMap.KEY_ENTER, 66) },
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("key_enter")
                ) {
                    Text("Enter", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }
        }
        return
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Mode switch (Live Keyboard vs Paste/Batch) + OS/Mods toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Keyboard,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = keyboardTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !batchMode,
                        onClick = { batchMode = false },
                        label = { Text(liveLabel, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("keyboard_mode_live_chip")
                    )
                    FilterChip(
                        selected = batchMode,
                        onClick = { batchMode = true },
                        label = { Text(pasteLabel, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("keyboard_mode_batch_chip")
                    )
                    FilterChip(
                        selected = showModifiers,
                        onClick = { onToggleShowModifiers(!showModifiers) },
                        label = { Text("OS", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("keyboard_toggle_mods_chip")
                    )
                    if (onClose != null) {
                        IconButton(
                            onClick = {
                                keyboardController?.hide()
                                onClose()
                            },
                            modifier = Modifier.testTag("remote_keyboard_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close keyboard",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            renderInputs()

            // Core Special Keys
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DeckKeyButton("Esc", Modifier.weight(1f), "key_esc") { fireKey(HidKeyMap.KEY_ESC, 111) }
                DeckKeyButton("Tab", Modifier.weight(1f), "key_tab") { fireKey(HidKeyMap.KEY_TAB, 61) }
                DeckKeyButton("Bksp", Modifier.weight(1f), "key_bksp") { fireKey(HidKeyMap.KEY_BACKSPACE, 67) }
                DeckKeyButton("Enter", Modifier.weight(1f), "key_enter") { fireKey(HidKeyMap.KEY_ENTER, 66) }
            }

            // Navigation Arrows
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DeckKeyButton("←", Modifier.weight(1f), "key_left") { fireKey(HidKeyMap.KEY_LEFT, 21) }
                DeckKeyButton("↑", Modifier.weight(1f), "key_up") { fireKey(HidKeyMap.KEY_UP, 19) }
                DeckKeyButton("↓", Modifier.weight(1f), "key_down") { fireKey(HidKeyMap.KEY_DOWN, 20) }
                DeckKeyButton("→", Modifier.weight(1f), "key_right") { fireKey(HidKeyMap.KEY_RIGHT, 22) }
            }

            // Space & Utility Keys
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DeckKeyButton("Space", Modifier.weight(1.6f), "key_space") { fireKey(HidKeyMap.KEY_SPACE, 62) }
                DeckKeyButton("Del", Modifier.weight(1f), "key_del") { fireKey(HidKeyMap.KEY_DELETE, 112) }
                DeckKeyButton("Home", Modifier.weight(1f), "key_home") { fireKey(0x4A.toByte(), 122) }
                DeckKeyButton("End", Modifier.weight(1f), "key_end") { fireKey(0x4D.toByte(), 123) }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DeckKeyButton("PgUp", Modifier.weight(1f), "key_pgup") { fireKey(HidKeyMap.KEY_PAGE_UP, 92) }
                DeckKeyButton("PgDn", Modifier.weight(1f), "key_pgdn") { fireKey(HidKeyMap.KEY_PAGE_DOWN, 93) }
                DeckKeyButton("F11", Modifier.weight(1f), "key_f11") { fireKey(HidKeyMap.KEY_F11, 141) }
            }
        }
    }
}

@Composable
private fun DeckModifierChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String
) {
    FilterChip(
        selected = active,
        onClick = onClick,
        label = { Text(label, maxLines = 1, softWrap = false) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(tag)
    )
}

@Composable
private fun DeckKeyButton(
    label: String,
    modifier: Modifier = Modifier,
    tag: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(tag)
    ) {
        Text(label, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun DeckComboChip(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Text(label, maxLines = 1, softWrap = false)
    }
}
