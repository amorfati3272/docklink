package com.example.core.model

/**
 * Pure-Kotlin escaping helpers for safe, deterministic persistence without requiring
 * Android's `org.json` runtime in JVM unit tests.
 */
object RecoveryCodec {
    fun escape(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '%' -> append("%25")
                '|' -> append("%7C")
                ';' -> append("%3B")
                '=' -> append("%3D")
                ',' -> append("%2C")
                '\n' -> append("%0A")
                '\r' -> append("%0D")
                '#' -> append("%23")
                else -> append(ch)
            }
        }
    }

    fun unescape(value: String): String = buildString(value.length) {
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '%' && i + 2 < value.length) {
                val hex = value.substring(i + 1, i + 3)
                val code = hex.toIntOrNull(16)
                if (code != null) {
                    append(code.toChar())
                    i += 3
                    continue
                }
            }
            append(ch)
            i++
        }
    }

    fun encodeMap(entries: Map<String, String>): String =
        entries.entries.joinToString(";") { (k, v) -> "${escape(k)}=${escape(v)}" }

    fun decodeMap(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (pair in raw.split(";")) {
            val idx = pair.indexOf('=')
            if (idx <= 0) continue
            val key = unescape(pair.substring(0, idx))
            val value = unescape(pair.substring(idx + 1))
            result[key] = value
        }
        return result
    }

    fun parseHostAndPort(endpoint: String?): Pair<String, Int> {
        val clean = endpoint?.trim().orEmpty()
        if (clean.isEmpty()) return "" to 0
        val bracketed = clean.startsWith("[")
        return if (bracketed) {
            val closeIdx = clean.indexOf(']')
            if (closeIdx > 1) {
                val host = clean.substring(1, closeIdx)
                val port = clean.substring(closeIdx + 1).removePrefix(":").toIntOrNull() ?: 0
                host to port
            } else {
                clean to 0
            }
        } else {
            val colonIdx = clean.lastIndexOf(':')
            if (colonIdx > 0 && clean.indexOf(':') == colonIdx) {
                val host = clean.substring(0, colonIdx)
                val port = clean.substring(colonIdx + 1).toIntOrNull() ?: 0
                host to port
            } else {
                clean to 0
            }
        }
    }
}

enum class IdentityMatchResult {
    /** At least one unique stable identifier (serial or android_id) matches with no conflicts. */
    VERIFIED,

    /** No conflicting IDs, but neither serial nor android_id could be confidently matched. */
    IP_MISMATCH_UNVERIFIED,

    /** A stable identifier or build fingerprint explicitly belongs to a different device. */
    CONFLICTING_DEVICE,

    /** Saved snapshot has no stable device identity (e.g. legacy v1 IP-only snapshot). */
    NO_IDENTITY
}

enum class DisplayProperty(val label: String) {
    OVERLAY("Overlay display"),
    SIZE("Resolution"),
    DENSITY("Density"),
    ROTATION("Rotation"),
    POWER("Power state")
}

enum class DisplayRecoveryStatus(val id: String) {
    ORIGINAL("original"),
    MODIFIED("modified"),
    RESTORATION_PENDING("restoration_pending"),
    RESTORATION_FAILED("restoration_failed"),
    EXTERNAL_CHANGE_DETECTED("external_change_detected"),
    UNSUPPORTED("unsupported"),
    UNVERIFIED_DEVICE("unverified_device");

    companion object {
        fun fromId(id: String?): DisplayRecoveryStatus =
            entries.firstOrNull { it.id == id } ?: ORIGINAL
    }
}

/**
 * Persistent device identity separating stable hardware/OS identifiers from transient
 * wireless ADB IP addresses and rotating Android 11+ ports.
 */
data class TargetDeviceIdentity(
    val adbSerial: String = "",
    val androidId: String = "",
    val buildFingerprint: String = "",
    val model: String = "",
    val hostIp: String = "",
    val port: Int = 0,
    val displayId: Int = 0
) {
    fun hasStableId(): Boolean =
        adbSerial.isNotBlank() || androidId.isNotBlank()

    fun hasAnyIdentitySignal(): Boolean =
        hasStableId() || buildFingerprint.isNotBlank()

    fun stableKey(): String = when {
        adbSerial.isNotBlank() -> "serial:${adbSerial.lowercase()}"
        androidId.isNotBlank() -> "android:${androidId.lowercase()}"
        buildFingerprint.isNotBlank() && hostIp.isNotBlank() ->
            "fp:${buildFingerprint.hashCode().toUInt().toString(16)}_${hostIp.lowercase()}"
        buildFingerprint.isNotBlank() ->
            "fp:${buildFingerprint.hashCode().toUInt().toString(16)}"
        hostIp.isNotBlank() -> "ip:${hostIp.lowercase()}"
        else -> "unknown"
    }

    fun journalKey(): String = "${stableKey()}#d$displayId"

    fun endpoint(): String = when {
        hostIp.isBlank() -> ""
        port > 0 -> "$hostIp:$port"
        else -> hostIp
    }

    fun displayLabel(): String {
        val shortSerial = adbSerial.takeIf { it.isNotBlank() }?.let {
            if (it.length > 8) "${it.take(8)}…" else it
        }
        val shortAndroidId = androidId.takeIf { it.isNotBlank() }?.let {
            if (it.length > 8) "${it.take(8)}…" else it
        }
        val idHint = shortSerial ?: shortAndroidId
        return when {
            model.isNotBlank() && idHint != null -> "$model ($idHint)"
            model.isNotBlank() -> model
            idHint != null -> "Device $idHint"
            endpoint().isNotBlank() -> endpoint()
            else -> "Unknown target"
        }
    }

    /**
     * Strictly verifies whether [other] represents the exact same physical device
     * for automatic recovery. Rotating wireless ADB ports and DHCP IP changes are
     * permitted when a unique identifier (ADB serial or android_id) matches cleanly.
     */
    fun matchesForAutoRestore(other: TargetDeviceIdentity): IdentityMatchResult {
        if (!hasAnyIdentitySignal()) {
            return IdentityMatchResult.NO_IDENTITY
        }
        if (!other.hasAnyIdentitySignal()) {
            return IdentityMatchResult.IP_MISMATCH_UNVERIFIED
        }

        if (adbSerial.isNotBlank() && other.adbSerial.isNotBlank() &&
            !adbSerial.equals(other.adbSerial, ignoreCase = true)
        ) {
            return IdentityMatchResult.CONFLICTING_DEVICE
        }

        if (androidId.isNotBlank() && other.androidId.isNotBlank() &&
            !androidId.equals(other.androidId, ignoreCase = true)
        ) {
            return IdentityMatchResult.CONFLICTING_DEVICE
        }

        if (buildFingerprint.isNotBlank() && other.buildFingerprint.isNotBlank() &&
            !buildFingerprint.equals(other.buildFingerprint, ignoreCase = true)
        ) {
            return IdentityMatchResult.CONFLICTING_DEVICE
        }

        val serialMatched = adbSerial.isNotBlank() && adbSerial.equals(other.adbSerial, ignoreCase = true)
        val androidIdMatched = androidId.isNotBlank() && androidId.equals(other.androidId, ignoreCase = true)

        return if (serialMatched || androidIdMatched) {
            IdentityMatchResult.VERIFIED
        } else {
            // Only build fingerprint (or partial IDs with no direct unique match) — do not auto-restore.
            IdentityMatchResult.IP_MISMATCH_UNVERIFIED
        }
    }

    fun serialize(): String = RecoveryCodec.encodeMap(
        linkedMapOf(
            "s" to adbSerial,
            "a" to androidId,
            "f" to buildFingerprint,
            "m" to model,
            "h" to hostIp,
            "p" to port.toString(),
            "d" to displayId.toString()
        )
    )

    companion object {
        private val INVALID_IDS = setOf(
            "",
            "null",
            "unknown",
            "none",
            "n/a",
            "0123456789abcdef",
            "0000000000000000"
        )

        fun sanitizeStableId(raw: String?): String {
            val trimmed = raw?.trim().orEmpty()
            return if (trimmed.lowercase() in INVALID_IDS) "" else trimmed
        }

        fun fromEndpoint(endpoint: String?, displayId: Int = 0): TargetDeviceIdentity {
            val (host, port) = RecoveryCodec.parseHostAndPort(endpoint)
            return TargetDeviceIdentity(hostIp = host, port = port, displayId = displayId)
        }

        fun deserialize(raw: String): TargetDeviceIdentity? {
            if (raw.isBlank()) return null
            val map = RecoveryCodec.decodeMap(raw)
            if (map.isEmpty()) return null
            return TargetDeviceIdentity(
                adbSerial = sanitizeStableId(map["s"]),
                androidId = sanitizeStableId(map["a"]),
                buildFingerprint = map["f"]?.trim().orEmpty(),
                model = map["m"]?.trim().orEmpty(),
                hostIp = map["h"]?.trim().orEmpty(),
                port = map["p"]?.toIntOrNull() ?: 0,
                displayId = map["d"]?.toIntOrNull() ?: 0
            )
        }
    }
}

/**
 * Tracks the last display state successfully applied by DockLink so external changes made
 * by the user or another app can be distinguished from DockLink's own modifications.
 */
data class AppliedDisplayState(
    val overrideSize: String? = null,
    val overrideDensity: Int? = null,
    val overlayDisplayDevices: String? = null,
    val accelerometerRotation: Int? = null,
    val userRotation: Int? = null,
    val displayPowerOn: Boolean? = null,
    val appliedAtMs: Long = 0L
) {
    fun summaryLabel(): String {
        val parts = mutableListOf<String>()
        parts += overrideSize ?: "Default size"
        parts += overrideDensity?.let { "$it DPI" } ?: "Default DPI"
        if (!overlayDisplayDevices.isNullOrBlank()) parts += "overlay"
        displayPowerOn?.let { parts += if (it) "screen on" else "screen off" }
        return parts.joinToString(" • ")
    }

    fun serialize(): String = RecoveryCodec.encodeMap(
        linkedMapOf(
            "sz" to overrideSize.orEmpty(),
            "dp" to overrideDensity?.toString().orEmpty(),
            "ov" to overlayDisplayDevices.orEmpty(),
            "ar" to accelerometerRotation?.toString().orEmpty(),
            "ur" to userRotation?.toString().orEmpty(),
            "pw" to (displayPowerOn?.toString().orEmpty()),
            "ts" to appliedAtMs.toString()
        )
    )

    companion object {
        fun deserialize(raw: String): AppliedDisplayState? {
            if (raw.isBlank()) return null
            val map = RecoveryCodec.decodeMap(raw)
            if (map.isEmpty()) return null
            return AppliedDisplayState(
                overrideSize = map["sz"]?.ifBlank { null },
                overrideDensity = map["dp"]?.toIntOrNull(),
                overlayDisplayDevices = map["ov"]?.ifBlank { null },
                accelerometerRotation = map["ar"]?.toIntOrNull(),
                userRotation = map["ur"]?.toIntOrNull(),
                displayPowerOn = map["pw"]?.ifBlank { null }?.toBooleanStrictOrNull(),
                appliedAtMs = map["ts"]?.toLongOrNull() ?: 0L
            )
        }
    }
}

/**
 * Capability matrix detected from the target device so unsupported commands disable
 * only the unavailable recovery operations rather than failing repeatedly.
 */
data class DisplayCommandSupport(
    val sizeSupported: Boolean = true,
    val densitySupported: Boolean = true,
    val overlaySupported: Boolean = true,
    val powerSupported: Boolean = true,
    val rotationSupported: Boolean = true,
    val androidSdkInt: Int = 0,
    val unsupportedReasons: List<String> = emptyList()
) {
    val isCoreDisplayRecoverySupported: Boolean
        get() = sizeSupported || densitySupported || overlaySupported

    fun serialize(): String = RecoveryCodec.encodeMap(
        linkedMapOf(
            "sz" to sizeSupported.toString(),
            "dp" to densitySupported.toString(),
            "ov" to overlaySupported.toString(),
            "pw" to powerSupported.toString(),
            "rt" to rotationSupported.toString(),
            "sk" to androidSdkInt.toString(),
            "ur" to unsupportedReasons.joinToString("\n")
        )
    )

    companion object {
        fun deserialize(raw: String): DisplayCommandSupport {
            if (raw.isBlank()) return DisplayCommandSupport()
            val map = RecoveryCodec.decodeMap(raw)
            if (map.isEmpty()) return DisplayCommandSupport()
            return DisplayCommandSupport(
                sizeSupported = map["sz"]?.toBooleanStrictOrNull() ?: true,
                densitySupported = map["dp"]?.toBooleanStrictOrNull() ?: true,
                overlaySupported = map["ov"]?.toBooleanStrictOrNull() ?: true,
                powerSupported = map["pw"]?.toBooleanStrictOrNull() ?: true,
                rotationSupported = map["rt"]?.toBooleanStrictOrNull() ?: true,
                androidSdkInt = map["sk"]?.toIntOrNull() ?: 0,
                unsupportedReasons = map["ur"]?.lines()?.filter { it.isNotBlank() }.orEmpty()
            )
        }
    }
}

data class DisplayPropertyOutcome(
    val property: DisplayProperty,
    val success: Boolean,
    val attemptedValue: String,
    val actualValue: String? = null,
    val error: String? = null
) {
    fun serialize(): String = RecoveryCodec.encodeMap(
        linkedMapOf(
            "p" to property.name,
            "ok" to success.toString(),
            "av" to attemptedValue,
            "rv" to actualValue.orEmpty(),
            "er" to error.orEmpty()
        )
    )

    companion object {
        fun deserialize(raw: String): DisplayPropertyOutcome? {
            if (raw.isBlank()) return null
            val map = RecoveryCodec.decodeMap(raw)
            val prop = map["p"]?.let { name ->
                DisplayProperty.entries.firstOrNull { it.name == name }
            } ?: return null
            return DisplayPropertyOutcome(
                property = prop,
                success = map["ok"]?.toBooleanStrictOrNull() ?: false,
                attemptedValue = map["av"].orEmpty(),
                actualValue = map["rv"]?.ifBlank { null },
                error = map["er"]?.ifBlank { null }
            )
        }
    }
}

data class DisplayRecoveryResult(
    val timestampMs: Long = 0L,
    val status: DisplayRecoveryStatus = DisplayRecoveryStatus.ORIGINAL,
    val reason: String = "",
    val summary: String = "",
    val outcomes: List<DisplayPropertyOutcome> = emptyList(),
    val error: String? = null
) {
    fun serialize(): String = RecoveryCodec.encodeMap(
        linkedMapOf(
            "ts" to timestampMs.toString(),
            "st" to status.id,
            "rs" to reason,
            "sm" to summary,
            "er" to error.orEmpty(),
            "oc" to outcomes.joinToString("\n") { it.serialize() }
        )
    )

    companion object {
        fun deserialize(raw: String): DisplayRecoveryResult? {
            if (raw.isBlank()) return null
            val map = RecoveryCodec.decodeMap(raw)
            if (map.isEmpty()) return null
            val outcomes = map["oc"]
                ?.lines()
                ?.mapNotNull { DisplayPropertyOutcome.deserialize(it) }
                .orEmpty()
            return DisplayRecoveryResult(
                timestampMs = map["ts"]?.toLongOrNull() ?: 0L,
                status = DisplayRecoveryStatus.fromId(map["st"]),
                reason = map["rs"].orEmpty(),
                summary = map["sm"].orEmpty(),
                outcomes = outcomes,
                error = map["er"]?.ifBlank { null }
            )
        }
    }
}

/**
 * Live display state read back from the connected target device.
 */
data class CurrentDisplayState(
    val endpoint: String = "",
    val displayId: Int = 0,
    val physicalSize: String? = null,
    val overrideSize: String? = null,
    val physicalDensity: Int? = null,
    val overrideDensity: Int? = null,
    val overlayDisplayDevices: String? = null,
    val accelerometerRotation: Int? = null,
    val userRotation: Int? = null,
    val displayPowerOn: Boolean? = null,
    val commandSupport: DisplayCommandSupport = DisplayCommandSupport(),
    val capturedAtMs: Long = 0L
) {
    fun summaryLabel(): String {
        val size = overrideSize ?: physicalSize ?: "Default size"
        val dpi = overrideDensity ?: physicalDensity
        val dpiPart = if (dpi != null) " • $dpi DPI" else ""
        val overlayPart = if (!overlayDisplayDevices.isNullOrBlank()) " • overlay" else ""
        return "$size$dpiPart$overlayPart"
    }
}

/**
 * Multi-device, multi-display persistent recovery journal mapping `deviceKey#d<displayId>`
 * to each target's saved [TargetDisplaySnapshot].
 */
data class DisplayRecoveryJournal(
    val snapshots: Map<String, TargetDisplaySnapshot> = emptyMap()
) {
    fun upsert(snapshot: TargetDisplaySnapshot): DisplayRecoveryJournal {
        val next = LinkedHashMap(snapshots)
        next[snapshot.journalKey()] = snapshot
        return DisplayRecoveryJournal(next)
    }

    fun remove(journalKey: String): DisplayRecoveryJournal {
        if (!snapshots.containsKey(journalKey)) return this
        val next = LinkedHashMap(snapshots)
        next.remove(journalKey)
        return DisplayRecoveryJournal(next)
    }

    fun dirtySnapshots(): List<TargetDisplaySnapshot> =
        snapshots.values.filter { it.dirty }

    fun findForIdentity(identity: TargetDeviceIdentity): Pair<TargetDisplaySnapshot?, IdentityMatchResult> {
        val displayMatches = snapshots.values.filter { it.displayId == identity.displayId }
        if (displayMatches.isEmpty()) return null to IdentityMatchResult.NO_IDENTITY

        // 1. Prefer strict verified match on unique device ID (serial / android_id).
        for (snap in displayMatches) {
            val match = snap.resolvedIdentity().matchesForAutoRestore(identity)
            if (match == IdentityMatchResult.VERIFIED) {
                return snap to IdentityMatchResult.VERIFIED
            }
        }

        // 2. Check for explicit conflict on the same host IP (e.g. DHCP IP reassignment).
        val sameHost = displayMatches.filter {
            val snapHost = it.resolvedIdentity().hostIp.ifBlank {
                RecoveryCodec.parseHostAndPort(it.endpoint).first
            }
            identity.hostIp.isNotBlank() && snapHost.equals(identity.hostIp, ignoreCase = true)
        }
        if (sameHost.isNotEmpty()) {
            val preferred = sameHost.firstOrNull { it.dirty } ?: sameHost.first()
            val match = preferred.resolvedIdentity().matchesForAutoRestore(identity)
            return preferred to match
        }

        return null to IdentityMatchResult.NO_IDENTITY
    }

    fun serialize(): String = buildString {
        append(JOURNAL_HEADER)
        for ((key, snap) in snapshots) {
            append('\n')
            append(RecoveryCodec.escape(key))
            append('|')
            append(RecoveryCodec.escape(snap.serialize()))
        }
    }

    companion object {
        private const val JOURNAL_HEADER = "DLJ1"

        fun deserialize(raw: String): DisplayRecoveryJournal {
            if (raw.isBlank()) return DisplayRecoveryJournal()
            val lines = raw.lineSequence().toList()
            if (lines.firstOrNull() != JOURNAL_HEADER) return DisplayRecoveryJournal()
            val map = LinkedHashMap<String, TargetDisplaySnapshot>()
            for (line in lines.drop(1)) {
                if (line.isBlank()) continue
                val sep = line.indexOf('|')
                if (sep <= 0) continue
                val key = RecoveryCodec.unescape(line.substring(0, sep))
                val payload = RecoveryCodec.unescape(line.substring(sep + 1))
                val snap = TargetDisplaySnapshot.deserialize(payload) ?: continue
                map[key] = snap
            }
            return DisplayRecoveryJournal(map)
        }
    }
}
