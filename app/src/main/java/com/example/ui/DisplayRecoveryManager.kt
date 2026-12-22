package com.example.ui

import com.example.core.adb.AdbDisplayOperations
import com.example.core.adb.AdbTcpClient
import com.example.core.model.AppliedDisplayState
import com.example.core.model.CurrentDisplayState
import com.example.core.model.DeviceTelemetry
import com.example.core.model.DisplayProperty
import com.example.core.model.DisplayPropertyOutcome
import com.example.core.model.DisplayRecoveryJournal
import com.example.core.model.DisplayRecoveryResult
import com.example.core.model.DisplayRecoveryStatus
import com.example.core.model.IdentityMatchResult
import com.example.core.model.RecoveryCodec
import com.example.core.model.SavedDeviceProfile
import com.example.core.model.TargetDeviceIdentity
import com.example.core.model.TargetDisplaySnapshot
import com.example.data.DockPreferences
import com.example.data.DockSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * Storage contract for display recovery state so [DisplayRecoveryManager] runs identically
 * against DataStore in production and an in-memory fake in JVM unit tests.
 */
interface DisplayRecoveryStore {
    suspend fun loadJournalRaw(): String
    suspend fun saveJournalRaw(raw: String)
    suspend fun loadLegacySnapshotRaw(): String
    suspend fun saveLegacySnapshotRaw(raw: String)
    suspend fun isDirtyFlagSet(): Boolean
    suspend fun setDirtyFlag(dirty: Boolean)
    suspend fun loadRestorePowerPreference(): Boolean
}

class DockPreferencesDisplayRecoveryStore(
    private val preferences: DockPreferences
) : DisplayRecoveryStore {
    override suspend fun loadJournalRaw(): String =
        preferences.settingsFlow.first().displayRecoveryJournalRaw

    override suspend fun saveJournalRaw(raw: String) {
        preferences.setDisplayRecoveryJournal(raw)
    }

    override suspend fun loadLegacySnapshotRaw(): String =
        preferences.settingsFlow.first().preConnectDisplaySnapshotRaw

    override suspend fun saveLegacySnapshotRaw(raw: String) {
        preferences.setPreConnectDisplaySnapshot(raw)
    }

    override suspend fun isDirtyFlagSet(): Boolean =
        preferences.settingsFlow.first().dirtyDisplaySession

    override suspend fun setDirtyFlag(dirty: Boolean) {
        preferences.setDirtyDisplaySession(dirty)
    }

    override suspend fun loadRestorePowerPreference(): Boolean =
        preferences.settingsFlow.first().restoreOriginalPowerState
}

/**
 * UI-ready snapshot of the display recovery state for the active target and full multi-device journal.
 */
data class DisplayRecoveryUiState(
    val status: DisplayRecoveryStatus = DisplayRecoveryStatus.ORIGINAL,
    val activeIdentity: TargetDeviceIdentity? = null,
    val activeSnapshot: TargetDisplaySnapshot? = null,
    val activeLiveState: CurrentDisplayState? = null,
    val journal: DisplayRecoveryJournal = DisplayRecoveryJournal(),
    val lastResult: DisplayRecoveryResult? = null,
    val conflictProperties: List<DisplayProperty> = emptyList(),
    val unsupportedReasons: List<String> = emptyList(),
    val identityMatch: IdentityMatchResult = IdentityMatchResult.NO_IDENTITY,
    val isResetting: Boolean = false,
    val queuedForReconnect: Boolean = false
) {
    val pendingCount: Int get() = journal.dirtySnapshots().size

    /**
     * Resolves the most relevant saved snapshot for a specific Paired/Saved device profile.
     */
    fun snapshotForProfile(profile: SavedDeviceProfile): TargetDisplaySnapshot? {
        val activeSnap = activeSnapshot
        if (activeSnap != null && profileMatchesIdentity(profile, activeSnap.resolvedIdentity())) {
            return activeSnap
        }
        return journal.snapshots.values.firstOrNull { snap ->
            profileMatchesIdentity(profile, snap.resolvedIdentity())
        }
    }

    fun isProfileConnected(profile: SavedDeviceProfile, connectedEndpoint: String?): Boolean {
        val active = activeIdentity
        if (active != null && profileMatchesIdentity(profile, active)) return true
        if (connectedEndpoint.isNullOrBlank()) return false
        val host = RecoveryCodec.parseHostAndPort(connectedEndpoint).first
        return profile.adbHost.isNotBlank() && profile.adbHost.equals(host, ignoreCase = true)
    }

    companion object {
        private fun profileMatchesIdentity(
            profile: SavedDeviceProfile,
            identity: TargetDeviceIdentity
        ): Boolean {
            if (profile.hardwareId.isNotBlank()) {
                if (identity.adbSerial.isNotBlank() &&
                    profile.hardwareId.equals(identity.adbSerial, ignoreCase = true)
                ) return true
                if (identity.androidId.isNotBlank() &&
                    profile.hardwareId.equals(identity.androidId, ignoreCase = true)
                ) return true
            }
            if (profile.adbHost.isNotBlank() && identity.hostIp.isNotBlank() &&
                profile.adbHost.equals(identity.hostIp, ignoreCase = true)
            ) {
                return true
            }
            return profile.legacyEndpointKeys.any { key ->
                val host = RecoveryCodec.parseHostAndPort(key).first
                identity.hostIp.isNotBlank() && host.equals(identity.hostIp, ignoreCase = true)
            }
        }
    }
}

/**
 * Manages target device display snapshot capture, persistent multi-device/multi-display recovery
 * journal, strict device identity verification, external change conflict detection, and verified
 * per-property restoration with retry backoff across Wireless ADB disconnects and rotating ports.
 */
class DisplayRecoveryManager(
    private val scope: CoroutineScope,
    private val adbOps: AdbDisplayOperations,
    private val store: DisplayRecoveryStore,
    private val currentSnapshotProvider: () -> TargetDisplaySnapshot?,
    private val onSnapshotUpdated: (TargetDisplaySnapshot?) -> Unit,
    private val onResettingChanged: (Boolean) -> Unit,
    private val onTelemetryUpdated: (DeviceTelemetry) -> Unit,
    private val logEvent: (category: String, message: String) -> Unit,
    private val appendShellOutput: (String) -> Unit,
    private val showBanner: (String) -> Unit,
    private val retryDelaysMs: List<Long> = DEFAULT_RETRY_DELAYS_MS,
    private val verifyReadbackDelayMs: Long = DEFAULT_VERIFY_DELAY_MS,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    /**
     * Secondary constructor preserving existing [DockViewModel] call sites without duplication.
     */
    constructor(
        scope: CoroutineScope,
        adbClient: AdbTcpClient,
        preferences: DockPreferences,
        currentSnapshotProvider: () -> TargetDisplaySnapshot?,
        onSnapshotUpdated: (TargetDisplaySnapshot?) -> Unit,
        onResettingChanged: (Boolean) -> Unit,
        onTelemetryUpdated: (DeviceTelemetry) -> Unit,
        logEvent: (category: String, message: String) -> Unit,
        appendShellOutput: (String) -> Unit,
        showBanner: (String) -> Unit
    ) : this(
        scope = scope,
        adbOps = adbClient,
        store = DockPreferencesDisplayRecoveryStore(preferences),
        currentSnapshotProvider = currentSnapshotProvider,
        onSnapshotUpdated = onSnapshotUpdated,
        onResettingChanged = onResettingChanged,
        onTelemetryUpdated = onTelemetryUpdated,
        logEvent = logEvent,
        appendShellOutput = appendShellOutput,
        showBanner = showBanner
    )

    private val deviceLocks = ConcurrentHashMap<String, Mutex>()
    private val journalMutex = Mutex()
    private val _recoveryState = MutableStateFlow(DisplayRecoveryUiState())
    val recoveryState: StateFlow<DisplayRecoveryUiState> = _recoveryState.asStateFlow()

    @Volatile
    private var cachedJournal: DisplayRecoveryJournal = DisplayRecoveryJournal()

    @Volatile
    var displayModifiedInCurrentSession: Boolean = false
        private set

    fun hasPendingDirtyDisplay(settings: DockSettings): Boolean =
        displayModifiedInCurrentSession ||
            settings.dirtyDisplaySession ||
            cachedJournal.dirtySnapshots().isNotEmpty()

    private fun lockFor(key: String): Mutex =
        deviceLocks.computeIfAbsent(key.ifBlank { "default" }) { Mutex() }

    /**
     * Loads the persisted journal and safely migrates any legacy v1 pipe-delimited snapshot.
     */
    suspend fun loadJournal(): DisplayRecoveryJournal = journalMutex.withLock {
        val rawJournal = store.loadJournalRaw()
        var journal = DisplayRecoveryJournal.deserialize(rawJournal)

        val legacyRaw = store.loadLegacySnapshotRaw()
        val legacySnap = TargetDisplaySnapshot.deserialize(legacyRaw)
        val legacyDirty = store.isDirtyFlagSet()
        if (legacySnap != null) {
            val migrated = if (legacyDirty && !legacySnap.dirty) legacySnap.copy(dirty = true) else legacySnap
            val key = migrated.journalKey()
            if (!journal.snapshots.containsKey(key)) {
                journal = journal.upsert(migrated)
                store.saveJournalRaw(journal.serialize())
                logEvent("ADB", "Migrated saved display snapshot (${migrated.summaryLabel()})")
            }
        }

        cachedJournal = journal
        val active = currentSnapshotProvider() ?: journal.dirtySnapshots().firstOrNull()
            ?: journal.snapshots.values.firstOrNull()
        _recoveryState.value = _recoveryState.value.copy(
            journal = journal,
            activeSnapshot = active,
            lastResult = active?.lastResult,
            status = deriveStatusFromSnapshot(active),
            unsupportedReasons = active?.commandSupport?.unsupportedReasons.orEmpty(),
            queuedForReconnect = journal.dirtySnapshots().isNotEmpty() && !adbOps.isConnected()
        )
        journal
    }

    private suspend fun persistJournalLocked(journal: DisplayRecoveryJournal, activeSnap: TargetDisplaySnapshot?) {
        cachedJournal = journal
        store.saveJournalRaw(journal.serialize())
        val anyDirty = journal.dirtySnapshots().isNotEmpty()
        store.setDirtyFlag(anyDirty)
        if (activeSnap != null) {
            store.saveLegacySnapshotRaw(activeSnap.serialize())
            onSnapshotUpdated(activeSnap)
        } else if (journal.snapshots.isEmpty()) {
            store.saveLegacySnapshotRaw("")
            onSnapshotUpdated(null)
        }
    }

    private suspend fun updateJournal(transform: (DisplayRecoveryJournal) -> Pair<DisplayRecoveryJournal, TargetDisplaySnapshot?>) {
        journalMutex.withLock {
            val (next, active) = transform(cachedJournal)
            persistJournalLocked(next, active)
        }
    }

    private fun deriveStatusFromSnapshot(snap: TargetDisplaySnapshot?): DisplayRecoveryStatus {
        if (snap == null) return DisplayRecoveryStatus.ORIGINAL
        if (!snap.commandSupport.isCoreDisplayRecoverySupported) return DisplayRecoveryStatus.UNSUPPORTED
        if (snap.lastResult?.status == DisplayRecoveryStatus.RESTORATION_FAILED && snap.dirty) {
            return DisplayRecoveryStatus.RESTORATION_FAILED
        }
        if (snap.lastResult?.status == DisplayRecoveryStatus.EXTERNAL_CHANGE_DETECTED && snap.dirty) {
            return DisplayRecoveryStatus.EXTERNAL_CHANGE_DETECTED
        }
        if (snap.dirty) {
            return if (adbOps.isConnected()) DisplayRecoveryStatus.MODIFIED
            else DisplayRecoveryStatus.RESTORATION_PENDING
        }
        return DisplayRecoveryStatus.ORIGINAL
    }

    /**
     * Called right after Wireless ADB connects or auto-reconnects.
     * Queries persistent device identity (serial, android_id, fingerprint) to safely match
     * snapshots across rotating Android 11+ wireless debugging ports and DHCP changes.
     * Refuses automatic restoration when identity cannot be confidently verified or conflicts.
     */
    suspend fun onAdbConnected(
        endpoint: String,
        autoRestore: Boolean,
        displayId: Int = 0
    ) {
        val journal = loadJournal()
        val identity = adbOps.queryDeviceIdentity(endpoint, displayId)
            .getOrElse { TargetDeviceIdentity.fromEndpoint(endpoint, displayId) }
        val deviceLock = lockFor(identity.stableKey())

        deviceLock.withLock {
            val (matchedSnap, matchResult) = journal.findForIdentity(identity)
            val liveState = adbOps.queryCurrentDisplayState(endpoint, displayId).getOrNull()

            if (matchedSnap != null && matchedSnap.dirty) {
                when (matchResult) {
                    IdentityMatchResult.VERIFIED -> {
                        // Update endpoint/port while keeping original snapshot values intact.
                        val updatedIdentity = mergeIdentities(matchedSnap.resolvedIdentity(), identity)
                        val refreshedSnap = matchedSnap.copy(
                            endpoint = endpoint,
                            deviceIdentity = updatedIdentity
                        )
                        updateJournal { j -> j.upsert(refreshedSnap) to refreshedSnap }
                        displayModifiedInCurrentSession = true

                        // Detect external changes before auto-restoring so we never clobber user tweaks.
                        val externalDiffs = liveState?.let { refreshedSnap.matchesExternalChange(it) }.orEmpty()
                        if (externalDiffs.isNotEmpty()) {
                            val result = DisplayRecoveryResult(
                                timestampMs = clockMs(),
                                status = DisplayRecoveryStatus.EXTERNAL_CHANGE_DETECTED,
                                reason = "Reconnect check",
                                summary = "External changes detected in: ${externalDiffs.joinToString { it.label }}"
                            )
                            val conflictSnap = refreshedSnap.copy(lastResult = result)
                            updateJournal { j -> j.upsert(conflictSnap) to conflictSnap }
                            _recoveryState.value = DisplayRecoveryUiState(
                                status = DisplayRecoveryStatus.EXTERNAL_CHANGE_DETECTED,
                                activeIdentity = updatedIdentity,
                                activeSnapshot = conflictSnap,
                                activeLiveState = liveState,
                                journal = cachedJournal,
                                lastResult = result,
                                conflictProperties = externalDiffs,
                                unsupportedReasons = conflictSnap.commandSupport.unsupportedReasons,
                                identityMatch = IdentityMatchResult.VERIFIED
                            )
                            logEvent("ADB", "External display change detected on ${updatedIdentity.displayLabel()} — skipped auto-restore")
                            appendShellOutput("External change detected (${externalDiffs.joinToString { it.label }}); use Force Restore in Device Info to revert.")
                            return@withLock
                        }

                        val effectiveSupport = liveState?.commandSupport ?: refreshedSnap.commandSupport
                        if (!effectiveSupport.isCoreDisplayRecoverySupported) {
                            val unsupportedSnap = refreshedSnap.copy(commandSupport = effectiveSupport)
                            updateJournal { j -> j.upsert(unsupportedSnap) to unsupportedSnap }
                            _recoveryState.value = DisplayRecoveryUiState(
                                status = DisplayRecoveryStatus.UNSUPPORTED,
                                activeIdentity = updatedIdentity,
                                activeSnapshot = unsupportedSnap,
                                activeLiveState = liveState,
                                journal = cachedJournal,
                                unsupportedReasons = effectiveSupport.unsupportedReasons,
                                identityMatch = IdentityMatchResult.VERIFIED
                            )
                            return@withLock
                        }

                        if (autoRestore) {
                            logEvent("ADB", "Verified dirty snapshot for ${updatedIdentity.displayLabel()} — auto-recovering...")
                            appendShellOutput("Auto-recovering target display from previous interrupted session...")
                            val restorePower = store.loadRestorePowerPreference()
                            val restored = restoreDisplayInternal(
                                targetIdentity = updatedIdentity,
                                snapshot = refreshedSnap,
                                reason = "Reconnect recovery",
                                refreshTelemetryAfter = true,
                                showUserBanner = true,
                                forceOverwriteExternal = false,
                                restorePowerState = restorePower
                            )
                            if (!restored) {
                                return@withLock
                            }
                        } else {
                            _recoveryState.value = DisplayRecoveryUiState(
                                status = DisplayRecoveryStatus.RESTORATION_PENDING,
                                activeIdentity = updatedIdentity,
                                activeSnapshot = refreshedSnap,
                                activeLiveState = liveState,
                                journal = cachedJournal,
                                lastResult = refreshedSnap.lastResult,
                                unsupportedReasons = refreshedSnap.commandSupport.unsupportedReasons,
                                identityMatch = IdentityMatchResult.VERIFIED,
                                queuedForReconnect = false
                            )
                            return@withLock
                        }
                    }

                    IdentityMatchResult.CONFLICTING_DEVICE,
                    IdentityMatchResult.IP_MISMATCH_UNVERIFIED,
                    IdentityMatchResult.NO_IDENTITY -> {
                        val reasonMsg = when (matchResult) {
                            IdentityMatchResult.CONFLICTING_DEVICE ->
                                "Saved snapshot at this IP belongs to a different device (${matchedSnap.resolvedIdentity().displayLabel()}). Auto-restore blocked."
                            IdentityMatchResult.NO_IDENTITY ->
                                "Legacy snapshot has no verified device identity. Open Device Info to confirm before restoring."
                            else ->
                                "Device identity could not be confidently verified. Auto-restore blocked."
                        }
                        val result = DisplayRecoveryResult(
                            timestampMs = clockMs(),
                            status = DisplayRecoveryStatus.UNVERIFIED_DEVICE,
                            reason = "Identity check",
                            summary = reasonMsg
                        )
                        _recoveryState.value = DisplayRecoveryUiState(
                            status = DisplayRecoveryStatus.UNVERIFIED_DEVICE,
                            activeIdentity = identity,
                            activeSnapshot = matchedSnap,
                            activeLiveState = liveState,
                            journal = cachedJournal,
                            lastResult = result,
                            unsupportedReasons = liveState?.commandSupport?.unsupportedReasons.orEmpty(),
                            identityMatch = matchResult
                        )
                        logEvent("ADB", reasonMsg)
                        appendShellOutput(reasonMsg)
                        return@withLock
                    }
                }
            }

            // Clean session: capture fresh baseline snapshot for this verified device/display.
            adbOps.captureDisplaySnapshot(endpoint, displayId, identity).onSuccess { snap ->
                val cleanSnap = snap.copy(dirty = false)
                updateJournal { j ->
                    // Remove any old key for this same verified device+display only if clean.
                    var updated = j
                    if (matchedSnap != null && !matchedSnap.dirty &&
                        matchResult == IdentityMatchResult.VERIFIED &&
                        matchedSnap.journalKey() != cleanSnap.journalKey()
                    ) {
                        updated = updated.remove(matchedSnap.journalKey())
                    }
                    updated.upsert(cleanSnap) to cleanSnap
                }
                displayModifiedInCurrentSession = false
                val status = if (cleanSnap.commandSupport.isCoreDisplayRecoverySupported) {
                    DisplayRecoveryStatus.ORIGINAL
                } else {
                    DisplayRecoveryStatus.UNSUPPORTED
                }
                _recoveryState.value = DisplayRecoveryUiState(
                    status = status,
                    activeIdentity = cleanSnap.resolvedIdentity(),
                    activeSnapshot = cleanSnap,
                    activeLiveState = liveState,
                    journal = cachedJournal,
                    unsupportedReasons = cleanSnap.commandSupport.unsupportedReasons,
                    identityMatch = IdentityMatchResult.VERIFIED
                )
                logEvent("ADB", "Saved pre-connect screen settings (${cleanSnap.summaryLabel()})")
                appendShellOutput("Saved pre-connect display: ${cleanSnap.summaryLabel()}")
            }
        }
    }

    /**
     * Marks the active display session dirty BEFORE performing any display-modifying action.
     * Never overwrites an existing original snapshot while already in a dirty session so
     * consecutive resolution/density edits always roll back to the true original state.
     */
    suspend fun markDisplayDirtyBeforeModification(endpoint: String?, displayId: Int = 0) {
        val activeId = _recoveryState.value.activeIdentity
            ?: if (!endpoint.isNullOrBlank() && adbOps.isConnected()) {
                adbOps.queryDeviceIdentity(endpoint, displayId)
                    .getOrElse { TargetDeviceIdentity.fromEndpoint(endpoint, displayId) }
            } else {
                TargetDeviceIdentity.fromEndpoint(endpoint, displayId)
            }
        val lock = lockFor(activeId.stableKey())

        lock.withLock {
            val currentSnap = resolveActiveSnapshot(activeId)
            val baselineSnap = when {
                currentSnap != null && currentSnap.dirty -> currentSnap
                currentSnap != null -> currentSnap.copy(dirty = true)
                adbOps.isConnected() && !endpoint.isNullOrBlank() -> {
                    adbOps.captureDisplaySnapshot(endpoint, displayId, activeId)
                        .getOrNull()
                        ?.copy(dirty = true)
                }
                else -> null
            }

            if (baselineSnap != null) {
                // Only capture baseline if it wasn't already dirty; preserve original values.
                updateJournal { j -> j.upsert(baselineSnap) to baselineSnap }
                val status = if (!baselineSnap.commandSupport.isCoreDisplayRecoverySupported) {
                    DisplayRecoveryStatus.UNSUPPORTED
                } else {
                    DisplayRecoveryStatus.MODIFIED
                }
                _recoveryState.value = _recoveryState.value.copy(
                    status = status,
                    activeIdentity = baselineSnap.resolvedIdentity(),
                    activeSnapshot = baselineSnap,
                    journal = cachedJournal,
                    unsupportedReasons = baselineSnap.commandSupport.unsupportedReasons,
                    queuedForReconnect = !adbOps.isConnected()
                )
            } else {
                store.setDirtyFlag(true)
            }
            displayModifiedInCurrentSession = true
        }
    }

    /**
     * Records the last display state successfully applied by DockLink so subsequent
     * external modifications by the user or OEM system can be accurately detected.
     */
    suspend fun recordAppliedDisplayState(
        endpoint: String?,
        displayId: Int = 0,
        overrideSize: String? = UNSET_STRING,
        overrideDensity: Int? = UNSET_INT,
        overlayDisplayDevices: String? = UNSET_STRING,
        displayPowerOn: Boolean? = null
    ) {
        val activeId = _recoveryState.value.activeIdentity
            ?: TargetDeviceIdentity.fromEndpoint(endpoint, displayId)
        val lock = lockFor(activeId.stableKey())

        lock.withLock {
            val currentSnap = resolveActiveSnapshot(activeId) ?: return@withLock
            val prev = currentSnap.lastAppliedState
            val nextSize = if (overrideSize === UNSET_STRING) prev?.overrideSize ?: currentSnap.overrideSize else overrideSize
            val nextDensity = if (overrideDensity == UNSET_INT) prev?.overrideDensity ?: currentSnap.overrideDensity else overrideDensity
            val nextOverlay = if (overlayDisplayDevices === UNSET_STRING) prev?.overlayDisplayDevices ?: currentSnap.overlayDisplayDevices else overlayDisplayDevices
            val nextPower = displayPowerOn ?: prev?.displayPowerOn ?: currentSnap.displayPowerOn

            val applied = AppliedDisplayState(
                overrideSize = nextSize,
                overrideDensity = nextDensity,
                overlayDisplayDevices = nextOverlay,
                accelerometerRotation = prev?.accelerometerRotation ?: currentSnap.accelerometerRotation,
                userRotation = prev?.userRotation ?: currentSnap.userRotation,
                displayPowerOn = nextPower,
                appliedAtMs = clockMs()
            )
            val updated = currentSnap.copy(dirty = true, lastAppliedState = applied)
            updateJournal { j -> j.upsert(updated) to updated }
            displayModifiedInCurrentSession = true
            _recoveryState.value = _recoveryState.value.copy(
                status = DisplayRecoveryStatus.MODIFIED,
                activeSnapshot = updated,
                journal = cachedJournal,
                conflictProperties = emptyList()
            )
        }
    }

    /**
     * Restores target display settings with per-device locking, external change detection,
     * independent per-property restoration, selective retries with increasing delays, and
     * readback verification. Never attempts remote shell calls while disconnected.
     */
    suspend fun restoreDisplay(
        reason: String,
        refreshTelemetryAfter: Boolean,
        showUserBanner: Boolean,
        forceOverwriteExternal: Boolean = false,
        restorePowerState: Boolean? = null,
        displayId: Int = 0
    ): Boolean {
        if (!adbOps.isConnected()) {
            queueOfflinePending(reason, displayId)
            return false
        }

        val endpoint = adbOps.connectedEndpoint.value.orEmpty()
        val liveIdentity = adbOps.queryDeviceIdentity(endpoint, displayId).getOrElse {
            _recoveryState.value.activeIdentity
                ?.takeIf { it.displayId == displayId && it.endpoint() == endpoint }
                ?: TargetDeviceIdentity.fromEndpoint(endpoint, displayId)
        }
        val lock = lockFor(liveIdentity.stableKey())

        return lock.withLock {
            val (matchedSnap, matchResult) = cachedJournal.findForIdentity(liveIdentity)
            val candidateSnap = matchedSnap ?: currentSnapshotProvider()?.takeIf { it.displayId == displayId }
            val effectiveMatch = if (candidateSnap == null) IdentityMatchResult.NO_IDENTITY
            else candidateSnap.resolvedIdentity().matchesForAutoRestore(liveIdentity)

            if (candidateSnap != null && !forceOverwriteExternal &&
                effectiveMatch != IdentityMatchResult.VERIFIED
            ) {
                val msg = if (effectiveMatch == IdentityMatchResult.CONFLICTING_DEVICE) {
                    "Connected device does not match saved snapshot (${candidateSnap.resolvedIdentity().displayLabel()})."
                } else {
                    "Device identity is unverified; confirm manual restore in Device Info."
                }
                val result = DisplayRecoveryResult(
                    timestampMs = clockMs(),
                    status = DisplayRecoveryStatus.UNVERIFIED_DEVICE,
                    reason = reason,
                    summary = msg,
                    error = msg
                )
                _recoveryState.value = _recoveryState.value.copy(
                    status = DisplayRecoveryStatus.UNVERIFIED_DEVICE,
                    activeIdentity = liveIdentity,
                    activeSnapshot = candidateSnap,
                    lastResult = result,
                    identityMatch = effectiveMatch
                )
                if (showUserBanner) showBanner(msg)
                return@withLock false
            }

            val powerPref = restorePowerState ?: store.loadRestorePowerPreference()
            restoreDisplayInternal(
                targetIdentity = liveIdentity,
                snapshot = candidateSnap,
                reason = reason,
                refreshTelemetryAfter = refreshTelemetryAfter,
                showUserBanner = showUserBanner,
                forceOverwriteExternal = forceOverwriteExternal,
                restorePowerState = powerPref
            )
        }
    }

    private suspend fun queueOfflinePending(reason: String, displayId: Int) {
        val active = currentSnapshotProvider() ?: _recoveryState.value.activeSnapshot
        val result = DisplayRecoveryResult(
            timestampMs = clockMs(),
            status = DisplayRecoveryStatus.RESTORATION_PENDING,
            reason = reason,
            summary = "Disconnected — recovery queued until an authorized connection returns."
        )
        if (active != null && active.dirty) {
            val updated = active.copy(lastResult = result)
            updateJournal { j -> j.upsert(updated) to updated }
        }
        _recoveryState.value = _recoveryState.value.copy(
            status = DisplayRecoveryStatus.RESTORATION_PENDING,
            lastResult = result,
            queuedForReconnect = true
        )
        logEvent("ADB", "$reason queued offline (displayId=$displayId)")
    }

    private suspend fun restoreDisplayInternal(
        targetIdentity: TargetDeviceIdentity,
        snapshot: TargetDisplaySnapshot?,
        reason: String,
        refreshTelemetryAfter: Boolean,
        showUserBanner: Boolean,
        forceOverwriteExternal: Boolean,
        restorePowerState: Boolean
    ): Boolean {
        if (!adbOps.isConnected()) {
            queueOfflinePending(reason, targetIdentity.displayId)
            return false
        }

        val support = snapshot?.commandSupport
            ?: adbOps.queryCurrentDisplayState(targetIdentity.endpoint(), targetIdentity.displayId)
                .getOrNull()?.commandSupport
            ?: com.example.core.model.DisplayCommandSupport()

        if (!support.isCoreDisplayRecoverySupported) {
            val msg = "Display recovery commands are unsupported on this target."
            val result = DisplayRecoveryResult(
                timestampMs = clockMs(),
                status = DisplayRecoveryStatus.UNSUPPORTED,
                reason = reason,
                summary = msg,
                error = msg
            )
            _recoveryState.value = _recoveryState.value.copy(
                status = DisplayRecoveryStatus.UNSUPPORTED,
                lastResult = result,
                unsupportedReasons = support.unsupportedReasons
            )
            logEvent("ADB", "$reason skipped: $msg")
            if (showUserBanner) showBanner(msg)
            return false
        }

        // Check for external modifications before overwriting.
        if (snapshot != null && !forceOverwriteExternal && snapshot.dirty) {
            val live = adbOps.queryCurrentDisplayState(targetIdentity.endpoint(), snapshot.displayId).getOrNull()
            val diffs = live?.let { snapshot.matchesExternalChange(it) }.orEmpty()
            if (diffs.isNotEmpty()) {
                val msg = "External changes detected (${diffs.joinToString { it.label }}). Tap Force Restore to revert."
                val result = DisplayRecoveryResult(
                    timestampMs = clockMs(),
                    status = DisplayRecoveryStatus.EXTERNAL_CHANGE_DETECTED,
                    reason = reason,
                    summary = msg
                )
                val updated = snapshot.copy(lastResult = result)
                updateJournal { j -> j.upsert(updated) to updated }
                _recoveryState.value = _recoveryState.value.copy(
                    status = DisplayRecoveryStatus.EXTERNAL_CHANGE_DETECTED,
                    activeIdentity = targetIdentity,
                    activeSnapshot = updated,
                    activeLiveState = live,
                    journal = cachedJournal,
                    lastResult = result,
                    conflictProperties = diffs
                )
                logEvent("ADB", "$reason paused: $msg")
                if (showUserBanner) showBanner(msg)
                return false
            }
        }

        val allProperties = buildSet {
            if (support.overlaySupported) add(DisplayProperty.OVERLAY)
            if (support.sizeSupported) add(DisplayProperty.SIZE)
            if (support.densitySupported) add(DisplayProperty.DENSITY)
            if (support.rotationSupported &&
                (snapshot?.accelerometerRotation != null || snapshot?.userRotation != null)
            ) {
                add(DisplayProperty.ROTATION)
            }
            if (restorePowerState && support.powerSupported && snapshot?.displayPowerOn != null) {
                add(DisplayProperty.POWER)
            }
        }

        var pendingProperties = allProperties.toMutableSet()
        val latestOutcomes = linkedMapOf<DisplayProperty, DisplayPropertyOutcome>()

        onResettingChanged(true)
        _recoveryState.value = _recoveryState.value.copy(isResetting = true)
        try {
            var lastError: String? = null
            val maxAttempts = retryDelaysMs.size.coerceAtLeast(1)

            for (attempt in 1..maxAttempts) {
                if (!adbOps.isConnected()) {
                    lastError = "ADB disconnected during display recovery"
                    break
                }

                val restoreRes = adbOps.restoreDisplayProperties(
                    snapshot = snapshot,
                    properties = pendingProperties,
                    restorePowerState = restorePowerState,
                    displayId = snapshot?.displayId ?: targetIdentity.displayId
                )

                val commandFailedProps = mutableSetOf<DisplayProperty>()
                restoreRes.onSuccess { outcomes ->
                    for (outcome in outcomes) {
                        latestOutcomes[outcome.property] = outcome
                        if (!outcome.success) {
                            commandFailedProps += outcome.property
                            lastError = outcome.error ?: "Failed to restore ${outcome.property.label}"
                        }
                    }
                }.onFailure { err ->
                    lastError = err.message ?: "Unable to reset target display"
                    commandFailedProps += pendingProperties
                }

                val toVerify = pendingProperties - commandFailedProps
                if (toVerify.isNotEmpty() && adbOps.isConnected()) {
                    if (verifyReadbackDelayMs > 0L) delay(verifyReadbackDelayMs)
                    val verifyRes = adbOps.verifyDisplayProperties(
                        snapshot = snapshot,
                        properties = toVerify,
                        verifyPowerState = restorePowerState,
                        displayId = snapshot?.displayId ?: targetIdentity.displayId
                    )
                    verifyRes.onSuccess { vOutcomes ->
                        for (vo in vOutcomes) {
                            latestOutcomes[vo.property] = vo
                            if (vo.success) {
                                pendingProperties.remove(vo.property)
                            } else {
                                lastError = vo.error ?: "Readback mismatch for ${vo.property.label}"
                            }
                        }
                    }.onFailure { err ->
                        lastError = err.message ?: "Readback verification failed"
                    }
                }

                if (pendingProperties.isEmpty()) {
                    val summary = snapshot?.summaryLabel()
                    val msg = if (summary != null) {
                        "Screen restored ($summary)"
                    } else {
                        "Target screen reset to defaults"
                    }
                    val result = DisplayRecoveryResult(
                        timestampMs = clockMs(),
                        status = DisplayRecoveryStatus.ORIGINAL,
                        reason = reason,
                        summary = msg,
                        outcomes = latestOutcomes.values.toList()
                    )
                    if (snapshot != null) {
                        val cleaned = snapshot.copy(
                            dirty = false,
                            lastAppliedState = null,
                            lastResult = result
                        )
                        updateJournal { j -> j.upsert(cleaned) to cleaned }
                        displayModifiedInCurrentSession = cachedJournal.dirtySnapshots().isNotEmpty()
                        _recoveryState.value = _recoveryState.value.copy(
                            status = DisplayRecoveryStatus.ORIGINAL,
                            activeIdentity = targetIdentity,
                            activeSnapshot = cleaned,
                            journal = cachedJournal,
                            lastResult = result,
                            conflictProperties = emptyList(),
                            queuedForReconnect = false
                        )
                    } else {
                        displayModifiedInCurrentSession = cachedJournal.dirtySnapshots().isNotEmpty()
                        _recoveryState.value = _recoveryState.value.copy(
                            status = DisplayRecoveryStatus.ORIGINAL,
                            lastResult = result,
                            conflictProperties = emptyList(),
                            queuedForReconnect = false
                        )
                    }
                    logEvent("ADB", "$reason: $msg")
                    appendShellOutput("$reason -> $msg")
                    if (showUserBanner) showBanner(msg)
                    if (refreshTelemetryAfter && adbOps.isConnected()) {
                        onTelemetryUpdated(adbOps.fetchDeviceTelemetry())
                    }
                    return true
                }

                // Keep only failed properties for the next retry attempt!
                if (attempt < maxAttempts) {
                    val delayMs = retryDelaysMs.getOrElse(attempt - 1) { 600L }
                    appendShellOutput(
                        "Retry $attempt/$maxAttempts pending for: ${pendingProperties.joinToString { it.label }} (waiting ${delayMs}ms)"
                    )
                    if (delayMs > 0L) delay(delayMs)
                }
            }

            val failureMsg = lastError ?: "Display recovery could not be verified"
            val resultStatus = if (!adbOps.isConnected()) {
                DisplayRecoveryStatus.RESTORATION_PENDING
            } else {
                DisplayRecoveryStatus.RESTORATION_FAILED
            }
            val result = DisplayRecoveryResult(
                timestampMs = clockMs(),
                status = resultStatus,
                reason = reason,
                summary = "Pending properties: ${pendingProperties.joinToString { it.label }}",
                outcomes = latestOutcomes.values.toList(),
                error = failureMsg
            )
            if (snapshot != null) {
                val failedSnap = snapshot.copy(dirty = true, lastResult = result)
                updateJournal { j -> j.upsert(failedSnap) to failedSnap }
                _recoveryState.value = _recoveryState.value.copy(
                    status = resultStatus,
                    activeIdentity = targetIdentity,
                    activeSnapshot = failedSnap,
                    journal = cachedJournal,
                    lastResult = result,
                    queuedForReconnect = !adbOps.isConnected()
                )
            } else {
                _recoveryState.value = _recoveryState.value.copy(
                    status = resultStatus,
                    lastResult = result,
                    queuedForReconnect = !adbOps.isConnected()
                )
            }
            logEvent("ADB", "$reason failed: $failureMsg (snapshot preserved for retry)")
            if (showUserBanner) showBanner("Reset failed: $failureMsg")
            return false
        } finally {
            onResettingChanged(false)
            _recoveryState.value = _recoveryState.value.copy(isResetting = false)
        }
    }

    /**
     * Separate explicit action: resets target display overrides to physical factory defaults
     * (`wm size reset`, `wm density reset`, `overlay_display_devices none`) regardless of
     * saved overrides.
     */
    suspend fun resetToDeviceDefaults(
        reason: String = "Reset to device defaults",
        displayId: Int = 0,
        showUserBanner: Boolean = true
    ): Boolean {
        if (!adbOps.isConnected()) {
            showBanner("Connect Wireless ADB first to reset target display")
            return false
        }
        val endpoint = adbOps.connectedEndpoint.value.orEmpty()
        val identity = _recoveryState.value.activeIdentity
            ?: adbOps.queryDeviceIdentity(endpoint, displayId)
                .getOrElse { TargetDeviceIdentity.fromEndpoint(endpoint, displayId) }
        val lock = lockFor(identity.stableKey())

        return lock.withLock {
            onResettingChanged(true)
            _recoveryState.value = _recoveryState.value.copy(isResetting = true)
            try {
                val res = adbOps.resetToDeviceDefaults(displayId)
                val outcomes = res.getOrNull().orEmpty()
                val allOk = res.isSuccess && outcomes.all { it.success }
                if (allOk) {
                    if (verifyReadbackDelayMs > 0L) delay(verifyReadbackDelayMs)
                    val verify = adbOps.verifyDisplayProperties(
                        snapshot = null,
                        properties = setOf(DisplayProperty.OVERLAY, DisplayProperty.SIZE, DisplayProperty.DENSITY),
                        verifyPowerState = false,
                        displayId = displayId
                    )
                    val verifiedOutcomes = verify.getOrNull().orEmpty()
                    val verifiedOk = verify.isSuccess && verifiedOutcomes.all { it.success }
                    val result = DisplayRecoveryResult(
                        timestampMs = clockMs(),
                        status = if (verifiedOk) DisplayRecoveryStatus.ORIGINAL else DisplayRecoveryStatus.RESTORATION_FAILED,
                        reason = reason,
                        summary = if (verifiedOk) "Reset to physical device defaults" else "Device defaults readback mismatch",
                        outcomes = if (verifiedOutcomes.isNotEmpty()) verifiedOutcomes else outcomes,
                        error = if (verifiedOk) null else verifiedOutcomes.firstOrNull { !it.success }?.error
                    )
                    val active = resolveActiveSnapshot(identity)
                    if (active != null && verifiedOk) {
                        val cleaned = active.copy(
                            overrideSize = null,
                            overrideDensity = null,
                            overlayDisplayDevices = null,
                            dirty = false,
                            lastAppliedState = null,
                            lastResult = result
                        )
                        updateJournal { j -> j.upsert(cleaned) to cleaned }
                        displayModifiedInCurrentSession = cachedJournal.dirtySnapshots().isNotEmpty()
                        _recoveryState.value = _recoveryState.value.copy(
                            status = DisplayRecoveryStatus.ORIGINAL,
                            activeSnapshot = cleaned,
                            journal = cachedJournal,
                            lastResult = result,
                            conflictProperties = emptyList(),
                            queuedForReconnect = false
                        )
                    } else {
                        _recoveryState.value = _recoveryState.value.copy(
                            status = result.status,
                            lastResult = result
                        )
                    }
                    logEvent("ADB", result.summary)
                    if (showUserBanner) showBanner(result.summary)
                    if (verifiedOk && adbOps.isConnected()) {
                        onTelemetryUpdated(adbOps.fetchDeviceTelemetry())
                    }
                    return@withLock verifiedOk
                } else {
                    val err = res.exceptionOrNull()?.message
                        ?: outcomes.firstOrNull { !it.success }?.error
                        ?: "Failed to reset to device defaults"
                    val result = DisplayRecoveryResult(
                        timestampMs = clockMs(),
                        status = DisplayRecoveryStatus.RESTORATION_FAILED,
                        reason = reason,
                        summary = err,
                        outcomes = outcomes,
                        error = err
                    )
                    _recoveryState.value = _recoveryState.value.copy(
                        status = DisplayRecoveryStatus.RESTORATION_FAILED,
                        lastResult = result
                    )
                    if (showUserBanner) showBanner("Defaults reset failed: $err")
                    return@withLock false
                }
            } finally {
                onResettingChanged(false)
                _recoveryState.value = _recoveryState.value.copy(isResetting = false)
            }
        }
    }

    /**
     * On-demand status check (no background polling) to refresh live display state,
     * command capability flags, and external modification status.
     */
    suspend fun refreshRecoveryStatus(displayId: Int = 0) {
        if (!adbOps.isConnected()) return
        val endpoint = adbOps.connectedEndpoint.value.orEmpty()
        val identity = adbOps.queryDeviceIdentity(endpoint, displayId)
            .getOrElse { TargetDeviceIdentity.fromEndpoint(endpoint, displayId) }
        val live = adbOps.queryCurrentDisplayState(endpoint, displayId).getOrNull() ?: return
        val (snap, match) = cachedJournal.findForIdentity(identity)
        val diffs = if (snap != null && match == IdentityMatchResult.VERIFIED) {
            snap.matchesExternalChange(live)
        } else {
            emptyList()
        }
        val status = when {
            !live.commandSupport.isCoreDisplayRecoverySupported -> DisplayRecoveryStatus.UNSUPPORTED
            snap != null && snap.dirty && match != IdentityMatchResult.VERIFIED -> DisplayRecoveryStatus.UNVERIFIED_DEVICE
            snap != null && diffs.isNotEmpty() -> DisplayRecoveryStatus.EXTERNAL_CHANGE_DETECTED
            snap != null -> deriveStatusFromSnapshot(snap)
            else -> DisplayRecoveryStatus.ORIGINAL
        }
        _recoveryState.value = _recoveryState.value.copy(
            status = status,
            activeIdentity = identity,
            activeSnapshot = snap ?: _recoveryState.value.activeSnapshot,
            activeLiveState = live,
            conflictProperties = diffs,
            unsupportedReasons = live.commandSupport.unsupportedReasons,
            identityMatch = match
        )
    }

    fun resetTargetDisplayManual(forceOverwriteExternal: Boolean = false) {
        if (!adbOps.isConnected()) {
            showBanner("Connect Wireless ADB first to reset target display")
            return
        }
        scope.launch(Dispatchers.IO) {
            restoreDisplay(
                reason = if (forceOverwriteExternal) "Force restore" else "Manual reset",
                refreshTelemetryAfter = true,
                showUserBanner = true,
                forceOverwriteExternal = forceOverwriteExternal
            )
        }
    }

    fun resetToDeviceDefaultsManual() {
        if (!adbOps.isConnected()) {
            showBanner("Connect Wireless ADB first to reset target display")
            return
        }
        scope.launch(Dispatchers.IO) {
            resetToDeviceDefaults(reason = "Reset to device defaults", showUserBanner = true)
        }
    }

    fun clearSavedDisplaySnapshot() {
        scope.launch(Dispatchers.IO) {
            displayModifiedInCurrentSession = false
            updateJournal { _ -> DisplayRecoveryJournal() to null }
            _recoveryState.value = DisplayRecoveryUiState()
            showBanner("Cleared saved screen snapshot")
        }
    }

    fun clearSnapshotForKey(journalKey: String) {
        scope.launch(Dispatchers.IO) {
            updateJournal { j ->
                val next = j.remove(journalKey)
                val nextActive = next.dirtySnapshots().firstOrNull() ?: next.snapshots.values.firstOrNull()
                next to nextActive
            }
            displayModifiedInCurrentSession = cachedJournal.dirtySnapshots().isNotEmpty()
            _recoveryState.value = _recoveryState.value.copy(
                journal = cachedJournal,
                activeSnapshot = currentSnapshotProvider(),
                status = deriveStatusFromSnapshot(currentSnapshotProvider())
            )
            showBanner("Cleared saved snapshot for device")
        }
    }

    fun clearSessionDirtyFlag() {
        displayModifiedInCurrentSession = false
    }

    private fun resolveActiveSnapshot(identity: TargetDeviceIdentity): TargetDisplaySnapshot? {
        val (matched, matchResult) = cachedJournal.findForIdentity(identity)
        if (matched != null && matchResult == IdentityMatchResult.VERIFIED) return matched
        return currentSnapshotProvider()?.takeIf { it.displayId == identity.displayId }
    }

    private fun mergeIdentities(
        existing: TargetDeviceIdentity,
        fresh: TargetDeviceIdentity
    ): TargetDeviceIdentity = TargetDeviceIdentity(
        adbSerial = fresh.adbSerial.ifBlank { existing.adbSerial },
        androidId = fresh.androidId.ifBlank { existing.androidId },
        buildFingerprint = fresh.buildFingerprint.ifBlank { existing.buildFingerprint },
        model = fresh.model.ifBlank { existing.model },
        hostIp = fresh.hostIp.ifBlank { existing.hostIp },
        port = if (fresh.port > 0) fresh.port else existing.port,
        displayId = fresh.displayId
    )

    companion object {
        private val DEFAULT_RETRY_DELAYS_MS = listOf(250L, 600L, 1200L)
        private const val DEFAULT_VERIFY_DELAY_MS = 180L
        private const val UNSET_STRING = "__DOCKLINK_UNSET__"
        private const val UNSET_INT = Int.MIN_VALUE

        fun normalizeHost(endpoint: String?): String =
            RecoveryCodec.parseHostAndPort(endpoint).first.lowercase()

        /**
         * Preserved helper used by legacy callers. Uses strict identity comparison when
         * either side carries persistent identifiers; falls back to host matching only
         * when comparing bare legacy IP snapshots.
         */
        fun matchesTarget(snapshot: TargetDisplaySnapshot, endpoint: String?): Boolean {
            if (endpoint.isNullOrBlank()) return true
            val snapId = snapshot.resolvedIdentity()
            if (snapId.hasStableId()) {
                val targetHost = normalizeHost(endpoint)
                return snapshot.endpoint == endpoint ||
                    (snapId.hostIp.isNotBlank() && snapId.hostIp.equals(targetHost, ignoreCase = true))
            }
            if (snapshot.endpoint == endpoint) return true
            val snapHost = normalizeHost(snapshot.endpoint)
            val targetHost = normalizeHost(endpoint)
            return snapHost.isNotBlank() && snapHost == targetHost
        }
    }
}
