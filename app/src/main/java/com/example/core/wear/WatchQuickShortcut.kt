package com.example.core.wear

/**
 * Configurable Watch Face quick-control shortcuts displayed in a 6-card (3x2) or 9-card (3x3) grid.
 * Default order places the 6 core phone quick toggles first:
 * Wi-Fi, Bluetooth, Mobile Data, Ring Mode, Flashlight, and Tether (Hotspot).
 */
enum class WatchQuickShortcut(
    val id: String,
    val label: String,
    val description: String
) {
    WIFI("wifi", "Wi-Fi", "Toggle paired phone Wi-Fi"),
    BLUETOOTH("bt", "BT", "Toggle paired phone Bluetooth"),
    MOBILE_DATA("mobile_data", "Data", "Toggle mobile data on phone"),
    RING_MODE("ring_mode", "Ring", "Cycle Normal / Vibrate / Silent"),
    FLASHLIGHT("flashlight", "Flash", "Toggle phone camera flashlight"),
    TETHER("tether", "Tether", "Toggle phone hotspot / tethering"),
    DND("dnd", "DND", "Toggle Do Not Disturb on phone"),
    DARK_MODE("dark_mode", "Dark", "Toggle phone Dark Mode"),
    BATTERY_SAVER("battery_saver", "Saver", "Toggle phone Battery Saver"),
    AUTO_ROTATE("auto_rotate", "Rotate", "Toggle phone Auto-Rotate"),
    NIGHT_LIGHT("night_light", "Night", "Toggle Night Light filter"),
    KEEP_AWAKE("keep_awake", "Awake", "Keep phone screen awake"),
    FIND_PHONE("find_phone", "Ring Ph", "Ring / stop finding phone"),
    MEDIA_PLAY_PAUSE("media_play", "Media", "Play / Pause phone media"),
    VOL_UP("vol_up", "Vol +", "Increase phone media volume"),
    VOL_DOWN("vol_down", "Vol -", "Decrease phone media volume"),
    WAKE_PC("wake_pc", "Wake PC", "Send Wake-on-LAN magic packet"),
    STREAM_TOGGLE("stream", "Stream", "Start or stop DockLink stream");

    companion object {
        val DEFAULT_SIX: List<WatchQuickShortcut> = listOf(
            WIFI,
            BLUETOOTH,
            MOBILE_DATA,
            RING_MODE,
            FLASHLIGHT,
            TETHER
        )

        val DEFAULT_NINE: List<WatchQuickShortcut> = DEFAULT_SIX + listOf(
            DND,
            DARK_MODE,
            BATTERY_SAVER
        )

        fun fromId(id: String?): WatchQuickShortcut? =
            entries.firstOrNull { it.id == id?.trim() }

        fun sanitizeCount(count: Int): Int = if (count >= 9) 9 else 6

        fun normalizeSlots(rawIds: List<String>): List<WatchQuickShortcut> {
            val resolved = rawIds.mapNotNull { fromId(it) }.toMutableList()
            for (fallback in DEFAULT_NINE) {
                if (resolved.size >= 9) break
                if (fallback !in resolved) {
                    resolved.add(fallback)
                }
            }
            while (resolved.size < 9) {
                resolved.add(DEFAULT_NINE[resolved.size % DEFAULT_NINE.size])
            }
            return resolved.take(9)
        }

        fun serializeSlots(slots: List<WatchQuickShortcut>): String =
            normalizeSlots(slots.map { it.id }).joinToString(",") { it.id }

        fun deserializeSlots(raw: String?): List<WatchQuickShortcut> {
            if (raw.isNullOrBlank()) return DEFAULT_NINE
            return normalizeSlots(raw.split(',').map { it.trim() }.filter { it.isNotEmpty() })
        }
    }
}
