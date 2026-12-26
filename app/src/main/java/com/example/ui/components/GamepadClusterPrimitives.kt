package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.ControllerVibrationEngine
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal val LocalControllerVibrationIntensity = compositionLocalOf { 0.75f }

internal data class GamepadStylePalette(
    val leftAccent: Color,
    val rightAccent: Color,
    val stageBorderTint: Color,
    val dpadCornerDp: Int
)

@Composable
internal fun rememberGamepadStylePalette(style: GamepadStyle): GamepadStylePalette {
    val activeSkin = ControllerSkinState.current(LocalContext.current)
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    if (!activeSkin.isReal) {
        val cs = MaterialTheme.colorScheme
        return GamepadStylePalette(
            leftAccent = cs.primary,
            rightAccent = cs.secondary,
            stageBorderTint = cs.outlineVariant,
            dpadCornerDp = when (style) {
                GamepadStyle.XBOX -> 8
                GamepadStyle.DUALSENSE -> 16
                GamepadStyle.NINTENDO -> 24
            }
        )
    }
    return when (style) {
        GamepadStyle.XBOX -> GamepadStylePalette(
            leftAccent = if (isDark) Color(0xFF10B956) else Color(0xFF0E8F43),
            rightAccent = if (isDark) Color(0xFF22D068) else Color(0xFF107C10),
            stageBorderTint = Color(0xFF10B956),
            dpadCornerDp = 8
        )
        GamepadStyle.DUALSENSE -> GamepadStylePalette(
            leftAccent = if (isDark) Color(0xFF5C9DFF) else Color(0xFF2563EB),
            rightAccent = if (isDark) Color(0xFF7AB1FF) else Color(0xFF1D4ED8),
            stageBorderTint = Color(0xFF4C8BFF),
            dpadCornerDp = 16
        )
        GamepadStyle.NINTENDO -> GamepadStylePalette(
            leftAccent = if (isDark) Color(0xFF0AB9E6) else Color(0xFF0284C7),
            rightAccent = if (isDark) Color(0xFFFF4538) else Color(0xFFDC2626),
            stageBorderTint = Color(0xFFFF4538),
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

    val skin = LocalControllerSkin.current
    val surface = LocalControllerSurface.current
    val tactilePress = LocalControllerTactilePress.current
    val isSkinned = skin.isKeycapSkinned && !surface.isAmoled
    val isReal = skin.isReal && !surface.isAmoled
    val keycap = skin.resolvedKeycapTheme
    val isOverlay = surface == ControllerSurface.STREAM_OVERLAY
    val showSkirt = tactilePress && (isSkinned || isReal)
    val dpadPressSpec = spring<Dp>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessHigh
    )
    val upTravel by animateDpAsState(if (tactilePress && upActive) 2.5.dp else 0.dp, dpadPressSpec, label = "dpadUpTravel")
    val downTravel by animateDpAsState(if (tactilePress && downActive) 2.5.dp else 0.dp, dpadPressSpec, label = "dpadDownTravel")
    val leftTravel by animateDpAsState(if (tactilePress && leftActive) 2.5.dp else 0.dp, dpadPressSpec, label = "dpadLeftTravel")
    val rightTravel by animateDpAsState(if (tactilePress && rightActive) 2.5.dp else 0.dp, dpadPressSpec, label = "dpadRightTravel")
    val crossTravel by animateDpAsState(
        if (tactilePress && (upActive || downActive || leftActive || rightActive)) 1.6.dp else 0.dp,
        dpadPressSpec,
        label = "dpadCrossTravel"
    )

    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val crossSkirt = when {
        !showSkirt -> Color.Transparent
        isSkinned -> if (isOverlay) keycap.modSkirt.copy(alpha = 0.60f) else keycap.modSkirt
        else -> Color(0xFF101318).copy(alpha = if (isOverlay) 0.58f else 0.85f)
    }
    val activeSkirt = when {
        !showSkirt -> Color.Transparent
        isSkinned -> if (isOverlay) keycap.accentSkirt.copy(alpha = 0.72f) else keycap.accentSkirt
        else -> accent.copy(alpha = if (isOverlay) 0.62f else 0.74f)
    }
    val crossStroke = when {
        isSkinned -> keycap.alphaSkirt.copy(alpha = 0.56f)
        isReal && gamepadStyle == GamepadStyle.XBOX -> surfaceIdleBorder(if (isDarkSurface) Color(0xFF3E4754) else Color(0xFF9AA5B4))
        isReal && gamepadStyle == GamepadStyle.DUALSENSE -> surfaceIdleBorder(if (isDarkSurface) Color(0xFF4B5568) else Color(0xFFBFC8D8))
        isReal -> surfaceIdleBorder(Color(0xFF434952))
        else -> surfaceIdleBorder(MaterialTheme.colorScheme.outline.copy(alpha = 0.72f))
    }
    val pivotBg = when {
        isSkinned -> if (isOverlay) keycap.modSkirt.copy(alpha = 0.72f) else keycap.modSkirt
        isReal && gamepadStyle == GamepadStyle.XBOX -> surfaceIdleFill(if (isDarkSurface) Color(0xFF171B21) else Color(0xFFC2CAD4))
        isReal && gamepadStyle == GamepadStyle.NINTENDO -> surfaceIdleFill(Color(0xFF1C1F25))
        else -> surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHighest)
    }
    val pivotStroke = if (isSkinned) {
        keycap.alphaSkirt.copy(alpha = 0.62f)
    } else {
        surfaceIdleBorder(MaterialTheme.colorScheme.outlineVariant)
    }
    val diagColor = if (isSkinned) keycap.accentFace else MaterialTheme.colorScheme.tertiary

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
        val styleCrossFill = when {
            isSkinned -> if (isOverlay) keycap.modFace.copy(alpha = 0.62f) else keycap.modFace
            isReal && gamepadStyle == GamepadStyle.XBOX -> surfaceIdleFill(if (isDarkSurface) Color(0xFF20252C) else Color(0xFFD8DEE6))
            isReal && gamepadStyle == GamepadStyle.DUALSENSE -> surfaceIdleFill(if (isDarkSurface) Color(0xFF262A33) else Color(0xFFEBEEF3))
            isReal -> surfaceIdleFill(if (isDarkSurface) Color(0xFF25282E) else Color(0xFF32363E))
            else -> surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainerHigh)
        }
        val styleActiveArrowInk = when {
            isSkinned -> keycap.accentInk
            isReal && gamepadStyle == GamepadStyle.NINTENDO -> Color.White
            accent.luminance() > 0.55f -> MaterialTheme.colorScheme.onSurface
            else -> Color.White
        }
        val styleInactiveArrowInk = when {
            isSkinned -> keycap.modInk.copy(alpha = 0.88f)
            isReal && gamepadStyle == GamepadStyle.NINTENDO -> Color.White.copy(alpha = 0.78f)
            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isDarkSurface) 0.78f else 0.82f)
        }
        val activeFill = if (isSkinned) {
            if (isOverlay) keycap.accentFace.copy(alpha = 0.84f) else keycap.accentFace
        } else {
            accent.copy(alpha = surfaceActiveFillAlpha(if (isReal && gamepadStyle == GamepadStyle.NINTENDO) 0.78f else 0.56f))
        }
        val activeBorderColor = if (isSkinned) keycap.accentFace else accent
        Canvas(modifier = Modifier.fillMaxSize()) {
            val d = size.minDimension
            val cx = size.width / 2f
            val cy = size.height / 2f
            val anyActive = hat != BluetoothHidController.GAMEPAD_HAT_CENTER
            val activeBorder = if (isDiagonal) diagColor else activeBorderColor
            val activeStrokeW = 1.8.dp.toPx()
            val idleStrokeW = 1.2.dp.toPx()
            val reach = d * 0.475f
            val skirtDepthPx = 3.5.dp.toPx()
            val crossShiftPx = crossTravel.toPx()

            when (gamepadStyle) {
                GamepadStyle.DUALSENSE -> {
                    // PlayStation DualSense: 4 distinct rounded arrow wedges pointing to an open center gap (zero overlap)
                    val gap = d * 0.088f
                    val armW = d * 0.175f
                    val shoulder = d * 0.145f
                    val cornerR = d * 0.048f

                    fun drawPsWedge(isActive: Boolean, travelDp: Dp, build: Path.() -> Unit) {
                        val p = Path().apply(build)
                        if (showSkirt) {
                            translate(top = skirtDepthPx) {
                                drawPath(p, color = if (isActive) activeSkirt else crossSkirt)
                            }
                        }
                        translate(top = travelDp.toPx()) {
                            drawPath(p, color = if (isActive) activeFill else styleCrossFill)
                            drawPath(
                                p,
                                color = if (isActive) activeBorder else crossStroke,
                                style = Stroke(width = if (isActive) activeStrokeW else idleStrokeW, join = StrokeJoin.Round)
                            )
                        }
                    }

                    // UP wedge
                    drawPsWedge(upActive, upTravel) {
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
                    drawPsWedge(downActive, downTravel) {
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
                    drawPsWedge(leftActive, leftTravel) {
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
                    drawPsWedge(rightActive, rightTravel) {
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
                            val px = cx + (dishR * cos(angle)).toFloat()
                            val py = cy + (dishR * sin(angle)).toFloat()
                            if (i == 0) moveTo(px, py) else lineTo(px, py)
                        }
                        close()
                    }
                    drawPath(octPath, color = styleCrossFill.copy(alpha = (styleCrossFill.alpha * 0.65f).coerceIn(0f, 1f)))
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
                    if (showSkirt) {
                        translate(top = skirtDepthPx) {
                            drawPath(crossPath, color = crossSkirt)
                        }
                    }
                    translate(top = crossShiftPx) {
                        drawPath(crossPath, color = styleCrossFill)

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
                    if (showSkirt) {
                        translate(top = skirtDepthPx) {
                            drawPath(crossPath, color = crossSkirt)
                        }
                    }
                    translate(top = crossShiftPx) {
                        drawPath(crossPath, color = styleCrossFill)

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
        }

        val arrowSize = (buttonSize * 0.42f).coerceIn(18.dp, 24.dp)
        val upArrowY = if (gamepadStyle == GamepadStyle.DUALSENSE) upTravel else crossTravel
        val downArrowY = if (gamepadStyle == GamepadStyle.DUALSENSE) downTravel else crossTravel
        val leftArrowY = if (gamepadStyle == GamepadStyle.DUALSENSE) leftTravel else crossTravel
        val rightArrowY = if (gamepadStyle == GamepadStyle.DUALSENSE) rightTravel else crossTravel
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
                tint = if (upActive) styleActiveArrowInk else styleInactiveArrowInk,
                modifier = Modifier
                    .offset(y = upArrowY)
                    .size(arrowSize)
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
                tint = if (downActive) styleActiveArrowInk else styleInactiveArrowInk,
                modifier = Modifier
                    .offset(y = downArrowY)
                    .size(arrowSize)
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
                tint = if (leftActive) styleActiveArrowInk else styleInactiveArrowInk,
                modifier = Modifier
                    .offset(y = leftArrowY)
                    .size(arrowSize)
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
                tint = if (rightActive) styleActiveArrowInk else styleInactiveArrowInk,
                modifier = Modifier
                    .offset(y = rightArrowY)
                    .size(arrowSize)
            )
        }
    }
}
