package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.core.hid.BluetoothHidController
import com.example.data.GamepadGyroTarget
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Shared state holder for the Virtual Controller so portrait and full-screen landscape
 * modes drive the exact same genuine 16-bit HID Gamepad & Wireless ADB pipeline.
 *
 * - Sticks are maintained at full signed 16-bit resolution (-32767..32767).
 * - Triggers are maintained at full unsigned 16-bit resolution (0..65535).
 * - Analog trigger axes and digital L2/R2 HID button bits are decoupled via
 *   [digitalTriggerButtonsEnabledProvider].
 */
class VirtualGamepadControllerState(
    private val isBluetoothHidProvider: () -> Boolean,
    private val digitalTriggerButtonsEnabledProvider: () -> Boolean = { true },
    private val onSendHidGamepad16: (buttonsMask: Int, hat: Int, lx16: Int, ly16: Int, rx16: Int, ry16: Int, lt16: Int, rt16: Int) -> Unit,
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

    // Genuine 16-bit primary axis state
    var leftX16 by mutableIntStateOf(0)
        private set
    var leftY16 by mutableIntStateOf(0)
        private set
    var rightX16 by mutableIntStateOf(0)
        private set
    var rightY16 by mutableIntStateOf(0)
        private set
    var leftTrigger16 by mutableIntStateOf(0)
        private set
    var rightTrigger16 by mutableIntStateOf(0)
        private set

    // Derived 8-bit views for compact HUD readouts & DSU snapshots
    val leftX: Int get() = (leftX16 * 127 / 32767).coerceIn(-127, 127)
    val leftY: Int get() = (leftY16 * 127 / 32767).coerceIn(-127, 127)
    val rightX: Int get() = (rightX16 * 127 / 32767).coerceIn(-127, 127)
    val rightY: Int get() = (rightY16 * 127 / 32767).coerceIn(-127, 127)
    val leftTrigger: Int get() = (leftTrigger16 * 255 / 65535).coerceIn(0, 255)
    val rightTrigger: Int get() = (rightTrigger16 * 255 / 65535).coerceIn(0, 255)

    var l3StickyLocked by mutableStateOf(false)
        private set
    var r3StickyLocked by mutableStateOf(false)
        private set

    /** Incremented on every [resetAll] so child controls (e.g. Advanced Extras Strip) reset cleanly. */
    var resetNonce by mutableIntStateOf(0)
        private set

    private var l3ManualHeld = false
    private var r3ManualHeld = false
    private var l3TapHeld = false
    private var r3TapHeld = false

    private var lastAdbStickDir: Int = -1
    private var lastAdbHatDir: Int = -1
    private var lastAdbCameraSwipeMs: Long = 0L

    private var stickRightX = 0f
    private var stickRightY = 0f
    private var gyroRightX = 0f
    private var gyroRightY = 0f

    val activeAdbLeftStickKey: Int
        get() = when {
            leftY16 < -18500 -> 19 // DPAD_UP
            leftY16 > 18500 -> 20  // DPAD_DOWN
            leftX16 < -18500 -> 21 // DPAD_LEFT
            leftX16 > 18500 -> 22  // DPAD_RIGHT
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

        val isL2 = buttonBit == BluetoothHidController.GAMEPAD_BTN_L2
        val isR2 = buttonBit == BluetoothHidController.GAMEPAD_BTN_R2
        val digitalTriggers = digitalTriggerButtonsEnabledProvider()

        val nextMask = if (isL2 || isR2) {
            if (pressed && digitalTriggers) buttonsMask or buttonBit else buttonsMask and buttonBit.inv()
        } else {
            if (pressed) buttonsMask or buttonBit else buttonsMask and buttonBit.inv()
        }
        val nextLt16 = if (isL2) (if (pressed) 65535 else 0) else leftTrigger16
        val nextRt16 = if (isR2) (if (pressed) 65535 else 0) else rightTrigger16

        if (nextMask == buttonsMask && nextLt16 == leftTrigger16 && nextRt16 == rightTrigger16) return
        buttonsMask = nextMask
        leftTrigger16 = nextLt16
        rightTrigger16 = nextRt16
        if (isBluetoothHidProvider()) {
            emitHid()
        } else {
            emitAdbKey(adbKeyCode, pressed)
        }
        emitSnapshot()
    }

    fun setAnalogTrigger(isLeft: Boolean, fraction: Float) {
        val val16 = (fraction.coerceIn(0f, 1f) * 65535f).roundToInt()
        val bit = if (isLeft) BluetoothHidController.GAMEPAD_BTN_L2 else BluetoothHidController.GAMEPAD_BTN_R2
        val adbKey = if (isLeft) 104 else 105
        val prev16 = if (isLeft) leftTrigger16 else rightTrigger16
        val wasPressed = (buttonsMask and bit) != 0
        val thresholdReached = val16 >= 3084 // ~4.7% travel
        val emitDigitalBit = digitalTriggerButtonsEnabledProvider() && thresholdReached
        val nextMask = if (emitDigitalBit) buttonsMask or bit else buttonsMask and bit.inv()

        if (val16 == prev16 && nextMask == buttonsMask) return
        if (isLeft) leftTrigger16 = val16 else rightTrigger16 = val16
        buttonsMask = nextMask
        if (isBluetoothHidProvider()) {
            emitHid()
        } else if (thresholdReached != wasPressed) {
            emitAdbKey(adbKey, thresholdReached)
        }
        emitSnapshot()
    }

    /** Clears lingering digital L2/R2 button bits if the user toggles Digital Trigger Buttons off mid-session. */
    fun syncTriggerDigitalConfig() {
        if (!digitalTriggerButtonsEnabledProvider()) {
            val triggerBits = BluetoothHidController.GAMEPAD_BTN_L2 or BluetoothHidController.GAMEPAD_BTN_R2
            val cleaned = buttonsMask and triggerBits.inv()
            if (cleaned != buttonsMask) {
                buttonsMask = cleaned
                if (isBluetoothHidProvider()) emitHid()
                emitSnapshot()
            }
        }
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
        val ix16 = (normX.coerceIn(-1f, 1f) * 32767f).roundToInt()
        val iy16 = (normY.coerceIn(-1f, 1f) * 32767f).roundToInt()
        if (ix16 == leftX16 && iy16 == leftY16) return
        leftX16 = ix16
        leftY16 = iy16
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
        val rx = rightX16 / 32767f
        val ry = rightY16 / 32767f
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
        val ix16 = ((stickRightX + gyroRightX).coerceIn(-1f, 1f) * 32767f).roundToInt()
        val iy16 = ((stickRightY + gyroRightY).coerceIn(-1f, 1f) * 32767f).roundToInt()
        if (ix16 == rightX16 && iy16 == rightY16) return
        rightX16 = ix16
        rightY16 = iy16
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
        leftX16 = 0
        leftY16 = 0
        rightX16 = 0
        rightY16 = 0
        leftTrigger16 = 0
        rightTrigger16 = 0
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
        resetNonce++
        onResetHidGamepad()
        emitSnapshot()
    }

    private fun emitHid() {
        onSendHidGamepad16(
            buttonsMask,
            hat,
            leftX16,
            leftY16,
            rightX16,
            rightY16,
            leftTrigger16,
            rightTrigger16
        )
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
    digitalTriggerButtonsEnabled: Boolean = true,
    onSendHidGamepad: ((buttonsMask: Int, hat: Int, lx: Int, ly: Int, rx: Int, ry: Int, lt: Int, rt: Int) -> Unit)? = null,
    onSendHidGamepad16: ((buttonsMask: Int, hat: Int, lx16: Int, ly16: Int, rx16: Int, ry16: Int, lt16: Int, rt16: Int) -> Unit)? = null,
    onResetHidGamepad: () -> Unit,
    onSendAdbKey: (Int) -> Unit,
    onSendAdbKeyAction: ((Int, Boolean) -> Unit)? = null,
    onSendAdbSwipe: ((Float, Float, Float, Float) -> Unit)? = null,
    onGamepadSnapshot: ((Int, Int, Int, Int, Int, Int, Int, Int) -> Unit)? = null
): VirtualGamepadControllerState {
    val latestIsHid by rememberUpdatedState(isBluetoothHid)
    val latestDigitalTriggers by rememberUpdatedState(digitalTriggerButtonsEnabled)
    val latestSendHid8 by rememberUpdatedState(onSendHidGamepad)
    val latestSendHid16 by rememberUpdatedState(onSendHidGamepad16)
    val latestResetHid by rememberUpdatedState(onResetHidGamepad)
    val latestSendAdb by rememberUpdatedState(onSendAdbKey)
    val latestSendAdbAction by rememberUpdatedState(onSendAdbKeyAction)
    val latestSendAdbSwipe by rememberUpdatedState(onSendAdbSwipe)
    val latestSnapshot by rememberUpdatedState(onGamepadSnapshot)

    val state = remember {
        VirtualGamepadControllerState(
            isBluetoothHidProvider = { latestIsHid },
            digitalTriggerButtonsEnabledProvider = { latestDigitalTriggers },
            onSendHidGamepad16 = { b, h, lx16, ly16, rx16, ry16, lt16, rt16 ->
                val cb16 = latestSendHid16
                if (cb16 != null) {
                    cb16(b, h, lx16, ly16, rx16, ry16, lt16, rt16)
                } else {
                    latestSendHid8?.invoke(
                        b,
                        h,
                        (lx16 * 127 / 32767).coerceIn(-127, 127),
                        (ly16 * 127 / 32767).coerceIn(-127, 127),
                        (rx16 * 127 / 32767).coerceIn(-127, 127),
                        (ry16 * 127 / 32767).coerceIn(-127, 127),
                        (lt16 * 255 / 65535).coerceIn(0, 255),
                        (rt16 * 255 / 65535).coerceIn(0, 255)
                    )
                }
            },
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

    LaunchedEffect(digitalTriggerButtonsEnabled) {
        state.syncTriggerDigitalConfig()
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
    val rightActive = !isBluetoothHid && (abs(state.rightX16) > 5600 || abs(state.rightY16) > 5600)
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

@Composable
internal fun rememberGamepadGyroEffect(
    enabled: Boolean,
    sensitivity: Float,
    gyroTarget: GamepadGyroTarget,
    gamepadState: VirtualGamepadControllerState,
    onGyroAdvancedAxes: (slider16: Int, dial16: Int) -> Unit
): Boolean {
    val context = LocalContext.current
    val sensorManager = remember(context) {
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }
    val gyroSensor = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    }
    val latestSensitivity by rememberUpdatedState(sensitivity)
    val latestTarget by rememberUpdatedState(gyroTarget)
    val latestAdvancedAxes by rememberUpdatedState(onGyroAdvancedAxes)

    DisposableEffect(enabled, gyroTarget, gyroSensor, gamepadState) {
        if (!enabled || sensorManager == null || gyroSensor == null) {
            gamepadState.clearGyroAim()
            if (gyroTarget == GamepadGyroTarget.ADVANCED_AXES) {
                latestAdvancedAxes(32768, 32768)
            }
            return@DisposableEffect onDispose {}
        }

        // If routing to advanced axes, make sure Right Stick gyro offset is zeroed out immediately
        if (gyroTarget == GamepadGyroTarget.ADVANCED_AXES) {
            gamepadState.clearGyroAim()
        }

        var smoothX = 0f
        var smoothY = 0f
        var lastSlider16 = -1
        var lastDial16 = -1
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

                if (latestTarget == GamepadGyroTarget.ADVANCED_AXES) {
                    // Center at 32768 so yaw/pitch map cleanly across full 0..65535 16-bit Slider/Dial
                    val slider16 = (32768f + smoothX * 32767f).roundToInt().coerceIn(0, 65535)
                    val dial16 = (32768f + smoothY * 32767f).roundToInt().coerceIn(0, 65535)
                    if (slider16 != lastSlider16 || dial16 != lastDial16) {
                        lastSlider16 = slider16
                        lastDial16 = dial16
                        latestAdvancedAxes(slider16, dial16)
                    }
                } else {
                    gamepadState.updateGyroAim(smoothX, smoothY)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, gyroSensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose {
            sensorManager.unregisterListener(listener)
            gamepadState.clearGyroAim()
            if (latestTarget == GamepadGyroTarget.ADVANCED_AXES) {
                latestAdvancedAxes(32768, 32768)
            }
        }
    }

    return gyroSensor != null
}
