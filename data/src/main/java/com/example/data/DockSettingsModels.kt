package com.example.data

import com.example.core.hid.HidControllerProfile
import com.example.core.model.CustomDockMode
import com.example.core.model.DeviceStreamProfile
import com.example.core.model.GamepadComboMacro
import com.example.core.model.MediaRemoteMacro
import com.example.core.model.PinnedRemoteApp
import com.example.core.model.RemoteMode
import com.example.core.model.ResolutionLabelStyle
import com.example.core.model.SavedDeviceProfile
import com.example.core.modules.ClientRoutingPreference
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.power.BatteryPowerMode
import com.example.core.power.PowerSubsystemOverrides
import com.example.core.tailnet.EmbeddedTailnetConfig
import org.json.JSONArray
import org.json.JSONObject

enum class AppThemeMode(val id: String, val label: String) {
    DARK("dark", "Charcoal Dark"),
    AMOLED("amoled", "AMOLED Black"),
    LIGHT("light", "Cream Light"),
    SYSTEM("system", "System");

    companion object {
        fun fromId(id: String?): AppThemeMode = entries.firstOrNull { it.id == id } ?: DARK
    }
}

enum class AppAccentPreset(val id: String, val label: String) {
    DUCKLING("duckling", "Duckling"),
    CORAL("coral", "Blush"),
    AMBER("amber", "Apricot"),
    EMERALD("emerald", "Mint"),
    VIOLET("violet", "Periwinkle");

    companion object {
        fun fromId(id: String?): AppAccentPreset = entries.firstOrNull { it.id == id } ?: DUCKLING
    }
}

enum class DeckHeroBannerStyle(val id: String, val label: String, val description: String) {
    STUDIO_DEFAULT("studio_default", "Per-Deck Studio", "Unique studio artwork for each of the 5 main decks"),
    THEME_GRADIENT("theme_gradient", "Theme Gradient", "Smooth tint from your active accent"),
    STUDIO_LINK("studio_link", "Network Hub", "Network topology artwork across all decks"),
    STUDIO_CONTROL("studio_control", "Precision Pad", "Tactile grid artwork across all decks"),
    STUDIO_STREAM("studio_stream", "Broadcast Deck", "Circuit console artwork across all decks"),
    STUDIO_TERMINAL("studio_terminal", "Signal Console", "Amber bus artwork across all decks"),
    STUDIO_APPS("studio_apps", "Workspace Launcher", "Workspace showcase artwork across all decks"),
    MINIMAL("minimal", "Clean Solid", "Minimal flat cards with no backdrop"),
    CUSTOM_IMAGE("custom_image", "5 Deck Photos", "Pick up to 5 banner photos (Link, Control, Stream, Terminal, Apps)");

    companion object {
        fun fromId(id: String?): DeckHeroBannerStyle =
            entries.firstOrNull { it.id == id } ?: STUDIO_DEFAULT
    }
}

val TELEMETRY_INTERVAL_MINUTES_PRESETS: List<Int> = listOf(1, 2, 5, 10, 15, 30)

enum class VolumeKeyClickMode(val id: String, val label: String) {
    UP_LEFT_DOWN_RIGHT("up_left", "Vol+ Left, Vol− Right"),
    UP_RIGHT_DOWN_LEFT("up_right", "Vol+ Right, Vol− Left"),
    OFF("off", "Off — adjust volume");

    companion object {
        fun fromId(id: String?): VolumeKeyClickMode =
            entries.firstOrNull { it.id == id } ?: UP_LEFT_DOWN_RIGHT
    }
}

enum class TrackpadAccelCurve(val id: String, val label: String) {
    LINEAR("linear", "Linear"),
    BALANCED("balanced", "Balanced"),
    FAST("fast", "Fast Curve");

    companion object {
        fun fromId(id: String?): TrackpadAccelCurve =
            entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

data class StreamPreset(
    val id: String,
    val label: String,
    val modeId: String,
    val width: Int,
    val height: Int,
    val dpi: Int,
    val maxFps: Int,
    val bitrateMbps: Int,
    val isBuiltIn: Boolean = false
) {
    companion object {
        val BUILT_IN_PRESETS = listOf(
            StreamPreset("preset_gaming_120", "Gaming 120", RemoteMode.GAME_MODE.id, 1920, 1080, 240, 120, 20, true),
            StreamPreset("preset_reading_1610", "Reading 16:10", RemoteMode.VIRTUAL_DISPLAY.id, 1920, 1200, 320, 60, 8, true),
            StreamPreset("preset_balanced_1080", "Balanced 1080p", RemoteMode.VIRTUAL_DISPLAY.id, 1920, 1080, 240, 60, 10, true),
            StreamPreset("preset_low_bw", "Low-BW Cellular", RemoteMode.MIRROR.id, 1280, 720, 240, 30, 3, true)
        )

        fun serializeList(list: List<StreamPreset>): String {
            val arr = JSONArray()
            list.filterNot { it.isBuiltIn }.forEach { p ->
                arr.put(
                    JSONObject()
                        .put("id", p.id)
                        .put("label", p.label)
                        .put("modeId", p.modeId)
                        .put("width", p.width)
                        .put("height", p.height)
                        .put("dpi", p.dpi)
                        .put("maxFps", p.maxFps)
                        .put("bitrateMbps", p.bitrateMbps)
                )
            }
            return arr.toString()
        }

        fun deserializeCustomList(raw: String): List<StreamPreset> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        val label = obj.optString("label").trim()
                        if (id.isBlank() || label.isBlank()) continue
                        add(
                            StreamPreset(
                                id = id,
                                label = label,
                                modeId = obj.optString("modeId", RemoteMode.VIRTUAL_DISPLAY.id),
                                width = obj.optInt("width", 1920).coerceIn(320, 4096),
                                height = obj.optInt("height", 1080).coerceIn(320, 4096),
                                dpi = obj.optInt("dpi", 240).let { if (it <= 0) 0 else it.coerceIn(120, 640) },
                                maxFps = obj.optInt("maxFps", 60).coerceIn(15, 144),
                                bitrateMbps = obj.optInt("bitrateMbps", 10).let { if (it <= 0) 0 else it.coerceIn(1, 60) },
                                isBuiltIn = false
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}

data class SyncedWatchShortcut(
    val slug: String,
    val title: String,
    val category: String
) {
    companion object {
        fun serializeList(list: List<SyncedWatchShortcut>): String {
            val arr = JSONArray()
            list.forEach { s ->
                arr.put(
                    JSONObject()
                        .put("slug", s.slug)
                        .put("title", s.title)
                        .put("category", s.category)
                )
            }
            return arr.toString()
        }

        fun deserializeList(raw: String): List<SyncedWatchShortcut> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val slug = obj.optString("slug").trim()
                        val title = obj.optString("title").trim()
                        if (slug.isBlank() || title.isBlank()) continue
                        add(
                            SyncedWatchShortcut(
                                slug = slug,
                                title = title,
                                category = obj.optString("category", "APP")
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}

enum class GamepadStyle(
    val id: String,
    val label: String,
    val topLabel: String,
    val leftLabel: String,
    val rightLabel: String,
    val bottomLabel: String,
    val l1Label: String,
    val l2Label: String,
    val r1Label: String,
    val r2Label: String,
    val selectLabel: String,
    val startLabel: String,
    val selectShortLabel: String,
    val startShortLabel: String
) {
    XBOX(
        id = "xbox",
        label = "Xbox",
        topLabel = "Y",
        leftLabel = "X",
        rightLabel = "B",
        bottomLabel = "A",
        l1Label = "LB",
        l2Label = "LT",
        r1Label = "RB",
        r2Label = "RT",
        selectLabel = "VIEW",
        startLabel = "MENU",
        selectShortLabel = "VIEW",
        startShortLabel = "MENU"
    ),
    DUALSENSE(
        id = "dualsense",
        label = "DualSense",
        topLabel = "△",
        leftLabel = "□",
        rightLabel = "○",
        bottomLabel = "×",
        l1Label = "L1",
        l2Label = "L2",
        r1Label = "R1",
        r2Label = "R2",
        selectLabel = "CREATE",
        startLabel = "OPTIONS",
        selectShortLabel = "SHR",
        startShortLabel = "OPT"
    ),
    NINTENDO(
        id = "nintendo",
        label = "Switch",
        topLabel = "X",
        leftLabel = "Y",
        rightLabel = "A",
        bottomLabel = "B",
        l1Label = "L",
        l2Label = "ZL",
        r1Label = "R",
        r2Label = "ZR",
        selectLabel = "−",
        startLabel = "+",
        selectShortLabel = "−",
        startShortLabel = "+"
    );

    companion object {
        fun fromId(id: String?): GamepadStyle =
            entries.firstOrNull { it.id == id } ?: XBOX
    }
}

enum class GamepadLayoutMode(
    val id: String,
    val label: String,
    val description: String
) {
    AUTO("auto", "Auto (Style)", "Xbox & Nintendo use asymmetric sticks; DualSense uses symmetric sticks"),
    ASYMMETRIC("asymmetric", "Asymmetric", "Left stick high & D-pad low (Xbox / Nintendo layout)"),
    SYMMETRIC("symmetric", "Symmetric", "D-pad & face buttons high, both sticks low (DualSense layout)");

    companion object {
        fun fromId(id: String?): GamepadLayoutMode =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class GamepadTouchpadVisibility(
    val id: String,
    val label: String
) {
    AUTO("auto", "Auto"),
    ALWAYS("always", "Always"),
    HIDDEN("hidden", "Off");

    companion object {
        fun fromId(id: String?): GamepadTouchpadVisibility =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class GamepadGyroTarget(
    val id: String,
    val label: String,
    val description: String
) {
    RIGHT_STICK("right_stick", "Right Stick", "Mix gyro aim directly onto the Right Stick"),
    ADVANCED_AXES("advanced_axes", "Advanced Axes", "Map gyro independently onto 16-bit Slider & Dial without touching Right Stick");

    companion object {
        fun fromId(id: String?): GamepadGyroTarget =
            entries.firstOrNull { it.id == id } ?: RIGHT_STICK
    }
}

enum class StreamDeckModeScope(val id: String, val label: String) {
    ALL("all", "All Modes"),
    ADB_MODES("adb", "ADB Modes"),
    REMOTE_DESKTOP("remote", "Remote Desktop");

    companion object {
        fun fromId(id: String?): StreamDeckModeScope =
            entries.firstOrNull { it.id == id } ?: ALL
    }
}

enum class ControlDeckTransportScope(val id: String, val label: String, val shortBadge: String) {
    ALL("all", "All Modes", "ALL"),
    BT_CONTROL("bt", "BT Control", "BT HID"),
    ADB_CONTROL("adb", "ADB Control", "ADB"),
    MOONLIGHT_CONTROL("moonlight", "Remote Desktop Control", "RS");

    companion object {
        fun fromId(id: String?): ControlDeckTransportScope =
            entries.firstOrNull { it.id == id } ?: ALL
    }
}

enum class TermuxDeckModeScope(val id: String, val label: String) {
    ALL("all", "All Modes"),
    EMBEDDED_ONLY("embedded", "Embedded"),
    EXTERNAL_AND_FORKS("external", "External & Forks");

    companion object {
        fun fromId(id: String?): TermuxDeckModeScope =
            entries.firstOrNull { it.id == id } ?: ALL
    }
}

enum class DockDeckId(val id: String, val label: String) {
    LINK("link", "Link Deck"),
    CONTROL("control", "Control Deck"),
    STREAM("stream", "Stream Deck"),
    TERMINAL("terminal", "Terminal Deck"),
    APPS("apps", "Apps Deck");

    companion object {
        val DEFAULT_ORDER: List<DockDeckId> = listOf(LINK, CONTROL, STREAM, TERMINAL, APPS)

        fun fromId(id: String?): DockDeckId? =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) }

        fun normalizeOrder(raw: List<DockDeckId>): List<DockDeckId> {
            val seen = LinkedHashSet<DockDeckId>()
            raw.forEach { seen.add(it) }
            DEFAULT_ORDER.forEach { seen.add(it) }
            return seen.toList()
        }

        fun deserializeOrder(raw: String?): List<DockDeckId> {
            if (raw.isNullOrBlank()) return DEFAULT_ORDER
            val parsed = raw.split(',').mapNotNull { fromId(it) }
            return normalizeOrder(parsed)
        }

        fun serializeOrder(order: List<DockDeckId>): String =
            normalizeOrder(order).joinToString(",") { it.id }
    }
}

enum class DockDeckLayoutStyle(val id: String, val label: String, val description: String) {
    CLASSIC_BANNERS("classic", "Classic Banners", "Full-width rich hero deck banners"),
    COMPACT_GRID("compact_grid", "Touch Grid", "Customizable 2-column & expanded live widget tiles");

    companion object {
        fun fromId(id: String?): DockDeckLayoutStyle =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: CLASSIC_BANNERS
    }
}

data class DockSettings(
    val webHubPort: Int = 8765,
    val webHubPin: String = "",
    val lowLatencyDecoder: Boolean = true,
    val keepScreenOn: Boolean = true,
    val sunshineHost: String = "192.168.1.100",
    val sunshinePort: Int = 47990,
    val preferredMoonlightPackage: String = "",
    val dirtyDisplaySession: Boolean = false,
    val autoRestoreDisplayOnEnd: Boolean = true,
    val autoRestoreOnReconnect: Boolean = true,
    val restoreOnIntentionalDisconnect: Boolean = true,
    val restoreOriginalPowerState: Boolean = false,
    val preConnectDisplaySnapshotRaw: String = "",
    val displayRecoveryJournalRaw: String = "",
    val watchHubHost: String = "",
    val watchHubPort: Int = 8765,
    val watchHubPin: String = "",
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val accentPreset: AppAccentPreset = AppAccentPreset.DUCKLING,
    val useDynamicColor: Boolean = false,
    val beautifulLoadingBars: Boolean = true,
    val browserToolbarAtTop: Boolean = true,
    val browserCustomBookmarksRaw: String = "",
    val defaultResolutionTierId: String = "1080p",
    val defaultMaxFps: Int = 60,
    val defaultScrcpyPort: Int = 27183,
    val autoReconnectAdbOnLaunch: Boolean = false,
    val autoReconnectHidOnResume: Boolean = false,
    val lastConnectedDeviceId: Long = -1L,
    val lastHidHostAddress: String = "",
    val trackpadSensitivity: Float = 1.4f,
    val airMouseSensitivity: Float = 1.6f,
    val showTrackpadButtons: Boolean = true,
    val naturalScroll: Boolean = false,
    val amoledFullScreen: Boolean = false,
    val pinchThresholdMs2: Float = 2.8f,
    val pinchGyroGate: Float = 3.2f,
    val resolutionLabelStyle: ResolutionLabelStyle = ResolutionLabelStyle.PIXELS,
    val homeServerUrl: String = "",
    val homeServerHideInactive: Boolean = true,
    val homeServerFavorites: Set<String> = emptySet(),
    val homePcMacAddress: String = "",
    val homePcBroadcastIp: String = "255.255.255.255",
    val homePcWolPort: Int = 9,
    val lastCustomWidth: Int = 0,
    val lastCustomHeight: Int = 0,
    val lastCustomRatioW: Float = 0f,
    val lastCustomRatioH: Float = 0f,
    val deviceStreamProfiles: Map<String, DeviceStreamProfile> = emptyMap(),
    val modeStreamProfiles: Map<String, DeviceStreamProfile> = emptyMap(),
    val lastRemoteModeId: String = RemoteMode.VIRTUAL_DISPLAY.id,
    val lastControlInputMode: String = "mouse",
    val gamepadScale: Float = 1.0f,
    val gamepadOpacity: Float = 1.0f,
    val gamepadHapticsEnabled: Boolean = true,
    val gamepadVibrationIntensity: Float = 0.75f,
    val gamepadStyle: GamepadStyle = GamepadStyle.XBOX,
    val gamepadLayoutMode: GamepadLayoutMode = GamepadLayoutMode.AUTO,
    val gamepadTouchpadVisibility: GamepadTouchpadVisibility = GamepadTouchpadVisibility.AUTO,
    val gamepadShowL3R3: Boolean = true,
    val gamepadGyroEnabled: Boolean = false,
    val gamepadGyroSensitivity: Float = 1.6f,
    val gamepadGyroTarget: GamepadGyroTarget = GamepadGyroTarget.RIGHT_STICK,
    val gamepadAnalogTriggersEnabled: Boolean = false,
    val gamepadDigitalTriggerButtonsEnabled: Boolean = true,
    val gamepadReportIntervalMs: Int = 8,
    val gamepadFreeSticksEnabled: Boolean = false,
    val gamepadAbxyHoldLockEnabled: Boolean = false,
    val gamepadStickClickL3R3Enabled: Boolean = false,
    val gamepadDsuServerEnabled: Boolean = false,
    val gamepadHidProfile: HidControllerProfile = HidControllerProfile.WINDOWS_DINPUT,
    val gamepadButtonBoxCount: Int = 32,
    val gamepadButtonBoxLabels: Map<Int, String> = emptyMap(),
    val gamepadShowReadouts: Boolean = true,
    val gamepadControlOffsets: Map<String, GamepadControlOffset> = emptyMap(),
    val gamepadGeometryLayout: GamepadGeometryLayout = GamepadGeometryLayout.STANDARD,
    val gamepadActivePreset: GamepadGenrePreset = GamepadGenrePreset.BALANCED,
    val gamepadButtonBoxTapLanes: Int = 0,
    val gamepadWheelThreePedal: Boolean = true,
    val gamepadFlightHotas: Boolean = true,
    val gamepadMacros: List<GamepadComboMacro> = GamepadComboMacro.DEFAULT_MACROS,
    val mediaMacros: List<MediaRemoteMacro> = MediaRemoteMacro.DEFAULT_MACROS,
    val pinnedRemoteApps: List<PinnedRemoteApp> = emptyList(),
    val pinnedMediaApps: List<Pair<String, String>> = emptyList(),
    val showKeyboardModifiers: Boolean = true,
    val volumeKeyClickMode: VolumeKeyClickMode = VolumeKeyClickMode.UP_LEFT_DOWN_RIGHT,
    val trackpadAccelCurve: TrackpadAccelCurve = TrackpadAccelCurve.BALANCED,
    val customStreamPresets: List<StreamPreset> = emptyList(),
    val syncedWatchShortcuts: List<SyncedWatchShortcut> = emptyList(),
    val wearShowClockHeader: Boolean = true,
    val lastLinkTransportId: String = "auto",
    val autoConnectLinkPeer: Boolean = true,
    val linkHostServerEnabled: Boolean = true,
    val linkLiveAutoSyncEnabled: Boolean = true,
    val lastLinkedPeerKey: String = "",
    val pinnedHeaderDeviceKey: String = "",
    val savedDeviceProfiles: List<SavedDeviceProfile> = emptyList(),
    val watchQuickCardCount: Int = 6,
    val watchQuickShortcuts: List<com.example.core.wear.WatchQuickShortcut> =
        com.example.core.wear.WatchQuickShortcut.DEFAULT_NINE,
    val customDockModes: List<CustomDockMode> = emptyList(),
    val globallyHiddenModeIds: Set<String> = emptySet(),
    val allowRemoteAdbShell: Boolean = false,
    val allowDestructiveLinkOps: Boolean = false,
    val tailnetRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    val moonlightRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    val embeddedTailnetConfig: EmbeddedTailnetConfig = EmbeddedTailnetConfig(),
    val moonlightVPlusConfig: MoonlightVPlusConfig = MoonlightVPlusConfig(),
    val vncRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    val vncConfig: com.example.core.vnc.VncConfig = com.example.core.vnc.VncConfig(),
    val freeRdpRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    val freeRdpConfig: com.example.core.rdp.FreeRdpConfig = com.example.core.rdp.FreeRdpConfig(),
    val wireguardRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    val wireguardConfig: com.example.core.wireguard.EmbeddedWireGuardConfig = com.example.core.wireguard.EmbeddedWireGuardConfig(),
    val syncthingRoutingPreference: ClientRoutingPreference = ClientRoutingPreference.AUTO_PREFER_APP,
    val syncthingConfig: com.example.core.syncthing.SyncthingConfig = com.example.core.syncthing.SyncthingConfig(),
    val selfHostedAltIps: com.example.core.integrations.SelfHostedAltIpsConfig = com.example.core.integrations.SelfHostedAltIpsConfig(),
    val remoteToolsConfig: com.example.core.remotetools.RemoteToolsConfig = com.example.core.remotetools.RemoteToolsConfig(),
    val extraRemoteConfig: com.example.core.remotedesktop.ExtraRemoteConfig = com.example.core.remotedesktop.ExtraRemoteConfig(),
    val batteryPowerMode: BatteryPowerMode = BatteryPowerMode.BALANCED,
    val pausePollingInBackground: Boolean = true,
    val streamDeckModeScope: StreamDeckModeScope = StreamDeckModeScope.ALL,
    val controlDeckTransportScope: ControlDeckTransportScope = ControlDeckTransportScope.BT_CONTROL,
    val includeTermuxModesInSwitch: Boolean = true,
    val termuxDeckModeScope: TermuxDeckModeScope = TermuxDeckModeScope.ALL,
    val selectedTerminalModeId: String = "embedded",
    val showStreamDeck: Boolean = true,
    val showControlDeck: Boolean = true,
    val showLinkDeck: Boolean = true,
    val showTerminalDeck: Boolean = true,
    val showAppsDeck: Boolean = true,
    val dockDeckOrder: List<DockDeckId> = DockDeckId.DEFAULT_ORDER,
    val dockDeckLayoutStyle: DockDeckLayoutStyle = DockDeckLayoutStyle.CLASSIC_BANNERS,
    val dockExpandedDeckIds: Set<String> = setOf(DockDeckId.LINK.id, DockDeckId.STREAM.id),
    val dockTileConfigs: Map<String, DockTileCustomConfig> = emptyMap(),
    val freeformDockDecks: List<FreeformDockDeck> = emptyList(),
    val gridProfile: DockLayoutProfileConfig = DockLayoutProfileConfig(),
    val deckHeroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    val customHeroBannerPath: String = "",
    val customHeroBannerPaths: List<String> = emptyList(),
    val powerSubsystemOverrides: PowerSubsystemOverrides = PowerSubsystemOverrides(),
    val startupGuideDevices: Set<String> = emptySet(),
    val startupGuideServices: Set<String> = emptySet(),
    val shareTelemetryWithPeers: Boolean = true,
    val backgroundTelemetryEnabled: Boolean = true,
    val backgroundTelemetryIntervalMinutes: Int = 5,
    val revokedTelemetryPeerIds: Set<String> = emptySet(),
    val cachedPeerTelemetryRaw: String = "",
    val automationRoutines: List<com.example.core.automation.AutomationRoutine> =
        com.example.core.automation.AutomationRoutineCodec.BUILT_IN_ROUTINES
) {
    val bannerProfile: DockLayoutProfileConfig
        get() = DockLayoutProfileConfig(
            showLinkDeck = showLinkDeck,
            showControlDeck = showControlDeck,
            showStreamDeck = showStreamDeck,
            showTerminalDeck = showTerminalDeck,
            showAppsDeck = showAppsDeck,
            deckOrder = dockDeckOrder,
            freeformDecks = freeformDockDecks
        )

    fun resolvedCustomHeroBannerPaths(): List<String> {
        val cleaned = customHeroBannerPaths.map { it.trim() }.filter { it.isNotBlank() }.take(5)
        if (cleaned.isNotEmpty()) return cleaned
        val single = customHeroBannerPath.trim()
        return if (single.isNotBlank()) listOf(single) else emptyList()
    }

    fun heroBannerPathForDeck(slotIndex: Int): String {
        val paths = resolvedCustomHeroBannerPaths()
        if (paths.isEmpty()) return ""
        return paths.getOrNull(slotIndex) ?: paths[slotIndex % paths.size]
    }

    fun profileFor(style: DockDeckLayoutStyle): DockLayoutProfileConfig = when (style) {
        DockDeckLayoutStyle.CLASSIC_BANNERS -> bannerProfile
        DockDeckLayoutStyle.COMPACT_GRID -> gridProfile
    }
}
