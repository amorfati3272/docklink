package com.example.ui.screens

import android.view.InputDevice
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import com.example.ui.components.TrackpadSurface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import com.example.ui.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.example.ui.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import com.example.ui.icons.automirrored.filled.VolumeDown
import com.example.ui.icons.automirrored.filled.VolumeOff
import com.example.ui.icons.automirrored.filled.VolumeUp
import com.example.ui.icons.filled.Bluetooth
import com.example.ui.icons.filled.BluetoothConnected
import com.example.ui.icons.filled.BluetoothSearching
import com.example.ui.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.filled.ContentCopy
import com.example.ui.icons.filled.ContentPaste
import com.example.ui.icons.filled.DarkMode
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Fullscreen
import com.example.ui.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import com.example.ui.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.example.ui.icons.filled.LinkOff
import com.example.ui.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import com.example.ui.icons.filled.OrientationSwitch
import com.example.ui.icons.filled.SkipNext
import com.example.ui.icons.filled.SkipPrevious
import com.example.ui.icons.filled.SportsEsports
import com.example.ui.icons.filled.Stop
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.SwapVert
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.Tv
import com.example.ui.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.BluetoothHidState
import com.example.core.hid.DsuServerStatus
import com.example.core.hid.HidControllerProfile
import com.example.core.hid.HidKeyMap
import com.example.core.model.AdbConnectionState
import com.example.core.model.CursorMode
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.InputSubset
import com.example.core.model.MediaMacroActionType
import com.example.core.model.MediaRemoteMacro
import com.example.core.model.SavedDeviceProfile
import com.example.core.model.StreamConfig
import com.example.core.model.StreamTelemetry
import com.example.core.moonlight.MoonlightControllerSpoof
import com.example.core.moonlight.MoonlightSessionState
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.wear.AirMouseSensorController
import com.example.data.DockSettings
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.data.VolumeKeyClickMode
import com.example.ui.components.FullScreenVirtualController
import com.example.ui.components.GamepadCustomizeDialog
import com.example.ui.components.MediaMacrosCustomizeDialog
import com.example.ui.components.RemoteKeyboardDeck
import com.example.ui.components.VirtualControllerPanel
import com.example.ui.components.rememberVirtualGamepadState
import com.example.ui.theme.MonoTextStyle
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
            amoledBlack -> Color(0xFF141414)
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

private enum class MouseFsHudState {
    EXPANDED,
    DIM_EXIT,
    HIDDEN
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.MouseFsCornerControls(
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

    // Invisible top-right corner tap hotspot to bring back Rotate, AMOLED, and Exit buttons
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
                tint = Color(0xFF474747)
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
            color = if (amoledBlack) Color(0xFF141414) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f),
            border = BorderStroke(
                1.dp,
                if (amoledBlack) Color(0xFF2E2E2E) else MaterialTheme.colorScheme.outlineVariant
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
                        tint = if (amoledBlack) Color(0xFFB5B5B5) else MaterialTheme.colorScheme.onSurface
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
    accelCurve: com.example.data.TrackpadAccelCurve = com.example.data.TrackpadAccelCurve.BALANCED,
    onAdbTap: (Float, Float) -> Unit,
    onAdbSwipe: (Float, Float, Float, Float) -> Unit
) {
    var hudState by remember { mutableStateOf(MouseFsHudState.EXPANDED) }
    var hudNonce by remember { mutableIntStateOf(0) }
    var showInitialHint by remember { mutableStateOf(true) }
    var longPressHeld by remember { mutableStateOf(false) }
    var buttonLayout by remember { mutableStateOf(com.example.ui.components.TouchpadButtonLayout.NONE) }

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
                    .padding(10.dp)
            ) {
                FilterChip(
                    selected = buttonLayout != com.example.ui.components.TouchpadButtonLayout.NONE,
                    onClick = {
                        hudNonce += 1
                        buttonLayout = buttonLayout.next()
                    },
                    label = {
                        Text(
                            text = if (buttonLayout == com.example.ui.components.TouchpadButtonLayout.NONE) "Clickpad" else buttonLayout.label,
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
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = stringResource(R.string.trackpad_fs_hint),
                    style = MonoTextStyle,
                    color = if (amoledBlack) Color(0xFF4A4A4A) else MaterialTheme.colorScheme.onSurfaceVariant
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

        if (buttonLayout != com.example.ui.components.TouchpadButtonLayout.NONE) {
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
                if (buttonLayout == com.example.ui.components.TouchpadButtonLayout.THREE) {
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
                    onFallbackTap = { onAdbTap(0.5f, 0.5f) },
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
                .padding(top = 20.dp)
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
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = stringResource(R.string.airmouse_title_holding),
                style = MonoTextStyle,
                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f)
            )
        }

        AnimatedVisibility(
            visible = showInitialHint && !leftHeld,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = stringResource(R.string.airmouse_fs_hint, volHint),
                style = MonoTextStyle,
                color = if (amoledBlack) Color(0xFF4A4A4A) else MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
internal fun MediaDpadButton(
    icon: ImageVector,
    contentDescription: String,
    tag: String,
    width: Dp,
    height: Dp,
    shape: Shape,
    label: String? = null,
    primary: Boolean = false,
    repeatable: Boolean = false,
    onClick: () -> Unit
) {
    val content: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center) {
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
    }

    if (repeatable) {
        RepeatableMediaSurface(
            onStep = onClick,
            shape = shape,
            containerColor = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
            pressedColor = MaterialTheme.colorScheme.primaryContainer,
            borderColor = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            borderWidth = if (primary) 2.dp else 1.5.dp,
            tonalElevation = if (primary) 4.dp else 2.dp,
            modifier = Modifier
                .width(width)
                .height(height)
                .testTag(tag),
            content = content
        )
    } else {
        Surface(
            onClick = onClick,
            shape = shape,
            color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                width = if (primary) 2.dp else 1.5.dp,
                color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            ),
            tonalElevation = if (primary) 4.dp else 2.dp,
            modifier = Modifier
                .width(width)
                .height(height)
                .testTag(tag),
            content = content
        )
    }
}

@Composable
internal fun RepeatableMediaSurface(
    onStep: () -> Unit,
    shape: Shape,
    containerColor: Color,
    pressedColor: Color,
    borderColor: Color,
    borderWidth: Dp = 1.dp,
    tonalElevation: Dp = 0.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestOnStep by rememberUpdatedState(onStep)
    var isPressed by remember { mutableStateOf(false) }
    var repeatJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            repeatJob?.cancel()
            repeatJob = null
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        label = "repeatable_media_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isPressed) pressedColor else containerColor,
        label = "repeatable_media_bg"
    )

    Surface(
        shape = shape,
        color = bgColor,
        border = BorderStroke(borderWidth, if (isPressed) MaterialTheme.colorScheme.primary else borderColor),
        tonalElevation = tonalElevation,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    latestOnStep()
                    repeatJob?.cancel()
                    repeatJob = scope.launch {
                        delay(360L)
                        while (true) {
                            latestOnStep()
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            delay(115L)
                        }
                    }
                    waitForUpOrCancellation()
                    repeatJob?.cancel()
                    repeatJob = null
                    isPressed = false
                }
            },
        content = content
    )
}

@Composable
internal fun FullScreenKeyboardStage(
    isBluetoothHid: Boolean,
    amoledBlack: Boolean,
    landscapeLocked: Boolean,
    onToggleRotate: () -> Unit,
    onToggleAmoled: () -> Unit,
    onExitFullScreen: () -> Unit,
    showModifiers: Boolean,
    onToggleShowModifiers: (Boolean) -> Unit,
    onSendText: (String) -> Unit,
    onSendKey: (hidUsage: Byte?, hidMods: Byte, adbKeyCode: Int?) -> Unit,
    mechanicalMode: Boolean = false,
    onMechanicalModeChange: (Boolean) -> Unit = {},
    mechSwitchSound: com.example.ui.components.MechSwitchSound? = null,
    onMechSwitchSoundChange: ((com.example.ui.components.MechSwitchSound) -> Unit)? = null,
    mechKeycapTheme: com.example.ui.components.MechKeycapTheme? = null,
    onMechKeycapThemeChange: ((com.example.ui.components.MechKeycapTheme) -> Unit)? = null,
    onRequestLandscape: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (amoledBlack) androidx.compose.ui.graphics.Color.Black else MaterialTheme.colorScheme.background)
            .testTag("control_fullscreen_container")
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = mechanicalMode,
                onClick = { onMechanicalModeChange(!mechanicalMode) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = {
                    Text(
                        text = if (mechanicalMode) "Mechanical" else "Live",
                        style = MonoTextStyle,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("fs_kbd_mode_swap_chip")
            )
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
                        else if (amoledBlack) androidx.compose.ui.graphics.Color.White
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
                    modifier = Modifier.testTag("fullscreen_exit_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Exit Full Screen",
                        tint = if (amoledBlack) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (mechanicalMode) {
                com.example.ui.components.MechanicalKeyboardDeck(
                    isBluetoothHid = isBluetoothHid,
                    onSendKey = onSendKey,
                    onSendText = onSendText,
                    onRequestLandscape = onRequestLandscape,
                    onSwitchToLive = { onMechanicalModeChange(false) },
                    switchSound = mechSwitchSound,
                    onSwitchSoundChange = onMechSwitchSoundChange,
                    keycapTheme = mechKeycapTheme,
                    onKeycapThemeChange = onMechKeycapThemeChange,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                RemoteKeyboardDeck(
                    isBluetoothHid = isBluetoothHid,
                    showModifiers = showModifiers,
                    onToggleShowModifiers = onToggleShowModifiers,
                    stageMode = true,
                    onSendText = onSendText,
                    onSendKey = onSendKey,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
internal fun ControlKeyboardPane(
    isBluetoothHid: Boolean,
    keyboardMechanicalMode: Boolean,
    keyboardT9Mode: Boolean,
    keyboardTuneExpanded: Boolean,
    mechSwitchSound: com.example.ui.components.MechSwitchSound,
    onSelectSound: (com.example.ui.components.MechSwitchSound) -> Unit,
    mechKeycapTheme: com.example.ui.components.MechKeycapTheme,
    onSelectTheme: (com.example.ui.components.MechKeycapTheme) -> Unit,
    showModifiers: Boolean,
    onToggleShowModifiers: (Boolean) -> Unit,
    onSendKey: (hidUsage: Byte?, hidMods: Byte, adbKeyCode: Int?) -> Unit,
    onSendText: (String) -> Unit,
    onRequestLandscape: () -> Unit,
    onSwitchToLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = keyboardMechanicalMode && keyboardTuneExpanded,
            enter = com.example.ui.components.DockMotion.panelEnter,
            exit = com.example.ui.components.DockMotion.panelExit
        ) {
            com.example.ui.components.MechanicalKeyboardTunePanel(
                switchSound = mechSwitchSound,
                onSelectSound = onSelectSound,
                keycapTheme = mechKeycapTheme,
                onSelectTheme = onSelectTheme,
                showModifiers = showModifiers,
                onToggleShowModifiers = onToggleShowModifiers
            )
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (keyboardMechanicalMode) {
                com.example.ui.components.MechanicalKeyboardDeck(
                    isBluetoothHid = isBluetoothHid,
                    onSendKey = onSendKey,
                    onSendText = onSendText,
                    onRequestLandscape = onRequestLandscape,
                    onSwitchToLive = onSwitchToLive,
                    initialT9Mode = keyboardT9Mode,
                    switchSound = mechSwitchSound,
                    onSwitchSoundChange = onSelectSound,
                    keycapTheme = mechKeycapTheme,
                    onKeycapThemeChange = onSelectTheme,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                RemoteKeyboardDeck(
                    isBluetoothHid = isBluetoothHid,
                    showModifiers = showModifiers,
                    onToggleShowModifiers = onToggleShowModifiers,
                    stageMode = true,
                    onSendText = onSendText,
                    onSendKey = onSendKey
                )
            }
        }
    }
}

@Composable
internal fun FullScreenMediaStage(
    transport: ControlTransport,
    activeRdMode: com.example.core.model.RemoteMode,
    settings: DockSettings,
    amoledBlack: Boolean,
    landscapeLocked: Boolean,
    onToggleRotate: () -> Unit,
    onToggleAmoled: () -> Unit,
    onExitFullScreen: () -> Unit,
    onHidConsumerKey: (Int) -> Unit,
    onDispatchRemoteDesktopInput: (com.example.core.model.RemoteMode, String) -> Unit,
    onAdbKey: (Int) -> Unit,
    onSendKeyWithStickyMods: (hidUsage: Byte, adbKeyCode: Int?) -> Unit,
    onExecuteMediaMacro: (MediaRemoteMacro, Boolean) -> Unit,
    onShowMediaMacrosDialog: () -> Unit,
    onShowMediaQuickKeyboard: () -> Unit,
    onHidKeyTap: (Byte, Byte) -> Unit = { _, _ -> },
    onHidMouseMove: (dx: Int, dy: Int, wheel: Int) -> Unit = { _, _, _ -> },
    onHidMouseClick: (Int) -> Unit = {},
    onSetHidMouseButton: (Int, Boolean) -> Unit = { _, _ -> },
    multimediaMode: Boolean = false,
    pointerSpeed: Float = 1.0f,
    onPointerSpeedChange: (Float) -> Unit = {},
    scrollSpeed: Float = 1.0f,
    onScrollSpeedChange: (Float) -> Unit = {},
    tuneExpanded: Boolean = false,
    onToggleTuneExpanded: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (amoledBlack) androidx.compose.ui.graphics.Color.Black else MaterialTheme.colorScheme.background)
            .testTag("control_fullscreen_container")
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (multimediaMode) "FULLSCREEN MULTIMEDIA" else "FULLSCREEN REMOTE",
                style = MonoTextStyle,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = if (amoledBlack) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (multimediaMode) {
                    IconButton(
                        onClick = onToggleTuneExpanded,
                        modifier = Modifier.testTag("fullscreen_media_tune_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Pointer and scroll tuning",
                            tint = if (tuneExpanded) MaterialTheme.colorScheme.primary
                            else if (amoledBlack) androidx.compose.ui.graphics.Color.White
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                IconButton(
                    onClick = onToggleRotate,
                    modifier = Modifier.testTag("fullscreen_rotate_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.OrientationSwitch,
                        contentDescription = "Rotate full screen",
                        tint = if (landscapeLocked) MaterialTheme.colorScheme.primary
                        else if (amoledBlack) androidx.compose.ui.graphics.Color.White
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
                    modifier = Modifier.testTag("fullscreen_exit_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Exit Full Screen",
                        tint = if (amoledBlack) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            ControlMediaPane(
                transport = transport,
                activeRdMode = activeRdMode,
                settings = settings,
                onHidConsumerKey = onHidConsumerKey,
                onDispatchRemoteDesktopInput = onDispatchRemoteDesktopInput,
                onAdbKey = onAdbKey,
                onSendKeyWithStickyMods = onSendKeyWithStickyMods,
                onExecuteMediaMacro = onExecuteMediaMacro,
                onShowMediaMacrosDialog = onShowMediaMacrosDialog,
                onShowMediaQuickKeyboard = onShowMediaQuickKeyboard,
                onHidKeyTap = onHidKeyTap,
                onHidMouseMove = onHidMouseMove,
                onHidMouseClick = onHidMouseClick,
                onSetHidMouseButton = onSetHidMouseButton,
                multimediaMode = multimediaMode,
                pointerSpeed = pointerSpeed,
                onPointerSpeedChange = onPointerSpeedChange,
                scrollSpeed = scrollSpeed,
                onScrollSpeedChange = onScrollSpeedChange,
                tuneExpanded = tuneExpanded,
                onToggleTuneExpanded = onToggleTuneExpanded
            )
        }
    }
}

