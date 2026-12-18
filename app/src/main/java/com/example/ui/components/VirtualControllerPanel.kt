package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.model.GamepadComboMacro
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.MeshEmerald
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.TelemetryAmber
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Shared state holder for the Virtual Controller so portrait and full-screen landscape
 * modes drive the exact same HID Gamepad Report ID 4 & Wireless ADB keyevent pipeline.
 */
class VirtualGamepadControllerState(
    private val isBluetoothHidProvider: () -> Boolean,
    private val onSendHidGamepad: (buttonsMask: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int) -> Unit,
    private val onResetHidGamepad: () -> Unit,
    private val onSendAdbKey: (Int) -> Unit
) {
    var buttonsMask by mutableIntStateOf(0)
        private set
    var hat by mutableIntStateOf(BluetoothHidController.GAMEPAD_HAT_CENTER)
        private set
    var leftX by mutableIntStateOf(0)
        private set
    var leftY by mutableIntStateOf(0)
        private set
    var rightX by mutableIntStateOf(0)
        private set
    var rightY by mutableIntStateOf(0)
        private set

    private var lastAdbStickDir: Int = -1

    fun setButton(buttonBit: Int, adbKeyCode: Int, pressed: Boolean) {
        val next = if (pressed) buttonsMask or buttonBit else buttonsMask and buttonBit.inv()
        if (next == buttonsMask) return
        buttonsMask = next
        if (isBluetoothHidProvider()) {
            emitHid()
        } else if (pressed) {
            onSendAdbKey(adbKeyCode)
        }
    }

    fun setMacroMask(mask: Int, adbKeys: List<Int>, pressed: Boolean) {
        val next = if (pressed) buttonsMask or mask else buttonsMask and mask.inv()
        if (next == buttonsMask) return
        buttonsMask = next
        if (isBluetoothHidProvider()) {
            emitHid()
        } else if (pressed) {
            adbKeys.forEach { onSendAdbKey(it) }
        }
    }

    fun updateAbxyMask(abxyMask: Int) {
        val cleanAbxy = abxyMask and ABXY_BITS_MASK
        val prevAbxy = buttonsMask and ABXY_BITS_MASK
        if (cleanAbxy == prevAbxy) return
        val newlyPressed = cleanAbxy and prevAbxy.inv()
        buttonsMask = (buttonsMask and ABXY_BITS_MASK.inv()) or cleanAbxy
        if (isBluetoothHidProvider()) {
            emitHid()
        } else if (newlyPressed != 0) {
            if ((newlyPressed and BluetoothHidController.GAMEPAD_BTN_A) != 0) onSendAdbKey(96)
            if ((newlyPressed and BluetoothHidController.GAMEPAD_BTN_B) != 0) onSendAdbKey(97)
            if ((newlyPressed and BluetoothHidController.GAMEPAD_BTN_X) != 0) onSendAdbKey(99)
            if ((newlyPressed and BluetoothHidController.GAMEPAD_BTN_Y) != 0) onSendAdbKey(100)
        }
    }

    fun updateHat(newHat: Int) {
        if (newHat == hat) return
        hat = newHat
        if (isBluetoothHidProvider()) {
            emitHid()
        } else {
            val adbKey = when (newHat) {
                BluetoothHidController.GAMEPAD_HAT_UP,
                BluetoothHidController.GAMEPAD_HAT_UP_RIGHT,
                BluetoothHidController.GAMEPAD_HAT_UP_LEFT -> 19 // DPAD_UP
                BluetoothHidController.GAMEPAD_HAT_DOWN,
                BluetoothHidController.GAMEPAD_HAT_DOWN_RIGHT,
                BluetoothHidController.GAMEPAD_HAT_DOWN_LEFT -> 20 // DPAD_DOWN
                BluetoothHidController.GAMEPAD_HAT_LEFT -> 21 // DPAD_LEFT
                BluetoothHidController.GAMEPAD_HAT_RIGHT -> 22 // DPAD_RIGHT
                else -> -1
            }
            if (adbKey != -1) {
                onSendAdbKey(adbKey)
            }
        }
    }

    fun setDpad(directionHat: Int, adbKeyCode: Int, pressed: Boolean) {
        val nextHat = if (pressed) directionHat else BluetoothHidController.GAMEPAD_HAT_CENTER
        if (nextHat == hat) return
        hat = nextHat
        if (isBluetoothHidProvider()) {
            emitHid()
        } else if (pressed) {
            onSendAdbKey(adbKeyCode)
        }
    }

    fun updateLeftStick(normX: Float, normY: Float) {
        val ix = (normX.coerceIn(-1f, 1f) * 127f).roundToInt()
        val iy = (normY.coerceIn(-1f, 1f) * 127f).roundToInt()
        if (ix == leftX && iy == leftY) return
        leftX = ix
        leftY = iy
        if (isBluetoothHidProvider()) {
            emitHid()
        } else {
            val dirKey = when {
                normY < -0.65f -> 19 // DPAD_UP
                normY > 0.65f -> 20  // DPAD_DOWN
                normX < -0.65f -> 21 // DPAD_LEFT
                normX > 0.65f -> 22  // DPAD_RIGHT
                else -> -1
            }
            if (dirKey != lastAdbStickDir) {
                lastAdbStickDir = dirKey
                if (dirKey != -1) onSendAdbKey(dirKey)
            }
        }
    }

    fun updateRightStick(normX: Float, normY: Float) {
        val ix = (normX.coerceIn(-1f, 1f) * 127f).roundToInt()
        val iy = (normY.coerceIn(-1f, 1f) * 127f).roundToInt()
        if (ix == rightX && iy == rightY) return
        rightX = ix
        rightY = iy
        if (isBluetoothHidProvider()) {
            emitHid()
        }
    }

    fun resetAll() {
        buttonsMask = 0
        hat = BluetoothHidController.GAMEPAD_HAT_CENTER
        leftX = 0
        leftY = 0
        rightX = 0
        rightY = 0
        lastAdbStickDir = -1
        onResetHidGamepad()
    }

    private fun emitHid() {
        onSendHidGamepad(buttonsMask, hat, leftX, leftY, rightX, rightY)
    }

    companion object {
        const val ABXY_BITS_MASK = BluetoothHidController.GAMEPAD_BTN_A or
            BluetoothHidController.GAMEPAD_BTN_B or
            BluetoothHidController.GAMEPAD_BTN_X or
            BluetoothHidController.GAMEPAD_BTN_Y
    }
}

@Composable
fun rememberVirtualGamepadState(
    isBluetoothHid: Boolean,
    onSendHidGamepad: (buttonsMask: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int) -> Unit,
    onResetHidGamepad: () -> Unit,
    onSendAdbKey: (Int) -> Unit
): VirtualGamepadControllerState {
    val latestIsHid by rememberUpdatedState(isBluetoothHid)
    val latestSendHid by rememberUpdatedState(onSendHidGamepad)
    val latestResetHid by rememberUpdatedState(onResetHidGamepad)
    val latestSendAdb by rememberUpdatedState(onSendAdbKey)

    val state = remember {
        VirtualGamepadControllerState(
            isBluetoothHidProvider = { latestIsHid },
            onSendHidGamepad = { b, h, lx, ly, rx, ry -> latestSendHid(b, h, lx, ly, rx, ry) },
            onResetHidGamepad = { latestResetHid() },
            onSendAdbKey = { key -> latestSendAdb(key) }
        )
    }

    DisposableEffect(Unit) {
        onDispose { state.resetAll() }
    }

    return state
}

@Composable
fun VirtualControllerPanel(
    gamepadState: VirtualGamepadControllerState,
    isBluetoothHid: Boolean,
    controlScale: Float = 1.0f,
    controlOpacity: Float = 1.0f,
    hapticsEnabled: Boolean = true,
    macros: List<GamepadComboMacro> = emptyList(),
    onOpenCustomize: () -> Unit = {},
    onEnterFullScreenLandscape: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeScale = controlScale.coerceIn(0.8f, 1.25f)
    val safeOpacity = controlOpacity.coerceIn(0.4f, 1.0f)
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxSize()
            .alpha(safeOpacity)
            .testTag("virtual_controller_pinned_panel")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Background touch sink: absorbs stray drags in dead space between buttons/sticks
            // so thumbs never cause accidental scroll or gesture slip.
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

            androidx.compose.foundation.layout.BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                val compactHeight = maxHeight < 490.dp
                val dpadSize = (48.dp * safeScale).coerceAtLeast(48.dp)
                val abxySize = ((if (compactHeight) 48.dp else 50.dp) * safeScale).coerceAtLeast(48.dp)
                val baseStick = when {
                    maxHeight < 440.dp -> 96.dp
                    maxHeight < 500.dp -> 108.dp
                    else -> 118.dp
                }
                val stickSize = (baseStick * safeScale).coerceIn(84.dp, 148.dp)

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Compact Top Bar: Mode Pill + Full-Screen Landscape Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SportsEsports,
                                contentDescription = null,
                                tint = SignalCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            TelemetryPill(
                                label = if (isBluetoothHid) "BT HID PAD" else "ADB KEYS",
                                dotColor = if (isBluetoothHid) MeshEmerald else SignalCyan
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = onOpenCustomize,
                                modifier = Modifier.testTag("gamepad_customize_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = stringResource(R.string.cd_customize_gamepad),
                                    tint = SignalCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Button(
                                onClick = onEnterFullScreenLandscape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("gamepad_fullscreen_landscape_button")
                            ) {
                                Icon(Icons.Filled.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Landscape", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Pinned Shoulder Triggers & Bumpers: L2, L1 | R1, R2
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HoldablePadButton(
                            label = "L2",
                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L2) != 0,
                            accent = SignalCyan,
                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L2, 104, p) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("gamepad_btn_l2")
                        )
                        HoldablePadButton(
                            label = "L1",
                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L1) != 0,
                            accent = SignalCyan,
                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L1, 102, p) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("gamepad_btn_l1")
                        )
                        HoldablePadButton(
                            label = "R1",
                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R1) != 0,
                            accent = TelemetryAmber,
                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R1, 103, p) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("gamepad_btn_r1")
                        )
                        HoldablePadButton(
                            label = "R2",
                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R2) != 0,
                            accent = TelemetryAmber,
                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R2, 105, p) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("gamepad_btn_r2")
                        )
                    }

                    // Pinned Upper Thumb Zone: D-Pad Left + ABXY Diamond Right
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DpadCluster(
                            hat = gamepadState.hat,
                            onHatChanged = { nextHat -> gamepadState.updateHat(nextHat) },
                            buttonSize = dpadSize,
                            hapticsEnabled = hapticsEnabled
                        )
                        AbxyCluster(
                            buttonsMask = gamepadState.buttonsMask,
                            onAbxyMaskChanged = { mask -> gamepadState.updateAbxyMask(mask) },
                            buttonSize = abxySize,
                            hapticsEnabled = hapticsEnabled
                        )
                    }

                    // Pinned Lower Thumb Zone: Left Stick | L3/R3 Center Bridge | Right Stick
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnalogStickPad(
                            label = "L",
                            accent = SignalCyan,
                            size = stickSize,
                            onAxisChanged = { nx, ny -> gamepadState.updateLeftStick(nx, ny) },
                            modifier = Modifier.testTag("gamepad_left_stick")
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HoldablePadButton(
                                label = "L3",
                                pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L3) != 0,
                                accent = SignalCyan,
                                onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L3, 106, p) },
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(48.dp)
                                    .testTag("gamepad_btn_l3")
                            )
                            HoldablePadButton(
                                label = "R3",
                                pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R3) != 0,
                                accent = TelemetryAmber,
                                onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R3, 107, p) },
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(48.dp)
                                    .testTag("gamepad_btn_r3")
                            )
                        }
                        AnalogStickPad(
                            label = "R",
                            accent = TelemetryAmber,
                            size = stickSize,
                            onAxisChanged = { nx, ny -> gamepadState.updateRightStick(nx, ny) },
                            modifier = Modifier.testTag("gamepad_right_stick")
                        )
                    }

                    // Pinned System Row: SELECT / HOME / START
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HoldablePadButton(
                            label = "SELECT",
                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_SELECT) != 0,
                            accent = MaterialTheme.colorScheme.primary,
                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, p) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("gamepad_btn_select")
                        )
                        HoldablePadButton(
                            label = "HOME",
                            icon = Icons.Filled.Home,
                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_HOME) != 0,
                            accent = MeshEmerald,
                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_HOME, 3, p) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("gamepad_btn_home")
                        )
                        HoldablePadButton(
                            label = "START",
                            pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_START) != 0,
                            accent = MaterialTheme.colorScheme.primary,
                            onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_START, 108, p) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("gamepad_btn_start")
                        )
                    }

                    if (macros.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            macros.forEach { macro ->
                                val active = (gamepadState.buttonsMask and macro.buttonMask) == macro.buttonMask
                                HoldablePadButton(
                                    label = macro.label,
                                    pressed = active,
                                    accent = TelemetryAmber,
                                    hapticsEnabled = hapticsEnabled,
                                    onPressChanged = { p ->
                                        gamepadState.setMacroMask(macro.buttonMask, macro.adbKeyCodes, p)
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .width(88.dp)
                                        .testTag("gamepad_macro_${macro.id}")
                                )
                            }
                        }
                    } else if (!compactHeight) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "L(${gamepadState.leftX},${gamepadState.leftY}) • R(${gamepadState.rightX},${gamepadState.rightY}) • HAT:${hatLabel(gamepadState.hat)} • MASK:0x${gamepadState.buttonsMask.toString(16).uppercase()}",
                                style = MonoTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FullScreenVirtualController(
    gamepadState: VirtualGamepadControllerState,
    isBluetoothHid: Boolean,
    amoledBlack: Boolean,
    controlScale: Float = 1.0f,
    controlOpacity: Float = 1.0f,
    hapticsEnabled: Boolean = true,
    macros: List<GamepadComboMacro> = emptyList(),
    onOpenCustomize: () -> Unit = {},
    onToggleAmoled: () -> Unit,
    onExitFullScreen: () -> Unit
) {
    val bgColor = if (amoledBlack) Color.Black else ObsidianBg
    val safeScale = controlScale.coerceIn(0.8f, 1.25f)
    val safeOpacity = controlOpacity.coerceIn(0.4f, 1.0f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .alpha(safeOpacity)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Row: L2/L1 + Center Controls (Select/Home/Start + AMOLED + Exit) + R1/R2
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HoldablePadButton(
                label = "L2",
                pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L2) != 0,
                accent = SignalCyan,
                onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L2, 104, p) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            )
            HoldablePadButton(
                label = "L1",
                pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L1) != 0,
                accent = SignalCyan,
                onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L1, 102, p) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            )

            // Center utility bar
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenCustomize,
                    modifier = Modifier.testTag("fullscreen_gamepad_customize_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = stringResource(R.string.cd_customize_gamepad),
                        tint = SignalCyan
                    )
                }
                IconButton(
                    onClick = onToggleAmoled,
                    modifier = Modifier.testTag("fullscreen_gamepad_amoled_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DarkMode,
                        contentDescription = "Toggle AMOLED Black background",
                        tint = if (amoledBlack) SignalCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TelemetryPill(
                    label = if (isBluetoothHid) "HID" else "ADB",
                    dotColor = if (isBluetoothHid) MeshEmerald else SignalCyan
                )
                IconButton(
                    onClick = onExitFullScreen,
                    modifier = Modifier.testTag("fullscreen_gamepad_exit_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Exit full-screen controller",
                        tint = AlertCoral
                    )
                }
            }

            HoldablePadButton(
                label = "R1",
                pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R1) != 0,
                accent = TelemetryAmber,
                onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R1, 103, p) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            )
            HoldablePadButton(
                label = "R2",
                pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R2) != 0,
                accent = TelemetryAmber,
                onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R2, 105, p) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            )
        }

        // Main Landscape Handheld Body: Left Thumb Zone | Center Menu | Right Thumb Zone
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Zone: Left Stick + D-Pad
            Row(
                modifier = Modifier.fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnalogStickPad(
                        label = "L",
                        accent = SignalCyan,
                        size = (132.dp * safeScale).coerceIn(104.dp, 160.dp),
                        onAxisChanged = { nx, ny -> gamepadState.updateLeftStick(nx, ny) }
                    )
                    HoldablePadButton(
                        label = "L3",
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L3) != 0,
                        accent = SignalCyan,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L3, 106, p) },
                        modifier = Modifier
                            .width(68.dp)
                            .height(48.dp)
                    )
                }
                DpadCluster(
                    hat = gamepadState.hat,
                    onHatChanged = { nextHat -> gamepadState.updateHat(nextHat) },
                    buttonSize = (48.dp * safeScale).coerceAtLeast(48.dp),
                    hapticsEnabled = hapticsEnabled
                )
            }

            // Center Column: SELECT / HOME / START + Live Coordinates
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HoldablePadButton(
                        label = "SEL",
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_SELECT) != 0,
                        accent = SignalCyan,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_SELECT, 109, p) },
                        modifier = Modifier
                            .width(58.dp)
                            .height(48.dp)
                    )
                    HoldablePadButton(
                        label = "HOME",
                        icon = Icons.Filled.Home,
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_HOME) != 0,
                        accent = MeshEmerald,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_HOME, 3, p) },
                        modifier = Modifier
                            .width(56.dp)
                            .height(48.dp)
                    )
                    HoldablePadButton(
                        label = "STA",
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_START) != 0,
                        accent = SignalCyan,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_START, 108, p) },
                        modifier = Modifier
                            .width(58.dp)
                            .height(48.dp)
                    )
                }
                if (macros.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        macros.take(3).forEach { macro ->
                            val active = (gamepadState.buttonsMask and macro.buttonMask) == macro.buttonMask
                            HoldablePadButton(
                                label = macro.label,
                                pressed = active,
                                accent = TelemetryAmber,
                                hapticsEnabled = hapticsEnabled,
                                onPressChanged = { p -> gamepadState.setMacroMask(macro.buttonMask, macro.adbKeyCodes, p) },
                                modifier = Modifier
                                    .width(72.dp)
                                    .height(48.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "L(${gamepadState.leftX},${gamepadState.leftY}) R(${gamepadState.rightX},${gamepadState.rightY})",
                    style = MonoTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Right Zone: Right Stick + ABXY Diamond
            Row(
                modifier = Modifier.fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnalogStickPad(
                        label = "R",
                        accent = TelemetryAmber,
                        size = (132.dp * safeScale).coerceIn(104.dp, 160.dp),
                        onAxisChanged = { nx, ny -> gamepadState.updateRightStick(nx, ny) }
                    )
                    HoldablePadButton(
                        label = "R3",
                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R3) != 0,
                        accent = TelemetryAmber,
                        hapticsEnabled = hapticsEnabled,
                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R3, 107, p) },
                        modifier = Modifier
                            .width(68.dp)
                            .height(48.dp)
                    )
                }
                AbxyCluster(
                    buttonsMask = gamepadState.buttonsMask,
                    onAbxyMaskChanged = { mask -> gamepadState.updateAbxyMask(mask) },
                    buttonSize = (52.dp * safeScale).coerceAtLeast(48.dp),
                    hapticsEnabled = hapticsEnabled
                )
            }
        }
    }
}

@Composable
private fun DpadCluster(
    hat: Int,
    onHatChanged: (Int) -> Unit,
    buttonSize: Dp,
    hapticsEnabled: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    val latestOnHatChanged by rememberUpdatedState(onHatChanged)
    val padSpan = buttonSize * 2.65f

    val upActive = hat == BluetoothHidController.GAMEPAD_HAT_UP ||
        hat == BluetoothHidController.GAMEPAD_HAT_UP_RIGHT ||
        hat == BluetoothHidController.GAMEPAD_HAT_UP_LEFT
    val downActive = hat == BluetoothHidController.GAMEPAD_HAT_DOWN ||
        hat == BluetoothHidController.GAMEPAD_HAT_DOWN_RIGHT ||
        hat == BluetoothHidController.GAMEPAD_HAT_DOWN_LEFT
    val leftActive = hat == BluetoothHidController.GAMEPAD_HAT_LEFT ||
        hat == BluetoothHidController.GAMEPAD_HAT_UP_LEFT ||
        hat == BluetoothHidController.GAMEPAD_HAT_DOWN_LEFT
    val rightActive = hat == BluetoothHidController.GAMEPAD_HAT_RIGHT ||
        hat == BluetoothHidController.GAMEPAD_HAT_UP_RIGHT ||
        hat == BluetoothHidController.GAMEPAD_HAT_DOWN_RIGHT
    val isDiagonal = hat == BluetoothHidController.GAMEPAD_HAT_UP_RIGHT ||
        hat == BluetoothHidController.GAMEPAD_HAT_DOWN_RIGHT ||
        hat == BluetoothHidController.GAMEPAD_HAT_DOWN_LEFT ||
        hat == BluetoothHidController.GAMEPAD_HAT_UP_LEFT

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(padSpan)
            .testTag("gamepad_dpad_8way")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val centerX = size.width / 2f
                    val centerY = size.height / 2f
                    val deadRadius = size.width.coerceAtMost(size.height) * 0.12f
                    var lastHat = BluetoothHidController.GAMEPAD_HAT_CENTER

                    fun resolveHat(pos: Offset): Int {
                        val dx = pos.x - centerX
                        val dy = pos.y - centerY
                        if (hypot(dx, dy) < deadRadius) {
                            return BluetoothHidController.GAMEPAD_HAT_CENTER
                        }
                        val deg = (Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 360.0) % 360.0
                        return when {
                            deg >= 337.5 || deg < 22.5 -> BluetoothHidController.GAMEPAD_HAT_RIGHT
                            deg < 67.5 -> BluetoothHidController.GAMEPAD_HAT_DOWN_RIGHT
                            deg < 112.5 -> BluetoothHidController.GAMEPAD_HAT_DOWN
                            deg < 157.5 -> BluetoothHidController.GAMEPAD_HAT_DOWN_LEFT
                            deg < 202.5 -> BluetoothHidController.GAMEPAD_HAT_LEFT
                            deg < 247.5 -> BluetoothHidController.GAMEPAD_HAT_UP_LEFT
                            deg < 292.5 -> BluetoothHidController.GAMEPAD_HAT_UP
                            else -> BluetoothHidController.GAMEPAD_HAT_UP_RIGHT
                        }
                    }

                    fun dispatch(pos: Offset) {
                        val nextHat = resolveHat(pos)
                        if (nextHat != lastHat) {
                            lastHat = nextHat
                            if (hapticsEnabled && nextHat != BluetoothHidController.GAMEPAD_HAT_CENTER) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            latestOnHatChanged(nextHat)
                        }
                    }

                    dispatch(down.position)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            dispatch(change.position)
                        }
                    } finally {
                        latestOnHatChanged(BluetoothHidController.GAMEPAD_HAT_CENTER)
                    }
                }
            }
    ) {
        // Center pivot hub (shows active diagonal sector when rolling between axes)
        Surface(
            shape = CircleShape,
            color = if (isDiagonal) TelemetryAmber.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surfaceContainerHighest,
            border = BorderStroke(
                width = if (isDiagonal) 1.5.dp else 1.dp,
                color = if (isDiagonal) TelemetryAmber else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier.size(buttonSize * 0.62f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = if (isDiagonal) hatLabel(hat) else "•",
                    style = MonoTextStyle,
                    fontWeight = FontWeight.Bold,
                    color = if (isDiagonal) TelemetryAmber else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        DpadArmVisual(
            icon = Icons.Filled.KeyboardArrowUp,
            contentDescription = "D-Pad Up",
            active = upActive,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(buttonSize)
                .testTag("gamepad_dpad_up")
        )
        DpadArmVisual(
            icon = Icons.Filled.KeyboardArrowDown,
            contentDescription = "D-Pad Down",
            active = downActive,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(buttonSize)
                .testTag("gamepad_dpad_down")
        )
        DpadArmVisual(
            icon = Icons.Filled.KeyboardArrowLeft,
            contentDescription = "D-Pad Left",
            active = leftActive,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(buttonSize)
                .testTag("gamepad_dpad_left")
        )
        DpadArmVisual(
            icon = Icons.Filled.KeyboardArrowRight,
            contentDescription = "D-Pad Right",
            active = rightActive,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(buttonSize)
                .testTag("gamepad_dpad_right")
        )
    }
}

@Composable
private fun DpadArmVisual(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (active) SignalCyan.copy(alpha = 0.36f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (active) 2.dp else 1.dp,
            color = if (active) SignalCyan else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) Color.White else SignalCyan,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun AbxyCluster(
    buttonsMask: Int,
    onAbxyMaskChanged: (Int) -> Unit,
    buttonSize: Dp,
    hapticsEnabled: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    val latestOnAbxyMaskChanged by rememberUpdatedState(onAbxyMaskChanged)
    val padSpan = buttonSize * 2.68f

    val yActive = (buttonsMask and BluetoothHidController.GAMEPAD_BTN_Y) != 0
    val xActive = (buttonsMask and BluetoothHidController.GAMEPAD_BTN_X) != 0
    val bActive = (buttonsMask and BluetoothHidController.GAMEPAD_BTN_B) != 0
    val aActive = (buttonsMask and BluetoothHidController.GAMEPAD_BTN_A) != 0

    val activeLabels = buildList {
        if (yActive) add("Y")
        if (xActive) add("X")
        if (bActive) add("B")
        if (aActive) add("A")
    }
    val isMultiPress = activeLabels.size >= 2
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(padSpan)
            .testTag("gamepad_abxy_pad")
            .pointerInput(buttonSize) {
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    firstDown.consume()

                    val width = size.width.toFloat()
                    val height = size.height.toFloat()
                    val btnSizePx = width / 2.68f
                    val btnRadius = btnSizePx / 2f

                    val centerY = Offset(width / 2f, btnRadius)
                    val centerA = Offset(width / 2f, height - btnRadius)
                    val centerX = Offset(btnRadius, height / 2f)
                    val centerB = Offset(width - btnRadius, height / 2f)
                    val diamondCenter = Offset(width / 2f, height / 2f)

                    // Hit radius allows crisp single-button taps on each circle while overlapping
                    // cleanly on the bridges between adjacent buttons (A+B, A+X, Y+B, Y+X) so one
                    // thumb can hold two buttons at once or roll smoothly between them.
                    val bridgeHitRadius = btnSizePx * 0.72f
                    val fallbackSnapRadius = btnSizePx * 0.90f
                    val centerDeadRadius = btnSizePx * 0.22f

                    val targets = listOf(
                        BluetoothHidController.GAMEPAD_BTN_Y to centerY,
                        BluetoothHidController.GAMEPAD_BTN_X to centerX,
                        BluetoothHidController.GAMEPAD_BTN_B to centerB,
                        BluetoothHidController.GAMEPAD_BTN_A to centerA
                    )

                    fun maskForPosition(pos: Offset): Int {
                        var hitMask = 0
                        var nearestBit = 0
                        var nearestDist = Float.MAX_VALUE
                        for ((bit, center) in targets) {
                            val d = hypot(pos.x - center.x, pos.y - center.y)
                            if (d <= bridgeHitRadius) {
                                hitMask = hitMask or bit
                            }
                            if (d < nearestDist) {
                                nearestDist = d
                                nearestBit = bit
                            }
                        }
                        if (hitMask == 0 && nearestDist <= fallbackSnapRadius) {
                            val distFromMiddle = hypot(pos.x - diamondCenter.x, pos.y - diamondCenter.y)
                            if (distFromMiddle >= centerDeadRadius) {
                                hitMask = nearestBit
                            }
                        }
                        return hitMask
                    }

                    var lastMask = 0
                    fun dispatchPositions(positions: List<Offset>) {
                        var combined = 0
                        for (pos in positions) {
                            combined = combined or maskForPosition(pos)
                        }
                        if (combined != lastMask) {
                            val newlyPressed = combined and lastMask.inv()
                            lastMask = combined
                            if (hapticsEnabled && newlyPressed != 0) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            latestOnAbxyMaskChanged(combined)
                        }
                    }

                    dispatchPositions(listOf(firstDown.position))
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val activePointers = event.changes.filter { it.pressed }
                            event.changes.forEach { it.consume() }
                            if (activePointers.isEmpty()) break
                            dispatchPositions(activePointers.map { it.position })
                        }
                    } finally {
                        latestOnAbxyMaskChanged(0)
                    }
                }
            }
    ) {
        // Bridge connector lines light up when two adjacent face buttons are pressed simultaneously
        Canvas(modifier = Modifier.fillMaxSize()) {
            val btnR = (size.minDimension / 2.68f) / 2f
            val ptY = Offset(size.width / 2f, btnR)
            val ptA = Offset(size.width / 2f, size.height - btnR)
            val ptX = Offset(btnR, size.height / 2f)
            val ptB = Offset(size.width - btnR, size.height / 2f)

            val pairs = listOf(
                Triple(ptY, ptB, yActive && bActive),
                Triple(ptB, ptA, bActive && aActive),
                Triple(ptA, ptX, aActive && xActive),
                Triple(ptX, ptY, xActive && yActive)
            )
            for ((start, end, bothActive) in pairs) {
                drawLine(
                    color = if (bothActive) TelemetryAmber else outlineVariant.copy(alpha = 0.4f),
                    start = start,
                    end = end,
                    strokeWidth = if (bothActive) 4.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Center combo badge when 2+ face buttons are bridged/held together
        if (isMultiPress) {
            Surface(
                shape = CircleShape,
                color = TelemetryAmber.copy(alpha = 0.28f),
                border = BorderStroke(1.5.dp, TelemetryAmber),
                modifier = Modifier.size(buttonSize * 0.68f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = activeLabels.joinToString("+"),
                        style = MonoTextStyle,
                        fontWeight = FontWeight.Bold,
                        color = TelemetryAmber,
                        maxLines = 1
                    )
                }
            }
        }

        AbxyFaceVisual(
            label = "Y",
            active = yActive,
            accent = TelemetryAmber,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(buttonSize)
                .testTag("gamepad_btn_y")
        )
        AbxyFaceVisual(
            label = "X",
            active = xActive,
            accent = SignalCyan,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(buttonSize)
                .testTag("gamepad_btn_x")
        )
        AbxyFaceVisual(
            label = "B",
            active = bActive,
            accent = AlertCoral,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(buttonSize)
                .testTag("gamepad_btn_b")
        )
        AbxyFaceVisual(
            label = "A",
            active = aActive,
            accent = MeshEmerald,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(buttonSize)
                .testTag("gamepad_btn_a")
        )
    }
}

@Composable
private fun AbxyFaceVisual(
    label: String,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = if (active) accent.copy(alpha = 0.38f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (active) 2.dp else 1.dp,
            color = if (active) accent else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (active) Color.White else accent
            )
        }
    }
}

@Composable
private fun HoldablePadButton(
    label: String,
    pressed: Boolean,
    accent: Color,
    onPressChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isCircle: Boolean = false,
    hapticsEnabled: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    val latestCallback by rememberUpdatedState(onPressChanged)
    val shape = if (isCircle) CircleShape else RoundedCornerShape(14.dp)

    Surface(
        shape = shape,
        color = if (pressed) accent.copy(alpha = 0.36f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (pressed) 2.dp else 1.dp,
            color = if (pressed) accent else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier.pointerInput(label) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                latestCallback(true)
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val stillDown = event.changes.any { it.id == down.id && it.pressed }
                        event.changes.forEach { if (it.id == down.id) it.consume() }
                        if (!stillDown) break
                    }
                } finally {
                    latestCallback(false)
                }
            }
        }
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (pressed) Color.White else accent,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (pressed) Color.White else accent
                )
            }
        }
    }
}

@Composable
private fun AnalogStickPad(
    label: String,
    accent: Color,
    size: Dp,
    onAxisChanged: (normX: Float, normY: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var active by remember { mutableStateOf(false) }
    val latestAxisCallback by rememberUpdatedState(onAxisChanged)
    val ringBase = MaterialTheme.colorScheme.surfaceContainerHigh
    val outlineColor = MaterialTheme.colorScheme.outline

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .pointerInput(label) {
                val maxRadius = (this.size.width.coerceAtMost(this.size.height) * 0.34f).coerceAtLeast(1f)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    active = true

                    fun dispatch(pos: Offset) {
                        val dx = pos.x - center.x
                        val dy = pos.y - center.y
                        val dist = hypot(dx, dy)
                        val clamped = if (dist > maxRadius) {
                            Offset(dx / dist * maxRadius, dy / dist * maxRadius)
                        } else {
                            Offset(dx, dy)
                        }
                        knobOffset = clamped
                        val rawX = clamped.x / maxRadius
                        val rawY = clamped.y / maxRadius
                        val mag = hypot(rawX, rawY)
                        val deadzone = 0.08f
                        if (mag <= deadzone) {
                            latestAxisCallback(0f, 0f)
                        } else {
                            val rescaled = ((mag - deadzone) / (1f - deadzone)).coerceIn(0f, 1f)
                            latestAxisCallback((rawX / mag) * rescaled, (rawY / mag) * rescaled)
                        }
                    }

                    down.consume()
                    dispatch(down.position)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            dispatch(change.position)
                        }
                    } finally {
                        active = false
                        knobOffset = Offset.Zero
                        latestAxisCallback(0f, 0f)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerR = this.size.minDimension / 2f - 4.dp.toPx()
            val knobR = outerR * 0.42f

            // Outer housing
            drawCircle(color = ringBase, radius = outerR, center = center)
            drawCircle(
                color = if (active) accent else outlineColor,
                radius = outerR,
                center = center,
                style = Stroke(width = if (active) 2.5.dp.toPx() else 1.5.dp.toPx())
            )
            // Inner deadzone guide ring
            drawCircle(
                color = outlineColor.copy(alpha = 0.45f),
                radius = outerR * 0.45f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // Vector line from center to thumbstick puck
            val puckCenter = center + knobOffset
            if (active) {
                drawLine(
                    color = accent.copy(alpha = 0.65f),
                    start = center,
                    end = puckCenter,
                    strokeWidth = 3.dp.toPx()
                )
            }

            // Thumbstick puck
            drawCircle(
                color = if (active) accent.copy(alpha = 0.35f) else accent.copy(alpha = 0.16f),
                radius = knobR,
                center = puckCenter
            )
            drawCircle(
                color = accent,
                radius = knobR,
                center = puckCenter,
                style = Stroke(width = 2.dp.toPx())
            )
        }
        if (!active) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

private fun hatLabel(hat: Int): String = when (hat) {
    BluetoothHidController.GAMEPAD_HAT_UP -> "N"
    BluetoothHidController.GAMEPAD_HAT_UP_RIGHT -> "NE"
    BluetoothHidController.GAMEPAD_HAT_RIGHT -> "E"
    BluetoothHidController.GAMEPAD_HAT_DOWN_RIGHT -> "SE"
    BluetoothHidController.GAMEPAD_HAT_DOWN -> "S"
    BluetoothHidController.GAMEPAD_HAT_DOWN_LEFT -> "SW"
    BluetoothHidController.GAMEPAD_HAT_LEFT -> "W"
    BluetoothHidController.GAMEPAD_HAT_UP_LEFT -> "NW"
    else -> "C"
}
