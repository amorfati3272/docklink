package com.example.core.hid

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

/** Complete report in DockLink units. A button event preserves every analog value. */
data class PadFrame(
    val buttons: Int = 0,
    val hat: Int = 8,
    val lx: Int = 0,
    val ly: Int = 0,
    val rx: Int = 0,
    val ry: Int = 0,
    val lt: Int = 0,
    val rt: Int = 0
) {
    fun key(bit: Int, down: Boolean) =
        copy(buttons = if (down) buttons or bit else buttons and bit.inv())

    fun emit(send: (Int, Int, Int, Int, Int, Int, Int, Int) -> Boolean) =
        send(buttons, hat, lx, ly, rx, ry, lt, rt)
}

data class PadTuning(
    val dead: Int = 0,
    val anti: Int = 0,
    val curve: Int = 100,
    val limit: Int = 100,
    val trigger: Int = 100
) {
    fun axis(value: Int): Int {
        val v = value.coerceIn(-32767, 32767)
        val start = dead.coerceIn(0, 40) / 100.0
        val end = limit.coerceIn(50, 100) / 100.0
        val x = ((abs(v) / 32767.0 - start) / (end - start)).coerceIn(0.0, 1.0)
        if (x == 0.0) return 0
        val floor = anti.coerceIn(0, 40) / 100.0
        val result = floor + (1 - floor) * x.pow(curve.coerceIn(50, 200) / 100.0)
        return (result * if (v < 0) -32767 else 32767).roundToInt()
    }

    fun pedal(value: Int): Int =
        value.coerceIn(0, 65535).times(100).div(trigger.coerceIn(50, 100)).coerceAtMost(65535)
}
