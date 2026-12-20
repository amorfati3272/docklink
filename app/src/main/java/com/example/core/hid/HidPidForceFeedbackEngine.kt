package com.example.core.hid

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Standard USB-HID Physical Interface Device (PID 1.0, Usage Page 0x0F) Force Feedback Engine.
 *
 * Implements the standard host-to-device PID protocol used by Windows DirectInput (pid.dll),
 * Linux hid-pidff, and Steam Input:
 * - Feature SET: Create New Effect (Report ID 13)
 * - Feature GET: PID Block Load (Report ID 14), PID Pool (Report ID 15)
 * - Input GET:   PID State (Report ID 16)
 * - Output SET / Interrupt:
 *   - Set Effect (Report ID 5)
 *   - Set Envelope (Report ID 6)
 *   - Set Constant Force (Report ID 7)
 *   - Set Periodic (Report ID 8)
 *   - Effect Operation (Report ID 9: Start / Start Solo / Stop)
 *   - PID Block Free (Report ID 10)
 *   - PID Device Control (Report ID 11: Enable/Disable Actuators, Stop All, Reset, Pause, Continue)
 *   - Device Gain (Report ID 12)
 */
class HidPidForceFeedbackEngine(
    private val scope: CoroutineScope
) {
    data class ForceFeedbackCommand(
        val active: Boolean,
        val level: Float,
        val durationMs: Long,
        val periodMs: Int = 0,
        val waveformSteps: IntArray? = null
    )

    private data class PidEffectSlot(
        val index: Int,
        var effectType: Int = ET_CONSTANT,
        var durationMs: Int = DURATION_INFINITE,
        var startDelayMs: Int = 0,
        var gain: Int = 255,
        var constantMagnitude: Int = 0, // -10000..10000
        var periodicMagnitude: Int = 0, // 0..10000
        var periodicOffset: Int = 0,    // -10000..10000
        var periodicPeriodMs: Int = 0,  // 0..32767
        var attackLevel: Int = 255,
        var fadeLevel: Int = 255,
        var playing: Boolean = false,
        var loopCount: Int = 1,
        var playEndElapsedMs: Long = 0L
    )

    private val lock = Any()
    private val slots = arrayOfNulls<PidEffectSlot>(MAX_EFFECTS)
    private var lastLoadedBlockIndex: Int = 0
    private var lastBlockLoadStatus: Int = BLOCK_LOAD_SUCCESS
    private var actuatorsEnabled: Boolean = true
    private var devicePaused: Boolean = false
    private var deviceGain: Int = 255
    private var stopTimerJob: Job? = null

    @Volatile
    var onForceFeedbackChanged: ((ForceFeedbackCommand) -> Unit)? = null

    /**
     * Handles Feature SET_REPORT (Create New Effect, Report ID 13).
     * Returns true if the report ID was recognized and handled.
     */
    fun handleFeatureSetReport(reportId: Int, data: ByteArray?): Boolean {
        if (reportId != REPORT_ID_PID_CREATE_NEW_EFFECT) return false
        val effectType = if (data != null && data.isNotEmpty()) (data[0].toInt() and 0xFF) else ET_CONSTANT
        synchronized(lock) {
            val freeIdx = findFreeSlotLocked()
            if (freeIdx == -1) {
                lastLoadedBlockIndex = 0
                lastBlockLoadStatus = BLOCK_LOAD_FULL
            } else {
                val blockIndex = freeIdx + 1
                slots[freeIdx] = PidEffectSlot(
                    index = blockIndex,
                    effectType = effectType.coerceIn(ET_CONSTANT, ET_SAWTOOTH_DOWN)
                )
                lastLoadedBlockIndex = blockIndex
                lastBlockLoadStatus = BLOCK_LOAD_SUCCESS
            }
        }
        return true
    }

    /**
     * Builds the live payload for Feature GET_REPORT (Block Load ID 14, PID Pool ID 15)
     * and Input GET_REPORT (PID State ID 16).
     */
    fun buildGetReportPayload(reportId: Int): ByteArray? = synchronized(lock) {
        when (reportId) {
            REPORT_ID_PID_BLOCK_LOAD -> {
                val usedCount = slots.count { it != null }
                val freeRam = ((MAX_EFFECTS - usedCount) * BYTES_PER_EFFECT_BLOCK).coerceAtLeast(0)
                byteArrayOf(
                    (lastLoadedBlockIndex and 0xFF).toByte(),
                    (lastBlockLoadStatus and 0xFF).toByte(),
                    (freeRam and 0xFF).toByte(),
                    ((freeRam ushr 8) and 0xFF).toByte()
                )
            }
            REPORT_ID_PID_POOL -> {
                val totalRam = MAX_EFFECTS * BYTES_PER_EFFECT_BLOCK
                // Bit 0 = Device Managed Pool (1), Bit 1 = Shared Parameter Blocks (0)
                val flags = 0x01
                byteArrayOf(
                    (totalRam and 0xFF).toByte(),
                    ((totalRam ushr 8) and 0xFF).toByte(),
                    MAX_EFFECTS.toByte(),
                    flags.toByte()
                )
            }
            REPORT_ID_PID_STATE -> buildPidStateLocked()
            else -> null
        }
    }

    /**
     * Handles PID Output reports arriving via SET_REPORT or Interrupt OUT channel.
     * Returns true if the report ID belongs to the HID PID specification.
     */
    fun handleOutputReport(reportId: Int, data: ByteArray?): Boolean {
        val bytes = data ?: return isPidOutputReport(reportId)
        val cmdToEmit: ForceFeedbackCommand? = synchronized(lock) {
            when (reportId) {
                REPORT_ID_PID_SET_EFFECT -> {
                    if (bytes.size >= 9) {
                        val idx = bytes[0].toInt() and 0xFF
                        val slot = ensureSlotLocked(idx)
                        if (slot != null) {
                            slot.effectType = (bytes[1].toInt() and 0xFF).coerceIn(ET_CONSTANT, ET_SAWTOOTH_DOWN)
                            slot.durationMs = readLeU16(bytes, 2)
                            // bytes 4..5 = trigger repeat, bytes 6..7 = sample period
                            slot.gain = bytes[8].toInt() and 0xFF
                            if (bytes.size >= 15) {
                                slot.startDelayMs = readLeU16(bytes, 13)
                            }
                        }
                    }
                    recomputeActiveCommandLocked()
                }
                REPORT_ID_PID_SET_ENVELOPE -> {
                    if (bytes.size >= 3) {
                        val idx = bytes[0].toInt() and 0xFF
                        val slot = getSlotLocked(idx)
                        if (slot != null) {
                            slot.attackLevel = bytes[1].toInt() and 0xFF
                            slot.fadeLevel = bytes[2].toInt() and 0xFF
                        }
                    }
                    recomputeActiveCommandLocked()
                }
                REPORT_ID_PID_SET_CONSTANT -> {
                    if (bytes.size >= 3) {
                        val idx = bytes[0].toInt() and 0xFF
                        val slot = ensureSlotLocked(idx)
                        if (slot != null) {
                            slot.constantMagnitude = readLeS16(bytes, 1).coerceIn(-10000, 10000)
                        }
                    }
                    recomputeActiveCommandLocked()
                }
                REPORT_ID_PID_SET_PERIODIC -> {
                    if (bytes.size >= 8) {
                        val idx = bytes[0].toInt() and 0xFF
                        val slot = ensureSlotLocked(idx)
                        if (slot != null) {
                            slot.periodicMagnitude = readLeU16(bytes, 1).coerceIn(0, 10000)
                            slot.periodicOffset = readLeS16(bytes, 3).coerceIn(-10000, 10000)
                            // byte 5 = phase
                            slot.periodicPeriodMs = readLeU16(bytes, 6)
                        }
                    }
                    recomputeActiveCommandLocked()
                }
                REPORT_ID_PID_EFFECT_OP -> {
                    if (bytes.size >= 2) {
                        val idx = bytes[0].toInt() and 0xFF
                        val op = bytes[1].toInt() and 0xFF
                        val loopCount = if (bytes.size >= 3) (bytes[2].toInt() and 0xFF) else 1
                        when (op) {
                            OP_START, OP_START_SOLO -> {
                                if (op == OP_START_SOLO) {
                                    slots.forEach { it?.playing = false }
                                }
                                val slot = getSlotLocked(idx)
                                if (slot != null) {
                                    slot.playing = true
                                    slot.loopCount = loopCount
                                    slot.playEndElapsedMs = computeEndTimeMs(slot)
                                }
                            }
                            OP_STOP -> {
                                getSlotLocked(idx)?.playing = false
                            }
                        }
                    }
                    recomputeActiveCommandLocked()
                }
                REPORT_ID_PID_BLOCK_FREE -> {
                    if (bytes.isNotEmpty()) {
                        val idx = bytes[0].toInt() and 0xFF
                        if (idx == 0xFF) {
                            slots.fill(null)
                        } else if (idx in 1..MAX_EFFECTS) {
                            slots[idx - 1] = null
                        }
                    }
                    recomputeActiveCommandLocked()
                }
                REPORT_ID_PID_DEVICE_CONTROL -> {
                    if (bytes.isNotEmpty()) {
                        when (bytes[0].toInt() and 0xFF) {
                            DC_ENABLE_ACTUATORS -> actuatorsEnabled = true
                            DC_DISABLE_ACTUATORS -> actuatorsEnabled = false
                            DC_STOP_ALL -> slots.forEach { it?.playing = false }
                            DC_DEVICE_RESET -> {
                                slots.fill(null)
                                actuatorsEnabled = true
                                devicePaused = false
                                deviceGain = 255
                                lastLoadedBlockIndex = 0
                                lastBlockLoadStatus = BLOCK_LOAD_SUCCESS
                            }
                            DC_DEVICE_PAUSE -> devicePaused = true
                            DC_DEVICE_CONTINUE -> devicePaused = false
                        }
                    }
                    recomputeActiveCommandLocked()
                }
                REPORT_ID_PID_DEVICE_GAIN -> {
                    if (bytes.isNotEmpty()) {
                        deviceGain = bytes[0].toInt() and 0xFF
                    }
                    recomputeActiveCommandLocked()
                }
                else -> return false
            }
        }
        if (cmdToEmit != null) {
            onForceFeedbackChanged?.invoke(cmdToEmit)
        }
        return true
    }

    /**
     * Resets all loaded effects and stops any active motor playback (called on disconnect / reset).
     */
    fun reset() {
        val stopCmd: ForceFeedbackCommand
        synchronized(lock) {
            stopTimerJob?.cancel()
            stopTimerJob = null
            slots.fill(null)
            actuatorsEnabled = true
            devicePaused = false
            deviceGain = 255
            lastLoadedBlockIndex = 0
            lastBlockLoadStatus = BLOCK_LOAD_SUCCESS
            stopCmd = ForceFeedbackCommand(active = false, level = 0f, durationMs = 0L)
        }
        onForceFeedbackChanged?.invoke(stopCmd)
    }

    private fun buildPidStateLocked(): ByteArray {
        val now = SystemClock.elapsedRealtime()
        pruneExpiredLocked(now)
        var statusByte = 0
        if (devicePaused) statusByte = statusByte or 0x01       // Device Paused
        if (actuatorsEnabled) statusByte = statusByte or 0x02   // Actuators Enabled
        statusByte = statusByte or 0x04                         // Safety Switch (ready)
        statusByte = statusByte or 0x10                         // Actuator Power (on)

        val playingSlot = slots.firstOrNull { it != null && it.playing }
        val playingByte = if (playingSlot != null) {
            0x01 or ((playingSlot.index and 0x7F) shl 1)
        } else {
            0
        }
        return byteArrayOf(statusByte.toByte(), playingByte.toByte())
    }

    private fun recomputeActiveCommandLocked(): ForceFeedbackCommand {
        stopTimerJob?.cancel()
        stopTimerJob = null

        val now = SystemClock.elapsedRealtime()
        pruneExpiredLocked(now)

        if (!actuatorsEnabled || devicePaused || deviceGain <= 0) {
            return ForceFeedbackCommand(active = false, level = 0f, durationMs = 0L)
        }

        var peakLevel = 0f
        var dominantSlot: PidEffectSlot? = null
        var earliestExpiryMs = Long.MAX_VALUE
        var longestRemainingMs = 0L

        for (slot in slots) {
            if (slot == null || !slot.playing) continue
            val slotLevel = computeSlotLevel(slot)
            if (slotLevel > peakLevel) {
                peakLevel = slotLevel
                dominantSlot = slot
            }
            if (slot.playEndElapsedMs == Long.MAX_VALUE) {
                longestRemainingMs = max(longestRemainingMs, INFINITE_VIBRATION_SLICE_MS)
            } else {
                val rem = (slot.playEndElapsedMs - now).coerceAtLeast(0L)
                longestRemainingMs = max(longestRemainingMs, rem)
                if (slot.playEndElapsedMs < earliestExpiryMs) {
                    earliestExpiryMs = slot.playEndElapsedMs
                }
            }
        }

        if (dominantSlot == null || peakLevel < 0.02f || longestRemainingMs <= 0L) {
            return ForceFeedbackCommand(active = false, level = 0f, durationMs = 0L)
        }

        val isPeriodic = dominantSlot.effectType in ET_SQUARE..ET_SAWTOOTH_DOWN
        val periodMs = if (isPeriodic) dominantSlot.periodicPeriodMs.coerceIn(24, 500) else 0
        val waveform = if (isPeriodic) waveformForType(dominantSlot.effectType) else null

        // Schedule automatic refresh / expiration when the earliest finite effect finishes
        val nextWakeDelayMs = if (earliestExpiryMs != Long.MAX_VALUE) {
            (earliestExpiryMs - now).coerceIn(25L, INFINITE_VIBRATION_SLICE_MS)
        } else {
            // Renew infinite sustained effects before the Android one-shot slice expires
            (INFINITE_VIBRATION_SLICE_MS - 150L).coerceAtLeast(400L)
        }

        stopTimerJob = scope.launch {
            delay(nextWakeDelayMs)
            val nextCmd = synchronized(lock) {
                recomputeActiveCommandLocked()
            }
            onForceFeedbackChanged?.invoke(nextCmd)
        }

        return ForceFeedbackCommand(
            active = true,
            level = peakLevel.coerceIn(0f, 1f),
            durationMs = longestRemainingMs.coerceIn(25L, INFINITE_VIBRATION_SLICE_MS),
            periodMs = periodMs,
            waveformSteps = waveform
        )
    }

    private fun computeSlotLevel(slot: PidEffectSlot): Float {
        val rawMag = when (slot.effectType) {
            ET_CONSTANT, ET_RAMP -> abs(slot.constantMagnitude)
            in ET_SQUARE..ET_SAWTOOTH_DOWN -> max(slot.periodicMagnitude, abs(slot.periodicOffset))
            else -> max(abs(slot.constantMagnitude), slot.periodicMagnitude)
        }
        val magNorm = (rawMag / 10_000f).coerceIn(0f, 1f)
        val effectGainNorm = (slot.gain / 255f).coerceIn(0f, 1f)
        val devGainNorm = (deviceGain / 255f).coerceIn(0f, 1f)
        return (magNorm * effectGainNorm * devGainNorm).coerceIn(0f, 1f)
    }

    private fun waveformForType(effectType: Int): IntArray = when (effectType) {
        ET_SQUARE -> intArrayOf(255, 255, 0, 0)
        ET_TRIANGLE -> intArrayOf(64, 160, 255, 160, 64, 0)
        ET_SAWTOOTH_UP -> intArrayOf(50, 120, 190, 255, 0)
        ET_SAWTOOTH_DOWN -> intArrayOf(255, 190, 120, 50, 0)
        else -> intArrayOf(90, 200, 255, 200, 90, 0) // Sine
    }

    private fun computeEndTimeMs(slot: PidEffectSlot): Long {
        if (slot.durationMs <= 0 || slot.durationMs >= DURATION_INFINITE || slot.loopCount == 0xFF) {
            return Long.MAX_VALUE
        }
        val loops = slot.loopCount.coerceAtLeast(1).toLong()
        val totalMs = (slot.startDelayMs.toLong() + slot.durationMs.toLong() * loops)
            .coerceAtMost(30_000L)
        return SystemClock.elapsedRealtime() + totalMs
    }

    private fun pruneExpiredLocked(nowMs: Long) {
        for (slot in slots) {
            if (slot != null && slot.playing && slot.playEndElapsedMs != Long.MAX_VALUE && nowMs >= slot.playEndElapsedMs) {
                slot.playing = false
            }
        }
    }

    private fun findFreeSlotLocked(): Int = slots.indexOfFirst { it == null }

    private fun getSlotLocked(blockIndex: Int): PidEffectSlot? =
        if (blockIndex in 1..MAX_EFFECTS) slots[blockIndex - 1] else null

    private fun ensureSlotLocked(blockIndex: Int): PidEffectSlot? {
        if (blockIndex !in 1..MAX_EFFECTS) return null
        val existing = slots[blockIndex - 1]
        if (existing != null) return existing
        val created = PidEffectSlot(index = blockIndex)
        slots[blockIndex - 1] = created
        return created
    }

    private fun readLeU16(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    private fun readLeS16(bytes: ByteArray, offset: Int): Int =
        readLeU16(bytes, offset).toShort().toInt()

    companion object {
        const val REPORT_ID_PID_SET_EFFECT = 5
        const val REPORT_ID_PID_SET_ENVELOPE = 6
        const val REPORT_ID_PID_SET_CONSTANT = 7
        const val REPORT_ID_PID_SET_PERIODIC = 8
        const val REPORT_ID_PID_EFFECT_OP = 9
        const val REPORT_ID_PID_BLOCK_FREE = 10
        const val REPORT_ID_PID_DEVICE_CONTROL = 11
        const val REPORT_ID_PID_DEVICE_GAIN = 12
        const val REPORT_ID_PID_CREATE_NEW_EFFECT = 13
        const val REPORT_ID_PID_BLOCK_LOAD = 14
        const val REPORT_ID_PID_POOL = 15
        const val REPORT_ID_PID_STATE = 16

        const val MAX_EFFECTS = 8
        private const val BYTES_PER_EFFECT_BLOCK = 64
        private const val DURATION_INFINITE = 0xFFFF
        private const val INFINITE_VIBRATION_SLICE_MS = 2_400L

        const val ET_CONSTANT = 1
        const val ET_RAMP = 2
        const val ET_SQUARE = 3
        const val ET_SINE = 4
        const val ET_TRIANGLE = 5
        const val ET_SAWTOOTH_UP = 6
        const val ET_SAWTOOTH_DOWN = 7

        const val OP_START = 1
        const val OP_START_SOLO = 2
        const val OP_STOP = 3

        const val DC_ENABLE_ACTUATORS = 1
        const val DC_DISABLE_ACTUATORS = 2
        const val DC_STOP_ALL = 3
        const val DC_DEVICE_RESET = 4
        const val DC_DEVICE_PAUSE = 5
        const val DC_DEVICE_CONTINUE = 6

        const val BLOCK_LOAD_SUCCESS = 1
        const val BLOCK_LOAD_FULL = 2
        const val BLOCK_LOAD_ERROR = 3

        fun isPidOutputReport(reportId: Int): Boolean =
            reportId in REPORT_ID_PID_SET_EFFECT..REPORT_ID_PID_DEVICE_GAIN

        fun isPidFeatureReport(reportId: Int): Boolean =
            reportId == REPORT_ID_PID_CREATE_NEW_EFFECT ||
                reportId == REPORT_ID_PID_BLOCK_LOAD ||
                reportId == REPORT_ID_PID_POOL
    }
}
