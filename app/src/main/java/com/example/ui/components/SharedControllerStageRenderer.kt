package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.HidControllerProfile
import com.example.data.GamepadControlOffset
import com.example.data.GamepadGyroTarget
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Shared runtime state & derived layout flags used identically by both [VirtualControllerPanel]
 * (inline portrait/landscape panel) and [FullScreenVirtualController] (landscape/overlay stage).
 */
@Stable
internal class SharedGamepadRuntime(
    val safeScale: Float,
    val safeOpacity: Float,
    val isSpecialistStage: Boolean,
    val palette: GamepadStylePalette,
    val useAsymmetricLayout: Boolean,
    val showTouchpad: Boolean,
    val effectiveAnalogTriggers: Boolean,
    val hasGyro: Boolean,
    val pulseStickClick: (Boolean) -> Unit,
    val updateControlOffset: (String, GamepadControlOffset) -> Unit,
    dragGuideInitial: GamepadDragGuideState = GamepadDragGuideState()
) {
    var dragGuideState by mutableStateOf(dragGuideInitial)
}

@Composable
internal fun rememberSharedGamepadRuntime(
    gamepadState: VirtualGamepadControllerState,
    controlScale: Float,
    controlOpacity: Float,
    gamepadStyle: GamepadStyle,
    layoutMode: GamepadLayoutMode,
    touchpadVisibility: GamepadTouchpadVisibility,
    gyroEnabled: Boolean,
    gyroSensitivity: Float,
    gyroTarget: GamepadGyroTarget,
    analogTriggersEnabled: Boolean,
    hidProfile: HidControllerProfile,
    controlOffsets: Map<String, GamepadControlOffset>,
    editLayoutMode: Boolean,
    onControlOffsetsChange: (Map<String, GamepadControlOffset>) -> Unit,
    onUpdateAdvancedGyroAxes: (Int, Int) -> Unit
): SharedGamepadRuntime {
    val safeScale = controlScale.coerceIn(0.8f, 1.25f)
    val safeOpacity = controlOpacity.coerceIn(0.4f, 1.0f)
    val isSpecialistStage = hidProfile == HidControllerProfile.RACING_WHEEL ||
        hidProfile == HidControllerProfile.FLIGHT_STICK ||
        hidProfile == HidControllerProfile.MOTION_CONTROLLER ||
        hidProfile == HidControllerProfile.BUTTON_BOX
    val palette = rememberGamepadStylePalette(gamepadStyle)
    val useAsymmetricLayout = resolveAsymmetricLayout(gamepadStyle, layoutMode)
    val showTouchpad = resolveShowTouchpad(gamepadStyle, touchpadVisibility)
    val effectiveAnalogTriggers = analogTriggersEnabled && gamepadStyle != GamepadStyle.NINTENDO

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
    val updateControlOffset: (String, GamepadControlOffset) -> Unit = { id, next ->
        val mutable = controlOffsets.toMutableMap()
        if (next.xDp == 0f && next.yDp == 0f) {
            mutable.remove(id)
        } else {
            mutable[id] = next
        }
        onControlOffsetsChange(mutable)
    }

    val dragGuideResetKey = remember(editLayoutMode) { GamepadDragGuideState() }
    return remember(
        safeScale,
        safeOpacity,
        isSpecialistStage,
        palette,
        useAsymmetricLayout,
        showTouchpad,
        effectiveAnalogTriggers,
        hasGyro,
        pulseStickClick,
        controlOffsets,
        onControlOffsetsChange,
        dragGuideResetKey
    ) {
        SharedGamepadRuntime(
            safeScale = safeScale,
            safeOpacity = safeOpacity,
            isSpecialistStage = isSpecialistStage,
            palette = palette,
            useAsymmetricLayout = useAsymmetricLayout,
            showTouchpad = showTouchpad,
            effectiveAnalogTriggers = effectiveAnalogTriggers,
            hasGyro = hasGyro,
            pulseStickClick = pulseStickClick,
            updateControlOffset = updateControlOffset,
            dragGuideInitial = dragGuideResetKey
        )
    }
}

/**
 * Shared renderer for specialist HID profiles (Racing Wheel, Flight Stick, Motion Controller,
 * and Button Box) used by both inline and full-screen controller containers.
 */
@Composable
internal fun SharedSpecialistControllerStage(
    hidProfile: HidControllerProfile,
    isFullScreen: Boolean,
    hapticsEnabled: Boolean,
    showReadouts: Boolean,
    gyroSensitivity: Float,
    buttonBoxCount: Int,
    buttonBoxLabels: Map<Int, String>,
    tapDeckLanes: Int = 0,
    wheelThreePedal: Boolean = true,
    flightHotas: Boolean = true,
    onRenameButtonBoxLabel: (Int, String) -> Unit,
    onSendWheelReport: (Int, Int, Int, Int, Int, Int, Boolean) -> Unit,
    onSendFlightReport: (Int, Int, Int, Int, Int, Int, Boolean) -> Unit,
    onSendMotionReport: (Int, Int, Int, Int, Int, Int, Int, Int, Boolean) -> Unit,
    onSendButtonBoxReport: (Set<Int>) -> Unit,
    onResetSpecialized: () -> Unit,
    dsuServerRunning: Boolean = false,
    dsuPort: Int = 26760,
    onOpenTuneForUdp: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    when (hidProfile) {
        HidControllerProfile.RACING_WHEEL -> RacingWheelStage(
            isFullScreen = isFullScreen,
            hapticsEnabled = hapticsEnabled,
            showReadouts = showReadouts,
            threePedalShifter = wheelThreePedal,
            onSendWheelReport = onSendWheelReport,
            onReset = onResetSpecialized,
            modifier = modifier.fillMaxSize()
        )
        HidControllerProfile.FLIGHT_STICK -> FlightStickStage(
            isFullScreen = isFullScreen,
            hapticsEnabled = hapticsEnabled,
            showReadouts = showReadouts,
            hotasMode = flightHotas,
            onSendFlightReport = onSendFlightReport,
            onReset = onResetSpecialized,
            modifier = modifier.fillMaxSize()
        )
        HidControllerProfile.MOTION_CONTROLLER -> MotionControllerStage(
            isFullScreen = isFullScreen,
            hapticsEnabled = hapticsEnabled,
            sensitivity = gyroSensitivity,
            onSendMotionReport = onSendMotionReport,
            onReset = onResetSpecialized,
            dsuServerRunning = dsuServerRunning,
            dsuPort = dsuPort,
            onOpenTuneForUdp = onOpenTuneForUdp,
            modifier = modifier.fillMaxSize()
        )
        HidControllerProfile.BUTTON_BOX -> {
            if (tapDeckLanes == 4 || tapDeckLanes == 6) {
                TapDeckStage(
                    lanes = tapDeckLanes,
                    customLabels = buttonBoxLabels,
                    hapticsEnabled = hapticsEnabled,
                    onSendButtonBoxReport = onSendButtonBoxReport,
                    onReset = onResetSpecialized,
                    modifier = modifier.fillMaxSize()
                )
            } else {
                ButtonBoxStage(
                    totalButtons = buttonBoxCount,
                    customLabels = buttonBoxLabels,
                    hapticsEnabled = hapticsEnabled,
                    onRenameButton = onRenameButtonBoxLabel,
                    onSendButtonBoxReport = onSendButtonBoxReport,
                    onReset = onResetSpecialized,
                    modifier = modifier.fillMaxSize()
                )
            }
        }
        else -> Unit
    }
}

/**
 * Shared L2/L1 or R1/R2 shoulder-and-trigger cluster rendered identically across inline,
 * full-screen, and stream-overlay gamepads.
 */
@Composable
internal fun SharedShoulderTriggerGroup(
    isLeft: Boolean,
    gamepadState: VirtualGamepadControllerState,
    gamepadStyle: GamepadStyle,
    effectiveAnalogTriggers: Boolean,
    hapticsEnabled: Boolean,
    buttonHeight: Dp = 48.dp,
    visualHeight: Dp? = null,
    triggerWeight: Float = 1.35f,
    bumperWeight: Float = 0.85f,
    testTagPrefix: String = "gamepad",
    modifier: Modifier = Modifier
) {
    val accent = if (isLeft) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
    val triggerLabel = if (isLeft) gamepadStyle.l2Label else gamepadStyle.r2Label
    val bumperLabel = if (isLeft) gamepadStyle.l1Label else gamepadStyle.r1Label
    val triggerBit = if (isLeft) BluetoothHidController.GAMEPAD_BTN_L2 else BluetoothHidController.GAMEPAD_BTN_R2
    val bumperBit = if (isLeft) BluetoothHidController.GAMEPAD_BTN_L1 else BluetoothHidController.GAMEPAD_BTN_R1
    val triggerKey = if (isLeft) 104 else 105
    val bumperKey = if (isLeft) 102 else 103
    val triggerValue = if (isLeft) gamepadState.leftTrigger16 else gamepadState.rightTrigger16
    val triggerTag = "${testTagPrefix}_btn_${if (isLeft) "l2" else "r2"}"

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!isLeft) {
            HoldablePadButton(
                label = bumperLabel,
                pressed = (gamepadState.buttonsMask and bumperBit) != 0,
                accent = accent,
                hapticsEnabled = hapticsEnabled,
                onPressChanged = { p -> gamepadState.setButton(bumperBit, bumperKey, p) },
                visualHeight = visualHeight,
                modifier = Modifier
                    .weight(bumperWeight)
                    .height(buttonHeight)
            )
        }
        if (effectiveAnalogTriggers) {
            AnalogTriggerSlider(
                label = triggerLabel,
                value = triggerValue / 65535f,
                fillFromRight = isLeft,
                accent = accent,
                hapticsEnabled = hapticsEnabled,
                onValueChanged = { f -> gamepadState.setAnalogTrigger(isLeft = isLeft, fraction = f) },
                visualHeight = visualHeight,
                modifier = Modifier
                    .weight(triggerWeight)
                    .height(buttonHeight)
                    .testTag(triggerTag)
            )
        } else {
            HoldablePadButton(
                label = triggerLabel,
                pressed = (gamepadState.buttonsMask and triggerBit) != 0 || triggerValue > 0,
                accent = accent,
                isTrigger = true,
                hapticsEnabled = hapticsEnabled,
                onPressChanged = { p -> gamepadState.setButton(triggerBit, triggerKey, p) },
                visualHeight = visualHeight,
                modifier = Modifier
                    .weight(triggerWeight)
                    .height(buttonHeight)
                    .testTag(triggerTag)
            )
        }
        if (isLeft) {
            HoldablePadButton(
                label = bumperLabel,
                pressed = (gamepadState.buttonsMask and bumperBit) != 0,
                accent = accent,
                hapticsEnabled = hapticsEnabled,
                onPressChanged = { p -> gamepadState.setButton(bumperBit, bumperKey, p) },
                visualHeight = visualHeight,
                modifier = Modifier
                    .weight(bumperWeight)
                    .height(buttonHeight)
            )
        }
    }
}
