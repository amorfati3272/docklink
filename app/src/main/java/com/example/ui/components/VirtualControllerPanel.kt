package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Home
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.HidControllerProfile
import com.example.core.model.GamepadComboMacro
import com.example.data.GamepadControlIds
import com.example.data.GamepadControlOffset
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.ui.theme.MonoTextStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VirtualControllerPanel(
    gamepadState: VirtualGamepadControllerState,
    isBluetoothHid: Boolean,
    controlScale: Float = 1.0f,
    controlOpacity: Float = 1.0f,
    hapticsEnabled: Boolean = true,
    vibrationIntensity: Float = 0.75f,
    gamepadStyle: GamepadStyle = GamepadStyle.XBOX,
    layoutMode: GamepadLayoutMode = GamepadLayoutMode.AUTO,
    touchpadVisibility: GamepadTouchpadVisibility = GamepadTouchpadVisibility.AUTO,
    showL3R3: Boolean = true,
    gyroEnabled: Boolean = false,
    gyroSensitivity: Float = 1.6f,
    gyroTarget: GamepadGyroTarget = GamepadGyroTarget.RIGHT_STICK,
    analogTriggersEnabled: Boolean = false,
    freeSticksEnabled: Boolean = false,
    abxyHoldLockEnabled: Boolean = false,
    stickClickL3R3Enabled: Boolean = false,
    showReadouts: Boolean = true,
    controlOffsets: Map<String, GamepadControlOffset> = emptyMap(),
    editLayoutMode: Boolean = false,
    onEditLayoutModeChange: (Boolean) -> Unit = {},
    onControlOffsetsChange: (Map<String, GamepadControlOffset>) -> Unit = {},
    hidProfile: HidControllerProfile = HidControllerProfile.WINDOWS_DINPUT,
    buttonBoxCount: Int = 32,
    buttonBoxLabels: Map<Int, String> = emptyMap(),
    onRenameButtonBoxLabel: (Int, String) -> Unit = { _, _ -> },
    onSendWheelReport: (Int, Int, Int, Int, Int, Int, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onSendFlightReport: (Int, Int, Int, Int, Int, Int, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onSendMotionReport: (Int, Int, Int, Int, Int, Int, Int, Int, Boolean) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onSendButtonBoxReport: (Set<Int>) -> Unit = {},
    onUpdateAdvancedExtras: (Int, Int, Int) -> Unit = { _, _, _ -> },
    onUpdateAdvancedGyroAxes: (Int, Int) -> Unit = { _, _ -> },
    onResetSpecialized: () -> Unit = { gamepadState.resetAll() },
    onCycleStyle: () -> Unit = {},
    onToggleGyro: () -> Unit = {},
    onTouchpadMove: (dx: Int, dy: Int) -> Unit = { _, _ -> },
    onTouchpadClick: () -> Unit = {},
    macros: List<GamepadComboMacro> = emptyList(),
    onOpenCustomize: () -> Unit = {},
    onEnterFullScreenLandscape: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeScale = controlScale.coerceIn(0.8f, 1.25f)
    val safeOpacity = controlOpacity.coerceIn(0.4f, 1.0f)
    val isSpecialistStage = hidProfile == HidControllerProfile.RACING_WHEEL ||
        hidProfile == HidControllerProfile.FLIGHT_STICK ||
        hidProfile == HidControllerProfile.MOTION_CONTROLLER ||
        hidProfile == HidControllerProfile.BUTTON_BOX
    val stickClickScope = rememberCoroutineScope()
    val pulseStickClick: (Boolean) -> Unit = remember(gamepadState, stickClickScope) {
        { isLeft ->
            val wasLocked = if (isLeft) gamepadState.l3StickyLocked else gamepadState.r3StickyLocked
            if (wasLocked) {
                gamepadState.setStickClickTap(isLeft, true)
            } else {
                stickClickScope.launch {
                    gamepadState.setStickClickTap(isLeft, true)
                    delay(85L)
                    gamepadState.setStickClickTap(isLeft, false)
                }
            }
        }
    }
    val hasGyro = rememberGamepadGyroEffect(
        enabled = gyroEnabled && !isSpecialistStage,
        sensitivity = gyroSensitivity,
        gyroTarget = gyroTarget,
        gamepadState = gamepadState,
        onGyroAdvancedAxes = onUpdateAdvancedGyroAxes
    )
    val palette = rememberGamepadStylePalette(gamepadStyle)
    val useAsymmetricLayout = resolveAsymmetricLayout(gamepadStyle, layoutMode)
    val showTouchpad = resolveShowTouchpad(gamepadStyle, touchpadVisibility)
    val effectiveAnalogTriggers = analogTriggersEnabled && gamepadStyle != GamepadStyle.NINTENDO
    val stageCenterColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val stageEdgeColor = MaterialTheme.colorScheme.surfaceContainerLow
    val stageAccent = palette.stageBorderTint
    val dotGridColor = MaterialTheme.colorScheme.outlineVariant
    var dragGuideState by remember(editLayoutMode) { mutableStateOf(GamepadDragGuideState()) }
    val updateControlOffset: (String, GamepadControlOffset) -> Unit = { id, next ->
        val mutable = controlOffsets.toMutableMap()
        if (next.xDp == 0f && next.yDp == 0f) {
            mutable.remove(id)
        } else {
            mutable[id] = next
        }
        onControlOffsetsChange(mutable)
    }

    CompositionLocalProvider(
        LocalControllerVibrationIntensity provides vibrationIntensity.coerceIn(0.2f, 1.0f)
    ) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .alpha(safeOpacity)
                .testTag("virtual_controller_pinned_panel"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Pinned Top Toolbar (swaps to Edit Layout bar while repositioning)
            if (editLayoutMode && !isSpecialistStage) {
                GamepadEditToolbar(
                    hasOffsets = controlOffsets.isNotEmpty(),
                    onResetPositions = { onControlOffsetsChange(emptyMap()) },
                    onDone = {
                        dragGuideState = GamepadDragGuideState()
                        onEditLayoutModeChange(false)
                    }
                )
            } else Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSpecialistStage) {
                    Surface(
                        onClick = onOpenCustomize,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1.9f)
                            .heightIn(min = 48.dp)
                            .testTag("gamepad_profile_badge_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isBluetoothHid) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary)
                            )
                            Text(
                                text = if (hidProfile == HidControllerProfile.BUTTON_BOX) {
                                    "${hidProfile.title} ($buttonBoxCount)"
                                } else {
                                    hidProfile.title
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    val styleLabel = gamepadStyle.label
                    Surface(
                        onClick = onCycleStyle,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1.52f)
                            .heightIn(min = 48.dp)
                            .testTag("gamepad_style_toggle_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isBluetoothHid) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary)
                            )
                            Text(
                                text = styleLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = stringResource(R.string.gamepad_switch_style_cd),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    GyroToggleChip(
                        enabled = gyroEnabled,
                        available = hasGyro,
                        onToggle = onToggleGyro,
                        modifier = Modifier
                            .weight(0.88f)
                            .testTag("gamepad_gyro_toggle_chip")
                    )
                }
                Surface(
                    onClick = onOpenCustomize,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(0.78f)
                        .heightIn(min = 48.dp)
                        .testTag("gamepad_customize_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = stringResource(R.string.cd_customize_gamepad),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = stringResource(R.string.stream_tune_badge),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Button(
                    onClick = onEnterFullScreenLandscape,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(0.82f)
                        .heightIn(min = 48.dp)
                        .testTag("gamepad_fullscreen_landscape_button")
                ) {
                    Icon(Icons.Filled.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.gamepad_landscape_button),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 2. Center Focal Stage Surface
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = stageEdgeColor,
                border = BorderStroke(1.5.dp, stageAccent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.radialGradient(colors = listOf(stageCenterColor, stageEdgeColor)))
                ) {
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

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    down.consume()
                                    do {
                                        val event = awaitPointerEvent()
                                        event.changes.forEach { it.consume() }
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                    )

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        when (hidProfile) {
                            HidControllerProfile.RACING_WHEEL -> RacingWheelStage(
                                isFullScreen = false,
                                hapticsEnabled = hapticsEnabled,
                                showReadouts = showReadouts,
                                onSendWheelReport = onSendWheelReport,
                                onReset = onResetSpecialized,
                                modifier = Modifier.fillMaxSize()
                            )
                            HidControllerProfile.FLIGHT_STICK -> FlightStickStage(
                                isFullScreen = false,
                                hapticsEnabled = hapticsEnabled,
                                showReadouts = showReadouts,
                                onSendFlightReport = onSendFlightReport,
                                onReset = onResetSpecialized,
                                modifier = Modifier.fillMaxSize()
                            )
                            HidControllerProfile.MOTION_CONTROLLER -> MotionControllerStage(
                                isFullScreen = false,
                                hapticsEnabled = hapticsEnabled,
                                sensitivity = gyroSensitivity,
                                onSendMotionReport = onSendMotionReport,
                                onReset = onResetSpecialized,
                                modifier = Modifier.fillMaxSize()
                            )
                            HidControllerProfile.BUTTON_BOX -> ButtonBoxStage(
                                totalButtons = buttonBoxCount,
                                customLabels = buttonBoxLabels,
                                hapticsEnabled = hapticsEnabled,
                                onRenameButton = onRenameButtonBoxLabel,
                                onSendButtonBoxReport = onSendButtonBoxReport,
                                onReset = onResetSpecialized,
                                modifier = Modifier.fillMaxSize()
                            )
                            else -> {
                                val stageMaxWidth = maxWidth
                                val stageMaxHeight = maxHeight
                                val compactHeight = maxHeight < 460.dp || (showTouchpad && maxHeight < 520.dp)
                                val dpadSize = (48.dp * safeScale).coerceAtLeast(48.dp)
                                val abxySize = ((if (compactHeight) 48.dp else 50.dp) * safeScale).coerceAtLeast(48.dp)
                                val baseStick = when {
                                    showTouchpad && maxHeight < 460.dp -> 82.dp
                                    maxHeight < 360.dp -> 86.dp
                                    maxHeight < 440.dp -> 96.dp
                                    else -> 112.dp
                                }
                                val rawStickSize = (baseStick * safeScale).coerceIn(78.dp, 144.dp)
                                val stickSize = if (useAsymmetricLayout && showL3R3) {
                                    val maxSideBySideStick = (maxWidth - abxySize * 2.55f - 64.dp).coerceAtLeast(78.dp)
                                    rawStickSize.coerceAtMost(maxSideBySideStick)
                                } else {
                                    rawStickSize
                                }
                                val centerL3R3SideBySide = !useAsymmetricLayout && showL3R3 && stageMaxWidth >= stickSize * 2 + 114.dp
                                val portraitFreeZoneH = if (freeSticksEnabled) {
                                    val touchpadH = if (showTouchpad) (if (compactHeight) 44.dp else 56.dp) else 0.dp
                                    val macroH = if (macros.isNotEmpty()) 54.dp else 0.dp
                                    val readoutH = if (showReadouts) 32.dp else 0.dp
                                    val chromeH = 48.dp + touchpadH + macroH + readoutH + 28.dp
                                    val maxFreeH = if (useAsymmetricLayout) {
                                        ((maxHeight - chromeH) / 2f).coerceAtLeast(stickSize)
                                    } else {
                                        val clusterH = maxOf(dpadSize, abxySize) * 2.65f
                                        (maxHeight - chromeH - clusterH).coerceAtLeast(stickSize)
                                    }
                                    (stickSize + 28.dp).coerceAtMost(maxFreeH)
                                } else {
                                    stickSize
                                }
                                val portraitFreeZoneW = if (freeSticksEnabled) {
                                    val maxRowW = if (useAsymmetricLayout) {
                                        (stageMaxWidth - maxOf(abxySize, dpadSize) * 2.66f - (if (showL3R3) 60.dp else 8.dp) - 12.dp)
                                            .coerceAtLeast(stickSize)
                                    } else {
                                        val centerReserve = when {
                                            centerL3R3SideBySide -> 118.dp
                                            showL3R3 -> 64.dp
                                            else -> 16.dp
                                        }
                                        ((stageMaxWidth - centerReserve) / 2f).coerceAtLeast(stickSize)
                                    }
                                    (stickSize + 24.dp).coerceAtMost(maxRowW)
                                } else {
                                    stickSize
                                }

                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (effectiveAnalogTriggers) {
                                            AnalogTriggerSlider(
                                                label = gamepadStyle.l2Label,
                                                value = gamepadState.leftTrigger16 / 65535f,
                                                fillFromRight = true,
                                                accent = palette.leftAccent,
                                                hapticsEnabled = hapticsEnabled,
                                                onValueChanged = { f -> gamepadState.setAnalogTrigger(isLeft = true, fraction = f) },
                                                modifier = Modifier
                                                    .weight(1.55f)
                                                    .height(48.dp)
                                                    .testTag("gamepad_btn_l2")
                                            )
                                        } else {
                                            HoldablePadButton(
                                                label = gamepadStyle.l2Label,
                                                pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L2) != 0 || gamepadState.leftTrigger16 > 0,
                                                accent = palette.leftAccent,
                                                isTrigger = true,
                                                hapticsEnabled = hapticsEnabled,
                                                onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L2, 104, p) },
                                                modifier = Modifier
                                                    .weight(1.55f)
                                                    .height(48.dp)
                                                    .testTag("gamepad_btn_l2")
                                            )
                                        }
                                        HoldablePadButton(
                                            label = gamepadStyle.l1Label,
                                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L1) != 0,
                                            accent = palette.leftAccent,
                                            hapticsEnabled = hapticsEnabled,
                                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L1, 102, p) },
                                            modifier = Modifier
                                                .weight(0.75f)
                                                .height(48.dp)
                                                .testTag("gamepad_btn_l1")
                                        )
                                        HoldablePadButton(
                                            label = gamepadStyle.r1Label,
                                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R1) != 0,
                                            accent = palette.rightAccent,
                                            hapticsEnabled = hapticsEnabled,
                                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R1, 103, p) },
                                            modifier = Modifier
                                                .weight(0.75f)
                                                .height(48.dp)
                                                .testTag("gamepad_btn_r1")
                                        )
                                        if (effectiveAnalogTriggers) {
                                            AnalogTriggerSlider(
                                                label = gamepadStyle.r2Label,
                                                value = gamepadState.rightTrigger16 / 65535f,
                                                fillFromRight = false,
                                                accent = palette.rightAccent,
                                                hapticsEnabled = hapticsEnabled,
                                                onValueChanged = { f -> gamepadState.setAnalogTrigger(isLeft = false, fraction = f) },
                                                modifier = Modifier
                                                    .weight(1.55f)
                                                    .height(48.dp)
                                                    .testTag("gamepad_btn_r2")
                                            )
                                        } else {
                                            HoldablePadButton(
                                                label = gamepadStyle.r2Label,
                                                pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R2) != 0 || gamepadState.rightTrigger16 > 0,
                                                accent = palette.rightAccent,
                                                isTrigger = true,
                                                hapticsEnabled = hapticsEnabled,
                                                onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R2, 105, p) },
                                                modifier = Modifier
                                                    .weight(1.55f)
                                                    .height(48.dp)
                                                    .testTag("gamepad_btn_r2")
                                            )
                                        }
                                    }

                                    val safeMaxX = (stageMaxWidth.value * 0.24f).coerceIn(28f, 110f)
                                    val safeMaxY = (stageMaxHeight.value * 0.22f).coerceIn(24f, 96f)

                                    if (showTouchpad) {
                                        DualSenseTouchpadSurface(
                                            hapticsEnabled = hapticsEnabled,
                                            onMove = onTouchpadMove,
                                            onClick = onTouchpadClick,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp)
                                                .height(if (compactHeight) 44.dp else 56.dp)
                                                .editableControlSlot(
                                                    controlId = GamepadControlIds.TOUCHPAD,
                                                    editMode = editLayoutMode,
                                                    offset = controlOffsets[GamepadControlIds.TOUCHPAD] ?: GamepadControlOffset(),
                                                    maxOffsetXDp = safeMaxX * 0.6f,
                                                    maxOffsetYDp = safeMaxY,
                                                    onOffsetChange = updateControlOffset,
                                                    onDragGuideChange = { dragGuideState = it }
                                                )
                                                .testTag("dualsense_touchpad")
                                        )
                                    }

                                    if (useAsymmetricLayout) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                AnalogStickPad(
                                                    label = "L",
                                                    accent = palette.leftAccent,
                                                    size = stickSize,
                                                    freeStick = freeSticksEnabled,
                                                    freeZoneWidth = portraitFreeZoneW,
                                                    freeZoneHeight = portraitFreeZoneH,
                                                    stickClickEnabled = stickClickL3R3Enabled,
                                                    stickClickLocked = gamepadState.l3StickyLocked,
                                                    hapticsEnabled = hapticsEnabled,
                                                    onStickClickTap = { pulseStickClick(true) },
                                                    onStickClickDoubleTap = { gamepadState.toggleStickClickSticky(true) },
                                                    onAxisChanged = { nx, ny -> gamepadState.updateLeftStick(nx, ny) },
                                                    modifier = Modifier
                                                        .editableControlSlot(
                                                            controlId = GamepadControlIds.LEFT_STICK,
                                                            editMode = editLayoutMode,
                                                            offset = controlOffsets[GamepadControlIds.LEFT_STICK] ?: GamepadControlOffset(),
                                                            maxOffsetXDp = safeMaxX,
                                                            maxOffsetYDp = safeMaxY,
                                                            onOffsetChange = updateControlOffset,
                                                            onDragGuideChange = { dragGuideState = it }
                                                        )
                                                        .testTag("gamepad_left_stick")
                                                )
                                                if (showL3R3) {
                                                    HoldablePadButton(
                                                        label = "L3",
                                                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L3) != 0,
                                                        accent = palette.leftAccent,
                                                        hapticsEnabled = hapticsEnabled,
                                                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L3, 106, p) },
                                                        modifier = Modifier
                                                            .width(48.dp)
                                                            .height(48.dp)
                                                            .editableControlSlot(
                                                                controlId = GamepadControlIds.L3,
                                                                editMode = editLayoutMode,
                                                                offset = controlOffsets[GamepadControlIds.L3] ?: GamepadControlOffset(),
                                                                maxOffsetXDp = safeMaxX,
                                                                maxOffsetYDp = safeMaxY,
                                                                onOffsetChange = updateControlOffset,
                                                                onDragGuideChange = { dragGuideState = it }
                                                            )
                                                            .testTag("gamepad_btn_l3")
                                                    )
                                                }
                                            }
                                            AbxyCluster(
                                                buttonsMask = gamepadState.buttonsMask,
                                                onAbxyMaskChanged = { mask -> gamepadState.updateAbxyMask(mask) },
                                                buttonSize = abxySize,
                                                hapticsEnabled = hapticsEnabled,
                                                gamepadStyle = gamepadStyle,
                                                holdLockEnabled = abxyHoldLockEnabled,
                                                modifier = Modifier.editableControlSlot(
                                                    controlId = GamepadControlIds.ABXY,
                                                    editMode = editLayoutMode,
                                                    offset = controlOffsets[GamepadControlIds.ABXY] ?: GamepadControlOffset(),
                                                    maxOffsetXDp = safeMaxX,
                                                    maxOffsetYDp = safeMaxY,
                                                    onOffsetChange = updateControlOffset,
                                                    onDragGuideChange = { dragGuideState = it }
                                                )
                                            )
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            DpadCluster(
                                                hat = gamepadState.hat,
                                                onHatChanged = { nextHat -> gamepadState.updateHat(nextHat) },
                                                buttonSize = dpadSize,
                                                hapticsEnabled = hapticsEnabled,
                                                accent = palette.leftAccent,
                                                armCornerDp = palette.dpadCornerDp,
                                                modifier = Modifier.editableControlSlot(
                                                    controlId = GamepadControlIds.DPAD,
                                                    editMode = editLayoutMode,
                                                    offset = controlOffsets[GamepadControlIds.DPAD] ?: GamepadControlOffset(),
                                                    maxOffsetXDp = safeMaxX,
                                                    maxOffsetYDp = safeMaxY,
                                                    onOffsetChange = updateControlOffset,
                                                    onDragGuideChange = { dragGuideState = it }
                                                )
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (showL3R3) {
                                                    HoldablePadButton(
                                                        label = "R3",
                                                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R3) != 0,
                                                        accent = palette.rightAccent,
                                                        hapticsEnabled = hapticsEnabled,
                                                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R3, 107, p) },
                                                        modifier = Modifier
                                                            .width(48.dp)
                                                            .height(48.dp)
                                                            .editableControlSlot(
                                                                controlId = GamepadControlIds.R3,
                                                                editMode = editLayoutMode,
                                                                offset = controlOffsets[GamepadControlIds.R3] ?: GamepadControlOffset(),
                                                                maxOffsetXDp = safeMaxX,
                                                                maxOffsetYDp = safeMaxY,
                                                                onOffsetChange = updateControlOffset,
                                                                onDragGuideChange = { dragGuideState = it }
                                                            )
                                                            .testTag("gamepad_btn_r3")
                                                    )
                                                }
                                                AnalogStickPad(
                                                    label = "R",
                                                    accent = palette.rightAccent,
                                                    size = stickSize,
                                                    freeStick = freeSticksEnabled,
                                                    freeZoneWidth = portraitFreeZoneW,
                                                    freeZoneHeight = portraitFreeZoneH,
                                                    stickClickEnabled = stickClickL3R3Enabled,
                                                    stickClickLocked = gamepadState.r3StickyLocked,
                                                    hapticsEnabled = hapticsEnabled,
                                                    onStickClickTap = { pulseStickClick(false) },
                                                    onStickClickDoubleTap = { gamepadState.toggleStickClickSticky(false) },
                                                    onAxisChanged = { nx, ny -> gamepadState.updateRightStick(nx, ny) },
                                                    modifier = Modifier
                                                        .editableControlSlot(
                                                            controlId = GamepadControlIds.RIGHT_STICK,
                                                            editMode = editLayoutMode,
                                                            offset = controlOffsets[GamepadControlIds.RIGHT_STICK] ?: GamepadControlOffset(),
                                                            maxOffsetXDp = safeMaxX,
                                                            maxOffsetYDp = safeMaxY,
                                                            onOffsetChange = updateControlOffset,
                                                            onDragGuideChange = { dragGuideState = it }
                                                        )
                                                        .testTag("gamepad_right_stick")
                                                )
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            DpadCluster(
                                                hat = gamepadState.hat,
                                                onHatChanged = { nextHat -> gamepadState.updateHat(nextHat) },
                                                buttonSize = dpadSize,
                                                hapticsEnabled = hapticsEnabled,
                                                accent = palette.leftAccent,
                                                armCornerDp = palette.dpadCornerDp,
                                                modifier = Modifier.editableControlSlot(
                                                    controlId = GamepadControlIds.DPAD,
                                                    editMode = editLayoutMode,
                                                    offset = controlOffsets[GamepadControlIds.DPAD] ?: GamepadControlOffset(),
                                                    maxOffsetXDp = safeMaxX,
                                                    maxOffsetYDp = safeMaxY,
                                                    onOffsetChange = updateControlOffset,
                                                    onDragGuideChange = { dragGuideState = it }
                                                )
                                            )
                                            AbxyCluster(
                                                buttonsMask = gamepadState.buttonsMask,
                                                onAbxyMaskChanged = { mask -> gamepadState.updateAbxyMask(mask) },
                                                buttonSize = abxySize,
                                                hapticsEnabled = hapticsEnabled,
                                                gamepadStyle = gamepadStyle,
                                                holdLockEnabled = abxyHoldLockEnabled,
                                                modifier = Modifier.editableControlSlot(
                                                    controlId = GamepadControlIds.ABXY,
                                                    editMode = editLayoutMode,
                                                    offset = controlOffsets[GamepadControlIds.ABXY] ?: GamepadControlOffset(),
                                                    maxOffsetXDp = safeMaxX,
                                                    maxOffsetYDp = safeMaxY,
                                                    onOffsetChange = updateControlOffset,
                                                    onDragGuideChange = { dragGuideState = it }
                                                )
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AnalogStickPad(
                                                label = "L",
                                                accent = palette.leftAccent,
                                                size = stickSize,
                                                freeStick = freeSticksEnabled,
                                                freeZoneWidth = portraitFreeZoneW,
                                                freeZoneHeight = portraitFreeZoneH,
                                                stickClickEnabled = stickClickL3R3Enabled,
                                                stickClickLocked = gamepadState.l3StickyLocked,
                                                hapticsEnabled = hapticsEnabled,
                                                onStickClickTap = { pulseStickClick(true) },
                                                onStickClickDoubleTap = { gamepadState.toggleStickClickSticky(true) },
                                                onAxisChanged = { nx, ny -> gamepadState.updateLeftStick(nx, ny) },
                                                modifier = Modifier
                                                    .editableControlSlot(
                                                        controlId = GamepadControlIds.LEFT_STICK,
                                                        editMode = editLayoutMode,
                                                        offset = controlOffsets[GamepadControlIds.LEFT_STICK] ?: GamepadControlOffset(),
                                                        maxOffsetXDp = safeMaxX,
                                                        maxOffsetYDp = safeMaxY,
                                                        onOffsetChange = updateControlOffset,
                                                        onDragGuideChange = { dragGuideState = it }
                                                    )
                                                    .testTag("gamepad_left_stick")
                                            )
                                            if (showL3R3) {
                                                if (stageMaxWidth >= stickSize * 2 + 114.dp) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        HoldablePadButton(
                                                            label = "L3",
                                                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L3) != 0,
                                                            accent = palette.leftAccent,
                                                            hapticsEnabled = hapticsEnabled,
                                                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L3, 106, p) },
                                                            modifier = Modifier
                                                                .width(48.dp)
                                                                .height(48.dp)
                                                                .editableControlSlot(
                                                                    controlId = GamepadControlIds.L3,
                                                                    editMode = editLayoutMode,
                                                                    offset = controlOffsets[GamepadControlIds.L3] ?: GamepadControlOffset(),
                                                                    maxOffsetXDp = safeMaxX,
                                                                    maxOffsetYDp = safeMaxY,
                                                                    onOffsetChange = updateControlOffset,
                                                                    onDragGuideChange = { dragGuideState = it }
                                                                )
                                                                .testTag("gamepad_btn_l3")
                                                        )
                                                        HoldablePadButton(
                                                            label = "R3",
                                                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R3) != 0,
                                                            accent = palette.rightAccent,
                                                            hapticsEnabled = hapticsEnabled,
                                                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R3, 107, p) },
                                                            modifier = Modifier
                                                                .width(48.dp)
                                                                .height(48.dp)
                                                                .editableControlSlot(
                                                                    controlId = GamepadControlIds.R3,
                                                                    editMode = editLayoutMode,
                                                                    offset = controlOffsets[GamepadControlIds.R3] ?: GamepadControlOffset(),
                                                                    maxOffsetXDp = safeMaxX,
                                                                    maxOffsetYDp = safeMaxY,
                                                                    onOffsetChange = updateControlOffset,
                                                                    onDragGuideChange = { dragGuideState = it }
                                                                )
                                                                .testTag("gamepad_btn_r3")
                                                        )
                                                    }
                                                } else {
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        HoldablePadButton(
                                                            label = "L3",
                                                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L3) != 0,
                                                            accent = palette.leftAccent,
                                                            hapticsEnabled = hapticsEnabled,
                                                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L3, 106, p) },
                                                            modifier = Modifier
                                                                .width(48.dp)
                                                                .height(48.dp)
                                                                .editableControlSlot(
                                                                    controlId = GamepadControlIds.L3,
                                                                    editMode = editLayoutMode,
                                                                    offset = controlOffsets[GamepadControlIds.L3] ?: GamepadControlOffset(),
                                                                    maxOffsetXDp = safeMaxX,
                                                                    maxOffsetYDp = safeMaxY,
                                                                    onOffsetChange = updateControlOffset,
                                                                    onDragGuideChange = { dragGuideState = it }
                                                                )
                                                                .testTag("gamepad_btn_l3")
                                                        )
                                                        HoldablePadButton(
                                                            label = "R3",
                                                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R3) != 0,
                                                            accent = palette.rightAccent,
                                                            hapticsEnabled = hapticsEnabled,
                                                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R3, 107, p) },
                                                            modifier = Modifier
                                                                .width(48.dp)
                                                                .height(48.dp)
                                                                .editableControlSlot(
                                                                    controlId = GamepadControlIds.R3,
                                                                    editMode = editLayoutMode,
                                                                    offset = controlOffsets[GamepadControlIds.R3] ?: GamepadControlOffset(),
                                                                    maxOffsetXDp = safeMaxX,
                                                                    maxOffsetYDp = safeMaxY,
                                                                    onOffsetChange = updateControlOffset,
                                                                    onDragGuideChange = { dragGuideState = it }
                                                                )
                                                                .testTag("gamepad_btn_r3")
                                                        )
                                                    }
                                                }
                                            }
                                            AnalogStickPad(
                                                label = "R",
                                                accent = palette.rightAccent,
                                                size = stickSize,
                                                freeStick = freeSticksEnabled,
                                                freeZoneWidth = portraitFreeZoneW,
                                                freeZoneHeight = portraitFreeZoneH,
                                                stickClickEnabled = stickClickL3R3Enabled,
                                                stickClickLocked = gamepadState.r3StickyLocked,
                                                hapticsEnabled = hapticsEnabled,
                                                onStickClickTap = { pulseStickClick(false) },
                                                onStickClickDoubleTap = { gamepadState.toggleStickClickSticky(false) },
                                                onAxisChanged = { nx, ny -> gamepadState.updateRightStick(nx, ny) },
                                                modifier = Modifier
                                                    .editableControlSlot(
                                                        controlId = GamepadControlIds.RIGHT_STICK,
                                                        editMode = editLayoutMode,
                                                        offset = controlOffsets[GamepadControlIds.RIGHT_STICK] ?: GamepadControlOffset(),
                                                        maxOffsetXDp = safeMaxX,
                                                        maxOffsetYDp = safeMaxY,
                                                        onOffsetChange = updateControlOffset,
                                                        onDragGuideChange = { dragGuideState = it }
                                                    )
                                                    .testTag("gamepad_right_stick")
                                            )
                                        }
                                    }

                                    if (hidProfile == HidControllerProfile.ADVANCED_GAMEPAD) {
                                        AdvancedGamepadExtrasStrip(
                                            hapticsEnabled = hapticsEnabled,
                                            resetNonce = gamepadState.resetNonce,
                                            onUpdateAdvancedExtras = onUpdateAdvancedExtras
                                        )
                                    }
                                    if (macros.isNotEmpty()) {
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            macros.forEach { macro ->
                                                val active = (gamepadState.buttonsMask and macro.buttonMask) == macro.buttonMask
                                                HoldablePadButton(
                                                    label = macro.label,
                                                    pressed = active,
                                                    accent = MaterialTheme.colorScheme.tertiary,
                                                    hapticsEnabled = hapticsEnabled,
                                                    turbo = macro.turbo,
                                                    onPressChanged = { p ->
                                                        gamepadState.setMacroMask(macro.buttonMask, macro.adbKeyCodes, p)
                                                    },
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .width(if (macro.turbo) 96.dp else 88.dp)
                                                        .testTag("gamepad_macro_${macro.id}")
                                                )
                                            }
                                        }
                                    }
                                    if (showReadouts) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                            shape = MaterialTheme.shapes.small,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("gamepad_live_readout")
                                        ) {
                                            Text(
                                                text = "L(${gamepadState.leftX},${gamepadState.leftY}) • R(${gamepadState.rightX},${gamepadState.rightY}) • HAT:${hatLabel(gamepadState.hat)} • MASK:0x${gamepadState.buttonsMask.toString(16).uppercase()}",
                                                style = MonoTextStyle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (editLayoutMode && !isSpecialistStage) {
                        GamepadSnapGuidesOverlay(
                            guideState = dragGuideState,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // 3. Pinned Bottom System Pill Row
            if (!isSpecialistStage) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HoldablePadButton(
                        label = gamepadStyle.selectLabel,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_SELECT) != 0,
                        accent = MaterialTheme.colorScheme.primary,
                        cornerRadiusDp = 26,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, p) },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("gamepad_btn_select")
                    )
                    HoldablePadButton(
                        label = "HOME",
                        icon = Icons.Filled.Home,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_HOME) != 0,
                        accent = MaterialTheme.colorScheme.secondary,
                        cornerRadiusDp = 26,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_HOME, 3, p) },
                        modifier = Modifier
                            .width(64.dp)
                            .height(52.dp)
                            .testTag("gamepad_btn_home")
                    )
                    HoldablePadButton(
                        label = gamepadStyle.startLabel,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_START) != 0,
                        accent = MaterialTheme.colorScheme.primary,
                        cornerRadiusDp = 26,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_START, 108, p) },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("gamepad_btn_start")
                    )
                }
            }
        }
    }
}
