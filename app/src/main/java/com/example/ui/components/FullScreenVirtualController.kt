package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Home
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.Tune
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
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
fun FullScreenVirtualController(
    gamepadState: VirtualGamepadControllerState,
    isBluetoothHid: Boolean,
    amoledBlack: Boolean,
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
    onToggleAmoled: () -> Unit,
    onExitFullScreen: () -> Unit,
    overlayMode: Boolean = false,
    overlayHeaderContent: (@Composable () -> Unit)? = null
) {
    val bgColor = when {
        overlayMode -> Color.Transparent
        amoledBlack -> Color.Black
        else -> MaterialTheme.colorScheme.background
    }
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

    CompositionLocalProvider(
        LocalControllerVibrationIntensity provides vibrationIntensity.coerceIn(0.2f, 1.0f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .alpha(safeOpacity)
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = 8.dp,
                    bottom = 8.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (overlayMode) 4.dp else 8.dp)
        ) {
            if (isSpecialistStage) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = true,
                        onClick = onOpenCustomize,
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isBluetoothHid) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary)
                            )
                        },
                        label = {
                            Text(
                                text = if (hidProfile == HidControllerProfile.BUTTON_BOX) {
                                    "${hidProfile.title} ($buttonBoxCount)"
                                } else {
                                    hidProfile.title
                                },
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("fullscreen_gamepad_profile_chip")
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onOpenCustomize,
                            modifier = Modifier.testTag("fullscreen_gamepad_customize_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = stringResource(R.string.cd_customize_gamepad),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (!overlayMode) {
                            IconButton(
                                onClick = onToggleAmoled,
                                modifier = Modifier.testTag("fullscreen_gamepad_amoled_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DarkMode,
                                    contentDescription = "Toggle AMOLED Black background",
                                    tint = if (amoledBlack) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onExitFullScreen,
                                modifier = Modifier.testTag("fullscreen_gamepad_exit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Exit full-screen controller",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                    if (overlayMode && overlayHeaderContent != null) {
                        overlayHeaderContent()
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    when (hidProfile) {
                        HidControllerProfile.RACING_WHEEL -> RacingWheelStage(
                            isFullScreen = true,
                            hapticsEnabled = hapticsEnabled,
                            showReadouts = showReadouts,
                            onSendWheelReport = onSendWheelReport,
                            onReset = onResetSpecialized,
                            modifier = Modifier.fillMaxSize()
                        )
                        HidControllerProfile.FLIGHT_STICK -> FlightStickStage(
                            isFullScreen = true,
                            hapticsEnabled = hapticsEnabled,
                            showReadouts = showReadouts,
                            onSendFlightReport = onSendFlightReport,
                            onReset = onResetSpecialized,
                            modifier = Modifier.fillMaxSize()
                        )
                        HidControllerProfile.MOTION_CONTROLLER -> MotionControllerStage(
                            isFullScreen = true,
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
                        else -> Unit
                    }
                }
            } else {
                if (editLayoutMode) {
                    GamepadEditToolbar(
                        hasOffsets = controlOffsets.isNotEmpty(),
                        onResetPositions = { onControlOffsetsChange(emptyMap()) },
                        onDone = {
                            dragGuideState = GamepadDragGuideState()
                            onEditLayoutModeChange(false)
                        }
                    )
                } else if (overlayMode) {
                    val leftShoulders: @Composable (Modifier) -> Unit = { groupMod ->
                        Row(
                            modifier = groupMod,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (effectiveAnalogTriggers) {
                                AnalogTriggerSlider(
                                    label = gamepadStyle.l2Label,
                                    value = gamepadState.leftTrigger16 / 65535f,
                                    fillFromRight = true,
                                    accent = MaterialTheme.colorScheme.primary,
                                    hapticsEnabled = hapticsEnabled,
                                    onValueChanged = { f -> gamepadState.setAnalogTrigger(isLeft = true, fraction = f) },
                                    modifier = Modifier
                                        .weight(1.35f)
                                        .height(48.dp)
                                        .testTag("fullscreen_gamepad_btn_l2")
                                )
                            } else {
                                HoldablePadButton(
                                    label = gamepadStyle.l2Label,
                                    pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L2) != 0 || gamepadState.leftTrigger16 > 0,
                                    accent = MaterialTheme.colorScheme.primary,
                                    isTrigger = true,
                                    hapticsEnabled = hapticsEnabled,
                                    onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L2, 104, p) },
                                    modifier = Modifier
                                        .weight(1.35f)
                                        .height(48.dp)
                                        .testTag("fullscreen_gamepad_btn_l2")
                                )
                            }
                            HoldablePadButton(
                                label = gamepadStyle.l1Label,
                                pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L1) != 0,
                                accent = MaterialTheme.colorScheme.primary,
                                hapticsEnabled = hapticsEnabled,
                                onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L1, 102, p) },
                                modifier = Modifier
                                    .weight(0.85f)
                                    .height(48.dp)
                            )
                        }
                    }
                    val rightShoulders: @Composable (Modifier) -> Unit = { groupMod ->
                        Row(
                            modifier = groupMod,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HoldablePadButton(
                                label = gamepadStyle.r1Label,
                                pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R1) != 0,
                                accent = MaterialTheme.colorScheme.tertiary,
                                hapticsEnabled = hapticsEnabled,
                                onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R1, 103, p) },
                                modifier = Modifier
                                    .weight(0.85f)
                                    .height(48.dp)
                            )
                            if (effectiveAnalogTriggers) {
                                AnalogTriggerSlider(
                                    label = gamepadStyle.r2Label,
                                    value = gamepadState.rightTrigger16 / 65535f,
                                    fillFromRight = false,
                                    accent = MaterialTheme.colorScheme.tertiary,
                                    hapticsEnabled = hapticsEnabled,
                                    onValueChanged = { f -> gamepadState.setAnalogTrigger(isLeft = false, fraction = f) },
                                    modifier = Modifier
                                        .weight(1.35f)
                                        .height(48.dp)
                                        .testTag("fullscreen_gamepad_btn_r2")
                                )
                            } else {
                                HoldablePadButton(
                                    label = gamepadStyle.r2Label,
                                    pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R2) != 0 || gamepadState.rightTrigger16 > 0,
                                    accent = MaterialTheme.colorScheme.tertiary,
                                    isTrigger = true,
                                    hapticsEnabled = hapticsEnabled,
                                    onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R2, 105, p) },
                                    modifier = Modifier
                                        .weight(1.35f)
                                        .height(48.dp)
                                        .testTag("fullscreen_gamepad_btn_r2")
                                )
                            }
                        }
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        if (maxWidth >= 680.dp) {
                            val shoulderGroupW = ((maxWidth - 360.dp) / 2f).coerceIn(132.dp, 210.dp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                leftShoulders(Modifier.width(shoulderGroupW))
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    overlayHeaderContent?.invoke()
                                }
                                rightShoulders(Modifier.width(shoulderGroupW))
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                overlayHeaderContent?.invoke()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    leftShoulders(Modifier.weight(1f))
                                    rightShoulders(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (effectiveAnalogTriggers) {
                        AnalogTriggerSlider(
                            label = gamepadStyle.l2Label,
                            value = gamepadState.leftTrigger16 / 65535f,
                            fillFromRight = true,
                            accent = MaterialTheme.colorScheme.primary,
                            hapticsEnabled = hapticsEnabled,
                            onValueChanged = { f -> gamepadState.setAnalogTrigger(isLeft = true, fraction = f) },
                            modifier = Modifier
                                .weight(1.6f)
                                .height(48.dp)
                                .testTag("fullscreen_gamepad_btn_l2")
                        )
                    } else {
                        HoldablePadButton(
                            label = gamepadStyle.l2Label,
                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L2) != 0 || gamepadState.leftTrigger16 > 0,
                            accent = MaterialTheme.colorScheme.primary,
                            isTrigger = true,
                            hapticsEnabled = hapticsEnabled,
                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L2, 104, p) },
                            modifier = Modifier
                                .weight(1.6f)
                                .height(48.dp)
                                .testTag("fullscreen_gamepad_btn_l2")
                        )
                    }
                    HoldablePadButton(
                        label = gamepadStyle.l1Label,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L1) != 0,
                        accent = MaterialTheme.colorScheme.primary,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L1, 102, p) },
                        modifier = Modifier
                            .weight(0.75f)
                            .height(48.dp)
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GyroToggleChip(
                            enabled = gyroEnabled,
                            available = hasGyro,
                            onToggle = onToggleGyro,
                            modifier = Modifier.testTag("fullscreen_gamepad_gyro_toggle_chip")
                        )
                        IconButton(
                            onClick = onOpenCustomize,
                            modifier = Modifier.testTag("fullscreen_gamepad_customize_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = stringResource(R.string.cd_customize_gamepad),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onToggleAmoled,
                            modifier = Modifier.testTag("fullscreen_gamepad_amoled_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DarkMode,
                                contentDescription = "Toggle AMOLED Black background",
                                tint = if (amoledBlack) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilterChip(
                            selected = true,
                            onClick = onCycleStyle,
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (isBluetoothHid) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary)
                                )
                            },
                            label = {
                                Text(
                                    text = gamepadStyle.label,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.SwapHoriz,
                                    contentDescription = stringResource(R.string.gamepad_switch_style_cd),
                                    modifier = Modifier.size(13.dp)
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("fullscreen_gamepad_style_toggle_chip")
                        )
                        IconButton(
                            onClick = onExitFullScreen,
                            modifier = Modifier.testTag("fullscreen_gamepad_exit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Exit full-screen controller",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    HoldablePadButton(
                        label = gamepadStyle.r1Label,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R1) != 0,
                        accent = MaterialTheme.colorScheme.tertiary,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R1, 103, p) },
                        modifier = Modifier
                            .weight(0.75f)
                            .height(48.dp)
                    )
                    if (effectiveAnalogTriggers) {
                        AnalogTriggerSlider(
                            label = gamepadStyle.r2Label,
                            value = gamepadState.rightTrigger16 / 65535f,
                            fillFromRight = false,
                            accent = MaterialTheme.colorScheme.tertiary,
                            hapticsEnabled = hapticsEnabled,
                            onValueChanged = { f -> gamepadState.setAnalogTrigger(isLeft = false, fraction = f) },
                            modifier = Modifier
                                .weight(1.6f)
                                .height(48.dp)
                                .testTag("fullscreen_gamepad_btn_r2")
                        )
                    } else {
                        HoldablePadButton(
                            label = gamepadStyle.r2Label,
                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R2) != 0 || gamepadState.rightTrigger16 > 0,
                            accent = MaterialTheme.colorScheme.tertiary,
                            isTrigger = true,
                            hapticsEnabled = hapticsEnabled,
                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R2, 105, p) },
                            modifier = Modifier
                                .weight(1.6f)
                                .height(48.dp)
                                .testTag("fullscreen_gamepad_btn_r2")
                        )
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    val availW = maxWidth
                    val availH = maxHeight
                    val centerBtnW = if (availW < 760.dp) 48.dp else 54.dp
                    val centerSpacing = 6.dp
                    val centerW = (centerBtnW * 3 + centerSpacing * 2 + 8.dp)
                        .coerceAtMost(availW * if (overlayMode) 0.25f else 0.26f)
                    val zoneOuterGap = 6.dp
                    val sideW = ((availW - centerW - zoneOuterGap * 2) / 2f).coerceAtLeast(160.dp)
                    val innerGap = if (sideW < 290.dp) 6.dp else 10.dp
                    val l3InlineReserve = 54.dp

                    val placeL3Inline = useAsymmetricLayout && showL3R3 &&
                        (sideW - l3InlineReserve - innerGap - 129.dp) >= 92.dp
                    val verticalL3Reserve = if (showL3R3 && !placeL3Inline) 56.dp else 0.dp

                    val sideContentW = (sideW - (if (placeL3Inline) l3InlineReserve else 0.dp) - innerGap)
                        .coerceAtLeast(150.dp)

                    val maxClusterBtnByHeight = ((availH - 8.dp) / 2.68f).coerceAtLeast(48.dp)
                    val desiredClusterBtn = (50.dp * safeScale).coerceIn(48.dp, 58.dp)
                    val maxClusterBtnByWidth = ((sideContentW - 92.dp) / 2.68f).coerceAtLeast(48.dp)
                    val clusterBtnSize = minOf(desiredClusterBtn, maxClusterBtnByHeight, maxClusterBtnByWidth)
                        .coerceAtLeast(48.dp)
                    val clusterSpan = clusterBtnSize * 2.68f

                    val maxStickByWidth = (sideContentW - clusterSpan).coerceAtLeast(86.dp)
                    val maxStickByHeight = (availH - verticalL3Reserve - 8.dp).coerceAtLeast(86.dp)
                    val desiredStick = (126.dp * safeScale).coerceIn(94.dp, 152.dp)
                    val baseStickSize = minOf(desiredStick, maxStickByWidth, maxStickByHeight)
                    val stickSize = if (freeSticksEnabled) {
                        minOf(baseStickSize, (maxStickByWidth - 28.dp).coerceAtLeast(92.dp))
                    } else {
                        baseStickSize
                    }
                    val landscapeFreeZoneW = if (freeSticksEnabled) {
                        val safeMaxW = (maxStickByWidth - 8.dp).coerceAtLeast(stickSize)
                        safeMaxW.coerceAtMost(stickSize + 56.dp)
                    } else {
                        stickSize
                    }
                    val landscapeFreeZoneH = if (freeSticksEnabled) {
                        val safeMaxH = (availH - verticalL3Reserve - 8.dp).coerceAtLeast(stickSize)
                        safeMaxH.coerceAtMost(stickSize + 56.dp)
                    } else {
                        stickSize
                    }

                    val safeMaxX = (availW.value * 0.14f).coerceIn(28f, 96f)
                    val safeMaxY = (availH.value * 0.20f).coerceIn(24f, 84f)

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(zoneOuterGap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(bottom = if (overlayMode) 4.dp else 0.dp),
                            contentAlignment = if (overlayMode) Alignment.BottomStart else Alignment.CenterStart
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(innerGap),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val leftStickBlock: @Composable () -> Unit = {
                                    if (placeL3Inline) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AnalogStickPad(
                                                label = "L",
                                                accent = palette.leftAccent,
                                                size = stickSize,
                                                freeStick = freeSticksEnabled,
                                                freeZoneWidth = landscapeFreeZoneW,
                                                freeZoneHeight = landscapeFreeZoneH,
                                                stickClickEnabled = stickClickL3R3Enabled,
                                                stickClickLocked = gamepadState.l3StickyLocked,
                                                hapticsEnabled = hapticsEnabled,
                                                onStickClickTap = { pulseStickClick(true) },
                                                onStickClickDoubleTap = { gamepadState.toggleStickClickSticky(true) },
                                                onAxisChanged = { nx, ny -> gamepadState.updateLeftStick(nx, ny) },
                                                modifier = Modifier.editableControlSlot(
                                                    controlId = GamepadControlIds.LEFT_STICK,
                                                    editMode = editLayoutMode,
                                                    offset = controlOffsets[GamepadControlIds.LEFT_STICK] ?: GamepadControlOffset(),
                                                    maxOffsetXDp = safeMaxX,
                                                    maxOffsetYDp = safeMaxY,
                                                    onOffsetChange = updateControlOffset,
                                                    onDragGuideChange = { dragGuideState = it }
                                                )
                                            )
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
                                                    .testTag("fullscreen_gamepad_btn_l3")
                                            )
                                        }
                                    } else {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            AnalogStickPad(
                                                label = "L",
                                                accent = palette.leftAccent,
                                                size = stickSize,
                                                freeStick = freeSticksEnabled,
                                                freeZoneWidth = landscapeFreeZoneW,
                                                freeZoneHeight = landscapeFreeZoneH,
                                                stickClickEnabled = stickClickL3R3Enabled,
                                                stickClickLocked = gamepadState.l3StickyLocked,
                                                hapticsEnabled = hapticsEnabled,
                                                onStickClickTap = { pulseStickClick(true) },
                                                onStickClickDoubleTap = { gamepadState.toggleStickClickSticky(true) },
                                                onAxisChanged = { nx, ny -> gamepadState.updateLeftStick(nx, ny) },
                                                modifier = Modifier.editableControlSlot(
                                                    controlId = GamepadControlIds.LEFT_STICK,
                                                    editMode = editLayoutMode,
                                                    offset = controlOffsets[GamepadControlIds.LEFT_STICK] ?: GamepadControlOffset(),
                                                    maxOffsetXDp = safeMaxX,
                                                    maxOffsetYDp = safeMaxY,
                                                    onOffsetChange = updateControlOffset,
                                                    onDragGuideChange = { dragGuideState = it }
                                                )
                                            )
                                            if (showL3R3) {
                                                HoldablePadButton(
                                                    label = "L3",
                                                    pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L3) != 0,
                                                    accent = palette.leftAccent,
                                                    hapticsEnabled = hapticsEnabled,
                                                    onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L3, 106, p) },
                                                    modifier = Modifier
                                                        .width(64.dp)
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
                                                        .testTag("fullscreen_gamepad_btn_l3")
                                                )
                                            }
                                        }
                                    }
                                }
                                val dpadBlock: @Composable () -> Unit = {
                                    DpadCluster(
                                        hat = gamepadState.hat,
                                        onHatChanged = { nextHat -> gamepadState.updateHat(nextHat) },
                                        buttonSize = clusterBtnSize,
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
                                }
                                if (useAsymmetricLayout) {
                                    leftStickBlock()
                                    dpadBlock()
                                } else {
                                    dpadBlock()
                                    leftStickBlock()
                                }
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(
                                if (overlayMode) 6.dp else 8.dp,
                                if (overlayMode) Alignment.Bottom else Alignment.CenterVertically
                            ),
                            modifier = Modifier
                                .width(centerW)
                                .fillMaxHeight()
                                .padding(bottom = if (overlayMode) 4.dp else 0.dp)
                        ) {
                            if (overlayMode && !editLayoutMode) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = Color.Black.copy(alpha = 0.52f)
                                ) {
                                    FlowRow(
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        FilterChip(
                                            selected = true,
                                            onClick = onCycleStyle,
                                            leadingIcon = {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = gamepadStyle.label,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.Filled.SwapHoriz,
                                                    contentDescription = stringResource(R.string.gamepad_switch_style_cd),
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("fullscreen_gamepad_style_toggle_chip")
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            GyroToggleChip(
                                                enabled = gyroEnabled,
                                                available = hasGyro,
                                                onToggle = onToggleGyro,
                                                modifier = Modifier.testTag("fullscreen_gamepad_gyro_toggle_chip")
                                            )
                                            IconButton(
                                                onClick = onOpenCustomize,
                                                modifier = Modifier.testTag("fullscreen_gamepad_customize_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Tune,
                                                    contentDescription = stringResource(R.string.cd_customize_gamepad),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (showTouchpad) {
                                DualSenseTouchpadSurface(
                                    hapticsEnabled = hapticsEnabled,
                                    onMove = onTouchpadMove,
                                    onClick = onTouchpadClick,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (availH < 250.dp) 58.dp else 72.dp)
                                        .testTag("fullscreen_dualsense_touchpad")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(centerSpacing, Alignment.CenterHorizontally)
                            ) {
                                HoldablePadButton(
                                    label = gamepadStyle.selectShortLabel,
                                    pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_SELECT) != 0,
                                    accent = MaterialTheme.colorScheme.primary,
                                    onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, p) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                )
                                HoldablePadButton(
                                    label = "HOME",
                                    icon = Icons.Filled.Home,
                                    pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_HOME) != 0,
                                    accent = MaterialTheme.colorScheme.secondary,
                                    onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_HOME, 3, p) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                )
                                HoldablePadButton(
                                    label = gamepadStyle.startShortLabel,
                                    pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_START) != 0,
                                    accent = MaterialTheme.colorScheme.primary,
                                    onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_START, 108, p) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                )
                            }
                            if (macros.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                                ) {
                                    macros.take(2).forEach { macro ->
                                        val active = (gamepadState.buttonsMask and macro.buttonMask) == macro.buttonMask
                                        HoldablePadButton(
                                            label = macro.label,
                                            pressed = active,
                                            accent = MaterialTheme.colorScheme.tertiary,
                                            hapticsEnabled = hapticsEnabled,
                                            turbo = macro.turbo,
                                            onPressChanged = { p -> gamepadState.setMacroMask(macro.buttonMask, macro.adbKeyCodes, p) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                        )
                                    }
                                }
                            }
                            if (showReadouts) {
                                if (overlayMode) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.Black.copy(alpha = 0.48f)
                                    ) {
                                        Text(
                                            text = "L(${gamepadState.leftX},${gamepadState.leftY}) R(${gamepadState.rightX},${gamepadState.rightY})",
                                            style = MonoTextStyle,
                                            color = Color.White.copy(alpha = 0.9f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                                .testTag("fullscreen_gamepad_live_readout")
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "L(${gamepadState.leftX},${gamepadState.leftY}) R(${gamepadState.rightX},${gamepadState.rightY})",
                                        style = MonoTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("fullscreen_gamepad_live_readout")
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(bottom = if (overlayMode) 4.dp else 0.dp),
                            contentAlignment = if (overlayMode) Alignment.BottomEnd else Alignment.CenterEnd
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(innerGap),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (placeL3Inline) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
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
                                                .testTag("fullscreen_gamepad_btn_r3")
                                        )
                                        AnalogStickPad(
                                            label = "R",
                                            accent = palette.rightAccent,
                                            size = stickSize,
                                            freeStick = freeSticksEnabled,
                                            freeZoneWidth = landscapeFreeZoneW,
                                            freeZoneHeight = landscapeFreeZoneH,
                                            stickClickEnabled = stickClickL3R3Enabled,
                                            stickClickLocked = gamepadState.r3StickyLocked,
                                            hapticsEnabled = hapticsEnabled,
                                            onStickClickTap = { pulseStickClick(false) },
                                            onStickClickDoubleTap = { gamepadState.toggleStickClickSticky(false) },
                                            onAxisChanged = { nx, ny -> gamepadState.updateRightStick(nx, ny) },
                                            modifier = Modifier.editableControlSlot(
                                                controlId = GamepadControlIds.RIGHT_STICK,
                                                editMode = editLayoutMode,
                                                offset = controlOffsets[GamepadControlIds.RIGHT_STICK] ?: GamepadControlOffset(),
                                                maxOffsetXDp = safeMaxX,
                                                maxOffsetYDp = safeMaxY,
                                                onOffsetChange = updateControlOffset,
                                                onDragGuideChange = { dragGuideState = it }
                                            )
                                        )
                                    }
                                } else {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        AnalogStickPad(
                                            label = "R",
                                            accent = palette.rightAccent,
                                            size = stickSize,
                                            freeStick = freeSticksEnabled,
                                            freeZoneWidth = landscapeFreeZoneW,
                                            freeZoneHeight = landscapeFreeZoneH,
                                            stickClickEnabled = stickClickL3R3Enabled,
                                            stickClickLocked = gamepadState.r3StickyLocked,
                                            hapticsEnabled = hapticsEnabled,
                                            onStickClickTap = { pulseStickClick(false) },
                                            onStickClickDoubleTap = { gamepadState.toggleStickClickSticky(false) },
                                            onAxisChanged = { nx, ny -> gamepadState.updateRightStick(nx, ny) },
                                            modifier = Modifier.editableControlSlot(
                                                controlId = GamepadControlIds.RIGHT_STICK,
                                                editMode = editLayoutMode,
                                                offset = controlOffsets[GamepadControlIds.RIGHT_STICK] ?: GamepadControlOffset(),
                                                maxOffsetXDp = safeMaxX,
                                                maxOffsetYDp = safeMaxY,
                                                onOffsetChange = updateControlOffset,
                                                onDragGuideChange = { dragGuideState = it }
                                            )
                                        )
                                        if (showL3R3) {
                                            HoldablePadButton(
                                                label = "R3",
                                                pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R3) != 0,
                                                accent = palette.rightAccent,
                                                hapticsEnabled = hapticsEnabled,
                                                onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R3, 107, p) },
                                                modifier = Modifier
                                                    .width(64.dp)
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
                                                    .testTag("fullscreen_gamepad_btn_r3")
                                            )
                                        }
                                    }
                                }
                                AbxyCluster(
                                    buttonsMask = gamepadState.buttonsMask,
                                    onAbxyMaskChanged = { mask -> gamepadState.updateAbxyMask(mask) },
                                    buttonSize = clusterBtnSize,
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
                        }
                    }

                    if (editLayoutMode) {
                        GamepadSnapGuidesOverlay(
                            guideState = dragGuideState,
                            modifier = Modifier.fillMaxSize()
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
            }
        }
    }
}
