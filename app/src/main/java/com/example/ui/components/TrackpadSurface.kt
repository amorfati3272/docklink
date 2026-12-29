package com.example.ui.components

import android.annotation.SuppressLint
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.data.TrackpadAccelCurve
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryAmber
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign

private data class TouchTrailPoint(
    val position: Offset,
    val timestampMs: Long,
    val isHold: Boolean
)

/**
 * Reusable precision multi-touch trackpad with live glowing touch indicators, fading trails,
 * stationary long-press-to-hold drag, 2-finger scroll/right-click, and optional translucent
 * overlay mode for fullscreen stream control.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun TrackpadSurface(
    isBluetoothHid: Boolean,
    sensitivity: Float,
    dragLocked: Boolean,
    amoledBlack: Boolean = false,
    isEdgeToEdge: Boolean = false,
    translucentOverlay: Boolean = false,
    hintTitle: String? = null,
    hintSubtitle: String? = null,
    testTagName: String = "control_trackpad_surface",
    accelCurve: TrackpadAccelCurve = TrackpadAccelCurve.BALANCED,
    naturalScroll: Boolean = false,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(270.dp),
    onTripleTap: (() -> Unit)? = null,
    onHidMove: (dx: Int, dy: Int, wheel: Int) -> Unit = { _, _, _ -> },
    onHidClick: (buttonBit: Int) -> Unit = {},
    onSetHidButton: (buttonBit: Int, pressed: Boolean) -> Unit = { _, _ -> },
    onPinchZoom: ((zoomSteps: Int) -> Unit)? = null,
    onAdbTap: (Float, Float) -> Unit = { _, _ -> },
    onAdbSwipe: (Float, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onRelativeMove: ((dxPx: Float, dyPx: Float) -> Unit)? = null,
    onRelativeTap: (() -> Unit)? = null,
    onRelativeLongPressChanged: ((Boolean) -> Unit)? = null
) {
    val latestIsHid by rememberUpdatedState(isBluetoothHid)
    val latestSensitivity by rememberUpdatedState(sensitivity)
    val latestAccelCurve by rememberUpdatedState(accelCurve)
    val latestTripleTap by rememberUpdatedState(onTripleTap)
    val latestHidMove by rememberUpdatedState(onHidMove)
    val latestHidClick by rememberUpdatedState(onHidClick)
    val latestSetHidButton by rememberUpdatedState(onSetHidButton)
    val latestPinchZoom by rememberUpdatedState(onPinchZoom)
    val latestAdbTap by rememberUpdatedState(onAdbTap)
    val latestAdbSwipe by rememberUpdatedState(onAdbSwipe)
    val latestRelativeMove by rememberUpdatedState(onRelativeMove)
    val latestRelativeTap by rememberUpdatedState(onRelativeTap)
    val latestRelativeHoldChanged by rememberUpdatedState(onRelativeLongPressChanged)
    val latestDragLocked by rememberUpdatedState(dragLocked)
    val latestNaturalScroll by rememberUpdatedState(naturalScroll)

    // Live visual touch state drawn on the Canvas overlay
    val activePointers = remember { mutableStateMapOf<Int, Offset>() }
    val trailPoints = remember { mutableStateListOf<TouchTrailPoint>() }
    var animNowMs by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    var longPressHoldingVisual by remember { mutableStateOf(false) }

    val trailLifetimeMs = 260L
    LaunchedEffect(activePointers.size, trailPoints.size) {
        while (activePointers.isNotEmpty() || trailPoints.isNotEmpty()) {
            val now = SystemClock.uptimeMillis()
            animNowMs = now
            trailPoints.removeAll { now - it.timestampMs > trailLifetimeMs }
            if (activePointers.isEmpty() && trailPoints.isEmpty()) break
            delay(16L)
        }
    }

    val accentColor = MaterialTheme.colorScheme.primary
    val holdColor = MaterialTheme.colorScheme.tertiary
    val padCenterColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val padEdgeColor = MaterialTheme.colorScheme.surfaceContainerLow
    val dotGridColor = MaterialTheme.colorScheme.outlineVariant
    val amoledBorderColor = MaterialTheme.colorScheme.outlineVariant
    val hintTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    val surfaceShape = if (isEdgeToEdge || translucentOverlay) RectangleShape else RoundedCornerShape(22.dp)
    val surfaceBorder = if (isEdgeToEdge || translucentOverlay) {
        null
    } else {
        BorderStroke(
            width = if (amoledBlack) 1.dp else 1.5.dp,
            color = when {
                dragLocked -> holdColor
                amoledBlack -> amoledBorderColor.copy(alpha = 0.4f)
                else -> accentColor.copy(alpha = 0.55f)
            }
        )
    }

    val bgColor = when {
        translucentOverlay -> Color.Transparent
        amoledBlack -> Color.Black
        else -> padEdgeColor
    }

    Surface(
        shape = surfaceShape,
        border = surfaceBorder,
        color = bgColor,
        modifier = modifier
            .then(if (isEdgeToEdge || translucentOverlay) Modifier else Modifier.clip(RoundedCornerShape(22.dp)))
            .testTag(testTagName)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    when {
                        translucentOverlay -> Modifier.background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.16f))
                        amoledBlack -> Modifier.background(Color.Black)
                        else -> Modifier.background(
                            Brush.radialGradient(
                                colors = listOf(padCenterColor, padEdgeColor)
                            )
                        )
                    }
                )
        ) {
            // Subtle precision reticle grid (hidden in pure AMOLED Black and translucent overlay)
            if (!amoledBlack && !translucentOverlay) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 36.dp.toPx()
                    val dotColor = dotGridColor.copy(alpha = 0.72f)
                    var x = step
                    while (x < size.width) {
                        var y = step
                        while (y < size.height) {
                            drawCircle(color = dotColor, radius = 1.5.dp.toPx(), center = Offset(x, y))
                            y += step
                        }
                        x += step
                    }
                }
            }

            // Center guidance labels (hidden in edge-to-edge AMOLED & translucent overlay)
            if (!(isEdgeToEdge && amoledBlack) && !translucentOverlay) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!amoledBlack) {
                        Icon(
                            imageVector = Icons.Filled.TouchApp,
                            contentDescription = null,
                            tint = if (dragLocked) holdColor else accentColor.copy(alpha = 0.75f),
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = hintTitle ?: stringResource(
                                if (dragLocked) R.string.trackpad_title_holding else R.string.trackpad_title_default
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center,
                            color = if (dragLocked) holdColor else hintTextColor
                        )
                        Text(
                            text = hintSubtitle ?: stringResource(
                                if (isBluetoothHid) R.string.trackpad_subtitle_hid else R.string.trackpad_subtitle_adb
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            color = hintTextColor.copy(alpha = 0.85f)
                        )
                    } else {
                        Text(
                            text = stringResource(
                                if (dragLocked) R.string.trackpad_amoled_holding else R.string.trackpad_amoled_title
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            color = if (dragLocked) TelemetryAmber.copy(alpha = 0.7f) else hintTextColor.copy(alpha = 0.25f)
                        )
                    }
                }
            }

            val anyDragActive = dragLocked || longPressHoldingVisual
            if (anyDragActive && !translucentOverlay) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = holdColor.copy(alpha = if (amoledBlack) 0.25f else 0.18f),
                    border = BorderStroke(1.dp, holdColor.copy(alpha = 0.75f)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .testTag("trackpad_drag_active_badge")
                ) {
                    Text(
                        text = stringResource(R.string.control_dragging_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = holdColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Live glowing touch indicator dots & fading motion trails (hidden on translucent video overlays)
            if (!translucentOverlay && (!amoledBlack || activePointers.isNotEmpty() || trailPoints.isNotEmpty())) {
                val activeRingTint = if (amoledBlack) SignalCyan else accentColor
                val activeHoldTint = if (amoledBlack) TelemetryAmber else holdColor
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val now = animNowMs
                    val trailBaseAlpha = when {
                        amoledBlack -> 0.12f
                        isEdgeToEdge -> 0.18f
                        else -> 0.42f
                    }
                    trailPoints.forEach { pt ->
                        val age = (now - pt.timestampMs).coerceAtLeast(0L)
                        val life = (1f - age.toFloat() / trailLifetimeMs.toFloat()).coerceIn(0f, 1f)
                        if (life > 0f) {
                            val tint = if (pt.isHold) activeHoldTint else activeRingTint
                            drawCircle(
                                color = tint.copy(alpha = life * trailBaseAlpha),
                                radius = (4f + life * 10f).dp.toPx(),
                                center = pt.position
                            )
                        }
                    }

                    activePointers.values.forEach { pos ->
                        val isHold = latestDragLocked
                        val tint = if (isHold) activeHoldTint else activeRingTint
                        val haloAlpha = when {
                            amoledBlack -> 0.08f
                            isEdgeToEdge -> 0.12f
                            else -> 0.28f
                        }
                        val ringAlpha = when {
                            amoledBlack -> 0.28f
                            isEdgeToEdge -> 0.42f
                            else -> 0.90f
                        }
                        val dotAlpha = when {
                            amoledBlack -> 0.38f
                            isEdgeToEdge -> 0.56f
                            else -> 1f
                        }
                        // Soft outer glow
                        drawCircle(
                            color = tint.copy(alpha = haloAlpha),
                            radius = (if (isHold) 36.dp else 30.dp).toPx(),
                            center = pos
                        )
                        // Precision ring
                        drawCircle(
                            color = tint.copy(alpha = ringAlpha),
                            radius = (if (isHold) 20.dp else 16.dp).toPx(),
                            center = pos,
                            style = Stroke(width = 2.dp.toPx())
                        )
                        // Crisp center dot
                        drawCircle(
                            color = tint.copy(alpha = dotAlpha),
                            radius = 5.dp.toPx(),
                            center = pos
                        )
                    }
                }
            }

            // Native View touch listener with stationary long-press-to-hold drag support
            AndroidView(
                factory = { ctx ->
                    View(ctx).apply {
                        var lastX = 0f
                        var lastY = 0f
                        var downX = 0f
                        var downY = 0f
                        var downTime = 0L
                        var maxPointers = 1
                        var totalTravel = 0f
                        var scrollAccum = 0f
                        var pinchAccum = 0f
                        var lastSpan = 0f
                        var tapStreak = 0
                        var lastTapUpTime = 0L
                        var longPressHolding = false
                        var longPressRunnable: Runnable? = null

                        fun pointerSpan(event: MotionEvent): Float {
                            if (event.pointerCount < 2) return 0f
                            val dx = event.getX(0) - event.getX(1)
                            val dy = event.getY(0) - event.getY(1)
                            return hypot(dx.toDouble(), dy.toDouble()).toFloat()
                        }

                        fun cancelPendingLongPress(hostView: View) {
                            longPressRunnable?.let { hostView.removeCallbacks(it) }
                            longPressRunnable = null
                        }

                        fun syncPointers(event: MotionEvent, recordTrail: Boolean) {
                            val now = SystemClock.uptimeMillis()
                            animNowMs = now
                            val currentIds = HashSet<Int>(event.pointerCount)
                            for (i in 0 until event.pointerCount) {
                                val id = event.getPointerId(i)
                                currentIds.add(id)
                                val pos = Offset(event.getX(i), event.getY(i))
                                activePointers[id] = pos
                                if (recordTrail) {
                                    trailPoints.add(TouchTrailPoint(pos, now, latestDragLocked || longPressHolding))
                                    if (trailPoints.size > 48) {
                                        trailPoints.removeAt(0)
                                    }
                                }
                            }
                            activePointers.keys.retainAll(currentIds)
                        }

                        setOnTouchListener { v, event ->
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                            when (event.actionMasked) {
                                MotionEvent.ACTION_DOWN -> {
                                    lastX = event.x
                                    lastY = event.y
                                    downX = event.x
                                    downY = event.y
                                    downTime = event.eventTime
                                    maxPointers = 1
                                    totalTravel = 0f
                                    scrollAccum = 0f
                                    pinchAccum = 0f
                                    lastSpan = 0f
                                    longPressHolding = false
                                    syncPointers(event, recordTrail = true)
                                    cancelPendingLongPress(v)
                                    val runnable = Runnable {
                                        if (maxPointers == 1 && totalTravel < 28f) {
                                            val relHold = latestRelativeHoldChanged
                                            if (latestRelativeMove != null && relHold != null) {
                                                longPressHolding = true
                                                longPressHoldingVisual = true
                                                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                relHold(true)
                                            } else if (latestIsHid) {
                                                longPressHolding = true
                                                longPressHoldingVisual = true
                                                v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                latestSetHidButton(BluetoothHidController.MOUSE_LEFT, true)
                                            }
                                        }
                                    }
                                    longPressRunnable = runnable
                                    v.postDelayed(runnable, 380L)
                                }
                                MotionEvent.ACTION_POINTER_DOWN -> {
                                    maxPointers = maxOf(maxPointers, event.pointerCount)
                                    lastY = event.getY(0)
                                    lastSpan = pointerSpan(event)
                                    pinchAccum = 0f
                                    syncPointers(event, recordTrail = true)
                                    cancelPendingLongPress(v)
                                }
                                MotionEvent.ACTION_MOVE -> {
                                    maxPointers = maxOf(maxPointers, event.pointerCount)
                                    val dxRaw = event.x - lastX
                                    val dyRaw = event.y - lastY
                                    totalTravel += hypot(dxRaw.toDouble(), dyRaw.toDouble()).toFloat()
                                    lastX = event.x
                                    lastY = event.y
                                    syncPointers(event, recordTrail = true)

                                    if (!longPressHolding && totalTravel >= 28f) {
                                        cancelPendingLongPress(v)
                                    }

                                    val relMove = latestRelativeMove
                                    if (relMove != null) {
                                        if (event.pointerCount == 1) {
                                            relMove(
                                                applyAccelCurve(dxRaw, latestSensitivity, latestAccelCurve),
                                                applyAccelCurve(dyRaw, latestSensitivity, latestAccelCurve)
                                            )
                                        }
                                    } else if (latestIsHid) {
                                        if (event.pointerCount >= 2) {
                                            val span = pointerSpan(event)
                                            val spanDelta = if (lastSpan > 0f) span - lastSpan else 0f
                                            lastSpan = span
                                            val zoomHandler = latestPinchZoom
                                            if (zoomHandler != null && abs(spanDelta) > 3.5f && abs(spanDelta) > abs(dyRaw) * 1.15f) {
                                                pinchAccum += spanDelta
                                                val zoomSteps = (pinchAccum / 34f).toInt()
                                                if (zoomSteps != 0) {
                                                    pinchAccum -= zoomSteps * 34f
                                                    zoomHandler(zoomSteps.coerceIn(-4, 4))
                                                }
                                            } else {
                                                scrollAccum += dyRaw
                                                val steps = (scrollAccum / 28f).toInt()
                                                if (steps != 0) {
                                                    scrollAccum -= steps * 28f
                                                    val signedSteps = if (latestNaturalScroll) -steps else steps
                                                    latestHidMove(0, 0, signedSteps.coerceIn(-6, 6))
                                                }
                                            }
                                        } else {
                                            val dx = applyAccelCurve(dxRaw, latestSensitivity, latestAccelCurve)
                                                .roundToInt().coerceIn(-127, 127)
                                            val dy = applyAccelCurve(dyRaw, latestSensitivity, latestAccelCurve)
                                                .roundToInt().coerceIn(-127, 127)
                                            if (dx != 0 || dy != 0) {
                                                latestHidMove(dx, dy, 0)
                                            }
                                        }
                                    }
                                }
                                MotionEvent.ACTION_POINTER_UP -> {
                                    val liftedId = event.getPointerId(event.actionIndex)
                                    activePointers.remove(liftedId)
                                }
                                MotionEvent.ACTION_UP -> {
                                    activePointers.clear()
                                    cancelPendingLongPress(v)
                                    if (longPressHolding) {
                                        longPressHolding = false
                                        longPressHoldingVisual = false
                                        val relHold = latestRelativeHoldChanged
                                        if (latestRelativeMove != null && relHold != null) {
                                            relHold(false)
                                        } else {
                                            latestSetHidButton(BluetoothHidController.MOUSE_LEFT, false)
                                        }
                                        tapStreak = 0
                                        v.parent?.requestDisallowInterceptTouchEvent(false)
                                        return@setOnTouchListener true
                                    }

                                    val dt = event.eventTime - downTime
                                    val isQuickTap = dt < 260L && totalTravel < 26f
                                    val tripleHandler = latestTripleTap
                                    val relTap = latestRelativeTap

                                    if (relTap != null && latestRelativeMove != null) {
                                        if (isQuickTap) relTap()
                                    } else if (isQuickTap && tripleHandler != null && maxPointers >= 3) {
                                        tapStreak = 0
                                        lastTapUpTime = 0L
                                        tripleHandler()
                                    } else if (isQuickTap && maxPointers == 1 && tripleHandler != null) {
                                        if (event.eventTime - lastTapUpTime <= 420L) {
                                            tapStreak += 1
                                        } else {
                                            tapStreak = 1
                                        }
                                        lastTapUpTime = event.eventTime

                                        if (tapStreak >= 3) {
                                            tapStreak = 0
                                            lastTapUpTime = 0L
                                            tripleHandler()
                                        } else if (latestIsHid) {
                                            latestHidClick(BluetoothHidController.MOUSE_LEFT)
                                        } else {
                                            val w = v.width.coerceAtLeast(1).toFloat()
                                            val h = v.height.coerceAtLeast(1).toFloat()
                                            latestAdbTap((event.x / w).coerceIn(0f, 1f), (event.y / h).coerceIn(0f, 1f))
                                        }
                                    } else {
                                        tapStreak = 0
                                        if (latestIsHid) {
                                            if (isQuickTap) {
                                                if (maxPointers >= 2) {
                                                    latestHidClick(BluetoothHidController.MOUSE_RIGHT)
                                                } else {
                                                    latestHidClick(BluetoothHidController.MOUSE_LEFT)
                                                }
                                            }
                                        } else {
                                            val w = v.width.coerceAtLeast(1).toFloat()
                                            val h = v.height.coerceAtLeast(1).toFloat()
                                            val nx1 = (downX / w).coerceIn(0f, 1f)
                                            val ny1 = (downY / h).coerceIn(0f, 1f)
                                            val nx2 = (event.x / w).coerceIn(0f, 1f)
                                            val ny2 = (event.y / h).coerceIn(0f, 1f)
                                            if (totalTravel < 22f) {
                                                latestAdbTap(nx2, ny2)
                                            } else {
                                                latestAdbSwipe(nx1, ny1, nx2, ny2)
                                            }
                                        }
                                    }
                                    v.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                                MotionEvent.ACTION_CANCEL -> {
                                    activePointers.clear()
                                    cancelPendingLongPress(v)
                                    if (longPressHolding) {
                                        longPressHolding = false
                                        longPressHoldingVisual = false
                                        val relHold = latestRelativeHoldChanged
                                        if (latestRelativeMove != null && relHold != null) {
                                            relHold(false)
                                        } else {
                                            latestSetHidButton(BluetoothHidController.MOUSE_LEFT, false)
                                        }
                                    }
                                    tapStreak = 0
                                    v.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                            }
                            true
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private fun applyAccelCurve(rawDelta: Float, sensitivity: Float, curve: TrackpadAccelCurve): Float {
    val mag = abs(rawDelta)
    if (mag < 0.01f) return 0f
    val factor = when (curve) {
        TrackpadAccelCurve.LINEAR -> 1f
        TrackpadAccelCurve.BALANCED -> (0.85f + (mag / 18f).coerceAtMost(1.6f))
        TrackpadAccelCurve.FAST -> (0.75f + (mag / 9f).pow(1.2f).coerceAtMost(3.2f))
    }
    return rawDelta.sign * mag * sensitivity * factor
}
