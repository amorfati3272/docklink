package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.SecureRandom

private val Context.dockDataStore: DataStore<Preferences> by preferencesDataStore(name = "docklink_prefs")

data class DockSettings(
    val webHubPort: Int = 8765,
    val webHubPin: String = "",
    val lowLatencyDecoder: Boolean = true,
    val keepScreenOn: Boolean = true,
    val sunshineHost: String = "192.168.1.100",
    val sunshinePort: Int = 47990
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
            sunshinePort = prefs[KEY_SUNSHINE_PORT] ?: 47990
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
    }
}
