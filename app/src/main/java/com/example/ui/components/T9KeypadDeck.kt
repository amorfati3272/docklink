package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.hid.HidKeyMap
import com.example.ui.theme.MonoTextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MechT9Keypad(
    language: T9Language,
    onCycleLanguage: () -> Unit,
    shiftState: T9ShiftState,
    onShiftStateChange: (T9ShiftState) -> Unit,
    onKeyClickFeedback: () -> Unit,
    onCommitText: (String) -> Unit,
    onSendKey: (hidUsage: Byte?, hidMods: Byte, adbKeyCode: Int?) -> Unit,
    inputSystem: KeypadInputSystem = KeypadInputSystem.T9,
    onInputSystemChange: ((KeypadInputSystem) -> Unit)? = null,
    theme: MechKeycapTheme? = null,
    showSystemStrip: Boolean = false,
    enterLabel: String? = null,
    modifier: Modifier = Modifier,
    secondaryLanguage: T9Language? = null,
    showLanguageChip: Boolean = true,
    sizeScale: Float = 1.0f,
    swipeToWrite: Boolean = true,
    swipeToControl: Boolean = true,
    swipeCursor: Boolean = true,
    forceSureType: Boolean = false,
    excludeSureTypeFromCycle: Boolean = false,
    swapStarHash: Boolean = false,
    smartPunctuation: Boolean = true,
    autoCapEnabled: Boolean = true,
    onOpenSymbolGrid: (() -> Unit)? = null,
    onCommitNewline: (() -> Unit)? = null,
    onLearnWord: ((String) -> Unit)? = null,
    onSmartCommitPunctuation: ((String) -> Unit)? = null,
    onDeleteWord: (() -> Unit)? = null,
    onMoveCursor: ((Int) -> Unit)? = null,
    onReplaceLastChars: ((deleteCount: Int, replacement: String) -> Unit)? = null,
    inputSessionNonce: Int = 0,
    personalDictCount: Int = 0
) {
    var localSystemId by rememberSaveable { mutableStateOf(inputSystem.id) }
    val rawActiveSystem = if (onInputSystemChange != null) inputSystem else KeypadInputSystem.fromId(localSystemId)
    val activeSystem = when {
        forceSureType -> KeypadInputSystem.SURETYPE
        excludeSureTypeFromCycle && rawActiveSystem == KeypadInputSystem.SURETYPE -> KeypadInputSystem.T9
        else -> rawActiveSystem
    }

    var predictiveDigits by remember { mutableStateOf("") }
    var sureSequence by remember { mutableStateOf("") }
    var selectedCandidateIdx by remember { mutableIntStateOf(0) }
    var lastShiftTapMs by remember { mutableLongStateOf(0L) }

    // Multi-tap (ABC / digit '1' / '0') state
    var pendingDigit by remember { mutableStateOf<String?>(null) }
    var cycleIdx by remember { mutableIntStateOf(0) }
    var commitNonce by remember { mutableIntStateOf(0) }

    // LetterWise state
    var lwWordPrefix by remember { mutableStateOf("") }
    var lwPendingDigit by remember { mutableStateOf<String?>(null) }
    var lwChoiceIdx by remember { mutableIntStateOf(0) }

    // eZiText next-word state & SureType glide alternates
    var lastCommittedWord by remember { mutableStateOf("") }
    var lastEndedWithPunct by remember { mutableStateOf(false) }
    var glideAlternates by remember { mutableStateOf<List<String>>(emptyList()) }
    var lastGlideCommittedLen by remember { mutableIntStateOf(0) }
    var predictionMenuOpen by remember { mutableStateOf(false) }
    var systemMenuOpen by remember { mutableStateOf(false) }

    val keyRows = remember(language) { t9RowsForLanguage(language) }
    val sureRows = remember { sureTypeRows() }
    val zeroSpec = remember { T9KeySpec("0", "Space · 0", " 0", "t9_key_0") }

    val activeSpec = remember(pendingDigit, keyRows, zeroSpec) {
        if (pendingDigit == "0") zeroSpec
        else keyRows.flatten().firstOrNull { it.digit == pendingDigit }
    }
    val activeIdx = activeSpec?.let { cycleIdx % it.cycleChars.length } ?: 0
    val pendingCharText: String? = activeSpec?.let { spec ->
        val raw = spec.cycleChars[activeIdx]
        applyT9CharCase(raw, shiftState, language)
    }

    val lwChoices = remember(activeSystem, lwWordPrefix, lwPendingDigit, language, shiftState) {
        val d = lwPendingDigit
        if (activeSystem == KeypadInputSystem.LETTERWISE && d != null) {
            KeypadSystemEngine.predictLetterWiseChoices(
                prefix = lwWordPrefix,
                digit = d,
                language = language,
                shiftState = shiftState
            )
        } else {
            emptyList()
        }
    }
    val lwSelectedChar = lwChoices.getOrNull(
        lwChoiceIdx.coerceIn(0, (lwChoices.size - 1).coerceAtLeast(0))
    )

    LaunchedEffect(inputSessionNonce) {
        if (inputSessionNonce > 0) {
            predictiveDigits = ""
            sureSequence = ""
            selectedCandidateIdx = 0
            pendingDigit = null
            cycleIdx = 0
            lwWordPrefix = ""
            lwPendingDigit = null
            lwChoiceIdx = 0
            lastCommittedWord = ""
            lastEndedWithPunct = false
            glideAlternates = emptyList()
            lastGlideCommittedLen = 0
            predictionMenuOpen = false
            systemMenuOpen = false
        }
    }

    val predictions = remember(activeSystem, predictiveDigits, sureSequence, language, secondaryLanguage, shiftState, personalDictCount) {
        when (activeSystem) {
            KeypadInputSystem.T9,
            KeypadInputSystem.ITAP,
            KeypadInputSystem.EZITEXT -> {
                if (predictiveDigits.isNotEmpty()) {
                    KeypadSystemEngine.predictDigits(
                        digits = predictiveDigits,
                        system = activeSystem,
                        language = language,
                        shiftState = shiftState,
                        maxResults = 16,
                        secondaryLanguage = secondaryLanguage
                    )
                } else emptyList()
            }
            KeypadInputSystem.SURETYPE -> {
                if (sureSequence.isNotEmpty()) {
                    KeypadSystemEngine.predictSureType(
                        keySequence = sureSequence,
                        language = language,
                        shiftState = shiftState,
                        maxResults = 16,
                        secondaryLanguage = secondaryLanguage
                    )
                } else emptyList()
            }
            else -> emptyList()
        }
    }
    val selectedPrediction = predictions.getOrNull(
        selectedCandidateIdx.coerceIn(0, (predictions.size - 1).coerceAtLeast(0))
    )

    val nextWordSuggestions = remember(
        activeSystem, lastCommittedWord, predictions, lwChoices, activeSpec, glideAlternates, language, secondaryLanguage, shiftState
    ) {
        if (activeSystem == KeypadInputSystem.EZITEXT &&
            predictions.isEmpty() &&
            lwChoices.isEmpty() &&
            activeSpec == null &&
            glideAlternates.isEmpty() &&
            lastCommittedWord.isNotBlank()
        ) {
            KeypadSystemEngine.predictNextWord(
                previousWord = lastCommittedWord,
                language = language,
                shiftState = shiftState,
                secondaryLanguage = secondaryLanguage
            )
        } else emptyList()
    }

    fun clearGlideAlternates() {
        glideAlternates = emptyList()
        lastGlideCommittedLen = 0
    }

    fun consumeSingleShotShift() {
        if (shiftState == T9ShiftState.SHIFT) {
            onShiftStateChange(T9ShiftState.OFF)
        }
    }

    fun commitMultiTapChar(text: String): Boolean {
        val isEndPunct = text.length == 1 && text[0] in ".,?!;:"
        val emittedTrailingSpace: Boolean
        if (smartPunctuation && isEndPunct && onSmartCommitPunctuation != null) {
            onSmartCommitPunctuation.invoke(text)
            // Service smart punctuation already appends the trailing space; avoid doubling it on the next word.
            lastEndedWithPunct = false
            emittedTrailingSpace = true
            if (autoCapEnabled && text[0] in ".?!" && shiftState == T9ShiftState.OFF) {
                onShiftStateChange(T9ShiftState.SHIFT)
            }
        } else {
            if (smartPunctuation && lastEndedWithPunct && text.any { it.isLetter() }) {
                onCommitText(" $text")
            } else {
                onCommitText(text)
            }
            lastEndedWithPunct = smartPunctuation && isEndPunct && onSmartCommitPunctuation == null
            emittedTrailingSpace = false
            if (autoCapEnabled && text.length == 1 && text[0] in ".?!" && shiftState == T9ShiftState.OFF) {
                onShiftStateChange(T9ShiftState.SHIFT)
            }
        }
        clearGlideAlternates()
        if (text == " " || isEndPunct) {
            if (lwWordPrefix.length >= 2) {
                lastCommittedWord = lwWordPrefix
                onLearnWord?.invoke(lwWordPrefix)
            }
            lwWordPrefix = ""
        } else {
            lwWordPrefix += text
        }
        pendingDigit = null
        cycleIdx = 0
        if (text.any { it.isLetter() }) {
            consumeSingleShotShift()
        }
        return emittedTrailingSpace
    }

    fun flushMultiTapPending(): Boolean {
        val text = pendingCharText ?: return false
        return commitMultiTapChar(text)
    }

    fun flushLetterWisePending(appendText: String = "") {
        val ch = lwSelectedChar ?: return
        val prefixSpace = if (smartPunctuation && lastEndedWithPunct && ch.any { it.isLetter() }) " " else ""
        onCommitText(prefixSpace + ch + appendText)
        lastEndedWithPunct = false
        clearGlideAlternates()
        val completedWord = lwWordPrefix + ch
        if (appendText.contains(' ')) {
            lwWordPrefix = ""
            if (completedWord.isNotBlank()) {
                lastCommittedWord = completedWord
                onLearnWord?.invoke(completedWord)
            }
        } else {
            lwWordPrefix = completedWord
        }
        lwPendingDigit = null
        lwChoiceIdx = 0
        if (ch.any { it.isLetter() }) {
            consumeSingleShotShift()
        }
    }

    fun commitPrediction(word: String, appendSpace: Boolean = false) {
        if (word.isEmpty()) return
        val leadingSpace = if (smartPunctuation && lastEndedWithPunct && word.any { it.isLetter() }) " " else ""
        onCommitText(if (appendSpace) "$leadingSpace$word " else "$leadingSpace$word")
        lastEndedWithPunct = false
        clearGlideAlternates()
        lastCommittedWord = word
        onLearnWord?.invoke(word)
        predictiveDigits = ""
        sureSequence = ""
        selectedCandidateIdx = 0
        if (appendSpace) lwWordPrefix = ""
        if (word.any { it.isLetter() }) {
            consumeSingleShotShift()
        }
    }

    fun flushAllPending() {
        flushMultiTapPending()
        flushLetterWisePending()
        if (predictiveDigits.isNotEmpty() || sureSequence.isNotEmpty()) {
            val fallback = if (activeSystem == KeypadInputSystem.SURETYPE) sureSequence else predictiveDigits
            commitPrediction(selectedPrediction ?: fallback, appendSpace = false)
        }
    }

    fun commitRawSymbol(raw: String) {
        flushAllPending()
        clearGlideAlternates()
        onCommitText(raw)
        lwWordPrefix = ""
    }

    fun performBackspaceStep(allowWordDelete: Boolean = false) {
        clearGlideAlternates()
        when {
            pendingDigit != null -> {
                pendingDigit = null
                cycleIdx = 0
            }
            lwPendingDigit != null -> {
                lwPendingDigit = null
                lwChoiceIdx = 0
            }
            sureSequence.isNotEmpty() -> {
                sureSequence = sureSequence.dropLast(1)
                selectedCandidateIdx = 0
            }
            predictiveDigits.isNotEmpty() -> {
                predictiveDigits = predictiveDigits.dropLast(1)
                selectedCandidateIdx = 0
            }
            allowWordDelete && onDeleteWord != null -> {
                lwWordPrefix = ""
                onDeleteWord.invoke()
            }
            else -> {
                lwWordPrefix = lwWordPrefix.dropLast(1)
                onSendKey(HidKeyMap.KEY_BACKSPACE, 0, 67)
            }
        }
    }

    fun selectSystem(next: KeypadInputSystem) {
        if (next == activeSystem) return
        flushAllPending()
        clearGlideAlternates()
        localSystemId = next.id
        onInputSystemChange?.invoke(next)
    }

    fun cycleSystem() {
        val pool = if (excludeSureTypeFromCycle) {
            KeypadInputSystem.entries.filter { it != KeypadInputSystem.SURETYPE }
        } else {
            KeypadInputSystem.entries
        }
        val idx = pool.indexOf(activeSystem).coerceAtLeast(0)
        selectSystem(pool[(idx + 1) % pool.size])
    }

    LaunchedEffect(commitNonce, pendingDigit) {
        if (pendingDigit != null) {
            delay(850L)
            flushMultiTapPending()
        }
    }

    val shiftChipText = when (shiftState) {
        T9ShiftState.OFF -> "abc"
        T9ShiftState.SHIFT -> "Abc"
        T9ShiftState.CAPS_LOCK -> "ABC"
    }

    val resolvedTheme = theme?.resolveColors()
    val barContainer = resolvedTheme?.modFace?.copy(alpha = 0.85f)
        ?: MaterialTheme.colorScheme.surfaceContainerLow
    val barActiveContainer = resolvedTheme?.accentFace?.copy(alpha = 0.25f)
        ?: MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    val barBorder = resolvedTheme?.accentFace?.copy(alpha = 0.5f)
        ?: MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    val barInk = resolvedTheme?.modInk ?: MaterialTheme.colorScheme.onSurface
    val accentBg = resolvedTheme?.accentFace ?: MaterialTheme.colorScheme.primary
    val accentInk = resolvedTheme?.accentInk ?: MaterialTheme.colorScheme.onPrimary

    val clampedScale = sizeScale.coerceIn(0.84f, 1.32f)
    val rowGap = if (clampedScale < 0.94f) 4.dp else 6.dp
    val utilityRowHeight = (44f * clampedScale.coerceIn(0.92f, 1.16f)).dp
    val candidateBarMinHeight = (42f * clampedScale.coerceIn(0.92f, 1.14f)).dp

    // Latest lambdas for pointerInput handlers
    val currentSwipeControl by rememberUpdatedState(swipeToControl)
    val currentSwipeWrite by rememberUpdatedState(swipeToWrite)
    val currentSwipeCursor by rememberUpdatedState(swipeCursor)
    val currentShift by rememberUpdatedState(shiftState)
    val currentLang by rememberUpdatedState(language)
    val currentSecLang by rememberUpdatedState(secondaryLanguage)
    val currentPredictions by rememberUpdatedState(predictions)
    val currentSelectedPrediction by rememberUpdatedState(selectedPrediction)
    val currentPredDigits by rememberUpdatedState(predictiveDigits)
    val currentSureSeq by rememberUpdatedState(sureSequence)
    val currentPendingDigit by rememberUpdatedState(pendingDigit)
    val currentLwPending by rememberUpdatedState(lwPendingDigit)

    val density = LocalDensity.current
    val swipeTriggerPx = with(density) { 44.dp.toPx() }
    val cursorStepPx = with(density) { 18.dp.toPx() }

    Column(
        modifier = modifier
            .padding(top = 2.dp)
            .testTag("mech_t9_keypad"),
        verticalArrangement = Arrangement.spacedBy(rowGap)
    ) {
        if (showSystemStrip && !forceSureType) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                KeypadInputSystem.entries.forEach { sys ->
                    val selected = activeSystem == sys
                    Surface(
                        onClick = {
                            onKeyClickFeedback()
                            selectSystem(sys)
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) accentBg else barContainer,
                        border = BorderStroke(1.dp, if (selected) accentBg else barBorder.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 36.dp)
                            .testTag("keypad_sys_${sys.id}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = sys.shortLabel,
                                style = MonoTextStyle.copy(fontSize = 11.sp),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) accentInk else barInk,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Candidate bar: multi-tap cycle OR LetterWise OR predictions OR glide alternates OR next-word chips
        val hasPendingPreview = activeSpec != null || lwChoices.isNotEmpty() || predictions.isNotEmpty() ||
            glideAlternates.isNotEmpty() || nextWordSuggestions.isNotEmpty()
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (hasPendingPreview) barActiveContainer else barContainer,
            border = BorderStroke(1.dp, if (hasPendingPreview) accentBg.copy(alpha = 0.65f) else barBorder.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = candidateBarMinHeight)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    activeSpec != null -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())
                        ) {
                            activeSpec.cycleChars.forEachIndexed { idx, rawCh ->
                                val display = if (rawCh == ' ') "␣" else applyT9CharCase(rawCh, shiftState, language)
                                val selected = idx == activeIdx
                                Surface(
                                    onClick = {
                                        onKeyClickFeedback()
                                        val committed = if (rawCh == ' ') " " else applyT9CharCase(rawCh, shiftState, language)
                                        commitMultiTapChar(committed)
                                    },
                                    shape = CircleShape,
                                    color = if (selected) accentBg else Color.Transparent,
                                    modifier = Modifier.minimumInteractiveComponentSize().size(if (selected) 28.dp else 24.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = display,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) accentInk else barInk
                                        )
                                    }
                                }
                            }
                        }
                    }
                    lwChoices.isNotEmpty() -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())
                        ) {
                            lwChoices.forEachIndexed { idx, ch ->
                                val selected = idx == lwChoiceIdx.coerceIn(0, lwChoices.lastIndex)
                                Surface(
                                    onClick = {
                                        onKeyClickFeedback()
                                        onCommitText(ch)
                                        lwWordPrefix += ch
                                        lwPendingDigit = null
                                        lwChoiceIdx = 0
                                        if (ch.any { it.isLetter() }) consumeSingleShotShift()
                                    },
                                    shape = CircleShape,
                                    color = if (selected) accentBg else barContainer,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(if (selected) 30.dp else 26.dp)
                                        .testTag("lw_choice_$idx")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = ch,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) accentInk else barInk
                                        )
                                    }
                                }
                            }
                        }
                    }
                    predictions.isNotEmpty() -> {
                        Box(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                            ) {
                                predictions.take(8).forEachIndexed { idx, word ->
                                    val isPrimary = idx == selectedCandidateIdx.coerceIn(0, predictions.lastIndex)
                                    val chipShape = RoundedCornerShape(10.dp)
                                    Surface(
                                        shape = chipShape,
                                        color = if (isPrimary) accentBg else barContainer,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(chipShape)
                                            .combinedClickable(
                                                onClick = {
                                                    onKeyClickFeedback()
                                                    commitPrediction(word, appendSpace = false)
                                                },
                                                onLongClick = {
                                                    onKeyClickFeedback()
                                                    predictionMenuOpen = true
                                                }
                                            )
                                            .testTag("t9_prediction_$idx")
                                    ) {
                                        Text(
                                            text = word,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isPrimary) accentInk else barInk,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            DropdownMenu(
                                expanded = predictionMenuOpen,
                                onDismissRequest = { predictionMenuOpen = false }
                            ) {
                                predictions.forEach { candidate ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = candidate,
                                                fontWeight = if (candidate == selectedPrediction) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            onKeyClickFeedback()
                                            predictionMenuOpen = false
                                            commitPrediction(candidate, appendSpace = true)
                                        }
                                    )
                                }
                            }
                        }
                    }
                    glideAlternates.isNotEmpty() -> {
                        Box(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                            ) {
                                glideAlternates.take(8).forEachIndexed { idx, word ->
                                    val isFirst = idx == 0
                                    val chipShape = RoundedCornerShape(10.dp)
                                    Surface(
                                        shape = chipShape,
                                        color = if (isFirst) accentBg else barContainer,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(chipShape)
                                            .combinedClickable(
                                                onClick = {
                                                    onKeyClickFeedback()
                                                    val replacement = "$word "
                                                    if (onReplaceLastChars != null && lastGlideCommittedLen > 0) {
                                                        onReplaceLastChars.invoke(lastGlideCommittedLen, replacement)
                                                        lastGlideCommittedLen = replacement.length
                                                    } else {
                                                        onCommitText(replacement)
                                                    }
                                                    lastCommittedWord = word
                                                    glideAlternates = listOf(word) + glideAlternates.filter { it != word }
                                                },
                                                onLongClick = {
                                                    onKeyClickFeedback()
                                                    predictionMenuOpen = true
                                                }
                                            )
                                            .testTag("sure_glide_$idx")
                                    ) {
                                        Text(
                                            text = word,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isFirst) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isFirst) accentInk else barInk,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            DropdownMenu(
                                expanded = predictionMenuOpen,
                                onDismissRequest = { predictionMenuOpen = false }
                            ) {
                                glideAlternates.forEach { candidate ->
                                    DropdownMenuItem(
                                        text = { Text(candidate) },
                                        onClick = {
                                            onKeyClickFeedback()
                                            predictionMenuOpen = false
                                            val replacement = "$candidate "
                                            if (onReplaceLastChars != null && lastGlideCommittedLen > 0) {
                                                onReplaceLastChars.invoke(lastGlideCommittedLen, replacement)
                                                lastGlideCommittedLen = replacement.length
                                            } else {
                                                onCommitText(replacement)
                                            }
                                            lastCommittedWord = candidate
                                            glideAlternates = listOf(candidate) + glideAlternates.filter { it != candidate }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    nextWordSuggestions.isNotEmpty() -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())
                        ) {
                            nextWordSuggestions.forEachIndexed { idx, word ->
                                Surface(
                                    onClick = {
                                        onKeyClickFeedback()
                                        commitPrediction(word, appendSpace = true)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = barContainer,
                                    border = BorderStroke(1.dp, barBorder.copy(alpha = 0.55f)),
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("ezitext_next_$idx")
                                ) {
                                    Text(
                                        text = word,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = barInk,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        Text(
                            text = stringResource(activeSystem.descRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = barInk.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(horizontal = 2.dp)
                        )
                    }
                }

                if (!forceSureType || showLanguageChip) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!forceSureType) {
                            val modePool = remember(excludeSureTypeFromCycle) {
                                if (excludeSureTypeFromCycle) {
                                    KeypadInputSystem.entries.filter { it != KeypadInputSystem.SURETYPE }
                                } else {
                                    KeypadInputSystem.entries
                                }
                            }
                            Box {
                                val sysShape = RoundedCornerShape(8.dp)
                                Surface(
                                    shape = sysShape,
                                    color = accentBg.copy(alpha = 0.18f),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(sysShape)
                                        .combinedClickable(
                                            onClick = {
                                                onKeyClickFeedback()
                                                cycleSystem()
                                            },
                                            onLongClick = {
                                                onKeyClickFeedback()
                                                systemMenuOpen = true
                                            }
                                        )
                                        .testTag("t9_mode_toggle_chip")
                                ) {
                                    Text(
                                        text = activeSystem.shortLabel,
                                        style = MonoTextStyle.copy(fontSize = 11.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = barInk,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = systemMenuOpen,
                                    onDismissRequest = { systemMenuOpen = false }
                                ) {
                                    modePool.forEach { sys ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(
                                                        text = "${sys.shortLabel} · ${sys.label}",
                                                        fontWeight = if (sys == activeSystem) FontWeight.Bold else FontWeight.Medium
                                                    )
                                                    Text(
                                                        text = stringResource(sys.descRes),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            },
                                            onClick = {
                                                onKeyClickFeedback()
                                                systemMenuOpen = false
                                                selectSystem(sys)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        if (showLanguageChip) {
                            Surface(
                                onClick = {
                                    flushAllPending()
                                    onCycleLanguage()
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = barContainer,
                                border = BorderStroke(1.dp, barBorder.copy(alpha = 0.45f)),
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("t9_lang_cycle_chip")
                            ) {
                                Text(
                                    text = if (secondaryLanguage != null) "${language.code}+${secondaryLanguage.code}" else language.code,
                                    style = MonoTextStyle.copy(fontSize = 11.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = barInk,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeSystem == KeypadInputSystem.SURETYPE) {
            // 5-column BlackBerry SureType reduced-QWERTY layout with Swipe-to-Write glide support
            val keyBounds = remember { mutableStateMapOf<Char, Rect>() }
            var gridRootOffset by remember { mutableStateOf(Offset.Zero) }
            var glideTrail by remember { mutableStateOf<List<Offset>>(emptyList()) }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(3f)
                    .onGloballyPositioned { coords ->
                        gridRootOffset = coords.boundsInRoot().topLeft
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (!currentSwipeWrite) return@awaitEachGesture
                            val startPos = down.position
                            var dragging = false
                            val trail = ArrayList<Offset>(32)
                            val traced = StringBuilder()

                            fun recordKeyAt(localPos: Offset) {
                                val rootPos = localPos + gridRootOffset
                                val hit = keyBounds.entries.firstOrNull { it.value.contains(rootPos) }?.key
                                if (hit != null && (traced.isEmpty() || traced.last() != hit)) {
                                    traced.append(hit)
                                }
                            }

                            recordKeyAt(startPos)
                            trail.add(startPos)

                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (dragging) {
                                        change.consume()
                                    }
                                    break
                                }
                                val pos = change.position
                                if (!dragging && hypot(pos.x - startPos.x, pos.y - startPos.y) > swipeTriggerPx * 0.72f) {
                                    dragging = true
                                }
                                if (dragging) {
                                    change.consume()
                                    trail.add(pos)
                                    recordKeyAt(pos)
                                    glideTrail = trail.toList()
                                }
                            }

                            glideTrail = emptyList()
                            if (dragging && traced.length >= 2) {
                                val matches = KeypadSystemEngine.predictGlide(
                                    tracedPath = traced.toString(),
                                    language = currentLang,
                                    shiftState = currentShift,
                                    isSureType = true,
                                    secondaryLanguage = currentSecLang
                                )
                                if (matches.isNotEmpty()) {
                                    onKeyClickFeedback()
                                    val top = matches.first()
                                    onLearnWord?.invoke(top)
                                    val committed = "$top "
                                    onCommitText(committed)
                                    lastCommittedWord = top
                                    glideAlternates = matches
                                    lastGlideCommittedLen = committed.length
                                    sureSequence = ""
                                    if (currentShift == T9ShiftState.SHIFT) {
                                        onShiftStateChange(T9ShiftState.OFF)
                                    }
                                }
                            }
                        }
                    }
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(rowGap)
                ) {
                    sureRows.forEachIndexed { rIdx, row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (rIdx == 2) {
                                T9DialKey(
                                    primary = if (shiftState == T9ShiftState.CAPS_LOCK) "⇪" else "⇧",
                                    secondary = shiftChipText,
                                    active = shiftState != T9ShiftState.OFF,
                                    accent = shiftState == T9ShiftState.CAPS_LOCK,
                                    theme = theme,
                                    sizeScale = clampedScale,
                                    onClick = {
                                        onKeyClickFeedback()
                                        val now = SystemClock.uptimeMillis()
                                        val nextShift = nextShiftStateOnTap(shiftState, now, lastShiftTapMs)
                                        lastShiftTapMs = now
                                        onShiftStateChange(nextShift)
                                    },
                                    onLongClick = {
                                        onKeyClickFeedback()
                                        onShiftStateChange(
                                            if (shiftState == T9ShiftState.CAPS_LOCK) T9ShiftState.OFF else T9ShiftState.CAPS_LOCK
                                        )
                                    },
                                    modifier = Modifier.weight(0.95f).fillMaxHeight().testTag("t9_key_star")
                                )
                            }
                            row.forEach { spec ->
                                val label = if (shiftState == T9ShiftState.OFF) spec.label.lowercase(Locale.ROOT) else spec.label
                                val keyChar = spec.id.first()
                                T9DialKey(
                                    primary = label,
                                    secondary = spec.subLabel,
                                    active = sureSequence.endsWith(keyChar),
                                    accent = false,
                                    theme = theme,
                                    sizeScale = clampedScale,
                                    onClick = {
                                        onKeyClickFeedback()
                                        clearGlideAlternates()
                                        flushMultiTapPending()
                                        sureSequence += keyChar
                                        selectedCandidateIdx = 0
                                    },
                                    onLongClick = {
                                        onKeyClickFeedback()
                                        commitRawSymbol(spec.subLabel)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .onGloballyPositioned { coords ->
                                            keyBounds[keyChar] = coords.boundsInRoot()
                                        }
                                        .testTag(spec.tag)
                                )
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
                            color = accentBg.copy(alpha = 0.72f),
                            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
            }
        } else {
            // Classic 3x3 phone dialpad grid with Swipe-to-Control gestures & long-press digits
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(3f)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (!currentSwipeControl) return@awaitEachGesture
                            val startPos = down.position
                            var endPos = startPos
                            var swiping = false
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                endPos = change.position
                                if (!change.pressed) {
                                    if (swiping) change.consume()
                                    break
                                }
                                val dx = endPos.x - startPos.x
                                val dy = endPos.y - startPos.y
                                if (!swiping && hypot(dx, dy) > swipeTriggerPx) {
                                    swiping = true
                                }
                                if (swiping) {
                                    change.consume()
                                }
                            }
                            if (swiping) {
                                val dx = endPos.x - startPos.x
                                val dy = endPos.y - startPos.y
                                onKeyClickFeedback()
                                if (abs(dx) >= abs(dy)) {
                                    if (dx < 0f) {
                                        // Swipe Left: clear pending word or delete previous word
                                        if (currentPredDigits.isNotEmpty() || currentSureSeq.isNotEmpty() ||
                                            currentPendingDigit != null || currentLwPending != null
                                        ) {
                                            predictiveDigits = ""
                                            sureSequence = ""
                                            pendingDigit = null
                                            lwPendingDigit = null
                                            selectedCandidateIdx = 0
                                        } else {
                                            performBackspaceStep(allowWordDelete = true)
                                        }
                                    } else {
                                        // Swipe Right: accept top prediction + space (or commit space)
                                        if (currentPredDigits.isNotEmpty() || currentSureSeq.isNotEmpty()) {
                                            commitPrediction(
                                                currentSelectedPrediction ?: currentPredDigits.ifEmpty { currentSureSeq },
                                                appendSpace = true
                                            )
                                        } else if (currentLwPending != null) {
                                            flushLetterWisePending(appendText = " ")
                                        } else if (currentPendingDigit != null) {
                                            val alreadySpaced = flushMultiTapPending()
                                            if (!alreadySpaced) {
                                                onCommitText(" ")
                                            }
                                        } else {
                                            onCommitText(" ")
                                        }
                                    }
                                } else {
                                    if (dy < 0f) {
                                        // Swipe Up: cycle shift
                                        val nextShift = when (currentShift) {
                                            T9ShiftState.OFF -> T9ShiftState.SHIFT
                                            T9ShiftState.SHIFT -> T9ShiftState.CAPS_LOCK
                                            T9ShiftState.CAPS_LOCK -> T9ShiftState.OFF
                                        }
                                        onShiftStateChange(nextShift)
                                    } else {
                                        // Swipe Down: cycle 3x4 input engine (T9 -> ABC -> iTap -> LW -> eZi)
                                        cycleSystem()
                                    }
                                }
                            }
                        }
                    },
                verticalArrangement = Arrangement.spacedBy(rowGap)
            ) {
                keyRows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        row.forEach { spec ->
                            val isPredictive = activeSystem == KeypadInputSystem.T9 ||
                                activeSystem == KeypadInputSystem.ITAP ||
                                activeSystem == KeypadInputSystem.EZITEXT
                            val isActive = pendingDigit == spec.digit ||
                                lwPendingDigit == spec.digit ||
                                (isPredictive && spec.digit != "1" && predictiveDigits.endsWith(spec.digit))
                            val lettersText = if (shiftState == T9ShiftState.OFF) {
                                spec.letters.lowercase(Locale.ROOT)
                            } else {
                                spec.letters
                            }
                            T9DialKey(
                                primary = spec.digit,
                                secondary = lettersText,
                                active = isActive,
                                accent = false,
                                theme = theme,
                                sizeScale = clampedScale,
                                onClick = {
                                    onKeyClickFeedback()
                                    clearGlideAlternates()
                                    when {
                                        activeSystem == KeypadInputSystem.LETTERWISE && spec.digit != "1" -> {
                                            flushMultiTapPending()
                                            if (lwPendingDigit == spec.digit && lwChoices.isNotEmpty()) {
                                                lwChoiceIdx = (lwChoiceIdx + 1) % lwChoices.size
                                            } else {
                                                flushLetterWisePending()
                                                lwPendingDigit = spec.digit
                                                lwChoiceIdx = 0
                                            }
                                        }
                                        isPredictive && spec.digit == "1" && predictiveDigits.isNotEmpty() -> {
                                            // Smart Mid-Word Key 1: if digits+'1' matches a contraction (don't, it's, c'est, Ankara'da) keep composing;
                                            // otherwise commit word and immediately start end-of-word punctuation cycle!
                                            if (!predictiveDigits.contains('1') &&
                                                T9PredictiveEngine.hasMidWordMatch(predictiveDigits + "1", language, secondaryLanguage)
                                            ) {
                                                predictiveDigits += "1"
                                                selectedCandidateIdx = 0
                                            } else {
                                                val cleanBefore = predictiveDigits.trimEnd('1')
                                                if (cleanBefore.isNotEmpty()) {
                                                    val committedWord = if (cleanBefore == predictiveDigits) {
                                                        selectedPrediction ?: cleanBefore
                                                    } else {
                                                        KeypadSystemEngine.predictDigits(
                                                            cleanBefore, activeSystem, language, shiftState,
                                                            secondaryLanguage = secondaryLanguage
                                                        ).firstOrNull() ?: cleanBefore
                                                    }
                                                    commitPrediction(committedWord, appendSpace = false)
                                                }
                                                pendingDigit = "1"
                                                cycleIdx = 0
                                                commitNonce += 1
                                            }
                                        }
                                        isPredictive && spec.digit != "1" -> {
                                            flushMultiTapPending()
                                            flushLetterWisePending()
                                            predictiveDigits += spec.digit
                                            selectedCandidateIdx = 0
                                        }
                                        else -> {
                                            if (predictiveDigits.isNotEmpty()) {
                                                commitPrediction(selectedPrediction ?: predictiveDigits, appendSpace = false)
                                            }
                                            flushLetterWisePending()
                                            if (pendingDigit == spec.digit) {
                                                cycleIdx = (cycleIdx + 1) % spec.cycleChars.length
                                            } else {
                                                flushMultiTapPending()
                                                pendingDigit = spec.digit
                                                cycleIdx = 0
                                            }
                                            commitNonce += 1
                                        }
                                    }
                                },
                                onLongClick = {
                                    onKeyClickFeedback()
                                    commitRawSymbol(spec.digit)
                                },
                                modifier = Modifier.weight(1f).fillMaxHeight().testTag(spec.tag)
                            )
                        }
                    }
                }
            }
        }

        // Bottom control row: * Shift/Symbols · 0 Space (Cursor Swipe) · # Enter/Shift+Enter (supports swapStarHash!)
        val newlineHint = stringResource(R.string.ime_enter_newline_short)
        val starSecondary = when (shiftState) {
            T9ShiftState.OFF -> stringResource(R.string.kbd_t9_caps)
            T9ShiftState.SHIFT -> stringResource(R.string.kbd_t9_caps).uppercase(language.locale())
            T9ShiftState.CAPS_LOCK -> stringResource(R.string.kbd_t9_caps_on)
        }
        val hashSecondary = if (shiftState != T9ShiftState.OFF && onCommitNewline != null) {
            newlineHint
        } else {
            enterLabel ?: stringResource(R.string.kbd_t9_enter)
        }

        @Composable
        fun StarShiftKey(keyMod: Modifier) {
            T9DialKey(
                primary = if (swapStarHash) "#" else "*",
                secondary = starSecondary,
                active = shiftState != T9ShiftState.OFF,
                accent = shiftState == T9ShiftState.CAPS_LOCK,
                theme = theme,
                sizeScale = clampedScale,
                onClick = {
                    onKeyClickFeedback()
                    val now = SystemClock.uptimeMillis()
                    val nextShift = nextShiftStateOnTap(shiftState, now, lastShiftTapMs)
                    lastShiftTapMs = now
                    onShiftStateChange(nextShift)
                },
                onLongClick = {
                    onKeyClickFeedback()
                    if (onOpenSymbolGrid != null) {
                        flushAllPending()
                        onOpenSymbolGrid.invoke()
                    } else {
                        onShiftStateChange(
                            if (shiftState == T9ShiftState.CAPS_LOCK) T9ShiftState.OFF else T9ShiftState.CAPS_LOCK
                        )
                    }
                },
                modifier = keyMod.testTag("t9_key_star")
            )
        }

        @Composable
        fun HashEnterKey(keyMod: Modifier) {
            T9DialKey(
                primary = if (swapStarHash) "*" else "#",
                secondary = hashSecondary,
                active = shiftState != T9ShiftState.OFF && onCommitNewline != null,
                accent = true,
                theme = theme,
                sizeScale = clampedScale,
                onClick = {
                    onKeyClickFeedback()
                    flushAllPending()
                    if (shiftState != T9ShiftState.OFF && onCommitNewline != null) {
                        onCommitNewline.invoke()
                        consumeSingleShotShift()
                    } else {
                        onSendKey(HidKeyMap.KEY_ENTER, 0, 66)
                    }
                },
                onLongClick = {
                    onKeyClickFeedback()
                    if (onCommitNewline != null) {
                        flushAllPending()
                        onCommitNewline.invoke()
                    } else {
                        commitRawSymbol(if (swapStarHash) "*" else "#")
                    }
                },
                modifier = keyMod.testTag("t9_key_hash")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().weight(0.95f),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (activeSystem != KeypadInputSystem.SURETYPE) {
                if (swapStarHash) {
                    HashEnterKey(Modifier.weight(1f).fillMaxHeight())
                } else {
                    StarShiftKey(Modifier.weight(1f).fillMaxHeight())
                }
            }
            val spaceCursorModifier = if (onMoveCursor != null) {
                Modifier.pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (!currentSwipeCursor) return@awaitEachGesture
                        var anchorX = down.position.x
                        var movingCursor = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (movingCursor) change.consume()
                                break
                            }
                            val dx = change.position.x - anchorX
                            if (!movingCursor && abs(dx) > cursorStepPx * 1.15f) {
                                movingCursor = true
                            }
                            if (movingCursor) {
                                change.consume()
                                val steps = (dx / cursorStepPx).toInt()
                                if (steps != 0) {
                                    val dir = if (steps > 0) 1 else -1
                                    repeat(abs(steps)) {
                                        onMoveCursor.invoke(dir)
                                    }
                                    onKeyClickFeedback()
                                    anchorX += steps * cursorStepPx
                                }
                            }
                        }
                    }
                }
            } else {
                Modifier
            }
            T9DialKey(
                primary = if (activeSystem == KeypadInputSystem.SURETYPE) "␣" else "0",
                secondary = when {
                    predictiveDigits.isNotEmpty() || sureSequence.isNotEmpty() -> stringResource(R.string.kbd_t9_space)
                    lwPendingDigit != null -> stringResource(R.string.kbd_t9_space)
                    pendingCharText != null && pendingDigit != "0" -> stringResource(R.string.kbd_t9_next)
                    else -> stringResource(R.string.kbd_t9_zero_hint)
                },
                active = pendingDigit == "0",
                accent = false,
                theme = theme,
                sizeScale = clampedScale,
                onClick = {
                    onKeyClickFeedback()
                    clearGlideAlternates()
                    when {
                        predictiveDigits.isNotEmpty() || sureSequence.isNotEmpty() -> {
                            val fallback = if (activeSystem == KeypadInputSystem.SURETYPE) sureSequence else predictiveDigits
                            commitPrediction(selectedPrediction ?: fallback, appendSpace = true)
                        }
                        lwPendingDigit != null -> flushLetterWisePending(appendText = " ")
                        activeSystem == KeypadInputSystem.SURETYPE -> {
                            flushMultiTapPending()
                            onCommitText(" ")
                            lastEndedWithPunct = false
                            lwWordPrefix = ""
                        }
                        pendingDigit == "0" -> {
                            cycleIdx = (cycleIdx + 1) % zeroSpec.cycleChars.length
                            commitNonce += 1
                        }
                        else -> {
                            flushMultiTapPending()
                            pendingDigit = "0"
                            cycleIdx = 0
                            commitNonce += 1
                        }
                    }
                },
                onLongClick = {
                    onKeyClickFeedback()
                    commitRawSymbol("0")
                },
                modifier = Modifier
                    .weight(if (activeSystem == KeypadInputSystem.SURETYPE) 2.2f else 1f)
                    .fillMaxHeight()
                    .then(spaceCursorModifier)
                    .testTag("t9_key_0")
            )
            if (activeSystem != KeypadInputSystem.SURETYPE && swapStarHash) {
                StarShiftKey(Modifier.weight(1f).fillMaxHeight())
            } else {
                HashEnterKey(Modifier.weight(1f).fillMaxHeight())
            }
        }

        // Utility row: Hold-to-Repeat Backspace / Clear · Dynamic Confirm / Shift+Enter / Submit
        Row(
            modifier = Modifier.fillMaxWidth().height(utilityRowHeight),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            T9ActionPill(
                label = stringResource(
                    if (pendingDigit != null || lwPendingDigit != null) R.string.kbd_t9_clear else R.string.kbd_t9_bksp
                ),
                highlighted = false,
                theme = theme,
                enableRepeat = true,
                onClick = {
                    onKeyClickFeedback()
                    performBackspaceStep(allowWordDelete = false)
                },
                onRepeatTick = { tickCount ->
                    onKeyClickFeedback()
                    performBackspaceStep(allowWordDelete = tickCount >= 10)
                },
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("t9_bksp")
            )
            val spaceLabel = stringResource(R.string.kbd_t9_space)
            val confirmPreview = when {
                pendingCharText != null -> if (pendingCharText == " ") spaceLabel else pendingCharText
                lwSelectedChar != null -> lwSelectedChar
                selectedPrediction != null -> selectedPrediction
                else -> null
            }
            val isShiftEnterReady = confirmPreview == null && shiftState != T9ShiftState.OFF && onCommitNewline != null
            val dynamicSendLabel = when {
                confirmPreview != null -> stringResource(R.string.kbd_t9_send_char, confirmPreview)
                isShiftEnterReady -> stringResource(R.string.ime_shift_enter_label)
                !enterLabel.isNullOrBlank() && enterLabel != "↵" -> enterLabel
                else -> stringResource(R.string.kbd_t9_send)
            }
            T9ActionPill(
                label = dynamicSendLabel,
                highlighted = confirmPreview != null || isShiftEnterReady,
                theme = theme,
                onClick = {
                    onKeyClickFeedback()
                    when {
                        confirmPreview != null -> flushAllPending()
                        isShiftEnterReady -> {
                            onCommitNewline?.invoke()
                            consumeSingleShotShift()
                        }
                        else -> onSendKey(HidKeyMap.KEY_ENTER, 0, 66)
                    }
                },
                onLongClick = if (onCommitNewline != null) ({
                    onKeyClickFeedback()
                    flushAllPending()
                    onCommitNewline.invoke()
                }) else null,
                modifier = Modifier.weight(1.25f).fillMaxHeight().testTag("t9_send")
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun T9DialKey(
    primary: String,
    secondary: String,
    active: Boolean,
    accent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    sizeScale: Float = 1.0f,
    theme: MechKeycapTheme? = null
) {
    val resolved = theme?.resolveColors()
    val containerColor = when {
        resolved != null && active -> resolved.accentFace
        resolved != null && accent -> resolved.modFace
        resolved != null -> resolved.alphaFace
        active -> MaterialTheme.colorScheme.primaryContainer
        accent -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = when {
        resolved != null && active -> resolved.accentSkirt
        resolved != null && accent -> resolved.modSkirt
        resolved != null -> resolved.alphaSkirt
        active -> MaterialTheme.colorScheme.primary
        accent -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    }
    val primaryColor = when {
        resolved != null && active -> resolved.accentInk
        resolved != null && accent -> resolved.modInk
        resolved != null -> resolved.alphaInk
        active -> MaterialTheme.colorScheme.onPrimaryContainer
        accent -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val secondaryColor = when {
        resolved != null -> primaryColor.copy(alpha = if (active) 0.92f else 0.72f)
        active -> MaterialTheme.colorScheme.primary
        accent -> MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val fontScale = sizeScale.coerceIn(0.86f, 1.18f)
    val primaryFontSp = (if (primary.length > 1) 16.5f else 18.5f) * fontScale
    val secondaryFontSp = 10.5f * fontScale
    val noFontPad = remember { PlatformTextStyle(includeFontPadding = false) }
    val shape = RoundedCornerShape(14.dp)

    Surface(
        shape = shape,
        color = containerColor,
        border = BorderStroke(if (active) 1.5.dp else 1.dp, borderColor),
        tonalElevation = if (active) 3.dp else 1.dp,
        modifier = modifier
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
        ) {
            Text(
                text = primary,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = primaryFontSp.sp,
                    lineHeight = (primaryFontSp + 2f).sp,
                    platformStyle = noFontPad
                ),
                fontWeight = FontWeight.SemiBold,
                color = primaryColor,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = secondary,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = secondaryFontSp.sp,
                    lineHeight = (secondaryFontSp + 2f).sp,
                    letterSpacing = 0.35.sp,
                    platformStyle = noFontPad
                ),
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = secondaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun T9ActionPill(
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    enableRepeat: Boolean = false,
    onRepeatTick: ((Int) -> Unit)? = null,
    theme: MechKeycapTheme? = null
) {
    val resolved = theme?.resolveColors()
    val bg = when {
        resolved != null && highlighted -> resolved.accentFace
        resolved != null -> resolved.modFace
        highlighted -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val fg = when {
        resolved != null && highlighted -> resolved.accentInk
        resolved != null -> resolved.modInk
        highlighted -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val border = when {
        resolved != null && highlighted -> resolved.accentSkirt
        resolved != null -> resolved.modSkirt
        highlighted -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    }

    val latestClick by rememberUpdatedState(onClick)
    val latestRepeat by rememberUpdatedState(onRepeatTick)
    val shape = RoundedCornerShape(14.dp)

    if (enableRepeat) {
        Surface(
            shape = shape,
            color = bg,
            border = BorderStroke(1.dp, border),
            modifier = modifier
                .clip(shape)
                .pointerInput(Unit) {
                    coroutineScope {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            latestClick()
                            val repeatJob = launch {
                                delay(380L)
                                var ticks = 0
                                while (true) {
                                    ticks += 1
                                    val cb = latestRepeat
                                    if (cb != null) cb(ticks) else latestClick()
                                    delay(if (ticks > 8) 60L else 85L)
                                }
                            }
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) break
                                }
                            } finally {
                                repeatJob.cancel()
                            }
                        }
                    }
                }
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    } else {
        Surface(
            shape = shape,
            color = bg,
            border = BorderStroke(1.dp, border),
            modifier = modifier
                .clip(shape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
