package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.hid.BluetoothHidController
import com.example.data.GamepadStyle
import com.example.ui.theme.MonoTextStyle

/**
 * Twin-Stick Shooter stage: oversized dual analog sticks + L2/L1/R1/R2 triggers,
 * optional L3/R3 stick click, and zero D-pad/face-button clutter.
 */
@Composable
internal fun TwinStickPadStage(
    gamepadState: VirtualGamepadControllerState,
    gamepadStyle: GamepadStyle,
    palette: GamepadStylePalette,
    safeScale: Float,
    freeSticksEnabled: Boolean,
    stickClickL3R3Enabled: Boolean,
    effectiveAnalogTriggers: Boolean,
    hapticsEnabled: Boolean,
    onPulseStickClick: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val surface = LocalControllerSurface.current
    val surfaceSpec = surface.spec()
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("twin_stick_stage_${surface.testTagSuffix}")
    ) {
        val isWide = surface.isLandscape || maxWidth >= maxHeight * 1.15f
        val maxStick = if (isWide) minOf(maxWidth * 0.4f, maxHeight - 76.dp) else minOf(maxWidth * 0.44f, maxHeight - 88.dp)
        val stickSize = (maxStick * safeScale.coerceAtMost(1.12f)).coerceIn(if (surface.isStreamMidPanel) 80.dp else 96.dp, 196.dp)
        val freeW = if (freeSticksEnabled) (stickSize + 24.dp).coerceAtMost(maxWidth * 0.46f) else stickSize
        val freeH = if (freeSticksEnabled) (stickSize + 24.dp).coerceAtMost(maxHeight - 64.dp) else stickSize

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = surfaceSpec.stagePaddingH, vertical = surfaceSpec.stagePaddingV),
            verticalArrangement = if (surface.isStreamOverlay) Arrangement.Bottom else Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SharedShoulderTriggerGroup(
                    isLeft = true,
                    gamepadState = gamepadState,
                    gamepadStyle = gamepadStyle,
                    effectiveAnalogTriggers = effectiveAnalogTriggers,
                    hapticsEnabled = hapticsEnabled,
                    triggerWeight = 1.4f,
                    bumperWeight = 0.85f,
                    testTagPrefix = "twinstick",
                    modifier = Modifier.weight(1f)
                )
                SharedShoulderTriggerGroup(
                    isLeft = false,
                    gamepadState = gamepadState,
                    gamepadStyle = gamepadStyle,
                    effectiveAnalogTriggers = effectiveAnalogTriggers,
                    hapticsEnabled = hapticsEnabled,
                    triggerWeight = 1.4f,
                    bumperWeight = 0.85f,
                    testTagPrefix = "twinstick",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (surface.isStreamOverlay) it.padding(top = 8.dp) else it.weight(1f) },
                horizontalArrangement = if (surface.isStreamOverlay) Arrangement.SpaceBetween else Arrangement.SpaceEvenly,
                verticalAlignment = if (surface.isStreamOverlay) Alignment.Bottom else Alignment.CenterVertically
            ) {
                AnalogStickPad(
                    label = "L",
                    accent = palette.leftAccent,
                    size = stickSize,
                    freeStick = freeSticksEnabled,
                    freeZoneWidth = freeW,
                    freeZoneHeight = freeH,
                    stickClickEnabled = stickClickL3R3Enabled,
                    stickClickLocked = gamepadState.l3StickyLocked,
                    hapticsEnabled = hapticsEnabled,
                    onStickClickTap = { onPulseStickClick(true) },
                    onStickClickDoubleTap = { gamepadState.toggleStickClickSticky(true) },
                    onAxisChanged = { nx, ny -> gamepadState.updateLeftStick(nx, ny) },
                    modifier = Modifier.testTag("twinstick_left")
                )
                AnalogStickPad(
                    label = "R",
                    accent = palette.rightAccent,
                    size = stickSize,
                    freeStick = freeSticksEnabled,
                    freeZoneWidth = freeW,
                    freeZoneHeight = freeH,
                    stickClickEnabled = stickClickL3R3Enabled,
                    stickClickLocked = gamepadState.r3StickyLocked,
                    hapticsEnabled = hapticsEnabled,
                    onStickClickTap = { onPulseStickClick(false) },
                    onStickClickDoubleTap = { gamepadState.toggleStickClickSticky(false) },
                    onAxisChanged = { nx, ny -> gamepadState.updateRightStick(nx, ny) },
                    modifier = Modifier.testTag("twinstick_right")
                )
            }
        }
    }
}

/**
 * Compact Game Boy / NES 2-button stage: D-pad + large A & B buttons only.
 */
@Composable
internal fun GameBoyPadStage(
    gamepadState: VirtualGamepadControllerState,
    gamepadStyle: GamepadStyle,
    palette: GamepadStylePalette,
    safeScale: Float,
    hapticsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val surface = LocalControllerSurface.current
    val surfaceSpec = surface.spec()
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("game_boy_stage_${surface.testTagSuffix}")
    ) {
        val isWide = surface.isLandscape || maxWidth >= maxHeight * 1.1f
        val dpadBtn = ((if (isWide) 62.dp else 58.dp) * safeScale).coerceIn(if (surface.isStreamMidPanel) 48.dp else 50.dp, 76.dp)
        val abHeight = ((if (isWide) 78.dp else 72.dp) * safeScale).coerceIn(if (surface.isStreamMidPanel) 52.dp else 58.dp, 96.dp)

        val abPair: @Composable (Modifier) -> Unit = { mod ->
            Row(
                modifier = mod,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Spacer(Modifier.height(22.dp))
                    HoldablePadButton(
                        label = gamepadStyle.bottomLabel,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_A) != 0,
                        accent = palette.rightAccent,
                        cornerRadiusDp = 36,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_A, 96, p) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(abHeight)
                            .testTag("gb_btn_b")
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    HoldablePadButton(
                        label = gamepadStyle.rightLabel,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_B) != 0,
                        accent = MaterialTheme.colorScheme.tertiary,
                        cornerRadiusDp = 36,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_B, 97, p) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(abHeight)
                            .testTag("gb_btn_a")
                    )
                    Spacer(Modifier.height(22.dp))
                }
            }
        }

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = surfaceSpec.stagePaddingH, vertical = surfaceSpec.stagePaddingV),
                horizontalArrangement = Arrangement.spacedBy(surfaceSpec.clusterGap),
                verticalAlignment = if (surface.isStreamOverlay) Alignment.Bottom else Alignment.CenterVertically
            ) {
                DpadCluster(
                    hat = gamepadState.hat,
                    onHatChanged = { nextHat -> gamepadState.updateHat(nextHat) },
                    buttonSize = dpadBtn,
                    hapticsEnabled = hapticsEnabled,
                    accent = palette.leftAccent,
                    armCornerDp = palette.dpadCornerDp
                )
                abPair(Modifier.weight(1f))
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DpadCluster(
                    hat = gamepadState.hat,
                    onHatChanged = { nextHat -> gamepadState.updateHat(nextHat) },
                    buttonSize = dpadBtn,
                    hapticsEnabled = hapticsEnabled,
                    accent = palette.leftAccent,
                    armCornerDp = palette.dpadCornerDp
                )
                abPair(Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * N64-style stage: single left analog stick, D-pad, Z trigger, L/R shoulders,
 * big A/B buttons & 4 C-buttons driving the right-stick cardinal axes.
 */
@Composable
internal fun N64PadStage(
    gamepadState: VirtualGamepadControllerState,
    gamepadStyle: GamepadStyle,
    palette: GamepadStylePalette,
    safeScale: Float,
    freeSticksEnabled: Boolean,
    hapticsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    var cUp by remember { mutableStateOf(false) }
    var cDown by remember { mutableStateOf(false) }
    var cLeft by remember { mutableStateOf(false) }
    var cRight by remember { mutableStateOf(false) }

    fun pushCStick(up: Boolean, down: Boolean, left: Boolean, right: Boolean) {
        cUp = up; cDown = down; cLeft = left; cRight = right
        val rx = (if (right) 1f else 0f) - (if (left) 1f else 0f)
        val ry = (if (down) 1f else 0f) - (if (up) 1f else 0f)
        gamepadState.updateRightStick(rx, ry)
    }

    val surface = LocalControllerSurface.current
    val surfaceSpec = surface.spec()
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("n64_stage_${surface.testTagSuffix}")
    ) {
        val isWide = surface.isLandscape || maxWidth >= 460.dp
        val stickSize = ((if (isWide) 114.dp else 104.dp) * safeScale).coerceIn(if (surface.isStreamMidPanel) 76.dp else 84.dp, 140.dp)
        val dpadBtn = ((if (isWide) 48.dp else 48.dp) * safeScale).coerceIn(48.dp, 58.dp)
        val cBtnH = 48.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = surfaceSpec.stagePaddingH, vertical = surfaceSpec.stagePaddingV),
            verticalArrangement = if (surface.isStreamOverlay) Arrangement.Bottom else Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HoldablePadButton(
                    label = "L",
                    pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L1) != 0,
                    accent = palette.leftAccent,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L1, 102, p) },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("n64_btn_l")
                )
                HoldablePadButton(
                    label = "Z",
                    pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L2) != 0,
                    accent = MaterialTheme.colorScheme.secondary,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L2, 104, p) },
                    modifier = Modifier.weight(1.2f).height(48.dp).testTag("n64_btn_z")
                )
                HoldablePadButton(
                    label = "R",
                    pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R1) != 0,
                    accent = palette.rightAccent,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R1, 103, p) },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("n64_btn_r")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnalogStickPad(
                        label = "S",
                        accent = palette.leftAccent,
                        size = stickSize,
                        freeStick = freeSticksEnabled,
                        freeZoneWidth = stickSize,
                        freeZoneHeight = stickSize,
                        stickClickEnabled = false,
                        stickClickLocked = false,
                        hapticsEnabled = hapticsEnabled,
                        onStickClickTap = {},
                        onStickClickDoubleTap = {},
                        onAxisChanged = { nx, ny -> gamepadState.updateLeftStick(nx, ny) },
                        modifier = Modifier.testTag("n64_stick")
                    )
                    if (!isWide) {
                        DpadCluster(
                            hat = gamepadState.hat,
                            onHatChanged = { nextHat -> gamepadState.updateHat(nextHat) },
                            buttonSize = dpadBtn,
                            hapticsEnabled = hapticsEnabled,
                            accent = palette.leftAccent,
                            armCornerDp = palette.dpadCornerDp
                        )
                    }
                }

                if (isWide) {
                    DpadCluster(
                        hat = gamepadState.hat,
                        onHatChanged = { nextHat -> gamepadState.updateHat(nextHat) },
                        buttonSize = dpadBtn,
                        hapticsEnabled = hapticsEnabled,
                        accent = palette.leftAccent,
                        armCornerDp = palette.dpadCornerDp
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // C-buttons (2x2 diamond-compact block mapping to Right Stick)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HoldablePadButton(
                            label = "C↑",
                            pressed = cUp,
                            accent = MaterialTheme.colorScheme.tertiary,
                            cornerRadiusDp = 24,
                            hapticsEnabled = hapticsEnabled,
                            onPressChanged = { p -> pushCStick(p, cDown, cLeft, cRight) },
                            modifier = Modifier.height(cBtnH).testTag("n64_c_up")
                        )
                        HoldablePadButton(
                            label = "C←",
                            pressed = cLeft,
                            accent = MaterialTheme.colorScheme.tertiary,
                            cornerRadiusDp = 24,
                            hapticsEnabled = hapticsEnabled,
                            onPressChanged = { p -> pushCStick(cUp, cDown, p, cRight) },
                            modifier = Modifier.height(cBtnH).testTag("n64_c_left")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HoldablePadButton(
                            label = "C↓",
                            pressed = cDown,
                            accent = MaterialTheme.colorScheme.tertiary,
                            cornerRadiusDp = 24,
                            hapticsEnabled = hapticsEnabled,
                            onPressChanged = { p -> pushCStick(cUp, p, cLeft, cRight) },
                            modifier = Modifier.height(cBtnH).testTag("n64_c_down")
                        )
                        HoldablePadButton(
                            label = "C→",
                            pressed = cRight,
                            accent = MaterialTheme.colorScheme.tertiary,
                            cornerRadiusDp = 24,
                            hapticsEnabled = hapticsEnabled,
                            onPressChanged = { p -> pushCStick(cUp, cDown, cLeft, p) },
                            modifier = Modifier.height(cBtnH).testTag("n64_c_right")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HoldablePadButton(
                            label = gamepadStyle.bottomLabel,
                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_A) != 0,
                            accent = palette.rightAccent,
                            cornerRadiusDp = 28,
                            hapticsEnabled = hapticsEnabled,
                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_A, 96, p) },
                            modifier = Modifier.height(58.dp).testTag("n64_btn_a")
                        )
                        HoldablePadButton(
                            label = gamepadStyle.rightLabel,
                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_B) != 0,
                            accent = palette.leftAccent,
                            cornerRadiusDp = 28,
                            hapticsEnabled = hapticsEnabled,
                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_B, 97, p) },
                            modifier = Modifier.height(58.dp).testTag("n64_btn_b")
                        )
                    }
                }
            }
        }
    }
}

/**
 * Leverless / Hitbox-style stage: discrete Left / Down / Right + thumb Jump (Up) buttons
 * on the left paired with an 8-button arcade action grid on the right.
 */
@Composable
internal fun LeverlessPadStage(
    gamepadState: VirtualGamepadControllerState,
    gamepadStyle: GamepadStyle,
    palette: GamepadStylePalette,
    safeScale: Float,
    hapticsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    var dLeft by remember { mutableStateOf(false) }
    var dDown by remember { mutableStateOf(false) }
    var dRight by remember { mutableStateOf(false) }
    var dUp by remember { mutableStateOf(false) }

    fun pushHat(up: Boolean, down: Boolean, left: Boolean, right: Boolean) {
        dUp = up; dDown = down; dLeft = left; dRight = right
        // Neutral SOCD cleaner (left+right cancel, up+down cancel)
        val effX = (if (right) 1 else 0) - (if (left) 1 else 0)
        val effY = (if (up) -1 else 0) + (if (down) 1 else 0)
        val hat = when {
            effY < 0 && effX < 0 -> BluetoothHidController.GAMEPAD_HAT_UP_LEFT
            effY < 0 && effX > 0 -> BluetoothHidController.GAMEPAD_HAT_UP_RIGHT
            effY < 0 -> BluetoothHidController.GAMEPAD_HAT_UP
            effY > 0 && effX < 0 -> BluetoothHidController.GAMEPAD_HAT_DOWN_LEFT
            effY > 0 && effX > 0 -> BluetoothHidController.GAMEPAD_HAT_DOWN_RIGHT
            effY > 0 -> BluetoothHidController.GAMEPAD_HAT_DOWN
            effX < 0 -> BluetoothHidController.GAMEPAD_HAT_LEFT
            effX > 0 -> BluetoothHidController.GAMEPAD_HAT_RIGHT
            else -> BluetoothHidController.GAMEPAD_HAT_CENTER
        }
        gamepadState.updateHat(hat)
    }

    val topActions = listOf(
        Triple(gamepadStyle.leftLabel, BluetoothHidController.GAMEPAD_BTN_X, 99),
        Triple(gamepadStyle.topLabel, BluetoothHidController.GAMEPAD_BTN_Y, 100),
        Triple(gamepadStyle.l1Label, BluetoothHidController.GAMEPAD_BTN_L1, 102),
        Triple(gamepadStyle.r1Label, BluetoothHidController.GAMEPAD_BTN_R1, 103)
    )
    val bottomActions = listOf(
        Triple(gamepadStyle.bottomLabel, BluetoothHidController.GAMEPAD_BTN_A, 96),
        Triple(gamepadStyle.rightLabel, BluetoothHidController.GAMEPAD_BTN_B, 97),
        Triple(gamepadStyle.l2Label, BluetoothHidController.GAMEPAD_BTN_L2, 104),
        Triple(gamepadStyle.r2Label, BluetoothHidController.GAMEPAD_BTN_R2, 105)
    )

    val surface = LocalControllerSurface.current
    val surfaceSpec = surface.spec()
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("leverless_stage_${surface.testTagSuffix}")
    ) {
        val isWide = surface.isLandscape || maxWidth >= 460.dp
        val btnH = ((if (isWide) 62.dp else 56.dp) * safeScale).coerceIn(if (surface.isStreamMidPanel) 48.dp else 50.dp, 76.dp)

        val dirCluster: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HoldablePadButton(
                        label = "←",
                        pressed = dLeft,
                        accent = palette.leftAccent,
                        cornerRadiusDp = 28,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> pushHat(dUp, dDown, p, dRight) },
                        modifier = Modifier.weight(1f).height(btnH).testTag("leverless_left")
                    )
                    HoldablePadButton(
                        label = "↓",
                        pressed = dDown,
                        accent = palette.leftAccent,
                        cornerRadiusDp = 28,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> pushHat(dUp, p, dLeft, dRight) },
                        modifier = Modifier.weight(1f).height(btnH).testTag("leverless_down")
                    )
                    HoldablePadButton(
                        label = "→",
                        pressed = dRight,
                        accent = palette.leftAccent,
                        cornerRadiusDp = 28,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> pushHat(dUp, dDown, dLeft, p) },
                        modifier = Modifier.weight(1f).height(btnH).testTag("leverless_right")
                    )
                }
                HoldablePadButton(
                    label = "↑ JUMP",
                    pressed = dUp,
                    accent = MaterialTheme.colorScheme.secondary,
                    cornerRadiusDp = 28,
                    hapticsEnabled = hapticsEnabled,
                    onPressChanged = { p -> pushHat(p, dDown, dLeft, dRight) },
                    modifier = Modifier.fillMaxWidth(0.66f).height(btnH).testTag("leverless_up")
                )
            }
        }

        val actionGrid: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(topActions, bottomActions).forEachIndexed { rIdx, rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEachIndexed { cIdx, (label, bit, key) ->
                            HoldablePadButton(
                                label = label,
                                pressed = (gamepadState.buttonsMask and bit) != 0,
                                accent = if (cIdx >= 2) MaterialTheme.colorScheme.tertiary else palette.rightAccent,
                                cornerRadiusDp = 28,
                                hapticsEnabled = hapticsEnabled,
                                onPressChanged = { p -> gamepadState.setButton(bit, key, p) },
                                modifier = Modifier.weight(1f).height(btnH).testTag("leverless_btn_${rIdx}_$cIdx")
                            )
                        }
                    }
                }
            }
        }

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = surfaceSpec.stagePaddingH, vertical = surfaceSpec.stagePaddingV),
                horizontalArrangement = Arrangement.spacedBy(surfaceSpec.clusterGap),
                verticalAlignment = if (surface.isStreamOverlay) Alignment.Bottom else Alignment.CenterVertically
            ) {
                dirCluster(Modifier.weight(0.95f))
                actionGrid(Modifier.weight(1.15f))
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                actionGrid(Modifier.fillMaxWidth())
                dirCluster(Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * Rhythm / Tap Deck stage powered by the Button Box Bluetooth HID report engine.
 * Supports 4 or 6 full-height multi-touch lane bars mapping directly to buttons 1..lanes.
 */
@Composable
internal fun TapDeckStage(
    lanes: Int,
    customLabels: Map<Int, String>,
    hapticsEnabled: Boolean,
    onSendButtonBoxReport: (Set<Int>) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeLanes = if (lanes >= 6) 6 else 4
    val haptic = LocalHapticFeedback.current
    val latestSend by rememberUpdatedState(onSendButtonBoxReport)
    val latestReset by rememberUpdatedState(onReset)
    var pressedSet by remember { mutableStateOf<Set<Int>>(emptySet()) }

    DisposableEffect(Unit) {
        onDispose { latestReset() }
    }

    val surface = LocalControllerSurface.current
    val surfaceSpec = surface.spec()
    val defaultLabels = if (safeLanes == 6) listOf("D", "F", "J", "K", "L", ":") else listOf("D", "F", "J", "K")
    val laneBg = surfaceIdleFill(MaterialTheme.colorScheme.surfaceContainer)
    val laneBorder = surfaceIdleBorder(MaterialTheme.colorScheme.outlineVariant)
    val laneActiveAlpha = surfaceActiveFillAlpha(0.28f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("tap_deck_${safeLanes}_stage_${surface.testTagSuffix}"),
        contentAlignment = if (surface.isStreamOverlay) Alignment.BottomCenter else Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .let { if (surface.isStreamOverlay) it.fillMaxHeight(0.38f) else it.fillMaxHeight() }
                .padding(horizontal = surfaceSpec.stagePaddingH, vertical = surfaceSpec.stagePaddingV)
                .pointerInput(safeLanes) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val next = mutableSetOf<Int>()
                            event.changes.forEach { change ->
                                if (change.pressed) {
                                    val idx = ((change.position.x / w) * safeLanes).toInt().coerceIn(0, safeLanes - 1) + 1
                                    next.add(idx)
                                    change.consume()
                                }
                            }
                            if (next != pressedSet) {
                                if (hapticsEnabled && next.size > pressedSet.size) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                pressedSet = next
                                latestSend(next)
                            }
                        }
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(if (surface.isStreamMidPanel) 6.dp else 8.dp)
        ) {
            for (lane in 1..safeLanes) {
                val active = lane in pressedSet
                val accent = if (lane % 2 == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                val label = customLabels[lane]?.takeIf { it.isNotBlank() } ?: defaultLabels[lane - 1]
                Surface(
                    shape = RoundedCornerShape(if (surface.isStreamMidPanel) 14.dp else 18.dp),
                    color = if (active) accent.copy(alpha = laneActiveAlpha) else laneBg,
                    border = BorderStroke(
                        width = if (active) 2.5.dp else 1.25.dp,
                        color = if (active) accent else laneBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("tap_deck_lane_$lane")
                ) {
                    Box(
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = if (surface.isStreamMidPanel || surface.isStreamOverlay) 10.dp else 24.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = label,
                                style = if (surface.isStreamMidPanel) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (active) accent else MaterialTheme.colorScheme.onSurface
                            )
                            if (surfaceSpec.showReadouts) {
                                Text(
                                    text = "BTN $lane",
                                    style = MonoTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
