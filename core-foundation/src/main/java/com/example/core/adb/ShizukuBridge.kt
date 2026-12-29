package com.example.core.adb

import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

data class ShizukuStatus(
    val isInstalled: Boolean = false,
    val isBinderAlive: Boolean = false,
    val isPermissionGranted: Boolean = false,
    val uid: Int = -1,
    val versionLabel: String = "-",
    val embeddedAdbConnected: Boolean = false,
    val embeddedAdbEndpoint: String = "",
    val embeddedAdbBusy: Boolean = false,
    val embeddedAdbBanner: String = "",
    val lastError: String? = null
) {
    val isExternalShizukuReady: Boolean get() = isBinderAlive && isPermissionGranted
    val isReady: Boolean get() = isExternalShizukuReady || embeddedAdbConnected
    val activeBackendLabel: String
        get() = when {
            isExternalShizukuReady -> "External Shizuku $versionLabel"
            embeddedAdbConnected -> "Embedded Local ADB ($embeddedAdbEndpoint)"
            else -> "Inactive"
        }
}

/**
 * Dual-backend local privileged shell bridge:
 * 1. Embedded Local ADB (mini-Shizuku) using DockLink's built-in Wireless Debugging TLS 1.3
 *    loopback client (`127.0.0.1:<port>`) — requires no external Shizuku app installation.
 * 2. External `rikka.shizuku` binder when Shizuku is running and authorized on this device.
 */
class ShizukuBridge(
    private val context: Context,
    keyManager: AdbKeyManager? = null
) {
    private val localKeyManager: AdbKeyManager by lazy { keyManager ?: AdbKeyManager(context) }
    private val embeddedPairingClient: AdbPairingClient by lazy { AdbPairingClient(localKeyManager) }
    private val embeddedAdbClient: AdbTcpClient by lazy { AdbTcpClient(localKeyManager) }

    private val _status = MutableStateFlow(ShizukuStatus())
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener { refreshStatus() }
    private val binderDeadListener = Shizuku.OnBinderDeadListener { refreshStatus() }
    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, _ ->
        if (requestCode == REQUEST_CODE) {
            refreshStatus()
        }
    }

    init {
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        }
        refreshStatus()
    }

    fun release() {
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        }
        runCatching { embeddedAdbClient.disconnect() }
    }

    fun refreshStatus(): ShizukuStatus {
        val installed = runCatching {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        }.getOrDefault(false)

        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val granted = if (alive) {
            runCatching {
                !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
        } else {
            false
        }
        val uid = if (alive) runCatching { Shizuku.getUid() }.getOrDefault(-1) else -1
        val version = if (alive) runCatching { "v${Shizuku.getVersion()}" }.getOrDefault("-") else "-"

        val localConnected = runCatching { embeddedAdbClient.isConnected() }.getOrDefault(false)
        val localEndpoint = if (localConnected) embeddedAdbClient.connectedEndpoint.value.orEmpty() else ""
        val localBanner = if (localConnected) embeddedAdbClient.deviceBanner.value.orEmpty() else ""

        val next = _status.value.copy(
            isInstalled = installed,
            isBinderAlive = alive,
            isPermissionGranted = granted,
            uid = if (alive) uid else if (localConnected) 2000 else -1,
            versionLabel = version,
            embeddedAdbConnected = localConnected,
            embeddedAdbEndpoint = localEndpoint,
            embeddedAdbBanner = localBanner
        )
        _status.value = next
        return next
    }

    fun requestPermission(): Boolean {
        val st = refreshStatus()
        if (!st.isBinderAlive || st.isPermissionGranted) return st.isPermissionGranted
        return runCatching {
            Shizuku.requestPermission(REQUEST_CODE)
            true
        }.getOrDefault(false)
    }

    /**
     * Pairs DockLink's embedded local ADB bridge against this device's Wireless Debugging
     * pairing port (`127.0.0.1:<pairingPort>`) using the 6-digit code from Developer Options.
     */
    suspend fun pairEmbeddedLocalAdb(pairingPort: Int, pairingCode: String): Result<String> =
        withContext(Dispatchers.IO) {
            _status.update { it.copy(embeddedAdbBusy = true, lastError = null) }
            val result = embeddedPairingClient.pair(
                host = LOOPBACK_HOST,
                pairingPort = pairingPort,
                pairingCode = pairingCode
            )
            result.fold(
                onSuccess = { guid ->
                    _status.update { it.copy(embeddedAdbBusy = false, lastError = null) }
                    refreshStatus()
                    Result.success(guid)
                },
                onFailure = { err ->
                    val msg = "Failed to pair (ADB)"
                    _status.update { it.copy(embeddedAdbBusy = false, lastError = msg) }
                    Result.failure(err)
                }
            )
        }

    /**
     * Connects DockLink's embedded local ADB bridge to `127.0.0.1:<connectPort>` (Wireless
     * Debugging port or `adb tcpip 5555`) to provide Shizuku-equivalent shell execution (UID 2000).
     */
    suspend fun connectEmbeddedLocalAdb(connectPort: Int): Result<String> =
        withContext(Dispatchers.IO) {
            if (connectPort !in 1..65535) {
                val err = IllegalArgumentException("Enter a valid local Wireless Debugging port (1–65535)")
                _status.update { it.copy(lastError = err.message) }
                return@withContext Result.failure(err)
            }
            _status.update { it.copy(embeddedAdbBusy = true, lastError = null) }
            val res = embeddedAdbClient.connect(LOOPBACK_HOST, connectPort)
            res.fold(
                onSuccess = { banner ->
                    val idCheck = embeddedAdbClient.shell("id", timeoutMs = 4_000L).getOrDefault("")
                    val detail = idCheck.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() } ?: banner
                    _status.update {
                        it.copy(
                            embeddedAdbBusy = false,
                            embeddedAdbConnected = true,
                            embeddedAdbEndpoint = "$LOOPBACK_HOST:$connectPort",
                            embeddedAdbBanner = detail,
                            uid = if (it.isExternalShizukuReady) it.uid else 2000,
                            lastError = null
                        )
                    }
                    Result.success(detail)
                },
                onFailure = { err ->
                    val msg = "Failed to connect (ADB)"
                    _status.update {
                        it.copy(
                            embeddedAdbBusy = false,
                            embeddedAdbConnected = false,
                            embeddedAdbEndpoint = "",
                            lastError = msg
                        )
                    }
                    Result.failure(err)
                }
            )
        }

    fun disconnectEmbeddedLocalAdb() {
        runCatching { embeddedAdbClient.disconnect() }
        _status.update {
            it.copy(
                embeddedAdbConnected = false,
                embeddedAdbEndpoint = "",
                embeddedAdbBanner = "",
                embeddedAdbBusy = false,
                lastError = null
            )
        }
        refreshStatus()
    }

    fun setEmbeddedAdbBusy(busy: Boolean, error: String? = null) {
        _status.update { it.copy(embeddedAdbBusy = busy, lastError = error) }
    }

    /**
     * Runs a privileged local shell command via External Shizuku (if ready) or DockLink's
     * Embedded Local ADB bridge (`127.0.0.1`).
     */
    suspend fun runShell(command: String): Result<String> = withContext(Dispatchers.IO) {
        val st = refreshStatus()
        var externalFailure: Throwable? = null
        if (st.isExternalShizukuReady) {
            val externalResult = runCatching {
                val method = Shizuku::class.java.getDeclaredMethod(
                    "newProcess",
                    Array<String>::class.java,
                    Array<String>::class.java,
                    String::class.java
                )
                method.isAccessible = true
                val process = method.invoke(null, arrayOf("sh", "-c", command), null, null) as Process
                val out = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
                val err = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }
                process.waitFor()
                if (out.isNotBlank()) out.trim() else err.trim()
            }
            if (externalResult.isSuccess) return@withContext externalResult
            externalFailure = externalResult.exceptionOrNull()
        }

        if (embeddedAdbClient.isConnected()) {
            val localRes = embeddedAdbClient.shell(command, timeoutMs = 8_000L)
            if (localRes.isFailure) {
                refreshStatus()
            }
            return@withContext localRes
        }

        val reason = if (externalFailure != null) {
            "External Shizuku restricted direct shell (${externalFailure.javaClass.simpleName}); connect Local Wireless ADB (127.0.0.1) in DockLink for full UID 2000 shell access."
        } else {
            "Local privileged bridge inactive. Connect Local ADB (127.0.0.1) or authorize external Shizuku."
        }
        Result.failure(IllegalStateException(reason))
    }

    /**
     * Installs one or more local APK files onto this device via External Shizuku (if ready) or
     * Embedded Local ADB (`127.0.0.1`), tagging the install session with `-i com.android.vending`
     * so Android records Google Play Store as the installer package.
     */
    suspend fun installApksWithPlayStoreTag(
        apkFiles: List<File>,
        installerPackage: String = AdbTcpClient.PLAY_STORE_INSTALLER_PACKAGE,
        onProgress: (String) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        val validFiles = apkFiles
            .distinctBy { it.absolutePath }
            .filter { it.exists() && it.isFile && it.canRead() && it.length() > 0L }
        if (validFiles.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("No readable APK files found on device"))
        }

        val st = refreshStatus()
        if (st.isExternalShizukuReady) {
            return@withContext installApksViaExternalShizuku(
                validFiles = validFiles,
                installerPackage = installerPackage,
                onProgress = onProgress
            )
        }

        if (embeddedAdbClient.isConnected()) {
            return@withContext embeddedAdbClient.installApks(
                apkFiles = validFiles,
                installerPackage = installerPackage,
                onProgress = onProgress
            )
        }

        Result.failure(
            IllegalStateException(
                "Local privileged bridge inactive. Connect Local ADB (127.0.0.1) or authorize external Shizuku."
            )
        )
    }

    private suspend fun installApksViaExternalShizuku(
        validFiles: List<File>,
        installerPackage: String,
        onProgress: (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        val safeInstaller = installerPackage
            .trim()
            .takeIf { it.matches(PACKAGE_REGEX) }
        val totalSize = validFiles.sumOf { it.length() }
        val createCommands = buildList {
            if (safeInstaller != null) {
                add("pm install-create -i $safeInstaller -r -g -S $totalSize")
                add("pm install-create -i $safeInstaller -r -S $totalSize")
                add("pm install-create -i $safeInstaller -r")
            }
            add("pm install-create -r -g -S $totalSize")
            add("pm install-create -r -S $totalSize")
            add("pm install-create -r")
        }

        var createOut = ""
        var sessionId: String? = null
        var usedCommand = ""
        for (cmd in createCommands) {
            val res = runExternalShizukuShell(cmd)
            createOut = res.getOrElse { it.message.orEmpty() }
            sessionId = Regex("\\[(\\d+)]").find(createOut)?.groupValues?.getOrNull(1)
            if (sessionId != null) {
                usedCommand = cmd
                break
            }
        }
        if (sessionId == null) {
            return@withContext Result.failure(IllegalStateException("Local ADB pm install-create failed: $createOut"))
        }

        val installerNote = if (safeInstaller != null && usedCommand.contains("-i $safeInstaller")) {
            " · installer: $safeInstaller"
        } else {
            ""
        }
        onProgress("Created Local ADB session #$sessionId (${validFiles.size} APK(s), ${totalSize / 1024} KB$installerNote)")

        try {
            val usedNames = HashSet<String>()
            validFiles.forEachIndexed { idx, file ->
                val size = file.length()
                val rawName = file.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                var splitName = when {
                    idx == 0 && rawName.equals("base.apk", ignoreCase = true) -> "base.apk"
                    rawName.endsWith(".apk", ignoreCase = true) && rawName.length >= 5 -> rawName
                    idx == 0 -> "base.apk"
                    else -> "split_$idx.apk"
                }
                if (!usedNames.add(splitName)) {
                    splitName = "split_${idx}_${rawName.take(24)}"
                    if (!splitName.endsWith(".apk", ignoreCase = true)) splitName += ".apk"
                    usedNames.add(splitName)
                }
                onProgress("Streaming $splitName (${size / 1024} KB) via Local ADB...")
                val writeRes = runExternalShizukuStreamingWrite(
                    command = "pm install-write -S $size $sessionId $splitName -",
                    file = file
                )
                val writeOut = writeRes.getOrElse { err ->
                    runCatching { runExternalShizukuShell("pm install-abandon $sessionId") }
                    return@withContext Result.failure(err)
                }
                if (writeOut.contains("Failure", ignoreCase = true) || writeOut.contains("Error", ignoreCase = true)) {
                    runCatching { runExternalShizukuShell("pm install-abandon $sessionId") }
                    return@withContext Result.failure(IllegalStateException(writeOut))
                }
            }

            onProgress("Committing Local ADB install session #$sessionId...")
            val commitOut = runExternalShizukuShell("pm install-commit $sessionId")
                .getOrElse { return@withContext Result.failure(it) }
            if (commitOut.contains("Success", ignoreCase = true)) {
                Result.success(commitOut)
            } else {
                Result.failure(IllegalStateException(commitOut.ifBlank { "Local ADB install commit failed" }))
            }
        } catch (e: Exception) {
            runCatching { runExternalShizukuShell("pm install-abandon $sessionId") }
            Result.failure(e)
        }
    }

    private fun runExternalShizukuShell(command: String): Result<String> = runCatching {
        val process = invokeShizukuNewProcess(command)
        val out = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
        val err = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }
        process.waitFor()
        if (out.isNotBlank()) out.trim() else err.trim()
    }

    private fun runExternalShizukuStreamingWrite(command: String, file: File): Result<String> = runCatching {
        val process = invokeShizukuNewProcess(command)
        file.inputStream().use { input ->
            process.outputStream.use { output ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                }
                output.flush()
            }
        }
        val out = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
        val err = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }
        process.waitFor(120, TimeUnit.SECONDS)
        if (out.isNotBlank()) out.trim() else err.trim()
    }

    private fun invokeShizukuNewProcess(command: String): Process {
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        )
        method.isAccessible = true
        return method.invoke(null, arrayOf("sh", "-c", command), null, null) as Process
    }

    suspend fun injectTap(x: Int, y: Int): Result<String> =
        runShell("input tap ${x.coerceAtLeast(0)} ${y.coerceAtLeast(0)}")

    suspend fun injectSwipe(x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Int = 80): Result<String> =
        runShell(
            "input swipe ${x1.coerceAtLeast(0)} ${y1.coerceAtLeast(0)} " +
                "${x2.coerceAtLeast(0)} ${y2.coerceAtLeast(0)} ${durationMs.coerceIn(20, 2000)}"
        )

    suspend fun injectMotionEvent(action: String, x: Int, y: Int): Result<String> {
        val safeAction = when (action.uppercase()) {
            "DOWN", "MOVE", "UP" -> action.uppercase()
            else -> "DOWN"
        }
        return runShell("input motionevent $safeAction ${x.coerceAtLeast(0)} ${y.coerceAtLeast(0)}")
    }

    suspend fun injectKeyEvent(androidKeyCode: Int): Result<String> =
        runShell("input keyevent ${androidKeyCode.coerceIn(0, 350)}")

    suspend fun injectText(text: String): Result<String> {
        val sanitized = text
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace(" ", "%s")
            .take(180)
        return runShell("input text \"$sanitized\"")
    }

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val LOOPBACK_HOST = "127.0.0.1"
        private const val REQUEST_CODE = 4207
        private val PACKAGE_REGEX = Regex("^[A-Za-z0-9._]+$")
    }
}
