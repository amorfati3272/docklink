package com.example.data

import com.example.core.automation.AutomationRoutine
import com.example.core.automation.AutomationRoutineCodec
import com.example.core.hid.HidControllerProfile
import com.example.core.integrations.SelfHostedAltIpsConfig
import com.example.core.model.CustomDockMode
import com.example.core.model.DeviceStreamProfile
import com.example.core.model.DeviceStreamProfileCodec
import com.example.core.model.GamepadComboMacro
import com.example.core.model.MediaRemoteMacro
import com.example.core.model.PinnedRemoteApp
import com.example.core.model.ResolutionLabelStyle
import com.example.core.model.SavedDeviceProfile
import com.example.core.model.SavedDeviceProfileCodec
import com.example.core.power.PowerSubsystemOverrides
import org.json.JSONArray
import org.json.JSONObject

/**
 * Versioned JSON backup & restore codec for user profiles, Dock layouts, custom modes,
 * macros, pinned apps, and non-sensitive preferences. Sensitive credentials (PINs, SSH/VNC/RDP
 * passwords, Tailnet auth keys, WireGuard private keys) are intentionally redacted on export.
 */
object ProfileBackupCodec {
    const val SCHEMA_VERSION = 1

    data class RestoredPayload(
        val schemaVersion: Int,
        val exportedAtMs: Long,
        val savedDeviceProfiles: List<SavedDeviceProfile>,
        val deviceStreamProfiles: Map<String, DeviceStreamProfile>,
        val modeStreamProfiles: Map<String, DeviceStreamProfile>,
        val customDockModes: List<CustomDockMode>,
        val globallyHiddenModeIds: Set<String>,
        val customStreamPresets: List<StreamPreset>,
        val gamepadMacros: List<GamepadComboMacro>,
        val mediaMacros: List<MediaRemoteMacro>,
        val pinnedRemoteApps: List<PinnedRemoteApp>,
        val automationRoutines: List<AutomationRoutine>,
        val syncedWatchShortcuts: List<SyncedWatchShortcut>,
        val showStreamDeck: Boolean,
        val showControlDeck: Boolean,
        val showLinkDeck: Boolean,
        val showTerminalDeck: Boolean,
        val showAppsDeck: Boolean,
        val dockDeckOrder: List<DockDeckId>,
        val dockDeckLayoutStyle: DockDeckLayoutStyle,
        val dockExpandedDeckIds: Set<String>,
        val dockTileConfigs: Map<String, DockTileCustomConfig>,
        val freeformDockDecks: List<FreeformDockDeck>,
        val gridProfile: DockLayoutProfileConfig,
        val themeMode: AppThemeMode,
        val accentPreset: AppAccentPreset,
        val useDynamicColor: Boolean,
        val defaultResolutionTierId: String,
        val defaultMaxFps: Int,
        val defaultScrcpyPort: Int,
        val lowLatencyDecoder: Boolean,
        val keepScreenOn: Boolean,
        val autoRestoreDisplayOnEnd: Boolean,
        val autoRestoreOnReconnect: Boolean,
        val restoreOnIntentionalDisconnect: Boolean,
        val restoreOriginalPowerState: Boolean,
        val autoReconnectAdbOnLaunch: Boolean,
        val autoReconnectHidOnResume: Boolean,
        val resolutionLabelStyle: ResolutionLabelStyle,
        val sunshineHost: String,
        val sunshinePort: Int,
        val homeServerUrl: String,
        val selfHostedAltIps: SelfHostedAltIpsConfig,
        val gamepadScale: Float,
        val gamepadOpacity: Float,
        val gamepadHapticsEnabled: Boolean,
        val gamepadVibrationIntensity: Float,
        val gamepadStyle: GamepadStyle,
        val gamepadLayoutMode: GamepadLayoutMode,
        val gamepadTouchpadVisibility: GamepadTouchpadVisibility,
        val gamepadShowL3R3: Boolean,
        val gamepadGyroEnabled: Boolean,
        val gamepadGyroSensitivity: Float,
        val gamepadGyroTarget: GamepadGyroTarget,
        val gamepadAnalogTriggersEnabled: Boolean,
        val gamepadDigitalTriggerButtonsEnabled: Boolean,
        val gamepadReportIntervalMs: Int,
        val gamepadFreeSticksEnabled: Boolean,
        val gamepadAbxyHoldLockEnabled: Boolean,
        val gamepadStickClickL3R3Enabled: Boolean,
        val gamepadHidProfile: HidControllerProfile,
        val gamepadGeometryLayout: GamepadGeometryLayout,
        val trackpadSensitivity: Float,
        val airMouseSensitivity: Float,
        val naturalScroll: Boolean,
        val showTrackpadButtons: Boolean,
        val showKeyboardModifiers: Boolean,
        val powerSubsystemOverrides: PowerSubsystemOverrides = PowerSubsystemOverrides()
    )

    fun encode(settings: DockSettings, exportedAtMs: Long = System.currentTimeMillis()): String {
        val root = JSONObject()
            .put("schemaVersion", SCHEMA_VERSION)
            .put("exportedAtMs", exportedAtMs)
            .put("secretsRedacted", true)
            .put("savedDeviceProfiles", JSONArray(SavedDeviceProfileCodec.encodeList(settings.savedDeviceProfiles)))
            .put("deviceStreamProfiles", DeviceStreamProfileCodec.encodeMap(settings.deviceStreamProfiles))
            .put("modeStreamProfiles", DeviceStreamProfileCodec.encodeMap(settings.modeStreamProfiles))
            .put("customDockModes", CustomDockMode.serializeList(settings.customDockModes))
            .put("globallyHiddenModeIds", JSONArray(settings.globallyHiddenModeIds.toList()))
            .put("customStreamPresets", StreamPreset.serializeList(settings.customStreamPresets))
            .put("gamepadMacros", GamepadComboMacro.serializeList(settings.gamepadMacros))
            .put("mediaMacros", MediaRemoteMacro.serializeList(settings.mediaMacros))
            .put("pinnedRemoteApps", PinnedRemoteApp.serializeList(settings.pinnedRemoteApps))
            .put(
                "customAutomationRoutines",
                AutomationRoutineCodec.serializeCustomRoutines(
                    settings.automationRoutines.filterNot { it.isBuiltIn }
                )
            )
            .put("syncedWatchShortcuts", encodeWatchShortcuts(settings.syncedWatchShortcuts))
            .put("showStreamDeck", settings.showStreamDeck)
            .put("showControlDeck", settings.showControlDeck)
            .put("showLinkDeck", settings.showLinkDeck)
            .put("showTerminalDeck", settings.showTerminalDeck)
            .put("showAppsDeck", settings.showAppsDeck)
            .put("dockDeckOrder", DockDeckId.serializeOrder(settings.dockDeckOrder))
            .put("dockDeckLayoutStyle", settings.dockDeckLayoutStyle.id)
            .put("dockExpandedDeckIds", JSONArray(settings.dockExpandedDeckIds.toList()))
            .put("dockTileConfigs", DockTileCustomConfig.encodeMap(settings.dockTileConfigs))
            .put("freeformDockDecks", FreeformDockDeck.encodeList(settings.freeformDockDecks))
            .put("gridProfile", DockLayoutProfileConfig.encode(settings.gridProfile))
            .put("themeMode", settings.themeMode.id)
            .put("accentPreset", settings.accentPreset.id)
            .put("useDynamicColor", settings.useDynamicColor)
            .put("defaultResolutionTierId", settings.defaultResolutionTierId)
            .put("defaultMaxFps", settings.defaultMaxFps)
            .put("defaultScrcpyPort", settings.defaultScrcpyPort)
            .put("lowLatencyDecoder", settings.lowLatencyDecoder)
            .put("keepScreenOn", settings.keepScreenOn)
            .put("autoRestoreDisplayOnEnd", settings.autoRestoreDisplayOnEnd)
            .put("autoRestoreOnReconnect", settings.autoRestoreOnReconnect)
            .put("restoreOnIntentionalDisconnect", settings.restoreOnIntentionalDisconnect)
            .put("restoreOriginalPowerState", settings.restoreOriginalPowerState)
            .put("autoReconnectAdbOnLaunch", settings.autoReconnectAdbOnLaunch)
            .put("autoReconnectHidOnResume", settings.autoReconnectHidOnResume)
            .put("resolutionLabelStyle", settings.resolutionLabelStyle.id)
            .put("sunshineHost", settings.sunshineHost)
            .put("sunshinePort", settings.sunshinePort)
            .put("homeServerUrl", settings.homeServerUrl)
            .put("altLanIp", settings.selfHostedAltIps.lanIp)
            .put("altTailnetIp", settings.selfHostedAltIps.tailnetIp)
            .put("altWireguardIp", settings.selfHostedAltIps.wireguardIp)
            .put("gamepadScale", settings.gamepadScale.toDouble())
            .put("gamepadOpacity", settings.gamepadOpacity.toDouble())
            .put("gamepadHapticsEnabled", settings.gamepadHapticsEnabled)
            .put("gamepadVibrationIntensity", settings.gamepadVibrationIntensity.toDouble())
            .put("gamepadStyle", settings.gamepadStyle.id)
            .put("gamepadLayoutMode", settings.gamepadLayoutMode.id)
            .put("gamepadTouchpadVisibility", settings.gamepadTouchpadVisibility.id)
            .put("gamepadShowL3R3", settings.gamepadShowL3R3)
            .put("gamepadGyroEnabled", settings.gamepadGyroEnabled)
            .put("gamepadGyroSensitivity", settings.gamepadGyroSensitivity.toDouble())
            .put("gamepadGyroTarget", settings.gamepadGyroTarget.id)
            .put("gamepadAnalogTriggersEnabled", settings.gamepadAnalogTriggersEnabled)
            .put("gamepadDigitalTriggerButtonsEnabled", settings.gamepadDigitalTriggerButtonsEnabled)
            .put("gamepadReportIntervalMs", settings.gamepadReportIntervalMs)
            .put("gamepadFreeSticksEnabled", settings.gamepadFreeSticksEnabled)
            .put("gamepadAbxyHoldLockEnabled", settings.gamepadAbxyHoldLockEnabled)
            .put("gamepadStickClickL3R3Enabled", settings.gamepadStickClickL3R3Enabled)
            .put("gamepadHidProfile", settings.gamepadHidProfile.id)
            .put("gamepadGeometryLayout", settings.gamepadGeometryLayout.id)
            .put("trackpadSensitivity", settings.trackpadSensitivity.toDouble())
            .put("airMouseSensitivity", settings.airMouseSensitivity.toDouble())
            .put("naturalScroll", settings.naturalScroll)
            .put("showTrackpadButtons", settings.showTrackpadButtons)
            .put("showKeyboardModifiers", settings.showKeyboardModifiers)
            .put("powerSubsystemOverrides", PowerSubsystemOverrides.encode(settings.powerSubsystemOverrides))
        return root.toString(2)
    }

    fun decode(rawJson: String): Result<RestoredPayload> = runCatching {
        require(rawJson.isNotBlank()) { "Backup file is empty" }
        val root = JSONObject(rawJson)
        val version = root.optInt("schemaVersion", -1)
        require(version in 1..SCHEMA_VERSION) {
            "Unsupported backup schema version: $version"
        }

        val profilesArrRaw = root.optJSONArray("savedDeviceProfiles")?.toString()
            ?: root.optString("savedDeviceProfiles", "")
        val hiddenIds = buildSet {
            val arr = root.optJSONArray("globallyHiddenModeIds")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }
        val expandedIds = buildSet {
            val arr = root.optJSONArray("dockExpandedDeckIds")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }
        val watchShortcuts = decodeWatchShortcuts(root.optString("syncedWatchShortcuts", ""))
        val customRoutinesRaw = root.optString("customAutomationRoutines", "")
        val customRoutines = AutomationRoutineCodec.deserializeCustomRoutines(customRoutinesRaw)

        RestoredPayload(
            schemaVersion = version,
            exportedAtMs = root.optLong("exportedAtMs", 0L),
            savedDeviceProfiles = SavedDeviceProfileCodec.decodeList(profilesArrRaw),
            deviceStreamProfiles = DeviceStreamProfileCodec.decodeMap(root.optString("deviceStreamProfiles", "")),
            modeStreamProfiles = DeviceStreamProfileCodec.decodeMap(root.optString("modeStreamProfiles", "")),
            customDockModes = CustomDockMode.deserializeList(root.optString("customDockModes", "")),
            globallyHiddenModeIds = hiddenIds,
            customStreamPresets = StreamPreset.deserializeCustomList(root.optString("customStreamPresets", "")),
            gamepadMacros = GamepadComboMacro.deserializeList(root.optString("gamepadMacros", "")),
            mediaMacros = MediaRemoteMacro.deserializeList(root.optString("mediaMacros", "")),
            pinnedRemoteApps = PinnedRemoteApp.deserializeList(root.optString("pinnedRemoteApps", "")),
            automationRoutines = customRoutines,
            syncedWatchShortcuts = watchShortcuts,
            showStreamDeck = root.optBoolean("showStreamDeck", true),
            showControlDeck = root.optBoolean("showControlDeck", true),
            showLinkDeck = root.optBoolean("showLinkDeck", true),
            showTerminalDeck = root.optBoolean("showTerminalDeck", true),
            showAppsDeck = root.optBoolean("showAppsDeck", true),
            dockDeckOrder = DockDeckId.deserializeOrder(root.optString("dockDeckOrder", "")),
            dockDeckLayoutStyle = DockDeckLayoutStyle.fromId(root.optString("dockDeckLayoutStyle", "")),
            dockExpandedDeckIds = expandedIds.ifEmpty { setOf(DockDeckId.LINK.id, DockDeckId.STREAM.id) },
            dockTileConfigs = DockTileCustomConfig.decodeMap(root.optString("dockTileConfigs", "")),
            freeformDockDecks = FreeformDockDeck.decodeList(root.optString("freeformDockDecks", "")),
            gridProfile = DockLayoutProfileConfig.decode(root.optString("gridProfile", "")),
            themeMode = AppThemeMode.fromId(root.optString("themeMode", "")),
            accentPreset = AppAccentPreset.fromId(root.optString("accentPreset", "")),
            useDynamicColor = root.optBoolean("useDynamicColor", false),
            defaultResolutionTierId = root.optString("defaultResolutionTierId", "1080p").ifBlank { "1080p" },
            defaultMaxFps = root.optInt("defaultMaxFps", 60).coerceIn(15, 240),
            defaultScrcpyPort = root.optInt("defaultScrcpyPort", 27183).coerceIn(1, 65535),
            lowLatencyDecoder = root.optBoolean("lowLatencyDecoder", true),
            keepScreenOn = root.optBoolean("keepScreenOn", true),
            autoRestoreDisplayOnEnd = root.optBoolean("autoRestoreDisplayOnEnd", true),
            autoRestoreOnReconnect = root.optBoolean("autoRestoreOnReconnect", true),
            restoreOnIntentionalDisconnect = root.optBoolean("restoreOnIntentionalDisconnect", true),
            restoreOriginalPowerState = root.optBoolean("restoreOriginalPowerState", false),
            autoReconnectAdbOnLaunch = root.optBoolean("autoReconnectAdbOnLaunch", false),
            autoReconnectHidOnResume = root.optBoolean("autoReconnectHidOnResume", false),
            resolutionLabelStyle = ResolutionLabelStyle.fromId(root.optString("resolutionLabelStyle", "")),
            sunshineHost = root.optString("sunshineHost", "192.168.1.100"),
            sunshinePort = root.optInt("sunshinePort", 47990).coerceIn(1, 65535),
            homeServerUrl = root.optString("homeServerUrl", ""),
            selfHostedAltIps = SelfHostedAltIpsConfig(
                lanIp = root.optString("altLanIp", ""),
                tailnetIp = root.optString("altTailnetIp", ""),
                wireguardIp = root.optString("altWireguardIp", "")
            ),
            gamepadScale = root.optDouble("gamepadScale", 1.0).toFloat().coerceIn(0.8f, 1.25f),
            gamepadOpacity = root.optDouble("gamepadOpacity", 1.0).toFloat().coerceIn(0.4f, 1.0f),
            gamepadHapticsEnabled = root.optBoolean("gamepadHapticsEnabled", true),
            gamepadVibrationIntensity = root.optDouble("gamepadVibrationIntensity", 0.75).toFloat().coerceIn(0.2f, 1.0f),
            gamepadStyle = GamepadStyle.fromId(root.optString("gamepadStyle", "")),
            gamepadLayoutMode = GamepadLayoutMode.fromId(root.optString("gamepadLayoutMode", "")),
            gamepadTouchpadVisibility = GamepadTouchpadVisibility.fromId(root.optString("gamepadTouchpadVisibility", "")),
            gamepadShowL3R3 = root.optBoolean("gamepadShowL3R3", true),
            gamepadGyroEnabled = root.optBoolean("gamepadGyroEnabled", false),
            gamepadGyroSensitivity = root.optDouble("gamepadGyroSensitivity", 1.6).toFloat().coerceIn(0.5f, 3.5f),
            gamepadGyroTarget = GamepadGyroTarget.fromId(root.optString("gamepadGyroTarget", "")),
            gamepadAnalogTriggersEnabled = root.optBoolean("gamepadAnalogTriggersEnabled", false),
            gamepadDigitalTriggerButtonsEnabled = root.optBoolean("gamepadDigitalTriggerButtonsEnabled", true),
            gamepadReportIntervalMs = root.optInt("gamepadReportIntervalMs", 8).coerceIn(4, 33),
            gamepadFreeSticksEnabled = root.optBoolean("gamepadFreeSticksEnabled", false),
            gamepadAbxyHoldLockEnabled = root.optBoolean("gamepadAbxyHoldLockEnabled", false),
            gamepadStickClickL3R3Enabled = root.optBoolean("gamepadStickClickL3R3Enabled", false),
            gamepadHidProfile = HidControllerProfile.fromId(root.optString("gamepadHidProfile", "")),
            gamepadGeometryLayout = GamepadGeometryLayout.fromId(root.optString("gamepadGeometryLayout", "")),
            trackpadSensitivity = root.optDouble("trackpadSensitivity", 1.4).toFloat().coerceIn(0.4f, 4.0f),
            airMouseSensitivity = root.optDouble("airMouseSensitivity", 1.6).toFloat().coerceIn(0.4f, 4.0f),
            naturalScroll = root.optBoolean("naturalScroll", false),
            showTrackpadButtons = root.optBoolean("showTrackpadButtons", true),
            showKeyboardModifiers = root.optBoolean("showKeyboardModifiers", true),
            powerSubsystemOverrides = PowerSubsystemOverrides.decode(root.optString("powerSubsystemOverrides", ""))
        )
    }

    private fun encodeWatchShortcuts(shortcuts: List<SyncedWatchShortcut>): String =
        SyncedWatchShortcut.serializeList(shortcuts)

    private fun decodeWatchShortcuts(raw: String): List<SyncedWatchShortcut> =
        SyncedWatchShortcut.deserializeList(raw)
}
