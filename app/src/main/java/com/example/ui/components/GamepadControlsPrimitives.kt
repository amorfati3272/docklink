package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.filled.Bolt
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import com.example.ui.icons.filled.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.zIndex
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
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.ControllerVibrationEngine
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

internal val LocalControllerVibrationIntensity = compositionLocalOf { 0.75f }

internal data class GamepadStylePalette(
    val leftAccent: Color,
    val rightAccent: Color,
    val stageBorderTint: Color,
    val dpadCornerDp: Int
)

@Composable
internal fun rememberGamepadStylePalette(style: GamepadStyle): GamepadStylePalette {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.5f
    return when (style) {
        GamepadStyle.XBOX -> GamepadStylePalette(
            leftAccent = scheme.primary,
            rightAccent = scheme.tertiary,
            stageBorderTint = scheme.primary,
            dpadCornerDp = 10
        )
        GamepadStyle.DUALSENSE -> GamepadStylePalette(
            leftAccent = scheme.primary,
            rightAccent = scheme.secondary,
            stageBorderTint = scheme.secondary,
            dpadCornerDp = 16
        )
        GamepadStyle.NINTENDO -> GamepadStylePalette(
            leftAccent = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7),
            rightAccent = if (isDark) Color(0xFFFB7185) else Color(0xFFE11D48),
            stageBorderTint = scheme.tertiary,
            dpadCornerDp = 24
        )
    }
}

internal fun resolveAsymmetricLayout(
    style: GamepadStyle,
    layoutMode: GamepadLayoutMode
): Boolean = when (layoutMode) {
    GamepadLayoutMode.AUTO -> style == GamepadStyle.XBOX || style == GamepadStyle.NINTENDO
    GamepadLayoutMode.ASYMMETRIC -> true
    GamepadLayoutMode.SYMMETRIC -> false
}

internal fun resolveShowTouchpad(
    style: GamepadStyle,
    touchpadVisibility: GamepadTouchpadVisibility
): Boolean = when (touchpadVisibility) {
    GamepadTouchpadVisibility.AUTO -> style == GamepadStyle.DUALSENSE
    GamepadTouchpadVisibility.ALWAYS -> true
    GamepadTouchpadVisibility.HIDDEN -> false
}

@Composable
internal fun DpadCluster(
    hat: Int,
    onHatChanged: (Int) -> Unit,
    buttonSize: Dp,
    hapticsEnabled: Boolean = true,
    accent: Color = MaterialTheme.colorScheme.primary,
    armCornerDp: Int = 14,
    gamepadStyle: GamepadStyle = LocalGamepadStyle.current,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibIntensity by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    val latestOnHatChanged by rememberUpdatedState(onHatChanged)
    val padSpan = buttonSize * 2.65f

    val upActive = hat == BluetoothHidController.GAMEPAD_HAT_UP ||
        hat == BluetoothHidController.GAMEPAD_HAT_UP_RIGHT ||
        hat == BluetoothHidController.GAMEPAD_HAT_UP_LEFT
    val downActive = hat == BluetoothHidController.GAMEPAD_HAT_DOWN ||
        hat == BluetoothHidController.GAMEPAD_HAT_DOWN_RIGHT ||
        hat == BluetoothHidController.GAMEPAD_HAT_DOWN_LEFT
    val leftActive = hat == BluetoothHidController.GAMEPAD_HAT_LEFT ||
        hat == BluetoothHidController.GAMEPAD_HAT_UP_LEFT ||
        hat == BluetoothHidController.GAMEPAD_HAT_DOWN_LEFT
    val rightActive = hat == BluetoothHidController.GAMEPAD_HAT_RIGHT ||
        hat == BluetoothHidController.GAMEPAD_HAT_UP_RIGHT ||
        hat == BluetoothHidController.GAMEPAD_HAT_DOWN_RIGHT
    val isDiagonal = hat == BluetoothHidController.GAMEPAD_HAT_UP_RIGHT ||
        hat == BluetoothHidController.GAMEPAD_HAT_DOWN_RIGHT ||
        hat == BluetoothHidController.GAMEPAD_HAT_DOWN_LEFT ||
        hat == BluetoothHidController.GAMEPAD_HAT_UP_LEFT

    val crossFill = surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh)
    val crossStroke = surfaceIdleBorder(MaterialTheme.colorScheme.outline.copy(alpha = 0.72f))
    val pivotBg = surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHighest)
    val pivotStroke = surfaceIdleBorder(MaterialTheme.colorScheme.outlineVariant)
    val diagColor = MaterialTheme.colorScheme.tertiary
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val activeArrowInk = if (accent.luminance() > 0.55f) MaterialTheme.colorScheme.onSurface else Color.White
    val inactiveArrowInk = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isDarkSurface) 0.75f else 0.8f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(padSpan)
            .testTag("gamepad_dpad_8way")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val centerX = size.width / 2f
                    val centerY = size.height / 2f
                    val deadRadius = size.width.coerceAtMost(size.height) * 0.07f
                    var lastHat = BluetoothHidController.GAMEPAD_HAT_CENTER

                    fun resolveHat(pos: Offset): Int {
                        val dx = pos.x - centerX
                        val dy = pos.y - centerY
                        if (hypot(dx, dy) < deadRadius) {
                            return BluetoothHidController.GAMEPAD_HAT_CENTER
                        }
                        val deg = (Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 360.0) % 360.0
                        return when {
                            deg >= 337.5 || deg < 22.5 -> BluetoothHidController.GAMEPAD_HAT_RIGHT
                            deg < 67.5 -> BluetoothHidController.GAMEPAD_HAT_DOWN_RIGHT
                            deg < 112.5 -> BluetoothHidController.GAMEPAD_HAT_DOWN
                            deg < 157.5 -> BluetoothHidController.GAMEPAD_HAT_DOWN_LEFT
                            deg < 202.5 -> BluetoothHidController.GAMEPAD_HAT_LEFT
                            deg < 247.5 -> BluetoothHidController.GAMEPAD_HAT_UP_LEFT
                            deg < 292.5 -> BluetoothHidController.GAMEPAD_HAT_UP
                            else -> BluetoothHidController.GAMEPAD_HAT_UP_RIGHT
                        }
                    }

                    fun dispatch(pos: Offset) {
                        val nextHat = resolveHat(pos)
                        if (nextHat != lastHat) {
                            lastHat = nextHat
                            if (hapticsEnabled && nextHat != BluetoothHidController.GAMEPAD_HAT_CENTER) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = false)
                            }
                            latestOnHatChanged(nextHat)
                        }
                    }

                    dispatch(down.position)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            dispatch(change.position)
                        }
                    } finally {
                        latestOnHatChanged(BluetoothHidController.GAMEPAD_HAT_CENTER)
                    }
                }
            }
    ) {
        val activeFill = accent.copy(alpha = surfaceActiveFillAlpha(0.56f))
        Canvas(modifier = Modifier.fillMaxSize()) {
            val d = size.minDimension
            val cx = size.width / 2f
            val cy = size.height / 2f
            val anyActive = hat != BluetoothHidController.GAMEPAD_HAT_CENTER
            val activeBorder = if (isDiagonal) diagColor else accent
            val activeStrokeW = 1.8.dp.toPx()
            val idleStrokeW = 1.2.dp.toPx()
            val reach = d * 0.475f

            when (gamepadStyle) {
                GamepadStyle.DUALSENSE -> {
                    // PlayStation DualSense: 4 distinct rounded arrow wedges pointing to an open center gap (zero overlap)
                    val gap = d * 0.088f
                    val armW = d * 0.175f
                    val shoulder = d * 0.145f
                    val cornerR = d * 0.048f

                    fun drawPsWedge(isActive: Boolean, build: Path.() -> Unit) {
                        val p = Path().apply(build)
                        drawPath(p, color = if (isActive) activeFill else crossFill)
                        drawPath(
                            p,
                            color = if (isActive) activeBorder else crossStroke,
                            style = Stroke(width = if (isActive) activeStrokeW else idleStrokeW, join = StrokeJoin.Round)
                        )
                    }

                    // UP wedge
                    drawPsWedge(upActive) {
                        moveTo(cx - armW + cornerR, cy - reach)
                        lineTo(cx + armW - cornerR, cy - reach)
                        quadraticTo(cx + armW, cy - reach, cx + armW, cy - reach + cornerR)
                        lineTo(cx + armW, cy - gap - shoulder)
                        lineTo(cx, cy - gap)
                        lineTo(cx - armW, cy - gap - shoulder)
                        lineTo(cx - armW, cy - reach + cornerR)
                        quadraticTo(cx - armW, cy - reach, cx - armW + cornerR, cy - reach)
                        close()
                    }
                    // DOWN wedge
                    drawPsWedge(downActive) {
                        moveTo(cx - armW, cy + gap + shoulder)
                        lineTo(cx, cy + gap)
                        lineTo(cx + armW, cy + gap + shoulder)
                        lineTo(cx + armW, cy + reach - cornerR)
                        quadraticTo(cx + armW, cy + reach, cx + armW - cornerR, cy + reach)
                        lineTo(cx - armW + cornerR, cy + reach)
                        quadraticTo(cx - armW, cy + reach, cx - armW, cy + reach - cornerR)
                        close()
                    }
                    // LEFT wedge
                    drawPsWedge(leftActive) {
                        moveTo(cx - reach + cornerR, cy - armW)
                        lineTo(cx - gap - shoulder, cy - armW)
                        lineTo(cx - gap, cy)
                        lineTo(cx - gap - shoulder, cy + armW)
                        lineTo(cx - reach + cornerR, cy + armW)
                        quadraticTo(cx - reach, cy + armW, cx - reach, cy + armW - cornerR)
                        lineTo(cx - reach, cy - armW + cornerR)
                        quadraticTo(cx - reach, cy - armW, cx - reach + cornerR, cy - armW)
                        close()
                    }
                    // RIGHT wedge
                    drawPsWedge(rightActive) {
                        moveTo(cx + gap + shoulder, cy - armW)
                        lineTo(cx + reach - cornerR, cy - armW)
                        quadraticTo(cx + reach, cy - armW, cx + reach, cy - armW + cornerR)
                        lineTo(cx + reach, cy + armW - cornerR)
                        quadraticTo(cx + reach, cy + armW, cx + reach - cornerR, cy + armW)
                        lineTo(cx + gap + shoulder, cy + armW)
                        lineTo(cx + gap, cy)
                        close()
                    }
                }
                GamepadStyle.XBOX -> {
                    // Xbox Series: faceted octagonal dish rim + raised crisp cross arms (zero overlapping arm wedges)
                    val dishR = d * 0.455f
                    val octPath = Path().apply {
                        for (i in 0 until 8) {
                            val angle = Math.toRadians(22.5 + i * 45.0)
                            val px = cx + (dishR * kotlin.math.cos(angle)).toFloat()
                            val py = cy + (dishR * kotlin.math.sin(angle)).toFloat()
                            if (i == 0) moveTo(px, py) else lineTo(px, py)
                        }
                        close()
                    }
                    drawPath(octPath, color = crossFill.copy(alpha = (crossFill.alpha * 0.65f).coerceIn(0f, 1f)))
                    drawPath(
                        octPath,
                        color = crossStroke.copy(alpha = (crossStroke.alpha * 0.62f).coerceIn(0f, 1f)),
                        style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round)
                    )

                    val armHalf = d * 0.145f
                    val dishReach = d * 0.455f
                    val chamfer = armHalf * 0.30f
                    val pivotR = armHalf * 0.84f

                    // Base cross silhouette
                    val crossPath = Path().apply {
                        moveTo(cx - armHalf + chamfer, cy - dishReach)
                        lineTo(cx + armHalf - chamfer, cy - dishReach)
                        lineTo(cx + armHalf, cy - dishReach + chamfer)
                        lineTo(cx + armHalf, cy - armHalf)
                        lineTo(cx + dishReach - chamfer, cy - armHalf)
                        lineTo(cx + dishReach, cy - armHalf + chamfer)
                        lineTo(cx + dishReach, cy + armHalf - chamfer)
                        lineTo(cx + dishReach - chamfer, cy + armHalf)
                        lineTo(cx + armHalf, cy + armHalf)
                        lineTo(cx + armHalf, cy + dishReach - chamfer)
                        lineTo(cx + armHalf - chamfer, cy + dishReach)
                        lineTo(cx - armHalf + chamfer, cy + dishReach)
                        lineTo(cx - armHalf, cy + dishReach - chamfer)
                        lineTo(cx - armHalf, cy + armHalf)
                        lineTo(cx - dishReach + chamfer, cy + armHalf)
                        lineTo(cx - dishReach, cy + armHalf - chamfer)
                        lineTo(cx - dishReach, cy - armHalf + chamfer)
                        lineTo(cx - dishReach + chamfer, cy - armHalf)
                        lineTo(cx - armHalf, cy - armHalf)
                        lineTo(cx - armHalf, cy - dishReach + chamfer)
                        close()
                    }
                    drawPath(crossPath, color = crossFill)

                    // Strictly non-overlapping arm fills stopping cleanly outside center pivot square
                    val seam = armHalf + 1.5.dp.toPx()
                    val pad = 1.8.dp.toPx()
                    if (upActive) {
                        val p = Path().apply {
                            moveTo(cx - armHalf + chamfer, cy - dishReach + pad)
                            lineTo(cx + armHalf - chamfer, cy - dishReach + pad)
                            lineTo(cx + armHalf - pad, cy - dishReach + chamfer)
                            lineTo(cx + armHalf - pad, cy - seam)
                            lineTo(cx - armHalf + pad, cy - seam)
                            lineTo(cx - armHalf + pad, cy - dishReach + chamfer)
                            close()
                        }
                        drawPath(p, color = activeFill)
                    }
                    if (downActive) {
                        val p = Path().apply {
                            moveTo(cx - armHalf + pad, cy + seam)
                            lineTo(cx + armHalf - pad, cy + seam)
                            lineTo(cx + armHalf - pad, cy + dishReach - chamfer)
                            lineTo(cx + armHalf - chamfer, cy + dishReach - pad)
                            lineTo(cx - armHalf + chamfer, cy + dishReach - pad)
                            lineTo(cx - armHalf + pad, cy + dishReach - chamfer)
                            close()
                        }
                        drawPath(p, color = activeFill)
                    }
                    if (leftActive) {
                        val p = Path().apply {
                            moveTo(cx - dishReach + chamfer, cy - armHalf + pad)
                            lineTo(cx - seam, cy - armHalf + pad)
                            lineTo(cx - seam, cy + armHalf - pad)
                            lineTo(cx - dishReach + chamfer, cy + armHalf - pad)
                            lineTo(cx - dishReach + pad, cy + armHalf - chamfer)
                            lineTo(cx - dishReach + pad, cy - armHalf + chamfer)
                            close()
                        }
                        drawPath(p, color = activeFill)
                    }
                    if (rightActive) {
                        val p = Path().apply {
                            moveTo(cx + seam, cy - armHalf + pad)
                            lineTo(cx + dishReach - chamfer, cy - armHalf + pad)
                            lineTo(cx + dishReach - pad, cy - armHalf + chamfer)
                            lineTo(cx + dishReach - pad, cy + armHalf - chamfer)
                            lineTo(cx + dishReach - chamfer, cy + armHalf - pad)
                            lineTo(cx + seam, cy + armHalf - pad)
                            close()
                        }
                        drawPath(p, color = activeFill)
                    }

                    drawPath(
                        crossPath,
                        color = if (anyActive) activeBorder.copy(alpha = 0.9f) else crossStroke,
                        style = Stroke(width = if (anyActive) activeStrokeW else idleStrokeW, join = StrokeJoin.Round)
                    )
                    drawCircle(color = pivotBg, radius = pivotR, center = Offset(cx, cy))
                    drawCircle(
                        color = if (anyActive) activeBorder.copy(alpha = 0.65f) else pivotStroke.copy(alpha = 0.55f),
                        radius = pivotR,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                GamepadStyle.NINTENDO -> {
                    // Nintendo Switch / Pro: crisp classic flat square-cornered "+" cross with non-overlapping arms
                    val armHalf = d * 0.168f
                    val c = 3.dp.toPx().coerceAtMost(armHalf * 0.25f)
                    val crossPath = Path().apply {
                        moveTo(cx - armHalf + c, cy - reach)
                        lineTo(cx + armHalf - c, cy - reach)
                        quadraticTo(cx + armHalf, cy - reach, cx + armHalf, cy - reach + c)
                        lineTo(cx + armHalf, cy - armHalf)
                        lineTo(cx + reach - c, cy - armHalf)
                        quadraticTo(cx + reach, cy - armHalf, cx + reach, cy - armHalf + c)
                        lineTo(cx + reach, cy + armHalf - c)
                        quadraticTo(cx + reach, cy + armHalf, cx + reach - c, cy + armHalf)
                        lineTo(cx + armHalf, cy + armHalf)
                        lineTo(cx + armHalf, cy + reach - c)
                        quadraticTo(cx + armHalf, cy + reach, cx + armHalf - c, cy + reach)
                        lineTo(cx - armHalf + c, cy + reach)
                        quadraticTo(cx - armHalf, cy + reach, cx - armHalf, cy + reach - c)
                        lineTo(cx - armHalf, cy + armHalf)
                        lineTo(cx - reach + c, cy + armHalf)
                        quadraticTo(cx - reach, cy + armHalf, cx - reach, cy + armHalf - c)
                        lineTo(cx - reach, cy - armHalf + c)
                        quadraticTo(cx - reach, cy - armHalf, cx - reach + c, cy - armHalf)
                        lineTo(cx - armHalf, cy - armHalf)
                        lineTo(cx - armHalf, cy - reach + c)
                        quadraticTo(cx - armHalf, cy - reach, cx - armHalf + c, cy - reach)
                        close()
                    }
                    drawPath(crossPath, color = crossFill)

                    // Strictly bounded outside center square (armHalf + inset) so diagonals NEVER overlap
                    val inset = 2.dp.toPx()
                    val armLen = (reach - armHalf - inset * 1.6f).coerceAtLeast(1f)
                    val armW = ((armHalf - inset) * 2f).coerceAtLeast(1f)
                    val r = CornerRadius(2.dp.toPx())
                    if (upActive) {
                        drawRoundRect(activeFill, Offset(cx - armHalf + inset, cy - reach + inset), Size(armW, armLen), r)
                    }
                    if (downActive) {
                        drawRoundRect(activeFill, Offset(cx - armHalf + inset, cy + armHalf + inset * 0.6f), Size(armW, armLen), r)
                    }
                    if (leftActive) {
                        drawRoundRect(activeFill, Offset(cx - reach + inset, cy - armHalf + inset), Size(armLen, armW), r)
                    }
                    if (rightActive) {
                        drawRoundRect(activeFill, Offset(cx + armHalf + inset * 0.6f, cy - armHalf + inset), Size(armLen, armW), r)
                    }

                    // Crisp outline + center concave dimple
                    drawPath(
                        crossPath,
                        color = if (anyActive) activeBorder.copy(alpha = 0.9f) else crossStroke,
                        style = Stroke(width = if (anyActive) activeStrokeW else idleStrokeW, join = StrokeJoin.Round)
                    )
                    val dimpleR = armHalf * 0.44f
                    drawCircle(color = pivotBg, radius = dimpleR, center = Offset(cx, cy))
                    drawCircle(
                        color = if (anyActive) activeBorder.copy(alpha = 0.55f) else pivotStroke.copy(alpha = 0.5f),
                        radius = dimpleR,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
        }

        val arrowSize = (buttonSize * 0.42f).coerceIn(18.dp, 24.dp)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(buttonSize)
                .testTag("gamepad_dpad_up")
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowUp,
                contentDescription = "D-Pad Up",
                tint = if (upActive) activeArrowInk else inactiveArrowInk,
                modifier = Modifier.size(arrowSize)
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(buttonSize)
                .testTag("gamepad_dpad_down")
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = "D-Pad Down",
                tint = if (downActive) activeArrowInk else inactiveArrowInk,
                modifier = Modifier.size(arrowSize)
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(buttonSize)
                .testTag("gamepad_dpad_left")
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowLeft,
                contentDescription = "D-Pad Left",
                tint = if (leftActive) activeArrowInk else inactiveArrowInk,
                modifier = Modifier.size(arrowSize)
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(buttonSize)
                .testTag("gamepad_dpad_right")
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = "D-Pad Right",
                tint = if (rightActive) activeArrowInk else inactiveArrowInk,
                modifier = Modifier.size(arrowSize)
            )
        }
    }
}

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
    val scope = rememberCoroutineScope()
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
                        size = androidx.compose.ui.geometry.Size(fillW, size.height)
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

internal val LocalOctagonalStickGate = androidx.compose.runtime.compositionLocalOf { false }

@Composable
internal fun AnalogStickPad(
    label: String,
    accent: Color,
    size: Dp,
    freeStick: Boolean = false,
    freeZoneWidth: Dp = size,
    freeZoneHeight: Dp = size,
    stickClickEnabled: Boolean = false,
    stickClickLocked: Boolean = false,
    hapticsEnabled: Boolean = true,
    onStickClickTap: () -> Unit = {},
    onStickClickDoubleTap: () -> Unit = {},
    onAxisChanged: (normX: Float, normY: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibIntensity by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var freeOrigin by remember { mutableStateOf<Offset?>(null) }
    var active by remember { mutableStateOf(false) }
    val latestAxisCallback by rememberUpdatedState(onAxisChanged)
    val latestStickClickTap by rememberUpdatedState(onStickClickTap)
    val latestStickClickDoubleTap by rememberUpdatedState(onStickClickDoubleTap)
    val latestStickClickLocked by rememberUpdatedState(stickClickLocked)
    val latestHaptics by rememberUpdatedState(hapticsEnabled)
    val ringBase = surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh)
    val outlineColor = surfaceIdleBorder(MaterialTheme.colorScheme.outline)
    val lockedRingColor = MaterialTheme.colorScheme.tertiary
    val isGyroDriven = LocalGyroDrivenStickLabel.current == label

    val boxW = if (freeStick) freeZoneWidth.coerceAtLeast(size) else size
    val boxH = if (freeStick) freeZoneHeight.coerceAtLeast(size) else size
    val hasExpandedFreeZone = freeStick && (boxW > size + 2.dp || boxH > size + 2.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .width(boxW)
            .height(boxH)
            .pointerInput(label, size, freeStick, stickClickEnabled) {
                val stickDiamPx = size.toPx().coerceAtLeast(1f)
                val maxRadius = (stickDiamPx * 0.34f).coerceAtLeast(1f)
                val tapSlopPx = 14.dp.toPx()
                var lastTapUpMs = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    val downTimeMs = System.currentTimeMillis()
                    var maxMovePx = 0f
                    var releasedCleanly = false

                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val origin = if (freeStick) down.position else center
                    freeOrigin = if (freeStick) origin else null
                    active = true

                    fun dispatch(pos: Offset) {
                        val dx = pos.x - origin.x
                        val dy = pos.y - origin.y
                        val dist = hypot(dx, dy)
                        val clamped = if (dist > maxRadius) {
                            Offset(dx / dist * maxRadius, dy / dist * maxRadius)
                        } else {
                            Offset(dx, dy)
                        }
                        knobOffset = clamped
                        val rawX = clamped.x / maxRadius
                        val rawY = clamped.y / maxRadius
                        val mag = hypot(rawX, rawY)
                        val deadzone = 0.08f
                        if (mag <= deadzone) {
                            latestAxisCallback(0f, 0f)
                        } else {
                            val rescaled = ((mag - deadzone) / (1f - deadzone)).coerceIn(0f, 1f)
                            latestAxisCallback((rawX / mag) * rescaled, (rawY / mag) * rescaled)
                        }
                    }

                    down.consume()
                    dispatch(down.position)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            val moveDist = hypot(change.position.x - downPos.x, change.position.y - downPos.y)
                            if (moveDist > maxMovePx) maxMovePx = moveDist
                            if (!change.pressed) {
                                releasedCleanly = true
                                break
                            }
                            dispatch(change.position)
                        }
                    } finally {
                        active = false
                        freeOrigin = null
                        knobOffset = Offset.Zero
                        latestAxisCallback(0f, 0f)
                    }

                    if (stickClickEnabled && releasedCleanly) {
                        val upTimeMs = System.currentTimeMillis()
                        val holdMs = upTimeMs - downTimeMs
                        if (maxMovePx <= tapSlopPx && holdMs <= 240L) {
                            if (latestStickClickLocked) {
                                lastTapUpMs = 0L
                                if (latestHaptics) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = false)
                                }
                                latestStickClickTap()
                            } else if (upTimeMs - lastTapUpMs <= 310L) {
                                lastTapUpMs = 0L
                                if (latestHaptics) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = true)
                                }
                                latestStickClickDoubleTap()
                            } else {
                                lastTapUpMs = upTimeMs
                                if (latestHaptics) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = false)
                                }
                                latestStickClickTap()
                            }
                        } else {
                            lastTapUpMs = 0L
                        }
                    }
                }
            }
    ) {
        val octagonalGate = LocalOctagonalStickGate.current
        Canvas(
            modifier = Modifier.fillMaxSize()
        ) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val stickDiamPx = size.toPx().coerceAtMost(this.size.minDimension)
            val outerR = stickDiamPx / 2f - 4.dp.toPx()
            val knobR = outerR * 0.42f

            if (hasExpandedFreeZone) {
                val zoneRadius = (this.size.minDimension / 2f - 1.dp.toPx()).coerceAtLeast(outerR)
                drawCircle(
                    color = (if (active) accent else outlineColor).copy(alpha = if (active) 0.10f else 0.06f),
                    radius = zoneRadius,
                    center = center
                )
                drawCircle(
                    color = (if (active) accent else outlineColor).copy(alpha = if (active) 0.40f else 0.22f),
                    radius = zoneRadius,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Always draw the whole floating stick ring at the exact touch-down origin (never clipped)
            // so every press visually and logically starts from exact (0, 0) under the thumb.
            val activeOrigin = if (freeStick) freeOrigin else null
            val drawCenter = activeOrigin ?: center

            if (freeStick && active && drawCenter != center) {
                drawCircle(
                    color = outlineColor.copy(alpha = 0.20f),
                    radius = outerR * 0.55f,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            if (octagonalGate) {
                val gatePath = androidx.compose.ui.graphics.Path().apply {
                    for (i in 0 until 8) {
                        val angle = (i * 45.0 - 22.5) * (kotlin.math.PI / 180.0)
                        val px = drawCenter.x + (kotlin.math.cos(angle) * outerR).toFloat()
                        val py = drawCenter.y + (kotlin.math.sin(angle) * outerR).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(path = gatePath, color = ringBase)
                drawPath(
                    path = gatePath,
                    color = when {
                        stickClickLocked -> lockedRingColor
                        active -> accent
                        else -> outlineColor
                    },
                    style = Stroke(
                        width = when {
                            stickClickLocked -> 3.dp.toPx()
                            active -> 2.5.dp.toPx()
                            else -> 1.5.dp.toPx()
                        }
                    )
                )
            } else {
                drawCircle(color = ringBase, radius = outerR, center = drawCenter)
                drawCircle(
                    color = when {
                        stickClickLocked -> lockedRingColor
                        active -> accent
                        else -> outlineColor
                    },
                    radius = outerR,
                    center = drawCenter,
                    style = Stroke(
                        width = when {
                            stickClickLocked -> 3.dp.toPx()
                            active -> 2.5.dp.toPx()
                            else -> 1.5.dp.toPx()
                        }
                    )
                )
            }
            drawCircle(
                color = outlineColor.copy(alpha = 0.45f),
                radius = outerR * 0.45f,
                center = drawCenter,
                style = Stroke(width = 1.dp.toPx())
            )

            val puckCenter = drawCenter + knobOffset
            if (active) {
                drawLine(
                    color = (if (stickClickLocked) lockedRingColor else accent).copy(alpha = 0.65f),
                    start = drawCenter,
                    end = puckCenter,
                    strokeWidth = 3.dp.toPx()
                )
            }

            val puckAccent = if (stickClickLocked) lockedRingColor else accent
            drawCircle(
                color = when {
                    stickClickLocked -> lockedRingColor.copy(alpha = 0.42f)
                    active -> accent.copy(alpha = 0.35f)
                    else -> accent.copy(alpha = 0.16f)
                },
                radius = knobR,
                center = puckCenter
            )
            drawCircle(
                color = puckAccent,
                radius = knobR,
                center = puckCenter,
                style = Stroke(width = if (stickClickLocked) 2.5.dp.toPx() else 2.dp.toPx())
            )
        }
        if (!active) {
            if (stickClickLocked) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "${label}3 sticky locked",
                        tint = lockedRingColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "${label}3",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = lockedRingColor
                    )
                }
            } else if (isGyroDriven) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = "GYRO",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
        }
    }
}

internal fun hatLabel(hat: Int): String = when (hat) {
    BluetoothHidController.GAMEPAD_HAT_UP -> "N"
    BluetoothHidController.GAMEPAD_HAT_UP_RIGHT -> "NE"
    BluetoothHidController.GAMEPAD_HAT_RIGHT -> "E"
    BluetoothHidController.GAMEPAD_HAT_DOWN_RIGHT -> "SE"
    BluetoothHidController.GAMEPAD_HAT_DOWN -> "S"
    BluetoothHidController.GAMEPAD_HAT_DOWN_LEFT -> "SW"
    BluetoothHidController.GAMEPAD_HAT_LEFT -> "W"
    BluetoothHidController.GAMEPAD_HAT_UP_LEFT -> "NW"
    else -> "C"
}

@Composable
internal fun GyroToggleChip(
    enabled: Boolean,
    available: Boolean,
    onToggle: () -> Unit,
    showLabel: Boolean = true,
    modifier: Modifier = Modifier
) {
    val active = enabled && available
    val bgColor = if (active) {
        MaterialTheme.colorScheme.primaryContainer
    } else if (!showLabel) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fgColor = when {
        !available -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        active -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant

    Surface(
        onClick = onToggle,
        enabled = available,
        shape = RoundedCornerShape(if (showLabel) 10.dp else 14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = if (showLabel) {
            modifier.heightIn(min = 48.dp)
        } else {
            modifier
                .widthIn(min = 48.dp)
                .heightIn(min = 48.dp)
        }
    ) {
        if (showLabel) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.ScreenRotation,
                    contentDescription = if (active) "Disable gyro aim" else "Enable gyro aim",
                    tint = fgColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(
                        when {
                            !available -> R.string.gamepad_no_gyro
                            active -> R.string.gamepad_gyro_on
                            else -> R.string.gamepad_gyro_off
                        }
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = fgColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ScreenRotation,
                    contentDescription = when {
                        !available -> stringResource(R.string.gamepad_no_gyro)
                        active -> "Disable gyro aim"
                        else -> "Enable gyro aim"
                    },
                    tint = fgColor,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun GyroActiveStatusBanner(
    targetLabel: String,
    dsuRunning: Boolean,
    dsuPort: Int,
    onTapAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (dsuRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
    val bg = if (dsuRunning) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.88f)
    }
    val fg = if (dsuRunning) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    val udpText = if (dsuRunning) "UDP :$dsuPort ON" else "Enable UDP"
    Surface(
        onClick = onTapAction,
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        modifier = modifier
            .heightIn(min = 32.dp)
            .testTag("gyro_active_status_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.ScreenRotation,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "Gyro → $targetLabel · $udpText",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun DualSenseTouchpadSurface(
    hapticsEnabled: Boolean,
    onMove: (dx: Int, dy: Int) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val latestMove by rememberUpdatedState(onMove)
    val latestClick by rememberUpdatedState(onClick)
    var touchPos by remember { mutableStateOf<Offset?>(null) }
    var pressed by remember { mutableStateOf(false) }

    val padShape = RoundedCornerShape(
        topStart = 8.dp,
        topEnd = 8.dp,
        bottomStart = 20.dp,
        bottomEnd = 20.dp
    )
    val padBg = if (pressed) {
        surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh)
    } else {
        surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerLow)
    }
    val lightBarColor = if (pressed) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    }
    val dotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
    val borderColor = if (pressed) {
        MaterialTheme.colorScheme.primary
    } else {
        surfaceIdleBorder(MaterialTheme.colorScheme.outlineVariant)
    }

    Surface(
        shape = padShape,
        color = padBg,
        border = BorderStroke(if (pressed) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .clip(padShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    val startTime = down.uptimeMillis
                    val startPos = down.position
                    var lastPos = startPos
                    var residualX = 0f
                    var residualY = 0f
                    var moved = false
                    val slopPx = 10.dp.toPx()

                    touchPos = down.position
                    pressed = true

                    try {
                        do {
                            val event = awaitPointerEvent()
                            val pointer = event.changes.firstOrNull { it.id == down.id }
                            if (pointer != null && pointer.pressed) {
                                val delta = pointer.position - lastPos
                                lastPos = pointer.position
                                touchPos = pointer.position
                                if (!moved && (pointer.position - startPos).getDistance() > slopPx) {
                                    moved = true
                                }
                                if (moved) {
                                    residualX += delta.x * 1.5f
                                    residualY += delta.y * 1.5f
                                    val dx = residualX.roundToInt()
                                    val dy = residualY.roundToInt()
                                    if (dx != 0 || dy != 0) {
                                        residualX -= dx
                                        residualY -= dy
                                        latestMove(dx, dy)
                                    }
                                }
                                pointer.consume()
                            } else {
                                event.changes.forEach { it.consume() }
                                break
                            }
                        } while (event.changes.any { it.pressed })

                        val elapsed = (android.os.SystemClock.uptimeMillis() - startTime).coerceAtLeast(0L)
                        if (!moved && elapsed < 300L) {
                            if (hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            latestClick()
                        }
                    } finally {
                        pressed = false
                        touchPos = null
                    }
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val barWidth = 3.dp.toPx()
                val barTop = size.height * 0.14f
                val barBottom = size.height * 0.86f
                drawLine(
                    color = lightBarColor,
                    start = Offset(barWidth * 1.5f, barTop),
                    end = Offset(barWidth * 1.5f, barBottom),
                    strokeWidth = barWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = lightBarColor,
                    start = Offset(size.width - barWidth * 1.5f, barTop),
                    end = Offset(size.width - barWidth * 1.5f, barBottom),
                    strokeWidth = barWidth,
                    cap = StrokeCap.Round
                )

                val cols = 9
                val rows = 3
                val padX = size.width * 0.16f
                val padY = size.height * 0.24f
                val stepX = (size.width - padX * 2f) / (cols - 1)
                val stepY = (size.height - padY * 2f) / (rows - 1)
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        drawCircle(
                            color = dotColor,
                            radius = 1.4.dp.toPx(),
                            center = Offset(padX + c * stepX, padY + r * stepY)
                        )
                    }
                }

                touchPos?.let { p ->
                    drawCircle(
                        color = lightBarColor.copy(alpha = 0.26f),
                        radius = 16.dp.toPx(),
                        center = p
                    )
                    drawCircle(
                        color = lightBarColor,
                        radius = 6.dp.toPx(),
                        center = p
                    )
                }
            }

            if (!pressed) {
                Text(
                    text = stringResource(R.string.gamepad_touchpad_label),
                    style = MonoTextStyle.copy(fontSize = 9.sp, letterSpacing = 1.6.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}
