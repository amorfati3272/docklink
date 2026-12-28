package com.example.core.link

import android.os.Build
import android.os.SystemClock
import android.util.Base64
import com.example.core.adb.AdbTcpClient
import com.example.core.link.transports.LinkRpcCodec
import com.example.core.link.transports.LinkTransportRouter
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Executes real Android system queries and controls over either a direct DockLink P2P transport
 * (Nearby Connections, Tailscale Mesh, Wi-Fi + mDNS, BT RFCOMM, Wear Data Layer) or Wireless ADB.
 */
class DeviceLinkController(
    private val adbClient: AdbTcpClient,
    private val transportRouter: LinkTransportRouter? = null,
    private val localShizukuBridge: com.example.core.adb.ShizukuBridge? = null
) {
    @Volatile
    var targetPrivilegedShell: Boolean = false
        private set

    @Volatile
    var targetSdkInt: Int = 0
        private set

    @Volatile
    private var cachedAdbEndpoint: String? = null

    private fun directRouterOrNull(): LinkTransportRouter? =
        transportRouter?.takeIf { it.isUsingDirectPeerTransport() }

    private fun useDirectPeer(): Boolean = directRouterOrNull() != null

    private fun isControllingLocalDevice(): Boolean =
        transportRouter?.state?.value?.isControllingLocalDevice == true

    private fun isLoopbackAdbConnected(): Boolean {
        val host = adbClient.connectedEndpoint.value.orEmpty().substringBefore(":")
        return adbClient.isConnected() && (host == "127.0.0.1" || host == "localhost" || host == "::1")
    }

    private fun hasShellBackend(): Boolean {
        if (isControllingLocalDevice()) {
            return (localShizukuBridge?.refreshStatus()?.isReady == true) || isLoopbackAdbConnected()
        }
        return adbClient.isConnected() || (localShizukuBridge?.refreshStatus()?.isReady == true)
    }

    fun hasPrivilegedShell(): Boolean {
        val router = transportRouter
        if (router != null && router.isUsingDirectPeerTransport() && !router.state.value.isControllingLocalDevice) {
            return targetPrivilegedShell
        }
        if (isControllingLocalDevice()) {
            return (localShizukuBridge?.refreshStatus()?.isReady == true) || isLoopbackAdbConnected()
        }
        return hasShellBackend()
    }

    fun resetTargetMetadata() {
        targetPrivilegedShell = false
        targetSdkInt = 0
        cachedAdbEndpoint = null
    }

    private fun updateTargetMetadata(data: JSONObject) {
        targetPrivilegedShell = data.optBoolean("privilegedShell", false)
        val sdk = data.optInt("sdk", 0)
        if (sdk > 0) {
            targetSdkInt = sdk
        }
    }

    private suspend fun resolveAdbTargetMetadata() {
        if (!adbClient.isConnected()) return
        val endpoint = adbClient.connectedEndpoint.value
        targetPrivilegedShell = true
        if (endpoint != cachedAdbEndpoint || targetSdkInt <= 0) {
            cachedAdbEndpoint = endpoint
            val sdkRaw = adbClient.shell("getprop ro.build.version.sdk 2>/dev/null", 2_500L).getOrNull()?.trim()
            val parsed = sdkRaw?.toIntOrNull()
            if (parsed != null && parsed > 0) {
                targetSdkInt = parsed
            }
        }
    }

    private suspend fun runShell(cmd: String, timeoutMs: Long = 5_000L): Result<String> {
        if (isControllingLocalDevice()) {
            val bridge = localShizukuBridge
            if (bridge != null && bridge.refreshStatus().isReady) {
                return bridge.runShell(cmd)
            }
            if (isLoopbackAdbConnected()) {
                return adbClient.shell(cmd, timeoutMs)
            }
            return Result.failure(IllegalStateException("Local privileged bridge inactive (connect Local ADB or authorize Shizuku)"))
        }
        if (adbClient.isConnected()) {
            return adbClient.shell(cmd, timeoutMs)
        }
        val bridge = localShizukuBridge
        if (bridge != null && bridge.refreshStatus().isReady) {
            return bridge.runShell(cmd)
        }
        return Result.failure(IllegalStateException("No device connected (connect Peer/ADB or activate Local ADB)"))
    }

    private suspend fun sendRpcOk(op: String, args: JSONObject = JSONObject()): Result<String> {
        val router = transportRouter ?: return Result.failure(IllegalStateException("Router unavailable"))
        return router.sendRpc(op, args).map { it.data.optString("output", "ok") }
    }

    // --- Sound & Media Fetch & Controls ---

    suspend fun fetchSoundMediaState(previous: SoundMediaState): Result<SoundMediaState> {
        directRouterOrNull()?.let { router ->
            return router.sendRpc("fetch_sound_media").map { resp ->
                updateTargetMetadata(resp.data)
                LinkRpcCodec.decodeSoundMedia(resp.data, previous)
            }
        }
        if (!hasShellBackend()) return Result.failure(IllegalStateException("No device connected"))
        resolveAdbTargetMetadata()

        val script = buildString {
            append("echo '===VOL==='; ")
            VolumeStreamType.entries.forEach { s ->
                append("echo 'STREAM:${s.streamId}:'$(cmd media_session volume --stream ${s.streamId} --get 2>/dev/null | tr '\\n' ' '); ")
            }
            append("echo '===RINGER==='; ")
            append("settings get global mode_ringer 2>/dev/null; ")
            append("echo '===ZEN==='; ")
            append("settings get global zen_mode 2>/dev/null; ")
            append("echo '===MEDIA==='; ")
            append("dumpsys media_session 2>/dev/null | head -n 140; ")
            append("echo '===AUDIO==='; ")
            append("dumpsys audio 2>/dev/null | grep -E 'Ringer mode|STREAM_MUSIC|STREAM_RING|STREAM_NOTIFICATION|STREAM_ALARM|STREAM_VOICE_CALL|Devices:|mConnectedDevices|Active device|A2DP|SCO|WIRED|USB|SPEAKER' | head -n 90")
        }

        val raw = runShell(script, timeoutMs = 8_000L).getOrElse { return Result.failure(it) }
        val sections = splitSections(raw)

        val volumes = parseVolumes(sections["VOL"].orEmpty(), sections["AUDIO"].orEmpty(), previous.volumes)
        val ringerInt = sections["RINGER"]?.trim()?.toIntOrNull()
            ?: parseRingerFromDumpsys(sections["AUDIO"].orEmpty())
            ?: previous.ringerMode.value
        val zenInt = sections["ZEN"]?.trim()?.toIntOrNull() ?: previous.dndMode.zenValue

        val (mediaInfo, sessionApps) = parseMediaSessions(sections["MEDIA"].orEmpty(), previous.activeMedia)
        val (routes, canSwitch) = parseAudioOutputs(sections["AUDIO"].orEmpty())
        val appVols = parseAppAudioStates(
            mediaDump = sections["MEDIA"].orEmpty(),
            audioDump = sections["AUDIO"].orEmpty(),
            activePkg = mediaInfo.packageName,
            isPlaying = mediaInfo.isPlaying
        )

        return Result.success(
            previous.copy(
                volumes = volumes,
                ringerMode = RingerMode.fromInt(ringerInt),
                dndMode = DndMode.fromZenInt(zenInt),
                activeMedia = mediaInfo,
                availableMediaApps = sessionApps.ifEmpty { previous.availableMediaApps },
                audioOutputs = routes,
                audioOutputSwitchingSupported = canSwitch,
                appVolumes = appVols,
                perAppVolumeSupported = true
            )
        )
    }

    private suspend fun parseAppAudioStates(
        mediaDump: String,
        audioDump: String,
        activePkg: String,
        isPlaying: Boolean
    ): List<AppAudioState> {
        val pkgs = linkedSetOf<String>()
        if (activePkg.isNotBlank() && PACKAGE_REGEX.matches(activePkg)) pkgs.add(activePkg)
        Regex("package=([a-zA-Z0-9._]+)").findAll(mediaDump).forEach { m ->
            val p = m.groupValues[1]
            if (PACKAGE_REGEX.matches(p) && p != "android") pkgs.add(p)
        }
        Regex("package:([a-zA-Z0-9._]+)").findAll(audioDump).forEach { m ->
            val p = m.groupValues[1]
            if (PACKAGE_REGEX.matches(p) && p != "android" && p != "com.android.systemui") pkgs.add(p)
        }
        val targets = pkgs.take(8)
        if (targets.isEmpty()) return emptyList()
        val cmd = targets.joinToString("; ") { pkg ->
            "echo \"$pkg=$(appops get $pkg PLAY_AUDIO 2>/dev/null | tr '\\n' ' ')\""
        }
        val raw = runShell(cmd, 4_000L).getOrNull().orEmpty()
        val map = raw.lineSequence().associate { line ->
            line.substringBefore('=') to line.substringAfter('=', "")
        }
        return targets.map { pkg ->
            val opVal = map[pkg].orEmpty().lowercase()
            val muted = opVal.contains("ignore") || opVal.contains("deny")
            AppAudioState(
                packageName = pkg,
                label = pkg.substringAfterLast('.').replaceFirstChar { it.uppercaseChar() },
                volumePercent = if (muted) 0 else 100,
                isMuted = muted,
                isPlaying = isPlaying && pkg == activePkg,
                supportsFineVolume = false
            )
        }
    }

    suspend fun setAppVolume(packageName: String, volumePercent: Int, muted: Boolean): Result<Pair<Int, String>> {
        if (!PACKAGE_REGEX.matches(packageName)) {
            return Result.failure(IllegalArgumentException("Invalid package name"))
        }
        val safeVol = volumePercent.coerceIn(0, 100)
        directRouterOrNull()?.let { router ->
            return router.sendRpc(
                "set_app_volume",
                JSONObject()
                    .put("pkg", packageName)
                    .put("vol", safeVol)
                    .put("muted", muted)
            ).map { resp ->
                val applied = resp.data.optInt("appliedVol", if (muted || safeVol == 0) 0 else 100)
                val msg = resp.data.optString("output", "Updated")
                applied to msg
            }
        }
        if (!hasShellBackend()) {
            return Result.failure(IllegalStateException("Per-app audio control requires Local ADB or Wireless ADB"))
        }
        if (!muted && safeVol in 1..99) {
            val fineRes = runShell("cmd audio set-app-volume $packageName $safeVol 2>&1", 3_500L)
            val fineOut = fineRes.getOrNull().orEmpty()
            val fineWorked = fineRes.isSuccess &&
                !fineOut.contains("unknown", ignoreCase = true) &&
                !fineOut.contains("error", ignoreCase = true) &&
                !fineOut.contains("exception", ignoreCase = true) &&
                !fineOut.contains("no shell", ignoreCase = true) &&
                !fineOut.contains("invalid", ignoreCase = true)
            if (fineWorked && runShell("appops set $packageName PLAY_AUDIO allow", 2_500L).isSuccess) {
                return Result.success(safeVol to "${packageName.substringAfterLast('.')} volume → $safeVol%")
            }
        }
        val shouldMute = muted || safeVol == 0
        val mode = if (shouldMute) "ignore" else "allow"
        return runShell("appops set $packageName PLAY_AUDIO $mode", 3_500L).map {
            val applied = if (shouldMute) 0 else 100
            if (!muted && safeVol in 1..99) {
                applied to "Android restricts fine per-app gain on this device — kept ${if (shouldMute) "muted" else "100%"}"
            } else {
                applied to "${packageName.substringAfterLast('.')} ${if (shouldMute) "muted" else "unmuted"}"
            }
        }
    }

    suspend fun setVolume(stream: VolumeStreamType, value: Int, max: Int): Result<String> {
        val safeVal = value.coerceIn(0, max.coerceAtLeast(1))
        if (useDirectPeer()) {
            return sendRpcOk("set_volume", JSONObject().put("streamId", stream.streamId).put("value", safeVal))
        }
        val cmd = "cmd media_session volume --stream ${stream.streamId} --set $safeVal"
        return runShell(cmd, 3_500L)
    }

    suspend fun setRingerMode(mode: RingerMode): Result<String> {
        if (useDirectPeer()) {
            return sendRpcOk("set_ringer", JSONObject().put("mode", mode.value))
        }
        val cmd = "cmd audio set-ringer-mode ${mode.cmdArg} 2>/dev/null || settings put global mode_ringer ${mode.value}"
        return runShell(cmd, 3_500L)
    }

    suspend fun setDndMode(mode: DndMode): Result<String> {
        if (useDirectPeer()) {
            return sendRpcOk("set_dnd", JSONObject().put("zen", mode.zenValue))
        }
        val cmd = "cmd notification set_dnd ${mode.cmdArg} 2>/dev/null || settings put global zen_mode ${mode.zenValue}"
        return runShell(cmd, 3_500L)
    }

    suspend fun sendMediaAction(action: String): Result<String> {
        if (useDirectPeer()) {
            return sendRpcOk("media_action", JSONObject().put("action", action))
        }
        val (dispatchCmd, keyCode) = when (action) {
            "play_pause" -> "play-pause" to 85
            "next" -> "next" to 87
            "previous" -> "previous" to 88
            "play" -> "play" to 126
            "pause" -> "pause" to 127
            "stop" -> "stop" to 86
            "fast_forward" -> "fast-forward" to 90
            "rewind" -> "rewind" to 89
            else -> return Result.failure(IllegalArgumentException("Unknown media action"))
        }
        return runShell("cmd media_session dispatch $dispatchCmd 2>/dev/null || input keyevent $keyCode", 3_500L)
    }

    suspend fun seekMediaRelative(deltaMs: Long): Result<String> {
        if (abs(deltaMs) < 1_000L) return Result.success("ok")
        if (useDirectPeer()) {
            return sendRpcOk("seek_media", JSONObject().put("deltaMs", deltaMs))
        }
        val forward = deltaMs > 0L
        val steps = (abs(deltaMs) / 10_000L).toInt().coerceIn(1, 6)
        val keyCode = if (forward) 90 else 89 // FAST_FORWARD / REWIND
        val dispatch = if (forward) "fast-forward" else "rewind"
        val cmd = buildString {
            repeat(steps) { idx ->
                if (idx > 0) append("; ")
                append("(cmd media_session dispatch $dispatch 2>/dev/null || input keyevent $keyCode)")
            }
        }
        return runShell(cmd, 4_500L)
    }

    suspend fun toggleShuffle(packageName: String): Result<String> {
        if (useDirectPeer()) {
            return sendRpcOk("toggle_shuffle", JSONObject().put("pkg", packageName))
        }
        val safePkg = packageName.takeIf { PACKAGE_REGEX.matches(it) }
        val cmd = if (safePkg != null) {
            "am broadcast -p $safePkg -a com.android.music.musicservicecommand --es command togglesf 2>/dev/null || true"
        } else {
            "am broadcast -a com.android.music.musicservicecommand --es command togglesf 2>/dev/null || true"
        }
        return runShell(cmd, 3_500L)
    }

    suspend fun cycleRepeat(packageName: String): Result<String> {
        if (useDirectPeer()) {
            return sendRpcOk("cycle_repeat", JSONObject().put("pkg", packageName))
        }
        val safePkg = packageName.takeIf { PACKAGE_REGEX.matches(it) }
        val cmd = if (safePkg != null) {
            "am broadcast -p $safePkg -a com.android.music.musicservicecommand --es command togglerepeat 2>/dev/null || true"
        } else {
            "am broadcast -a com.android.music.musicservicecommand --es command togglerepeat 2>/dev/null || true"
        }
        return runShell(cmd, 3_500L)
    }

    suspend fun selectMediaApp(packageName: String): Result<String> {
        if (!PACKAGE_REGEX.matches(packageName)) {
            return Result.failure(IllegalArgumentException("Invalid package name"))
        }
        if (useDirectPeer()) {
            return sendRpcOk("select_media_app", JSONObject().put("pkg", packageName))
        }
        return runShell(
            "monkey -p $packageName -c android.intent.category.LAUNCHER 1 && sleep 0.4 && (cmd media_session dispatch play 2>/dev/null || input keyevent 126)",
            6_000L
        )
    }

    suspend fun openAudioOutputSwitcher(): Result<String> {
        if (useDirectPeer()) {
            return sendRpcOk("open_audio_switcher")
        }
        val cmd = "am start -a com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG 2>/dev/null || " +
            "am broadcast -a com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG 2>/dev/null || " +
            "am start -a android.settings.SOUND_SETTINGS"
        return runShell(cmd, 4_000L)
    }

    suspend fun setAudioOutputRoute(route: AudioOutputRoute): Result<String> {
        if (useDirectPeer()) {
            return sendRpcOk("set_audio_output", JSONObject().put("type", route.type))
        }
        val cmd = when (route.type) {
            "SPEAKER" -> "cmd audio set-force-use 1 1 2>/dev/null || cmd audio set-communication-device speaker 2>/dev/null || am start -a com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG"
            "BLUETOOTH" -> "cmd audio set-force-use 1 0 2>/dev/null || am start -a com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG"
            "WIRED" -> "cmd audio set-force-use 1 0 2>/dev/null || am start -a com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG"
            "USB" -> "cmd audio set-force-use 1 0 2>/dev/null || am start -a com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG"
            else -> "cmd audio set-force-use 1 0 2>/dev/null || am start -a com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG"
        }
        return runShell(cmd, 4_000L)
    }

    suspend fun triggerFindDevicePulse(maxNotificationVol: Int, maxMediaVol: Int): Result<String> {
        val notifMax = maxNotificationVol.coerceIn(5, 30)
        val mediaMax = maxMediaVol.coerceIn(10, 30)
        if (useDirectPeer()) {
            return sendRpcOk("find_device_pulse", JSONObject().put("notifMax", notifMax).put("mediaMax", mediaMax))
        }
        val cmd = buildString {
            append("input keyevent 224; ")
            append("cmd audio set-ringer-mode NORMAL 2>/dev/null || settings put global mode_ringer 2; ")
            append("cmd notification set_dnd off 2>/dev/null || settings put global zen_mode 0; ")
            append("cmd media_session volume --stream 5 --set $notifMax 2>/dev/null; ")
            append("cmd media_session volume --stream 3 --set $mediaMax 2>/dev/null; ")
            append("cmd notification post -t 'Find My Device' 'docklink_find' 'DockLink is ringing this device!' 2>/dev/null; ")
            append("(cmd vibrator_manager synced -d 'DockLinkFind' waveform 0 400 150 400 2>/dev/null || cmd vibrator waveform 400 150 400 2>/dev/null || true)")
        }
        return runShell(cmd, 5_000L)
    }

    suspend fun stopFindDeviceAlert(): Result<String> {
        if (useDirectPeer()) {
            return sendRpcOk("stop_find_device")
        }
        val cmd = "cmd notification cancel 'docklink_find' 2>/dev/null; (cmd vibrator_manager cancel 2>/dev/null || cmd vibrator cancel 2>/dev/null || true)"
        return runShell(cmd, 3_500L)
    }

    // --- Display Fetch & Controls ---

    suspend fun fetchDisplayState(previous: DisplayControlState): Result<DisplayControlState> {
        directRouterOrNull()?.let { router ->
            return router.sendRpc("fetch_display").map { resp ->
                updateTargetMetadata(resp.data)
                LinkRpcCodec.decodeDisplay(resp.data, previous)
            }
        }
        if (!hasShellBackend()) return Result.failure(IllegalStateException("No device connected"))
        resolveAdbTargetMetadata()

        val script = buildString {
            append("echo '===BRIGHT==='; settings get system screen_brightness 2>/dev/null; ")
            append("echo '===AUTOB==='; settings get system screen_brightness_mode 2>/dev/null; ")
            append("echo '===TIMEOUT==='; settings get system screen_off_timeout 2>/dev/null; ")
            append("echo '===AUTOROT==='; settings get system accelerometer_rotation 2>/dev/null; ")
            append("echo '===USERROT==='; settings get system user_rotation 2>/dev/null; ")
            append("echo '===DARK==='; cmd uimode night 2>/dev/null; ")
            append("echo '===NIGHT==='; settings get secure night_display_activated 2>/dev/null; ")
            append("echo '===WMSIZE==='; wm size 2>/dev/null; ")
            append("echo '===WMDENS==='; wm density 2>/dev/null; ")
            append("echo '===PEAKHZ==='; settings get system peak_refresh_rate 2>/dev/null; ")
            append("echo '===MINHZ==='; settings get system min_refresh_rate 2>/dev/null; ")
            append("echo '===STAYON==='; settings get global stay_on_while_plugged_in 2>/dev/null; ")
            append("echo '===DIM==='; settings get secure reduce_bright_colors_activated 2>/dev/null; ")
            append("echo '===DIMLVL==='; settings get secure reduce_bright_colors_level 2>/dev/null; ")
            append("echo '===AOD==='; settings get secure doze_always_on 2>/dev/null; ")
            append("echo '===WAKE==='; dumpsys power 2>/dev/null | grep -m2 -E 'mWakefulness=|Display Power: state='; ")
            append("echo '===DISPHZ==='; dumpsys display 2>/dev/null | grep -E 'fps=|mActiveMode|DisplayModeRecord|supportedModes' | head -n 30")
        }

        val raw = runShell(script, timeoutMs = 8_000L).getOrElse { return Result.failure(it) }
        val s = splitSections(raw)

        val brightness = s["BRIGHT"]?.trim()?.toIntOrNull()?.coerceIn(0, 255) ?: previous.brightness
        val autoBright = s["AUTOB"]?.trim()?.toIntOrNull() == 1
        val timeoutMs = s["TIMEOUT"]?.trim()?.toLongOrNull()?.takeIf { it > 0L } ?: previous.screenTimeoutMs
        val autoRot = s["AUTOROT"]?.trim()?.toIntOrNull() == 1
        val userRot = s["USERROT"]?.trim()?.toIntOrNull() ?: previous.forcedOrientation.rotationValue

        val darkRaw = s["DARK"].orEmpty().lowercase()
        val darkMode = when {
            darkRaw.contains("yes") -> DarkModeState.YES
            darkRaw.contains("no") -> DarkModeState.NO
            darkRaw.contains("auto") -> DarkModeState.AUTO
            else -> previous.darkMode
        }

        val nightLight = s["NIGHT"]?.trim()?.toIntOrNull() == 1

        val wmSize = s["WMSIZE"].orEmpty()
        val physicalRes = Regex("Physical size:\\s*(\\d+x\\d+)").find(wmSize)?.groupValues?.getOrNull(1)
            ?: previous.physicalResolution
        val overrideRes = Regex("Override size:\\s*(\\d+x\\d+)").find(wmSize)?.groupValues?.getOrNull(1)

        val wmDens = s["WMDENS"].orEmpty()
        val physicalDens = Regex("Physical density:\\s*(\\d+)").find(wmDens)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: previous.physicalDensity
        val overrideDens = Regex("Override density:\\s*(\\d+)").find(wmDens)?.groupValues?.getOrNull(1)?.toIntOrNull()

        val peakHz = s["PEAKHZ"]?.trim()?.toFloatOrNull() ?: 0f
        val dispHzRaw = s["DISPHZ"].orEmpty()
        val foundRates = Regex("fps=(\\d+(?:\\.\\d+)?)").findAll(dispHzRaw)
            .mapNotNull { it.groupValues.getOrNull(1)?.toFloatOrNull()?.roundToInt() }
            .filter { it in 24..240 }
            .distinct()
            .sorted()
            .toList()
        val activeHz = Regex("fps=(\\d+(?:\\.\\d+)?)").find(dispHzRaw)?.groupValues?.getOrNull(1)?.toFloatOrNull()
            ?: if (peakHz > 1f) peakHz else previous.activeRefreshRateHz

        val stayOn = (s["STAYON"]?.trim()?.toIntOrNull() ?: 0) > 0
        val dimEnabled = s["DIM"]?.trim()?.toIntOrNull() == 1
        val dimLevel = s["DIMLVL"]?.trim()?.toIntOrNull()?.coerceIn(0, 100) ?: previous.extraDimIntensity

        val aodRaw = s["AOD"]?.trim().orEmpty()
        val aodSupported = aodRaw == "0" || aodRaw == "1"
        val aodEnabled = aodRaw == "1"

        val wakeRaw = s["WAKE"].orEmpty()
        val isAwake = when {
            wakeRaw.contains("Awake", ignoreCase = true) || wakeRaw.contains("state=ON", ignoreCase = true) -> true
            wakeRaw.contains("Asleep", ignoreCase = true) || wakeRaw.contains("Dozing", ignoreCase = true) || wakeRaw.contains("state=OFF", ignoreCase = true) -> false
            else -> previous.isScreenAwake
        }

        return Result.success(
            DisplayControlState(
                brightness = brightness,
                autoBrightness = autoBright,
                screenTimeoutMs = timeoutMs,
                autoRotation = autoRot,
                forcedOrientation = ForcedOrientation.fromInt(userRot),
                darkMode = darkMode,
                nightLightEnabled = nightLight,
                physicalResolution = physicalRes,
                overrideResolution = overrideRes,
                physicalDensity = physicalDens,
                overrideDensity = overrideDens,
                activeRefreshRateHz = activeHz,
                peakRefreshRateHz = peakHz,
                supportedRefreshRatesHz = foundRates.ifEmpty { listOf(60) },
                isScreenAwake = isAwake,
                keepScreenAwake = stayOn,
                extraDimEnabled = dimEnabled,
                extraDimIntensity = dimLevel,
                aodSupported = aodSupported,
                aodEnabled = aodEnabled
            )
        )
    }

    suspend fun setBrightness(value: Int): Result<String> {
        val v = value.coerceIn(1, 255)
        if (useDirectPeer()) return sendRpcOk("set_brightness", JSONObject().put("value", v))
        return runShell("settings put system screen_brightness_mode 0 && settings put system screen_brightness $v", 3_500L)
    }

    suspend fun setAutoBrightness(enabled: Boolean): Result<String> {
        if (useDirectPeer()) return sendRpcOk("set_auto_brightness", JSONObject().put("enabled", enabled))
        return runShell("settings put system screen_brightness_mode ${if (enabled) 1 else 0}", 3_000L)
    }

    suspend fun setScreenTimeout(timeoutMs: Long): Result<String> {
        val safeMs = timeoutMs.coerceIn(15_000L, 1_800_000L)
        if (useDirectPeer()) return sendRpcOk("set_screen_timeout", JSONObject().put("timeoutMs", safeMs))
        return runShell("settings put system screen_off_timeout $safeMs", 3_000L)
    }

    suspend fun setAutoRotation(enabled: Boolean): Result<String> {
        if (useDirectPeer()) return sendRpcOk("set_auto_rotation", JSONObject().put("enabled", enabled))
        return runShell("settings put system accelerometer_rotation ${if (enabled) 1 else 0}", 3_000L)
    }

    suspend fun setForcedOrientation(orientation: ForcedOrientation): Result<String> {
        if (useDirectPeer()) return sendRpcOk("set_forced_orientation", JSONObject().put("rotation", orientation.rotationValue))
        return runShell(
            "settings put system accelerometer_rotation 0 && settings put system user_rotation ${orientation.rotationValue}",
            3_500L
        )
    }

    suspend fun setDarkMode(mode: DarkModeState): Result<String> {
        if (useDirectPeer()) return sendRpcOk("set_dark_mode", JSONObject().put("mode", mode.cmdArg))
        return runShell("cmd uimode night ${mode.cmdArg}", 3_500L)
    }

    suspend fun setNightLight(enabled: Boolean): Result<String> {
        if (useDirectPeer()) return sendRpcOk("set_night_light", JSONObject().put("enabled", enabled))
        return runShell("settings put secure night_display_activated ${if (enabled) 1 else 0}", 3_000L)
    }

    suspend fun setResolution(resolution: String?): Result<String> {
        if (!resolution.isNullOrBlank() && !SAFE_SIZE_REGEX.matches(resolution)) {
            return Result.failure(IllegalArgumentException("Invalid resolution format"))
        }
        if (useDirectPeer()) return sendRpcOk("set_resolution", JSONObject().put("resolution", resolution.orEmpty()))
        if (resolution.isNullOrBlank()) return runShell("wm size reset", 3_500L)
        return runShell("wm size $resolution", 3_500L)
    }

    suspend fun setDensity(dpi: Int?): Result<String> {
        if (useDirectPeer()) return sendRpcOk("set_density", JSONObject().put("dpi", dpi ?: 0))
        if (dpi == null) return runShell("wm density reset", 3_500L)
        val safe = dpi.coerceIn(120, 720)
        return runShell("wm density $safe", 3_500L)
    }

    suspend fun setRefreshRate(hz: Int?): Result<String> {
        if (useDirectPeer()) return sendRpcOk("set_refresh_rate", JSONObject().put("hz", hz ?: 0))
        return if (hz == null || hz <= 0) {
            runShell(
                "settings delete system min_refresh_rate 2>/dev/null; settings delete system peak_refresh_rate 2>/dev/null; true",
                3_500L
            )
        } else {
            val safe = hz.coerceIn(24, 240)
            runShell(
                "settings put system peak_refresh_rate $safe.0 && settings put system min_refresh_rate $safe.0",
                3_500L
            )
        }
    }

    suspend fun setScreenAwake(wake: Boolean): Result<String> {
        if (useDirectPeer()) return sendRpcOk("set_screen_awake", JSONObject().put("wake", wake))
        return runShell("input keyevent ${if (wake) 224 else 223}", 3_000L)
    }

    suspend fun setKeepScreenAwake(enabled: Boolean): Result<String> {
        if (useDirectPeer()) return sendRpcOk("set_keep_screen_awake", JSONObject().put("enabled", enabled))
        return runShell(
            "svc power stayon ${if (enabled) "true" else "false"} 2>/dev/null || settings put global stay_on_while_plugged_in ${if (enabled) 7 else 0}",
            3_500L
        )
    }

    suspend fun setExtraDim(enabled: Boolean, intensity: Int? = null): Result<String> {
        if (useDirectPeer()) {
            val args = JSONObject().put("enabled", enabled)
            if (intensity != null) args.put("intensity", intensity)
            return sendRpcOk("set_extra_dim", args)
        }
        val cmd = buildString {
            append("settings put secure reduce_bright_colors_activated ${if (enabled) 1 else 0}")
            if (intensity != null) {
                append(" && settings put secure reduce_bright_colors_level ${intensity.coerceIn(0, 100)}")
            }
        }
        return runShell(cmd, 3_500L)
    }

    suspend fun setAlwaysOnDisplay(enabled: Boolean): Result<String> {
        if (useDirectPeer()) return sendRpcOk("set_aod", JSONObject().put("enabled", enabled))
        return runShell("settings put secure doze_always_on ${if (enabled) 1 else 0}", 3_000L)
    }

    // --- Power & System Fetch & Controls ---

    suspend fun fetchPowerSystemState(previous: PowerSystemState): Result<PowerSystemState> {
        directRouterOrNull()?.let { router ->
            return router.sendRpc("fetch_power_system").map { resp ->
                updateTargetMetadata(resp.data)
                LinkRpcCodec.decodePowerSystem(resp.data, previous)
            }
        }
        if (!hasShellBackend()) return Result.failure(IllegalStateException("No device connected"))
        resolveAdbTargetMetadata()

        val script = buildString {
            append("echo '===TV==='; getprop ro.build.characteristics 2>/dev/null; pm list features 2>/dev/null | grep -E 'leanback|television|type\\.watch' | tr '\\n' ' '; echo; getprop ro.product.model 2>/dev/null; ")
            append("echo '===BATT==='; dumpsys battery 2>/dev/null; ")
            append("echo '===SAVER==='; settings get global low_power 2>/dev/null; ")
            append("echo '===EST==='; dumpsys batterystats 2>/dev/null | grep -m3 -E 'Estimated battery|Charge time remaining|Battery time remaining'; ")
            append("echo '===DF==='; df -k /data 2>/dev/null | tail -n 1; ")
            append("echo '===MEM==='; head -n 6 /proc/meminfo 2>/dev/null; ")
            append("echo '===THERM==='; dumpsys thermalservice 2>/dev/null | grep -E 'Current Status:|Thermal Status' | head -n 4; ")
            append("echo '===CPUTEMP==='; for z in /sys/class/thermal/thermal_zone*; do t=$(cat \$z/type 2>/dev/null); v=$(cat \$z/temp 2>/dev/null); echo \"\$t:\$v\"; done | grep -iE 'cpu|soc|tsens|ap|big|little|cluster' | head -n 4; ")
            append("echo '===UPTIME==='; cat /proc/uptime 2>/dev/null")
        }

        val raw = runShell(script, timeoutMs = 8_000L).getOrElse { return Result.failure(it) }
        val s = splitSections(raw)

        val tvProbe = s["TV"].orEmpty().lowercase()
        val isWatchTarget = tvProbe.contains("android.hardware.type.watch") || tvProbe.contains("watch")
        val isTvTarget = !isWatchTarget && (
            tvProbe.contains("android.software.leanback") ||
                tvProbe.contains("android.hardware.type.television") ||
                Regex("\\btv\\b").containsMatchIn(tvProbe) ||
                tvProbe.contains("mibox") || tvProbe.contains("mi box") ||
                tvProbe.contains("bravia") || tvProbe.contains("shield") ||
                tvProbe.contains("chromecast") || tvProbe.contains("android tv") ||
                tvProbe.contains("google tv") || tvProbe.contains("fire tv") ||
                Regex("\\baft[a-z0-9]{2,4}\\b").containsMatchIn(tvProbe)
            )

        val batt = s["BATT"].orEmpty()
        val batteryAbsent = isTvTarget || batt.contains("present: false", ignoreCase = true)
        val level = Regex("level:\\s*(\\d+)").find(batt)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: previous.batteryPercent
        val scale = Regex("scale:\\s*(\\d+)").find(batt)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 } ?: 100
        val pct = if (batteryAbsent) -1 else if (level >= 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else previous.batteryPercent
        val statusNum = Regex("status:\\s*(\\d+)").find(batt)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: -1
        val ac = batt.contains("AC powered: true", ignoreCase = true)
        val usb = batt.contains("USB powered: true", ignoreCase = true)
        val wireless = batt.contains("Wireless powered: true", ignoreCase = true)
        val isCharging = !batteryAbsent && (ac || usb || wireless || statusNum == 2)
        val chargingSource = when {
            batteryAbsent -> "AC Power"
            statusNum == 5 -> "Full"
            ac -> "AC Charging"
            wireless -> "Wireless Charging"
            usb -> "USB Charging"
            statusNum == 2 -> "Charging"
            else -> "Discharging"
        }
        val tempRaw = if (batteryAbsent) null else Regex("temperature:\\s*(-?\\d+)").find(batt)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val battTempC = tempRaw?.let { it / 10f }

        val estRaw = s["EST"].orEmpty().trim()
        val estDuration = if (batteryAbsent) "AC Power" else parseBatteryDuration(estRaw, pct, isCharging)

        val saver = if (batteryAbsent) false else s["SAVER"]?.trim()?.toIntOrNull() == 1

        // Storage (`df -k /data`: Filesystem 1K-blocks Used Available Use% Mounted)
        val dfParts = s["DF"].orEmpty().trim().split(Regex("\\s+"))
        var storageTotal = previous.storageTotalBytes
        var storageUsed = previous.storageUsedBytes
        if (dfParts.size >= 4) {
            val totalK = dfParts[1].toLongOrNull()
            val usedK = dfParts[2].toLongOrNull()
            if (totalK != null && usedK != null && totalK > 0L) {
                storageTotal = totalK * 1024L
                storageUsed = usedK * 1024L
            }
        }

        // RAM (`/proc/meminfo`)
        val memRaw = s["MEM"].orEmpty()
        val memTotalKb = Regex("MemTotal:\\s*(\\d+)").find(memRaw)?.groupValues?.getOrNull(1)?.toLongOrNull()
        val memAvailKb = Regex("MemAvailable:\\s*(\\d+)").find(memRaw)?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?: Regex("MemFree:\\s*(\\d+)").find(memRaw)?.groupValues?.getOrNull(1)?.toLongOrNull()
        val ramTotal = memTotalKb?.times(1024L) ?: previous.ramTotalBytes
        val ramUsed = if (memTotalKb != null && memAvailKb != null) {
            (memTotalKb - memAvailKb).coerceAtLeast(0L) * 1024L
        } else {
            previous.ramUsedBytes
        }

        // Thermal throttling status
        val thermRaw = s["THERM"].orEmpty()
        val thermLevel = Regex("Current Status:\\s*(\\d+)").find(thermRaw)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: Regex("Thermal Status\\s*[:=]\\s*(\\d+)").find(thermRaw)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: -1

        // CPU temperature
        val cpuTempC = parseCpuTemp(s["CPUTEMP"].orEmpty())

        // Uptime
        val uptimeSec = s["UPTIME"].orEmpty().trim().substringBefore(" ").toDoubleOrNull()?.toLong()
            ?: previous.uptimeSeconds

        return Result.success(
            previous.copy(
                batteryPercent = pct,
                isCharging = isCharging,
                chargingSource = chargingSource,
                batteryTempC = battTempC,
                estimatedBatteryDuration = estDuration,
                batterySaverEnabled = saver,
                storageUsedBytes = storageUsed,
                storageTotalBytes = storageTotal,
                ramUsedBytes = ramUsed,
                ramTotalBytes = ramTotal,
                cpuTempC = cpuTempC,
                thermalStatus = ThermalThrottleStatus.fromLevel(thermLevel),
                uptimeSeconds = uptimeSec
            )
        )
    }

    suspend fun setBatterySaver(enabled: Boolean): Result<String> {
        if (useDirectPeer()) return sendRpcOk("set_battery_saver", JSONObject().put("enabled", enabled))
        val v = if (enabled) 1 else 0
        return runShell(
            "settings put global low_power $v && (cmd power set-mode $v 2>/dev/null || true)",
            3_500L
        )
    }

    suspend fun fetchQuickTogglesState(previous: QuickTogglesState): Result<QuickTogglesState> {
        directRouterOrNull()?.let { router ->
            return router.sendRpc("fetch_quick_toggles").map { resp ->
                updateTargetMetadata(resp.data)
                LinkRpcCodec.decodeQuickToggles(resp.data, previous)
            }
        }
        if (!hasShellBackend()) return Result.failure(IllegalStateException("No device connected"))
        resolveAdbTargetMetadata()
        val script = buildString {
            append("echo '===WIFI==='; settings get global wifi_on 2>/dev/null; ")
            append("echo '===BT==='; settings get global bluetooth_on 2>/dev/null; ")
            append("echo '===DATA==='; settings get global mobile_data 2>/dev/null; ")
            append("echo '===AP==='; dumpsys wifi 2>/dev/null | grep -E 'SoftApManager|mWifiApState|curState=Started' | head -n 10; ")
            append("echo '===SSID==='; dumpsys wifi 2>/dev/null | grep -m1 'mWifiInfo SSID:' | sed -E 's/.*SSID: \"?([^\",]+)\"?.*/\\1/'; ")
            append("echo '===IP==='; ip -4 addr show wlan0 2>/dev/null | grep -m1 'inet ' | awk '{print \$2}' | cut -d/ -f1")
        }
        val raw = runShell(script, timeoutMs = 5_000L).getOrElse { return Result.failure(it) }
        val s = splitSections(raw)
        val wifi = (s["WIFI"]?.trim()?.toIntOrNull() ?: 0) > 0
        val bt = (s["BT"]?.trim()?.toIntOrNull() ?: 0) > 0
        val data = (s["DATA"]?.trim()?.toIntOrNull() ?: 0) > 0
        val apRaw = s["AP"].orEmpty()
        val tether = apRaw.contains("curState=Started", ignoreCase = true) ||
            apRaw.contains("WIFI_AP_STATE_ENABLED", ignoreCase = true)
        val ssidRaw = s["SSID"]?.trim().orEmpty().removeSurrounding("\"")
        val wifiSsid = if (wifi && ssidRaw.isNotBlank() && !ssidRaw.equals("<unknown ssid>", ignoreCase = true)) {
            ssidRaw
        } else ""
        val localIp = s["IP"]?.trim().orEmpty()
        return Result.success(
            previous.copy(
                wifiEnabled = wifi,
                bluetoothEnabled = bt,
                mobileDataEnabled = data,
                tetherEnabled = tether,
                wifiSsid = wifiSsid,
                localIp = localIp
            )
        )
    }

    suspend fun setQuickToggle(
        key: String,
        enabled: Boolean,
        previous: QuickTogglesState = QuickTogglesState()
    ): Result<Pair<QuickTogglesState, String>> {
        directRouterOrNull()?.let { router ->
            return router.sendRpc(
                "set_quick_toggle",
                JSONObject().put("key", key).put("enabled", enabled)
            ).map { resp ->
                val state = LinkRpcCodec.decodeQuickToggles(resp.data, previous)
                val msg = resp.data.optString("output", if (enabled) "ON" else "OFF")
                state to msg
            }
        }
        if (!hasShellBackend()) return Result.failure(IllegalStateException("No device connected"))
        val hotspotPass = transportRouter?.securityPolicy?.getOrCreateHotspotPassphrase()
            ?: java.util.UUID.randomUUID().toString().replace("-", "").take(14)
        val cmd = when (key) {
            "wifi" -> "svc wifi ${if (enabled) "enable" else "disable"}"
            "bt" -> "svc bluetooth ${if (enabled) "enable" else "disable"}"
            "mobile_data" -> "svc data ${if (enabled) "enable" else "disable"}"
            "tether" -> if (enabled) {
                "cmd wifi start-softap DockLink wpa2 $hotspotPass 2>&1 && echo __SOFTAP_OK__ || am start -n com.android.settings/.TetherSettings"
            } else {
                "cmd wifi stop-softap 2>/dev/null || am start -n com.android.settings/.TetherSettings"
            }
            "flashlight" -> "am start -a android.settings.QUICK_LAUNCH_SETTINGS 2>/dev/null || true"
            else -> return Result.failure(IllegalArgumentException("Unsupported toggle: $key"))
        }
        return runShell(cmd, 4_500L).mapCatching { rawOut ->
            val lower = rawOut.lowercase()
            val softApStarted = rawOut.contains("__SOFTAP_OK__") &&
                !lower.contains("error") &&
                !lower.contains("failed") &&
                !lower.contains("unknown")
            val state = fetchQuickTogglesState(previous).getOrDefault(
                previous.copy(
                    wifiEnabled = if (key == "wifi") enabled else previous.wifiEnabled,
                    bluetoothEnabled = if (key == "bt") enabled else previous.bluetoothEnabled,
                    mobileDataEnabled = if (key == "mobile_data") enabled else previous.mobileDataEnabled,
                    tetherEnabled = if (key == "tether") {
                        if (enabled) softApStarted else false
                    } else {
                        previous.tetherEnabled
                    }
                )
            )
            val label = when (key) {
                "wifi" -> "Wi-Fi ${if (state.wifiEnabled) "ON" else "OFF"}"
                "bt" -> "BT ${if (state.bluetoothEnabled) "ON" else "OFF"}"
                "mobile_data" -> "Data ${if (state.mobileDataEnabled) "ON" else "OFF"}"
                "tether" -> if (enabled) {
                    if (softApStarted || state.tetherEnabled) {
                        "Hotspot ON • SSID: DockLink • Pass: $hotspotPass"
                    } else {
                        "SoftAP blocked — opened Hotspot Settings"
                    }
                } else {
                    "Tether ${if (state.tetherEnabled) "ON" else "OFF"}"
                }
                else -> "Wireless ADB cannot toggle camera torch directly — opened Quick Settings"
            }
            state to label
        }
    }

    suspend fun pullClipboardDetailed(): Result<Pair<String, Boolean>> {
        directRouterOrNull()?.let { router ->
            return router.sendRpc("get_clipboard").map { resp ->
                resp.data.optString("text", "") to resp.data.optBoolean("blockedHint", false)
            }
        }
        if (!hasShellBackend()) return Result.failure(IllegalStateException("No device connected"))
        resolveAdbTargetMetadata()
        if (targetSdkInt in 1..32) {
            return Result.failure(IllegalStateException("ADB clipboard requires Android 13+ (or DockLink peer app)"))
        }
        return runShell("cmd clipboard get-text 2>&1", 3_500L).mapCatching { raw ->
            val cleaned = raw.trim()
            if (isClipboardShellError(cleaned)) {
                error("Clipboard read not supported on target ADB shell")
            }
            cleaned to false
        }
    }

    suspend fun pullClipboard(): Result<String> =
        pullClipboardDetailed().map { it.first }

    suspend fun pushClipboard(text: String): Result<String> {
        directRouterOrNull()?.let { router ->
            return router.sendRpc("set_clipboard", JSONObject().put("text", text)).map {
                "Pushed ${text.length} chars to target clipboard"
            }
        }
        if (!hasShellBackend()) return Result.failure(IllegalStateException("No device connected"))
        resolveAdbTargetMetadata()
        if (targetSdkInt in 1..32) {
            return Result.failure(IllegalStateException("ADB clipboard requires Android 13+ (or DockLink peer app)"))
        }
        val escaped = text.replace("'", "'\"'\"'")
        return runShell("cmd clipboard set-text '$escaped' 2>&1", 4_000L).mapCatching { raw ->
            val cleaned = raw.trim()
            if (isClipboardShellError(cleaned)) {
                error("ADB clipboard write failed (${cleaned.take(60)})")
            }
            "Pushed ${text.length} chars to target clipboard"
        }
    }

    private fun isClipboardShellError(raw: String): Boolean {
        if (raw.isBlank()) return false
        val lower = raw.lowercase()
        return lower.startsWith("unknown command") ||
            lower.startsWith("error:") ||
            lower.startsWith("exception occurred") ||
            lower.startsWith("cmd: can't find service") ||
            lower.startsWith("no shell command implementation") ||
            lower.startsWith("securityexception:") ||
            lower.startsWith("illegalargumentexception:") ||
            lower.startsWith("illegalstateexception:") ||
            lower.contains("no shell command implementation")
    }

    suspend fun openUrlOnTarget(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return Result.failure(IllegalArgumentException("Enter a URL to open"))
        val lower = trimmed.lowercase()
        if (lower.startsWith("javascript:") || lower.startsWith("file:") || lower.startsWith("content:") || lower.startsWith("intent:")) {
            return Result.failure(IllegalArgumentException("Only http:// and https:// URLs are allowed"))
        }
        val normalized = if (lower.startsWith("http://") || lower.startsWith("https://")) trimmed else "https://$trimmed"
        if (useDirectPeer()) {
            return sendRpcOk("open_url", JSONObject().put("url", normalized)).map {
                "Opened $normalized"
            }
        }
        if (!hasShellBackend()) return Result.failure(IllegalStateException("No device connected"))
        val escaped = normalized.replace("'", "'\"'\"'")
        return runShell("am start -a android.intent.action.VIEW -d '$escaped'", 4_000L).map {
            "Opened $normalized"
        }
    }

    suspend fun takeRemoteScreenshot(): Result<RemoteScreenshotResult> {
        directRouterOrNull()?.let { router ->
            return router.sendRpc("take_screenshot", timeoutMs = 12_000L).map { resp ->
                val msg = resp.data.optString("output", "Screenshot captured")
                val fileName = resp.data.optString("fileName", "DockLink_${System.currentTimeMillis()}.png")
                val remotePath = resp.data.optString("remotePath").takeIf { it.isNotBlank() }
                val b64 = resp.data.optString("previewBase64", "")
                val previewBytes = if (b64.isNotBlank()) {
                    runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()?.takeIf { it.isNotEmpty() }
                } else null
                RemoteScreenshotResult(
                    message = msg,
                    preview = previewBytes?.let {
                        LinkScreenshotPreview(
                            fileName = fileName,
                            bytes = it,
                            remotePath = remotePath
                        )
                    }
                )
            }
        }
        if (!hasShellBackend()) return Result.failure(IllegalStateException("No device connected"))
        val fileName = "DockLink_${System.currentTimeMillis()}.png"
        val path = "/sdcard/Pictures/$fileName"
        return runShell(
            "mkdir -p /sdcard/Pictures && screencap -p $path && [ -s $path ] && { am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file://$path >/dev/null 2>&1 || true; echo DOCKLINK_CAP_OK; } || echo DOCKLINK_CAP_FAIL",
            8_000L
        ).mapCatching { out ->
            if (!out.contains("DOCKLINK_CAP_OK")) {
                error("Screenshot failed on target device")
            }
            val pulled = if (adbClient.isConnected()) {
                adbClient.pullFileBytes(path, timeoutMs = 12_000L).getOrNull()?.takeIf { it.isNotEmpty() }
            } else null
            RemoteScreenshotResult(
                message = if (pulled != null) "Captured & pulled $fileName" else "Saved $fileName on target",
                preview = pulled?.let {
                    LinkScreenshotPreview(
                        fileName = fileName,
                        bytes = it,
                        remotePath = path
                    )
                }
            )
        }
    }

    suspend fun lockRemoteScreen(): Result<String> {
        if (useDirectPeer()) {
            return sendRpcOk("lock_screen").map { "Target screen locked" }
        }
        if (!hasShellBackend()) return Result.failure(IllegalStateException("No device connected"))
        return runShell("input keyevent 223 || input keyevent 26", 3_500L).map {
            "Target screen locked"
        }
    }

    suspend fun wakePc(
        macAddress: String,
        broadcastIp: String = "255.255.255.255",
        port: Int = 9
    ): Result<String> {
        val cleanMac = macAddress.trim()
        if (cleanMac.isBlank()) return Result.failure(IllegalArgumentException("PC MAC address is required"))
        if (useDirectPeer()) {
            return sendRpcOk(
                "wake_pc",
                JSONObject()
                    .put("mac", cleanMac)
                    .put("broadcast", broadcastIp.trim().ifBlank { "255.255.255.255" })
                    .put("port", port.coerceIn(1, 65535))
            )
        }
        return com.example.core.integrations.WakeOnLanClient.sendMagicPacket(cleanMac, broadcastIp, port)
            .map { "Magic packet sent to $it" }
    }

    suspend fun rebootDevice(mode: String = ""): Result<String> {
        if (useDirectPeer()) return sendRpcOk("reboot", JSONObject().put("mode", mode))
        val safeCmd = when (mode) {
            "recovery" -> "svc power reboot recovery || reboot recovery"
            "bootloader" -> "svc power reboot bootloader || reboot bootloader"
            else -> "svc power reboot || reboot"
        }
        return runShell(safeCmd, 5_000L)
    }

    suspend fun shutdownDevice(): Result<String> {
        if (useDirectPeer()) return sendRpcOk("shutdown")
        return runShell("svc power shutdown || reboot -p", 5_000L)
    }

    suspend fun fetchManagedApps(includeSystem: Boolean = false): Result<List<ManagedAppInfo>> {
        directRouterOrNull()?.let { router ->
            return router.sendRpc("fetch_managed_apps", JSONObject().put("includeSystem", includeSystem))
                .map { resp ->
                    LinkRpcCodec.decodeManagedApps(resp.data.optJSONArray("apps") ?: JSONArray())
                }
        }
        if (!hasShellBackend()) return Result.failure(IllegalStateException("No device connected"))
        val flag = if (includeSystem) "" else "-3"
        val script = buildString {
            append("echo '===ALL==='; pm list packages $flag 2>/dev/null; ")
            append("echo '===DIS==='; pm list packages -d $flag 2>/dev/null")
            if (includeSystem) {
                append("; echo '===SYS==='; pm list packages -s 2>/dev/null")
            }
        }
        val raw = runShell(script, 8_000L).getOrElse { return Result.failure(it) }
        val sections = splitSections(raw)

        val disabled = sections["DIS"].orEmpty().lineSequence()
            .map { it.removePrefix("package:").trim() }
            .filter { PACKAGE_REGEX.matches(it) }
            .toSet()

        val systemPackages = sections["SYS"].orEmpty().lineSequence()
            .map { it.removePrefix("package:").trim() }
            .filter { PACKAGE_REGEX.matches(it) }
            .toSet()

        val apps = sections["ALL"].orEmpty().lineSequence()
            .map { it.removePrefix("package:").trim() }
            .filter { PACKAGE_REGEX.matches(it) }
            .distinct()
            .map { pkg ->
                val isSys = includeSystem && (
                    pkg in systemPackages ||
                        pkg == "android" ||
                        pkg.startsWith("com.android.") ||
                        pkg.startsWith("com.google.android.")
                    )
                ManagedAppInfo(
                    packageName = pkg,
                    label = formatPackageLabel(pkg),
                    isSystem = isSys,
                    isDisabled = pkg in disabled
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()

        return Result.success(apps)
    }

    suspend fun launchPackage(packageName: String): Result<String> {
        if (!PACKAGE_REGEX.matches(packageName)) return Result.failure(IllegalArgumentException("Invalid package"))
        if (useDirectPeer()) return sendRpcOk("launch_app", JSONObject().put("pkg", packageName))
        if (adbClient.isConnected()) return adbClient.launchTargetApp(packageName)
        return runShell("monkey -p $packageName -c android.intent.category.LAUNCHER 1", 5_000L)
    }

    suspend fun forceStopPackage(packageName: String): Result<String> {
        if (!PACKAGE_REGEX.matches(packageName)) return Result.failure(IllegalArgumentException("Invalid package"))
        if (useDirectPeer()) return sendRpcOk("force_stop", JSONObject().put("pkg", packageName))
        return runShell("am force-stop $packageName", 4_000L)
    }

    suspend fun clearAppData(packageName: String): Result<String> {
        if (!PACKAGE_REGEX.matches(packageName)) return Result.failure(IllegalArgumentException("Invalid package"))
        if (useDirectPeer()) return sendRpcOk("clear_data", JSONObject().put("pkg", packageName))
        return runShell("pm clear $packageName", 5_000L)
    }

    suspend fun setAppEnabled(packageName: String, enabled: Boolean): Result<String> {
        if (!PACKAGE_REGEX.matches(packageName)) return Result.failure(IllegalArgumentException("Invalid package"))
        if (useDirectPeer()) return sendRpcOk("set_app_enabled", JSONObject().put("pkg", packageName).put("enabled", enabled))
        val cmd = if (enabled) "pm enable $packageName" else "pm disable-user --user 0 $packageName"
        return runShell(cmd, 5_000L)
    }

    suspend fun uninstallPackage(packageName: String): Result<String> {
        if (!PACKAGE_REGEX.matches(packageName)) return Result.failure(IllegalArgumentException("Invalid package"))
        if (useDirectPeer()) return sendRpcOk("uninstall_app", JSONObject().put("pkg", packageName))
        return runShell("pm uninstall --user 0 $packageName", 10_000L)
    }

    suspend fun fetchRunningServices(): Result<List<RunningServiceInfo>> {
        directRouterOrNull()?.let { router ->
            return router.sendRpc("fetch_running_services")
                .map { resp ->
                    LinkRpcCodec.decodeRunningServices(resp.data.optJSONArray("services") ?: JSONArray())
                }
        }
        if (!hasShellBackend()) return Result.failure(IllegalStateException("No device connected"))
        val raw = runShell(
            "dumpsys activity services 2>/dev/null | grep -E 'ServiceRecord\\{|app=ProcessRecord\\{|isForeground=' | head -n 600",
            7_000L
        ).getOrElse { return Result.failure(it) }

        val result = mutableListOf<Pair<String, RunningServiceInfo>>()
        var curPkg: String? = null
        var curFullSvc: String? = null
        var curProc = ""
        var curPid: Int? = null
        var curFg = false

        fun flush() {
            val pkg = curPkg ?: return
            val fullSvc = curFullSvc ?: return
            result.add(
                "$pkg/$fullSvc" to RunningServiceInfo(
                    packageName = pkg,
                    serviceClass = fullSvc.substringAfterLast('.'),
                    processName = curProc.ifBlank { pkg },
                    pid = curPid,
                    isForeground = curFg
                )
            )
            curPkg = null
            curFullSvc = null
            curProc = ""
            curPid = null
            curFg = false
        }

        val svcRegex = Regex("ServiceRecord\\{[^}]+\\s+([a-zA-Z0-9._]+)/([a-zA-Z0-9._$]+)")
        val procRegex = Regex("ProcessRecord\\{[^\\s]+\\s+(\\d+):([^/\\s}]+)")

        for (line in raw.lineSequence()) {
            val svcMatch = svcRegex.find(line)
            if (svcMatch != null) {
                flush()
                curPkg = svcMatch.groupValues[1]
                curFullSvc = svcMatch.groupValues[2]
                continue
            }
            val procMatch = procRegex.find(line)
            if (procMatch != null) {
                curPid = procMatch.groupValues[1].toIntOrNull()
                curProc = procMatch.groupValues[2]
                continue
            }
            if (line.contains("isForeground=true")) {
                curFg = true
            }
        }
        flush()

        return Result.success(
            result.distinctBy { it.first }
                .map { it.second }
                .sortedWith(compareByDescending<RunningServiceInfo> { it.isForeground }.thenBy { it.packageName })
        )
    }

    // --- Parsers ---

    private fun splitSections(raw: String): Map<String, String> {
        val map = mutableMapOf<String, StringBuilder>()
        var currentKey: String? = null
        val headerRegex = Regex("^===([A-Z0-9_]+)===$")
        for (line in raw.lineSequence()) {
            val m = headerRegex.matchEntire(line.trim())
            if (m != null) {
                currentKey = m.groupValues[1]
                map[currentKey] = StringBuilder()
            } else if (currentKey != null) {
                map[currentKey]?.append(line)?.append('\n')
            }
        }
        return map.mapValues { it.value.toString() }
    }

    private fun parseVolumes(
        volSection: String,
        audioSection: String,
        fallback: Map<VolumeStreamType, VolumeStreamState>
    ): Map<VolumeStreamType, VolumeStreamState> {
        val result = fallback.toMutableMap()
        val lineRegex = Regex("STREAM:(\\d+):(.*)")
        val rangeRegex = Regex("volume is (\\d+) in range \\[(\\d+)\\.\\.(\\d+)]")

        for (line in volSection.lineSequence()) {
            val m = lineRegex.find(line) ?: continue
            val streamId = m.groupValues[1].toIntOrNull() ?: continue
            val type = VolumeStreamType.entries.firstOrNull { it.streamId == streamId } ?: continue
            val range = rangeRegex.find(m.groupValues[2])
            if (range != null) {
                val cur = range.groupValues[1].toIntOrNull() ?: 0
                val min = range.groupValues[2].toIntOrNull() ?: 0
                val max = range.groupValues[3].toIntOrNull()?.coerceAtLeast(1) ?: 15
                result[type] = VolumeStreamState(type = type, current = cur.coerceIn(min, max), min = min, max = max)
            }
        }

        // Fallback parse from dumpsys audio if cmd media_session volume wasn't supported
        if (result == fallback && audioSection.isNotBlank()) {
            val names = mapOf(
                "STREAM_MUSIC" to VolumeStreamType.MEDIA,
                "STREAM_RING" to VolumeStreamType.RING,
                "STREAM_NOTIFICATION" to VolumeStreamType.NOTIFICATION,
                "STREAM_ALARM" to VolumeStreamType.ALARM,
                "STREAM_VOICE_CALL" to VolumeStreamType.CALL
            )
            names.forEach { (key, type) ->
                val idx = audioSection.indexOf(key)
                if (idx >= 0) {
                    val slice = audioSection.substring(idx, (idx + 220).coerceAtMost(audioSection.length))
                    val max = Regex("Max:\\s*(\\d+)").find(slice)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 15
                    val cur = Regex("speaker\\):\\s*(\\d+)").find(slice)?.groupValues?.getOrNull(1)?.toIntOrNull()
                        ?: Regex(":\\s*(\\d+)").find(slice)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    if (cur != null) {
                        result[type] = VolumeStreamState(type = type, current = cur.coerceIn(0, max), min = 0, max = max)
                    }
                }
            }
        }
        return result
    }

    private fun parseRingerFromDumpsys(audioSection: String): Int? {
        val m = Regex("Ringer mode:\\s*([A-Za-z0-9_]+)").find(audioSection)?.groupValues?.getOrNull(1)?.uppercase()
            ?: return null
        return when {
            m.contains("SILENT") || m == "0" -> 0
            m.contains("VIBRATE") || m == "1" -> 1
            m.contains("NORMAL") || m == "2" -> 2
            else -> null
        }
    }

    private fun parseMediaSessions(
        mediaRaw: String,
        previous: MediaSessionInfo
    ): Pair<MediaSessionInfo, List<Pair<String, String>>> {
        if (mediaRaw.isBlank()) return previous to emptyList()

        val foundApps = linkedMapOf<String, String>()
        val pkgRegex = Regex("package=([a-zA-Z0-9._]+)")
        pkgRegex.findAll(mediaRaw).forEach { m ->
            val pkg = m.groupValues[1]
            if (PACKAGE_REGEX.matches(pkg)) {
                foundApps[pkg] = formatPackageLabel(pkg)
            }
        }

        // Split into individual session blocks at start-of-line `package=` markers (avoids splitting metadata values)
        val lineBlocks = mediaRaw.split(Regex("(?m)(?=^\\s*package=)")).filter { it.contains("package=") }
        val blocks = if (lineBlocks.isNotEmpty()) {
            lineBlocks
        } else {
            mediaRaw.split(Regex("(?=\\s+package=)")).filter { it.contains("package=") }
        }
        val activeBlock = blocks.firstOrNull { it.contains("state=3") && it.contains("active=true") }
            ?: blocks.firstOrNull { it.contains("active=true") }
            ?: blocks.firstOrNull { it.contains("description=") }
            ?: blocks.firstOrNull()

        if (activeBlock == null) {
            return MediaSessionInfo(
                shuffleEnabled = previous.shuffleEnabled,
                repeatMode = previous.repeatMode
            ) to foundApps.entries.map { it.key to it.value }
        }

        val pkg = pkgRegex.find(activeBlock)?.groupValues?.getOrNull(1).orEmpty()
        val descMatch = Regex("description=([^\\n]+)").find(activeBlock)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val descParts = descMatch.split(", ").map { it.trim() }.filter { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
        val title = descParts.getOrNull(0).orEmpty()
        val artist = descParts.getOrNull(1).orEmpty()
        val album = descParts.getOrNull(2).orEmpty()

        val artUri = Regex("(?:ALBUM_ART_URI|ART_URI|DISPLAY_ICON_URI)=([^,\\s}\\n]+)")
            .find(activeBlock)?.groupValues?.getOrNull(1)
            ?.takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }

        val stateNum = Regex("PlaybackState \\{state=(\\d+)").find(activeBlock)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: Regex("state=PLAYING").find(activeBlock)?.let { 3 }
            ?: 0
        val isPlaying = stateNum == 3
        val positionMs = Regex("position=(-?\\d+)").find(activeBlock)?.groupValues?.getOrNull(1)?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val speed = Regex("speed=([0-9.]+)").find(activeBlock)?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: if (isPlaying) 1f else 0f
        val durationMs = Regex("DURATION=(\\d+)").find(activeBlock)?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?: Regex("duration=(\\d+)").find(activeBlock)?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?: previous.durationMs.takeIf { title == previous.title && it > 0L }
            ?: 0L

        val info = MediaSessionInfo(
            packageName = pkg,
            appLabel = if (pkg.isNotBlank()) formatPackageLabel(pkg) else "",
            title = title,
            artist = artist,
            album = album,
            artworkUri = artUri,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = if (durationMs > 0L) durationMs.coerceAtLeast(positionMs) else 0L,
            playbackSpeed = speed,
            capturedAtElapsedMs = SystemClock.elapsedRealtime(),
            shuffleEnabled = previous.shuffleEnabled,
            repeatMode = previous.repeatMode
        )
        return info to foundApps.entries.map { it.key to it.value }
    }

    private fun parseAudioOutputs(audioSection: String): Pair<List<AudioOutputRoute>, Boolean> {
        val routes = mutableListOf<AudioOutputRoute>()
        val activeLines = audioSection.lineSequence()
            .map { it.trim().lowercase() }
            .filter {
                it.startsWith("devices:") ||
                    it.contains("active device") ||
                    it.contains("mconnecteddevices") ||
                    it.contains("current:") ||
                    it.contains("stream_music")
            }
            .toList()
        val combinedActive = activeLines.joinToString("\n")
        val lower = audioSection.lowercase()

        val hasBt = combinedActive.contains("bt_a2dp") ||
            combinedActive.contains("ble_headset") ||
            combinedActive.contains("bt_sco") ||
            (lower.contains("mconnecteddevices") && lower.contains("a2dp"))
        val hasWired = combinedActive.contains("wired_headset") || combinedActive.contains("wired_headphone")
        val hasUsb = combinedActive.contains("usb_headset") || combinedActive.contains("usb_device")

        val musicDeviceLine = activeLines.firstOrNull { it.contains("devices:") || it.contains("active device") }.orEmpty()
        val activeType = when {
            musicDeviceLine.contains("bt_a2dp") || musicDeviceLine.contains("ble_headset") || musicDeviceLine.contains("bt_sco") -> "BLUETOOTH"
            musicDeviceLine.contains("usb_headset") || musicDeviceLine.contains("usb_device") -> "USB"
            musicDeviceLine.contains("wired_headset") || musicDeviceLine.contains("wired_headphone") -> "WIRED"
            musicDeviceLine.contains("speaker") -> "SPEAKER"
            hasBt -> "BLUETOOTH"
            hasUsb -> "USB"
            hasWired -> "WIRED"
            else -> "SPEAKER"
        }

        routes.add(AudioOutputRoute("speaker", "Device Speaker", "SPEAKER", activeType == "SPEAKER"))
        if (hasBt) {
            routes.add(AudioOutputRoute("bluetooth", "Bluetooth Audio", "BLUETOOTH", activeType == "BLUETOOTH"))
        }
        if (hasWired) {
            routes.add(AudioOutputRoute("wired", "Wired Headphones", "WIRED", activeType == "WIRED"))
        }
        if (hasUsb) {
            routes.add(AudioOutputRoute("usb", "USB Audio", "USB", activeType == "USB"))
        }

        val switchingSupported = routes.size > 1 || audioSection.isNotBlank()
        return routes to switchingSupported
    }

    private fun parseBatteryDuration(estRaw: String, pct: Int, isCharging: Boolean): String {
        val line = estRaw.lineSequence().firstOrNull { it.isNotBlank() }?.trim()
        if (!line.isNullOrBlank()) {
            val afterColon = line.substringAfter(":", line).trim()
            if (afterColon.isNotBlank() && !afterColon.equals("unknown", ignoreCase = true)) {
                return afterColon.take(36)
            }
        }
        if (pct < 0) return "Unavailable"
        return if (isCharging) {
            val mins = ((100 - pct) * 1.1f).roundToInt().coerceAtLeast(1)
            if (pct >= 100) "Fully charged" else "~${formatMinutes(mins)} to full"
        } else {
            val mins = (pct * 6.5f).roundToInt().coerceAtLeast(5)
            "~${formatMinutes(mins)} remaining"
        }
    }

    private fun formatMinutes(totalMin: Int): String {
        val h = totalMin / 60
        val m = totalMin % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }

    private fun parseCpuTemp(raw: String): Float? {
        for (line in raw.lineSequence()) {
            val valueStr = line.substringAfter(":", "").trim()
            val num = valueStr.toFloatOrNull() ?: continue
            val tempC = if (num > 200f) num / 1000f else num
            if (tempC in 10f..115f) {
                return tempC
            }
        }
        return null
    }

    private fun formatPackageLabel(pkg: String): String {
        val last = pkg.substringAfterLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
        return last.split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { part -> part.replaceFirstChar { it.uppercaseChar() } }
            .ifBlank { pkg }
    }

    companion object {
        private val PACKAGE_REGEX = Regex("^[a-zA-Z0-9._]+$")
        private val SAFE_SIZE_REGEX = Regex("^\\d{3,4}x\\d{3,4}$")
    }
}
