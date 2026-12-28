package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.HidKeyMap
import com.example.ui.icons.filled.OrientationSwitch
import com.example.ui.theme.MonoTextStyle
import androidx.compose.ui.platform.LocalContext

enum class DockKeyboardMode {
    LIVE,
    MECHANICAL,
    T9
}

internal enum class MechLayout(val label: String) {
    COMPACT_75("Compact 75%"),
    CLASSIC_75("Classic 75%"),
    STANDARD_65("Standard 65%"),
    HHKB_60("HHKB 60%"),
    INLINE_75("Inline 75%")
}

enum class MechSwitchSound(val label: String, val freqHz: Double, val clicky: Boolean, val heavy: Boolean) {
    OFF("Off", 0.0, false, false),
    MX_BROWN("MX Browns", 480.0, false, false),
    HOLY_PANDA("Holy Pandas", 620.0, false, true),
    ALPACAS("Alpacas", 360.0, false, false),
    MX_BLACK("MX Blacks", 300.0, false, true),
    MX_BLUE("MX Blues", 1650.0, true, false),
    BUCKLING("Buckling Spring", 1980.0, true, true),
    BLUE_ALPS("Blue Alps", 1420.0, true, true)
}

enum class MechKeycapTheme(
    val label: String,
    val alphaFace: Color,
    val alphaSkirt: Color,
    val alphaInk: Color,
    val modFace: Color,
    val modSkirt: Color,
    val modInk: Color,
    val accentFace: Color,
    val accentSkirt: Color,
    val accentInk: Color
) {
    DOCK(
        "Dock",
        Color(0xFF1E222A), Color(0xFF101318), Color(0xFFEAF0F6),
        Color(0xFF14181F), Color(0xFF0A0C10), Color(0xFFC5D0DC),
        Color(0xFF39D2FF), Color(0xFF168CB3), Color(0xFF07131A)
    ),
    BLUSH(
        "Blush",
        Color(0xFFF2ECEB), Color(0xFFCBBDBB), Color(0xFF3E3131),
        Color(0xFF302B2C), Color(0xFF1A1617), Color(0xFFEDE4E3),
        Color(0xFFE4A79A), Color(0xFFB5786C), Color(0xFF281A18)
    ),
    ESPRESSO(
        "Espresso",
        Color(0xFFECE2D4), Color(0xFFC0B19B), Color(0xFF3A2D22),
        Color(0xFF533F2E), Color(0xFF31241A), Color(0xFFF4EBDF),
        Color(0xFFD59B62), Color(0xFFA06B38), Color(0xFF23170D)
    ),
    CLASSIC(
        "Classic",
        Color(0xFFF0F1F3), Color(0xFFC2C6CC), Color(0xFF252930),
        Color(0xFF4B525E), Color(0xFF2E333B), Color(0xFFF4F6F9),
        Color(0xFFD93E3E), Color(0xFF962121), Color(0xFFFFFFFF)
    ),
    OBSIDIAN(
        "Obsidian",
        Color(0xFF31353D), Color(0xFF1B1E24), Color(0xFFE5EAF2),
        Color(0xFF22252B), Color(0xFF121418), Color(0xFFAAB4C4),
        Color(0xFF4F8FF7), Color(0xFF2B59AD), Color(0xFFFFFFFF)
    ),
    TERMINAL(
        "Terminal",
        Color(0xFF141A15), Color(0xFF0A0E0B), Color(0xFF4ADE80),
        Color(0xFF1C261D), Color(0xFF0D130E), Color(0xFF86EFAC),
        Color(0xFF22C55E), Color(0xFF15803D), Color(0xFF052E16)
    ),
    BOTANICAL(
        "Botanical",
        Color(0xFFEBEFE9), Color(0xFFC2CCC0), Color(0xFF263329),
        Color(0xFF3B5241), Color(0xFF223026), Color(0xFFE8F0E9),
        Color(0xFF7FA98F), Color(0xFF4E785E), Color(0xFF122117)
    ),
    OCEAN(
        "Ocean",
        Color(0xFFE6EEF4), Color(0xFFB7C9D6), Color(0xFF172936),
        Color(0xFF1C3B52), Color(0xFF0F2331), Color(0xFFE0EEF7),
        Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFF082F49)
    ),
    SUNSET(
        "Sunset",
        Color(0xFFF6EBE5), Color(0xFFD2B9AC), Color(0xFF3E261E),
        Color(0xFF56322B), Color(0xFF331B16), Color(0xFFF9EAE4),
        Color(0xFFFB7185), Color(0xFFBE123C), Color(0xFFFFFFFF)
    )
}

data class ResolvedKeycapColors(
    val alphaFace: Color,
    val alphaSkirt: Color,
    val alphaInk: Color,
    val modFace: Color,
    val modSkirt: Color,
    val modInk: Color,
    val accentFace: Color,
    val accentSkirt: Color,
    val accentInk: Color
)

@Composable
fun MechKeycapTheme.resolveColors(): ResolvedKeycapColors {
    return if (this == MechKeycapTheme.DOCK) {
        val cs = MaterialTheme.colorScheme
        ResolvedKeycapColors(
            alphaFace = cs.surfaceContainerHigh,
            alphaSkirt = cs.outlineVariant,
            alphaInk = cs.onSurface,
            modFace = cs.surfaceContainer,
            modSkirt = cs.surfaceContainerLowest,
            modInk = cs.onSurfaceVariant,
            accentFace = cs.primary,
            accentSkirt = cs.primaryContainer,
            accentInk = cs.onPrimary
        )
    } else {
        ResolvedKeycapColors(
            alphaFace = alphaFace,
            alphaSkirt = alphaSkirt,
            alphaInk = alphaInk,
            modFace = modFace,
            modSkirt = modSkirt,
            modInk = modInk,
            accentFace = accentFace,
            accentSkirt = accentSkirt,
            accentInk = accentInk
        )
    }
}

private enum class MechKeyRole { ALPHA, MOD, ACCENT }

private data class MechKey(
    val label: String,
    val shiftLabel: String? = null,
    val widthUnits: Float = 1f,
    val hidUsage: Byte? = null,
    val adbKey: Int? = null,
    val role: MechKeyRole = MechKeyRole.ALPHA,
    val modKind: String? = null
)

/**
 * Physical 3D-keycap mechanical keyboard mode plus T9 dialpad mode.
 * Includes 5 ANSI layouts, live Caps/Num/Scr LEDs, keycap themes, and synthesized switch sounds.
 */
@Composable
fun MechanicalKeyboardDeck(
    isBluetoothHid: Boolean,
    onSendKey: (hidUsage: Byte?, hidMods: Byte, adbKeyCode: Int?) -> Unit,
    onSendText: ((String) -> Unit)? = null,
    onRequestLandscape: (() -> Unit)? = null,
    onSwitchToLive: (() -> Unit)? = null,
    initialT9Mode: Boolean = false,
    t9Language: T9Language = T9Language.EN,
    onT9LanguageChange: ((T9Language) -> Unit)? = null,
    switchSound: MechSwitchSound? = null,
    onSwitchSoundChange: ((MechSwitchSound) -> Unit)? = null,
    keycapTheme: MechKeycapTheme? = null,
    onKeycapThemeChange: ((MechKeycapTheme) -> Unit)? = null,
    keypadInputSystem: KeypadInputSystem? = null,
    onKeypadInputSystemChange: ((KeypadInputSystem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    var localT9Language by remember { mutableStateOf(t9Language) }
    val activeT9Language = if (onT9LanguageChange != null) t9Language else localT9Language
    var localInputSystem by remember { mutableStateOf(loadKeypadInputSystem(context)) }
    val activeInputSystem = keypadInputSystem ?: localInputSystem
    var t9ShiftState by remember { mutableStateOf(T9ShiftState.OFF) }
    var layout by remember { mutableStateOf(MechLayout.COMPACT_75) }
    var localSwitchSound by remember { mutableStateOf(MechSwitchSound.MX_BROWN) }
    var localTheme by remember { mutableStateOf(MechKeycapTheme.BLUSH) }
    val activeSound = switchSound ?: localSwitchSound
    val activeTheme = keycapTheme ?: localTheme
    var layoutMenuOpen by remember { mutableStateOf(false) }
    var soundMenuOpen by remember { mutableStateOf(false) }
    var themeMenuOpen by remember { mutableStateOf(false) }

    var capsOn by remember { mutableStateOf(false) }
    var numOn by remember { mutableStateOf(true) }
    var scrOn by remember { mutableStateOf(false) }

    var ctrlHeld by remember { mutableStateOf(false) }
    var shiftHeld by remember { mutableStateOf(false) }
    var altHeld by remember { mutableStateOf(false) }
    var metaHeld by remember { mutableStateOf(false) }

    fun currentMods(): Byte {
        var m = 0
        if (ctrlHeld) m = m or BluetoothHidController.MOD_CTRL.toInt()
        if (shiftHeld) m = m or BluetoothHidController.MOD_SHIFT.toInt()
        if (altHeld) m = m or BluetoothHidController.MOD_ALT.toInt()
        if (metaHeld) m = m or BluetoothHidController.MOD_META.toInt()
        return m.toByte()
    }

    fun handleKey(key: MechKey) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        MechanicalSoundEngine.play(activeSound)
        when (key.modKind) {
            "CTRL" -> { ctrlHeld = !ctrlHeld; return }
            "SHIFT" -> { shiftHeld = !shiftHeld; return }
            "ALT" -> { altHeld = !altHeld; return }
            "META" -> { metaHeld = !metaHeld; return }
            "CAPS" -> {
                capsOn = !capsOn
                onSendKey(0x39.toByte(), 0, 115)
                return
            }
            "SCR" -> {
                scrOn = !scrOn
                onSendKey(0x47.toByte(), 0, 116)
                return
            }
            "NUM" -> {
                numOn = !numOn
                onSendKey(0x53.toByte(), 0, 143)
                return
            }
            "FN" -> return
        }
        val mods = currentMods()
        onSendKey(key.hidUsage, mods, key.adbKey)
        if (mods.toInt() != 0) {
            ctrlHeld = false
            shiftHeld = false
            altHeld = false
            metaHeld = false
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isPortrait = maxHeight > maxWidth
        if (initialT9Mode) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("mech_keyboard_t9_container"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().testTag("mech_keyboard_t9_header")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.kbd_t9_keypad_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LockLed("SHIFT", t9ShiftState == T9ShiftState.SHIFT)
                            LockLed("CAPS", t9ShiftState == T9ShiftState.CAPS_LOCK)
                        }
                    }
                }
                MechT9Keypad(
                    language = activeT9Language,
                    onCycleLanguage = {
                        val entries = T9Language.entries
                        val next = entries[(entries.indexOf(activeT9Language) + 1) % entries.size]
                        localT9Language = next
                        saveT9Language(context, next)
                        onT9LanguageChange?.invoke(next)
                    },
                    shiftState = t9ShiftState,
                    onShiftStateChange = { t9ShiftState = it },
                    onKeyClickFeedback = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        MechanicalSoundEngine.play(activeSound)
                    },
                    onCommitText = { text ->
                        if (onSendText != null) {
                            onSendText(text)
                        } else {
                            text.forEach { ch ->
                                val (usage, mods, adb) = charToHidOrAdb(ch)
                                onSendKey(usage, mods, adb)
                            }
                        }
                    },
                    onSendKey = onSendKey,
                    inputSystem = activeInputSystem,
                    onInputSystemChange = { next ->
                        localInputSystem = next
                        saveKeypadInputSystem(context, next)
                        onKeypadInputSystemChange?.invoke(next)
                    },
                    theme = activeTheme,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }
            return@BoxWithConstraints
        }

        val rows = remember(layout, isPortrait) {
            if (isPortrait) buildMechNumpadRows() else buildMechRows(layout)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag("mechanical_keyboard_deck"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top bar: CAPS / NUM / SCR LEDs + (Layout in landscape) + Switch Sound + Keycap Theme selectors
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LockLed("CAPS", capsOn)
                    LockLed("NUM", numOn)
                    LockLed("SCR", scrOn)
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isPortrait && onRequestLandscape != null) {
                        Surface(
                            onClick = onRequestLandscape,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("mech_rotate_landscape_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.OrientationSwitch,
                                    contentDescription = stringResource(R.string.custom_orient_landscape),
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = stringResource(R.string.custom_orient_landscape),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (!isPortrait) {
                        Box {
                            MechToolbarChip(layout.label, { layoutMenuOpen = true }, "mech_layout_chip")
                            DropdownMenu(expanded = layoutMenuOpen, onDismissRequest = { layoutMenuOpen = false }) {
                                MechLayout.entries.forEach { opt ->
                                    DropdownMenuItem(
                                        text = { Text(opt.label) },
                                        onClick = { layout = opt; layoutMenuOpen = false }
                                    )
                                }
                            }
                        }
                    }
                    Box {
                        MechToolbarChip(activeSound.label, { soundMenuOpen = true }, "mech_sound_chip")
                        DropdownMenu(expanded = soundMenuOpen, onDismissRequest = { soundMenuOpen = false }) {
                            MechSwitchSound.entries.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt.label) },
                                    onClick = {
                                        localSwitchSound = opt
                                        onSwitchSoundChange?.invoke(opt)
                                        soundMenuOpen = false
                                        MechanicalSoundEngine.play(opt)
                                    }
                                )
                            }
                        }
                    }
                    Box {
                        MechToolbarChip(activeTheme.label, { themeMenuOpen = true }, "mech_theme_chip")
                        DropdownMenu(expanded = themeMenuOpen, onDismissRequest = { themeMenuOpen = false }) {
                            MechKeycapTheme.entries.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt.label) },
                                    onClick = {
                                        localTheme = opt
                                        onKeycapThemeChange?.invoke(opt)
                                        themeMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Outer mechanical frame: tactile Numpad in portrait, full ANSI keyboard in landscape
            val resolvedTheme = activeTheme.resolveColors()
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = resolvedTheme.modSkirt,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .let { base -> if (isPortrait) base.testTag("mech_numpad_deck") else base }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (isPortrait) 8.dp else 6.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isPortrait) 6.dp else 4.dp)
                ) {
                    rows.forEach { rowKeys ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(if (isPortrait) 6.dp else 3.dp)
                        ) {
                            rowKeys.forEach { key ->
                                val modLatched = when (key.modKind) {
                                    "CTRL" -> ctrlHeld
                                    "SHIFT" -> shiftHeld
                                    "ALT" -> altHeld
                                    "META" -> metaHeld
                                    "CAPS" -> capsOn
                                    "NUM" -> numOn
                                    else -> false
                                }
                                val keyTag = if (isPortrait) {
                                    "mech_numpad_key_${key.label.lowercase().replace(' ', '_')}"
                                } else {
                                    null
                                }
                                MechKeycap(
                                    key = key,
                                    theme = activeTheme,
                                    latched = modLatched,
                                    showUpper = if (isPortrait) {
                                        !numOn
                                    } else {
                                        shiftHeld || (capsOn && key.label.length == 1 && key.label[0].isLetter())
                                    },
                                    largeLegend = isPortrait,
                                    onClick = { handleKey(key) },
                                    modifier = Modifier
                                        .weight(key.widthUnits)
                                        .fillMaxHeight()
                                        .let { m -> if (keyTag != null) m.testTag(keyTag) else m }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LockLed(label: String, active: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (active) Color(0xFF4ADE80) else MaterialTheme.colorScheme.outlineVariant)
        )
        Text(
            text = label,
            style = MonoTextStyle.copy(fontSize = 10.sp),
            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MechToolbarChip(label: String, onClick: () -> Unit, tag: String) {
    DockCompactLabelButton(
        label = label,
        onClick = onClick,
        modifier = Modifier.testTag(tag)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MechanicalKeyboardTunePanel(
    switchSound: MechSwitchSound,
    onSelectSound: (MechSwitchSound) -> Unit,
    keycapTheme: MechKeycapTheme,
    onSelectTheme: (MechKeycapTheme) -> Unit,
    showModifiers: Boolean,
    onToggleShowModifiers: (Boolean) -> Unit,
    activeKeyboardMode: DockKeyboardMode = DockKeyboardMode.MECHANICAL,
    onSelectKeyboardMode: ((DockKeyboardMode) -> Unit)? = null,
    t9Language: T9Language = T9Language.EN,
    onSelectT9Language: ((T9Language) -> Unit)? = null,
    keypadInputSystem: KeypadInputSystem = KeypadInputSystem.T9,
    onSelectKeypadInputSystem: ((KeypadInputSystem) -> Unit)? = null,
    onOpenImeSetup: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("mech_keyboard_tune_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.kbd_sound_and_theme),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onOpenImeSetup != null) {
                        androidx.compose.material3.FilledTonalButton(
                            onClick = onOpenImeSetup,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("mech_tune_open_ime_btn")
                        ) {
                            Text(
                                text = stringResource(R.string.ime_open_setup_short),
                                style = MonoTextStyle.copy(fontSize = 11.sp),
                                maxLines = 1
                            )
                        }
                    }
                    androidx.compose.material3.FilterChip(
                        selected = showModifiers,
                        onClick = { onToggleShowModifiers(!showModifiers) },
                        label = {
                            Text(
                                text = stringResource(
                                    if (showModifiers) R.string.kbd_modifiers_on else R.string.kbd_modifiers
                                ),
                                style = MonoTextStyle.copy(fontSize = 11.sp),
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("mech_tune_modifiers_chip")
                    )
                }
            }
            if (onSelectKeyboardMode != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.kbd_label),
                        style = MonoTextStyle.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(42.dp)
                    )
                    DockKeyboardMode.entries.forEach { mode ->
                        val modeLabel = when (mode) {
                            DockKeyboardMode.LIVE -> stringResource(R.string.control_mode_live)
                            DockKeyboardMode.MECHANICAL -> stringResource(R.string.control_mode_mechanical)
                            DockKeyboardMode.T9 -> stringResource(R.string.control_mode_t9)
                        }
                        androidx.compose.material3.FilterChip(
                            selected = activeKeyboardMode == mode,
                            onClick = { onSelectKeyboardMode(mode) },
                            label = {
                                Text(
                                    text = modeLabel,
                                    style = MonoTextStyle.copy(fontSize = 11.sp),
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("mech_tune_kbd_${mode.name.lowercase()}")
                        )
                    }
                }
            }
            if (activeKeyboardMode == DockKeyboardMode.T9 && onSelectT9Language != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.control_mode_t9),
                        style = MonoTextStyle.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(48.dp)
                    )
                    T9Language.entries.forEach { lang ->
                        androidx.compose.material3.FilterChip(
                            selected = t9Language == lang,
                            onClick = { onSelectT9Language(lang) },
                            label = {
                                Text(
                                    text = "${lang.code} · ${lang.nativeLabel}",
                                    style = MonoTextStyle.copy(fontSize = 11.sp),
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("mech_tune_t9_lang_${lang.code.lowercase()}")
                        )
                    }
                }
                if (onSelectKeypadInputSystem != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.kbd_system_short),
                            style = MonoTextStyle.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(42.dp)
                        )
                        KeypadInputSystem.entries.forEach { sys ->
                            androidx.compose.material3.FilterChip(
                                selected = keypadInputSystem == sys,
                                onClick = { onSelectKeypadInputSystem(sys) },
                                label = {
                                    Text(
                                        text = sys.shortLabel,
                                        style = MonoTextStyle.copy(fontSize = 11.sp),
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("mech_tune_sys_${sys.id}")
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.kbd_sound),
                    style = MonoTextStyle.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(42.dp)
                )
                MechSwitchSound.entries.forEach { option ->
                    val shortLabel = option.label
                        .removePrefix("MX ")
                        .replace("Buckling Spring", "Spring")
                        .replace("Holy Pandas", "Pandas")
                        .replace("Blue Alps", "Alps")
                    androidx.compose.material3.FilterChip(
                        selected = switchSound == option,
                        onClick = {
                            onSelectSound(option)
                            MechanicalSoundEngine.play(option)
                        },
                        label = {
                            Text(
                                text = shortLabel,
                                style = MonoTextStyle.copy(fontSize = 11.sp),
                                maxLines = 1
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("mech_tune_sound_${option.name.lowercase()}")
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.kbd_theme),
                    style = MonoTextStyle.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(42.dp)
                )
                MechKeycapTheme.entries.forEach { option ->
                    androidx.compose.material3.FilterChip(
                        selected = keycapTheme == option,
                        onClick = { onSelectTheme(option) },
                        label = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (option == MechKeycapTheme.DOCK) MaterialTheme.colorScheme.primary
                                            else option.accentFace
                                        )
                                )
                                Text(
                                    text = option.label,
                                    style = MonoTextStyle.copy(fontSize = 11.sp),
                                    maxLines = 1
                                )
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("mech_tune_theme_${option.name.lowercase()}")
                    )
                }
            }
        }
    }
}

private fun charToHidOrAdb(ch: Char): Triple<Byte?, Byte, Int?> {
    val shift = BluetoothHidController.MOD_SHIFT
    val lower = ch.lowercaseChar()
    if (lower in 'a'..'z') {
        val offset = lower - 'a'
        return Triple((0x04 + offset).toByte(), if (ch.isUpperCase()) shift else 0, 29 + offset)
    }
    if (ch in '1'..'9') {
        val offset = ch - '1'
        return Triple((0x1E + offset).toByte(), 0, 8 + offset)
    }
    return when (ch) {
        '0' -> Triple(0x27.toByte(), 0, 7)
        '.' -> Triple(0x37.toByte(), 0, 56)
        ',' -> Triple(0x36.toByte(), 0, 55)
        '?' -> Triple(0x38.toByte(), shift, 76)
        '!' -> Triple(0x1E.toByte(), shift, 8)
        '@' -> Triple(0x1F.toByte(), shift, 9)
        else -> Triple(HidKeyMap.KEY_SPACE, 0, 62)
    }
}

@Composable
private fun MechKeycap(
    key: MechKey,
    theme: MechKeycapTheme,
    latched: Boolean,
    showUpper: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    largeLegend: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val travelY by animateDpAsState(targetValue = if (pressed || latched) 2.dp else 0.dp, label = "keyTravel")

    val resolved = theme.resolveColors()
    val skirt = when (key.role) {
        MechKeyRole.ACCENT -> resolved.accentSkirt
        MechKeyRole.MOD -> resolved.modSkirt
        MechKeyRole.ALPHA -> resolved.alphaSkirt
    }
    val face = when {
        latched -> resolved.accentFace
        key.role == MechKeyRole.ACCENT -> resolved.accentFace
        key.role == MechKeyRole.MOD -> resolved.modFace
        else -> resolved.alphaFace
    }
    val ink = when {
        latched -> resolved.accentInk
        key.role == MechKeyRole.ACCENT -> resolved.accentInk
        key.role == MechKeyRole.MOD -> resolved.modInk
        else -> resolved.alphaInk
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (largeLegend) 8.dp else 5.dp))
            .background(skirt)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(
                start = if (largeLegend) 2.dp else 1.dp,
                end = if (largeLegend) 2.dp else 1.dp,
                top = if (largeLegend) 2.dp else 1.dp,
                bottom = if (largeLegend) 5.dp else 3.dp
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(y = travelY)
                .clip(RoundedCornerShape(if (largeLegend) 7.dp else 4.dp))
                .background(face),
            contentAlignment = Alignment.Center
        ) {
            if (key.shiftLabel != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(
                        text = if (largeLegend) key.label else key.shiftLabel,
                        fontSize = if (largeLegend) 20.sp else 7.sp,
                        lineHeight = if (largeLegend) 22.sp else 8.sp,
                        fontWeight = if (largeLegend) FontWeight.SemiBold else FontWeight.Normal,
                        color = ink.copy(
                            alpha = if (largeLegend) {
                                if (showUpper) 0.55f else 1f
                            } else {
                                if (showUpper) 1f else 0.55f
                            }
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = if (largeLegend) key.shiftLabel else key.label,
                        fontSize = if (largeLegend) 10.sp else 10.sp,
                        lineHeight = if (largeLegend) 12.sp else 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = ink.copy(
                            alpha = if (largeLegend) {
                                if (showUpper) 1f else 0.6f
                            } else {
                                if (showUpper) 0.55f else 1f
                            }
                        ),
                        maxLines = 1
                    )
                }
            } else {
                val display = if (key.label.length == 1 && key.label[0].isLetter() && showUpper) key.label.uppercase() else key.label
                Text(
                    text = display,
                    fontSize = if (largeLegend) {
                        if (key.label.length > 2) 13.sp else 20.sp
                    } else {
                        if (key.label.length > 4) 8.sp else 10.sp
                    },
                    fontWeight = if (key.role == MechKeyRole.ACCENT || (largeLegend && key.role == MechKeyRole.ALPHA)) FontWeight.Bold else FontWeight.Medium,
                    color = ink,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

private fun alphaKey(ch: Char, usage: Byte, adb: Int) = MechKey(ch.toString(), null, 1f, usage, adb, MechKeyRole.ALPHA)

private fun buildMechNumpadRows(): List<List<MechKey>> = listOf(
    listOf(
        MechKey("Num", null, 1f, 0x53.toByte(), 143, MechKeyRole.MOD, "NUM"),
        MechKey("/", null, 1f, 0x54.toByte(), 154, MechKeyRole.MOD),
        MechKey("*", null, 1f, 0x55.toByte(), 155, MechKeyRole.MOD),
        MechKey("−", null, 1f, 0x56.toByte(), 156, MechKeyRole.MOD)
    ),
    listOf(
        MechKey("7", "Home", 1f, 0x5F.toByte(), 151, MechKeyRole.ALPHA),
        MechKey("8", "↑", 1f, 0x60.toByte(), 152, MechKeyRole.ALPHA),
        MechKey("9", "PgUp", 1f, 0x61.toByte(), 153, MechKeyRole.ALPHA),
        MechKey("+", null, 1f, 0x57.toByte(), 157, MechKeyRole.MOD)
    ),
    listOf(
        MechKey("4", "←", 1f, 0x5C.toByte(), 148, MechKeyRole.ALPHA),
        MechKey("5", null, 1f, 0x5D.toByte(), 149, MechKeyRole.ALPHA),
        MechKey("6", "→", 1f, 0x5E.toByte(), 150, MechKeyRole.ALPHA),
        MechKey("Bksp", null, 1f, HidKeyMap.KEY_BACKSPACE, 67, MechKeyRole.MOD)
    ),
    listOf(
        MechKey("1", "End", 1f, 0x59.toByte(), 145, MechKeyRole.ALPHA),
        MechKey("2", "↓", 1f, 0x5A.toByte(), 146, MechKeyRole.ALPHA),
        MechKey("3", "PgDn", 1f, 0x5B.toByte(), 147, MechKeyRole.ALPHA),
        MechKey("Esc", null, 1f, HidKeyMap.KEY_ESC, 111, MechKeyRole.ACCENT)
    ),
    listOf(
        MechKey("0", "Ins", 2f, 0x62.toByte(), 144, MechKeyRole.ALPHA),
        MechKey(".", "Del", 1f, 0x63.toByte(), 158, MechKeyRole.ALPHA),
        MechKey("Enter", null, 1f, 0x58.toByte(), 160, MechKeyRole.ACCENT)
    )
)

private fun buildMechRows(layout: MechLayout): List<List<MechKey>> {
    val includeFnRow = layout != MechLayout.STANDARD_65 && layout != MechLayout.HHKB_60
    val includeNavCol = layout != MechLayout.HHKB_60

    val fnRow = listOf(
        MechKey("Esc", null, 1.1f, HidKeyMap.KEY_ESC, 111, MechKeyRole.ACCENT),
        MechKey("F1", null, 1f, 0x3A, 131, MechKeyRole.MOD),
        MechKey("F2", null, 1f, 0x3B, 132, MechKeyRole.MOD),
        MechKey("F3", null, 1f, 0x3C, 133, MechKeyRole.MOD),
        MechKey("F4", null, 1f, 0x3D, 134, MechKeyRole.MOD),
        MechKey("F5", null, 1f, 0x3E, 135, MechKeyRole.MOD),
        MechKey("F6", null, 1f, 0x3F, 136, MechKeyRole.MOD),
        MechKey("F7", null, 1f, 0x40, 137, MechKeyRole.MOD),
        MechKey("F8", null, 1f, 0x41, 138, MechKeyRole.MOD),
        MechKey("F9", null, 1f, 0x42, 139, MechKeyRole.MOD),
        MechKey("F10", null, 1f, 0x43, 140, MechKeyRole.MOD),
        MechKey("F11", null, 1f, 0x44, 141, MechKeyRole.MOD),
        MechKey("F12", null, 1f, 0x45, 142, MechKeyRole.MOD),
        MechKey("Del", null, 1.1f, HidKeyMap.KEY_DELETE, 112, MechKeyRole.MOD)
    )

    val numRow = buildList {
        if (!includeFnRow) add(MechKey("Esc", null, 1f, HidKeyMap.KEY_ESC, 111, MechKeyRole.ACCENT))
        else add(MechKey("`", "~", 1f, 0x35, 68, MechKeyRole.MOD))
        add(MechKey("1", "!", 1f, 0x1E, 8))
        add(MechKey("2", "@", 1f, 0x1F, 9))
        add(MechKey("3", "#", 1f, 0x20, 10))
        add(MechKey("4", "$", 1f, 0x21, 11))
        add(MechKey("5", "%", 1f, 0x22, 12))
        add(MechKey("6", "^", 1f, 0x23, 13))
        add(MechKey("7", "&", 1f, 0x24, 14))
        add(MechKey("8", "*", 1f, 0x25, 15))
        add(MechKey("9", "(", 1f, 0x26, 16))
        add(MechKey("0", ")", 1f, 0x27, 7))
        add(MechKey("-", "_", 1f, 0x2D, 69))
        add(MechKey("=", "+", 1f, 0x2E, 70))
        add(MechKey("Bksp", null, if (layout == MechLayout.HHKB_60) 1.5f else 1.85f, HidKeyMap.KEY_BACKSPACE, 67, MechKeyRole.MOD))
        if (includeNavCol) add(MechKey("Home", null, 1.05f, 0x4A.toByte(), 122, MechKeyRole.MOD))
    }

    val qwertyRow = buildList {
        add(MechKey("Tab", null, 1.45f, HidKeyMap.KEY_TAB, 61, MechKeyRole.MOD))
        add(alphaKey('q', 0x14, 45))
        add(alphaKey('w', 0x1A, 51))
        add(alphaKey('e', 0x08, 33))
        add(alphaKey('r', 0x15, 46))
        add(alphaKey('t', 0x17, 48))
        add(alphaKey('y', 0x1C, 53))
        add(alphaKey('u', 0x18, 49))
        add(alphaKey('i', 0x0C, 37))
        add(alphaKey('o', 0x12, 43))
        add(alphaKey('p', 0x13, 44))
        add(MechKey("[", "{", 1f, 0x2F, 71))
        add(MechKey("]", "}", 1f, 0x30, 72))
        add(MechKey("\\", "|", 1.4f, 0x31, 73))
        if (includeNavCol) add(MechKey("PgUp", null, 1.05f, HidKeyMap.KEY_PAGE_UP, 92, MechKeyRole.MOD))
    }

    val homeRow = buildList {
        add(MechKey(if (layout == MechLayout.HHKB_60) "Ctrl" else "Caps", null, 1.75f, if (layout == MechLayout.HHKB_60) null else 0x39.toByte(), if (layout == MechLayout.HHKB_60) 113 else 115, MechKeyRole.MOD, if (layout == MechLayout.HHKB_60) "CTRL" else "CAPS"))
        add(alphaKey('a', 0x04, 29))
        add(alphaKey('s', 0x16, 47))
        add(alphaKey('d', 0x07, 32))
        add(alphaKey('f', 0x09, 34))
        add(alphaKey('g', 0x0A, 35))
        add(alphaKey('h', 0x0B, 36))
        add(alphaKey('j', 0x0D, 38))
        add(alphaKey('k', 0x0E, 39))
        add(alphaKey('l', 0x0F, 40))
        add(MechKey(";", ":", 1f, 0x33, 74))
        add(MechKey("'", "\"", 1f, 0x34, 75))
        add(MechKey("Enter", null, 2.15f, HidKeyMap.KEY_ENTER, 66, MechKeyRole.ACCENT))
        if (includeNavCol) add(MechKey("PgDn", null, 1.05f, HidKeyMap.KEY_PAGE_DOWN, 93, MechKeyRole.MOD))
    }

    val zRow = buildList {
        add(MechKey("Shift", null, 2.15f, null, 59, MechKeyRole.MOD, "SHIFT"))
        add(alphaKey('z', 0x1D, 54))
        add(alphaKey('x', 0x1B, 52))
        add(alphaKey('c', 0x06, 31))
        add(alphaKey('v', 0x19, 50))
        add(alphaKey('b', 0x05, 30))
        add(alphaKey('n', 0x11, 42))
        add(alphaKey('m', 0x10, 41))
        add(MechKey(",", "<", 1f, 0x36, 55))
        add(MechKey(".", ">", 1f, 0x37, 56))
        add(MechKey("/", "?", 1f, 0x38, 76))
        add(MechKey("Shift", null, 1.65f, null, 60, MechKeyRole.MOD, "SHIFT"))
        if (layout != MechLayout.HHKB_60) {
            add(MechKey("↑", null, 1f, HidKeyMap.KEY_UP, 19, MechKeyRole.ACCENT))
            add(MechKey("End", null, 1.05f, 0x4D.toByte(), 123, MechKeyRole.MOD))
        } else {
            add(MechKey("Fn", null, 1.05f, null, null, MechKeyRole.MOD, "FN"))
        }
    }

    val bottomRow = buildList {
        add(MechKey("Ctrl", null, 1.25f, null, 113, MechKeyRole.MOD, "CTRL"))
        add(MechKey("Win", null, 1.2f, null, 117, MechKeyRole.MOD, "META"))
        add(MechKey("Alt", null, 1.2f, null, 57, MechKeyRole.MOD, "ALT"))
        add(MechKey("", null, if (layout == MechLayout.HHKB_60) 6.6f else 5.8f, HidKeyMap.KEY_SPACE, 62, MechKeyRole.ALPHA))
        add(MechKey("Alt", null, 1.15f, null, 58, MechKeyRole.MOD, "ALT"))
        add(MechKey("Fn", null, 1.1f, null, null, MechKeyRole.MOD, "FN"))
        if (layout != MechLayout.HHKB_60) {
            add(MechKey("Ctrl", null, 1.1f, null, 114, MechKeyRole.MOD, "CTRL"))
            add(MechKey("←", null, 1f, HidKeyMap.KEY_LEFT, 21, MechKeyRole.ACCENT))
            add(MechKey("↓", null, 1f, HidKeyMap.KEY_DOWN, 20, MechKeyRole.ACCENT))
            add(MechKey("→", null, 1f, HidKeyMap.KEY_RIGHT, 22, MechKeyRole.ACCENT))
        } else {
            add(MechKey("Win", null, 1.2f, null, 118, MechKeyRole.MOD, "META"))
        }
    }

    return buildList {
        if (includeFnRow) add(fnRow)
        add(numRow)
        add(qwertyRow)
        add(homeRow)
        add(zRow)
        add(bottomRow)
    }
}
