package com.example.core.link.transports

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.NotificationManager
import android.app.UiModeManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.util.Base64
import java.io.ByteArrayOutputStream
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.telephony.TelephonyManager
import android.util.DisplayMetrics
import android.view.KeyEvent
import android.view.WindowManager
import androidx.core.content.ContextCompat
import com.example.core.adb.ShizukuBridge
import com.example.core.link.AppAudioState
import com.example.core.link.AudioOutputRoute
import com.example.core.link.DarkModeState
import com.example.core.link.DisplayControlState
import com.example.core.link.DndMode
import com.example.core.link.ForcedOrientation
import com.example.core.link.ManagedAppInfo
import com.example.core.link.MediaSessionInfo
import com.example.core.link.PowerSystemState
import com.example.core.link.QuickTogglesState
import com.example.core.link.RingerMode
import com.example.core.link.RunningServiceInfo
import com.example.core.link.SoundMediaState
import com.example.core.link.ThermalThrottleStatus
import com.example.core.link.VolumeStreamState
import com.example.core.link.VolumeStreamType
import java.net.Inet4Address
import java.net.NetworkInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

/**
 * Executes incoming DockLink remote-control RPC operations locally on the target Android device
 * received over Nearby Connections, Tailscale TCP, Wi-Fi + mDNS, Bluetooth RFCOMM, or Wear Data Layer.
 *
 * Uses standard Android APIs first and automatically elevates through Shizuku when granted.
 */
class LocalDeviceLinkAgent(
    context: Context,
    val securityPolicy: LinkSecurityPolicy = LinkSecurityPolicy(context),
    injectedShizukuBridge: ShizukuBridge? = null,
    private val localShellChecker: () -> Boolean = { false },
    private val localShellExecutor: suspend (String) -> Result<String> = {
        Result.failure(IllegalStateException("Local ADB not connected"))
    }
) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val notificationManager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val batteryManager = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private val uiModeManager = appContext.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    private val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    private val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val bluetoothManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val telephonyManager = appContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val ownsShizukuBridge: Boolean = injectedShizukuBridge == null
    private val shizukuBridge: ShizukuBridge = injectedShizukuBridge ?: ShizukuBridge(appContext)

    @Volatile private var wearCursorX: Int = (appContext.resources.displayMetrics.widthPixels / 2).coerceAtLeast(100)
    @Volatile private var wearCursorY: Int = (appContext.resources.displayMetrics.heightPixels / 2).coerceAtLeast(100)

    @Volatile
    private var torchEnabled: Boolean = false

    @Volatile
    var isClipboardAllowed: () -> Boolean = { true }

    @Volatile
    private var torchCallbackRegistered: Boolean = false

    private val _localStateRevision = MutableStateFlow(0L)
    val localStateRevision: StateFlow<Long> = _localStateRevision.asStateFlow()

    @Volatile
    private var observersRegistered: Boolean = false

    private val mainHandler = Handler(Looper.getMainLooper())

    private val settingsObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            bumpLocalStateRevision()
        }
    }

    private val systemStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            bumpLocalStateRevision()
        }
    }

    private fun bumpLocalStateRevision() {
        _localStateRevision.value = _localStateRevision.value + 1L
    }

    private fun hasPrivilegedShell(): Boolean =
        shizukuBridge.status.value.isReady || localShellChecker()

    private suspend fun runPrivilegedShell(cmd: String): Result<String> {
        if (shizukuBridge.status.value.isReady) {
            return shizukuBridge.runShell(cmd)
        }
        if (localShellChecker()) {
            return localShellExecutor(cmd)
        }
        return Result.failure(IllegalStateException("Requires Local ADB or Wireless ADB permission on this device"))
    }

    fun canModifySystemSettings(): Boolean =
        runCatching { Settings.System.canWrite(appContext) }.getOrDefault(false) || hasPrivilegedShell()

    fun openWriteSettingsPermission(): Boolean {
        return runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${appContext.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (torchEnabled != enabled) {
                torchEnabled = enabled
                bumpLocalStateRevision()
            } else {
                torchEnabled = enabled
            }
        }
    }

    private fun ensureTorchCallback() {
        if (torchCallbackRegistered) return
        val cm = cameraManager ?: return
        runCatching {
            cm.registerTorchCallback(torchCallback, mainHandler)
            torchCallbackRegistered = true
        }
    }

    fun ensureStateObserversRegistered() {
        ensureTorchCallback()
        if (observersRegistered) return
        observersRegistered = true
        val cr = appContext.contentResolver
        val watchedUris = listOf(
            Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS),
            Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS_MODE),
            Settings.System.getUriFor(Settings.System.SCREEN_OFF_TIMEOUT),
            Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION),
            Settings.System.getUriFor(Settings.System.USER_ROTATION),
            Settings.Global.getUriFor("wifi_on"),
            Settings.Global.getUriFor("bluetooth_on"),
            Settings.Global.getUriFor("mobile_data"),
            Settings.Global.getUriFor("mode_ringer"),
            Settings.Global.getUriFor("zen_mode"),
            Settings.Global.getUriFor(Settings.Global.STAY_ON_WHILE_PLUGGED_IN),
            Settings.Global.getUriFor("low_power"),
            Settings.Secure.getUriFor("night_display_activated"),
            Settings.Secure.getUriFor("reduce_bright_colors_activated"),
            Settings.Secure.getUriFor("reduce_bright_colors_level"),
            Settings.Secure.getUriFor("doze_always_on")
        )
        watchedUris.forEach { uri ->
            if (uri != null) {
                runCatching { cr.registerContentObserver(uri, false, settingsObserver) }
            }
        }
        val filter = IntentFilter().apply {
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_CONFIGURATION_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                systemStateReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
    }

    val localPeerId: String by lazy {
        val prefs = appContext.getSharedPreferences("docklink_identity", Context.MODE_PRIVATE)
        prefs.getString("peer_uuid", null)?.takeIf { it.isNotBlank() } ?: run {
            val fresh = java.util.UUID.randomUUID().toString()
            prefs.edit().putString("peer_uuid", fresh).apply()
            fresh
        }
    }

    @Volatile
    private var findPlayer: MediaPlayer? = null

    private val pendingSettingsRunnables = mutableListOf<Runnable>()

    fun release() {
        stopFindDeviceRing()
        synchronized(pendingSettingsRunnables) {
            pendingSettingsRunnables.forEach { mainHandler.removeCallbacks(it) }
            pendingSettingsRunnables.clear()
        }
        if (observersRegistered) {
            runCatching { appContext.contentResolver.unregisterContentObserver(settingsObserver) }
            runCatching { appContext.unregisterReceiver(systemStateReceiver) }
            observersRegistered = false
        }
        if (torchCallbackRegistered) {
            runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
            torchCallbackRegistered = false
        }
        if (ownsShizukuBridge) {
            runCatching { shizukuBridge.release() }
        }
    }

    suspend fun handleRequest(req: LinkRpcRequest): LinkRpcResponse = withContext(Dispatchers.IO) {
        runCatching {
            val args = req.args
            if (req.op in LinkSecurityPolicy.DESTRUCTIVE_RPC_OPS && !securityPolicy.allowDestructiveRemoteCommands) {
                error("Destructive remote command '${req.op}' is disabled on this device. Enable it in DockLink Settings > Security.")
            }
            val data = when (req.op) {
                "ping" -> JSONObject()
                    .put("device", "${Build.MANUFACTURER} ${Build.MODEL}".trim())
                    .put("model", "${Build.MANUFACTURER} ${Build.MODEL}".trim())
                    .put("peerId", localPeerId)
                    .put("sdk", Build.VERSION.SDK_INT)
                    .put("privilegedShell", hasPrivilegedShell())

                "fetch_sound_media" -> LinkRpcCodec.encodeSoundMedia(readSoundMediaState())
                    .put("privilegedShell", hasPrivilegedShell())
                    .put("sdk", Build.VERSION.SDK_INT)
                "set_volume" -> {
                    val streamId = args.optInt("streamId", 3)
                    val value = args.optInt("value", 0)
                    applyVolume(streamId, value)
                    JSONObject().put("status", "ok")
                }
                "set_ringer" -> {
                    val modeVal = args.optInt("mode", RingerMode.NORMAL.value)
                    applyRingerMode(RingerMode.fromInt(modeVal))
                    JSONObject().put("status", "ok")
                }
                "set_dnd" -> {
                    val zen = args.optInt("zen", DndMode.OFF.zenValue)
                    applyDndMode(DndMode.fromZenInt(zen))
                    JSONObject().put("status", "ok")
                }
                "media_action" -> {
                    val action = args.optString("action")
                    dispatchMediaAction(action)
                    JSONObject().put("status", "ok")
                }
                "seek_media" -> {
                    val deltaMs = args.optLong("deltaMs", 0L)
                    seekMedia(deltaMs)
                    JSONObject().put("status", "ok")
                }
                "toggle_shuffle" -> {
                    sendMusicCommand(args.optString("pkg"), "togglesf")
                    JSONObject().put("status", "ok")
                }
                "cycle_repeat" -> {
                    sendMusicCommand(args.optString("pkg"), "togglerepeat")
                    JSONObject().put("status", "ok")
                }
                "select_media_app" -> {
                    val pkg = args.optString("pkg")
                    launchPackage(pkg)
                    dispatchMediaAction("play")
                    JSONObject().put("status", "ok")
                }
                "open_audio_switcher" -> {
                    openAudioSwitcher()
                    JSONObject().put("status", "ok")
                }
                "set_audio_output" -> {
                    val outMsg = setAudioOutput(args.optString("type"))
                    JSONObject().put("status", "ok").put("output", outMsg)
                }
                "find_device_pulse" -> {
                    startFindDeviceRing(
                        notifMax = args.optInt("notifMax", 15),
                        mediaMax = args.optInt("mediaMax", 15)
                    )
                    JSONObject().put("status", "ringing")
                }
                "stop_find_device" -> {
                    stopFindDeviceRing()
                    JSONObject().put("status", "stopped")
                }
                "set_app_volume" -> {
                    val pkg = validatedPackage(args.optString("pkg"))
                    val volPct = args.optInt("vol", 100).coerceIn(0, 100)
                    val muted = args.optBoolean("muted", volPct == 0)
                    val (appliedVol, msg) = applyPerAppVolume(pkg, volPct, muted)
                    JSONObject()
                        .put("status", "ok")
                        .put("appliedVol", appliedVol)
                        .put("output", msg)
                }

                "fetch_display" -> LinkRpcCodec.encodeDisplay(readDisplayState())
                    .put("privilegedShell", hasPrivilegedShell())
                    .put("sdk", Build.VERSION.SDK_INT)
                "set_brightness" -> {
                    val v = args.optInt("value", 128).coerceIn(1, 255)
                    putSystemSetting("screen_brightness_mode", "0")
                    putSystemSetting("screen_brightness", v.toString())
                    JSONObject().put("status", "ok")
                }
                "set_auto_brightness" -> {
                    val en = args.optBoolean("enabled", false)
                    putSystemSetting("screen_brightness_mode", if (en) "1" else "0")
                    JSONObject().put("status", "ok")
                }
                "set_screen_timeout" -> {
                    val ms = args.optLong("timeoutMs", 60_000L).coerceIn(15_000L, 1_800_000L)
                    putSystemSetting("screen_off_timeout", ms.toString())
                    JSONObject().put("status", "ok")
                }
                "set_auto_rotation" -> {
                    val en = args.optBoolean("enabled", true)
                    putSystemSetting("accelerometer_rotation", if (en) "1" else "0")
                    JSONObject().put("status", "ok")
                }
                "set_forced_orientation" -> {
                    val rot = args.optInt("rotation", 0).coerceIn(0, 3)
                    putSystemSetting("accelerometer_rotation", "0")
                    putSystemSetting("user_rotation", rot.toString())
                    JSONObject().put("status", "ok")
                }
                "set_dark_mode" -> {
                    val modeArg = args.optString("mode", "auto")
                    applyDarkMode(modeArg)
                    JSONObject().put("status", "ok")
                }
                "set_night_light" -> {
                    val en = args.optBoolean("enabled", false)
                    execPrivileged("settings put secure night_display_activated ${if (en) 1 else 0}")
                    JSONObject().put("status", "ok")
                }
                "set_resolution" -> {
                    val res = args.optString("resolution").trim()
                    val cmd = if (res.isBlank()) "wm size reset" else {
                        require(SAFE_SIZE_REGEX.matches(res)) { "Invalid resolution" }
                        "wm size $res"
                    }
                    execPrivileged(cmd)
                    JSONObject().put("status", "ok")
                }
                "set_density" -> {
                    val dpi = args.optInt("dpi", 0)
                    val cmd = if (dpi <= 0) "wm density reset" else "wm density ${dpi.coerceIn(120, 720)}"
                    execPrivileged(cmd)
                    JSONObject().put("status", "ok")
                }
                "set_refresh_rate" -> {
                    val hz = args.optInt("hz", 0)
                    val cmd = if (hz <= 0) {
                        "settings delete system min_refresh_rate 2>/dev/null; settings delete system peak_refresh_rate 2>/dev/null; true"
                    } else {
                        val s = hz.coerceIn(24, 240)
                        "settings put system peak_refresh_rate $s.0 && settings put system min_refresh_rate $s.0"
                    }
                    execPrivileged(cmd)
                    JSONObject().put("status", "ok")
                }
                "set_screen_awake" -> {
                    val wake = args.optBoolean("wake", true)
                    execPrivileged("input keyevent ${if (wake) 224 else 223}")
                    JSONObject().put("status", "ok")
                }
                "set_keep_screen_awake" -> {
                    val en = args.optBoolean("enabled", false)
                    execPrivileged("svc power stayon ${if (en) "true" else "false"} 2>/dev/null || settings put global stay_on_while_plugged_in ${if (en) 7 else 0}")
                    JSONObject().put("status", "ok")
                }
                "set_extra_dim" -> {
                    val en = args.optBoolean("enabled", false)
                    val lvl = if (args.has("intensity")) args.optInt("intensity", 50).coerceIn(0, 100) else null
                    val cmd = buildString {
                        append("settings put secure reduce_bright_colors_activated ${if (en) 1 else 0}")
                        if (lvl != null) append(" && settings put secure reduce_bright_colors_level $lvl")
                    }
                    execPrivileged(cmd)
                    JSONObject().put("status", "ok")
                }
                "set_aod" -> {
                    val en = args.optBoolean("enabled", false)
                    execPrivileged("settings put secure doze_always_on ${if (en) 1 else 0}")
                    JSONObject().put("status", "ok")
                }

                "fetch_power_system" -> LinkRpcCodec.encodePowerSystem(readPowerSystemState())
                    .put("privilegedShell", hasPrivilegedShell())
                    .put("sdk", Build.VERSION.SDK_INT)
                "set_battery_saver" -> {
                    val en = args.optBoolean("enabled", false)
                    val v = if (en) 1 else 0
                    execPrivileged("settings put global low_power $v && (cmd power set-mode $v 2>/dev/null || true)")
                    JSONObject().put("status", "ok")
                }
                "reboot" -> {
                    val mode = args.optString("mode", "")
                    val cmd = when (mode) {
                        "recovery" -> "svc power reboot recovery || reboot recovery"
                        "bootloader" -> "svc power reboot bootloader || reboot bootloader"
                        else -> "svc power reboot || reboot"
                    }
                    execPrivileged(cmd)
                    JSONObject().put("status", "ok")
                }
                "shutdown" -> {
                    execPrivileged("svc power shutdown || reboot -p")
                    JSONObject().put("status", "ok")
                }
                "fetch_managed_apps" -> {
                    val includeSys = args.optBoolean("includeSystem", false)
                    JSONObject().put("apps", LinkRpcCodec.encodeManagedApps(listInstalledApps(includeSys)))
                }
                "launch_app" -> {
                    launchPackage(args.optString("pkg"))
                    JSONObject().put("status", "ok")
                }
                "force_stop" -> {
                    val pkg = validatedPackage(args.optString("pkg"))
                    execPrivileged("am force-stop $pkg")
                    JSONObject().put("status", "ok")
                }
                "clear_data" -> {
                    val pkg = validatedPackage(args.optString("pkg"))
                    execPrivileged("pm clear $pkg")
                    JSONObject().put("status", "ok")
                }
                "set_app_enabled" -> {
                    val pkg = validatedPackage(args.optString("pkg"))
                    val en = args.optBoolean("enabled", true)
                    val cmd = if (en) "pm enable $pkg" else "pm disable-user --user 0 $pkg"
                    execPrivileged(cmd)
                    JSONObject().put("status", "ok")
                }
                "uninstall_app" -> {
                    val pkg = validatedPackage(args.optString("pkg"))
                    val out = execPrivileged("pm uninstall --user 0 $pkg")
                    JSONObject().put("output", out)
                }
                "fetch_running_services" -> {
                    JSONObject().put("services", LinkRpcCodec.encodeRunningServices(readRunningServices()))
                }

                "fetch_quick_toggles" -> {
                    LinkRpcCodec.encodeQuickToggles(readQuickTogglesState())
                        .put("privilegedShell", hasPrivilegedShell())
                        .put("sdk", Build.VERSION.SDK_INT)
                }
                "set_quick_toggle" -> {
                    val key = args.optString("key")
                    val enabled = args.optBoolean("enabled", false)
                    val msg = applyQuickToggle(key, enabled)
                    val updated = readQuickTogglesState()
                    LinkRpcCodec.encodeQuickToggles(updated)
                        .put("output", msg)
                        .put("privilegedShell", hasPrivilegedShell())
                        .put("sdk", Build.VERSION.SDK_INT)
                }

                "get_clipboard" -> {
                    if (!isClipboardAllowed()) {
                        throw SecurityException("Clipboard permission is disabled for this device in Devices")
                    }
                    val text = readLocalClipboardText()
                    val blockedHint = text.isBlank() && !hasPrivilegedShell() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                    JSONObject()
                        .put("text", text)
                        .put("blockedHint", blockedHint)
                }

                "set_clipboard" -> {
                    if (!isClipboardAllowed()) {
                        throw SecurityException("Clipboard permission is disabled for this device in Devices")
                    }
                    val text = args.optString("text", "")
                    writeLocalClipboardText(text)
                    JSONObject().put("status", "ok").put("length", text.length)
                }

                "open_url" -> {
                    val safeUrl = sanitizeWebUrl(args.optString("url", ""))
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(intent)
                    JSONObject().put("status", "ok").put("url", safeUrl)
                }

                "take_screenshot" -> triggerLocalScreenshot()

                "lock_screen" -> {
                    triggerLocalLockScreen()
                    JSONObject().put("status", "ok").put("output", "Screen locked")
                }

                "wear_pointer_delta" -> {
                    val dx = args.optInt("dx", 0)
                    val dy = args.optInt("dy", 0)
                    val wheel = args.optInt("wheel", 0)
                    val dm = appContext.resources.displayMetrics
                    val w = dm.widthPixels.coerceAtLeast(320)
                    val h = dm.heightPixels.coerceAtLeast(320)
                    val prevX = wearCursorX
                    val prevY = wearCursorY
                    wearCursorX = (wearCursorX + dx * 4).coerceIn(0, w - 1)
                    wearCursorY = (wearCursorY + dy * 4).coerceIn(0, h - 1)
                    if (wheel != 0) {
                        val scrollDy = (wheel * 160).coerceIn(-480, 480)
                        shizukuBridge.injectSwipe(wearCursorX, wearCursorY, wearCursorX, (wearCursorY + scrollDy).coerceIn(0, h - 1), 90)
                    } else if (dx != 0 || dy != 0) {
                        shizukuBridge.injectSwipe(prevX, prevY, wearCursorX, wearCursorY, 40)
                    }
                    JSONObject().put("x", wearCursorX).put("y", wearCursorY).put("status", "ok")
                }

                "wear_mouse_click" -> {
                    val rawButton: Any? = args.opt("button")
                    val button = when {
                        rawButton is Number -> rawButton.toInt()
                        rawButton is String -> when (rawButton.trim().lowercase()) {
                            "right", "2" -> 2
                            "middle", "3" -> 3
                            else -> 1
                        }
                        else -> 1
                    }
                    when (button) {
                        1 -> shizukuBridge.injectTap(wearCursorX, wearCursorY)
                        2 -> shizukuBridge.injectKeyEvent(KeyEvent.KEYCODE_BACK)
                        else -> shizukuBridge.injectKeyEvent(KeyEvent.KEYCODE_HOME)
                    }
                    JSONObject().put("status", "ok")
                }

                "wear_key_event" -> {
                    val keyCode = args.optInt("keyCode", 0)
                    require(keyCode > 0) { "Invalid keyCode" }
                    shizukuBridge.injectKeyEvent(keyCode)
                    JSONObject().put("status", "ok")
                }

                "wake_pc" -> {
                    val mac = args.optString("mac").trim()
                    val broadcastIp = args.optString("broadcast", "255.255.255.255").trim().ifBlank { "255.255.255.255" }
                    val port = args.optInt("port", 9).coerceIn(1, 65535)
                    require(mac.isNotBlank()) { "PC MAC address is required" }
                    val result = com.example.core.integrations.WakeOnLanClient.sendMagicPacket(
                        macAddress = mac,
                        broadcastIp = broadcastIp,
                        port = port
                    ).getOrThrow()
                    JSONObject().put("output", "Magic packet sent to $result")
                }

                else -> error("Unsupported Link op: ${req.op}")
            }
            LinkRpcResponse(id = req.id, ok = true, data = data)
        }.getOrElse { err ->
            LinkRpcResponse(id = req.id, ok = false, error = err.message ?: "Command failed")
        }
    }

    // --- Sound & Media Implementation ---

    private suspend fun readSoundMediaState(): SoundMediaState {
        val am = audioManager
        val volumes = VolumeStreamType.entries.associateWith { stream ->
            val cur = runCatching { am?.getStreamVolume(stream.streamId) ?: 0 }.getOrDefault(0)
            val max = runCatching { am?.getStreamMaxVolume(stream.streamId) ?: 15 }.getOrDefault(15).coerceAtLeast(1)
            val min = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { am?.getStreamMinVolume(stream.streamId) ?: 0 }.getOrDefault(0)
            } else 0
            VolumeStreamState(type = stream, current = cur.coerceIn(min, max), min = min, max = max)
        }

        val ringer = when (am?.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> RingerMode.SILENT
            AudioManager.RINGER_MODE_VIBRATE -> RingerMode.VIBRATE
            else -> RingerMode.NORMAL
        }

        val zen = when (notificationManager?.currentInterruptionFilter) {
            NotificationManager.INTERRUPTION_FILTER_PRIORITY -> DndMode.PRIORITY
            NotificationManager.INTERRUPTION_FILTER_NONE -> DndMode.SILENCE
            NotificationManager.INTERRUPTION_FILTER_ALARMS -> DndMode.ALARMS
            else -> DndMode.OFF
        }

        val isPlaying = am?.isMusicActive == true
        val privileged = hasPrivilegedShell()
        val shizukuMediaDump = if (privileged) {
            runPrivilegedShell("dumpsys media_session 2>/dev/null | head -n 140").getOrNull().orEmpty()
        } else ""

        val discoveredSessionApps = linkedMapOf<String, String>()
        val pm = appContext.packageManager
        val pkgRegex = Regex("package=([a-zA-Z0-9._]+)")
        pkgRegex.findAll(shizukuMediaDump).forEach { m ->
            val pkg = m.groupValues[1]
            if (PACKAGE_REGEX.matches(pkg) && pkg != "android") {
                val appLabel = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg.substringAfterLast('.'))
                discoveredSessionApps[pkg] = appLabel.ifBlank { pkg.substringAfterLast('.') }
            }
        }
        val mediaApps = (discoveredSessionApps.entries.map { it.key to it.value } + findMediaLauncherApps())
            .distinctBy { it.first }

        val mediaInfo = if (privileged && shizukuMediaDump.isNotBlank()) {
            val blocks = shizukuMediaDump.split(Regex("(?=\\s+package=)")).filter { it.contains("package=") }
            val activeBlock = blocks.firstOrNull { it.contains("state=3") && it.contains("active=true") }
                ?: blocks.firstOrNull { it.contains("active=true") }
                ?: blocks.firstOrNull { it.contains("description=") }
                ?: blocks.firstOrNull()
                ?: shizukuMediaDump
            val parsedPkg = pkgRegex.find(activeBlock)?.groupValues?.getOrNull(1).orEmpty()
            val descRaw = Regex("description=([^\\n]+)").find(activeBlock)?.groupValues?.getOrNull(1).orEmpty()
            val parts = descRaw.split(", ").map { it.trim() }.filter { it.isNotEmpty() && !it.equals("null", true) }
            val artUri = Regex("(?:ALBUM_ART_URI|ART_URI|DISPLAY_ICON_URI)=([^,\\s}\\n]+)")
                .find(activeBlock)?.groupValues?.getOrNull(1)
                ?.takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
            val sessionPlaying = activeBlock.contains("state=3") || activeBlock.contains("state=PLAYING") || isPlaying
            val posMs = Regex("position=(-?\\d+)").find(activeBlock)?.groupValues?.getOrNull(1)?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            val durMs = (Regex("DURATION=(\\d+)").find(activeBlock)?.groupValues?.getOrNull(1)?.toLongOrNull()
                ?: Regex("duration=(\\d+)").find(activeBlock)?.groupValues?.getOrNull(1)?.toLongOrNull()
                ?: 0L).coerceAtLeast(if (posMs > 0L) posMs else 0L)
            val appLbl = discoveredSessionApps[parsedPkg]
                ?: parsedPkg.takeIf { it.isNotBlank() }?.substringAfterLast('.')
                ?: if (sessionPlaying) "Local Audio" else ""
            val title = parts.getOrNull(0).orEmpty().ifBlank { if (sessionPlaying) "Audio Playback Active" else "" }
            MediaSessionInfo(
                packageName = parsedPkg,
                appLabel = appLbl,
                title = title,
                artist = parts.getOrNull(1).orEmpty(),
                album = parts.getOrNull(2).orEmpty(),
                artworkUri = artUri,
                isPlaying = sessionPlaying,
                positionMs = posMs,
                durationMs = durMs,
                playbackSpeed = if (sessionPlaying) 1f else 0f,
                capturedAtElapsedMs = if (sessionPlaying && (durMs > 0L || posMs > 0L)) SystemClock.elapsedRealtime() else 0L
            )
        } else if (isPlaying) {
            MediaSessionInfo(
                packageName = "",
                appLabel = "Local Audio",
                title = "Media Playing",
                artist = "Enable Local ADB for full track & seek metadata",
                isPlaying = true,
                positionMs = 0L,
                durationMs = 0L,
                playbackSpeed = 0f,
                capturedAtElapsedMs = 0L
            )
        } else {
            MediaSessionInfo()
        }

        val appVolumes = if (privileged) {
            readLocalAppVolumes(shizukuMediaDump, mediaInfo.packageName, mediaInfo.isPlaying)
        } else {
            emptyList()
        }

        val outputs = buildAudioOutputRoutes()
        return SoundMediaState(
            volumes = volumes,
            ringerMode = ringer,
            dndMode = zen,
            activeMedia = mediaInfo,
            availableMediaApps = mediaApps,
            audioOutputs = outputs,
            audioOutputSwitchingSupported = outputs.size > 1 || privileged,
            appVolumes = appVolumes,
            perAppVolumeSupported = privileged
        )
    }

    private suspend fun readLocalAppVolumes(
        mediaDump: String,
        activePkg: String,
        isMediaPlaying: Boolean
    ): List<AppAudioState> {
        val pm = appContext.packageManager
        val discoveredPkgs = linkedSetOf<String>()
        if (activePkg.isNotBlank() && PACKAGE_REGEX.matches(activePkg)) {
            discoveredPkgs.add(activePkg)
        }
        Regex("package=([a-zA-Z0-9._]+)").findAll(mediaDump).forEach { m ->
            val p = m.groupValues[1]
            if (PACKAGE_REGEX.matches(p) && p != "android") discoveredPkgs.add(p)
        }
        val audioPlaybackDump = runPrivilegedShell(
            "dumpsys audio 2>/dev/null | grep -E 'package:|AudioPlaybackConfiguration' | head -n 40"
        ).getOrNull().orEmpty()
        Regex("package:([a-zA-Z0-9._]+)").findAll(audioPlaybackDump).forEach { m ->
            val p = m.groupValues[1]
            if (PACKAGE_REGEX.matches(p) && p != "android" && p != "com.android.systemui") discoveredPkgs.add(p)
        }
        if (discoveredPkgs.isEmpty()) {
            findMediaLauncherApps().take(4).forEach { discoveredPkgs.add(it.first) }
        }
        val targets = discoveredPkgs.take(8)
        if (targets.isEmpty()) return emptyList()
        val appOpsOut = runPrivilegedShell(
            targets.joinToString("; ") { pkg ->
                "echo \"$pkg=$(appops get $pkg PLAY_AUDIO 2>/dev/null | tr '\\n' ' ')\""
            }
        ).getOrNull().orEmpty()
        val opLines = appOpsOut.lineSequence().associate { line ->
            line.substringBefore('=') to line.substringAfter('=', "")
        }
        return targets.map { pkg ->
            val label = runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg.substringAfterLast('.'))
            val opVal = opLines[pkg].orEmpty().lowercase()
            val muted = opVal.contains("ignore") || opVal.contains("deny")
            AppAudioState(
                packageName = pkg,
                label = label.ifBlank { pkg.substringAfterLast('.') },
                volumePercent = if (muted) 0 else 100,
                isMuted = muted,
                isPlaying = isMediaPlaying && pkg == activePkg,
                supportsFineVolume = false
            )
        }
    }

    private suspend fun applyPerAppVolume(pkg: String, volumePercent: Int, muted: Boolean): Pair<Int, String> {
        val safeVol = volumePercent.coerceIn(0, 100)
        if (!hasPrivilegedShell()) {
            error("Per-app audio control requires Local ADB or Wireless ADB")
        }
        val fineRes = if (!muted && safeVol in 1..99) {
            runPrivilegedShell("cmd audio set-app-volume $pkg $safeVol 2>&1")
        } else null
        val fineOut = fineRes?.getOrNull().orEmpty()
        val fineWorked = fineRes?.isSuccess == true &&
            !fineOut.contains("unknown", ignoreCase = true) &&
            !fineOut.contains("error", ignoreCase = true) &&
            !fineOut.contains("exception", ignoreCase = true) &&
            !fineOut.contains("no shell", ignoreCase = true) &&
            !fineOut.contains("invalid", ignoreCase = true)

        if (fineWorked) {
            runPrivilegedShell("appops set $pkg PLAY_AUDIO allow")
            return safeVol to "$pkg volume → $safeVol%"
        }

        val shouldMute = muted || safeVol == 0
        val mode = if (shouldMute) "ignore" else "allow"
        runPrivilegedShell("appops set $pkg PLAY_AUDIO $mode").getOrThrow()
        val applied = if (shouldMute) 0 else 100
        return if (!muted && safeVol in 1..99) {
            applied to "Android restricts fine per-app gain on this device — kept ${if (shouldMute) "muted" else "100% (unmuted)"}"
        } else {
            applied to "${pkg.substringAfterLast('.')} ${if (shouldMute) "muted" else "unmuted"}"
        }
    }

    @Suppress("DEPRECATION")
    private fun buildAudioOutputRoutes(): List<AudioOutputRoute> {
        val am = audioManager ?: return emptyList()
        val routes = linkedMapOf<String, AudioOutputRoute>()
        val commType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { am.communicationDevice?.type }.getOrNull()
        } else null

        val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        var hasBt = false
        var hasWired = false
        var hasUsb = false
        devices.forEach { d ->
            when (d.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER -> hasBt = true
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> hasWired = true
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_HEADSET -> hasUsb = true
            }
        }
        val activeType = when {
            commType == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "SPEAKER"
            commType == AudioDeviceInfo.TYPE_USB_HEADSET || commType == AudioDeviceInfo.TYPE_USB_DEVICE -> "USB"
            commType == AudioDeviceInfo.TYPE_WIRED_HEADSET || commType == AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "WIRED"
            commType == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                commType == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                commType == AudioDeviceInfo.TYPE_BLE_HEADSET -> "BLUETOOTH"
            hasBt && runCatching { am.isBluetoothA2dpOn || am.isBluetoothScoOn }.getOrDefault(true) -> "BLUETOOTH"
            hasUsb -> "USB"
            hasWired -> "WIRED"
            else -> "SPEAKER"
        }
        routes["speaker"] = AudioOutputRoute(
            id = "speaker",
            label = "Device Speaker",
            type = "SPEAKER",
            isActive = activeType == "SPEAKER"
        )
        if (hasBt) {
            routes["bluetooth"] = AudioOutputRoute(
                id = "bluetooth",
                label = "Bluetooth Audio",
                type = "BLUETOOTH",
                isActive = activeType == "BLUETOOTH"
            )
        }
        if (hasWired) {
            routes["wired"] = AudioOutputRoute("wired", "Wired Headphones", "WIRED", activeType == "WIRED")
        }
        if (hasUsb) {
            routes["usb"] = AudioOutputRoute("usb", "USB Audio", "USB", activeType == "USB")
        }
        return routes.values.toList()
    }

    private suspend fun applyVolume(streamId: Int, value: Int) {
        val am = audioManager
        if (am != null) {
            val max = am.getStreamMaxVolume(streamId).coerceAtLeast(1)
            val safe = value.coerceIn(0, max)
            val ok = runCatching {
                am.setStreamVolume(streamId, safe, 0)
                am.getStreamVolume(streamId) == safe
            }.getOrDefault(false)
            if (ok) return
        }
        if (hasPrivilegedShell()) {
            runPrivilegedShell("cmd media_session volume --stream $streamId --set $value").getOrThrow()
        } else {
            error("Unable to change volume stream on this device")
        }
    }

    private suspend fun applyRingerMode(mode: RingerMode) {
        val am = audioManager
        val target = when (mode) {
            RingerMode.SILENT -> AudioManager.RINGER_MODE_SILENT
            RingerMode.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
            RingerMode.NORMAL -> AudioManager.RINGER_MODE_NORMAL
        }
        val dndGranted = notificationManager?.isNotificationPolicyAccessGranted == true
        // Android 7+ allows VIBRATE/NORMAL directly; SILENT requires Notification Policy access.
        if (am != null && (dndGranted || mode != RingerMode.SILENT)) {
            val ok = runCatching { am.ringerMode = target; true }.getOrDefault(false)
            if (ok) return
        }
        if (hasPrivilegedShell()) {
            execPrivileged("cmd audio set-ringer-mode ${mode.cmdArg} 2>/dev/null || settings put global mode_ringer ${mode.value}")
        } else if (mode == RingerMode.SILENT && !dndGranted) {
            openSettingsIntentDelayed(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            error("Silent mode requires Do Not Disturb access on Android 7+ (or ADB)")
        } else {
            runCatching { am?.ringerMode = target }
        }
    }

    private suspend fun applyDndMode(mode: DndMode) {
        val nm = notificationManager
        if (nm != null && nm.isNotificationPolicyAccessGranted) {
            val filter = when (mode) {
                DndMode.OFF -> NotificationManager.INTERRUPTION_FILTER_ALL
                DndMode.PRIORITY -> NotificationManager.INTERRUPTION_FILTER_PRIORITY
                DndMode.ALARMS -> NotificationManager.INTERRUPTION_FILTER_ALARMS
                DndMode.SILENCE -> NotificationManager.INTERRUPTION_FILTER_NONE
            }
            if (runCatching { nm.setInterruptionFilter(filter); true }.getOrDefault(false)) return
        }
        execPrivileged("cmd notification set_dnd ${mode.cmdArg} 2>/dev/null || settings put global zen_mode ${mode.zenValue}")
    }

    private suspend fun dispatchMediaAction(action: String) {
        val keyCode = when (action) {
            "play_pause" -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "previous" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
            "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            "stop" -> KeyEvent.KEYCODE_MEDIA_STOP
            "fast_forward" -> KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
            "rewind" -> KeyEvent.KEYCODE_MEDIA_REWIND
            else -> return
        }
        val am = audioManager
        if (am != null) {
            val now = SystemClock.uptimeMillis()
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
            return
        }
        execPrivileged("input keyevent $keyCode")
    }

    private suspend fun seekMedia(deltaMs: Long) {
        if (kotlin.math.abs(deltaMs) < 1_000L) return
        val steps = (kotlin.math.abs(deltaMs) / 10_000L).toInt().coerceIn(1, 6)
        val act = if (deltaMs >= 0L) "fast_forward" else "rewind"
        repeat(steps) { dispatchMediaAction(act) }
    }

    private fun sendMusicCommand(pkg: String, command: String) {
        val intent = Intent("com.android.music.musicservicecommand").apply {
            putExtra("command", command)
            if (pkg.isNotBlank() && PACKAGE_REGEX.matches(pkg)) setPackage(pkg)
        }
        runCatching { appContext.sendBroadcast(intent) }
    }

    private fun openAudioSwitcher() {
        val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val intent = Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(intent)
                true
            }.getOrDefault(false)
        } else {
            false
        }
        if (!started) {
            val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Intent(Settings.Panel.ACTION_VOLUME)
            } else {
                Intent(Settings.ACTION_SOUND_SETTINGS)
            }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { appContext.startActivity(fallback) }
        }
    }

    private suspend fun setAudioOutput(type: String): String {
        val am = audioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && am != null) {
            val outputs = am.availableCommunicationDevices
            val match = when (type) {
                "SPEAKER" -> outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                "BLUETOOTH" -> outputs.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                }
                "WIRED" -> outputs.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                }
                "USB" -> outputs.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_USB_DEVICE
                }
                else -> null
            }
            if (match != null && runCatching { am.setCommunicationDevice(match) }.getOrDefault(false)) {
                return "Audio output -> ${type.lowercase().replaceFirstChar { it.uppercaseChar() }}"
            }
        }
        if (hasPrivilegedShell()) {
            val forceCmd = when (type) {
                "SPEAKER" -> "cmd audio set-force-use 1 1"
                else -> "cmd audio set-force-use 1 0"
            }
            runPrivilegedShell(forceCmd)
            return "Updated audio output -> $type"
        }
        openAudioSwitcher()
        return "Opened system Audio Output Switcher"
    }

    @SuppressLint("MissingPermission")
    private fun startFindDeviceRing(notifMax: Int, mediaMax: Int) {
        stopFindDeviceRing()
        runCatching {
            audioManager?.let { am ->
                val maxAlarm = am.getStreamMaxVolume(AudioManager.STREAM_ALARM).coerceAtLeast(1)
                am.setStreamVolume(AudioManager.STREAM_ALARM, maxAlarm, 0)
                am.setStreamVolume(AudioManager.STREAM_MUSIC, mediaMax.coerceIn(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)), 0)
                am.setStreamVolume(AudioManager.STREAM_NOTIFICATION, notifMax.coerceIn(1, am.getStreamMaxVolume(AudioManager.STREAM_NOTIFICATION)), 0)
            }
        }
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            if (uri != null) {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    setDataSource(appContext, uri)
                    isLooping = true
                    prepare()
                    start()
                }
                findPlayer = mp
            }
        }
        runCatching {
            val timings = longArrayOf(0, 450, 200, 450)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(timings, -1))
            } else {
                @Suppress("DEPRECATION")
                val v = appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createWaveform(timings, -1))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(500)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun stopFindDeviceRing() {
        runCatching {
            findPlayer?.stop()
            findPlayer?.release()
        }
        findPlayer = null
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.cancel()
            } else {
                @Suppress("DEPRECATION")
                (appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.cancel()
            }
        }
    }

    // --- Display Implementation ---

    @Suppress("DEPRECATION")
    private suspend fun readDisplayState(): DisplayControlState {
        val cr = appContext.contentResolver
        val brightness = runCatching { Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS) }.getOrDefault(128).coerceIn(0, 255)
        val autoBright = runCatching { Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE) == 1 }.getOrDefault(false)
        val timeout = runCatching { Settings.System.getLong(cr, Settings.System.SCREEN_OFF_TIMEOUT) }.getOrDefault(60_000L)
        val autoRot = runCatching { Settings.System.getInt(cr, Settings.System.ACCELEROMETER_ROTATION) == 1 }.getOrDefault(true)
        val userRot = runCatching { Settings.System.getInt(cr, Settings.System.USER_ROTATION) }.getOrDefault(0)

        val darkMode = when (uiModeManager?.nightMode) {
            UiModeManager.MODE_NIGHT_YES -> DarkModeState.YES
            UiModeManager.MODE_NIGHT_NO -> DarkModeState.NO
            else -> DarkModeState.AUTO
        }

        val metrics = DisplayMetrics()
        val display = windowManager?.defaultDisplay
        display?.getRealMetrics(metrics)
        val physRes = if (metrics.widthPixels > 0 && metrics.heightPixels > 0) "${metrics.widthPixels}x${metrics.heightPixels}" else "Unknown"
        val physDens = metrics.densityDpi

        val supportedHz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && display != null) {
            display.supportedModes.map { it.refreshRate.roundToInt() }.filter { it in 24..240 }.distinct().sorted()
        } else {
            listOf(60)
        }
        val activeHz = display?.refreshRate ?: 60f
        val isAwake = powerManager?.isInteractive ?: true

        var nightLight = false
        var extraDim = false
        var extraDimLvl = 50
        var aodSupported = false
        var aodEnabled = false
        var stayOn = false
        var physicalResOut = physRes
        var overrideResOut: String? = null
        var physicalDensOut = physDens
        var overrideDensOut: Int? = null

        if (hasPrivilegedShell()) {
            val out = runPrivilegedShell(
                "echo N=$(settings get secure night_display_activated 2>/dev/null); " +
                    "echo D=$(settings get secure reduce_bright_colors_activated 2>/dev/null); " +
                    "echo DL=$(settings get secure reduce_bright_colors_level 2>/dev/null); " +
                    "echo AOD=$(settings get secure doze_always_on 2>/dev/null); " +
                    "echo STAY=$(settings get global stay_on_while_plugged_in 2>/dev/null); " +
                    "wm size 2>/dev/null; " +
                    "wm density 2>/dev/null"
            ).getOrNull().orEmpty()
            nightLight = out.contains("N=1")
            extraDim = out.contains("D=1")
            Regex("DL=(\\d+)").find(out)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { extraDimLvl = it.coerceIn(0, 100) }
            val aodVal = Regex("AOD=(\\S+)").find(out)?.groupValues?.getOrNull(1)
            aodSupported = aodVal == "0" || aodVal == "1"
            aodEnabled = aodVal == "1"
            stayOn = (Regex("STAY=(\\d+)").find(out)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0) > 0
            Regex("Physical size:\\s*(\\d+x\\d+)").find(out)?.groupValues?.getOrNull(1)?.let { physicalResOut = it }
            Regex("Override size:\\s*(\\d+x\\d+)").find(out)?.groupValues?.getOrNull(1)?.let { overrideResOut = it }
            Regex("Physical density:\\s*(\\d+)").find(out)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { physicalDensOut = it }
            Regex("Override density:\\s*(\\d+)").find(out)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { overrideDensOut = it }
        }

        return DisplayControlState(
            brightness = brightness,
            autoBrightness = autoBright,
            screenTimeoutMs = timeout,
            autoRotation = autoRot,
            forcedOrientation = ForcedOrientation.fromInt(userRot),
            darkMode = darkMode,
            nightLightEnabled = nightLight,
            physicalResolution = physicalResOut,
            overrideResolution = overrideResOut,
            physicalDensity = physicalDensOut,
            overrideDensity = overrideDensOut,
            activeRefreshRateHz = activeHz,
            supportedRefreshRatesHz = supportedHz.ifEmpty { listOf(60) },
            isScreenAwake = isAwake,
            keepScreenAwake = stayOn,
            extraDimEnabled = extraDim,
            extraDimIntensity = extraDimLvl,
            aodSupported = aodSupported,
            aodEnabled = aodEnabled
        )
    }

    private suspend fun putSystemSetting(key: String, value: String) {
        if (Settings.System.canWrite(appContext)) {
            val wrote = runCatching { Settings.System.putString(appContext.contentResolver, key, value) }.getOrDefault(false)
            if (wrote) return
        }
        if (hasPrivilegedShell()) {
            execPrivileged("settings put system $key $value")
            return
        }
        error("Grant 'Modify system settings' (or enable Local ADB) to adjust brightness, timeout, and rotation")
    }

    private suspend fun applyDarkMode(modeArg: String) {
        execPrivileged("cmd uimode night $modeArg")
    }

    // --- Power & System Implementation ---

    private fun isLocalTvDevice(): Boolean {
        val uiMode = appContext.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val pm = appContext.packageManager
        return uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            pm.hasSystemFeature("android.software.leanback") ||
            pm.hasSystemFeature("android.hardware.type.television")
    }

    private fun readPowerSystemState(): PowerSystemState {
        val isTv = isLocalTvDevice()
        val batteryIntent = if (!isTv) {
            appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } else null
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (!isTv && level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val isCharging = !isTv && (
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL ||
                plugged > 0
            )
        val source = when {
            isTv -> "AC Power"
            status == BatteryManager.BATTERY_STATUS_FULL -> "Full"
            (plugged and BatteryManager.BATTERY_PLUGGED_AC) != 0 -> "AC Charging"
            (plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0 -> "Wireless Charging"
            (plugged and BatteryManager.BATTERY_PLUGGED_USB) != 0 -> "USB Charging"
            isCharging -> "Charging"
            else -> "Discharging"
        }
        val battTemp = if (isTv) null else {
            (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE)
                .takeIf { it > -1000 }?.let { it / 10f }
        }

        val estDuration = if (isTv) {
            "AC Power"
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && isCharging) {
            val chargeMs = batteryManager?.computeChargeTimeRemaining() ?: -1L
            if (chargeMs > 0L) "~${formatMinutes((chargeMs / 60_000L).toInt().coerceAtLeast(1))} to full"
            else if (pct >= 100) "Fully charged" else "Charging"
        } else if (pct in 0..100) {
            val mins = (pct * 6.5f).roundToInt().coerceAtLeast(5)
            "~${formatMinutes(mins)} remaining"
        } else "Unavailable"

        val saver = powerManager?.isPowerSaveMode ?: false
        val statFs = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val storTotal = statFs?.totalBytes ?: 0L
        val storUsed = statFs?.let { (it.totalBytes - it.availableBytes).coerceAtLeast(0L) } ?: 0L

        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val ramTotal = memInfo.totalMem
        val ramUsed = (memInfo.totalMem - memInfo.availMem).coerceAtLeast(0L)

        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ThermalThrottleStatus.fromLevel(powerManager?.currentThermalStatus ?: -1)
        } else {
            ThermalThrottleStatus.UNKNOWN
        }

        val cpuTemp = readLocalCpuTemp()
        val uptimeSec = SystemClock.elapsedRealtime() / 1000L

        return PowerSystemState(
            batteryPercent = pct,
            isCharging = isCharging,
            chargingSource = source,
            batteryTempC = battTemp,
            estimatedBatteryDuration = estDuration,
            batterySaverEnabled = saver,
            storageUsedBytes = storUsed,
            storageTotalBytes = storTotal,
            ramUsedBytes = ramUsed,
            ramTotalBytes = ramTotal,
            cpuTempC = cpuTemp,
            thermalStatus = thermal,
            uptimeSeconds = uptimeSec
        )
    }

    private fun readLocalCpuTemp(): Float? {
        return runCatching {
            val dir = File("/sys/class/thermal")
            val zones = dir.listFiles { f -> f.name.startsWith("thermal_zone") } ?: return@runCatching null
            for (z in zones) {
                val type = runCatching { File(z, "type").readText().trim().lowercase() }.getOrDefault("")
                if (type.contains("cpu") || type.contains("soc") || type.contains("tsens") || type.contains("ap")) {
                    val raw = runCatching { File(z, "temp").readText().trim().toFloatOrNull() }.getOrNull() ?: continue
                    val tempC = if (raw > 200f) raw / 1000f else raw
                    if (tempC in 10f..115f) return@runCatching tempC
                }
            }
            null
        }.getOrNull()
    }

    private fun listInstalledApps(includeSystem: Boolean): List<ManagedAppInfo> {
        val pm = appContext.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, 0)
        return resolved.mapNotNull { info ->
            val appInfo = info.activityInfo?.applicationInfo ?: return@mapNotNull null
            val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!includeSystem && isSys) return@mapNotNull null
            val label = info.loadLabel(pm).toString().ifBlank { appInfo.packageName }
            ManagedAppInfo(
                packageName = appInfo.packageName,
                label = label,
                isSystem = isSys,
                isDisabled = !appInfo.enabled
            )
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }

    private fun findMediaLauncherApps(): List<Pair<String, String>> {
        val pm = appContext.packageManager
        val out = linkedMapOf<String, String>()
        val musicIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)
        pm.queryIntentActivities(musicIntent, 0).forEach {
            val pkg = it.activityInfo.packageName
            out[pkg] = it.loadLabel(pm).toString().ifBlank { pkg.substringAfterLast('.') }
        }
        val knownMediaPkgs = setOf(
            "com.spotify.music",
            "com.google.android.apps.youtube.music",
            "com.google.android.youtube",
            "com.apple.android.music",
            "org.videolan.vlc",
            "com.soundcloud.android",
            "com.aspiro.tidal",
            "deezer.android.app",
            "au.com.shiftyjelly.pocketcasts",
            "com.amazon.mp3",
            "com.sec.android.app.music",
            "com.pandora.android",
            "com.plexapp.android",
            "tv.twitch.android.app",
            "com.netflix.mediaclient",
            "com.maxmpz.audioplayer",
            "com.bandcamp.android"
        )
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(launcherIntent, 0).forEach { info ->
            val pkg = info.activityInfo?.packageName ?: return@forEach
            if (pkg in knownMediaPkgs ||
                pkg.contains("music", ignoreCase = true) ||
                pkg.contains("spotify", ignoreCase = true) ||
                pkg.contains("podcast", ignoreCase = true) ||
                pkg.contains("player", ignoreCase = true) ||
                pkg.contains("radio", ignoreCase = true)
            ) {
                out.putIfAbsent(pkg, info.loadLabel(pm).toString().ifBlank { pkg.substringAfterLast('.') })
            }
        }
        return out.entries.map { it.key to it.value }.sortedBy { it.second.lowercase() }
    }

    private suspend fun readRunningServices(): List<RunningServiceInfo> {
        if (hasPrivilegedShell()) {
            val raw = runPrivilegedShell(
                "dumpsys activity services 2>/dev/null | grep -E 'ServiceRecord\\{|app=ProcessRecord\\{|isForeground=' | head -n 160"
            ).getOrNull().orEmpty()
            val out = mutableListOf<RunningServiceInfo>()
            var curPkg: String? = null
            var curSvc: String? = null
            var curProc = ""
            var curPid: Int? = null
            var curFg = false
            val svcRegex = Regex("ServiceRecord\\{[^}]+\\s+([a-zA-Z0-9._]+)/([a-zA-Z0-9._$]+)")
            val procRegex = Regex("ProcessRecord\\{[^\\s]+\\s+(\\d+):([^/\\s}]+)")
            for (line in raw.lineSequence()) {
                val m1 = svcRegex.find(line)
                if (m1 != null) {
                    val pkgSnapshot = curPkg
                    val svcSnapshot = curSvc
                    if (pkgSnapshot != null && svcSnapshot != null) {
                        out.add(RunningServiceInfo(pkgSnapshot, svcSnapshot, curProc.ifBlank { pkgSnapshot }, curPid, curFg))
                    }
                    curPkg = m1.groupValues[1]
                    curSvc = m1.groupValues[2].substringAfterLast('.')
                    curProc = ""; curPid = null; curFg = false
                } else {
                    val m2 = procRegex.find(line)
                    if (m2 != null) {
                        curPid = m2.groupValues[1].toIntOrNull()
                        curProc = m2.groupValues[2]
                    } else if (line.contains("isForeground=true")) {
                        curFg = true
                    }
                }
            }
            val finalPkg = curPkg
            val finalSvc = curSvc
            if (finalPkg != null && finalSvc != null) {
                out.add(RunningServiceInfo(finalPkg, finalSvc, curProc.ifBlank { finalPkg }, curPid, curFg))
            }
            if (out.isNotEmpty()) return out.distinctBy { "${it.packageName}/${it.serviceClass}" }
        }

        @Suppress("DEPRECATION")
        val services = activityManager?.getRunningServices(50).orEmpty()
        return services.map { s ->
            RunningServiceInfo(
                packageName = s.service.packageName,
                serviceClass = s.service.className.substringAfterLast('.'),
                processName = s.process ?: s.service.packageName,
                pid = s.pid.takeIf { it > 0 },
                isForeground = s.foreground
            )
        }
    }

    private fun launchPackage(pkg: String) {
        val clean = validatedPackage(pkg)
        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(clean)
            ?: error("No launch activity for $clean")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(launchIntent)
    }

    private suspend fun readQuickTogglesState(): QuickTogglesState {
        ensureTorchCallback()
        val wifi = runCatching { wifiManager?.isWifiEnabled == true }.getOrDefault(false)
        val bt = runCatching { bluetoothManager?.adapter?.isEnabled == true }.getOrDefault(false)

        val mobileData = runCatching {
            val tm = telephonyManager
            when {
                hasPrivilegedShell() -> {
                    val v = runPrivilegedShell("settings get global mobile_data 2>/dev/null").getOrNull()?.trim()
                    v == "1"
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    tm != null &&
                    ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED -> {
                    @SuppressLint("MissingPermission")
                    tm.isDataEnabled
                }
                else -> {
                    val settingVal = runCatching { Settings.Global.getInt(appContext.contentResolver, "mobile_data", -1) }.getOrDefault(-1)
                    if (settingVal in 0..1) {
                        settingVal == 1
                    } else {
                        val cm = connectivityManager
                        val active = cm?.activeNetwork
                        val caps = active?.let { cm.getNetworkCapabilities(it) }
                        caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
                    }
                }
            }
        }.getOrDefault(false)

        val tether = runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            ifaces.any { ni ->
                ni.isUp && !ni.isLoopback && (
                    ni.name.startsWith("ap") ||
                        ni.name.startsWith("rndis") ||
                        ni.name.contains("tether", ignoreCase = true)
                    )
            }
        }.getOrDefault(false)

        val wifiSsid = readWifiSsid(wifi)
        val localIp = readLocalIpv4Address()

        return QuickTogglesState(
            wifiEnabled = wifi,
            bluetoothEnabled = bt,
            mobileDataEnabled = mobileData,
            flashlightEnabled = torchEnabled,
            tetherEnabled = tether,
            wifiSsid = wifiSsid,
            localIp = localIp
        )
    }

    @Suppress("DEPRECATION")
    private suspend fun readWifiSsid(wifiEnabled: Boolean): String {
        if (!wifiEnabled) return ""
        val fromManager = runCatching {
            val raw = wifiManager?.connectionInfo?.ssid.orEmpty().trim().removeSurrounding("\"")
            if (raw.isBlank() || raw.equals("<unknown ssid>", ignoreCase = true) || raw.equals("0x", ignoreCase = true)) {
                ""
            } else raw
        }.getOrDefault("")
        if (fromManager.isNotBlank()) return fromManager
        if (shizukuBridge.status.value.isReady) {
            val out = shizukuBridge.runShell(
                "dumpsys wifi 2>/dev/null | grep -m1 'mWifiInfo SSID:' | sed -E 's/.*SSID: \"?([^\",]+)\"?.*/\\1/'"
            ).getOrNull()?.trim().orEmpty()
            if (out.isNotBlank() && !out.equals("<unknown ssid>", ignoreCase = true)) {
                return out
            }
        }
        return ""
    }

    private fun readLocalIpv4Address(): String {
        return runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val candidates = ifaces
                .filter { it.isUp && !it.isLoopback }
                .flatMap { ni ->
                    ni.inetAddresses.toList()
                        .filterIsInstance<Inet4Address>()
                        .filter { !it.isLoopbackAddress && !it.isLinkLocalAddress }
                        .map { addr -> ni.name to (addr.hostAddress ?: "") }
                }
                .filter { it.second.isNotBlank() }
            candidates.firstOrNull { it.first.startsWith("wlan") || it.first.startsWith("eth") }?.second
                ?: candidates.firstOrNull()?.second
                ?: ""
        }.getOrDefault("")
    }

    private suspend fun readLocalClipboardText(): String {
        val direct = withContext(Dispatchers.Main) {
            runCatching {
                val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val clip = cm?.primaryClip
                if (clip != null && clip.itemCount > 0) {
                    clip.getItemAt(0).coerceToText(appContext)?.toString().orEmpty()
                } else ""
            }.getOrDefault("")
        }
        if (direct.isNotBlank()) return direct
        if (hasPrivilegedShell()) {
            val shellOut = runPrivilegedShell("cmd clipboard get-text 2>/dev/null").getOrNull()?.trim().orEmpty()
            if (shellOut.isNotBlank() && !shellOut.startsWith("Unknown command", ignoreCase = true)) {
                return shellOut
            }
        }
        return direct
    }

    private suspend fun writeLocalClipboardText(text: String) {
        withContext(Dispatchers.Main) {
            val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: error("Clipboard service unavailable")
            cm.setPrimaryClip(ClipData.newPlainText("DockLink", text))
        }
    }

    private fun sanitizeWebUrl(raw: String): String {
        val trimmed = raw.trim()
        require(trimmed.isNotBlank()) { "Enter a URL to open" }
        val lower = trimmed.lowercase()
        require(
            !lower.startsWith("javascript:") &&
                !lower.startsWith("file:") &&
                !lower.startsWith("content:") &&
                !lower.startsWith("intent:")
        ) { "Only http:// and https:// URLs are allowed" }
        val normalized = if (lower.startsWith("http://") || lower.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val uri = Uri.parse(normalized)
        val scheme = uri.scheme?.lowercase()
        require((scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()) {
            "Enter a valid web URL"
        }
        return normalized
    }

    private suspend fun triggerLocalScreenshot(): JSONObject {
        if (hasPrivilegedShell()) {
            val fileName = "DockLink_${System.currentTimeMillis()}.png"
            val path = "/sdcard/Pictures/$fileName"
            val cmd = "mkdir -p /sdcard/Pictures && screencap -p $path && [ -s $path ] && { am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file://$path >/dev/null 2>&1 || true; echo DOCKLINK_CAP_OK; } || echo DOCKLINK_CAP_FAIL"
            val out = runPrivilegedShell(cmd).getOrThrow()
            if (!out.contains("DOCKLINK_CAP_OK")) {
                error("Screenshot failed on target device")
            }
            val previewBase64 = encodeCompactScreenshotPreview(path)
            return JSONObject()
                .put("status", "ok")
                .put("output", "Saved $fileName")
                .put("fileName", fileName)
                .put("remotePath", path)
                .put("previewBase64", previewBase64)
        }
        error("Screenshot requires Local ADB or Wireless ADB on target device")
    }

    private suspend fun encodeCompactScreenshotPreview(path: String): String = runCatching {
        val rawBytes = run {
            val f = File(path)
            if (f.exists() && f.canRead() && f.length() in 1L..16_000_000L) {
                f.readBytes()
            } else {
                val b64 = runPrivilegedShell("base64 $path 2>/dev/null | tr -d '\\n\\r'").getOrNull().orEmpty()
                if (b64.isNotBlank()) Base64.decode(b64, Base64.DEFAULT) else ByteArray(0)
            }
        }
        if (rawBytes.isEmpty()) return@runCatching ""
        val maxDim = 540
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        var sampleSize = 1
        val largest = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        while (largest / (sampleSize * 2) >= maxDim && sampleSize < 16) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return@runCatching ""
        try {
            val w = decoded.width.coerceAtLeast(1)
            val h = decoded.height.coerceAtLeast(1)
            val scale = if (w > maxDim || h > maxDim) {
                maxDim.toFloat() / maxOf(w, h).toFloat()
            } else 1f
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (w * scale).roundToInt().coerceAtLeast(1),
                    (h * scale).roundToInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }
            try {
                var quality = 70
                var compressed = ByteArray(0)
                while (quality >= 35) {
                    val baos = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    compressed = baos.toByteArray()
                    if (compressed.size <= 22_000) break
                    quality -= 15
                }
                if (compressed.isNotEmpty() && compressed.size <= 24_000) {
                    Base64.encodeToString(compressed, Base64.NO_WRAP)
                } else ""
            } finally {
                if (scaled !== decoded) scaled.recycle()
            }
        } finally {
            decoded.recycle()
        }
    }.getOrDefault("")

    private suspend fun triggerLocalLockScreen() {
        if (hasPrivilegedShell()) {
            runPrivilegedShell("input keyevent 223 || input keyevent 26").getOrThrow()
            return
        }
        error("Screen lock requires Local ADB or Wireless ADB on target device")
    }

    @Suppress("DEPRECATION")
    private suspend fun applyQuickToggle(key: String, enabled: Boolean): String {
        return when (key) {
            "wifi" -> {
                if (hasPrivilegedShell()) {
                    runPrivilegedShell("svc wifi ${if (enabled) "enable" else "disable"}").getOrThrow()
                    if (enabled) "Wi-Fi ON" else "Wi-Fi OFF"
                } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q && wifiManager != null) {
                    wifiManager.isWifiEnabled = enabled
                    if (enabled) "Wi-Fi ON" else "Wi-Fi OFF"
                } else {
                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Intent(Settings.Panel.ACTION_WIFI)
                    } else {
                        Intent(Settings.ACTION_WIFI_SETTINGS)
                    }
                    openSettingsIntentDelayed(intent)
                    "Android blocks direct Wi-Fi toggle — opening panel (use ADB for direct toggle)"
                }
            }
            "bt" -> {
                if (hasPrivilegedShell()) {
                    runPrivilegedShell("svc bluetooth ${if (enabled) "enable" else "disable"}").getOrThrow()
                    if (enabled) "Bluetooth ON" else "Bluetooth OFF"
                } else {
                    val adapter = bluetoothManager?.adapter
                    val hasConnect = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                        ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
                    if (adapter != null && hasConnect && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        @SuppressLint("MissingPermission")
                        val ok = if (enabled) adapter.enable() else adapter.disable()
                        if (ok) {
                            if (enabled) "Bluetooth ON" else "Bluetooth OFF"
                        } else {
                            openSettingsIntentDelayed(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                            "Could not toggle Bluetooth — opening Settings"
                        }
                    } else if (Build.VERSION.SDK_INT in Build.VERSION_CODES.S..Build.VERSION_CODES.S_V2 && !hasConnect) {
                        openSettingsIntentDelayed(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        "Android 12 needs Nearby Devices permission for direct Bluetooth toggle — opening Settings"
                    } else {
                        openSettingsIntentDelayed(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        "Android 13+ blocks direct Bluetooth toggle — opening Settings (use ADB)"
                    }
                }
            }
            "mobile_data" -> {
                if (hasPrivilegedShell()) {
                    runPrivilegedShell("svc data ${if (enabled) "enable" else "disable"}").getOrThrow()
                    if (enabled) "Mobile Data ON" else "Mobile Data OFF"
                } else {
                    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                    } else {
                        Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)
                    }
                    openSettingsIntentDelayed(intent)
                    "Android blocks direct Mobile Data toggle — opening panel (use ADB)"
                }
            }
            "flashlight" -> {
                ensureTorchCallback()
                val cm = cameraManager ?: error("Flashlight unavailable")
                val camId = cm.cameraIdList.firstOrNull { id ->
                    val chars = cm.getCameraCharacteristics(id)
                    chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                } ?: error("No camera flash found")
                cm.setTorchMode(camId, enabled)
                torchEnabled = enabled
                bumpLocalStateRevision()
                if (enabled) "Flashlight ON" else "Flashlight OFF"
            }
            "tether" -> {
                if (hasPrivilegedShell() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val pass = securityPolicy.getOrCreateHotspotPassphrase()
                    val cmd = if (enabled) {
                        "cmd wifi start-softap DockLink wpa2 $pass"
                    } else {
                        "cmd wifi stop-softap"
                    }
                    val res = runPrivilegedShell(cmd)
                    val out = res.getOrNull().orEmpty().lowercase()
                    if (res.isSuccess && !out.contains("error") && !out.contains("failed") && !out.contains("unknown")) {
                        if (enabled) "Hotspot ON • SSID: DockLink • Pass: $pass" else "Hotspot OFF"
                    } else {
                        openTetherSettingsDelayed()
                        "OEM SoftAP shell blocked — opening Tether settings"
                    }
                } else {
                    openTetherSettingsDelayed()
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                        "Android < 11 requires Hotspot Settings — opening Tether settings"
                    } else {
                        "Android blocks direct Hotspot toggle — opening Settings (use ADB)"
                    }
                }
            }
            else -> error("Unsupported quick toggle: $key")
        }
    }

    private fun openSettingsIntent(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { appContext.startActivity(intent) }
    }

    private fun openSettingsIntentDelayed(intent: Intent, delayMs: Long = SETTINGS_FALLBACK_DELAY_MS) {
        val runnable = object : Runnable {
            override fun run() {
                synchronized(pendingSettingsRunnables) {
                    pendingSettingsRunnables.remove(this)
                }
                openSettingsIntent(intent)
            }
        }
        synchronized(pendingSettingsRunnables) {
            pendingSettingsRunnables.add(runnable)
        }
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun openTetherSettingsDelayed() {
        val runnable = object : Runnable {
            override fun run() {
                synchronized(pendingSettingsRunnables) {
                    pendingSettingsRunnables.remove(this)
                }
                openTetherSettings()
            }
        }
        synchronized(pendingSettingsRunnables) {
            pendingSettingsRunnables.add(runnable)
        }
        mainHandler.postDelayed(runnable, SETTINGS_FALLBACK_DELAY_MS)
    }

    private fun openTetherSettings() {
        val launched = runCatching {
            val i = Intent().apply {
                setClassName("com.android.settings", "com.android.settings.TetherSettings")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(i)
            true
        }.getOrDefault(false)
        if (!launched) {
            openSettingsIntent(Intent(Settings.ACTION_WIRELESS_SETTINGS))
        }
    }

    private suspend fun execPrivileged(cmd: String): String {
        return runPrivilegedShell(cmd).getOrThrow()
    }

    private fun validatedPackage(pkg: String): String {
        val clean = pkg.trim()
        require(PACKAGE_REGEX.matches(clean)) { "Invalid package name" }
        return clean
    }

    private fun formatMinutes(totalMin: Int): String {
        val h = totalMin / 60
        val m = totalMin % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }

    companion object {
        private val PACKAGE_REGEX = Regex("^[a-zA-Z0-9._]+$")
        private val SAFE_SIZE_REGEX = Regex("^\\d{3,4}x\\d{3,4}$")
        private const val SETTINGS_FALLBACK_DELAY_MS = 280L
    }
}
