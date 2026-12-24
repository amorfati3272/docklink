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
 * Top-level layout families displayed inside Tune -> Layout -> Layouts.
 * Selecting a family reveals its sub-options directly below (matching the Button Box selector).
 */
enum class GamepadLayoutFamily(
    val id: String,
    val label: String,
    val requiresBluetoothHid: Boolean = false
) {
    STANDARD("standard", "Standard"),
    RETRO("retro", "Retro"),
    ARCADE("arcade", "Arcade"),
    ACCESSIBILITY("accessibility", "Accessibility"),
    BUTTON_BOX("button_box", "Button Box", requiresBluetoothHid = true),
    RACING_WHEEL("racing_wheel", "Racing Wheel", requiresBluetoothHid = true),
    FLIGHT_STICK("flight_stick", "Flight Stick", requiresBluetoothHid = true),
    MOTION("motion", "Motion", requiresBluetoothHid = true)
}

/**
 * Real controller geometry layouts that actually change which controls appear on screen
 * and how they are arranged (separate from minor ergonomic tweak profiles).
 */
enum class GamepadGeometryLayout(
    val id: String,
    val label: String,
    val shortLabel: String,
    val family: GamepadLayoutFamily,
    val summary: String,
    val dualTouchpads: Boolean = false
) {
    STANDARD(
        id = "standard",
        label = "Standard",
        shortLabel = "Classic",
        family = GamepadLayoutFamily.STANDARD,
        summary = "Full dual-stick gamepad with D-pad, face buttons, L1/L2/R1/R2 & optional touchpad."
    ),
    SPLIT_TABLET(
        id = "split_tablet",
        label = "Split Tablet",
        shortLabel = "Split Tablet",
        family = GamepadLayoutFamily.STANDARD,
        summary = "Controls anchored wide along the outer edges with an open center gap for tablets & foldables."
    ),
    STEAM_DECK(
        id = "steam_deck",
        label = "Steam Deck",
        shortLabel = "Steam Deck",
        family = GamepadLayoutFamily.STANDARD,
        summary = "Handheld layout with dual side-by-side L/R touchpads, asymmetric sticks & analog triggers.",
        dualTouchpads = true
    ),
    TWIN_STICK(
        id = "twin_stick",
        label = "Twin-Stick",
        shortLabel = "Twin-Stick",
        family = GamepadLayoutFamily.STANDARD,
        summary = "Oversized dual analog sticks with shoulder triggers and no D-pad clutter for twin-stick shooters."
    ),
    RETRO(
        id = "retro",
        label = "SNES (4-btn)",
        shortLabel = "SNES (4-btn)",
        family = GamepadLayoutFamily.RETRO,
        summary = "Classic SNES-style D-pad + 4 face buttons + L/R shoulders. Analog sticks & touchpad hidden."
    ),
    GAME_BOY(
        id = "game_boy",
        label = "Game Boy (2-btn)",
        shortLabel = "Game Boy",
        family = GamepadLayoutFamily.RETRO,
        summary = "Compact handheld pad with D-pad + large A & B buttons only. Perfect for classic portrait games."
    ),
    N64(
        id = "n64",
        label = "N64 (C-pad)",
        shortLabel = "N64",
        family = GamepadLayoutFamily.RETRO,
        summary = "Single analog stick, D-pad, big A/B, Z trigger & 4 C-buttons mapped to right-stick directions."
    ),
    ARCADE_6(
        id = "arcade_6",
        label = "Arcade 6",
        shortLabel = "6-Button",
        family = GamepadLayoutFamily.ARCADE,
        summary = "Large D-pad + true 2×3 six-button fight pad grid (X/Y/R1, A/B/R2). Sticks & shoulders hidden."
    ),
    ARCADE_8(
        id = "arcade_8",
        label = "Arcade 8",
        shortLabel = "8-Button",
        family = GamepadLayoutFamily.ARCADE,
        summary = "Large D-pad + true 2×4 eight-button arcade grid (X/Y/L1/R1, A/B/L2/R2). Sticks hidden."
    ),
    LEVERLESS(
        id = "leverless",
        label = "Leverless / Hitbox",
        shortLabel = "Leverless",
        family = GamepadLayoutFamily.ARCADE,
        summary = "Hitbox-style directional buttons (Left, Down, Right & thumb Jump) + 8-button arcade grid."
    ),
    ACCESSIBILITY(
        id = "accessibility",
        label = "Accessibility (Right)",
        shortLabel = "Right-Hand",
        family = GamepadLayoutFamily.ACCESSIBILITY,
        summary = "One-handed high-visibility layout: oversized D-pad, big 2×2 face buttons & quick L1/R1 on the right."
    ),
    ACCESSIBILITY_LEFT(
        id = "accessibility_left",
        label = "Accessibility (Left)",
        shortLabel = "Left-Hand",
        family = GamepadLayoutFamily.ACCESSIBILITY,
        summary = "Mirrored one-handed layout with big 2×2 face buttons & quick L1/R1 on the left side."
    );

    companion object {
        fun fromId(id: String?): GamepadGeometryLayout =
            entries.firstOrNull { it.id == id } ?: STANDARD

        fun forFamily(family: GamepadLayoutFamily): List<GamepadGeometryLayout> =
            entries.filter { it.family == family }
    }
}

/**
 * Ergonomic tweak profiles (size, opacity, stick behavior, triggers, gyro & offsets).
 * Real button/stage geometry changes live in [GamepadGeometryLayout] and [HidControllerProfile].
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
    val offsets: Map<String, GamepadControlOffset>,
    val preferredLayoutMode: GamepadLayoutMode? = null,
    val preferredTouchpadVisibility: GamepadTouchpadVisibility? = null
) {
    BALANCED(
        id = "balanced",
        label = "Default",
        summary = "Neutral 100% scale, fixed sticks, standard opacity & live readouts.",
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
        summary = "Free sticks, hold-lock ABXY, L3/R3 stick click, gyro aim ON (1.9×) & lower opacity.",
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
        summary = "Larger D-pad & ABXY (112%), hold-lock face buttons, fixed sticks & symmetric layout.",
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
        ),
        preferredLayoutMode = GamepadLayoutMode.SYMMETRIC
    ),
    RACING(
        id = "racing",
        label = "Racing",
        summary = "Analog triggers ON (when supported), free steering stick & gyro assist (1.4×).",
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
    ),
    FPS_CLAW(
        id = "fps_claw",
        label = "FPS Claw",
        summary = "Compact claw-grip spacing (90%), free sticks, ABXY hold-lock, L3/R3 click & gyro (2.1×).",
        scale = 0.90f,
        opacity = 0.85f,
        freeSticks = true,
        abxyHoldLock = true,
        stickClickL3R3 = true,
        analogTriggers = false,
        gyroEnabled = true,
        gyroSensitivity = 2.1f,
        gyroTarget = GamepadGyroTarget.RIGHT_STICK,
        showReadouts = false,
        offsets = mapOf(
            GamepadControlIds.ABXY to GamepadControlOffset(xDp = -10f, yDp = -12f),
            GamepadControlIds.RIGHT_STICK to GamepadControlOffset(xDp = -8f, yDp = 8f),
            GamepadControlIds.LEFT_STICK to GamepadControlOffset(xDp = 6f, yDp = 6f)
        )
    ),
    FREEFORM(
        id = "freeform",
        label = "Freeform",
        summary = "Extra breathing room around sticks & face buttons as a starting point for manual dragging.",
        scale = 1.0f,
        opacity = 0.95f,
        freeSticks = true,
        abxyHoldLock = false,
        stickClickL3R3 = false,
        analogTriggers = false,
        gyroEnabled = false,
        gyroSensitivity = 1.6f,
        gyroTarget = GamepadGyroTarget.RIGHT_STICK,
        showReadouts = false,
        offsets = mapOf(
            GamepadControlIds.ABXY to GamepadControlOffset(xDp = -10f, yDp = -8f),
            GamepadControlIds.DPAD to GamepadControlOffset(xDp = 10f, yDp = 0f),
            GamepadControlIds.LEFT_STICK to GamepadControlOffset(xDp = 8f, yDp = 6f),
            GamepadControlIds.RIGHT_STICK to GamepadControlOffset(xDp = -8f, yDp = 6f)
        )
    );

    companion object {
        fun fromId(id: String?): GamepadGenrePreset =
            entries.firstOrNull { it.id == id } ?: BALANCED
    }
}
