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
import com.example.core.moonlight.MoonlightVPlusConfig
import com.example.core.power.BatteryPowerMode
import com.example.core.power.PowerSubsystemOverrides
import com.example.core.tailnet.EmbeddedTailnetConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import java.security.SecureRandom

private val Context.dockDataStore: DataStore<Preferences> by preferencesDataStore(name = "docklink_prefs")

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
            beautifulLoadingBars = prefs[KEY_BEAUTIFUL_LOADING_BARS] ?: true,
            browserToolbarAtTop = prefs[KEY_BROWSER_TOOLBAR_AT_TOP] ?: true,
            browserCustomBookmarksRaw = prefs[KEY_BROWSER_CUSTOM_BOOKMARKS] ?: "",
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
            pinnedMediaApps = decodePinnedMediaApps(prefs[KEY_PINNED_MEDIA_APPS] ?: ""),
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
            gamepadGeometryLayout = GamepadGeometryLayout.fromId(prefs[KEY_GAMEPAD_GEOMETRY_LAYOUT]),
            gamepadActivePreset = GamepadGenrePreset.fromId(prefs[KEY_GAMEPAD_ACTIVE_PRESET]),
            gamepadButtonBoxTapLanes = (prefs[KEY_GAMEPAD_BUTTON_BOX_TAP_LANES] ?: 0).let { if (it == 4 || it == 6) it else 0 },
            gamepadWheelThreePedal = prefs[KEY_GAMEPAD_WHEEL_THREE_PEDAL] ?: true,
            gamepadFlightHotas = prefs[KEY_GAMEPAD_FLIGHT_HOTAS] ?: true,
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
            linkLiveAutoSyncEnabled = prefs[KEY_LINK_LIVE_AUTO_SYNC] ?: true,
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
            showAppsDeck = prefs[KEY_SHOW_APPS_DECK] ?: true,
            dockDeckOrder = DockDeckId.deserializeOrder(prefs[KEY_DOCK_DECK_ORDER]),
            dockDeckLayoutStyle = DockDeckLayoutStyle.fromId(prefs[KEY_DOCK_DECK_LAYOUT_STYLE]),
            dockExpandedDeckIds = when (val raw = prefs[KEY_DOCK_EXPANDED_DECK_IDS]) {
                null -> setOf(DockDeckId.LINK.id, DockDeckId.STREAM.id)
                "__none__" -> emptySet()
                else -> raw.split(',').map { it.trim() }.filter { it.isNotBlank() }.toSet()
            },
            dockTileConfigs = DockTileCustomConfig.decodeMap(prefs[KEY_DOCK_TILE_CONFIGS]),
            freeformDockDecks = FreeformDockDeck.decodeList(prefs[KEY_FREEFORM_DOCK_DECKS]),
            gridProfile = DockLayoutProfileConfig.decode(prefs[KEY_GRID_LAYOUT_PROFILE_V1]),
            deckHeroBannerStyle = DeckHeroBannerStyle.fromId(prefs[KEY_DECK_HERO_BANNER_STYLE]),
            customHeroBannerPath = run {
                val multi = decodeHeroBannerPaths(prefs[KEY_CUSTOM_HERO_BANNER_PATHS])
                val legacy = prefs[KEY_CUSTOM_HERO_BANNER_PATH] ?: ""
                multi.firstOrNull() ?: legacy
            },
            customHeroBannerPaths = run {
                val multi = decodeHeroBannerPaths(prefs[KEY_CUSTOM_HERO_BANNER_PATHS])
                if (multi.isNotEmpty()) multi
                else listOfNotNull((prefs[KEY_CUSTOM_HERO_BANNER_PATH] ?: "").takeIf { it.isNotBlank() })
            },
            powerSubsystemOverrides = PowerSubsystemOverrides.decode(prefs[KEY_POWER_SUBSYSTEM_OVERRIDES]),
            startupGuideDevices = (prefs[KEY_STARTUP_GUIDE_DEVICES] ?: "")
                .split(',')
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .toSet(),
            startupGuideServices = (prefs[KEY_STARTUP_GUIDE_SERVICES] ?: "")
                .split(',')
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .toSet(),
            shareTelemetryWithPeers = prefs[KEY_SHARE_TELEMETRY_WITH_PEERS] ?: true,
            backgroundTelemetryEnabled = prefs[KEY_BACKGROUND_TELEMETRY_ENABLED] ?: true,
            backgroundTelemetryIntervalMinutes = (prefs[KEY_BACKGROUND_TELEMETRY_INTERVAL_MIN] ?: 5).coerceIn(1, 60),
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

    suspend fun setBeautifulLoadingBars(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_BEAUTIFUL_LOADING_BARS] = enabled }
    }

    suspend fun setBrowserToolbarAtTop(atTop: Boolean) {
        context.dockDataStore.edit { it[KEY_BROWSER_TOOLBAR_AT_TOP] = atTop }
    }

    suspend fun setBrowserCustomBookmarksRaw(raw: String) {
        context.dockDataStore.edit { it[KEY_BROWSER_CUSTOM_BOOKMARKS] = raw }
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

    suspend fun setLinkLiveAutoSyncEnabled(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_LINK_LIVE_AUTO_SYNC] = enabled }
    }

    suspend fun setLastLinkedPeerKey(peerKey: String) {
        context.dockDataStore.edit { it[KEY_LAST_LINKED_PEER_KEY] = peerKey.trim() }
    }

    suspend fun setPinnedHeaderDeviceKey(deviceKey: String) {
        context.dockDataStore.edit { it[KEY_PINNED_HEADER_DEVICE_KEY] = deviceKey.trim() }
    }

    suspend fun togglePinnedMediaApp(packageName: String, label: String) {
        val cleanPkg = packageName.trim()
        if (cleanPkg.isBlank()) return
        val cleanLabel = label.trim().ifBlank { cleanPkg.substringAfterLast('.') }
        context.dockDataStore.edit { prefs ->
            val current = decodePinnedMediaApps(prefs[KEY_PINNED_MEDIA_APPS] ?: "").toMutableList()
            val idx = current.indexOfFirst { it.first == cleanPkg }
            if (idx >= 0) {
                current.removeAt(idx)
            } else {
                current.add(0, cleanPkg to cleanLabel)
            }
            prefs[KEY_PINNED_MEDIA_APPS] = encodePinnedMediaApps(current)
        }
    }

    private fun encodePinnedMediaApps(list: List<Pair<String, String>>): String {
        val arr = org.json.JSONArray()
        list.forEach { (pkg, lbl) ->
            arr.put(org.json.JSONObject().put("pkg", pkg).put("label", lbl))
        }
        return arr.toString()
    }

    private fun decodePinnedMediaApps(raw: String): List<Pair<String, String>> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val pkg = obj.optString("pkg").trim()
                    if (pkg.isNotBlank()) {
                        add(pkg to obj.optString("label", pkg.substringAfterLast('.')).ifBlank { pkg.substringAfterLast('.') })
                    }
                }
            }
        }.getOrDefault(emptyList())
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
            it[KEY_GAMEPAD_ACTIVE_PRESET] = preset.id
            preset.preferredLayoutMode?.let { mode ->
                it[KEY_GAMEPAD_LAYOUT_MODE] = mode.id
            }
            preset.preferredTouchpadVisibility?.let { vis ->
                it[KEY_GAMEPAD_TOUCHPAD_VIS] = vis.id
            }
        }
    }

    suspend fun setGamepadGeometryLayout(layout: GamepadGeometryLayout) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_GEOMETRY_LAYOUT] = layout.id
            if (layout == GamepadGeometryLayout.STEAM_DECK) {
                it[KEY_GAMEPAD_LAYOUT_MODE] = GamepadLayoutMode.ASYMMETRIC.id
                it[KEY_GAMEPAD_TOUCHPAD_VIS] = GamepadTouchpadVisibility.ALWAYS.id
                it[KEY_GAMEPAD_ANALOG_TRIGGERS] = true
            }
        }
    }

    suspend fun setGamepadSpecialistSubModes(tapLanes: Int, wheelThreePedal: Boolean, flightHotas: Boolean) {
        context.dockDataStore.edit {
            it[KEY_GAMEPAD_BUTTON_BOX_TAP_LANES] = if (tapLanes == 4 || tapLanes == 6) tapLanes else 0
            it[KEY_GAMEPAD_WHEEL_THREE_PEDAL] = wheelThreePedal
            it[KEY_GAMEPAD_FLIGHT_HOTAS] = flightHotas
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
            it[KEY_GAMEPAD_GEOMETRY_LAYOUT] = GamepadGeometryLayout.STANDARD.id
            it[KEY_GAMEPAD_ACTIVE_PRESET] = GamepadGenrePreset.BALANCED.id
            it[KEY_GAMEPAD_BUTTON_BOX_TAP_LANES] = 0
            it[KEY_GAMEPAD_WHEEL_THREE_PEDAL] = true
            it[KEY_GAMEPAD_FLIGHT_HOTAS] = true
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
            prefs[KEY_BEAUTIFUL_LOADING_BARS] = true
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
            prefs[KEY_LINK_LIVE_AUTO_SYNC] = true
            prefs[KEY_WATCH_QUICK_CARD_COUNT] = 6
            prefs[KEY_WATCH_QUICK_SHORTCUTS] = com.example.core.wear.WatchQuickShortcut.serializeSlots(
                com.example.core.wear.WatchQuickShortcut.DEFAULT_NINE
            )
            prefs[KEY_GLOBALLY_HIDDEN_MODE_IDS] = ""
            prefs[KEY_DOCK_DECK_ORDER] = DockDeckId.serializeOrder(DockDeckId.DEFAULT_ORDER)
            prefs[KEY_DOCK_DECK_LAYOUT_STYLE] = DockDeckLayoutStyle.CLASSIC_BANNERS.id
            prefs[KEY_DOCK_EXPANDED_DECK_IDS] = "${DockDeckId.LINK.id},${DockDeckId.STREAM.id}"
            prefs[KEY_DOCK_TILE_CONFIGS] = ""
            prefs[KEY_FREEFORM_DOCK_DECKS] = ""
            prefs[KEY_GRID_LAYOUT_PROFILE_V1] = ""
            prefs[KEY_DECK_HERO_BANNER_STYLE] = DeckHeroBannerStyle.STUDIO_DEFAULT.id
            prefs[KEY_CUSTOM_HERO_BANNER_PATH] = ""
            prefs[KEY_CUSTOM_HERO_BANNER_PATHS] = ""
            prefs[KEY_BATTERY_POWER_MODE] = BatteryPowerMode.BALANCED.id
            prefs[KEY_PAUSE_POLLING_IN_BG] = true
            prefs[KEY_POWER_SUBSYSTEM_OVERRIDES] = ""
            prefs[KEY_BACKGROUND_TELEMETRY_INTERVAL_MIN] = 5
            prefs[KEY_ALLOW_REMOTE_ADB_SHELL] = false
            prefs[KEY_ALLOW_DESTRUCTIVE_LINK_OPS] = false
            prefs[KEY_SHARE_TELEMETRY_WITH_PEERS] = true
            prefs[KEY_BACKGROUND_TELEMETRY_ENABLED] = true
        }
    }

    suspend fun importProfileBackup(payload: ProfileBackupCodec.RestoredPayload) {
        context.dockDataStore.edit { prefs ->
            prefs[KEY_SAVED_DEVICE_PROFILES] = SavedDeviceProfileCodec.encodeList(payload.savedDeviceProfiles)
            prefs[KEY_DEVICE_STREAM_PROFILES] = DeviceStreamProfileCodec.encodeMap(payload.deviceStreamProfiles)
            prefs[KEY_MODE_STREAM_PROFILES] = DeviceStreamProfileCodec.encodeMap(payload.modeStreamProfiles)
            prefs[KEY_CUSTOM_DOCK_MODES] = CustomDockMode.serializeList(payload.customDockModes)
            prefs[KEY_GLOBALLY_HIDDEN_MODE_IDS] = payload.globallyHiddenModeIds.joinToString(",")
            prefs[KEY_CUSTOM_STREAM_PRESETS] = StreamPreset.serializeList(payload.customStreamPresets)
            prefs[KEY_GAMEPAD_MACROS] = GamepadComboMacro.serializeList(payload.gamepadMacros)
            prefs[KEY_MEDIA_MACROS] = MediaRemoteMacro.serializeList(payload.mediaMacros)
            prefs[KEY_PINNED_REMOTE_APPS] = PinnedRemoteApp.serializeList(payload.pinnedRemoteApps)
            prefs[KEY_AUTOMATION_ROUTINES] =
                com.example.core.automation.AutomationRoutineCodec.serializeCustomRoutines(payload.automationRoutines)
            prefs[KEY_SYNCED_WATCH_SHORTCUTS] = SyncedWatchShortcut.serializeList(payload.syncedWatchShortcuts)
            prefs[KEY_SHOW_STREAM_DECK] = payload.showStreamDeck
            prefs[KEY_SHOW_CONTROL_DECK] = payload.showControlDeck
            prefs[KEY_SHOW_LINK_DECK] = payload.showLinkDeck
            prefs[KEY_SHOW_TERMINAL_DECK] = payload.showTerminalDeck
            prefs[KEY_SHOW_APPS_DECK] = payload.showAppsDeck
            prefs[KEY_DOCK_DECK_ORDER] = DockDeckId.serializeOrder(payload.dockDeckOrder)
            prefs[KEY_DOCK_DECK_LAYOUT_STYLE] = payload.dockDeckLayoutStyle.id
            prefs[KEY_DOCK_EXPANDED_DECK_IDS] =
                if (payload.dockExpandedDeckIds.isEmpty()) "__none__"
                else payload.dockExpandedDeckIds.sorted().joinToString(",")
            prefs[KEY_DOCK_TILE_CONFIGS] = DockTileCustomConfig.encodeMap(payload.dockTileConfigs)
            prefs[KEY_FREEFORM_DOCK_DECKS] = FreeformDockDeck.encodeList(payload.freeformDockDecks)
            prefs[KEY_GRID_LAYOUT_PROFILE_V1] = DockLayoutProfileConfig.encode(payload.gridProfile)
            prefs[KEY_THEME_MODE] = payload.themeMode.id
            prefs[KEY_ACCENT_PRESET] = payload.accentPreset.id
            prefs[KEY_USE_DYNAMIC_COLOR] = payload.useDynamicColor
            prefs[KEY_DEFAULT_RES_TIER] = payload.defaultResolutionTierId
            prefs[KEY_DEFAULT_MAX_FPS] = payload.defaultMaxFps
            prefs[KEY_DEFAULT_SCRCPY_PORT] = payload.defaultScrcpyPort
            prefs[KEY_LOW_LATENCY] = payload.lowLatencyDecoder
            prefs[KEY_KEEP_SCREEN_ON] = payload.keepScreenOn
            prefs[KEY_AUTO_RESTORE_DISPLAY] = payload.autoRestoreDisplayOnEnd
            prefs[KEY_AUTO_RESTORE_ON_RECONNECT] = payload.autoRestoreOnReconnect
            prefs[KEY_RESTORE_ON_INTENTIONAL_DISCONNECT] = payload.restoreOnIntentionalDisconnect
            prefs[KEY_RESTORE_ORIGINAL_POWER_STATE] = payload.restoreOriginalPowerState
            prefs[KEY_AUTO_RECONNECT_ADB] = payload.autoReconnectAdbOnLaunch
            prefs[KEY_AUTO_RECONNECT_HID] = payload.autoReconnectHidOnResume
            prefs[KEY_RESOLUTION_LABEL_STYLE] = payload.resolutionLabelStyle.id
            prefs[KEY_SUNSHINE_HOST] = payload.sunshineHost
            prefs[KEY_SUNSHINE_PORT] = payload.sunshinePort
            prefs[KEY_HOME_SERVER_URL] = payload.homeServerUrl
            prefs[KEY_SELF_HOSTED_ALT_IPS] = encodeSelfHostedAltIps(payload.selfHostedAltIps)
            prefs[KEY_GAMEPAD_SCALE] = payload.gamepadScale
            prefs[KEY_GAMEPAD_OPACITY] = payload.gamepadOpacity
            prefs[KEY_GAMEPAD_HAPTICS] = payload.gamepadHapticsEnabled
            prefs[KEY_GAMEPAD_VIBRATION_INTENSITY] = payload.gamepadVibrationIntensity
            prefs[KEY_GAMEPAD_STYLE] = payload.gamepadStyle.id
            prefs[KEY_GAMEPAD_LAYOUT_MODE] = payload.gamepadLayoutMode.id
            prefs[KEY_GAMEPAD_TOUCHPAD_VIS] = payload.gamepadTouchpadVisibility.id
            prefs[KEY_GAMEPAD_SHOW_L3_R3] = payload.gamepadShowL3R3
            prefs[KEY_GAMEPAD_GYRO_ENABLED] = payload.gamepadGyroEnabled
            prefs[KEY_GAMEPAD_GYRO_SENSITIVITY] = payload.gamepadGyroSensitivity
            prefs[KEY_GAMEPAD_GYRO_TARGET] = payload.gamepadGyroTarget.id
            prefs[KEY_GAMEPAD_ANALOG_TRIGGERS] = payload.gamepadAnalogTriggersEnabled
            prefs[KEY_GAMEPAD_DIGITAL_TRIGGER_BUTTONS] = payload.gamepadDigitalTriggerButtonsEnabled
            prefs[KEY_GAMEPAD_REPORT_INTERVAL_MS] =
                com.example.core.hid.BluetoothHidController.sanitizeReportIntervalMs(payload.gamepadReportIntervalMs)
            prefs[KEY_GAMEPAD_FREE_STICKS] = payload.gamepadFreeSticksEnabled
            prefs[KEY_GAMEPAD_ABXY_HOLD_LOCK] = payload.gamepadAbxyHoldLockEnabled
            prefs[KEY_GAMEPAD_STICK_CLICK_L3R3] = payload.gamepadStickClickL3R3Enabled
            prefs[KEY_GAMEPAD_HID_PROFILE] = payload.gamepadHidProfile.id
            prefs[KEY_GAMEPAD_GEOMETRY_LAYOUT] = payload.gamepadGeometryLayout.id
            prefs[KEY_TRACKPAD_SENSITIVITY] = payload.trackpadSensitivity
            prefs[KEY_AIR_MOUSE_SENSITIVITY] = payload.airMouseSensitivity
            prefs[KEY_NATURAL_SCROLL] = payload.naturalScroll
            prefs[KEY_SHOW_TRACKPAD_BUTTONS] = payload.showTrackpadButtons
            prefs[KEY_SHOW_KEYBOARD_MODIFIERS] = payload.showKeyboardModifiers
            prefs[KEY_POWER_SUBSYSTEM_OVERRIDES] = PowerSubsystemOverrides.encode(payload.powerSubsystemOverrides)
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

    suspend fun setShowAppsDeck(visible: Boolean) {
        context.dockDataStore.edit { it[KEY_SHOW_APPS_DECK] = visible }
    }

    suspend fun setDockDeckOrder(order: List<DockDeckId>) {
        context.dockDataStore.edit { it[KEY_DOCK_DECK_ORDER] = DockDeckId.serializeOrder(order) }
    }

    suspend fun setDockDeckLayoutStyle(style: DockDeckLayoutStyle) {
        context.dockDataStore.edit { it[KEY_DOCK_DECK_LAYOUT_STYLE] = style.id }
    }

    suspend fun setDockExpandedDeckIds(ids: Set<String>) {
        val clean = ids.map { it.trim() }.filter { it.isNotBlank() }.sorted()
        context.dockDataStore.edit {
            it[KEY_DOCK_EXPANDED_DECK_IDS] = if (clean.isEmpty()) "__none__" else clean.joinToString(",")
        }
    }

    suspend fun setDockTileConfigs(configs: Map<String, DockTileCustomConfig>) {
        context.dockDataStore.edit {
            it[KEY_DOCK_TILE_CONFIGS] = DockTileCustomConfig.encodeMap(configs)
        }
    }

    suspend fun setFreeformDockDecks(decks: List<FreeformDockDeck>) {
        context.dockDataStore.edit {
            it[KEY_FREEFORM_DOCK_DECKS] = FreeformDockDeck.encodeList(decks)
        }
    }

    suspend fun setGridLayoutProfile(profile: DockLayoutProfileConfig) {
        context.dockDataStore.edit {
            it[KEY_GRID_LAYOUT_PROFILE_V1] = DockLayoutProfileConfig.encode(profile)
        }
    }

    suspend fun setDeckHeroBannerStyle(style: DeckHeroBannerStyle) {
        context.dockDataStore.edit { it[KEY_DECK_HERO_BANNER_STYLE] = style.id }
    }

    suspend fun setCustomHeroBannerPath(path: String) {
        val clean = path.trim()
        setCustomHeroBannerPaths(if (clean.isBlank()) emptyList() else listOf(clean))
    }

    suspend fun setCustomHeroBannerPaths(paths: List<String>) {
        val cleaned = paths.map { it.trim() }.filter { it.isNotBlank() }.take(5)
        context.dockDataStore.edit {
            it[KEY_CUSTOM_HERO_BANNER_PATH] = cleaned.firstOrNull().orEmpty()
            it[KEY_CUSTOM_HERO_BANNER_PATHS] = encodeHeroBannerPaths(cleaned)
        }
    }

    suspend fun setPowerSubsystemOverrides(overrides: PowerSubsystemOverrides) {
        context.dockDataStore.edit {
            it[KEY_POWER_SUBSYSTEM_OVERRIDES] = PowerSubsystemOverrides.encode(overrides)
        }
    }

    suspend fun setStartupGuideSelections(devices: Set<String>, services: Set<String>) {
        val cleanDevices = devices.map { it.trim() }.filter { it.isNotBlank() }.sorted()
        val cleanServices = services.map { it.trim() }.filter { it.isNotBlank() }.sorted()
        context.dockDataStore.edit {
            it[KEY_STARTUP_GUIDE_DEVICES] = cleanDevices.joinToString(",")
            it[KEY_STARTUP_GUIDE_SERVICES] = cleanServices.joinToString(",")
        }
    }

    private fun encodeHeroBannerPaths(paths: List<String>): String {
        if (paths.isEmpty()) return ""
        val arr = JSONArray()
        paths.take(5).forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeHeroBannerPaths(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotEmpty()) add(v)
                }
            }.take(5)
        }.getOrDefault(emptyList())
    }

    suspend fun setShareTelemetryWithPeers(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_SHARE_TELEMETRY_WITH_PEERS] = enabled }
    }

    suspend fun setBackgroundTelemetryEnabled(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_BACKGROUND_TELEMETRY_ENABLED] = enabled }
    }

    suspend fun setBackgroundTelemetryIntervalMinutes(minutes: Int) {
        context.dockDataStore.edit { it[KEY_BACKGROUND_TELEMETRY_INTERVAL_MIN] = minutes.coerceIn(1, 60) }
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
        private val KEY_BEAUTIFUL_LOADING_BARS = booleanPreferencesKey("beautiful_loading_bars")
        private val KEY_BROWSER_TOOLBAR_AT_TOP = booleanPreferencesKey("browser_toolbar_at_top")
        private val KEY_BROWSER_CUSTOM_BOOKMARKS = stringPreferencesKey("browser_custom_bookmarks")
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
        private val KEY_GAMEPAD_GEOMETRY_LAYOUT = stringPreferencesKey("gamepad_geometry_layout")
        private val KEY_GAMEPAD_ACTIVE_PRESET = stringPreferencesKey("gamepad_active_preset")
        private val KEY_GAMEPAD_BUTTON_BOX_TAP_LANES = intPreferencesKey("gamepad_button_box_tap_lanes")
        private val KEY_GAMEPAD_WHEEL_THREE_PEDAL = booleanPreferencesKey("gamepad_wheel_three_pedal")
        private val KEY_GAMEPAD_FLIGHT_HOTAS = booleanPreferencesKey("gamepad_flight_hotas")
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
        private val KEY_LINK_LIVE_AUTO_SYNC = booleanPreferencesKey("link_live_auto_sync")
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
        private val KEY_SHOW_APPS_DECK = booleanPreferencesKey("show_apps_deck")
        private val KEY_DOCK_DECK_ORDER = stringPreferencesKey("dock_deck_order")
        private val KEY_DOCK_DECK_LAYOUT_STYLE = stringPreferencesKey("dock_deck_layout_style")
        private val KEY_DOCK_EXPANDED_DECK_IDS = stringPreferencesKey("dock_expanded_deck_ids")
        private val KEY_DOCK_TILE_CONFIGS = stringPreferencesKey("dock_tile_configs_v1")
        private val KEY_FREEFORM_DOCK_DECKS = stringPreferencesKey("freeform_dock_decks_v1")
        private val KEY_GRID_LAYOUT_PROFILE_V1 = stringPreferencesKey("grid_layout_profile_v1")
        private val KEY_DECK_HERO_BANNER_STYLE = stringPreferencesKey("deck_hero_banner_style")
        private val KEY_CUSTOM_HERO_BANNER_PATH = stringPreferencesKey("custom_hero_banner_path")
        private val KEY_CUSTOM_HERO_BANNER_PATHS = stringPreferencesKey("custom_hero_banner_paths_v1")
        private val KEY_POWER_SUBSYSTEM_OVERRIDES = stringPreferencesKey("power_subsystem_overrides_v1")
        private val KEY_STARTUP_GUIDE_DEVICES = stringPreferencesKey("startup_guide_devices_v1")
        private val KEY_STARTUP_GUIDE_SERVICES = stringPreferencesKey("startup_guide_services_v1")
        private val KEY_SHARE_TELEMETRY_WITH_PEERS = booleanPreferencesKey("share_telemetry_with_peers")
        private val KEY_BACKGROUND_TELEMETRY_ENABLED = booleanPreferencesKey("background_telemetry_enabled")
        private val KEY_BACKGROUND_TELEMETRY_INTERVAL_MIN = intPreferencesKey("background_telemetry_interval_min")
        private val KEY_REVOKED_TELEMETRY_PEERS = stringPreferencesKey("revoked_telemetry_peers")
        private val KEY_CACHED_PEER_TELEMETRY = stringPreferencesKey("cached_peer_telemetry")
        private val KEY_AUTOMATION_ROUTINES = stringPreferencesKey("automation_routines_v1")
        private val KEY_PINNED_MEDIA_APPS = stringPreferencesKey("pinned_media_apps_v1")
    }
}
