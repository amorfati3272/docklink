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
    modifier: Modifier = Modifier
) {
    var predictiveMode by rememberSaveable { mutableStateOf(true) }
    var predictiveDigits by remember { mutableStateOf("") }
    var selectedCandidateIdx by remember { mutableIntStateOf(0) }
    var lastShiftTapMs by remember { mutableLongStateOf(0L) }

    var pendingDigit by remember { mutableStateOf<String?>(null) }
    var cycleIdx by remember { mutableIntStateOf(0) }
    var commitNonce by remember { mutableIntStateOf(0) }

    val keyRows = remember(language) { t9RowsForLanguage(language) }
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

    val predictions = remember(predictiveMode, predictiveDigits, language, shiftState) {
        if (predictiveMode && predictiveDigits.isNotEmpty()) {
            T9PredictiveEngine.predict(
                digits = predictiveDigits,
                language = language,
                shiftState = shiftState
            )
        } else {
            emptyList()
        }
    }
    val selectedPrediction = predictions.getOrNull(
        selectedCandidateIdx.coerceIn(0, (predictions.size - 1).coerceAtLeast(0))
    )

    fun consumeSingleShotShift() {
        if (shiftState == T9ShiftState.SHIFT) {
            onShiftStateChange(T9ShiftState.OFF)
        }
    }

    fun flushMultiTapPending() {
        val text = pendingCharText ?: return
        onCommitText(text)
        pendingDigit = null
        cycleIdx = 0
        if (text.any { it.isLetter() }) {
            consumeSingleShotShift()
        }
    }

    fun commitPrediction(word: String, appendSpace: Boolean = false) {
        if (word.isEmpty()) return
        onCommitText(if (appendSpace) "$word " else word)
        predictiveDigits = ""
        selectedCandidateIdx = 0
        if (word.any { it.isLetter() }) {
            consumeSingleShotShift()
        }
    }

    fun flushAllPending() {
        flushMultiTapPending()
        if (predictiveDigits.isNotEmpty()) {
            commitPrediction(selectedPrediction ?: predictiveDigits, appendSpace = false)
        }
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

    Column(
        modifier = modifier
            .padding(top = 2.dp)
            .testTag("mech_t9_keypad"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Candidate bar: predictive suggestions OR multi-tap character cycle + T9/ABC + Lang + Shift badge
        val hasPendingPreview = activeSpec != null || predictions.isNotEmpty()
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (hasPendingPreview) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            border = BorderStroke(
                1.dp,
                if (hasPendingPreview) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                }
            ),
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
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState())
                        ) {
                            activeSpec.cycleChars.forEachIndexed { idx, rawCh ->
                                val display = if (rawCh == ' ') {
                                    "␣"
                                } else {
                                    applyT9CharCase(rawCh, shiftState, language)
                                }
                                val selected = idx == activeIdx
                                Surface(
                                    onClick = {
                                        onKeyClickFeedback()
                                        onCommitText(
                                            if (rawCh == ' ') " " else applyT9CharCase(rawCh, shiftState, language)
                                        )
                                        pendingDigit = null
                                        cycleIdx = 0
                                        if (rawCh.isLetter()) consumeSingleShotShift()
                                    },
                                    shape = CircleShape,
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(if (selected) 28.dp else 24.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = display,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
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
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState())
                        ) {
                            predictions.forEachIndexed { idx, word ->
                                val isPrimary = idx == selectedCandidateIdx.coerceIn(0, predictions.lastIndex)
                                Surface(
                                    onClick = {
                                        onKeyClickFeedback()
                                        commitPrediction(word, appendSpace = false)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isPrimary) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("t9_prediction_$idx")
                                ) {
                                    Text(
                                        text = word,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isPrimary) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        Text(
                            text = stringResource(R.string.kbd_t9_hint),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 2.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = {
                            flushAllPending()
                            predictiveMode = !predictiveMode
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = if (predictiveMode) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("t9_mode_toggle_chip")
                    ) {
                        Text(
                            text = if (predictiveMode) "T9" else "ABC",
                            style = MonoTextStyle.copy(fontSize = 11.sp),
                            fontWeight = FontWeight.Bold,
                            color = if (predictiveMode) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        onClick = {
                            flushAllPending()
                            onCycleLanguage()
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("t9_lang_cycle_chip")
                    ) {
                        Text(
                            text = language.code,
                            style = MonoTextStyle.copy(fontSize = 11.sp),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = when (shiftState) {
                            T9ShiftState.OFF -> MaterialTheme.colorScheme.surfaceContainerHigh
                            T9ShiftState.SHIFT -> MaterialTheme.colorScheme.primaryContainer
                            T9ShiftState.CAPS_LOCK -> MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.testTag("t9_shift_status_badge")
                    ) {
                        Text(
                            text = shiftChipText,
                            style = MonoTextStyle.copy(fontSize = 11.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = when (shiftState) {
                                T9ShiftState.OFF -> MaterialTheme.colorScheme.onSurfaceVariant
                                T9ShiftState.SHIFT -> MaterialTheme.colorScheme.onPrimaryContainer
                                T9ShiftState.CAPS_LOCK -> MaterialTheme.colorScheme.onPrimary
                            },
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Main 3x3 phone-style dialpad grid
        keyRows.forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { spec ->
                    val isCycling = pendingDigit == spec.digit
                    val isPredictiveActive = predictiveMode &&
                        spec.digit != "1" &&
                        predictiveDigits.endsWith(spec.digit)
                    val lettersText = when (shiftState) {
                        T9ShiftState.OFF -> spec.letters.lowercase(Locale.ROOT)
                        T9ShiftState.SHIFT, T9ShiftState.CAPS_LOCK -> spec.letters
                    }
                    T9DialKey(
                        primary = spec.digit,
                        secondary = lettersText,
                        active = isCycling || isPredictiveActive,
                        accent = false,
                        onClick = {
                            onKeyClickFeedback()
                            if (predictiveMode && spec.digit != "1") {
                                flushMultiTapPending()
                                predictiveDigits += spec.digit
                                selectedCandidateIdx = 0
                            } else {
                                if (predictiveDigits.isNotEmpty()) {
                                    commitPrediction(selectedPrediction ?: predictiveDigits, appendSpace = false)
                                }
                                if (pendingDigit == spec.digit) {
                                    cycleIdx = (cycleIdx + 1) % spec.cycleChars.length
                                } else {
                                    flushMultiTapPending()
                                    pendingDigit = spec.digit
                                    cycleIdx = 0
                                }
                                commitNonce += 1
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag(spec.tag)
                    )
                }
            }
        }

        // * Shift/Caps Lock · 0 (Space / 0) · # Enter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.92f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            T9DialKey(
                primary = "*",
                secondary = when (shiftState) {
                    T9ShiftState.OFF -> stringResource(R.string.kbd_t9_caps)
                    T9ShiftState.SHIFT -> stringResource(R.string.kbd_t9_caps).uppercase(language.locale())
                    T9ShiftState.CAPS_LOCK -> stringResource(R.string.kbd_t9_caps_on)
                },
                active = shiftState != T9ShiftState.OFF,
                accent = shiftState == T9ShiftState.CAPS_LOCK,
                onClick = {
                    onKeyClickFeedback()
                    val now = SystemClock.uptimeMillis()
                    val nextShift = nextShiftStateOnTap(
                        current = shiftState,
                        nowMs = now,
                        lastTapMs = lastShiftTapMs
                    )
                    lastShiftTapMs = now
                    onShiftStateChange(nextShift)
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("t9_key_star")
            )
            T9DialKey(
                primary = "0",
                secondary = when {
                    predictiveDigits.isNotEmpty() -> stringResource(R.string.kbd_t9_space)
                    pendingCharText != null && pendingDigit != "0" -> stringResource(R.string.kbd_t9_next)
                    else -> stringResource(R.string.kbd_t9_zero_hint)
                },
                active = pendingDigit == "0",
                accent = false,
                onClick = {
                    onKeyClickFeedback()
                    if (predictiveDigits.isNotEmpty()) {
                        commitPrediction(selectedPrediction ?: predictiveDigits, appendSpace = true)
                    } else if (pendingDigit == "0") {
                        cycleIdx = (cycleIdx + 1) % zeroSpec.cycleChars.length
                        commitNonce += 1
                    } else {
                        flushMultiTapPending()
                        pendingDigit = "0"
                        cycleIdx = 0
                        commitNonce += 1
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("t9_key_0")
            )
            T9DialKey(
                primary = "#",
                secondary = stringResource(R.string.kbd_t9_enter),
                active = false,
                accent = true,
                onClick = {
                    onKeyClickFeedback()
                    flushAllPending()
                    onSendKey(HidKeyMap.KEY_ENTER, 0, 66)
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("t9_key_hash")
            )
        }

        // Clean utility row: Backspace / Clear · Confirm / Send (no redundant 0 button)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            T9ActionPill(
                label = stringResource(
                    if (pendingDigit != null) R.string.kbd_t9_clear else R.string.kbd_t9_bksp
                ),
                highlighted = false,
                onClick = {
                    onKeyClickFeedback()
                    when {
                        pendingDigit != null -> {
                            pendingDigit = null
                            cycleIdx = 0
                        }
                        predictiveDigits.isNotEmpty() -> {
                            predictiveDigits = predictiveDigits.dropLast(1)
                            selectedCandidateIdx = 0
                        }
                        else -> onSendKey(HidKeyMap.KEY_BACKSPACE, 0, 67)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("t9_bksp")
            )
            val confirmPreview = when {
                pendingCharText != null -> if (pendingCharText == " ") "Space" else pendingCharText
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
                onClick = {
                    onKeyClickFeedback()
                    flushAllPending()
                },
                modifier = Modifier
                    .weight(1.25f)
                    .fillMaxHeight()
                    .testTag("t9_send")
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
    modifier: Modifier = Modifier
) {
    val containerColor = when {
        active -> MaterialTheme.colorScheme.primaryContainer
        accent -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = when {
        active -> MaterialTheme.colorScheme.primary
        accent -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    }
    val primaryColor = when {
        active -> MaterialTheme.colorScheme.onPrimaryContainer
        accent -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val secondaryColor = when {
        active -> MaterialTheme.colorScheme.primary
        accent -> MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(if (active) 1.5.dp else 1.dp, borderColor),
        tonalElevation = if (active) 3.dp else 1.dp,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = primary,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 23.sp,
                    lineHeight = 25.sp
                ),
                fontWeight = FontWeight.SemiBold,
                color = primaryColor,
                maxLines = 1
            )
            Text(
                text = secondary,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    letterSpacing = 0.6.sp
                ),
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
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            1.dp,
            if (highlighted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            }
        ),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold,
                color = if (highlighted) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
