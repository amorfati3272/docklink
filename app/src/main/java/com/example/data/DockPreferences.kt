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
import com.example.core.model.ResolutionLabelStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.SecureRandom

private val Context.dockDataStore: DataStore<Preferences> by preferencesDataStore(name = "docklink_prefs")

enum class AppThemeMode(val id: String, val label: String) {
    DARK("dark", "Obsidian Dark"),
    AMOLED("amoled", "AMOLED Black"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System");

    companion object {
        fun fromId(id: String?): AppThemeMode = entries.firstOrNull { it.id == id } ?: DARK
    }
}

enum class AppAccentPreset(val id: String, val label: String) {
    CYAN("cyan", "Cyan"),
    EMERALD("emerald", "Emerald"),
    AMBER("amber", "Amber"),
    VIOLET("violet", "Violet"),
    CORAL("coral", "Coral");

    companion object {
        fun fromId(id: String?): AppAccentPreset = entries.firstOrNull { it.id == id } ?: CYAN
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
    val preConnectDisplaySnapshotRaw: String = "",
    val watchHubHost: String = "",
    val watchHubPort: Int = 8765,
    val watchHubPin: String = "",
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val accentPreset: AppAccentPreset = AppAccentPreset.CYAN,
    val useDynamicColor: Boolean = false,
    val defaultResolutionTierId: String = "1080p",
    val defaultMaxFps: Int = 60,
    val defaultScrcpyPort: Int = 27183,
    val autoReconnectAdbOnLaunch: Boolean = false,
    val autoReconnectHidOnResume: Boolean = false,
    val lastConnectedDeviceId: Long = -1L,
    val lastHidHostAddress: String = "",
    val trackpadSensitivity: Float = 1.4f,
    val showTrackpadButtons: Boolean = true,
    val amoledFullScreen: Boolean = false,
    val pinchThresholdMs2: Float = 2.8f,
    val pinchGyroGate: Float = 3.2f,
    val resolutionLabelStyle: ResolutionLabelStyle = ResolutionLabelStyle.PIXELS,
    val homeServerUrl: String = "",
    val homeServerHideInactive: Boolean = true,
    val homeServerFavorites: Set<String> = emptySet()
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
            preConnectDisplaySnapshotRaw = prefs[KEY_PRE_CONNECT_DISPLAY_SNAPSHOT] ?: "",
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
            showTrackpadButtons = prefs[KEY_SHOW_TRACKPAD_BUTTONS] ?: true,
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
                .toSet()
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
        context.dockDataStore.edit { it[KEY_AUTO_RESTORE_DISPLAY] = enabled }
    }

    suspend fun setPreConnectDisplaySnapshot(raw: String) {
        context.dockDataStore.edit { it[KEY_PRE_CONNECT_DISPLAY_SNAPSHOT] = raw }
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
        context.dockDataStore.edit { it[KEY_DEFAULT_MAX_FPS] = fps.coerceIn(15, 144) }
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

    suspend fun setShowTrackpadButtons(show: Boolean) {
        context.dockDataStore.edit { it[KEY_SHOW_TRACKPAD_BUTTONS] = show }
    }

    suspend fun setAmoledFullScreen(enabled: Boolean) {
        context.dockDataStore.edit { it[KEY_AMOLED_FULLSCREEN] = enabled }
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

    suspend fun resetSettingsToDefaults() {
        context.dockDataStore.edit { prefs ->
            prefs[KEY_WEB_HUB_PORT] = 8765
            prefs[KEY_LOW_LATENCY] = true
            prefs[KEY_KEEP_SCREEN_ON] = true
            prefs[KEY_AUTO_RESTORE_DISPLAY] = true
            prefs[KEY_THEME_MODE] = AppThemeMode.DARK.id
            prefs[KEY_ACCENT_PRESET] = AppAccentPreset.CYAN.id
            prefs[KEY_USE_DYNAMIC_COLOR] = false
            prefs[KEY_DEFAULT_RES_TIER] = "1080p"
            prefs[KEY_DEFAULT_MAX_FPS] = 60
            prefs[KEY_DEFAULT_SCRCPY_PORT] = 27183
            prefs[KEY_AUTO_RECONNECT_ADB] = false
            prefs[KEY_AUTO_RECONNECT_HID] = false
            prefs[KEY_TRACKPAD_SENSITIVITY] = 1.4f
            prefs[KEY_SHOW_TRACKPAD_BUTTONS] = true
            prefs[KEY_AMOLED_FULLSCREEN] = false
            prefs[KEY_PINCH_THRESHOLD] = 2.8f
            prefs[KEY_PINCH_GYRO_GATE] = 3.2f
            prefs[KEY_RESOLUTION_LABEL_STYLE] = ResolutionLabelStyle.PIXELS.id
        }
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
        private val KEY_PRE_CONNECT_DISPLAY_SNAPSHOT = stringPreferencesKey("pre_connect_display_snapshot")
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
        private val KEY_SHOW_TRACKPAD_BUTTONS = booleanPreferencesKey("show_trackpad_buttons")
        private val KEY_AMOLED_FULLSCREEN = booleanPreferencesKey("amoled_fullscreen")
        private val KEY_PINCH_THRESHOLD = floatPreferencesKey("pinch_threshold_ms2")
        private val KEY_PINCH_GYRO_GATE = floatPreferencesKey("pinch_gyro_gate")
        private val KEY_RESOLUTION_LABEL_STYLE = stringPreferencesKey("resolution_label_style")
        private val KEY_HOME_SERVER_URL = stringPreferencesKey("home_server_url")
        private val KEY_HOME_SERVER_HIDE_INACTIVE = booleanPreferencesKey("home_server_hide_inactive")
        private val KEY_HOME_SERVER_FAVORITES = stringPreferencesKey("home_server_favorites")
    }
}
