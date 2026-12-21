package com.example.core.adb

import kotlin.math.roundToInt

/**
 * Stateless parsers for ephemeral live target telemetry read over ADB/Shizuku.
 * Data is displayed strictly in memory while connected and never stored.
 */
object DeviceTelemetryParser {

    data class BatteryInfo(
        val level: Int = -1,
        val isCharging: Boolean = false,
        val tempC: Float? = null
    )

    data class RamInfo(
        val usedMb: Int,
        val totalMb: Int
    )

    fun parseBattery(dumpsysBattery: String): BatteryInfo {
        if (dumpsysBattery.isBlank()) return BatteryInfo()
        val level = Regex("\\blevel:\\s*(\\d+)").find(dumpsysBattery)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: -1
        val charging = dumpsysBattery.contains("AC powered: true") ||
            dumpsysBattery.contains("USB powered: true") ||
            dumpsysBattery.contains("Wireless powered: true")
        val rawTemp = Regex("\\btemperature:\\s*(-?\\d+)").find(dumpsysBattery)?.groupValues?.getOrNull(1)?.toFloatOrNull()
        val tempC = rawTemp?.let { it / 10f }?.takeIf { it in -20f..100f }
        return BatteryInfo(level = level, isCharging = charging, tempC = tempC)
    }

    fun parseMemInfo(procMemInfo: String): RamInfo? {
        if (procMemInfo.isBlank()) return null
        val totalKb = Regex("MemTotal:\\s*(\\d+)").find(procMemInfo)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: return null
        val availKb = Regex("MemAvailable:\\s*(\\d+)").find(procMemInfo)?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?: run {
                val freeKb = Regex("MemFree:\\s*(\\d+)").find(procMemInfo)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                val buffersKb = Regex("Buffers:\\s*(\\d+)").find(procMemInfo)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                val cachedKb = Regex("Cached:\\s*(\\d+)").find(procMemInfo)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                freeKb + buffersKb + cachedKb
            }
        if (totalKb <= 0L) return null
        val usedKb = (totalKb - availKb).coerceIn(0L, totalKb)
        return RamInfo(
            usedMb = (usedKb / 1024L).toInt(),
            totalMb = (totalKb / 1024L).toInt()
        )
    }

    fun parseUptimeLabel(procUptime: String): String {
        val secs = procUptime.trim().substringBefore(' ').toDoubleOrNull()?.toLong() ?: return "-"
        if (secs < 0L) return "-"
        val days = secs / 86_400L
        val hours = (secs % 86_400L) / 3_600L
        val mins = (secs % 3_600L) / 60L
        return when {
            days > 0 -> "${days}d ${hours}h"
            hours > 0 -> "${hours}h ${mins}m"
            else -> "${mins}m"
        }
    }

    fun parseCpuUsageFromStat(prevLine: String, currLine: String): Int? {
        val p = parseCpuLine(prevLine) ?: return null
        val c = parseCpuLine(currLine) ?: return null
        val deltaTotal = c.total - p.total
        val deltaIdle = c.idle - p.idle
        if (deltaTotal <= 0L) return null
        val busy = (deltaTotal - deltaIdle).coerceIn(0L, deltaTotal)
        return ((busy.toDouble() / deltaTotal.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
    }

    fun parseCpuLineFromTop(topOutput: String): Int? {
        // Matches e.g. "800%cpu  123%user  45%sys  612%idle" or "User 12%, System 5%, Idle 83%"
        val modern = Regex("(\\d+(?:\\.\\d+)?)%cpu.*?(\\d+(?:\\.\\d+)?)%idle", RegexOption.IGNORE_CASE)
            .find(topOutput)
        if (modern != null) {
            val total = modern.groupValues[1].toFloatOrNull() ?: return null
            val idle = modern.groupValues[2].toFloatOrNull() ?: return null
            if (total > 0f) {
                return (((total - idle) / total) * 100f).roundToInt().coerceIn(0, 100)
            }
        }
        val legacyIdle = Regex("IOW\\s+\\d+%.*?Idle\\s+(\\d+)%|Idle\\s+(\\d+)%", RegexOption.IGNORE_CASE)
            .find(topOutput)
        val idleVal = legacyIdle?.groupValues?.drop(1)?.firstOrNull { it.isNotBlank() }?.toIntOrNull()
        return idleVal?.let { (100 - it).coerceIn(0, 100) }
    }

    private data class CpuCounters(val total: Long, val idle: Long)

    private fun parseCpuLine(raw: String): CpuCounters? {
        val line = raw.lineSequence().firstOrNull { it.trimStart().startsWith("cpu ") } ?: return null
        val nums = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
        if (nums.size < 4) return null
        val total = nums.sum()
        val idle = nums[3] + (nums.getOrNull(4) ?: 0L)
        return CpuCounters(total = total, idle = idle)
    }
}
