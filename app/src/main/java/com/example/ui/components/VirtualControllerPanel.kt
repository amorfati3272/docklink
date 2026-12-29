package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import com.example.ui.icons.filled.ExpandLess
import com.example.ui.icons.filled.ExpandMore
import com.example.ui.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Home
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.Tune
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
    onSelectStyle: ((GamepadStyle) -> Unit)? = null,
    onToggleGyro: () -> Unit = {},
    onTouchpadMove: (dx: Int, dy: Int) -> Unit = { _, _ -> },
    onTouchpadClick: () -> Unit = {},
    macros: List<GamepadComboMacro> = emptyList(),
    onOpenCustomize: () -> Unit = {},
    onEnterFullScreenLandscape: (() -> Unit)? = null,
    showToolbar: Boolean = true,
    isStreamMidPanel: Boolean = false,
    dsuServerRunning: Boolean = false,
    dsuPort: Int = 26760,
    modifier: Modifier = Modifier
) {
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
    val pulseStickClick = runtime.pulseStickClick
    val hasGyro = runtime.hasGyro
    val palette = runtime.palette
    val useAsymmetricLayout = runtime.useAsymmetricLayout
    val showTouchpad = runtime.showTouchpad
    val effectiveAnalogTriggers = runtime.effectiveAnalogTriggers
    val stageCenterColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val stageEdgeColor = MaterialTheme.colorScheme.surfaceContainerLow
    val stageAccent = palette.stageBorderTint
    val dotGridColor = MaterialTheme.colorScheme.outlineVariant
    var dragGuideState by remember(editLayoutMode) { mutableStateOf(GamepadDragGuideState()) }
    var styleDrawerExpanded by remember { mutableStateOf(false) }
    val updateControlOffset = runtime.updateControlOffset

    val activeSurface = resolveControllerSurface(
        isFullScreen = false,
        isPortrait = true,
        isStreamMidPanel = isStreamMidPanel
    )
    val surfaceSpec = activeSurface.spec()

    val gyroDrivenStick = if (gyroEnabled && hasGyro && !isSpecialistStage && gyroTarget == GamepadGyroTarget.RIGHT_STICK) "R" else null
    val gyroTargetLabel = if (gyroTarget == GamepadGyroTarget.ADVANCED_AXES) "Slider / Dial" else "Right Stick"

    val skinContext = androidx.compose.ui.platform.LocalContext.current
    val activeSkin = ControllerSkinState.current(skinContext)
    val tactilePressEnabled = ControllerSkinState.tactilePressEnabled(skinContext)
    CompositionLocalProvider(
        LocalControllerVibrationIntensity provides vibrationIntensity.coerceIn(0.2f, 1.0f),
        LocalControllerSurface provides activeSurface,
        LocalControllerSkin provides activeSkin,
        LocalControllerTactilePress provides tactilePressEnabled,
        LocalGamepadStyle provides gamepadStyle,
        LocalGyroDrivenStickLabel provides gyroDrivenStick
    ) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .alpha(safeOpacity)
            .testTag(if (isStreamMidPanel) "virtual_controller_stream_mid_panel" else "virtual_controller_pinned_panel")
    ) {
        val totalPanelH = maxHeight
        val dynamicRowVisualH = when {
            totalPanelH >= 520.dp -> 44.dp
            totalPanelH >= 420.dp -> 40.dp
            else -> (32.dp + ((totalPanelH - 280.dp) * 0.057f)).coerceIn(32.dp, 40.dp)
        }
        val dynamicRowTouchH = if (totalPanelH < 360.dp) 42.dp else 48.dp
        val outerGap = when {
            totalPanelH < 340.dp -> 0.dp
            isStreamMidPanel -> 2.dp
            else -> 6.dp
        }
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(outerGap)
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
            } else if (showToolbar) Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSpecialistStage) {
                        Surface(
                            onClick = onOpenCustomize,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("gamepad_profile_badge_chip")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(if (isBluetoothHid) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary)
                                )
                                Text(
                                    text = if (hidProfile == HidControllerProfile.BUTTON_BOX) {
                                        if (tapDeckLanes in listOf(4, 6)) "Tap Deck ($tapDeckLanes)" else "${hidProfile.title} ($buttonBoxCount)"
                                    } else {
                                        hidProfile.title
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        // Top-style dropdown selector for Xbox / DualSense / Nintendo
                        Surface(
                            onClick = { styleDrawerExpanded = !styleDrawerExpanded },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                if (styleDrawerExpanded) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("gamepad_style_dropdown_toggle")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(if (isBluetoothHid) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = gamepadStyle.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${gamepadStyle.bottomLabel}${gamepadStyle.rightLabel}${gamepadStyle.leftLabel}${gamepadStyle.topLabel} · ${gamepadStyle.l2Label}/${gamepadStyle.r2Label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = if (styleDrawerExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                    contentDescription = if (styleDrawerExpanded) "Collapse controller style menu" else "Expand controller style menu",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        // Icon-only Gyro toggle button
                        GyroToggleChip(
                            enabled = gyroEnabled,
                            available = hasGyro,
                            onToggle = onToggleGyro,
                            showLabel = false,
                            modifier = Modifier.testTag("gamepad_gyro_toggle_chip")
                        )
                    }
                    // Icon-only Tune / Customize button
                    Surface(
                        onClick = onOpenCustomize,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .widthIn(min = 48.dp)
                            .heightIn(min = 48.dp)
                            .testTag("gamepad_customize_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = stringResource(R.string.cd_customize_gamepad),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (onEnterFullScreenLandscape != null) {
                        Surface(
                            onClick = onEnterFullScreenLandscape,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .widthIn(min = 48.dp)
                                .heightIn(min = 48.dp)
                                .testTag("gamepad_fullscreen_landscape_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Fullscreen,
                                    contentDescription = stringResource(R.string.gamepad_landscape_button),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Inline animated dropdown tray for Xbox / DualSense / Nintendo selection
                AnimatedVisibility(
                    visible = styleDrawerExpanded && !isSpecialistStage,
                    enter = DockMotion.panelEnter,
                    exit = DockMotion.panelExit
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gamepad_style_dropdown_drawer")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GamepadStyle.entries.forEach { style ->
                                val selected = style == gamepadStyle
                                Surface(
                                    onClick = {
                                        if (onSelectStyle != null) {
                                            onSelectStyle(style)
                                        } else if (!selected) {
                                            onCycleStyle()
                                        }
                                        styleDrawerExpanded = false
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("gamepad_style_option_${style.id}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        Text(
                                            text = style.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${style.bottomLabel}${style.rightLabel}${style.leftLabel}${style.topLabel} · ${style.l2Label}/${style.r2Label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (gyroEnabled && hasGyro && !isSpecialistStage && !isStreamMidPanel && !editLayoutMode) {
                GyroActiveStatusBanner(
                    targetLabel = gyroTargetLabel,
                    dsuRunning = dsuServerRunning,
                    dsuPort = dsuPort,
                    onTapAction = onOpenCustomize,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                )
            }

            // 1b. Pinned Top System Bar (matches Media's Prev | Play-Pause | Next bar above the stage card)
            if (!isSpecialistStage && !editLayoutMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HoldablePadButton(
                        label = gamepadStyle.selectLabel,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_SELECT) != 0,
                        accent = MaterialTheme.colorScheme.primary,
                        cornerRadiusDp = 24,
                        hapticsEnabled = hapticsEnabled,
                        visualHeight = dynamicRowVisualH,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, p) },
                        modifier = Modifier
                            .weight(1f)
                            .height(dynamicRowTouchH)
                            .testTag("gamepad_btn_select")
                    )
                    HoldablePadButton(
                        label = "HOME",
                        icon = Icons.Filled.Home,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_HOME) != 0,
                        accent = MaterialTheme.colorScheme.secondary,
                        cornerRadiusDp = 24,
                        hapticsEnabled = hapticsEnabled,
                        visualHeight = dynamicRowVisualH,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_HOME, 3, p) },
                        modifier = Modifier
                            .weight(1.15f)
                            .height(dynamicRowTouchH)
                            .testTag("gamepad_btn_home")
                    )
                    HoldablePadButton(
                        label = gamepadStyle.startLabel,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_START) != 0,
                        accent = MaterialTheme.colorScheme.primary,
                        cornerRadiusDp = 24,
                        hapticsEnabled = hapticsEnabled,
                        visualHeight = dynamicRowVisualH,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_START, 108, p) },
                        modifier = Modifier
                            .weight(1f)
                            .height(dynamicRowTouchH)
                            .testTag("gamepad_btn_start")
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
                            .padding(horizontal = surfaceSpec.stagePaddingH, vertical = surfaceSpec.stagePaddingV)
                    ) {
                        if (isSpecialistStage) {
                            SharedSpecialistControllerStage(
                                hidProfile = hidProfile,
                                isFullScreen = false,
                                hapticsEnabled = hapticsEnabled,
                                showReadouts = showReadouts,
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
                        } else if (isStandaloneCustomGeometry(geometryLayout)) {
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
                        } else {
                                val stageMaxWidth = maxWidth
                                val stageMaxHeight = maxHeight
                                val compactHeight = maxHeight < 460.dp || (showTouchpad && maxHeight < 520.dp)
                                val touchpadBudget = if (showTouchpad) (if (maxHeight < 360.dp) 48.dp else 68.dp) else 0.dp
                                val remainingBodyH = (maxHeight - dynamicRowTouchH - touchpadBudget - 8.dp).coerceAtLeast(140.dp)
                                val tightScale = (remainingBodyH / 290.dp).coerceIn(0.76f, 1.0f)
                                val dpadSize = ((48.dp * safeScale) * tightScale).coerceIn(36.dp, 54.dp)
                                val abxySize = (((if (compactHeight) 48.dp else 50.dp) * safeScale) * tightScale).coerceIn(36.dp, 54.dp)
                                val baseStick = when {
                                    remainingBodyH < 210.dp -> 68.dp
                                    remainingBodyH < 260.dp -> 78.dp
                                    showTouchpad && maxHeight < 460.dp -> 82.dp
                                    maxHeight < 360.dp -> 84.dp
                                    maxHeight < 440.dp -> 96.dp
                                    else -> 112.dp
                                }
                                val rawStickSize = (baseStick * safeScale).coerceIn(62.dp, 144.dp)
                                val stickSize = if (useAsymmetricLayout && showL3R3) {
                                    val maxSideBySideStick = (maxWidth - abxySize * 2.55f - 64.dp).coerceAtLeast(62.dp)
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
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = if (geometryLayout == GamepadGeometryLayout.SPLIT_TABLET) 2.dp else 0.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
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
                                            buttonHeight = dynamicRowTouchH,
                                            visualHeight = dynamicRowVisualH,
                                            triggerWeight = 1.55f,
                                            bumperWeight = 0.75f,
                                            testTagPrefix = "gamepad",
                                            modifier = Modifier.weight(1f)
                                        )
                                        SharedShoulderTriggerGroup(
                                            isLeft = false,
                                            gamepadState = gamepadState,
                                            gamepadStyle = gamepadStyle,
                                            effectiveAnalogTriggers = effectiveAnalogTriggers,
                                            hapticsEnabled = hapticsEnabled,
                                            buttonHeight = dynamicRowTouchH,
                                            visualHeight = dynamicRowVisualH,
                                            triggerWeight = 1.55f,
                                            bumperWeight = 0.75f,
                                            testTagPrefix = "gamepad",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    val safeMaxX = (stageMaxWidth.value * 0.24f).coerceIn(28f, 110f)
                                    val safeMaxY = (stageMaxHeight.value * 0.22f).coerceIn(24f, 96f)

                                    if (showTouchpad) {
                                        val maxPadH = if (compactHeight) 68.dp else 90.dp
                                        if (dualTouchpads) {
                                            val pairMaxW = (stageMaxWidth - 28.dp).coerceAtLeast(120.dp)
                                            val eachW = ((pairMaxW - 10.dp) / 2f).coerceAtMost(maxPadH * 1.15f)
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .align(Alignment.CenterHorizontally)
                                                    .editableControlSlot(
                                                        controlId = GamepadControlIds.TOUCHPAD,
                                                        editMode = editLayoutMode,
                                                        offset = controlOffsets[GamepadControlIds.TOUCHPAD] ?: GamepadControlOffset(),
                                                        maxOffsetXDp = safeMaxX * 0.6f,
                                                        maxOffsetYDp = safeMaxY,
                                                        onOffsetChange = updateControlOffset,
                                                        onDragGuideChange = { dragGuideState = it }
                                                    )
                                                    .testTag("steam_deck_dual_touchpads")
                                            ) {
                                                DualSenseTouchpadSurface(
                                                    hapticsEnabled = hapticsEnabled,
                                                    onMove = onTouchpadMove,
                                                    onClick = onTouchpadClick,
                                                    modifier = Modifier
                                                        .width(eachW)
                                                        .height(maxPadH.coerceAtMost(eachW * 0.95f))
                                                        .testTag("dualsense_touchpad")
                                                )
                                                DualSenseTouchpadSurface(
                                                    hapticsEnabled = hapticsEnabled,
                                                    onMove = onTouchpadMove,
                                                    onClick = onTouchpadClick,
                                                    modifier = Modifier
                                                        .width(eachW)
                                                        .height(maxPadH.coerceAtMost(eachW * 0.95f))
                                                        .testTag("steam_deck_touchpad_right")
                                                )
                                            }
                                        } else {
                                            val padW = minOf(stageMaxWidth - 24.dp, maxPadH * 2.05f).coerceAtLeast(110.dp)
                                            DualSenseTouchpadSurface(
                                                hapticsEnabled = hapticsEnabled,
                                                onMove = onTouchpadMove,
                                                onClick = onTouchpadClick,
                                                modifier = Modifier
                                                    .align(Alignment.CenterHorizontally)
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
                                                    .testTag("dualsense_touchpad")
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
                                                        stickyLocked = gamepadState.l3StickyLocked,
                                                        onPressChanged = { p -> if (p) gamepadState.toggleStickClickSticky(true) },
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
                                                        stickyLocked = gamepadState.r3StickyLocked,
                                                        onPressChanged = { p -> if (p) gamepadState.toggleStickClickSticky(false) },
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
                                                            stickyLocked = gamepadState.l3StickyLocked,
                                                            onPressChanged = { p -> if (p) gamepadState.toggleStickClickSticky(true) },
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
                                                            stickyLocked = gamepadState.r3StickyLocked,
                                                            onPressChanged = { p -> if (p) gamepadState.toggleStickClickSticky(false) },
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
                                                            stickyLocked = gamepadState.l3StickyLocked,
                                                            onPressChanged = { p -> if (p) gamepadState.toggleStickClickSticky(true) },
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
                                                            stickyLocked = gamepadState.r3StickyLocked,
                                                            onPressChanged = { p -> if (p) gamepadState.toggleStickClickSticky(false) },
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

                    if (editLayoutMode && !isSpecialistStage) {
                        GamepadSnapGuidesOverlay(
                            guideState = dragGuideState,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

        }
    }
    }
}
