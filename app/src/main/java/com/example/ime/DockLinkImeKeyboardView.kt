package com.example.ime

import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.ImeHandedMode
import com.example.ui.components.ImeKeyboardMode
import com.example.ui.components.ImeKeyboardSize
import com.example.ui.components.ImeQwertyLayout
import com.example.ui.components.KeypadInputSystem
import com.example.ui.components.KeypadSystemEngine
import com.example.ui.components.MechKeycapTheme
import com.example.ui.components.MechSwitchSound
import com.example.ui.components.MechT9Keypad
import com.example.ui.components.MechanicalSoundEngine
import com.example.ui.components.T9Language
import com.example.ui.components.T9ShiftState
import com.example.ui.components.nextShiftStateOnTap
import com.example.ui.components.resolveColors
import com.example.ui.icons.automirrored.filled.Backspace
import com.example.ui.icons.filled.ContentPaste
import kotlin.math.hypot

private enum class ImeQwertyLayer {
    ALPHA,
    SYMBOLS_1,
    SYMBOLS_2
}

private enum class ImeDrawer {
    NONE,
    SETTINGS,
    SYMBOLS,
    CLIPBOARD
}

private data class ImeKey(
    val label: String,
    val output: String = label,
    val weight: Float = 1f,
    val isMod: Boolean = false,
    val isAccent: Boolean = false,
    val action: String? = null,
    val glideChar: Char? = null
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DockLinkImeKeyboardView(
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
    swipeToWrite: Boolean,
    onToggleSwipeToWrite: (Boolean) -> Unit,
    swipeToControl: Boolean,
    onToggleSwipeToControl: (Boolean) -> Unit,
    swipeCursor: Boolean,
    onToggleSwipeCursor: (Boolean) -> Unit,
    showCursorBar: Boolean,
    onToggleShowCursorBar: (Boolean) -> Unit,
    autoCapEnabled: Boolean,
    onToggleAutoCap: (Boolean) -> Unit,
    smartPunctuation: Boolean,
    onToggleSmartPunctuation: (Boolean) -> Unit,
    swapStarHash: Boolean,
    onToggleSwapStarHash: (Boolean) -> Unit,
    autoCapSignalNonce: Int,
    inputSessionNonce: Int = 0,
    shouldAutoCapOnStart: Boolean = false,
    cursorResetNonce: Int = 0,
    personalDictCount: Int,
    onLearnWord: (String) -> Unit,
    onClearPersonalDict: () -> Unit,
    clipboardEntries: List<ImeClipboardEntry>,
    onTogglePinClip: (Long) -> Unit,
    onDeleteClip: (Long) -> Unit,
    onClearUnpinnedClips: () -> Unit,
    enterLabel: String,
    onCommitText: (String) -> Unit,
    onSmartCommitPunctuation: (String) -> Unit,
    onSmartSpace: () -> Unit,
    onReplaceLastChars: (deleteCount: Int, replacement: String) -> Unit,
    onBackspace: () -> Unit,
    onDeleteWord: () -> Unit,
    onEnter: () -> Unit,
    onCommitNewline: () -> Unit,
    onSendKeyCode: (Int) -> Unit,
    onPasteClipboard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var shiftState by remember { mutableStateOf(T9ShiftState.OFF) }
    var lastShiftTapMs by remember { mutableLongStateOf(0L) }
    var qwertyLayer by remember { mutableStateOf(ImeQwertyLayer.ALPHA) }
    var activeDrawer by remember { mutableStateOf(ImeDrawer.NONE) }
    var soundMenuOpen by remember { mutableStateOf(false) }
    var themeMenuOpen by remember { mutableStateOf(false) }
    var modeMenuOpen by remember { mutableStateOf(false) }
    var sizeMenuOpen by remember { mutableStateOf(false) }
    var langMenuOpen by remember { mutableStateOf(false) }
    var suggestionMenuOpen by remember { mutableStateOf(false) }

    // QWERTY inline prefix, glide, and next-word prediction state
    var typedPrefix by remember { mutableStateOf("") }
    var lastCommittedWord by remember { mutableStateOf("") }
    var glideSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var lastGlideReplaceLen by remember { mutableIntStateOf(0) }

    LaunchedEffect(inputSessionNonce) {
        if (inputSessionNonce > 0) {
            typedPrefix = ""
            lastCommittedWord = ""
            glideSuggestions = emptyList()
            lastGlideReplaceLen = 0
            qwertyLayer = ImeQwertyLayer.ALPHA
            activeDrawer = ImeDrawer.NONE
            suggestionMenuOpen = false
            shiftState = if (shouldAutoCapOnStart) T9ShiftState.SHIFT else T9ShiftState.OFF
        }
    }

    LaunchedEffect(cursorResetNonce) {
        if (cursorResetNonce > 0) {
            typedPrefix = ""
            glideSuggestions = emptyList()
            lastGlideReplaceLen = 0
            suggestionMenuOpen = false
        }
    }

    LaunchedEffect(autoCapSignalNonce, autoCapEnabled) {
        if (autoCapEnabled && autoCapSignalNonce > 0 && shiftState == T9ShiftState.OFF) {
            shiftState = T9ShiftState.SHIFT
        }
    }

    fun feedback() {
        if (hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        MechanicalSoundEngine.play(switchSound)
    }

    val resolvedTheme = keycapTheme.resolveColors()
    val boardBg = resolvedTheme.modSkirt
    val scale = imeSize.scale
    val resolvedQwertyLayout = qwertyLayout.resolveFor(language)

    val prefixSuggestions = remember(typedPrefix, language, secondaryLanguage, shiftState, personalDictCount) {
        if (typedPrefix.isNotEmpty()) {
            KeypadSystemEngine.predictQwertyPrefix(
                prefix = typedPrefix,
                language = language,
                shiftState = shiftState,
                maxResults = 16,
                secondaryLanguage = secondaryLanguage
            )
        } else emptyList()
    }
    val nextWordSuggestions = remember(typedPrefix, lastCommittedWord, glideSuggestions, language, secondaryLanguage, shiftState) {
        if (typedPrefix.isEmpty() && glideSuggestions.isEmpty() && lastCommittedWord.isNotBlank()) {
            KeypadSystemEngine.predictNextWord(
                previousWord = lastCommittedWord,
                language = language,
                shiftState = shiftState,
                maxResults = 12,
                secondaryLanguage = secondaryLanguage
            )
        } else emptyList()
    }
    val activeSuggestions = when {
        prefixSuggestions.isNotEmpty() -> prefixSuggestions
        glideSuggestions.isNotEmpty() -> glideSuggestions
        else -> nextWordSuggestions
    }
    val canOfferLearnWord = typedPrefix.length >= 2 &&
        typedPrefix.all { it.isLetter() || it == '\'' || it == '-' } &&
        !ImePersonalDictionary.containsWord(typedPrefix) &&
        activeSuggestions.none { it.equals(typedPrefix, ignoreCase = true) }

    val soundChipLabel = if (switchSound == MechSwitchSound.OFF) {
        stringResource(R.string.ime_sound_off)
    } else {
        switchSound.label
            .removePrefix("MX ")
            .replace("Buckling Spring", "Spring")
            .replace("Holy Pandas", "Pandas")
    }
    val langChipLabel = if (secondaryLanguage != null) {
        "${language.code}+${secondaryLanguage.code}"
    } else {
        language.code
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(boardBg)
            .navigationBarsPadding()
            .padding(horizontal = 5.dp, vertical = 6.dp)
            .testTag("docklink_ime_root")
    ) {
        ImeOneHandedWrapper(
            handedMode = handedMode,
            theme = resolvedTheme,
            onHandedModeChange = onHandedModeChange,
            onOpenSettings = { activeDrawer = ImeDrawer.SETTINGS },
            onFeedback = { feedback() }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Scrollable top toolbar (Mode, Lang, Size, Symbols/Emoji, Clipboard, Theme, Sound, Settings)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        ImeToolbarChip(
                            label = modeLabelFor(imeMode),
                            theme = resolvedTheme,
                            highlighted = activeDrawer == ImeDrawer.NONE,
                            onClick = {
                                feedback()
                                activeDrawer = ImeDrawer.NONE
                                val modes = ImeKeyboardMode.entries
                                onImeModeChange(modes[(modes.indexOf(imeMode) + 1) % modes.size])
                            },
                            onLongClick = {
                                feedback()
                                modeMenuOpen = true
                            },
                            tag = "ime_mode_chip"
                        )
                        DropdownMenu(expanded = modeMenuOpen, onDismissRequest = { modeMenuOpen = false }) {
                            ImeKeyboardMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = modeLabelFor(mode),
                                            fontWeight = if (mode == imeMode) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        feedback()
                                        activeDrawer = ImeDrawer.NONE
                                        onImeModeChange(mode)
                                        modeMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                    Box {
                        ImeToolbarChip(
                            label = langChipLabel,
                            theme = resolvedTheme,
                            highlighted = secondaryLanguage != null,
                            onClick = {
                                feedback()
                                if (secondaryLanguage != null) {
                                    val oldPrimary = language
                                    val oldSec = secondaryLanguage
                                    onLanguageChange(oldSec)
                                    onSecondaryLanguageChange(oldPrimary)
                                } else {
                                    val all = T9Language.entries
                                    onLanguageChange(all[(all.indexOf(language) + 1) % all.size])
                                }
                            },
                            onLongClick = {
                                feedback()
                                langMenuOpen = true
                            },
                            tag = "ime_lang_chip"
                        )
                        DropdownMenu(expanded = langMenuOpen, onDismissRequest = { langMenuOpen = false }) {
                            T9Language.entries.forEach { lang ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "${lang.code} · ${lang.nativeLabel}",
                                            fontWeight = if (lang == language) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        feedback()
                                        onLanguageChange(lang)
                                        langMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                    ImeToolbarChip(
                        label = "☺",
                        contentDescription = stringResource(R.string.ime_sym_tab_emoji),
                        theme = resolvedTheme,
                        highlighted = activeDrawer == ImeDrawer.SYMBOLS,
                        onClick = {
                            feedback()
                            activeDrawer = if (activeDrawer == ImeDrawer.SYMBOLS) ImeDrawer.NONE else ImeDrawer.SYMBOLS
                        },
                        tag = "ime_symbols_chip"
                    )
                    ImeToolbarChip(
                        label = "",
                        icon = Icons.Filled.ContentPaste,
                        contentDescription = stringResource(R.string.ime_clipboard_title),
                        theme = resolvedTheme,
                        highlighted = activeDrawer == ImeDrawer.CLIPBOARD,
                        onClick = {
                            feedback()
                            activeDrawer = if (activeDrawer == ImeDrawer.CLIPBOARD) ImeDrawer.NONE else ImeDrawer.CLIPBOARD
                        },
                        tag = "ime_clipboard_chip"
                    )
                    Box {
                        ImeToolbarChip(
                            label = imeSize.shortLabel,
                            theme = resolvedTheme,
                            onClick = {
                                feedback()
                                val sizes = ImeKeyboardSize.entries
                                onImeSizeChange(sizes[(sizes.indexOf(imeSize) + 1) % sizes.size])
                            },
                            onLongClick = {
                                feedback()
                                sizeMenuOpen = true
                            },
                            tag = "ime_size_chip"
                        )
                        DropdownMenu(expanded = sizeMenuOpen, onDismissRequest = { sizeMenuOpen = false }) {
                            ImeKeyboardSize.entries.forEach { sz ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "${sz.shortLabel} (${(sz.scale * 100).toInt()}%)",
                                            fontWeight = if (sz == imeSize) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        feedback()
                                        onImeSizeChange(sz)
                                        sizeMenuOpen = false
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
                                val optSwatch = if (opt == MechKeycapTheme.DOCK) MaterialTheme.colorScheme.primary else opt.accentFace
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(RoundedCornerShape(5.dp))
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
                    Box {
                        ImeToolbarChip(
                            label = soundChipLabel,
                            theme = resolvedTheme,
                            onClick = { soundMenuOpen = true },
                            tag = "ime_sound_chip"
                        )
                        DropdownMenu(expanded = soundMenuOpen, onDismissRequest = { soundMenuOpen = false }) {
                            MechSwitchSound.entries.forEach { opt ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (opt == MechSwitchSound.OFF) stringResource(R.string.ime_sound_off) else opt.label
                                        )
                                    },
                                    onClick = {
                                        onSwitchSoundChange(opt)
                                        soundMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                    ImeToolbarChip(
                        label = "",
                        icon = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.ime_settings_title),
                        theme = resolvedTheme,
                        highlighted = activeDrawer == ImeDrawer.SETTINGS,
                        onClick = {
                            feedback()
                            activeDrawer = if (activeDrawer == ImeDrawer.SETTINGS) ImeDrawer.NONE else ImeDrawer.SETTINGS
                        },
                        tag = "ime_settings_chip"
                    )
                }

                when (activeDrawer) {
                    ImeDrawer.SETTINGS -> {
                        ImeQuickSettingsPanel(
                            theme = resolvedTheme,
                            imeMode = imeMode,
                            onImeModeChange = onImeModeChange,
                            imeSize = imeSize,
                            onImeSizeChange = onImeSizeChange,
                            qwertyLayout = qwertyLayout,
                            onQwertyLayoutChange = onQwertyLayoutChange,
                            handedMode = handedMode,
                            onHandedModeChange = onHandedModeChange,
                            keypadSystem = keypadSystem,
                            onKeypadSystemChange = onKeypadSystemChange,
                            language = language,
                            onLanguageChange = onLanguageChange,
                            secondaryLanguage = secondaryLanguage,
                            onSecondaryLanguageChange = onSecondaryLanguageChange,
                            switchSound = switchSound,
                            onSwitchSoundChange = onSwitchSoundChange,
                            keycapTheme = keycapTheme,
                            onKeycapThemeChange = onKeycapThemeChange,
                            hapticsEnabled = hapticsEnabled,
                            onToggleHaptics = onToggleHaptics,
                            showNumberRow = showNumberRow,
                            onToggleNumberRow = onToggleNumberRow,
                            showCursorBar = showCursorBar,
                            onToggleShowCursorBar = onToggleShowCursorBar,
                            swipeToWrite = swipeToWrite,
                            onToggleSwipeToWrite = onToggleSwipeToWrite,
                            swipeToControl = swipeToControl,
                            onToggleSwipeToControl = onToggleSwipeToControl,
                            swipeCursor = swipeCursor,
                            onToggleSwipeCursor = onToggleSwipeCursor,
                            autoCapEnabled = autoCapEnabled,
                            onToggleAutoCap = onToggleAutoCap,
                            smartPunctuation = smartPunctuation,
                            onToggleSmartPunctuation = onToggleSmartPunctuation,
                            swapStarHash = swapStarHash,
                            onToggleSwapStarHash = onToggleSwapStarHash,
                            personalDictCount = personalDictCount,
                            onClearPersonalDict = onClearPersonalDict,
                            onClose = { activeDrawer = ImeDrawer.NONE },
                            onFeedback = { feedback() }
                        )
                    }
                    ImeDrawer.SYMBOLS -> {
                        ImeSymbolEmojiPanel(
                            theme = resolvedTheme,
                            onInsert = { sym ->
                                if (sym.length == 1 && sym in setOf(".", ",", "?", "!", ";", ":", ")", "]", "}")) {
                                    onSmartCommitPunctuation(sym)
                                } else {
                                    onCommitText(sym)
                                }
                                typedPrefix = ""
                                glideSuggestions = emptyList()
                            },
                            onBackspace = {
                                typedPrefix = typedPrefix.dropLast(1)
                                onBackspace()
                            },
                            onClose = { activeDrawer = ImeDrawer.NONE },
                            onFeedback = { feedback() }
                        )
                    }
                    ImeDrawer.CLIPBOARD -> {
                        ImeClipboardPanel(
                            theme = resolvedTheme,
                            entries = clipboardEntries,
                            onPasteEntry = { clipText ->
                                onCommitText(clipText)
                                typedPrefix = ""
                                glideSuggestions = emptyList()
                                activeDrawer = ImeDrawer.NONE
                            },
                            onTogglePin = onTogglePinClip,
                            onDeleteEntry = onDeleteClip,
                            onClearUnpinned = onClearUnpinnedClips,
                            onClose = { activeDrawer = ImeDrawer.NONE },
                            onFeedback = { feedback() }
                        )
                    }
                    ImeDrawer.NONE -> {
                        if (imeMode == ImeKeyboardMode.KEYPAD_3X4 || imeMode == ImeKeyboardMode.SURETYPE) {
                            val dynamicKeypadHeight = (338f * scale).dp
                            Box(modifier = Modifier.fillMaxWidth().height(dynamicKeypadHeight)) {
                                MechT9Keypad(
                                    language = language,
                                    secondaryLanguage = secondaryLanguage,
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
                                    showLanguageChip = false,
                                    sizeScale = scale,
                                    swipeToWrite = swipeToWrite,
                                    swipeToControl = swipeToControl,
                                    swipeCursor = swipeCursor,
                                    forceSureType = imeMode == ImeKeyboardMode.SURETYPE,
                                    excludeSureTypeFromCycle = imeMode == ImeKeyboardMode.KEYPAD_3X4,
                                    onDeleteWord = onDeleteWord,
                                    onMoveCursor = { dir ->
                                        onSendKeyCode(if (dir < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT)
                                    },
                                    onReplaceLastChars = onReplaceLastChars,
                                    enterLabel = enterLabel,
                                    swapStarHash = swapStarHash,
                                    smartPunctuation = smartPunctuation,
                                    autoCapEnabled = autoCapEnabled,
                                    onOpenSymbolGrid = { activeDrawer = ImeDrawer.SYMBOLS },
                                    onCommitNewline = onCommitNewline,
                                    onLearnWord = onLearnWord,
                                    onSmartCommitPunctuation = onSmartCommitPunctuation,
                                    inputSessionNonce = inputSessionNonce,
                                    personalDictCount = personalDictCount,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        } else {
                            // Inline suggestions bar (long-press any prediction for full selection picker, +word chip) OR Cursor Utility Bar
                            if (activeSuggestions.isNotEmpty() || canOfferLearnWord) {
                                fun commitSuggestionWord(word: String) {
                                    feedback()
                                    onLearnWord(word)
                                    val replacement = "$word "
                                    if (typedPrefix.isNotEmpty()) {
                                        onReplaceLastChars(typedPrefix.length, replacement)
                                        lastCommittedWord = word
                                        typedPrefix = ""
                                        glideSuggestions = emptyList()
                                        lastGlideReplaceLen = 0
                                    } else if (lastGlideReplaceLen > 0) {
                                        onReplaceLastChars(lastGlideReplaceLen, replacement)
                                        lastCommittedWord = word
                                        lastGlideReplaceLen = replacement.length
                                        glideSuggestions = listOf(word) + glideSuggestions.filter { it != word }
                                    } else {
                                        onCommitText(replacement)
                                        lastCommittedWord = word
                                    }
                                    if (shiftState == T9ShiftState.SHIFT) shiftState = T9ShiftState.OFF
                                }

                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Surface(
                                        shape = RoundedCornerShape(11.dp),
                                        color = resolvedTheme.modFace.copy(alpha = 0.88f),
                                        border = BorderStroke(1.dp, resolvedTheme.accentFace.copy(alpha = 0.55f)),
                                        modifier = Modifier.fillMaxWidth().height(38.dp).testTag("ime_qwerty_suggestions")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .horizontalScroll(rememberScrollState())
                                                .padding(horizontal = 6.dp, vertical = 3.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (canOfferLearnWord) {
                                                val learnWord = typedPrefix
                                                val chipShape = RoundedCornerShape(8.dp)
                                                Surface(
                                                    shape = chipShape,
                                                    color = resolvedTheme.modFace,
                                                    border = BorderStroke(1.dp, resolvedTheme.accentFace),
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(chipShape)
                                                        .combinedClickable(
                                                            onClick = { commitSuggestionWord(learnWord) }
                                                        )
                                                        .testTag("ime_learn_word_chip")
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.ime_add_word_prefix, learnWord),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = resolvedTheme.accentFace,
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                                    )
                                                }
                                            }
                                            activeSuggestions.take(8).forEachIndexed { idx, word ->
                                                val isTop = idx == 0
                                                val chipShape = RoundedCornerShape(8.dp)
                                                Surface(
                                                    shape = chipShape,
                                                    color = if (isTop) resolvedTheme.accentFace else resolvedTheme.alphaFace,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(chipShape)
                                                        .combinedClickable(
                                                            onClick = { commitSuggestionWord(word) },
                                                            onLongClick = {
                                                                feedback()
                                                                suggestionMenuOpen = true
                                                            }
                                                        )
                                                        .testTag("ime_suggest_$idx")
                                                ) {
                                                    Text(
                                                        text = word,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = if (isTop) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (isTop) resolvedTheme.accentInk else resolvedTheme.alphaInk,
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = suggestionMenuOpen,
                                        onDismissRequest = { suggestionMenuOpen = false }
                                    ) {
                                        activeSuggestions.forEach { candidate ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = candidate,
                                                        fontWeight = if (candidate == activeSuggestions.firstOrNull()) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                },
                                                onClick = {
                                                    suggestionMenuOpen = false
                                                    commitSuggestionWord(candidate)
                                                }
                                            )
                                        }
                                    }
                                }
                            } else if (showCursorBar) {
                                ImeCursorUtilityBar(
                                    theme = resolvedTheme,
                                    onLeft = {
                                        feedback()
                                        onSendKeyCode(KeyEvent.KEYCODE_DPAD_LEFT)
                                    },
                                    onRight = {
                                        feedback()
                                        onSendKeyCode(KeyEvent.KEYCODE_DPAD_RIGHT)
                                    },
                                    onHome = {
                                        feedback()
                                        onSendKeyCode(KeyEvent.KEYCODE_MOVE_HOME)
                                    },
                                    onEnd = {
                                        feedback()
                                        onSendKeyCode(KeyEvent.KEYCODE_MOVE_END)
                                    },
                                    onPaste = {
                                        feedback()
                                        onPasteClipboard()
                                    },
                                    onLongPressPaste = {
                                        feedback()
                                        activeDrawer = ImeDrawer.CLIPBOARD
                                    }
                                )
                            }

                            val spaceLabel = if (swipeCursor) {
                                "‹ ${stringResource(R.string.ime_space)} ›"
                            } else {
                                stringResource(R.string.ime_space)
                            }
                            val dynamicEnterLabel = if (shiftState != T9ShiftState.OFF) {
                                stringResource(R.string.ime_enter_newline_short)
                            } else {
                                enterLabel
                            }
                            val rows = remember(
                                qwertyLayer,
                                resolvedQwertyLayout,
                                language,
                                shiftState,
                                showNumberRow,
                                dynamicEnterLabel,
                                spaceLabel
                            ) {
                                buildImeRows(
                                    layer = qwertyLayer,
                                    layout = resolvedQwertyLayout,
                                    language = language,
                                    shiftState = shiftState,
                                    showNumberRow = showNumberRow,
                                    enterLabel = dynamicEnterLabel,
                                    spaceLabel = spaceLabel
                                )
                            }

                            // Dynamic row sizing for Mech QWERTY
                            val keyRowHeight = (47f * scale).dp
                            val numRowHeight = (38f * scale).dp
                            val rowGap = if (scale < 0.94f) 4.dp else 5.dp
                            val keyGap = if (resolvedQwertyLayout == ImeQwertyLayout.TURKISH_Q || resolvedQwertyLayout == ImeQwertyLayout.QWERTZ) 3.dp else 4.dp

                            // Glide typing tracker across QWERTY alpha keys (keyed uniquely per position so Turkish-Q/QWERTZ diacritics never overwrite base letters)
                            val alphaKeyBounds = remember(resolvedQwertyLayout) { mutableStateMapOf<String, Pair<Char, Rect>>() }
                            var gridRootOffset by remember { mutableStateOf(Offset.Zero) }
                            var glideTrail by remember { mutableStateOf<List<Offset>>(emptyList()) }
                            val density = LocalDensity.current
                            val glideStartPx = with(density) { 26.dp.toPx() }

                            val curSwipeWrite by rememberUpdatedState(swipeToWrite && qwertyLayer == ImeQwertyLayer.ALPHA)
                            val curLang by rememberUpdatedState(language)
                            val curSecLang by rememberUpdatedState(secondaryLanguage)
                            val curShift by rememberUpdatedState(shiftState)

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { coords ->
                                        gridRootOffset = coords.boundsInRoot().topLeft
                                    }
                                    .pointerInput(resolvedQwertyLayout) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            if (!curSwipeWrite) return@awaitEachGesture
                                            val startPos = down.position
                                            val startRoot = startPos + gridRootOffset
                                            val startHit = alphaKeyBounds.values.firstOrNull { it.second.contains(startRoot) }?.first
                                                ?: return@awaitEachGesture

                                            var gliding = false
                                            val trail = ArrayList<Offset>(32)
                                            val traced = StringBuilder().append(startHit)
                                            trail.add(startPos)

                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                if (!change.pressed) {
                                                    if (gliding) change.consume()
                                                    break
                                                }
                                                val pos = change.position
                                                if (!gliding && hypot(pos.x - startPos.x, pos.y - startPos.y) > glideStartPx) {
                                                    gliding = true
                                                }
                                                if (gliding) {
                                                    change.consume()
                                                    trail.add(pos)
                                                    val hit = alphaKeyBounds.values
                                                        .firstOrNull { it.second.contains(pos + gridRootOffset) }?.first
                                                    if (hit != null && traced.last() != hit) {
                                                        traced.append(hit)
                                                    }
                                                    glideTrail = trail.toList()
                                                }
                                            }

                                            glideTrail = emptyList()
                                            if (gliding && traced.length >= 2) {
                                                val matches = KeypadSystemEngine.predictGlide(
                                                    tracedPath = traced.toString(),
                                                    language = curLang,
                                                    shiftState = curShift,
                                                    isSureType = false,
                                                    secondaryLanguage = curSecLang
                                                )
                                                if (matches.isNotEmpty()) {
                                                    feedback()
                                                    val top = matches.first()
                                                    onLearnWord(top)
                                                    val committed = "$top "
                                                    onCommitText(committed)
                                                    lastCommittedWord = top
                                                    typedPrefix = ""
                                                    glideSuggestions = matches
                                                    lastGlideReplaceLen = committed.length
                                                    if (curShift == T9ShiftState.SHIFT) {
                                                        shiftState = T9ShiftState.OFF
                                                    }
                                                }
                                            }
                                        }
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(rowGap)
                                ) {
                                    rows.forEachIndexed { rowIdx, row ->
                                        val isNumRow = showNumberRow && qwertyLayer == ImeQwertyLayer.ALPHA && rowIdx == 0
                                        val isCenteredUsHomeRow = qwertyLayer == ImeQwertyLayer.ALPHA &&
                                            resolvedQwertyLayout == ImeQwertyLayout.QWERTY &&
                                            row.size == 9 && row.first().glideChar == 'a'
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(if (isNumRow) numRowHeight else keyRowHeight),
                                            horizontalArrangement = Arrangement.spacedBy(keyGap)
                                        ) {
                                            if (isCenteredUsHomeRow) {
                                                Spacer(modifier = Modifier.weight(0.5f))
                                            }
                                            row.forEachIndexed { colIdx, key ->
                                                val isShiftLatched = key.action == "SHIFT" && shiftState != T9ShiftState.OFF
                                                val isBackspace = key.action == "BKSP"
                                                val isSpace = key.action == "SPACE"
                                                val isShift = key.action == "SHIFT"
                                                val isEnter = key.action == "ENTER"
                                                val isSym1 = key.action == "LAYER_SYM1"
                                                val alts = remember(key.output, language, shiftState, qwertyLayer) {
                                                    if (qwertyLayer == ImeQwertyLayer.ALPHA && key.action == null) {
                                                        alternatesForKey(key.output, language, shiftState != T9ShiftState.OFF)
                                                    } else emptyList()
                                                }
                                                val boundsKey = "${rowIdx}_$colIdx"
                                                val boundsMod = if (key.glideChar != null && qwertyLayer == ImeQwertyLayer.ALPHA) {
                                                    Modifier.onGloballyPositioned { coords ->
                                                        alphaKeyBounds[boundsKey] = key.glideChar to coords.boundsInRoot()
                                                    }
                                                } else {
                                                    Modifier
                                                }

                                                ImeQwertyKeycap(
                                                    label = key.label,
                                                    theme = resolvedTheme,
                                                    isMod = key.isMod,
                                                    isAccent = key.isAccent,
                                                    latched = isShiftLatched,
                                                    sizeScale = if (resolvedQwertyLayout == ImeQwertyLayout.TURKISH_Q) scale * 0.92f else scale,
                                                    icon = if (isBackspace) Icons.AutoMirrored.Filled.Backspace else null,
                                                    contentDescription = if (isBackspace) stringResource(R.string.kbd_t9_bksp) else null,
                                                    alternates = alts,
                                                    onCommitAlternate = if (alts.isNotEmpty()) { alt ->
                                                        feedback()
                                                        if (alt.length == 1 && alt in setOf(".", ",", "?", "!", ";", ":", ")")) {
                                                            if (typedPrefix.isNotEmpty()) {
                                                                onLearnWord(typedPrefix)
                                                                lastCommittedWord = typedPrefix
                                                                typedPrefix = ""
                                                            }
                                                            onSmartCommitPunctuation(alt)
                                                            glideSuggestions = emptyList()
                                                            lastGlideReplaceLen = 0
                                                        } else {
                                                            onCommitText(alt)
                                                            if (alt.length == 1 && alt[0].isLetter()) {
                                                                typedPrefix += alt
                                                                glideSuggestions = emptyList()
                                                                lastGlideReplaceLen = 0
                                                                if (shiftState == T9ShiftState.SHIFT) shiftState = T9ShiftState.OFF
                                                            } else {
                                                                typedPrefix = ""
                                                                glideSuggestions = emptyList()
                                                            }
                                                        }
                                                    } else null,
                                                    onLongPressAction = when {
                                                        isShift -> ({
                                                            feedback()
                                                            shiftState = if (shiftState == T9ShiftState.CAPS_LOCK) {
                                                                T9ShiftState.OFF
                                                            } else {
                                                                T9ShiftState.CAPS_LOCK
                                                            }
                                                        })
                                                        isEnter -> ({
                                                            feedback()
                                                            typedPrefix = ""
                                                            glideSuggestions = emptyList()
                                                            onCommitNewline()
                                                        })
                                                        isSym1 -> ({
                                                            feedback()
                                                            activeDrawer = ImeDrawer.SYMBOLS
                                                        })
                                                        else -> null
                                                    },
                                                    enableRepeat = isBackspace,
                                                    onRepeatTick = if (isBackspace) { ticks ->
                                                        feedback()
                                                        glideSuggestions = emptyList()
                                                        lastGlideReplaceLen = 0
                                                        if (ticks >= 12) {
                                                            typedPrefix = ""
                                                            onDeleteWord()
                                                        } else {
                                                            typedPrefix = typedPrefix.dropLast(1)
                                                            onBackspace()
                                                        }
                                                    } else null,
                                                    onSwipeLeftDeleteWord = if (isBackspace) ({
                                                        typedPrefix = ""
                                                        glideSuggestions = emptyList()
                                                        lastGlideReplaceLen = 0
                                                        onDeleteWord()
                                                    }) else null,
                                                    enableSpaceCursorSwipe = isSpace && swipeCursor,
                                                    onSpaceCursorMove = if (isSpace) { dir ->
                                                        typedPrefix = ""
                                                        glideSuggestions = emptyList()
                                                        onSendKeyCode(
                                                            if (dir < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
                                                        )
                                                    } else null,
                                                    onFeedback = { feedback() },
                                                    onClick = {
                                                        feedback()
                                                        when (key.action) {
                                                            "SHIFT" -> {
                                                                val now = SystemClock.uptimeMillis()
                                                                shiftState = nextShiftStateOnTap(shiftState, now, lastShiftTapMs)
                                                                lastShiftTapMs = now
                                                            }
                                                            "BKSP" -> {
                                                                typedPrefix = typedPrefix.dropLast(1)
                                                                if (typedPrefix.isEmpty()) lastCommittedWord = ""
                                                                glideSuggestions = emptyList()
                                                                lastGlideReplaceLen = 0
                                                                onBackspace()
                                                            }
                                                            "ENTER" -> {
                                                                if (typedPrefix.isNotEmpty()) {
                                                                    onLearnWord(typedPrefix)
                                                                }
                                                                typedPrefix = ""
                                                                lastCommittedWord = ""
                                                                glideSuggestions = emptyList()
                                                                lastGlideReplaceLen = 0
                                                                if (shiftState != T9ShiftState.OFF) {
                                                                    // Shift + Enter inserts a literal newline without submitting
                                                                    onCommitNewline()
                                                                    if (shiftState == T9ShiftState.SHIFT) {
                                                                        shiftState = T9ShiftState.OFF
                                                                    }
                                                                } else {
                                                                    onEnter()
                                                                }
                                                            }
                                                            "SPACE" -> {
                                                                if (typedPrefix.isNotEmpty()) {
                                                                    onLearnWord(typedPrefix)
                                                                    lastCommittedWord = typedPrefix
                                                                }
                                                                typedPrefix = ""
                                                                glideSuggestions = emptyList()
                                                                lastGlideReplaceLen = 0
                                                                onSmartSpace()
                                                            }
                                                            "LAYER_SYM1" -> {
                                                                typedPrefix = ""
                                                                glideSuggestions = emptyList()
                                                                qwertyLayer = ImeQwertyLayer.SYMBOLS_1
                                                            }
                                                            "LAYER_SYM2" -> {
                                                                typedPrefix = ""
                                                                glideSuggestions = emptyList()
                                                                qwertyLayer = ImeQwertyLayer.SYMBOLS_2
                                                            }
                                                            "LAYER_ALPHA" -> {
                                                                qwertyLayer = ImeQwertyLayer.ALPHA
                                                            }
                                                            else -> {
                                                                if (key.output in setOf(".", ",", "?", "!", ";", ":", ")")) {
                                                                    if (typedPrefix.isNotEmpty()) {
                                                                        onLearnWord(typedPrefix)
                                                                        lastCommittedWord = typedPrefix
                                                                        typedPrefix = ""
                                                                    }
                                                                    glideSuggestions = emptyList()
                                                                    lastGlideReplaceLen = 0
                                                                    onSmartCommitPunctuation(key.output)
                                                                } else {
                                                                    onCommitText(key.output)
                                                                    glideSuggestions = emptyList()
                                                                    lastGlideReplaceLen = 0
                                                                    if (key.output.length == 1 && (key.output[0].isLetter() || key.output == "'")) {
                                                                        typedPrefix += key.output
                                                                        if (shiftState == T9ShiftState.SHIFT) {
                                                                            shiftState = T9ShiftState.OFF
                                                                        }
                                                                    } else {
                                                                        typedPrefix = ""
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .weight(key.weight)
                                                        .fillMaxHeight()
                                                        .then(boundsMod)
                                                )
                                            }
                                            if (isCenteredUsHomeRow) {
                                                Spacer(modifier = Modifier.weight(0.5f))
                                            }
                                        }
                                    }
                                }

                                if (glideTrail.size >= 2) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val path = Path().apply {
                                            moveTo(glideTrail.first().x, glideTrail.first().y)
                                            for (i in 1 until glideTrail.size) {
                                                lineTo(glideTrail[i].x, glideTrail[i].y)
                                            }
                                        }
                                        drawPath(
                                            path = path,
                                            color = resolvedTheme.accentFace.copy(alpha = 0.72f),
                                            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                        )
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

private fun foldGlideChar(ch: Char): Char? = when (ch.lowercaseChar()) {
    'ğ' -> 'g'
    'ü' -> 'u'
    'ş' -> 's'
    'ı' -> 'i'
    'ö' -> 'o'
    'ç' -> 'c'
    'ä' -> 'a'
    'ß' -> 's'
    'ñ' -> 'n'
    in 'a'..'z' -> ch.lowercaseChar()
    else -> null
}

private fun formatLetterKey(ch: Char, upper: Boolean, language: T9Language): String {
    if (!upper) return ch.toString()
    return when (ch) {
        'ı' -> "I"
        'i' -> if (language == T9Language.TR) "İ" else "I"
        'ß' -> "ẞ"
        else -> ch.toString().uppercase(language.locale())
    }
}

private fun buildImeRows(
    layer: ImeQwertyLayer,
    layout: ImeQwertyLayout,
    language: T9Language,
    shiftState: T9ShiftState,
    showNumberRow: Boolean,
    enterLabel: String,
    spaceLabel: String
): List<List<ImeKey>> {
    val upper = shiftState != T9ShiftState.OFF
    fun letter(ch: Char): ImeKey {
        val text = formatLetterKey(ch, upper, language)
        return ImeKey(
            label = text,
            output = text,
            glideChar = foldGlideChar(ch)
        )
    }

    val numberRow = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { ImeKey(it) }
    val shiftIcon = if (shiftState == T9ShiftState.CAPS_LOCK) "⇪" else "⇧"

    return when (layer) {
        ImeQwertyLayer.ALPHA -> buildList {
            if (showNumberRow) add(numberRow)
            when (layout) {
                ImeQwertyLayout.TURKISH_Q -> {
                    add("qwertyuıopğü".map { letter(it) })
                    add("asdfghjklşi".map { letter(it) })
                    add(buildList {
                        add(ImeKey(shiftIcon, weight = 1.3f, isMod = true, action = "SHIFT"))
                        addAll("zxcvbnmöç".map { letter(it) })
                        add(ImeKey("⌫", weight = 1.3f, isMod = true, action = "BKSP"))
                    })
                }
                ImeQwertyLayout.QWERTZ -> {
                    add("qwertzuiopü".map { letter(it) })
                    add("asdfghjklöä".map { letter(it) })
                    add(buildList {
                        add(ImeKey(shiftIcon, weight = 1.4f, isMod = true, action = "SHIFT"))
                        addAll("yxcvbnmß".map { letter(it) })
                        add(ImeKey("⌫", weight = 1.4f, isMod = true, action = "BKSP"))
                    })
                }
                ImeQwertyLayout.AZERTY -> {
                    add("azertyuiop".map { letter(it) })
                    add("qsdfghjklm".map { letter(it) })
                    add(buildList {
                        add(ImeKey(shiftIcon, weight = 1.5f, isMod = true, action = "SHIFT"))
                        addAll("wxcvbn".map { letter(it) })
                        add(ImeKey("'", output = "'"))
                        add(ImeKey("⌫", weight = 1.5f, isMod = true, action = "BKSP"))
                    })
                }
                ImeQwertyLayout.SPANISH -> {
                    add("qwertyuiop".map { letter(it) })
                    add("asdfghjklñ".map { letter(it) })
                    add(buildList {
                        add(ImeKey(shiftIcon, weight = 1.5f, isMod = true, action = "SHIFT"))
                        addAll("zxcvbnm".map { letter(it) })
                        add(ImeKey("⌫", weight = 1.5f, isMod = true, action = "BKSP"))
                    })
                }
                else -> {
                    add("qwertyuiop".map { letter(it) })
                    add("asdfghjkl".map { letter(it) })
                    add(buildList {
                        add(ImeKey(shiftIcon, weight = 1.5f, isMod = true, action = "SHIFT"))
                        addAll("zxcvbnm".map { letter(it) })
                        add(ImeKey("⌫", weight = 1.5f, isMod = true, action = "BKSP"))
                    })
                }
            }
            add(
                listOf(
                    ImeKey("?123", weight = 1.5f, isMod = true, action = "LAYER_SYM1"),
                    ImeKey(",", weight = 1.0f, isMod = true),
                    ImeKey(spaceLabel, output = " ", weight = 5.0f, action = "SPACE"),
                    ImeKey(".", weight = 1.0f, isMod = true),
                    ImeKey(enterLabel, weight = 1.5f, isAccent = true, action = "ENTER")
                )
            )
        }
        ImeQwertyLayer.SYMBOLS_1 -> listOf(
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").map { ImeKey(it) },
            listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/").map { ImeKey(it) },
            buildList {
                add(ImeKey("=\\<", weight = 1.5f, isMod = true, action = "LAYER_SYM2"))
                addAll(listOf("*", "\"", "'", ":", ";", "!", "?").map { ImeKey(it) })
                add(ImeKey("⌫", weight = 1.5f, isMod = true, action = "BKSP"))
            },
            listOf(
                ImeKey("ABC", weight = 1.5f, isMod = true, action = "LAYER_ALPHA"),
                ImeKey(",", weight = 1.0f, isMod = true),
                ImeKey(spaceLabel, output = " ", weight = 5.0f, action = "SPACE"),
                ImeKey(".", weight = 1.0f, isMod = true),
                ImeKey(enterLabel, weight = 1.5f, isAccent = true, action = "ENTER")
            )
        )
        ImeQwertyLayer.SYMBOLS_2 -> listOf(
            listOf("~", "`", "|", "•", "√", "π", "÷", "×", "¶", "△").map { ImeKey(it) },
            listOf("£", "¢", "€", "¥", "^", "°", "=", "{", "}", "\\").map { ImeKey(it) },
            buildList {
                add(ImeKey("?123", weight = 1.5f, isMod = true, action = "LAYER_SYM1"))
                addAll(listOf("%", "©", "®", "™", "✓", "[", "]").map { ImeKey(it) })
                add(ImeKey("⌫", weight = 1.5f, isMod = true, action = "BKSP"))
            },
            listOf(
                ImeKey("ABC", weight = 1.5f, isMod = true, action = "LAYER_ALPHA"),
                ImeKey("<", weight = 1.0f, isMod = true),
                ImeKey(spaceLabel, output = " ", weight = 5.0f, action = "SPACE"),
                ImeKey(">", weight = 1.0f, isMod = true),
                ImeKey(enterLabel, weight = 1.5f, isAccent = true, action = "ENTER")
            )
        )
    }
}
