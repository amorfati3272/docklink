package com.example.ui

import android.net.Uri
import com.example.DockLinkApplication
import com.example.core.adb.AdbTcpClient
import com.example.core.model.TargetAppEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * Handles remote APK sideloading (self-install and custom APK push), self-launch,
 * and Game Mode target app listing over Wireless ADB.
 */
class AdbRemoteInstallDelegate(
    private val app: DockLinkApplication,
    private val scope: CoroutineScope,
    private val adbClient: AdbTcpClient,
    private val isInstallingProvider: () -> Boolean,
    private val onInstallingChanged: (Boolean) -> Unit,
    private val onLoadingAppsChanged: (Boolean) -> Unit,
    private val onTargetAppsLoaded: (List<TargetAppEntry>) -> Unit,
    private val logEvent: (category: String, message: String) -> Unit,
    private val appendShellOutput: (String) -> Unit,
    private val showBanner: (String) -> Unit
) {
    fun loadTargetApps() {
        if (!adbClient.isConnected()) {
            showBanner("Connect Wireless ADB first to load target apps")
            return
        }
        scope.launch(Dispatchers.IO) {
            onLoadingAppsChanged(true)
            val result = adbClient.listTargetApps()
            result.onSuccess { apps ->
                onTargetAppsLoaded(apps)
                onLoadingAppsChanged(false)
                logEvent("ADB", "Loaded ${apps.size} apps for Game Mode picker")
            }.onFailure { err ->
                onLoadingAppsChanged(false)
                showBanner(err.message ?: "Unable to query apps")
            }
        }
    }

    fun installSelfOnConnectedTarget() {
        if (!adbClient.isConnected()) {
            showBanner("Pair & connect a target device via Wireless ADB first")
            return
        }
        if (isInstallingProvider()) return

        scope.launch(Dispatchers.IO) {
            onInstallingChanged(true)
            try {
                val targetAbis = adbClient.getTargetAbis()
                val abiLabel = targetAbis.joinToString(", ").ifBlank { "unknown" }
                appendShellOutput("Target CPU ABIs: $abiLabel")

                val freshAppInfo = runCatching {
                    app.packageManager.getApplicationInfo(app.packageName, 0)
                }.getOrDefault(app.applicationInfo)

                val baseApk = listOfNotNull(
                    freshAppInfo.publicSourceDir,
                    freshAppInfo.sourceDir,
                    app.applicationInfo.publicSourceDir,
                    app.applicationInfo.sourceDir
                )
                    .map { File(it) }
                    .firstOrNull { it.exists() && it.isFile && it.canRead() && it.length() > 0L }

                if (baseApk == null) {
                    val msg = "Could not locate readable base.apk for DockLink on this device."
                    appendShellOutput("error: $msg")
                    showBanner(msg)
                    return@launch
                }

                val splitApks = (
                    freshAppInfo.splitPublicSourceDirs.orEmpty().toList() +
                        freshAppInfo.splitSourceDirs.orEmpty().toList() +
                        app.applicationInfo.splitPublicSourceDirs.orEmpty().toList() +
                        app.applicationInfo.splitSourceDirs.orEmpty().toList()
                    )
                    .distinct()
                    .map { File(it) }
                    .filter { it.exists() && it.isFile && it.canRead() && it.length() > 0L && it.absolutePath != baseApk.absolutePath }

                val allApks = listOf(baseApk) + splitApks
                appendShellOutput("APK files (${allApks.size}): ${allApks.joinToString { "${it.name} (${it.length() / 1024} KB)" }}")
                logEvent("ADB", "Installing DockLink (${allApks.size} APK file(s)) to target ($abiLabel)...")

                val result = adbClient.installApks(allApks) { progress ->
                    appendShellOutput(progress)
                }

                result.onSuccess { out ->
                    appendShellOutput("Installed DockLink: $out")
                    logEvent("ADB", "DockLink installed on target successfully")
                    showBanner("DockLink installed! Launching on target...")
                    delay(1_000L)
                    launchSelfInternal()
                }.onFailure { err ->
                    val raw = err.message ?: "APK install failed"
                    val hint = when {
                        raw.contains("MISSING_SPLIT", ignoreCase = true) ->
                            "This phone's DockLink build is a split App Bundle (${allApks.size} file(s)). Android rejected it because a required split is missing for target ($abiLabel). Use 'Push .APK' with a single standalone/universal APK instead."
                        raw.contains("NO_MATCHING_ABIS", ignoreCase = true) || raw.contains("ABI", ignoreCase = true) ->
                            "CPU mismatch: this phone's split APK does not include native libraries for target ($abiLabel). Use 'Push .APK' with a matching or universal APK."
                        raw.contains("UPDATE_INCOMPATIBLE", ignoreCase = true) ->
                            "A copy of DockLink signed with a different key is already installed on the target. Uninstall it on the target first, then retry."
                        else -> raw
                    }
                    appendShellOutput("error: $raw")
                    if (hint != raw) appendShellOutput("tip: $hint")
                    logEvent("ADB", "ADB remote install failed: $raw")
                    showBanner(hint)
                }
            } finally {
                onInstallingChanged(false)
            }
        }
    }

    fun installCustomApkUriOnTarget(uri: Uri) {
        if (!adbClient.isConnected()) {
            showBanner("Pair & connect your Watch or TV via Wireless ADB first")
            return
        }
        if (isInstallingProvider()) return

        scope.launch(Dispatchers.IO) {
            onInstallingChanged(true)
            val tempApk = File(app.cacheDir, "adb_push_${System.currentTimeMillis()}.apk")
            try {
                appendShellOutput("Staging selected APK for Wireless ADB push...")
                app.contentResolver.openInputStream(uri)?.use { input ->
                    tempApk.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("Could not read selected APK file")

                val parsedPkg = runCatching {
                    @Suppress("DEPRECATION")
                    app.packageManager.getPackageArchiveInfo(tempApk.absolutePath, 0)?.packageName
                }.getOrNull()

                val sizeKb = (tempApk.length() / 1024L).coerceAtLeast(1L)
                appendShellOutput("$ adb install selected.apk ($sizeKb KB${parsedPkg?.let { ", $it" }.orEmpty()})")
                logEvent("ADB", "Pushing custom APK ($sizeKb KB) to target...")

                val result = adbClient.installApks(listOf(tempApk)) { progress ->
                    appendShellOutput(progress)
                }

                result.onSuccess { out ->
                    appendShellOutput("Installed APK: $out")
                    logEvent("ADB", "Custom APK installed on target: ${parsedPkg ?: "unknown"}")
                    showBanner("APK installed on target!")
                    if (!parsedPkg.isNullOrBlank()) {
                        delay(1_000L)
                        adbClient.verifyAndLaunchPackage(parsedPkg)
                            .onSuccess { appendShellOutput("Launched $parsedPkg on target") }
                            .onFailure { appendShellOutput("Installed $parsedPkg (open from watch launcher)") }
                    }
                }.onFailure { err ->
                    val msg = err.message ?: "APK push failed"
                    appendShellOutput("error: $msg")
                    logEvent("ADB", "Custom APK install failed: $msg")
                    showBanner(msg)
                }
            } catch (e: Exception) {
                val msg = e.message ?: "Failed to stage selected APK"
                appendShellOutput("error: $msg")
                showBanner(msg)
            } finally {
                runCatching { tempApk.delete() }
                onInstallingChanged(false)
            }
        }
    }

    fun launchSelfOnConnectedTarget() {
        if (!adbClient.isConnected()) {
            showBanner("Connect Wireless ADB to your Watch or TV first")
            return
        }
        scope.launch(Dispatchers.IO) {
            launchSelfInternal()
        }
    }

    private suspend fun launchSelfInternal() {
        val pkg = app.packageName
        appendShellOutput("$ adb shell am start -n $pkg/com.example.MainActivity")
        adbClient.verifyAndLaunchPackage(pkg, "com.example.MainActivity")
            .onSuccess { out ->
                appendShellOutput(out.ifBlank { "Launched DockLink on target" })
                showBanner("Launched DockLink on target")
            }
            .onFailure { err ->
                appendShellOutput("error: ${err.message ?: "launch failed"}")
                showBanner(err.message ?: "DockLink not found on target yet")
            }
    }
}
