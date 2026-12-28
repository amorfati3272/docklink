package com.example.core.link

import android.app.Application
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.SystemClock
import com.example.core.adb.AdbTcpClient
import com.example.core.network.DockHttpClients
import com.example.core.scrcpy.ScrcpySessionClient
import com.example.core.scrcpy.SndcpyHostService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipInputStream

/**
 * Live state for one-tap "This Device (Wi-Fi Sound)" inside Link → Sound & Media → Audio Output.
 * Streams audio directly FROM the connected Android target TO this device's speakers/headphones
 * by automatically checking, installing, configuring, and running sndcpy over Wireless ADB.
 */
data class RemoteSndcpyAudioState(
    val isStarting: Boolean = false,
    val isActive: Boolean = false,
    val targetLabel: String = "",
    val usingEmbeddedHost: Boolean = false,
    val statusDetail: String = "",
    val error: String? = null,
    val levelFraction: Float = 0f,
    val isMuted: Boolean = false,
    val gainPct: Int = 100,
    val delayMs: Int = 50,
    val kbps: Int = 0
)

class RemoteSndcpyAudioReceiver(
    private val app: Application,
    private val scope: CoroutineScope,
    private val adbClient: AdbTcpClient,
    private val logEvent: (String, String) -> Unit,
    private val appendShellOutput: (String) -> Unit,
    private val showBanner: (String) -> Unit
) {
    private val _state = MutableStateFlow(RemoteSndcpyAudioState())
    val state: StateFlow<RemoteSndcpyAudioState> = _state.asStateFlow()

    private val mutedFlag = AtomicBoolean(false)
    private val gainPctAtomic = AtomicInteger(100)
    private val delayMsAtomic = AtomicInteger(50)
    private val delayGeneration = AtomicInteger(0)

    private val audioLock = Any()
    @Volatile
    private var audioTrack: AudioTrack? = null
    @Volatile
    private var activeStream: AdbTcpClient.AdbBidirectionalStream? = null
    @Volatile
    private var activeEmbeddedPkg: String? = null
    @Volatile
    private var activeAutoHideExternal: Boolean = true
    @Volatile
    private var remoteCaptureStarted: Boolean = false

    private var streamJob: Job? = null

    fun start(
        targetLabel: String,
        autoHideWhenIdle: Boolean,
        ensureAdbConnected: suspend () -> Result<Unit>,
        onRemoteSndcpyInstalled: (installed: Boolean, hidden: Boolean) -> Unit = { _, _ -> }
    ) {
        stopInternal(sendRemoteStop = true, silent = true)
        val displayTarget = targetLabel.ifBlank { "Connected device" }
        activeAutoHideExternal = autoHideWhenIdle

        _state.update {
            it.copy(
                isStarting = true,
                isActive = false,
                targetLabel = displayTarget,
                usingEmbeddedHost = false,
                statusDetail = "Connecting Wireless ADB…",
                error = null,
                levelFraction = 0f,
                kbps = 0
            )
        }

        streamJob = scope.launch(Dispatchers.IO) {
            try {
                if (!adbClient.isConnected()) {
                    val connRes = ensureAdbConnected()
                    if (connRes.isFailure || !adbClient.isConnected()) {
                        val msg = connRes.exceptionOrNull()?.message
                            ?: "Connect Wireless ADB to $displayTarget to stream its sound here"
                        _state.update {
                            it.copy(
                                isStarting = false,
                                isActive = false,
                                statusDetail = "",
                                error = msg,
                                levelFraction = 0f,
                                kbps = 0
                            )
                        }
                        showBanner(msg)
                        return@launch
                    }
                }

                _state.update { it.copy(statusDetail = "Checking sndcpy on $displayTarget…") }
                val embeddedPkg = findEmbeddedSndcpyPackageOnTarget()
                val targetPkg: String
                val launchComponent: String

                if (embeddedPkg != null) {
                    activeEmbeddedPkg = embeddedPkg
                    targetPkg = embeddedPkg
                    launchComponent = "$embeddedPkg/com.example.core.scrcpy.SndcpyCaptureActivity"
                    _state.update { it.copy(usingEmbeddedHost = true) }
                    appendShellOutput("Using built-in DockLink sndcpy host ($embeddedPkg) on $displayTarget")
                } else {
                    activeEmbeddedPkg = null
                    targetPkg = ScrcpySessionClient.SNDCPY_PACKAGE
                    launchComponent = "${ScrcpySessionClient.SNDCPY_PACKAGE}/.MainActivity"
                    val pkgCheck = adbClient.shell(
                        "pm path ${ScrcpySessionClient.SNDCPY_PACKAGE} 2>/dev/null || true",
                        timeoutMs = 2_500L
                    ).getOrNull().orEmpty()

                    if (!pkgCheck.contains("package:")) {
                        installSndcpyAutomatically(displayTarget)
                        onRemoteSndcpyInstalled(true, false)
                    }
                }

                _state.update { it.copy(statusDetail = "Configuring & starting sndcpy on $displayTarget…") }
                val enablePrefix = if (targetPkg == ScrcpySessionClient.SNDCPY_PACKAGE) {
                    "pm enable $targetPkg 2>/dev/null || true; "
                } else ""
                adbClient.shell(
                    enablePrefix +
                        "pm grant $targetPkg android.permission.RECORD_AUDIO 2>/dev/null || true; " +
                        "appops set $targetPkg PROJECT_MEDIA allow 2>/dev/null || true; " +
                        "am start -n $launchComponent >/dev/null 2>&1 || true",
                    timeoutMs = 5_000L
                )
                remoteCaptureStarted = true

                _state.update {
                    it.copy(statusDetail = "Approve audio capture prompt on $displayTarget if shown…")
                }

                var opened: AdbTcpClient.AdbBidirectionalStream? = null
                for (attempt in 0 until 22) {
                    if (!isActive) break
                    delay(if (attempt == 0) 450L else 450L)
                    opened = adbClient.openBidirectionalStream("localabstract:sndcpy", timeoutMs = 1_500L).getOrNull()
                    if (opened != null) break
                }

                if (opened == null) {
                    val msg = "Timed out waiting for sndcpy on $displayTarget — tap Allow/Start Now on the device prompt and try again"
                    _state.update {
                        it.copy(
                            isStarting = false,
                            isActive = false,
                            statusDetail = "",
                            error = msg,
                            levelFraction = 0f,
                            kbps = 0
                        )
                    }
                    stopRemoteCaptureOnly()
                    showBanner(msg)
                    return@launch
                }

                activeStream = opened
                logEvent("WIFI_AUDIO", "Streaming audio from $displayTarget → This Device via sndcpy")
                showBanner("Audio routed: $displayTarget → This Device")
                _state.update {
                    it.copy(
                        isStarting = false,
                        isActive = true,
                        statusDetail = "Streaming 48 kHz PCM (${delayMsAtomic.get()} ms buffer)",
                        error = null
                    )
                }

                runPcmPlaybackLoop(BufferedInputStream(opened.inputStream, 32_768))

                // Stream ended cleanly from remote side
                _state.update {
                    it.copy(
                        isStarting = false,
                        isActive = false,
                        statusDetail = "",
                        levelFraction = 0f,
                        kbps = 0
                    )
                }
            } catch (_: CancellationException) {
                // Normal stop
            } catch (e: Exception) {
                val msg = e.message ?: "Unable to stream sound from $displayTarget"
                logEvent("WIFI_AUDIO", "Auto-sndcpy audio error: $msg")
                _state.update {
                    it.copy(
                        isStarting = false,
                        isActive = false,
                        statusDetail = "",
                        error = msg,
                        levelFraction = 0f,
                        kbps = 0
                    )
                }
                showBanner(msg)
            } finally {
                closeActiveStream()
                releaseAudioTrack()
                if (remoteCaptureStarted) {
                    stopRemoteCaptureOnly()
                }
            }
        }
    }

    fun stop(silent: Boolean = false) {
        stopInternal(sendRemoteStop = true, silent = silent)
    }

    fun setMuted(muted: Boolean) {
        mutedFlag.set(muted)
        _state.update { it.copy(isMuted = muted) }
    }

    fun setGainPct(gainPct: Int) {
        val clamped = gainPct.coerceIn(0, 200)
        gainPctAtomic.set(clamped)
        _state.update { it.copy(gainPct = clamped) }
    }

    fun setDelayMs(delayMs: Int) {
        val clamped = delayMs.coerceIn(20, 250)
        if (delayMsAtomic.getAndSet(clamped) != clamped) {
            delayGeneration.incrementAndGet()
        }
        _state.update {
            it.copy(
                delayMs = clamped,
                statusDetail = if (it.isActive) "Streaming 48 kHz PCM ($clamped ms buffer)" else it.statusDetail
            )
        }
    }

    fun release() {
        stopInternal(sendRemoteStop = false, silent = true)
    }

    private fun stopInternal(sendRemoteStop: Boolean, silent: Boolean) {
        val wasRunning = _state.value.isActive || _state.value.isStarting
        streamJob?.cancel()
        streamJob = null
        closeActiveStream()
        releaseAudioTrack()

        if (sendRemoteStop && remoteCaptureStarted) {
            val embeddedPkg = activeEmbeddedPkg
            val autoHide = activeAutoHideExternal
            remoteCaptureStarted = false
            activeEmbeddedPkg = null
            scope.launch(Dispatchers.IO) {
                stopRemoteCaptureShell(embeddedPkg, autoHide)
            }
        } else {
            remoteCaptureStarted = false
            activeEmbeddedPkg = null
        }

        _state.update {
            it.copy(
                isStarting = false,
                isActive = false,
                statusDetail = "",
                error = null,
                levelFraction = 0f,
                kbps = 0
            )
        }
        if (wasRunning && !silent) {
            logEvent("WIFI_AUDIO", "Stopped connected device sndcpy audio stream")
        }
    }

    private suspend fun stopRemoteCaptureOnly() {
        val embeddedPkg = activeEmbeddedPkg
        val autoHide = activeAutoHideExternal
        remoteCaptureStarted = false
        activeEmbeddedPkg = null
        stopRemoteCaptureShell(embeddedPkg, autoHide)
    }

    private suspend fun stopRemoteCaptureShell(embeddedPkg: String?, autoHideExternal: Boolean) {
        if (!adbClient.isConnected()) return
        if (!embeddedPkg.isNullOrBlank()) {
            adbClient.shell(
                "am startservice -a ${SndcpyHostService.ACTION_STOP} -n $embeddedPkg/com.example.core.scrcpy.SndcpyHostService 2>/dev/null || true",
                timeoutMs = 2_500L
            )
        } else {
            val pkg = ScrcpySessionClient.SNDCPY_PACKAGE
            val hideSuffix = if (autoHideExternal) "; pm disable-user --user 0 $pkg 2>/dev/null || true" else ""
            adbClient.shell(
                "am force-stop $pkg 2>/dev/null || true$hideSuffix",
                timeoutMs = 3_000L
            )
        }
    }

    private suspend fun findEmbeddedSndcpyPackageOnTarget(): String? {
        val candidates = listOf(
            app.packageName,
            "com.aistudio.docklink.v7k2mx",
            "com.dock.link"
        ).distinct()
        for (pkg in candidates) {
            val out = adbClient.shell("pm path $pkg 2>/dev/null || true", timeoutMs = 2_000L)
                .getOrNull().orEmpty()
            if (out.contains("package:")) return pkg
        }
        return null
    }

    private suspend fun installSndcpyAutomatically(displayTarget: String) {
        // 1. Prefer bundled asset if packaged inside APK
        val bundledBytes = runCatching {
            app.assets.open(ScrcpySessionClient.BUNDLED_SNDCPY_ASSET).use { it.readBytes() }
        }.getOrNull()

        if (bundledBytes != null && bundledBytes.isNotEmpty()) {
            _state.update { it.copy(statusDetail = "Installing sndcpy on $displayTarget…") }
            val remotePath = "/data/local/tmp/docklink_sndcpy.apk"
            val pushRes = adbClient.pushFileBytes(remotePath, bundledBytes)
            if (pushRes.isSuccess) {
                val out = adbClient.shell(
                    "pm install -t -r -g $remotePath 2>&1; rm -f $remotePath",
                    timeoutMs = 15_000L
                ).getOrNull().orEmpty()
                if (out.contains("Success", ignoreCase = true)) {
                    appendShellOutput("Installed bundled sndcpy on $displayTarget")
                    return
                }
            }
        }

        // 2. Otherwise automatically download latest rom1v/sndcpy release and push via ADB
        val downloadedFile = File(app.cacheDir, "auto_sndcpy_${System.currentTimeMillis()}.tmp")
        val extractedApk = File(app.cacheDir, "auto_sndcpy_${System.currentTimeMillis()}.apk")
        try {
            _state.update { it.copy(statusDetail = "Downloading sndcpy for $displayTarget…") }
            val (downloadUrl, assetName) = resolveLatestSndcpyAssetUrl()
            appendShellOutput("Auto-downloading $assetName from GitHub for $displayTarget…")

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
                    throw IllegalStateException("sndcpy download failed (HTTP ${resp.code})")
                }
                val body = resp.body ?: throw IllegalStateException("Empty sndcpy download")
                body.byteStream().use { inp ->
                    downloadedFile.outputStream().use { out -> inp.copyTo(out) }
                }
            }
            if (downloadedFile.length() <= 0L) {
                throw IllegalStateException("Downloaded sndcpy file is empty")
            }

            val apkToInstall = if (assetName.endsWith(".zip", ignoreCase = true)) {
                _state.update { it.copy(statusDetail = "Extracting sndcpy.apk…") }
                var found = false
                ZipInputStream(downloadedFile.inputStream().buffered()).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory && entry.name.endsWith(".apk", ignoreCase = true)) {
                            extractedApk.outputStream().use { out -> zis.copyTo(out) }
                            found = true
                            break
                        }
                        entry = zis.nextEntry
                    }
                }
                if (!found || extractedApk.length() <= 0L) {
                    throw IllegalStateException("No APK found inside $assetName")
                }
                extractedApk
            } else {
                downloadedFile
            }

            _state.update { it.copy(statusDetail = "Installing sndcpy on $displayTarget via ADB…") }
            val installRes = adbClient.installApks(listOf(apkToInstall)) { progress ->
                appendShellOutput(progress)
            }
            if (installRes.isFailure) {
                throw IllegalStateException(installRes.exceptionOrNull()?.message ?: "sndcpy ADB install failed")
            }
            logEvent("ADB", "Auto-installed sndcpy on $displayTarget for Audio Output routing")
        } finally {
            runCatching { downloadedFile.delete() }
            runCatching { extractedApk.delete() }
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
                    if (zipFallback == null && name.endsWith(".zip", ignoreCase = true) &&
                        !name.contains("windows", ignoreCase = true)
                    ) {
                        zipFallback = url to name
                    }
                }
                zipFallback ?: fallback
            }
        }.getOrDefault(fallback)
    }

    private fun buildAudioTrack(delayMs: Int): AudioTrack {
        val sampleRate = SAMPLE_RATE_HZ
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3840)
        val targetBuf = (sampleRate.toLong() * 4L * delayMs / 1000L).toInt().coerceAtLeast(minBuf)
        val builder = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(targetBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && delayMs <= 60) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        }
        return builder.build()
    }

    private fun runPcmPlaybackLoop(input: BufferedInputStream) {
        var currentGen = delayGeneration.get()
        var track = buildAudioTrack(delayMsAtomic.get())
        synchronized(audioLock) { audioTrack = track }
        try {
            track.play()
            val pcmBuf = ByteArray(1920)
            var bytesInWindow = 0L
            var windowStartMs = SystemClock.elapsedRealtime()
            var lastUiEmitMs = windowStartMs
            var currentKbps = 0

            while (streamJob?.isActive == true) {
                val nextGen = delayGeneration.get()
                if (nextGen != currentGen) {
                    currentGen = nextGen
                    releaseAudioTrack()
                    track = buildAudioTrack(delayMsAtomic.get())
                    synchronized(audioLock) { audioTrack = track }
                    track.play()
                }

                val read = input.read(pcmBuf)
                if (read <= 0) break
                val aligned = read - (read % 4)
                if (aligned <= 0) continue

                val muted = mutedFlag.get()
                val gainPct = gainPctAtomic.get()
                if (muted || gainPct != 100) {
                    WifiAudioPacketCodec.applyGainPcm16(pcmBuf, aligned, gainPct, muted)
                }
                track.write(pcmBuf, 0, aligned)

                bytesInWindow += aligned
                val now = SystemClock.elapsedRealtime()
                val elapsed = now - windowStartMs
                if (elapsed >= 1_000L) {
                    currentKbps = ((bytesInWindow * 8L) / elapsed).toInt()
                    bytesInWindow = 0L
                    windowStartMs = now
                }
                if (now - lastUiEmitMs >= 90L) {
                    lastUiEmitMs = now
                    val level = if (muted) 0f else WifiAudioPacketCodec.computeRmsLevel(pcmBuf, aligned)
                    _state.update {
                        it.copy(
                            levelFraction = level,
                            kbps = if (currentKbps > 0) currentKbps else it.kbps
                        )
                    }
                }
            }
        } finally {
            releaseAudioTrack()
        }
    }

    private fun closeActiveStream() {
        val stream = activeStream
        activeStream = null
        if (stream != null) {
            runCatching { stream.close() }
        }
    }

    private fun releaseAudioTrack() {
        synchronized(audioLock) {
            val t = audioTrack
            audioTrack = null
            if (t != null) {
                runCatching { t.pause() }
                runCatching { t.flush() }
                runCatching { t.stop() }
                runCatching { t.release() }
            }
        }
    }

    companion object {
        private const val SAMPLE_RATE_HZ = 48_000
        val DELAY_PRESETS_MS: List<Int> = listOf(30, 50, 80, 120)
        private const val SNDCPY_LATEST_RELEASE_API = "https://api.github.com/repos/rom1v/sndcpy/releases/latest"
        private const val SNDCPY_FALLBACK_APK_URL = "https://github.com/rom1v/sndcpy/releases/download/v1.1/sndcpy-v1.1.apk"
    }
}
