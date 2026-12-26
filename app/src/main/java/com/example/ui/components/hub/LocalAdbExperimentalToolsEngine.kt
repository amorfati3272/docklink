package com.example.ui.components.hub

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R
import com.example.ui.icons.filled.Apps
import com.example.ui.icons.filled.Code
import com.example.ui.icons.filled.DarkMode
import com.example.ui.icons.filled.DisplaySettings
import com.example.ui.icons.filled.Download
import com.example.ui.icons.filled.FolderOpen
import com.example.ui.icons.filled.GridView
import com.example.ui.icons.filled.NotificationsOff
import com.example.ui.icons.filled.PhoneAndroid
import com.example.ui.icons.filled.PowerSettingsNew
import com.example.ui.icons.filled.RestartAlt
import com.example.ui.icons.filled.Schedule
import com.example.ui.icons.filled.ScreenRotation
import com.example.ui.icons.filled.Security
import com.example.ui.icons.filled.Terminal
import com.example.ui.icons.filled.TouchApp
import com.example.ui.icons.filled.Tune
import com.example.ui.icons.filled.VerifiedUser
import com.example.ui.icons.filled.Wifi

/**
 * All 20 Shizuku-Next Experimental Features implemented natively over DockLink's
 * Local ADB / Shizuku shell bridge (UID 2000) with zero prohibited Android permissions.
 */
enum class LocalAdbToolId(
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    val icon: ImageVector,
    val testTagId: String
) {
    DEVICE_INFO(R.string.local_adb_tool_device_info, R.string.local_adb_tool_device_info_desc, Icons.Filled.PhoneAndroid, "device_info"),
    MORE_APPS(R.string.local_adb_tool_more_apps, R.string.local_adb_tool_more_apps_desc, Icons.Filled.Apps, "more_apps"),
    FILES(R.string.local_adb_tool_files, R.string.local_adb_tool_files_desc, Icons.Filled.FolderOpen, "files"),
    ROTATION(R.string.local_adb_tool_rotation, R.string.local_adb_tool_rotation_desc, Icons.Filled.ScreenRotation, "rotation"),
    DISPLAY(R.string.local_adb_tool_display, R.string.local_adb_tool_display_desc, Icons.Filled.DisplaySettings, "display"),
    ACCESSIBILITY(R.string.local_adb_tool_accessibility, R.string.local_adb_tool_accessibility_desc, Icons.Filled.TouchApp, "accessibility"),
    ACTIVITY_LAUNCHER(R.string.local_adb_tool_activity_launcher, R.string.local_adb_tool_activity_launcher_desc, Icons.Filled.GridView, "activity_launcher"),
    HIDE_APPS(R.string.local_adb_tool_hide_apps, R.string.local_adb_tool_hide_apps_desc, Icons.Filled.NotificationsOff, "hide_apps"),
    LOGS(R.string.local_adb_tool_logs, R.string.local_adb_tool_logs_desc, Icons.Filled.Code, "logs"),
    FIREWALL(R.string.local_adb_tool_firewall, R.string.local_adb_tool_firewall_desc, Icons.Filled.Security, "firewall"),
    POWER(R.string.local_adb_tool_power, R.string.local_adb_tool_power_desc, Icons.Filled.PowerSettingsNew, "power"),
    QS_TILES(R.string.local_adb_tool_qs_tiles, R.string.local_adb_tool_qs_tiles_desc, Icons.Filled.Tune, "qs_tiles"),
    PERMISSION_HISTORY(R.string.local_adb_tool_permission_history, R.string.local_adb_tool_permission_history_desc, Icons.Filled.Schedule, "permission_history"),
    SHELL(R.string.local_adb_tool_shell, R.string.local_adb_tool_shell_desc, Icons.Filled.Terminal, "shell"),
    FORCE_DARK(R.string.local_adb_tool_force_dark, R.string.local_adb_tool_force_dark_desc, Icons.Filled.DarkMode, "force_dark"),
    AUTOSTART(R.string.local_adb_tool_autostart, R.string.local_adb_tool_autostart_desc, Icons.Filled.RestartAlt, "autostart"),
    VOLUME_LOCK(R.string.local_adb_tool_volume_lock, R.string.local_adb_tool_volume_lock_desc, Icons.Filled.Lock, "volume_lock"),
    APP_ACTIONS(R.string.local_adb_tool_app_actions, R.string.local_adb_tool_app_actions_desc, Icons.Filled.VerifiedUser, "app_actions"),
    APP_INSTALLER(R.string.local_adb_tool_app_installer, R.string.local_adb_tool_app_installer_desc, Icons.Filled.Download, "app_installer"),
    WIFI_INFO(R.string.local_adb_tool_wifi_info, R.string.local_adb_tool_wifi_info_desc, Icons.Filled.Wifi, "wifi_info")
}

data class LocalAdbDeviceInfo(
    val model: String = "-",
    val brand: String = "-",
    val androidVersion: String = "-",
    val sdkInt: String = "-",
    val securityPatch: String = "-",
    val abi: String = "-",
    val hardware: String = "-",
    val selinux: String = "-",
    val displaySize: String = "-",
    val displayDensity: String = "-",
    val memorySummary: String = "-",
    val storageSummary: String = "-",
    val batterySummary: String = "-",
    val uidSummary: String = "-"
)

data class LocalAdbPackageEntry(
    val packageName: String,
    val uid: Int? = null
)

data class LocalAdbFileEntry(
    val name: String,
    val isDirectory: Boolean,
    val permissions: String,
    val sizeLabel: String
)

data class LocalAdbVolumeSnapshot(
    val streamKey: Int,
    val label: String,
    val current: Int,
    val max: Int
)

enum class LocalAdbPackageFilter(val flag: String, val label: String) {
    USER("-3", "User"),
    SYSTEM("-s", "System"),
    DISABLED("-d", "Hidden"),
    ALL("", "All")
}

enum class LocalAdbAppAction(val label: String, val destructive: Boolean = false) {
    FORCE_STOP("Force Stop"),
    CLEAR_CACHE("Trim Cache"),
    CLEAR_DATA("Clear Data", destructive = true),
    SUSPEND("Suspend"),
    UNSUSPEND("Unsuspend"),
    COMPILE_SPEED("DexOpt Speed")
}

enum class LocalAdbPowerAction(val label: String, val command: String, val needsConfirm: Boolean = false) {
    SLEEP("Sleep Screen", "input keyevent 223"),
    WAKE("Wake Screen", "input keyevent 224"),
    BATTERY_SAVER_ON("Battery Saver ON", "settings put global low_power 1"),
    BATTERY_SAVER_OFF("Battery Saver OFF", "settings put global low_power 0"),
    DOZE_FORCE("Force Doze Idle", "dumpsys deviceidle force-idle"),
    DOZE_UNFORCE("Exit Doze Idle", "dumpsys deviceidle unforce"),
    REBOOT("Reboot", "svc power reboot", needsConfirm = true),
    RECOVERY("Reboot Recovery", "svc power reboot recovery", needsConfirm = true),
    BOOTLOADER("Reboot Bootloader", "svc power reboot bootloader", needsConfirm = true)
}

typealias LocalAdbShellExecutor = suspend (String) -> Result<String>

object LocalAdbShellEngine {
    private val safePackageRegex = Regex("^[a-zA-Z0-9._-]+$")
    private val safeComponentRegex = Regex("^[a-zA-Z0-9._/$:-]+$")
    private val safeTileRegex = Regex("^[a-zA-Z0-9._(),/: -]+$")

    fun sanitizePackage(raw: String): String? =
        raw.trim().takeIf { it.length in 3..160 && safePackageRegex.matches(it) }

    fun sanitizeComponent(raw: String): String? =
        raw.trim().takeIf { it.length in 3..240 && safeComponentRegex.matches(it) }

    fun sanitizeShellPath(raw: String): String {
        val cleaned = raw.trim().ifBlank { "/sdcard" }
        val normalized = cleaned
            .replace('\n', ' ')
            .replace('\r', ' ')
            .replace("..", "")
        return if (normalized.startsWith("/")) normalized else "/$normalized"
    }

    fun shellQuote(value: String): String = "'${value.replace("'", "'\"'\"'")}'"

    suspend fun fetchDeviceInfo(exec: LocalAdbShellExecutor): Result<LocalAdbDeviceInfo> {
        val cmd = listOf(
            "echo MODEL=$(getprop ro.product.model)",
            "echo BRAND=$(getprop ro.product.manufacturer)",
            "echo REL=$(getprop ro.build.version.release)",
            "echo SDK=$(getprop ro.build.version.sdk)",
            "echo PATCH=$(getprop ro.build.version.security_patch)",
            "echo ABI=$(getprop ro.product.cpu.abi)",
            "echo HW=$(getprop ro.hardware)",
            "echo SELINUX=$(getenforce 2>/dev/null || echo unknown)",
            "echo SIZE=$(wm size 2>/dev/null | tail -n 1)",
            "echo DENSITY=$(wm density 2>/dev/null | tail -n 1)",
            "echo MEM=$(cat /proc/meminfo 2>/dev/null | head -n 3 | tr '\\n' ' ')",
            "echo DISK=$(df -h /data 2>/dev/null | tail -n 1)",
            "echo BATT=$(dumpsys battery 2>/dev/null | grep -E 'level:|temperature:|status:' | tr '\\n' ' ')",
            "echo UID=$(id 2>/dev/null)"
        ).joinToString("; ")
        return exec(cmd).map { output ->
            val map = output.lines()
                .mapNotNull { line ->
                    val idx = line.indexOf('=')
                    if (idx > 0) line.substring(0, idx).trim() to line.substring(idx + 1).trim() else null
                }
                .toMap()
            LocalAdbDeviceInfo(
                model = map["MODEL"].orEmpty().ifBlank { "-" },
                brand = map["BRAND"].orEmpty().ifBlank { "-" },
                androidVersion = map["REL"].orEmpty().ifBlank { "-" },
                sdkInt = map["SDK"].orEmpty().ifBlank { "-" },
                securityPatch = map["PATCH"].orEmpty().ifBlank { "-" },
                abi = map["ABI"].orEmpty().ifBlank { "-" },
                hardware = map["HW"].orEmpty().ifBlank { "-" },
                selinux = map["SELINUX"].orEmpty().ifBlank { "-" },
                displaySize = map["SIZE"].orEmpty().ifBlank { "-" },
                displayDensity = map["DENSITY"].orEmpty().ifBlank { "-" },
                memorySummary = map["MEM"].orEmpty().replace(Regex("\\s+"), " ").ifBlank { "-" },
                storageSummary = map["DISK"].orEmpty().replace(Regex("\\s+"), " ").ifBlank { "-" },
                batterySummary = map["BATT"].orEmpty().replace(Regex("\\s+"), " ").ifBlank { "-" },
                uidSummary = map["UID"].orEmpty().ifBlank { "-" }
            )
        }
    }

    suspend fun listPackages(
        exec: LocalAdbShellExecutor,
        filter: LocalAdbPackageFilter,
        includeUid: Boolean = true
    ): Result<List<LocalAdbPackageEntry>> {
        val parts = mutableListOf("pm", "list", "packages")
        if (includeUid) parts += "-U"
        if (filter.flag.isNotBlank()) parts += filter.flag
        return exec(parts.joinToString(" ")).map { output ->
            output.lines()
                .map { it.trim() }
                .filter { it.startsWith("package:") }
                .mapNotNull { line ->
                    val body = line.removePrefix("package:").trim()
                    val tokens = body.split(Regex("\\s+"))
                    val pkg = tokens.firstOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val uidToken = tokens.firstOrNull { it.startsWith("uid:") }
                        ?.removePrefix("uid:")
                        ?.substringBefore(',')
                        ?.toIntOrNull()
                    LocalAdbPackageEntry(packageName = pkg, uid = uidToken)
                }
                .sortedBy { it.packageName }
        }
    }

    suspend fun listFiles(exec: LocalAdbShellExecutor, rawPath: String): Result<List<LocalAdbFileEntry>> {
        val safePath = sanitizeShellPath(rawPath)
        return exec("ls -la ${shellQuote(safePath)} 2>&1").map { output ->
            output.lines()
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.startsWith("total ") }
                .mapNotNull { line ->
                    val cols = line.split(Regex("\\s+"), limit = 8)
                    if (cols.size >= 8 && (cols[0].startsWith("d") || cols[0].startsWith("-") || cols[0].startsWith("l"))) {
                        val name = cols[7].trim()
                        if (name == "." || name == "..") return@mapNotNull null
                        LocalAdbFileEntry(
                            name = name.substringBefore(" -> "),
                            isDirectory = cols[0].startsWith("d") || cols[0].startsWith("l"),
                            permissions = cols[0],
                            sizeLabel = cols[4]
                        )
                    } else {
                        null
                    }
                }
                .sortedWith(compareByDescending<LocalAdbFileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
        }
    }

    suspend fun readRotation(exec: LocalAdbShellExecutor): Result<Pair<Boolean, Int>> {
        val cmd = "echo AUTO=$(settings get system accelerometer_rotation); echo ROT=$(settings get system user_rotation)"
        return exec(cmd).map { out ->
            val auto = out.lines().firstOrNull { it.startsWith("AUTO=") }?.substringAfter("=")?.trim() == "1"
            val rot = out.lines().firstOrNull { it.startsWith("ROT=") }?.substringAfter("=")?.trim()?.toIntOrNull() ?: 0
            auto to rot
        }
    }

    suspend fun applyRotation(exec: LocalAdbShellExecutor, autoRotate: Boolean, userRotation: Int): Result<String> {
        val safeRot = userRotation.coerceIn(0, 3)
        val autoFlag = if (autoRotate) 1 else 0
        return exec(
            "settings put system accelerometer_rotation $autoFlag && " +
                "settings put system user_rotation $safeRot && echo OK"
        )
    }

    suspend fun readDisplayInfo(exec: LocalAdbShellExecutor): Result<String> {
        val cmd = listOf(
            "wm size",
            "wm density",
            "echo peak_hz=$(settings get system peak_refresh_rate)",
            "echo min_hz=$(settings get system min_refresh_rate)",
            "echo stay_on=$(settings get global stay_on_while_plugged_in)"
        ).joinToString("; ")
        return exec(cmd)
    }

    suspend fun readAccessibilityServices(exec: LocalAdbShellExecutor): Result<List<String>> {
        return exec("settings get secure enabled_accessibility_services").map { raw ->
            val cleaned = raw.trim()
            if (cleaned.isBlank() || cleaned == "null") {
                emptyList()
            } else {
                cleaned.split(":").map { it.trim() }.filter { it.isNotBlank() }
            }
        }
    }

    suspend fun writeAccessibilityServices(exec: LocalAdbShellExecutor, services: List<String>): Result<String> {
        val valid = services.mapNotNull { sanitizeComponent(it) }.distinct()
        return if (valid.isEmpty()) {
            exec("settings delete secure enabled_accessibility_services && settings put secure accessibility_enabled 0 && echo Cleared")
        } else {
            val joined = valid.joinToString(":")
            exec("settings put secure enabled_accessibility_services ${shellQuote(joined)} && settings put secure accessibility_enabled 1 && echo Updated")
        }
    }

    suspend fun listPackageActivities(exec: LocalAdbShellExecutor, packageName: String): Result<List<String>> {
        val pkg = sanitizePackage(packageName) ?: return Result.failure(IllegalArgumentException("Invalid package name"))
        val cmd = "dumpsys package $pkg | grep -E '$pkg/' | head -n 45"
        return exec(cmd).map { out ->
            val regex = Regex("""($pkg/[A-Za-z0-9._$]+)""")
            regex.findAll(out).map { it.groupValues[1] }.distinct().sorted().toList()
        }
    }

    suspend fun launchActivity(exec: LocalAdbShellExecutor, component: String): Result<String> {
        val safeComp = sanitizeComponent(component) ?: return Result.failure(IllegalArgumentException("Invalid component"))
        return exec("am start -n ${shellQuote(safeComp)}")
    }

    suspend fun setPackageHidden(exec: LocalAdbShellExecutor, packageName: String, hide: Boolean): Result<String> {
        val pkg = sanitizePackage(packageName) ?: return Result.failure(IllegalArgumentException("Invalid package name"))
        return if (hide) {
            exec("pm disable-user --user 0 $pkg")
        } else {
            exec("pm enable $pkg")
        }
    }

    suspend fun fetchLogs(exec: LocalAdbShellExecutor, levelFilter: String, tagFilter: String): Result<String> {
        val levelSpec = when (levelFilter) {
            "E" -> "*:E"
            "W" -> "*:W"
            "I" -> "*:I"
            "D" -> "*:D"
            else -> "*:V"
        }
        val safeTag = tagFilter.trim().replace(Regex("[^A-Za-z0-9._:-]"), "")
        val cmd = if (safeTag.isNotBlank()) {
            "logcat -d -t 80 -s ${shellQuote("$safeTag:${levelSpec.substringAfter(':')}")}"
        } else {
            "logcat -d -t 80 $levelSpec"
        }
        return exec(cmd)
    }

    suspend fun listFirewallBlockedUids(exec: LocalAdbShellExecutor): Result<Set<Int>> {
        return exec("cmd netpolicy list restrict-background-blacklist").map { out ->
            Regex("""\b\d{4,6}\b""").findAll(out).mapNotNull { it.value.toIntOrNull() }.toSet()
        }
    }

    suspend fun setFirewallBlockedUid(exec: LocalAdbShellExecutor, uid: Int, block: Boolean): Result<String> {
        val op = if (block) "add" else "remove"
        return exec("cmd netpolicy $op restrict-background-blacklist $uid")
    }

    suspend fun readQsTiles(exec: LocalAdbShellExecutor): Result<List<String>> {
        return exec("settings get secure sysui_qs_tiles").map { raw ->
            val trimmed = raw.trim()
            if (trimmed.isBlank() || trimmed == "null") {
                emptyList()
            } else {
                trimmed.split(",").map { it.trim() }.filter { it.isNotBlank() }
            }
        }
    }

    suspend fun writeQsTiles(exec: LocalAdbShellExecutor, tiles: List<String>): Result<String> {
        val clean = tiles.map { it.trim() }.filter { it.isNotBlank() && safeTileRegex.matches(it) }
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Tile list cannot be empty"))
        return exec("settings put secure sysui_qs_tiles ${shellQuote(clean.joinToString(","))} && echo Saved")
    }

    suspend fun fetchPermissionHistory(exec: LocalAdbShellExecutor, packageName: String): Result<String> {
        val pkg = sanitizePackage(packageName) ?: return Result.failure(IllegalArgumentException("Invalid package name"))
        return exec("cmd appops get $pkg 2>&1 | head -n 60")
    }

    suspend fun setRuntimePermission(
        exec: LocalAdbShellExecutor,
        packageName: String,
        permission: String,
        grant: Boolean
    ): Result<String> {
        val pkg = sanitizePackage(packageName) ?: return Result.failure(IllegalArgumentException("Invalid package name"))
        val safePerm = sanitizePackage(permission) ?: return Result.failure(IllegalArgumentException("Invalid permission"))
        val verb = if (grant) "grant" else "revoke"
        return exec("pm $verb $pkg $safePerm && echo OK")
    }

    suspend fun setForceDark(exec: LocalAdbShellExecutor, nightMode: String?, forceHwuiDark: Boolean?): Result<String> {
        val cmds = mutableListOf<String>()
        if (nightMode in setOf("yes", "no", "auto")) {
            cmds += "cmd uimode night $nightMode"
        }
        if (forceHwuiDark != null) {
            cmds += "setprop debug.hwui.force_dark ${if (forceHwuiDark) "true" else "false"}"
        }
        if (cmds.isEmpty()) return Result.success("No changes")
        return exec(cmds.joinToString(" && "))
    }

    suspend fun setAutostart(exec: LocalAdbShellExecutor, packageName: String, allow: Boolean): Result<String> {
        val pkg = sanitizePackage(packageName) ?: return Result.failure(IllegalArgumentException("Invalid package name"))
        val mode = if (allow) "allow" else "ignore"
        return exec(
            "cmd appops set $pkg RUN_ANY_IN_BACKGROUND $mode && " +
                "cmd appops set $pkg RUN_IN_BACKGROUND $mode && echo OK"
        )
    }

    suspend fun setStandbyBucket(exec: LocalAdbShellExecutor, packageName: String, bucket: String): Result<String> {
        val pkg = sanitizePackage(packageName) ?: return Result.failure(IllegalArgumentException("Invalid package name"))
        if (bucket !in setOf("active", "working_set", "frequent", "rare", "restricted")) {
            return Result.failure(IllegalArgumentException("Invalid standby bucket"))
        }
        return exec("am set-standby-bucket $pkg $bucket && echo OK")
    }

    suspend fun readVolumes(exec: LocalAdbShellExecutor): Result<List<LocalAdbVolumeSnapshot>> {
        val streams = listOf(
            3 to "Media",
            2 to "Ring",
            4 to "Alarm",
            5 to "Notification"
        )
        val cmd = streams.joinToString("; ") { (id, _) ->
            "echo S$id=$(cmd media_session volume --stream $id --get 2>/dev/null | grep -i 'volume is' | head -n 1)"
        }
        return exec(cmd).map { out ->
            val lines = out.lines()
            streams.map { (id, label) ->
                val line = lines.firstOrNull { it.startsWith("S$id=") }.orEmpty()
                val cur = Regex("""volume is (\d+)""").find(line)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                val max = Regex("""\.\.(\d+)""").find(line)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 15
                LocalAdbVolumeSnapshot(id, label, cur, max.coerceAtLeast(1))
            }
        }
    }

    suspend fun setStreamVolume(exec: LocalAdbShellExecutor, stream: Int, level: Int): Result<String> {
        val safeStream = stream.coerceIn(0, 10)
        val safeLevel = level.coerceIn(0, 30)
        return exec("cmd media_session volume --stream $safeStream --set $safeLevel")
    }

    suspend fun runAppAction(exec: LocalAdbShellExecutor, packageName: String, action: LocalAdbAppAction): Result<String> {
        val pkg = sanitizePackage(packageName) ?: return Result.failure(IllegalArgumentException("Invalid package name"))
        val cmd = when (action) {
            LocalAdbAppAction.FORCE_STOP -> "am force-stop $pkg && echo Force-stopped $pkg"
            LocalAdbAppAction.CLEAR_CACHE -> "pm trim-caches 128M && echo Trimmed app caches"
            LocalAdbAppAction.CLEAR_DATA -> "pm clear $pkg"
            LocalAdbAppAction.SUSPEND -> "pm suspend $pkg"
            LocalAdbAppAction.UNSUSPEND -> "pm unsuspend $pkg"
            LocalAdbAppAction.COMPILE_SPEED -> "cmd package compile -m speed-profile -f $pkg"
        }
        return exec(cmd)
    }

    suspend fun fetchWifiInfo(exec: LocalAdbShellExecutor): Result<String> {
        val cmd = listOf(
            "echo === WI-FI STATUS ===",
            "cmd wifi status 2>&1 | head -n 20",
            "echo",
            "echo === SAVED NETWORKS ===",
            "cmd wifi list-networks 2>&1 | head -n 40"
        ).joinToString("; ")
        return exec(cmd)
    }
}
