package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.hid.BluetoothHidController
import com.example.core.hid.ControllerVibrationEngine
import com.example.core.hid.HidControllerProfile
import com.example.core.model.GamepadComboMacro
import com.example.data.GamepadLayoutMode
import com.example.data.GamepadStyle
import com.example.data.GamepadTouchpadVisibility
import com.example.ui.theme.MonoTextStyle
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

internal val LocalControllerVibrationIntensity = compositionLocalOf { 0.75f }

/**
 * Shared state holder for the Virtual Controller so portrait and full-screen landscape
 * modes drive the exact same HID Gamepad Report ID 4 & Wireless ADB keyevent pipeline.
 */
class VirtualGamepadControllerState(
    private val isBluetoothHidProvider: () -> Boolean,
    private val onSendHidGamepad: (buttonsMask: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int, lt: Int, rt: Int) -> Unit,
    private val onResetHidGamepad: () -> Unit,
    private val onSendAdbKey: (Int) -> Unit,
    private val onSendAdbKeyAction: ((Int, Boolean) -> Unit)? = null,
    private val onSendAdbSwipe: ((Float, Float, Float, Float) -> Unit)? = null,
    private val onGamepadSnapshot: ((Int, Int, Int, Int, Int, Int, Int, Int) -> Unit)? = null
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
    var leftTrigger by mutableIntStateOf(0)
        private set
    var rightTrigger by mutableIntStateOf(0)
        private set
    var l3StickyLocked by mutableStateOf(false)
        private set
    var r3StickyLocked by mutableStateOf(false)
        private set

    private var l3ManualHeld = false
    private var r3ManualHeld = false
    private var l3TapHeld = false
    private var r3TapHeld = false

    private var lastAdbStickDir: Int = -1
    private var lastAdbHatDir: Int = -1
    private var lastAdbCameraSwipeMs: Long = 0L

    val activeAdbLeftStickKey: Int
        get() = when {
            leftY < -72 -> 19 // DPAD_UP
            leftY > 72 -> 20  // DPAD_DOWN
            leftX < -72 -> 21 // DPAD_LEFT
            leftX > 72 -> 22  // DPAD_RIGHT
            else -> -1
        }

    private fun emitAdbKey(adbKeyCode: Int, pressed: Boolean) {
        val actionCb = onSendAdbKeyAction
        if (actionCb != null) {
            actionCb(adbKeyCode, pressed)
        } else if (pressed) {
            onSendAdbKey(adbKeyCode)
        }
    }

    private fun emitSnapshot() {
        onGamepadSnapshot?.invoke(
            buttonsMask,
            hat,
            leftX,
            leftY,
            rightX,
            rightY,
            leftTrigger,
            rightTrigger
        )
    }

    private fun syncStickClickBit(isLeft: Boolean) {
        val bit = if (isLeft) BluetoothHidController.GAMEPAD_BTN_L3 else BluetoothHidController.GAMEPAD_BTN_R3
        val adbKey = if (isLeft) 106 else 107
        val active = if (isLeft) (l3ManualHeld || l3TapHeld || l3StickyLocked) else (r3ManualHeld || r3TapHeld || r3StickyLocked)
        val wasActive = (buttonsMask and bit) != 0
        val next = if (active) buttonsMask or bit else buttonsMask and bit.inv()
        if (next == buttonsMask) return
        buttonsMask = next
        if (isBluetoothHidProvider()) {
            emitHid()
        } else if (active != wasActive) {
            emitAdbKey(adbKey, active)
        }
        emitSnapshot()
    }

    fun setStickClickTap(isLeft: Boolean, pressed: Boolean) {
        if (isLeft) {
            if (pressed && l3StickyLocked) {
                l3StickyLocked = false
                l3TapHeld = false
            } else {
                l3TapHeld = pressed
            }
        } else {
            if (pressed && r3StickyLocked) {
                r3StickyLocked = false
                r3TapHeld = false
            } else {
                r3TapHeld = pressed
            }
        }
        syncStickClickBit(isLeft)
    }

    fun toggleStickClickSticky(isLeft: Boolean) {
        if (isLeft) {
            l3StickyLocked = !l3StickyLocked
            l3TapHeld = false
        } else {
            r3StickyLocked = !r3StickyLocked
            r3TapHeld = false
        }
        syncStickClickBit(isLeft)
    }

    fun setButton(buttonBit: Int, adbKeyCode: Int, pressed: Boolean) {
        if (buttonBit == BluetoothHidController.GAMEPAD_BTN_L3) {
            l3ManualHeld = pressed
            if (!pressed && l3StickyLocked) l3StickyLocked = false
            syncStickClickBit(isLeft = true)
            return
        }
        if (buttonBit == BluetoothHidController.GAMEPAD_BTN_R3) {
            r3ManualHeld = pressed
            if (!pressed && r3StickyLocked) r3StickyLocked = false
            syncStickClickBit(isLeft = false)
            return
        }
        val next = if (pressed) buttonsMask or buttonBit else buttonsMask and buttonBit.inv()
        val nextLt = if (buttonBit == BluetoothHidController.GAMEPAD_BTN_L2) (if (pressed) 255 else 0) else leftTrigger
        val nextRt = if (buttonBit == BluetoothHidController.GAMEPAD_BTN_R2) (if (pressed) 255 else 0) else rightTrigger
        if (next == buttonsMask && nextLt == leftTrigger && nextRt == rightTrigger) return
        buttonsMask = next
        leftTrigger = nextLt
        rightTrigger = nextRt
        if (isBluetoothHidProvider()) {
            emitHid()
        } else {
            emitAdbKey(adbKeyCode, pressed)
        }
        emitSnapshot()
    }

    fun setAnalogTrigger(isLeft: Boolean, fraction: Float) {
        val byteVal = (fraction.coerceIn(0f, 1f) * 255f).roundToInt()
        val bit = if (isLeft) BluetoothHidController.GAMEPAD_BTN_L2 else BluetoothHidController.GAMEPAD_BTN_R2
        val adbKey = if (isLeft) 104 else 105
        val prevByte = if (isLeft) leftTrigger else rightTrigger
        val wasPressed = (buttonsMask and bit) != 0
        val nowPressed = byteVal >= 12
        val nextMask = if (nowPressed) buttonsMask or bit else buttonsMask and bit.inv()
        if (byteVal == prevByte && nextMask == buttonsMask) return
        if (isLeft) leftTrigger = byteVal else rightTrigger = byteVal
        buttonsMask = nextMask
        if (isBluetoothHidProvider()) {
            emitHid()
        } else if (nowPressed != wasPressed) {
            emitAdbKey(adbKey, nowPressed)
        }
        emitSnapshot()
    }

    fun setMacroMask(mask: Int, adbKeys: List<Int>, pressed: Boolean) {
        val next = if (pressed) buttonsMask or mask else buttonsMask and mask.inv()
        if (next == buttonsMask) return
        buttonsMask = next
        if (isBluetoothHidProvider()) {
            emitHid()
        } else {
            adbKeys.forEach { emitAdbKey(it, pressed) }
        }
        emitSnapshot()
    }

    fun updateAbxyMask(abxyMask: Int) {
        val cleanAbxy = abxyMask and ABXY_BITS_MASK
        val prevAbxy = buttonsMask and ABXY_BITS_MASK
        if (cleanAbxy == prevAbxy) return
        val newlyPressed = cleanAbxy and prevAbxy.inv()
        val newlyReleased = prevAbxy and cleanAbxy.inv()
        buttonsMask = (buttonsMask and ABXY_BITS_MASK.inv()) or cleanAbxy
        if (isBluetoothHidProvider()) {
            emitHid()
        } else {
            if ((newlyPressed and BluetoothHidController.GAMEPAD_BTN_A) != 0) emitAdbKey(96, true)
            if ((newlyPressed and BluetoothHidController.GAMEPAD_BTN_B) != 0) emitAdbKey(97, true)
            if ((newlyPressed and BluetoothHidController.GAMEPAD_BTN_X) != 0) emitAdbKey(99, true)
            if ((newlyPressed and BluetoothHidController.GAMEPAD_BTN_Y) != 0) emitAdbKey(100, true)
            if ((newlyReleased and BluetoothHidController.GAMEPAD_BTN_A) != 0) emitAdbKey(96, false)
            if ((newlyReleased and BluetoothHidController.GAMEPAD_BTN_B) != 0) emitAdbKey(97, false)
            if ((newlyReleased and BluetoothHidController.GAMEPAD_BTN_X) != 0) emitAdbKey(99, false)
            if ((newlyReleased and BluetoothHidController.GAMEPAD_BTN_Y) != 0) emitAdbKey(100, false)
        }
        emitSnapshot()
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
            if (adbKey != lastAdbHatDir) {
                if (lastAdbHatDir != -1) emitAdbKey(lastAdbHatDir, false)
                lastAdbHatDir = adbKey
                if (adbKey != -1) emitAdbKey(adbKey, true)
            }
        }
        emitSnapshot()
    }

    fun setDpad(directionHat: Int, adbKeyCode: Int, pressed: Boolean) {
        val nextHat = if (pressed) directionHat else BluetoothHidController.GAMEPAD_HAT_CENTER
        if (nextHat == hat) return
        hat = nextHat
        if (isBluetoothHidProvider()) {
            emitHid()
        } else {
            emitAdbKey(adbKeyCode, pressed)
        }
        emitSnapshot()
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
            val dirKey = activeAdbLeftStickKey
            if (dirKey != lastAdbStickDir) {
                if (lastAdbStickDir != -1) emitAdbKey(lastAdbStickDir, false)
                lastAdbStickDir = dirKey
                if (dirKey != -1) emitAdbKey(dirKey, true)
            }
        }
        emitSnapshot()
    }

    private var stickRightX = 0f
    private var stickRightY = 0f
    private var gyroRightX = 0f
    private var gyroRightY = 0f

    fun updateRightStick(normX: Float, normY: Float) {
        stickRightX = normX.coerceIn(-1f, 1f)
        stickRightY = normY.coerceIn(-1f, 1f)
        emitCombinedRightStick()
    }

    fun updateGyroAim(normX: Float, normY: Float) {
        gyroRightX = normX.coerceIn(-1f, 1f)
        gyroRightY = normY.coerceIn(-1f, 1f)
        emitCombinedRightStick()
    }

    fun clearGyroAim() {
        if (gyroRightX == 0f && gyroRightY == 0f) return
        gyroRightX = 0f
        gyroRightY = 0f
        emitCombinedRightStick()
    }

    internal fun dispatchAdbCameraTickIfNeeded() {
        if (isBluetoothHidProvider()) return
        val swipeCb = onSendAdbSwipe ?: return
        val rx = rightX / 127f
        val ry = rightY / 127f
        if (hypot(rx, ry) < 0.18f) return
        val now = System.currentTimeMillis()
        if (now - lastAdbCameraSwipeMs < 140L) return
        lastAdbCameraSwipeMs = now
        val startX = 0.72f
        val startY = 0.50f
        val endX = (startX + rx * 0.14f).coerceIn(0.45f, 0.96f)
        val endY = (startY + ry * 0.14f).coerceIn(0.16f, 0.84f)
        swipeCb(startX, startY, endX, endY)
    }

    internal fun dispatchAdbLeftStickRepeat() {
        if (isBluetoothHidProvider()) return
        val dirKey = activeAdbLeftStickKey
        if (dirKey != -1) {
            onSendAdbKey(dirKey)
        }
    }

    private fun emitCombinedRightStick() {
        val ix = ((stickRightX + gyroRightX).coerceIn(-1f, 1f) * 127f).roundToInt()
        val iy = ((stickRightY + gyroRightY).coerceIn(-1f, 1f) * 127f).roundToInt()
        if (ix == rightX && iy == rightY) return
        rightX = ix
        rightY = iy
        if (isBluetoothHidProvider()) {
            emitHid()
        } else {
            dispatchAdbCameraTickIfNeeded()
        }
        emitSnapshot()
    }

    fun resetAll() {
        if (!isBluetoothHidProvider()) {
            if (lastAdbStickDir != -1) emitAdbKey(lastAdbStickDir, false)
            if (lastAdbHatDir != -1) emitAdbKey(lastAdbHatDir, false)
            if (l3StickyLocked || l3ManualHeld || l3TapHeld) emitAdbKey(106, false)
            if (r3StickyLocked || r3ManualHeld || r3TapHeld) emitAdbKey(107, false)
        }
        buttonsMask = 0
        hat = BluetoothHidController.GAMEPAD_HAT_CENTER
        leftX = 0
        leftY = 0
        rightX = 0
        rightY = 0
        leftTrigger = 0
        rightTrigger = 0
        l3StickyLocked = false
        r3StickyLocked = false
        l3ManualHeld = false
        r3ManualHeld = false
        l3TapHeld = false
        r3TapHeld = false
        stickRightX = 0f
        stickRightY = 0f
        gyroRightX = 0f
        gyroRightY = 0f
        lastAdbStickDir = -1
        lastAdbHatDir = -1
        onResetHidGamepad()
        emitSnapshot()
    }

    private fun emitHid() {
        onSendHidGamepad(buttonsMask, hat, leftX, leftY, rightX, rightY, leftTrigger, rightTrigger)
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
    onSendHidGamepad: (buttonsMask: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int, lt: Int, rt: Int) -> Unit,
    onResetHidGamepad: () -> Unit,
    onSendAdbKey: (Int) -> Unit,
    onSendAdbKeyAction: ((Int, Boolean) -> Unit)? = null,
    onSendAdbSwipe: ((Float, Float, Float, Float) -> Unit)? = null,
    onGamepadSnapshot: ((Int, Int, Int, Int, Int, Int, Int, Int) -> Unit)? = null
): VirtualGamepadControllerState {
    val latestIsHid by rememberUpdatedState(isBluetoothHid)
    val latestSendHid by rememberUpdatedState(onSendHidGamepad)
    val latestResetHid by rememberUpdatedState(onResetHidGamepad)
    val latestSendAdb by rememberUpdatedState(onSendAdbKey)
    val latestSendAdbAction by rememberUpdatedState(onSendAdbKeyAction)
    val latestSendAdbSwipe by rememberUpdatedState(onSendAdbSwipe)
    val latestSnapshot by rememberUpdatedState(onGamepadSnapshot)

    val state = remember {
        VirtualGamepadControllerState(
            isBluetoothHidProvider = { latestIsHid },
            onSendHidGamepad = { b, h, lx, ly, rx, ry, lt, rt -> latestSendHid(b, h, lx, ly, rx, ry, lt, rt) },
            onResetHidGamepad = { latestResetHid() },
            onSendAdbKey = { key -> latestSendAdb(key) },
            onSendAdbKeyAction = { key, pressed ->
                val cb = latestSendAdbAction
                if (cb != null) cb(key, pressed) else if (pressed) latestSendAdb(key)
            },
            onSendAdbSwipe = { x1, y1, x2, y2 -> latestSendAdbSwipe?.invoke(x1, y1, x2, y2) },
            onGamepadSnapshot = { b, h, lx, ly, rx, ry, lt, rt -> latestSnapshot?.invoke(b, h, lx, ly, rx, ry, lt, rt) }
        )
    }

    // Continuous directional repeat when Left Stick is held in Wireless ADB mode
    val activeLeftDir = state.activeAdbLeftStickKey
    LaunchedEffect(isBluetoothHid, activeLeftDir) {
        if (!isBluetoothHid && activeLeftDir != -1) {
            delay(260L)
            while (true) {
                state.dispatchAdbLeftStickRepeat()
                delay(150L)
            }
        }
    }

    // Continuous right-half camera drag when Right Stick or Gyro Aim is active in Wireless ADB mode
    val rightActive = !isBluetoothHid && (abs(state.rightX) > 22 || abs(state.rightY) > 22)
    LaunchedEffect(rightActive) {
        while (rightActive) {
            state.dispatchAdbCameraTickIfNeeded()
            delay(150L)
        }
    }

    DisposableEffect(Unit) {
        onDispose { state.resetAll() }
    }

    return state
}

private data class GamepadStylePalette(
    val leftAccent: Color,
    val rightAccent: Color,
    val stageBorderTint: Color,
    val dpadCornerDp: Int
)

@Composable
private fun rememberGamepadStylePalette(style: GamepadStyle): GamepadStylePalette {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.5f
    return when (style) {
        GamepadStyle.XBOX -> GamepadStylePalette(
            leftAccent = scheme.primary,
            rightAccent = scheme.tertiary,
            stageBorderTint = scheme.primary,
            dpadCornerDp = 10
        )
        GamepadStyle.DUALSENSE -> GamepadStylePalette(
            leftAccent = scheme.primary,
            rightAccent = scheme.secondary,
            stageBorderTint = scheme.secondary,
            dpadCornerDp = 16
        )
        GamepadStyle.NINTENDO -> GamepadStylePalette(
            leftAccent = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7),
            rightAccent = if (isDark) Color(0xFFFB7185) else Color(0xFFE11D48),
            stageBorderTint = scheme.tertiary,
            dpadCornerDp = 24
        )
    }
}

private fun resolveAsymmetricLayout(
    style: GamepadStyle,
    layoutMode: GamepadLayoutMode
): Boolean = when (layoutMode) {
    GamepadLayoutMode.AUTO -> style == GamepadStyle.XBOX || style == GamepadStyle.NINTENDO
    GamepadLayoutMode.ASYMMETRIC -> true
    GamepadLayoutMode.SYMMETRIC -> false
}

private fun resolveShowTouchpad(
    style: GamepadStyle,
    touchpadVisibility: GamepadTouchpadVisibility
): Boolean = when (touchpadVisibility) {
    GamepadTouchpadVisibility.AUTO -> style == GamepadStyle.DUALSENSE
    GamepadTouchpadVisibility.ALWAYS -> true
    GamepadTouchpadVisibility.HIDDEN -> false
}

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
    analogTriggersEnabled: Boolean = false,
    freeSticksEnabled: Boolean = false,
    abxyHoldLockEnabled: Boolean = false,
    stickClickL3R3Enabled: Boolean = false,
    showReadouts: Boolean = true,
    hidProfile: HidControllerProfile = HidControllerProfile.WINDOWS_DINPUT,
    buttonBoxCount: Int = 32,
    buttonBoxLabels: Map<Int, String> = emptyMap(),
    onRenameButtonBoxLabel: (Int, String) -> Unit = { _, _ -> },
    onSendWheelReport: (Int, Int, Int, Int, Int, Int, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onSendFlightReport: (Int, Int, Int, Int, Int, Int, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onSendMotionReport: (Int, Int, Int, Int, Int, Int, Int, Int, Boolean) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onSendButtonBoxReport: (Set<Int>) -> Unit = {},
    onUpdateAdvancedExtras: (Int, Int, Int) -> Unit = { _, _, _ -> },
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
    val effectiveAnalogTriggers = analogTriggersEnabled || hidProfile == HidControllerProfile.ADVANCED_GAMEPAD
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
        gamepadState = gamepadState
    )
    val palette = rememberGamepadStylePalette(gamepadStyle)
    val useAsymmetricLayout = resolveAsymmetricLayout(gamepadStyle, layoutMode)
    val showTouchpad = resolveShowTouchpad(gamepadStyle, touchpadVisibility)
    val stageCenterColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val stageEdgeColor = MaterialTheme.colorScheme.surfaceContainerLow
    val stageAccent = palette.stageBorderTint
    val dotGridColor = MaterialTheme.colorScheme.outlineVariant

    CompositionLocalProvider(
        LocalControllerVibrationIntensity provides vibrationIntensity.coerceIn(0.2f, 1.0f)
    ) {
    // 3-tier Mouse-matched layout: Pinned Top Toolbar + Rounded 22dp Radial Dot-Grid Stage + Pinned Bottom Pill Row
    Column(
        modifier = modifier
            .fillMaxSize()
            .alpha(safeOpacity)
            .testTag("virtual_controller_pinned_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Pinned Top Toolbar (fitted full-width row, no horizontal sliding)
        Row(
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
                val styleLabel = when (hidProfile) {
                    HidControllerProfile.ANDROID_GAMEPAD -> "${gamepadStyle.label} · And"
                    HidControllerProfile.ADVANCED_GAMEPAD -> "${gamepadStyle.label} · 16b"
                    else -> gamepadStyle.label
                }
                Surface(
                    onClick = onCycleStyle,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1.3f)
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
                        .weight(0.95f)
                        .testTag("gamepad_gyro_toggle_chip")
                )
            }
            Surface(
                onClick = onOpenCustomize,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .weight(0.85f)
                    .heightIn(min = 48.dp)
                    .testTag("gamepad_customize_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = stringResource(R.string.cd_customize_gamepad),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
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
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(0.9f)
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

        // 2. Center Focal Stage Surface (matches Mouse rounded 22dp radial dot-grid surface)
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
                    when (hidProfile) {
                        HidControllerProfile.RACING_WHEEL -> {
                            RacingWheelStage(
                                isFullScreen = false,
                                hapticsEnabled = hapticsEnabled,
                                showReadouts = showReadouts,
                                onSendWheelReport = onSendWheelReport,
                                onReset = onResetSpecialized,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        HidControllerProfile.FLIGHT_STICK -> {
                            FlightStickStage(
                                isFullScreen = false,
                                hapticsEnabled = hapticsEnabled,
                                showReadouts = showReadouts,
                                onSendFlightReport = onSendFlightReport,
                                onReset = onResetSpecialized,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        HidControllerProfile.MOTION_CONTROLLER -> {
                            MotionControllerStage(
                                isFullScreen = false,
                                hapticsEnabled = hapticsEnabled,
                                sensitivity = gyroSensitivity,
                                onSendMotionReport = onSendMotionReport,
                                onReset = onResetSpecialized,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        HidControllerProfile.BUTTON_BOX -> {
                            ButtonBoxStage(
                                totalButtons = buttonBoxCount,
                                customLabels = buttonBoxLabels,
                                hapticsEnabled = hapticsEnabled,
                                onRenameButton = onRenameButtonBoxLabel,
                                onSendButtonBoxReport = onSendButtonBoxReport,
                                onReset = onResetSpecialized,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        else -> {
                    val compactHeight = maxHeight < 410.dp
                    val dpadSize = (48.dp * safeScale).coerceAtLeast(48.dp)
                    val abxySize = ((if (compactHeight) 48.dp else 50.dp) * safeScale).coerceAtLeast(48.dp)
                    val baseStick = when {
                        maxHeight < 360.dp -> 90.dp
                        maxHeight < 430.dp -> 104.dp
                        else -> 116.dp
                    }
                    val rawStickSize = (baseStick * safeScale).coerceIn(82.dp, 144.dp)
                    val stickSize = if (useAsymmetricLayout && showL3R3) {
                        val maxSideBySideStick = (maxWidth - abxySize * 2.55f - 64.dp).coerceAtLeast(80.dp)
                        rawStickSize.coerceAtMost(maxSideBySideStick)
                    } else {
                        rawStickSize
                    }
                    // Generous floating touch zone when Free Analog Sticks is enabled in portrait
                    val portraitFreeZoneH = if (freeSticksEnabled) {
                        val maxFreeH = ((maxHeight - (if (showTouchpad) 118.dp else 64.dp) - (if (showReadouts) 32.dp else 0.dp)) / 2f)
                            .coerceAtLeast(stickSize + 24.dp)
                        (stickSize + 40.dp).coerceAtMost(maxFreeH)
                    } else {
                        stickSize
                    }
                    val portraitFreeZoneW = if (freeSticksEnabled) {
                        val maxRowW = if (useAsymmetricLayout) {
                            (maxWidth - maxOf(abxySize, dpadSize) * 2.66f - (if (showL3R3) 56.dp else 0.dp) - 6.dp)
                                .coerceAtLeast(stickSize)
                        } else {
                            ((maxWidth - (if (showL3R3) 64.dp else 8.dp)) / 2f).coerceAtLeast(stickSize)
                        }
                        (stickSize + 30.dp).coerceAtMost(maxRowW)
                    } else {
                        stickSize
                    }

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Pinned Shoulder Triggers & Bumpers: L2, L1 | R1, R2 (same 48dp height; triggers wider for analog travel, bumpers shorter)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (effectiveAnalogTriggers) {
                            AnalogTriggerSlider(
                                label = gamepadStyle.l2Label,
                                value = gamepadState.leftTrigger / 255f,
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
                                pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L2) != 0,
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
                                value = gamepadState.rightTrigger / 255f,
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
                                pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R2) != 0,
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

                    if (showTouchpad) {
                        DualSenseTouchpadSurface(
                            hapticsEnabled = hapticsEnabled,
                            onMove = onTouchpadMove,
                            onClick = onTouchpadClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .height(if (compactHeight) 52.dp else 62.dp)
                                .testTag("dualsense_touchpad")
                        )
                    }

                    if (useAsymmetricLayout) {
                        // Asymmetric Layout (Xbox & Nintendo): Upper = Left Stick + L3 beside it + ABXY/BAXY; Lower = D-Pad + R3 beside Right Stick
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
                                    modifier = Modifier.testTag("gamepad_left_stick")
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
                                holdLockEnabled = abxyHoldLockEnabled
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
                                armCornerDp = palette.dpadCornerDp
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
                                    modifier = Modifier.testTag("gamepad_right_stick")
                                )
                            }
                        }
                    } else {
                        // Symmetric Layout (DualSense): Upper = D-Pad + △○×□; Lower = Left Stick + L3/R3 + Right Stick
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
                                armCornerDp = palette.dpadCornerDp
                            )
                            AbxyCluster(
                                buttonsMask = gamepadState.buttonsMask,
                                onAbxyMaskChanged = { mask -> gamepadState.updateAbxyMask(mask) },
                                buttonSize = abxySize,
                                hapticsEnabled = hapticsEnabled,
                                gamepadStyle = gamepadStyle,
                                holdLockEnabled = abxyHoldLockEnabled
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
                                modifier = Modifier.testTag("gamepad_left_stick")
                            )
                            if (showL3R3) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    HoldablePadButton(
                                        label = "L3",
                                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L3) != 0,
                                        accent = palette.leftAccent,
                                        hapticsEnabled = hapticsEnabled,
                                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_L3, 106, p) },
                                        modifier = Modifier
                                            .width(56.dp)
                                            .height(48.dp)
                                            .testTag("gamepad_btn_l3")
                                    )
                                    HoldablePadButton(
                                        label = "R3",
                                        pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R3) != 0,
                                        accent = palette.rightAccent,
                                        hapticsEnabled = hapticsEnabled,
                                        onPressChanged = { p -> gamepadState.setButton(BluetoothHidController.GAMEPAD_BTN_R3, 107, p) },
                                        modifier = Modifier
                                            .width(56.dp)
                                            .height(48.dp)
                                            .testTag("gamepad_btn_r3")
                                    )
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
                                modifier = Modifier.testTag("gamepad_right_stick")
                            )
                        }
                    }

                        if (hidProfile == HidControllerProfile.ADVANCED_GAMEPAD) {
                            AdvancedGamepadExtrasStrip(
                                hapticsEnabled = hapticsEnabled,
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
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                        }
                    }
                }
            }
        }

        // 3. Pinned Bottom System Pill Row (only shown for gamepad profiles; specialist stages use full height)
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
    analogTriggersEnabled: Boolean = false,
    freeSticksEnabled: Boolean = false,
    abxyHoldLockEnabled: Boolean = false,
    stickClickL3R3Enabled: Boolean = false,
    showReadouts: Boolean = true,
    hidProfile: HidControllerProfile = HidControllerProfile.WINDOWS_DINPUT,
    buttonBoxCount: Int = 32,
    buttonBoxLabels: Map<Int, String> = emptyMap(),
    onRenameButtonBoxLabel: (Int, String) -> Unit = { _, _ -> },
    onSendWheelReport: (Int, Int, Int, Int, Int, Int, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onSendFlightReport: (Int, Int, Int, Int, Int, Int, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onSendMotionReport: (Int, Int, Int, Int, Int, Int, Int, Int, Boolean) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onSendButtonBoxReport: (Set<Int>) -> Unit = {},
    onUpdateAdvancedExtras: (Int, Int, Int) -> Unit = { _, _, _ -> },
    onResetSpecialized: () -> Unit = { gamepadState.resetAll() },
    onCycleStyle: () -> Unit = {},
    onToggleGyro: () -> Unit = {},
    onTouchpadMove: (dx: Int, dy: Int) -> Unit = { _, _ -> },
    onTouchpadClick: () -> Unit = {},
    macros: List<GamepadComboMacro> = emptyList(),
    onOpenCustomize: () -> Unit = {},
    onToggleAmoled: () -> Unit,
    onExitFullScreen: () -> Unit
) {
    val bgColor = if (amoledBlack) Color.Black else MaterialTheme.colorScheme.background
    val safeScale = controlScale.coerceIn(0.8f, 1.25f)
    val safeOpacity = controlOpacity.coerceIn(0.4f, 1.0f)
    val isSpecialistStage = hidProfile == HidControllerProfile.RACING_WHEEL ||
        hidProfile == HidControllerProfile.FLIGHT_STICK ||
        hidProfile == HidControllerProfile.MOTION_CONTROLLER ||
        hidProfile == HidControllerProfile.BUTTON_BOX
    val effectiveAnalogTriggers = analogTriggersEnabled || hidProfile == HidControllerProfile.ADVANCED_GAMEPAD
    val palette = rememberGamepadStylePalette(gamepadStyle)
    val useAsymmetricLayout = resolveAsymmetricLayout(gamepadStyle, layoutMode)
    val showTouchpad = resolveShowTouchpad(gamepadStyle, touchpadVisibility)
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
        gamepadState = gamepadState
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
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isSpecialistStage) {
            // Compact Full-Screen Header for Specialist HID Profiles (Wheel, Flight, Motion, Button Box)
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
        // Top Row: L2/L1 + Center Controls (Gyro + Tune + AMOLED + Style + Exit) + R1/R2
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (effectiveAnalogTriggers) {
                AnalogTriggerSlider(
                    label = gamepadStyle.l2Label,
                    value = gamepadState.leftTrigger / 255f,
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
                    pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_L2) != 0,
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

            // Center utility bar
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
                    value = gamepadState.rightTrigger / 255f,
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
                    pressed = (gamepadState.buttonsMask and BluetoothHidController.GAMEPAD_BTN_R2) != 0,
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

        // Responsive Landscape Handheld Body: Left Thumb Zone | Center Menu | Right Thumb Zone
        // Uses BoxWithConstraints so ABXY & D-Pad clusters stay strictly square and never collide or clip.
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val availW = maxWidth
            val availH = maxHeight
            val centerBtnW = if (availW < 760.dp) 48.dp else 54.dp
            val centerSpacing = 6.dp
            val centerW = (centerBtnW * 3 + centerSpacing * 2 + 8.dp).coerceAtMost(availW * 0.26f)
            val zoneOuterGap = 6.dp
            val sideW = ((availW - centerW - zoneOuterGap * 2) / 2f).coerceAtLeast(160.dp)
            val innerGap = if (sideW < 290.dp) 6.dp else 10.dp
            val l3InlineReserve = 54.dp // 48dp button + 6dp spacing

            // Keep L3/R3 beside sticks in asymmetric mode whenever width allows >= 92dp sticks + 128dp cluster;
            // gracefully stack below stick on ultra-narrow split-screen so ABXY never compresses.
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
            // In landscape Free Stick mode, expand the floating capture zone generously across
            // the full vertical height and available horizontal width without crowding D-pad/ABXY.
            val stickSize = if (freeSticksEnabled) {
                minOf(baseStickSize, (maxStickByWidth - 28.dp).coerceAtLeast(92.dp))
            } else {
                baseStickSize
            }
            val landscapeFreeZoneW = if (freeSticksEnabled) {
                maxStickByWidth.coerceIn(stickSize, stickSize + 72.dp)
            } else {
                stickSize
            }
            val landscapeFreeZoneH = if (freeSticksEnabled) {
                (availH - verticalL3Reserve - 4.dp).coerceAtLeast(stickSize + 56.dp)
            } else {
                stickSize
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(zoneOuterGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Zone (equal weight with Right Zone so sides never crowd each other)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.CenterStart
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
                                        onAxisChanged = { nx, ny -> gamepadState.updateLeftStick(nx, ny) }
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
                                        onAxisChanged = { nx, ny -> gamepadState.updateLeftStick(nx, ny) }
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
                                armCornerDp = palette.dpadCornerDp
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

                // Center Column: Optional DualSense Pad + SELECT / HOME / START + Macros + Live Coordinates
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    modifier = Modifier
                        .width(centerW)
                        .fillMaxHeight()
                ) {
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

                // Right Zone: Right Stick + ABXY Diamond (guaranteed square, zero squish)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.CenterEnd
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
                                    onAxisChanged = { nx, ny -> gamepadState.updateRightStick(nx, ny) }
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
                                    onAxisChanged = { nx, ny -> gamepadState.updateRightStick(nx, ny) }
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
                            holdLockEnabled = abxyHoldLockEnabled
                        )
                    }
                }
            }
        }
        if (hidProfile == HidControllerProfile.ADVANCED_GAMEPAD) {
            AdvancedGamepadExtrasStrip(
                hapticsEnabled = hapticsEnabled,
                onUpdateAdvancedExtras = onUpdateAdvancedExtras
            )
        }
        }
    }
    }
}

@Composable
private fun DpadCluster(
    hat: Int,
    onHatChanged: (Int) -> Unit,
    buttonSize: Dp,
    hapticsEnabled: Boolean = true,
    accent: Color = MaterialTheme.colorScheme.primary,
    armCornerDp: Int = 14
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibIntensity by rememberUpdatedState(LocalControllerVibrationIntensity.current)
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
                    val deadRadius = size.width.coerceAtMost(size.height) * 0.07f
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
                                ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = false)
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
        // Center pivot hub (glows tertiary on diagonal without showing NE/NW/SE/SW text)
        Surface(
            shape = CircleShape,
            color = if (isDiagonal) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surfaceContainerHighest,
            border = BorderStroke(
                width = if (isDiagonal) 1.5.dp else 1.dp,
                color = if (isDiagonal) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier.size(buttonSize * 0.62f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "•",
                    style = MonoTextStyle,
                    fontWeight = FontWeight.Bold,
                    color = if (isDiagonal) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        DpadArmVisual(
            icon = Icons.Filled.KeyboardArrowUp,
            contentDescription = "D-Pad Up",
            active = upActive,
            accent = accent,
            cornerDp = armCornerDp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(buttonSize)
                .testTag("gamepad_dpad_up")
        )
        DpadArmVisual(
            icon = Icons.Filled.KeyboardArrowDown,
            contentDescription = "D-Pad Down",
            active = downActive,
            accent = accent,
            cornerDp = armCornerDp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(buttonSize)
                .testTag("gamepad_dpad_down")
        )
        DpadArmVisual(
            icon = Icons.Filled.KeyboardArrowLeft,
            contentDescription = "D-Pad Left",
            active = leftActive,
            accent = accent,
            cornerDp = armCornerDp,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(buttonSize)
                .testTag("gamepad_dpad_left")
        )
        DpadArmVisual(
            icon = Icons.Filled.KeyboardArrowRight,
            contentDescription = "D-Pad Right",
            active = rightActive,
            accent = accent,
            cornerDp = armCornerDp,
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
    accent: Color = MaterialTheme.colorScheme.primary,
    cornerDp: Int = 14,
    modifier: Modifier = Modifier
) {
    val activeTint = if (accent.luminance() > 0.55f) MaterialTheme.colorScheme.onSurface else Color.White
    Surface(
        shape = RoundedCornerShape(cornerDp.dp),
        color = if (active) accent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (active) 2.dp else 1.dp,
            color = if (active) accent else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) activeTint else accent,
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
    hapticsEnabled: Boolean = true,
    gamepadStyle: GamepadStyle = GamepadStyle.XBOX,
    holdLockEnabled: Boolean = false
) {
    val vibCtx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibStrength by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    val scope = rememberCoroutineScope()
    val latestOnAbxyMaskChanged by rememberUpdatedState(onAbxyMaskChanged)
    val latestHoldLock by rememberUpdatedState(holdLockEnabled)
    var latchedMask by remember { mutableIntStateOf(0) }
    val padSpan = buttonSize * 2.68f

    LaunchedEffect(holdLockEnabled) {
        if (!holdLockEnabled && latchedMask != 0) {
            latchedMask = 0
            latestOnAbxyMaskChanged(0)
        }
    }

    val yActive = (buttonsMask and BluetoothHidController.GAMEPAD_BTN_Y) != 0
    val xActive = (buttonsMask and BluetoothHidController.GAMEPAD_BTN_X) != 0
    val bActive = (buttonsMask and BluetoothHidController.GAMEPAD_BTN_B) != 0
    val aActive = (buttonsMask and BluetoothHidController.GAMEPAD_BTN_A) != 0

    val yLatched = (latchedMask and BluetoothHidController.GAMEPAD_BTN_Y) != 0
    val xLatched = (latchedMask and BluetoothHidController.GAMEPAD_BTN_X) != 0
    val bLatched = (latchedMask and BluetoothHidController.GAMEPAD_BTN_B) != 0
    val aLatched = (latchedMask and BluetoothHidController.GAMEPAD_BTN_A) != 0

    val activeLabels = buildList {
        if (yActive) add(gamepadStyle.topLabel)
        if (xActive) add(gamepadStyle.leftLabel)
        if (bActive) add(gamepadStyle.rightLabel)
        if (aActive) add(gamepadStyle.bottomLabel)
    }
    val latchedLabels = buildList {
        if (yLatched) add(gamepadStyle.topLabel)
        if (xLatched) add(gamepadStyle.leftLabel)
        if (bLatched) add(gamepadStyle.rightLabel)
        if (aLatched) add(gamepadStyle.bottomLabel)
    }
    val isMultiPress = activeLabels.size >= 2
    val hasLatched = latchedLabels.isNotEmpty()
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(padSpan)
            .testTag("gamepad_abxy_pad")
            .pointerInput(buttonSize, holdLockEnabled) {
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

                    // Generous, sensitive hit radii so both single taps and adjacent combos
                    // (A+B, A+X, Y+B, Y+X) register easily without needing hard/exact presses.
                    val bridgeHitRadius = btnSizePx * 0.92f
                    val fallbackSnapRadius = btnSizePx * 1.12f
                    val centerDeadRadius = btnSizePx * 0.12f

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
                    var initialSingleBit = 0
                    var latchedDuringGesture = false
                    var unlatchCandidateBit = 0
                    var latchJob: Job? = null

                    fun scheduleLatchIfNeeded(combined: Int) {
                        latchJob?.cancel()
                        latchJob = null
                        if (!latestHoldLock) return
                        val isSingle = combined != 0 && (combined and (combined - 1)) == 0
                        if (!isSingle) return
                        if ((latchedMask and combined) != 0) return
                        latchJob = scope.launch {
                            delay(450L)
                            if (lastMask == combined) {
                                latchedDuringGesture = true
                                latchedMask = latchedMask or combined
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    ControllerVibrationEngine.quickPulse(vibCtx, true, vibStrength, heavy = true)
                                }
                                latestOnAbxyMaskChanged(lastMask or latchedMask)
                            }
                        }
                    }

                    fun dispatchPositions(positions: List<Offset>, isInitial: Boolean = false) {
                        var combined = 0
                        for (pos in positions) {
                            combined = combined or maskForPosition(pos)
                        }
                        if (isInitial) {
                            val isSingle = combined != 0 && (combined and (combined - 1)) == 0
                            initialSingleBit = if (isSingle) combined else 0
                            if (latestHoldLock && isSingle && (latchedMask and combined) != 0) {
                                unlatchCandidateBit = combined
                            }
                        } else if (combined != initialSingleBit) {
                            unlatchCandidateBit = 0
                        }
                        if (combined != lastMask) {
                            val newlyPressed = combined and lastMask.inv()
                            lastMask = combined
                            if (hapticsEnabled && newlyPressed != 0) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                ControllerVibrationEngine.quickPulse(vibCtx, true, vibStrength, heavy = false)
                            }
                            latestOnAbxyMaskChanged(combined or latchedMask)
                            scheduleLatchIfNeeded(combined)
                        }
                    }

                    dispatchPositions(listOf(firstDown.position), isInitial = true)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val activePointers = event.changes.filter { it.pressed }
                            event.changes.forEach { it.consume() }
                            if (activePointers.isEmpty()) break
                            dispatchPositions(activePointers.map { it.position })
                        }
                        if (unlatchCandidateBit != 0 && !latchedDuringGesture) {
                            latchedMask = latchedMask and unlatchCandidateBit.inv()
                        }
                    } finally {
                        latchJob?.cancel()
                        latestOnAbxyMaskChanged(latchedMask)
                    }
                }
            }
    ) {
        // Bridge connector lines light up when two adjacent face buttons are pressed simultaneously
        val comboLineColor = MaterialTheme.colorScheme.tertiary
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
                    color = if (bothActive) comboLineColor else outlineVariant.copy(alpha = 0.4f),
                    start = start,
                    end = end,
                    strokeWidth = if (bothActive) 4.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Active combo / lock badge floats outside the top of the press area so your thumb never hides it
        if (isMultiPress || hasLatched) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-30).dp)
                    .testTag("gamepad_abxy_combo_badge")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    if (hasLatched) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    val badgeText = when {
                        isMultiPress -> activeLabels.joinToString("+")
                        else -> "${stringResource(R.string.gamepad_lock_prefix)} ${latchedLabels.joinToString("+")}"
                    }
                    Text(
                        text = badgeText,
                        style = MonoTextStyle,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        val topAccent = when (gamepadStyle) {
            GamepadStyle.DUALSENSE -> MaterialTheme.colorScheme.secondary
            GamepadStyle.NINTENDO -> MaterialTheme.colorScheme.primary
            GamepadStyle.XBOX -> MaterialTheme.colorScheme.tertiary
        }
        val leftAccent = when (gamepadStyle) {
            GamepadStyle.DUALSENSE -> Color(0xFFC94A6D)
            GamepadStyle.NINTENDO -> MaterialTheme.colorScheme.tertiary
            GamepadStyle.XBOX -> MaterialTheme.colorScheme.primary
        }
        val rightAccent = when (gamepadStyle) {
            GamepadStyle.DUALSENSE -> MaterialTheme.colorScheme.error
            GamepadStyle.NINTENDO -> MaterialTheme.colorScheme.error
            GamepadStyle.XBOX -> MaterialTheme.colorScheme.error
        }
        val bottomAccent = when (gamepadStyle) {
            GamepadStyle.DUALSENSE -> Color(0xFF3B6FD4)
            GamepadStyle.NINTENDO -> MaterialTheme.colorScheme.secondary
            GamepadStyle.XBOX -> MaterialTheme.colorScheme.secondary
        }

        AbxyFaceVisual(
            label = gamepadStyle.topLabel,
            active = yActive,
            latched = yLatched,
            accent = topAccent,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(buttonSize)
                .testTag("gamepad_btn_y")
        )
        AbxyFaceVisual(
            label = gamepadStyle.leftLabel,
            active = xActive,
            latched = xLatched,
            accent = leftAccent,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(buttonSize)
                .testTag("gamepad_btn_x")
        )
        AbxyFaceVisual(
            label = gamepadStyle.rightLabel,
            active = bActive,
            latched = bLatched,
            accent = rightAccent,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(buttonSize)
                .testTag("gamepad_btn_b")
        )
        AbxyFaceVisual(
            label = gamepadStyle.bottomLabel,
            active = aActive,
            latched = aLatched,
            accent = bottomAccent,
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
    latched: Boolean = false,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val activeLabelColor = if (accent.luminance() > 0.55f) MaterialTheme.colorScheme.onSurface else Color.White
    Surface(
        shape = CircleShape,
        color = if (active) accent.copy(alpha = 0.48f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = when {
                latched -> 3.dp
                active -> 2.dp
                else -> 1.dp
            },
            color = when {
                latched -> MaterialTheme.colorScheme.tertiary
                active -> accent
                else -> MaterialTheme.colorScheme.outline
            }
        ),
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (active) activeLabelColor else accent
            )
            if (latched) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = activeLabelColor,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp)
                        .size(10.dp)
                )
            }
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
    cornerRadiusDp: Int = 14,
    hapticsEnabled: Boolean = true,
    isTrigger: Boolean = false,
    turbo: Boolean = false
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibIntensity by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    val scope = rememberCoroutineScope()
    val latestCallback by rememberUpdatedState(onPressChanged)
    val latestTurbo by rememberUpdatedState(turbo)
    val shape = if (isCircle) CircleShape else RoundedCornerShape(cornerRadiusDp.dp)
    val activeFillAlpha = if (isTrigger) 0.48f else 0.28f
    val borderWidth = when {
        pressed && isTrigger -> 2.5.dp
        pressed -> 2.dp
        else -> 1.dp
    }

    Surface(
        shape = shape,
        color = if (pressed) accent.copy(alpha = activeFillAlpha) else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = borderWidth,
            color = if (pressed) accent else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier.pointerInput(label, turbo) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = isTrigger)
                }
                var turboJob: Job? = null
                if (latestTurbo) {
                    turboJob = scope.launch {
                        while (true) {
                            latestCallback(true)
                            delay(45L)
                            latestCallback(false)
                            delay(45L)
                        }
                    }
                } else {
                    latestCallback(true)
                }
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val stillDown = event.changes.any { it.id == down.id && it.pressed }
                        event.changes.forEach { if (it.id == down.id) it.consume() }
                        if (!stillDown) break
                    }
                } finally {
                    turboJob?.cancel()
                    latestCallback(false)
                }
            }
        }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            if (isTrigger && pressed) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(0.72f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                        .background(accent)
                )
            }
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (pressed) MaterialTheme.colorScheme.onSurface else accent,
                    modifier = Modifier.size(22.dp)
                )
            } else if (turbo) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = if (pressed) MaterialTheme.colorScheme.onSurface else accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (pressed) MaterialTheme.colorScheme.onSurface else accent,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (pressed) MaterialTheme.colorScheme.onSurface else accent
                )
            }
        }
    }
}

@Composable
private fun AnalogTriggerSlider(
    label: String,
    value: Float,
    fillFromRight: Boolean,
    accent: Color,
    hapticsEnabled: Boolean,
    onValueChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val clamped = value.coerceIn(0f, 1f)
    val active = clamped > 0.02f
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibIntensity by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    val latestCallback by rememberUpdatedState(onValueChanged)
    val baseColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val outlineColor = if (active) accent else MaterialTheme.colorScheme.outline
    val pct = (clamped * 100f).roundToInt()

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = baseColor,
        border = BorderStroke(if (active) 2.5.dp else 1.dp, outlineColor),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .pointerInput(label, fillFromRight) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val widthPx = size.width.coerceAtLeast(1).toFloat()

                    fun computeFraction(x: Float): Float {
                        val raw = if (fillFromRight) (widthPx - x) / widthPx else x / widthPx
                        return raw.coerceIn(0f, 1f)
                    }

                    if (hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = true)
                    }
                    latestCallback(computeFraction(down.position.x))
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            latestCallback(computeFraction(change.position.x))
                        }
                    } finally {
                        latestCallback(0f)
                    }
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val fillW = size.width * clamped
                if (fillW > 0.5f) {
                    val startX = if (fillFromRight) size.width - fillW else 0f
                    drawRect(
                        color = accent.copy(alpha = 0.38f),
                        topLeft = Offset(startX, 0f),
                        size = androidx.compose.ui.geometry.Size(fillW, size.height)
                    )
                    val indicatorX = if (fillFromRight) startX else fillW
                    drawLine(
                        color = accent,
                        start = Offset(indicatorX, 0f),
                        end = Offset(indicatorX, size.height),
                        strokeWidth = 3.dp.toPx()
                    )
                }
                // Subtle direction cue chevrons along inactive edge
                val cueColor = accent.copy(alpha = if (active) 0.45f else 0.32f)
                val cy = size.height / 2f
                val step = 5.dp.toPx()
                val base = if (fillFromRight) size.width - 10.dp.toPx() else 10.dp.toPx()
                val dir = if (fillFromRight) -1f else 1f
                if (!active) {
                    drawLine(
                        color = cueColor,
                        start = Offset(base, cy - 5.dp.toPx()),
                        end = Offset(base + dir * step, cy),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = cueColor,
                        start = Offset(base, cy + 5.dp.toPx()),
                        end = Offset(base + dir * step, cy),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            val labelColor = if (clamped > 0.6f && accent.luminance() < 0.55f) Color.White else accent
            Text(
                text = if (active) "$label $pct%" else label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = labelColor,
                maxLines = 1,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

@Composable
private fun AnalogStickPad(
    label: String,
    accent: Color,
    size: Dp,
    freeStick: Boolean = false,
    freeZoneWidth: Dp = size,
    freeZoneHeight: Dp = size,
    stickClickEnabled: Boolean = false,
    stickClickLocked: Boolean = false,
    hapticsEnabled: Boolean = true,
    onStickClickTap: () -> Unit = {},
    onStickClickDoubleTap: () -> Unit = {},
    onAxisChanged: (normX: Float, normY: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val vibIntensity by rememberUpdatedState(LocalControllerVibrationIntensity.current)
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var freeOrigin by remember { mutableStateOf<Offset?>(null) }
    var active by remember { mutableStateOf(false) }
    val latestAxisCallback by rememberUpdatedState(onAxisChanged)
    val latestStickClickTap by rememberUpdatedState(onStickClickTap)
    val latestStickClickDoubleTap by rememberUpdatedState(onStickClickDoubleTap)
    val latestStickClickLocked by rememberUpdatedState(stickClickLocked)
    val latestHaptics by rememberUpdatedState(hapticsEnabled)
    val ringBase = MaterialTheme.colorScheme.surfaceContainerHigh
    val outlineColor = MaterialTheme.colorScheme.outline
    val lockedRingColor = MaterialTheme.colorScheme.tertiary

    val boxW = if (freeStick) freeZoneWidth.coerceAtLeast(size) else size
    val boxH = if (freeStick) freeZoneHeight.coerceAtLeast(size) else size
    val hasExpandedFreeZone = freeStick && (boxW > size + 2.dp || boxH > size + 2.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .width(boxW)
            .height(boxH)
            .pointerInput(label, size, freeStick, stickClickEnabled) {
                val stickDiamPx = size.toPx().coerceAtLeast(1f)
                val maxRadius = (stickDiamPx * 0.34f).coerceAtLeast(1f)
                val tapSlopPx = 14.dp.toPx()
                var lastTapUpMs = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    val downTimeMs = System.currentTimeMillis()
                    var maxMovePx = 0f
                    var releasedCleanly = false

                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val origin = if (freeStick) down.position else center
                    freeOrigin = if (freeStick) origin else null
                    active = true

                    fun dispatch(pos: Offset) {
                        val dx = pos.x - origin.x
                        val dy = pos.y - origin.y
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
                            val moveDist = hypot(change.position.x - downPos.x, change.position.y - downPos.y)
                            if (moveDist > maxMovePx) maxMovePx = moveDist
                            if (!change.pressed) {
                                releasedCleanly = true
                                break
                            }
                            dispatch(change.position)
                        }
                    } finally {
                        active = false
                        freeOrigin = null
                        knobOffset = Offset.Zero
                        latestAxisCallback(0f, 0f)
                    }

                    if (stickClickEnabled && releasedCleanly) {
                        val upTimeMs = System.currentTimeMillis()
                        val holdMs = upTimeMs - downTimeMs
                        if (maxMovePx <= tapSlopPx && holdMs <= 240L) {
                            if (latestStickClickLocked) {
                                // Single tap while sticky-locked unlatches immediately
                                lastTapUpMs = 0L
                                if (latestHaptics) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = false)
                                }
                                latestStickClickTap()
                            } else if (upTimeMs - lastTapUpMs <= 310L) {
                                // Quick double-tap latches Sticky L3/R3
                                lastTapUpMs = 0L
                                if (latestHaptics) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = true)
                                }
                                latestStickClickDoubleTap()
                            } else {
                                // Single quick tap fires momentary L3/R3 press
                                lastTapUpMs = upTimeMs
                                if (latestHaptics) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    ControllerVibrationEngine.quickPulse(context, true, vibIntensity, heavy = false)
                                }
                                latestStickClickTap()
                            }
                        } else {
                            lastTapUpMs = 0L
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val stickDiamPx = size.toPx().coerceAtMost(this.size.minDimension)
            val outerR = stickDiamPx / 2f - 4.dp.toPx()
            val knobR = outerR * 0.42f

            // Subtle capture-zone frame when Free Analog Stick area is expanded
            if (hasExpandedFreeZone) {
                val pad = 2.dp.toPx()
                drawRoundRect(
                    color = (if (active) accent else outlineColor).copy(alpha = if (active) 0.24f else 0.14f),
                    topLeft = Offset(pad, pad),
                    size = androidx.compose.ui.geometry.Size(this.size.width - pad * 2f, this.size.height - pad * 2f),
                    cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            val drawCenter = if (freeStick && freeOrigin != null) {
                val minX = outerR + 3.dp.toPx()
                val maxX = (this.size.width - outerR - 3.dp.toPx()).coerceAtLeast(minX)
                val minY = outerR + 3.dp.toPx()
                val maxY = (this.size.height - outerR - 3.dp.toPx()).coerceAtLeast(minY)
                Offset(
                    x = freeOrigin!!.x.coerceIn(minX, maxX),
                    y = freeOrigin!!.y.coerceIn(minY, maxY)
                )
            } else {
                center
            }

            // Resting boundary faint guide when stick is floating away from center
            if (freeStick && active && drawCenter != center) {
                drawCircle(
                    color = outlineColor.copy(alpha = 0.22f),
                    radius = outerR,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Outer housing
            drawCircle(color = ringBase, radius = outerR, center = drawCenter)
            drawCircle(
                color = when {
                    stickClickLocked -> lockedRingColor
                    active -> accent
                    else -> outlineColor
                },
                radius = outerR,
                center = drawCenter,
                style = Stroke(
                    width = when {
                        stickClickLocked -> 3.dp.toPx()
                        active -> 2.5.dp.toPx()
                        else -> 1.5.dp.toPx()
                    }
                )
            )
            // Inner deadzone guide ring
            drawCircle(
                color = outlineColor.copy(alpha = 0.45f),
                radius = outerR * 0.45f,
                center = drawCenter,
                style = Stroke(width = 1.dp.toPx())
            )

            // Vector line from pivot to thumbstick puck
            val puckCenter = drawCenter + knobOffset
            if (active) {
                drawLine(
                    color = (if (stickClickLocked) lockedRingColor else accent).copy(alpha = 0.65f),
                    start = drawCenter,
                    end = puckCenter,
                    strokeWidth = 3.dp.toPx()
                )
            }

            // Thumbstick puck
            val puckAccent = if (stickClickLocked) lockedRingColor else accent
            drawCircle(
                color = when {
                    stickClickLocked -> lockedRingColor.copy(alpha = 0.42f)
                    active -> accent.copy(alpha = 0.35f)
                    else -> accent.copy(alpha = 0.16f)
                },
                radius = knobR,
                center = puckCenter
            )
            drawCircle(
                color = puckAccent,
                radius = knobR,
                center = puckCenter,
                style = Stroke(width = if (stickClickLocked) 2.5.dp.toPx() else 2.dp.toPx())
            )
        }
        if (!active) {
            if (stickClickLocked) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "${label}3 sticky locked",
                        tint = lockedRingColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "${label}3",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = lockedRingColor
                    )
                }
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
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

@Composable
private fun rememberGamepadGyroEffect(
    enabled: Boolean,
    sensitivity: Float,
    gamepadState: VirtualGamepadControllerState
): Boolean {
    val context = LocalContext.current
    val sensorManager = remember(context) {
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }
    val gyroSensor = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    }
    val latestSensitivity by rememberUpdatedState(sensitivity)

    DisposableEffect(enabled, gyroSensor, gamepadState) {
        if (!enabled || sensorManager == null || gyroSensor == null) {
            gamepadState.clearGyroAim()
            return@DisposableEffect onDispose {}
        }

        var smoothX = 0f
        var smoothY = 0f
        val deadzone = 0.06f
        val alpha = 0.38f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type != Sensor.TYPE_GYROSCOPE) return
                val gxRaw = event.values[0]
                val gyRaw = event.values[1]
                val gzRaw = event.values[2]

                @Suppress("DEPRECATION")
                val rotation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    context.display?.rotation ?: Surface.ROTATION_0
                } else {
                    (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
                        ?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                }

                val (rawAimX, rawAimY) = when (rotation) {
                    Surface.ROTATION_90 -> (-gxRaw) to gyRaw
                    Surface.ROTATION_270 -> gxRaw to (-gyRaw)
                    Surface.ROTATION_180 -> gzRaw to gxRaw
                    else -> (-gzRaw) to (-gxRaw)
                }

                val filteredX = if (abs(rawAimX) > deadzone) rawAimX else 0f
                val filteredY = if (abs(rawAimY) > deadzone) rawAimY else 0f

                val scale = latestSensitivity * 0.45f
                val targetX = (filteredX * scale).coerceIn(-1f, 1f)
                val targetY = (filteredY * scale).coerceIn(-1f, 1f)

                smoothX += (targetX - smoothX) * alpha
                smoothY += (targetY - smoothY) * alpha

                if (abs(smoothX) < 0.015f) smoothX = 0f
                if (abs(smoothY) < 0.015f) smoothY = 0f

                gamepadState.updateGyroAim(smoothX, smoothY)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, gyroSensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose {
            sensorManager.unregisterListener(listener)
            gamepadState.clearGyroAim()
        }
    }

    return gyroSensor != null
}

@Composable
private fun GyroToggleChip(
    enabled: Boolean,
    available: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = enabled && available
    val bgColor = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    val fgColor = when {
        !available -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        active -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant

    Surface(
        onClick = onToggle,
        enabled = available,
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.ScreenRotation,
                contentDescription = if (active) "Disable gyro aim" else "Enable gyro aim",
                tint = fgColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = stringResource(
                    when {
                        !available -> R.string.gamepad_no_gyro
                        active -> R.string.gamepad_gyro_on
                        else -> R.string.gamepad_gyro_off
                    }
                ),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = fgColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DualSenseTouchpadSurface(
    hapticsEnabled: Boolean,
    onMove: (dx: Int, dy: Int) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val latestMove by rememberUpdatedState(onMove)
    val latestClick by rememberUpdatedState(onClick)
    var touchPos by remember { mutableStateOf<Offset?>(null) }
    var pressed by remember { mutableStateOf(false) }

    val padShape = RoundedCornerShape(
        topStart = 8.dp,
        topEnd = 8.dp,
        bottomStart = 20.dp,
        bottomEnd = 20.dp
    )
    val padBg = if (pressed) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val lightBarColor = if (pressed) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    }
    val dotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
    val borderColor = if (pressed) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = padShape,
        color = padBg,
        border = BorderStroke(if (pressed) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .clip(padShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    val startTime = down.uptimeMillis
                    val startPos = down.position
                    var lastPos = startPos
                    var residualX = 0f
                    var residualY = 0f
                    var moved = false
                    val slopPx = 10.dp.toPx()

                    touchPos = down.position
                    pressed = true

                    try {
                        do {
                            val event = awaitPointerEvent()
                            val pointer = event.changes.firstOrNull { it.id == down.id }
                            if (pointer != null && pointer.pressed) {
                                val delta = pointer.position - lastPos
                                lastPos = pointer.position
                                touchPos = pointer.position
                                if (!moved && (pointer.position - startPos).getDistance() > slopPx) {
                                    moved = true
                                }
                                if (moved) {
                                    residualX += delta.x * 1.5f
                                    residualY += delta.y * 1.5f
                                    val dx = residualX.roundToInt()
                                    val dy = residualY.roundToInt()
                                    if (dx != 0 || dy != 0) {
                                        residualX -= dx
                                        residualY -= dy
                                        latestMove(dx, dy)
                                    }
                                }
                                pointer.consume()
                            } else {
                                event.changes.forEach { it.consume() }
                                break
                            }
                        } while (event.changes.any { it.pressed })

                        val elapsed = (eventTimeOrFallback(startTime))
                        if (!moved && elapsed < 300L) {
                            if (hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            latestClick()
                        }
                    } finally {
                        pressed = false
                        touchPos = null
                    }
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Iconic DualSense side light bars
                val barWidth = 3.dp.toPx()
                val barTop = size.height * 0.14f
                val barBottom = size.height * 0.86f
                drawLine(
                    color = lightBarColor,
                    start = Offset(barWidth * 1.5f, barTop),
                    end = Offset(barWidth * 1.5f, barBottom),
                    strokeWidth = barWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = lightBarColor,
                    start = Offset(size.width - barWidth * 1.5f, barTop),
                    end = Offset(size.width - barWidth * 1.5f, barBottom),
                    strokeWidth = barWidth,
                    cap = StrokeCap.Round
                )

                // Micro dot matrix surface texture
                val cols = 9
                val rows = 3
                val padX = size.width * 0.16f
                val padY = size.height * 0.24f
                val stepX = (size.width - padX * 2f) / (cols - 1)
                val stepY = (size.height - padY * 2f) / (rows - 1)
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        drawCircle(
                            color = dotColor,
                            radius = 1.4.dp.toPx(),
                            center = Offset(padX + c * stepX, padY + r * stepY)
                        )
                    }
                }

                // Active touch puck glow
                touchPos?.let { p ->
                    drawCircle(
                        color = lightBarColor.copy(alpha = 0.26f),
                        radius = 16.dp.toPx(),
                        center = p
                    )
                    drawCircle(
                        color = lightBarColor,
                        radius = 6.dp.toPx(),
                        center = p
                    )
                }
            }

            if (!pressed) {
                Text(
                    text = stringResource(R.string.gamepad_touchpad_label),
                    style = MonoTextStyle.copy(fontSize = 9.sp, letterSpacing = 1.6.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}

private fun eventTimeOrFallback(startUptimeMs: Long): Long =
    (android.os.SystemClock.uptimeMillis() - startUptimeMs).coerceAtLeast(0L)
