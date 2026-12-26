package com.example.ime

import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ImeKeyboardMode
import com.example.ui.components.KeypadInputSystem
import com.example.ui.components.MechKeycapTheme
import com.example.ui.components.MechSwitchSound
import com.example.ui.components.MechT9Keypad
import com.example.ui.components.MechanicalSoundEngine
import com.example.ui.components.T9Language
import com.example.ui.components.T9ShiftState
import com.example.ui.components.nextShiftStateOnTap
import com.example.ui.components.resolveColors
import com.example.ui.components.ResolvedKeycapColors
import com.example.ui.theme.MonoTextStyle

private enum class ImeQwertyLayer {
    ALPHA,
    SYMBOLS_1,
    SYMBOLS_2
}

private data class ImeKey(
    val label: String,
    val output: String = label,
    val weight: Float = 1f,
    val isMod: Boolean = false,
    val isAccent: Boolean = false,
    val action: String? = null
)

@Composable
fun DockLinkImeKeyboardView(
    imeMode: ImeKeyboardMode,
    onImeModeChange: (ImeKeyboardMode) -> Unit,
    keypadSystem: KeypadInputSystem,
    onKeypadSystemChange: (KeypadInputSystem) -> Unit,
    language: T9Language,
    onLanguageChange: (T9Language) -> Unit,
    switchSound: MechSwitchSound,
    onSwitchSoundChange: (MechSwitchSound) -> Unit,
    keycapTheme: MechKeycapTheme,
    onKeycapThemeChange: (MechKeycapTheme) -> Unit,
    hapticsEnabled: Boolean,
    onToggleHaptics: (Boolean) -> Unit,
    showNumberRow: Boolean,
    onToggleNumberRow: (Boolean) -> Unit,
    enterLabel: String,
    onCommitText: (String) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit,
    onSendKeyCode: (Int) -> Unit,
    onPasteClipboard: () -> Unit,
    onOpenImePicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var shiftState by remember { mutableStateOf(T9ShiftState.OFF) }
    var lastShiftTapMs by remember { mutableLongStateOf(0L) }
    var qwertyLayer by remember { mutableStateOf(ImeQwertyLayer.ALPHA) }
    var soundMenuOpen by remember { mutableStateOf(false) }
    var themeMenuOpen by remember { mutableStateOf(false) }

    fun feedback() {
        if (hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        MechanicalSoundEngine.play(switchSound)
    }

    val resolvedTheme = keycapTheme.resolveColors()
    val boardBg = resolvedTheme.modSkirt

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(boardBg)
            .navigationBarsPadding()
            .padding(horizontal = 5.dp, vertical = 6.dp)
            .testTag("docklink_ime_root"),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Top toolbar: Mode toggle · Sound · Theme · Lang · Haptics · Picker
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ImeToolbarChip(
                label = if (imeMode == ImeKeyboardMode.MECH_QWERTY) "Mech" else "Keypad",
                theme = resolvedTheme,
                highlighted = true,
                onClick = {
                    feedback()
                    val next = if (imeMode == ImeKeyboardMode.MECH_QWERTY) {
                        ImeKeyboardMode.KEYPAD_3X4
                    } else {
                        ImeKeyboardMode.MECH_QWERTY
                    }
                    onImeModeChange(next)
                },
                tag = "ime_mode_chip"
            )
            Box {
                ImeToolbarChip(
                    label = switchSound.label.removePrefix("MX ").replace("Buckling Spring", "Spring").replace("Holy Pandas", "Pandas"),
                    theme = resolvedTheme,
                    onClick = { soundMenuOpen = true },
                    tag = "ime_sound_chip"
                )
                DropdownMenu(expanded = soundMenuOpen, onDismissRequest = { soundMenuOpen = false }) {
                    MechSwitchSound.entries.forEach { opt ->
                        DropdownMenuItem(
                            text = { Text(opt.label) },
                            onClick = {
                                onSwitchSoundChange(opt)
                                soundMenuOpen = false
                            }
                        )
                    }
                }
            }
            Box {
                ImeToolbarChip(
                    label = keycapTheme.label,
                    theme = resolvedTheme,
                    swatch = resolvedTheme.accentFace,
                    onClick = { themeMenuOpen = true },
                    tag = "ime_theme_chip"
                )
                DropdownMenu(expanded = themeMenuOpen, onDismissRequest = { themeMenuOpen = false }) {
                    MechKeycapTheme.entries.forEach { opt ->
                        val optSwatch = if (opt == MechKeycapTheme.DOCK) androidx.compose.material3.MaterialTheme.colorScheme.primary else opt.accentFace
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(optSwatch)
                                    )
                                    Text(opt.label)
                                }
                            },
                            onClick = {
                                onKeycapThemeChange(opt)
                                themeMenuOpen = false
                            }
                        )
                    }
                }
            }
            ImeToolbarChip(
                label = language.code,
                theme = resolvedTheme,
                onClick = {
                    feedback()
                    val all = T9Language.entries
                    onLanguageChange(all[(all.indexOf(language) + 1) % all.size])
                },
                tag = "ime_lang_chip"
            )
            ImeToolbarChip(
                label = if (hapticsEnabled) "Haptic" else "NoHap",
                theme = resolvedTheme,
                highlighted = hapticsEnabled,
                onClick = { onToggleHaptics(!hapticsEnabled) },
                tag = "ime_haptic_chip"
            )
            if (imeMode == ImeKeyboardMode.MECH_QWERTY) {
                ImeToolbarChip(
                    label = if (showNumberRow) "123+" else "123-",
                    theme = resolvedTheme,
                    highlighted = showNumberRow,
                    onClick = {
                        feedback()
                        onToggleNumberRow(!showNumberRow)
                    },
                    tag = "ime_numrow_chip"
                )
            }
            ImeToolbarChip(
                label = "⌨",
                theme = resolvedTheme,
                onClick = onOpenImePicker,
                tag = "ime_picker_chip"
            )
        }

        if (imeMode == ImeKeyboardMode.KEYPAD_3X4) {
            Box(modifier = Modifier.fillMaxWidth().height(320.dp)) {
                MechT9Keypad(
                    language = language,
                    onCycleLanguage = {
                        val all = T9Language.entries
                        onLanguageChange(all[(all.indexOf(language) + 1) % all.size])
                    },
                    shiftState = shiftState,
                    onShiftStateChange = { shiftState = it },
                    onKeyClickFeedback = { feedback() },
                    onCommitText = onCommitText,
                    onSendKey = { _, _, adb ->
                        when (adb) {
                            66 -> onEnter()
                            67 -> onBackspace()
                            else -> if (adb != null) onSendKeyCode(adb)
                        }
                    },
                    inputSystem = keypadSystem,
                    onInputSystemChange = onKeypadSystemChange,
                    theme = keycapTheme,
                    showSystemStrip = false,
                    enterLabel = enterLabel,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            // Cursor & clipboard micro-deck from Control tab
            Row(
                modifier = Modifier.fillMaxWidth().height(36.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    ImeKey("←", action = "LEFT"),
                    ImeKey("→", action = "RIGHT"),
                    ImeKey("Home", action = "HOME"),
                    ImeKey("End", action = "END"),
                    ImeKey("Paste", action = "PASTE")
                ).forEach { key ->
                    ImeMechKeycap(
                        label = key.label,
                        theme = resolvedTheme,
                        isMod = true,
                        isAccent = false,
                        latched = false,
                        onClick = {
                            feedback()
                            when (key.action) {
                                "LEFT" -> onSendKeyCode(KeyEvent.KEYCODE_DPAD_LEFT)
                                "RIGHT" -> onSendKeyCode(KeyEvent.KEYCODE_DPAD_RIGHT)
                                "HOME" -> onSendKeyCode(KeyEvent.KEYCODE_MOVE_HOME)
                                "END" -> onSendKeyCode(KeyEvent.KEYCODE_MOVE_END)
                                "PASTE" -> onPasteClipboard()
                            }
                        },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }

            val rows = remember(qwertyLayer, shiftState, showNumberRow, enterLabel) {
                buildImeRows(qwertyLayer, shiftState, showNumberRow, enterLabel)
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().height(49.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        row.forEach { key ->
                            val isShiftLatched = key.action == "SHIFT" && shiftState != T9ShiftState.OFF
                            ImeMechKeycap(
                                label = key.label,
                                theme = resolvedTheme,
                                isMod = key.isMod,
                                isAccent = key.isAccent,
                                latched = isShiftLatched,
                                onClick = {
                                    feedback()
                                    when (key.action) {
                                        "SHIFT" -> {
                                            val now = SystemClock.uptimeMillis()
                                            shiftState = nextShiftStateOnTap(shiftState, now, lastShiftTapMs)
                                            lastShiftTapMs = now
                                        }
                                        "BKSP" -> onBackspace()
                                        "ENTER" -> onEnter()
                                        "SPACE" -> onCommitText(" ")
                                        "LAYER_SYM1" -> qwertyLayer = ImeQwertyLayer.SYMBOLS_1
                                        "LAYER_SYM2" -> qwertyLayer = ImeQwertyLayer.SYMBOLS_2
                                        "LAYER_ALPHA" -> qwertyLayer = ImeQwertyLayer.ALPHA
                                        else -> {
                                            onCommitText(key.output)
                                            if (shiftState == T9ShiftState.SHIFT && key.output.any { it.isLetter() }) {
                                                shiftState = T9ShiftState.OFF
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.weight(key.weight).fillMaxHeight()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImeToolbarChip(
    label: String,
    theme: ResolvedKeycapColors,
    highlighted: Boolean = false,
    swatch: androidx.compose.ui.graphics.Color? = null,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) theme.accentFace else theme.modFace,
        border = BorderStroke(1.dp, if (highlighted) theme.accentSkirt else theme.alphaSkirt.copy(alpha = 0.55f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 34.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (swatch != null) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(swatch)
                )
            }
            Text(
                text = label,
                style = MonoTextStyle.copy(fontSize = 11.sp),
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                color = if (highlighted) theme.accentInk else theme.modInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ImeMechKeycap(
    label: String,
    theme: ResolvedKeycapColors,
    isMod: Boolean,
    isAccent: Boolean,
    latched: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val travelY by animateDpAsState(targetValue = if (pressed || latched) 2.dp else 0.dp, label = "imeKeyTravel")

    val skirt = when {
        isAccent || latched -> theme.accentSkirt
        isMod -> theme.modSkirt
        else -> theme.alphaSkirt
    }
    val face = when {
        isAccent || latched -> theme.accentFace
        isMod -> theme.modFace
        else -> theme.alphaFace
    }
    val ink = when {
        isAccent || latched -> theme.accentInk
        isMod -> theme.modInk
        else -> theme.alphaInk
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(skirt)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(start = 1.dp, end = 1.dp, top = 1.dp, bottom = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(y = travelY)
                .clip(RoundedCornerShape(6.dp))
                .background(face),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = if (label.length > 2) 12.sp else 17.sp,
                fontWeight = if (isAccent || !isMod) FontWeight.SemiBold else FontWeight.Medium,
                color = ink,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun buildImeRows(
    layer: ImeQwertyLayer,
    shiftState: T9ShiftState,
    showNumberRow: Boolean,
    enterLabel: String
): List<List<ImeKey>> {
    val upper = shiftState != T9ShiftState.OFF
    fun letter(ch: Char) = ImeKey(if (upper) ch.uppercaseChar().toString() else ch.toString())

    val numberRow = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { ImeKey(it) }

    return when (layer) {
        ImeQwertyLayer.ALPHA -> buildList {
            if (showNumberRow) add(numberRow)
            add("qwertyuiop".map { letter(it) })
            add("asdfghjkl".map { letter(it) })
            add(buildList {
                add(ImeKey(if (shiftState == T9ShiftState.CAPS_LOCK) "⇪" else "⇧", weight = 1.45f, isMod = true, action = "SHIFT"))
                addAll("zxcvbnm".map { letter(it) })
                add(ImeKey("⌫", weight = 1.45f, isMod = true, action = "BKSP"))
            })
            add(
                listOf(
                    ImeKey("?123", weight = 1.4f, isMod = true, action = "LAYER_SYM1"),
                    ImeKey(",", weight = 0.9f, isMod = true),
                    ImeKey("Space", output = " ", weight = 4.2f, action = "SPACE"),
                    ImeKey(".", weight = 0.9f, isMod = true),
                    ImeKey(enterLabel, weight = 1.6f, isAccent = true, action = "ENTER")
                )
            )
        }
        ImeQwertyLayer.SYMBOLS_1 -> listOf(
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { ImeKey(it) },
            listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/").map { ImeKey(it) },
            buildList {
                add(ImeKey("=\\<", weight = 1.45f, isMod = true, action = "LAYER_SYM2"))
                addAll(listOf("*", "\"", "'", ":", ";", "!", "?").map { ImeKey(it) })
                add(ImeKey("⌫", weight = 1.45f, isMod = true, action = "BKSP"))
            },
            listOf(
                ImeKey("ABC", weight = 1.4f, isMod = true, action = "LAYER_ALPHA"),
                ImeKey(",", weight = 0.9f, isMod = true),
                ImeKey("Space", output = " ", weight = 4.2f, action = "SPACE"),
                ImeKey(".", weight = 0.9f, isMod = true),
                ImeKey(enterLabel, weight = 1.6f, isAccent = true, action = "ENTER")
            )
        )
        ImeQwertyLayer.SYMBOLS_2 -> listOf(
            listOf("~", "`", "|", "•", "√", "π", "÷", "×", "¶", "△").map { ImeKey(it) },
            listOf("£", "¢", "€", "¥", "^", "°", "=", "{", "}", "\\").map { ImeKey(it) },
            buildList {
                add(ImeKey("?123", weight = 1.45f, isMod = true, action = "LAYER_SYM1"))
                addAll(listOf("%", "©", "®", "™", "✓", "[", "]").map { ImeKey(it) })
                add(ImeKey("⌫", weight = 1.45f, isMod = true, action = "BKSP"))
            },
            listOf(
                ImeKey("ABC", weight = 1.4f, isMod = true, action = "LAYER_ALPHA"),
                ImeKey("<", weight = 0.9f, isMod = true),
                ImeKey("Space", output = " ", weight = 4.2f, action = "SPACE"),
                ImeKey(">", weight = 0.9f, isMod = true),
                ImeKey(enterLabel, weight = 1.6f, isAccent = true, action = "ENTER")
            )
        )
    }
}
