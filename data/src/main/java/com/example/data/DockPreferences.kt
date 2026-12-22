package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.hid.HidControllerProfile
import com.example.core.model.CustomDockMode
import com.example.core.model.DeviceProfileMatcher
import com.example.core.model.DeviceRole
import com.example.core.model.DeviceStreamProfile
import com.example.core.model.DeviceStreamProfileCodec
import com.example.core.model.GamepadComboMacro
import com.example.core.model.MediaRemoteMacro
import com.example.core.model.PinnedRemoteApp
import com.example.core.model.RemoteMode
import com.example.core.model.ResolutionLabelStyle
import com.example.core.model.SavedDeviceProfile
import com.example.core.model.SavedDeviceProfileCodec
import com.example.core.modules.ClientRoutingPreference
import com.example.core.moonlight.MoonlightAudioBitrate
import com.example.core.moonlight.MoonlightAudioChannels
import com.example.core.moonlight.MoonlightAudioLatency
import com.example.core.moonlight.MoonlightBrightnessSyncMode
import com.example.core.moonlight.MoonlightControllerSpoof
import com.example.core.moonlight.MoonlightFramePacingMode
import com.example.core.moonlight.MoonlightHostRoute
import com.example.core.moonlight.MoonlightPreferredCodec
import com.example.core.moonlight.MoonlightTouchMode
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.power.BatteryPowerMode
import com.example.core.tailnet.EmbeddedTailnetConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

private val Context.dockDataStore: DataStore<Preferences> by preferencesDataStore(name = "docklink_prefs")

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
    STUDIO_DEFAULT("studio_default", "Per-Deck Studio", "Unique studio backdrop per deck"),
    THEME_GRADIENT("theme_gradient", "Theme Gradient", "Smooth tint from your active accent"),
    STUDIO_LINK("studio_link", "Network Hub", "Network topology artwork on all decks"),
    STUDIO_CONTROL("studio_control", "Precision Pad", "Tactile grid artwork on all decks"),
    STUDIO_STREAM("studio_stream", "Broadcast Deck", "Circuit console artwork on all decks"),
    STUDIO_TERMINAL("studio_terminal", "Signal Console", "Amber bus artwork on all decks"),
    MINIMAL("minimal", "Clean Solid", "Minimal flat cards with no backdrop");

    companion object {
        fun fromId(id: String?): DeckHeroBannerStyle =
            entries.firstOrNull { it.id == id } ?: STUDIO_DEFAULT
    }
}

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
        label = "Nintendo",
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
    TERMINAL("terminal", "Terminal Deck");

    companion object {
        val DEFAULT_ORDER: List<DockDeckId> = listOf(LINK, CONTROL, STREAM, TERMINAL)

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
    val gamepadMacros: List<GamepadComboMacro> = GamepadComboMacro.DEFAULT_MACROS,
    val mediaMacros: List<MediaRemoteMacro> = MediaRemoteMacro.DEFAULT_MACROS,
    val pinnedRemoteApps: List<PinnedRemoteApp> = emptyList(),
    val showKeyboardModifiers: Boolean = true,
    val volumeKeyClickMode: VolumeKeyClickMode = VolumeKeyClickMode.UP_LEFT_DOWN_RIGHT,
    val trackpadAccelCurve: TrackpadAccelCurve = TrackpadAccelCurve.BALANCED,
    val customStreamPresets: List<StreamPreset> = emptyList(),
    val syncedWatchShortcuts: List<SyncedWatchShortcut> = emptyList(),
    val wearShowClockHeader: Boolean = true,
    val lastLinkTransportId: String = "auto",
    val autoConnectLinkPeer: Boolean = true,
    val linkHostServerEnabled: Boolean = true,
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
    val dockDeckOrder: List<DockDeckId> = DockDeckId.DEFAULT_ORDER,
    val deckHeroBannerStyle: DeckHeroBannerStyle = DeckHeroBannerStyle.STUDIO_DEFAULT,
    val shareTelemetryWithPeers: Boolean = true,
    val backgroundTelemetryEnabled: Boolean = true,
    val revokedTelemetryPeerIds: Set<String> = emptySet(),
    val cachedPeerTelemetryRaw: String = "",
    val automationRoutines: List<com.example.core.automation.AutomationRoutine> =
        com.example.core.automation.AutomationRoutineCodec.BUILT_IN_ROUTINES
)

class DockPreferences(private val context: Context) {

    private val random = SecureRandom()

    val settingsFlow: Flow<DockSettings> = context.dockDataStore.data.map { prefs ->
        DockSettings(
            webHubPort = prefs[KEY_WEB_HUB_PORT] ?: 8765,
            webHubPin = prefs[KEY_WEB_HUB_PIN] ?: "",
            lowLatencyDecoder = prefs[KEY_LOW_LATENCY] ?: true,
            keepScreenOn = prefs[KEY_KEEP_SCREEN_ON] ?: true,
            sunshineHost = prefs[KEY_SUNSHINE_HOST] ?: "192.168.1.100",
            sunshinePort = prefs[KEY_SUNSHINE_PORT] ?: 47990,
            preferredMoonlightPackage = prefs[KEY_MOONLIGHT_PACKAGE] ?: "",
            dirtyDisplaySession = prefs[KEY_DIRTY_DISPLAY] ?: false,
            autoRestoreDisplayOnEnd = prefs[KEY_AUTO_RESTORE_DISPLAY] ?: true,
            autoRestoreOnReconnect = prefs[KEY_AUTO_RESTORE_ON_RECONNECT]
                ?: (prefs[KEY_AUTO_RESTORE_DISPLAY] ?: true),
            restoreOnIntentionalDisconnect = prefs[KEY_RESTORE_ON_INTENTIONAL_DISCONNECT]
                ?: (prefs[KEY_AUTO_RESTORE_DISPLAY] ?: true),
            restoreOriginalPowerState = prefs[KEY_RESTORE_ORIGINAL_POWER_STATE] ?: false,
            preConnectDisplaySnapshotRaw = prefs[KEY_PRE_CONNECT_DISPLAY_SNAPSHOT] ?: "",
            displayRecoveryJournalRaw = prefs[KEY_DISPLAY_RECOVERY_JOURNAL] ?: "",
            watchHubHost = prefs[KEY_WATCH_HUB_HOST] ?: "",
            watchHubPort = prefs[KEY_WATCH_HUB_PORT] ?: 8765,
            watchHubPin = prefs[KEY_WATCH_HUB_PIN] ?: "",
            themeMode = AppThemeMode.fromId(prefs[KEY_THEME_MODE]),
            accentPreset = AppAccentPreset.fromId(prefs[KEY_ACCENT_PRESET]),
            useDynamicColor = prefs[KEY_USE_DYNAMIC_COLOR] ?: false,
            defaultResolutionTierId = prefs[KEY_DEFAULT_RES_TIER] ?: "1080p",
            defaultMaxFps = prefs[KEY_DEFAULT_MAX_FPS] ?: 60,
            defaultScrcpyPort = prefs[KEY_DEFAULT_SCRCPY_PORT] ?: 27183,
            autoReconnectAdbOnLaunch = prefs[KEY_AUTO_RECONNECT_ADB] ?: false,
            autoReconnectHidOnResume = prefs[KEY_AUTO_RECONNECT_HID] ?: false,
            lastConnectedDeviceId = prefs[KEY_LAST_ADB_DEVICE_ID] ?: -1L,
            lastHidHostAddress = prefs[KEY_LAST_HID_HOST] ?: "",
            trackpadSensitivity = prefs[KEY_TRACKPAD_SENSITIVITY] ?: 1.4f,
            airMouseSensitivity = prefs[KEY_AIR_MOUSE_SENSITIVITY] ?: 1.6f,
            showTrackpadButtons = prefs[KEY_SHOW_TRACKPAD_BUTTONS] ?: true,
            naturalScroll = prefs[KEY_NATURAL_SCROLL] ?: false,
            amoledFullScreen = prefs[KEY_AMOLED_FULLSCREEN] ?: false,
            pinchThresholdMs2 = prefs[KEY_PINCH_THRESHOLD] ?: 2.8f,
            pinchGyroGate = prefs[KEY_PINCH_GYRO_GATE] ?: 3.2f,
            resolutionLabelStyle = ResolutionLabelStyle.fromId(prefs[KEY_RESOLUTION_LABEL_STYLE]),
            homeServerUrl = prefs[KEY_HOME_SERVER_URL] ?: "",
            homeServerHideInactive = prefs[KEY_HOME_SERVER_HIDE_INACTIVE] ?: true,
            homeServerFavorites = (prefs[KEY_HOME_SERVER_FAVORITES] ?: "")
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet(),
            homePcMacAddress = prefs[KEY_HOME_PC_MAC] ?: "",
            homePcBroadcastIp = prefs[KEY_HOME_PC_BROADCAST] ?: "255.255.255.255",
            homePcWolPort = prefs[KEY_HOME_PC_WOL_PORT] ?: 9,
            lastCustomWidth = prefs[KEY_LAST_CUSTOM_W] ?: 0,
            lastCustomHeight = prefs[KEY_LAST_CUSTOM_H] ?: 0,
            lastCustomRatioW = prefs[KEY_LAST_CUSTOM_RATIO_W] ?: 0f,
            lastCustomRatioH = prefs[KEY_LAST_CUSTOM_RATIO_H] ?: 0f,
            deviceStreamProfiles = DeviceStreamProfileCodec.decodeMap(prefs[KEY_DEVICE_STREAM_PROFILES] ?: ""),
            modeStreamProfiles = DeviceStreamProfileCodec.decodeMap(prefs[KEY_MODE_STREAM_PROFILES] ?: ""),
            lastRemoteModeId = prefs[KEY_LAST_REMOTE_MODE_ID] ?: RemoteMode.VIRTUAL_DISPLAY.id,
            lastControlInputMode = prefs[KEY_LAST_CONTROL_INPUT_MODE] ?: "mouse",
            gamepadScale = (prefs[KEY_GAMEPAD_SCALE] ?: 1.0f).coerceIn(0.8f, 1.25f),
            gamepadOpacity = (prefs[KEY_GAMEPAD_OPACITY] ?: 1.0f).coerceIn(0.4f, 1.0f),
            gamepadHapticsEnabled = prefs[KEY_GAMEPAD_HAPTICS] ?: true,
            gamepadVibrationIntensity = (prefs[KEY_GAMEPAD_VIBRATION_INTENSITY] ?: 0.75f).coerceIn(0.2f, 1.0f),
            gamepadStyle = GamepadStyle.fromId(prefs[KEY_GAMEPAD_STYLE]),
            gamepadLayoutMode = GamepadLayoutMode.fromId(prefs[KEY_GAMEPAD_LAYOUT_MODE]),
            gamepadTouchpadVisibility = GamepadTouchpadVisibility.fromId(prefs[KEY_GAMEPAD_TOUCHPAD_VIS]),
            gamepadShowL3R3 = prefs[KEY_GAMEPAD_SHOW_L3_R3] ?: true,
            gamepadGyroEnabled = prefs[KEY_GAMEPAD_GYRO_ENABLED] ?: false,
            gamepadGyroSensitivity = (prefs[KEY_GAMEPAD_GYRO_SENSITIVITY] ?: 1.6f).coerceIn(0.5f, 3.5f),
            gamepadGyroTarget = GamepadGyroTarget.fromId(prefs[KEY_GAMEPAD_GYRO_TARGET]),
            gamepadAnalogTriggersEnabled = prefs[KEY_GAMEPAD_ANALOG_TRIGGERS] ?: false,
            gamepadDigitalTriggerButtonsEnabled = prefs[KEY_GAMEPAD_DIGITAL_TRIGGER_BUTTONS] ?: true,
            gamepadReportIntervalMs = com.example.core.hid.BluetoothHidController.sanitizeReportIntervalMs(
                prefs[KEY_GAMEPAD_REPORT_INTERVAL_MS] ?: 8
            ),
            gamepadFreeSticksEnabled = prefs[KEY_GAMEPAD_FREE_STICKS] ?: false,
            gamepadAbxyHoldLockEnabled = prefs[KEY_GAMEPAD_ABXY_HOLD_LOCK] ?: false,
            gamepadStickClickL3R3Enabled = prefs[KEY_GAMEPAD_STICK_CLICK_L3R3] ?: false,
            gamepadDsuServerEnabled = prefs[KEY_GAMEPAD_DSU_SERVER] ?: false,
            gamepadHidProfile = HidControllerProfile.fromId(prefs[KEY_GAMEPAD_HID_PROFILE]),
            gamepadButtonBoxCount = HidControllerProfile.sanitizeButtonBoxCount(
                prefs[KEY_GAMEPAD_BUTTON_BOX_COUNT] ?: 32
            ),
            gamepadButtonBoxLabels = decodeButtonBoxLabels(prefs[KEY_GAMEPAD_BUTTON_BOX_LABELS] ?: ""),
            gamepadShowReadouts = prefs[KEY_GAMEPAD_SHOW_READOUTS] ?: true,
            gamepadControlOffsets = GamepadControlOffsetCodec.decode(prefs[KEY_GAMEPAD_CONTROL_OFFSETS] ?: ""),
            gamepadMacros = GamepadComboMacro.deserializeList(prefs[KEY_GAMEPAD_MACROS]),
            mediaMacros = MediaRemoteMacro.deserializeList(prefs[KEY_MEDIA_MACROS]),
            pinnedRemoteApps = PinnedRemoteApp.deserializeList(prefs[KEY_PINNED_REMOTE_APPS] ?: ""),
            showKeyboardModifiers = prefs[KEY_SHOW_KEYBOARD_MODIFIERS] ?: true,
            volumeKeyClickMode = VolumeKeyClickMode.fromId(prefs[KEY_VOLUME_KEY_CLICK_MODE]),
            trackpadAccelCurve = TrackpadAccelCurve.fromId(prefs[KEY_TRACKPAD_ACCEL_CURVE]),
            customStreamPresets = StreamPreset.deserializeCustomList(prefs[KEY_CUSTOM_STREAM_PRESETS] ?: ""),
            syncedWatchShortcuts = SyncedWatchShortcut.deserializeList(prefs[KEY_SYNCED_WATCH_SHORTCUTS] ?: ""),
            wearShowClockHeader = prefs[KEY_WEAR_SHOW_CLOCK] ?: true,
            lastLinkTransportId = prefs[KEY_LAST_LINK_TRANSPORT_ID] ?: "auto",
            autoConnectLinkPeer = prefs[KEY_AUTO_CONNECT_LINK_PEER] ?: true,
            linkHostServerEnabled = prefs[KEY_LINK_HOST_SERVER_ENABLED] ?: true,
            lastLinkedPeerKey = prefs[KEY_LAST_LINKED_PEER_KEY] ?: "",
            pinnedHeaderDeviceKey = prefs[KEY_PINNED_HEADER_DEVICE_KEY] ?: "",
            savedDeviceProfiles = run {
                val decoded = SavedDeviceProfileCodec.decodeList(prefs[KEY_SAVED_DEVICE_PROFILES] ?: "")
                val legacyDev = DeviceStreamProfileCodec.decodeMap(prefs[KEY_DEVICE_STREAM_PROFILES] ?: "")
                val legacyMode = DeviceStreamProfileCodec.decodeMap(prefs[KEY_MODE_STREAM_PROFILES] ?: "")
                DeviceProfileMatcher.migrateLegacyProfiles(decoded, legacyDev, legacyMode)
            },
            watchQuickCardCount = com.example.core.wear.WatchQuickShortcut.sanitizeCount(
                prefs[KEY_WATCH_QUICK_CARD_COUNT] ?: 6
            ),
            watchQuickShortcuts = com.example.core.wear.WatchQuickShortcut.deserializeSlots(
                prefs[KEY_WATCH_QUICK_SHORTCUTS]
            ),
            customDockModes = CustomDockMode.deserializeList(prefs[KEY_CUSTOM_DOCK_MODES] ?: ""),
            globallyHiddenModeIds = (prefs[KEY_GLOBALLY_HIDDEN_MODE_IDS] ?: "")
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet(),
            allowRemoteAdbShell = prefs[KEY_ALLOW_REMOTE_ADB_SHELL] ?: false,
            allowDestructiveLinkOps = prefs[KEY_ALLOW_DESTRUCTIVE_LINK_OPS] ?: false,
            tailnetRoutingPreference = ClientRoutingPreference.fromId(prefs[KEY_TAILNET_ROUTING_PREF]),
            moonlightRoutingPreference = ClientRoutingPreference.fromId(prefs[KEY_MOONLIGHT_ROUTING_PREF]),
            embeddedTailnetConfig = decodeTailnetConfig(prefs[KEY_EMBEDDED_TAILNET_CONFIG] ?: ""),
            moonlightVPlusConfig = decodeMoonlightVPlusConfig(prefs[KEY_MOONLIGHT_VPLUS_CONFIG] ?: ""),
            vncRoutingPreference = ClientRoutingPreference.fromId(prefs[KEY_VNC_ROUTING_PREF]),
            vncConfig = decodeVncConfig(prefs[KEY_VNC_CONFIG] ?: ""),
            freeRdpRoutingPreference = ClientRoutingPreference.fromId(prefs[KEY_FREERDP_ROUTING_PREF]),
            freeRdpConfig = decodeFreeRdpConfig(prefs[KEY_FREERDP_CONFIG] ?: ""),
            wireguardRoutingPreference = ClientRoutingPreference.fromId(prefs[KEY_WIREGUARD_ROUTING_PREF]),
            wireguardConfig = decodeWireGuardConfig(prefs[KEY_WIREGUARD_CONFIG] ?: ""),
            syncthingRoutingPreference = ClientRoutingPreference.fromId(prefs[KEY_SYNCTHING_ROUTING_PREF]),
            syncthingConfig = decodeSyncthingConfig(prefs[KEY_SYNCTHING_CONFIG] ?: ""),
            selfHostedAltIps = decodeSelfHostedAltIps(prefs[KEY_SELF_HOSTED_ALT_IPS] ?: ""),
            remoteToolsConfig = decodeRemoteToolsConfig(prefs[KEY_REMOTE_TOOLS_CONFIG] ?: ""),
            extraRemoteConfig = decodeExtraRemoteConfig(prefs[KEY_EXTRA_REMOTE_CONFIG] ?: ""),
            batteryPowerMode = BatteryPowerMode.fromId(prefs[KEY_BATTERY_POWER_MODE]),
            pausePollingInBackground = prefs[KEY_PAUSE_POLLING_IN_BG] ?: true,
            streamDeckModeScope = StreamDeckModeScope.fromId(prefs[KEY_STREAM_DECK_MODE_SCOPE]),
            controlDeckTransportScope = ControlDeckTransportScope.fromId(prefs[KEY_CONTROL_DECK_TRANSPORT_SCOPE]),
            includeTermuxModesInSwitch = prefs[KEY_INCLUDE_TERMUX_MODES_IN_SWITCH] ?: true,
            termuxDeckModeScope = TermuxDeckModeScope.fromId(prefs[KEY_TERMUX_DECK_MODE_SCOPE]),
            selectedTerminalModeId = prefs[KEY_SELECTED_TERMINAL_MODE_ID] ?: "embedded",
            showStreamDeck = prefs[KEY_SHOW_STREAM_DECK] ?: true,
            showControlDeck = prefs[KEY_SHOW_CONTROL_DECK] ?: true,
            showLinkDeck = prefs[KEY_SHOW_LINK_DECK] ?: true,
            showTerminalDeck = prefs[KEY_SHOW_TERMINAL_DECK] ?: true,
            dockDeckOrder = DockDeckId.deserializeOrder(prefs[KEY_DOCK_DECK_ORDER]),
            deckHeroBannerStyle = DeckHeroBannerStyle.fromId(prefs[KEY_DECK_HERO_BANNER_STYLE]),
            shareTelemetryWithPeers = prefs[KEY_SHARE_TELEMETRY_WITH_PEERS] ?: true,
            backgroundTelemetryEnabled = prefs[KEY_BACKGROUND_TELEMETRY_ENABLED] ?: true,
            revokedTelemetryPeerIds = prefs[KEY_REVOKED_TELEMETRY_PEERS]
                ?.split('\n')?.map { it.trim() }?.filter { it.isNotBlank() }?.toSet()
                ?: emptySet(),
            cachedPeerTelemetryRaw = prefs[KEY_CACHED_PEER_TELEMETRY] ?: "",
            automationRoutines = com.example.core.automation.AutomationRoutineCodec.BUILT_IN_ROUTINES +
                com.example.core.automation.AutomationRoutineCodec.deserializeCustomRoutines(
                    prefs[KEY_AUTOMATION_ROUTINES] ?: ""
                )
        )
    }

    suspend fun ensureAccessPin(): String {
        val current = context.dockDataStore.data.first()[KEY_WEB_HUB_PIN]
        if (!current.isNullOrBlank()) return current
        val fresh = generateRandomPin()
        context.dockDataStore.edit { it[KEY_WEB_HUB_PIN] = fresh }
        return fresh
    }

    suspend fun rotateAccessPin(): String {
        val fresh = generateRandomPin()
        context.dockDataStore.edit { it[KEY_WEB_HUB_PIN] = fresh }
        return fresh
    }

    suspend fun setWebHubPort(port: Int) {
        context.dockDataStore.edit { it[KEY_WEB_HUB_PORT] = port.coerceIn(1024, 65535) }
    }

    suspend fun setLowLatencyDecoder(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_LOW_LATENCY] = enabled }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setSunshineEndpoint(host: String, port: Int) {
        context.dockDataStore.edit {
            it[KEY_SUNSHINE_HOST] = host.trim()
            it[KEY_SUNSHINE_PORT] = port.coerceIn(1, 65535)
        }
    }

    suspend fun setPreferredMoonlightPackage(packageName: String) {
        context.dockDataStore.edit { it[KEY_MOONLIGHT_PACKAGE] = packageName.trim() }
    }

    suspend fun setDirtyDisplaySession(dirty: Boolean) {
        context.dockDataStore.edit { it[KEY_DIRTY_DISPLAY] = dirty }
    }

    suspend fun setAutoRestoreDisplayOnEnd(enabled: Boolean) {
        context.dockDataStore.edit {
            it[KEY_AUTO_RESTORE_DISPLAY] = enabled
            it[KEY_AUTO_RESTORE_ON_RECONNECT] = enabled
            it[KEY_RESTORE_ON_INTENTIONAL_DISCONNECT] = enabled
        }
    }

    suspend fun setAutoRestoreOnReconnect(enabled: Boolean) {
        context.dockDataStore.edit {
            it[KEY_AUTO_RESTORE_ON_RECONNECT] = enabled
            it[KEY_AUTO_RESTORE_DISPLAY] = enabled || (it[KEY_RESTORE_ON_INTENTIONAL_DISCONNECT] ?: true)
        }
    }

    suspend fun setRestoreOnIntentionalDisconnect(enabled: Boolean) {
        context.dockDataStore.edit {
            it[KEY_RESTORE_ON_INTENTIONAL_DISCONNECT] = enabled
            it[KEY_AUTO_RESTORE_DISPLAY] = enabled || (it[KEY_AUTO_RESTORE_ON_RECONNECT] ?: true)
        }
    }

    suspend fun setRestoreOriginalPowerState(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_RESTORE_ORIGINAL_POWER_STATE] = enabled }
    }

    suspend fun setPreConnectDisplaySnapshot(raw: String) {
        context.dockDataStore.edit { it[KEY_PRE_CONNECT_DISPLAY_SNAPSHOT] = raw }
    }

    suspend fun setDisplayRecoveryJournal(raw: String) {
        context.dockDataStore.edit { it[KEY_DISPLAY_RECOVERY_JOURNAL] = raw }
    }

    suspend fun setWatchHubEndpoint(host: String, port: Int, pin: String) {
        context.dockDataStore.edit {
            it[KEY_WATCH_HUB_HOST] = host.trim()
            it[KEY_WATCH_HUB_PORT] = port.coerceIn(1024, 65535)
            it[KEY_WATCH_HUB_PIN] = pin.trim()
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dockDataStore.edit { it[KEY_THEME_MODE] = mode.id }
    }

    suspend fun setAccentPreset(preset: AppAccentPreset) {
        context.dockDataStore.edit { it[KEY_ACCENT_PRESET] = preset.id }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_USE_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setDefaultStreamResolution(tierId: String) {
        context.dockDataStore.edit { it[KEY_DEFAULT_RES_TIER] = tierId }
    }

    suspend fun setDefaultMaxFps(fps: Int) {
        val safe = if (fps <= 0) 0 else fps.coerceIn(15, 240)
        context.dockDataStore.edit { it[KEY_DEFAULT_MAX_FPS] = safe }
    }

    suspend fun setDefaultScrcpyPort(port: Int) {
        context.dockDataStore.edit { it[KEY_DEFAULT_SCRCPY_PORT] = port.coerceIn(1024, 65535) }
    }

    suspend fun setAutoReconnectAdbOnLaunch(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_AUTO_RECONNECT_ADB] = enabled }
    }

    suspend fun setAutoReconnectHidOnResume(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_AUTO_RECONNECT_HID] = enabled }
    }

    suspend fun setLastConnectedDeviceId(deviceId: Long) {
        context.dockDataStore.edit { it[KEY_LAST_ADB_DEVICE_ID] = deviceId }
    }

    suspend fun setLastHidHostAddress(address: String) {
        context.dockDataStore.edit { it[KEY_LAST_HID_HOST] = address.trim() }
    }

    suspend fun setTrackpadSensitivity(value: Float) {
        context.dockDataStore.edit { it[KEY_TRACKPAD_SENSITIVITY] = value.coerceIn(0.4f, 4.0f) }
    }

    suspend fun setAirMouseSensitivity(value: Float) {
        context.dockDataStore.edit { it[KEY_AIR_MOUSE_SENSITIVITY] = value.coerceIn(0.4f, 4.0f) }
    }

    suspend fun setShowTrackpadButtons(show: Boolean) {
        context.dockDataStore.edit { it[KEY_SHOW_TRACKPAD_BUTTONS] = show }
    }

    suspend fun setAmoledFullScreen(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_AMOLED_FULLSCREEN] = enabled }
    }

    suspend fun setShowKeyboardModifiers(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_SHOW_KEYBOARD_MODIFIERS] = enabled }
    }

    suspend fun setVolumeKeyClickMode(mode: VolumeKeyClickMode) {
        context.dockDataStore.edit { it[KEY_VOLUME_KEY_CLICK_MODE] = mode.id }
    }

    suspend fun setTrackpadAccelCurve(curve: TrackpadAccelCurve) {
        context.dockDataStore.edit { it[KEY_TRACKPAD_ACCEL_CURVE] = curve.id }
    }

    suspend fun setCustomStreamPresets(presets: List<StreamPreset>) {
        context.dockDataStore.edit { it[KEY_CUSTOM_STREAM_PRESETS] = StreamPreset.serializeList(presets) }
    }

    suspend fun setSyncedWatchShortcuts(shortcuts: List<SyncedWatchShortcut>) {
        context.dockDataStore.edit { it[KEY_SYNCED_WATCH_SHORTCUTS] = SyncedWatchShortcut.serializeList(shortcuts) }
    }

    suspend fun setWearShowClockHeader(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_WEAR_SHOW_CLOCK] = enabled }
    }

    suspend fun setWatchQuickCardCount(count: Int) {
        val safe = com.example.core.wear.WatchQuickShortcut.sanitizeCount(count)
        context.dockDataStore.edit { it[KEY_WATCH_QUICK_CARD_COUNT] = safe }
    }

    suspend fun setWatchQuickShortcutSlot(slotIndex: Int, shortcut: com.example.core.wear.WatchQuickShortcut) {
        if (slotIndex !in 0..8) return
        context.dockDataStore.edit { prefs ->
            val current = com.example.core.wear.WatchQuickShortcut.deserializeSlots(
                prefs[KEY_WATCH_QUICK_SHORTCUTS]
            ).toMutableList()
            current[slotIndex] = shortcut
            prefs[KEY_WATCH_QUICK_SHORTCUTS] = com.example.core.wear.WatchQuickShortcut.serializeSlots(current)
        }
    }

    suspend fun resetWatchQuickShortcuts() {
        context.dockDataStore.edit { prefs ->
            prefs[KEY_WATCH_QUICK_CARD_COUNT] = 6
            prefs[KEY_WATCH_QUICK_SHORTCUTS] = com.example.core.wear.WatchQuickShortcut.serializeSlots(
                com.example.core.wear.WatchQuickShortcut.DEFAULT_NINE
            )
        }
    }

    suspend fun setLastLinkTransportId(transportId: String) {
        context.dockDataStore.edit { it[KEY_LAST_LINK_TRANSPORT_ID] = transportId }
    }

    suspend fun setAutoConnectLinkPeer(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_AUTO_CONNECT_LINK_PEER] = enabled }
    }

    suspend fun setLinkHostServerEnabled(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_LINK_HOST_SERVER_ENABLED] = enabled }
    }

    suspend fun setLastLinkedPeerKey(peerKey: String) {
        context.dockDataStore.edit { it[KEY_LAST_LINKED_PEER_KEY] = peerKey.trim() }
    }

    suspend fun setPinnedHeaderDeviceKey(deviceKey: String) {
        context.dockDataStore.edit { it[KEY_PINNED_HEADER_DEVICE_KEY] = deviceKey.trim() }
    }

    suspend fun upsertSavedDeviceProfile(profile: SavedDeviceProfile) {
        context.dockDataStore.edit { prefs ->
            val legacyDev = DeviceStreamProfileCodec.decodeMap(prefs[KEY_DEVICE_STREAM_PROFILES] ?: "")
            val legacyMode = DeviceStreamProfileCodec.decodeMap(prefs[KEY_MODE_STREAM_PROFILES] ?: "")
            val current = DeviceProfileMatcher.migrateLegacyProfiles(
                SavedDeviceProfileCodec.decodeList(prefs[KEY_SAVED_DEVICE_PROFILES] ?: ""),
                legacyDev,
                legacyMode
            ).toMutableList()
            val idx = current.indexOfFirst { it.profileId == profile.profileId }
            val stamped = profile.copy(updatedAtMs = System.currentTimeMillis())
            if (idx >= 0) {
                current[idx] = stamped
            } else {
                current.add(0, stamped)
            }
            prefs[KEY_SAVED_DEVICE_PROFILES] = SavedDeviceProfileCodec.encodeList(
                current.sortedByDescending { maxOf(it.lastSeenAtMs, it.updatedAtMs) }
            )
        }
    }

    suspend fun updateSavedDeviceProfile(
        profileId: String,
        transform: (SavedDeviceProfile) -> SavedDeviceProfile
    ) {
        val cleanId = profileId.trim()
        if (cleanId.isBlank()) return
        context.dockDataStore.edit { prefs ->
            val legacyDev = DeviceStreamProfileCodec.decodeMap(prefs[KEY_DEVICE_STREAM_PROFILES] ?: "")
            val legacyMode = DeviceStreamProfileCodec.decodeMap(prefs[KEY_MODE_STREAM_PROFILES] ?: "")
            val current = DeviceProfileMatcher.migrateLegacyProfiles(
                SavedDeviceProfileCodec.decodeList(prefs[KEY_SAVED_DEVICE_PROFILES] ?: ""),
                legacyDev,
                legacyMode
            ).toMutableList()
            val idx = current.indexOfFirst { it.profileId == cleanId }
            if (idx >= 0) {
                current[idx] = transform(current[idx]).copy(updatedAtMs = System.currentTimeMillis())
                prefs[KEY_SAVED_DEVICE_PROFILES] = SavedDeviceProfileCodec.encodeList(
                    current.sortedByDescending { maxOf(it.lastSeenAtMs, it.updatedAtMs) }
                )
            }
        }
    }

    suspend fun deleteSavedDeviceProfile(profileId: String) {
        val cleanId = profileId.trim()
        if (cleanId.isBlank()) return
        context.dockDataStore.edit { prefs ->
            val current = SavedDeviceProfileCodec.decodeList(prefs[KEY_SAVED_DEVICE_PROFILES] ?: "")
            val removed = current.firstOrNull { it.profileId == cleanId }
            val remaining = current.filterNot { it.profileId == cleanId }
            prefs[KEY_SAVED_DEVICE_PROFILES] = SavedDeviceProfileCodec.encodeList(remaining)
            if (removed != null) {
                val keysToDrop = buildSet {
                    addAll(removed.legacyEndpointKeys)
                    removed.endpointKeyOrNull()?.let { add(it) }
                }
                if (keysToDrop.isNotEmpty()) {
                    val devMap = DeviceStreamProfileCodec.decodeMap(prefs[KEY_DEVICE_STREAM_PROFILES] ?: "").toMutableMap()
                    var devChanged = false
                    keysToDrop.forEach { k -> if (devMap.remove(k) != null) devChanged = true }
                    if (devChanged) {
                        prefs[KEY_DEVICE_STREAM_PROFILES] = DeviceStreamProfileCodec.encodeMap(devMap)
                    }
                    val modeMap = DeviceStreamProfileCodec.decodeMap(prefs[KEY_MODE_STREAM_PROFILES] ?: "").toMutableMap()
                    val modeChanged = modeMap.keys.removeAll { key -> keysToDrop.any { ep -> key.startsWith("$ep#") } }
                    if (modeChanged) {
                        prefs[KEY_MODE_STREAM_PROFILES] = DeviceStreamProfileCodec.encodeMap(modeMap)
                    }
                }
            }
        }
    }

    suspend fun resetSavedDeviceProfileSettings(profileId: String) {
        updateSavedDeviceProfile(profileId) { p ->
            p.copy(
                streamProfile = null,
                modeStreamProfiles = emptyMap(),
                hiddenModeIds = emptySet(),
                hasControllerProfile = false,
                preferredLinkTransportId = "auto"
            )
        }
    }

    suspend fun mergeSavedDeviceProfiles(primaryId: String, secondaryId: String) {
        if (primaryId == secondaryId) return
        context.dockDataStore.edit { prefs ->
            val current = SavedDeviceProfileCodec.decodeList(prefs[KEY_SAVED_DEVICE_PROFILES] ?: "").toMutableList()
            val primary = current.firstOrNull { it.profileId == primaryId } ?: return@edit
            val secondary = current.firstOrNull { it.profileId == secondaryId } ?: return@edit
            val merged = primary.copy(
                hardwareModel = primary.hardwareModel.ifBlank { secondary.hardwareModel },
                hardwareId = primary.hardwareId.ifBlank { secondary.hardwareId },
                role = if (primary.role != DeviceRole.OTHER) primary.role else secondary.role,
                adbHost = primary.adbHost.ifBlank { secondary.adbHost },
                adbPort = if (primary.adbHost.isNotBlank()) primary.adbPort else secondary.adbPort,
                adbTargetId = if (primary.adbTargetId > 0L) primary.adbTargetId else secondary.adbTargetId,
                btMacAddress = primary.btMacAddress.ifBlank { secondary.btMacAddress },
                btName = primary.btName.ifBlank { secondary.btName },
                tailscaleHost = primary.tailscaleHost.ifBlank { secondary.tailscaleHost },
                wearNodeId = primary.wearNodeId.ifBlank { secondary.wearNodeId },
                mdnsServiceName = primary.mdnsServiceName.ifBlank { secondary.mdnsServiceName },
                nearbyName = primary.nearbyName.ifBlank { secondary.nearbyName },
                legacyEndpointKeys = primary.legacyEndpointKeys + secondary.legacyEndpointKeys +
                    listOfNotNull(secondary.endpointKeyOrNull()),
                streamProfile = primary.streamProfile ?: secondary.streamProfile,
                modeStreamProfiles = secondary.modeStreamProfiles + primary.modeStreamProfiles,
                hiddenModeIds = primary.hiddenModeIds + secondary.hiddenModeIds,
                hasControllerProfile = primary.hasControllerProfile || secondary.hasControllerProfile,
                hidProfileId = if (primary.hasControllerProfile) primary.hidProfileId else secondary.hidProfileId,
                gamepadStyleId = if (primary.hasControllerProfile) primary.gamepadStyleId else secondary.gamepadStyleId,
                buttonBoxCount = if (primary.hasControllerProfile) primary.buttonBoxCount else secondary.buttonBoxCount,
                reportIntervalMs = if (primary.hasControllerProfile) primary.reportIntervalMs else secondary.reportIntervalMs,
                analogTriggersEnabled = if (primary.hasControllerProfile) primary.analogTriggersEnabled else secondary.analogTriggersEnabled,
                digitalTriggerButtonsEnabled = if (primary.hasControllerProfile) primary.digitalTriggerButtonsEnabled else secondary.digitalTriggerButtonsEnabled,
                gyroEnabled = if (primary.hasControllerProfile) primary.gyroEnabled else secondary.gyroEnabled,
                gyroTargetId = if (primary.hasControllerProfile) primary.gyroTargetId else secondary.gyroTargetId,
                gyroSensitivity = if (primary.hasControllerProfile) primary.gyroSensitivity else secondary.gyroSensitivity,
                freeSticksEnabled = if (primary.hasControllerProfile) primary.freeSticksEnabled else secondary.freeSticksEnabled,
                abxyHoldLockEnabled = if (primary.hasControllerProfile) primary.abxyHoldLockEnabled else secondary.abxyHoldLockEnabled,
                stickClickL3R3Enabled = if (primary.hasControllerProfile) primary.stickClickL3R3Enabled else secondary.stickClickL3R3Enabled,
                trackpadSensitivity = if (primary.hasControllerProfile) primary.trackpadSensitivity else secondary.trackpadSensitivity,
                preferredLinkTransportId = if (primary.preferredLinkTransportId != "auto") primary.preferredLinkTransportId else secondary.preferredLinkTransportId,
                lastSeenAtMs = maxOf(primary.lastSeenAtMs, secondary.lastSeenAtMs),
                updatedAtMs = System.currentTimeMillis()
            )
            val next = current
                .filterNot { it.profileId == secondaryId }
                .map { if (it.profileId == primaryId) merged else it }
            prefs[KEY_SAVED_DEVICE_PROFILES] = SavedDeviceProfileCodec.encodeList(next)
        }
    }

    suspend fun setPinchCalibration(thresholdMs2: Float, gyroGate: Float) {
        context.dockDataStore.edit {
            it[KEY_PINCH_THRESHOLD] = thresholdMs2.coerceIn(1.0f, 8.0f)
            it[KEY_PINCH_GYRO_GATE] = gyroGate.coerceIn(0.8f, 10.0f)
        }
    }

    suspend fun setResolutionLabelStyle(style: ResolutionLabelStyle) {
        context.dockDataStore.edit { it[KEY_RESOLUTION_LABEL_STYLE] = style.id }
    }

    suspend fun setHomeServerUrl(url: String) {
        context.dockDataStore.edit { it[KEY_HOME_SERVER_URL] = url.trim() }
    }

    suspend fun setHomeServerHideInactive(hide: Boolean) {
        context.dockDataStore.edit { it[KEY_HOME_SERVER_HIDE_INACTIVE] = hide }
    }

    suspend fun toggleHomeServerFavorite(key: String) {
        val cleanKey = key.trim()
        if (cleanKey.isBlank()) return
        context.dockDataStore.edit { prefs ->
            val current = (prefs[KEY_HOME_SERVER_FAVORITES] ?: "")
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableSet()
            if (!current.add(cleanKey)) {
                current.remove(cleanKey)
            }
            prefs[KEY_HOME_SERVER_FAVORITES] = current.joinToString(",")
        }
    }

    suspend fun setHomePcWolConfig(macAddress: String, broadcastIp: String, port: Int) {
        context.dockDataStore.edit {
            it[KEY_HOME_PC_MAC] = macAddress.trim()
            it[KEY_HOME_PC_BROADCAST] = broadcastIp.trim().ifBlank { "255.255.255.255" }
            it[KEY_HOME_PC_WOL_PORT] = port.coerceIn(1, 65535)
        }
    }

    suspend fun setLastCustomResolution(width: Int, height: Int) {
        context.dockDataStore.edit {
            it[KEY_LAST_CUSTOM_W] = width
            it[KEY_LAST_CUSTOM_H] = height
        }
    }

    suspend fun setLastCustomRatio(widthPart: Float, heightPart: Float) {
        context.dockDataStore.edit {
            it[KEY_LAST_CUSTOM_RATIO_W] = widthPart
            it[KEY_LAST_CUSTOM_RATIO_H] = heightPart
        }
    }

    suspend fun saveDeviceStreamProfile(deviceKey: String, profile: DeviceStreamProfile) {
        val cleanKey = deviceKey.trim()
        if (cleanKey.isBlank()) return
        context.dockDataStore.edit { prefs ->
            val map = DeviceStreamProfileCodec.decodeMap(prefs[KEY_DEVICE_STREAM_PROFILES] ?: "").toMutableMap()
            map[cleanKey] = profile
            prefs[KEY_DEVICE_STREAM_PROFILES] = DeviceStreamProfileCodec.encodeMap(map)
        }
    }

    suspend fun removeDeviceStreamProfile(deviceKey: String) {
        val cleanKey = deviceKey.trim()
        if (cleanKey.isBlank()) return
        context.dockDataStore.edit { prefs ->
            val map = DeviceStreamProfileCodec.decodeMap(prefs[KEY_DEVICE_STREAM_PROFILES] ?: "").toMutableMap()
            if (map.remove(cleanKey) != null) {
                prefs[KEY_DEVICE_STREAM_PROFILES] = DeviceStreamProfileCodec.encodeMap(map)
            }
            val modeMap = DeviceStreamProfileCodec.decodeMap(prefs[KEY_MODE_STREAM_PROFILES] ?: "").toMutableMap()
            val prefix = "$cleanKey#"
            val removed = modeMap.keys.removeAll { it.startsWith(prefix) }
            if (removed) {
                prefs[KEY_MODE_STREAM_PROFILES] = DeviceStreamProfileCodec.encodeMap(modeMap)
            }
        }
    }

    suspend fun saveModeStreamProfile(modeKey: String, profile: DeviceStreamProfile, deviceKey: String? = null) {
        val cleanModeKey = modeKey.trim()
        if (cleanModeKey.isBlank()) return
        context.dockDataStore.edit { prefs ->
            val map = DeviceStreamProfileCodec.decodeMap(prefs[KEY_MODE_STREAM_PROFILES] ?: "").toMutableMap()
            map[cleanModeKey] = profile
            if (!deviceKey.isNullOrBlank()) {
                map["${deviceKey.trim()}#$cleanModeKey"] = profile
            }
            prefs[KEY_MODE_STREAM_PROFILES] = DeviceStreamProfileCodec.encodeMap(map)
        }
    }

    suspend fun setLastRemoteModeId(modeId: String) {
        context.dockDataStore.edit { it[KEY_LAST_REMOTE_MODE_ID] = modeId }
    }

    suspend fun setLastControlInputMode(modeId: String) {
        context.dockDataStore.edit { it[KEY_LAST_CONTROL_INPUT_MODE] = modeId }
    }

    suspend fun setGamepadAppearance(scale: Float, opacity: Float, hapticsEnabled: Boolean) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_SCALE] = scale.coerceIn(0.8f, 1.25f)
            it[KEY_GAMEPAD_OPACITY] = opacity.coerceIn(0.4f, 1.0f)
            it[KEY_GAMEPAD_HAPTICS] = hapticsEnabled
        }
    }

    suspend fun setGamepadVibrationIntensity(intensity: Float) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_VIBRATION_INTENSITY] = intensity.coerceIn(0.2f, 1.0f)
        }
    }

    suspend fun setGamepadStyle(style: GamepadStyle) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_STYLE] = style.id
        }
    }

    suspend fun setGamepadLayoutConfig(
        layoutMode: GamepadLayoutMode,
        touchpadVisibility: GamepadTouchpadVisibility,
        showL3R3: Boolean
    ) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_LAYOUT_MODE] = layoutMode.id
            it[KEY_GAMEPAD_TOUCHPAD_VIS] = touchpadVisibility.id
            it[KEY_GAMEPAD_SHOW_L3_R3] = showL3R3
        }
    }

    suspend fun setGamepadGyro(enabled: Boolean, sensitivity: Float) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_GYRO_ENABLED] = enabled
            it[KEY_GAMEPAD_GYRO_SENSITIVITY] = sensitivity.coerceIn(0.5f, 3.5f)
        }
    }

    suspend fun setGamepadGyroTarget(target: GamepadGyroTarget) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_GYRO_TARGET] = target.id
        }
    }

    suspend fun setGamepadAnalogTriggers(enabled: Boolean) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_ANALOG_TRIGGERS] = enabled
        }
    }

    suspend fun setGamepadDigitalTriggerButtons(enabled: Boolean) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_DIGITAL_TRIGGER_BUTTONS] = enabled
        }
    }

    suspend fun setGamepadReportIntervalMs(intervalMs: Int) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_REPORT_INTERVAL_MS] =
                com.example.core.hid.BluetoothHidController.sanitizeReportIntervalMs(intervalMs)
        }
    }

    suspend fun setGamepadFreeSticks(enabled: Boolean) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_FREE_STICKS] = enabled
        }
    }

    suspend fun setGamepadAbxyHoldLock(enabled: Boolean) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_ABXY_HOLD_LOCK] = enabled
        }
    }

    suspend fun setGamepadStickClickL3R3(enabled: Boolean) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_STICK_CLICK_L3R3] = enabled
        }
    }

    suspend fun setGamepadDsuServerEnabled(enabled: Boolean) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_DSU_SERVER] = enabled
        }
    }

    suspend fun setGamepadHidProfile(profile: HidControllerProfile) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_HID_PROFILE] = profile.id
        }
    }

    suspend fun setGamepadButtonBoxCount(count: Int) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_BUTTON_BOX_COUNT] = HidControllerProfile.sanitizeButtonBoxCount(count)
        }
    }

    suspend fun setGamepadButtonBoxLabel(buttonIndex: Int, label: String) {
        if (buttonIndex !in 1..128) return
        val clean = label.trim().take(12)
        context.dockDataStore.edit { prefs ->
            val current = decodeButtonBoxLabels(prefs[KEY_GAMEPAD_BUTTON_BOX_LABELS] ?: "").toMutableMap()
            if (clean.isBlank()) {
                current.remove(buttonIndex)
            } else {
                current[buttonIndex] = clean
            }
            prefs[KEY_GAMEPAD_BUTTON_BOX_LABELS] = encodeButtonBoxLabels(current)
        }
    }

    suspend fun setGamepadShowReadouts(show: Boolean) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_SHOW_READOUTS] = show
        }
    }

    suspend fun setGamepadControlOffsets(offsets: Map<String, GamepadControlOffset>) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_CONTROL_OFFSETS] = GamepadControlOffsetCodec.encode(offsets)
        }
    }

    suspend fun applyGamepadGenrePreset(preset: GamepadGenrePreset) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_SCALE] = preset.scale.coerceIn(0.8f, 1.25f)
            it[KEY_GAMEPAD_OPACITY] = preset.opacity.coerceIn(0.4f, 1.0f)
            it[KEY_GAMEPAD_FREE_STICKS] = preset.freeSticks
            it[KEY_GAMEPAD_ABXY_HOLD_LOCK] = preset.abxyHoldLock
            it[KEY_GAMEPAD_STICK_CLICK_L3R3] = preset.stickClickL3R3
            it[KEY_GAMEPAD_ANALOG_TRIGGERS] = preset.analogTriggers
            it[KEY_GAMEPAD_GYRO_ENABLED] = preset.gyroEnabled
            it[KEY_GAMEPAD_GYRO_SENSITIVITY] = preset.gyroSensitivity.coerceIn(0.5f, 3.5f)
            it[KEY_GAMEPAD_GYRO_TARGET] = preset.gyroTarget.id
            it[KEY_GAMEPAD_SHOW_READOUTS] = preset.showReadouts
            it[KEY_GAMEPAD_CONTROL_OFFSETS] = GamepadControlOffsetCodec.encode(preset.offsets)
        }
    }

    suspend fun setNaturalScroll(enabled: Boolean) {
        context.dockDataStore.edit {
            it[KEY_NATURAL_SCROLL] = enabled
        }
    }

    suspend fun setGamepadMacros(macros: List<GamepadComboMacro>) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_MACROS] = GamepadComboMacro.serializeList(macros)
        }
    }

    suspend fun setMediaMacros(macros: List<MediaRemoteMacro>) {
        context.dockDataStore.edit {
            it[KEY_MEDIA_MACROS] = MediaRemoteMacro.serializeList(macros)
        }
    }

    suspend fun resetMediaMacros() {
        context.dockDataStore.edit {
            it[KEY_MEDIA_MACROS] = MediaRemoteMacro.serializeList(MediaRemoteMacro.DEFAULT_MACROS)
        }
    }

    suspend fun resetGamepadCustomization() {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_SCALE] = 1.0f
            it[KEY_GAMEPAD_OPACITY] = 1.0f
            it[KEY_GAMEPAD_HAPTICS] = true
            it[KEY_GAMEPAD_VIBRATION_INTENSITY] = 0.75f
            it[KEY_GAMEPAD_STYLE] = GamepadStyle.XBOX.id
            it[KEY_GAMEPAD_LAYOUT_MODE] = GamepadLayoutMode.AUTO.id
            it[KEY_GAMEPAD_TOUCHPAD_VIS] = GamepadTouchpadVisibility.AUTO.id
            it[KEY_GAMEPAD_SHOW_L3_R3] = true
            it[KEY_GAMEPAD_GYRO_ENABLED] = false
            it[KEY_GAMEPAD_GYRO_SENSITIVITY] = 1.6f
            it[KEY_GAMEPAD_GYRO_TARGET] = GamepadGyroTarget.RIGHT_STICK.id
            it[KEY_GAMEPAD_ANALOG_TRIGGERS] = false
            it[KEY_GAMEPAD_DIGITAL_TRIGGER_BUTTONS] = true
            it[KEY_GAMEPAD_REPORT_INTERVAL_MS] = 8
            it[KEY_GAMEPAD_FREE_STICKS] = false
            it[KEY_GAMEPAD_ABXY_HOLD_LOCK] = false
            it[KEY_GAMEPAD_STICK_CLICK_L3R3] = false
            it[KEY_GAMEPAD_DSU_SERVER] = false
            it[KEY_GAMEPAD_HID_PROFILE] = HidControllerProfile.WINDOWS_DINPUT.id
            it[KEY_GAMEPAD_BUTTON_BOX_COUNT] = 32
            it[KEY_GAMEPAD_BUTTON_BOX_LABELS] = ""
            it[KEY_GAMEPAD_SHOW_READOUTS] = true
            it[KEY_GAMEPAD_CONTROL_OFFSETS] = ""
            it[KEY_GAMEPAD_MACROS] = GamepadComboMacro.serializeList(GamepadComboMacro.DEFAULT_MACROS)
        }
    }

    suspend fun togglePinnedRemoteApp(app: PinnedRemoteApp) {
        context.dockDataStore.edit { prefs ->
            val current = PinnedRemoteApp.deserializeList(prefs[KEY_PINNED_REMOTE_APPS] ?: "").toMutableList()
            val idx = current.indexOfFirst { it.uniqueKey == app.uniqueKey }
            if (idx >= 0) {
                current.removeAt(idx)
            } else {
                current.add(0, app)
            }
            prefs[KEY_PINNED_REMOTE_APPS] = PinnedRemoteApp.serializeList(current)
        }
    }

    suspend fun removePinnedRemoteApp(uniqueKey: String) {
        context.dockDataStore.edit { prefs ->
            val current = PinnedRemoteApp.deserializeList(prefs[KEY_PINNED_REMOTE_APPS] ?: "")
                .filterNot { it.uniqueKey == uniqueKey }
            prefs[KEY_PINNED_REMOTE_APPS] = PinnedRemoteApp.serializeList(current)
        }
    }

    suspend fun renamePinnedRemoteApp(uniqueKey: String, newLabel: String) {
        val clean = newLabel.trim().take(36)
        if (clean.isBlank()) return
        context.dockDataStore.edit { prefs ->
            val current = PinnedRemoteApp.deserializeList(prefs[KEY_PINNED_REMOTE_APPS] ?: "")
                .map { app -> if (app.uniqueKey == uniqueKey) app.copy(label = clean) else app }
            prefs[KEY_PINNED_REMOTE_APPS] = PinnedRemoteApp.serializeList(current)
        }
    }

    suspend fun resetSettingsToDefaults() {
        context.dockDataStore.edit { prefs ->
            prefs[KEY_WEB_HUB_PORT] = 8765
            prefs[KEY_LOW_LATENCY] = true
            prefs[KEY_KEEP_SCREEN_ON] = true
            prefs[KEY_AUTO_RESTORE_DISPLAY] = true
            prefs[KEY_AUTO_RESTORE_ON_RECONNECT] = true
            prefs[KEY_RESTORE_ON_INTENTIONAL_DISCONNECT] = true
            prefs[KEY_RESTORE_ORIGINAL_POWER_STATE] = false
            prefs[KEY_THEME_MODE] = AppThemeMode.DARK.id
            prefs[KEY_ACCENT_PRESET] = AppAccentPreset.DUCKLING.id
            prefs[KEY_USE_DYNAMIC_COLOR] = false
            prefs[KEY_DEFAULT_RES_TIER] = "1080p"
            prefs[KEY_DEFAULT_MAX_FPS] = 60
            prefs[KEY_DEFAULT_SCRCPY_PORT] = 27183
            prefs[KEY_AUTO_RECONNECT_ADB] = false
            prefs[KEY_AUTO_RECONNECT_HID] = false
            prefs[KEY_TRACKPAD_SENSITIVITY] = 1.4f
            prefs[KEY_SHOW_TRACKPAD_BUTTONS] = true
            prefs[KEY_NATURAL_SCROLL] = false
            prefs[KEY_AMOLED_FULLSCREEN] = false
            prefs[KEY_PINCH_THRESHOLD] = 2.8f
            prefs[KEY_PINCH_GYRO_GATE] = 3.2f
            prefs[KEY_RESOLUTION_LABEL_STYLE] = ResolutionLabelStyle.PIXELS.id
            prefs[KEY_SHOW_KEYBOARD_MODIFIERS] = true
            prefs[KEY_VOLUME_KEY_CLICK_MODE] = VolumeKeyClickMode.UP_LEFT_DOWN_RIGHT.id
            prefs[KEY_TRACKPAD_ACCEL_CURVE] = TrackpadAccelCurve.BALANCED.id
            prefs[KEY_WEAR_SHOW_CLOCK] = true
            prefs[KEY_LAST_REMOTE_MODE_ID] = RemoteMode.VIRTUAL_DISPLAY.id
            prefs[KEY_LAST_CONTROL_INPUT_MODE] = "mouse"
            prefs[KEY_LAST_LINK_TRANSPORT_ID] = "auto"
            prefs[KEY_AUTO_CONNECT_LINK_PEER] = true
            prefs[KEY_LINK_HOST_SERVER_ENABLED] = true
            prefs[KEY_WATCH_QUICK_CARD_COUNT] = 6
            prefs[KEY_WATCH_QUICK_SHORTCUTS] = com.example.core.wear.WatchQuickShortcut.serializeSlots(
                com.example.core.wear.WatchQuickShortcut.DEFAULT_NINE
            )
            prefs[KEY_GLOBALLY_HIDDEN_MODE_IDS] = ""
            prefs[KEY_DOCK_DECK_ORDER] = DockDeckId.serializeOrder(DockDeckId.DEFAULT_ORDER)
        }
    }

    suspend fun setAllowRemoteAdbShell(enabled: Boolean) {
        context.dockDataStore.edit { prefs ->
            prefs[KEY_ALLOW_REMOTE_ADB_SHELL] = enabled
        }
    }

    suspend fun setAllowDestructiveLinkOps(enabled: Boolean) {
        context.dockDataStore.edit { prefs ->
            prefs[KEY_ALLOW_DESTRUCTIVE_LINK_OPS] = enabled
        }
    }

    suspend fun setCustomDockModes(modes: List<CustomDockMode>) {
        context.dockDataStore.edit { prefs ->
            prefs[KEY_CUSTOM_DOCK_MODES] = CustomDockMode.serializeList(modes)
        }
    }

    suspend fun setGloballyHiddenModeIds(modeIds: Set<String>) {
        val cleaned = modeIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        context.dockDataStore.edit { prefs ->
            prefs[KEY_GLOBALLY_HIDDEN_MODE_IDS] = cleaned.joinToString(",")
        }
    }

    suspend fun setTailnetRoutingPreference(pref: ClientRoutingPreference) {
        context.dockDataStore.edit { it[KEY_TAILNET_ROUTING_PREF] = pref.id }
    }

    suspend fun setMoonlightRoutingPreference(pref: ClientRoutingPreference) {
        context.dockDataStore.edit { it[KEY_MOONLIGHT_ROUTING_PREF] = pref.id }
    }

    suspend fun setEmbeddedTailnetConfig(config: EmbeddedTailnetConfig) {
        context.dockDataStore.edit { it[KEY_EMBEDDED_TAILNET_CONFIG] = encodeTailnetConfig(config) }
    }

    suspend fun setMoonlightVPlusConfig(config: MoonlightVPlusConfig) {
        context.dockDataStore.edit { it[KEY_MOONLIGHT_VPLUS_CONFIG] = encodeMoonlightVPlusConfig(config) }
    }

    suspend fun setVncRoutingPreference(pref: ClientRoutingPreference) {
        context.dockDataStore.edit { it[KEY_VNC_ROUTING_PREF] = pref.id }
    }

    suspend fun setVncConfig(config: com.example.core.vnc.VncConfig) {
        context.dockDataStore.edit { it[KEY_VNC_CONFIG] = encodeVncConfig(config) }
    }

    suspend fun setFreeRdpRoutingPreference(pref: ClientRoutingPreference) {
        context.dockDataStore.edit { it[KEY_FREERDP_ROUTING_PREF] = pref.id }
    }

    suspend fun setFreeRdpConfig(config: com.example.core.rdp.FreeRdpConfig) {
        context.dockDataStore.edit { it[KEY_FREERDP_CONFIG] = encodeFreeRdpConfig(config) }
    }

    suspend fun setWireGuardRoutingPreference(pref: ClientRoutingPreference) {
        context.dockDataStore.edit { it[KEY_WIREGUARD_ROUTING_PREF] = pref.id }
    }

    suspend fun setWireGuardConfig(config: com.example.core.wireguard.EmbeddedWireGuardConfig) {
        context.dockDataStore.edit { it[KEY_WIREGUARD_CONFIG] = encodeWireGuardConfig(config) }
    }

    suspend fun setSyncthingRoutingPreference(pref: ClientRoutingPreference) {
        context.dockDataStore.edit { it[KEY_SYNCTHING_ROUTING_PREF] = pref.id }
    }

    suspend fun setSyncthingConfig(config: com.example.core.syncthing.SyncthingConfig) {
        context.dockDataStore.edit { it[KEY_SYNCTHING_CONFIG] = encodeSyncthingConfig(config) }
    }

    suspend fun setSelfHostedAltIps(config: com.example.core.integrations.SelfHostedAltIpsConfig) {
        context.dockDataStore.edit { it[KEY_SELF_HOSTED_ALT_IPS] = encodeSelfHostedAltIps(config) }
    }

    suspend fun setRemoteToolsConfig(config: com.example.core.remotetools.RemoteToolsConfig) {
        context.dockDataStore.edit { it[KEY_REMOTE_TOOLS_CONFIG] = encodeRemoteToolsConfig(config) }
    }

    suspend fun setCustomAutomationRoutines(routines: List<com.example.core.automation.AutomationRoutine>) {
        context.dockDataStore.edit {
            it[KEY_AUTOMATION_ROUTINES] =
                com.example.core.automation.AutomationRoutineCodec.serializeCustomRoutines(routines)
        }
    }

    suspend fun setExtraRemoteConfig(config: com.example.core.remotedesktop.ExtraRemoteConfig) {
        context.dockDataStore.edit { it[KEY_EXTRA_REMOTE_CONFIG] = encodeExtraRemoteConfig(config) }
    }

    suspend fun setBatteryPowerMode(mode: BatteryPowerMode) {
        context.dockDataStore.edit { it[KEY_BATTERY_POWER_MODE] = mode.id }
    }

    suspend fun setPausePollingInBackground(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_PAUSE_POLLING_IN_BG] = enabled }
    }

    suspend fun setStreamDeckModeScope(scope: StreamDeckModeScope) {
        context.dockDataStore.edit { it[KEY_STREAM_DECK_MODE_SCOPE] = scope.id }
    }

    suspend fun setControlDeckTransportScope(scope: ControlDeckTransportScope) {
        context.dockDataStore.edit { it[KEY_CONTROL_DECK_TRANSPORT_SCOPE] = scope.id }
    }

    suspend fun setIncludeTermuxModesInSwitch(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_INCLUDE_TERMUX_MODES_IN_SWITCH] = enabled }
    }

    suspend fun setTermuxDeckModeScope(scope: TermuxDeckModeScope) {
        context.dockDataStore.edit { it[KEY_TERMUX_DECK_MODE_SCOPE] = scope.id }
    }

    suspend fun setSelectedTerminalModeId(modeId: String) {
        context.dockDataStore.edit { it[KEY_SELECTED_TERMINAL_MODE_ID] = modeId.trim().ifBlank { "embedded" } }
    }

    suspend fun setShowStreamDeck(visible: Boolean) {
        context.dockDataStore.edit { it[KEY_SHOW_STREAM_DECK] = visible }
    }

    suspend fun setShowControlDeck(visible: Boolean) {
        context.dockDataStore.edit { it[KEY_SHOW_CONTROL_DECK] = visible }
    }

    suspend fun setShowLinkDeck(visible: Boolean) {
        context.dockDataStore.edit { it[KEY_SHOW_LINK_DECK] = visible }
    }

    suspend fun setShowTerminalDeck(visible: Boolean) {
        context.dockDataStore.edit { it[KEY_SHOW_TERMINAL_DECK] = visible }
    }

    suspend fun setDockDeckOrder(order: List<DockDeckId>) {
        context.dockDataStore.edit { it[KEY_DOCK_DECK_ORDER] = DockDeckId.serializeOrder(order) }
    }

    suspend fun setDeckHeroBannerStyle(style: DeckHeroBannerStyle) {
        context.dockDataStore.edit { it[KEY_DECK_HERO_BANNER_STYLE] = style.id }
    }

    suspend fun setShareTelemetryWithPeers(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_SHARE_TELEMETRY_WITH_PEERS] = enabled }
    }

    suspend fun setBackgroundTelemetryEnabled(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_BACKGROUND_TELEMETRY_ENABLED] = enabled }
    }

    suspend fun setRevokedTelemetryPeerIds(ids: Set<String>) {
        context.dockDataStore.edit {
            it[KEY_REVOKED_TELEMETRY_PEERS] = ids.map { id -> id.trim() }.filter { id -> id.isNotBlank() }.joinToString("\n")
        }
    }

    suspend fun setCachedPeerTelemetryRaw(raw: String) {
        context.dockDataStore.edit { it[KEY_CACHED_PEER_TELEMETRY] = raw }
    }

    private fun generateRandomPin(): String {
        val value = 100000 + random.nextInt(900000)
        return value.toString()
    }

    companion object {
        private val KEY_WEB_HUB_PORT = intPreferencesKey("web_hub_port")
        private val KEY_WEB_HUB_PIN = stringPreferencesKey("web_hub_pin")
        private val KEY_LOW_LATENCY = booleanPreferencesKey("low_latency_decoder")
        private val KEY_KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        private val KEY_SUNSHINE_HOST = stringPreferencesKey("sunshine_host")
        private val KEY_SUNSHINE_PORT = intPreferencesKey("sunshine_port")
        private val KEY_MOONLIGHT_PACKAGE = stringPreferencesKey("preferred_moonlight_pkg")
        private val KEY_DIRTY_DISPLAY = booleanPreferencesKey("dirty_display_session")
        private val KEY_AUTO_RESTORE_DISPLAY = booleanPreferencesKey("auto_restore_display_on_end")
        private val KEY_AUTO_RESTORE_ON_RECONNECT = booleanPreferencesKey("auto_restore_display_on_reconnect")
        private val KEY_RESTORE_ON_INTENTIONAL_DISCONNECT = booleanPreferencesKey("restore_display_on_disconnect")
        private val KEY_RESTORE_ORIGINAL_POWER_STATE = booleanPreferencesKey("restore_original_power_state")
        private val KEY_PRE_CONNECT_DISPLAY_SNAPSHOT = stringPreferencesKey("pre_connect_display_snapshot")
        private val KEY_DISPLAY_RECOVERY_JOURNAL = stringPreferencesKey("display_recovery_journal")
        private val KEY_WATCH_HUB_HOST = stringPreferencesKey("watch_hub_host")
        private val KEY_WATCH_HUB_PORT = intPreferencesKey("watch_hub_port")
        private val KEY_WATCH_HUB_PIN = stringPreferencesKey("watch_hub_pin")
        private val KEY_THEME_MODE = stringPreferencesKey("app_theme_mode")
        private val KEY_ACCENT_PRESET = stringPreferencesKey("app_accent_preset")
        private val KEY_USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        private val KEY_DEFAULT_RES_TIER = stringPreferencesKey("default_res_tier")
        private val KEY_DEFAULT_MAX_FPS = intPreferencesKey("default_max_fps")
        private val KEY_DEFAULT_SCRCPY_PORT = intPreferencesKey("default_scrcpy_port")
        private val KEY_AUTO_RECONNECT_ADB = booleanPreferencesKey("auto_reconnect_adb_launch")
        private val KEY_AUTO_RECONNECT_HID = booleanPreferencesKey("auto_reconnect_hid_resume")
        private val KEY_LAST_ADB_DEVICE_ID = longPreferencesKey("last_adb_device_id")
        private val KEY_LAST_HID_HOST = stringPreferencesKey("last_hid_host_address")
        private val KEY_TRACKPAD_SENSITIVITY = floatPreferencesKey("trackpad_sensitivity")
        private val KEY_AIR_MOUSE_SENSITIVITY = floatPreferencesKey("air_mouse_sensitivity")
        private val KEY_SHOW_TRACKPAD_BUTTONS = booleanPreferencesKey("show_trackpad_buttons")
        private val KEY_NATURAL_SCROLL = booleanPreferencesKey("natural_scroll")
        private val KEY_AMOLED_FULLSCREEN = booleanPreferencesKey("amoled_fullscreen")
        private val KEY_PINCH_THRESHOLD = floatPreferencesKey("pinch_threshold_ms2")
        private val KEY_PINCH_GYRO_GATE = floatPreferencesKey("pinch_gyro_gate")
        private val KEY_RESOLUTION_LABEL_STYLE = stringPreferencesKey("resolution_label_style")
        private val KEY_HOME_SERVER_URL = stringPreferencesKey("home_server_url")
        private val KEY_HOME_SERVER_HIDE_INACTIVE = booleanPreferencesKey("home_server_hide_inactive")
        private val KEY_HOME_SERVER_FAVORITES = stringPreferencesKey("home_server_favorites")
        private val KEY_HOME_PC_MAC = stringPreferencesKey("home_pc_mac")
        private val KEY_HOME_PC_BROADCAST = stringPreferencesKey("home_pc_broadcast")
        private val KEY_HOME_PC_WOL_PORT = intPreferencesKey("home_pc_wol_port")
        private val KEY_LAST_CUSTOM_W = intPreferencesKey("last_custom_width")
        private val KEY_LAST_CUSTOM_H = intPreferencesKey("last_custom_height")
        private val KEY_LAST_CUSTOM_RATIO_W = floatPreferencesKey("last_custom_ratio_w")
        private val KEY_LAST_CUSTOM_RATIO_H = floatPreferencesKey("last_custom_ratio_h")
        private val KEY_DEVICE_STREAM_PROFILES = stringPreferencesKey("device_stream_profiles")
        private val KEY_MODE_STREAM_PROFILES = stringPreferencesKey("mode_stream_profiles")
        private val KEY_LAST_REMOTE_MODE_ID = stringPreferencesKey("last_remote_mode_id")
        private val KEY_LAST_CONTROL_INPUT_MODE = stringPreferencesKey("last_control_input_mode")
        private val KEY_GAMEPAD_SCALE = floatPreferencesKey("gamepad_scale")
        private val KEY_GAMEPAD_OPACITY = floatPreferencesKey("gamepad_opacity")
        private val KEY_GAMEPAD_HAPTICS = booleanPreferencesKey("gamepad_haptics_enabled")
        private val KEY_GAMEPAD_VIBRATION_INTENSITY = floatPreferencesKey("gamepad_vibration_intensity")
        private val KEY_GAMEPAD_STYLE = stringPreferencesKey("gamepad_style")
        private val KEY_GAMEPAD_LAYOUT_MODE = stringPreferencesKey("gamepad_layout_mode")
        private val KEY_GAMEPAD_TOUCHPAD_VIS = stringPreferencesKey("gamepad_touchpad_vis")
        private val KEY_GAMEPAD_SHOW_L3_R3 = booleanPreferencesKey("gamepad_show_l3_r3")
        private val KEY_GAMEPAD_GYRO_ENABLED = booleanPreferencesKey("gamepad_gyro_enabled")
        private val KEY_GAMEPAD_GYRO_SENSITIVITY = floatPreferencesKey("gamepad_gyro_sensitivity")
        private val KEY_GAMEPAD_GYRO_TARGET = stringPreferencesKey("gamepad_gyro_target")
        private val KEY_GAMEPAD_ANALOG_TRIGGERS = booleanPreferencesKey("gamepad_analog_triggers_enabled")
        private val KEY_GAMEPAD_DIGITAL_TRIGGER_BUTTONS = booleanPreferencesKey("gamepad_digital_trigger_buttons_enabled")
        private val KEY_GAMEPAD_REPORT_INTERVAL_MS = intPreferencesKey("gamepad_report_interval_ms")
        private val KEY_GAMEPAD_FREE_STICKS = booleanPreferencesKey("gamepad_free_sticks_enabled")
        private val KEY_GAMEPAD_ABXY_HOLD_LOCK = booleanPreferencesKey("gamepad_abxy_hold_lock_enabled")
        private val KEY_GAMEPAD_STICK_CLICK_L3R3 = booleanPreferencesKey("gamepad_stick_click_l3r3_enabled")
        private val KEY_GAMEPAD_DSU_SERVER = booleanPreferencesKey("gamepad_dsu_server_enabled")
        private val KEY_GAMEPAD_HID_PROFILE = stringPreferencesKey("gamepad_hid_profile")
        private val KEY_GAMEPAD_BUTTON_BOX_COUNT = intPreferencesKey("gamepad_button_box_count")
        private val KEY_GAMEPAD_BUTTON_BOX_LABELS = stringPreferencesKey("gamepad_button_box_labels")
        private val KEY_GAMEPAD_SHOW_READOUTS = booleanPreferencesKey("gamepad_show_readouts")
        private val KEY_GAMEPAD_CONTROL_OFFSETS = stringPreferencesKey("gamepad_control_offsets")
        private val KEY_GAMEPAD_MACROS = stringPreferencesKey("gamepad_macros")
        private val KEY_MEDIA_MACROS = stringPreferencesKey("media_macros")
        private val KEY_PINNED_REMOTE_APPS = stringPreferencesKey("pinned_remote_apps")
        private val KEY_SHOW_KEYBOARD_MODIFIERS = booleanPreferencesKey("show_keyboard_modifiers")
        private val KEY_VOLUME_KEY_CLICK_MODE = stringPreferencesKey("volume_key_click_mode")
        private val KEY_TRACKPAD_ACCEL_CURVE = stringPreferencesKey("trackpad_accel_curve")
        private val KEY_CUSTOM_STREAM_PRESETS = stringPreferencesKey("custom_stream_presets")
        private val KEY_SYNCED_WATCH_SHORTCUTS = stringPreferencesKey("synced_watch_shortcuts")
        private val KEY_WEAR_SHOW_CLOCK = booleanPreferencesKey("wear_show_clock_header")
        private val KEY_LAST_LINK_TRANSPORT_ID = stringPreferencesKey("last_link_transport_id")
        private val KEY_AUTO_CONNECT_LINK_PEER = booleanPreferencesKey("auto_connect_link_peer")
        private val KEY_LINK_HOST_SERVER_ENABLED = booleanPreferencesKey("link_host_server_enabled")
        private val KEY_LAST_LINKED_PEER_KEY = stringPreferencesKey("last_linked_peer_key")
        private val KEY_PINNED_HEADER_DEVICE_KEY = stringPreferencesKey("pinned_header_device_key")
        private val KEY_SAVED_DEVICE_PROFILES = stringPreferencesKey("saved_device_profiles")
        private val KEY_WATCH_QUICK_CARD_COUNT = intPreferencesKey("watch_quick_card_count")
        private val KEY_WATCH_QUICK_SHORTCUTS = stringPreferencesKey("watch_quick_shortcuts")
        private val KEY_CUSTOM_DOCK_MODES = stringPreferencesKey("custom_dock_modes")
        private val KEY_GLOBALLY_HIDDEN_MODE_IDS = stringPreferencesKey("globally_hidden_mode_ids")
        private val KEY_ALLOW_REMOTE_ADB_SHELL = booleanPreferencesKey("allow_remote_adb_shell")
        private val KEY_ALLOW_DESTRUCTIVE_LINK_OPS = booleanPreferencesKey("allow_destructive_link_ops")
        private val KEY_TAILNET_ROUTING_PREF = stringPreferencesKey("tailnet_routing_pref")
        private val KEY_MOONLIGHT_ROUTING_PREF = stringPreferencesKey("moonlight_routing_pref")
        private val KEY_EMBEDDED_TAILNET_CONFIG = stringPreferencesKey("embedded_tailnet_config")
        private val KEY_MOONLIGHT_VPLUS_CONFIG = stringPreferencesKey("moonlight_vplus_config")
        private val KEY_VNC_ROUTING_PREF = stringPreferencesKey("vnc_routing_pref")
        private val KEY_VNC_CONFIG = stringPreferencesKey("vnc_config")
        private val KEY_FREERDP_ROUTING_PREF = stringPreferencesKey("freerdp_routing_pref")
        private val KEY_FREERDP_CONFIG = stringPreferencesKey("freerdp_config")
        private val KEY_WIREGUARD_ROUTING_PREF = stringPreferencesKey("wireguard_routing_pref")
        private val KEY_WIREGUARD_CONFIG = stringPreferencesKey("wireguard_config")
        private val KEY_SYNCTHING_ROUTING_PREF = stringPreferencesKey("syncthing_routing_pref")
        private val KEY_SYNCTHING_CONFIG = stringPreferencesKey("syncthing_config")
        private val KEY_SELF_HOSTED_ALT_IPS = stringPreferencesKey("self_hosted_alt_ips")
        private val KEY_REMOTE_TOOLS_CONFIG = stringPreferencesKey("remote_tools_config")
        private val KEY_EXTRA_REMOTE_CONFIG = stringPreferencesKey("extra_remote_config")
        private val KEY_BATTERY_POWER_MODE = stringPreferencesKey("battery_power_mode")
        private val KEY_PAUSE_POLLING_IN_BG = booleanPreferencesKey("pause_polling_in_background")
        private val KEY_STREAM_DECK_MODE_SCOPE = stringPreferencesKey("stream_deck_mode_scope")
        private val KEY_CONTROL_DECK_TRANSPORT_SCOPE = stringPreferencesKey("control_deck_transport_scope")
        private val KEY_INCLUDE_TERMUX_MODES_IN_SWITCH = booleanPreferencesKey("include_termux_modes_in_switch")
        private val KEY_TERMUX_DECK_MODE_SCOPE = stringPreferencesKey("termux_deck_mode_scope")
        private val KEY_SELECTED_TERMINAL_MODE_ID = stringPreferencesKey("selected_terminal_mode_id")
        private val KEY_SHOW_STREAM_DECK = booleanPreferencesKey("show_stream_deck")
        private val KEY_SHOW_CONTROL_DECK = booleanPreferencesKey("show_control_deck")
        private val KEY_SHOW_LINK_DECK = booleanPreferencesKey("show_link_deck")
        private val KEY_SHOW_TERMINAL_DECK = booleanPreferencesKey("show_terminal_deck")
        private val KEY_DOCK_DECK_ORDER = stringPreferencesKey("dock_deck_order")
        private val KEY_DECK_HERO_BANNER_STYLE = stringPreferencesKey("deck_hero_banner_style")
        private val KEY_SHARE_TELEMETRY_WITH_PEERS = booleanPreferencesKey("share_telemetry_with_peers")
        private val KEY_BACKGROUND_TELEMETRY_ENABLED = booleanPreferencesKey("background_telemetry_enabled")
        private val KEY_REVOKED_TELEMETRY_PEERS = stringPreferencesKey("revoked_telemetry_peers")
        private val KEY_CACHED_PEER_TELEMETRY = stringPreferencesKey("cached_peer_telemetry")
        private val KEY_AUTOMATION_ROUTINES = stringPreferencesKey("automation_routines_v1")

        private fun encodeTailnetConfig(cfg: EmbeddedTailnetConfig): String = JSONObject().apply {
            put("controlUrl", cfg.controlUrl)
            put("hostname", cfg.hostname)
            put("authKey", cfg.authKey)
            put("upstreamProxyAddress", cfg.upstreamProxyAddress)
            put("useBuiltInBrowserForTailnet", cfg.useBuiltInBrowserForTailnet)
            put("acceptDns", cfg.acceptDns)
            put("acceptRoutes", cfg.acceptRoutes)
            put("exitNode", cfg.exitNode)
            put("advertiseRoutes", cfg.advertiseRoutes)
            put("bypassLocalLan", cfg.bypassLocalLan)
            put("mtu", cfg.mtu)
        }.toString()

        private fun decodeTailnetConfig(raw: String): EmbeddedTailnetConfig {
            if (raw.isBlank()) return EmbeddedTailnetConfig()
            return runCatching {
                val o = JSONObject(raw)
                EmbeddedTailnetConfig(
                    controlUrl = o.optString("controlUrl", EmbeddedTailnetConfig.DEFAULT_CONTROL_URL)
                        .ifBlank { EmbeddedTailnetConfig.DEFAULT_CONTROL_URL },
                    hostname = o.optString("hostname", "docklink-android").ifBlank { "docklink-android" },
                    authKey = o.optString("authKey", ""),
                    upstreamProxyAddress = o.optString("upstreamProxyAddress", "127.0.0.1:1055"),
                    useBuiltInBrowserForTailnet = o.optBoolean("useBuiltInBrowserForTailnet", true),
                    acceptDns = o.optBoolean("acceptDns", true),
                    acceptRoutes = o.optBoolean("acceptRoutes", true),
                    exitNode = o.optString("exitNode", ""),
                    advertiseRoutes = o.optString("advertiseRoutes", ""),
                    bypassLocalLan = o.optBoolean("bypassLocalLan", true),
                    mtu = o.optInt("mtu", 1280).coerceIn(1100, 1500)
                )
            }.getOrDefault(EmbeddedTailnetConfig())
        }

        private fun encodeMoonlightVPlusConfig(cfg: MoonlightVPlusConfig): String = JSONObject().apply {
            put("backgroundPlay", cfg.backgroundPlay)
            put("adaptiveBitrate", cfg.adaptiveBitrate)
            put("adaptiveFloorMbps", cfg.adaptiveFloorMbps.toDouble())
            put("adaptiveCeilingMbps", cfg.adaptiveCeilingMbps.toDouble())
            put("framePacing", cfg.framePacing.id)
            put("preferredCodec", cfg.preferredCodec.id)
            put("chroma444", cfg.chroma444)
            put("hdrEnabled", cfg.hdrEnabled)
            put("virtualDisplayOnHost", cfg.virtualDisplayOnHost)
            put("audioChannels", cfg.audioChannels.id)
            put("audioBitrate", cfg.audioBitrate.id)
            put("audioLatency", cfg.audioLatency.id)
            put("muteClientAudio", cfg.muteClientAudio)
            put("micPassthrough", cfg.micPassthrough)
            put("playAudioOnHost", cfg.playAudioOnHost)
            put("touchMode", cfg.touchMode.id)
            put("controllerSpoof", cfg.controllerSpoof.id)
            put("brightnessSyncMode", cfg.brightnessSyncMode.id)
            put("syncedBrightnessPct", cfg.syncedBrightnessPct)
            put("wolEnabled", cfg.wolEnabled)
            put("tailnetHost", cfg.tailnetHost)
            put("wireguardHost", cfg.wireguardHost)
            put("hostRoute", cfg.hostRoute.id)
            put("showStatsOverlay", cfg.showStatsOverlay)
            put("rumbleEnabled", cfg.rumbleEnabled)
            put("gyroAimEnabled", cfg.gyroAimEnabled)
            put("selectedAppId", cfg.selectedAppId)
            put("selectedAppTitle", cfg.selectedAppTitle)
            put("activeHostId", cfg.activeHostId)
            put("lowLatencyDecode", cfg.lowLatencyDecode)
            put("unlockFps", cfg.unlockFps)
            put("fullColorRange", cfg.fullColorRange)
            put("sopsEnabled", cfg.sopsEnabled)
            put("clipboardSync", cfg.clipboardSync)
            put("quitOnDisconnect", cfg.quitOnDisconnect)
            put("swapFaceButtons", cfg.swapFaceButtons)
            put("invertScroll", cfg.invertScroll)
            put("stickDeadzonePct", cfg.stickDeadzonePct)
            put("volumeKeysRemote", cfg.volumeKeysRemote)
            put("hostMacAddress", cfg.hostMacAddress)
            put("videoStretchMode", cfg.videoStretchMode.id)
            put("backButtonAction", cfg.backButtonAction.id)
            put("steamAppId", cfg.steamAppId)
            put("steamAutoLaunchAppId", cfg.steamAutoLaunchAppId)
            put("savedSteamGames", com.example.core.steam.SteamGameShortcut.encodeList(cfg.savedSteamGames))
            put(
                "savedHosts",
                org.json.JSONArray().apply {
                    cfg.savedHosts.forEach { host ->
                        put(
                            JSONObject().apply {
                                put("id", host.id)
                                put("name", host.name)
                                put("lanHost", host.lanHost)
                                put("tailnetHost", host.tailnetHost)
                                put("wireguardHost", host.wireguardHost)
                                put("isPaired", host.isPaired)
                                put("macAddress", host.macAddress)
                                put("uniqueId", host.uniqueId)
                                put("hostName", host.hostName)
                                put("externalHost", host.externalHost)
                                put("ipv6Host", host.ipv6Host)
                            }
                        )
                    }
                }
            )
        }.toString()

        private fun decodeMoonlightVPlusConfig(raw: String): MoonlightVPlusConfig {
            if (raw.isBlank()) return MoonlightVPlusConfig()
            return runCatching {
                val o = JSONObject(raw)
                val hostsArr = o.optJSONArray("savedHosts")
                val parsedHosts = buildList {
                    if (hostsArr != null) {
                        for (i in 0 until hostsArr.length()) {
                            val h = hostsArr.optJSONObject(i) ?: continue
                            val id = h.optString("id", "").trim()
                            if (id.isNotBlank()) {
                                add(
                                    com.example.core.moonlight.SunshineHostProfile(
                                        id = id,
                                        name = h.optString("name", ""),
                                        lanHost = h.optString("lanHost", ""),
                                        tailnetHost = h.optString("tailnetHost", ""),
                                        wireguardHost = h.optString("wireguardHost", ""),
                                        isPaired = h.optBoolean("isPaired", false),
                                        macAddress = h.optString("macAddress", ""),
                                        uniqueId = h.optString("uniqueId", ""),
                                        hostName = h.optString("hostName", ""),
                                        externalHost = h.optString("externalHost", ""),
                                        ipv6Host = h.optString("ipv6Host", "")
                                    )
                                )
                            }
                        }
                    }
                }
                MoonlightVPlusConfig(
                    backgroundPlay = o.optBoolean("backgroundPlay", true),
                    adaptiveBitrate = o.optBoolean("adaptiveBitrate", true),
                    adaptiveFloorMbps = o.optDouble("adaptiveFloorMbps", 4.0).toFloat().coerceIn(1f, 100f),
                    adaptiveCeilingMbps = o.optDouble("adaptiveCeilingMbps", 50.0).toFloat().coerceIn(4f, 150f),
                    framePacing = MoonlightFramePacingMode.fromId(o.optString("framePacing")),
                    preferredCodec = MoonlightPreferredCodec.fromId(o.optString("preferredCodec")),
                    chroma444 = o.optBoolean("chroma444", false),
                    hdrEnabled = o.optBoolean("hdrEnabled", false),
                    virtualDisplayOnHost = o.optBoolean("virtualDisplayOnHost", true),
                    audioChannels = MoonlightAudioChannels.fromId(o.optString("audioChannels")),
                    audioBitrate = MoonlightAudioBitrate.fromId(o.optString("audioBitrate")),
                    audioLatency = MoonlightAudioLatency.fromId(o.optString("audioLatency")),
                    muteClientAudio = o.optBoolean("muteClientAudio", false),
                    micPassthrough = o.optBoolean("micPassthrough", false),
                    playAudioOnHost = o.optBoolean("playAudioOnHost", false),
                    touchMode = MoonlightTouchMode.fromId(o.optString("touchMode")),
                    controllerSpoof = MoonlightControllerSpoof.fromId(o.optString("controllerSpoof")),
                    brightnessSyncMode = MoonlightBrightnessSyncMode.fromId(o.optString("brightnessSyncMode")),
                    syncedBrightnessPct = o.optInt("syncedBrightnessPct", 70).coerceIn(1, 100),
                    wolEnabled = o.optBoolean("wolEnabled", false),
                    tailnetHost = o.optString("tailnetHost", ""),
                    wireguardHost = o.optString("wireguardHost", ""),
                    hostRoute = MoonlightHostRoute.fromId(o.optString("hostRoute")),
                    showStatsOverlay = o.optBoolean("showStatsOverlay", true),
                    rumbleEnabled = o.optBoolean("rumbleEnabled", true),
                    gyroAimEnabled = o.optBoolean("gyroAimEnabled", false),
                    selectedAppId = o.optInt("selectedAppId", 0),
                    selectedAppTitle = o.optString("selectedAppTitle", "Desktop").ifBlank { "Desktop" },
                    savedHosts = parsedHosts,
                    activeHostId = o.optString("activeHostId", ""),
                    lowLatencyDecode = o.optBoolean("lowLatencyDecode", true),
                    unlockFps = o.optBoolean("unlockFps", false),
                    fullColorRange = o.optBoolean("fullColorRange", false),
                    sopsEnabled = o.optBoolean("sopsEnabled", true),
                    clipboardSync = o.optBoolean("clipboardSync", true),
                    quitOnDisconnect = o.optBoolean("quitOnDisconnect", false),
                    swapFaceButtons = o.optBoolean("swapFaceButtons", false),
                    invertScroll = o.optBoolean("invertScroll", false),
                    stickDeadzonePct = o.optInt("stickDeadzonePct", 5).coerceIn(0, 30),
                    volumeKeysRemote = o.optBoolean("volumeKeysRemote", false),
                    hostMacAddress = o.optString("hostMacAddress", ""),
                    videoStretchMode = com.example.core.moonlight.MoonlightVideoStretchMode.fromId(
                        o.optString("videoStretchMode")
                    ),
                    backButtonAction = com.example.core.moonlight.MoonlightBackButtonAction.fromId(
                        o.optString("backButtonAction")
                    ),
                    steamAppId = o.optString("steamAppId", "").filter { it.isDigit() },
                    steamAutoLaunchAppId = o.optBoolean("steamAutoLaunchAppId", false),
                    savedSteamGames = com.example.core.steam.SteamGameShortcut.decodeList(o.optJSONArray("savedSteamGames"))
                )
            }.getOrDefault(MoonlightVPlusConfig())
        }

        private fun encodeVncConfig(cfg: com.example.core.vnc.VncConfig): String = JSONObject().apply {
            put("hostRoute", cfg.hostRoute.id)
            put("lanHost", cfg.lanHost)
            put("tailnetHost", cfg.tailnetHost)
            put("wireguardHost", cfg.wireguardHost)
            put("port", cfg.port)
            put("username", cfg.username)
            put("password", cfg.password)
            put("preferredAppPackage", cfg.preferredAppPackage)
            put("encoding", cfg.encoding.id)
            put("colorDepth", cfg.colorDepth.id)
            put("scaleMode", cfg.scaleMode.id)
            put("inputMode", cfg.inputMode.id)
            put("compressionLevel", cfg.compressionLevel)
            put("jpegQuality", cfg.jpegQuality)
            put("viewOnly", cfg.viewOnly)
            put("sharedSession", cfg.sharedSession)
            put("clipboardSync", cfg.clipboardSync)
            put("useTls", cfg.useTls)
            put("showRemoteCursor", cfg.showRemoteCursor)
            put("ignoreBell", cfg.ignoreBell)
            put("keepScreenAwake", cfg.keepScreenAwake)
            put("autoReconnect", cfg.autoReconnect)
            put("lowLatencyNoDelay", cfg.lowLatencyNoDelay)
        }.toString()

        private fun decodeVncConfig(raw: String): com.example.core.vnc.VncConfig {
            if (raw.isBlank()) return com.example.core.vnc.VncConfig()
            return runCatching {
                val o = JSONObject(raw)
                com.example.core.vnc.VncConfig(
                    hostRoute = com.example.core.vnc.VncHostRoute.fromId(o.optString("hostRoute")),
                    lanHost = o.optString("lanHost", ""),
                    tailnetHost = o.optString("tailnetHost", ""),
                    wireguardHost = o.optString("wireguardHost", ""),
                    port = o.optInt("port", 5900).coerceIn(1, 65535),
                    username = o.optString("username", ""),
                    password = o.optString("password", ""),
                    preferredAppPackage = o.optString("preferredAppPackage", ""),
                    encoding = com.example.core.vnc.VncEncoding.fromId(o.optString("encoding")),
                    colorDepth = com.example.core.vnc.VncColorDepth.fromId(o.optString("colorDepth")),
                    scaleMode = com.example.core.vnc.VncScaleMode.fromId(o.optString("scaleMode")),
                    inputMode = com.example.core.vnc.VncInputMode.fromId(o.optString("inputMode")),
                    compressionLevel = o.optInt("compressionLevel", 6).coerceIn(0, 9),
                    jpegQuality = o.optInt("jpegQuality", 6).coerceIn(0, 9),
                    viewOnly = o.optBoolean("viewOnly", false),
                    sharedSession = o.optBoolean("sharedSession", true),
                    clipboardSync = o.optBoolean("clipboardSync", true),
                    useTls = o.optBoolean("useTls", false),
                    showRemoteCursor = o.optBoolean("showRemoteCursor", true),
                    ignoreBell = o.optBoolean("ignoreBell", false),
                    keepScreenAwake = o.optBoolean("keepScreenAwake", true),
                    autoReconnect = o.optBoolean("autoReconnect", true),
                    lowLatencyNoDelay = o.optBoolean("lowLatencyNoDelay", true)
                )
            }.getOrDefault(com.example.core.vnc.VncConfig())
        }

        private fun encodeFreeRdpConfig(cfg: com.example.core.rdp.FreeRdpConfig): String = JSONObject().apply {
            put("hostRoute", cfg.hostRoute.id)
            put("lanHost", cfg.lanHost)
            put("tailnetHost", cfg.tailnetHost)
            put("wireguardHost", cfg.wireguardHost)
            put("port", cfg.port)
            put("username", cfg.username)
            put("domain", cfg.domain)
            put("password", cfg.password)
            put("securityMode", cfg.securityMode.id)
            put("colorDepth", cfg.colorDepth.id)
            put("audioMode", cfg.audioMode.id)
            put("gfxRemoteFx", cfg.gfxRemoteFx)
            put("dynamicResize", cfg.dynamicResize)
            put("clipboardSync", cfg.clipboardSync)
            put("driveRedirect", cfg.driveRedirect)
            put("micRedirect", cfg.micRedirect)
            put("multiMonitor", cfg.multiMonitor)
            put("ignoreCertErrors", cfg.ignoreCertErrors)
            put("fontSmoothing", cfg.fontSmoothing)
            put("compression", cfg.compression)
            put("keepAliveSec", cfg.keepAliveSec)
        }.toString()

        private fun decodeFreeRdpConfig(raw: String): com.example.core.rdp.FreeRdpConfig {
            if (raw.isBlank()) return com.example.core.rdp.FreeRdpConfig()
            return runCatching {
                val o = JSONObject(raw)
                com.example.core.rdp.FreeRdpConfig(
                    hostRoute = com.example.core.rdp.RdpHostRoute.fromId(o.optString("hostRoute")),
                    lanHost = o.optString("lanHost", ""),
                    tailnetHost = o.optString("tailnetHost", ""),
                    wireguardHost = o.optString("wireguardHost", ""),
                    port = o.optInt("port", 3389).coerceIn(1, 65535),
                    username = o.optString("username", ""),
                    domain = o.optString("domain", ""),
                    password = o.optString("password", ""),
                    securityMode = com.example.core.rdp.RdpSecurityMode.fromId(o.optString("securityMode")),
                    colorDepth = com.example.core.rdp.RdpColorDepth.fromId(o.optString("colorDepth")),
                    audioMode = com.example.core.rdp.RdpAudioMode.fromId(o.optString("audioMode")),
                    gfxRemoteFx = o.optBoolean("gfxRemoteFx", true),
                    dynamicResize = o.optBoolean("dynamicResize", true),
                    clipboardSync = o.optBoolean("clipboardSync", true),
                    driveRedirect = o.optBoolean("driveRedirect", false),
                    micRedirect = o.optBoolean("micRedirect", false),
                    multiMonitor = o.optBoolean("multiMonitor", false),
                    ignoreCertErrors = o.optBoolean("ignoreCertErrors", true),
                    fontSmoothing = o.optBoolean("fontSmoothing", true),
                    compression = o.optBoolean("compression", true),
                    keepAliveSec = o.optInt("keepAliveSec", 30).coerceIn(0, 120)
                )
            }.getOrDefault(com.example.core.rdp.FreeRdpConfig())
        }

        private fun encodeWireGuardConfig(cfg: com.example.core.wireguard.EmbeddedWireGuardConfig): String = JSONObject().apply {
            put("endpoint", cfg.endpoint)
            put("peerPublicKey", cfg.peerPublicKey)
            put("privateKey", cfg.privateKey)
            put("presharedKey", cfg.presharedKey)
            put("tunnelIp", cfg.tunnelIp)
            put("peerIp", cfg.peerIp)
            put("allowedIps", cfg.allowedIps)
            put("dnsServers", cfg.dnsServers)
            put("persistentKeepaliveSec", cfg.persistentKeepaliveSec)
            put("mtu", cfg.mtu)
            put("upstreamProxyAddress", cfg.upstreamProxyAddress)
            put("bypassLocalLan", cfg.bypassLocalLan)
            put("useBuiltInBrowserForWg", cfg.useBuiltInBrowserForWg)
        }.toString()

        private fun decodeWireGuardConfig(raw: String): com.example.core.wireguard.EmbeddedWireGuardConfig {
            if (raw.isBlank()) return com.example.core.wireguard.EmbeddedWireGuardConfig()
            return runCatching {
                val o = JSONObject(raw)
                com.example.core.wireguard.EmbeddedWireGuardConfig(
                    endpoint = o.optString("endpoint", ""),
                    peerPublicKey = o.optString("peerPublicKey", ""),
                    privateKey = o.optString("privateKey", ""),
                    presharedKey = o.optString("presharedKey", ""),
                    tunnelIp = o.optString("tunnelIp", "10.8.0.2").ifBlank { "10.8.0.2" },
                    peerIp = o.optString("peerIp", ""),
                    allowedIps = o.optString("allowedIps", "10.8.0.0/24").ifBlank { "10.8.0.0/24" },
                    dnsServers = o.optString("dnsServers", "1.1.1.1"),
                    persistentKeepaliveSec = o.optInt("persistentKeepaliveSec", 25).coerceIn(0, 120),
                    mtu = o.optInt("mtu", 1420).coerceIn(1100, 1500),
                    upstreamProxyAddress = o.optString("upstreamProxyAddress", "127.0.0.1:1080"),
                    bypassLocalLan = o.optBoolean("bypassLocalLan", true),
                    useBuiltInBrowserForWg = o.optBoolean("useBuiltInBrowserForWg", true)
                )
            }.getOrDefault(com.example.core.wireguard.EmbeddedWireGuardConfig())
        }

        private fun encodeSyncthingConfig(cfg: com.example.core.syncthing.SyncthingConfig): String = JSONObject().apply {
            put("route", cfg.route.id)
            put("lanHost", cfg.lanHost)
            put("tailnetHost", cfg.tailnetHost)
            put("wireguardHost", cfg.wireguardHost)
            put("port", cfg.port)
            put("useHttps", cfg.useHttps)
            put("apiKey", cfg.apiKey)
            put("preferredAppPackage", cfg.preferredAppPackage)
        }.toString()

        private fun decodeSyncthingConfig(raw: String): com.example.core.syncthing.SyncthingConfig {
            if (raw.isBlank()) return com.example.core.syncthing.SyncthingConfig()
            return runCatching {
                val o = JSONObject(raw)
                com.example.core.syncthing.SyncthingConfig(
                    route = com.example.core.syncthing.SyncthingRoute.fromId(o.optString("route")),
                    lanHost = o.optString("lanHost", ""),
                    tailnetHost = o.optString("tailnetHost", ""),
                    wireguardHost = o.optString("wireguardHost", ""),
                    port = o.optInt("port", 8384).coerceIn(1, 65535),
                    useHttps = o.optBoolean("useHttps", false),
                    apiKey = o.optString("apiKey", ""),
                    preferredAppPackage = o.optString("preferredAppPackage", "")
                )
            }.getOrDefault(com.example.core.syncthing.SyncthingConfig())
        }

        private fun encodeSelfHostedAltIps(cfg: com.example.core.integrations.SelfHostedAltIpsConfig): String = JSONObject().apply {
            put("lanIp", cfg.lanIp)
            put("tailnetIp", cfg.tailnetIp)
            put("wireguardIp", cfg.wireguardIp)
            put("route", cfg.route.id)
        }.toString()

        private fun decodeSelfHostedAltIps(raw: String): com.example.core.integrations.SelfHostedAltIpsConfig {
            if (raw.isBlank()) return com.example.core.integrations.SelfHostedAltIpsConfig()
            return runCatching {
                val o = JSONObject(raw)
                com.example.core.integrations.SelfHostedAltIpsConfig(
                    lanIp = o.optString("lanIp", ""),
                    tailnetIp = o.optString("tailnetIp", ""),
                    wireguardIp = o.optString("wireguardIp", ""),
                    route = com.example.core.integrations.SelfHostedRoute.fromId(o.optString("route"))
                )
            }.getOrDefault(com.example.core.integrations.SelfHostedAltIpsConfig())
        }

        private fun encodeRemoteToolsConfig(cfg: com.example.core.remotetools.RemoteToolsConfig): String = JSONObject().apply {
            put("protocol", cfg.protocol.id)
            put("route", cfg.route.id)
            put("lanHost", cfg.lanHost)
            put("tailnetHost", cfg.tailnetHost)
            put("wireguardHost", cfg.wireguardHost)
            put("port", cfg.port)
            put("username", cfg.username)
            put("password", cfg.password)
            put("remotePath", cfg.remotePath)
            put("useHttpsForWebDav", cfg.useHttpsForWebDav)
        }.toString()

        private fun decodeRemoteToolsConfig(raw: String): com.example.core.remotetools.RemoteToolsConfig {
            if (raw.isBlank()) return com.example.core.remotetools.RemoteToolsConfig()
            return runCatching {
                val o = JSONObject(raw)
                com.example.core.remotetools.RemoteToolsConfig(
                    protocol = com.example.core.remotetools.RemoteToolProtocol.fromId(o.optString("protocol")),
                    route = com.example.core.remotetools.RemoteToolRoute.fromId(o.optString("route")),
                    lanHost = o.optString("lanHost", ""),
                    tailnetHost = o.optString("tailnetHost", ""),
                    wireguardHost = o.optString("wireguardHost", ""),
                    port = o.optInt("port", 22).coerceIn(1, 65535),
                    username = o.optString("username", ""),
                    password = o.optString("password", ""),
                    remotePath = o.optString("remotePath", "/").ifBlank { "/" },
                    useHttpsForWebDav = o.optBoolean("useHttpsForWebDav", false)
                )
            }.getOrDefault(com.example.core.remotetools.RemoteToolsConfig())
        }

        private fun encodeExtraRemoteConfig(cfg: com.example.core.remotedesktop.ExtraRemoteConfig): String = JSONObject().apply {
            put("protocol", cfg.protocol.id)
            put("routingPreference", cfg.routingPreference.id)
            put("route", cfg.route.id)
            put("lanHost", cfg.lanHost)
            put("tailnetHost", cfg.tailnetHost)
            put("wireguardHost", cfg.wireguardHost)
            put("rustdeskId", cfg.rustdeskId)
            put("rustdeskPassword", cfg.rustdeskPassword)
            put("rustdeskRelayHost", cfg.rustdeskRelayHost)
            put("rustdeskPort", cfg.rustdeskPort)
            put("rustdeskWebUrl", cfg.rustdeskWebUrl)
            put("xpraPort", cfg.xpraPort)
            put("xpraUseHttps", cfg.xpraUseHttps)
            put("xpraDisplay", cfg.xpraDisplay)
            put("xpraSound", cfg.xpraSound)
            put("xpraClipboard", cfg.xpraClipboard)
            put("selkiesPort", cfg.selkiesPort)
            put("selkiesUseHttps", cfg.selkiesUseHttps)
            put("selkiesPath", cfg.selkiesPath)
            put("nomachinePort", cfg.nomachinePort)
            put("nomachineWebPort", cfg.nomachineWebPort)
            put("deskflowPort", cfg.deskflowPort)
            put("deskflowScreenName", cfg.deskflowScreenName)
            put("deskflowUseTls", cfg.deskflowUseTls)
            put("steamPort", cfg.steamPort)
            put("steamAppId", cfg.steamAppId)
            put("steamQuality", cfg.steamQuality.id)
            put("steamHevc", cfg.steamHevc)
            put("steamHardwareDecode", cfg.steamHardwareDecode)
            put("steamLowLatencyNetwork", cfg.steamLowLatencyNetwork)
            put("steamPerformanceOverlay", cfg.steamPerformanceOverlay)
            put("steamMatchDisplayResolution", cfg.steamMatchDisplayResolution)
            put("steamStartDesktop", cfg.steamStartDesktop)
            put("steamHostAudio", cfg.steamHostAudio)
            put("steamAudioChannels", cfg.steamAudioChannels.id)
            put("steamMicPassthrough", cfg.steamMicPassthrough)
            put("steamTouchControls", cfg.steamTouchControls)
            put("chromeRemoteRouting", cfg.chromeRemoteRouting.id)
            put("chromeRemoteWebUrl", cfg.chromeRemoteWebUrl)
            put("chromeRemotePin", cfg.chromeRemotePin)
            put("chromeRemoteClipboardSync", cfg.chromeRemoteClipboardSync)
            put("chromeRemoteFullScreen", cfg.chromeRemoteFullScreen)
            put("chromeRemoteAudio", cfg.chromeRemoteAudio)
            put("disabledProtocols", org.json.JSONArray(cfg.disabledProtocols.toList()))
            put("hiddenProtocols", org.json.JSONArray(cfg.hiddenProtocols.toList()))
        }.toString()

        private fun decodeExtraRemoteConfig(raw: String): com.example.core.remotedesktop.ExtraRemoteConfig {
            if (raw.isBlank()) return com.example.core.remotedesktop.ExtraRemoteConfig()
            return runCatching {
                val o = JSONObject(raw)
                val disabledSet = if (o.has("disabledProtocols")) {
                    val disabledArr = o.optJSONArray("disabledProtocols")
                    buildSet {
                        if (disabledArr != null) {
                            for (i in 0 until disabledArr.length()) {
                                disabledArr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { add(it) }
                            }
                        }
                    }
                } else {
                    com.example.core.remotedesktop.ExtraRemoteConfig.DEFAULT_DISABLED_PROTOCOLS
                }
                val hiddenArr = o.optJSONArray("hiddenProtocols")
                val hiddenSet = buildSet {
                    if (hiddenArr != null) {
                        for (i in 0 until hiddenArr.length()) {
                            hiddenArr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { add(it) }
                        }
                    }
                }
                com.example.core.remotedesktop.ExtraRemoteConfig(
                    protocol = com.example.core.remotedesktop.ExtraRemoteProtocol.fromId(o.optString("protocol")),
                    routingPreference = com.example.core.modules.ClientRoutingPreference.fromId(o.optString("routingPreference")),
                    route = com.example.core.remotedesktop.ExtraRemoteRoute.fromId(o.optString("route")),
                    lanHost = o.optString("lanHost", ""),
                    tailnetHost = o.optString("tailnetHost", ""),
                    wireguardHost = o.optString("wireguardHost", ""),
                    rustdeskId = o.optString("rustdeskId", ""),
                    rustdeskPassword = o.optString("rustdeskPassword", ""),
                    rustdeskRelayHost = o.optString("rustdeskRelayHost", ""),
                    rustdeskPort = o.optInt("rustdeskPort", 21118).coerceIn(1, 65535),
                    rustdeskWebUrl = o.optString("rustdeskWebUrl", "https://web.rustdesk.com").ifBlank { "https://web.rustdesk.com" },
                    xpraPort = o.optInt("xpraPort", 14500).coerceIn(1, 65535),
                    xpraUseHttps = o.optBoolean("xpraUseHttps", false),
                    xpraDisplay = o.optString("xpraDisplay", ":100"),
                    xpraSound = o.optBoolean("xpraSound", true),
                    xpraClipboard = o.optBoolean("xpraClipboard", true),
                    selkiesPort = o.optInt("selkiesPort", 8080).coerceIn(1, 65535),
                    selkiesUseHttps = o.optBoolean("selkiesUseHttps", false),
                    selkiesPath = o.optString("selkiesPath", "/").ifBlank { "/" },
                    nomachinePort = o.optInt("nomachinePort", 4000).coerceIn(1, 65535),
                    nomachineWebPort = o.optInt("nomachineWebPort", 4443).coerceIn(1, 65535),
                    deskflowPort = o.optInt("deskflowPort", 24800).coerceIn(1, 65535),
                    deskflowScreenName = o.optString("deskflowScreenName", "DockLink-Android").ifBlank { "DockLink-Android" },
                    deskflowUseTls = o.optBoolean("deskflowUseTls", false),
                    steamPort = o.optInt("steamPort", 27036).coerceIn(1, 65535),
                    steamAppId = o.optString("steamAppId", ""),
                    steamQuality = com.example.core.remotedesktop.SteamStreamQuality.fromId(o.optString("steamQuality")),
                    steamHevc = o.optBoolean("steamHevc", true),
                    steamHardwareDecode = o.optBoolean("steamHardwareDecode", true),
                    steamLowLatencyNetwork = o.optBoolean("steamLowLatencyNetwork", true),
                    steamPerformanceOverlay = o.optBoolean("steamPerformanceOverlay", false),
                    steamMatchDisplayResolution = o.optBoolean("steamMatchDisplayResolution", true),
                    steamStartDesktop = o.optBoolean("steamStartDesktop", false),
                    steamHostAudio = o.optBoolean("steamHostAudio", false),
                    steamAudioChannels = com.example.core.remotedesktop.SteamAudioChannels.fromId(o.optString("steamAudioChannels")),
                    steamMicPassthrough = o.optBoolean("steamMicPassthrough", false),
                    steamTouchControls = o.optBoolean("steamTouchControls", true),
                    chromeRemoteRouting = com.example.core.modules.ClientRoutingPreference.fromId(o.optString("chromeRemoteRouting")),
                    chromeRemoteWebUrl = o.optString("chromeRemoteWebUrl", "https://remotedesktop.google.com/access")
                        .ifBlank { "https://remotedesktop.google.com/access" },
                    chromeRemotePin = o.optString("chromeRemotePin", ""),
                    chromeRemoteClipboardSync = o.optBoolean("chromeRemoteClipboardSync", true),
                    chromeRemoteFullScreen = o.optBoolean("chromeRemoteFullScreen", true),
                    chromeRemoteAudio = o.optBoolean("chromeRemoteAudio", true),
                    disabledProtocols = disabledSet,
                    hiddenProtocols = hiddenSet
                )
            }.getOrDefault(com.example.core.remotedesktop.ExtraRemoteConfig())
        }

        private fun encodeButtonBoxLabels(map: Map<Int, String>): String {
            if (map.isEmpty()) return ""
            val obj = JSONObject()
            map.forEach { (k, v) -> obj.put(k.toString(), v) }
            return obj.toString()
        }

        private fun decodeButtonBoxLabels(raw: String): Map<Int, String> {
            if (raw.isBlank()) return emptyMap()
            return runCatching {
                val obj = JSONObject(raw)
                val out = LinkedHashMap<Int, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val keyStr = keys.next()
                    val idx = keyStr.toIntOrNull() ?: continue
                    val label = obj.optString(keyStr).trim().take(12)
                    if (idx in 1..128 && label.isNotBlank()) {
                        out[idx] = label
                    }
                }
                out
            }.getOrDefault(emptyMap())
        }
    }
}
