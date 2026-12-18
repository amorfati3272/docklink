package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Keyboard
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.HidKeyMap
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan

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
                        tint = SignalCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Keyboard",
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
                        label = { Text("Live", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("keyboard_mode_live_chip")
                    )
                    FilterChip(
                        selected = batchMode,
                        onClick = { batchMode = true },
                        label = { Text("Paste", maxLines = 1, softWrap = false) },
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

            // Optional OS / Ctrl / Alt / Shift Modifier Row pinned at the TOP above keyboard input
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

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val ctrl = BluetoothHidController.MOD_CTRL
                        val alt = BluetoothHidController.MOD_ALT
                        val meta = BluetoothHidController.MOD_META
                        DeckComboChip("Copy") {
                            if (isBluetoothHid) onSendKey(0x06, ctrl, null) else onSendKey(null, 0, 278)
                        }
                        DeckComboChip("Paste") {
                            if (isBluetoothHid) onSendKey(0x19, ctrl, null) else onSendKey(null, 0, 279)
                        }
                        DeckComboChip("Cut") {
                            if (isBluetoothHid) onSendKey(0x1B, ctrl, null) else onSendKey(null, 0, 277)
                        }
                        DeckComboChip("Undo") {
                            if (isBluetoothHid) onSendKey(0x1D, ctrl, null) else onSendKey(null, 0, 113)
                        }
                        DeckComboChip("Alt+Tab") {
                            if (isBluetoothHid) onSendKey(HidKeyMap.KEY_TAB, alt, null) else onSendKey(null, 0, 187)
                        }
                        DeckComboChip("OS+D") {
                            if (isBluetoothHid) onSendKey(0x07, meta, null) else onSendKey(null, 0, 3)
                        }
                    }
                }
            }

            if (!batchMode) {
                // Live Keyboard Surface: sends each keystroke immediately
                OutlinedTextField(
                    value = liveInput,
                    onValueChange = { next ->
                        val raw = next.text
                        when {
                            raw.isEmpty() -> {
                                // User tapped Backspace on the sentinel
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
                    placeholder = { Text("Tap here to type live on target...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = { fireKey(HidKeyMap.KEY_ENTER, 66) }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(liveFocusRequester)
                        .testTag("control_keyboard_input")
                )
            } else {
                // Batch / Paste mode for sending full URLs or multi-character snippets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = batchDraft,
                        onValueChange = { batchDraft = it },
                        placeholder = { Text("Paste or enter snippet...") },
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
                            contentDescription = "Paste from clipboard",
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
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send text")
                    }
                }
            }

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
            selectedContainerColor = SignalCyan,
            selectedLabelColor = ObsidianBg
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
private fun DeckComboChip(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        modifier = Modifier.heightIn(min = 48.dp)
    ) {
        Text(label, maxLines = 1, softWrap = false)
    }
}
