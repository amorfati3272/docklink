package com.example.core.adb

import com.example.core.model.CurrentDisplayState
import com.example.core.model.DeviceTelemetry
import com.example.core.model.DisplayProperty
import com.example.core.model.DisplayPropertyOutcome
import com.example.core.model.TargetDeviceIdentity
import com.example.core.model.TargetDisplaySnapshot
import kotlinx.coroutines.flow.StateFlow

/**
 * Contract for display inspection, snapshot capture, and verified restoration over ADB.
 * Implemented directly by [AdbTcpClient] so production and JVM unit tests share the exact
 * same recovery pipeline without duplicating services.
 */
interface AdbDisplayOperations {
    val connectedEndpoint: StateFlow<String?>

    fun isConnected(): Boolean

    suspend fun queryDeviceIdentity(endpoint: String, displayId: Int = 0): Result<TargetDeviceIdentity>

    suspend fun captureDisplaySnapshot(
        endpoint: String,
        displayId: Int = 0,
        knownIdentity: TargetDeviceIdentity? = null
    ): Result<TargetDisplaySnapshot>

    suspend fun queryCurrentDisplayState(
        endpoint: String,
        displayId: Int = 0
    ): Result<CurrentDisplayState>

    /**
     * Restores only the requested [properties] independently and returns per-property outcomes
     * so retry loops only re-attempt failed properties.
     */
    suspend fun restoreDisplayProperties(
        snapshot: TargetDisplaySnapshot?,
        properties: Set<DisplayProperty>,
        restorePowerState: Boolean = false,
        displayId: Int = snapshot?.displayId ?: 0
    ): Result<List<DisplayPropertyOutcome>>

    /**
     * Explicitly resets overrides to physical device defaults (`wm size reset`,
     * `wm density reset`, `overlay_display_devices none`) and wakes the display.
     */
    suspend fun resetToDeviceDefaults(displayId: Int = 0): Result<List<DisplayPropertyOutcome>>

    /**
     * Reads back live display properties and verifies each requested property matches [snapshot]
     * (or physical defaults when [snapshot] is null).
     */
    suspend fun verifyDisplayProperties(
        snapshot: TargetDisplaySnapshot?,
        properties: Set<DisplayProperty>,
        verifyPowerState: Boolean = false,
        displayId: Int = snapshot?.displayId ?: 0
    ): Result<List<DisplayPropertyOutcome>>

    suspend fun fetchDeviceTelemetry(): DeviceTelemetry
}
