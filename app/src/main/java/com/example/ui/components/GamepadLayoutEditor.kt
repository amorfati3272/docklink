package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GamepadControlIds
import com.example.data.GamepadControlOffset
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.theme.MonoTextStyle
import kotlin.math.abs
import kotlin.math.roundToInt

data class GamepadDragGuideState(
    val activeControlId: String? = null,
    val snapX: Boolean = false,
    val snapY: Boolean = false,
    val currentOffset: GamepadControlOffset = GamepadControlOffset()
)

fun gamepadControlLabel(controlId: String): String = when (controlId) {
    GamepadControlIds.LEFT_STICK -> "L Stick"
    GamepadControlIds.RIGHT_STICK -> "R Stick"
    GamepadControlIds.DPAD -> "D-Pad"
    GamepadControlIds.ABXY -> "ABXY"
    GamepadControlIds.L3 -> "L3"
    GamepadControlIds.R3 -> "R3"
    GamepadControlIds.TOUCHPAD -> "Touchpad"
    GamepadControlIds.MACROS -> "Macros"
    else -> controlId.uppercase()
}

private const val ORIGIN_SNAP_THRESHOLD_DP = 7f
private const val GRID_STEP_DP = 8f
private const val GRID_SNAP_WINDOW_DP = 2.5f

/**
 * Applies persisted dp offset to a gamepad control and enables guarded drag-to-reposition
 * with origin & grid snapping when [editMode] is active.
 */
fun Modifier.editableControlSlot(
    controlId: String,
    editMode: Boolean,
    offset: GamepadControlOffset,
    maxOffsetXDp: Float,
    maxOffsetYDp: Float,
    onOffsetChange: (String, GamepadControlOffset) -> Unit,
    onDragGuideChange: (GamepadDragGuideState) -> Unit
): Modifier = composed {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    val latestOffset by rememberUpdatedState(offset)
    val latestOnOffsetChange by rememberUpdatedState(onOffsetChange)
    val latestOnDragGuideChange by rememberUpdatedState(onDragGuideChange)
    val latestMaxX by rememberUpdatedState(maxOffsetXDp.coerceAtLeast(8f))
    val latestMaxY by rememberUpdatedState(maxOffsetYDp.coerceAtLeast(8f))

    var dragX by remember(controlId, editMode) { mutableFloatStateOf(offset.xDp) }
    var dragY by remember(controlId, editMode) { mutableFloatStateOf(offset.yDp) }
    var isDragging by remember(controlId, editMode) { androidx.compose.runtime.mutableStateOf(false) }

    val displayX = if (editMode && isDragging) dragX else offset.xDp
    val displayY = if (editMode && isDragging) dragY else offset.yDp

    val offsetModifier = this.offset {
        with(density) {
            IntOffset(displayX.dp.roundToPx(), displayY.dp.roundToPx())
        }
    }

    if (!editMode) {
        return@composed offsetModifier
    }

    offsetModifier
        .drawWithContent {
            drawContent()
            val strokeColor = if (isDragging) tertiaryColor else primaryColor.copy(alpha = 0.85f)
            val strokePx = if (isDragging) 2.2.dp.toPx() else 1.5.dp.toPx()
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
            drawRoundRect(
                color = strokeColor.copy(alpha = if (isDragging) 0.14f else 0.08f),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
            )
            drawRoundRect(
                color = strokeColor,
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                style = Stroke(width = strokePx, pathEffect = if (isDragging) null else dash)
            )
        }
        .pointerInput(editMode, controlId) {
            var rawX = 0f
            var rawY = 0f
            var wasSnapX = false
            var wasSnapY = false
            detectDragGestures(
                onDragStart = {
                    rawX = latestOffset.xDp
                    rawY = latestOffset.yDp
                    dragX = rawX
                    dragY = rawY
                    wasSnapX = abs(rawX) < 0.5f
                    wasSnapY = abs(rawY) < 0.5f
                    isDragging = true
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestOnDragGuideChange(
                        GamepadDragGuideState(
                            activeControlId = controlId,
                            snapX = wasSnapX,
                            snapY = wasSnapY,
                            currentOffset = GamepadControlOffset(rawX, rawY)
                        )
                    )
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    val dxDp = with(density) { dragAmount.x.toDp().value }
                    val dyDp = with(density) { dragAmount.y.toDp().value }
                    rawX = (rawX + dxDp).coerceIn(-latestMaxX, latestMaxX)
                    rawY = (rawY + dyDp).coerceIn(-latestMaxY, latestMaxY)

                    val snapX = abs(rawX) <= ORIGIN_SNAP_THRESHOLD_DP
                    val snapY = abs(rawY) <= ORIGIN_SNAP_THRESHOLD_DP
                    val finalX = when {
                        snapX -> 0f
                        else -> {
                            val grid = (rawX / GRID_STEP_DP).roundToInt() * GRID_STEP_DP
                            if (abs(rawX - grid) <= GRID_SNAP_WINDOW_DP) grid else rawX
                        }
                    }.coerceIn(-latestMaxX, latestMaxX)
                    val finalY = when {
                        snapY -> 0f
                        else -> {
                            val grid = (rawY / GRID_STEP_DP).roundToInt() * GRID_STEP_DP
                            if (abs(rawY - grid) <= GRID_SNAP_WINDOW_DP) grid else rawY
                        }
                    }.coerceIn(-latestMaxY, latestMaxY)

                    if ((snapX && !wasSnapX) || (snapY && !wasSnapY)) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    wasSnapX = snapX
                    wasSnapY = snapY
                    dragX = finalX
                    dragY = finalY
                    latestOnDragGuideChange(
                        GamepadDragGuideState(
                            activeControlId = controlId,
                            snapX = snapX,
                            snapY = snapY,
                            currentOffset = GamepadControlOffset(finalX, finalY)
                        )
                    )
                },
                onDragEnd = {
                    isDragging = false
                    val committed = GamepadControlOffset(
                        xDp = dragX.roundToInt().toFloat(),
                        yDp = dragY.roundToInt().toFloat()
                    )
                    latestOnOffsetChange(controlId, committed)
                    latestOnDragGuideChange(GamepadDragGuideState())
                },
                onDragCancel = {
                    isDragging = false
                    latestOnDragGuideChange(GamepadDragGuideState())
                }
            )
        }
}

/**
 * Draws safe-area bounds, center snap crosshairs, and a live dp offset readout badge
 * over the controller stage while layout editing is active.
 */
@Composable
fun GamepadSnapGuidesOverlay(
    guideState: GamepadDragGuideState,
    modifier: Modifier = Modifier
) {
    val safeColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val guideColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val snapColor = MaterialTheme.colorScheme.tertiary

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val inset = 8.dp.toPx()
            val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
            // Safe-area guard outline
            drawRoundRect(
                color = safeColor,
                topLeft = Offset(inset, inset),
                size = Size(
                    width = (size.width - inset * 2f).coerceAtLeast(0f),
                    height = (size.height - inset * 2f).coerceAtLeast(0f)
                ),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                style = Stroke(width = 1.2.dp.toPx(), pathEffect = dash)
            )
            // Center X & Y snap guides
            val cx = size.width / 2f
            val cy = size.height / 2f
            drawLine(
                color = if (guideState.snapX) snapColor else guideColor,
                start = Offset(cx, inset),
                end = Offset(cx, size.height - inset),
                strokeWidth = if (guideState.snapX) 2.2.dp.toPx() else 1.dp.toPx(),
                pathEffect = if (guideState.snapX) null else dash
            )
            drawLine(
                color = if (guideState.snapY) snapColor else guideColor,
                start = Offset(inset, cy),
                end = Offset(size.width - inset, cy),
                strokeWidth = if (guideState.snapY) 2.2.dp.toPx() else 1.dp.toPx(),
                pathEffect = if (guideState.snapY) null else dash
            )
        }

        val activeId = guideState.activeControlId
        if (activeId != null) {
            val xText = guideState.currentOffset.xDp.roundToInt().let { if (it > 0) "+$it" else "$it" }
            val yText = guideState.currentOffset.yDp.roundToInt().let { if (it > 0) "+$it" else "$it" }
            val snapTag = when {
                guideState.snapX && guideState.snapY -> " • SNAP 0,0"
                guideState.snapX -> " • SNAP X"
                guideState.snapY -> " • SNAP Y"
                else -> ""
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .testTag("gamepad_edit_offset_badge")
            ) {
                Text(
                    text = "${gamepadControlLabel(activeId)}  $xText, $yText dp$snapTag",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * Compact pinned toolbar shown while drag-to-reposition layout editing is enabled.
 */
@Composable
fun GamepadEditToolbar(
    hasOffsets: Boolean,
    onResetPositions: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.gamepad_edit_layout_active),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = onResetPositions,
                enabled = hasOffsets,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("gamepad_edit_reset_btn")
            ) {
                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.action_reset), maxLines = 1, softWrap = false)
            }
            Button(
                onClick = onDone,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("gamepad_edit_done_btn")
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.gamepad_edit_layout_done), fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
        }
    }
}
