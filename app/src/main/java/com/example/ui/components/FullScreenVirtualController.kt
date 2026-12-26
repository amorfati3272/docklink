package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.filled.DarkMode
import com.example.ui.icons.filled.OrientationSwitch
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
import com.example.data.GamepadGeometryLayout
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
    geometryLayout: GamepadGeometryLayout = GamepadGeometryLayout.STANDARD,
    dualTouchpads: Boolean = false,
    buttonBoxCount: Int = 32,
    tapDeckLanes: Int = 0,
    wheelThreePedal: Boolean = true,
    flightHotas: Boolean = true,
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
    onToggleRotate: (() -> Unit)? = null,
    landscapeLocked: Boolean = false,
    onExitFullScreen: () -> Unit,
    overlayMode: Boolean = false,
    overlayHeaderContent: (@Composable () -> Unit)? = null,
    dsuServerRunning: Boolean = false,
    dsuPort: Int = 26760
) {
    val bgColor = when {
        overlayMode -> Color.Transparent
        amoledBlack -> Color.Black
        else -> MaterialTheme.colorScheme.background
    }
    val runtime = rememberSharedGamepadRuntime(
        gamepadState = gamepadState,
        controlScale = controlScale,
        controlOpacity = controlOpacity,
        gamepadStyle = gamepadStyle,
        layoutMode = layoutMode,
        touchpadVisibility = touchpadVisibility,
        gyroEnabled = gyroEnabled,
        gyroSensitivity = gyroSensitivity,
        gyroTarget = gyroTarget,
        analogTriggersEnabled = analogTriggersEnabled,
        hidProfile = hidProfile,
        controlOffsets = controlOffsets,
        editLayoutMode = editLayoutMode,
        onControlOffsetsChange = onControlOffsetsChange,
        onUpdateAdvancedGyroAxes = onUpdateAdvancedGyroAxes
    )
    val safeScale = runtime.safeScale
    val safeOpacity = runtime.safeOpacity
    val isSpecialistStage = runtime.isSpecialistStage
    val palette = runtime.palette
    val useAsymmetricLayout = runtime.useAsymmetricLayout
    val showTouchpad = runtime.showTouchpad
    val effectiveAnalogTriggers = runtime.effectiveAnalogTriggers
    var dragGuideState by remember(editLayoutMode) { mutableStateOf(GamepadDragGuideState()) }
    val updateControlOffset = runtime.updateControlOffset
    val pulseStickClick = runtime.pulseStickClick
    val hasGyro = runtime.hasGyro

    val outerSurface = resolveControllerSurface(
        isFullScreen = true,
        isPortrait = false,
        amoledBlack = amoledBlack,
        overlayMode = overlayMode
    )

    val gyroDrivenStick = if (gyroEnabled && hasGyro && !isSpecialistStage && gyroTarget == GamepadGyroTarget.RIGHT_STICK) "R" else null
    val gyroTargetLabel = if (gyroTarget == GamepadGyroTarget.ADVANCED_AXES) "Slider / Dial" else "Right Stick"

    val skinContext = androidx.compose.ui.platform.LocalContext.current
    val activeSkin = ControllerSkinState.current(skinContext)
    val tactilePressEnabled = ControllerSkinState.tactilePressEnabled(skinContext)
    val effectiveBgColor = if (!amoledBlack && !overlayMode && activeSkin.isKeycapSkinned) {
        activeSkin.resolvedKeycapTheme.modSkirt
    } else {
        bgColor
    }
    CompositionLocalProvider(
        LocalControllerVibrationIntensity provides vibrationIntensity.coerceIn(0.2f, 1.0f),
        LocalControllerSurface provides outerSurface,
        LocalControllerSkin provides activeSkin,
        LocalControllerTactilePress provides tactilePressEnabled,
        LocalGamepadStyle provides gamepadStyle,
        LocalGyroDrivenStickLabel provides gyroDrivenStick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(effectiveBgColor)
                .windowInsetsPadding(WindowInsets.safeDrawing)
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
                                    if (tapDeckLanes in listOf(4, 6)) "Tap Deck ($tapDeckLanes)" else "${hidProfile.title} ($buttonBoxCount)"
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
                            if (onToggleRotate != null) {
                                IconButton(
                                    onClick = onToggleRotate,
                                    modifier = Modifier.testTag("fullscreen_rotate_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.OrientationSwitch,
                                        contentDescription = "Rotate full screen",
                                        tint = if (landscapeLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = onToggleAmoled,
                                modifier = Modifier.testTag("fullscreen_amoled_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DarkMode,
                                    contentDescription = "Toggle AMOLED Black background",
                                    tint = if (amoledBlack) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onExitFullScreen,
                                modifier = Modifier.testTag("fullscreen_exit_btn")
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
                    SharedSpecialistControllerStage(
                        hidProfile = hidProfile,
                        isFullScreen = true,
                        hapticsEnabled = hapticsEnabled,
                        showReadouts = showReadouts && !overlayMode,
                        gyroSensitivity = gyroSensitivity,
                        buttonBoxCount = buttonBoxCount,
                        tapDeckLanes = tapDeckLanes,
                        wheelThreePedal = wheelThreePedal,
                        flightHotas = flightHotas,
                        buttonBoxLabels = buttonBoxLabels,
                        onRenameButtonBoxLabel = onRenameButtonBoxLabel,
                        onSendWheelReport = onSendWheelReport,
                        onSendFlightReport = onSendFlightReport,
                        onSendMotionReport = onSendMotionReport,
                        onSendButtonBoxReport = onSendButtonBoxReport,
                        onResetSpecialized = onResetSpecialized,
                        dsuServerRunning = dsuServerRunning,
                        dsuPort = dsuPort,
                        onOpenTuneForUdp = onOpenCustomize
                    )
                }
            } else {
                // Helper: top utility bar (Style, Gyro, Tune, Rotate, AMOLED, Exit)
                val utilityChromeBar: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                            modifier = Modifier.testTag("fullscreen_gamepad_style_toggle_chip")
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GyroToggleChip(
                                enabled = gyroEnabled,
                                available = hasGyro,
                                onToggle = onToggleGyro,
                                showLabel = false,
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
                            if (onToggleRotate != null) {
                                IconButton(
                                    onClick = onToggleRotate,
                                    modifier = Modifier.testTag("fullscreen_rotate_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.OrientationSwitch,
                                        contentDescription = "Rotate full screen",
                                        tint = if (landscapeLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = onToggleAmoled,
                                modifier = Modifier.testTag("fullscreen_amoled_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DarkMode,
                                    contentDescription = "Toggle AMOLED Black background",
                                    tint = if (amoledBlack) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onExitFullScreen,
                                modifier = Modifier.testTag("fullscreen_exit_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Exit full-screen controller",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                if (gyroEnabled && hasGyro && !isSpecialistStage && !overlayMode) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        GyroActiveStatusBanner(
                            targetLabel = gyroTargetLabel,
                            dsuRunning = dsuServerRunning,
                            dsuPort = dsuPort,
                            onTapAction = onOpenCustomize
                        )
                    }
                }

                // Helper: top VIEW / HOME / MENU system pill bar
                val systemButtonsRow: @Composable (Modifier, Boolean) -> Unit = { rowMod, compact ->
                    Row(
                        modifier = rowMod,
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HoldablePadButton(
                            label = if (compact) gamepadStyle.selectShortLabel else gamepadStyle.selectLabel,
                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_SELECT) != 0,
                            accent = MaterialTheme.colorScheme.primary,
                            cornerRadiusDp = 24,
                            hapticsEnabled = hapticsEnabled,
                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, p) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("fullscreen_gamepad_btn_select")
                        )
                        HoldablePadButton(
                            label = "HOME",
                            icon = Icons.Filled.Home,
                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_HOME) != 0,
                            accent = MaterialTheme.colorScheme.secondary,
                            cornerRadiusDp = 24,
                            hapticsEnabled = hapticsEnabled,
                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_HOME, 3, p) },
                            modifier = Modifier
                                .width(if (compact) 48.dp else 64.dp)
                                .height(48.dp)
                                .testTag("fullscreen_gamepad_btn_home")
                        )
                        HoldablePadButton(
                            label = if (compact) gamepadStyle.startShortLabel else gamepadStyle.startLabel,
                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_START) != 0,
                            accent = MaterialTheme.colorScheme.primary,
                            cornerRadiusDp = 24,
                            hapticsEnabled = hapticsEnabled,
                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_START, 108, p) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("fullscreen_gamepad_btn_start")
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
                    val isPortrait = availH > availW
                    val innerSurface = resolveControllerSurface(
                        isFullScreen = true,
                        isPortrait = isPortrait,
                        amoledBlack = amoledBlack,
                        overlayMode = overlayMode
                    )

                    CompositionLocalProvider(LocalControllerSurface provides innerSurface) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("fullscreen_controller_${innerSurface.testTagSuffix}"),
                        verticalArrangement = Arrangement.spacedBy(if (overlayMode) 4.dp else 6.dp)
                    ) {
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
                                SharedShoulderTriggerGroup(
                                    isLeft = true,
                                    gamepadState = gamepadState,
                                    gamepadStyle = gamepadStyle,
                                    effectiveAnalogTriggers = effectiveAnalogTriggers,
                                    hapticsEnabled = hapticsEnabled,
                                    testTagPrefix = "fullscreen_gamepad",
                                    modifier = groupMod
                                )
                            }
                            val rightShoulders: @Composable (Modifier) -> Unit = { groupMod ->
                                SharedShoulderTriggerGroup(
                                    isLeft = false,
                                    gamepadState = gamepadState,
                                    gamepadStyle = gamepadStyle,
                                    effectiveAnalogTriggers = effectiveAnalogTriggers,
                                    hapticsEnabled = hapticsEnabled,
                                    testTagPrefix = "fullscreen_gamepad",
                                    modifier = groupMod
                                )
                            }
                            val showOverlayShoulders = !isStandaloneCustomGeometry(geometryLayout)
                            if (availW >= 680.dp) {
                                val shoulderGroupW = ((availW - 360.dp) / 2f).coerceIn(132.dp, 210.dp)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (showOverlayShoulders) {
                                        leftShoulders(Modifier.width(shoulderGroupW))
                                    }
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        overlayHeaderContent?.invoke()
                                    }
                                    if (showOverlayShoulders) {
                                        rightShoulders(Modifier.width(shoulderGroupW))
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    overlayHeaderContent?.invoke()
                                    if (showOverlayShoulders) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            leftShoulders(Modifier.weight(1f))
                                            rightShoulders(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        } else if (isPortrait) {
                            val isCustomGeometryStage = isStandaloneCustomGeometry(geometryLayout)
                            // Portrait Top Chrome: Utility bar -> (Shoulders unless standalone geometry) -> VIEW/HOME/MENU
                            utilityChromeBar()
                            if (!isCustomGeometryStage) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                        testTagPrefix = "fullscreen_gamepad",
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
                                        testTagPrefix = "fullscreen_gamepad",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            systemButtonsRow(Modifier.fillMaxWidth(), false)
                        } else {
                            val isCustomGeometryStage = isStandaloneCustomGeometry(geometryLayout)
                            // Rotated / Landscape Top Chrome: Utility bar + clean Shoulder | VIEW/HOME/MENU | Shoulder row
                            utilityChromeBar()
                            if (!isCustomGeometryStage) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SharedShoulderTriggerGroup(
                                        isLeft = true,
                                        gamepadState = gamepadState,
                                        gamepadStyle = gamepadStyle,
                                        effectiveAnalogTriggers = effectiveAnalogTriggers,
                                        hapticsEnabled = hapticsEnabled,
                                        triggerWeight = 1.35f,
                                        bumperWeight = 0.8f,
                                        testTagPrefix = "fullscreen_gamepad",
                                        modifier = Modifier.weight(1f)
                                    )
                                    val topSysW = (availW * 0.28f).coerceIn(156.dp, 236.dp)
                                    systemButtonsRow(Modifier.width(topSysW), availW < 760.dp)
                                    SharedShoulderTriggerGroup(
                                        isLeft = false,
                                        gamepadState = gamepadState,
                                        gamepadStyle = gamepadStyle,
                                        effectiveAnalogTriggers = effectiveAnalogTriggers,
                                        hapticsEnabled = hapticsEnabled,
                                        triggerWeight = 1.35f,
                                        bumperWeight = 0.8f,
                                        testTagPrefix = "fullscreen_gamepad",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                systemButtonsRow(Modifier.fillMaxWidth(), false)
                            }
                        }

                        // Main interactive controller stage (Portrait OR Rotated/Landscape)
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(horizontal = if (geometryLayout == GamepadGeometryLayout.SPLIT_TABLET) 4.dp else 0.dp)
                        ) {
                            val stageW = maxWidth
                            val stageH = maxHeight
                            val safeMaxX = (stageW.value * (if (isPortrait) 0.22f else 0.14f)).coerceIn(24f, 96f)
                            val safeMaxY = (stageH.value * 0.20f).coerceIn(20f, 84f)

                            if (isStandaloneCustomGeometry(geometryLayout)) {
                                SharedCustomGeometryStage(
                                    geometryLayout = geometryLayout,
                                    gamepadState = gamepadState,
                                    gamepadStyle = gamepadStyle,
                                    palette = palette,
                                    safeScale = safeScale,
                                    hapticsEnabled = hapticsEnabled,
                                    abxyHoldLockEnabled = abxyHoldLockEnabled,
                                    freeSticksEnabled = freeSticksEnabled,
                                    stickClickL3R3Enabled = stickClickL3R3Enabled,
                                    effectiveAnalogTriggers = effectiveAnalogTriggers,
                                    onPulseStickClick = pulseStickClick,
                                    controlOffsets = controlOffsets,
                                    editLayoutMode = editLayoutMode,
                                    onOffsetChange = updateControlOffset,
                                    onDragGuideChange = { dragGuideState = it }
                                )
                            } else if (isPortrait) {
                                // Clean stacked Portrait fullscreen layout (never entangled)
                                val compactPortrait = stageH < 430.dp
                                val maxClusterByW = ((stageW - 116.dp) / 2.68f).coerceAtLeast(48.dp)
                                val maxClusterByH = ((stageH - (if (showTouchpad) 110.dp else 44.dp)) / 5.7f).coerceAtLeast(48.dp)
                                val pClusterBtn = minOf((52.dp * safeScale).coerceIn(48.dp, 60.dp), maxClusterByW, maxClusterByH)
                                val pClusterSpan = pClusterBtn * 2.68f
                                val maxStickByRowW = (stageW - pClusterSpan - (if (showL3R3) 64.dp else 16.dp)).coerceAtLeast(78.dp)
                                val maxStickByH = ((stageH - (if (showTouchpad) 108.dp else 36.dp)) / 2.35f).coerceAtLeast(78.dp)
                                val pStickSize = minOf((114.dp * safeScale).coerceIn(80.dp, 138.dp), maxStickByRowW, maxStickByH)
                                val pFreeW = if (freeSticksEnabled) (pStickSize + 20.dp).coerceAtMost(maxStickByRowW) else pStickSize
                                val pFreeH = if (freeSticksEnabled) (pStickSize + 20.dp).coerceAtMost(maxStickByH) else pStickSize

                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (showTouchpad) {
                                        val maxPadH = if (compactPortrait) 78.dp else 108.dp
                                        if (dualTouchpads) {
                                            val eachW = ((stageW - 34.dp) / 2f).coerceAtMost(maxPadH * 1.15f).coerceAtLeast(64.dp)
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .editableControlSlot(
                                                        controlId = GamepadControlIds.TOUCHPAD,
                                                        editMode = editLayoutMode,
                                                        offset = controlOffsets[GamepadControlIds.TOUCHPAD] ?: GamepadControlOffset(),
                                                        maxOffsetXDp = safeMaxX * 0.6f,
                                                        maxOffsetYDp = safeMaxY,
                                                        onOffsetChange = updateControlOffset,
                                                        onDragGuideChange = { dragGuideState = it }
                                                    )
                                                    .testTag("fullscreen_steam_deck_dual_touchpads")
                                            ) {
                                                DualSenseTouchpadSurface(
                                                    hapticsEnabled = hapticsEnabled,
                                                    onMove = onTouchpadMove,
                                                    onClick = onTouchpadClick,
                                                    modifier = Modifier
                                                        .width(eachW)
                                                        .height(maxPadH.coerceAtMost(eachW * 0.95f))
                                                        .testTag("fullscreen_dualsense_touchpad")
                                                )
                                                DualSenseTouchpadSurface(
                                                    hapticsEnabled = hapticsEnabled,
                                                    onMove = onTouchpadMove,
                                                    onClick = onTouchpadClick,
                                                    modifier = Modifier
                                                        .width(eachW)
                                                        .height(maxPadH.coerceAtMost(eachW * 0.95f))
                                                        .testTag("fullscreen_steam_deck_touchpad_right")
                                                )
                                            }
                                        } else {
                                            val padW = minOf(stageW - 24.dp, maxPadH * 2.05f).coerceAtLeast(120.dp)
                                            DualSenseTouchpadSurface(
                                                hapticsEnabled = hapticsEnabled,
                                                onMove = onTouchpadMove,
                                                onClick = onTouchpadClick,
                                                modifier = Modifier
                                                    .width(padW)
                                                    .aspectRatio(2.05f)
                                                    .editableControlSlot(
                                                        controlId = GamepadControlIds.TOUCHPAD,
                                                        editMode = editLayoutMode,
                                                        offset = controlOffsets[GamepadControlIds.TOUCHPAD] ?: GamepadControlOffset(),
                                                        maxOffsetXDp = safeMaxX * 0.6f,
                                                        maxOffsetYDp = safeMaxY,
                                                        onOffsetChange = updateControlOffset,
                                                        onDragGuideChange = { dragGuideState = it }
                                                    )
                                                    .testTag("fullscreen_dualsense_touchpad")
                                            )
                                        }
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
                                                    size = pStickSize,
                                                    freeStick = freeSticksEnabled,
                                                    freeZoneWidth = pFreeW,
                                                    freeZoneHeight = pFreeH,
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
                                                        stickyLocked = gamepadState.l3StickyLocked,
                                                        onPressChanged = { p -> if (p) gamepadState.toggleStickClickSticky(true) },
                                                        modifier = Modifier
                                                            .size(48.dp)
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
                                            AbxyCluster(
                                                buttonsMask = gamepadState.buttonsMask,
                                                onAbxyMaskChanged = { mask -> gamepadState.updateAbxyMask(mask) },
                                                buttonSize = pClusterBtn,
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
                                            DpadCluster(
                                                hat = gamepadState.hat,
                                                onHatChanged = { nextHat -> gamepadState.updateHat(nextHat) },
                                                buttonSize = pClusterBtn,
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
                                                        stickyLocked = gamepadState.r3StickyLocked,
                                                        onPressChanged = { p -> if (p) gamepadState.toggleStickClickSticky(false) },
                                                        modifier = Modifier
                                                            .size(48.dp)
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
                                                AnalogStickPad(
                                                    label = "R",
                                                    accent = palette.rightAccent,
                                                    size = pStickSize,
                                                    freeStick = freeSticksEnabled,
                                                    freeZoneWidth = pFreeW,
                                                    freeZoneHeight = pFreeH,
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
                                        }
                                    } else {
                                        // Symmetric DualSense portrait: D-Pad + Face Buttons above, Sticks + L3/R3 below
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            DpadCluster(
                                                hat = gamepadState.hat,
                                                onHatChanged = { nextHat -> gamepadState.updateHat(nextHat) },
                                                buttonSize = pClusterBtn,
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
                                                buttonSize = pClusterBtn,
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
                                                size = pStickSize,
                                                freeStick = freeSticksEnabled,
                                                freeZoneWidth = pFreeW,
                                                freeZoneHeight = pFreeH,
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
                                                val sideBySide = stageW >= pStickSize * 2 + 112.dp
                                                if (sideBySide) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        HoldablePadButton(
                                                            label = "L3",
                                                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L3) != 0,
                                                            accent = palette.leftAccent,
                                                            hapticsEnabled = hapticsEnabled,
                                                            stickyLocked = gamepadState.l3StickyLocked,
                                                            onPressChanged = { p -> if (p) gamepadState.toggleStickClickSticky(true) },
                                                            modifier = Modifier
                                                                .size(48.dp)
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
                                                        HoldablePadButton(
                                                            label = "R3",
                                                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R3) != 0,
                                                            accent = palette.rightAccent,
                                                            hapticsEnabled = hapticsEnabled,
                                                            stickyLocked = gamepadState.r3StickyLocked,
                                                            onPressChanged = { p -> if (p) gamepadState.toggleStickClickSticky(false) },
                                                            modifier = Modifier
                                                                .size(48.dp)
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
                                                            stickyLocked = gamepadState.l3StickyLocked,
                                                            onPressChanged = { p -> if (p) gamepadState.toggleStickClickSticky(true) },
                                                            modifier = Modifier
                                                                .size(48.dp)
                                                                .testTag("fullscreen_gamepad_btn_l3")
                                                        )
                                                        HoldablePadButton(
                                                            label = "R3",
                                                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R3) != 0,
                                                            accent = palette.rightAccent,
                                                            hapticsEnabled = hapticsEnabled,
                                                            stickyLocked = gamepadState.r3StickyLocked,
                                                            onPressChanged = { p -> if (p) gamepadState.toggleStickClickSticky(false) },
                                                            modifier = Modifier
                                                                .size(48.dp)
                                                                .testTag("fullscreen_gamepad_btn_r3")
                                                        )
                                                    }
                                                }
                                            }
                                            AnalogStickPad(
                                                label = "R",
                                                accent = palette.rightAccent,
                                                size = pStickSize,
                                                freeStick = freeSticksEnabled,
                                                freeZoneWidth = pFreeW,
                                                freeZoneHeight = pFreeH,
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
                                    }

                                    if (macros.isNotEmpty()) {
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            macros.take(4).forEach { macro ->
                                                val active = (gamepadState.buttonsMask and macro.buttonMask) == macro.buttonMask
                                                HoldablePadButton(
                                                    label = macro.label,
                                                    pressed = active,
                                                    accent = MaterialTheme.colorScheme.tertiary,
                                                    hapticsEnabled = hapticsEnabled,
                                                    turbo = macro.turbo,
                                                    onPressChanged = { p -> gamepadState.setMacroMask(macro.buttonMask, macro.adbKeyCodes, p) },
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .width(88.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (showReadouts) {
                                        Text(
                                            text = "L(${gamepadState.leftX},${gamepadState.leftY}) • R(${gamepadState.rightX},${gamepadState.rightY}) • HAT:${hatLabel(gamepadState.hat)}",
                                            style = MonoTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.testTag("fullscreen_gamepad_live_readout")
                                        )
                                    }
                                }
                            } else {
                                // Rotated / Landscape non-overlapping 3-column stage
                                val zoneOuterGap = 6.dp
                                val centerW = when {
                                    showTouchpad -> (stageW * 0.25f).coerceIn(148.dp, 224.dp)
                                    overlayMode -> (stageW * 0.22f).coerceIn(136.dp, 196.dp)
                                    else -> (stageW * 0.16f).coerceIn(96.dp, 160.dp)
                                }
                                val sideW = ((stageW - centerW - zoneOuterGap * 2) / 2f).coerceAtLeast(120.dp)
                                val innerGap = if (sideW < 260.dp) 6.dp else 10.dp
                                val l3InlineReserve = 52.dp

                                val placeL3Inline = useAsymmetricLayout && showL3R3 &&
                                    (sideW - l3InlineReserve - innerGap - 129.dp) >= 88.dp
                                val verticalL3Reserve = if (showL3R3 && !placeL3Inline) 54.dp else 0.dp

                                val sideContentW = (sideW - (if (placeL3Inline) l3InlineReserve else 0.dp) - innerGap)
                                    .coerceAtLeast(110.dp)

                                val maxClusterBtnByHeight = ((stageH - 6.dp) / 2.68f).coerceAtLeast(48.dp)
                                val desiredClusterBtn = (50.dp * safeScale).coerceIn(48.dp, 58.dp)
                                val maxClusterBtnByWidth = ((sideContentW - 84.dp) / 2.68f).coerceAtLeast(48.dp)
                                val clusterBtnSize = minOf(desiredClusterBtn, maxClusterBtnByHeight, maxClusterBtnByWidth)
                                    .coerceAtLeast(48.dp)
                                val clusterSpan = clusterBtnSize * 2.68f

                                val maxStickByWidth = (sideContentW - clusterSpan).coerceAtLeast(78.dp)
                                val maxStickByHeight = (stageH - verticalL3Reserve - 6.dp).coerceAtLeast(78.dp)
                                val desiredStick = (120.dp * safeScale).coerceIn(88.dp, 148.dp)
                                val baseStickSize = minOf(desiredStick, maxStickByWidth, maxStickByHeight)
                                val stickSize = if (freeSticksEnabled) {
                                    minOf(baseStickSize, (maxStickByWidth - 24.dp).coerceAtLeast(82.dp))
                                } else {
                                    baseStickSize
                                }
                                val landscapeFreeZoneW = if (freeSticksEnabled) {
                                    (maxStickByWidth - 6.dp).coerceAtLeast(stickSize).coerceAtMost(stickSize + 52.dp)
                                } else {
                                    stickSize
                                }
                                val landscapeFreeZoneH = if (freeSticksEnabled) {
                                    (stageH - verticalL3Reserve - 6.dp).coerceAtLeast(stickSize).coerceAtMost(stickSize + 52.dp)
                                } else {
                                    stickSize
                                }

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
                                                            stickyLocked = gamepadState.l3StickyLocked,
                                                            onPressChanged = { p -> if (p) gamepadState.toggleStickClickSticky(true) },
                                                            modifier = Modifier
                                                                .size(48.dp)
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
                                                                stickyLocked = gamepadState.l3StickyLocked,
                                                                onPressChanged = { p -> if (p) gamepadState.toggleStickClickSticky(true) },
                                                                modifier = Modifier
                                                                    .width(60.dp)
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

                                    // Center column: Touchpad (real 2.05:1 ratio) + Macros + Readouts (+ compact overlay header)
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
                                                        modifier = Modifier.testTag("fullscreen_gamepad_style_toggle_chip")
                                                    )
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        GyroToggleChip(
                                                            enabled = gyroEnabled,
                                                            available = hasGyro,
                                                            onToggle = onToggleGyro,
                                                            showLabel = false,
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
                                            systemButtonsRow(Modifier.fillMaxWidth(), true)
                                        }
                                        if (showTouchpad) {
                                            val maxPadH = (stageH * 0.44f).coerceIn(58.dp, 106.dp)
                                            if (dualTouchpads) {
                                                val eachW = ((centerW - 8.dp) / 2f).coerceAtLeast(52.dp)
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.testTag("fullscreen_steam_deck_dual_touchpads")
                                                ) {
                                                    DualSenseTouchpadSurface(
                                                        hapticsEnabled = hapticsEnabled,
                                                        onMove = onTouchpadMove,
                                                        onClick = onTouchpadClick,
                                                        modifier = Modifier
                                                            .width(eachW)
                                                            .height(maxPadH.coerceAtMost(eachW * 1.1f))
                                                            .testTag("fullscreen_dualsense_touchpad")
                                                    )
                                                    DualSenseTouchpadSurface(
                                                        hapticsEnabled = hapticsEnabled,
                                                        onMove = onTouchpadMove,
                                                        onClick = onTouchpadClick,
                                                        modifier = Modifier
                                                            .width(eachW)
                                                            .height(maxPadH.coerceAtMost(eachW * 1.1f))
                                                            .testTag("fullscreen_steam_deck_touchpad_right")
                                                    )
                                                }
                                            } else {
                                                val padW = minOf(centerW, maxPadH * 2.05f).coerceAtLeast(118.dp)
                                                DualSenseTouchpadSurface(
                                                    hapticsEnabled = hapticsEnabled,
                                                    onMove = onTouchpadMove,
                                                    onClick = onTouchpadClick,
                                                    modifier = Modifier
                                                        .width(padW)
                                                        .aspectRatio(2.05f)
                                                        .testTag("fullscreen_dualsense_touchpad")
                                                )
                                            }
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
                                                        stickyLocked = gamepadState.r3StickyLocked,
                                                        onPressChanged = { p -> if (p) gamepadState.toggleStickClickSticky(false) },
                                                        modifier = Modifier
                                                            .size(48.dp)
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
                                                            stickyLocked = gamepadState.r3StickyLocked,
                                                            onPressChanged = { p -> if (p) gamepadState.toggleStickClickSticky(false) },
                                                            modifier = Modifier
                                                                .width(60.dp)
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
        }
    }
}
