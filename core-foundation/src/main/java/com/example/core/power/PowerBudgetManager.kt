package com.example.core.power

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.PowerManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

import org.json.JSONObject

/**
 * User-selectable power budget profile shared across Phone and Wear OS.
 */
enum class BatteryPowerMode(val id: String, val label: String) {
    ECO_SAVER("eco", "Eco Saver"),
    BALANCED("balanced", "Balanced"),
    PERFORMANCE("performance", "Performance");

    companion object {
        fun fromId(id: String?): BatteryPowerMode =
            entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

/**
 * Optional per-subsystem interval overrides in seconds (`0` = Automatic from Power Mode).
 */
data class PowerSubsystemOverrides(
    val adbTelemetrySec: Int = 0,
    val networkRefreshSec: Int = 0,
    val homePerfPollSec: Int = 0,
    val discoveryTimeoutSec: Int = 0,
    val wearHubPollSec: Int = 0,
    val moonlightAbrSec: Int = 0
) {
    val hasCustomOverrides: Boolean
        get() = adbTelemetrySec > 0 ||
            networkRefreshSec > 0 ||
            homePerfPollSec > 0 ||
            discoveryTimeoutSec > 0 ||
            wearHubPollSec > 0 ||
            moonlightAbrSec > 0

    fun sanitized(): PowerSubsystemOverrides = copy(
        adbTelemetrySec = if (adbTelemetrySec <= 0) 0 else adbTelemetrySec.coerceIn(2, 120),
        networkRefreshSec = if (networkRefreshSec <= 0) 0 else networkRefreshSec.coerceIn(10, 600),
        homePerfPollSec = if (homePerfPollSec <= 0) 0 else homePerfPollSec.coerceIn(2, 120),
        discoveryTimeoutSec = if (discoveryTimeoutSec <= 0) 0 else discoveryTimeoutSec.coerceIn(5, 90),
        wearHubPollSec = if (wearHubPollSec <= 0) 0 else wearHubPollSec.coerceIn(3, 180),
        moonlightAbrSec = if (moonlightAbrSec <= 0) 0 else moonlightAbrSec.coerceIn(1, 30)
    )

    companion object {
        fun encode(overrides: PowerSubsystemOverrides): String {
            val s = overrides.sanitized()
            if (!s.hasCustomOverrides) return ""
            return JSONObject()
                .put("adbTelemetrySec", s.adbTelemetrySec)
                .put("networkRefreshSec", s.networkRefreshSec)
                .put("homePerfPollSec", s.homePerfPollSec)
                .put("discoveryTimeoutSec", s.discoveryTimeoutSec)
                .put("wearHubPollSec", s.wearHubPollSec)
                .put("moonlightAbrSec", s.moonlightAbrSec)
                .toString()
        }

        fun decode(raw: String?): PowerSubsystemOverrides {
            if (raw.isNullOrBlank()) return PowerSubsystemOverrides()
            return runCatching {
                val obj = JSONObject(raw)
                PowerSubsystemOverrides(
                    adbTelemetrySec = obj.optInt("adbTelemetrySec", 0),
                    networkRefreshSec = obj.optInt("networkRefreshSec", 0),
                    homePerfPollSec = obj.optInt("homePerfPollSec", 0),
                    discoveryTimeoutSec = obj.optInt("discoveryTimeoutSec", 0),
                    wearHubPollSec = obj.optInt("wearHubPollSec", 0),
                    moonlightAbrSec = obj.optInt("moonlightAbrSec", 0)
                ).sanitized()
            }.getOrDefault(PowerSubsystemOverrides())
        }
    }
}

/**
 * Snapshot of current device power/lifecycle state and computed adaptive intervals.
 * Eliminates fixed tight polling loops across both Phone and Wear OS.
 */
data class PowerBudgetState(
    val userMode: BatteryPowerMode = BatteryPowerMode.BALANCED,
    val pausePollingInBackground: Boolean = true,
    val isAppForeground: Boolean = true,
    val isWearOs: Boolean = false,
    val isSystemPowerSave: Boolean = false,
    val isCharging: Boolean = false,
    val batteryPercent: Int = 100,
    val subsystemOverrides: PowerSubsystemOverrides = PowerSubsystemOverrides()
) {
    /** True when we should aggressively conserve battery (Eco mode, OS Battery Saver, or low unplugged battery). */
    val isLowPowerEffective: Boolean
        get() = userMode == BatteryPowerMode.ECO_SAVER ||
            isSystemPowerSave ||
            (!isCharging && batteryPercent in 1..20)

    /** True when non-essential polling loops should stay paused. */
    val shouldPausePolling: Boolean
        get() = !isAppForeground && pausePollingInBackground

    /** Network/battery snapshot refresh interval (replaces fixed 15s loop). */
    val networkRefreshIntervalMs: Long
        get() = subsystemOverrides.networkRefreshSec.takeIf { it > 0 }?.let { it * 1000L }
            ?: when {
                isLowPowerEffective -> if (isWearOs) 180_000L else 90_000L
                userMode == BatteryPowerMode.PERFORMANCE && isAppForeground -> if (isWearOs) 45_000L else 25_000L
                else -> if (isWearOs) 120_000L else 45_000L
            }

    /** Wireless ADB device telemetry interval (replaces fixed 4s loop). */
    val adbTelemetryIntervalMs: Long
        get() = subsystemOverrides.adbTelemetrySec.takeIf { it > 0 }?.let { it * 1000L }
            ?: when {
                isLowPowerEffective -> 25_000L
                userMode == BatteryPowerMode.PERFORMANCE -> 5_000L
                else -> 10_000L
            }

    /** Wireless ADB socket keepalive interval (replaces fixed 20s loop). */
    val adbHeartbeatIntervalMs: Long
        get() = when {
            !isAppForeground || isLowPowerEffective -> 90_000L
            userMode == BatteryPowerMode.PERFORMANCE -> 25_000L
            else -> 45_000L
        }

    /** Home Server live performance chart polling interval (replaces fixed 5s loop). */
    val homePerfPollIntervalMs: Long
        get() = subsystemOverrides.homePerfPollSec.takeIf { it > 0 }?.let { it * 1000L }
            ?: when {
                isLowPowerEffective -> 20_000L
                userMode == BatteryPowerMode.PERFORMANCE -> 4_000L
                else -> 8_000L
            }

    /** Moonlight V+ adaptive bitrate probe interval (replaces fixed 1.5s loop). */
    val moonlightAbrIntervalMs: Long
        get() = subsystemOverrides.moonlightAbrSec.takeIf { it > 0 }?.let { it * 1000L }
            ?: when {
                !isAppForeground || isLowPowerEffective -> 6_000L
                userMode == BatteryPowerMode.PERFORMANCE -> 1_500L
                else -> 3_000L
            }

    /** Auto-stop timeout for Nearby/mDNS radio discovery scans so radios never stay stuck on. */
    val discoveryTimeoutMs: Long
        get() = subsystemOverrides.discoveryTimeoutSec.takeIf { it > 0 }?.let { it * 1000L }
            ?: when {
                isLowPowerEffective -> if (isWearOs) 10_000L else 15_000L
                userMode == BatteryPowerMode.PERFORMANCE -> if (isWearOs) 20_000L else 35_000L
                else -> if (isWearOs) 12_000L else 22_000L
            }

    /** Wear OS remote Web Hub status poll interval (replaces fixed 3s loop). */
    val wearHubPollIntervalMs: Long
        get() = subsystemOverrides.wearHubPollSec.takeIf { it > 0 }?.let { it * 1000L }
            ?: when {
                isLowPowerEffective -> 25_000L
                userMode == BatteryPowerMode.PERFORMANCE -> 6_000L
                else -> 12_000L
            }

    /** Wear OS quick-settings phone status poll interval (replaces fixed 25s loop). */
    val wearQuickStatusIntervalMs: Long
        get() = when {
            isLowPowerEffective -> 90_000L
            userMode == BatteryPowerMode.PERFORMANCE -> 25_000L
            else -> 50_000L
        }

    /** Human-readable summary badge for Settings & Wear OS UI. */
    val summaryLabel: String
        get() = when {
            isSystemPowerSave -> "OS Power Saver"
            userMode == BatteryPowerMode.ECO_SAVER -> "Eco Saver"
            userMode == BatteryPowerMode.PERFORMANCE -> "Performance"
            !isCharging && batteryPercent in 1..20 -> "Auto Eco (${batteryPercent}%)"
            else -> "Balanced"
        }
}

/**
 * Event-driven power and lifecycle coordinator for both Phone and Wear OS.
 * Uses Android system broadcasts (Power Save Mode + Charging state) instead of tight battery polling.
 */
class PowerBudgetManager(context: Context) {

    private val appContext = context.applicationContext
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val isWearDevice = appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_WATCH)

    private val _state = MutableStateFlow(readInitialState())
    val state: StateFlow<PowerBudgetState> = _state.asStateFlow()

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshSystemPowerState()
        }
    }

    init {
        runCatching {
            val filter = IntentFilter().apply {
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
                addAction(Intent.ACTION_BATTERY_LOW)
                addAction(Intent.ACTION_BATTERY_OKAY)
            }
            appContext.registerReceiver(powerReceiver, filter)
        }
    }

    private fun readInitialState(): PowerBudgetState {
        val (pct, charging) = readBatterySnapshot()
        return PowerBudgetState(
            isWearOs = isWearDevice,
            isSystemPowerSave = powerManager?.isPowerSaveMode == true,
            isCharging = charging,
            batteryPercent = pct
        )
    }

    private fun readBatterySnapshot(): Pair<Int, Boolean> {
        return runCatching {
            val sticky = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = sticky?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = sticky?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val status = sticky?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val pct = if (level >= 0 && scale > 0) ((level * 100) / scale).coerceIn(0, 100) else 100
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            pct to charging
        }.getOrDefault(100 to false)
    }

    fun refreshSystemPowerState() {
        val (pct, charging) = readBatterySnapshot()
        val powerSave = powerManager?.isPowerSaveMode == true
        _state.update {
            it.copy(
                isSystemPowerSave = powerSave,
                isCharging = charging,
                batteryPercent = pct
            )
        }
    }

    fun setAppForeground(inForeground: Boolean) {
        if (inForeground) {
            refreshSystemPowerState()
        }
        _state.update { it.copy(isAppForeground = inForeground) }
    }

    fun setUserPowerMode(mode: BatteryPowerMode) {
        _state.update { it.copy(userMode = mode) }
    }

    fun setPausePollingInBackground(enabled: Boolean) {
        _state.update { it.copy(pausePollingInBackground = enabled) }
    }

    fun setSubsystemOverrides(overrides: PowerSubsystemOverrides) {
        _state.update { it.copy(subsystemOverrides = overrides.sanitized()) }
    }

    fun current(): PowerBudgetState = _state.value

    fun release() {
        runCatching { appContext.unregisterReceiver(powerReceiver) }
    }
}
