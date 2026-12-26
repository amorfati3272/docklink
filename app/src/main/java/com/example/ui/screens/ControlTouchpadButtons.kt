package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BluetoothHidController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun CompactMiddleClickButton(
    enabled: Boolean,
    minHeightDp: Int,
    cornerRadiusDp: Int,
    testTagName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentTint = if (enabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(cornerRadiusDp.dp),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .width(52.dp)
            .heightIn(min = minHeightDp.dp)
            .semantics { contentDescription = "Middle click" }
            .testTag(testTagName)
    ) {
        // Minimal scroll-wheel glyph (no "Mid" text label)
        Box(
            modifier = Modifier
                .width(10.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(contentTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(contentTint)
            )
        }
    }
}

internal const val LEFT_CLICK_HOLD_DELAY_MS = 280L

@Composable
internal fun HoldableLeftClickButton(
    isBluetoothHid: Boolean,
    dragLocked: Boolean,
    isExternallyPressed: Boolean,
    isExternallyHeld: Boolean,
    cornerRadiusDp: Int,
    minHeightDp: Int,
    testTagName: String,
    onHeldChanged: (Boolean) -> Unit,
    onUnlockDrag: () -> Unit,
    onHidClick: (buttonBit: Int) -> Unit,
    onSetHidButton: (buttonBit: Int, pressed: Boolean) -> Unit,
    onAdbTap: (Float, Float) -> Unit,
    compactLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestIsHid by rememberUpdatedState(isBluetoothHid)
    val latestDragLocked by rememberUpdatedState(dragLocked)
    val latestOnHeldChanged by rememberUpdatedState(onHeldChanged)
    val latestOnUnlockDrag by rememberUpdatedState(onUnlockDrag)
    val latestOnHidClick by rememberUpdatedState(onHidClick)
    val latestOnSetHidBtn by rememberUpdatedState(onSetHidButton)
    val latestOnAdbTap by rememberUpdatedState(onAdbTap)

    var isPressed by remember { mutableStateOf(false) }
    var isHolding by remember { mutableStateOf(false) }
    var holdTimerJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            holdTimerJob?.cancel()
            holdTimerJob = null
            if (isHolding) {
                isHolding = false
                latestOnHeldChanged(false)
                if (latestIsHid) {
                    latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, false)
                }
            }
            isPressed = false
        }
    }

    val showHeld = isHolding || isExternallyHeld
    val showPressed = (isPressed || isExternallyPressed) && !showHeld
    val buttonScale by animateFloatAsState(
        targetValue = if (showPressed || showHeld) 0.96f else 1f,
        label = "${testTagName}_scale"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            showHeld -> MaterialTheme.colorScheme.tertiary
            showPressed -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.primary
        },
        label = "${testTagName}_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            showHeld -> MaterialTheme.colorScheme.onTertiary
            showPressed -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onPrimary
        },
        label = "${testTagName}_fg"
    )
    val shape = RoundedCornerShape(cornerRadiusDp.dp)

    Surface(
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .heightIn(min = minHeightDp.dp)
            .graphicsLayer {
                scaleX = buttonScale
                scaleY = buttonScale
            }
            .clip(shape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    holdTimerJob?.cancel()
                    holdTimerJob = null
                    val wasDragLocked = latestDragLocked
                    var enteredHold = false
                    isPressed = true

                    if (latestIsHid && !wasDragLocked) {
                        holdTimerJob = scope.launch {
                            delay(LEFT_CLICK_HOLD_DELAY_MS)
                            enteredHold = true
                            isHolding = true
                            latestOnHeldChanged(true)
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, true)
                        }
                    }

                    val released = waitForUpOrCancellation() != null
                    holdTimerJob?.cancel()
                    holdTimerJob = null
                    isPressed = false

                    if (!released) {
                        if (enteredHold) {
                            isHolding = false
                            latestOnHeldChanged(false)
                            if (latestIsHid) {
                                latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, false)
                            }
                        } else if (wasDragLocked && latestIsHid) {
                            latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, false)
                            latestOnUnlockDrag()
                        }
                        return@awaitEachGesture
                    }

                    if (latestIsHid) {
                        when {
                            wasDragLocked -> {
                                latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, false)
                                latestOnUnlockDrag()
                                isHolding = false
                                latestOnHeldChanged(false)
                            }
                            enteredHold -> {
                                latestOnSetHidBtn(BluetoothHidController.MOUSE_LEFT, false)
                                isHolding = false
                                latestOnHeldChanged(false)
                            }
                            else -> {
                                latestOnHidClick(BluetoothHidController.MOUSE_LEFT)
                            }
                        }
                    } else {
                        latestOnAdbTap(0.5f, 0.5f)
                    }
                }
            }
            .testTag(testTagName)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compactLabel != null) 4.dp else 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = when {
                    compactLabel != null && showHeld -> "Hold"
                    compactLabel != null -> compactLabel
                    else -> stringResource(
                        when {
                            showHeld -> R.string.control_holding_left
                            showPressed -> R.string.control_left_pressed
                            else -> R.string.control_left_click
                        }
                    )
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun HoldableRightClickButton(
    isBluetoothHid: Boolean,
    isExternallyPressed: Boolean = false,
    cornerRadiusDp: Int,
    minHeightDp: Int,
    testTagName: String,
    amoledBlack: Boolean = false,
    compactLabel: String? = null,
    onHidClick: (buttonBit: Int) -> Unit,
    onSetHidButton: (buttonBit: Int, pressed: Boolean) -> Unit,
    onFallbackTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestIsHid by rememberUpdatedState(isBluetoothHid)
    val latestOnHidClick by rememberUpdatedState(onHidClick)
    val latestOnSetHidBtn by rememberUpdatedState(onSetHidButton)
    val latestOnFallbackTap by rememberUpdatedState(onFallbackTap)

    var isPressed by remember { mutableStateOf(false) }
    var isHolding by remember { mutableStateOf(false) }
    var holdTimerJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            holdTimerJob?.cancel()
            holdTimerJob = null
            if (isHolding) {
                isHolding = false
                if (latestIsHid) {
                    latestOnSetHidBtn(BluetoothHidController.MOUSE_RIGHT, false)
                }
            }
            isPressed = false
        }
    }

    val showHeld = isHolding
    val showPressed = (isPressed || isExternallyPressed) && !showHeld
    val buttonScale by animateFloatAsState(
        targetValue = if (showPressed || showHeld) 0.96f else 1f,
        label = "${testTagName}_scale"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            showHeld -> MaterialTheme.colorScheme.tertiary
            showPressed -> MaterialTheme.colorScheme.secondaryContainer
            amoledBlack -> Color(0xFF1A1A1A)
            else -> MaterialTheme.colorScheme.surfaceVariant
        },
        label = "${testTagName}_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            showHeld -> MaterialTheme.colorScheme.onTertiary
            showPressed -> MaterialTheme.colorScheme.onSecondaryContainer
            amoledBlack -> Color.White
            else -> MaterialTheme.colorScheme.onSurface
        },
        label = "${testTagName}_fg"
    )
    val shape = RoundedCornerShape(cornerRadiusDp.dp)

    Surface(
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        border = if (amoledBlack && !showHeld && !showPressed) BorderStroke(1.dp, Color(0xFF383838)) else null,
        modifier = modifier
            .heightIn(min = minHeightDp.dp)
            .graphicsLayer {
                scaleX = buttonScale
                scaleY = buttonScale
            }
            .clip(shape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    holdTimerJob?.cancel()
                    holdTimerJob = null
                    var enteredHold = false
                    isPressed = true

                    if (latestIsHid) {
                        holdTimerJob = scope.launch {
                            delay(LEFT_CLICK_HOLD_DELAY_MS)
                            enteredHold = true
                            isHolding = true
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            latestOnSetHidBtn(BluetoothHidController.MOUSE_RIGHT, true)
                        }
                    }

                    val released = waitForUpOrCancellation() != null
                    holdTimerJob?.cancel()
                    holdTimerJob = null
                    isPressed = false

                    if (!released) {
                        if (enteredHold) {
                            isHolding = false
                            if (latestIsHid) {
                                latestOnSetHidBtn(BluetoothHidController.MOUSE_RIGHT, false)
                            }
                        }
                        return@awaitEachGesture
                    }

                    if (latestIsHid) {
                        if (enteredHold) {
                            latestOnSetHidBtn(BluetoothHidController.MOUSE_RIGHT, false)
                            isHolding = false
                        } else {
                            latestOnHidClick(BluetoothHidController.MOUSE_RIGHT)
                        }
                    } else {
                        latestOnFallbackTap()
                    }
                }
            }
            .testTag(testTagName)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compactLabel != null) 4.dp else 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = when {
                    compactLabel != null && showHeld -> "Hold"
                    compactLabel != null -> compactLabel
                    showHeld -> "Holding"
                    showPressed -> stringResource(R.string.control_right_pressed)
                    else -> stringResource(R.string.control_right_click)
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
