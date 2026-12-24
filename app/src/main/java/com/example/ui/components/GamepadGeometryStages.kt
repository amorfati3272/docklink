package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.hid.BluetoothHidController
import com.example.data.GamepadControlIds
import com.example.data.GamepadControlOffset
import com.example.data.GamepadStyle

private data class ArcadeGridButton(
    val label: String,
    val hidBit: Int,
    val adbKey: Int,
    val isAccentSecondary: Boolean = false
)

/**
 * Retro SNES-style stage: oversized D-pad + 4 face buttons + L/R shoulders.
 * Analog sticks, L3/R3, and touchpad are intentionally omitted.
 */
@Composable
internal fun RetroPadStage(
    gamepadState: VirtualGamepadControllerState,
    gamepadStyle: GamepadStyle,
    palette: GamepadStylePalette,
    safeScale: Float,
    hapticsEnabled: Boolean,
    abxyHoldLockEnabled: Boolean,
    includeShoulders: Boolean = true,
    controlOffsets: Map<String, GamepadControlOffset> = emptyMap(),
    editLayoutMode: Boolean = false,
    onOffsetChange: (String, GamepadControlOffset) -> Unit = { _, _ -> },
    onDragGuideChange: (GamepadDragGuideState) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val surface = LocalControllerSurface.current
    val surfaceSpec = surface.spec()
    BoxWithConstraints(modifier = modifier.fillMaxSize().testTag("retro_stage_${surface.testTagSuffix}")) {
        val isWide = surface.isLandscape || maxWidth >= maxHeight * 1.15f
        val dpadBtn = ((if (isWide) 60.dp else 54.dp) * safeScale).coerceIn(48.dp, 72.dp)
        val faceBtn = ((if (isWide) 62.dp else 56.dp) * safeScale).coerceIn(48.dp, 74.dp)
        val safeMaxX = (maxWidth.value * 0.18f).coerceIn(24f, 96f)
        val safeMaxY = (maxHeight.value * 0.2f).coerceIn(20f, 84f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = surfaceSpec.stagePaddingH, vertical = surfaceSpec.stagePaddingV),
            verticalArrangement = if (surface.isStreamOverlay) Arrangement.Bottom else Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (includeShoulders) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HoldablePadButton(
                        label = gamepadStyle.l1Label,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L1) != 0,
                        accent = palette.leftAccent,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L1, 102, p) },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("retro_btn_l1")
                    )
                    HoldablePadButton(
                        label = gamepadStyle.r1Label,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R1) != 0,
                        accent = palette.rightAccent,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R1, 103, p) },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("retro_btn_r1")
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (surface.isStreamOverlay) it.padding(top = 8.dp) else it.weight(1f) },
                horizontalArrangement = if (surface.isStreamOverlay) Arrangement.SpaceBetween else Arrangement.SpaceEvenly,
                verticalAlignment = if (surface.isStreamOverlay) Alignment.Bottom else Alignment.CenterVertically
            ) {
                DpadCluster(
                    hat = gamepadState.hat,
                    onHatChanged = { nextHat -> gamepadState.updateHat(nextHat) },
                    buttonSize = dpadBtn,
                    hapticsEnabled = hapticsEnabled,
                    accent = palette.leftAccent,
                    armCornerDp = palette.dpadCornerDp,
                    modifier = Modifier.editableControlSlot(
                        controlId = GamepadControlIds.DPAD,
                        editMode = editLayoutMode,
                        offset = controlOffsets[GamepadControlIds.DPAD] ?: GamepadControlOffset(),
                        maxOffsetXDp = safeMaxX,
                        maxOffsetYDp = safeMaxY,
                        onOffsetChange = onOffsetChange,
                        onDragGuideChange = onDragGuideChange
                    )
                )
                AbxyCluster(
                    buttonsMask = gamepadState.buttonsMask,
                    onAbxyMaskChanged = { mask -> gamepadState.updateAbxyMask(mask) },
                    buttonSize = faceBtn,
                    hapticsEnabled = hapticsEnabled,
                    gamepadStyle = gamepadStyle,
                    holdLockEnabled = abxyHoldLockEnabled,
                    modifier = Modifier.editableControlSlot(
                        controlId = GamepadControlIds.ABXY,
                        editMode = editLayoutMode,
                        offset = controlOffsets[GamepadControlIds.ABXY] ?: GamepadControlOffset(),
                        maxOffsetXDp = safeMaxX,
                        maxOffsetYDp = safeMaxY,
                        onOffsetChange = onOffsetChange,
                        onDragGuideChange = onDragGuideChange
                    )
                )
            }
        }
    }
}

/**
 * True fight-pad / arcade cabinet stage: large D-pad + real 2×3 (6-button) or 2×4 (8-button) grid.
 * Analog sticks, L3/R3, shoulders, and touchpad are intentionally omitted.
 */
@Composable
internal fun ArcadePadStage(
    buttonCount: Int,
    gamepadState: VirtualGamepadControllerState,
    gamepadStyle: GamepadStyle,
    palette: GamepadStylePalette,
    safeScale: Float,
    hapticsEnabled: Boolean,
    controlOffsets: Map<String, GamepadControlOffset> = emptyMap(),
    editLayoutMode: Boolean = false,
    onOffsetChange: (String, GamepadControlOffset) -> Unit = { _, _ -> },
    onDragGuideChange: (GamepadDragGuideState) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isEightButton = buttonCount >= 8
    val topRow = if (isEightButton) {
        listOf(
            ArcadeGridButton(gamepadStyle.leftLabel, BluetoothHidController.GAMEPAD_BTN_X, 99),
            ArcadeGridButton(gamepadStyle.topLabel, BluetoothHidController.GAMEPAD_BTN_Y, 100),
            ArcadeGridButton(gamepadStyle.l1Label, BluetoothHidController.GAMEPAD_BTN_L1, 102, true),
            ArcadeGridButton(gamepadStyle.r1Label, BluetoothHidController.GAMEPAD_BTN_R1, 103, true)
        )
    } else {
        listOf(
            ArcadeGridButton(gamepadStyle.leftLabel, BluetoothHidController.GAMEPAD_BTN_X, 99),
            ArcadeGridButton(gamepadStyle.topLabel, BluetoothHidController.GAMEPAD_BTN_Y, 100),
            ArcadeGridButton(gamepadStyle.r1Label, BluetoothHidController.GAMEPAD_BTN_R1, 103, true)
        )
    }
    val bottomRow = if (isEightButton) {
        listOf(
            ArcadeGridButton(gamepadStyle.bottomLabel, BluetoothHidController.GAMEPAD_BTN_A, 96),
            ArcadeGridButton(gamepadStyle.rightLabel, BluetoothHidController.GAMEPAD_BTN_B, 97),
            ArcadeGridButton(gamepadStyle.l2Label, BluetoothHidController.GAMEPAD_BTN_L2, 104, true),
            ArcadeGridButton(gamepadStyle.r2Label, BluetoothHidController.GAMEPAD_BTN_R2, 105, true)
        )
    } else {
        listOf(
            ArcadeGridButton(gamepadStyle.bottomLabel, BluetoothHidController.GAMEPAD_BTN_A, 96),
            ArcadeGridButton(gamepadStyle.rightLabel, BluetoothHidController.GAMEPAD_BTN_B, 97),
            ArcadeGridButton(gamepadStyle.r2Label, BluetoothHidController.GAMEPAD_BTN_R2, 105, true)
        )
    }

    val surface = LocalControllerSurface.current
    val surfaceSpec = surface.spec()
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("${if (isEightButton) "arcade_8" else "arcade_6"}_stage_${surface.testTagSuffix}")
    ) {
        val isWide = surface.isLandscape || maxWidth >= 460.dp
        val dpadBtn = ((if (isWide) 58.dp else 54.dp) * safeScale).coerceIn(48.dp, 72.dp)
        val arcadeBtnH = ((if (isWide) 68.dp else 62.dp) * safeScale).coerceIn(if (surface.isStreamMidPanel) 48.dp else 52.dp, 86.dp)
        val safeMaxX = (maxWidth.value * 0.16f).coerceIn(20f, 84f)
        val safeMaxY = (maxHeight.value * 0.18f).coerceIn(20f, 76f)

        val buttonGrid: @Composable (Modifier) -> Unit = { gridModifier ->
            Column(
                modifier = gridModifier.editableControlSlot(
                    controlId = GamepadControlIds.ABXY,
                    editMode = editLayoutMode,
                    offset = controlOffsets[GamepadControlIds.ABXY] ?: GamepadControlOffset(),
                    maxOffsetXDp = safeMaxX,
                    maxOffsetYDp = safeMaxY,
                    onOffsetChange = onOffsetChange,
                    onDragGuideChange = onDragGuideChange
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                listOf(topRow, bottomRow).forEachIndexed { rowIdx, rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rowItems.forEach { btn ->
                            HoldablePadButton(
                                label = btn.label,
                                pressed = (gamepadState.buttonsMask and btn.hidBit) != 0,
                                accent = if (btn.isAccentSecondary) MaterialTheme.colorScheme.tertiary else palette.rightAccent,
                                cornerRadiusDp = 28,
                                hapticsEnabled = hapticsEnabled,
                                onPressChanged = { p -> gamepadState.setButton(btn.hidBit, btn.adbKey, p) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(arcadeBtnH)
                                    .testTag("arcade_btn_${rowIdx}_${btn.adbKey}")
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
                DpadCluster(
                    hat = gamepadState.hat,
                    onHatChanged = { nextHat -> gamepadState.updateHat(nextHat) },
                    buttonSize = dpadBtn,
                    hapticsEnabled = hapticsEnabled,
                    accent = palette.leftAccent,
                    armCornerDp = palette.dpadCornerDp,
                    modifier = Modifier.editableControlSlot(
                        controlId = GamepadControlIds.DPAD,
                        editMode = editLayoutMode,
                        offset = controlOffsets[GamepadControlIds.DPAD] ?: GamepadControlOffset(),
                        maxOffsetXDp = safeMaxX,
                        maxOffsetYDp = safeMaxY,
                        onOffsetChange = onOffsetChange,
                        onDragGuideChange = onDragGuideChange
                    )
                )
                buttonGrid(Modifier.weight(1f))
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DpadCluster(
                    hat = gamepadState.hat,
                    onHatChanged = { nextHat -> gamepadState.updateHat(nextHat) },
                    buttonSize = dpadBtn,
                    hapticsEnabled = hapticsEnabled,
                    accent = palette.leftAccent,
                    armCornerDp = palette.dpadCornerDp,
                    modifier = Modifier.editableControlSlot(
                        controlId = GamepadControlIds.DPAD,
                        editMode = editLayoutMode,
                        offset = controlOffsets[GamepadControlIds.DPAD] ?: GamepadControlOffset(),
                        maxOffsetXDp = safeMaxX,
                        maxOffsetYDp = safeMaxY,
                        onOffsetChange = onOffsetChange,
                        onDragGuideChange = onDragGuideChange
                    )
                )
                buttonGrid(Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * One-handed high-visibility accessibility stage: oversized D-pad, large 2×2 face buttons,
 * and quick L1/R1 bumpers reachable with one thumb.
 */
@Composable
internal fun AccessibilityPadStage(
    gamepadState: VirtualGamepadControllerState,
    gamepadStyle: GamepadStyle,
    palette: GamepadStylePalette,
    safeScale: Float,
    hapticsEnabled: Boolean,
    leftHanded: Boolean = false,
    controlOffsets: Map<String, GamepadControlOffset> = emptyMap(),
    editLayoutMode: Boolean = false,
    onOffsetChange: (String, GamepadControlOffset) -> Unit = { _, _ -> },
    onDragGuideChange: (GamepadDragGuideState) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val surface = LocalControllerSurface.current
    val surfaceSpec = surface.spec()
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("accessibility_one_hand_stage_${surface.testTagSuffix}")
    ) {
        val isWide = surface.isLandscape || maxWidth >= 460.dp
        val dpadBtn = (56.dp * safeScale).coerceIn(if (surface.isStreamMidPanel) 48.dp else 50.dp, 68.dp)
        val bigBtnH = (58.dp * safeScale).coerceIn(if (surface.isStreamMidPanel) 48.dp else 52.dp, 72.dp)
        val safeMaxX = (maxWidth.value * 0.14f).coerceIn(20f, 72f)
        val safeMaxY = (maxHeight.value * 0.14f).coerceIn(16f, 64f)

        val faceGrid: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod.editableControlSlot(
                    controlId = GamepadControlIds.ABXY,
                    editMode = editLayoutMode,
                    offset = controlOffsets[GamepadControlIds.ABXY] ?: GamepadControlOffset(),
                    maxOffsetXDp = safeMaxX,
                    maxOffsetYDp = safeMaxY,
                    onOffsetChange = onOffsetChange,
                    onDragGuideChange = onDragGuideChange
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HoldablePadButton(
                        label = gamepadStyle.leftLabel,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_X) != 0,
                        accent = palette.rightAccent,
                        cornerRadiusDp = 16,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_X, 99, p) },
                        modifier = Modifier
                            .weight(1f)
                            .height(bigBtnH)
                            .testTag("accessibility_btn_x")
                    )
                    HoldablePadButton(
                        label = gamepadStyle.topLabel,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_Y) != 0,
                        accent = palette.rightAccent,
                        cornerRadiusDp = 16,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_Y, 100, p) },
                        modifier = Modifier
                            .weight(1f)
                            .height(bigBtnH)
                            .testTag("accessibility_btn_y")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HoldablePadButton(
                        label = gamepadStyle.bottomLabel,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_A) != 0,
                        accent = palette.rightAccent,
                        cornerRadiusDp = 16,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_A, 96, p) },
                        modifier = Modifier
                            .weight(1f)
                            .height(bigBtnH)
                            .testTag("accessibility_btn_a")
                    )
                    HoldablePadButton(
                        label = gamepadStyle.rightLabel,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_B) != 0,
                        accent = palette.rightAccent,
                        cornerRadiusDp = 16,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_B, 97, p) },
                        modifier = Modifier
                            .weight(1f)
                            .height(bigBtnH)
                            .testTag("accessibility_btn_b")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HoldablePadButton(
                        label = gamepadStyle.l1Label,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L1) != 0,
                        accent = MaterialTheme.colorScheme.primary,
                        cornerRadiusDp = 16,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L1, 102, p) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("accessibility_btn_l1")
                    )
                    HoldablePadButton(
                        label = gamepadStyle.r1Label,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R1) != 0,
                        accent = MaterialTheme.colorScheme.tertiary,
                        cornerRadiusDp = 16,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R1, 103, p) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("accessibility_btn_r1")
                    )
                }
            }
        }

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = surfaceSpec.stagePaddingH, vertical = surfaceSpec.stagePaddingV),
                horizontalArrangement = Arrangement.spacedBy(surfaceSpec.clusterGap, if (leftHanded) Alignment.Start else Alignment.End),
                verticalAlignment = if (surface.isStreamOverlay) Alignment.Bottom else Alignment.CenterVertically
            ) {
                if (leftHanded) {
                    faceGrid(Modifier.weight(1f))
                    DpadCluster(
                        hat = gamepadState.hat,
                        onHatChanged = { nextHat -> gamepadState.updateHat(nextHat) },
                        buttonSize = dpadBtn,
                        hapticsEnabled = hapticsEnabled,
                        accent = palette.leftAccent,
                        armCornerDp = palette.dpadCornerDp,
                        modifier = Modifier.editableControlSlot(
                            controlId = GamepadControlIds.DPAD,
                            editMode = editLayoutMode,
                            offset = controlOffsets[GamepadControlIds.DPAD] ?: GamepadControlOffset(),
                            maxOffsetXDp = safeMaxX,
                            maxOffsetYDp = safeMaxY,
                            onOffsetChange = onOffsetChange,
                            onDragGuideChange = onDragGuideChange
                        )
                    )
                } else {
                    DpadCluster(
                        hat = gamepadState.hat,
                        onHatChanged = { nextHat -> gamepadState.updateHat(nextHat) },
                        buttonSize = dpadBtn,
                        hapticsEnabled = hapticsEnabled,
                        accent = palette.leftAccent,
                        armCornerDp = palette.dpadCornerDp,
                        modifier = Modifier.editableControlSlot(
                            controlId = GamepadControlIds.DPAD,
                            editMode = editLayoutMode,
                            offset = controlOffsets[GamepadControlIds.DPAD] ?: GamepadControlOffset(),
                            maxOffsetXDp = safeMaxX,
                            maxOffsetYDp = safeMaxY,
                            onOffsetChange = onOffsetChange,
                            onDragGuideChange = onDragGuideChange
                        )
                    )
                    faceGrid(Modifier.weight(1f))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DpadCluster(
                    hat = gamepadState.hat,
                    onHatChanged = { nextHat -> gamepadState.updateHat(nextHat) },
                    buttonSize = dpadBtn,
                    hapticsEnabled = hapticsEnabled,
                    accent = palette.leftAccent,
                    armCornerDp = palette.dpadCornerDp,
                    modifier = Modifier.editableControlSlot(
                        controlId = GamepadControlIds.DPAD,
                        editMode = editLayoutMode,
                        offset = controlOffsets[GamepadControlIds.DPAD] ?: GamepadControlOffset(),
                        maxOffsetXDp = safeMaxX,
                        maxOffsetYDp = safeMaxY,
                        onOffsetChange = onOffsetChange,
                        onDragGuideChange = onDragGuideChange
                    )
                )
                faceGrid(Modifier.fillMaxWidth())
            }
        }
    }
}
