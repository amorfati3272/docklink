package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.ControllerVibrationEngine
import com.example.data.GamepadStyle
import com.example.ui.icons.filled.Bolt
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
internal fun AbxyCluster(
    buttonsMask: Int,
    onAbxyMaskChanged: (Int) -> Unit,
    buttonSize: Dp,
    hapticsEnabled: Boolean = true,
    gamepadStyle: GamepadStyle = GamepadStyle.XBOX,
    holdLockEnabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    val vibCtx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibStrength by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    val latestOnAbxyMaskChanged by rememberUpdatedState(onAbxyMaskChanged)
    val latestHoldLock by rememberUpdatedState(holdLockEnabled)
    var latchedMask by remember { mutableIntStateOf(0) }
    val padSpan = buttonSize * 2.68f

    LaunchedEffect(holdLockEnabled) {
        if (!holdLockEnabled && latchedMask != 0) {
            latchedMask = 0
            latestOnAbxyMaskChanged(0)
        }
    }

    val yActive = (buttonsMask and BluetoothHidController.GAMEPAD_BTN_Y) != 0
    val xActive = (buttonsMask and BluetoothHidController.GAMEPAD_BTN_X) != 0
    val bActive = (buttonsMask and BluetoothHidController.GAMEPAD_BTN_B) != 0
    val aActive = (buttonsMask and BluetoothHidController.GAMEPAD_BTN_A) != 0

    val yLatched = (latchedMask and BluetoothHidController.GAMEPAD_BTN_Y) != 0
    val xLatched = (latchedMask and BluetoothHidController.GAMEPAD_BTN_X) != 0
    val bLatched = (latchedMask and BluetoothHidController.GAMEPAD_BTN_B) != 0
    val aLatched = (latchedMask and BluetoothHidController.GAMEPAD_BTN_A) != 0

    fun faceComboLabel(slot: String): String = if (gamepadStyle == GamepadStyle.DUALSENSE) {
        when (slot) {
            "top" -> "Triangle"
            "left" -> "Square"
            "right" -> "Circle"
            else -> "Cross"
        }
    } else {
        when (slot) {
            "top" -> gamepadStyle.topLabel
            "left" -> gamepadStyle.leftLabel
            "right" -> gamepadStyle.rightLabel
            else -> gamepadStyle.bottomLabel
        }
    }

    val activeLabels = buildList {
        if (aActive) add(faceComboLabel("bottom"))
        if (yActive) add(faceComboLabel("top"))
        if (xActive) add(faceComboLabel("left"))
        if (bActive) add(faceComboLabel("right"))
    }
    val latchedLabels = buildList {
        if (aLatched) add(faceComboLabel("bottom"))
        if (yLatched) add(faceComboLabel("top"))
        if (xLatched) add(faceComboLabel("left"))
        if (bLatched) add(faceComboLabel("right"))
    }
    val isMultiPress = activeLabels.size >= 2
    val hasLatched = holdLockEnabled && latchedLabels.isNotEmpty()
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(padSpan)
            .testTag("gamepad_abxy_pad")
            .pointerInput(buttonSize, holdLockEnabled) {
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    firstDown.consume()

                    val width = size.width.toFloat()
                    val height = size.height.toFloat()
                    val btnSizePx = width / 2.68f
                    val btnRadius = btnSizePx / 2f

                    val centerY = Offset(width / 2f, btnRadius)
                    val centerA = Offset(width / 2f, height - btnRadius)
                    val centerX = Offset(btnRadius, height / 2f)
                    val centerB = Offset(width - btnRadius, height / 2f)
                    val diamondCenter = Offset(width / 2f, height / 2f)

                    val bridgeHitRadius = btnSizePx * 0.92f
                    val edgeChordThreshold = btnSizePx * 0.48f
                    val fallbackSnapRadius = btnSizePx * 1.15f
                    val centerDeadRadius = btnSizePx * 0.10f

                    val targets = listOf(
                        BluetoothHidController.GAMEPAD_BTN_Y to centerY,
                        BluetoothHidController.GAMEPAD_BTN_X to centerX,
                        BluetoothHidController.GAMEPAD_BTN_B to centerB,
                        BluetoothHidController.GAMEPAD_BTN_A to centerA
                    )
                    val adjacentEdges = listOf(
                        Triple(BluetoothHidController.GAMEPAD_BTN_Y, BluetoothHidController.GAMEPAD_BTN_B, centerY to centerB),
                        Triple(BluetoothHidController.GAMEPAD_BTN_B, BluetoothHidController.GAMEPAD_BTN_A, centerB to centerA),
                        Triple(BluetoothHidController.GAMEPAD_BTN_A, BluetoothHidController.GAMEPAD_BTN_X, centerA to centerX),
                        Triple(BluetoothHidController.GAMEPAD_BTN_X, BluetoothHidController.GAMEPAD_BTN_Y, centerX to centerY)
                    )

                    fun pointToSegmentDist(p: Offset, a: Offset, b: Offset): Pair<Float, Float> {
                        val abx = b.x - a.x
                        val aby = b.y - a.y
                        val lenSq = abx * abx + aby * aby
                        if (lenSq <= 1e-4f) return hypot(p.x - a.x, p.y - a.y) to 0f
                        val t = (((p.x - a.x) * abx + (p.y - a.y) * aby) / lenSq).coerceIn(0f, 1f)
                        val projX = a.x + abx * t
                        val projY = a.y + aby * t
                        return hypot(p.x - projX, p.y - projY) to t
                    }

                    fun maskForPosition(pos: Offset): Int {
                        var hitMask = 0
                        var nearestBit = 0
                        var nearestDist = Float.MAX_VALUE
                        for ((bit, center) in targets) {
                            val d = hypot(pos.x - center.x, pos.y - center.y)
                            if (d <= bridgeHitRadius) {
                                hitMask = hitMask or bit
                            }
                            if (d < nearestDist) {
                                nearestDist = d
                                nearestBit = bit
                            }
                        }
                        // Pressing between any two adjacent face buttons reliably chords both
                        for ((bitA, bitB, endpoints) in adjacentEdges) {
                            val (segDist, t) = pointToSegmentDist(pos, endpoints.first, endpoints.second)
                            if (segDist <= edgeChordThreshold && t in 0.18f..0.82f) {
                                hitMask = hitMask or bitA or bitB
                            }
                        }
                        if (hitMask == 0 && nearestDist <= fallbackSnapRadius) {
                            val distFromMiddle = hypot(pos.x - diamondCenter.x, pos.y - diamondCenter.y)
                            if (distFromMiddle >= centerDeadRadius) {
                                hitMask = nearestBit
                            }
                        }
                        return hitMask
                    }

                    var lastMask = 0
                    val downTimeMs = System.currentTimeMillis()
                    val startPos = firstDown.position
                    val initialTouchMask = maskForPosition(startPos)
                    var draggedFar = false
                    var touchMaskNow = initialTouchMask
                    var toggleOffBits = if (latestHoldLock) (latchedMask and initialTouchMask) else 0
                    var sessionAddedMask = 0

                    fun emitEffective(touchMask: Int) {
                        val effective = if (latestHoldLock) {
                            (latchedMask and toggleOffBits.inv()) or touchMask or sessionAddedMask
                        } else {
                            touchMask
                        }
                        if (effective != lastMask) {
                            val newlyPressed = effective and lastMask.inv()
                            lastMask = effective
                            if (hapticsEnabled && newlyPressed != 0) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                ControllerVibrationEngine.quickPulse(vibCtx, true, vibStrength, heavy = false)
                            }
                            latestOnAbxyMaskChanged(effective)
                        }
                    }

                    touchMaskNow = initialTouchMask
                    if (latestHoldLock && toggleOffBits == 0) {
                        sessionAddedMask = initialTouchMask
                    }
                    emitEffective(touchMaskNow)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val activePointers = event.changes.filter { it.pressed }
                            event.changes.forEach { it.consume() }
                            if (activePointers.isEmpty()) break
                            var nextTouch = 0
                            for (p in activePointers) {
                                if (hypot(p.position.x - startPos.x, p.position.y - startPos.y) >= 12.dp.toPx()) {
                                    draggedFar = true
                                }
                                nextTouch = nextTouch or maskForPosition(p.position)
                            }
                            touchMaskNow = nextTouch
                            if (latestHoldLock && toggleOffBits == 0) {
                                sessionAddedMask = sessionAddedMask or nextTouch
                            }
                            emitEffective(touchMaskNow)
                        }
                    } finally {
                        if (latestHoldLock) {
                            val heldLong = (System.currentTimeMillis() - downTimeMs) >= 180L
                            val shouldPersistLatch = toggleOffBits == 0 && (draggedFar || heldLong)
                            val nextLatched = if (toggleOffBits != 0) {
                                latchedMask and toggleOffBits.inv()
                            } else if (shouldPersistLatch) {
                                latchedMask or sessionAddedMask
                            } else {
                                latchedMask
                            }
                            latchedMask = nextLatched
                            latestOnAbxyMaskChanged(nextLatched)
                        } else {
                            latchedMask = 0
                            latestOnAbxyMaskChanged(0)
                        }
                    }
                }
            }
    ) {
        val comboLineColor = MaterialTheme.colorScheme.tertiary
        Canvas(modifier = Modifier.fillMaxSize()) {
            val btnR = (size.minDimension / 2.68f) / 2f
            val ptY = Offset(size.width / 2f, btnR)
            val ptA = Offset(size.width / 2f, size.height - btnR)
            val ptX = Offset(btnR, size.height / 2f)
            val ptB = Offset(size.width - btnR, size.height / 2f)

            val edges = listOf(
                Triple(ptY, ptB, yActive && bActive),
                Triple(ptB, ptA, bActive && aActive),
                Triple(ptA, ptX, aActive && xActive),
                Triple(ptX, ptY, xActive && yActive)
            )
            for ((start, end, bothActive) in edges) {
                drawLine(
                    color = if (bothActive) comboLineColor else outlineVariant.copy(alpha = 0.4f),
                    start = start,
                    end = end,
                    strokeWidth = if (bothActive) 4.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            // Opposite-pair glowing lines (e.g. Cross+Triangle or Square+Circle)
            if (yActive && aActive) {
                drawLine(
                    color = comboLineColor,
                    start = ptY,
                    end = ptA,
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            if (xActive && bActive) {
                drawLine(
                    color = comboLineColor,
                    start = ptX,
                    end = ptB,
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        if (isMultiPress || hasLatched) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-34).dp)
                    .zIndex(4f)
                    .testTag("gamepad_abxy_combo_badge")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    if (hasLatched) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    val badgeText = when {
                        isMultiPress -> activeLabels.joinToString("+")
                        else -> "${stringResource(R.string.gamepad_lock_prefix)} ${latchedLabels.joinToString("+")}"
                    }
                    Text(
                        text = badgeText,
                        style = MonoTextStyle.copy(fontSize = 11.sp),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        val topAccent = when (gamepadStyle) {
            GamepadStyle.DUALSENSE -> if (isDark) Color(0xFF46D3A5) else Color(0xFF0E9F74)
            GamepadStyle.NINTENDO -> MaterialTheme.colorScheme.primary
            GamepadStyle.XBOX -> MaterialTheme.colorScheme.tertiary
        }
        val leftAccent = when (gamepadStyle) {
            GamepadStyle.DUALSENSE -> if (isDark) Color(0xFFEC7BB3) else Color(0xFFC44586)
            GamepadStyle.NINTENDO -> MaterialTheme.colorScheme.tertiary
            GamepadStyle.XBOX -> MaterialTheme.colorScheme.primary
        }
        val rightAccent = when (gamepadStyle) {
            GamepadStyle.DUALSENSE -> if (isDark) Color(0xFFFF6B6B) else Color(0xFFD63B48)
            else -> MaterialTheme.colorScheme.error
        }
        val bottomAccent = when (gamepadStyle) {
            GamepadStyle.DUALSENSE -> if (isDark) Color(0xFF6FA0FF) else Color(0xFF2D65D8)
            GamepadStyle.NINTENDO -> MaterialTheme.colorScheme.secondary
            GamepadStyle.XBOX -> MaterialTheme.colorScheme.secondary
        }

        AbxyFaceVisual(
            label = gamepadStyle.topLabel,
            psSymbol = if (gamepadStyle == GamepadStyle.DUALSENSE) PsFaceSymbol.TRIANGLE else null,
            active = yActive,
            latched = holdLockEnabled && yLatched,
            accent = topAccent,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(buttonSize)
                .testTag("gamepad_btn_y")
        )
        AbxyFaceVisual(
            label = gamepadStyle.leftLabel,
            psSymbol = if (gamepadStyle == GamepadStyle.DUALSENSE) PsFaceSymbol.SQUARE else null,
            active = xActive,
            latched = holdLockEnabled && xLatched,
            accent = leftAccent,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(buttonSize)
                .testTag("gamepad_btn_x")
        )
        AbxyFaceVisual(
            label = gamepadStyle.rightLabel,
            psSymbol = if (gamepadStyle == GamepadStyle.DUALSENSE) PsFaceSymbol.CIRCLE else null,
            active = bActive,
            latched = holdLockEnabled && bLatched,
            accent = rightAccent,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(buttonSize)
                .testTag("gamepad_btn_b")
        )
        AbxyFaceVisual(
            label = gamepadStyle.bottomLabel,
            psSymbol = if (gamepadStyle == GamepadStyle.DUALSENSE) PsFaceSymbol.CROSS else null,
            active = aActive,
            latched = holdLockEnabled && aLatched,
            accent = bottomAccent,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(buttonSize)
                .testTag("gamepad_btn_a")
        )
    }
}

private enum class PsFaceSymbol {
    TRIANGLE,
    SQUARE,
    CIRCLE,
    CROSS
}

@Composable
private fun AbxyFaceVisual(
    label: String,
    psSymbol: PsFaceSymbol? = null,
    active: Boolean,
    latched: Boolean = false,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val activeLabelColor = if (accent.luminance() > 0.55f) MaterialTheme.colorScheme.onSurface else Color.White
    val symbolColor = if (active) activeLabelColor else accent
    val abxyFillAlpha = surfaceActiveFillAlpha(0.52f)
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val latchRingColor = if (isDark) Color.White else MaterialTheme.colorScheme.tertiary
    Surface(
        shape = CircleShape,
        color = when {
            latched -> accent.copy(alpha = (abxyFillAlpha + 0.16f).coerceAtMost(0.85f))
            active -> accent.copy(alpha = abxyFillAlpha)
            else -> surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh)
        },
        border = BorderStroke(
            width = when {
                latched -> 3.dp
                active -> 2.dp
                else -> 1.2.dp
            },
            color = when {
                latched -> latchRingColor
                active -> accent
                else -> surfaceIdleBorder(MaterialTheme.colorScheme.outline.copy(alpha = 0.8f))
            }
        ),
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (psSymbol != null) {
                Canvas(modifier = Modifier.size(20.dp)) {
                    val strokeW = 2.4.dp.toPx()
                    val stroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val r = size.minDimension * 0.38f
                    when (psSymbol) {
                        PsFaceSymbol.TRIANGLE -> {
                            val p = Path().apply {
                                moveTo(cx, cy - r * 0.96f)
                                lineTo(cx + r * 1.04f, cy + r * 0.84f)
                                lineTo(cx - r * 1.04f, cy + r * 0.84f)
                                close()
                            }
                            drawPath(p, color = symbolColor, style = stroke)
                        }
                        PsFaceSymbol.SQUARE -> {
                            val side = r * 1.72f
                            drawRoundRect(
                                color = symbolColor,
                                topLeft = Offset(cx - side / 2f, cy - side / 2f),
                                size = Size(side, side),
                                cornerRadius = CornerRadius(1.5.dp.toPx()),
                                style = stroke
                            )
                        }
                        PsFaceSymbol.CIRCLE -> {
                            drawCircle(
                                color = symbolColor,
                                radius = r * 0.94f,
                                center = Offset(cx, cy),
                                style = stroke
                            )
                        }
                        PsFaceSymbol.CROSS -> {
                            val k = r * 0.88f
                            drawLine(
                                color = symbolColor,
                                start = Offset(cx - k, cy - k),
                                end = Offset(cx + k, cy + k),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = symbolColor,
                                start = Offset(cx + k, cy - k),
                                end = Offset(cx - k, cy + k),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = symbolColor
                )
            }
            if (latched) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = activeLabelColor,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp)
                        .size(10.dp)
                )
            }
        }
    }
}

@Composable
internal fun HoldablePadButton(
    label: String,
    pressed: Boolean,
    accent: Color,
    onPressChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isCircle: Boolean = false,
    cornerRadiusDp: Int = 14,
    hapticsEnabled: Boolean = true,
    isTrigger: Boolean = false,
    turbo: Boolean = false,
    stickyLocked: Boolean = false
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibIntensity by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    val scope = rememberCoroutineScope()
    val latestCallback by rememberUpdatedState(onPressChanged)
    val latestTurbo by rememberUpdatedState(turbo)
    val shape = if (isCircle) CircleShape else RoundedCornerShape(cornerRadiusDp.dp)
    val isLit = pressed || stickyLocked
    val activeFillAlpha = surfaceActiveFillAlpha(if (isTrigger) 0.48f else 0.28f)
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val stickyBorderColor = if (isDark) Color.White else MaterialTheme.colorScheme.tertiary
    val borderWidth = when {
        stickyLocked -> 2.8.dp
        pressed && isTrigger -> 2.5.dp
        pressed -> 2.dp
        else -> 1.dp
    }

    Surface(
        shape = shape,
        color = if (isLit) accent.copy(alpha = activeFillAlpha) else surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(
            width = borderWidth,
            color = when {
                stickyLocked -> stickyBorderColor
                pressed -> accent
                else -> surfaceIdleBorder(MaterialTheme.colorScheme.outline)
            }
        ),
        modifier = modifier.pointerInput(label, turbo) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = isTrigger)
                }
                var turboJob: Job? = null
                if (latestTurbo) {
                    turboJob = scope.launch {
                        while (true) {
                            latestCallback(true)
                            delay(45L)
                            latestCallback(false)
                            delay(45L)
                        }
                    }
                } else {
                    latestCallback(true)
                }
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val stillDown = event.changes.any { it.id == down.id && it.pressed }
                        event.changes.forEach { if (it.id == down.id) it.consume() }
                        if (!stillDown) break
                    }
                } finally {
                    turboJob?.cancel()
                    latestCallback(false)
                }
            }
        }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            if (isTrigger && pressed) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(0.72f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                        .background(accent)
                )
            }
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (pressed) MaterialTheme.colorScheme.onSurface else accent,
                    modifier = Modifier.size(22.dp)
                )
            } else if (turbo) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = if (pressed) MaterialTheme.colorScheme.onSurface else accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (pressed) MaterialTheme.colorScheme.onSurface else accent,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (pressed) MaterialTheme.colorScheme.onSurface else accent
                )
            }
        }
    }
}

@Composable
internal fun AnalogTriggerSlider(
    label: String,
    value: Float,
    fillFromRight: Boolean,
    accent: Color,
    hapticsEnabled: Boolean,
    onValueChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val clamped = value.coerceIn(0f, 1f)
    val active = clamped > 0.02f
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibIntensity by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    val latestCallback by rememberUpdatedState(onValueChanged)
    val baseColor = surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh)
    val outlineColor = if (active) accent else surfaceIdleBorder(MaterialTheme.colorScheme.outline)
    val pct = (clamped * 100f).roundToInt()

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = baseColor,
        border = BorderStroke(if (active) 2.5.dp else 1.dp, outlineColor),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .pointerInput(label, fillFromRight) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val widthPx = size.width.coerceAtLeast(1).toFloat()

                    fun computeFraction(x: Float): Float {
                        val raw = if (fillFromRight) (widthPx - x) / widthPx else x / widthPx
                        return raw.coerceIn(0f, 1f)
                    }

                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = true)
                    }
                    latestCallback(computeFraction(down.position.x))
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            latestCallback(computeFraction(change.position.x))
                        }
                    } finally {
                        latestCallback(0f)
                    }
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val fillW = size.width * clamped
                if (fillW > 0.5f) {
                    val startX = if (fillFromRight) size.width - fillW else 0f
                    drawRect(
                        color = accent.copy(alpha = 0.38f),
                        topLeft = Offset(startX, 0f),
                        size = Size(fillW, size.height)
                    )
                    val indicatorX = if (fillFromRight) startX else fillW
                    drawLine(
                        color = accent,
                        start = Offset(indicatorX, 0f),
                        end = Offset(indicatorX, size.height),
                        strokeWidth = 3.dp.toPx()
                    )
                }
                val cueColor = accent.copy(alpha = if (active) 0.45f else 0.32f)
                val cy = size.height / 2f
                val step = 5.dp.toPx()
                val base = if (fillFromRight) size.width - 10.dp.toPx() else 10.dp.toPx()
                val dir = if (fillFromRight) -1f else 1f
                if (!active) {
                    drawLine(
                        color = cueColor,
                        start = Offset(base, cy - 5.dp.toPx()),
                        end = Offset(base + dir * step, cy),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = cueColor,
                        start = Offset(base, cy + 5.dp.toPx()),
                        end = Offset(base + dir * step, cy),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            val labelColor = if (clamped > 0.6f && accent.luminance() < 0.55f) Color.White else accent
            Text(
                text = if (active) "$label $pct%" else label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = labelColor,
                maxLines = 1,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}
