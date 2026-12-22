package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import com.example.ui.icons.filled.DarkMode
import com.example.ui.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Home
import com.example.ui.icons.filled.SwapHoriz
import com.example.ui.icons.filled.Tune
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.experimental.controller.ControllerFamily
import com.example.experimental.controller.ControllerLayouts
import com.example.experimental.controller.FullscreenContext
import com.example.experimental.controller.LayoutPreset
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
    onToggleRotate: (() -> Unit)? = null,
    landscapeLocked: Boolean = false,
    onExitFullScreen: () -> Unit,
    overlayMode: Boolean = false,
    overlayHeaderContent: (@Composable () -> Unit)? = null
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

    CompositionLocalProvider(
        LocalControllerVibrationIntensity provides vibrationIntensity.coerceIn(0.2f, 1.0f)
    ) {
        val mode = if (overlayMode) FullscreenContext.STREAM else FullscreenContext.CONTROL
        val prefs = LocalContext.current.getSharedPreferences("layoutLab", 0)
        val slot = "$mode.$gamepadStyle.$hidProfile"
        var selected by remember(slot) { mutableStateOf(prefs.getString(slot, "CLASSIC")) }
        var hidden by remember(slot) { mutableStateOf(false) }
        var editing by remember(slot, selected) { mutableStateOf(false) }
        var menu by remember { mutableStateOf(false) }
        val preset = LayoutPreset.entries.firstOrNull { it.name == selected }
        if (!isSpecialistStage && hidProfile != HidControllerProfile.ADVANCED_GAMEPAD && preset != null && !editLayoutMode) {
            val family = if (selected == "RETRO") ControllerFamily.PLATFORMER
            else ControllerFamily.entries.firstOrNull { it.name == gamepadStyle.name } ?: ControllerFamily.XBOX
            val layout = remember(slot, preset, useAsymmetricLayout, showTouchpad, showL3R3) {
                ControllerLayouts.create(family, mode, preset, useAsymmetricLayout, showTouchpad, showL3R3)
            }
            val group = "$slot.$preset.$useAsymmetricLayout."
            val moved = remember(group) { mutableStateMapOf<String, Offset>() }
            DisposableEffect(gamepadState, group, editing, hidden) {
                onDispose { gamepadState.resetAll() }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .safeDrawingPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        TextButton(
                            onClick = { menu = true },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("layout_preset_menu_btn")
                        ) {
                            Text("${family.displayName} ▾")
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            (LayoutPreset.entries.map { it.name } + "Legacy").forEach { name ->
                                val itemLabel = if (name == "RETRO") "Platformer" else name.replace('_', ' ')
                                DropdownMenuItem(
                                    text = { Text(itemLabel) },
                                    onClick = {
                                        selected = name
                                        prefs.edit().putString(slot, name).apply()
                                        menu = false
                                        hidden = false
                                    }
                                )
                            }
                        }
                    }
                    TextButton(
                        onClick = { hidden = !hidden },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("layout_hide_toggle_btn")
                    ) {
                        Text(if (hidden) "Restore" else "Hide")
                    }
                    if (!hidden) {
                        TextButton(
                            onClick = { editing = !editing },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("layout_move_toggle_btn")
                        ) {
                            Text(if (editing) "Done" else "Move")
                        }
                        if (editing) {
                            TextButton(
                                onClick = {
                                    val editor = prefs.edit()
                                    prefs.all.keys.filter { it.startsWith(group) }.forEach { editor.remove(it) }
                                    editor.apply()
                                    moved.clear()
                                    editing = false
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("layout_reset_btn")
                            ) {
                                Text("Reset")
                            }
                        }
                        TextButton(
                            onClick = onCycleStyle,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Style") }
                        TextButton(
                            onClick = onOpenCustomize,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Settings") }
                    }
                    if (onToggleRotate != null) {
                        IconButton(
                            onClick = onToggleRotate,
                            modifier = Modifier.testTag("fullscreen_rotate_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ScreenRotation,
                                contentDescription = "Rotate full screen",
                                tint = if (landscapeLocked) MaterialTheme.colorScheme.primary else if (amoledBlack) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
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
                            tint = if (amoledBlack) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (overlayMode) overlayHeaderContent?.invoke()
                if (!hidden) BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val w = maxWidth
                    val h = maxHeight
                    val px = constraints.maxWidth.coerceAtLeast(1)
                    val py = constraints.maxHeight.coerceAtLeast(1)
                    layout.controls.forEach { base ->
                        key(group, base.id) {
                            val id = base.id
                            val pos = moved[id] ?: Offset(
                                prefs.getFloat(group + id + "x", base.x),
                                prefs.getFloat(group + id + "y", base.y)
                            )
                            val c = ControllerLayouts.adjust(
                                base, pos.x, pos.y, 1f,
                                safeOpacity * layout.opacity,
                                false, overlayMode
                            )
                            val size = minOf(w * c.width, h * c.height) * safeScale.coerceIn(0.65f, 1f)
                            val left = id.startsWith("L")
                            val accent = if (left) palette.leftAccent else palette.rightAccent
                            val place = Modifier
                                .absoluteOffset(w * c.x, h * c.y)
                                .size(w * c.width, h * c.height)
                            if (editing) {
                                Box(
                                    place
                                        .background(accent.copy(alpha = 0.55f))
                                        .pointerInput(px, py) {
                                            var x = c.x
                                            var y = c.y
                                            fun save() {
                                                val p = ControllerLayouts.adjust(base, x, y, 1f, 1f, true, overlayMode)
                                                x = p.x
                                                y = p.y
                                                moved[id] = Offset(x, y)
                                                prefs.edit()
                                                    .putFloat(group + id + "x", x)
                                                    .putFloat(group + id + "y", y)
                                                    .apply()
                                            }
                                            detectDragGestures(
                                                onDragEnd = { save() },
                                                onDragCancel = { save() }
                                            ) { change, delta ->
                                                change.consume()
                                                x += delta.x / px
                                                y += delta.y / py
                                                moved[id] = Offset(x, y)
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) { Text(id) }
                            } else Box(place.alpha(c.opacity), contentAlignment = Alignment.Center) {
                                when {
                                    id == "D-pad" -> DpadCluster(
                                        hat = gamepadState.hat,
                                        onHatChanged = { gamepadState.updateHat(it) },
                                        buttonSize = size / 2.7f,
                                        hapticsEnabled = hapticsEnabled,
                                        accent = palette.leftAccent,
                                        armCornerDp = palette.dpadCornerDp
                                    )
                                    id == "ABXY" -> AbxyCluster(
                                        buttonsMask = gamepadState.buttonsMask,
                                        onAbxyMaskChanged = { gamepadState.updateAbxyMask(it) },
                                        buttonSize = size / 2.7f,
                                        hapticsEnabled = hapticsEnabled,
                                        gamepadStyle = gamepadStyle,
                                        holdLockEnabled = abxyHoldLockEnabled
                                    )
                                    id.startsWith("Touch") -> DualSenseTouchpadSurface(
                                        hapticsEnabled = hapticsEnabled,
                                        onMove = onTouchpadMove,
                                        onClick = onTouchpadClick,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    id == "LS" || id == "RS" -> AnalogStickPad(
                                        label = id,
                                        accent = accent,
                                        size = size,
                                        freeStick = freeSticksEnabled,
                                        hapticsEnabled = hapticsEnabled,
                                        stickClickEnabled = stickClickL3R3Enabled,
                                        stickClickLocked = if (left) gamepadState.l3StickyLocked else gamepadState.r3StickyLocked,
                                        onStickClickTap = { pulseStickClick(left) },
                                        onStickClickDoubleTap = { gamepadState.toggleStickClickSticky(left) },
                                        onAxisChanged = { x, y ->
                                            if (left) gamepadState.updateLeftStick(x, y)
                                            else gamepadState.updateRightStick(x, y)
                                        }
                                    )
                                    else -> {
                                        val index = listOf("A", "B", "X", "Y", "L1", "R1", "L2", "R2", "Select", "Start", "L3", "R3", "Home").indexOf(id)
                                        if (index < 0) return@Box
                                        val bit = 1 shl index
                                        val adb = listOf(96, 97, 99, 100, 102, 103, 104, 105, 109, 108, 106, 107, 3)[index]
                                        val label = with(gamepadStyle) {
                                            listOf(
                                                bottomLabel, rightLabel, leftLabel, topLabel,
                                                l1Label, r1Label, l2Label, r2Label,
                                                selectShortLabel, startShortLabel, "L3", "R3", "Home"
                                            )[index]
                                        }
                                        if (effectiveAnalogTriggers && index in 6..7) {
                                            AnalogTriggerSlider(
                                                label = label,
                                                value = (if (left) gamepadState.leftTrigger16 else gamepadState.rightTrigger16) / 65535f,
                                                fillFromRight = left,
                                                accent = accent,
                                                hapticsEnabled = hapticsEnabled,
                                                onValueChanged = { gamepadState.setAnalogTrigger(left, it) },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            HoldablePadButton(
                                                label = label,
                                                pressed = (gamepadState.buttonsMask and bit) != 0,
                                                accent = accent,
                                                onPressChanged = { gamepadState.setButton(bit, adb, it) },
                                                modifier = Modifier.fillMaxSize(),
                                                hapticsEnabled = hapticsEnabled
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            return@CompositionLocalProvider
        }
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
                            if (onToggleRotate != null) {
                                IconButton(
                                    onClick = onToggleRotate,
                                    modifier = Modifier.testTag("fullscreen_rotate_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ScreenRotation,
                                        contentDescription = "Rotate full screen",
                                        tint = if (landscapeLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = onToggleAmoled,
                                modifier = Modifier.testTag("fullscreen_gamepad_amoled_button").testTag("fullscreen_amoled_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DarkMode,
                                    contentDescription = "Toggle AMOLED Black background",
                                    tint = if (amoledBlack) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onExitFullScreen,
                                modifier = Modifier.testTag("fullscreen_gamepad_exit_button").testTag("fullscreen_exit_btn")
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
                        buttonBoxLabels = buttonBoxLabels,
                        onRenameButtonBoxLabel = onRenameButtonBoxLabel,
                        onSendWheelReport = onSendWheelReport,
                        onSendFlightReport = onSendFlightReport,
                        onSendMotionReport = onSendMotionReport,
                        onSendButtonBoxReport = onSendButtonBoxReport,
                        onResetSpecialized = onResetSpecialized
                    )
                }
            } else {
                if (selected == "Legacy") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                selected = "CLASSIC"
                                prefs.edit().remove(slot).apply()
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("layout_return_from_legacy_btn")
                        ) {
                            Text("Layouts")
                        }
                    }
                }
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
