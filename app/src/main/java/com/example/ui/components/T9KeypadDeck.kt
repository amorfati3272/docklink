package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.hid.HidKeyMap
import com.example.ui.theme.MonoTextStyle
import java.util.Locale
import kotlinx.coroutines.delay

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
    modifier: Modifier = Modifier
) {
    var localSystemId by rememberSaveable { mutableStateOf(inputSystem.id) }
    val activeSystem = if (onInputSystemChange != null) inputSystem else KeypadInputSystem.fromId(localSystemId)

    var predictiveDigits by remember { mutableStateOf("") }
    var sureSequence by remember { mutableStateOf("") }
    var selectedCandidateIdx by remember { mutableIntStateOf(0) }
    var lastShiftTapMs by remember { mutableLongStateOf(0L) }

    // Multi-tap (ABC / digit '1' / '0') state
    var pendingDigit by remember { mutableStateOf<String?>(null) }
    var cycleIdx by remember { mutableIntStateOf(0) }
    var commitNonce by remember { mutableIntStateOf(0) }

    // LetterWise state: current word context + active key choices + selected index
    var lwWordPrefix by remember { mutableStateOf("") }
    var lwPendingDigit by remember { mutableStateOf<String?>(null) }
    var lwChoiceIdx by remember { mutableIntStateOf(0) }

    // eZiText next-word state
    var lastCommittedWord by remember { mutableStateOf("") }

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

    val predictions = remember(activeSystem, predictiveDigits, sureSequence, language, shiftState) {
        when (activeSystem) {
            KeypadInputSystem.T9,
            KeypadInputSystem.ITAP,
            KeypadInputSystem.EZITEXT -> {
                if (predictiveDigits.isNotEmpty()) {
                    KeypadSystemEngine.predictDigits(
                        digits = predictiveDigits,
                        system = activeSystem,
                        language = language,
                        shiftState = shiftState
                    )
                } else emptyList()
            }
            KeypadInputSystem.SURETYPE -> {
                if (sureSequence.isNotEmpty()) {
                    KeypadSystemEngine.predictSureType(
                        keySequence = sureSequence,
                        language = language,
                        shiftState = shiftState
                    )
                } else emptyList()
            }
            else -> emptyList()
        }
    }
    val selectedPrediction = predictions.getOrNull(
        selectedCandidateIdx.coerceIn(0, (predictions.size - 1).coerceAtLeast(0))
    )

    val nextWordSuggestions = remember(activeSystem, lastCommittedWord, predictions, lwChoices, activeSpec, language, shiftState) {
        if (activeSystem == KeypadInputSystem.EZITEXT &&
            predictions.isEmpty() &&
            lwChoices.isEmpty() &&
            activeSpec == null &&
            lastCommittedWord.isNotBlank()
        ) {
            KeypadSystemEngine.predictNextWord(lastCommittedWord, language, shiftState)
        } else emptyList()
    }

    fun consumeSingleShotShift() {
        if (shiftState == T9ShiftState.SHIFT) {
            onShiftStateChange(T9ShiftState.OFF)
        }
    }

    fun flushMultiTapPending() {
        val text = pendingCharText ?: return
        onCommitText(text)
        if (text == " ") {
            lwWordPrefix = ""
        } else {
            lwWordPrefix += text
        }
        pendingDigit = null
        cycleIdx = 0
        if (text.any { it.isLetter() }) {
            consumeSingleShotShift()
        }
    }

    fun flushLetterWisePending(appendText: String = "") {
        val ch = lwSelectedChar ?: return
        onCommitText(ch + appendText)
        lwWordPrefix = if (appendText.contains(' ')) "" else lwWordPrefix + ch
        if (appendText.contains(' ')) {
            lastCommittedWord = lwWordPrefix
        }
        lwPendingDigit = null
        lwChoiceIdx = 0
        if (ch.any { it.isLetter() }) {
            consumeSingleShotShift()
        }
    }

    fun commitPrediction(word: String, appendSpace: Boolean = false) {
        if (word.isEmpty()) return
        onCommitText(if (appendSpace) "$word " else word)
        lastCommittedWord = word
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

    fun selectSystem(next: KeypadInputSystem) {
        if (next == activeSystem) return
        flushAllPending()
        localSystemId = next.id
        onInputSystemChange?.invoke(next)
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

    Column(
        modifier = modifier
            .padding(top = 2.dp)
            .testTag("mech_t9_keypad"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Optional compact system selector strip (T9 · ABC · iTap · LW · eZi · Sure)
        if (showSystemStrip) {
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

        // Candidate bar: multi-tap cycle OR LetterWise ranked chars OR predictions OR next-word chips
        val hasPendingPreview = activeSpec != null || lwChoices.isNotEmpty() || predictions.isNotEmpty() || nextWordSuggestions.isNotEmpty()
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (hasPendingPreview) barActiveContainer else barContainer,
            border = BorderStroke(1.dp, if (hasPendingPreview) accentBg.copy(alpha = 0.65f) else barBorder.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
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
                                        onCommitText(committed)
                                        lwWordPrefix = if (committed == " ") "" else lwWordPrefix + committed
                                        pendingDigit = null
                                        cycleIdx = 0
                                        if (rawCh.isLetter()) consumeSingleShotShift()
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
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())
                        ) {
                            predictions.forEachIndexed { idx, word ->
                                val isPrimary = idx == selectedCandidateIdx.coerceIn(0, predictions.lastIndex)
                                Surface(
                                    onClick = {
                                        onKeyClickFeedback()
                                        commitPrediction(word, appendSpace = false)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isPrimary) accentBg else barContainer,
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("t9_prediction_$idx")
                                ) {
                                    Text(
                                        text = word,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isPrimary) accentInk else barInk,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        Text(
                            text = activeSystem.description,
                            style = MaterialTheme.typography.labelMedium,
                            color = barInk.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(horizontal = 2.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = {
                            onKeyClickFeedback()
                            val entries = KeypadInputSystem.entries
                            selectSystem(entries[(entries.indexOf(activeSystem) + 1) % entries.size])
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = accentBg.copy(alpha = 0.18f),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("t9_mode_toggle_chip")
                    ) {
                        Text(
                            text = activeSystem.shortLabel,
                            style = MonoTextStyle.copy(fontSize = 11.sp),
                            fontWeight = FontWeight.Bold,
                            color = barInk,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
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
                            text = language.code,
                            style = MonoTextStyle.copy(fontSize = 11.sp),
                            fontWeight = FontWeight.Bold,
                            color = barInk,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (shiftState == T9ShiftState.CAPS_LOCK) accentBg else barContainer,
                        modifier = Modifier.testTag("t9_shift_status_badge")
                    ) {
                        Text(
                            text = shiftChipText,
                            style = MonoTextStyle.copy(fontSize = 11.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = if (shiftState == T9ShiftState.CAPS_LOCK) accentInk else barInk,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        if (activeSystem == KeypadInputSystem.SURETYPE) {
            // 5-column BlackBerry SureType reduced-QWERTY layout
            sureRows.forEachIndexed { rIdx, row ->
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (rIdx == 2) {
                        // Shift key on bottom-left of SureType row
                        T9DialKey(
                            primary = "⇧",
                            secondary = shiftChipText,
                            active = shiftState != T9ShiftState.OFF,
                            accent = shiftState == T9ShiftState.CAPS_LOCK,
                            theme = theme,
                            onClick = {
                                onKeyClickFeedback()
                                val now = SystemClock.uptimeMillis()
                                val nextShift = nextShiftStateOnTap(shiftState, now, lastShiftTapMs)
                                lastShiftTapMs = now
                                onShiftStateChange(nextShift)
                            },
                            modifier = Modifier.weight(0.9f).fillMaxHeight().testTag("t9_key_star")
                        )
                    }
                    row.forEach { spec ->
                        val label = if (shiftState == T9ShiftState.OFF) spec.label.lowercase(Locale.ROOT) else spec.label
                        T9DialKey(
                            primary = label,
                            secondary = spec.subLabel,
                            active = sureSequence.endsWith(spec.id.first()),
                            accent = false,
                            theme = theme,
                            onClick = {
                                onKeyClickFeedback()
                                flushMultiTapPending()
                                sureSequence += spec.id.first()
                                selectedCandidateIdx = 0
                            },
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag(spec.tag)
                        )
                    }
                }
            }
        } else {
            // Classic 3x3 phone dialpad grid (T9, ABC, iTap, LetterWise, eZiText)
            keyRows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                            onClick = {
                                onKeyClickFeedback()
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
                            modifier = Modifier.weight(1f).fillMaxHeight().testTag(spec.tag)
                        )
                    }
                }
            }
        }

        // Bottom control row: * Shift · 0 Space · # Enter
        Row(
            modifier = Modifier.fillMaxWidth().weight(0.92f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (activeSystem != KeypadInputSystem.SURETYPE) {
                T9DialKey(
                    primary = "*",
                    secondary = when (shiftState) {
                        T9ShiftState.OFF -> stringResource(R.string.kbd_t9_caps)
                        T9ShiftState.SHIFT -> stringResource(R.string.kbd_t9_caps).uppercase(language.locale())
                        T9ShiftState.CAPS_LOCK -> stringResource(R.string.kbd_t9_caps_on)
                    },
                    active = shiftState != T9ShiftState.OFF,
                    accent = shiftState == T9ShiftState.CAPS_LOCK,
                    theme = theme,
                    onClick = {
                        onKeyClickFeedback()
                        val now = SystemClock.uptimeMillis()
                        val nextShift = nextShiftStateOnTap(shiftState, now, lastShiftTapMs)
                        lastShiftTapMs = now
                        onShiftStateChange(nextShift)
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight().testTag("t9_key_star")
                )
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
                onClick = {
                    onKeyClickFeedback()
                    when {
                        predictiveDigits.isNotEmpty() || sureSequence.isNotEmpty() -> {
                            val fallback = if (activeSystem == KeypadInputSystem.SURETYPE) sureSequence else predictiveDigits
                            commitPrediction(selectedPrediction ?: fallback, appendSpace = true)
                        }
                        lwPendingDigit != null -> flushLetterWisePending(appendText = " ")
                        activeSystem == KeypadInputSystem.SURETYPE -> {
                            flushMultiTapPending()
                            onCommitText(" ")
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
                modifier = Modifier.weight(if (activeSystem == KeypadInputSystem.SURETYPE) 2.2f else 1f).fillMaxHeight().testTag("t9_key_0")
            )
            T9DialKey(
                primary = "#",
                secondary = enterLabel ?: stringResource(R.string.kbd_t9_enter),
                active = false,
                accent = true,
                theme = theme,
                onClick = {
                    onKeyClickFeedback()
                    flushAllPending()
                    onSendKey(HidKeyMap.KEY_ENTER, 0, 66)
                },
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("t9_key_hash")
            )
        }

        // Utility row: Backspace / Clear · Confirm / Send
        Row(
            modifier = Modifier.fillMaxWidth().height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            T9ActionPill(
                label = stringResource(
                    if (pendingDigit != null || lwPendingDigit != null) R.string.kbd_t9_clear else R.string.kbd_t9_bksp
                ),
                highlighted = false,
                theme = theme,
                onClick = {
                    onKeyClickFeedback()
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
                        else -> {
                            lwWordPrefix = lwWordPrefix.dropLast(1)
                            onSendKey(HidKeyMap.KEY_BACKSPACE, 0, 67)
                        }
                    }
                },
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("t9_bksp")
            )
            val confirmPreview = when {
                pendingCharText != null -> if (pendingCharText == " ") "Space" else pendingCharText
                lwSelectedChar != null -> lwSelectedChar
                selectedPrediction != null -> selectedPrediction
                else -> null
            }
            T9ActionPill(
                label = if (confirmPreview != null) {
                    stringResource(R.string.kbd_t9_send_char, confirmPreview)
                } else {
                    stringResource(R.string.kbd_t9_send)
                },
                highlighted = confirmPreview != null,
                theme = theme,
                onClick = {
                    onKeyClickFeedback()
                    flushAllPending()
                },
                modifier = Modifier.weight(1.25f).fillMaxHeight().testTag("t9_send")
            )
        }
    }
}

@Composable
private fun T9DialKey(
    primary: String,
    secondary: String,
    active: Boolean,
    accent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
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
        resolved != null -> primaryColor.copy(alpha = if (active) 0.9f else 0.7f)
        active -> MaterialTheme.colorScheme.primary
        accent -> MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(if (active) 1.5.dp else 1.dp, borderColor),
        tonalElevation = if (active) 3.dp else 1.dp,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = primary,
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 21.sp, lineHeight = 23.sp),
                fontWeight = FontWeight.SemiBold,
                color = primaryColor,
                maxLines = 1
            )
            Text(
                text = secondary,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.5.sp),
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = secondaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun T9ActionPill(
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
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
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier.heightIn(min = 48.dp)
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
