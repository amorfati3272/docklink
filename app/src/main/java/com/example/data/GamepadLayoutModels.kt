package com.example.data

import org.json.JSONObject

/**
 * Per-control drag offset in dp relative to the layout's default anchor.
 * Values are clamped against safe-area bounds during drag editing.
 */
data class GamepadControlOffset(
    val xDp: Float = 0f,
    val yDp: Float = 0f
)

object GamepadControlIds {
    const val LEFT_STICK = "l_stick"
    const val RIGHT_STICK = "r_stick"
    const val DPAD = "dpad"
    const val ABXY = "abxy"
    const val L3 = "l3"
    const val R3 = "r3"
    const val TOUCHPAD = "touchpad"
    const val MACROS = "macros"
}

object GamepadControlOffsetCodec {
    private const val MAX_PERSISTED_DP = 240f

    fun encode(offsets: Map<String, GamepadControlOffset>): String {
        if (offsets.isEmpty()) return ""
        val obj = JSONObject()
        offsets.forEach { (id, offset) ->
            val x = offset.xDp.coerceIn(-MAX_PERSISTED_DP, MAX_PERSISTED_DP)
            val y = offset.yDp.coerceIn(-MAX_PERSISTED_DP, MAX_PERSISTED_DP)
            if (x != 0f || y != 0f) {
                val entry = JSONObject()
                entry.put("x", x.toDouble())
                entry.put("y", y.toDouble())
                obj.put(id, entry)
            }
        }
        return if (obj.length() == 0) "" else obj.toString()
    }

    fun decode(raw: String): Map<String, GamepadControlOffset> {
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val out = LinkedHashMap<String, GamepadControlOffset>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val entry = obj.optJSONObject(id) ?: continue
                val x = entry.optDouble("x", 0.0).toFloat()
                    .takeIf { it.isFinite() }?.coerceIn(-MAX_PERSISTED_DP, MAX_PERSISTED_DP) ?: 0f
                val y = entry.optDouble("y", 0.0).toFloat()
                    .takeIf { it.isFinite() }?.coerceIn(-MAX_PERSISTED_DP, MAX_PERSISTED_DP) ?: 0f
                if (x != 0f || y != 0f) {
                    out[id] = GamepadControlOffset(xDp = x, yDp = y)
                }
            }
            out
        }.getOrDefault(emptyMap())
    }
}

/**
 * One-tap genre presets bundling ergonomics, stick behavior, trigger mode, gyro, and offsets.
 */
enum class GamepadGenrePreset(
    val id: String,
    val label: String,
    val summary: String,
    val scale: Float,
    val opacity: Float,
    val freeSticks: Boolean,
    val abxyHoldLock: Boolean,
    val stickClickL3R3: Boolean,
    val analogTriggers: Boolean,
    val gyroEnabled: Boolean,
    val gyroSensitivity: Float,
    val gyroTarget: GamepadGyroTarget,
    val showReadouts: Boolean,
    val offsets: Map<String, GamepadControlOffset>
) {
    BALANCED(
        id = "balanced",
        label = "Default",
        summary = "Balanced fixed sticks, neutral spacing, and standard buttons.",
        scale = 1.0f,
        opacity = 1.0f,
        freeSticks = false,
        abxyHoldLock = false,
        stickClickL3R3 = false,
        analogTriggers = false,
        gyroEnabled = false,
        gyroSensitivity = 1.6f,
        gyroTarget = GamepadGyroTarget.RIGHT_STICK,
        showReadouts = true,
        offsets = emptyMap()
    ),
    SHOOTER(
        id = "shooter",
        label = "Shooter",
        summary = "Free sticks, hold-lock ABXY, L3/R3 stick click, and gyro aim ON.",
        scale = 0.96f,
        opacity = 0.86f,
        freeSticks = true,
        abxyHoldLock = true,
        stickClickL3R3 = true,
        analogTriggers = false,
        gyroEnabled = true,
        gyroSensitivity = 1.9f,
        gyroTarget = GamepadGyroTarget.RIGHT_STICK,
        showReadouts = false,
        offsets = mapOf(
            GamepadControlIds.ABXY to GamepadControlOffset(xDp = -8f, yDp = -6f),
            GamepadControlIds.RIGHT_STICK to GamepadControlOffset(xDp = -6f, yDp = 4f)
        )
    ),
    PLATFORMER(
        id = "platformer",
        label = "Platformer",
        summary = "Larger D-pad & ABXY (112%), press-locked face buttons, fixed sticks.",
        scale = 1.12f,
        opacity = 0.94f,
        freeSticks = false,
        abxyHoldLock = true,
        stickClickL3R3 = false,
        analogTriggers = false,
        gyroEnabled = false,
        gyroSensitivity = 1.4f,
        gyroTarget = GamepadGyroTarget.RIGHT_STICK,
        showReadouts = false,
        offsets = mapOf(
            GamepadControlIds.DPAD to GamepadControlOffset(xDp = 6f, yDp = -4f),
            GamepadControlIds.ABXY to GamepadControlOffset(xDp = -6f, yDp = -4f)
        )
    ),
    RACING(
        id = "racing",
        label = "Racing",
        summary = "Analog triggers ON (when supported), free steering stick, gyro assist.",
        scale = 1.0f,
        opacity = 0.90f,
        freeSticks = true,
        abxyHoldLock = false,
        stickClickL3R3 = false,
        analogTriggers = true,
        gyroEnabled = true,
        gyroSensitivity = 1.4f,
        gyroTarget = GamepadGyroTarget.RIGHT_STICK,
        showReadouts = true,
        offsets = mapOf(
            GamepadControlIds.LEFT_STICK to GamepadControlOffset(xDp = 6f, yDp = 0f),
            GamepadControlIds.ABXY to GamepadControlOffset(xDp = -4f, yDp = 6f)
        )
    );

    companion object {
        fun fromId(id: String?): GamepadGenrePreset =
            entries.firstOrNull { it.id == id } ?: BALANCED
    }
}
