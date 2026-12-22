package com.example.core.remotedesktop

import com.example.core.network.DockHttpClients
import com.example.core.remotetools.RemoteToolsConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Target operating system for remote desktop host volume control.
 * [AUTO] probes the remote host over SSH (`uname -s`) when no HTTP audio bridge responds.
 */
enum class RemoteHostOs(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    WINDOWS("windows", "Windows"),
    LINUX("linux", "Linux"),
    MACOS("macos", "macOS");

    fun next(): RemoteHostOs {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }

    companion object {
        fun fromId(id: String?): RemoteHostOs =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: AUTO
    }
}

/**
 * Snapshot of the active remote desktop host's system volume and mute state.
 */
data class HostVolumeState(
    val volumePct: Int = 70,
    val isMuted: Boolean = false,
    val selectedOs: RemoteHostOs = RemoteHostOs.AUTO,
    val detectedOs: RemoteHostOs? = null,
    val isSyncing: Boolean = false,
    val transportLabel: String = "",
    val statusDetail: String = "",
    val error: String? = null
)

/**
 * Cross-OS remote host volume & mute controller for all embedded remote desktop modes.
 *
 * Transport priority (mirroring DDC/CI host brightness sync):
 * 1. HTTP host bridge on port `48010` (`/audio/volume`, `/audio/mute`) — fastest, works across
 *    Windows, Linux, and macOS when a local DockLink/Sunshine companion bridge is running.
 * 2. SSH command execution via [sshRunner] (reusing [RemoteToolsConfig] & TOFU host keys):
 *    - Linux: `wpctl` (PipeWire) → `pactl` (PulseAudio) → `amixer` (ALSA)
 *    - macOS: `osascript`
 *    - Windows: `Set-AudioDevice` / `nircmd` / `WScript.Shell` SendKeys fallback
 * 3. Optional media key fallback callback (e.g., Moonlight ENet `"Media Volume Up/Down/Mute"`).
 */
class RemoteHostVolumeController(
    private val sshRunner: suspend (host: String, config: RemoteToolsConfig, command: String) -> Result<String> =
        { _, _, _ -> Result.failure(UnsupportedOperationException("SSH runner not configured")) },
    private val bridgePort: Int = DEFAULT_BRIDGE_PORT,
    baseHttpClient: OkHttpClient = DockHttpClients.shared
) {
    private val httpClient: OkHttpClient = baseHttpClient.newBuilder()
        .connectTimeout(1_500, TimeUnit.MILLISECONDS)
        .readTimeout(2_000, TimeUnit.MILLISECONDS)
        .writeTimeout(1_500, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private val _state = MutableStateFlow(HostVolumeState())
    val state: StateFlow<HostVolumeState> = _state.asStateFlow()

    fun setSelectedOs(os: RemoteHostOs) {
        _state.update {
            it.copy(
                selectedOs = os,
                detectedOs = if (os == RemoteHostOs.AUTO) it.detectedOs else os,
                error = null,
                statusDetail = "Target OS: ${os.label}"
            )
        }
    }

    suspend fun setVolume(
        host: String,
        pct: Int,
        sshConfig: RemoteToolsConfig,
        onMediaKeyFallback: ((action: String) -> Boolean)? = null
    ) {
        val clamped = pct.coerceIn(0, 100)
        val cleanHost = sanitizeHost(host)
        val previous = _state.value.volumePct
        val wasMuted = _state.value.isMuted

        _state.update {
            it.copy(
                volumePct = clamped,
                isMuted = if (clamped > 0 && it.isMuted) false else it.isMuted,
                isSyncing = true,
                error = null
            )
        }

        if (cleanHost.isBlank()) {
            val usedFallback = onMediaKeyFallback?.let { cb ->
                val action = when {
                    clamped > previous -> "Media Volume Up"
                    clamped < previous -> "Media Volume Down"
                    else -> null
                }
                action != null && cb(action)
            } == true
            _state.update {
                it.copy(
                    isSyncing = false,
                    transportLabel = if (usedFallback) "Media Key" else "Local",
                    statusDetail = if (usedFallback) {
                        "Sent volume key ($clamped%) over active stream"
                    } else {
                        "Set host IP first to sync $clamped%"
                    }
                )
            }
            return
        }

        val bridgeOk = pushBridgeVolume(cleanHost, clamped)
        if (bridgeOk) {
            if (wasMuted && clamped > 0) {
                pushBridgeMute(cleanHost, false)
            }
            _state.update {
                it.copy(
                    isSyncing = false,
                    transportLabel = "HTTP Bridge",
                    statusDetail = "Volume $clamped% synced via $cleanHost:$bridgePort",
                    error = null
                )
            }
            return
        }

        if (sshConfig.username.isNotBlank()) {
            val effectiveOs = resolveTargetOs(cleanHost, sshConfig)
            val cmd = buildVolumeCommand(effectiveOs, clamped)
            val sshRes = sshRunner(cleanHost, sshConfig, cmd)
            if (sshRes.isSuccess) {
                _state.update {
                    it.copy(
                        isSyncing = false,
                        detectedOs = effectiveOs,
                        transportLabel = "SSH · ${effectiveOs.label}",
                        statusDetail = "Volume $clamped% applied on ${effectiveOs.label}",
                        error = null
                    )
                }
                return
            }
            val usedFallback = dispatchVolumeMediaKey(clamped, previous, onMediaKeyFallback)
            val reason = sshRes.exceptionOrNull()?.message?.take(60)
            _state.update {
                it.copy(
                    isSyncing = false,
                    transportLabel = if (usedFallback) "Media Key" else "",
                    statusDetail = if (usedFallback) {
                        "SSH failed · sent media key ($clamped%)"
                    } else {
                        "Volume $clamped% queued"
                    },
                    error = if (usedFallback) null else (reason ?: "Bridge & SSH unreachable")
                )
            }
            return
        }

        val usedFallback = dispatchVolumeMediaKey(clamped, previous, onMediaKeyFallback)
        _state.update {
            it.copy(
                isSyncing = false,
                transportLabel = if (usedFallback) "Media Key" else "",
                statusDetail = if (usedFallback) {
                    "Sent media key ($clamped%) · configure SSH or :$bridgePort bridge for exact %"
                } else {
                    "Enable :$bridgePort bridge or SSH creds for exact host volume"
                },
                error = null
            )
        }
    }

    suspend fun toggleMute(
        host: String,
        sshConfig: RemoteToolsConfig,
        onMediaKeyFallback: ((action: String) -> Boolean)? = null
    ) {
        val nextMuted = !_state.value.isMuted
        val cleanHost = sanitizeHost(host)
        _state.update { it.copy(isMuted = nextMuted, isSyncing = true, error = null) }

        if (cleanHost.isNotBlank() && pushBridgeMute(cleanHost, nextMuted)) {
            _state.update {
                it.copy(
                    isSyncing = false,
                    transportLabel = "HTTP Bridge",
                    statusDetail = if (nextMuted) "Muted via $cleanHost:$bridgePort" else "Unmuted via $cleanHost:$bridgePort",
                    error = null
                )
            }
            return
        }

        if (cleanHost.isNotBlank() && sshConfig.username.isNotBlank()) {
            val effectiveOs = resolveTargetOs(cleanHost, sshConfig)
            val cmd = buildMuteCommand(effectiveOs, nextMuted)
            val sshRes = sshRunner(cleanHost, sshConfig, cmd)
            if (sshRes.isSuccess) {
                _state.update {
                    it.copy(
                        isSyncing = false,
                        detectedOs = effectiveOs,
                        transportLabel = "SSH · ${effectiveOs.label}",
                        statusDetail = if (nextMuted) "Muted on ${effectiveOs.label}" else "Unmuted on ${effectiveOs.label}",
                        error = null
                    )
                }
                return
            }
            val usedFallback = onMediaKeyFallback?.invoke("Media Mute") == true
            _state.update {
                it.copy(
                    isSyncing = false,
                    transportLabel = if (usedFallback) "Media Key" else "",
                    statusDetail = if (usedFallback) "Sent Media Mute key" else "Mute toggled locally",
                    error = if (usedFallback) null else sshRes.exceptionOrNull()?.message?.take(60)
                )
            }
            return
        }

        val usedFallback = onMediaKeyFallback?.invoke("Media Mute") == true
        _state.update {
            it.copy(
                isSyncing = false,
                transportLabel = if (usedFallback) "Media Key" else "",
                statusDetail = if (usedFallback) {
                    "Sent Media Mute over active stream"
                } else {
                    "Enable :$bridgePort bridge or SSH creds to sync mute"
                },
                error = null
            )
        }
    }

    suspend fun refreshVolume(host: String, sshConfig: RemoteToolsConfig) {
        val cleanHost = sanitizeHost(host)
        if (cleanHost.isBlank()) {
            _state.update { it.copy(statusDetail = "Enter or discover a host first", error = null) }
            return
        }
        _state.update { it.copy(isSyncing = true, error = null) }

        val bridgeReading = readBridgeVolume(cleanHost)
        if (bridgeReading != null) {
            val (pct, muted) = bridgeReading
            _state.update {
                it.copy(
                    volumePct = pct.coerceIn(0, 100),
                    isMuted = muted ?: it.isMuted,
                    isSyncing = false,
                    transportLabel = "HTTP Bridge",
                    statusDetail = "Synced from $cleanHost:$bridgePort ($pct%)",
                    error = null
                )
            }
            return
        }

        if (sshConfig.username.isNotBlank()) {
            val effectiveOs = resolveTargetOs(cleanHost, sshConfig)
            val cmd = buildReadVolumeCommand(effectiveOs)
            val sshRes = sshRunner(cleanHost, sshConfig, cmd)
            val out = sshRes.getOrNull().orEmpty()
            val parsed = when (effectiveOs) {
                RemoteHostOs.MACOS -> parseMacOsVolumeOutput(out)
                RemoteHostOs.LINUX -> parseLinuxVolumeOutput(out)
                RemoteHostOs.WINDOWS -> parseWindowsVolumeOutput(out)
                RemoteHostOs.AUTO -> parseLinuxVolumeOutput(out) ?: parseMacOsVolumeOutput(out)
            }
            if (parsed != null) {
                _state.update {
                    it.copy(
                        volumePct = parsed.first.coerceIn(0, 100),
                        isMuted = parsed.second ?: it.isMuted,
                        detectedOs = effectiveOs,
                        isSyncing = false,
                        transportLabel = "SSH · ${effectiveOs.label}",
                        statusDetail = "Synced from ${effectiveOs.label} (${parsed.first}%)",
                        error = null
                    )
                }
                return
            }
            _state.update {
                it.copy(
                    isSyncing = false,
                    detectedOs = effectiveOs,
                    statusDetail = "Could not read volume from ${effectiveOs.label}",
                    error = sshRes.exceptionOrNull()?.message?.take(60)
                )
            }
            return
        }

        _state.update {
            it.copy(
                isSyncing = false,
                statusDetail = "No :$bridgePort audio bridge · configure SSH to read host volume",
                error = null
            )
        }
    }

    private suspend fun resolveTargetOs(host: String, sshConfig: RemoteToolsConfig): RemoteHostOs {
        val current = _state.value
        if (current.selectedOs != RemoteHostOs.AUTO) return current.selectedOs
        current.detectedOs?.let { return it }
        val probe = sshRunner(host, sshConfig, "uname -s").getOrNull().orEmpty()
        return parseOsName(probe).also { detected ->
            _state.update { it.copy(detectedOs = detected) }
        }
    }

    private fun dispatchVolumeMediaKey(
        targetPct: Int,
        previousPct: Int,
        onMediaKeyFallback: ((String) -> Boolean)?
    ): Boolean {
        if (onMediaKeyFallback == null) return false
        val action = when {
            targetPct > previousPct -> "Media Volume Up"
            targetPct < previousPct -> "Media Volume Down"
            else -> return false
        }
        return onMediaKeyFallback(action)
    }

    private suspend fun pushBridgeVolume(host: String, pct: Int): Boolean = withContext(Dispatchers.IO) {
        val url = "http://$host:$bridgePort/audio/volume?value=${pct.coerceIn(0, 100)}"
        runCatching {
            val req = Request.Builder()
                .url(url)
                .post("".toRequestBody(null))
                .build()
            httpClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun pushBridgeMute(host: String, muted: Boolean): Boolean = withContext(Dispatchers.IO) {
        val url = "http://$host:$bridgePort/audio/mute?value=$muted"
        runCatching {
            val req = Request.Builder()
                .url(url)
                .post("".toRequestBody(null))
                .build()
            httpClient.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    private suspend fun readBridgeVolume(host: String): Pair<Int, Boolean?>? = withContext(Dispatchers.IO) {
        val url = "http://$host:$bridgePort/audio/volume"
        runCatching {
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                parseVolumeBridgeResponse(resp.body?.string().orEmpty())
            }
        }.getOrNull()
    }

    companion object {
        const val DEFAULT_BRIDGE_PORT = 48010

        internal fun sanitizeHost(raw: String): String {
            val trimmed = raw.trim()
                .removePrefix("http://")
                .removePrefix("https://")
                .substringBefore("/")
            if (trimmed.startsWith("[")) {
                return trimmed.substringBefore("]") + "]"
            }
            return trimmed.substringBefore(":")
        }

        internal fun parseOsName(unameOutput: String): RemoteHostOs {
            val lower = unameOutput.trim().lowercase()
            return when {
                lower.contains("darwin") || lower.contains("macos") -> RemoteHostOs.MACOS
                lower.contains("linux") || lower.contains("freebsd") -> RemoteHostOs.LINUX
                lower.contains("windows") || lower.contains("mingw") || lower.contains("cygwin") -> RemoteHostOs.WINDOWS
                lower.isBlank() || lower.contains("is not recognized") -> RemoteHostOs.WINDOWS
                else -> RemoteHostOs.LINUX
            }
        }

        internal fun buildVolumeCommand(os: RemoteHostOs, pct: Int): String {
            val clamped = pct.coerceIn(0, 100)
            val nircmdLevel = (clamped * 65535) / 100
            return when (os) {
                RemoteHostOs.MACOS -> "osascript -e \"set volume output volume $clamped\""
                RemoteHostOs.WINDOWS ->
                    "powershell -NoProfile -NonInteractive -Command \"" +
                        "if (Get-Command Set-AudioDevice -ErrorAction SilentlyContinue) { " +
                        "Set-AudioDevice -PlaybackVolume $clamped } " +
                        "elseif (Get-Command nircmd.exe -ErrorAction SilentlyContinue) { " +
                        "nircmd.exe setsysvolume $nircmdLevel } " +
                        "else { throw 'Install AudioDeviceCmdlets or nircmd.exe' }\""
                RemoteHostOs.LINUX, RemoteHostOs.AUTO ->
                    "(wpctl set-volume @DEFAULT_AUDIO_SINK@ ${clamped}% 2>/dev/null || " +
                        "pactl set-sink-volume @DEFAULT_SINK@ ${clamped}% 2>/dev/null || " +
                        "amixer -D pulse sset Master ${clamped}% 2>/dev/null || " +
                        "amixer sset Master ${clamped}%)"
            }
        }

        internal fun buildMuteCommand(os: RemoteHostOs, muted: Boolean): String {
            val macBool = if (muted) "true" else "false"
            val flag = if (muted) "1" else "0"
            val alsaState = if (muted) "mute" else "unmute"
            return when (os) {
                RemoteHostOs.MACOS -> "osascript -e \"set volume output muted $macBool\""
                RemoteHostOs.WINDOWS ->
                    "powershell -NoProfile -NonInteractive -Command \"" +
                        "if (Get-Command Set-AudioDevice -ErrorAction SilentlyContinue) { " +
                        "Set-AudioDevice -PlaybackMute \\\$$macBool } " +
                        "elseif (Get-Command nircmd.exe -ErrorAction SilentlyContinue) { " +
                        "nircmd.exe mutesysvolume $flag } " +
                        "else { (New-Object -ComObject WScript.Shell).SendKeys([char]173) }\""
                RemoteHostOs.LINUX, RemoteHostOs.AUTO ->
                    "(wpctl set-mute @DEFAULT_AUDIO_SINK@ $flag 2>/dev/null || " +
                        "pactl set-sink-mute @DEFAULT_SINK@ $flag 2>/dev/null || " +
                        "amixer -D pulse sset Master $alsaState 2>/dev/null || " +
                        "amixer sset Master $alsaState)"
            }
        }

        internal fun buildReadVolumeCommand(os: RemoteHostOs): String = when (os) {
            RemoteHostOs.MACOS ->
                "osascript -e \"output volume of (get volume settings)\" -e \"output muted of (get volume settings)\""
            RemoteHostOs.WINDOWS ->
                "powershell -NoProfile -NonInteractive -Command \"" +
                    "if (Get-Command Get-AudioDevice -ErrorAction SilentlyContinue) { " +
                    "\\\$d = Get-AudioDevice -Playback; Write-Output (\\\"\\\$(\\\$d.Volume),\\\$(\\\$d.Mute)\\\") }\""
            RemoteHostOs.LINUX, RemoteHostOs.AUTO ->
                "(wpctl get-volume @DEFAULT_AUDIO_SINK@ 2>/dev/null || " +
                    "pactl get-sink-volume @DEFAULT_SINK@ 2>/dev/null || " +
                    "amixer get Master)"
        }

        internal fun parseVolumeBridgeResponse(body: String): Pair<Int, Boolean?>? {
            val clean = body.trim()
            if (clean.isBlank()) return null
            clean.toIntOrNull()?.let { return it.coerceIn(0, 100) to null }
            val volMatch = Regex("\"(?:volume|value|level)\"\\s*:\\s*(\\d+)").find(clean)
                ?: Regex("(\\d{1,3})").find(clean)
                ?: return null
            val pct = volMatch.groupValues[1].toIntOrNull()?.coerceIn(0, 100) ?: return null
            val muteMatch = Regex("\"muted\"\\s*:\\s*(true|false)", RegexOption.IGNORE_CASE).find(clean)
            val muted = muteMatch?.groupValues?.get(1)?.equals("true", ignoreCase = true)
            return pct to muted
        }

        internal fun parseLinuxVolumeOutput(output: String): Pair<Int, Boolean?>? {
            val clean = output.trim()
            if (clean.isBlank()) return null
            // PipeWire wpctl format: "Volume: 0.65 [MUTED]"
            Regex("Volume:\\s*([0-9]+(?:\\.[0-9]+)?)", RegexOption.IGNORE_CASE).find(clean)?.let { m ->
                val raw = m.groupValues[1].toDoubleOrNull() ?: return@let
                val pct = (raw * 100.0).toInt().coerceIn(0, 100)
                val muted = clean.contains("MUTED", ignoreCase = true)
                return pct to muted
            }
            // PulseAudio pactl / ALSA amixer format: "65%" and "[off]" / "Mute: yes"
            val pct = Regex("(\\d{1,3})%").find(clean)?.groupValues?.get(1)?.toIntOrNull() ?: return null
            val muted = when {
                clean.contains("[off]", ignoreCase = true) -> true
                clean.contains("MUTED", ignoreCase = true) -> true
                clean.contains("[on]", ignoreCase = true) -> false
                else -> null
            }
            return pct.coerceIn(0, 100) to muted
        }

        internal fun parseMacOsVolumeOutput(output: String): Pair<Int, Boolean?>? {
            val lines = output.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) return null
            val pct = lines.first().toDoubleOrNull()?.toInt()?.coerceIn(0, 100) ?: return null
            val muted = lines.getOrNull(1)?.let { second ->
                when {
                    second.equals("true", ignoreCase = true) -> true
                    second.equals("false", ignoreCase = true) -> false
                    else -> null
                }
            }
            return pct to muted
        }

        internal fun parseWindowsVolumeOutput(output: String): Pair<Int, Boolean?>? {
            val clean = output.trim().removeSuffix("%")
            if (clean.isBlank()) return null
            val parts = clean.split(",").map { it.trim() }
            val pct = parts.firstOrNull()?.toDoubleOrNull()?.toInt()?.coerceIn(0, 100) ?: return null
            val muted = parts.getOrNull(1)?.let { flag ->
                when {
                    flag.equals("true", ignoreCase = true) -> true
                    flag.equals("false", ignoreCase = true) -> false
                    else -> null
                }
            }
            return pct to muted
        }
    }
}
