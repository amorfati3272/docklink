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
        summary = "Touch Lock · Overlay · 10–100% dim"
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
 * 4. OLED Blackout / Screen Dimmer Quick Settings expanded tile:
 * - Tap while active: turns off immediately (Overlay or Touch Lock).
 * - Tap while inactive: opens an expanded Quick Settings tile panel directly in the shade
 *   (without opening DockLink) with BOTH modes:
 *     1) Touch Lock (zero-permission isolated screen that never opens DockLink)
 *     2) Stay-Active Overlay (draws over any running app without pausing videos/games)
 *   plus a 10%–100% Blackout/Dim slider & presets for OLED and non-OLED LCD devices.
 */
class OledBlackoutTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        OledBlackoutPrefs.load(this)
        refreshTileVisual()
    }

    override fun onClick() {
        super.onClick()
        if (OledBlackoutOverlayController.isAnyBlackoutActive()) {
            OledBlackoutOverlayController.stopAny(this)
            refreshTileVisual()
            return
        }
        val dialog = buildExpandedBlackoutDialog()
        runCatching {
            showDialog(dialog)
        }.onFailure {
            // Fallback on OEMs that restrict TileService dialogs on lockscreen
            val cfg = OledBlackoutPrefs.current(this)
            launchSelectedMode(cfg)
        }
    }

    private fun launchSelectedMode(cfg: OledBlackoutConfig) {
        val saved = OledBlackoutPrefs.save(this, cfg)
        if (saved.mode == OledBlackoutMode.OVERLAY) {
            if (OledBlackoutOverlayController.canDrawOverlays(this)) {
                OledBlackoutOverlayController.startOverlay(
                    context = this,
                    dimPercent = saved.dimPercent,
                    touchLock = saved.overlayTouchLock
                )
                refreshTileVisual()
            } else {
                openIntentAndCollapse(OledBlackoutOverlayController.createOverlayPermissionIntent(this))
            }
        } else {
            openIntentAndCollapse(OledBlackoutActivity.createLaunchIntent(this, saved.dimPercent))
        }
    }

    private fun openIntentAndCollapse(intent: android.content.Intent) {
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

    private fun buildExpandedBlackoutDialog(): android.app.Dialog {
        val initial = OledBlackoutPrefs.load(this)
        var selectedMode = initial.mode
        var selectedDim = initial.normalizedDimPercent
        var overlayTouchLock = initial.overlayTouchLock
        val hasOverlayPerm = OledBlackoutOverlayController.canDrawOverlays(this)

        val density = resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val root = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(16))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(android.graphics.Color.rgb(22, 24, 29))
                cornerRadius = dp(24).toFloat()
            }
        }

        val titleView = android.widget.TextView(this).apply {
            text = getString(R.string.oled_tile_dialog_title)
            setTextColor(android.graphics.Color.WHITE)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val subtitleView = android.widget.TextView(this).apply {
            text = getString(R.string.oled_tile_dialog_subtitle)
            setTextColor(android.graphics.Color.rgb(166, 174, 188))
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, dp(2), 0, dp(12))
        }
        root.addView(titleView)
        root.addView(subtitleView)

        // Mode switcher row (Touch Lock vs Stay-Active Overlay)
        val modeRow = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        fun styleChipButton(btn: android.widget.TextView, active: Boolean) {
            btn.background = android.graphics.drawable.GradientDrawable().apply {
                setColor(
                    if (active) android.graphics.Color.rgb(54, 82, 134)
                    else android.graphics.Color.rgb(36, 40, 48)
                )
                setStroke(
                    dp(1),
                    if (active) android.graphics.Color.rgb(126, 176, 255)
                    else android.graphics.Color.rgb(64, 70, 82)
                )
                cornerRadius = dp(14).toFloat()
            }
            btn.setTextColor(
                if (active) android.graphics.Color.WHITE
                else android.graphics.Color.rgb(190, 198, 212)
            )
        }

        val touchLockBtn = android.widget.TextView(this).apply {
            text = getString(R.string.oled_mode_touch_lock_short)
            gravity = android.view.Gravity.CENTER
            setPadding(dp(10), dp(12), dp(10), dp(12))
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            layoutParams = android.widget.LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                marginEnd = dp(6)
            }
        }
        val overlayBtn = android.widget.TextView(this).apply {
            text = getString(R.string.oled_mode_overlay_short)
            gravity = android.view.Gravity.CENTER
            setPadding(dp(10), dp(12), dp(10), dp(12))
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            layoutParams = android.widget.LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                marginStart = dp(6)
            }
        }
        modeRow.addView(touchLockBtn)
        modeRow.addView(overlayBtn)
        root.addView(modeRow)

        val modeHintView = android.widget.TextView(this).apply {
            setTextColor(android.graphics.Color.rgb(166, 174, 188))
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, dp(8), 0, dp(10))
        }
        root.addView(modeHintView)

        // Dim / Blackout level header + slider (10% .. 100%)
        val dimHeader = android.widget.TextView(this).apply {
            setTextColor(android.graphics.Color.WHITE)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(0, dp(4), 0, dp(6))
        }
        root.addView(dimHeader)

        val presetValues = listOf(100, 90, 50, 10)
        val presetRow = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
        }
        val presetButtons = presetValues.mapIndexed { idx, pct ->
            android.widget.TextView(this).apply {
                text = if (pct == 100) "100%" else "$pct%"
                gravity = android.view.Gravity.CENTER
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                layoutParams = android.widget.LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                    if (idx > 0) marginStart = dp(4)
                    if (idx < presetValues.lastIndex) marginEnd = dp(4)
                }
            }.also { presetRow.addView(it) }
        }
        root.addView(presetRow)

        val seekBar = android.widget.SeekBar(this).apply {
            max = 18 // 10% + progress * 5% => 10%..100%
            progress = ((selectedDim - 10) / 5).coerceIn(0, 18)
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
        }
        root.addView(seekBar)

        val touchLockSwitch = android.widget.CheckBox(this).apply {
            text = getString(R.string.oled_overlay_block_touches_toggle)
            setTextColor(android.graphics.Color.rgb(212, 220, 232))
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13f)
            isChecked = overlayTouchLock
            minimumHeight = dp(48)
        }
        root.addView(touchLockSwitch)

        val actionRow = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, 0)
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val cancelBtn = android.widget.TextView(this).apply {
            text = getString(R.string.action_cancel)
            gravity = android.view.Gravity.CENTER
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(android.graphics.Color.rgb(188, 196, 210))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(android.graphics.Color.rgb(38, 42, 50))
                cornerRadius = dp(14).toFloat()
            }
            layoutParams = android.widget.LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                marginEnd = dp(6)
            }
        }
        val startBtn = android.widget.TextView(this).apply {
            gravity = android.view.Gravity.CENTER
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(android.graphics.Color.rgb(12, 16, 22))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(android.graphics.Color.rgb(142, 198, 255))
                cornerRadius = dp(14).toFloat()
            }
            layoutParams = android.widget.LinearLayout.LayoutParams(0, dp(48), 1.4f).apply {
                marginStart = dp(6)
            }
        }
        actionRow.addView(cancelBtn)
        actionRow.addView(startBtn)
        root.addView(actionRow)

        fun refreshDialogUi() {
            styleChipButton(touchLockBtn, selectedMode == OledBlackoutMode.TOUCH_LOCK)
            styleChipButton(overlayBtn, selectedMode == OledBlackoutMode.OVERLAY)
            presetButtons.forEachIndexed { idx, btn ->
                styleChipButton(btn, presetValues[idx] == selectedDim)
            }
            modeHintView.text = when {
                selectedMode == OledBlackoutMode.TOUCH_LOCK ->
                    getString(R.string.oled_mode_touch_lock_desc)
                !hasOverlayPerm ->
                    getString(R.string.oled_mode_overlay_perm_needed)
                else ->
                    getString(R.string.oled_mode_overlay_desc)
            }
            dimHeader.text = if (selectedDim >= 100) {
                getString(R.string.oled_dim_level_full_label)
            } else {
                getString(R.string.oled_dim_level_pct_label, selectedDim)
            }
            val showOverlayTouchToggle = selectedMode == OledBlackoutMode.OVERLAY && selectedDim < 100
            touchLockSwitch.visibility = if (showOverlayTouchToggle) android.view.View.VISIBLE else android.view.View.GONE
            startBtn.text = when {
                selectedMode == OledBlackoutMode.OVERLAY && !hasOverlayPerm ->
                    getString(R.string.oled_action_grant_overlay)
                selectedDim >= 100 ->
                    getString(R.string.oled_action_start_blackout)
                else ->
                    getString(R.string.oled_action_start_dimmer_fmt, selectedDim)
            }
        }

        val dialog = android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar)
            .setView(root)
            .create()
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))

        touchLockBtn.setOnClickListener {
            selectedMode = OledBlackoutMode.TOUCH_LOCK
            refreshDialogUi()
        }
        overlayBtn.setOnClickListener {
            selectedMode = OledBlackoutMode.OVERLAY
            refreshDialogUi()
        }
        presetButtons.forEachIndexed { idx, btn ->
            btn.setOnClickListener {
                selectedDim = presetValues[idx]
                seekBar.progress = ((selectedDim - 10) / 5).coerceIn(0, 18)
                refreshDialogUi()
            }
        }
        seekBar.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: android.widget.SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    selectedDim = (10 + progress * 5).coerceIn(10, 100)
                    refreshDialogUi()
                }
            }
            override fun onStartTrackingTouch(sb: android.widget.SeekBar?) = Unit
            override fun onStopTrackingTouch(sb: android.widget.SeekBar?) = Unit
        })
        touchLockSwitch.setOnCheckedChangeListener { _, checked ->
            overlayTouchLock = checked
        }
        cancelBtn.setOnClickListener { dialog.dismiss() }
        startBtn.setOnClickListener {
            val cfg = OledBlackoutConfig(
                mode = selectedMode,
                dimPercent = selectedDim,
                overlayTouchLock = if (selectedDim >= 100) true else overlayTouchLock
            )
            dialog.dismiss()
            launchSelectedMode(cfg)
        }

        refreshDialogUi()
        return dialog
    }

    private fun refreshTileVisual() {
        val overlayActive = OledBlackoutOverlayController.isOverlayActive
        val activityActive = OledBlackoutActivity.isActive
        val active = overlayActive || activityActive
        val cfg = OledBlackoutPrefs.current(this)
        val subText = when {
            overlayActive -> if (OledBlackoutOverlayController.activeDimPercent >= 100) {
                "Overlay · 100%"
            } else {
                "Overlay · ${OledBlackoutOverlayController.activeDimPercent}%"
            }
            activityActive -> "Lock · ${OledBlackoutActivity.activeDimPercent}%"
            cfg.mode == OledBlackoutMode.OVERLAY -> "Overlay · ${cfg.dimPercent}%"
            else -> "Touch Lock · ${cfg.dimPercent}%"
        }
        qsTile?.apply {
            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = getString(R.string.tile_oled_blackout_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = subText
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
