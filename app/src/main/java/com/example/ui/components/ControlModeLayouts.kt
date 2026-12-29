package com.example.ui.components

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.icons.filled.Apps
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
import com.example.ui.icons.filled.RotateRight
import com.example.ui.icons.filled.Slideshow
import com.example.ui.icons.filled.Speed
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Touchpad
import com.example.ui.icons.filled.Tv
import com.example.ui.icons.filled.ViewCarousel

/**
 * Layouts for the Mouse / Trackpad control mode.
 * Top-level cycling toggles between Trackpad and Air Mouse; the remaining variants
 * (Standard, Precision, Left-Hand, Clickpad, Presenter) are Touchpad options.
 */
enum class MouseLayoutVariant(
    val id: String,
    @param:StringRes val labelRes: Int
) {
    DIRECT_TOUCH("direct_touch", R.string.stream_input_touch),
    TRACKPAD("trackpad", R.string.mouse_layout_trackpad),
    AIR_MOUSE("air_mouse", R.string.mouse_layout_air_mouse),
    PRECISION("precision", R.string.mouse_layout_precision),
    LEFT_HAND("left_hand", R.string.mouse_layout_left_hand),
    CLICKPAD("clickpad", R.string.mouse_layout_clickpad),
    PRESENTER("presenter", R.string.mouse_layout_presenter),
    DRAWING_TABLET("drawing_tablet", R.string.mouse_layout_drawing_tablet),
    CAD_3D("cad_3d", R.string.mouse_layout_cad_3d);

    val isTouchpadOption: Boolean
        get() = this != AIR_MOUSE && this != DIRECT_TOUCH

    fun iconVector(): ImageVector = when (this) {
        DIRECT_TOUCH -> Icons.Filled.TouchApp
        TRACKPAD -> Icons.Filled.Touchpad
        AIR_MOUSE -> Icons.Filled.Mouse
        PRECISION -> Icons.Filled.CenterFocusStrong
        LEFT_HAND -> Icons.Filled.SwapHoriz
        CLICKPAD -> Icons.Filled.Touchpad
        PRESENTER -> Icons.Filled.Slideshow
        DRAWING_TABLET -> Icons.Filled.Edit
        CAD_3D -> Icons.Filled.RotateRight
    }

    fun next(): MouseLayoutVariant = entries[(ordinal + 1) % entries.size]

    companion object {
        const val MIN_SLOTS = 2
        const val MAX_SLOTS = 5
        val DEFAULT_SLOTS: List<MouseLayoutVariant> = listOf(TRACKPAD, AIR_MOUSE)
        val STREAM_DEFAULT_SLOTS: List<MouseLayoutVariant> = listOf(DIRECT_TOUCH, TRACKPAD, AIR_MOUSE)
        val CONTROL_OPTIONS: List<MouseLayoutVariant>
            get() = entries.filter { it != DIRECT_TOUCH }

        val TOUCHPAD_OPTIONS: List<MouseLayoutVariant> = listOf(
            TRACKPAD,
            PRECISION,
            LEFT_HAND,
            CLICKPAD,
            PRESENTER,
            DRAWING_TABLET,
            CAD_3D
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
    NUMPAD("numpad", R.string.kb_layout_numpad),
    STREAM_DECK("stream_deck", R.string.kb_layout_stream_deck);

    fun iconVector(): ImageVector = when (this) {
        LIVE -> Icons.Filled.Keyboard
        MECHANICAL -> Icons.Filled.DeveloperBoard
        T9 -> Icons.Filled.Pin
        ARROWS -> Icons.Filled.SwapHoriz
        FKEYS -> Icons.Filled.Code
        NUMPAD -> Icons.Filled.GridView
        STREAM_DECK -> Icons.Filled.Apps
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
    SLIDES("slides", R.string.media_layout_slides),
    JOG_WHEEL("jog_wheel", R.string.media_layout_jog_wheel);

    fun iconVector(): ImageVector = when (this) {
        REMOTE -> Icons.Filled.PlayCircle
        MULTIMEDIA -> Icons.Filled.DesktopWindows
        MINIMAL_TV -> Icons.Filled.Tv
        SOUNDBAR -> Icons.Filled.GraphicEq
        STREAMING -> Icons.Filled.LiveTv
        SLIDES -> Icons.Filled.Slideshow
        JOG_WHEEL -> Icons.Filled.Speed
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
private const val KEY_MOUSE_QUICK_SLOTS = "mouse_quick_slots"
private const val KEY_KB_QUICK_SLOTS = "kb_quick_slots"
private const val KEY_MEDIA_QUICK_SLOTS = "media_quick_slots"

private const val KEY_STREAM_MOUSE_QUICK_SLOTS = "stream_mouse_quick_slots"

fun loadMouseQuickSlots(context: Context): List<MouseLayoutVariant> {
    val raw = context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_MOUSE_QUICK_SLOTS, null)
        ?.split(',')
        ?.mapNotNull { id -> MouseLayoutVariant.entries.firstOrNull { it.id == id.trim() && it != MouseLayoutVariant.DIRECT_TOUCH } }
        ?.distinct()
        ?.take(MouseLayoutVariant.MAX_SLOTS)
    return if (raw != null && raw.size >= MouseLayoutVariant.MIN_SLOTS) {
        raw
    } else {
        MouseLayoutVariant.DEFAULT_SLOTS
    }
}

fun saveMouseQuickSlots(context: Context, slots: List<MouseLayoutVariant>) {
    val clean = slots.distinct().filter { it != MouseLayoutVariant.DIRECT_TOUCH }.take(MouseLayoutVariant.MAX_SLOTS)
        .ifEmpty { MouseLayoutVariant.DEFAULT_SLOTS }
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_MOUSE_QUICK_SLOTS, clean.joinToString(",") { it.id })
        .apply()
}

fun loadStreamMouseQuickSlots(context: Context): List<MouseLayoutVariant> {
    val raw = context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_STREAM_MOUSE_QUICK_SLOTS, null)
        ?.split(',')
        ?.mapNotNull { id -> MouseLayoutVariant.entries.firstOrNull { it.id == id.trim() } }
        ?.distinct()
        ?.take(MouseLayoutVariant.MAX_SLOTS)
    return if (raw != null && raw.size >= MouseLayoutVariant.MIN_SLOTS) {
        raw
    } else {
        MouseLayoutVariant.STREAM_DEFAULT_SLOTS
    }
}

fun saveStreamMouseQuickSlots(context: Context, slots: List<MouseLayoutVariant>) {
    val clean = slots.distinct().take(MouseLayoutVariant.MAX_SLOTS)
        .ifEmpty { MouseLayoutVariant.STREAM_DEFAULT_SLOTS }
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_STREAM_MOUSE_QUICK_SLOTS, clean.joinToString(",") { it.id })
        .apply()
}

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
private const val KEY_T9_SECONDARY_LANGUAGE = "t9_secondary_language"
private const val KEY_IME_KEYBOARD_MODE = "ime_keyboard_mode"
private const val KEY_IME_KEYBOARD_SIZE = "ime_keyboard_size"
private const val KEY_IME_HAPTICS_ENABLED = "ime_haptics_enabled"
private const val KEY_IME_NUMBER_ROW = "ime_number_row"
private const val KEY_IME_SWIPE_TO_WRITE = "ime_swipe_to_write"
private const val KEY_IME_SWIPE_TO_CONTROL = "ime_swipe_to_control"
private const val KEY_IME_SWIPE_CURSOR = "ime_swipe_cursor"
private const val KEY_IME_SHOW_CURSOR_BAR = "ime_show_cursor_bar"
private const val KEY_IME_QWERTY_LAYOUT = "ime_qwerty_layout"
private const val KEY_IME_HANDED_MODE = "ime_handed_mode"
private const val KEY_IME_AUTO_CAP = "ime_auto_cap"
private const val KEY_IME_SMART_PUNCTUATION = "ime_smart_punctuation"
private const val KEY_IME_SWAP_STAR_HASH = "ime_swap_star_hash"
private const val KEY_CONTROLLER_SKIN = "controller_skin"
private const val KEY_CONTROLLER_TACTILE_PRESS = "controller_tactile_press"

enum class ImeKeyboardMode(val id: String, val label: String) {
    MECH_QWERTY("mech_qwerty", "Mech QWERTY"),
    KEYPAD_3X4("keypad_3x4", "Keypad"),
    SURETYPE("suretype", "SureType");

    companion object {
        fun fromId(id: String?): ImeKeyboardMode =
            entries.firstOrNull { it.id == id || it.name == id } ?: MECH_QWERTY
    }
}

enum class ImeKeyboardSize(
    val id: String,
    val shortLabel: String,
    val scale: Float
) {
    COMPACT("compact", "S", 0.88f),
    NORMAL("normal", "M", 1.00f),
    LARGE("large", "L", 1.14f),
    EXTRA_LARGE("extra_large", "XL", 1.28f);

    companion object {
        fun fromId(id: String?): ImeKeyboardSize =
            entries.firstOrNull { it.id == id || it.name == id } ?: NORMAL
    }
}

enum class ImeQwertyLayout(val id: String, val shortLabel: String) {
    AUTO("auto", "Auto"),
    QWERTY("qwerty", "QWERTY"),
    TURKISH_Q("tr_q", "TR-Q"),
    QWERTZ("qwertz", "QWERTZ"),
    AZERTY("azerty", "AZERTY"),
    SPANISH("es_qwerty", "ES-Ñ");

    fun resolveFor(language: T9Language): ImeQwertyLayout = if (this != AUTO) this else when (language) {
        T9Language.TR -> TURKISH_Q
        T9Language.DE -> QWERTZ
        T9Language.FR -> AZERTY
        T9Language.ES -> SPANISH
        T9Language.EN -> QWERTY
    }

    companion object {
        fun fromId(id: String?): ImeQwertyLayout =
            entries.firstOrNull { it.id == id || it.name == id } ?: AUTO
    }
}

enum class ImeHandedMode(val id: String) {
    FULL("full"),
    LEFT("left"),
    RIGHT("right");

    companion object {
        fun fromId(id: String?): ImeHandedMode =
            entries.firstOrNull { it.id == id || it.name == id } ?: FULL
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

fun loadT9SecondaryLanguage(context: Context): T9Language? {
    val raw = context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_T9_SECONDARY_LANGUAGE, null) ?: return null
    if (raw.isBlank() || raw == "NONE") return null
    return T9Language.entries.firstOrNull { it.name == raw || it.code.equals(raw, ignoreCase = true) }
}

fun saveT9SecondaryLanguage(context: Context, language: T9Language?) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_T9_SECONDARY_LANGUAGE, language?.name ?: "NONE")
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

fun loadImeKeyboardSize(context: Context): ImeKeyboardSize {
    val raw = context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_IME_KEYBOARD_SIZE, null)
    return ImeKeyboardSize.fromId(raw)
}

fun saveImeKeyboardSize(context: Context, size: ImeKeyboardSize) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_IME_KEYBOARD_SIZE, size.id)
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

fun loadImeSwipeToWrite(context: Context): Boolean =
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_IME_SWIPE_TO_WRITE, true)

fun saveImeSwipeToWrite(context: Context, enabled: Boolean) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_IME_SWIPE_TO_WRITE, enabled)
        .apply()
}

fun loadImeSwipeToControl(context: Context): Boolean =
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_IME_SWIPE_TO_CONTROL, true)

fun saveImeSwipeToControl(context: Context, enabled: Boolean) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_IME_SWIPE_TO_CONTROL, enabled)
        .apply()
}

fun loadImeSwipeCursor(context: Context): Boolean =
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_IME_SWIPE_CURSOR, true)

fun saveImeSwipeCursor(context: Context, enabled: Boolean) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_IME_SWIPE_CURSOR, enabled)
        .apply()
}

fun loadImeShowCursorBar(context: Context): Boolean =
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_IME_SHOW_CURSOR_BAR, true)

fun saveImeShowCursorBar(context: Context, enabled: Boolean) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_IME_SHOW_CURSOR_BAR, enabled)
        .apply()
}

fun loadImeQwertyLayout(context: Context): ImeQwertyLayout =
    ImeQwertyLayout.fromId(
        context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_IME_QWERTY_LAYOUT, null)
    )

fun saveImeQwertyLayout(context: Context, layout: ImeQwertyLayout) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_IME_QWERTY_LAYOUT, layout.id)
        .apply()
}

fun loadImeHandedMode(context: Context): ImeHandedMode =
    ImeHandedMode.fromId(
        context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_IME_HANDED_MODE, null)
    )

fun saveImeHandedMode(context: Context, mode: ImeHandedMode) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_IME_HANDED_MODE, mode.id)
        .apply()
}

fun loadImeAutoCap(context: Context): Boolean =
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_IME_AUTO_CAP, true)

fun saveImeAutoCap(context: Context, enabled: Boolean) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_IME_AUTO_CAP, enabled)
        .apply()
}

fun loadImeSmartPunctuation(context: Context): Boolean =
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_IME_SMART_PUNCTUATION, true)

fun saveImeSmartPunctuation(context: Context, enabled: Boolean) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_IME_SMART_PUNCTUATION, enabled)
        .apply()
}

fun loadImeSwapStarHash(context: Context): Boolean =
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_IME_SWAP_STAR_HASH, false)

fun saveImeSwapStarHash(context: Context, enabled: Boolean) {
    context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_IME_SWAP_STAR_HASH, enabled)
        .apply()
}


@Composable
internal fun <T> QuickSlotsPickerDialog(
    title: String,
    hint: String,
    allOptions: List<T>,
    selectedSlots: List<T>,
    defaultSlots: List<T>,
    minSlots: Int,
    maxSlots: Int,
    optionId: (T) -> String,
    optionLabel: @Composable (T) -> String,
    optionIcon: (T) -> ImageVector,
    optionTagPrefix: String,
    tagPrefix: String,
    onSave: (List<T>) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(selectedSlots) {
        mutableStateOf(selectedSlots.distinct().take(maxSlots))
    }
    val canSave = draft.size >= minSlots

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.ViewCarousel,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.slots_count_fmt, draft.size, maxSlots),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (canSave) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Live tap-to-cycle preview strip
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.slots_cycle_order_label),
                            style = MaterialTheme.typography.labelSmall,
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
                            if (draft.isEmpty()) {
                                Text(
                                    text = "Pick at least $minSlots",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            } else {
                                draft.forEachIndexed { idx, slot ->
                                    if (idx > 0) {
                                        Text(
                                            text = "→",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${idx + 1}.",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Icon(
                                                imageVector = optionIcon(slot),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = optionLabel(slot),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2-column selectable option cards
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    allOptions.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { slot ->
                                val orderIndex = draft.indexOf(slot)
                                val isSelected = orderIndex >= 0
                                val atMax = draft.size >= maxSlots && !isSelected
                                Surface(
                                    onClick = {
                                        draft = when {
                                            isSelected -> draft - slot
                                            draft.size < maxSlots -> draft + slot
                                            else -> draft
                                        }
                                    },
                                    enabled = !atMax,
                                    shape = RoundedCornerShape(14.dp),
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                                        atMax -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)
                                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 50.dp)
                                        .testTag("${optionTagPrefix}${optionId(slot)}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = optionIcon(slot),
                                            contentDescription = null,
                                            tint = when {
                                                isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                                atMax -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = optionLabel(slot),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                                atMax -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isSelected) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                            ) {
                                                Text(
                                                    text = "${orderIndex + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Box(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { draft = defaultSlots },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}_reset_btn")
                    ) {
                        Text(stringResource(R.string.action_default))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (canSave) onSave(draft) },
                enabled = canSave,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${tagPrefix}_save_btn")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${tagPrefix}_cancel_btn")
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun MouseQuickSlotsDialog(
    selectedSlots: List<MouseLayoutVariant>,
    onSave: (List<MouseLayoutVariant>) -> Unit,
    onDismiss: () -> Unit,
    includeDirectTouch: Boolean = false
) {
    val options = if (includeDirectTouch) MouseLayoutVariant.entries else MouseLayoutVariant.CONTROL_OPTIONS
    val defaults = if (includeDirectTouch) MouseLayoutVariant.STREAM_DEFAULT_SLOTS else MouseLayoutVariant.DEFAULT_SLOTS
    QuickSlotsPickerDialog(
        title = stringResource(R.string.mouse_slots_dialog_title),
        hint = stringResource(
            R.string.mouse_slots_dialog_hint,
            MouseLayoutVariant.MIN_SLOTS,
            MouseLayoutVariant.MAX_SLOTS
        ),
        allOptions = options,
        selectedSlots = selectedSlots,
        defaultSlots = defaults,
        minSlots = MouseLayoutVariant.MIN_SLOTS,
        maxSlots = MouseLayoutVariant.MAX_SLOTS,
        optionId = { it.id },
        optionLabel = { stringResource(it.labelRes) },
        optionIcon = { it.iconVector() },
        optionTagPrefix = "mouse_slot_option_",
        tagPrefix = "mouse_slots",
        onSave = onSave,
        onDismiss = onDismiss
    )
}

@Composable
fun KeyboardQuickSlotsDialog(
    selectedSlots: List<KeyboardLayoutVariant>,
    onSave: (List<KeyboardLayoutVariant>) -> Unit,
    onDismiss: () -> Unit
) {
    QuickSlotsPickerDialog(
        title = stringResource(R.string.kb_slots_dialog_title),
        hint = stringResource(
            R.string.kb_slots_dialog_hint,
            KeyboardLayoutVariant.MIN_SLOTS,
            KeyboardLayoutVariant.MAX_SLOTS
        ),
        allOptions = KeyboardLayoutVariant.entries,
        selectedSlots = selectedSlots,
        defaultSlots = KeyboardLayoutVariant.DEFAULT_SLOTS,
        minSlots = KeyboardLayoutVariant.MIN_SLOTS,
        maxSlots = KeyboardLayoutVariant.MAX_SLOTS,
        optionId = { it.id },
        optionLabel = { stringResource(it.labelRes) },
        optionIcon = { it.iconVector() },
        optionTagPrefix = "kb_slot_option_",
        tagPrefix = "kb_slots",
        onSave = onSave,
        onDismiss = onDismiss
    )
}

@Composable
fun MediaQuickSlotsDialog(
    selectedSlots: List<MediaLayoutVariant>,
    onSave: (List<MediaLayoutVariant>) -> Unit,
    onDismiss: () -> Unit
) {
    QuickSlotsPickerDialog(
        title = stringResource(R.string.media_slots_dialog_title),
        hint = stringResource(
            R.string.media_slots_dialog_hint,
            MediaLayoutVariant.MIN_SLOTS,
            MediaLayoutVariant.MAX_SLOTS
        ),
        allOptions = MediaLayoutVariant.entries,
        selectedSlots = selectedSlots,
        defaultSlots = MediaLayoutVariant.DEFAULT_SLOTS,
        minSlots = MediaLayoutVariant.MIN_SLOTS,
        maxSlots = MediaLayoutVariant.MAX_SLOTS,
        optionId = { it.id },
        optionLabel = { stringResource(it.labelRes) },
        optionIcon = { it.iconVector() },
        optionTagPrefix = "media_slot_option_",
        tagPrefix = "media_slots",
        onSave = onSave,
        onDismiss = onDismiss
    )
}
