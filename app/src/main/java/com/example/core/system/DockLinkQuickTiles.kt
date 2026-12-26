package com.example.core.system

import android.Manifest
import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.example.DockLinkApplication
import com.example.R
import com.example.core.cast.CastReceiverForegroundService
import com.example.core.integrations.WakeOnLanClient
import com.example.core.link.WifiAudioConfig
import com.example.core.link.WifiAudioForegroundService
import com.example.core.link.WifiAudioPacketCodec
import com.example.core.link.WifiAudioRole
import com.example.core.link.WifiAudioSource
import com.example.data.DockPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.security.SecureRandom

/**
 * Lightweight process-level mirror of live DockLink status used by the Home Screen AppWidget
 * without retaining any Activity or Context references.
 */
object DockLinkRuntimeStatus {
    @Volatile var isWebHubRunning: Boolean = false
    @Volatile var webHubPort: Int = 8765
    @Volatile var isStreaming: Boolean = false
    @Volatile var isHidConnected: Boolean = false
    @Volatile var activeModeLabel: String = "Dock"
}

/**
 * Descriptor for a DockLink Quick Settings tile that can be pinned to Android's Quick Panel
 * with 1 tap on Android 13+ via [StatusBarManager.requestAddTileService].
 */
enum class DockLinkQuickTileSpec(
    val serviceClass: Class<out TileService>,
    val labelRes: Int,
    val iconRes: Int,
    val summary: String
) {
    KEEP_SCREEN_ON(
        serviceClass = KeepScreenOnTileService::class.java,
        labelRes = R.string.tile_keep_screen_on_label,
        iconRes = R.drawable.ic_tile_keep_screen_on,
        summary = "30m · 1h · 2h awake timer"
    ),
    WAKE_PC(
        serviceClass = WakePcTileService::class.java,
        labelRes = R.string.tile_wake_pc_label,
        iconRes = R.drawable.ic_tile_wake_pc,
        summary = "1-tap Wake-on-LAN packet"
    ),
    CAST_RECEIVER(
        serviceClass = CastReceiverTileService::class.java,
        labelRes = R.string.tile_cast_receiver_label,
        iconRes = R.drawable.ic_tile_cast_receiver,
        summary = "AirPlay · Cast · DLNA toggle"
    ),
    OLED_BLACKOUT(
        serviceClass = OledBlackoutTileService::class.java,
        labelRes = R.string.tile_oled_blackout_label,
        iconRes = R.drawable.ic_tile_oled_blackout,
        summary = "Pure black screen & touch lock"
    ),
    WIFI_AUDIO(
        serviceClass = WifiAudioTileService::class.java,
        labelRes = R.string.tile_wifi_audio_label,
        iconRes = R.drawable.ic_tile_wifi_audio,
        summary = "Private listening / Wireless mic"
    ),
    COIN_FLIP(
        serviceClass = CoinFlipTileService::class.java,
        labelRes = R.string.tile_coin_flip_label,
        iconRes = R.drawable.ic_tile_coin_flip,
        summary = "Instant Heads / Tails flip"
    ),
    DICE_ROLL(
        serviceClass = DiceRollTileService::class.java,
        labelRes = R.string.tile_dice_roll_label,
        iconRes = R.drawable.ic_tile_dice_roll,
        summary = "Instant D6 dice roll"
    )
}

/**
 * Helper to trigger Android 13+'s native "Add to Quick Panel" system dialog with graceful
 * guidance on Android 12 and below.
 */
object QuickTilePinHelper {
    fun requestAddTile(
        context: Context,
        spec: DockLinkQuickTileSpec,
        onFeedback: (String) -> Unit
    ) {
        val label = context.getString(spec.labelRes)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val sbm = context.getSystemService(StatusBarManager::class.java)
            if (sbm == null) {
                onFeedback("Open Quick Settings → Edit to add \"$label\"")
                return
            }
            val component = ComponentName(context, spec.serviceClass)
            val icon = Icon.createWithResource(context, spec.iconRes)
            runCatching {
                sbm.requestAddTileService(
                    component,
                    label,
                    icon,
                    ContextCompat.getMainExecutor(context)
                ) { resultCode ->
                    val message = when (resultCode) {
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                            "Added \"$label\" to Quick Panel"
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                            "\"$label\" is already in your Quick Panel"
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED ->
                            "Cancelled adding \"$label\""
                        else ->
                            "Swipe down Quick Settings → Edit to pin \"$label\""
                    }
                    onFeedback(message)
                }
            }.onFailure {
                onFeedback("Swipe down Quick Settings → Edit to pin \"$label\"")
            }
        } else {
            onFeedback("Swipe down Quick Settings → Edit to drag \"$label\" into your panel")
        }
    }
}

/**
 * 1. Keep Screen On Quick Settings tile:
 * Cycles Off -> 30 min -> 1 hour -> 2 hours -> Off.
 */
class KeepScreenOnTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTileVisual()
    }

    override fun onClick() {
        super.onClick()
        val current = if (KeepScreenOnState.isActive()) {
            KeepScreenOnState.currentDuration
        } else {
            KeepScreenOnDuration.OFF
        }
        val next = current.next()
        if (next == KeepScreenOnDuration.OFF) {
            KeepScreenOnForegroundService.stop(this)
        } else {
            KeepScreenOnForegroundService.start(this, next)
        }
        refreshTileVisual()
    }

    private fun refreshTileVisual() {
        val active = KeepScreenOnState.isActive()
        qsTile?.apply {
            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = getString(R.string.tile_keep_screen_on_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = if (active) KeepScreenOnState.formatRemainingShort() else "Off"
            }
            icon = Icon.createWithResource(this@KeepScreenOnTileService, R.drawable.ic_tile_keep_screen_on)
            updateTile()
        }
    }
}

/**
 * 2. Wake Home PC (WoL) Quick Settings tile:
 * Sends a Wake-on-LAN magic packet directly to the saved Home PC MAC without opening the app.
 */
class WakePcTileService : TileService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        refreshTile(highlightStatus = null)
    }

    override fun onClick() {
        super.onClick()
        val appContext = applicationContext
        tileScope.launch {
            val prefs = (appContext as? DockLinkApplication)?.preferences
                ?: DockPreferences(appContext)
            val settings = prefs.settingsFlow.first()
            val mac = settings.homePcMacAddress.trim()
            if (mac.isBlank()) {
                mainHandler.post {
                    Toast.makeText(
                        appContext,
                        "Set Home PC MAC in Hub settings first",
                        Toast.LENGTH_SHORT
                    ).show()
                    refreshTile(highlightStatus = "No MAC set", active = false)
                }
                return@launch
            }
            val result = WakeOnLanClient.sendMagicPacket(
                macAddress = mac,
                broadcastIp = settings.homePcBroadcastIp,
                port = settings.homePcWolPort
            )
            mainHandler.post {
                val msg = result.fold(
                    onSuccess = { "Magic packet sent to $mac" },
                    onFailure = { "Wake PC failed: ${it.message ?: "error"}" }
                )
                Toast.makeText(appContext, msg, Toast.LENGTH_SHORT).show()
                refreshTile(
                    highlightStatus = if (result.isSuccess) "Packet sent!" else "Send failed",
                    active = result.isSuccess
                )
                mainHandler.postDelayed({ refreshTile(highlightStatus = null) }, 2_200L)
            }
        }
    }

    private fun refreshTile(highlightStatus: String?, active: Boolean = false) {
        if (highlightStatus != null) {
            applyTile(active = active, subtitleText = highlightStatus)
            return
        }
        val appContext = applicationContext
        tileScope.launch {
            val prefs = (appContext as? DockLinkApplication)?.preferences
                ?: DockPreferences(appContext)
            val mac = runCatching { prefs.settingsFlow.first().homePcMacAddress.trim() }.getOrDefault("")
            val sub = if (mac.isNotBlank()) mac.takeLast(8) else "Set MAC in Hub"
            mainHandler.post {
                applyTile(active = false, subtitleText = sub)
            }
        }
    }

    private fun applyTile(active: Boolean, subtitleText: String) {
        qsTile?.apply {
            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = getString(R.string.tile_wake_pc_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = subtitleText
            }
            icon = Icon.createWithResource(this@WakePcTileService, R.drawable.ic_tile_wake_pc)
            updateTile()
        }
    }
}

/**
 * 3. Cast Receiver Quick Settings tile:
 * Starts or stops DockLink's AirPlay / Chromecast DIAL / DLNA receiver directly from the shade.
 */
class CastReceiverTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTileVisual()
    }

    override fun onClick() {
        super.onClick()
        val app = application as? DockLinkApplication ?: return
        if (app.castReceiverEngine.state.value.running) {
            CastReceiverForegroundService.stop(this)
            app.castReceiverEngine.stop()
        } else {
            CastReceiverForegroundService.start(this)
        }
        refreshTileVisual()
    }

    private fun refreshTileVisual() {
        val stateObj = (application as? DockLinkApplication)?.castReceiverEngine?.state?.value
        val running = stateObj?.running == true
        val subtitleText = if (running) {
            stateObj?.lanIp?.takeIf { it.isNotBlank() } ?: "AirPlay · Cast · DLNA"
        } else {
            "Off"
        }
        qsTile?.apply {
            state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = getString(R.string.tile_cast_receiver_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = subtitleText
            }
            icon = Icon.createWithResource(this@CastReceiverTileService, R.drawable.ic_tile_cast_receiver)
            updateTile()
        }
    }
}

/**
 * 4. OLED Blackout / Touch Lock Quick Settings tile:
 * Collapses the shade and opens pure-black OLED Touch Lock so audio/casting/downloads stay running
 * without screen burn-in or accidental touches.
 */
class OledBlackoutTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTileVisual()
    }

    override fun onClick() {
        super.onClick()
        if (OledBlackoutActivity.isActive) {
            OledBlackoutActivity.close(this)
            refreshTileVisual()
            return
        }
        val intent = OledBlackoutActivity.createLaunchIntent(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                4425,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
        refreshTileVisual()
    }

    private fun refreshTileVisual() {
        val active = OledBlackoutActivity.isActive
        qsTile?.apply {
            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = getString(R.string.tile_oled_blackout_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = if (active) "Locked" else "Touch Lock"
            }
            icon = Icon.createWithResource(this@OledBlackoutTileService, R.drawable.ic_tile_oled_blackout)
            updateTile()
        }
    }
}

/**
 * 5. Wi-Fi Sound Bridge Quick Settings tile:
 * 1-tap toggle for Private TV/PC Listening (Receiver) or Wireless Mic mode.
 * Automatically publishes the stream into Android's System Media Player.
 */
class WifiAudioTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTileVisual()
    }

    override fun onClick() {
        super.onClick()
        val app = application as? DockLinkApplication ?: return
        val cur = app.wifiAudioBridge.state.value
        val hasMicPerm = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val savedTargetHost = cur.targetHost.trim().ifBlank { cur.remotePeerIp.trim() }

        when {
            !cur.isActive && !cur.isStarting -> {
                // Off -> Start Private Listening Receiver (zero extra permissions)
                WifiAudioForegroundService.startReceiver(
                    this,
                    WifiAudioConfig(
                        role = WifiAudioRole.RECEIVE,
                        port = cur.port.takeIf { it in 1024..65535 } ?: WifiAudioPacketCodec.DEFAULT_PORT,
                        sampleRateHz = cur.sampleRateHz,
                        stereo = cur.stereo,
                        gainPct = cur.gainPct,
                        lowLatency = cur.lowLatency,
                        delayMs = cur.delayMs
                    )
                )
            }
            cur.role == WifiAudioRole.RECEIVE && hasMicPerm && savedTargetHost.isNotBlank() -> {
                // Listening -> Switch to Wireless Mic if permission & peer IP are ready
                WifiAudioForegroundService.startMicSender(
                    this,
                    WifiAudioConfig(
                        role = WifiAudioRole.SEND,
                        source = WifiAudioSource.MICROPHONE,
                        targetHost = savedTargetHost,
                        port = cur.port.takeIf { it in 1024..65535 } ?: WifiAudioPacketCodec.DEFAULT_PORT,
                        sampleRateHz = cur.sampleRateHz,
                        stereo = false,
                        gainPct = cur.gainPct,
                        lowLatency = true,
                        delayMs = cur.delayMs
                    )
                )
            }
            else -> {
                // Active -> Stop cleanly
                WifiAudioForegroundService.stop(this)
            }
        }
        refreshTileVisual()
    }

    private fun refreshTileVisual() {
        val st = (application as? DockLinkApplication)?.wifiAudioBridge?.state?.value
        val active = st?.isActive == true || st?.isStarting == true
        val subtitleText = when {
            !active -> "Off"
            st?.isMuted == true -> "Muted"
            st?.role == WifiAudioRole.RECEIVE -> "Listen :${st.port}"
            st?.source == WifiAudioSource.MICROPHONE -> "Wireless Mic"
            else -> "System Cast"
        }
        qsTile?.apply {
            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = getString(R.string.tile_wifi_audio_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = subtitleText
            }
            icon = Icon.createWithResource(this@WifiAudioTileService, R.drawable.ic_tile_wifi_audio)
            updateTile()
        }
    }
}

/**
 * 6. Coin Flip (Heads / Tails) Quick Settings tile:
 * Flips a fair coin directly inside the Quick Panel without opening the app.
 */
class CoinFlipTileService : TileService() {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onStartListening() {
        super.onStartListening()
        refreshTileVisual(highlight = false)
    }

    override fun onClick() {
        super.onClick()
        val heads = random.nextBoolean()
        lastResult = if (heads) "Heads" else "Tails"
        flipCount += 1
        refreshTileVisual(highlight = true)
        Toast.makeText(applicationContext, "Coin Flip: $lastResult", Toast.LENGTH_SHORT).show()
        mainHandler.postDelayed({ refreshTileVisual(highlight = false) }, 1_800L)
    }

    private fun refreshTileVisual(highlight: Boolean) {
        val sub = if (flipCount == 0) {
            "Heads / Tails"
        } else {
            "$lastResult (#$flipCount)"
        }
        qsTile?.apply {
            state = if (highlight) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = getString(R.string.tile_coin_flip_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = sub
            }
            icon = Icon.createWithResource(this@CoinFlipTileService, R.drawable.ic_tile_coin_flip)
            updateTile()
        }
    }

    companion object {
        private val random = SecureRandom()
        @Volatile private var lastResult: String = ""
        @Volatile private var flipCount: Int = 0
    }
}

/**
 * 7. Dice Roll (D6) Quick Settings tile:
 * Rolls a fair 6-sided die directly inside the Quick Panel without opening the app.
 */
class DiceRollTileService : TileService() {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onStartListening() {
        super.onStartListening()
        refreshTileVisual(highlight = false)
    }

    override fun onClick() {
        super.onClick()
        val rolled = random.nextInt(6) + 1
        lastRoll = rolled
        rollCount += 1
        refreshTileVisual(highlight = true)
        Toast.makeText(applicationContext, "Dice Roll (D6): $rolled", Toast.LENGTH_SHORT).show()
        mainHandler.postDelayed({ refreshTileVisual(highlight = false) }, 1_800L)
    }

    private fun refreshTileVisual(highlight: Boolean) {
        val sub = if (rollCount == 0) {
            "Roll D6"
        } else {
            "Rolled $lastRoll (#$rollCount)"
        }
        qsTile?.apply {
            state = if (highlight) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = getString(R.string.tile_dice_roll_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = sub
            }
            icon = Icon.createWithResource(this@DiceRollTileService, R.drawable.ic_tile_dice_roll)
            updateTile()
        }
    }

    companion object {
        private val random = SecureRandom()
        @Volatile private var lastRoll: Int = 0
        @Volatile private var rollCount: Int = 0
    }
}
