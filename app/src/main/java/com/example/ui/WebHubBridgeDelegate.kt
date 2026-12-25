package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.MotionEvent
import com.example.DockLinkApplication
import com.example.core.adb.AdbTcpClient
import com.example.core.hid.BluetoothHidController
import com.example.core.model.RemoteMode
import com.example.core.scrcpy.ScrcpySessionClient
import com.example.core.webhub.WebHubServer
import com.example.core.webhub.WebHubShareCoordinator
import com.example.data.DockPreferences
import com.example.data.DockSettings
import com.example.data.local.AppShortcutEntity
import com.example.data.local.SessionLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Owns the embedded WebHubServer lifecycle, status snapshot assembly, and HTTP/SSE action dispatch.
 */
class WebHubBridgeDelegate(
    private val app: DockLinkApplication,
    private val scope: CoroutineScope,
    private val preferences: DockPreferences,
    private val adbClient: AdbTcpClient,
    private val scrcpyClient: ScrcpySessionClient,
    private val bluetoothHidController: BluetoothHidController,
    private val uiStateProvider: () -> DockUiState,
    private val settingsProvider: () -> DockSettings,
    private val shortcutsProvider: () -> List<AppShortcutEntity>,
    private val logsProvider: () -> List<SessionLogEntity>,
    private val homeServerStateProvider: () -> HomeServerUiState = { HomeServerUiState() },
    private val resolvedHomeHostProvider: () -> String = { "" },
    private val onSelectMode: (RemoteMode) -> Unit,
    private val onStartStream: () -> Unit,
    private val onStopStream: () -> Unit,
    private val onResetDisplay: () -> Unit,
    private val onLaunchShortcutBySlug: (String) -> Unit,
    private val onOpenExternalUrl: (String, String) -> Unit,
    private val onRefreshHomePc: () -> Unit = {},
    private val onWakeHomePc: () -> Unit = {},
    private val onPingHomePeer: (peerIp: String, peerName: String) -> Unit = { _, _ -> },
    private val localTelemetryJsonProvider: () -> org.json.JSONObject? = { null },
    private val isTelemetryRequesterAllowed: (requesterId: String, clientIp: String) -> Boolean = { _, _ -> true },
    private val logEvent: (category: String, message: String) -> Unit,
    private val showBanner: (String) -> Unit
) {
    val webHubShareCoordinator = WebHubShareCoordinator(
        shareDir = File(app.cacheDir, "dockhub_share"),
        scope = scope
    )

    private val webHubServer = WebHubServer(
        shareTelemetryProvider = { settingsProvider().shareTelemetryWithPeers },
        isTelemetryRequesterAllowed = isTelemetryRequesterAllowed,
        localTelemetryProvider = localTelemetryJsonProvider,
        shareCoordinator = webHubShareCoordinator,
        statusProvider = {
            val ui = uiStateProvider()
            val curSettings = settingsProvider()
            val hs = homeServerStateProvider()
            val homeSnap = hs.homeSnapshot
            val homeTele = hs.telemetry
            val resolvedHost = resolvedHomeHostProvider()
            WebHubServer.HubStatusSnapshot(
                network = ui.networkSnapshot,
                adbState = adbClient.connectionState.value,
                connectedEndpoint = adbClient.connectedEndpoint.value,
                deviceTelemetry = ui.deviceTelemetry,
                streamTelemetry = scrcpyClient.telemetry.value,
                activeMode = ui.streamConfig.mode,
                recentLogs = logsProvider().take(12).map { "[${it.category}] ${it.message}" },
                themeModeId = curSettings.themeMode.id,
                accentPresetId = curSettings.accentPreset.id,
                homePcMacConfigured = curSettings.homePcMacAddress.isNotBlank(),
                customShortcuts = shortcutsProvider()
                    .filter { it.slug !in setOf("moonlight", "sunshine", "tailscale", "web_hub", "wake_pc") }
                    .map {
                        WebHubServer.ShortcutSummary(
                            slug = it.slug,
                            title = it.title,
                            category = it.category
                        )
                    },
                homePc = WebHubServer.HomePcSnapshot(
                    configuredUrl = curSettings.homeServerUrl,
                    resolvedHost = resolvedHost,
                    macConfigured = curSettings.homePcMacAddress.isNotBlank(),
                    isRefreshing = hs.isRefreshingHome,
                    deviceName = homeSnap?.deviceName.orEmpty().ifBlank { homeTele?.computer.orEmpty() },
                    tailscaleState = homeSnap?.tailscaleState.orEmpty(),
                    tailscaleIp = homeSnap?.tailscaleIp.orEmpty(),
                    uptimeSeconds = homeTele?.uptimeSeconds ?: homeSnap?.uptimeSeconds,
                    lastUpdatedMs = hs.lastHomeUpdatedMs,
                    error = hs.homeError ?: hs.telemetryError,
                    cpuPercent = homeTele?.cpuPercent,
                    gpuPercent = homeTele?.gpuPercent,
                    gpuTempC = homeTele?.gpuTempC,
                    ramPercent = homeTele?.ramPercent,
                    ramUsedGiB = homeTele?.ramUsedGiB,
                    ramTotalGiB = homeTele?.ramTotalGiB,
                    vramUsedMiB = homeTele?.vramUsedMiB,
                    vramTotalMiB = homeTele?.vramTotalMiB,
                    rxMbps = homeTele?.rxMbps,
                    txMbps = homeTele?.txMbps,
                    readMBps = homeTele?.readMBps,
                    writeMBps = homeTele?.writeMBps,
                    qbitPort = homeSnap?.qbitPort,
                    ports = homeSnap?.ports.orEmpty(),
                    apps = homeSnap?.apps?.map {
                        WebHubServer.HomeAppSummary(
                            title = it.title,
                            headline = it.headline,
                            detail = it.detail,
                            isOk = it.isOk
                        )
                    }.orEmpty(),
                    peers = homeSnap?.peers?.map {
                        WebHubServer.HomePeerSummary(
                            name = it.name,
                            os = it.os,
                            ip = it.ip,
                            online = it.online,
                            path = it.path
                        )
                    }.orEmpty()
                )
            )
        },
        actionHandler = object : WebHubServer.HubActionHandler {
            override fun onRemoteTap(normX: Float, normY: Float) {
                scrcpyClient.sendTouchNormalized(MotionEvent.ACTION_DOWN, normX, normY)
                scrcpyClient.sendTouchNormalized(MotionEvent.ACTION_UP, normX, normY)
                logEvent("HUB", "Remote tap (${"%.2f".format(normX)}, ${"%.2f".format(normY)})")
            }

            override fun onRemoteSwipe(x1: Float, y1: Float, x2: Float, y2: Float) {
                scrcpyClient.sendSwipeNormalized(x1, y1, x2, y2)
                logEvent("HUB", "Remote swipe injected")
            }

            override fun onRemoteMouse(dx: Int, dy: Int, wheel: Int, clickButton: Int) {
                if (bluetoothHidController.isConnected()) {
                    if (dx != 0 || dy != 0 || wheel != 0) {
                        bluetoothHidController.sendMouseReport(dx, dy, wheel)
                    }
                    if (clickButton != 0) {
                        bluetoothHidController.sendMouseClick(clickButton)
                    }
                } else {
                    when {
                        clickButton == BluetoothHidController.MOUSE_LEFT -> {
                            scrcpyClient.sendTouchNormalized(MotionEvent.ACTION_DOWN, 0.5f, 0.5f)
                            scrcpyClient.sendTouchNormalized(MotionEvent.ACTION_UP, 0.5f, 0.5f)
                        }
                        clickButton == BluetoothHidController.MOUSE_RIGHT -> {
                            scrcpyClient.sendKeyEvent(4) // Android Back
                        }
                        wheel > 0 -> scrcpyClient.sendSwipeNormalized(0.5f, 0.35f, 0.5f, 0.65f)
                        wheel < 0 -> scrcpyClient.sendSwipeNormalized(0.5f, 0.65f, 0.5f, 0.35f)
                        dx != 0 || dy != 0 -> {
                            val endX = (0.5f + dx * 0.004f).coerceIn(0.05f, 0.95f)
                            val endY = (0.5f + dy * 0.004f).coerceIn(0.05f, 0.95f)
                            scrcpyClient.sendSwipeNormalized(0.5f, 0.5f, endX, endY)
                        }
                    }
                }
            }

            override fun onRemoteKey(keyCode: Int) {
                scrcpyClient.sendKeyEvent(keyCode)
                logEvent("HUB", "Remote keyevent $keyCode")
            }

            override fun onRemoteMedia(consumerCode: Int, adbKeyCode: Int) {
                if (bluetoothHidController.isConnected() && consumerCode != 0) {
                    bluetoothHidController.sendConsumerKey(consumerCode)
                    logEvent("HUB", "HID media key sent (0x${consumerCode.toString(16)})")
                } else {
                    scrcpyClient.sendKeyEvent(adbKeyCode)
                    logEvent("HUB", "ADB media keyevent $adbKeyCode")
                }
            }

            override fun onRemoteText(text: String) {
                if (bluetoothHidController.isConnected()) {
                    bluetoothHidController.sendText(text)
                    logEvent("HUB", "HID keyboard text sent (${text.length} chars)")
                } else {
                    scrcpyClient.sendText(text)
                    logEvent("HUB", "ADB keyboard text sent (${text.length} chars)")
                }
            }

            override fun onSelectMode(mode: RemoteMode) {
                onSelectMode.invoke(mode)
                logEvent("HUB", "Mode switched to ${mode.title} via Web Hub")
            }

            override fun onToggleStream() {
                if (scrcpyClient.telemetry.value.isStreaming) {
                    onStopStream()
                } else {
                    onStartStream()
                }
            }

            override fun onResetDisplay() {
                onResetDisplay.invoke()
            }

            override suspend fun onRunAdbShell(command: String): String {
                if (!adbClient.isConnected()) return "ADB not connected. Connect a target on the Dock tab first."
                val res = adbClient.shell(command, 8_000L)
                return res.fold(
                    onSuccess = { out ->
                        logEvent("HUB", "Remote shell: $command")
                        out.ifBlank { "(ok)" }
                    },
                    onFailure = { err ->
                        "Error: ${err.message ?: "command failed"}"
                    }
                )
            }

            override fun onLaunchShortcut(shortcutId: String) {
                scope.launch {
                    onLaunchShortcutBySlug(shortcutId)
                }
            }

            override fun onWebClientEvent(message: String) {
                logEvent("HUB", message)
            }

            override fun getClipboardText(): String {
                val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return ""
                val clip = cm.primaryClip ?: return ""
                if (clip.itemCount <= 0) return ""
                return clip.getItemAt(0)?.coerceToText(app)?.toString().orEmpty().take(4000)
            }

            override fun onSetClipboardText(text: String) {
                val clean = text.take(4000)
                if (clean.isBlank()) return
                val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
                Handler(Looper.getMainLooper()).post {
                    runCatching {
                        cm.setPrimaryClip(ClipData.newPlainText("DockLink Sync", clean))
                    }
                }
                logEvent("HUB", "Clipboard updated from Web Hub (${clean.length} chars)")
                showBanner("Clipboard synced from Web Hub")
            }

            override fun onPingDevice() {
                runCatching {
                    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val vm = app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                        vm?.defaultVibrator
                    } else {
                        @Suppress("DEPRECATION")
                        app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator?.vibrate(
                            VibrationEffect.createWaveform(
                                longArrayOf(0, 180, 100, 180, 100, 260),
                                -1
                            )
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator?.vibrate(400L)
                    }
                }
                logEvent("WATCH", "Find Phone ping received from Watch/Hub")
                showBanner("Ping received from Watch Remote!")
            }

            override fun onRefreshHomePc() {
                onRefreshHomePc.invoke()
                logEvent("HUB", "Home PC refresh triggered via Web Hub")
            }

            override fun onWakeHomePc() {
                onWakeHomePc.invoke()
                logEvent("HUB", "Wake-on-LAN triggered via Web Hub")
            }

            override fun onPingHomePeer(peerIp: String, peerName: String) {
                onPingHomePeer.invoke(peerIp, peerName)
                logEvent("HUB", "Pinged peer $peerName ($peerIp) via Web Hub")
            }
        },
        allowRemoteAdbShellProvider = { settingsProvider().allowRemoteAdbShell }
    )

    val isWebHubRunning: StateFlow<Boolean> = webHubServer.isRunning
    val webHubActivePort: StateFlow<Int> = webHubServer.activePort
    val webHubClientCount: StateFlow<Int> = webHubServer.activeClientCount
    val webHubLastError: StateFlow<String?> = webHubServer.lastError

    fun updateAccessToken(pin: String) {
        webHubServer.updateAccessToken(pin)
    }

    fun toggleWebHub() {
        if (webHubServer.isRunning.value) {
            webHubServer.stop()
            logEvent("HUB", "Web Hub stopped")
        } else {
            scope.launch(Dispatchers.IO) {
                val pin = preferences.ensureAccessPin()
                val port = settingsProvider().webHubPort
                val res = webHubServer.start(port, pin)
                res.onSuccess { bound ->
                    logEvent("HUB", "Web Hub listening on port $bound")
                }.onFailure { err ->
                    logEvent("HUB", "Failed to start Web Hub: ${err.message}")
                    showBanner(err.message ?: "Could not bind port $port")
                }
            }
        }
    }

    fun updateWebHubPort(port: Int) {
        scope.launch(Dispatchers.IO) {
            preferences.setWebHubPort(port)
            if (webHubServer.isRunning.value) {
                val pin = preferences.ensureAccessPin()
                webHubServer.start(port, pin).onSuccess { bound ->
                    logEvent("HUB", "Web Hub rebound to port $bound")
                }
            }
        }
    }

    fun rotateWebHubPin() {
        scope.launch(Dispatchers.IO) {
            val fresh = preferences.rotateAccessPin()
            webHubServer.updateAccessToken(fresh)
            app.linkTransportRouter.updateLinkAuthToken(fresh)
            logEvent("HUB", "Rotated Web Hub & Link Access PIN")
            showBanner("New Access PIN generated")
        }
    }

    fun openWebHubInBrowser() {
        val currentSettings = settingsProvider()
        val remoteHost = currentSettings.watchHubHost.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .substringBefore("/")
        if (remoteHost.isNotBlank()) {
            val url = "http://$remoteHost:${currentSettings.watchHubPort.coerceIn(1024, 65535)}"
            onOpenExternalUrl(url, "Web Hub")
            logEvent("SHORTCUT", "Opened remote Web Hub in browser: $url")
            return
        }
        scope.launch(Dispatchers.IO) {
            val boundPort = if (webHubServer.isRunning.value) {
                webHubServer.activePort.value
            } else {
                val pin = preferences.ensureAccessPin()
                val port = currentSettings.webHubPort
                webHubServer.start(port, pin).getOrElse { port }
            }
            val ui = uiStateProvider()
            val host = ui.networkSnapshot.lanIp?.takeIf { it.isNotBlank() }
                ?: ui.networkSnapshot.tailscaleIp?.takeIf { it.isNotBlank() }
                ?: "127.0.0.1"
            val url = "http://$host:$boundPort"
            withContext(Dispatchers.Main) {
                onOpenExternalUrl(url, "Web Hub")
            }
            logEvent("SHORTCUT", "Opened Web Hub in browser: $url")
        }
    }

    fun stop() {
        if (webHubServer.isRunning.value) {
            webHubServer.stop()
        }
    }

    fun shutdown() {
        webHubServer.shutdown()
        webHubShareCoordinator.clearSharing()
    }
}
