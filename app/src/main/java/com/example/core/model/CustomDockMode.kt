package com.example.core.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * User-defined custom stream mode created from the "+ Custom" toggle next to Audio in Modes.
 * Supports either a Material icon key or a custom emoji badge, optional Auto FPS (maxFps == 0),
 * and pinning directly onto the Dock Deck card on the Dock tab.
 */
data class CustomDockMode(
    val id: String,
    val name: String,
    val iconKey: String = "star",
    val emoji: String = "",
    val baseModeId: String = RemoteMode.VIRTUAL_DISPLAY.id,
    val resolutionTierId: String = ResolutionTier.P1080.id,
    val width: Int = 1920,
    val height: Int = 1080,
    val isCustomResolution: Boolean = false,
    val dpi: Int = 240,
    val maxFps: Int = 0,
    val bitrateMbps: Float = 0f,
    val pinToDockDeck: Boolean = true
) {
    val baseMode: RemoteMode
        get() = RemoteMode.fromId(baseModeId)

    val resolutionTier: ResolutionTier
        get() = ResolutionTier.entries.firstOrNull { it.id == resolutionTierId } ?: ResolutionTier.P1080

    val usesEmoji: Boolean
        get() = emoji.isNotBlank()

    fun summaryLabel(): String {
        val fpsLabel = StreamConfig.formatFpsLabel(maxFps)
        val brLabel = StreamConfig.formatBitrateLabel(bitrateMbps)
        return if (baseMode == RemoteMode.MIC_AUDIO) {
            "${baseMode.shortLabel} • Audio"
        } else {
            val resPart = if (isCustomResolution) "${width}×${height}" else resolutionTier.label
            "$resPart • $fpsLabel • $brLabel"
        }
    }

    fun applyTo(base: StreamConfig): StreamConfig {
        val targetMode = baseMode
        val configured = if (isCustomResolution) {
            base.copy(mode = targetMode).withCustomResolution(width, height, alignStep = 2)
        } else {
            base.copy(mode = targetMode).withDisplayGeometry(tier = resolutionTier)
        }
        return configured.copy(
            dpi = if (dpi <= 0) 0 else dpi.coerceIn(100, 640),
            maxFps = if (maxFps <= 0) 0 else maxFps.coerceIn(15, 240),
            bitrateMbps = if (bitrateMbps <= 0f) 0f else bitrateMbps.coerceIn(0.5f, 64f)
        )
    }

    companion object {
        val CURATED_ICON_KEYS: List<Pair<String, String>> = listOf(
            "star" to "Star",
            "tv" to "TV",
            "laptop" to "Desk",
            "gamepad" to "Game",
            "movie" to "Cinema",
            "music" to "Audio",
            "book" to "Read",
            "work" to "Work",
            "code" to "Code",
            "bolt" to "Turbo",
            "night" to "Night",
            "camera" to "Cam"
        )

        val CURATED_EMOJIS: List<String> = listOf(
            "🎮", "📺", "💻", "🎬", "🎧", "📖",
            "⚡", "🌙", "🖥️", "🚀", "🎨", "🛋️"
        )

        fun serializeList(list: List<CustomDockMode>): String {
            val arr = JSONArray()
            list.forEach { m ->
                arr.put(
                    JSONObject()
                        .put("id", m.id)
                        .put("name", m.name)
                        .put("iconKey", m.iconKey)
                        .put("emoji", m.emoji)
                        .put("baseModeId", m.baseModeId)
                        .put("resolutionTierId", m.resolutionTierId)
                        .put("width", m.width)
                        .put("height", m.height)
                        .put("isCustomResolution", m.isCustomResolution)
                        .put("dpi", m.dpi)
                        .put("maxFps", m.maxFps)
                        .put("bitrateMbps", m.bitrateMbps.toDouble())
                        .put("pinToDockDeck", m.pinToDockDeck)
                )
            }
            return arr.toString()
        }

        fun deserializeList(raw: String): List<CustomDockMode> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        val name = obj.optString("name").trim().take(24)
                        if (id.isBlank() || name.isBlank()) continue
                        val rawFps = obj.optInt("maxFps", 0)
                        val safeFps = if (rawFps <= 0) 0 else rawFps.coerceIn(15, 240)
                        val rawBr = obj.optDouble("bitrateMbps", 0.0).toFloat()
                        val safeBr = if (rawBr <= 0f) 0f else rawBr.coerceIn(0.5f, 64f)
                        add(
                            CustomDockMode(
                                id = id,
                                name = name,
                                iconKey = obj.optString("iconKey", "star").ifBlank { "star" },
                                emoji = obj.optString("emoji", "").trim().take(4),
                                baseModeId = obj.optString("baseModeId", RemoteMode.VIRTUAL_DISPLAY.id),
                                resolutionTierId = obj.optString("resolutionTierId", ResolutionTier.P1080.id),
                                width = obj.optInt("width", 1920).coerceIn(320, 5120),
                                height = obj.optInt("height", 1080).coerceIn(320, 5120),
                                isCustomResolution = obj.optBoolean("isCustomResolution", false),
                                dpi = obj.optInt("dpi", 240).let { if (it <= 0) 0 else it.coerceIn(100, 640) },
                                maxFps = safeFps,
                                bitrateMbps = safeBr,
                                pinToDockDeck = obj.optBoolean("pinToDockDeck", true)
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
