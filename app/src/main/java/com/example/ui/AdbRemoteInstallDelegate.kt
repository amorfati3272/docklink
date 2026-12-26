package com.example.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.DockLinkApplication
import com.example.core.adb.AdbTcpClient
import com.example.core.adb.ShizukuBridge
import com.example.core.model.TargetAppEntry
import com.example.core.network.DockHttpClients
import com.example.core.scrcpy.ScrcpySessionClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

data class SndcpyRemoteStatus(
    val isBusy: Boolean = false,
    val isInstalled: Boolean? = null,
    val isHiddenOnLauncher: Boolean = false,
    val autoHideWhenIdle: Boolean = false,
    val statusMessage: String = "",
    val error: String? = null
)

/**
 * Handles remote APK sideloading (self-install and custom APK push), self-launch,
 * local Shizuku Play Store-tagged APK installs, and Game Mode target app listing.
 */
class AdbRemoteInstallDelegate(
    private val app: DockLinkApplication,
    private val scope: CoroutineScope,
    private val adbClient: AdbTcpClient,
    private val shizukuBridge: ShizukuBridge,
    private val isInstallingProvider: () -> Boolean,
    private val onInstallingChanged: (Boolean) -> Unit,
    private val onWearInstallStatusChanged: (String?) -> Unit = {},
    private val onShizukuInstallStatusChanged: (String?) -> Unit = {},
    private val onLoadingAppsChanged: (Boolean) -> Unit,
    private val onTargetAppsLoaded: (List<TargetAppEntry>) -> Unit,
    private val logEvent: (category: String, message: String) -> Unit,
    private val appendShellOutput: (String) -> Unit,
    private val showBanner: (String) -> Unit,
    private val onAutoHideSndcpyChanged: (Boolean) -> Unit = {}
) {
    private val _sndcpyStatus = MutableStateFlow(SndcpyRemoteStatus())
    val sndcpyStatus: StateFlow<SndcpyRemoteStatus> = _sndcpyStatus.asStateFlow()

    fun openSndcpyGitHubReleases() {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SNDCPY_RELEASES_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(intent)
        }.onFailure {
            showBanner("Unable to open sndcpy GitHub Releases in browser")
        }
    }

    fun setSndcpyAutoHideWhenIdle(enabled: Boolean) {
        onAutoHideSndcpyChanged(enabled)
        _sndcpyStatus.update { it.copy(autoHideWhenIdle = enabled) }
        if (enabled && adbClient.isConnected() && _sndcpyStatus.value.isInstalled == true) {
            setSndcpyHiddenOnTarget(hide = true)
        }
    }

    fun refreshRemoteSndcpyStatus() {
        if (!adbClient.isConnected()) {
            _sndcpyStatus.update {
                it.copy(
                    isBusy = false,
                    isInstalled = null,
                    isHiddenOnLauncher = false,
                    statusMessage = "",
                    error = null
                )
            }
            return
        }
        scope.launch(Dispatchers.IO) {
            _sndcpyStatus.update { it.copy(isBusy = true, error = null) }
            val pkg = ScrcpySessionClient.SNDCPY_PACKAGE
            val pathOut = adbClient.shell("pm path $pkg 2>/dev/null || true", timeoutMs = 3_000L)
                .getOrDefault("")
            val installed = pathOut.contains("package:")
            val hidden = if (installed) {
                val disabledOut = adbClient.shell("pm list packages -d $pkg 2>/dev/null || true", timeoutMs = 3_000L)
                    .getOrDefault("")
                disabledOut.contains("package:$pkg")
            } else {
                false
            }
            _sndcpyStatus.update {
                it.copy(
                    isBusy = false,
                    isInstalled = installed,
                    isHiddenOnLauncher = hidden,
                    error = null
                )
            }
        }
    }

    fun downloadAndInstallSndcpyOnTarget() {
        if (!adbClient.isConnected()) {
            val msg = "Connect Wireless ADB to your TV or target first"
            _sndcpyStatus.update { it.copy(error = msg) }
            showBanner(msg)
            return
        }
        if (isInstallingProvider() || _sndcpyStatus.value.isBusy) return

        scope.launch(Dispatchers.IO) {
            onInstallingChanged(true)
            _sndcpyStatus.update {
                it.copy(isBusy = true, error = null, statusMessage = "Checking latest rom1v/sndcpy release…")
            }
            val downloadedFile = File(app.cacheDir, "gh_sndcpy_download_${System.currentTimeMillis()}.tmp")
            val extractedApk = File(app.cacheDir, "gh_sndcpy_extracted_${System.currentTimeMillis()}.apk")
            try {
                val (downloadUrl, assetName) = resolveLatestSndcpyAssetUrl()
                _sndcpyStatus.update { it.copy(statusMessage = "Downloading $assetName from GitHub…") }
                appendShellOutput("Downloading $assetName ($downloadUrl)…")

                val req = Request.Builder()
                    .url(downloadUrl)
                    .header("User-Agent", "DockLink-Android")
                    .build()
                val downloadClient = DockHttpClients.shared.newBuilder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(60, TimeUnit.SECONDS)
                    .build()
                downloadClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("GitHub download failed (HTTP ${resp.code})")
                    }
                    val body = resp.body ?: throw IllegalStateException("Empty download response")
                    body.byteStream().use { inp ->
                        downloadedFile.outputStream().use { out -> inp.copyTo(out) }
                    }
                }
                if (downloadedFile.length() <= 0L) {
                    throw IllegalStateException("Downloaded sndcpy file is empty")
                }

                val apkToInstall = if (assetName.endsWith(".zip", ignoreCase = true)) {
                    _sndcpyStatus.update { it.copy(statusMessage = "Extracting sndcpy.apk from $assetName…") }
                    var foundApk = false
                    ZipInputStream(downloadedFile.inputStream().buffered()).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory && entry.name.endsWith(".apk", ignoreCase = true)) {
                                extractedApk.outputStream().use { out -> zis.copyTo(out) }
                                foundApk = true
                                break
                            }
                            entry = zis.nextEntry
                        }
                    }
                    if (!foundApk || extractedApk.length() <= 0L) {
                        throw IllegalStateException("No .apk entry found inside $assetName")
                    }
                    extractedApk
                } else {
                    downloadedFile
                }

                _sndcpyStatus.update { it.copy(statusMessage = "Installing sndcpy on connected TV/target via ADB…") }
                appendShellOutput("$ adb install -r -g sndcpy.apk")
                val installRes = adbClient.installApks(listOf(apkToInstall)) { progress ->
                    appendShellOutput(progress)
                }
                installRes.onSuccess { out ->
                    val pkg = ScrcpySessionClient.SNDCPY_PACKAGE
                    val shouldHide = _sndcpyStatus.value.autoHideWhenIdle
                    val postCmd = buildString {
                        append("pm grant $pkg android.permission.RECORD_AUDIO 2>/dev/null || true; ")
                        append("appops set $pkg PROJECT_MEDIA allow 2>/dev/null || true")
                        if (shouldHide) {
                            append("; pm disable-user --user 0 $pkg 2>/dev/null || true")
                        }
                    }
                    adbClient.shell(postCmd, timeoutMs = 4_000L)
                    val doneMsg = if (shouldHide) {
                        "Installed sndcpy on TV and hidden from launcher (auto-enables on audio start)"
                    } else {
                        "Installed sndcpy on TV ($out)"
                    }
                    _sndcpyStatus.update {
                        it.copy(
                            isBusy = false,
                            isInstalled = true,
                            isHiddenOnLauncher = shouldHide,
                            statusMessage = doneMsg,
                            error = null
                        )
                    }
                    logEvent("ADB", doneMsg)
                    showBanner(doneMsg)
                }.onFailure { err ->
                    val msg = err.message ?: "sndcpy ADB install failed"
                    _sndcpyStatus.update { it.copy(isBusy = false, error = msg, statusMessage = "") }
                    appendShellOutput("error: $msg")
                    showBanner(msg)
                }
            } catch (e: Exception) {
                val msg = e.message ?: "Unable to download/install sndcpy"
                _sndcpyStatus.update { it.copy(isBusy = false, error = msg, statusMessage = "") }
                appendShellOutput("error: $msg")
                showBanner(msg)
            } finally {
                runCatching { downloadedFile.delete() }
                runCatching { extractedApk.delete() }
                onInstallingChanged(false)
            }
        }
    }

    fun setSndcpyHiddenOnTarget(hide: Boolean) {
        if (!adbClient.isConnected()) {
            val msg = "Connect Wireless ADB to your TV or target first"
            _sndcpyStatus.update { it.copy(error = msg) }
            showBanner(msg)
            return
        }
        scope.launch(Dispatchers.IO) {
            _sndcpyStatus.update { it.copy(isBusy = true, error = null) }
            val pkg = ScrcpySessionClient.SNDCPY_PACKAGE
            val cmd = if (hide) {
                "am force-stop $pkg 2>/dev/null || true; pm disable-user --user 0 $pkg 2>&1"
            } else {
                "pm enable $pkg 2>&1"
            }
            val res = adbClient.shell(cmd, timeoutMs = 5_000L)
            res.onSuccess { out ->
                val msg = if (hide) {
                    "Hidden sndcpy from TV launcher (auto-re-enables when streaming)"
                } else {
                    "sndcpy is now visible on TV launcher"
                }
                _sndcpyStatus.update {
                    it.copy(
                        isBusy = false,
                        isInstalled = true,
                        isHiddenOnLauncher = hide,
                        statusMessage = msg,
                        error = null
                    )
                }
                appendShellOutput(out.ifBlank { msg })
                showBanner(msg)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to update sndcpy launcher visibility"
                _sndcpyStatus.update { it.copy(isBusy = false, error = msg) }
                showBanner(msg)
            }
        }
    }

    fun uninstallSndcpyFromTarget() {
        if (!adbClient.isConnected()) {
            val msg = "Connect Wireless ADB to your TV or target first"
            _sndcpyStatus.update { it.copy(error = msg) }
            showBanner(msg)
            return
        }
        scope.launch(Dispatchers.IO) {
            _sndcpyStatus.update { it.copy(isBusy = true, error = null, statusMessage = "Uninstalling sndcpy from TV…") }
            val pkg = ScrcpySessionClient.SNDCPY_PACKAGE
            val out = adbClient.shell(
                "am force-stop $pkg 2>/dev/null || true; pm uninstall $pkg 2>&1 || pm uninstall --user 0 $pkg 2>&1",
                timeoutMs = 8_000L
            ).getOrDefault("")
            val removed = out.contains("Success", ignoreCase = true) ||
                !adbClient.shell("pm path $pkg 2>/dev/null || true", timeoutMs = 2_500L)
                    .getOrDefault("").contains("package:")
            if (removed) {
                val msg = "Uninstalled sndcpy from target TV"
                _sndcpyStatus.update {
                    it.copy(
                        isBusy = false,
                        isInstalled = false,
                        isHiddenOnLauncher = false,
                        statusMessage = msg,
                        error = null
                    )
                }
                logEvent("ADB", msg)
                showBanner(msg)
            } else {
                val msg = out.lineSequence().firstOrNull()?.take(120).orEmpty().ifBlank { "Uninstall failed" }
                _sndcpyStatus.update { it.copy(isBusy = false, error = msg, statusMessage = "") }
                showBanner(msg)
            }
        }
    }

    private fun resolveLatestSndcpyAssetUrl(): Pair<String, String> {
        val fallback = SNDCPY_FALLBACK_APK_URL to "sndcpy-v1.1.apk"
        return runCatching {
            val req = Request.Builder()
                .url(SNDCPY_LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "DockLink-Android")
                .build()
            DockHttpClients.shared.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching fallback
                val json = JSONObject(resp.body?.string().orEmpty())
                val assets = json.optJSONArray("assets") ?: return@runCatching fallback
                var zipFallback: Pair<String, String>? = null
                for (i in 0 until assets.length()) {
                    val obj = assets.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "")
                    val url = obj.optString("browser_download_url", "")
                    if (url.isBlank()) continue
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        return@runCatching url to name
                    }
                    if (zipFallback == null && name.endsWith(".zip", ignoreCase = true) && !name.contains("windows", ignoreCase = true)) {
                        zipFallback = url to name
                    }
                }
                zipFallback ?: fallback
            }
        }.getOrDefault(fallback)
    }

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

    /**
     * Installs a user-picked .APK on this local device through Shizuku (or Embedded Local ADB),
     * passing `-i com.android.vending` so Android records Google Play Store as the installer.
     */
    fun installLocalApkUriViaShizuku(uri: Uri) {
        val bridgeStatus = shizukuBridge.refreshStatus()
        if (!bridgeStatus.isReady) {
            val msg = "Connect Embedded Local ADB (127.0.0.1) or authorize External Shizuku first."
            onShizukuInstallStatusChanged(msg)
            showBanner(msg)
            return
        }
        if (isInstallingProvider()) return

        scope.launch(Dispatchers.IO) {
            onInstallingChanged(true)
            val tempApk = File(app.cacheDir, "shizuku_install_${System.currentTimeMillis()}.apk")
            try {
                onShizukuInstallStatusChanged("Staging APK for ${bridgeStatus.activeBackendLabel}…")
                appendShellOutput("Staging selected APK for Local ADB install (-i com.android.vending)...")
                app.contentResolver.openInputStream(uri)?.use { input ->
                    tempApk.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("Could not read selected APK file")

                if (tempApk.length() <= 0L) {
                    throw IllegalStateException("Selected APK file is empty")
                }

                val parsedPkg = runCatching {
                    @Suppress("DEPRECATION")
                    app.packageManager.getPackageArchiveInfo(tempApk.absolutePath, 0)?.packageName
                }.getOrNull()

                if (containsPairIpProtection(listOf(tempApk))) {
                    val msg = "Blocked: selected APK includes Google Play Integrity (PairIP), which checks Play Licensing directly and still opens Play Store even with -i com.android.vending. Use a GitHub Release APK instead."
                    onShizukuInstallStatusChanged(msg)
                    appendShellOutput("error: $msg")
                    logEvent("SHIZUKU", msg)
                    showBanner(msg)
                    return@launch
                }

                val hostAbis = Build.SUPPORTED_ABIS.toList()
                val apkAbis = inspectApkAbis(listOf(tempApk))
                if (apkAbis.isNotEmpty() && hostAbis.isNotEmpty() && apkAbis.none { it in hostAbis }) {
                    val msg = "ABI mismatch: APK has [${apkAbis.joinToString(", ")}], this device requires [${hostAbis.joinToString(", ")}]."
                    onShizukuInstallStatusChanged(msg)
                    appendShellOutput("error: $msg")
                    logEvent("SHIZUKU", msg)
                    showBanner(msg)
                    return@launch
                }

                var playTagAccepted = false
                val pkgLabel = parsedPkg ?: "APK"
                logEvent("SHIZUKU", "Installing $pkgLabel locally via ${bridgeStatus.activeBackendLabel} (-i com.android.vending)...")

                val result = shizukuBridge.installApksWithPlayStoreTag(
                    apkFiles = listOf(tempApk),
                    installerPackage = AdbTcpClient.PLAY_STORE_INSTALLER_PACKAGE
                ) { progress ->
                    if (progress.contains(AdbTcpClient.PLAY_STORE_INSTALLER_PACKAGE)) {
                        playTagAccepted = true
                    }
                    onShizukuInstallStatusChanged(progress)
                    appendShellOutput(progress)
                }

                result.onSuccess { out ->
                    val tagSummary = if (playTagAccepted) {
                        "tagged as Play Store (com.android.vending)"
                    } else {
                        "ROM rejected -i flag; installed without Play Store tag"
                    }
                    val doneMsg = "Installed $pkgLabel ($tagSummary)."
                    onShizukuInstallStatusChanged(doneMsg)
                    appendShellOutput("Local ADB install succeeded ($tagSummary): $out")
                    logEvent("ADB", doneMsg)
                    showBanner(doneMsg)
                }.onFailure { err ->
                    val raw = err.message ?: "Local ADB APK install failed"
                    val hint = if (raw.contains("UPDATE_INCOMPATIBLE", ignoreCase = true)) {
                        "Signature mismatch: uninstall the existing $pkgLabel first, then retry."
                    } else {
                        raw
                    }
                    onShizukuInstallStatusChanged(hint)
                    appendShellOutput("error: $raw")
                    logEvent("SHIZUKU", "Local APK install failed: $raw")
                    showBanner(hint)
                }
            } catch (e: Exception) {
                val msg = e.message ?: "Failed to stage APK for Local ADB install"
                onShizukuInstallStatusChanged(msg)
                appendShellOutput("error: $msg")
                showBanner(msg)
            } finally {
                runCatching { tempApk.delete() }
                onInstallingChanged(false)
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
                onWearInstallStatusChanged("Inspecting connected ADB target…")
                val isWatch = adbClient.isTargetWearWatch()
                val targetAbis = adbClient.getTargetAbis()
                val abiLabel = targetAbis.joinToString(", ").ifBlank { "unknown" }
                appendShellOutput("Target profile: ${if (isWatch) "Wear OS watch" else "Phone / TV / Tablet"} • ABIs: $abiLabel")

                if (isWatch) {
                    val statusMsg = "Wear OS watch detected ($abiLabel) — installing Wear OS DockLink…"
                    onWearInstallStatusChanged(statusMsg)
                    appendShellOutput(statusMsg)
                    logEvent("ADB", statusMsg)
                    installLatestReleaseApkSndcpyStyle(
                        isWatchTarget = true,
                        targetAbis = targetAbis,
                        abiLabel = abiLabel
                    )
                    return@launch
                }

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

                val splitApks = if (baseApk != null) {
                    (
                        freshAppInfo.splitPublicSourceDirs.orEmpty().toList() +
                            freshAppInfo.splitSourceDirs.orEmpty().toList() +
                            app.applicationInfo.splitPublicSourceDirs.orEmpty().toList() +
                            app.applicationInfo.splitSourceDirs.orEmpty().toList()
                        )
                        .distinct()
                        .map { File(it) }
                        .filter { it.exists() && it.isFile && it.canRead() && it.length() > 0L && it.absolutePath != baseApk.absolutePath }
                } else {
                    emptyList()
                }

                val allApks = listOfNotNull(baseApk) + splitApks
                val apkAbis = inspectApkAbis(allApks)
                val hasPairIp = allApks.isNotEmpty() && containsPairIpProtection(allApks)
                val abiCompatible = apkAbis.isEmpty() || targetAbis.isEmpty() || apkAbis.any { it in targetAbis }

                if (allApks.isNotEmpty()) {
                    appendShellOutput("Local APK files (${allApks.size}): ${allApks.joinToString { "${it.name} (${it.length() / 1024} KB)" }}")
                }

                // Prefer sndcpy-style push -> /data/local/tmp + pm install -t -r -g + grant + am start
                // whenever we have a clean single local APK; otherwise fall back to split install or GitHub APK.
                if (baseApk != null && !hasPairIp && abiCompatible) {
                    logEvent("ADB", "Installing DockLink (${allApks.size} APK file(s)) to target ($abiLabel)...")
                    val result = if (allApks.size == 1) {
                        onWearInstallStatusChanged("Pushing DockLink APK to target…")
                        adbClient.pushAndInstallApkSndcpyStyle(
                            apkFile = baseApk,
                            remoteTempPath = TEMP_REMOTE_DOCKLINK_APK
                        ) { progress ->
                            onWearInstallStatusChanged(progress)
                            appendShellOutput(progress)
                        }
                    } else {
                        onWearInstallStatusChanged("Streaming DockLink split APKs (${allApks.size})…")
                        adbClient.installApks(allApks) { progress ->
                            onWearInstallStatusChanged(progress)
                            appendShellOutput(progress)
                        }
                    }

                    if (result.isSuccess) {
                        val out = result.getOrNull().orEmpty()
                        appendShellOutput("Installed DockLink: $out")
                        adbClient.grantDockLinkRuntimePermissions(app.packageName)
                        logEvent("ADB", "DockLink installed on target successfully")
                        onWearInstallStatusChanged("Installed DockLink! Launching…")
                        showBanner("DockLink installed! Launching on target...")
                        delay(400L)
                        launchSelfInternal(preferWatch = false, preferredPackage = app.packageName)
                        return@launch
                    }

                    val raw = result.exceptionOrNull()?.message.orEmpty()
                    val shouldTryRelease = raw.contains("MISSING_SPLIT", ignoreCase = true) ||
                        raw.contains("NO_MATCHING_ABIS", ignoreCase = true) ||
                        raw.contains("ABI", ignoreCase = true)
                    if (!shouldTryRelease) {
                        val hint = if (raw.contains("UPDATE_INCOMPATIBLE", ignoreCase = true)) {
                            "A copy of DockLink signed with a different key is already installed on the target. Uninstall it on the target first, then retry."
                        } else {
                            raw.ifBlank { "APK install failed" }
                        }
                        onWearInstallStatusChanged(hint)
                        appendShellOutput("error: $raw")
                        logEvent("ADB", "ADB remote install failed: $raw")
                        showBanner(hint)
                        return@launch
                    }
                    appendShellOutput("Local split bundle incompatible ($raw) — checking standalone release APK…")
                } else if (hasPairIp || !abiCompatible || baseApk == null) {
                    appendShellOutput("Local phone build cannot be pushed raw — checking standalone DockLink release APK…")
                }

                installLatestReleaseApkSndcpyStyle(
                    isWatchTarget = false,
                    targetAbis = targetAbis,
                    abiLabel = abiLabel
                )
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

                val isWatch = adbClient.isTargetWearWatch()
                val targetAbis = adbClient.getTargetAbis()
                val apkAbis = inspectApkAbis(listOf(tempApk))
                val sizeKb = (tempApk.length() / 1024L).coerceAtLeast(1L)
                appendShellOutput("$ adb install -t -r -g selected.apk ($sizeKb KB${parsedPkg?.let { ", $it" }.orEmpty()})")
                if (apkAbis.isNotEmpty()) {
                    appendShellOutput("APK native ABIs: ${apkAbis.joinToString(", ")} • Target: ${targetAbis.joinToString(", ").ifBlank { "unknown" }}")
                }
                if (containsPairIpProtection(listOf(tempApk))) {
                    val msg = "Blocked: selected APK contains Google Play Integrity protection (PairIP) and will redirect straight to Play Store when sideloaded. Use a direct GitHub Release docklink-wear APK instead."
                    appendShellOutput("error: $msg")
                    logEvent("ADB", msg)
                    showBanner(msg)
                    return@launch
                }
                if (apkAbis.isNotEmpty() && targetAbis.isNotEmpty() && apkAbis.none { it in targetAbis }) {
                    val msg = "ABI mismatch: selected APK only contains [${apkAbis.joinToString(", ")}] but target requires [${targetAbis.joinToString(", ")}]."
                    appendShellOutput("error: $msg")
                    logEvent("ADB", msg)
                    showBanner(msg)
                    return@launch
                }
                if (!parsedPkg.isNullOrBlank() && parsedPkg in KNOWN_DOCKLINK_PACKAGES && parsedPkg != app.packageName) {
                    appendShellOutput("note: Target APK package ($parsedPkg) differs from this phone (${app.packageName}); Wear Data Layer requires matching package IDs.")
                }
                logEvent("ADB", "Pushing custom APK ($sizeKb KB) to target...")

                val result = adbClient.pushAndInstallApkSndcpyStyle(
                    apkFile = tempApk,
                    remoteTempPath = TEMP_REMOTE_CUSTOM_APK
                ) { progress ->
                    appendShellOutput(progress)
                }

                result.onSuccess { out ->
                    appendShellOutput("Installed APK: $out")
                    logEvent("ADB", "Custom APK installed on target: ${parsedPkg ?: "unknown"}")
                    if (!parsedPkg.isNullOrBlank()) {
                        adbClient.grantDockLinkRuntimePermissions(parsedPkg)
                    }
                    showBanner("APK installed on target!")
                    if (!parsedPkg.isNullOrBlank()) {
                        delay(400L)
                        val preferredAct = if (isWatch) "com.example.wear.WearMainActivity" else null
                        adbClient.verifyAndLaunchPackage(parsedPkg, preferredAct)
                            .onSuccess { appendShellOutput("Launched $parsedPkg on target") }
                            .onFailure { appendShellOutput("Installed $parsedPkg (open from target launcher)") }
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
            val isWatch = adbClient.isTargetWearWatch()
            launchSelfInternal(preferWatch = isWatch)
        }
    }

    fun openWatchPlayStore() {
        onWearInstallStatusChanged("Opening Play Store on paired watch…")
        WearInstallHelper.openOnWatchPlayStore(
            context = app,
            packageName = WearInstallHelper.PLAY_STORE_PACKAGE
        ) { result ->
            result.onSuccess {
                val msg = "Opened DockLink on your watch's Play Store"
                onWearInstallStatusChanged(msg)
                logEvent("WEAR", msg)
                showBanner(msg)
            }.onFailure { err ->
                val msg = "Couldn't open Watch Play Store (${err.message ?: "no paired watch"}). Use 'Get Wear APK' via ADB."
                onWearInstallStatusChanged(msg)
                logEvent("WEAR", msg)
                showBanner(msg)
            }
        }
    }

    fun openGitHubReleases() {
        WearInstallHelper.openReleasesPage(app).onFailure {
            showBanner("Unable to open GitHub Releases in browser")
        }
    }

    fun downloadAndInstallLatestWearApk() {
        if (!adbClient.isConnected()) {
            showBanner("Pair & connect your Watch via Wireless ADB first")
            return
        }
        if (isInstallingProvider()) return

        scope.launch(Dispatchers.IO) {
            onInstallingChanged(true)
            try {
                val targetAbis = adbClient.getTargetAbis()
                val abiLabel = targetAbis.joinToString(", ").ifBlank { "unknown" }
                installLatestReleaseApkSndcpyStyle(
                    isWatchTarget = true,
                    targetAbis = targetAbis,
                    abiLabel = abiLabel
                )
            } finally {
                onInstallingChanged(false)
            }
        }
    }

    private suspend fun installLatestReleaseApkSndcpyStyle(
        isWatchTarget: Boolean,
        targetAbis: List<String>,
        abiLabel: String
    ) {
        val preferPlayStore = app.packageName == WearInstallHelper.PLAY_STORE_PACKAGE
        var tempApk: File? = null
        try {
            val statusFetching = "Checking latest amorfati3272/docklink release…"
            onWearInstallStatusChanged(statusFetching)
            appendShellOutput(statusFetching)

            val assetResult = if (isWatchTarget) {
                WearInstallHelper.fetchLatestWearApkAsset(preferPlayStore)
            } else {
                WearInstallHelper.fetchLatestMobileApkAsset(preferPlayStore)
            }
            val asset = assetResult.getOrElse { err ->
                val msg = err.message ?: "Failed to check latest GitHub release"
                onWearInstallStatusChanged(msg)
                appendShellOutput("error: $msg")
                showBanner(msg)
                return
            }

            val safeName = asset.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val dest = File(app.cacheDir, "gh_$safeName")
            tempApk = dest
            onWearInstallStatusChanged("Downloading ${asset.fileName}…")
            appendShellOutput("Downloading ${asset.fileName} (${asset.tagName})…")

            WearInstallHelper.downloadAssetToFile(asset, dest) { pct ->
                onWearInstallStatusChanged("Downloading ${asset.fileName} ($pct%)…")
            }.getOrElse { err ->
                val msg = err.message ?: "Download failed"
                onWearInstallStatusChanged(msg)
                appendShellOutput("error: $msg")
                showBanner(msg)
                return
            }

            val parsedPkg = runCatching {
                @Suppress("DEPRECATION")
                app.packageManager.getPackageArchiveInfo(dest.absolutePath, 0)?.packageName
            }.getOrNull()
            val apkAbis = inspectApkAbis(listOf(dest))
            if (containsPairIpProtection(listOf(dest))) {
                val msg = "Blocked: downloaded APK contains Play Integrity protection (PairIP)."
                onWearInstallStatusChanged(msg)
                appendShellOutput("error: $msg")
                showBanner(msg)
                return
            }
            if (apkAbis.isNotEmpty() && targetAbis.isNotEmpty() && apkAbis.none { it in targetAbis }) {
                val msg = "ABI mismatch: APK has [${apkAbis.joinToString(", ")}], target needs [$abiLabel]."
                onWearInstallStatusChanged(msg)
                appendShellOutput("error: $msg")
                showBanner(msg)
                return
            }

            val remoteTmp = if (isWatchTarget) TEMP_REMOTE_WEAR_APK else TEMP_REMOTE_DOCKLINK_APK
            val targetKind = if (isWatchTarget) "watch" else "device"
            onWearInstallStatusChanged("Pushing & installing ${asset.fileName} on $targetKind…")
            appendShellOutput("$ adb install -t -r -g ${asset.fileName}")
            val result = adbClient.pushAndInstallApkSndcpyStyle(
                apkFile = dest,
                remoteTempPath = remoteTmp
            ) { progress ->
                onWearInstallStatusChanged(progress)
                appendShellOutput(progress)
            }
            result.onSuccess { out ->
                appendShellOutput("Installed ${if (isWatchTarget) "Wear " else ""}APK: $out")
                val pkgToGrant = parsedPkg ?: app.packageName
                adbClient.grantDockLinkRuntimePermissions(pkgToGrant)
                logEvent("ADB", "Installed ${asset.fileName} (${asset.tagName}) on $targetKind")
                val doneMsg = "Installed ${asset.tagName} on $targetKind! Launching…"
                onWearInstallStatusChanged(doneMsg)
                showBanner(doneMsg)
                delay(400L)
                launchSelfInternal(preferWatch = isWatchTarget, preferredPackage = parsedPkg)
            }.onFailure { err ->
                val raw = err.message ?: "APK install failed"
                val msg = if (raw.contains("UPDATE_INCOMPATIBLE", ignoreCase = true)) {
                    "Signature mismatch: uninstall the old DockLink copy on your $targetKind first, then retry."
                } else {
                    raw
                }
                onWearInstallStatusChanged(msg)
                appendShellOutput("error: $raw")
                logEvent("ADB", "GitHub APK install failed: $raw")
                showBanner(msg)
            }
        } finally {
            runCatching { tempApk?.delete() }
        }
    }

    private suspend fun launchSelfInternal(
        preferWatch: Boolean = false,
        preferredPackage: String? = null
    ) {
        val candidates = (listOfNotNull(preferredPackage) + listOf(app.packageName) + KNOWN_DOCKLINK_PACKAGES).distinct()
        val activities = if (preferWatch) {
            listOf("com.example.wear.WearMainActivity", "com.example.MainActivity")
        } else {
            listOf("com.example.MainActivity", "com.example.wear.WearMainActivity")
        }
        var lastError: String? = null
        for (pkg in candidates) {
            adbClient.grantDockLinkRuntimePermissions(pkg)
            for (activity in activities) {
                appendShellOutput("$ adb shell am start -n $pkg/$activity")
                val res = adbClient.verifyAndLaunchPackage(pkg, activity)
                if (res.isSuccess) {
                    val out = res.getOrNull().orEmpty()
                    appendShellOutput(out.ifBlank { "Launched $pkg on target" })
                    showBanner("Launched DockLink on target")
                    return
                }
                lastError = res.exceptionOrNull()?.message
            }
        }
        appendShellOutput("error: ${lastError ?: "launch failed"}")
        showBanner(lastError ?: "DockLink not found on target yet")
    }

    private fun inspectApkAbis(apkFiles: List<File>): Set<String> {
        val abis = LinkedHashSet<String>()
        apkFiles.forEach { file ->
            runCatching {
                ZipFile(file).use { zip ->
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val name = entries.nextElement().name
                        if (name.startsWith("lib/") && name.endsWith(".so")) {
                            val parts = name.split('/')
                            if (parts.size >= 3 && parts[1].isNotBlank()) {
                                abis.add(parts[1])
                            }
                        }
                    }
                }
            }
        }
        return abis
    }

    private fun containsPairIpProtection(apkFiles: List<File>): Boolean {
        apkFiles.forEach { file ->
            val found = runCatching {
                ZipFile(file).use { zip ->
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val name = entries.nextElement().name.lowercase()
                        if (name.contains("pairip") || name.endsWith("libpairipcore.so")) {
                            return@use true
                        }
                    }
                    false
                }
            }.getOrDefault(false)
            if (found) return true
        }
        return false
    }

    private fun isInstalledFromPlayStore(): Boolean = runCatching {
        val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            app.packageManager.getInstallSourceInfo(app.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            app.packageManager.getInstallerPackageName(app.packageName)
        }
        installer == "com.android.vending"
    }.getOrDefault(false)

    companion object {
        private const val SNDCPY_RELEASES_URL = "https://github.com/rom1v/sndcpy/releases"
        private const val SNDCPY_LATEST_RELEASE_API = "https://api.github.com/repos/rom1v/sndcpy/releases/latest"
        private const val SNDCPY_FALLBACK_APK_URL = "https://github.com/rom1v/sndcpy/releases/download/v1.1/sndcpy-v1.1.apk"
        private const val TEMP_REMOTE_DOCKLINK_APK = "/data/local/tmp/docklink-install.apk"
        private const val TEMP_REMOTE_WEAR_APK = "/data/local/tmp/docklink-wear.apk"
        private const val TEMP_REMOTE_CUSTOM_APK = "/data/local/tmp/docklink-custom.apk"
        private val KNOWN_DOCKLINK_PACKAGES = listOf(
            "com.aistudio.docklink.v7k2mx",
            "com.dock.link",
            "com.dock.link.wear"
        )
    }
}
