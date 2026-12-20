package com.example.ui

import com.example.core.adb.AdbTcpClient
import com.example.core.model.DeviceTelemetry
import com.example.core.model.TargetDisplaySnapshot
import com.example.data.DockPreferences
import com.example.data.DockSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Manages target device display snapshot capture, dirty-session persistence, and verified
 * display recovery across Wireless ADB disconnects and Android 11+ rotating ports.
 */
class DisplayRecoveryManager(
    private val scope: CoroutineScope,
    private val adbClient: AdbTcpClient,
    private val preferences: DockPreferences,
    private val currentSnapshotProvider: () -> TargetDisplaySnapshot?,
    private val onSnapshotUpdated: (TargetDisplaySnapshot?) -> Unit,
    private val onResettingChanged: (Boolean) -> Unit,
    private val onTelemetryUpdated: (DeviceTelemetry) -> Unit,
    private val logEvent: (category: String, message: String) -> Unit,
    private val appendShellOutput: (String) -> Unit,
    private val showBanner: (String) -> Unit
) {
    private val restoreMutex = Mutex()

    @Volatile
    var displayModifiedInCurrentSession: Boolean = false
        private set

    fun hasPendingDirtyDisplay(settings: DockSettings): Boolean =
        displayModifiedInCurrentSession || settings.dirtyDisplaySession

    /**
     * Called right after Wireless ADB connects or auto-reconnects.
     * Matches existing dirty snapshots by host (ignoring rotating Android 11+ ADB ports) so an
     * un-restored session never overwrites the original pre-connect settings. If auto-restore
     * is enabled and the host has a dirty display session, automatically restores & verifies it
     * before capturing a fresh clean baseline.
     */
    suspend fun onAdbConnected(endpoint: String, autoRestore: Boolean) {
        val currentSettings = preferences.settingsFlow.first()
        val existingSnap = TargetDisplaySnapshot.deserialize(currentSettings.preConnectDisplaySnapshotRaw)

        if (currentSettings.dirtyDisplaySession && existingSnap != null && matchesTarget(existingSnap, endpoint)) {
            onSnapshotUpdated(existingSnap)
            displayModifiedInCurrentSession = true
            appendShellOutput("Kept saved pre-connect display snapshot (${existingSnap.summaryLabel()})")

            if (autoRestore) {
                logEvent("ADB", "Detected un-restored dirty display on ${normalizeHost(endpoint)} — auto-recovering...")
                appendShellOutput("Auto-recovering target display from previous interrupted session...")
                val restored = restoreDisplay(
                    reason = "Reconnect recovery",
                    refreshTelemetryAfter = true,
                    showUserBanner = true
                )
                if (!restored) {
                    return
                }
            } else {
                return
            }
        }

        adbClient.captureDisplaySnapshot(endpoint).onSuccess { snap ->
            onSnapshotUpdated(snap)
            preferences.setPreConnectDisplaySnapshot(snap.serialize())
            logEvent("ADB", "Saved pre-connect screen settings (${snap.summaryLabel()})")
            appendShellOutput("Saved pre-connect display: ${snap.summaryLabel()}")
        }
    }

    /**
     * Marks the display session dirty BEFORE performing any display-modifying action
     * (such as turning the target screen off or applying virtual display overrides).
     */
    suspend fun markDisplayDirtyBeforeModification(endpoint: String?) {
        val currentSnap = currentSnapshotProvider()
        if (currentSnap == null && adbClient.isConnected() && !endpoint.isNullOrBlank()) {
            adbClient.captureDisplaySnapshot(endpoint).onSuccess { snap ->
                onSnapshotUpdated(snap)
                preferences.setPreConnectDisplaySnapshot(snap.serialize())
            }
        }
        displayModifiedInCurrentSession = true
        preferences.setDirtyDisplaySession(true)
    }

    /**
     * Restores target display settings with retries and readback verification.
     * Keeps `dirtyDisplaySession = true` if restoration or verification fails so a future
     * reconnect can automatically recover the device.
     */
    suspend fun restoreDisplay(
        reason: String,
        refreshTelemetryAfter: Boolean,
        showUserBanner: Boolean
    ): Boolean = restoreMutex.withLock {
        if (!adbClient.isConnected()) return false

        val endpoint = adbClient.connectedEndpoint.value
        val storedSnap = currentSnapshotProvider()
            ?: TargetDisplaySnapshot.deserialize(preferences.settingsFlow.first().preConnectDisplaySnapshotRaw)
        val activeSnapshot = storedSnap?.takeIf { matchesTarget(it, endpoint) }

        onResettingChanged(true)
        try {
            var lastError: String? = null
            for (attempt in 1..MAX_RESTORE_ATTEMPTS) {
                if (!adbClient.isConnected()) {
                    lastError = "ADB disconnected during display recovery"
                    break
                }
                val res = adbClient.restoreDisplaySnapshot(activeSnapshot)
                if (res.isSuccess) {
                    delay(180L)
                    val verified = adbClient.verifyDisplayMatchesSnapshot(activeSnapshot)
                    if (verified) {
                        displayModifiedInCurrentSession = false
                        preferences.setDirtyDisplaySession(false)
                        val summary = activeSnapshot?.summaryLabel()
                        val msg = if (summary != null) {
                            "Screen restored to pre-connect ($summary)"
                        } else {
                            "Target screen reset to defaults"
                        }
                        logEvent("ADB", "$reason: $msg")
                        appendShellOutput("$reason -> $msg")
                        if (showUserBanner) {
                            showBanner(msg)
                        }
                        if (refreshTelemetryAfter && adbClient.isConnected()) {
                            val telemetry = adbClient.fetchDeviceTelemetry()
                            onTelemetryUpdated(telemetry)
                        }
                        return true
                    } else {
                        lastError = "Display settings readback did not match snapshot (attempt $attempt/$MAX_RESTORE_ATTEMPTS)"
                        appendShellOutput(lastError)
                    }
                } else {
                    lastError = res.exceptionOrNull()?.message ?: "Unable to reset target display"
                    appendShellOutput("reset attempt $attempt/$MAX_RESTORE_ATTEMPTS failed: $lastError")
                }

                if (attempt < MAX_RESTORE_ATTEMPTS) {
                    delay(250L * attempt)
                }
            }

            val failureMsg = lastError ?: "Display recovery could not be verified"
            logEvent("ADB", "$reason failed: $failureMsg (dirty flag preserved for retry)")
            if (showUserBanner) {
                showBanner("Reset failed: $failureMsg")
            }
            return false
        } finally {
            onResettingChanged(false)
        }
    }

    fun resetTargetDisplayManual() {
        if (!adbClient.isConnected()) {
            showBanner("Connect Wireless ADB first to reset target display")
            return
        }
        scope.launch(Dispatchers.IO) {
            restoreDisplay(
                reason = "Manual reset",
                refreshTelemetryAfter = true,
                showUserBanner = true
            )
        }
    }

    fun clearSavedDisplaySnapshot() {
        scope.launch(Dispatchers.IO) {
            displayModifiedInCurrentSession = false
            preferences.setPreConnectDisplaySnapshot("")
            preferences.setDirtyDisplaySession(false)
            onSnapshotUpdated(null)
            showBanner("Cleared saved screen snapshot")
        }
    }

    fun clearSessionDirtyFlag() {
        displayModifiedInCurrentSession = false
    }

    companion object {
        private const val MAX_RESTORE_ATTEMPTS = 3

        fun normalizeHost(endpoint: String?): String =
            endpoint?.trim()?.substringBefore(":")?.lowercase().orEmpty()

        fun matchesTarget(snapshot: TargetDisplaySnapshot, endpoint: String?): Boolean {
            if (endpoint.isNullOrBlank()) return true
            if (snapshot.endpoint == endpoint) return true
            val snapHost = normalizeHost(snapshot.endpoint)
            val targetHost = normalizeHost(endpoint)
            return snapHost.isNotBlank() && snapHost == targetHost
        }
    }
}
