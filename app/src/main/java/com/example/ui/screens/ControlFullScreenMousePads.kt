package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.data.TrackpadAccelCurve
import com.example.data.VolumeKeyClickMode
import com.example.ui.components.TouchpadButtonLayout
import com.example.ui.components.TrackpadSurface
import com.example.ui.icons.filled.DarkMode
import com.example.ui.icons.filled.OrientationSwitch
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.delay

private enum class MouseFsHudState {
    EXPANDED,
    DIM_EXIT,
    HIDDEN
}

@Composable
private fun BoxScope.MouseFsCornerControls(
    hudState: MouseFsHudState,
    amoledBlack: Boolean,
    landscapeLocked: Boolean,
    exitTestTag: String,
    onExpand: () -> Unit,
    onToggleRotate: () -> Unit,
    onToggleAmoled: () -> Unit,
    onExitFullScreen: () -> Unit
) {
    val showExpanded = !amoledBlack || hudState == MouseFsHudState.EXPANDED
    val showDimExit = amoledBlack && hudState == MouseFsHudState.DIM_EXIT
    val showHotspot = amoledBlack && hudState != MouseFsHudState.EXPANDED

    if (showHotspot) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(width = 104.dp, height = 88.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onExpand
                )
                .testTag("fullscreen_hud_hotspot")
        )
    }

    AnimatedVisibility(
        visible = showDimExit,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(16.dp)
    ) {
        IconButton(
            onClick = onExitFullScreen,
            modifier = Modifier.testTag(exitTestTag)
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Exit Full Screen",
                tint = Color(0xFF8C8C8C)
            )
        }
    }

    AnimatedVisibility(
        visible = showExpanded,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(16.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = if (amoledBlack) Color(0xFF161616) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f),
            border = BorderStroke(
                1.dp,
                if (amoledBlack) Color(0xFF383838) else MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = onToggleRotate,
                    modifier = Modifier.testTag("fullscreen_rotate_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.OrientationSwitch,
                        contentDescription = "Rotate full screen",
                        tint = if (landscapeLocked) MaterialTheme.colorScheme.primary
                        else if (amoledBlack) Color.White
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onToggleAmoled,
                    modifier = Modifier.testTag("fullscreen_amoled_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DarkMode,
                        contentDescription = "Toggle AMOLED Black mode",
                        tint = if (amoledBlack) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onExitFullScreen,
                    modifier = Modifier.testTag(exitTestTag)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Exit Full Screen",
                        tint = if (amoledBlack) Color(0xFFE0E0E0) else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
internal fun FullScreenMousePad(
    isBluetoothHid: Boolean,
    sensitivity: Float,
    naturalScroll: Boolean = false,
    dragLocked: Boolean,
    amoledBlack: Boolean,
    landscapeLocked: Boolean,
    onToggleRotate: () -> Unit,
    onToggleAmoled: () -> Unit,
    onExitFullScreen: () -> Unit,
    onHidMove: (dx: Int, dy: Int, wheel: Int) -> Unit,
    onHidClick: (buttonBit: Int) -> Unit,
    onSetHidButton: (buttonBit: Int, pressed: Boolean) -> Unit,
    onPinchZoom: (Int) -> Unit = {},
    accelCurve: TrackpadAccelCurve = TrackpadAccelCurve.BALANCED,
    onAdbTap: (Float, Float) -> Unit,
    onAdbSwipe: (Float, Float, Float, Float) -> Unit,
    onFallbackRightClick: () -> Unit = { onHidClick(BluetoothHidController.MOUSE_RIGHT) },
    buttonLayout: TouchpadButtonLayout = TouchpadButtonLayout.NONE,
    onButtonLayoutChange: (TouchpadButtonLayout) -> Unit = {}
) {
    var hudState by remember { mutableStateOf(MouseFsHudState.EXPANDED) }
    var hudNonce by remember { mutableIntStateOf(0) }
    var showInitialHint by remember { mutableStateOf(true) }
    var longPressHeld by remember { mutableStateOf(false) }
    var localButtonLayout by remember(buttonLayout) { mutableStateOf(buttonLayout) }

    LaunchedEffect(amoledBlack) {
        hudState = MouseFsHudState.EXPANDED
        hudNonce += 1
    }

    LaunchedEffect(hudState, hudNonce, amoledBlack) {
        if (!amoledBlack) {
            hudState = MouseFsHudState.EXPANDED
            delay(3400L)
            showInitialHint = false
        } else {
            when (hudState) {
                MouseFsHudState.EXPANDED -> {
                    delay(4000L)
                    showInitialHint = false
                    hudState = MouseFsHudState.DIM_EXIT
                }
                MouseFsHudState.DIM_EXIT -> {
                    delay(10000L)
                    hudState = MouseFsHudState.HIDDEN
                }
                MouseFsHudState.HIDDEN -> Unit
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (amoledBlack) Color.Black else MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("control_fullscreen_container")
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            TrackpadSurface(
                isBluetoothHid = isBluetoothHid,
                sensitivity = sensitivity,
                naturalScroll = naturalScroll,
                dragLocked = dragLocked || longPressHeld,
                amoledBlack = amoledBlack,
                isEdgeToEdge = true,
                accelCurve = accelCurve,
                modifier = Modifier.fillMaxSize(),
                onTripleTap = {
                    showInitialHint = false
                    if (amoledBlack) {
                        hudState = if (hudState == MouseFsHudState.EXPANDED) {
                            MouseFsHudState.DIM_EXIT
                        } else {
                            MouseFsHudState.EXPANDED
                        }
                        hudNonce += 1
                    } else {
                        hudState = MouseFsHudState.EXPANDED
                    }
                },
                onHidMove = onHidMove,
                onHidClick = onHidClick,
                onPinchZoom = onPinchZoom,
                onSetHidButton = { bit, pressed ->
                    if (bit == BluetoothHidController.MOUSE_LEFT) longPressHeld = pressed
                    onSetHidButton(bit, pressed)
                },
                onAdbTap = onAdbTap,
                onAdbSwipe = onAdbSwipe
            )

            androidx.compose.animation.AnimatedVisibility(
                visible = hudState == MouseFsHudState.EXPANDED,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 16.dp, start = 12.dp, end = 176.dp)
            ) {
                FilterChip(
                    selected = localButtonLayout != TouchpadButtonLayout.NONE,
                    onClick = {
                        hudNonce += 1
                        val next = localButtonLayout.next()
                        localButtonLayout = next
                        onButtonLayoutChange(next)
                    },
                    label = {
                        Text(
                            text = if (localButtonLayout == TouchpadButtonLayout.NONE) "Clickpad" else localButtonLayout.label,
                            style = MonoTextStyle,
                            maxLines = 1
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("fs_touchpad_button_layout_chip")
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = showInitialHint,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp, start = 16.dp, end = 16.dp)
            ) {
                Text(
                    text = stringResource(R.string.trackpad_fs_hint),
                    style = MonoTextStyle,
                    color = if (amoledBlack) Color(0xFF8C8C8C) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            MouseFsCornerControls(
                hudState = hudState,
                amoledBlack = amoledBlack,
                landscapeLocked = landscapeLocked,
                exitTestTag = "fullscreen_exit_btn",
                onExpand = {
                    showInitialHint = false
                    hudState = MouseFsHudState.EXPANDED
                    hudNonce += 1
                },
                onToggleRotate = {
                    hudNonce += 1
                    onToggleRotate()
                },
                onToggleAmoled = {
                    hudNonce += 1
                    onToggleAmoled()
                },
                onExitFullScreen = onExitFullScreen
            )
        }

        if (buttonLayout != TouchpadButtonLayout.NONE) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HoldableLeftClickButton(
                    isBluetoothHid = isBluetoothHid,
                    dragLocked = dragLocked || longPressHeld,
                    isExternallyPressed = false,
                    isExternallyHeld = dragLocked || longPressHeld,
                    cornerRadiusDp = 24,
                    minHeightDp = 52,
                    testTagName = "fs_touchpad_left_btn",
                    onHeldChanged = { longPressHeld = it },
                    onUnlockDrag = { longPressHeld = false },
                    onHidClick = onHidClick,
                    onSetHidButton = onSetHidButton,
                    onAdbTap = onAdbTap,
                    modifier = Modifier.weight(1f)
                )
                if (buttonLayout == TouchpadButtonLayout.THREE) {
                    CompactMiddleClickButton(
                        enabled = isBluetoothHid,
                        minHeightDp = 52,
                        cornerRadiusDp = 24,
                        testTagName = "fs_touchpad_mid_btn",
                        onClick = { onHidClick(BluetoothHidController.MOUSE_MIDDLE) }
                    )
                }
                HoldableRightClickButton(
                    isBluetoothHid = isBluetoothHid,
                    cornerRadiusDp = 24,
                    minHeightDp = 52,
                    testTagName = "fs_touchpad_right_btn",
                    amoledBlack = amoledBlack,
                    onHidClick = onHidClick,
                    onSetHidButton = onSetHidButton,
                    onFallbackTap = onFallbackRightClick,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
internal fun FullScreenAirMousePad(
    volumeClickMode: VolumeKeyClickMode,
    isBluetoothHid: Boolean,
    leftHeld: Boolean,
    naturalScroll: Boolean = false,
    amoledBlack: Boolean = false,
    landscapeLocked: Boolean = false,
    onToggleRotate: () -> Unit = {},
    onToggleAmoled: () -> Unit = {},
    onRecenter: () -> Unit = {},
    onHidMove: (dx: Int, dy: Int, wheel: Int) -> Unit,
    onAdbSwipe: (Float, Float, Float, Float) -> Unit,
    onExitFullScreen: () -> Unit
) {
    val hostView = LocalView.current
    DisposableEffect(hostView) {
        val prevKeepOn = hostView.keepScreenOn
        hostView.keepScreenOn = true
        onDispose {
            hostView.keepScreenOn = prevKeepOn
        }
    }

    val latestIsHid by rememberUpdatedState(isBluetoothHid)
    val latestNaturalScroll by rememberUpdatedState(naturalScroll)
    val latestAmoled by rememberUpdatedState(amoledBlack)
    val latestOnRecenter by rememberUpdatedState(onRecenter)
    val latestOnHidMove by rememberUpdatedState(onHidMove)
    val latestOnAdbSwipe by rememberUpdatedState(onAdbSwipe)

    var hudState by remember { mutableStateOf(MouseFsHudState.EXPANDED) }
    var hudNonce by remember { mutableIntStateOf(0) }
    var showInitialHint by remember { mutableStateOf(true) }
    var tapStreak by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableStateOf(0L) }
    var lastTapPos by remember { mutableStateOf(Offset.Zero) }
    var recenteredNonce by remember { mutableIntStateOf(0) }
    var showRecentered by remember { mutableStateOf(false) }

    LaunchedEffect(recenteredNonce) {
        if (recenteredNonce > 0) {
            showRecentered = true
            delay(1300L)
            showRecentered = false
        }
    }

    LaunchedEffect(amoledBlack) {
        hudState = MouseFsHudState.EXPANDED
        hudNonce += 1
    }

    LaunchedEffect(hudState, hudNonce, amoledBlack) {
        if (!amoledBlack) {
            hudState = MouseFsHudState.EXPANDED
            delay(3400L)
            showInitialHint = false
        } else {
            when (hudState) {
                MouseFsHudState.EXPANDED -> {
                    delay(4000L)
                    showInitialHint = false
                    hudState = MouseFsHudState.DIM_EXIT
                }
                MouseFsHudState.DIM_EXIT -> {
                    delay(10000L)
                    hudState = MouseFsHudState.HIDDEN
                }
                MouseFsHudState.HIDDEN -> Unit
            }
        }
    }

    val volHint = when (volumeClickMode) {
        VolumeKeyClickMode.UP_LEFT_DOWN_RIGHT -> stringResource(R.string.airmouse_vol_up_left_down_right)
        VolumeKeyClickMode.UP_RIGHT_DOWN_LEFT -> stringResource(R.string.airmouse_vol_up_right_down_left)
        VolumeKeyClickMode.OFF -> stringResource(R.string.airmouse_vol_off)
    }
    val dotGridColor = MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (amoledBlack) Color.Black else MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    var prevPos = downPos
                    val downTime = android.os.SystemClock.uptimeMillis()
                    var maxTravel = 0f
                    var isDragging = false
                    var scrollAccum = 0f
                    var totalDy = 0f

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                            ?: break
                        val deltaY = change.position.y - prevPos.y
                        prevPos = change.position
                        val distFromDown = (change.position - downPos).getDistance()
                        if (distFromDown > maxTravel) maxTravel = distFromDown
                        if (maxTravel > 18f) isDragging = true

                        if (isDragging) {
                            change.consume()
                            totalDy += deltaY
                            if (latestIsHid) {
                                scrollAccum += deltaY
                                val rawSteps = (scrollAccum / 28f).toInt()
                                if (rawSteps != 0) {
                                    scrollAccum -= rawSteps * 28f
                                    val wheelSteps = if (latestNaturalScroll) -rawSteps else rawSteps
                                    latestOnHidMove(0, 0, wheelSteps.coerceIn(-6, 6))
                                }
                            }
                        }

                        if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                            val now = android.os.SystemClock.uptimeMillis()
                            if (!isDragging && maxTravel <= 18f && (now - downTime) <= 320L) {
                                val withinTime = lastTapMs > 0L && (now - lastTapMs) <= 420L
                                val withinDist = (downPos - lastTapPos).getDistance() <= 160f
                                if (withinTime && withinDist) {
                                    tapStreak += 1
                                } else {
                                    tapStreak = 1
                                }
                                lastTapMs = now
                                lastTapPos = downPos
                                if (tapStreak >= 3) {
                                    tapStreak = 0
                                    lastTapMs = 0L
                                    lastTapPos = Offset.Zero
                                    showInitialHint = false
                                    if (latestAmoled) {
                                        hudState = if (hudState == MouseFsHudState.EXPANDED) {
                                            MouseFsHudState.DIM_EXIT
                                        } else {
                                            MouseFsHudState.EXPANDED
                                        }
                                        hudNonce += 1
                                    } else {
                                        hudState = MouseFsHudState.EXPANDED
                                    }
                                } else if (tapStreak == 2) {
                                    latestOnRecenter()
                                    recenteredNonce += 1
                                }
                            } else if (isDragging && !latestIsHid && kotlin.math.abs(totalDy) > 36f) {
                                tapStreak = 0
                                lastTapMs = 0L
                                val dirDy = if (latestNaturalScroll) -totalDy else totalDy
                                val endY = (0.5f + (dirDy / size.height.coerceAtLeast(1)).coerceIn(-0.35f, 0.35f))
                                latestOnAdbSwipe(0.5f, 0.5f, 0.5f, endY)
                            }
                            break
                        }
                    }
                }
            }
            .testTag("air_mouse_fullscreen_container")
    ) {
        if (!amoledBlack) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 36.dp.toPx()
                val dotColor = dotGridColor.copy(alpha = 0.45f)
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

        AnimatedVisibility(
            visible = showRecentered && !leftHeld,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 72.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (amoledBlack) Color(0xFF1A1A1A) else MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
            ) {
                Text(
                    text = stringResource(R.string.control_recentered_badge),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (amoledBlack) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = leftHeld,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp, start = 16.dp, end = 16.dp)
        ) {
            Text(
                text = stringResource(R.string.airmouse_title_holding),
                style = MonoTextStyle,
                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.85f)
            )
        }

        AnimatedVisibility(
            visible = showInitialHint && !leftHeld,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp, start = 16.dp, end = 16.dp)
        ) {
            Text(
                text = stringResource(R.string.airmouse_fs_hint, volHint),
                style = MonoTextStyle,
                color = if (amoledBlack) Color(0xFF8C8C8C) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        MouseFsCornerControls(
            hudState = hudState,
            amoledBlack = amoledBlack,
            landscapeLocked = landscapeLocked,
            exitTestTag = "air_mouse_fs_exit_btn",
            onExpand = {
                showInitialHint = false
                hudState = MouseFsHudState.EXPANDED
                hudNonce += 1
            },
            onToggleRotate = {
                hudNonce += 1
                onToggleRotate()
            },
            onToggleAmoled = {
                hudNonce += 1
                onToggleAmoled()
            },
            onExitFullScreen = onExitFullScreen
        )
    }
}
