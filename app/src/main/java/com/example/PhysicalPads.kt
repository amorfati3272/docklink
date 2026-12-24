package com.example

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.core.hid.PadFrame
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks connected physical USB/Bluetooth gamepads by Android [InputDevice] ID and routes one
 * selected source as player 1 atomic [PadFrame] reports. Releasing or disconnecting the source
 * emits a neutral [PadFrame] so held axes and buttons never stick on the host.
 */
class PhysicalPads(context: Context) {
    private val inputManager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
    private val handler = Handler(Looper.getMainLooper())

    var devices: List<Pair<Int, String>> by mutableStateOf(emptyList())
        private set

    private val _deviceFlow = MutableStateFlow<List<Pair<Int, String>>>(emptyList())
    val deviceFlow: StateFlow<List<Pair<Int, String>>> = _deviceFlow.asStateFlow()

    @Volatile private var routedDeviceId: Int? = null
    @Volatile private var sink: ((PadFrame) -> Unit)? = null
    @Volatile private var currentFrame: PadFrame = PadFrame()

    private val listener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refresh()
        override fun onInputDeviceRemoved(deviceId: Int) {
            if (deviceId == routedDeviceId) {
                emitNeutral()
                routedDeviceId = null
                sink = null
            }
            refresh()
        }
        override fun onInputDeviceChanged(deviceId: Int) = refresh()
    }

    init {
        refresh()
        inputManager?.registerInputDeviceListener(listener, handler)
    }

    fun refresh() {
        val ids = inputManager?.inputDeviceIds ?: InputDevice.getDeviceIds()
        val updated = ids.toList().mapNotNull { id ->
            val dev = InputDevice.getDevice(id) ?: return@mapNotNull null
            if (!isGamepad(dev)) return@mapNotNull null
            id to (dev.name.ifBlank { "Gamepad #$id" })
        }.sortedBy { it.first }
        devices = updated
        _deviceFlow.value = updated
    }

    fun route(deviceId: Int?, onFrame: ((PadFrame) -> Unit)?) {
        val prevSink = sink
        if (prevSink != null && (deviceId != routedDeviceId || onFrame == null)) {
            currentFrame = PadFrame()
            prevSink(currentFrame)
        }
        routedDeviceId = deviceId
        sink = onFrame
        currentFrame = PadFrame()
        if (deviceId != null && onFrame != null) {
            onFrame(currentFrame)
        }
    }

    fun releaseNeutral() {
        emitNeutral()
    }

    private fun emitNeutral() {
        val target = sink ?: return
        currentFrame = PadFrame()
        target(currentFrame)
    }

    fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val id = routedDeviceId ?: return false
        val target = sink ?: return false
        if (event.deviceId != id) return false
        val action = event.action
        if (action != KeyEvent.ACTION_DOWN && action != KeyEvent.ACTION_UP) return false
        val bit = mapKeyCodeToBit(event.keyCode)
        if (bit == 0) return false
        if (event.repeatCount > 0 && action == KeyEvent.ACTION_DOWN) return true
        val next = currentFrame.key(bit, action == KeyEvent.ACTION_DOWN)
        currentFrame = next
        target(next)
        return true
    }

    fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val id = routedDeviceId ?: return false
        val target = sink ?: return false
        if (event.deviceId != id || event.action != MotionEvent.ACTION_MOVE) return false
        val lx = (event.getAxisValue(MotionEvent.AXIS_X) * 32767f).toInt().coerceIn(-32767, 32767)
        val ly = (event.getAxisValue(MotionEvent.AXIS_Y) * 32767f).toInt().coerceIn(-32767, 32767)
        val rx = (event.getAxisValue(MotionEvent.AXIS_Z) * 32767f).toInt().coerceIn(-32767, 32767)
        val ry = (event.getAxisValue(MotionEvent.AXIS_RZ) * 32767f).toInt().coerceIn(-32767, 32767)
        val ltRaw = maxOf(
            event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_BRAKE)
        )
        val rtRaw = maxOf(
            event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_GAS)
        )
        val lt = (ltRaw * 65535f).toInt().coerceIn(0, 65535)
        val rt = (rtRaw * 65535f).toInt().coerceIn(0, 65535)
        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val hat = when {
            hatY < -0.5f && hatX < -0.5f -> 7
            hatY < -0.5f && hatX > 0.5f -> 1
            hatY < -0.5f -> 0
            hatY > 0.5f && hatX > 0.5f -> 3
            hatY > 0.5f && hatX < -0.5f -> 5
            hatY > 0.5f -> 4
            hatX > 0.5f -> 2
            hatX < -0.5f -> 6
            else -> 8
        }
        val next = currentFrame.copy(hat = hat, lx = lx, ly = ly, rx = rx, ry = ry, lt = lt, rt = rt)
        currentFrame = next
        target(next)
        return true
    }

    fun close() {
        emitNeutral()
        routedDeviceId = null
        sink = null
        inputManager?.unregisterInputDeviceListener(listener)
    }

    companion object {
        private fun isGamepad(dev: InputDevice): Boolean {
            val s = dev.sources
            return (s and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (s and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        }

        fun mapKeyCodeToBit(keyCode: Int): Int = when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> 1 shl 0
            KeyEvent.KEYCODE_BUTTON_B -> 1 shl 1
            KeyEvent.KEYCODE_BUTTON_X -> 1 shl 2
            KeyEvent.KEYCODE_BUTTON_Y -> 1 shl 3
            KeyEvent.KEYCODE_BUTTON_L1 -> 1 shl 4
            KeyEvent.KEYCODE_BUTTON_R1 -> 1 shl 5
            KeyEvent.KEYCODE_BUTTON_L2 -> 1 shl 6
            KeyEvent.KEYCODE_BUTTON_R2 -> 1 shl 7
            KeyEvent.KEYCODE_BUTTON_SELECT -> 1 shl 8
            KeyEvent.KEYCODE_BUTTON_START -> 1 shl 9
            KeyEvent.KEYCODE_BUTTON_THUMBL -> 1 shl 10
            KeyEvent.KEYCODE_BUTTON_THUMBR -> 1 shl 11
            KeyEvent.KEYCODE_BUTTON_MODE -> 1 shl 12
            else -> 0
        }
    }
}
