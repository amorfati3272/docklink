package com.example.data

import org.json.JSONArray
import org.json.JSONObject

enum class DockTileOrientation(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String
) {
    COMPACT("compact", "Compact", "1x1", "Half-width compact tile paired 2-up"),
    HORIZONTAL("horizontal", "Horizontal", "2x1", "Full-width horizontal Dock card"),
    VERTICAL("vertical", "Vertical", "1x2", "Tall vertical Dock card paired 2-up");

    val isFullWidth: Boolean
        get() = this == HORIZONTAL

    fun next(): DockTileOrientation = when (this) {
        COMPACT -> HORIZONTAL
        HORIZONTAL -> VERTICAL
        VERTICAL -> COMPACT
    }

    companion object {
        fun fromId(id: String?): DockTileOrientation =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: COMPACT
    }
}

enum class DockTileWidgetStyle(
    val id: String,
    val label: String,
    val description: String
) {
    AUTO("auto", "Smart Default", "Adaptive controls tuned for this deck"),
    MEDIA_CONTROLS("media", "Media Controls", "Prev, Play/Pause, Next and track info"),
    QUICK_TOGGLES("toggles", "Quick Toggles", "Dock multi-toggle quick strip"),
    HARDWARE_MONITOR("monitor", "Hardware Monitor", "Live battery, temp, RAM, network & FPS"),
    SLIDERS_MIX("sliders", "Sliders & Quick", "Volume & brightness swipe bars"),
    POWER_DEVICE("power_device", "Power & Lock", "Battery, Saver toggle, Screenshot & Lock"),
    DISPLAY_SHORTCUTS("display_shortcuts", "Display & Rotate", "Dark Mode, Night Light, Auto Bright & Rotate"),
    CAST_CONTROLS("cast", "Cast & Web Caster", "Receiver toggle, Stage, Web Caster, Play/Pause & Stop"),
    ACTIONS_PAD("actions", "Action Pad", "Direct mode, input or shell triggers");

    companion object {
        fun fromId(id: String?): DockTileWidgetStyle =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: AUTO
    }
}

enum class LinkQuickToggleOption(
    val id: String,
    val label: String,
    val shortLabel: String
) {
    MUTE("mute", "Mute Media", "Mute"),
    AUTO_BRIGHTNESS("auto_bright", "Auto Brightness", "Auto"),
    DARK_MODE("dark_mode", "Dark Mode", "Dark"),
    NIGHT_LIGHT("night_light", "Night Light", "Night"),
    BATTERY_SAVER("bat_saver", "Battery Saver", "Saver"),
    AUTO_ROTATE("auto_rotate", "Auto Rotate", "Rotate"),
    DND("dnd", "Do Not Disturb", "DND"),
    WIFI("wifi", "Wi-Fi", "Wi-Fi"),
    BLUETOOTH("bt", "Bluetooth", "BT"),
    FIND_DEVICE("find", "Ring Device", "Ring");

    companion object {
        val DEFAULT_IDS: List<String> = listOf(
            MUTE.id,
            AUTO_BRIGHTNESS.id,
            DARK_MODE.id,
            DND.id
        )

        fun fromId(id: String?): LinkQuickToggleOption? =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) }

        fun sanitizeIds(raw: List<String>): List<String> {
            val valid = raw.mapNotNull { fromId(it)?.id }.distinct()
            return valid.ifEmpty { DEFAULT_IDS }.take(6)
        }
    }
}

data class DockTileCustomConfig(
    val orientation: DockTileOrientation = DockTileOrientation.COMPACT,
    val widgetStyle: DockTileWidgetStyle = DockTileWidgetStyle.AUTO,
    val quickToggleIds: List<String> = LinkQuickToggleOption.DEFAULT_IDS,
    val showTelemetryStrip: Boolean = true
) {
    fun resolvedQuickToggles(): List<LinkQuickToggleOption> =
        LinkQuickToggleOption.sanitizeIds(quickToggleIds).mapNotNull { LinkQuickToggleOption.fromId(it) }

    companion object {
        fun encodeMap(configs: Map<String, DockTileCustomConfig>): String {
            if (configs.isEmpty()) return ""
            val root = JSONObject()
            configs.forEach { (deckKey, cfg) ->
                val obj = JSONObject()
                    .put("orientation", cfg.orientation.id)
                    .put("widgetStyle", cfg.widgetStyle.id)
                    .put("showTelemetryStrip", cfg.showTelemetryStrip)
                val togglesArr = JSONArray()
                LinkQuickToggleOption.sanitizeIds(cfg.quickToggleIds).forEach { togglesArr.put(it) }
                obj.put("quickToggleIds", togglesArr)
                root.put(deckKey, obj)
            }
            return root.toString()
        }

        fun decodeMap(raw: String?): Map<String, DockTileCustomConfig> {
            if (raw.isNullOrBlank()) return emptyMap()
            return runCatching {
                val root = JSONObject(raw)
                val result = LinkedHashMap<String, DockTileCustomConfig>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val obj = root.optJSONObject(key) ?: continue
                    val toggles = buildList {
                        val arr = obj.optJSONArray("quickToggleIds")
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val item = arr.optString(i).trim()
                                if (item.isNotEmpty()) add(item)
                            }
                        }
                    }
                    result[key] = DockTileCustomConfig(
                        orientation = DockTileOrientation.fromId(obj.optString("orientation")),
                        widgetStyle = DockTileWidgetStyle.fromId(obj.optString("widgetStyle")),
                        quickToggleIds = LinkQuickToggleOption.sanitizeIds(toggles),
                        showTelemetryStrip = obj.optBoolean("showTelemetryStrip", true)
                    )
                }
                result
            }.getOrDefault(emptyMap())
        }
    }
}

enum class FreeformDeckFeature(
    val id: String,
    val label: String,
    val description: String,
    val defaultActionLabel: String
) {
    MEDIA_DECK(
        id = "media",
        label = "Media Controls",
        description = "Playback transport (Prev / Play-Pause / Next) & volume control",
        defaultActionLabel = "Play / Pause"
    ),
    QUICK_TOGGLE(
        id = "quick_toggle",
        label = "Quick Toggles",
        description = "DND, Dark Mode, Battery Saver, Auto Bright, Night Light, Wi-Fi & more",
        defaultActionLabel = "Toggle"
    ),
    HARDWARE_MONITOR(
        id = "hw_monitor",
        label = "Hardware Monitor",
        description = "Live Battery, Temp, RAM, Storage, Network & Stream FPS metrics",
        defaultActionLabel = "Refresh"
    ),
    CONTROL_SHORTCUT(
        id = "control",
        label = "Control Shortcut",
        description = "Instant launch into Trackpad, Gamepad, Keyboard, Media or Share Input",
        defaultActionLabel = "Open Control"
    ),
    STREAM_SHORTCUT(
        id = "stream",
        label = "Stream Launcher",
        description = "Launch Dock, Mirror, Audio, Camera or Remote PC stream directly",
        defaultActionLabel = "Launch Stream"
    ),
    TERMINAL_ACTION(
        id = "terminal",
        label = "Command Runner",
        description = "Execute wireless ADB shell command or open embedded terminal",
        defaultActionLabel = "Run Command"
    ),
    LINK_JUMP(
        id = "link_jump",
        label = "Device Action",
        description = "Ring device, screenshot, lock screen or jump directly to Link",
        defaultActionLabel = "Run Action"
    ),
    CAST_CONTROL(
        id = "cast",
        label = "Cast & Web Caster",
        description = "Start Cast Receiver, open Stage, launch Web Caster or control playback",
        defaultActionLabel = "Open Stage"
    );

    companion object {
        fun fromId(id: String?): FreeformDeckFeature =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: QUICK_TOGGLE
    }
}

data class FreeformOptionChoice(
    val key: String,
    val label: String
)

data class FreeformDockDeck(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val feature: FreeformDeckFeature = FreeformDeckFeature.QUICK_TOGGLE,
    val actionKey: String = defaultActionKey(feature),
    val tapToChangeEnabled: Boolean = false,
    val orientation: DockTileOrientation = DockTileOrientation.HORIZONTAL,
    val widgetStyle: DockTileWidgetStyle = DockTileWidgetStyle.AUTO,
    val quickToggleIds: List<String> = LinkQuickToggleOption.DEFAULT_IDS,
    val accentKey: String = "primary",
    val isVisible: Boolean = true
) {
    fun resolvedOptions(): List<FreeformOptionChoice> = optionsForFeature(feature)

    fun activeOption(): FreeformOptionChoice {
        val opts = resolvedOptions()
        return opts.firstOrNull { it.key == actionKey } ?: opts.first()
    }

    fun resolvedQuickToggles(): List<LinkQuickToggleOption> =
        LinkQuickToggleOption.sanitizeIds(quickToggleIds).mapNotNull { LinkQuickToggleOption.fromId(it) }

    companion object {
        fun defaultActionKey(feature: FreeformDeckFeature): String = when (feature) {
            FreeformDeckFeature.MEDIA_DECK -> "play_pause"
            FreeformDeckFeature.QUICK_TOGGLE -> LinkQuickToggleOption.DND.id
            FreeformDeckFeature.HARDWARE_MONITOR -> "refresh"
            FreeformDeckFeature.CONTROL_SHORTCUT -> "mouse"
            FreeformDeckFeature.STREAM_SHORTCUT -> "virtual_display"
            FreeformDeckFeature.TERMINAL_ACTION -> "status"
            FreeformDeckFeature.LINK_JUMP -> "ring"
            FreeformDeckFeature.CAST_CONTROL -> "open_stage"
        }

        fun optionsForFeature(feature: FreeformDeckFeature): List<FreeformOptionChoice> = when (feature) {
            FreeformDeckFeature.MEDIA_DECK -> listOf(
                FreeformOptionChoice("play_pause", "Play / Pause"),
                FreeformOptionChoice("previous", "Previous Track"),
                FreeformOptionChoice("next", "Next Track"),
                FreeformOptionChoice("mute", "Mute Media")
            )
            FreeformDeckFeature.QUICK_TOGGLE -> LinkQuickToggleOption.entries.map {
                FreeformOptionChoice(it.id, it.label)
            }
            FreeformDeckFeature.HARDWARE_MONITOR -> listOf(
                FreeformOptionChoice("refresh", "Refresh Telemetry"),
                FreeformOptionChoice("home_status", "Home PC Status"),
                FreeformOptionChoice("open_link", "Open Link Stats")
            )
            FreeformDeckFeature.CONTROL_SHORTCUT -> listOf(
                FreeformOptionChoice("mouse", "Trackpad"),
                FreeformOptionChoice("air_mouse", "Air Mouse"),
                FreeformOptionChoice("gamepad", "Gamepad"),
                FreeformOptionChoice("keyboard", "Keyboard"),
                FreeformOptionChoice("media", "Media Remote"),
                FreeformOptionChoice("passthrough", "Share Input")
            )
            FreeformDeckFeature.STREAM_SHORTCUT -> listOf(
                FreeformOptionChoice("virtual_display", "Dock Display"),
                FreeformOptionChoice("mirror", "Screen Mirror"),
                FreeformOptionChoice("game_mode", "Game Mode"),
                FreeformOptionChoice("mic", "Audio Stream"),
                FreeformOptionChoice("cam", "Camera Feed"),
                FreeformOptionChoice("moonlight", "Moonlight PC"),
                FreeformOptionChoice("vnc", "VNC Desktop"),
                FreeformOptionChoice("rdp", "Windows RD"),
                FreeformOptionChoice("steam_remote", "Steam Link")
            )
            FreeformDeckFeature.TERMINAL_ACTION -> listOf(
                FreeformOptionChoice("status", "status"),
                FreeformOptionChoice("devices", "devices"),
                FreeformOptionChoice("dumpsys battery", "battery dump"),
                FreeformOptionChoice("wm size", "display size"),
                FreeformOptionChoice("open_console", "Open Console")
            )
            FreeformDeckFeature.LINK_JUMP -> listOf(
                FreeformOptionChoice("ring", "Ring Device"),
                FreeformOptionChoice("screenshot", "Screenshot"),
                FreeformOptionChoice("lock", "Lock Screen"),
                FreeformOptionChoice("battery_saver", "Battery Saver"),
                FreeformOptionChoice("wake_pc", "Wake PC (WoL)"),
                FreeformOptionChoice("open_link", "Open Link")
            )
            FreeformDeckFeature.CAST_CONTROL -> listOf(
                FreeformOptionChoice("open_stage", "Open Stage"),
                FreeformOptionChoice("web_caster", "Web Caster"),
                FreeformOptionChoice("toggle_receiver", "Start / Stop Receiver"),
                FreeformOptionChoice("play_pause", "Play / Pause"),
                FreeformOptionChoice("stop_cast", "Stop Media")
            )
        }

        fun encodeList(list: List<FreeformDockDeck>): String {
            if (list.isEmpty()) return ""
            val arr = JSONArray()
            list.forEach { d ->
                val obj = JSONObject()
                    .put("id", d.id)
                    .put("title", d.title)
                    .put("subtitle", d.subtitle)
                    .put("feature", d.feature.id)
                    .put("actionKey", d.actionKey)
                    .put("tapToChangeEnabled", d.tapToChangeEnabled)
                    .put("orientation", d.orientation.id)
                    .put("widgetStyle", d.widgetStyle.id)
                    .put("accentKey", d.accentKey)
                    .put("isVisible", d.isVisible)
                val togglesArr = JSONArray()
                LinkQuickToggleOption.sanitizeIds(d.quickToggleIds).forEach { togglesArr.put(it) }
                obj.put("quickToggleIds", togglesArr)
                arr.put(obj)
            }
            return arr.toString()
        }

        fun decodeList(raw: String?): List<FreeformDockDeck> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                val result = mutableListOf<FreeformDockDeck>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val title = obj.optString("title").trim()
                    if (id.isBlank() || title.isBlank()) continue
                    val feature = FreeformDeckFeature.fromId(obj.optString("feature"))
                    val toggles = buildList {
                        val tArr = obj.optJSONArray("quickToggleIds")
                        if (tArr != null) {
                            for (j in 0 until tArr.length()) {
                                val item = tArr.optString(j).trim()
                                if (item.isNotEmpty()) add(item)
                            }
                        }
                    }
                    result += FreeformDockDeck(
                        id = id,
                        title = title,
                        subtitle = obj.optString("subtitle").trim(),
                        feature = feature,
                        actionKey = obj.optString("actionKey").trim().ifBlank { defaultActionKey(feature) },
                        tapToChangeEnabled = obj.optBoolean("tapToChangeEnabled", false),
                        orientation = DockTileOrientation.fromId(obj.optString("orientation")),
                        widgetStyle = DockTileWidgetStyle.fromId(obj.optString("widgetStyle")),
                        quickToggleIds = LinkQuickToggleOption.sanitizeIds(toggles),
                        accentKey = obj.optString("accentKey", "primary").ifBlank { "primary" },
                        isVisible = obj.optBoolean("isVisible", true)
                    )
                }
                result
            }.getOrDefault(emptyList())
        }
    }
}

/**
 * Independent deck layout profile (visibility, ordering, and freeform decks)
 * so Touch Grid and Classic Banners never overwrite each other.
 */
data class DockLayoutProfileConfig(
    val showLinkDeck: Boolean = true,
    val showControlDeck: Boolean = true,
    val showStreamDeck: Boolean = true,
    val showTerminalDeck: Boolean = true,
    val showAppsDeck: Boolean = true,
    val deckOrder: List<DockDeckId> = DockDeckId.DEFAULT_ORDER,
    val freeformDecks: List<FreeformDockDeck> = emptyList()
) {
    fun isDeckVisible(deckId: DockDeckId): Boolean = when (deckId) {
        DockDeckId.LINK -> showLinkDeck
        DockDeckId.CONTROL -> showControlDeck
        DockDeckId.STREAM -> showStreamDeck
        DockDeckId.TERMINAL -> showTerminalDeck
        DockDeckId.APPS -> showAppsDeck
    }

    fun withDeckVisible(deckId: DockDeckId, visible: Boolean): DockLayoutProfileConfig = when (deckId) {
        DockDeckId.LINK -> copy(showLinkDeck = visible)
        DockDeckId.CONTROL -> copy(showControlDeck = visible)
        DockDeckId.STREAM -> copy(showStreamDeck = visible)
        DockDeckId.TERMINAL -> copy(showTerminalDeck = visible)
        DockDeckId.APPS -> copy(showAppsDeck = visible)
    }

    companion object {
        fun encode(profile: DockLayoutProfileConfig): String {
            val root = JSONObject()
                .put("showLinkDeck", profile.showLinkDeck)
                .put("showControlDeck", profile.showControlDeck)
                .put("showStreamDeck", profile.showStreamDeck)
                .put("showTerminalDeck", profile.showTerminalDeck)
                .put("showAppsDeck", profile.showAppsDeck)
                .put("deckOrder", DockDeckId.serializeOrder(profile.deckOrder))
            val freeformRaw = FreeformDockDeck.encodeList(profile.freeformDecks)
            if (freeformRaw.isNotBlank()) {
                root.put("freeformDecks", JSONArray(freeformRaw))
            }
            return root.toString()
        }

        fun decode(raw: String?): DockLayoutProfileConfig {
            if (raw.isNullOrBlank()) return DockLayoutProfileConfig()
            return runCatching {
                val root = JSONObject(raw)
                val freeformArr = root.optJSONArray("freeformDecks")?.toString()
                DockLayoutProfileConfig(
                    showLinkDeck = root.optBoolean("showLinkDeck", true),
                    showControlDeck = root.optBoolean("showControlDeck", true),
                    showStreamDeck = root.optBoolean("showStreamDeck", true),
                    showTerminalDeck = root.optBoolean("showTerminalDeck", true),
                    showAppsDeck = root.optBoolean("showAppsDeck", true),
                    deckOrder = DockDeckId.deserializeOrder(root.optString("deckOrder")),
                    freeformDecks = FreeformDockDeck.decodeList(freeformArr)
                )
            }.getOrDefault(DockLayoutProfileConfig())
        }
    }
}

