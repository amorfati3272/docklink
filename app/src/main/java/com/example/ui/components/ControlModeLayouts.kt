package com.example.ui.components

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.icons.filled.CenterFocusStrong
import com.example.ui.icons.filled.Code
import com.example.ui.icons.filled.DesktopWindows
import com.example.ui.icons.filled.DeveloperBoard
import com.example.ui.icons.filled.GraphicEq
import com.example.ui.icons.filled.GridView
import com.example.ui.icons.filled.Keyboard
import com.example.ui.icons.filled.LiveTv
import com.example.ui.icons.filled.Mouse
import com.example.ui.icons.filled.Pin
import com.example.ui.icons.filled.PlayCircle
import com.example.ui.icons.filled.Slideshow
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Touchpad
import com.example.ui.icons.filled.Tv

/**
 * Layouts for the Mouse / Trackpad control mode.
 * Top-level cycling toggles between Trackpad and Air Mouse; the remaining variants
 * (Standard, Precision, Left-Hand, Clickpad, Presenter) are Touchpad options.
 */
enum class MouseLayoutVariant(
    val id: String,
    @param:StringRes val labelRes: Int
) {
    TRACKPAD("trackpad", R.string.mouse_layout_trackpad),
    AIR_MOUSE("air_mouse", R.string.mouse_layout_air_mouse),
    PRECISION("precision", R.string.mouse_layout_precision),
    LEFT_HAND("left_hand", R.string.mouse_layout_left_hand),
    CLICKPAD("clickpad", R.string.mouse_layout_clickpad),
    PRESENTER("presenter", R.string.mouse_layout_presenter);

    val isTouchpadOption: Boolean
        get() = this != AIR_MOUSE

    fun iconVector(): ImageVector = when (this) {
        TRACKPAD -> Icons.Filled.Touchpad
        AIR_MOUSE -> Icons.Filled.Mouse
        PRECISION -> Icons.Filled.CenterFocusStrong
        LEFT_HAND -> Icons.Filled.SwapHoriz
        CLICKPAD -> Icons.Filled.TouchApp
        PRESENTER -> Icons.Filled.Slideshow
    }

    fun next(): MouseLayoutVariant = entries[(ordinal + 1) % entries.size]

    companion object {
        val TOUCHPAD_OPTIONS: List<MouseLayoutVariant> = listOf(
            TRACKPAD,
            PRECISION,
            LEFT_HAND,
            CLICKPAD,
            PRESENTER
        )

        fun fromId(id: String?): MouseLayoutVariant =
            entries.firstOrNull { it.id == id } ?: TRACKPAD
    }
}

/**
 * 6 selectable layouts for the Keyboard control mode.
 */
enum class KeyboardLayoutVariant(
    val id: String,
    @param:StringRes val labelRes: Int
) {
    LIVE("live", R.string.kb_layout_live),
    MECHANICAL("mechanical", R.string.kb_layout_mechanical),
    T9("t9", R.string.kb_layout_t9),
    ARROWS("arrows", R.string.kb_layout_arrows),
    FKEYS("fkeys", R.string.kb_layout_fkeys),
    NUMPAD("numpad", R.string.kb_layout_numpad);

    fun iconVector(): ImageVector = when (this) {
        LIVE -> Icons.Filled.Keyboard
        MECHANICAL -> Icons.Filled.DeveloperBoard
        T9 -> Icons.Filled.Pin
        ARROWS -> Icons.Filled.SwapHoriz
        FKEYS -> Icons.Filled.Code
        NUMPAD -> Icons.Filled.GridView
    }

    fun next(): KeyboardLayoutVariant = entries[(ordinal + 1) % entries.size]

    companion object {
        const val MIN_SLOTS = 2
        const val MAX_SLOTS = 5
        val DEFAULT_SLOTS: List<KeyboardLayoutVariant> = listOf(LIVE, MECHANICAL, T9)

        fun fromId(id: String?): KeyboardLayoutVariant =
            entries.firstOrNull { it.id == id } ?: LIVE
    }
}

/**
 * 6 selectable layouts for the Media / Remote control mode.
 */
enum class MediaLayoutVariant(
    val id: String,
    @param:StringRes val labelRes: Int
) {
    REMOTE("remote", R.string.media_layout_remote),
    MULTIMEDIA("multimedia", R.string.media_layout_multimedia),
    MINIMAL_TV("minimal_tv", R.string.media_layout_minimal_tv),
    SOUNDBAR("soundbar", R.string.media_layout_soundbar),
    STREAMING("streaming", R.string.media_layout_streaming),
    SLIDES("slides", R.string.media_layout_slides);

    fun iconVector(): ImageVector = when (this) {
        REMOTE -> Icons.Filled.PlayCircle
        MULTIMEDIA -> Icons.Filled.DesktopWindows
        MINIMAL_TV -> Icons.Filled.Tv
        SOUNDBAR -> Icons.Filled.GraphicEq
        STREAMING -> Icons.Filled.LiveTv
        SLIDES -> Icons.Filled.Slideshow
    }

    fun next(): MediaLayoutVariant = entries[(ordinal + 1) % entries.size]

    companion object {
        const val MIN_SLOTS = 2
        const val MAX_SLOTS = 5
        val DEFAULT_SLOTS: List<MediaLayoutVariant> = listOf(REMOTE, MULTIMEDIA, SLIDES)

        fun fromId(id: String?): MediaLayoutVariant =
            entries.firstOrNull { it.id == id } ?: REMOTE
    }
}

const val LAYOUT_PREFS_NAME = "docklink_control_mode_layouts"
private const val KEY_MOUSE_LAYOUT = "mouse_layout_variant"
private const val KEY_LAST_TOUCHPAD_LAYOUT = "last_touchpad_layout_variant"
private const val KEY_KB_LAYOUT = "kb_layout_variant"
private const val KEY_MEDIA_LAYOUT = "media_layout_variant"
private const val KEY_KB_QUICK_SLOTS = "kb_quick_slots"
private const val KEY_MEDIA_QUICK_SLOTS = "media_quick_slots"

fun loadMouseLayoutVariant(context: Context): MouseLayoutVariant =
    MouseLayoutVariant.fromId(
        context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MOUSE_LAYOUT, null)
    )

fun saveMouseLayoutVariant(context: Context, variant: MouseLayoutVariant) {
    val editor = context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_MOUSE_LAYOUT, variant.id)
    if (variant.isTouchpadOption) {
        editor.putString(KEY_LAST_TOUCHPAD_LAYOUT, variant.id)
    }
    editor.apply()
}

fun loadLastTouchpadVariant(context: Context): MouseLayoutVariant {
    val raw = context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_LAST_TOUCHPAD_LAYOUT, null)
    val parsed = MouseLayoutVariant.fromId(raw)
    return if (parsed.isTouchpadOption) parsed else MouseLayoutVariant.TRACKPAD
}

fun loadKeyboardLayoutVariant(context: Context): KeyboardLayoutVariant =
    KeyboardLayoutVariant.fromId(
        context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_KB_LAYOUT, null)
    )

fun saveKeyboardLayoutVariant(context: Context, variant: KeyboardLayoutVariant) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_KB_LAYOUT, variant.id)
        .apply()
}

fun loadMediaLayoutVariant(context: Context): MediaLayoutVariant =
    MediaLayoutVariant.fromId(
        context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MEDIA_LAYOUT, null)
    )

fun saveMediaLayoutVariant(context: Context, variant: MediaLayoutVariant) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_MEDIA_LAYOUT, variant.id)
        .apply()
}

fun loadKeyboardQuickSlots(context: Context): List<KeyboardLayoutVariant> {
    val raw = context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_KB_QUICK_SLOTS, null)
        ?.split(',')
        ?.mapNotNull { id -> KeyboardLayoutVariant.entries.firstOrNull { it.id == id.trim() } }
        ?.distinct()
        ?.take(KeyboardLayoutVariant.MAX_SLOTS)
    return if (raw != null && raw.size >= KeyboardLayoutVariant.MIN_SLOTS) {
        raw
    } else {
        KeyboardLayoutVariant.DEFAULT_SLOTS
    }
}

fun saveKeyboardQuickSlots(context: Context, slots: List<KeyboardLayoutVariant>) {
    val clean = slots.distinct().take(KeyboardLayoutVariant.MAX_SLOTS)
        .ifEmpty { KeyboardLayoutVariant.DEFAULT_SLOTS }
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_KB_QUICK_SLOTS, clean.joinToString(",") { it.id })
        .apply()
}

fun loadMediaQuickSlots(context: Context): List<MediaLayoutVariant> {
    val raw = context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_MEDIA_QUICK_SLOTS, null)
        ?.split(',')
        ?.mapNotNull { id -> MediaLayoutVariant.entries.firstOrNull { it.id == id.trim() } }
        ?.distinct()
        ?.take(MediaLayoutVariant.MAX_SLOTS)
    return if (raw != null && raw.size >= MediaLayoutVariant.MIN_SLOTS) {
        raw
    } else {
        MediaLayoutVariant.DEFAULT_SLOTS
    }
}

fun saveMediaQuickSlots(context: Context, slots: List<MediaLayoutVariant>) {
    val clean = slots.distinct().take(MediaLayoutVariant.MAX_SLOTS)
        .ifEmpty { MediaLayoutVariant.DEFAULT_SLOTS }
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_MEDIA_QUICK_SLOTS, clean.joinToString(",") { it.id })
        .apply()
}

private const val KEY_TOUCHPAD_BUTTON_LAYOUT = "touchpad_button_layout"
private const val KEY_MECH_SWITCH_SOUND = "mech_switch_sound"
private const val KEY_MECH_KEYCAP_THEME = "mech_keycap_theme"
private const val KEY_KEYPAD_INPUT_SYSTEM = "keypad_input_system"
private const val KEY_T9_LANGUAGE = "t9_language"
private const val KEY_IME_KEYBOARD_MODE = "ime_keyboard_mode"
private const val KEY_IME_HAPTICS_ENABLED = "ime_haptics_enabled"
private const val KEY_IME_NUMBER_ROW = "ime_number_row"
private const val KEY_CONTROLLER_SKIN = "controller_skin"
private const val KEY_CONTROLLER_TACTILE_PRESS = "controller_tactile_press"

enum class ImeKeyboardMode(val id: String, val label: String) {
    MECH_QWERTY("mech_qwerty", "Mech QWERTY"),
    KEYPAD_3X4("keypad_3x4", "Keypad");

    companion object {
        fun fromId(id: String?): ImeKeyboardMode =
            entries.firstOrNull { it.id == id || it.name == id } ?: MECH_QWERTY
    }
}

fun loadTouchpadButtonLayout(context: Context): TouchpadButtonLayout? {
    val raw = context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_TOUCHPAD_BUTTON_LAYOUT, null) ?: return null
    return TouchpadButtonLayout.entries.firstOrNull { it.name == raw }
}

fun saveTouchpadButtonLayout(context: Context, layout: TouchpadButtonLayout) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_TOUCHPAD_BUTTON_LAYOUT, layout.name)
        .apply()
}

fun loadMechSwitchSound(context: Context): MechSwitchSound {
    val raw = context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_MECH_SWITCH_SOUND, null)
    return MechSwitchSound.entries.firstOrNull { it.name == raw } ?: MechSwitchSound.MX_BROWN
}

fun saveMechSwitchSound(context: Context, sound: MechSwitchSound) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_MECH_SWITCH_SOUND, sound.name)
        .apply()
}

fun loadMechKeycapTheme(context: Context): MechKeycapTheme {
    val raw = context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_MECH_KEYCAP_THEME, null)
    return MechKeycapTheme.entries.firstOrNull { it.name == raw } ?: MechKeycapTheme.DOCK
}

fun saveMechKeycapTheme(context: Context, theme: MechKeycapTheme) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_MECH_KEYCAP_THEME, theme.name)
        .apply()
}

fun loadControllerSkin(context: Context): ControllerSkin {
    val raw = context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_CONTROLLER_SKIN, null)
    return ControllerSkin.entries.firstOrNull { it.id == raw || it.name == raw } ?: ControllerSkin.DOCK
}

fun saveControllerSkin(context: Context, skin: ControllerSkin) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_CONTROLLER_SKIN, skin.id)
        .apply()
}

fun loadControllerTactilePress(context: Context): Boolean =
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_CONTROLLER_TACTILE_PRESS, true)

fun saveControllerTactilePress(context: Context, enabled: Boolean) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_CONTROLLER_TACTILE_PRESS, enabled)
        .apply()
}

fun loadKeypadInputSystem(context: Context): KeypadInputSystem {
    val raw = context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_KEYPAD_INPUT_SYSTEM, null)
    return KeypadInputSystem.fromId(raw)
}

fun saveKeypadInputSystem(context: Context, system: KeypadInputSystem) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_KEYPAD_INPUT_SYSTEM, system.id)
        .apply()
}

fun loadT9Language(context: Context): T9Language {
    val raw = context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_T9_LANGUAGE, null)
    return T9Language.entries.firstOrNull { it.name == raw || it.code.equals(raw, ignoreCase = true) }
        ?: T9Language.EN
}

fun saveT9Language(context: Context, language: T9Language) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_T9_LANGUAGE, language.name)
        .apply()
}

fun loadImeKeyboardMode(context: Context): ImeKeyboardMode {
    val raw = context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_IME_KEYBOARD_MODE, null)
    return ImeKeyboardMode.fromId(raw)
}

fun saveImeKeyboardMode(context: Context, mode: ImeKeyboardMode) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_IME_KEYBOARD_MODE, mode.id)
        .apply()
}

fun loadImeHapticsEnabled(context: Context): Boolean =
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_IME_HAPTICS_ENABLED, true)

fun saveImeHapticsEnabled(context: Context, enabled: Boolean) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_IME_HAPTICS_ENABLED, enabled)
        .apply()
}

fun loadImeNumberRow(context: Context): Boolean =
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_IME_NUMBER_ROW, true)

fun saveImeNumberRow(context: Context, enabled: Boolean) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_IME_NUMBER_ROW, enabled)
        .apply()
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeyboardQuickSlotsDialog(
    selectedSlots: List<KeyboardLayoutVariant>,
    onSave: (List<KeyboardLayoutVariant>) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(selectedSlots) {
        mutableStateOf(selectedSlots.distinct().take(KeyboardLayoutVariant.MAX_SLOTS))
    }
    val canSave = draft.size >= KeyboardLayoutVariant.MIN_SLOTS

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.kb_slots_dialog_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(
                        R.string.kb_slots_dialog_hint,
                        KeyboardLayoutVariant.MIN_SLOTS,
                        KeyboardLayoutVariant.MAX_SLOTS
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    KeyboardLayoutVariant.entries.forEach { slot ->
                        val isSelected = slot in draft
                        val atMax = draft.size >= KeyboardLayoutVariant.MAX_SLOTS && !isSelected
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                draft = if (isSelected) draft - slot
                                else if (draft.size < KeyboardLayoutVariant.MAX_SLOTS) draft + slot
                                else draft
                            },
                            enabled = !atMax,
                            leadingIcon = {
                                Icon(
                                    imageVector = slot.iconVector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                val orderIndex = draft.indexOf(slot)
                                val label = stringResource(slot.labelRes)
                                Text(
                                    text = if (orderIndex >= 0) "${orderIndex + 1}. $label" else label,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("kb_slot_option_${slot.id}")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${draft.size} / ${KeyboardLayoutVariant.MAX_SLOTS}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = { draft = KeyboardLayoutVariant.DEFAULT_SLOTS },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("kb_slots_reset_btn")
                    ) {
                        Text(stringResource(R.string.action_default))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (canSave) onSave(draft) },
                enabled = canSave,
                modifier = Modifier.heightIn(min = 48.dp).testTag("kb_slots_save_btn")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp).testTag("kb_slots_cancel_btn")
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaQuickSlotsDialog(
    selectedSlots: List<MediaLayoutVariant>,
    onSave: (List<MediaLayoutVariant>) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(selectedSlots) {
        mutableStateOf(selectedSlots.distinct().take(MediaLayoutVariant.MAX_SLOTS))
    }
    val canSave = draft.size >= MediaLayoutVariant.MIN_SLOTS

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.media_slots_dialog_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(
                        R.string.media_slots_dialog_hint,
                        MediaLayoutVariant.MIN_SLOTS,
                        MediaLayoutVariant.MAX_SLOTS
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MediaLayoutVariant.entries.forEach { slot ->
                        val isSelected = slot in draft
                        val atMax = draft.size >= MediaLayoutVariant.MAX_SLOTS && !isSelected
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                draft = if (isSelected) draft - slot
                                else if (draft.size < MediaLayoutVariant.MAX_SLOTS) draft + slot
                                else draft
                            },
                            enabled = !atMax,
                            leadingIcon = {
                                Icon(
                                    imageVector = slot.iconVector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                val orderIndex = draft.indexOf(slot)
                                val label = stringResource(slot.labelRes)
                                Text(
                                    text = if (orderIndex >= 0) "${orderIndex + 1}. $label" else label,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("media_slot_option_${slot.id}")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${draft.size} / ${MediaLayoutVariant.MAX_SLOTS}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = { draft = MediaLayoutVariant.DEFAULT_SLOTS },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("media_slots_reset_btn")
                    ) {
                        Text(stringResource(R.string.action_default))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (canSave) onSave(draft) },
                enabled = canSave,
                modifier = Modifier.heightIn(min = 48.dp).testTag("media_slots_save_btn")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp).testTag("media_slots_cancel_btn")
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
