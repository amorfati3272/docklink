package com.example.ime

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.R
import com.example.ui.components.ImeHandedMode
import com.example.ui.components.ImeKeyboardMode
import com.example.ui.components.ImeKeyboardSize
import com.example.ui.components.ImeQwertyLayout
import com.example.ui.components.KeypadInputSystem
import com.example.ui.components.MechKeycapTheme
import com.example.ui.components.MechSwitchSound
import com.example.ui.components.ResolvedKeycapColors
import com.example.ui.components.T9Language
import com.example.ui.icons.filled.ContentPaste
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.SkipPrevious
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.theme.MonoTextStyle
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ImeToolbarChip(
    label: String,
    theme: ResolvedKeycapColors,
    highlighted: Boolean = false,
    swatch: Color? = null,
    icon: ImageVector? = null,
    contentDescription: String? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    tag: String
) {
    val shape = RoundedCornerShape(10.dp)
    Surface(
        shape = shape,
        color = if (highlighted) theme.accentFace else theme.modFace,
        border = BorderStroke(1.dp, if (highlighted) theme.accentSkirt else theme.alphaSkirt.copy(alpha = 0.55f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 34.dp)
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (label.isEmpty()) 8.dp else 9.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = if (highlighted) theme.accentInk else theme.modInk,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (swatch != null) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(swatch)
                )
            }
            if (label.isNotEmpty()) {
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
}

@Composable
internal fun ImeCursorUtilityBar(
    theme: ResolvedKeycapColors,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onHome: () -> Unit,
    onEnd: () -> Unit,
    onPaste: () -> Unit,
    onLongPressPaste: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = theme.modFace.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, theme.alphaSkirt.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .testTag("ime_cursor_utility_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CursorUtilityButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.ime_cursor_left),
                theme = theme,
                enableRepeat = true,
                onClick = onLeft,
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("ime_cursor_left")
            )
            CursorUtilityButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.ime_cursor_right),
                theme = theme,
                enableRepeat = true,
                onClick = onRight,
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("ime_cursor_right")
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(18.dp)
                    .background(theme.alphaSkirt.copy(alpha = 0.45f))
            )
            CursorUtilityButton(
                icon = Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.ime_cursor_home),
                theme = theme,
                onClick = onHome,
                modifier = Modifier.weight(0.92f).fillMaxHeight().testTag("ime_cursor_home")
            )
            CursorUtilityButton(
                icon = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.ime_cursor_end),
                theme = theme,
                onClick = onEnd,
                modifier = Modifier.weight(0.92f).fillMaxHeight().testTag("ime_cursor_end")
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(18.dp)
                    .background(theme.alphaSkirt.copy(alpha = 0.45f))
            )
            CursorUtilityButton(
                icon = Icons.Filled.ContentPaste,
                label = stringResource(R.string.ime_paste),
                contentDescription = stringResource(R.string.ime_paste),
                theme = theme,
                onClick = onPaste,
                onLongClick = onLongPressPaste,
                modifier = Modifier.weight(1.35f).fillMaxHeight().testTag("ime_cursor_paste")
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CursorUtilityButton(
    icon: ImageVector,
    contentDescription: String,
    theme: ResolvedKeycapColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    label: String? = null,
    enableRepeat: Boolean = false
) {
    var pressed by remember { mutableStateOf(false) }
    val latestClick by rememberUpdatedState(onClick)
    val shape = RoundedCornerShape(8.dp)
    val bg = if (pressed) theme.accentFace.copy(alpha = 0.28f) else theme.alphaFace.copy(alpha = 0.55f)
    val fg = if (pressed) theme.accentFace else theme.modInk

    val gestureMod = if (enableRepeat) {
        Modifier.pointerInput(Unit) {
            coroutineScope {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    latestClick()
                    val job = launch {
                        delay(340L)
                        while (true) {
                            latestClick()
                            delay(68L)
                        }
                    }
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val change = ev.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) break
                        }
                    } finally {
                        job.cancel()
                        pressed = false
                    }
                }
            }
        }
    } else {
        Modifier
    }

    if (enableRepeat) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(bg)
                .then(gestureMod),
            contentAlignment = Alignment.Center
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
                if (label != null) {
                    Text(
                        text = label,
                        style = MonoTextStyle.copy(fontSize = 11.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = fg,
                        maxLines = 1
                    )
                }
            }
        }
    } else if (onLongClick != null) {
        Surface(
            shape = shape,
            color = bg,
            modifier = modifier
                .clip(shape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        tint = fg,
                        modifier = Modifier.size(16.dp)
                    )
                    if (label != null) {
                        Text(
                            text = label,
                            style = MonoTextStyle.copy(fontSize = 11.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    } else {
        Surface(
            onClick = onClick,
            shape = shape,
            color = bg,
            modifier = modifier
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = contentDescription,
                            tint = fg,
                            modifier = Modifier.size(16.dp)
                        )
                        if (label != null) {
                            Text(
                                text = label,
                                style = MonoTextStyle.copy(fontSize = 11.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ImeQuickSettingsPanel(
    theme: ResolvedKeycapColors,
    imeMode: ImeKeyboardMode,
    onImeModeChange: (ImeKeyboardMode) -> Unit,
    imeSize: ImeKeyboardSize,
    onImeSizeChange: (ImeKeyboardSize) -> Unit,
    qwertyLayout: ImeQwertyLayout,
    onQwertyLayoutChange: (ImeQwertyLayout) -> Unit,
    handedMode: ImeHandedMode,
    onHandedModeChange: (ImeHandedMode) -> Unit,
    keypadSystem: KeypadInputSystem,
    onKeypadSystemChange: (KeypadInputSystem) -> Unit,
    language: T9Language,
    onLanguageChange: (T9Language) -> Unit,
    secondaryLanguage: T9Language?,
    onSecondaryLanguageChange: (T9Language?) -> Unit,
    switchSound: MechSwitchSound,
    onSwitchSoundChange: (MechSwitchSound) -> Unit,
    keycapTheme: MechKeycapTheme,
    onKeycapThemeChange: (MechKeycapTheme) -> Unit,
    hapticsEnabled: Boolean,
    onToggleHaptics: (Boolean) -> Unit,
    showNumberRow: Boolean,
    onToggleNumberRow: (Boolean) -> Unit,
    showCursorBar: Boolean,
    onToggleShowCursorBar: (Boolean) -> Unit,
    swipeToWrite: Boolean,
    onToggleSwipeToWrite: (Boolean) -> Unit,
    swipeToControl: Boolean,
    onToggleSwipeToControl: (Boolean) -> Unit,
    swipeCursor: Boolean,
    onToggleSwipeCursor: (Boolean) -> Unit,
    autoCapEnabled: Boolean,
    onToggleAutoCap: (Boolean) -> Unit,
    smartPunctuation: Boolean,
    onToggleSmartPunctuation: (Boolean) -> Unit,
    swapStarHash: Boolean,
    onToggleSwapStarHash: (Boolean) -> Unit,
    personalDictCount: Int,
    onClearPersonalDict: () -> Unit,
    onClose: () -> Unit,
    onFeedback: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = theme.modFace.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, theme.alphaSkirt.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .height(296.dp)
            .testTag("ime_quick_settings_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.ime_settings_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = theme.modInk
                )
                ImeToolbarChip(
                    label = "",
                    icon = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.action_close),
                    theme = theme,
                    onClick = {
                        onFeedback()
                        onClose()
                    },
                    tag = "ime_settings_close"
                )
            }

            // Layout + Size side by side
            SettingsSectionLabel(stringResource(R.string.ime_settings_layout_size), theme)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ImeKeyboardMode.entries.forEach { mode ->
                    ImeToolbarChip(
                        label = modeLabelFor(mode),
                        theme = theme,
                        highlighted = imeMode == mode,
                        onClick = {
                            onFeedback()
                            onImeModeChange(mode)
                        },
                        tag = "ime_set_mode_${mode.id}"
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(20.dp)
                        .background(theme.alphaSkirt.copy(alpha = 0.5f))
                )
                ImeKeyboardSize.entries.forEach { sz ->
                    ImeToolbarChip(
                        label = sz.shortLabel,
                        theme = theme,
                        highlighted = imeSize == sz,
                        onClick = {
                            onFeedback()
                            onImeSizeChange(sz)
                        },
                        tag = "ime_set_size_${sz.id}"
                    )
                }
            }

            // Primary Language (1st priority)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsSectionLabel(stringResource(R.string.ime_lang_primary), theme)
                if (secondaryLanguage != null) {
                    ImeToolbarChip(
                        label = "${language.code} ⇄ ${secondaryLanguage.code}",
                        icon = Icons.Filled.SwapHoriz,
                        contentDescription = stringResource(R.string.ime_lang_swap),
                        theme = theme,
                        highlighted = true,
                        onClick = {
                            onFeedback()
                            val oldPrimary = language
                            val oldSec = secondaryLanguage
                            onLanguageChange(oldSec)
                            onSecondaryLanguageChange(oldPrimary)
                        },
                        tag = "ime_lang_swap_btn"
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                T9Language.entries.forEach { lang ->
                    ImeToolbarChip(
                        label = "${lang.code} · ${lang.nativeLabel}",
                        theme = theme,
                        highlighted = language == lang,
                        onClick = {
                            onFeedback()
                            onLanguageChange(lang)
                        },
                        tag = "ime_set_lang1_${lang.code.lowercase()}"
                    )
                }
            }

            // Secondary Language (2nd priority combined dictionary)
            SettingsSectionLabel(stringResource(R.string.ime_lang_secondary), theme)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ImeToolbarChip(
                    label = stringResource(R.string.ime_lang_none),
                    theme = theme,
                    highlighted = secondaryLanguage == null,
                    onClick = {
                        onFeedback()
                        onSecondaryLanguageChange(null)
                    },
                    tag = "ime_set_lang2_none"
                )
                T9Language.entries.filter { it != language }.forEach { lang ->
                    ImeToolbarChip(
                        label = "${lang.code} · ${lang.nativeLabel}",
                        theme = theme,
                        highlighted = secondaryLanguage == lang,
                        onClick = {
                            onFeedback()
                            onSecondaryLanguageChange(lang)
                        },
                        tag = "ime_set_lang2_${lang.code.lowercase()}"
                    )
                }
            }

            // Keypad Engine (3x4 engines)
            if (imeMode == ImeKeyboardMode.KEYPAD_3X4) {
                SettingsSectionLabel(stringResource(R.string.kbd_system_short), theme)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KeypadInputSystem.entries.filter { it != KeypadInputSystem.SURETYPE }.forEach { sys ->
                        ImeToolbarChip(
                            label = sys.shortLabel,
                            theme = theme,
                            highlighted = keypadSystem == sys,
                            onClick = {
                                onFeedback()
                                onKeypadSystemChange(sys)
                            },
                            tag = "ime_set_sys_${sys.id}"
                        )
                    }
                }
            }

            // Swipe & Typing Toggles
            SettingsSectionLabel(stringResource(R.string.ime_settings_gestures), theme)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ImeToolbarChip(
                    label = stringResource(R.string.ime_swipe_write),
                    theme = theme,
                    highlighted = swipeToWrite,
                    onClick = {
                        onFeedback()
                        onToggleSwipeToWrite(!swipeToWrite)
                    },
                    tag = "ime_toggle_swipe_write"
                )
                ImeToolbarChip(
                    label = stringResource(R.string.ime_swipe_control),
                    theme = theme,
                    highlighted = swipeToControl,
                    onClick = {
                        onFeedback()
                        onToggleSwipeToControl(!swipeToControl)
                    },
                    tag = "ime_toggle_swipe_control"
                )
                ImeToolbarChip(
                    label = stringResource(R.string.ime_swipe_cursor),
                    theme = theme,
                    highlighted = swipeCursor,
                    onClick = {
                        onFeedback()
                        onToggleSwipeCursor(!swipeCursor)
                    },
                    tag = "ime_toggle_swipe_cursor"
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ImeToolbarChip(
                    label = stringResource(R.string.ime_haptics),
                    theme = theme,
                    highlighted = hapticsEnabled,
                    onClick = { onToggleHaptics(!hapticsEnabled) },
                    tag = "ime_toggle_haptics"
                )
                ImeToolbarChip(
                    label = stringResource(R.string.ime_number_row),
                    theme = theme,
                    highlighted = showNumberRow,
                    onClick = {
                        onFeedback()
                        onToggleNumberRow(!showNumberRow)
                    },
                    tag = "ime_toggle_numrow"
                )
                ImeToolbarChip(
                    label = stringResource(R.string.ime_cursor_bar),
                    theme = theme,
                    highlighted = showCursorBar,
                    onClick = {
                        onFeedback()
                        onToggleShowCursorBar(!showCursorBar)
                    },
                    tag = "ime_toggle_cursorbar"
                )
            }

            // Regional QWERTY layout + One-Handed Mode
            SettingsSectionLabel(stringResource(R.string.ime_settings_qwerty_layout), theme)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ImeQwertyLayout.entries.forEach { layout ->
                    ImeToolbarChip(
                        label = qwertyLayoutLabel(layout),
                        theme = theme,
                        highlighted = qwertyLayout == layout,
                        onClick = {
                            onFeedback()
                            onQwertyLayoutChange(layout)
                        },
                        tag = "ime_set_qwerty_${layout.id}"
                    )
                }
            }

            SettingsSectionLabel(stringResource(R.string.ime_settings_onehanded), theme)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ImeHandedMode.entries.forEach { hm ->
                    ImeToolbarChip(
                        label = handedModeLabel(hm),
                        theme = theme,
                        highlighted = handedMode == hm,
                        onClick = {
                            onFeedback()
                            onHandedModeChange(hm)
                        },
                        tag = "ime_set_handed_${hm.id}"
                    )
                }
            }

            // Typing smarts (Auto-Cap, Smart Punctuation, Swap * / #, Personal Dictionary)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ImeToolbarChip(
                    label = stringResource(R.string.ime_auto_cap),
                    theme = theme,
                    highlighted = autoCapEnabled,
                    onClick = {
                        onFeedback()
                        onToggleAutoCap(!autoCapEnabled)
                    },
                    tag = "ime_toggle_autocap"
                )
                ImeToolbarChip(
                    label = stringResource(R.string.ime_smart_punct),
                    theme = theme,
                    highlighted = smartPunctuation,
                    onClick = {
                        onFeedback()
                        onToggleSmartPunctuation(!smartPunctuation)
                    },
                    tag = "ime_toggle_smart_punct"
                )
                ImeToolbarChip(
                    label = stringResource(R.string.ime_swap_star_hash),
                    theme = theme,
                    highlighted = swapStarHash,
                    onClick = {
                        onFeedback()
                        onToggleSwapStarHash(!swapStarHash)
                    },
                    tag = "ime_toggle_swap_star_hash"
                )
            }

            // Personal Learning Dictionary status + clear
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsSectionLabel(
                    stringResource(R.string.ime_personal_dict_label, personalDictCount),
                    theme
                )
                if (personalDictCount > 0) {
                    ImeToolbarChip(
                        label = stringResource(R.string.ime_personal_dict_clear),
                        theme = theme,
                        onClick = {
                            onFeedback()
                            onClearPersonalDict()
                        },
                        tag = "ime_clear_personal_dict"
                    )
                }
            }

            // Theme & Sound quick selectors
            SettingsSectionLabel(stringResource(R.string.ime_settings_style), theme)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MechKeycapTheme.entries.forEach { opt ->
                    val swatchColor = if (opt == MechKeycapTheme.DOCK) MaterialTheme.colorScheme.primary else opt.accentFace
                    ImeToolbarChip(
                        label = opt.label,
                        theme = theme,
                        swatch = swatchColor,
                        highlighted = keycapTheme == opt,
                        onClick = {
                            onFeedback()
                            onKeycapThemeChange(opt)
                        },
                        tag = "ime_set_theme_${opt.name.lowercase()}"
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MechSwitchSound.entries.forEach { opt ->
                    val lbl = if (opt == MechSwitchSound.OFF) {
                        stringResource(R.string.ime_sound_off)
                    } else {
                        opt.label.removePrefix("MX ")
                            .replace("Buckling Spring", "Spring")
                            .replace("Holy Pandas", "Pandas")
                    }
                    ImeToolbarChip(
                        label = lbl,
                        theme = theme,
                        highlighted = switchSound == opt,
                        onClick = { onSwitchSoundChange(opt) },
                        tag = "ime_set_sound_${opt.name.lowercase()}"
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String, theme: ResolvedKeycapColors) {
    Text(
        text = text,
        style = MonoTextStyle.copy(fontSize = 10.sp),
        fontWeight = FontWeight.Bold,
        color = theme.modInk.copy(alpha = 0.72f)
    )
}

@Composable
internal fun modeLabelFor(mode: ImeKeyboardMode): String = when (mode) {
    ImeKeyboardMode.MECH_QWERTY -> stringResource(R.string.ime_mode_mech)
    ImeKeyboardMode.KEYPAD_3X4 -> stringResource(R.string.ime_mode_keypad)
    ImeKeyboardMode.SURETYPE -> stringResource(R.string.ime_mode_suretype)
}

/**
 * Mechanical keycap with:
 * - Press travel animation
 * - Micro top-right hint for long-press accents/numbers
 * - Drag-to-select long-press Popup (accents, digits, punctuation)
 * - Hold-to-repeat + swipe-left word delete (for Backspace)
 * - Horizontal Spacebar cursor swipe
 */
@Composable
internal fun ImeQwertyKeycap(
    label: String,
    theme: ResolvedKeycapColors,
    isMod: Boolean,
    isAccent: Boolean,
    latched: Boolean,
    sizeScale: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    contentDescription: String? = null,
    alternates: List<String> = emptyList(),
    onCommitAlternate: ((String) -> Unit)? = null,
    onLongPressAction: (() -> Unit)? = null,
    enableRepeat: Boolean = false,
    onRepeatTick: ((Int) -> Unit)? = null,
    onSwipeLeftDeleteWord: (() -> Unit)? = null,
    enableSpaceCursorSwipe: Boolean = false,
    onSpaceCursorMove: ((Int) -> Unit)? = null,
    onFeedback: () -> Unit = {}
) {
    var pressed by remember { mutableStateOf(false) }
    var popupOpen by remember { mutableStateOf(false) }
    var popupSelectedIdx by remember { mutableIntStateOf(0) }

    val latestClick by rememberUpdatedState(onClick)
    val latestCommitAlt by rememberUpdatedState(onCommitAlternate)
    val latestLongPress by rememberUpdatedState(onLongPressAction)
    val latestRepeatTick by rememberUpdatedState(onRepeatTick)
    val latestSwipeDeleteWord by rememberUpdatedState(onSwipeLeftDeleteWord)
    val latestSpaceCursorMove by rememberUpdatedState(onSpaceCursorMove)
    val latestAlternates by rememberUpdatedState(alternates)
    val latestSpaceSwipeEnabled by rememberUpdatedState(enableSpaceCursorSwipe)
    val latestFeedback by rememberUpdatedState(onFeedback)

    val density = LocalDensity.current
    val popupStepPx = with(density) { 36.dp.toPx() }
    val cursorStepPx = with(density) { 16.dp.toPx() }
    val swipeWordPx = with(density) { 38.dp.toPx() }
    val popupOffsetYPx = with(density) { (-54).dp.roundToPx() }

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

    val fontScale = sizeScale.coerceIn(0.88f, 1.18f)
    val mainFontSp = (if (label.length > 2) 12f else 17f) * fontScale
    val noFontPad = remember { PlatformTextStyle(includeFontPadding = false) }
    val microHint = alternates.firstOrNull()

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(skirt)
            .pointerInput(enableRepeat, onSwipeLeftDeleteWord != null, enableSpaceCursorSwipe) {
                coroutineScope {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        pressed = true
                        val startX = down.position.x
                        var longTriggered = false
                        var handledSpecialDrag = false
                        var spaceAnchorX = startX

                        val holdJob = launch {
                            if (enableRepeat) {
                                delay(360L)
                                if (!handledSpecialDrag) {
                                    longTriggered = true
                                    var ticks = 0
                                    while (true) {
                                        ticks += 1
                                        latestRepeatTick?.invoke(ticks) ?: latestClick()
                                        delay(if (ticks > 10) 55L else 78L)
                                    }
                                }
                            } else if (latestAlternates.isNotEmpty() && latestCommitAlt != null) {
                                delay(320L)
                                if (!handledSpecialDrag) {
                                    longTriggered = true
                                    popupSelectedIdx = 0
                                    popupOpen = true
                                    latestFeedback()
                                }
                            } else if (latestLongPress != null) {
                                delay(360L)
                                if (!handledSpecialDrag) {
                                    longTriggered = true
                                    latestLongPress?.invoke()
                                }
                            }
                        }

                        var cancelledByParent = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.isConsumed) {
                                    cancelledByParent = true
                                    break
                                }
                                if (!change.pressed) {
                                    break
                                }
                                val dx = change.position.x - startX

                                // 1. Spacebar cursor swipe
                                if (latestSpaceSwipeEnabled && latestSpaceCursorMove != null) {
                                    val stepDx = change.position.x - spaceAnchorX
                                    if (!handledSpecialDrag && abs(dx) > cursorStepPx * 1.1f) {
                                        handledSpecialDrag = true
                                        holdJob.cancel()
                                    }
                                    if (handledSpecialDrag) {
                                        change.consume()
                                        val steps = (stepDx / cursorStepPx).toInt()
                                        if (steps != 0) {
                                            val dir = if (steps > 0) 1 else -1
                                            repeat(abs(steps)) { latestSpaceCursorMove?.invoke(dir) }
                                            latestFeedback()
                                            spaceAnchorX += steps * cursorStepPx
                                        }
                                    }
                                }
                                // 2. Swipe-left from Backspace to delete previous word
                                else if (latestSwipeDeleteWord != null && !longTriggered && !handledSpecialDrag && dx < -swipeWordPx) {
                                    handledSpecialDrag = true
                                    holdJob.cancel()
                                    change.consume()
                                    latestFeedback()
                                    latestSwipeDeleteWord?.invoke()
                                }
                                // 3. Drag across open long-press Popup alternates
                                else if (popupOpen && latestAlternates.isNotEmpty()) {
                                    change.consume()
                                    val idx = (dx / popupStepPx).roundToInt()
                                        .coerceIn(0, latestAlternates.lastIndex)
                                    if (idx != popupSelectedIdx) {
                                        popupSelectedIdx = idx
                                        latestFeedback()
                                    }
                                }
                            }
                        } finally {
                            holdJob.cancel()
                            val chosenPopup = if (popupOpen && !cancelledByParent) {
                                latestAlternates.getOrNull(popupSelectedIdx)
                            } else null
                            popupOpen = false
                            pressed = false
                            if (!cancelledByParent) {
                                when {
                                    chosenPopup != null -> latestCommitAlt?.invoke(chosenPopup)
                                    !longTriggered && !handledSpecialDrag -> latestClick()
                                }
                            }
                        }
                    }
                }
            }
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
            if (microHint != null && !isMod && label.length == 1) {
                Text(
                    text = microHint,
                    style = MonoTextStyle.copy(
                        fontSize = 8.5.sp,
                        lineHeight = 9.sp,
                        platformStyle = noFontPad
                    ),
                    color = ink.copy(alpha = 0.45f),
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 3.dp)
                )
            }
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription ?: label,
                    tint = ink,
                    modifier = Modifier.size((18f * fontScale).dp)
                )
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = mainFontSp.sp,
                        lineHeight = (mainFontSp + 2f).sp,
                        platformStyle = noFontPad
                    ),
                    fontWeight = if (isAccent || !isMod) FontWeight.SemiBold else FontWeight.Medium,
                    color = ink,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
        }

        if (popupOpen && alternates.isNotEmpty()) {
            Popup(
                alignment = Alignment.TopStart,
                offset = IntOffset(0, popupOffsetYPx),
                properties = PopupProperties(focusable = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = theme.modFace,
                    border = BorderStroke(1.2.dp, theme.accentFace),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        alternates.forEachIndexed { idx, alt ->
                            val isSel = idx == popupSelectedIdx
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (isSel) theme.accentFace else Color.Transparent)
                                    .padding(horizontal = 9.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = alt,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 15.sp,
                                        platformStyle = noFontPad
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSel) theme.accentInk else theme.modInk,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun alternatesForKey(
    baseKey: String,
    language: T9Language,
    upper: Boolean
): List<String> {
    if (baseKey == ".") return listOf("?", "!", ",", "@", "/", ".com", ":")
    if (baseKey == ",") return listOf(";", ":", "-", "_", "(", ")")
    if (baseKey.length != 1) return emptyList()
    val ch = baseKey[0].lowercaseChar()
    val raw: List<String> = when (ch) {
        'q' -> listOf("1")
        'w' -> listOf("2")
        'e' -> when (language) {
            T9Language.FR -> listOf("é", "è", "ê", "ë", "3")
            T9Language.ES -> listOf("é", "3", "è")
            else -> listOf("3", "é", "è", "ê", "ë")
        }
        'r' -> listOf("4")
        't' -> listOf("5")
        'y' -> listOf("6", "ÿ")
        'u' -> when (language) {
            T9Language.TR, T9Language.DE -> listOf("ü", "7", "û", "ú")
            T9Language.FR -> listOf("ù", "û", "ü", "7")
            T9Language.ES -> listOf("ú", "ü", "7")
            else -> listOf("7", "ü", "ú", "ù", "û")
        }
        'i' -> when (language) {
            T9Language.TR -> listOf("ı", "8", "î", "í")
            T9Language.ES -> listOf("í", "8", "ï")
            T9Language.FR -> listOf("î", "ï", "8", "í")
            else -> listOf("8", "ı", "í", "î", "ï")
        }
        'o' -> when (language) {
            T9Language.TR, T9Language.DE -> listOf("ö", "9", "ó", "ô")
            T9Language.ES -> listOf("ó", "9", "ö")
            T9Language.FR -> listOf("ô", "œ", "9", "ö")
            else -> listOf("9", "ö", "ó", "ô", "ò")
        }
        'p' -> listOf("0")
        'a' -> when (language) {
            T9Language.DE -> listOf("ä", "á", "à", "â")
            T9Language.ES -> listOf("á", "ä", "à")
            T9Language.FR -> listOf("à", "â", "ä", "á")
            T9Language.TR -> listOf("â", "ä", "á")
            else -> listOf("á", "à", "ä", "â")
        }
        's' -> when (language) {
            T9Language.TR -> listOf("ş", "ß")
            T9Language.DE -> listOf("ß", "ş")
            else -> listOf("ş", "ß")
        }
        'g' -> listOf("ğ")
        'ğ' -> listOf("g")
        'c' -> listOf("ç")
        'ç' -> listOf("c")
        'n' -> listOf("ñ")
        'ñ' -> listOf("n")
        'ş' -> listOf("s")
        'ı' -> listOf("i", "8")
        'ü' -> listOf("u", "7")
        'ö' -> listOf("o", "9")
        'ä' -> listOf("a")
        'ß' -> listOf("s", "ss")
        else -> emptyList()
    }
    if (!upper) return raw
    val loc = language.locale()
    return raw.map { token ->
        if (token == "ı") "I"
        else if (token == "i") if (language == T9Language.TR) "İ" else "I"
        else if (token.length == 1 && token[0].isLetter()) token.uppercase(loc)
        else token
    }
}
