package com.example.ui

import com.example.core.adb.AdbDisplayOperations
import com.example.core.model.CurrentDisplayState
import com.example.core.model.DeviceTelemetry
import com.example.core.model.DisplayCommandSupport
import com.example.core.model.DisplayProperty
import com.example.core.model.DisplayPropertyOutcome
import com.example.core.model.DisplayRecoveryJournal
import com.example.core.model.DisplayRecoveryStatus
import com.example.core.model.TargetDeviceIdentity
import com.example.core.model.TargetDisplaySnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class DisplayRecoveryManagerTest {

    private class InMemoryRecoveryStore : DisplayRecoveryStore {
        var journalRaw: String = ""
        var legacyRaw: String = ""
        var dirty: Boolean = false
        var restorePower: Boolean = false

        override suspend fun loadJournalRaw(): String = journalRaw
        override suspend fun saveJournalRaw(raw: String) { journalRaw = raw }
        override suspend fun loadLegacySnapshotRaw(): String = legacyRaw
        override suspend fun saveLegacySnapshotRaw(raw: String) { legacyRaw = raw }
        override suspend fun isDirtyFlagSet(): Boolean = dirty
        override suspend fun setDirtyFlag(dirty: Boolean) { this.dirty = dirty }
        override suspend fun loadRestorePowerPreference(): Boolean = restorePower
    }

    private data class SimulatedTarget(
        var identity: TargetDeviceIdentity,
        var physicalSize: String = "1080x2400",
        var physicalDensity: Int = 420,
        var overrideSize: String? = null,
        var overrideDensity: Int? = null,
        var overlay: String? = null,
        var accelRotation: Int? = 1,
        var userRotation: Int? = 0,
        var powerOn: Boolean? = true,
        var support: DisplayCommandSupport = DisplayCommandSupport()
    )

    private class FakeAdbDisplayOps : AdbDisplayOperations {
        private val _connectedEndpoint = MutableStateFlow<String?>(null)
        override val connectedEndpoint: StateFlow<String?> = _connectedEndpoint.asStateFlow()

        var connected: Boolean = false
        var activeDisplayId: Int = 0
        val targets = linkedMapOf<String, SimulatedTarget>()
        var activeTargetKey: String = "A:0"

        val restoreCalls = mutableListOf<Set<DisplayProperty>>()
        val attemptedValues = mutableListOf<Pair<DisplayProperty, String>>()
        val failPropertyOnce = mutableMapOf<DisplayProperty, Int>()
        val alwaysFailProperties = mutableSetOf<DisplayProperty>()
        val verifyMismatchOnce = mutableSetOf<DisplayProperty>()
        var remoteCallCount: Int = 0
        var simulatedRestoreDelayMs: Long = 0L

        private val inFlightRestore = AtomicInteger(0)
        var maxConcurrentRestores: Int = 0

        fun connectTarget(key: String, endpoint: String) {
            activeTargetKey = key
            val t = targets.getValue(key)
            val host = endpoint.substringBefore(":")
            val port = endpoint.substringAfter(":", "5555").toIntOrNull() ?: 5555
            t.identity = t.identity.copy(hostIp = host, port = port)
            connected = true
            _connectedEndpoint.value = endpoint
        }

        fun disconnect() {
            connected = false
            _connectedEndpoint.value = null
        }

        private fun currentTarget(displayId: Int): SimulatedTarget {
            val byDisplay = targets.values.firstOrNull {
                it.identity.adbSerial == targets[activeTargetKey]?.identity?.adbSerial &&
                    it.identity.displayId == displayId
            }
            return byDisplay ?: targets.getValue(activeTargetKey)
        }

        override fun isConnected(): Boolean = connected

        override suspend fun queryDeviceIdentity(endpoint: String, displayId: Int): Result<TargetDeviceIdentity> {
            remoteCallCount++
            if (!connected) return Result.failure(IllegalStateException("Disconnected"))
            val t = currentTarget(displayId)
            return Result.success(t.identity.copy(displayId = displayId))
        }

        override suspend fun queryCurrentDisplayState(endpoint: String, displayId: Int): Result<CurrentDisplayState> {
            remoteCallCount++
            if (!connected) return Result.failure(IllegalStateException("Disconnected"))
            val t = currentTarget(displayId)
            return Result.success(
                CurrentDisplayState(
                    endpoint = endpoint,
                    displayId = displayId,
                    physicalSize = t.physicalSize,
                    overrideSize = t.overrideSize,
                    physicalDensity = t.physicalDensity,
                    overrideDensity = t.overrideDensity,
                    overlayDisplayDevices = t.overlay,
                    accelerometerRotation = t.accelRotation,
                    userRotation = t.userRotation,
                    displayPowerOn = t.powerOn,
                    commandSupport = t.support,
                    capturedAtMs = 1000L
                )
            )
        }

        override suspend fun captureDisplaySnapshot(
            endpoint: String,
            displayId: Int,
            knownIdentity: TargetDeviceIdentity?
        ): Result<TargetDisplaySnapshot> {
            remoteCallCount++
            if (!connected) return Result.failure(IllegalStateException("Disconnected"))
            val t = currentTarget(displayId)
            val id = knownIdentity ?: t.identity
            return Result.success(
                TargetDisplaySnapshot(
                    endpoint = endpoint,
                    capturedAtMs = 1000L,
                    physicalSize = t.physicalSize,
                    overrideSize = t.overrideSize,
                    physicalDensity = t.physicalDensity,
                    overrideDensity = t.overrideDensity,
                    overlayDisplayDevices = t.overlay,
                    accelerometerRotation = t.accelRotation,
                    userRotation = t.userRotation,
                    deviceIdentity = id.copy(displayId = displayId),
                    displayId = displayId,
                    displayPowerOn = t.powerOn,
                    dirty = false,
                    commandSupport = t.support
                )
            )
        }

        override suspend fun restoreDisplayProperties(
            snapshot: TargetDisplaySnapshot?,
            properties: Set<DisplayProperty>,
            restorePowerState: Boolean,
            displayId: Int
        ): Result<List<DisplayPropertyOutcome>> {
            remoteCallCount++
            if (!connected) return Result.failure(IllegalStateException("Disconnected"))
            val concurrent = inFlightRestore.incrementAndGet()
            if (concurrent > maxConcurrentRestores) maxConcurrentRestores = concurrent
            try {
                if (simulatedRestoreDelayMs > 0L) delay(simulatedRestoreDelayMs)
                restoreCalls += properties.toSet()
                val t = currentTarget(displayId)
                val outcomes = mutableListOf<DisplayPropertyOutcome>()

                for (prop in properties) {
                    val failLeft = failPropertyOnce[prop] ?: 0
                    val failsThisTime = prop in alwaysFailProperties || failLeft > 0
                    if (failLeft > 0) failPropertyOnce[prop] = failLeft - 1

                    val attempted = when (prop) {
                        DisplayProperty.OVERLAY -> snapshot?.overlayDisplayDevices ?: "none"
                        DisplayProperty.SIZE -> snapshot?.overrideSize ?: "reset"
                        DisplayProperty.DENSITY -> snapshot?.overrideDensity?.toString() ?: "reset"
                        DisplayProperty.ROTATION -> "accel=${snapshot?.accelerometerRotation},user=${snapshot?.userRotation}"
                        DisplayProperty.POWER -> if (snapshot?.displayPowerOn == true) "on" else "off"
                    }
                    attemptedValues += prop to attempted

                    if (failsThisTime) {
                        outcomes += DisplayPropertyOutcome(
                            property = prop,
                            success = false,
                            attemptedValue = attempted,
                            error = "Simulated command failure on $prop"
                        )
                    } else {
                        when (prop) {
                            DisplayProperty.OVERLAY -> t.overlay = snapshot?.overlayDisplayDevices
                            DisplayProperty.SIZE -> t.overrideSize = snapshot?.overrideSize
                            DisplayProperty.DENSITY -> t.overrideDensity = snapshot?.overrideDensity
                            DisplayProperty.ROTATION -> {
                                snapshot?.accelerometerRotation?.let { t.accelRotation = it }
                                snapshot?.userRotation?.let { t.userRotation = it }
                            }
                            DisplayProperty.POWER -> if (restorePowerState) {
                                snapshot?.displayPowerOn?.let { t.powerOn = it }
                            }
                        }
                        outcomes += DisplayPropertyOutcome(
                            property = prop,
                            success = true,
                            attemptedValue = attempted
                        )
                    }
                }
                return Result.success(outcomes)
            } finally {
                inFlightRestore.decrementAndGet()
            }
        }

        override suspend fun resetToDeviceDefaults(displayId: Int): Result<List<DisplayPropertyOutcome>> {
            return restoreDisplayProperties(
                snapshot = null,
                properties = setOf(DisplayProperty.OVERLAY, DisplayProperty.SIZE, DisplayProperty.DENSITY),
                restorePowerState = false,
                displayId = displayId
            )
        }

        override suspend fun verifyDisplayProperties(
            snapshot: TargetDisplaySnapshot?,
            properties: Set<DisplayProperty>,
            verifyPowerState: Boolean,
            displayId: Int
        ): Result<List<DisplayPropertyOutcome>> {
            remoteCallCount++
            if (!connected) return Result.failure(IllegalStateException("Disconnected"))
            val t = currentTarget(displayId)
            val outcomes = properties.map { prop ->
                val forceMismatch = verifyMismatchOnce.remove(prop)
                val (ok, expected, actual) = when (prop) {
                    DisplayProperty.OVERLAY -> Triple(
                        !forceMismatch && t.overlay == snapshot?.overlayDisplayDevices,
                        snapshot?.overlayDisplayDevices ?: "none",
                        t.overlay ?: "none"
                    )
                    DisplayProperty.SIZE -> Triple(
                        !forceMismatch && t.overrideSize == snapshot?.overrideSize,
                        snapshot?.overrideSize ?: "reset",
                        t.overrideSize ?: "physical"
                    )
                    DisplayProperty.DENSITY -> Triple(
                        !forceMismatch && t.overrideDensity == snapshot?.overrideDensity,
                        snapshot?.overrideDensity?.toString() ?: "reset",
                        t.overrideDensity?.toString() ?: "physical"
                    )
                    DisplayProperty.ROTATION -> Triple(true, "ok", "ok")
                    DisplayProperty.POWER -> Triple(
                        !verifyPowerState || t.powerOn == snapshot?.displayPowerOn,
                        snapshot?.displayPowerOn?.toString() ?: "any",
                        t.powerOn?.toString() ?: "unknown"
                    )
                }
                DisplayPropertyOutcome(
                    property = prop,
                    success = ok,
                    attemptedValue = expected,
                    actualValue = actual,
                    error = if (ok) null else "Readback mismatch for $prop"
                )
            }
            return Result.success(outcomes)
        }

        override suspend fun fetchDeviceTelemetry(): DeviceTelemetry = DeviceTelemetry(model = "FakePixel")
    }

    private fun createManager(
        adb: FakeAdbDisplayOps,
        store: InMemoryRecoveryStore,
        snapshotHolder: MutableList<TargetDisplaySnapshot?> = mutableListOf(null)
    ): DisplayRecoveryManager = DisplayRecoveryManager(
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        adbOps = adb,
        store = store,
        currentSnapshotProvider = { snapshotHolder[0] },
        onSnapshotUpdated = { snapshotHolder[0] = it },
        onResettingChanged = {},
        onTelemetryUpdated = {},
        logEvent = { _, _ -> },
        appendShellOutput = {},
        showBanner = {},
        retryDelaysMs = listOf(1L, 1L, 1L),
        verifyReadbackDelayMs = 0L,
        clockMs = { 5000L }
    )

    private fun defaultTarget(
        serial: String = "SER_ALPHA",
        androidId: String = "AID_ALPHA",
        fingerprint: String = "google/pixel/14",
        model: String = "Pixel 8",
        displayId: Int = 0
    ) = SimulatedTarget(
        identity = TargetDeviceIdentity(
            adbSerial = serial,
            androidId = androidId,
            buildFingerprint = fingerprint,
            model = model,
            hostIp = "192.168.1.20",
            port = 37001,
            displayId = displayId
        )
    )

    @Test
    fun consecutiveResolutionAndDensityChangesPreserveTrueOriginalSnapshot() = runBlocking {
        val adb = FakeAdbDisplayOps()
        val store = InMemoryRecoveryStore()
        val target = defaultTarget().copy(overrideSize = null, overrideDensity = null)
        adb.targets["A:0"] = target
        adb.connectTarget("A:0", "192.168.1.20:37001")

        val mgr = createManager(adb, store)
        mgr.onAdbConnected("192.168.1.20:37001", autoRestore = true)

        // First modification: 1920x1080
        mgr.markDisplayDirtyBeforeModification("192.168.1.20:37001")
        target.overrideSize = "1920x1080"
        mgr.recordAppliedDisplayState("192.168.1.20:37001", overrideSize = "1920x1080")

        // Second modification: 1280x720 + 240 dpi
        mgr.markDisplayDirtyBeforeModification("192.168.1.20:37001")
        target.overrideSize = "1280x720"
        target.overrideDensity = 240
        mgr.recordAppliedDisplayState("192.168.1.20:37001", overrideSize = "1280x720", overrideDensity = 240)

        // Third modification: 2560x1440 + 320 dpi
        mgr.markDisplayDirtyBeforeModification("192.168.1.20:37001")
        target.overrideSize = "2560x1440"
        target.overrideDensity = 320
        mgr.recordAppliedDisplayState("192.168.1.20:37001", overrideSize = "2560x1440", overrideDensity = 320)

        val saved = mgr.recoveryState.value.activeSnapshot
        assertNotNull(saved)
        assertNull(saved!!.overrideSize)
        assertNull(saved.overrideDensity)
        assertTrue(saved.dirty)

        val ok = mgr.restoreDisplay("End session", refreshTelemetryAfter = false, showUserBanner = false)
        assertTrue(ok)
        assertNull(target.overrideSize)
        assertNull(target.overrideDensity)
        assertTrue(adb.attemptedValues.any { it == (DisplayProperty.SIZE to "reset") })
        assertTrue(adb.attemptedValues.any { it == (DisplayProperty.DENSITY to "reset") })
    }

    @Test
    fun originalCustomResolutionAndDensityOverridesAreRestoredExactly() = runBlocking {
        val adb = FakeAdbDisplayOps()
        val store = InMemoryRecoveryStore()
        val target = defaultTarget().copy(overrideSize = "1440x3200", overrideDensity = 560)
        adb.targets["A:0"] = target
        adb.connectTarget("A:0", "192.168.1.20:37001")

        val mgr = createManager(adb, store)
        mgr.onAdbConnected("192.168.1.20:37001", autoRestore = true)
        mgr.markDisplayDirtyBeforeModification("192.168.1.20:37001")
        target.overrideSize = "1920x1080"
        target.overrideDensity = 280
        mgr.recordAppliedDisplayState("192.168.1.20:37001", overrideSize = "1920x1080", overrideDensity = 280)

        val ok = mgr.restoreDisplay("Manual reset", refreshTelemetryAfter = false, showUserBanner = false)
        assertTrue(ok)
        assertEquals("1440x3200", target.overrideSize)
        assertEquals(560, target.overrideDensity)
        assertTrue(adb.attemptedValues.any { it == (DisplayProperty.SIZE to "1440x3200") })
        assertTrue(adb.attemptedValues.any { it == (DisplayProperty.DENSITY to "560") })
    }

    @Test
    fun crashDuringModificationAndRebootWithRotatingPortAutoRecovers() = runBlocking {
        val adb = FakeAdbDisplayOps()
        val store = InMemoryRecoveryStore()
        val target = defaultTarget().copy(overrideSize = "1200x2600", overrideDensity = 480)
        adb.targets["A:0"] = target
        adb.connectTarget("A:0", "192.168.1.20:37001")

        val mgrBeforeCrash = createManager(adb, store)
        mgrBeforeCrash.onAdbConnected("192.168.1.20:37001", autoRestore = true)
        mgrBeforeCrash.markDisplayDirtyBeforeModification("192.168.1.20:37001")
        target.overrideSize = "1920x1080"
        target.overrideDensity = 240
        mgrBeforeCrash.recordAppliedDisplayState("192.168.1.20:37001", overrideSize = "1920x1080", overrideDensity = 240)

        // App process dies and target reboots with Android 11+ wireless debugging rotating port.
        adb.disconnect()
        adb.connectTarget("A:0", "192.168.1.99:44821")

        val mgrAfterRestart = createManager(adb, store)
        mgrAfterRestart.onAdbConnected("192.168.1.99:44821", autoRestore = true)

        assertEquals("1200x2600", target.overrideSize)
        assertEquals(480, target.overrideDensity)
        assertEquals(DisplayRecoveryStatus.ORIGINAL, mgrAfterRestart.recoveryState.value.status)
        assertFalse(store.dirty)
    }

    @Test
    fun ipReassignmentToDifferentDeviceBlocksAutoRestoreAndPreservesOriginalSnapshot() = runBlocking {
        val adb = FakeAdbDisplayOps()
        val store = InMemoryRecoveryStore()
        val deviceA = defaultTarget(serial = "SER_A", androidId = "AID_A", model = "Pixel A")
        val deviceB = defaultTarget(serial = "SER_B", androidId = "AID_B", model = "Galaxy B").copy(
            overrideSize = "900x1600",
            overrideDensity = 300
        )
        adb.targets["A:0"] = deviceA
        adb.targets["B:0"] = deviceB
        adb.connectTarget("A:0", "192.168.1.20:37001")

        val mgr = createManager(adb, store)
        mgr.onAdbConnected("192.168.1.20:37001", autoRestore = true)
        mgr.markDisplayDirtyBeforeModification("192.168.1.20:37001")
        deviceA.overrideSize = "1920x1080"
        mgr.recordAppliedDisplayState("192.168.1.20:37001", overrideSize = "1920x1080")
        adb.disconnect()

        // Same IP reassigned to Device B.
        adb.connectTarget("B:0", "192.168.1.20:39999")
        mgr.onAdbConnected("192.168.1.20:39999", autoRestore = true)

        // Device B's own custom settings must NEVER be overwritten!
        assertEquals("900x1600", deviceB.overrideSize)
        assertEquals(300, deviceB.overrideDensity)
        assertEquals(DisplayRecoveryStatus.UNVERIFIED_DEVICE, mgr.recoveryState.value.status)
        assertTrue(DisplayRecoveryJournal.deserialize(store.journalRaw).dirtySnapshots().size == 1)

        // When Device A finally comes back, its dirty snapshot still auto-recovers.
        adb.connectTarget("A:0", "192.168.1.77:41002")
        mgr.onAdbConnected("192.168.1.77:41002", autoRestore = true)
        assertNull(deviceA.overrideSize)
        assertEquals(DisplayRecoveryStatus.ORIGINAL, mgr.recoveryState.value.status)
    }

    @Test
    fun partialRestoreFailureRetriesOnlyFailedPropertiesAndPreservesDirtyOnExhaustedFailure() = runBlocking {
        val adb = FakeAdbDisplayOps()
        val store = InMemoryRecoveryStore()
        val target = defaultTarget()
        adb.targets["A:0"] = target
        adb.connectTarget("A:0", "192.168.1.20:37001")

        val mgr = createManager(adb, store)
        mgr.onAdbConnected("192.168.1.20:37001", autoRestore = true)
        mgr.markDisplayDirtyBeforeModification("192.168.1.20:37001")
        target.overrideSize = "1920x1080"
        target.overrideDensity = 240
        mgr.recordAppliedDisplayState("192.168.1.20:37001", overrideSize = "1920x1080", overrideDensity = 240)

        // Density fails once and fails readback once -> takes 3rd attempt; size/overlay succeed on attempt 1.
        adb.failPropertyOnce[DisplayProperty.DENSITY] = 1
        adb.verifyMismatchOnce += DisplayProperty.DENSITY
        adb.restoreCalls.clear()

        val recovered = mgr.restoreDisplay("Retry test", refreshTelemetryAfter = false, showUserBanner = false)
        assertTrue(recovered)
        assertEquals(3, adb.restoreCalls.size)
        // Attempt 1 touched overlay, size, density; attempts 2 & 3 ONLY touched density!
        assertTrue(DisplayProperty.SIZE in adb.restoreCalls[0])
        assertEquals(setOf(DisplayProperty.DENSITY), adb.restoreCalls[1])
        assertEquals(setOf(DisplayProperty.DENSITY), adb.restoreCalls[2])
        assertFalse(store.dirty)

        // Now test complete failure preserving dirty flag & recovery snapshot.
        mgr.markDisplayDirtyBeforeModification("192.168.1.20:37001")
        target.overrideSize = "1280x720"
        mgr.recordAppliedDisplayState("192.168.1.20:37001", overrideSize = "1280x720")
        adb.alwaysFailProperties += DisplayProperty.SIZE

        val failed = mgr.restoreDisplay("Fail test", refreshTelemetryAfter = false, showUserBanner = false)
        assertFalse(failed)
        assertEquals(DisplayRecoveryStatus.RESTORATION_FAILED, mgr.recoveryState.value.status)
        assertTrue(store.dirty)
        assertNotNull(mgr.recoveryState.value.lastResult?.error)
    }

    @Test
    fun simultaneousResetRequestsAreSerializedPerDeviceByMutex() = runBlocking {
        val adb = FakeAdbDisplayOps()
        val store = InMemoryRecoveryStore()
        val target = defaultTarget()
        adb.targets["A:0"] = target
        adb.simulatedRestoreDelayMs = 40L
        adb.connectTarget("A:0", "192.168.1.20:37001")

        val mgr = createManager(adb, store)
        mgr.onAdbConnected("192.168.1.20:37001", autoRestore = true)
        mgr.markDisplayDirtyBeforeModification("192.168.1.20:37001")
        target.overrideSize = "1920x1080"
        mgr.recordAppliedDisplayState("192.168.1.20:37001", overrideSize = "1920x1080")

        val results = listOf(
            async { mgr.restoreDisplay("Concurrent 1", false, false) },
            async { mgr.restoreDisplay("Concurrent 2", false, false) }
        ).awaitAll()

        assertTrue(results.all { it })
        assertEquals(1, adb.maxConcurrentRestores)
        assertEquals(DisplayRecoveryStatus.ORIGINAL, mgr.recoveryState.value.status)
    }

    @Test
    fun externalUserModificationDetectedAndNotOverwrittenUntilExplicitForceRestore() = runBlocking {
        val adb = FakeAdbDisplayOps()
        val store = InMemoryRecoveryStore()
        val target = defaultTarget()
        adb.targets["A:0"] = target
        adb.connectTarget("A:0", "192.168.1.20:37001")

        val mgr = createManager(adb, store)
        mgr.onAdbConnected("192.168.1.20:37001", autoRestore = true)
        mgr.markDisplayDirtyBeforeModification("192.168.1.20:37001")
        target.overrideSize = "1920x1080"
        mgr.recordAppliedDisplayState("192.168.1.20:37001", overrideSize = "1920x1080")

        // User changes display DPI on the device manually outside DockLink.
        target.overrideDensity = 500
        adb.disconnect()
        adb.connectTarget("A:0", "192.168.1.20:41200")

        mgr.onAdbConnected("192.168.1.20:41200", autoRestore = true)
        assertEquals(DisplayRecoveryStatus.EXTERNAL_CHANGE_DETECTED, mgr.recoveryState.value.status)
        assertTrue(DisplayProperty.DENSITY in mgr.recoveryState.value.conflictProperties)
        assertEquals(500, target.overrideDensity)

        // Explicit Force Restore reverts everything cleanly.
        val forced = mgr.restoreDisplay(
            reason = "Force restore",
            refreshTelemetryAfter = false,
            showUserBanner = false,
            forceOverwriteExternal = true
        )
        assertTrue(forced)
        assertNull(target.overrideSize)
        assertNull(target.overrideDensity)
        assertEquals(DisplayRecoveryStatus.ORIGINAL, mgr.recoveryState.value.status)
    }

    @Test
    fun unsupportedDisplayCommandsGracefullyDisableRecovery() = runBlocking {
        val adb = FakeAdbDisplayOps()
        val store = InMemoryRecoveryStore()
        val target = defaultTarget().copy(
            support = DisplayCommandSupport(
                sizeSupported = false,
                densitySupported = false,
                overlaySupported = false,
                powerSupported = false,
                rotationSupported = false,
                unsupportedReasons = listOf("wm size unsupported", "wm density unsupported")
            )
        )
        adb.targets["A:0"] = target
        adb.connectTarget("A:0", "192.168.1.20:37001")

        val mgr = createManager(adb, store)
        mgr.onAdbConnected("192.168.1.20:37001", autoRestore = true)
        assertEquals(DisplayRecoveryStatus.UNSUPPORTED, mgr.recoveryState.value.status)

        val attempted = mgr.restoreDisplay("Manual", refreshTelemetryAfter = false, showUserBanner = false)
        assertFalse(attempted)
        assertTrue(adb.restoreCalls.isEmpty())
    }

    @Test
    fun multiTargetAndMultiDisplaySnapshotsStayIsolated() = runBlocking {
        val adb = FakeAdbDisplayOps()
        val store = InMemoryRecoveryStore()
        val devADisp0 = defaultTarget(serial = "SER_A", displayId = 0).copy(overrideSize = "1080x2400")
        val devADisp2 = defaultTarget(serial = "SER_A", displayId = 2).copy(overrideSize = "1920x1080", overrideDensity = 213)
        val devBDisp0 = defaultTarget(serial = "SER_B", androidId = "AID_B", displayId = 0).copy(overrideSize = "1440x3088")

        adb.targets["A:0"] = devADisp0
        adb.targets["A:2"] = devADisp2
        adb.targets["B:0"] = devBDisp0

        val mgr = createManager(adb, store)

        // Modify Device A Display 0 & Display 2
        adb.connectTarget("A:0", "192.168.1.20:37001")
        mgr.onAdbConnected("192.168.1.20:37001", autoRestore = true, displayId = 0)
        mgr.markDisplayDirtyBeforeModification("192.168.1.20:37001", displayId = 0)
        devADisp0.overrideSize = "1280x720"
        mgr.recordAppliedDisplayState("192.168.1.20:37001", displayId = 0, overrideSize = "1280x720")

        mgr.onAdbConnected("192.168.1.20:37001", autoRestore = true, displayId = 2)
        mgr.markDisplayDirtyBeforeModification("192.168.1.20:37001", displayId = 2)
        devADisp2.overrideSize = "2560x1440"
        mgr.recordAppliedDisplayState("192.168.1.20:37001", displayId = 2, overrideSize = "2560x1440")

        // Modify Device B Display 0
        adb.connectTarget("B:0", "192.168.1.25:38000")
        mgr.onAdbConnected("192.168.1.25:38000", autoRestore = true, displayId = 0)
        mgr.markDisplayDirtyBeforeModification("192.168.1.25:38000", displayId = 0)
        devBDisp0.overrideSize = "800x600"
        mgr.recordAppliedDisplayState("192.168.1.25:38000", displayId = 0, overrideSize = "800x600")

        val journal = DisplayRecoveryJournal.deserialize(store.journalRaw)
        assertEquals(3, journal.snapshots.size)

        // Restore Device B -> restores B to 1440x3088 without clearing Device A's dirty displays
        assertTrue(mgr.restoreDisplay("Restore B", refreshTelemetryAfter = false, showUserBanner = false, displayId = 0))
        assertEquals("1440x3088", devBDisp0.overrideSize)
        assertEquals(2, DisplayRecoveryJournal.deserialize(store.journalRaw).dirtySnapshots().size)

        // Reconnect Device A and restore Display 2 independently from Display 0
        adb.connectTarget("A:2", "192.168.1.20:37001")
        assertTrue(mgr.restoreDisplay("Restore A D2", refreshTelemetryAfter = false, showUserBanner = false, displayId = 2))
        assertEquals("1920x1080", devADisp2.overrideSize)
        assertEquals("1280x720", devADisp0.overrideSize)
        assertEquals(1, DisplayRecoveryJournal.deserialize(store.journalRaw).dirtySnapshots().size)
    }

    @Test
    fun offlineRestoreQueuesWithoutRemoteCallsAndMigratesLegacyV1Safely() = runBlocking {
        val adb = FakeAdbDisplayOps()
        val store = InMemoryRecoveryStore().apply {
            legacyRaw = "192.168.1.20:37001|123456|1080x2400|1600x900|420|300||1|0"
            dirty = true
        }
        val mgr = createManager(adb, store)
        val migrated = mgr.loadJournal()
        assertEquals(1, migrated.snapshots.size)
        val snap = migrated.snapshots.values.first()
        assertEquals("1600x900", snap.overrideSize)
        assertEquals(300, snap.overrideDensity)
        assertTrue(snap.dirty)

        // Disconnected restore attempt MUST NOT issue remote ADB calls.
        adb.remoteCallCount = 0
        val okOffline = mgr.restoreDisplay("Disconnect attempt", false, false)
        assertFalse(okOffline)
        assertEquals(0, adb.remoteCallCount)
        assertEquals(DisplayRecoveryStatus.RESTORATION_PENDING, mgr.recoveryState.value.status)
        assertTrue(mgr.recoveryState.value.queuedForReconnect)

        // Connecting with legacy IP-only snapshot refuses auto-restore until explicit confirm.
        adb.targets["A:0"] = defaultTarget()
        adb.connectTarget("A:0", "192.168.1.20:41111")
        mgr.onAdbConnected("192.168.1.20:41111", autoRestore = true)
        assertEquals(DisplayRecoveryStatus.UNVERIFIED_DEVICE, mgr.recoveryState.value.status)

        // Reset to Device Defaults clears custom overrides to physical defaults.
        assertTrue(mgr.resetToDeviceDefaults())
        assertNull(adb.targets["A:0"]!!.overrideSize)
        assertNull(adb.targets["A:0"]!!.overrideDensity)
    }
}
